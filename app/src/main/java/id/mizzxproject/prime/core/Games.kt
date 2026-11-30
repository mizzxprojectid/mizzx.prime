package id.mizzxproject.prime.core

import android.content.Context
import android.content.Intent

data class KnownGame(val name: String, val pkg: String)

/** Database game awal. Game lain bisa ditambahkan pengguna dari daftar aplikasi. */
object GameDb {
    val initial = listOf(
        KnownGame("Roblox", "com.roblox.client"),
        KnownGame("Free Fire", "com.dts.freefireth"),
        KnownGame("Free Fire MAX", "com.dts.freefiremax"),
        KnownGame("Mobile Legends", "com.mobile.legends"),
        KnownGame("PUBG Mobile", "com.tencent.ig")
    )

    fun isKnown(pkg: String) = initial.any { it.pkg == pkg }

    fun isGame(store: PrimeStore, pkg: String) = isKnown(pkg) || pkg in store.games

    /** Game dari database yang terpasang di HP ini. */
    fun installed(ctx: Context): List<AppItem> {
        val pm = ctx.packageManager
        return initial.mapNotNull { g ->
            try {
                pm.getApplicationInfo(g.pkg, 0)
                AppItem(g.name, g.pkg)
            } catch (e: Exception) { null }
        }
    }

    fun launch(ctx: Context, pkg: String): Boolean {
        val i = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        return try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true } catch (e: Exception) { false }
    }
}
