package id.mizzxproject.prime.core

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo

data class KnownGame(val name: String, val pkg: String)

/** Database game awal + deteksi otomatis lewat kategori aplikasi (Android 8+). */
object GameDb {
    val initial = listOf(
        KnownGame("Roblox", "com.roblox.client"),
        KnownGame("Free Fire", "com.dts.freefireth"),
        KnownGame("Free Fire MAX", "com.dts.freefiremax"),
        KnownGame("Mobile Legends", "com.mobile.legends"),
        KnownGame("PUBG Mobile", "com.tencent.ig")
    )

    fun isKnown(pkg: String) = initial.any { it.pkg == pkg }

    private fun isGameCategory(ctx: Context, pkg: String): Boolean = try {
        ctx.packageManager.getApplicationInfo(pkg, 0).category == ApplicationInfo.CATEGORY_GAME
    } catch (e: Exception) { false }

    /** Semua aplikasi peluncur milik pengguna (tanpa app ini). Blocking. */
    fun allApps(ctx: Context): List<AppItem> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { AppItem(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
            .filter { it.pkg != ctx.packageName }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }
    }

    /** Game terdeteksi otomatis (database + kategori Game). Blocking. */
    fun detected(ctx: Context, apps: List<AppItem>): List<AppItem> =
        apps.filter { isKnown(it.pkg) || isGameCategory(ctx, it.pkg) }

    fun launch(ctx: Context, pkg: String): Boolean {
        val i = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        return try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true } catch (e: Exception) { false }
    }
}
