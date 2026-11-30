package id.mizzxproject.prime.overlay

import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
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
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.File
import kotlin.math.abs

/**
 * MIZZX PRIME NEXUS dual-edge HUD.
 * Two independent overlay windows keep the center of the screen touch-through for the game.
 */
class NexusOverlayService : Service() {
    private lateinit var wm: WindowManager
    private var leftPanel: View? = null
    private var rightPanel: View? = null
    private var crosshair: View? = null
    private var crosshairOn = false
    private val handler = Handler(Looper.getMainLooper())
    private var stats: TextView? = null
    private var expanded = true

    private val updater = object : Runnable {
        override fun run() {
            stats?.text = statsText()
            handler.postDelayed(this, 1800)
        }
    }

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return }
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        createChannel()
        startForeground(NOTIFICATION_ID, notification())
        buildPanels()
        handler.post(updater)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopSelf()
            ACTION_TOGGLE -> togglePanels()
            ACTION_CROSSHAIR -> toggleCrosshair()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(updater)
        remove(leftPanel); remove(rightPanel); remove(crosshair)
        leftPanel = null; rightPanel = null; crosshair = null
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE) else @Suppress("DEPRECATION") stopForeground(true)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(NotificationChannel(CHANNEL_ID, "NEXUS MODE", NotificationManager.IMPORTANCE_LOW))
        }
    }

    private fun notification(): Notification {
        val stop = Intent(this, NexusOverlayService::class.java).setAction(ACTION_STOP)
        val pi = android.app.PendingIntent.getService(
            this, 91, stop, android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 23) android.app.PendingIntent.FLAG_IMMUTABLE else 0)
        )
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL_ID) else Notification.Builder(this)
        return b.setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("MIZZX PRIME NEXUS")
            .setContentText("Dual side gaming HUD aktif")
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "STOP HUD", pi).build())
            .build()
    }

    private fun params(width: Int, height: Int, gravity: Int): WindowManager.LayoutParams =
        WindowManager.LayoutParams(
            width, height,
            if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { this.gravity = gravity }

    private fun panelBg(): GradientDrawable = GradientDrawable().apply {
        setColor(Color.argb(235, 7, 12, 19))
        cornerRadius = dp(13).toFloat()
        setStroke(dp(1), Color.rgb(184, 28, 58))
    }

    private fun buildPanels() {
        leftPanel = makePanel(true)
        rightPanel = makePanel(false)
        try {
            wm.addView(leftPanel, params(dp(76), WindowManager.LayoutParams.WRAP_CONTENT, Gravity.START or Gravity.CENTER_VERTICAL).apply {
                x = dp(3); y = dp(0)
            })
            wm.addView(rightPanel, params(dp(76), WindowManager.LayoutParams.WRAP_CONTENT, Gravity.END or Gravity.CENTER_VERTICAL).apply {
                x = dp(3); y = dp(0)
            })
        } catch (_: Exception) { stopSelf() }
    }

    private fun makePanel(left: Boolean): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(5), dp(7), dp(5), dp(7))
            background = panelBg()
        }
        val title = TextView(this).apply {
            text = if (left) "MIZZX" else "NEXUS"
            textSize = 9f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(255, 74, 104))
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(2), 0, dp(7))
        }
        root.addView(title)
        if (left) {
            stats = TextView(this).apply {
                text = statsText(); textSize = 8f; gravity = Gravity.CENTER
                setTextColor(Color.WHITE); typeface = Typeface.MONOSPACE
                setPadding(0, dp(3), 0, dp(6))
            }
            root.addView(stats)
            addAction(root, "BOOST") { toast("Smart Boost tersedia di MIZZX PRIME") }
            addAction(root, "DPI") { openSettings("android.settings.DISPLAY_SETTINGS") }
            addAction(root, "INFO") { toast("CPU/RAM diperbarui otomatis") }
        } else {
            addAction(root, "AIM") { toggleCrosshair() }
            addAction(root, "HZ") { openSettings("android.settings.DISPLAY_SETTINGS") }
            addAction(root, "LIGHT") { openSettings("android.settings.DISPLAY_SETTINGS") }
            addAction(root, "HIDE") { togglePanels() }
        }
        return root
    }

    private fun addAction(root: LinearLayout, text: String, action: () -> Unit) {
        val v = TextView(this).apply {
            this.text = text
            textSize = 8.5f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(2), dp(9), dp(2), dp(9))
            background = GradientDrawable().apply {
                setColor(Color.rgb(27, 39, 53))
                cornerRadius = dp(7).toFloat()
            }
            setOnClickListener { action() }
        }
        val lp = LinearLayout.LayoutParams(-1, -2)
        lp.topMargin = dp(4)
        root.addView(v, lp)
    }

    private fun togglePanels() {
        if (expanded) {
            remove(leftPanel); remove(rightPanel)
            expanded = false
        } else {
            if (leftPanel == null || rightPanel == null) buildPanels()
            expanded = true
        }
    }

    private fun toggleCrosshair() {
        if (crosshair != null) {
            remove(crosshair); crosshair = null; crosshairOn = false
            return
        }
        val mark = TextView(this).apply {
            text = "＋"; textSize = 31f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(255, 50, 85)); setShadowLayer(5f, 0f, 0f, Color.BLACK)
        }
        val p = params(dp(48), dp(48), Gravity.CENTER).apply {
            flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        }
        try { wm.addView(mark, p); crosshair = mark; crosshairOn = true }
        catch (_: Exception) { toast("Overlay crosshair tidak dapat ditampilkan") }
    }

    private fun statsText(): String {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val used = ((mi.totalMem - mi.availMem).coerceAtLeast(0) / (1024L * 1024L))
        val total = mi.totalMem / (1024L * 1024L)
        return "CPU ${readCpu()}\nRAM ${used}/${total}M"
    }

    private fun readCpu(): String = try {
        val khz = File("/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq").readText().trim().toLong()
        "%.1fG".format(khz / 1_000_000.0)
    } catch (_: Exception) { "N/A" }

    private fun openSettings(action: String) {
        try { startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (_: Exception) { toast("Pengaturan tidak tersedia") }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    private fun remove(v: View?) { if (v != null) try { wm.removeView(v) } catch (_: Exception) {} }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    companion object {
        const val ACTION_STOP = "id.mizzxproject.prime.overlay.STOP"
        const val ACTION_TOGGLE = "id.mizzxproject.prime.overlay.TOGGLE"
        const val ACTION_CROSSHAIR = "id.mizzxproject.prime.overlay.CROSSHAIR"
        private const val CHANNEL_ID = "nexus_mode"
        private const val NOTIFICATION_ID = 8301
    }
}
