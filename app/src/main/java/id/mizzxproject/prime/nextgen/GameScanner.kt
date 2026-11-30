package id.mizzxproject.prime.nextgen

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import id.mizzxproject.prime.core.GameDb
import id.mizzxproject.prime.core.PrimeStore

/** Satu entri di Game Space. [isGame] = terdeteksi sebagai game (bukan sekadar app launcher). */
data class GameApp(val label: String, val pkg: String, val isGame: Boolean)

/**
 * Deteksi game terpasang tanpa QUERY_ALL_PACKAGES: hanya app yang punya launcher activity
 * (sudah dicakup <queries> di manifest). Sebuah app dianggap game bila salah satu benar:
 *  - kategori ApplicationInfo.CATEGORY_GAME (diisi Play Store / appCategory di manifest app),
 *  - flag FLAG_IS_GAME (app lama, deprecated tetapi masih diisi),
 *  - ada di GameDb bawaan.
 * App lain tetap tampil di tab SEMUA, jadi game dari sumber non-Play Store bisa dipilih manual.
 */
object GameScanner {
    @Suppress("DEPRECATION")
    fun scan(ctx: Context): List<GameApp> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .asSequence()
            .filter { it.activityInfo.packageName != ctx.packageName }
            .distinctBy { it.activityInfo.packageName }
            .map { ri ->
                val pkg = ri.activityInfo.packageName
                val info = ri.activityInfo.applicationInfo
                val game = info.category == ApplicationInfo.CATEGORY_GAME ||
                    (info.flags and ApplicationInfo.FLAG_IS_GAME) != 0 ||
                    GameDb.isKnown(pkg)
                GameApp(ri.loadLabel(pm).toString(), pkg, game)
            }
            .sortedWith(compareBy({ !it.isGame }, { it.label.lowercase() }))
            .toList()
    }
}
