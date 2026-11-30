package id.mizzxproject.prime.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import id.mizzxproject.prime.boost.BoostEngine
import id.mizzxproject.prime.core.DeviceReader
import id.mizzxproject.prime.core.GameDb
import id.mizzxproject.prime.core.PrimeProfile
import id.mizzxproject.prime.core.PrimeStore
import java.util.Locale
import kotlin.math.abs

private val RED = Color.rgb(229, 57, 53)
private val TILE = Color.rgb(26, 26, 29)
private val MUTED = Color.rgb(160, 168, 170)

/**
 * MIZZX PRIME NEXUS in-game panel.
 * Pola tampilan mengikuti referensi Blue Magic: tab di tepi layar yang bisa digeser,
 * panel kiri (tools + CPU) dan kanan (RAM + aksi cepat). Semua kode dan aset milik MIZZX.
 * Jujur: tidak ada FPS palsu dan tidak ada intervensi ke game lain.
 */
class NexusOverlayService : Service() {
    private lateinit var wm: WindowManager
    private lateinit var prefs: SharedPreferences
    private val ui = Handler(Looper.getMainLooper())
    private var gamePkg: String? = null
    private var startedAt = 0L

    private var tab: TextView? = null
    private var tabLp: WindowManager.LayoutParams? = null
    private var panel: View? = null
    private var closingPanel: View? = null
    private var crosshair: View? = null
    private var hud: TextView? = null
    private var cpuText: TextView? = null
    private var ramText: TextView? = null
    private var crossTile: View? = null
    private var infoTile: View? = null
    private var askedWrite = false

