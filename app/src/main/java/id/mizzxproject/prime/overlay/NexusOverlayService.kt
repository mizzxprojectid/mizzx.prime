package id.mizzxproject.prime.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.app.ActivityManager
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.WindowManager.LayoutParams
import java.io.File

/**
 * MIZZX PRIME NEXUS HUD.
 * Floating game panel using Android's user-approved overlay permission.
 * FPS is intentionally marked unavailable: Android does not expose another app's
 * real frame rate to ordinary third-party apps.
 */
class NexusOverlayService : Service() {
    private lateinit var wm: WindowManager
    private var bubble: View? = null
    private var panel: View? = null
    private var crosshair: View? = null
    private var expanded = false
    private var crosshairOn = false
    private val handler = Handler(Looper.getMainLooper())
    private var statsView: TextView? = null

    private val updater = object : Runnable {
        override fun run() {
            statsView?.text = statsText()
            handler.postDelayed(this, 2000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        createChannel()
        startForeground(NOTIFICATION_ID, notification())
        showBubble()
        handler.post(updater)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) stopSelf()
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(updater)
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE) else @Suppress("DEPRECATION") stopForeground(true)
        remove(panel); remove(bubble); remove(crosshair)
        panel = null; bubble = null; crosshair = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL_ID, "NEXUS HUD", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    private fun notification(): Notification {
        val stop = Intent(this, NexusOverlayService::class.java).setAction(ACTION_STOP)
        val pending = android.app.PendingIntent.getService(
            this, 9, stop,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 23) android.app.PendingIntent.FLAG_IMMUTABLE else 0)
        )
        val builder = if (Build.VERSION.SDK_INT >= 26)
            Notification.Builder(this, CHANNEL_ID) else Notification.Builder(this)
        return builder.setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("MIZZX PRIME NEXUS")
            .setContentText("Gaming HUD sedang aktif")
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Matikan HUD", pending).build())
            .build()
    }

    private fun params(width: Int, height: Int, gravity: Int = Gravity.TOP or Gravity.START): LayoutParams {
        return LayoutParams(
            width, height,
            if (Build.VERSION.SDK_INT >= 26) LayoutParams.TYPE_APPLICATION_OVERLAY else LayoutParams.TYPE_PHONE,
            LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { this.gravity = gravity }
    }

    private fun bg(color: Int, radius: Float): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = radius }

    private fun label(text: String, size: Float, color: Int = Color.WHITE): TextView =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }

    private fun showBubble() {
        if (bubble != null) return
        val b = TextView(this).apply {
            text = "N"
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            background = bg(Color.rgb(190, 12, 48), 100f)
            elevation = 12f
            setOnClickListener { togglePanel() }
        }
        var sx = 0; var sy = 0; var wx = 0; var wy = 0
        b.setOnTouchListener { v, event ->
            val lp = b.layoutParams as LayoutParams
            when (event.action) {
                MotionEvent.ACTION_DOWN -> { sx = event.rawX.toInt(); sy = event.rawY.toInt(); wx = lp.x; wy = lp.y; true }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = wx + event.rawX.toInt() - sx
                    lp.y = wy + event.rawY.toInt() - sy
                    try { wm.updateViewLayout(b, lp) } catch (_: Exception) {}
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (kotlin.math.abs(event.rawX.toInt() - sx) < 8 &&
                        kotlin.math.abs(event.rawY.toInt() - sy) < 8) togglePanel()
                    true
                }
                else -> true
            }
        }
        bubble = b
        try { wm.addView(b, params(dp(48), dp(48)).apply { x = dp(8); y = dp(180) }) }
        catch (_: Exception) { bubble = null; stopSelf() }
    }

    private fun togglePanel() {
        if (expanded) { remove(panel); panel = null; expanded = false; return }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = bg(Color.argb(238, 9, 13, 20), dp(18).toFloat())
            elevation = 18f
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(label("MIZZX PRIME  /  NEXUS", 13f, Color.rgb(255, 65, 95)),
            LinearLayout.LayoutParams(0, -2, 1f))
        val close = button("×") { togglePanel() }
        header.addView(close, LinearLayout.LayoutParams(dp(36), dp(34)))
        root.addView(header)
        root.addView(divider())
        statsView = label(statsText(), 12f, Color.rgb(224, 231, 242)).apply {
            setPadding(0, dp(8), 0, dp(8))
            typeface = Typeface.MONOSPACE
        }
        root.addView(statsView)
        root.addView(button("CROSSHAIR  •  ${if (crosshairOn) "ON" else "OFF"}") {
            toggleCrosshair()
            togglePanel()
            togglePanel()
        })
        root.addView(button("SEMBUNYIKAN PANEL") { togglePanel() })
        root.addView(label("FPS: tidak tersedia via API Android standar", 9f, Color.LTGRAY).apply {
            setPadding(0, dp(8), 0, 0)
        })
        panel = root
        try {
            wm.addView(root, params(dp(260), LayoutParams.WRAP_CONTENT).apply {
                x = dp(12); y = dp(240)
            })
            expanded = true
        } catch (_: Exception) { panel = null }
    }

    private fun button(text: String, action: () -> Unit): Button =
        Button(this).apply {
            this.text = text
            textSize = 10f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = bg(Color.rgb(37, 43, 55), dp(12).toFloat())
            setOnClickListener { action() }
        }

    private fun divider(): View = View(this).apply {
        setBackgroundColor(Color.rgb(190, 12, 48))
        layoutParams = LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(8); bottomMargin = dp(6) }
    }

    private fun toggleCrosshair() {
        if (crosshairOn) {
            remove(crosshair); crosshair = null; crosshairOn = false
            return
        }
        val mark = TextView(this).apply {
            text = "＋"
            textSize = 30f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(255, 70, 90))
            setShadowLayer(5f, 0f, 0f, Color.BLACK)
        }
        val p = params(dp(48), dp(48), Gravity.CENTER).apply {
            flags = LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCHABLE or
                LayoutParams.FLAG_LAYOUT_IN_SCREEN
        }
        try { wm.addView(mark, p); crosshair = mark; crosshairOn = true }
        catch (_: Exception) { crosshairOn = false }
    }

    private fun statsText(): String {
        val am = getSystemService(ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val used = ((mi.totalMem - mi.availMem).coerceAtLeast(0) / (1024L * 1024L))
        val total = mi.totalMem / (1024L * 1024L)
        val freq = readCpuFreq()
        return "CPU MAX  ${freq}\nRAM       ${used} / ${total} MB\nFPS       --"
    }

    private fun readCpuFreq(): String {
        return try {
            val khz = File("/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq").readText().trim().toLong()
            "%.2f GHz".format(khz / 1_000_000.0)
        } catch (_: Exception) { "N/A" }
    }

    private fun remove(v: View?) {
        if (v != null) try { wm.removeView(v) } catch (_: Exception) {}
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    companion object {
        const val ACTION_STOP = "id.mizzxproject.prime.overlay.STOP"
        private const val CHANNEL_ID = "nexus_hud"
        private const val NOTIFICATION_ID = 8301
    }
}
