package id.mizzxproject.prime.core

data class AppItem(val label: String, val pkg: String)

data class Stats(
    val ramTotalMb: Long, val ramAvailMb: Long, val ramUsedMb: Long, val lowMemory: Boolean,
    val storUsedGb: Float, val storTotalGb: Float,
    val battPct: Int, val battTempC: Float, val charging: Boolean,
    val voltageMv: Int, val currentMa: Int, val health: String, val tech: String,
    /** PowerManager.THERMAL_STATUS_* (0..6), atau -1 bila tidak tersedia (Android < 10). */
    val thermalStatus: Int
) {
    val ramPct: Int get() = (ramUsedMb * 100 / ramTotalMb.coerceAtLeast(1)).toInt()
}

data class DisplayInfo(
    val refreshHz: Int, val rates: List<Int>, val widthPx: Int, val heightPx: Int,
    val densityDpi: Int, val hdr: Boolean, val wideColor: Boolean, val modes: List<String>
)

/** Satu sesi bermain, termasuk kondisi perangkat sebelum dan sesudah. */
data class GameSession(
    val pkg: String, val start: Long, val durSec: Int, val avgTemp: Float, val battUsed: Int,
    val peakTemp: Float = 0f, val ramBefore: Int = 0, val ramAfter: Int = 0,
    val tempBefore: Float = 0f, val tempAfter: Float = 0f, val profile: String = ""
)

/** Tiga mode performa PRIME. [level] dipakai untuk membandingkan intensitas. */
enum class PrimeProfile(val label: String, val tag: String, val desc: String, val level: Int) {
    BALANCED("BALANCED MODE", "Daily", "Penggunaan harian dengan optimasi ringan.", 1),
    GAMING("GAMING MODE", "Gaming", "Prioritas pada pengalaman bermain game.", 2),
    EXTREME("PRIME EXTREME VVIP", "VVIP", "Optimasi adaptif dengan pengawasan suhu dan RAM.", 3);

    companion object {
        fun from(name: String?): PrimeProfile =
            values().firstOrNull { it.name == name } ?: BALANCED

        fun ofLevel(level: Int): PrimeProfile =
            values().firstOrNull { it.level == level.coerceIn(1, 3) } ?: BALANCED
    }
}
