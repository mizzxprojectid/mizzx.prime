package id.mizzxproject.prime.ai

import android.content.Context
import id.mizzxproject.prime.core.PrimeProfile
import id.mizzxproject.prime.thermal.ThermalLevel
import kotlin.math.sqrt

data class Baseline(
    val ramMean: Float, val ramStd: Float,
    val tempMean: Float, val tempStd: Float,
    val n: Int
)

/**
 * 4. learning_engine: menyimpan baseline historis (rata-rata berjalan + variansi) untuk dua konteks,
 * "idle" dan "game", serta skor keberhasilan tiap profil. Data hanya disimpan lokal di HP.
 */
object LearningEngine {
    private const val MIN_N = 5
    private const val UPDATE_GAP_MS = 60_000L
    private var lastUpdate = 0L

    private fun p(ctx: Context) =
        ctx.applicationContext.getSharedPreferences("prime_ai", Context.MODE_PRIVATE)

    fun contextKey(s: Snapshot) = if (s.game != null) "game" else "idle"

    @Synchronized
    fun update(ctx: Context, s: Snapshot) {
        if (s.time - lastUpdate < UPDATE_GAP_MS) return
        lastUpdate = s.time
        // jangan belajar dari kondisi panas: baseline harus mewakili kondisi normal
        if (s.thermal.rank >= ThermalLevel.WARNING.rank) return
        val k = contextKey(s)
        val sp = p(ctx)
        val n = sp.getInt("b_${k}_n", 0)
        val a = maxOf(1f / (n + 1), 0.05f)

        fun step(name: String, x: Float, e: android.content.SharedPreferences.Editor) {
            val mean = sp.getFloat("b_${k}_${name}_m", x)
            val v = sp.getFloat("b_${k}_${name}_v", 0f)
            val diff = x - mean
            val incr = a * diff
            e.putFloat("b_${k}_${name}_m", mean + incr)
            e.putFloat("b_${k}_${name}_v", (1f - a) * (v + diff * incr))
        }

        val e = sp.edit()
        step("ram", s.ramPct.toFloat(), e)
        step("temp", s.tempC, e)
        e.putInt("b_${k}_n", n + 1).apply()
    }

    fun baseline(ctx: Context, key: String): Baseline? {
        val sp = p(ctx)
        val n = sp.getInt("b_${key}_n", 0)
        if (n < MIN_N) return null
        return Baseline(
            ramMean = sp.getFloat("b_${key}_ram_m", 0f),
            ramStd = sqrt(sp.getFloat("b_${key}_ram_v", 0f)),
            tempMean = sp.getFloat("b_${key}_temp_m", 0f),
            tempStd = sqrt(sp.getFloat("b_${key}_temp_v", 0f)),
            n = n
        )
    }

    fun baselineCount(ctx: Context, key: String): Int = p(ctx).getInt("b_${key}_n", 0)

    // ---------------------------------------------------------------- skor profil
    /** Pair(skor keberhasilan 0..1, jumlah evaluasi). */
    fun profileScore(ctx: Context, prof: PrimeProfile): Pair<Float, Int> {
        val sp = p(ctx)
        return sp.getFloat("ps_${prof.name}_s", 0.5f) to sp.getInt("ps_${prof.name}_n", 0)
    }

    @Synchronized
    fun recordOutcome(ctx: Context, prof: PrimeProfile, success: Boolean) {
        val sp = p(ctx)
        val n = sp.getInt("ps_${prof.name}_n", 0) + 1
        val s = sp.getFloat("ps_${prof.name}_s", 0.5f)
        val a = maxOf(1f / n, 0.15f)
        val x = if (success) 1f else 0f
        sp.edit().putFloat("ps_${prof.name}_s", s + a * (x - s)).putInt("ps_${prof.name}_n", n).apply()
    }

    fun reset(ctx: Context) { p(ctx).edit().clear().apply() }
}
