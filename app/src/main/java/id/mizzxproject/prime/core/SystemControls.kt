package id.mizzxproject.prime.core

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings

/** Kontrol sistem resmi Android. Izin khusus (DND, WRITE_SETTINGS) diberikan pengguna lewat layar Pengaturan. */
object SystemControls {
    private fun open(ctx: Context, i: Intent): Boolean = try {
        ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    } catch (e: Exception) { false }

    // ---- Jangan Ganggu
    private fun nm(ctx: Context) = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    fun dndGranted(ctx: Context) = nm(ctx).isNotificationPolicyAccessGranted
    fun dndOn(ctx: Context) = nm(ctx).currentInterruptionFilter.let {
        it != NotificationManager.INTERRUPTION_FILTER_ALL && it != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
    }
    fun setDnd(ctx: Context, on: Boolean) {
        if (!dndGranted(ctx)) { open(ctx, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)); return }
        try {
            nm(ctx).setInterruptionFilter(
                if (on) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL
            )
        } catch (_: Exception) { }
    }

    // ---- Kecerahan
    fun canWriteSettings(ctx: Context) = Settings.System.canWrite(ctx)
    fun askWriteSettings(ctx: Context) {
        open(ctx, Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${ctx.packageName}")))
    }
    fun brightness(ctx: Context): Int = try {
        Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
    } catch (e: Exception) { 128 }
    fun setBrightness(ctx: Context, v: Int) {
        if (!canWriteSettings(ctx)) return
        try {
            Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, v.coerceIn(1, 255))
        } catch (_: Exception) { }
    }

    // ---- Volume media (tanpa izin)
    private fun am(ctx: Context) = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    fun volumeRatio(ctx: Context): Float {
        val a = am(ctx)
        val max = a.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return a.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
    }
    fun setVolumeRatio(ctx: Context, r: Float) {
        val a = am(ctx)
        val max = a.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        try { a.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(r * max).coerceIn(0, max), 0) } catch (_: Exception) { }
    }

    // ---- Pintasan layar pengaturan
    fun openNetwork(ctx: Context) {
        val i = if (Build.VERSION.SDK_INT >= 29) Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
        else Intent(Settings.ACTION_WIFI_SETTINGS)
        open(ctx, i)
    }
    fun openDisplay(ctx: Context) { open(ctx, Intent(Settings.ACTION_DISPLAY_SETTINGS)) }
    fun openBatterySaver(ctx: Context) { open(ctx, Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)) }
}
