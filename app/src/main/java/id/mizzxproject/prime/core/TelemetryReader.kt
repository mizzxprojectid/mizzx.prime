package id.mizzxproject.prime.core

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.view.Display
import java.io.File

/**
 * Pembaca telemetri lewat API Android resmi (ActivityManager, BatteryManager, PowerManager,
 * DisplayManager) plus sysfs best-effort untuk suhu dan clock CPU.
 * Banyak HP membatasi sysfs untuk app biasa; bila tidak terbaca nilainya null dan UI menampilkan N/A.
 */
object TelemetryReader {
    private const val TEMP_TTL_MS = 4000L
    @Volatile private var tempCache: Pair<Float?, Float?>? = null
    @Volatile private var tempAt = 0L

    fun deviceName(): String = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
    fun chipset(): String = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else Build.HARDWARE

    fun thermalLabel(status: Int) = when (status) {
        -1 -> "N/A"
        0 -> "COOL"
        1 -> "LIGHT"
        2 -> "MODERATE"
        3 -> "SEVERE"
        4 -> "CRITICAL"
        else -> "EMERGENCY"
    }

    /** Blocking (baca file). Panggil dari thread background. */
    fun read(ctx: Context): Telemetry {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val sf = StatFs(Environment.getDataDirectory().path)
        val gb = 1_073_741_824f
        val b = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = b?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
        val scale = b?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val st = b?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val cur = Math.abs(bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)) / 1000
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
        val thermal = if (Build.VERSION.SDK_INT >= 29) pm.currentThermalStatus else -1

        val ramTotal = mi.totalMem / 1_048_576
        val ramUsed = (mi.totalMem - mi.availMem) / 1_048_576
        val battPct = if (scale > 0) level * 100 / scale else level
        val battTemp = (b?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        val (cpuT, gpuT) = zoneTemps()
        val (clockPct, maxMhz, cores) = cpuClock()

        val ramPct = (ramUsed * 100 / ramTotal.coerceAtLeast(1)).toInt()
        return Telemetry(
            ramTotalMb = ramTotal, ramUsedMb = ramUsed, lowMemory = mi.lowMemory,
            storUsedGb = (sf.totalBytes - sf.availableBytes) / gb, storTotalGb = sf.totalBytes / gb,
            battPct = battPct, battTempC = battTemp,
            charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL,
            currentMa = cur, thermalStatus = thermal,
            cpuTempC = cpuT, gpuTempC = gpuT,
            cpuClockPct = clockPct, cpuMaxMhz = maxMhz, cores = cores,
            refreshHz = refreshRate(ctx),
            score = score(ramPct, battTemp, battPct, thermal)
        )
    }

    /** Skor 0-100: RAM kosong 50%, suhu baterai 35%, level baterai 15%; dibatasi saat thermal tinggi. */
    private fun score(ramPct: Int, battTemp: Float, battPct: Int, thermal: Int): Int {
        val temp = when {
            battTemp <= 34f -> 100
            battTemp >= 45f -> 0
            else -> ((45f - battTemp) / 11f * 100).toInt()
        }
        val raw = ((100 - ramPct).coerceIn(0, 100) * 0.5 + temp * 0.35 + battPct * 0.15).toInt().coerceIn(0, 100)
        return when {
            thermal >= 4 -> minOf(raw, 30)
            thermal >= 3 -> minOf(raw, 50)
            else -> raw
        }
    }

    private fun refreshRate(ctx: Context): Int {
        val d = (ctx.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager).getDisplay(Display.DEFAULT_DISPLAY)
        return d?.let { Math.round(it.refreshRate) } ?: 0
    }

    private fun readLong(path: String): Long? = try { File(path).readText().trim().toLong() } catch (e: Exception) { null }

    /** (persen clock rata-rata, clock tertinggi MHz, jumlah core). */
    private fun cpuClock(): Triple<Int?, Int?, Int> {
        val n = Runtime.getRuntime().availableProcessors()
        var sum = 0.0
        var cnt = 0
        var top = 0L
        for (i in 0 until n) {
            val base = "/sys/devices/system/cpu/cpu$i/cpufreq/"
            val cur = readLong(base + "scaling_cur_freq") ?: continue
            val max = readLong(base + "cpuinfo_max_freq") ?: continue
            if (max <= 0) continue
            sum += cur.toDouble() / max
            cnt++
            if (cur > top) top = cur
        }
        if (cnt == 0) return Triple(null, null, n)
        return Triple((sum / cnt * 100).toInt().coerceIn(0, 100), (top / 1000).toInt(), n)
    }

    private fun norm(raw: Float): Float = if (raw > 1000f) raw / 1000f else raw

    /** (CPU, GPU) dalam °C dari /sys/class/thermal; null bila tidak terbaca. Di-cache 4 detik. */
    private fun zoneTemps(): Pair<Float?, Float?> {
        val now = System.currentTimeMillis()
        tempCache?.let { if (now - tempAt < TEMP_TTL_MS) return it }
        var cpu: Float? = null
        var gpu: Float? = null
        try {
            File("/sys/class/thermal").listFiles()
                ?.filter { it.name.startsWith("thermal_zone") }
                ?.forEach { z ->
                    try {
                        val type = File(z, "type").readText().trim().lowercase()
                        val v = norm(File(z, "temp").readText().trim().toFloat())
                        if (v !in 10f..130f) return@forEach
                        when {
                            type.contains("gpu") -> gpu = maxOf(gpu ?: v, v)
                            type.contains("cpu") -> cpu = maxOf(cpu ?: v, v)
                        }
                    } catch (_: Exception) { }
                }
        } catch (_: Exception) { }
        val r = Pair(cpu, gpu)
        tempCache = r
        tempAt = now
        return r
    }
}
