package id.mizzxproject.prime.ai

import android.content.Context
import id.mizzxproject.prime.core.DeviceReader
import id.mizzxproject.prime.core.PrimeStore
import id.mizzxproject.prime.thermal.SmartThermal
import id.mizzxproject.prime.thermal.ThermalLevel
import java.util.Calendar

/** Satu potret kondisi perangkat. */
data class Snapshot(
    val time: Long,
    val ramPct: Int,
    /** Suhu baterai (°C), dipakai sebagai acuan baseline karena tersedia di semua HP. */
    val tempC: Float,
    val battPct: Int,
    val charging: Boolean,
    val thermal: ThermalLevel,
    /** Package game yang sedang dimainkan, atau null. */
    val game: String?,
    val hour: Int
)

/**
 * 1. intelligence_engine: mengumpulkan kondisi perangkat.
 * Semua analisis PRIME AI berjalan di perangkat (aturan + statistik sederhana).
 * Tidak ada model ML dan tidak ada data yang dikirim ke server.
 */
object IntelligenceEngine {
    private const val KEEP = 120
    private const val MIN_GAP_MS = 10_000L
    private val recentLock = Any()
    private val buffer = ArrayDeque<Snapshot>()

    /** Blocking ringan. Panggil dari thread background. */
    fun capture(ctx: Context, store: PrimeStore, game: String? = null): Snapshot {
        val st = DeviceReader.stats(ctx)
        val th = SmartThermal.read(ctx, store)
        val now = System.currentTimeMillis()
        val s = Snapshot(
            time = now,
            ramPct = st.ramPct,
            tempC = st.battTempC,
            battPct = st.battPct,
            charging = st.charging,
            thermal = th.level,
            game = game,
            hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        )
        synchronized(recentLock) {
            val last = buffer.lastOrNull()
            if (last == null || now - last.time >= MIN_GAP_MS) {
                buffer.addLast(s)
                while (buffer.size > KEEP) buffer.removeFirst()
            }
        }
        return s
    }

    fun recent(): List<Snapshot> = synchronized(recentLock) { buffer.toList() }
}
