package id.mizzxproject.prime.ai

enum class AnomalyKind { RAM_SPIKE, TEMP_SPIKE, TEMP_RISE_FAST, DRAIN_FAST }

data class Anomaly(val kind: AnomalyKind, val severity: Int, val detail: String)

/** 3. anomaly_detector: mengenali kondisi tidak normal terhadap baseline dan tren terbaru. */
object AnomalyDetector {
    private const val BASELINE_MIN_N = 20

    fun detect(history: List<Snapshot>, now: Snapshot, baseline: Baseline?): List<Anomaly> {
        val out = mutableListOf<Anomaly>()

        // RAM: absolut tinggi, atau jauh di atas kebiasaan
        val ramAbove = baseline != null && baseline.n >= BASELINE_MIN_N &&
            now.ramPct > baseline.ramMean + 2.5f * baseline.ramStd.coerceAtLeast(3f)
        if (now.ramPct >= 92) {
            out += Anomaly(AnomalyKind.RAM_SPIKE, 3, "RAM sangat penuh (${now.ramPct}%).")
        } else if (now.ramPct >= 80 && ramAbove) {
            out += Anomaly(
                AnomalyKind.RAM_SPIKE, 2,
                "RAM ${now.ramPct}% jauh di atas kebiasaan (rata-rata ${baseline!!.ramMean.toInt()}%)."
            )
        }

        // Suhu: jauh di atas baseline
        if (baseline != null && baseline.n >= BASELINE_MIN_N && now.tempC >= 38f &&
            now.tempC > baseline.tempMean + 3f * baseline.tempStd.coerceAtLeast(1f)
        ) {
            out += Anomaly(
                AnomalyKind.TEMP_SPIKE, 2,
                "Suhu %.1f°C lebih tinggi dari biasanya (%.1f°C).".format(now.tempC, baseline.tempMean)
            )
        }

        // Suhu naik cepat dalam 5 menit terakhir
        val old5 = history.firstOrNull { now.time - it.time in 60_000L..5 * 60_000L }
        if (old5 != null && now.tempC - old5.tempC >= 3f) {
            out += Anomaly(
                AnomalyKind.TEMP_RISE_FAST, 2,
                "Suhu naik %.1f°C dalam %d menit.".format(now.tempC - old5.tempC, (now.time - old5.time) / 60_000L)
            )
        }

        // Baterai terkuras cepat saat tidak mengisi
        if (!now.charging) {
            val old10 = history.firstOrNull { now.time - it.time in 5 * 60_000L..10 * 60_000L && !it.charging }
            if (old10 != null && old10.battPct - now.battPct >= 6) {
                out += Anomaly(
                    AnomalyKind.DRAIN_FAST, 2,
                    "Baterai turun ${old10.battPct - now.battPct}% dalam ${(now.time - old10.time) / 60_000L} menit."
                )
            }
        }
        return out
    }
}
