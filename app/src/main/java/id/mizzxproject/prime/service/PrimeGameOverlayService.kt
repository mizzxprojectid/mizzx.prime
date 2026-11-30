package id.mizzxproject.prime.service

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Icon
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.animation.ValueAnimator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ServiceCompat
import id.mizzxproject.prime.MainActivity
import id.mizzxproject.prime.R
import id.mizzxproject.prime.boost.BoostEngine
import id.mizzxproject.prime.core.DeviceReader
import id.mizzxproject.prime.core.PrimeProfile
import id.mizzxproject.prime.core.PrimeStore
import id.mizzxproject.prime.nextgen.CrosshairView
import id.mizzxproject.prime.nextgen.CutPanel
import id.mizzxproject.prime.nextgen.DashBackground
import id.mizzxproject.prime.nextgen.GaugeView
import id.mizzxproject.prime.nextgen.HexButton
import id.mizzxproject.prime.nextgen.Ic
import id.mizzxproject.prime.nextgen.Neon
import id.mizzxproject.prime.shizuku.ShizukuBridge
import id.mizzxproject.prime.shizuku.ShizukuState
import id.mizzxproject.prime.vvip.Feature
import id.mizzxproject.prime.vvip.License
import java.io.File
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * PRIME NEXTGEN Gaming Control Center.
 *
 * Alur: Game Space menekan START GAME → service ini dimulai (ACTION_SHOW) → dashboard layar penuh langsung tampil
 * di atas game. Tombol "kembali ke game" / "–" mengecilkannya menjadi tombol mengambang (bisa digeser); ketuk tombol itu
 * untuk membuka dashboard lagi. Murni View biasa (tanpa Compose) agar ringan di dalam service.
 *
 * Layout dashboard (landscape): header | panel kiri | tengah | panel kanan. Portrait: header, tengah, lalu kiri+kanan berdampingan.
 *
 * Catatan perilaku per versi Android (ringkas; detail di ANDROID_COMPATIBILITY.md):
 *  - Semua versi: izin SYSTEM_ALERT_WINDOW; window TYPE_APPLICATION_OVERLAY.
 *  - Android 14+: foreground service wajib tipe `specialUse`. Android 12+: service dimulai saat PRIME di layar (Game Space).
 *  - Sampling monitoring HANYA berjalan saat dashboard terbuka atau HUD aktif (hemat baterai).
 *  - DPI, Refresh Rate, dan Screenshot memakai Shizuku (perintah allowlist). Tanpa Shizuku, tombolnya memberi tahu — tidak berpura-pura.
 *  - Brightness memakai izin "Ubah pengaturan sistem" (opsional, diminta saat tombol ditekan).
 */
class PrimeGameOverlayService : Service() {

    private class Sample(
        val fps: Int?, val ramPct: Int, val ramUsedGb: Float, val ramTotalGb: Float,
        val cpuMhz: Int, val cpuMaxMhz: Int, val battPct: Int, val battTemp: Float, val thermal: Int, val hz: Int
    )

    private lateinit var wm: WindowManager
    private lateinit var store: PrimeStore
    private val ui = Handler(Looper.getMainLooper())
    private var worker: HandlerThread? = null
    private var bg: Handler? = null

    // window
    private var dashRoot: FrameLayout? = null
    private var bubble: TextView? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var hudView: TextView? = null
    private var crossView: CrosshairView? = null
    private var snapAnim: ValueAnimator? = null

    @Volatile private var expanded = false
    private var gameName = "Game"
    private var gamePkg = ""
    private var fpsMonitor: FpsMonitor? = null
    private var dndPrev: Int? = null
    @Volatile private var boosting = false

    // state fitur
    private var crossOn = false
    private var hudOn = false
    private var timerRunning = true
    private var timerAccum = 0L
    private var timerStart = 0L
    private var dpiIdx = 0
    private var hzIdx = 0
    private val cpuMaxMhz: Int by lazy { readCpuMaxMhz() }

    // referensi view dashboard
    private var tvTimer: TextView? = null
    private var tvCpu: TextView? = null
    private var tvRam: TextView? = null
    private var tvNote: TextView? = null
    private var tvDetail: TextView? = null
    private var tvPerf: TextView? = null
    private var gauge: GaugeView? = null
    private var hbTimer: HexButton? = null
    private var hbCross: HexButton? = null
    private var hbHud: HexButton? = null
    private var hbDpi: HexButton? = null
    private var hbHz: HexButton? = null
    private var hbBright: HexButton? = null
    private var hbUp: HexButton? = null
    private var hbF6: HexButton? = null

    override fun onBind(intent: Intent?): IBinder? = null

