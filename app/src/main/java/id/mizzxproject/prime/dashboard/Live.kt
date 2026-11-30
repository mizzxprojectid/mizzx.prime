package id.mizzxproject.prime.dashboard

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import id.mizzxproject.prime.ai.Anomaly
import id.mizzxproject.prime.ai.AnomalyDetector
import id.mizzxproject.prime.ai.IntelligenceEngine
import id.mizzxproject.prime.ai.LearningEngine
import id.mizzxproject.prime.ai.LearningEvaluator
import id.mizzxproject.prime.ai.Pattern
import id.mizzxproject.prime.ai.PatternDetector
import id.mizzxproject.prime.ai.Recommendation
import id.mizzxproject.prime.ai.RecommendationEngine
import id.mizzxproject.prime.ai.Snapshot
import id.mizzxproject.prime.core.DeviceReader
import id.mizzxproject.prime.core.DisplayInfo
import id.mizzxproject.prime.core.PrimeStore
import id.mizzxproject.prime.core.Stats
import id.mizzxproject.prime.service.PrimeState
import id.mizzxproject.prime.thermal.GuardDecision
import id.mizzxproject.prime.thermal.SmartThermal
import id.mizzxproject.prime.thermal.ThermalGuard
import id.mizzxproject.prime.thermal.ThermalLevel
import id.mizzxproject.prime.thermal.ThermalReading
import id.mizzxproject.prime.vvip.Feature
import id.mizzxproject.prime.vvip.Tier

/** Satu potret lengkap untuk semua layar. Dihitung di thread background tiap ~1,5 detik. */
data class Live(
    val stats: Stats,
    val thermal: ThermalReading,
    val guard: GuardDecision,
    val freqs: List<Int>,
    val display: DisplayInfo,
    val snap: Snapshot,
    val rec: Recommendation,
    val pattern: Pattern,
    val anomalies: List<Anomaly>,
    val score: Int
)

object Perf {
    /** Skor 0-100: RAM kosong (50%), suhu baterai (35%), level baterai (15%); dibatasi saat thermal tinggi. */
    fun score(s: Stats, level: ThermalLevel): Int {
        val ramFree = 100 - s.ramPct
        val temp = when {
            s.battTempC <= 34f -> 100
            s.battTempC >= 45f -> 0
            else -> ((45f - s.battTempC) / 11f * 100).toInt()
        }
        val raw = (ramFree.coerceIn(0, 100) * 0.5 + temp * 0.35 + s.battPct * 0.15).toInt().coerceIn(0, 100)
        return when (level) {
            ThermalLevel.WARNING -> minOf(raw, 50)
            ThermalLevel.CRITICAL -> minOf(raw, 30)
            else -> raw
        }
    }

    fun label(score: Int) = when {
        score >= 80 -> "Prima"
        score >= 60 -> "Baik"
        score >= 40 -> "Cukup"
        else -> "Berat"
    }
}

object LiveLoader {
    /** Blocking. Panggil dari Dispatchers.Default. */
    fun load(ctx: Context, store: PrimeStore, tier: Tier): Live {
        val stats = DeviceReader.stats(ctx)
        val thermal = SmartThermal.read(ctx, store)
        ThermalGuard.process(ctx, store, thermal)
        val snap = IntelligenceEngine.capture(ctx, store, PrimeState.activeGame)
        LearningEngine.update(ctx, snap)
        LearningEvaluator.onSnapshot(ctx, snap)

        val base = LearningEngine.baseline(ctx, LearningEngine.contextKey(snap))
        val anomalies = AnomalyDetector.detect(IntelligenceEngine.recent(), snap, base)
        val pattern = PatternDetector.detect(store.sessions(), snap.hour)
        val rec = RecommendationEngine.recommend(ctx, snap, tier.has(Feature.EXTREME_MODE), pattern, anomalies)
        return Live(
            stats = stats,
            thermal = thermal,
            guard = ThermalGuard.decide(thermal, store.profile),
            freqs = DeviceReader.cpuFreqsMhz(),
            display = DeviceReader.display(ctx),
            snap = snap,
            rec = rec,
            pattern = pattern,
            anomalies = anomalies,
            score = Perf.score(stats, thermal.level)
        )
    }
}

/** Riwayat grafik 90 detik terakhir (RAM, CPU, suhu). */
class TeleHistory {
    val ram: SnapshotStateList<Float> = mutableStateListOf()
    val cpu: SnapshotStateList<Float> = mutableStateListOf()
    val temp: SnapshotStateList<Float> = mutableStateListOf()

    private fun add(l: SnapshotStateList<Float>, v: Float) {
        l.add(v)
        if (l.size > 90) l.removeAt(0)
    }

    fun push(l: Live) {
        add(ram, l.stats.ramPct.toFloat())
        add(cpu, (l.freqs.maxOrNull() ?: 0).coerceAtLeast(0).toFloat())
        add(temp, l.thermal.cpuC ?: l.stats.battTempC)
    }
}
