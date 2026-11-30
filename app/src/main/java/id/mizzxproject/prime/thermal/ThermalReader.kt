package id.mizzxproject.prime.thermal

import android.content.Context
import id.mizzxproject.prime.shizuku.ShizukuBridge
import java.io.File

/** Suhu komponen dalam °C. null = tidak tersedia di perangkat ini. */
data class Temps(val cpuC: Float?, val gpuC: Float?, val skinC: Float?, val source: String)

/**
 * Membaca suhu CPU/GPU:
 * 1) sysfs /sys/class/thermal (banyak HP membatasinya untuk app biasa),
 * 2) cadangan: `dumpsys thermalservice` lewat Shizuku bila izin sudah diberikan.
 */
object ThermalReader {
    private const val TTL_MS = 4000L
    @Volatile private var cache: Temps? = null
    @Volatile private var cacheAt = 0L

    /** Blocking (baca file/IPC). Panggil dari thread background. */
    fun read(ctx: Context): Temps {
        val now = System.currentTimeMillis()
        cache?.let { if (now - cacheAt < TTL_MS) return it }
        var t = fromSysfs()
        if (t.cpuC == null && t.gpuC == null) {
            fromShizuku(ctx)?.let { t = it }
        }
        cache = t
        cacheAt = now
        return t
    }

    private fun norm(raw: Float): Float = if (raw > 1000f) raw / 1000f else raw
    private fun plausible(v: Float) = v in 10f..130f

    private fun fromSysfs(): Temps {
        var cpu: Float? = null
        var gpu: Float? = null
        var skin: Float? = null
        try {
            File("/sys/class/thermal").listFiles()
                ?.filter { it.name.startsWith("thermal_zone") }
                ?.forEach { z ->
                    try {
                        val type = File(z, "type").readText().trim().lowercase()
                        val v = norm(File(z, "temp").readText().trim().toFloat())
                        if (!plausible(v)) return@forEach
                        when {
                            type.contains("gpu") -> gpu = maxOf(gpu ?: v, v)
                            type.contains("cpu") -> cpu = maxOf(cpu ?: v, v)
                            type.contains("skin") -> skin = maxOf(skin ?: v, v)
                        }
                    } catch (_: Exception) { }
                }
        } catch (_: Exception) { }
        return Temps(cpu, gpu, skin, if (cpu != null || gpu != null) "sysfs" else "none")
    }

    // Contoh baris: Temperature{mValue=36.8, mType=0, mName=cpu0, mStatus=0}
    // mType: 0 CPU, 1 GPU, 3 SKIN
    private val tempRe = Regex("""mValue=(-?[\d.]+),\s*mType=(\d+)""")

    private fun fromShizuku(ctx: Context): Temps? {
        val out = ShizukuBridge.exec(ctx, "dumpsys thermalservice") ?: return null
        if (out.isBlank()) return null
        var cpu: Float? = null
        var gpu: Float? = null
        var skin: Float? = null
        tempRe.findAll(out).forEach { m ->
            val v = m.groupValues[1].toFloatOrNull() ?: return@forEach
            if (!plausible(v)) return@forEach
            when (m.groupValues[2].toInt()) {
                0 -> cpu = maxOf(cpu ?: v, v)
                1 -> gpu = maxOf(gpu ?: v, v)
                3 -> skin = maxOf(skin ?: v, v)
            }
        }
        if (cpu == null && gpu == null && skin == null) return null
        return Temps(cpu, gpu, skin, "shizuku")
    }
}
