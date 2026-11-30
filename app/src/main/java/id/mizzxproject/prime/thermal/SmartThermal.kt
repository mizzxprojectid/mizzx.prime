package id.mizzxproject.prime.thermal

import android.content.Context
import id.mizzxproject.prime.core.DeviceReader
import id.mizzxproject.prime.core.PrimeProfile
import id.mizzxproject.prime.core.PrimeStore

enum class ThermalLevel(val label: String, val rank: Int) {
    NORMAL("Normal", 0),
    RISING("Suhu meningkat", 1),
    WARNING("Thermal warning", 2),
    CRITICAL("Thermal critical", 3)
}

data class ThermalReading(
    val level: ThermalLevel,
    val battTempC: Float,
    val cpuC: Float?,
    val gpuC: Float?,
    val skinC: Float?,
    /** PowerManager.THERMAL_STATUS_*; -1 = tidak tersedia. */
    val systemStatus: Int,
    val source: String,
    val reason: String
)

/**
 * SMART THERMAL: gabungan beberapa sinyal suhu menjadi satu level.
 * Sinyal: status thermal sistem (PowerManager), suhu baterai, suhu CPU/GPU bila tersedia.
 * Ada histeresis 2°C agar level tidak naik-turun cepat.
 */
object SmartThermal {
    private const val HYST = 2f
    private val lock = Any()
    private var held = ThermalLevel.NORMAL

    fun systemLabel(status: Int): String = when (status) {
        -1 -> "Tidak tersedia"
        0 -> "None"
        1 -> "Light"
        2 -> "Moderate"
        3 -> "Severe"
        4 -> "Critical"
        5 -> "Emergency"
        else -> "Shutdown"
    }

    private fun rank(v: Float?, rising: Float, warning: Float, critical: Float, margin: Float): Int {
        if (v == null) return 0
        return when {
            v >= critical - margin -> 3
            v >= warning - margin -> 2
            v >= rising - margin -> 1
            else -> 0
        }
    }

    private fun systemRank(s: Int): Int = when {
        s <= 0 -> 0
        s == 1 -> 1
        s <= 3 -> 2
        else -> 3
    }

    private fun levelFor(
        batt: Float, cpu: Float?, gpu: Float?, sys: Int, warn: Int, margin: Float
    ): ThermalLevel {
        val w = warn.toFloat()
        val r = maxOf(
            rank(batt, w - 3f, w, w + 4f, margin),
            rank(cpu, 70f, 80f, 90f, margin),
            rank(gpu, 70f, 80f, 90f, margin),
            systemRank(sys)   // status sistem tidak pakai histeresis (sudah di-debounce OS)
        )
        return ThermalLevel.values().first { it.rank == r }
    }

    /** Blocking ringan (baca sysfs). Panggil dari thread background. */
    fun read(ctx: Context, store: PrimeStore): ThermalReading {
        val st = DeviceReader.stats(ctx)
        val temps = ThermalReader.read(ctx)
        val warn = store.alertTemp
        val raw = levelFor(st.battTempC, temps.cpuC, temps.gpuC, st.thermalStatus, warn, 0f)
        val level = synchronized(lock) {
            if (raw.rank < held.rank) {
                val still = levelFor(st.battTempC, temps.cpuC, temps.gpuC, st.thermalStatus, warn, HYST)
                if (still.rank < held.rank) held = still
            } else {
                held = raw
            }
            held
        }
        val reason = buildString {
            append("Baterai %.1f°C".format(st.battTempC))
            temps.cpuC?.let { append(" · CPU %.0f°C".format(it)) }
            temps.gpuC?.let { append(" · GPU %.0f°C".format(it)) }
            if (st.thermalStatus >= 0) append(" · Sistem ${systemLabel(st.thermalStatus)}")
        }
        return ThermalReading(
            level, st.battTempC, temps.cpuC, temps.gpuC, temps.skinC,
            st.thermalStatus, temps.source, reason
        )
    }

    /** Adaptive performance: turunkan mode yang diminta sesuai level suhu. */
    fun adaptiveProfile(requested: PrimeProfile, level: ThermalLevel): PrimeProfile = when (level) {
        ThermalLevel.NORMAL -> requested
        ThermalLevel.RISING ->
            if (requested == PrimeProfile.EXTREME) PrimeProfile.GAMING else requested
        ThermalLevel.WARNING, ThermalLevel.CRITICAL -> PrimeProfile.BALANCED
    }
}
