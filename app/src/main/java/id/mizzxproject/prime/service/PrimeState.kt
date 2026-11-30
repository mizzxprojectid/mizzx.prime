package id.mizzxproject.prime.service

import id.mizzxproject.prime.core.PrimeProfile

/** Status runtime yang dibaca dashboard (diisi PrimeMonitorService). */
object PrimeState {
    @Volatile var monitorRunning = false
    @Volatile var activeGame: String? = null
    @Volatile var activeProfile: PrimeProfile? = null
    @Volatile var lastEvent: String = ""
}
