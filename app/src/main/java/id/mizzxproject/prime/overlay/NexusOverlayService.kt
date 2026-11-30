package id.mizzxproject.prime.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** Minimal edge HUD: small FPS-style badge and a retractable edge tab, not dual side panels. */
class NexusOverlayService : Service() {
    private lateinit var wm: WindowManager
    private var fpsBadge: View? = null
    private var edgeTab: View? = null
    private var quickMenu: View? = null

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return }
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        createChannel()
        startForeground(NOTIFICATION_ID, notification())
        showHud()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopSelf()
            ACTION_TOGGLE -> toggleMenu()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        remove(fpsBadge); remove(edgeTab); remove(quickMenu)
        fpsBadge = null; edgeTab = null; quickMenu = null
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE) else @Suppress("DEPRECATION") stopForeground(true)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(NotificationChannel(CHANNEL_ID, "NEXUS MODE", NotificationManager.IMPORTANCE_LOW))
    }

    private fun notification(): Notification {
        val stop = Intent(this, NexusOverlayService::class.java).setAction(ACTION_STOP)
        val pi = android.app.PendingIntent.getService(this, 91, stop, android.app.PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 23) android.app.PendingIntent.FLAG_IMMUTABLE else 0))
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL_ID) else Notification.Builder(this)
        return b.setSmallIcon(android.R.drawable.ic_menu_view).setContentTitle("MIZZX PRIME NEXUS")
            .setContentText("Gaming edge HUD aktif").setOngoing(true)
            .addAction(Notification.Action.Builder(null, "STOP HUD", pi).build()).build()
    }

    private fun lp(width: Int, height: Int, gravity: Int) = WindowManager.LayoutParams(
        width, height,
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    ).apply { this.gravity = gravity }

    private fun showHud() {
        fpsBadge = TextView(this).apply {
            text = "FPS --"; textSize = 8f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(6), dp(4), dp(6), dp(4)); background = rounded(Color.argb(155, 8, 20, 22), Color.TRANSPARENT)
        }
        edgeTab = TextView(this).apply {
            text = "‹"; textSize = 20f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            background = rounded(Color.argb(210, 155, 35, 47), Color.TRANSPARENT)
            setOnClickListener { toggleMenu() }
        }
        try {
            wm.addView(fpsBadge, lp(-2, -2, Gravity.TOP or Gravity.START).apply { x = dp(7); y = dp(38) })
            wm.addView(edgeTab, lp(dp(18), dp(34), Gravity.START or Gravity.CENTER_VERTICAL).apply { x = 0 })
        } catch (_: Exception) { stopSelf() }
    }

    private fun toggleMenu() {
        if (quickMenu != null) { remove(quickMenu); quickMenu = null; return }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(8), dp(8), dp(8), dp(8))
            background = rounded(Color.argb(235, 8, 20, 22), Color.rgb(22, 151, 158))
        }
        menuAction(panel, "NEXUS") { toast("MIZZX PRIME NEXUS aktif") }
        menuAction(panel, "BOOST") { toast("Buka menu Boost di MIZZX PRIME") }
        menuAction(panel, "DISPLAY") { openSettings("android.settings.DISPLAY_SETTINGS") }
        menuAction(panel, "CLOSE") { toggleMenu() }
        quickMenu = panel
        try { wm.addView(panel, lp(dp(92), -2, Gravity.START or Gravity.CENTER_VERTICAL).apply { x = dp(20) }) }
        catch (_: Exception) { quickMenu = null }
    }

    private fun menuAction(root: LinearLayout, label: String, action: () -> Unit) {
        val item = TextView(this).apply {
            text = label; textSize = 9f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD; setPadding(dp(5), dp(9), dp(5), dp(9))
            setOnClickListener { action() }
        }
        root.addView(item)
    }

    private fun rounded(fill: Int, stroke: Int) = GradientDrawable().apply {
        setColor(fill); cornerRadius = dp(8).toFloat(); if (stroke != Color.TRANSPARENT) setStroke(dp(1), stroke)
    }
    private fun openSettings(action: String) { try { startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) { toast("Pengaturan tidak tersedia") } }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    private fun remove(v: View?) { if (v != null) try { wm.removeView(v) } catch (_: Exception) {} }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    companion object {
        const val ACTION_STOP = "id.mizzxproject.prime.overlay.STOP"
        const val ACTION_TOGGLE = "id.mizzxproject.prime.overlay.TOGGLE"
        private const val CHANNEL_ID = "nexus_mode"
        private const val NOTIFICATION_ID = 8301
    }
}