    // ------------------------------------------------------------------ lifecycle
    override fun onCreate() {
        super.onCreate()
        store = PrimeStore(this)
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        worker = HandlerThread("prime-overlay").also { it.start() }
        bg = Handler(worker!!.looper)
        dpiIdx = store.prefs.getInt("dpiIdx", 0)
        val n = buildNotification()
        if (Build.VERSION.SDK_INT >= 34) {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, n)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { stopSession(); return START_NOT_STICKY }
            ACTION_SHOW -> {
                gameName = intent.getStringExtra(EXTRA_GAME_NAME) ?: "Game"
                gamePkg = intent.getStringExtra(EXTRA_PACKAGE) ?: ""
                fpsMonitor = if (gamePkg.isNotEmpty()) FpsMonitor(applicationContext, gamePkg) else null
                if (!Settings.canDrawOverlays(this)) { stopSession(); return START_NOT_STICKY }
                timerRunning = true; timerAccum = 0L; timerStart = System.currentTimeMillis()
                removeAllWindows()
                showDash()
            }
        }
        return START_NOT_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Rotasi / lipat layar: susun ulang dashboard sesuai orientasi baru, atau jaga tombol agar tidak keluar layar.
        ui.post {
            if (expanded) { removeDash(); showDash() } else { clampBubble(); updateBubble() }
        }
    }

    override fun onDestroy() {
        removeAllWindows()
        restoreDnd()
        worker?.quitSafely()
        super.onDestroy()
    }

    private fun stopSession() {
        removeAllWindows()
        restoreDnd()
        // Kembalikan DPI & refresh rate yang diubah selama sesi (di thread background; Binder Shizuku).
        val needDpi = dpiIdx != 0
        val needHz = hzIdx != 0
        if (needDpi || needHz) {
            bg?.post {
                if (needDpi) ShizukuBridge.exec(applicationContext, "prime-dpi reset")
                if (needHz) ShizukuBridge.exec(applicationContext, "prime-hz auto")
            }
            dpiIdx = 0; hzIdx = 0
            store.prefs.edit().putInt("dpiIdx", 0).apply()
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    // ------------------------------------------------------------------ notifikasi
    private fun buildNotification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "PRIME Game Overlay", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(
            this, 1, Intent(this, PrimeGameOverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_prime)
            .setContentTitle("MIZZX PRIME NEXTGEN")
            .setContentText("Gaming Control Center aktif")
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_stat_prime), "Hentikan", stop).build())
            .setOngoing(true)
            .build()
    }

    // ------------------------------------------------------------------ util
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun screen(): Pair<Int, Int> =
        if (Build.VERSION.SDK_INT >= 30) {
            val b = wm.maximumWindowMetrics.bounds
            b.width() to b.height()
        } else {
            @Suppress("DEPRECATION")
            val m = android.util.DisplayMetrics().also { wm.defaultDisplay.getRealMetrics(it) }
            m.widthPixels to m.heightPixels
        }

    private fun toast(msg: String) = ui.post { Toast.makeText(applicationContext, msg, Toast.LENGTH_SHORT).show() }

    private fun neonText(s: String, sizeSp: Float, color: Int, spacing: Float = 0.05f) = TextView(this).apply {
        text = s; textSize = sizeSp; setTextColor(color); typeface = Neon.FONT; letterSpacing = spacing
    }

    private fun shizukuReady() = ShizukuBridge.state() == ShizukuState.READY

    private fun overlayParams(w: Int, h: Int, flags: Int) = WindowManager.LayoutParams(
        w, h,
        // Satu-satunya tipe overlay yang valid untuk app biasa sejak Android 8.0 (minSdk PRIME = 28).
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        flags, PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode =
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    }

    private fun removeAllWindows() {
        snapAnim?.cancel(); snapAnim = null
        bg?.removeCallbacks(sampler)      // hanya sampler: tugas pemulihan DPI/Hz di stopSession() tetap berjalan
        ui.removeCallbacks(tick)
        removeDash(); removeBubble()
        hudView?.let { try { wm.removeView(it) } catch (_: Exception) { } }; hudView = null
        crossView?.let { try { wm.removeView(it) } catch (_: Exception) { } }; crossView = null
        crossOn = false; hudOn = false
    }

    // ================================================================== DASHBOARD
    private fun showDash() {
        removeDash()
        val root = buildDash()
        val lp = overlayParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        )
        try {
            root.alpha = 0f
            wm.addView(root, lp)
            root.animate().alpha(1f).setDuration(160).start()
        } catch (e: Exception) { stopSession(); return }
        dashRoot = root
        expanded = true
        removeBubble()
        refreshSubs()
        ensureSampler()
        ui.removeCallbacks(tick); ui.post(tick)
    }

    private fun removeDash() {
        try { dashRoot?.let { wm.removeView(it) } } catch (_: Exception) { }
        dashRoot = null
        expanded = false
        ui.removeCallbacks(tick)
    }

    /** Kecilkan dashboard menjadi tombol mengambang. */
    private fun minimize() {
        removeDash()
        addBubble()
        ensureSampler()
    }

    private fun hex(ic: Ic, label: String, d: Int, iconText: String = "", onClick: () -> Unit) =
        HexButton(this, ic, label, d, iconText).apply { setOnClickListener { onClick() } }

    private fun row(vararg v: View) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        v.forEach { addView(it, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)) }
    }

    private fun buildDash(): FrameLayout {
        val (sw, sh) = screen()
        val land = sw >= sh
        val d = if (land) (sh / 9.4f).toInt().coerceIn(dp(32), dp(46)) else (sw / 7.2f).toInt().coerceIn(dp(38), dp(54))
        val hd = (d * 0.8f).toInt()

        val root = FrameLayout(this)
        root.addView(DashBackground(this), FrameLayout.LayoutParams(-1, -1))
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(content, FrameLayout.LayoutParams(-1, -1))
        content.setOnApplyWindowInsetsListener { v, ins ->
            val c = if (Build.VERSION.SDK_INT >= 28) ins.displayCutout else null
            @Suppress("DEPRECATION") val top = if (land) 0 else ins.systemWindowInsetTop
            v.setPadding(
                max(dp(14), c?.safeInsetLeft ?: 0), max(dp(8), max(top, c?.safeInsetTop ?: 0)),
                max(dp(14), c?.safeInsetRight ?: 0), max(dp(8), c?.safeInsetBottom ?: 0)
            )
            ins
        }

        // ---------- 1. HEADER NAVIGATION
        val timerBtn = hex(Ic.TIMER, "", hd) { toggleTimer() }.also { hbTimer = it }
        timerBtn.setOnLongClickListener { resetTimer(); true }
        val timerTxt = neonText("00:00", 13f, Neon.TEXT).also { tvTimer = it }
        val title = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            addView(neonText("PRIME NEXTGEN", if (land) 17f else 15f, Neon.RED, 0.18f).apply { gravity = Gravity.CENTER })
            addView(neonText(gameName.uppercase(), 9f, Neon.MUTED, 0.12f).apply {
                gravity = Gravity.CENTER; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            })
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(hex(Ic.HOME, "", hd) { openPrime() }.apply { contentDescription = "Buka PRIME" })
        header.addView(timerBtn.apply { contentDescription = "Timer sesi" }, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(6) })
        header.addView(timerTxt, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(8) })
        header.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(hex(Ic.BACK, "", hd) { backToGame() }.apply { contentDescription = "Kembali ke game" })
        header.addView(hex(Ic.CLOSE, "", hd) { stopSession() }.apply { contentDescription = "Akhiri sesi" },
            LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(6) })
        content.addView(header, LinearLayout.LayoutParams(-1, -2))

        // ---------- 2. LEFT CONTROL PANEL
        val left = CutPanel(this).apply { setPadding(dp(8), dp(8), dp(8), dp(8)); gravity = Gravity.CENTER }
        left.addView(neonText("CONTROL", 9f, Neon.RED, 0.2f).apply { gravity = Gravity.CENTER; setPadding(0, 0, 0, dp(4)) })
        val bCross = hex(Ic.CROSSHAIR, "CROSSHAIR", d) { toggleCrosshair() }.also { hbCross = it }
        val bHud = hex(Ic.MONITOR, "MONITOR INFO", d) { toggleHud() }.also { hbHud = it }
        val bEmu = hex(Ic.EMULATOR, "MONITOR EMU", d) { showEmulatorInfo() }
        val bDpi = hex(Ic.DPI, "SMART DPI", d) { switchDpi() }.also { hbDpi = it }
        left.addView(row(bCross, bHud))
        left.addView(row(bEmu, bDpi))

        // ---------- 4. RIGHT CONTROL PANEL
        val right = CutPanel(this, mirror = true).apply { setPadding(dp(8), dp(8), dp(8), dp(8)); gravity = Gravity.CENTER }
        right.addView(neonText("SYSTEM", 9f, Neon.RED, 0.2f).apply { gravity = Gravity.CENTER; setPadding(0, 0, 0, dp(4)) })
        val bOpt = hex(Ic.OPTIMIZE, "OPTIMIZE", d) { runOptimize() }
        val bUp = hex(Ic.BOOST, "TINGKATKAN", d) { raiseProfile() }.also { hbUp = it }
        val bBr = hex(Ic.BRIGHT, "BRIGHTNESS", d) { cycleBrightness() }.also { hbBright = it }
        val bHz = hex(Ic.REFRESH, "REFRESH RATE", d) { cycleRefreshRate() }.also { hbHz = it }
        val bShot = hex(Ic.SHOT, "SCREENSHOT", d) { takeScreenshot() }
        val bF6 = hex(Ic.TEXT, "FEATURE 6", d, "6") { toggleDnd() }.also { hbF6 = it }
        val bF7 = hex(Ic.TEXT, "FEATURE 7", d, "7") { toast("Feature 7 belum diisi.") }
        val bF8 = hex(Ic.TEXT, "FEATURE 8", d, "8") { toast("Feature 8 belum diisi.") }
        right.addView(row(bOpt, bUp)); right.addView(row(bBr, bHz)); right.addView(row(bShot, bF6)); right.addView(row(bF7, bF8))

        // ---------- 3. CENTER DISPLAY
        val gs = if (land) (sh * 0.40f).toInt().coerceIn(dp(110), dp(190)) else (sw * 0.62f).toInt()
        val g = GaugeView(this).also { gauge = it }
        val logoId = resources.getIdentifier("garena_logo", "drawable", packageName).takeIf { it != 0 }
            ?: R.drawable.ic_logo_placeholder
        val logo = ImageView(this).apply { setImageResource(logoId); scaleType = ImageView.ScaleType.FIT_CENTER }
        val gaugeBox = FrameLayout(this).apply {
            addView(g, FrameLayout.LayoutParams(-1, -1))
            val ls = (gs * 0.42f).toInt()
            addView(logo, FrameLayout.LayoutParams(ls, ls, Gravity.CENTER))
            addView(neonText("GARENA", 8f, Neon.MUTED, 0.3f).apply { gravity = Gravity.CENTER }, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM).apply { bottomMargin = (gs * 0.14f).toInt() })
        }
        fun stat(caption: String): Pair<View, TextView> {
            val v = neonText("–", 15f, Neon.TEXT).apply { gravity = Gravity.CENTER }
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                addView(neonText(caption, 8f, Neon.RED, 0.2f).apply { gravity = Gravity.CENTER })
                addView(v)
            }
            return box to v
        }
        val (cpuBox, cpuV) = stat("CPU"); val (ramBox, ramV) = stat("RAM")
        tvCpu = cpuV; tvRam = ramV
        val stats = row(cpuBox, ramBox)
        val perf = CutPanel(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            setPadding(dp(14), dp(8), dp(14), dp(8)); isClickable = true
            setOnClickListener { runPerformance() }
            val t = neonText("PERFORMANCE", 12f, Neon.TEXT, 0.15f)
            tvPerf = t
            addView(t)
        }
        val note = neonText("", 8.5f, Neon.MUTED, 0.03f).apply { gravity = Gravity.CENTER }.also { tvNote = it }
        val detail = neonText("", 8.5f, Neon.RED_SOFT, 0.02f).apply { gravity = Gravity.CENTER; maxLines = 4 }.also { tvDetail = it }

        val center = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        center.addView(gaugeBox, LinearLayout.LayoutParams(gs, gs))
        center.addView(stats, LinearLayout.LayoutParams(gs, -2).apply { topMargin = dp(2) })
        center.addView(perf, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6); leftMargin = dp(8); rightMargin = dp(8) })
        center.addView(note, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(5) })
        center.addView(detail, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(2) })

        // ---------- susun body
        if (land) {
            val body = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
            body.addView(scrollPanel(left), LinearLayout.LayoutParams(0, -1, 3f).apply { rightMargin = dp(8) })
            body.addView(ScrollView(this).apply { isVerticalScrollBarEnabled = false; isFillViewport = true; addView(center, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER)) },
                LinearLayout.LayoutParams(0, -1, 4.4f))
            body.addView(scrollPanel(right), LinearLayout.LayoutParams(0, -1, 3f).apply { leftMargin = dp(8) })
            content.addView(body, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(6) })
        } else {
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            col.addView(center, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
            val panels = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            panels.addView(left, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(6) })
            panels.addView(right, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(6) })
            col.addView(panels, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
            content.addView(ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(col) },
                LinearLayout.LayoutParams(-1, 0, 1f))
        }
        return root
    }

    /** Panel samping di landscape dibungkus ScrollView agar tetap terjangkau di layar yang pendek. */
    private fun scrollPanel(panel: CutPanel): View = ScrollView(this).apply {
        isVerticalScrollBarEnabled = false; isFillViewport = true
        addView(panel, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
    }

    // ================================================================== TIMER
    private val tick = object : Runnable {
        override fun run() {
            if (!expanded) return
            updateTimerText()
            ui.postDelayed(this, 1000)
        }
    }

    private fun elapsedMs() = timerAccum + if (timerRunning) System.currentTimeMillis() - timerStart else 0L

    private fun updateTimerText() {
        val s = elapsedMs() / 1000
        tvTimer?.text = if (s >= 3600) String.format(Locale.US, "%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60)
        else String.format(Locale.US, "%02d:%02d", s / 60, s % 60)
        tvTimer?.setTextColor(if (timerRunning) Neon.TEXT else Neon.MUTED)
    }

    private fun toggleTimer() {
        if (timerRunning) { timerAccum += System.currentTimeMillis() - timerStart; timerRunning = false }
        else { timerStart = System.currentTimeMillis(); timerRunning = true }
        updateTimerText(); refreshSubs()
    }

    private fun resetTimer() {
        timerAccum = 0L; timerStart = System.currentTimeMillis()
        updateTimerText(); toast("Timer direset.")
    }

    // ================================================================== LABEL STATUS TOMBOL
    private fun profileNow() = store.profile

    private fun refreshSubs() {
        hbCross?.active = crossOn; hbCross?.sub = if (crossOn) "ON" else "OFF"
        hbHud?.active = hudOn; hbHud?.sub = if (hudOn) "ON" else "OFF"
        val dpiNow = Resources.getSystem().displayMetrics.densityDpi
        hbDpi?.active = dpiIdx != 0; hbDpi?.sub = "$dpiNow dpi"
        val opts = hzOptions()
        val hv = opts.getOrElse(hzIdx) { 0 }
        hbHz?.active = hzIdx != 0; hbHz?.sub = if (hv == 0) "AUTO Hz" else "$hv Hz"
        hbBright?.sub = "${brightnessPct()}%"
        hbUp?.sub = profileNow().tag.uppercase(Locale.US)
        tvPerf?.text = "PERFORMANCE  ·  ${profileNow().tag.uppercase(Locale.US)}"
        hbF6?.active = dndPrev != null; hbF6?.sub = if (dndPrev != null) "DND ON" else "DND OFF"
        hbTimer?.active = timerRunning
    }

    // ================================================================== LEFT PANEL
    /** Crosshair Assistant: titik bidik di tengah layar, tidak menangkap sentuhan. */
    private fun toggleCrosshair() {
        if (crossOn) {
            crossView?.let { try { wm.removeView(it) } catch (_: Exception) { } }
            crossView = null; crossOn = false
        } else {
            val v = CrosshairView(this)
            val lp = overlayParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            ).apply { gravity = Gravity.CENTER }
            try { wm.addView(v, lp); crossView = v; crossOn = true } catch (e: Exception) { toast("Crosshair gagal ditampilkan.") }
        }
        refreshSubs()
    }

    /** Monitoring Info: HUD kecil (FPS · CPU · RAM · suhu) yang tetap tampil saat dashboard dikecilkan. */
    private fun toggleHud() {
        if (hudOn) {
            hudView?.let { try { wm.removeView(it) } catch (_: Exception) { } }
            hudView = null; hudOn = false
        } else {
            val v = TextView(this).apply {
                text = "PRIME …"; textSize = 10f; setTextColor(Neon.TEXT); typeface = Neon.FONT
                setPadding(dp(8), dp(4), dp(8), dp(4))
                background = GradientDrawable().apply {
                    setColor(Color.argb(170, 0, 0, 0)); cornerRadius = dp(8).toFloat(); setStroke(dp(1), Neon.RED_DIM)
                }
            }
            val lp = overlayParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            ).apply { x = dp(10); y = dp(10) }
            try { wm.addView(v, lp); hudView = v; hudOn = true } catch (e: Exception) { toast("HUD gagal ditampilkan.") }
        }
        refreshSubs(); ensureSampler()
    }

    /** Monitoring Emulator: deteksi emulator + detail perangkat dan frekuensi tiap core CPU. */
    private fun showEmulatorInfo() {
        bg?.post {
            val emu = isEmulator()
            val freqs = DeviceReader.cpuFreqsMhz()
            val cores = freqs.mapIndexed { i, f -> "C$i ${if (f <= 0) "off" else String.format(Locale.US, "%.1f", f / 1000f)}" }
                .joinToString("  ")
            val txt = "${DeviceReader.deviceName()} · ${DeviceReader.chipset()}\n" +
                "${DeviceReader.androidVersion()} · ${if (emu) "EMULATOR" else "PERANGKAT FISIK"}\n$cores GHz"
            ui.post { tvDetail?.text = txt }
        }
    }

    private fun isEmulator(): Boolean {
        val f = Build.FINGERPRINT.lowercase(Locale.US); val m = Build.MODEL.lowercase(Locale.US)
        val h = Build.HARDWARE.lowercase(Locale.US); val p = Build.PRODUCT.lowercase(Locale.US)
        return f.startsWith("generic") || f.contains("emulator") || m.contains("emulator") || m.contains("android sdk") ||
            h.contains("goldfish") || h.contains("ranchu") || p.contains("sdk_gphone") || p.contains("vbox")
    }

    /**
     * Smart Switch DPI: 100% → 90% → 80% dari DPI asli. Memakai `wm density` via Shizuku. Mengubah DPI membuat
     * aplikasi (termasuk game) menggambar ulang; DPI dikembalikan otomatis saat sesi berakhir.
     */
    private fun switchDpi() {
        if (!shizukuReady()) { toast("Smart DPI butuh Shizuku aktif (Pengaturan PRIME)."); return }
        val cur = Resources.getSystem().displayMetrics.densityDpi
        if (dpiIdx == 0) store.prefs.edit().putInt("dpiOrig", cur).apply()
        val orig = store.prefs.getInt("dpiOrig", cur)
        val next = (dpiIdx + 1) % 3
        val target = when (next) { 0 -> orig; 1 -> roundDpi(orig * 0.9f); else -> roundDpi(orig * 0.8f) }
        bg?.post {
            val r = ShizukuBridge.exec(applicationContext, if (next == 0) "prime-dpi reset" else "prime-dpi $target")
            ui.post {
                if (r?.startsWith("OK") == true) {
                    dpiIdx = next; store.prefs.edit().putInt("dpiIdx", next).apply()
                    // Resources.getSystem() baru ikut berubah sesaat kemudian; tampilkan target lebih dulu.
                    hbDpi?.sub = "$target dpi"; hbDpi?.active = next != 0
                    tvDetail?.text = "DPI → $target (asli $orig)"
                } else toast("DPI gagal diubah. Pastikan Shizuku aktif lalu coba lagi.")
            }
        }
    }

    private fun roundDpi(v: Float) = ((v / 4f).toInt() * 4).coerceIn(160, 800)

    // ================================================================== RIGHT PANEL
    /** Optimize: boost ringan (profil Balanced) — game yang sedang dimainkan tidak dihentikan. */
    private fun runOptimize() = runBoost(PrimeProfile.BALANCED, "overlay-optimize")

    /** Tombol Performance (tengah): boost memakai profil aktif. */
    private fun runPerformance() = runBoost(profileNow(), "overlay-performance")

    private fun runBoost(profile: PrimeProfile, source: String) {
        if (boosting) return
        boosting = true
        tvDetail?.text = "Mengoptimalkan…"
        bg?.post {
            val msg = try {
                BoostEngine.smartBoost(applicationContext, store, profile, gamePkg.ifEmpty { null }, source).message
            } catch (e: Exception) { "Boost gagal: ${e.message ?: "kesalahan"}" }
            boosting = false
            ui.post { tvDetail?.text = msg; refreshSubs() }
            toast(msg)
        }
    }

    /** Tingkatkan performa: naikkan profil Balanced → Gaming → Extreme (Extreme hanya jika paket membukanya), lalu ulang. */
    private fun raiseProfile() {
        val canExtreme = License.tier(this).has(Feature.EXTREME_MODE)
        val order = listOf(PrimeProfile.BALANCED, PrimeProfile.GAMING, PrimeProfile.EXTREME)
            .filter { it != PrimeProfile.EXTREME || canExtreme }
        val next = order[(order.indexOf(store.profile) + 1) % order.size]
        store.profile = next
        refreshSubs()
        tvDetail?.text = "Profil: ${next.label}\n${next.desc}"
        if (!canExtreme && next == PrimeProfile.BALANCED) toast("PRIME EXTREME VVIP butuh paket Experience.")
    }

    private fun brightnessPct(): Int = try {
        Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) * 100 / 255
    } catch (_: Exception) { 0 }

    /** Brightness Control: 20 → 40 → 60 → 80 → 100%. Perlu izin "Ubah pengaturan sistem". */
    private fun cycleBrightness() {
        if (!Settings.System.canWrite(this)) {
            toast("Beri izin \"Ubah pengaturan sistem\" untuk PRIME, lalu kembali.")
            try {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                minimize()
            } catch (_: Exception) { }
            return
        }
        val steps = intArrayOf(20, 40, 60, 80, 100)
        val cur = brightnessPct()
        val next = steps.firstOrNull { it > cur + 2 } ?: steps[0]
        try {
            Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, (next * 255 / 100).coerceIn(1, 255))
        } catch (e: Exception) { toast("Brightness gagal diubah."); return }
        refreshSubs()
    }

    private fun hzOptions(): List<Int> = listOf(0) + DeviceReader.display(this).rates.filter { it in 30..240 }

    /** Refresh Rate: AUTO → tiap mode yang didukung layar. Memakai Shizuku (min/peak_refresh_rate); OEM tertentu bisa mengabaikannya. */
    private fun cycleRefreshRate() {
        if (!shizukuReady()) { toast("Refresh Rate butuh Shizuku aktif (Pengaturan PRIME)."); return }
        val opts = hzOptions()
        if (opts.size < 2) { toast("Layar ini hanya mendukung satu refresh rate."); return }
        val next = (hzIdx + 1) % opts.size
        val v = opts[next]
        bg?.post {
            val r = ShizukuBridge.exec(applicationContext, if (v == 0) "prime-hz auto" else "prime-hz $v")
            ui.post {
                if (r?.startsWith("OK") == true) { hzIdx = next; refreshSubs(); tvDetail?.text = if (v == 0) "Refresh rate: AUTO" else "Refresh rate dikunci $v Hz" }
                else toast("Refresh rate gagal diubah. Pastikan Shizuku aktif lalu coba lagi.")
            }
        }
    }

    /** Screenshot via Shizuku (`screencap`). Dashboard disembunyikan sebentar agar tidak ikut terpotret. */
    private fun takeScreenshot() {
        if (!shizukuReady()) {
            toast("Screenshot butuh Shizuku aktif. Alternatif: tombol Power + Volume Bawah.")
            return
        }
        removeDash()
        crossView?.visibility = View.INVISIBLE; hudView?.visibility = View.INVISIBLE
        ui.postDelayed({
            bg?.post {
                val r = ShizukuBridge.exec(applicationContext, "prime-screenshot")
                ui.post {
                    crossView?.visibility = View.VISIBLE; hudView?.visibility = View.VISIBLE
                    addBubble()
                    if (r?.startsWith("OK:") == true) {
                        val path = r.removePrefix("OK:").trim()
                        MediaScannerConnection.scanFile(applicationContext, arrayOf(path), arrayOf("image/png"), null)
                        toast("Screenshot tersimpan: Pictures/PRIME/${File(path).name}")
                    } else toast("Screenshot gagal. Pastikan Shizuku aktif lalu coba lagi.")
                }
            }
        }, 450)
    }

    // Feature 6: Jangan Ganggu (fungsi lama overlay dipertahankan di slot ini).
    private fun toggleDnd() {
        val nm = getSystemService(NotificationManager::class.java)
        if (!nm.isNotificationPolicyAccessGranted) {
            toast("Beri akses \"Jangan ganggu\" untuk PRIME, lalu kembali.")
            try {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                minimize()
            } catch (_: Exception) { }
            return
        }
        try {
            if (dndPrev == null) {
                dndPrev = nm.currentInterruptionFilter
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALARMS)   // alarm tetap bunyi
            } else restoreDnd()
        } catch (e: SecurityException) { toast("Akses \"Jangan ganggu\" dicabut.") }
        refreshSubs()
    }

    /** Kembalikan mode gangguan seperti sebelum PRIME mengubahnya (saat toggle off / sesi berakhir). */
    private fun restoreDnd() {
        val prev = dndPrev ?: return
        dndPrev = null
        try {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm.isNotificationPolicyAccessGranted) {
                nm.setInterruptionFilter(
                    if (prev == NotificationManager.INTERRUPTION_FILTER_UNKNOWN) NotificationManager.INTERRUPTION_FILTER_ALL else prev
                )
            }
        } catch (_: Exception) { }
        refreshSubs()
    }

    // ================================================================== NAVIGASI
    private fun openPrime() {
        try {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
            minimize()
        } catch (_: Exception) { toast("Tidak bisa membuka PRIME dari overlay.") }
    }

    private fun backToGame() {
        val i = if (gamePkg.isNotEmpty()) packageManager.getLaunchIntentForPackage(gamePkg) else null
        if (i == null) { minimize(); return }
        minimize()   // dashboard dikecilkan dulu; game biasanya sudah di belakangnya
        try {
            // RESET_TASK_IF_NEEDED + NEW_TASK membawa task game yang sudah ada ke depan, bukan memulai ulang.
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))
        } catch (e: Exception) {
            // Android 10+ bisa menolak start dari background pada beberapa OEM; dashboard sudah tertutup, game tetap di belakang.
        }
    }

    // ================================================================== TOMBOL MENGAMBANG
    @SuppressLint("ClickableViewAccessibility")
    private fun addBubble() {
        if (bubble != null) return
        val size = dp(BUBBLE_DP)
        val b = TextView(this).apply {
            text = "P"; gravity = Gravity.CENTER; textSize = 19f; typeface = Neon.FONT
            setTextColor(Neon.TEXT)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(Color.argb(235, 10, 4, 6)); setStroke(dp(2), Neon.RED)
            }
            contentDescription = "Tombol PRIME. Ketuk untuk membuka dashboard NEXTGEN"
        }
        val (sw, sh) = screen()
        val lp = overlayParams(
            size, size,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or   // sentuhan di luar tombol tetap sampai ke game
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        ).apply {
            x = if (store.overlayX >= 0) store.overlayX else sw - size - dp(6)
            y = if (store.overlayY >= 0) store.overlayY else (sh * 0.30f).toInt()
        }
        bubbleParams = lp; bubble = b
        clampBubble()
        attachDrag(b)
        try { wm.addView(b, lp) } catch (e: Exception) { bubble = null; bubbleParams = null; stopSession() }
    }

    private fun removeBubble() {
        snapAnim?.cancel(); snapAnim = null
        try { bubble?.let { wm.removeView(it) } } catch (_: Exception) { }
        bubble = null; bubbleParams = null
    }

    private fun clampBubble() {
        val p = bubbleParams ?: return
        val (sw, sh) = screen(); val s = dp(BUBBLE_DP)
        p.x = p.x.coerceIn(0, max(0, sw - s)); p.y = p.y.coerceIn(0, max(0, sh - s))
    }

    private fun updateBubble() {
        val b = bubble ?: return
        try { wm.updateViewLayout(b, bubbleParams) } catch (_: Exception) { }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDrag(v: View) {
        val slop = ViewConfiguration.get(this).scaledTouchSlop
        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var moved = false
        v.setOnTouchListener { view, e ->
            val p = bubbleParams
            if (p == null) false else when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    snapAnim?.cancel()
                    downX = e.rawX; downY = e.rawY; startX = p.x; startY = p.y; moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX; val dy = e.rawY - downY
                    if (!moved && hypot(dx, dy) > slop) moved = true
                    if (moved) { p.x = startX + dx.toInt(); p.y = startY + dy.toInt(); clampBubble(); updateBubble() }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) snapToEdge() else { view.performClick(); showDash() }
                    true
                }
                MotionEvent.ACTION_CANCEL -> { if (moved) snapToEdge(); true }
                else -> false
            }
        }
    }

    /** Tempel ke tepi layar terdekat (kiri/kanan) lalu simpan posisinya. */
    private fun snapToEdge() {
        val p = bubbleParams ?: return
        val (sw, _) = screen()
        val size = dp(BUBBLE_DP)
        val target = if (p.x + size / 2 < sw / 2) dp(6) else sw - size - dp(6)
        snapAnim?.cancel()
        snapAnim = ValueAnimator.ofInt(p.x, target).apply {
            duration = 180; interpolator = DecelerateInterpolator()
            addUpdateListener { p.x = it.animatedValue as Int; updateBubble() }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(a: android.animation.Animator) { store.overlayX = p.x; store.overlayY = p.y }
            })
            start()
        }
    }

    // ================================================================== MONITORING
    private fun ensureSampler() {
        bg?.removeCallbacks(sampler)
        if (expanded || hudOn) bg?.post(sampler)
    }

    private val sampler = object : Runnable {
        override fun run() {
            if (!expanded && !hudOn) return
            val s = try { collect() } catch (e: Exception) { null }
            if (s != null) ui.post { if (expanded || hudOn) render(s) }
            bg?.postDelayed(this, 1000)
        }
    }

    private fun readCpuMaxMhz(): Int {
        var best = 0
        for (i in 0 until Runtime.getRuntime().availableProcessors()) {
            try {
                val v = File("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_max_freq").readText().trim().toInt() / 1000
                if (v > best) best = v
            } catch (_: Exception) { }
        }
        return best
    }

    /** Berjalan di thread background. Hanya sumber data yang diizinkan Android untuk app biasa. */
    private fun collect(): Sample {
        val am = getSystemService(ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val gb = 1_073_741_824f
        val ram = ((mi.totalMem - mi.availMem) * 100 / max(1L, mi.totalMem)).toInt()
        val b = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val lvl = b?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scl = b?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val temp = (b?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        val freqs = DeviceReader.cpuFreqsMhz().filter { it > 0 }
        val thermal = if (Build.VERSION.SDK_INT >= 29)
            (getSystemService(POWER_SERVICE) as PowerManager).currentThermalStatus else -1
        return Sample(
            fps = fpsMonitor?.sample(), ramPct = ram,
            ramUsedGb = (mi.totalMem - mi.availMem) / gb, ramTotalGb = mi.totalMem / gb,
            cpuMhz = if (freqs.isEmpty()) -1 else freqs.average().toInt(), cpuMaxMhz = cpuMaxMhz,
            battPct = if (scl > 0 && lvl >= 0) lvl * 100 / scl else -1,
            battTemp = temp, thermal = thermal, hz = DeviceReader.refreshRate(this)
        )
    }

    private fun render(s: Sample) {
        val cpuTxt = if (s.cpuMhz < 0) "N/A" else String.format(Locale.US, "%.2f GHz", s.cpuMhz / 1000f)
        val ramTxt = String.format(Locale.US, "%.1f / %.1f GB", s.ramUsedGb, s.ramTotalGb)
        val fpsTxt = s.fps?.toString() ?: "N/A"

        hudView?.text = "FPS $fpsTxt · CPU ${if (s.cpuMhz < 0) "N/A" else String.format(Locale.US, "%.1fG", s.cpuMhz / 1000f)} · " +
            "RAM ${s.ramPct}% · ${String.format(Locale.US, "%.1f", s.battTemp)}°C"

        if (!expanded) return
        tvCpu?.text = cpuTxt
        tvRam?.text = ramTxt
        tvRam?.setTextColor(if (s.ramPct >= 85) Neon.WARN else Neon.TEXT)
        gauge?.cpu = if (s.cpuMhz < 0) 0f else if (s.cpuMaxMhz > 0) s.cpuMhz / s.cpuMaxMhz.toFloat() else min(1f, s.cpuMhz / 3000f)
        gauge?.ram = s.ramPct / 100f
        val thermalTxt = when (s.thermal) {
            -1 -> "termal n/a"; 0 -> "termal normal"; 1 -> "termal ringan"; 2 -> "termal sedang"; 3 -> "termal berat"; else -> "termal kritis"
        }
        tvNote?.text = "FPS $fpsTxt  ·  ${String.format(Locale.US, "%.1f", s.battTemp)}°C  ·  BAT ${if (s.battPct < 0) "N/A" else "${s.battPct}%"}  ·  ${s.hz} Hz\n" +
            thermalTxt + if (fpsMonitor?.available() != true) "  ·  FPS game perlu Shizuku" else ""
        tvNote?.setTextColor(if (s.thermal >= 3 || s.battTemp >= 45f) Neon.WARN else Neon.MUTED)
        hbBright?.sub = "${brightnessPct()}%"
    }

    companion object {
        const val ACTION_SHOW = "id.mizzxproject.prime.action.SHOW_GAME_OVERLAY"
        const val ACTION_STOP = "id.mizzxproject.prime.action.STOP_GAME_OVERLAY"
        const val EXTRA_GAME_NAME = "game_name"
        const val EXTRA_PACKAGE = "game_package"
        private const val CHANNEL = "prime_game_overlay"
        private const val NOTIFICATION_ID = 77
        private const val BUBBLE_DP = 46
    }
}
