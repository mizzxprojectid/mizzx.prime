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
 * Sumber data Android resmi:
 * ActivityManager.MemoryInfo, BatteryManager, PowerManager (thermal status), DisplayManager.
 * Suhu CPU/GPU ada di thermal.ThermalReader.
 */
object DeviceReader {

    fun stats(ctx: Context): Stats {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val sf = StatFs(Environment.getDataDirectory().path)
        val gb = 1_073_741_824f
        val b = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = b?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
        val scale = b?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val st = b?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val health = when (b?.getIntExtra(BatteryManager.EXTRA_HEALTH, 0)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Baik"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Terlalu panas"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Rusak"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Tegangan berlebih"
            BatteryManager.BATTERY_HEALTH_COLD -> "Dingin"
            else -> "Tidak diketahui"
        }
        val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val cur = Math.abs(bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)) / 1000
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
        val thermal = if (Build.VERSION.SDK_INT >= 29) pm.currentThermalStatus else -1
        return Stats(
            ramTotalMb = mi.totalMem / 1_048_576,
            ramAvailMb = mi.availMem / 1_048_576,
            ramUsedMb = (mi.totalMem - mi.availMem) / 1_048_576,
            lowMemory = mi.lowMemory,
            storUsedGb = (sf.totalBytes - sf.availableBytes) / gb,
            storTotalGb = sf.totalBytes / gb,
            battPct = if (scale > 0) level * 100 / scale else level,
            battTempC = (b?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f,
            charging = st == BatteryManager.BATTERY_STATUS_CHARGING ||
                st == BatteryManager.BATTERY_STATUS_FULL,
            voltageMv = b?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0,
            currentMa = cur,
            health = health,
            tech = b?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY) ?: "-",
            thermalStatus = thermal
        )
    }

    fun deviceName(): String = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"

    fun androidVersion(): String = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"

    fun chipset(): String = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else Build.HARDWARE

    /** Frekuensi tiap core (MHz). -1 jika tidak bisa dibaca / core nonaktif. */
    fun cpuFreqsMhz(): List<Int> {
        val n = Runtime.getRuntime().availableProcessors()
        return (0 until n).map { i ->
            try {
                File("/sys/devices/system/cpu/cpu$i/cpufreq/scaling_cur_freq")
                    .readText().trim().toInt() / 1000
            } catch (e: Exception) { -1 }
        }
    }

    private fun defaultDisplay(ctx: Context): Display? =
        (ctx.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager).getDisplay(Display.DEFAULT_DISPLAY)

    fun refreshRate(ctx: Context): Int = defaultDisplay(ctx)?.let { Math.round(it.refreshRate) } ?: 0

    fun display(ctx: Context): DisplayInfo {
        val d = defaultDisplay(ctx)
        val modes = d?.supportedModes?.toList().orEmpty()
        val mode = d?.mode
        return DisplayInfo(
            refreshHz = d?.let { Math.round(it.refreshRate) } ?: 0,
            rates = modes.map { Math.round(it.refreshRate) }.distinct().sorted(),
            widthPx = mode?.physicalWidth ?: 0,
            heightPx = mode?.physicalHeight ?: 0,
            densityDpi = ctx.resources.displayMetrics.densityDpi,
            hdr = d?.isHdr ?: false,
            wideColor = d?.isWideColorGamut ?: false,
            modes = modes.map { "${it.physicalWidth}x${it.physicalHeight} @ ${Math.round(it.refreshRate)} Hz" }
                .distinct()
        )
    }

    /** Aplikasi peluncur milik pengguna (tanpa app ini). */
    fun installedApps(ctx: Context): List<AppItem> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { AppItem(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
            .filter { it.pkg != ctx.packageName }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }
    }
}
