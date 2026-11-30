package id.mizzxproject.prime.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import id.mizzxproject.prime.MainActivity
import id.mizzxproject.prime.R

object Notifier {
    private const val CH_STATUS = "prime_status"
    private const val CH_ALERT = "prime_alert"

    private fun nm(ctx: Context) = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private fun openApp(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
    )

    /** Notifikasi foreground service (senyap). */
    fun status(ctx: Context, text: String): Notification {
        nm(ctx).createNotificationChannel(
            NotificationChannel(CH_STATUS, "MIZZX PRIME", NotificationManager.IMPORTANCE_LOW)
        )
        return Notification.Builder(ctx, CH_STATUS)
            .setContentTitle("MIZZX PRIME")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_stat_prime)
            .setContentIntent(openApp(ctx))
            .setOngoing(true)
            .build()
    }

    fun alert(ctx: Context, id: Int, title: String, text: String) {
        val m = nm(ctx)
        m.createNotificationChannel(NotificationChannel(CH_ALERT, "Peringatan PRIME", NotificationManager.IMPORTANCE_HIGH))
        m.notify(
            id,
            Notification.Builder(ctx, CH_ALERT)
                .setContentTitle(title).setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                .setSmallIcon(R.drawable.ic_stat_prime)
                .setContentIntent(openApp(ctx)).setAutoCancel(true).build()
        )
    }
}
