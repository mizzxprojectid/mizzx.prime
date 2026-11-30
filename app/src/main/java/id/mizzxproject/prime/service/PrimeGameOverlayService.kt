package id.mizzxproject.prime.service

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.ActivityManager
import android.app.Service
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Icon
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
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ServiceCompat
import id.mizzxproject.prime.MainActivity
import id.mizzxproject.prime.R
import id.mizzxproject.prime.boost.BoostEngine
import id.mizzxproject.prime.core.DeviceReader
import id.mizzxproject.prime.core.PrimeStore
import kotlin.math.hypot
import kotlin.math.max

/**
 * Gaming overlay PRIME: tombol mengambang yang bisa digeser → ketuk untuk membuka panel
 * (monitoring, quick settings, kembali ke game). Murni View biasa (tanpa Compose) agar ringan di dalam service.
 *
 * Syarat & perilaku per versi Android (ringkas; detail di ANDROID_COMPATIBILITY.md):
 *  - Semua versi: izin SYSTEM_ALERT_WINDOW diberikan pengguna lewat Pengaturan; jenis window TYPE_APPLICATION_OVERLAY.
 *  - Android 9–13: foreground service biasa. Android 14+: wajib tipe `specialUse` + izin FOREGROUND_SERVICE_SPECIAL_USE.
 *  - Android 12+: service harus dimulai saat PRIME di layar (dilakukan oleh Game Space).
 *  - Android 10+: memulai activity dari service dibatasi; "Kembali ke game" memakai pengecualian
 *    app yang punya window overlay terlihat, dan bila ditolak sistem pengguna diberi petunjuk.
 *  - Android 13+: notifikasi foreground service bisa disembunyikan bila POST_NOTIFICATIONS ditolak; service tetap jalan.
 * Sampling monitoring HANYA berjalan saat panel terbuka (hemat baterai & batas memori Android 17).
 */
class PrimeGameOverlayService : Service() {

    private class Sample(
        val fps: Int?, val ramPct: Int, val cpuMhz: Int, val battPct: Int,
        val battTemp: Float, val thermal: Int, val hz: Int
    )

    private lateinit var wm: WindowManager
    private lateinit var store: PrimeStore
    private val ui = Handler(Looper.getMainLooper())
    private var worker: HandlerThread? = null
    private var bg: Handler? = null

    private var root: FrameLayout? = null
    private var bubble: TextView? = null
    private var panel: LinearLayout? = null
    private var params: WindowManager.LayoutParams? = null
    @Volatile private var expanded = false
    private var snapAnim: ValueAnimator? = null
    private var bubX = 0
    private var bubY = 0

    private var gameName = "Game"
    private var gamePkg = ""
    private var fpsMonitor: FpsMonitor? = null
    private var dndPrev: Int? = null
    @Volatile private var boosting = false

