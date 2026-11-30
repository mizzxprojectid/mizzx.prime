package id.mizzxproject.prime.ai

import android.content.Context
import id.mizzxproject.prime.core.GameSession
import id.mizzxproject.prime.core.PrimeProfile
import id.mizzxproject.prime.thermal.ThermalLevel

/**
 * 5. learning_evaluator: menilai apakah optimasi/rekomendasi benar-benar membantu.
 * - Boost: dibandingkan ~1 menit kemudian (RAM turun >= 2 poin dan suhu tidak naik > 1.5°C).
 * - Sesi game: berhasil bila suhu puncak tetap di bawah batas peringatan.
 */
object LearningEvaluator {
    private const val EVAL_AFTER_MS = 60_000L
    private const val EXPIRE_MS = 30 * 60_000L

    private fun p(ctx: Context) =
        ctx.applicationContext.getSharedPreferences("prime_ai", Context.MODE_PRIVATE)

    fun begin(ctx: Context, profile: PrimeProfile, before: Snapshot) {
        p(ctx).edit()
            .putLong("ev_t", before.time)
            .putString("ev_p", profile.name)
            .putInt("ev_ram", before.ramPct)
            .putFloat("ev_temp", before.tempC)
            .apply()
    }

    /** Dipanggil tiap snapshot baru. Mengembalikan ringkasan evaluasi bila baru saja dinilai. */
    @Synchronized
    fun onSnapshot(ctx: Context, now: Snapshot): String? {
        val sp = p(ctx)
        val t = sp.getLong("ev_t", 0L)
        if (t == 0L) return null
        val age = now.time - t
        if (age > EXPIRE_MS) { sp.edit().remove("ev_t").apply(); return null }
        if (age < EVAL_AFTER_MS) return null

        val prof = PrimeProfile.from(sp.getString("ev_p", null))
        val ramGain = sp.getInt("ev_ram", now.ramPct) - now.ramPct
        val tempDelta = now.tempC - sp.getFloat("ev_temp", now.tempC)
        val ok = ramGain >= 2 && tempDelta <= 1.5f
        sp.edit().remove("ev_t").apply()
        LearningEngine.recordOutcome(ctx, prof, ok)

        val msg = "Evaluasi ${prof.tag}: RAM ${if (ramGain >= 0) "-" else "+"}${Math.abs(ramGain)} poin, " +
            "suhu ${"%+.1f".format(tempDelta)}°C, ${if (ok) "efektif" else "kurang efektif"}."
        DecisionLogger.log(ctx, "evaluator", prof, now.thermal, msg)
        return msg
    }

    fun evaluateSession(ctx: Context, s: GameSession, warnTemp: Int) {
        if (s.profile.isBlank()) return
        val prof = PrimeProfile.from(s.profile)
        val ok = s.peakTemp > 0f && s.peakTemp < warnTemp
        LearningEngine.recordOutcome(ctx, prof, ok)
        DecisionLogger.log(
            ctx, "evaluator", prof, ThermalLevel.NORMAL,
            "Evaluasi sesi ${prof.tag}: suhu puncak %.1f°C, %s.".format(
                s.peakTemp, if (ok) "terkendali" else "melewati batas peringatan"
            )
        )
    }
}
