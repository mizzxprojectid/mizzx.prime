package id.mizzxproject.prime.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.ServiceCompat
import id.mizzxproject.prime.R

/** Floating PRIME session panel. Requires the user's explicit overlay permission. */
class PrimeGameOverlayService : Service() {
    private var windowManager: WindowManager? = null
    private var overlay: android.view.View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        val notification = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_prime)
                .setContentTitle("MIZZX PRIME NEXTGEN")
                .setContentText("Panel sesi game aktif")
                .setOngoing(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this).setSmallIcon(R.drawable.ic_stat_prime)
                .setContentTitle("MIZZX PRIME NEXTGEN").setContentText("Panel sesi game aktif").build()
        }
        if (Build.VERSION.SDK_INT >= 34) {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            @Suppress("DEPRECATION")
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { removeOverlay(); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); return START_NOT_STICKY }
            ACTION_SHOW -> {
                val game = intent.getStringExtra(EXTRA_GAME_NAME) ?: "Game session"
                showOverlay(game)
            }
        }
        return START_NOT_STICKY
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "PRIME Game Overlay", NotificationManager.IMPORTANCE_LOW))
        }
    }

    private fun showOverlay(game: String) {
        if (!android.provider.Settings.canDrawOverlays(this)) { stopSelf(); return }
        removeOverlay()
        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), dp(10), dp(13), dp(10))
            background = GradientDrawable().apply {
                setColor(Color.argb(238, 10, 14, 23))
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.rgb(210, 177, 111))
            }
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val brand = TextView(this).apply {
            text = "MIZZX PRIME  ·  NEXTGEN"
            setTextColor(Color.rgb(228, 199, 140)); textSize = 11f; typeface = Typeface.DEFAULT_BOLD
        }
        val close = TextView(this).apply {
            text = "  ×  "; setTextColor(Color.WHITE); textSize = 20f; gravity = Gravity.CENTER
            setOnClickListener { removeOverlay(); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
        }
        header.addView(brand, LinearLayout.LayoutParams(0, dp(30), 1f))
        header.addView(close, LinearLayout.LayoutParams(dp(34), dp(30)))
        root.addView(header)
        val title = TextView(this).apply {
            text = game; setTextColor(Color.WHITE); textSize = 14f; typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(5), 0, dp(2))
        }
        root.addView(title)
        val subtitle = TextView(this).apply {
            text = "GAME SESSION ACTIVE  •  TAP × TO CLOSE"
            setTextColor(Color.LTGRAY); textSize = 9f
        }
        root.addView(subtitle)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(12); y = dp(110)
        }
        try {
            windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
            windowManager?.addView(root, params)
            overlay = root
        } catch (_: Exception) { stopSelf() }
    }

    @Suppress("DEPRECATION")
    private fun overlayWindowType(): Int = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE

    private fun removeOverlay() {
        try { overlay?.let { windowManager?.removeView(it) } } catch (_: Exception) { }
        overlay = null
    }

    override fun onDestroy() { removeOverlay(); super.onDestroy() }

    companion object {
        const val ACTION_SHOW = "id.mizzxproject.prime.action.SHOW_GAME_OVERLAY"
        const val ACTION_STOP = "id.mizzxproject.prime.action.STOP_GAME_OVERLAY"
        const val EXTRA_GAME_NAME = "game_name"
        const val EXTRA_PACKAGE = "game_package"
        private const val CHANNEL = "prime_game_overlay"
        private const val NOTIFICATION_ID = 77
    }
}