    private var tvFps: TextView? = null
    private var tvRam: TextView? = null
    private var tvCpu: TextView? = null
    private var tvTemp: TextView? = null
    private var tvBatt: TextView? = null
    private var tvHz: TextView? = null
    private var tvNote: TextView? = null
    private var btnBoost: TextView? = null
    private var btnDnd: TextView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    // ------------------------------------------------------------------ lifecycle
    override fun onCreate() {
        super.onCreate()
        store = PrimeStore(this)
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        worker = HandlerThread("prime-overlay").also { it.start() }
        bg = Handler(worker!!.looper)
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
                showOverlay()
            }
        }
        return START_NOT_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Rotasi / lipat layar: ukuran layar berubah, jaga agar tombol tidak keluar layar.
        ui.post { clampParams(); updateLayout() }
    }

    override fun onDestroy() {
        removeOverlay()
        restoreDnd()
        worker?.quitSafely()
        super.onDestroy()
    }

    private fun stopSession() {
        removeOverlay()
        restoreDnd()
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
            .setContentText("Panel sesi game aktif")
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_stat_prime), "Hentikan", stop).build())
            .setOngoing(true)
            .build()
    }

    // ------------------------------------------------------------------ util tampilan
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

    private fun rounded(fill: Int, radiusDp: Int, strokeColor: Int? = null, strokeDp: Int = 1) =
        GradientDrawable().apply {
            setColor(fill); cornerRadius = dp(radiusDp).toFloat()
            if (strokeColor != null) setStroke(dp(strokeDp), strokeColor)
        }

    private fun text(s: String, sizeSp: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = s; textSize = sizeSp; setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun chip(label: String, filled: Boolean, onClick: () -> Unit) = TextView(this).apply {
        text = label; textSize = 11f; gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD
        setTextColor(if (filled) Color.rgb(26, 20, 5) else GOLD)
        background = if (filled) rounded(GOLD, 10) else rounded(Color.TRANSPARENT, 10, LINE_DIM)
        setPadding(dp(8), dp(10), dp(8), dp(10))
        minHeight = dp(40)
        setOnClickListener { onClick() }
    }

    // ------------------------------------------------------------------ bangun overlay
    @SuppressLint("ClickableViewAccessibility")
    private fun showOverlay() {
        removeOverlay()
        expanded = false

        val bubbleSize = dp(BUBBLE_DP)
        val b = TextView(this).apply {
            text = "M"; gravity = Gravity.CENTER; textSize = 20f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            setTextColor(GOLD)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(Color.argb(235, 10, 14, 23)); setStroke(dp(2), LINE)
            }
            contentDescription = "Tombol PRIME. Ketuk untuk membuka panel game"
        }
        val p = buildPanel()
        val r = FrameLayout(this).apply {
            addView(b, FrameLayout.LayoutParams(bubbleSize, bubbleSize))
            addView(p, FrameLayout.LayoutParams(dp(PANEL_DP), FrameLayout.LayoutParams.WRAP_CONTENT))
        }
        p.visibility = View.GONE
        bubble = b; panel = p; root = r

        val (sw, sh) = screen()
        val margin = dp(6)
        bubX = if (store.overlayX >= 0) store.overlayX else sw - bubbleSize - margin
        bubY = if (store.overlayY >= 0) store.overlayY else (sh * 0.30f).toInt()

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            // Satu-satunya tipe overlay yang valid untuk app biasa sejak Android 8.0 (minSdk PRIME = 28).
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or   // sentuhan di luar tombol/panel tetap sampai ke game
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            x = bubX; y = bubY
        }
        params = lp
        clampParams()
        bubX = lp.x; bubY = lp.y

        attachDrag(b) { toggle() }
        try { wm.addView(r, lp) } catch (e: Exception) { stopSession() }
    }

    private fun buildPanel(): LinearLayout {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), dp(10), dp(13), dp(12))
            background = rounded(Color.argb(240, 10, 14, 23), 16, LINE)
        }
        // header (juga area geser panel)
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(text("MIZZX PRIME  ·  NEXTGEN", 11f, GOLD, true), LinearLayout.LayoutParams(0, dp(34), 1f).apply { gravity = Gravity.CENTER_VERTICAL })
        header.addView(text("–", 20f, Color.WHITE).apply {
            gravity = Gravity.CENTER; contentDescription = "Kecilkan panel"; setOnClickListener { toggle() }
        }, LinearLayout.LayoutParams(dp(38), dp(34)))
        header.addView(text("×", 20f, Color.WHITE).apply {
            gravity = Gravity.CENTER; contentDescription = "Akhiri sesi"; setOnClickListener { stopSession() }
        }, LinearLayout.LayoutParams(dp(38), dp(34)))
        col.addView(header)
        attachDrag(header) { }

        col.addView(text(gameName, 14f, Color.WHITE, true).apply {
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(2), 0, dp(8))
        })

        // monitoring 2 kolom x 3 baris
        fun cell(label: String): Pair<LinearLayout, TextView> {
            val v = text("–", 16f, Color.WHITE, true)
            val c = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(8), dp(6), dp(8), dp(6))
                background = rounded(Color.argb(60, 255, 255, 255), 10)
                addView(text(label, 9f, MUTED)); addView(v)
            }
            return c to v
        }
        val (cFps, vFps) = cell("FPS"); val (cRam, vRam) = cell("RAM")
        val (cCpu, vCpu) = cell("CPU (RATA-RATA)"); val (cTemp, vTemp) = cell("SUHU BATERAI")
        val (cBatt, vBatt) = cell("BATERAI"); val (cHz, vHz) = cell("LAYAR")
        tvFps = vFps; tvRam = vRam; tvCpu = vCpu; tvTemp = vTemp; tvBatt = vBatt; tvHz = vHz
        fun row(a: View, b: View) = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(a, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(3) })
            addView(b, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(3) })
        }
        col.addView(row(cFps, cRam), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) })
        col.addView(row(cCpu, cTemp), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) })
        col.addView(row(cBatt, cHz), LinearLayout.LayoutParams(-1, -2))
        tvNote = text("", 9f, MUTED).apply { setPadding(0, dp(6), 0, dp(8)) }
        col.addView(tvNote)

        // quick settings
        col.addView(text("QUICK SETTINGS", 9f, MUTED).apply { setPadding(0, 0, 0, dp(4)) })
        val boost = chip("BOOST", false) { runBoost() }.also { btnBoost = it }
        val dnd = chip("DND: OFF", false) { toggleDnd() }.also { btnDnd = it }
        val open = chip("BUKA PRIME", false) { openPrime() }
        val qs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(boost, dnd, open).forEachIndexed { i, v ->
            qs.addView(v, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (i > 0) leftMargin = dp(5)
            })
        }
        col.addView(qs)

        col.addView(chip("KEMBALI KE GAME", true) { backToGame() }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        col.addView(text("Akhiri sesi", 10f, MUTED).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(10), 0, 0); setOnClickListener { stopSession() }
        }, LinearLayout.LayoutParams(-1, -2))
        return col
    }

    private fun removeOverlay() {
        snapAnim?.cancel(); snapAnim = null
        bg?.removeCallbacksAndMessages(null)
        try { root?.let { wm.removeView(it) } } catch (_: Exception) { }
        root = null; bubble = null; panel = null; params = null
    }

    // ------------------------------------------------------------------ posisi & geser
    private fun currentSize(): Pair<Int, Int> =
        if (expanded) {
            val p = panel
            p?.measure(
                View.MeasureSpec.makeMeasureSpec(dp(PANEL_DP), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            dp(PANEL_DP) to (p?.measuredHeight ?: dp(330))
        } else dp(BUBBLE_DP) to dp(BUBBLE_DP)

    private fun clampParams() {
        val p = params ?: return
        val (sw, sh) = screen()
        val (w, h) = currentSize()
        p.x = p.x.coerceIn(0, max(0, sw - w))
        p.y = p.y.coerceIn(0, max(0, sh - h))
    }

    private fun updateLayout() {
        val r = root ?: return
        try { wm.updateViewLayout(r, params) } catch (_: Exception) { }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDrag(v: View, onTap: () -> Unit) {
        val slop = ViewConfiguration.get(this).scaledTouchSlop
        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var moved = false
        v.setOnTouchListener { view, e ->
            val p = params
            if (p == null) false else when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    snapAnim?.cancel()
                    downX = e.rawX; downY = e.rawY; startX = p.x; startY = p.y; moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX; val dy = e.rawY - downY
                    if (!moved && hypot(dx, dy) > slop) moved = true
                    if (moved) { p.x = startX + dx.toInt(); p.y = startY + dy.toInt(); clampParams(); updateLayout() }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) onDragEnd() else { view.performClick(); onTap() }
                    true
                }
                MotionEvent.ACTION_CANCEL -> { if (moved) onDragEnd(); true }
                else -> false
            }
        }
    }

    private fun onDragEnd() {
        val p = params ?: return
        if (expanded) return                       // panel bebas diletakkan; posisi tombol tidak berubah
        // Tempel ke tepi layar terdekat (kiri/kanan).
        val (sw, _) = screen()
        val size = dp(BUBBLE_DP)
        val target = if (p.x + size / 2 < sw / 2) dp(6) else sw - size - dp(6)
        snapAnim?.cancel()
        snapAnim = ValueAnimator.ofInt(p.x, target).apply {
            duration = 180; interpolator = DecelerateInterpolator()
            addUpdateListener { p.x = it.animatedValue as Int; updateLayout() }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(a: android.animation.Animator) { savePosition() }
            })
            start()
        }
    }

    private fun savePosition() {
        val p = params ?: return
        if (expanded) return
        bubX = p.x; bubY = p.y
        store.overlayX = bubX; store.overlayY = bubY
    }

    // ------------------------------------------------------------------ buka / tutup panel
    private fun toggle() {
        val p = params ?: return
        val (sw, _) = screen()
        if (!expanded) {
            bubX = p.x; bubY = p.y
            expanded = true
            bubble?.visibility = View.GONE
            panel?.visibility = View.VISIBLE
            // Panel dibuka ke arah yang punya ruang: tombol di sisi kanan → panel tumbuh ke kiri.
            val onRight = bubX + dp(BUBBLE_DP) / 2 > sw / 2
            p.x = if (onRight) bubX + dp(BUBBLE_DP) - dp(PANEL_DP) else bubX
            p.y = bubY
            clampParams(); updateLayout()
            bg?.removeCallbacks(sampler); bg?.post(sampler)
            refreshDndLabel()
        } else {
            expanded = false
            bg?.removeCallbacks(sampler)
            panel?.visibility = View.GONE
            bubble?.visibility = View.VISIBLE
            p.x = bubX; p.y = bubY
            clampParams(); updateLayout()
        }
    }

    // ------------------------------------------------------------------ monitoring
    private val sampler = object : Runnable {
        override fun run() {
            if (!expanded) return
            val s = try { collect() } catch (e: Exception) { null }
            if (s != null) ui.post { if (expanded) render(s) }
            bg?.postDelayed(this, 1000)
        }
    }

    /** Berjalan di thread background. Hanya sumber data yang diizinkan Android untuk app biasa. */
    private fun collect(): Sample {
        val am = getSystemService(ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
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
            cpuMhz = if (freqs.isEmpty()) -1 else freqs.average().toInt(),
            battPct = if (scl > 0 && lvl >= 0) lvl * 100 / scl else -1,
            battTemp = temp, thermal = thermal, hz = DeviceReader.refreshRate(this)
        )
    }

    private fun render(s: Sample) {
        val fpsAvail = fpsMonitor?.available() == true
        tvFps?.text = s.fps?.toString() ?: "N/A"
        tvFps?.setTextColor(if (s.fps == null) MUTED else Color.WHITE)
        tvRam?.text = "${s.ramPct}%"
        tvRam?.setTextColor(if (s.ramPct >= 85) WARN else Color.WHITE)
        tvCpu?.text = if (s.cpuMhz < 0) "N/A" else String.format("%.2f GHz", s.cpuMhz / 1000f)
        tvCpu?.setTextColor(if (s.cpuMhz < 0) MUTED else Color.WHITE)
        tvTemp?.text = String.format("%.1f°C", s.battTemp)
        tvTemp?.setTextColor(when { s.battTemp >= 45f -> DANGER; s.battTemp >= 42f -> WARN; else -> Color.WHITE })
        tvBatt?.text = if (s.battPct < 0) "N/A" else "${s.battPct}%"
        tvHz?.text = "${s.hz} Hz"
        val thermalTxt = when (s.thermal) {
            -1 -> "Status termal: tidak didukung (Android < 10)"
            0 -> "Status termal: normal"
            1 -> "Status termal: ringan"
            2 -> "Status termal: sedang"
            3 -> "Status termal: berat"
            else -> "Status termal: kritis"
        }
        tvNote?.text = thermalTxt + if (!fpsAvail) "\nFPS game perlu Shizuku (aktifkan di Pengaturan PRIME)." else ""
        tvNote?.setTextColor(if (s.thermal >= 3) DANGER else MUTED)
    }

    // ------------------------------------------------------------------ quick settings
    private fun toast(msg: String) = ui.post { Toast.makeText(applicationContext, msg, Toast.LENGTH_SHORT).show() }

    private fun runBoost() {
        if (boosting) return
        boosting = true
        btnBoost?.text = "…"
        bg?.post {
            val msg = try {
                BoostEngine.smartBoost(applicationContext, store, store.profile, gamePkg.ifEmpty { null }, "overlay").message
            } catch (e: Exception) { "Boost gagal: ${e.message ?: "kesalahan"}" }
            boosting = false
            ui.post { btnBoost?.text = "BOOST" }
            toast(msg)
        }
    }

    private fun refreshDndLabel() { btnDnd?.text = if (dndPrev != null) "DND: ON" else "DND: OFF" }

    private fun toggleDnd() {
        val nm = getSystemService(NotificationManager::class.java)
        if (!nm.isNotificationPolicyAccessGranted) {
            toast("Beri akses \"Jangan ganggu\" untuk PRIME, lalu kembali.")
            try {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) { }
            return
        }
        try {
            if (dndPrev == null) {
                dndPrev = nm.currentInterruptionFilter
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALARMS)   // alarm tetap bunyi
            } else restoreDnd()
        } catch (e: SecurityException) { toast("Akses \"Jangan ganggu\" dicabut.") }
        refreshDndLabel()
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
        refreshDndLabel()
    }

    private fun openPrime() {
        try {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        } catch (_: Exception) { toast("Tidak bisa membuka PRIME dari overlay.") }
        if (expanded) toggle()
    }

    private fun backToGame() {
        val i = if (gamePkg.isNotEmpty()) packageManager.getLaunchIntentForPackage(gamePkg) else null
        if (i == null) { toast("Game tidak ditemukan."); return }
        try {
            // RESET_TASK_IF_NEEDED + NEW_TASK membawa task game yang sudah ada ke depan, bukan memulai ulang.
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))
            if (expanded) toggle()
        } catch (e: Exception) {
            // Android 10+ bisa menolak start dari background pada beberapa OEM.
            toast("Sistem menolak membuka game dari overlay. Buka game lewat Recent Apps.")
        }
    }

    companion object {
        const val ACTION_SHOW = "id.mizzxproject.prime.action.SHOW_GAME_OVERLAY"
        const val ACTION_STOP = "id.mizzxproject.prime.action.STOP_GAME_OVERLAY"
        const val EXTRA_GAME_NAME = "game_name"
        const val EXTRA_PACKAGE = "game_package"
        private const val CHANNEL = "prime_game_overlay"
        private const val NOTIFICATION_ID = 77
        private const val BUBBLE_DP = 46
        private const val PANEL_DP = 268

        private val GOLD = Color.rgb(228, 199, 140)
        private val LINE = Color.rgb(210, 177, 111)
        private val LINE_DIM = Color.argb(120, 210, 177, 111)
        private val MUTED = Color.rgb(156, 148, 130)
        private val WARN = Color.rgb(230, 182, 85)
        private val DANGER = Color.rgb(229, 115, 107)
    }
}
