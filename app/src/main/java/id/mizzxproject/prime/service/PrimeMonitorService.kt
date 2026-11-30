package id.mizzxproject.prime.service

import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.widget.Toast
import androidx.core.app.ServiceCompat
import id.mizzxproject.prime.ai.AnomalyDetector
import id.mizzxproject.prime.ai.DecisionLogger
import id.mizzxproject.prime.ai.IntelligenceEngine
import id.mizzxproject.prime.ai.LearningEngine
import id.mizzxproject.prime.ai.LearningEvaluator
import id.mizzxproject.prime.ai.RecommendationEngine
import id.mizzxproject.prime.boost.BoostEngine
import id.mizzxproject.prime.boost.ProfileManager
import id.mizzxproject.prime.boost.RestoreManager
import id.mizzxproject.prime.core.GameDb
import id.mizzxproject.prime.core.Perms
import id.mizzxproject.prime.core.PrimeProfile
import id.mizzxproject.prime.core.PrimeStore
import id.mizzxproject.prime.gaming.GameAnalysis
import id.mizzxproject.prime.gaming.GameSessionTracker
import id.mizzxproject.prime.thermal.SmartThermal
import id.mizzxproject.prime.thermal.ThermalGuard
import id.mizzxproject.prime.thermal.ThermalLevel
import id.mizzxproject.prime.vvip.Feature
import id.mizzxproject.prime.vvip.License
import id.mizzxproject.prime.vvip.Tier

/**
 * Background Monitor + Gaming Engine runtime.
 * - Deteksi game lewat Usage Access (bila izin diberikan).
 * - Monitoring selama bermain, analisis sebelum/sesudah.
 * - Thermal Guard, PRIME AI (belajar, evaluasi, anomali), peringatan baterai.
 * Seluruh logika berjalan di satu HandlerThread; state tidak dibagi ke thread lain.
 */
class PrimeMonitorService : Service() {
    private lateinit var thread: HandlerThread
    private lateinit var h: Handler
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var store: PrimeStore

    private var tier = Tier.BASIC
    private var lastTierCheck = 0L
    private var current: String? = null
    private val tracker = GameSessionTracker()
    private var gameProfile = PrimeProfile.GAMING
    private var lastSample = 0L
    private var lastAdaptive = 0L
    private var lastAnomalyAlert = 0L
    private var lastFullAlert = 0L
    private var lastLowAlert = 0L
    private var lastTempAlert = 0L

