package id.mizzxproject.prime.gaming

import id.mizzxproject.prime.ai.Snapshot
import id.mizzxproject.prime.core.GameSession
import id.mizzxproject.prime.core.PrimeProfile

/**
 * Pelacak satu sesi bermain: kondisi sebelum, sampel selama bermain, dan kondisi sesudah.
 * Dipakai PrimeMonitorService. Hanya diakses dari satu thread.
 */
class GameSessionTracker {
    var pkg: String? = null
        private set
    private var start = 0L
    private var profile = PrimeProfile.GAMING
    private var before: Snapshot? = null
    private var tempSum = 0f
    private var tempN = 0
    private var peak = 0f
    private var battStart = 0

    fun active() = pkg != null

    fun begin(pkg: String, profile: PrimeProfile, before: Snapshot) {
        this.pkg = pkg
        this.profile = profile
        this.before = before
        start = System.currentTimeMillis()
        tempSum = before.tempC
        tempN = 1
        peak = before.tempC
        battStart = before.battPct
    }

    /** Dipanggil berkala selama bermain (monitoring). */
    fun sample(s: Snapshot) {
        if (pkg == null) return
        tempSum += s.tempC
        tempN++
        if (s.tempC > peak) peak = s.tempC
    }

    fun updateProfile(p: PrimeProfile) { profile = p }

    /** Akhiri sesi. Mengembalikan sesi bila durasi >= 60 detik. */
    fun end(after: Snapshot): GameSession? {
        val p = pkg ?: return null
        pkg = null
        val dur = ((System.currentTimeMillis() - start) / 1000).toInt()
        if (dur < 60) return null
        val b = before ?: return null
        return GameSession(
            pkg = p, start = start, durSec = dur,
            avgTemp = if (tempN > 0) tempSum / tempN else 0f,
            battUsed = (battStart - after.battPct).coerceAtLeast(0),
            peakTemp = peak, ramBefore = b.ramPct, ramAfter = after.ramPct,
            tempBefore = b.tempC, tempAfter = after.tempC, profile = profile.name
        )
    }
}

/** Ringkasan analisis kondisi sebelum dan sesudah bermain. */
object GameAnalysis {
    fun summary(s: GameSession): List<String> {
        val ramDelta = s.ramAfter - s.ramBefore
        val tempDelta = s.tempAfter - s.tempBefore
        return listOf(
            "RAM: ${s.ramBefore}% → ${s.ramAfter}% (${if (ramDelta >= 0) "+" else ""}$ramDelta poin)",
            "Suhu baterai: %.1f°C → %.1f°C (%+.1f°C), puncak %.1f°C".format(s.tempBefore, s.tempAfter, tempDelta, s.peakTemp),
            "Rata-rata suhu %.1f°C · baterai terpakai ${s.battUsed}%%".format(s.avgTemp),
            "Profil: ${PrimeProfile.from(s.profile).label}"
        )
    }

    fun verdict(s: GameSession, warnTemp: Int): String = when {
        s.peakTemp >= warnTemp + 4 -> "Sesi sangat panas. Istirahatkan HP lebih lama sebelum main lagi."
        s.peakTemp >= warnTemp -> "Suhu sempat melewati batas peringatan. Pertimbangkan profil Balanced atau jeda."
        s.tempAfter - s.tempBefore >= 5f -> "Suhu naik cukup tinggi, tetapi masih di bawah batas peringatan."
        else -> "Sesi berjalan dengan suhu terkendali."
    }
}
