package id.mizzxproject.prime.boost

import android.app.ActivityManager
import android.content.Context
import android.content.pm.ApplicationInfo
import id.mizzxproject.prime.ai.DecisionLogger
import id.mizzxproject.prime.ai.IntelligenceEngine
import id.mizzxproject.prime.ai.LearningEvaluator
import id.mizzxproject.prime.core.DeviceReader
import id.mizzxproject.prime.core.PrimeProfile
import id.mizzxproject.prime.core.PrimeStore
import id.mizzxproject.prime.thermal.GuardDecision
import id.mizzxproject.prime.thermal.SmartThermal
import id.mizzxproject.prime.thermal.ThermalGuard

data class BoostResult(
    val executed: Boolean,
    val profile: PrimeProfile,
    val killed: Int,
    val freedMb: Int,
    val cacheKb: Long,
    val message: String,
    val guard: GuardDecision
)

/**
 * PRIME BOOST ENGINE: Smart Boost, Cache Management, Profile Manager.
 * Semua optimasi dibatasi izin Android biasa dan melewati Thermal Guard.
 * Catatan jujur: killBackgroundProcesses bersifat best-effort. Sistem boleh menghidupkan
 * proses itu lagi, jadi hasilnya berbeda-beda per HP.
 */
object BoostEngine {
    /** Batas minimum RAM terpakai (%) agar Balanced mau menghentikan proses latar. */
    private const val BALANCED_RAM_TRIGGER = 75
    private const val BALANCED_MAX_APPS = 5

    private fun isSystem(ctx: Context, pkg: String): Boolean = try {
        ctx.packageManager.getApplicationInfo(pkg, 0).flags and ApplicationInfo.FLAG_SYSTEM != 0
    } catch (e: Exception) { true }

    /** Hentikan proses latar app non-sistem. [maxApps] membatasi jumlah. Mengembalikan jumlah app. */
    private fun cleanBackground(ctx: Context, keepPkg: String?, maxApps: Int): Int {
        if (maxApps <= 0) return 0
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        var count = 0
        for (app in DeviceReader.installedApps(ctx)) {
            if (count >= maxApps) break
            if (app.pkg == keepPkg || isSystem(ctx, app.pkg)) continue
            try { am.killBackgroundProcesses(app.pkg); count++ } catch (_: Exception) { }
        }
        return count
    }

    /**
     * Smart Boost. BLOCKING: panggil dari thread background.
     * [requested] = profil yang diinginkan; profil efektif bisa lebih rendah karena Thermal Guard.
     */
    fun smartBoost(
        ctx: Context, store: PrimeStore, requested: PrimeProfile, keepPkg: String?,
        source: String = "manual"
    ): BoostResult {
        val reading = SmartThermal.read(ctx, store)
        val guard = ThermalGuard.decide(reading, requested)
        val before = IntelligenceEngine.capture(ctx, store, keepPkg)

        if (!guard.allowBoost) {
            DecisionLogger.log(ctx, source, guard.effectiveProfile, guard.level, "Boost ditolak: ${guard.message}")
            return BoostResult(false, guard.effectiveProfile, 0, 0, 0L, guard.message, guard)
        }
        ThermalGuard.overOptimizationBlock()?.let { why ->
            DecisionLogger.log(ctx, source, guard.effectiveProfile, guard.level, "Boost ditunda: $why")
            return BoostResult(false, guard.effectiveProfile, 0, 0, 0L, why, guard)
        }

        val profile = guard.effectiveProfile
        val ramBefore = DeviceReader.stats(ctx).ramUsedMb
        val cacheKb = CacheManager.clearOwnCache(ctx)

        val total = DeviceReader.installedApps(ctx).size
        val budget = (total * guard.intensityPct / 100).coerceAtLeast(0)
        val killed = when (profile) {
            PrimeProfile.BALANCED ->
                if (before.ramPct >= BALANCED_RAM_TRIGGER) {
                    cleanBackground(ctx, keepPkg, minOf(BALANCED_MAX_APPS, budget))
                } else 0
            PrimeProfile.GAMING, PrimeProfile.EXTREME -> cleanBackground(ctx, keepPkg, budget)
        }
        if (killed > 0) {
            try { Thread.sleep(800) } catch (_: InterruptedException) { }
        }
        val freed = maxOf(0L, ramBefore - DeviceReader.stats(ctx).ramUsedMb).toInt()

        ThermalGuard.recordBoost()
        store.addBoost(killed, freed, cacheKb)
        LearningEvaluator.begin(ctx, profile, before)

        val note = if (profile != requested) " (${requested.tag} diturunkan ke ${profile.tag} oleh Thermal Guard)" else ""
        val msg = "${profile.label}: $killed aplikasi dihentikan, RAM bebas $freed MB, cache ${cacheKb} KB.$note"
        DecisionLogger.log(ctx, source, profile, guard.level, msg)
        return BoostResult(true, profile, killed, freed, cacheKb, msg, guard)
    }

    /** Boost 1 ketuk memakai profil aktif (tombol, Quick Settings, widget). Blocking. */
    fun quickBoost(ctx: Context, store: PrimeStore, source: String = "quick"): BoostResult =
        smartBoost(ctx, store, store.profile, null, source)
}