    private val loop = object : Runnable {
        override fun run() {
            try { poll() } catch (e: Exception) { }
            h.postDelayed(this, 2000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        store = PrimeStore(this)
        thread = HandlerThread("prime-monitor").also { it.start() }
        h = Handler(thread.looper)
        ServiceCompat.startForeground(
            this, 2, Notifier.status(this, "Pemantauan aktif"), ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST
        )
        PrimeState.monitorRunning = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        store = PrimeStore(this)
        if (!store.monitorOn) {
            stopSelf()
            return START_NOT_STICKY
        }
        h.post { tier = License.tier(this); lastTierCheck = System.currentTimeMillis() }
        h.removeCallbacks(loop)
        h.post(loop)
        return START_STICKY
    }

    private fun toast(msg: String) = ui.post { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() }

    // ---------------------------------------------------------------- poll
    private fun poll() {
        val now = System.currentTimeMillis()
        if (now - lastTierCheck > 10 * 60_000L) {
            lastTierCheck = now
            tier = License.tier(this)
        }

        val fg = foreground(now)
        if (fg != null && fg != current) {
            current = fg
            onForeground(fg)
        }

        val snap = IntelligenceEngine.capture(this, store, tracker.pkg)
        LearningEngine.update(this, snap)
        LearningEvaluator.onSnapshot(this, snap)

        // Thermal Guard
        val reading = SmartThermal.read(this, store)
        ThermalGuard.process(this, store, reading)

        // monitoring selama bermain
        if (tracker.active()) {
            if (now - lastSample > 15_000L) {
                lastSample = now
                tracker.sample(snap)
            }
            adaptiveExtreme(now, snap.ramPct, reading.level)
        }

        // anomali (maks 1 notifikasi / 10 menit)
        if (store.alertsOn && now - lastAnomalyAlert > 10 * 60_000L) {
            val an = AnomalyDetector.detect(
                IntelligenceEngine.recent(), snap, LearningEngine.baseline(this, LearningEngine.contextKey(snap))
            ).filter { it.severity >= 2 }
            if (an.isNotEmpty()) {
                lastAnomalyAlert = now
                Notifier.alert(this, 23, "PRIME AI: kondisi tidak normal", an.joinToString(" ") { it.detail })
                DecisionLogger.log(this, "anomaly", store.profile, snap.thermal, an.joinToString(" ") { it.detail })
            }
        }

        batteryAlerts(now, snap.battPct, snap.charging, reading.battTempC)
    }

    private fun foreground(now: Long): String? {
        if (!Perms.hasUsageAccess(this)) return null
        return try {
            val um = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val ev = um.queryEvents(now - 5000, now)
            val e = UsageEvents.Event()
            var last: String? = null
            while (ev.hasNextEvent()) {
                ev.getNextEvent(e)
                if (e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) last = e.packageName
            }
            last
        } catch (e: Exception) { null }
    }

    // ---------------------------------------------------------------- game
    private fun onForeground(pkg: String) {
        if (pkg == packageName || pkg.contains("systemui")) return
        if (GameDb.isGame(store, pkg)) {
            if (tracker.pkg != pkg) {
                exitGame()
                enterGame(pkg)
            }
        } else if (tracker.active()) {
            exitGame()
        }
    }

    private fun resolveProfile(pkg: String, snapGame: String): PrimeProfile {
        val pref = if (tier.has(Feature.GAME_PROFILE)) store.gameProfile(pkg) else "REC"
        val wanted = if (pref == "REC") {
            val snap = IntelligenceEngine.capture(this, store, snapGame)
            RecommendationEngine.recommend(this, snap, tier.has(Feature.EXTREME_MODE)).profile
        } else PrimeProfile.from(pref)
        return ProfileManager.clamp(tier, wanted)
    }

    private fun enterGame(pkg: String) {
        val before = IntelligenceEngine.capture(this, store, pkg)
        gameProfile = resolveProfile(pkg, pkg)
        if (!store.autoDowngraded) RestoreManager.snapshot(store)
        tracker.begin(pkg, gameProfile, before)
        lastSample = System.currentTimeMillis()
        lastAdaptive = lastSample
        PrimeState.activeGame = pkg
        PrimeState.activeProfile = gameProfile
        DecisionLogger.log(this, "game", gameProfile, before.thermal, "Game terdeteksi: ${GameDb.initial.firstOrNull { it.pkg == pkg }?.name ?: pkg}. Profil ${gameProfile.label}.")

        val auto = tier.has(Feature.AUTO_MODE) && store.autoMode && pkg in store.autoGames
        if (auto) {
            val r = BoostEngine.smartBoost(this, store, gameProfile, pkg, "auto")
            tracker.updateProfile(r.profile)
            PrimeState.activeProfile = r.profile
            PrimeState.lastEvent = r.message
            toast(if (r.executed) "Gaming otomatis: ${r.killed} aplikasi dihentikan" else r.message)
        }
    }

    private fun exitGame() {
        if (!tracker.active()) return
        val after = IntelligenceEngine.capture(this, store, null)
        val session = tracker.end(after)
        PrimeState.activeGame = null
        PrimeState.activeProfile = null
        if (session != null) {
            store.addSession(session)
            LearningEvaluator.evaluateSession(this, session, store.alertTemp)
            val verdict = GameAnalysis.verdict(session, store.alertTemp)
            PrimeState.lastEvent = verdict
            if (store.alertsOn) {
                Notifier.alert(
                    this, 24, "Analisis sesi game",
                    GameAnalysis.summary(session).take(2).joinToString("\n") + "\n" + verdict
                )
            }
        }
        if (store.autoDowngraded && after.thermal == ThermalLevel.NORMAL) RestoreManager.restore(store)
    }

    /** Extreme: tiap 45 detik, bila RAM >= 85% dan Thermal Guard mengizinkan tindakan tambahan. */
    private fun adaptiveExtreme(now: Long, ramPct: Int, level: ThermalLevel) {
        if (gameProfile != PrimeProfile.EXTREME) return
        if (now - lastAdaptive < 45_000L) return
        lastAdaptive = now
        val pkg = tracker.pkg ?: return
        if (ramPct < 85) return
        if (level.rank >= ThermalLevel.WARNING.rank) return   // tindakan tambahan dihentikan
        val r = BoostEngine.smartBoost(this, store, PrimeProfile.EXTREME, pkg, "adaptive")
        PrimeState.lastEvent = r.message
    }

    // ---------------------------------------------------------------- peringatan baterai
    private fun batteryAlerts(now: Long, pct: Int, charging: Boolean, tempC: Float) {
        if (!store.alertsOn) return
        if (tempC >= store.alertTemp && now - lastTempAlert > 5 * 60_000L) {
            lastTempAlert = now
            Notifier.alert(this, 10, "Suhu tinggi", "Baterai %.1f°C. Istirahatkan HP sebentar.".format(tempC))
        }
        if (charging && pct >= 100 && now - lastFullAlert > 30 * 60_000L) {
            lastFullAlert = now
            Notifier.alert(this, 11, "Baterai penuh", "Cabut charger untuk menjaga kesehatan baterai.")
        }
        if (!charging && pct <= 15 && now - lastLowAlert > 30 * 60_000L) {
            lastLowAlert = now
            Notifier.alert(this, 12, "Baterai rendah", "Sisa $pct%. Colok charger.")
        }
    }

    override fun onDestroy() {
        h.removeCallbacksAndMessages(null)
        try { exitGame() } catch (_: Exception) { }
        PrimeState.monitorRunning = false
        PrimeState.activeGame = null
        PrimeState.activeProfile = null
        thread.quitSafely()
        super.onDestroy()
    }
}
