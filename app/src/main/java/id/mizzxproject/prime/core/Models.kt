package id.mizzxproject.prime.core

data class AppItem(val label: String, val pkg: String)

/** Tiga mode optimasi. [level] dipakai untuk membandingkan intensitas. */
enum class PerfMode(val label: String, val desc: String, val level: Int) {
    BALANCED("BALANCED", "Ringan. Hanya membersihkan bila RAM padat.", 1),
    GAMING("GAMING", "Bersihkan proses latar sebelum bermain.", 2),
    EXTREME("EXTREME", "Pembersihan penuh, dijaga Thermal Guard.", 3);

    companion object {
        fun from(name: String?): PerfMode = values().firstOrNull { it.name == name } ?: GAMING
    }
}

/** Satu potret telemetri perangkat. */
data class Telemetry(
    val ramTotalMb: Long, val ramUsedMb: Long, val lowMemory: Boolean,
    val storUsedGb: Float, val storTotalGb: Float,
    val battPct: Int, val battTempC: Float, val charging: Boolean, val currentMa: Int,
    /** PowerManager.THERMAL_STATUS_* (0..6), atau -1 bila tidak tersedia. */
    val thermalStatus: Int,
    val cpuTempC: Float?, val gpuTempC: Float?,
    /** Rata-rata clock core aktif terhadap clock maksimumnya (%). null = tidak terbaca. */
    val cpuClockPct: Int?, val cpuMaxMhz: Int?, val cores: Int,
    val refreshHz: Int, val score: Int
) {
    val ramPct: Int get() = (ramUsedMb * 100 / ramTotalMb.coerceAtLeast(1)).toInt()
    /** Suhu utama untuk tampilan: CPU bila terbaca, selain itu baterai. */
    val mainTempC: Float get() = cpuTempC ?: battTempC
    val mainTempLabel: String get() = if (cpuTempC != null) "CPU TEMP" else "BATT TEMP"
}
