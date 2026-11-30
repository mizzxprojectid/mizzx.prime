package id.mizzxproject.prime.ai

import android.content.Context
import id.mizzxproject.prime.core.GameDb
import id.mizzxproject.prime.core.PrimeProfile
import id.mizzxproject.prime.core.PrimeStore
import id.mizzxproject.prime.thermal.ThermalLevel

data class Recommendation(
    val profile: PrimeProfile,
    /** Keyakinan 30-98. Heuristik, bukan probabilitas statistik. */
    val confidence: Int,
    val reasons: List<String>
)

/** 6. recommendation_engine: memilih profil yang sesuai dari kondisi, pola, anomali, dan hasil evaluasi. */
object RecommendationEngine {

    fun recommend(
        ctx: Context,
        snap: Snapshot,
        extremeAllowed: Boolean,
        pattern: Pattern? = null,
        anomalies: List<Anomaly>? = null
    ): Recommendation {
        val pat = pattern ?: PatternDetector.detect(PrimeStore(ctx).sessions(), snap.hour)
        val key = LearningEngine.contextKey(snap)
        val base = LearningEngine.baseline(ctx, key)
        val an = anomalies ?: AnomalyDetector.detect(IntelligenceEngine.recent(), snap, base)

        var level = 1
        var conf = 65
        val why = mutableListOf<String>()
        val inGame = snap.game != null
        val gameName = snap.game?.let { pkg -> GameDb.initial.firstOrNull { it.pkg == pkg }?.name ?: pkg }

        when {
            snap.thermal.rank >= ThermalLevel.WARNING.rank -> {
                level = 1; conf = 95
                why += "${snap.thermal.label}: perlindungan perangkat diprioritaskan."
            }
            !snap.charging && snap.battPct <= 15 -> {
                level = 1; conf = 85
                why += "Baterai rendah (${snap.battPct}%): optimasi dibuat ringan."
            }
            inGame -> {
                level = 2; conf = 75
                why += "Game terdeteksi: $gameName."
                if (snap.ramPct >= 85 || an.any { it.kind == AnomalyKind.RAM_SPIKE }) {
                    if (snap.thermal == ThermalLevel.NORMAL) {
                        if (extremeAllowed) {
                            level = 3
                            why += "RAM tinggi (${snap.ramPct}%) dan suhu aman: pengawasan adaptif diaktifkan."
                        } else {
                            why += "RAM tinggi (${snap.ramPct}%). PRIME EXTREME VVIP tersedia di paket Experience."
                        }
                    } else {
                        why += "RAM tinggi tetapi suhu meningkat: tetap di Gaming."
                    }
                } else if (snap.thermal == ThermalLevel.RISING) {
                    why += "Suhu meningkat: intensitas dijaga."
                }
            }
            pat.gamingLikelyNow && snap.ramPct >= 70 -> {
                level = 2; conf = 55
                why += "Biasanya kamu bermain sekitar jam ini dan RAM sudah ${snap.ramPct}%."
            }
            else -> {
                level = 1; conf = 70
                why += "Penggunaan harian: optimasi ringan sudah cukup."
            }
        }

        an.forEach { why += "Anomali: ${it.detail}" }
        if (level >= 3 && an.any { it.kind == AnomalyKind.TEMP_SPIKE || it.kind == AnomalyKind.TEMP_RISE_FAST }) {
            level = 2
            why += "Suhu tidak normal: Extreme diturunkan ke Gaming."
        }

        val (score, cnt) = LearningEngine.profileScore(ctx, PrimeProfile.ofLevel(level))
        if (cnt >= 5 && score < 0.35f && level > 1) {
            level -= 1
            conf -= 10
            why += "Profil ini jarang efektif di riwayat evaluasi (${(score * 100).toInt()}% dari $cnt): turun satu level."
        } else if (cnt >= 5 && score >= 0.7f) {
            conf += 10
            why += "Profil ini efektif di riwayat evaluasi (${(score * 100).toInt()}% dari $cnt)."
        }
        if (base != null && base.n >= 50) conf += 5

        return Recommendation(PrimeProfile.ofLevel(level), conf.coerceIn(30, 98), why)
    }
}
