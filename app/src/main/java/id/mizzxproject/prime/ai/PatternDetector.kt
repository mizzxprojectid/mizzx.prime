package id.mizzxproject.prime.ai

import id.mizzxproject.prime.core.GameSession

data class Pattern(
    /** Jam (0-23) yang sering dipakai bermain. Kosong bila data belum cukup. */
    val peakHours: List<Int>,
    val topGamePkg: String?,
    val avgSessionMin: Int,
    val sessionCount: Int,
    val gamingLikelyNow: Boolean
)

/** 2. pattern_detector: mengenali pola penggunaan dari riwayat sesi game. */
object PatternDetector {
    private const val MIN_SESSIONS = 3

    fun detect(sessions: List<GameSession>, nowHour: Int): Pattern {
        if (sessions.isEmpty()) return Pattern(emptyList(), null, 0, 0, false)
        val weight = DoubleArray(24)
        sessions.forEach { s ->
            val h = java.util.Calendar.getInstance().apply { timeInMillis = s.start }
                .get(java.util.Calendar.HOUR_OF_DAY)
            weight[h] += s.durSec.toDouble()
        }
        val peak = if (sessions.size >= MIN_SESSIONS) {
            val max = weight.maxOrNull() ?: 0.0
            if (max <= 0.0) emptyList() else (0..23).filter { weight[it] >= max * 0.6 }
        } else emptyList()
        val top = sessions.groupBy { it.pkg }.maxByOrNull { (_, v) -> v.sumOf { it.durSec } }?.key
        val avg = sessions.sumOf { it.durSec } / sessions.size / 60
        val near = peak.any { it == nowHour || it == (nowHour + 1) % 24 || it == (nowHour + 23) % 24 }
        return Pattern(peak, top, avg, sessions.size, near)
    }
}
