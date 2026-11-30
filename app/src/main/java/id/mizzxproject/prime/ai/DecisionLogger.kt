package id.mizzxproject.prime.ai

import android.content.Context
import id.mizzxproject.prime.core.PrimeProfile
import id.mizzxproject.prime.thermal.ThermalLevel

data class Decision(
    val time: Long, val source: String, val profile: PrimeProfile,
    val thermal: ThermalLevel, val reason: String
)

/** 7. decision_logger: menyimpan alasan setiap keputusan (maks 100 terakhir, lokal). */
object DecisionLogger {
    private const val KEY = "decisions"
    private const val MAX = 100

    private fun p(ctx: Context) =
        ctx.applicationContext.getSharedPreferences("prime_ai", Context.MODE_PRIVATE)

    private fun clean(s: String) = s.replace('|', '/').replace('\n', ' ').take(240)

    @Synchronized
    fun log(ctx: Context, source: String, profile: PrimeProfile, thermal: ThermalLevel, reason: String) {
        val sp = p(ctx)
        val line = "${System.currentTimeMillis()}|${clean(source)}|${profile.name}|${thermal.name}|${clean(reason)}"
        val all = (sp.getString(KEY, "") ?: "").lines().filter { it.isNotBlank() } + line
        sp.edit().putString(KEY, all.takeLast(MAX).joinToString("\n")).apply()
    }

    /** Terbaru dulu. */
    fun recent(ctx: Context, n: Int): List<Decision> =
        (p(ctx).getString(KEY, "") ?: "").lines().mapNotNull { l ->
            val f = l.split("|", limit = 5)
            if (f.size != 5) null else try {
                Decision(
                    f[0].toLong(), f[1], PrimeProfile.from(f[2]),
                    ThermalLevel.values().firstOrNull { it.name == f[3] } ?: ThermalLevel.NORMAL, f[4]
                )
            } catch (e: Exception) { null }
        }.takeLast(n).reversed()

    fun count(ctx: Context): Int = recent(ctx, MAX).size

    fun clear(ctx: Context) { p(ctx).edit().remove(KEY).apply() }
}