    private val tick = object : Runnable {
        override fun run() {
            refreshReadouts()
            if (panel != null || hud != null) ui.postDelayed(this, 1000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return }
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        prefs = getSharedPreferences("nexus_overlay", MODE_PRIVATE)
        startedAt = System.currentTimeMillis()
        Companion.startedAt = startedAt
        running = true
        createChannel()
        startForeground(NOTIFICATION_ID, notification())
        showTab()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        intent?.getStringExtra(EXTRA_PKG)?.let { gamePkg = it }
        when (intent?.action) {
            ACTION_STOP -> stopSelf()
            ACTION_TOGGLE -> togglePanel()
            ACTION_CROSSHAIR -> toggleCrosshair()
            ACTION_CROSS_STYLE -> cycleCrosshairStyle()
            ACTION_MONITOR -> toggleHud()
            ACTION_SWAP -> swapSide()
            ACTION_MUTE -> toggleMute()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        ui.removeCallbacksAndMessages(null)
        remove(tab); remove(panel); remove(closingPanel); remove(crosshair); remove(hud)
        tab = null; panel = null; closingPanel = null; crosshair = null; hud = null
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE)
        else @Suppress("DEPRECATION") stopForeground(true)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // ---------- notifikasi ----------
    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(NotificationChannel(CHANNEL_ID, "NEXUS MODE", NotificationManager.IMPORTANCE_LOW))
    }

    private fun notification(): Notification {
        val stop = Intent(this, NexusOverlayService::class.java).setAction(ACTION_STOP)
        val pi = android.app.PendingIntent.getService(
            this, 91, stop,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 23) android.app.PendingIntent.FLAG_IMMUTABLE else 0)
        )
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL_ID) else Notification.Builder(this)
        return b.setSmallIcon(android.R.drawable.ic_menu_view).setContentTitle("MIZZX PRIME NEXUS")
            .setContentText("Game panel aktif").setOngoing(true)
            .addAction(Notification.Action.Builder(null, "STOP HUD", pi).build()).build()
    }

    // ---------- window ----------
    private fun lp(w: Int, h: Int, gravity: Int, touchable: Boolean = true): WindowManager.LayoutParams {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        if (!touchable) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        return WindowManager.LayoutParams(
            w, h,
            if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            flags, PixelFormat.TRANSLUCENT
        ).apply { this.gravity = gravity }
    }

    private fun screenW() = resources.displayMetrics.widthPixels
    private fun screenH() = resources.displayMetrics.heightPixels

    // ---------- floating tab ----------
    private fun showTab() {
        val t = TextView(this).apply {
            textSize = 18f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            background = rounded(Color.argb(215, 155, 35, 47), Color.TRANSPARENT)
        }
        val l = lp(dp(TAB_W), dp(TAB_H), Gravity.TOP or Gravity.START)
        tab = t; tabLp = l
        t.setOnTouchListener(object : View.OnTouchListener {
            var sx = 0f; var sy = 0f; var ox = 0; var oy = 0; var moved = false
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; ox = l.x; oy = l.y; moved = false }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = e.rawX - sx; val dy = e.rawY - sy
                        if (abs(dx) > dp(6) || abs(dy) > dp(6)) moved = true
                        if (moved) {
                            l.x = (ox + dx).toInt(); l.y = (oy + dy).toInt()
                            try { wm.updateViewLayout(v, l) } catch (_: Exception) { }
                        }
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!moved) togglePanel()
                        else {
                            prefs.edit().putInt("side", if (l.x + v.width / 2 < screenW() / 2) 0 else 1)
                                .putInt("y", l.y).apply()
                            placeTab()
                        }
                    }
                }
                return true
            }
        })
        try { wm.addView(t, l); placeTab() } catch (_: Exception) { stopSelf() }
    }

    private fun placeTab() {
        val t = tab ?: return
        val l = tabLp ?: return
        val side = prefs.getInt("side", 0)
        l.x = if (side == 0) 0 else screenW() - dp(TAB_W)
        l.y = prefs.getInt("y", screenH() / 2 - dp(TAB_H) / 2).coerceIn(0, (screenH() - dp(TAB_H)).coerceAtLeast(0))
        t.text = if (side == 0) "›" else "‹"
        try { wm.updateViewLayout(t, l) } catch (_: Exception) { }
    }

    private fun togglePanel() { if (panel != null) closePanel() else openPanel() }

    // ---------- panel ----------
    private fun openPanel() {
        if (panel != null) return
        closingPanel?.let { it.animate().cancel(); remove(it); closingPanel = null }
        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.argb(150, 0, 0, 0))
            setOnClickListener { closePanel() }
        }
        val pw = (screenW() * 0.34f).toInt()
        root.addView(wrapPanel(buildLeft(), Gravity.END), FrameLayout.LayoutParams(pw, -1, Gravity.START))
        root.addView(wrapPanel(buildRight(), Gravity.START), FrameLayout.LayoutParams(pw, -1, Gravity.END))
        panel = root
        root.alpha = 0f
        try {
            wm.addView(root, lp(-1, -1, Gravity.TOP or Gravity.START))
            root.animate().alpha(1f).setDuration(180L).start()
        } catch (_: Exception) { panel = null; return }
        refreshReadouts()
        ui.removeCallbacks(tick); ui.post(tick)
    }

    private fun closePanel() {
        val closing = panel ?: return
        panel = null
        closingPanel = closing
        closing.isClickable = false
        closing.animate().alpha(0f).setDuration(140L).withEndAction {
            remove(closing)
            if (closingPanel === closing) closingPanel = null
            cpuText = null; ramText = null
            crossTile = null; infoTile = null
        }.start()
    }

    private fun wrapPanel(content: View, edge: Int): View {
        val radius = dp(14).toFloat()
        val radii = if (edge == Gravity.END) {
            floatArrayOf(0f, 0f, radius, radius, radius, radius, 0f, 0f)
        } else {
            floatArrayOf(radius, radius, 0f, 0f, 0f, 0f, radius, radius)
        }
        val frame = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.argb(242, 12, 12, 14))
                cornerRadii = radii
                setStroke(dp(1), Color.argb(45, 255, 255, 255))
            }
            isClickable = true
        }
        frame.addView(ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(content)
        }, FrameLayout.LayoutParams(-1, -1))
        frame.addView(View(this).apply { setBackgroundColor(RED) }, FrameLayout.LayoutParams(dp(3), -1, edge))
        return frame
    }

    private fun buildLeft(): View {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10), dp(8), dp(14), dp(8)) }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        top.addView(roundBtn("⌂") { openOwnApp() })
        top.addView(roundBtn("⏱") { toast("Sesi: ${elapsed()}") })
        top.addView(roundBtn("N") { toast("MIZZX PRIME NEXUS") })
        col.addView(top)

        val body = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(8), 0, 0) }
        val tiles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val ct = tile("⌖", "Crosshair Assistant") { toggleCrosshair() }
        val it2 = tile("▤", "Monitoring Info") { toggleHud() }
        crossTile = ct; infoTile = it2
        mark(ct, crosshair != null); mark(it2, hud != null)
        tiles.addView(ct, tileLp())
        tiles.addView(it2, tileLp())
        tiles.addView(tile("✛", "Crosshair Style") { cycleCrosshairStyle() }, tileLp())
        tiles.addView(tile("⇄", "Position Floating") { swapSide() }, tileLp())
        tiles.addView(tile("⚙", "Display / DPI") { openSettings(Settings.ACTION_DISPLAY_SETTINGS) }, tileLp())
        body.addView(tiles, LinearLayout.LayoutParams(0, -2, 1f))

        val mid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(8), 0, 0, 0) }
        cpuText = bigNumber(); mid.addView(cpuText)
        mid.addView(small("GHz  CPU"))
        mid.addView(SegBar(this, brightnessLevel()) { setBrightness(it) }, LinearLayout.LayoutParams(dp(38), dp(110)).apply { topMargin = dp(10) })
        mid.addView(small("☀"))
        body.addView(mid, LinearLayout.LayoutParams(dp(70), -2))
        col.addView(body)
        return col
    }

    private fun buildRight(): View {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(8), dp(10), dp(8)) }
        col.addView(TextView(this).apply {
            text = "MIZZX PRIME NEXUS"; textSize = 12f; setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD; letterSpacing = 0.12f; gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(-1, -2))

        val body = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(8), 0, 0) }
        val mid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(0, 0, dp(8), 0) }
        ramText = bigNumber(); mid.addView(ramText)
        mid.addView(small("GB  RAM"))
        mid.addView(modeChip(), LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(8) })
        mid.addView(SegBar(this, volumeLevel()) { setVolume(it) }, LinearLayout.LayoutParams(dp(38), dp(90)).apply { topMargin = dp(10) })
        mid.addView(small("♪"))
        body.addView(mid, LinearLayout.LayoutParams(dp(70), -2))

        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val items = listOf<Triple<String, String, () -> Unit>>(
            Triple("🚀", "Optimize", { optimize() }),
            Triple("▶", "Open Game", { openGame() }),
            Triple("⟳", "Refresh Rate", { openSettings(Settings.ACTION_DISPLAY_SETTINGS); toast("Pilih refresh rate di pengaturan layar") }),
            Triple("■", "Close Game", { closeGame() }),
            Triple("♪", "Mute / Unmute", { toggleMute() }),
            Triple("✕", "Hide HUD", { stopSelf() })
        )
        for (r in 0 until 3) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (c in 0 until 2) {
                val (sym, label, act) = items[r * 2 + c]
                row.addView(tile(sym, label, true, act), tileLp(true))
            }
            grid.addView(row, LinearLayout.LayoutParams(-1, -2))
        }
        body.addView(grid, LinearLayout.LayoutParams(0, -2, 1f))
        col.addView(body)
        return col
    }

    // ---------- komponen UI ----------
    private fun tileLp(horizontal: Boolean = false) = LinearLayout.LayoutParams(if (horizontal) 0 else -1, dp(52), if (horizontal) 1f else 0f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }

    private fun tile(symbol: String, label: String, enabled: Boolean = true, onClick: () -> Unit): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(dp(3), dp(4), dp(3), dp(4)); background = rounded(TILE, Color.TRANSPARENT)
            alpha = if (enabled) 1f else 0.35f
            addView(TextView(context).apply { text = symbol; textSize = 16f; setTextColor(Color.WHITE); gravity = Gravity.CENTER })
            addView(TextView(context).apply { text = label; textSize = 8f; setTextColor(MUTED); gravity = Gravity.CENTER; maxLines = 1 })
            if (enabled) setOnClickListener { onClick() }
        }

    private fun mark(v: View?, on: Boolean) { v?.background = rounded(TILE, if (on) RED else Color.TRANSPARENT) }

    private fun roundBtn(symbol: String, onClick: () -> Unit) = TextView(this).apply {
        text = symbol; textSize = 15f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(TILE) }
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { rightMargin = dp(8) }
    }

    private fun bigNumber() = TextView(this).apply {
        text = "--"; textSize = 22f; setTextColor(Color.WHITE); typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
        gravity = Gravity.CENTER
    }

    private fun small(s: String) = TextView(this).apply { text = s; textSize = 9f; setTextColor(RED); gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD }

    private fun modeChip() = TextView(this).apply {
        text = PrimeStore(context).profile.tag.uppercase(Locale.US); textSize = 10f; setTextColor(Color.WHITE)
        gravity = Gravity.CENTER; setPadding(dp(12), dp(5), dp(12), dp(5)); background = rounded(Color.argb(120, 90, 10, 10), RED)
        setOnClickListener {
            val st = PrimeStore(context)
            when (st.profile) {
                PrimeProfile.BALANCED -> st.profile = PrimeProfile.GAMING
                PrimeProfile.GAMING -> st.profile = PrimeProfile.BALANCED
                else -> { toast("Profil VVIP diatur dari aplikasi"); return@setOnClickListener }
            }
            text = st.profile.tag.uppercase(Locale.US)
        }
    }

    // ---------- aksi ----------
    private fun refreshReadouts() {
        val mhz = DeviceReader.cpuFreqsMhz().maxOrNull() ?: -1
        val cpu = if (mhz > 0) String.format(Locale.US, "%.2f", mhz / 1000f) else "--"
        val ram = String.format(Locale.US, "%.2f", DeviceReader.stats(this).ramUsedMb / 1024f)
        cpuText?.text = cpu; ramText?.text = ram
        hud?.text = "CPU $cpu GHz  •  RAM $ram GB"
    }

    private fun toggleHud() {
        if (hud != null) { remove(hud); hud = null; mark(infoTile, false); return }
        val h = TextView(this).apply {
            textSize = 9f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(7), dp(4), dp(7), dp(4)); background = rounded(Color.argb(160, 8, 8, 10), Color.TRANSPARENT)
        }
        try { wm.addView(h, lp(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL, false).apply { y = dp(6) }); hud = h } catch (_: Exception) { return }
        mark(infoTile, true); refreshReadouts(); ui.removeCallbacks(tick); ui.post(tick)
    }

    /** Crosshair hanya gambar visual statis di tengah layar. */
    private fun toggleCrosshair() {
        if (crosshair != null) { remove(crosshair); crosshair = null; mark(crossTile, false); return }
        val c = TextView(this).apply { text = CROSS_STYLES[prefs.getInt("xstyle", 0) % CROSS_STYLES.size]; textSize = 26f; setTextColor(RED); gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD }
        try { wm.addView(c, lp(dp(40), dp(40), Gravity.CENTER, false)); crosshair = c } catch (_: Exception) { return }
        mark(crossTile, true)
    }

    /** Ganti bentuk crosshair; langsung terlihat bila crosshair sedang tampil. */
    private fun cycleCrosshairStyle() {
        val next = (prefs.getInt("xstyle", 0) + 1) % CROSS_STYLES.size
        prefs.edit().putInt("xstyle", next).apply()
        (crosshair as? TextView)?.text = CROSS_STYLES[next]
        if (crosshair == null) toast("Bentuk crosshair: ${CROSS_STYLES[next]} (nyalakan Crosshair Assistant)")
    }

    private fun toggleMute() {
        try {
            val am = getSystemService(AUDIO_SERVICE) as AudioManager
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, 0)
            toast(if (am.isStreamMute(AudioManager.STREAM_MUSIC)) "Suara dimatikan" else "Suara dinyalakan")
        } catch (_: Exception) { toast("Mute tidak tersedia") }
    }

    private fun swapSide() {
        prefs.edit().putInt("side", if (prefs.getInt("side", 0) == 0) 1 else 0).apply()
        placeTab()
    }

    private fun optimize() {
        toast("Optimize berjalan...")
        val ctx = applicationContext; val keep = gamePkg
        Thread {
            val msg = try { val st = PrimeStore(ctx); BoostEngine.smartBoost(ctx, st, st.profile, keep, "nexus").message } catch (e: Exception) { "Optimize gagal" }
            ui.post { toast(msg) }
        }.start()
    }

    private fun openGame() {
        val p = gamePkg
        if (p == null || !GameDb.launch(this, p)) toast("Game belum dipilih") else closePanel()
    }

    /** Best-effort: kembali ke Home lalu hentikan proses latar game. */
    private fun closeGame() {
        if (gamePkg == null) return toast("Game belum dipilih")
        closePanel()
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        // Android modern membatasi penghentian paksa proses aplikasi lain. Kembali ke Home
        // adalah tindakan yang dapat dijamin; sistem tetap mengelola proses game di latar.
        ui.postDelayed({ toast("Kembali ke Home. Proses game dikelola Android.") }, 450)
    }

    private fun openOwnApp() {
        packageManager.getLaunchIntentForPackage(packageName)?.let { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    private fun brightnessLevel(): Float = try {
        Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
    } catch (_: Exception) { 0.5f }

    private fun setBrightness(l: Float) {
        if (!Settings.System.canWrite(this)) {
            if (!askedWrite) {
                askedWrite = true; toast("Izinkan 'Ubah pengaturan sistem' untuk kecerahan")
                openSettings(Settings.ACTION_MANAGE_WRITE_SETTINGS, true)
            }
            return
        }
        try {
            Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, (l * 255).toInt().coerceIn(1, 255))
        } catch (_: Exception) { }
    }

    private fun volumeLevel(): Float {
        val am = getSystemService(AUDIO_SERVICE) as AudioManager
        return am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    }

    private fun setVolume(l: Float) {
        val am = getSystemService(AUDIO_SERVICE) as AudioManager
        am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(l * am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)), 0)
    }

    private fun elapsed(): String {
        val s = (System.currentTimeMillis() - startedAt) / 1000
        return String.format(Locale.US, "%02d:%02d", s / 60, s % 60)
    }

    private fun openSettings(action: String, withPkg: Boolean = false) {
        try {
            val i = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (withPkg) i.data = Uri.parse("package:$packageName")
            startActivity(i)
        } catch (_: Exception) { toast("Pengaturan tidak tersedia") }
    }

    private fun rounded(fill: Int, stroke: Int) = GradientDrawable().apply {
        setColor(fill); cornerRadius = dp(8).toFloat(); if (stroke != Color.TRANSPARENT) setStroke(dp(1), stroke)
    }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    private fun remove(v: View?) { if (v != null) try { wm.removeView(v) } catch (_: Exception) { } }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    companion object {
        const val ACTION_STOP = "id.mizzxproject.prime.overlay.STOP"
        const val ACTION_TOGGLE = "id.mizzxproject.prime.overlay.TOGGLE"
        const val EXTRA_PKG = "id.mizzxproject.prime.overlay.PKG"
        const val ACTION_CROSSHAIR = "id.mizzxproject.prime.overlay.CROSSHAIR"
        const val ACTION_CROSS_STYLE = "id.mizzxproject.prime.overlay.CROSS_STYLE"
        const val ACTION_MONITOR = "id.mizzxproject.prime.overlay.MONITOR"
        const val ACTION_SWAP = "id.mizzxproject.prime.overlay.SWAP"
        const val ACTION_MUTE = "id.mizzxproject.prime.overlay.MUTE"
        private val CROSS_STYLES = listOf("+", "✛", "⊕", "◎", "•")
        /** Status HUD untuk halaman utama (satu proses, jadi cukup variabel statis). */
        @Volatile var running = false
        @Volatile var startedAt = 0L
        private const val CHANNEL_ID = "nexus_mode"
        private const val NOTIFICATION_ID = 8301
        private const val TAB_W = 22
        private const val TAB_H = 56
    }
}

/** Bar segmen vertikal ala Blue Magic. Sentuh/geser untuk mengatur nilai 0..1. */
private class SegBar(ctx: Context, var level: Float, val onLevel: (Float) -> Unit) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val d = ctx.resources.displayMetrics.density

    override fun onDraw(c: Canvas) {
        val n = 12; val gap = 3 * d
        val h = (height - gap * (n - 1)) / n
        val on = Math.round(level.coerceIn(0f, 1f) * n)
        for (k in 0 until n) {
            p.color = if (k < on) RED else Color.rgb(48, 52, 54)
            val bottom = height - k * (h + gap)
            c.drawRect(0f, bottom - h, width.toFloat(), bottom, p)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        level = (1f - e.y / height.coerceAtLeast(1)).coerceIn(0f, 1f)
        invalidate(); onLevel(level)
        return true
    }
}
