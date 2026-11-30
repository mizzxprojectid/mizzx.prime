package id.mizzxproject.prime.thermal

import android.content.Context
import id.mizzxproject.prime.ai.DecisionLogger
import id.mizzxproject.prime.ai.IntelligenceEngine
import id.mizzxproject.prime.ai.RecommendationEngine
import id.mizzxproject.prime.boost.RestoreManager
import id.mizzxproject.prime.core.PrimeProfile
import id.mizzxproject.prime.core.PrimeStore
import id.mizzxproject.prime.service.Notifier
import id.mizzxproject.prime.vvip.Feature
import id.mizzxproject.prime.vvip.License

/** Keputusan Thermal Guard untuk satu permintaan optimasi. */
data class GuardDecision(
    val level: ThermalLevel,
    /** false = jangan jalankan tindakan optimasi sama sekali. */
    val allowBoost: Boolean,
    /** false = hentikan tindakan tambahan (pembersihan berkala, boost ulang). */
    val allowExtra: Boolean,
    /** Persentase intensitas optimasi (0-100). */
    val intensityPct: Int,
    val effectiveProfile: PrimeProfile,
    val protect: Boolean,
    val message: String
)

/**
 * PRIME THERMAL GUARD (fitur keselamatan wajib, aktif untuk semua paket).
 *
 * Normal       -> optimasi sesuai profil
 * Meningkat    -> intensitas dikurangi
 * Warning      -> tindakan tambahan dihentikan
 * Critical     -> perlindungan perangkat diprioritaskan
 * Kembali normal -> profil dievaluasi ulang
 */
object ThermalGuard {

    fun decide(r: ThermalReading, requested: PrimeProfile): GuardDecision = when (r.level) {
        ThermalLevel.NORMAL -> GuardDecision(
            r.level, true, true, 100, requested, false,
            "Suhu normal. Optimasi berjalan sesuai profil."
        )
        ThermalLevel.RISING -> GuardDecision(
            r.level, true, true, 50, SmartThermal.adaptiveProfile(requested, r.level), false,
            "Suhu meningkat. Intensitas optimasi dikurangi."
        )
        ThermalLevel.WARNING -> GuardDecision(
            r.level, false, false, 0, PrimeProfile.BALANCED, false,
            "Thermal warning. Tindakan tambahan dihentikan sampai suhu turun."
        )
        ThermalLevel.CRITICAL -> GuardDecision(
            r.level, false, false, 0, PrimeProfile.BALANCED, true,
            "Thermal critical. Perlindungan perangkat diprioritaskan. Istirahatkan HP."
        )
    }

    // ---------------------------------------------------------------- proteksi optimasi berlebihan
    private const val MIN_GAP_MS = 20_000L
    private const val WINDOW_MS = 10 * 60_000L
    private const val MAX_IN_WINDOW = 6
    private val boostTimes = ArrayDeque<Long>()

    /** null = boleh optimasi; selain itu alasan penolakan. */
    @Synchronized
    fun overOptimizationBlock(now: Long = System.currentTimeMillis()): String? {
        while (boostTimes.isNotEmpty() && now - boostTimes.first() > WINDOW_MS) boostTimes.removeFirst()
        val last = boostTimes.lastOrNull()
        if (last != null && now - last < MIN_GAP_MS) {
            return "Optimasi baru saja dijalankan. Tunggu ${(MIN_GAP_MS - (now - last)) / 1000 + 1} detik."
        }
        if (boostTimes.size >= MAX_IN_WINDOW) {
            return "Batas optimasi tercapai ($MAX_IN_WINDOW kali / 10 menit) untuk mencegah optimasi berlebihan."
        }
        return null
    }

    @Synchronized
    fun recordBoost(now: Long = System.currentTimeMillis()) { boostTimes.addLast(now) }

    // ---------------------------------------------------------------- event perubahan level
    private val evLock = Any()
    private var lastLevel: ThermalLevel? = null

    /**
     * Dipanggil tiap kali ada pembacaan baru (service monitor dan dashboard). Aman dipanggil
     * berulang: aksi hanya terjadi saat level BERUBAH.
     */
    fun process(ctx: Context, store: PrimeStore, r: ThermalReading) {
        val prev: ThermalLevel? = synchronized(evLock) {
            val before = lastLevel
            lastLevel = r.level
            before
        }
        if (prev == null || prev == r.level) return
        val notify = store.alertsOn
        when {
            r.level == ThermalLevel.CRITICAL -> {
                protectDevice(ctx, store, r)
                if (notify) Notifier.alert(ctx, 20, "Thermal critical", "Perlindungan perangkat aktif. ${r.reason}")
            }
            r.level == ThermalLevel.WARNING && prev.rank < 2 -> {
                if (notify) Notifier.alert(ctx, 21, "Thermal warning", "Tindakan tambahan dihentikan. ${r.reason}")
            }
            r.level == ThermalLevel.WARNING -> {
                // turun dari CRITICAL ke WARNING: tetap tahan
            }
            r.level == ThermalLevel.RISING && prev.rank == 0 -> {
                DecisionLogger.log(ctx, "thermal", store.profile, r.level, "Suhu meningkat, intensitas dikurangi. ${r.reason}")
            }
            r.level == ThermalLevel.NORMAL -> onRecovered(ctx, store, r, notify)
        }
    }

    private fun protectDevice(ctx: Context, store: PrimeStore, r: ThermalReading) {
        if (store.profile != PrimeProfile.BALANCED && !store.autoDowngraded) {
            RestoreManager.snapshot(store)
            store.profile = PrimeProfile.BALANCED
            store.autoDowngraded = true
        }
        DecisionLogger.log(ctx, "thermal", PrimeProfile.BALANCED, r.level, "Thermal critical: profil diturunkan ke Balanced. ${r.reason}")
    }

    /** Suhu kembali normal: evaluasi ulang profil. */
    private fun onRecovered(ctx: Context, store: PrimeStore, r: ThermalReading, notify: Boolean) {
        val tier = License.tier(ctx)
        val snap = IntelligenceEngine.capture(ctx, store)
        val rec = RecommendationEngine.recommend(
            ctx, snap, extremeAllowed = tier.has(Feature.EXTREME_MODE)
        )
        if (store.autoDowngraded) {
            val original = RestoreManager.savedProfile(store)
            val target = if (original != null && rec.profile.level > original.level) original else rec.profile
            store.profile = target
            store.autoDowngraded = false
            RestoreManager.clear(store)
            DecisionLogger.log(ctx, "thermal", target, r.level, "Suhu kembali normal: profil dievaluasi ulang menjadi ${target.label}.")
            if (notify) Notifier.alert(ctx, 22, "Suhu kembali normal", "Profil dievaluasi ulang: ${target.label}.")
        } else {
            DecisionLogger.log(ctx, "thermal", rec.profile, r.level, "Suhu kembali normal. Rekomendasi: ${rec.profile.label}.")
        }
    }
}
