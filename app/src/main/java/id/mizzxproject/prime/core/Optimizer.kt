package id.mizzxproject.prime.core

import android.app.ActivityManager
import android.content.Context
import android.content.pm.ApplicationInfo
import java.io.File

data class BoostReport(
    val ran: Boolean, val mode: PerfMode, val requested: Int, val freedMb: Int, val cacheKb: Long, val message: String
)

/**
 * Optimizer: Smart Boost + Cache Management, dengan Thermal Guard.
 * Catatan jujur: killBackgroundProcesses bersifat best-effort. Sistem boleh menghidupkan proses itu lagi,
 * jadi hasilnya berbeda-beda per HP. Cache yang dibersihkan hanya milik app ini (batasan Android).
 */
object Optimizer {
    private const val BALANCED_RAM_TRIGGER = 70
    private const val BALANCED_MAX_APPS = 5
    private const val GAMING_MAX_APPS = 30

    private fun isSystem(ctx: Context, pkg: String): Boolean = try {
        ctx.packageManager.getApplicationInfo(pkg, 0).flags and ApplicationInfo.FLAG_SYSTEM != 0
    } catch (e: Exception) { true }

    private fun dirSize(f: File?): Long {
        if (f == null || !f.exists()) return 0L
        if (f.isFile) return f.length()
        return f.listFiles()?.sumOf { dirSize(it) } ?: 0L
    }

    private fun clearOwnCache(ctx: Context): Long {
        val before = (dirSize(ctx.cacheDir) + dirSize(ctx.externalCacheDir)) / 1024
        try { ctx.cacheDir.listFiles()?.forEach { it.deleteRecursively() } } catch (_: Exception) { }
        try { ctx.externalCacheDir?.listFiles()?.forEach { it.deleteRecursively() } } catch (_: Exception) { }
        val after = (dirSize(ctx.cacheDir) + dirSize(ctx.externalCacheDir)) / 1024
        return (before - after).coerceAtLeast(0L)
    }

    /** BLOCKING: panggil dari thread background. [keepPkg] = game yang tidak boleh disentuh. */
    fun boost(ctx: Context, store: PrimeStore, requested: PerfMode, keepPkg: String? = null): BoostReport {
        val before = TelemetryReader.read(ctx)

        // Thermal Guard: tolak bila terlalu panas, turunkan mode bila mulai hangat.
        if (before.thermalStatus >= 3 || before.battTempC >= 46f) {
            return BoostReport(
                false, requested, 0, 0, 0L,
                "Thermal Guard: perangkat terlalu panas (${"%.1f".format(before.battTempC)}°C). Boost ditunda, biarkan dingin dulu."
            )
        }
        var mode = requested
        if (mode == PerfMode.EXTREME && (before.thermalStatus >= 2 || before.battTempC >= 43f)) mode = PerfMode.GAMING
        if (mode == PerfMode.GAMING && before.battTempC >= 44.5f) mode = PerfMode.BALANCED

        val cacheKb = clearOwnCache(ctx)
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val limit = when (mode) {
            PerfMode.BALANCED -> if (before.ramPct >= BALANCED_RAM_TRIGGER) BALANCED_MAX_APPS else 0
            PerfMode.GAMING -> GAMING_MAX_APPS
            PerfMode.EXTREME -> Int.MAX_VALUE
        }
        var asked = 0
        for (app in GameDb.allApps(ctx)) {
            if (asked >= limit) break
            if (app.pkg == keepPkg || isSystem(ctx, app.pkg)) continue
            try { am.killBackgroundProcesses(app.pkg); asked++ } catch (_: Exception) { }
        }
        if (asked > 0) {
            try { Thread.sleep(800) } catch (_: InterruptedException) { }
        }
        val after = TelemetryReader.read(ctx)
        val freed = maxOf(0L, before.ramUsedMb - after.ramUsedMb).toInt()
        store.addBoost(freed)

        val note = if (mode != requested) " (${requested.label} diturunkan ke ${mode.label} oleh Thermal Guard)" else ""
        return BoostReport(
            true, mode, asked, freed, cacheKb,
            "${mode.label}: $asked app diminta berhenti, RAM bebas $freed MB, cache $cacheKb KB.$note"
        )
    }
}
