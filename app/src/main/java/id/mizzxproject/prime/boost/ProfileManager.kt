package id.mizzxproject.prime.boost

import id.mizzxproject.prime.core.PrimeProfile
import id.mizzxproject.prime.core.PrimeStore
import id.mizzxproject.prime.vvip.Feature
import id.mizzxproject.prime.vvip.Tier

/** Profile Manager: memilih profil aktif dengan menghormati batas paket. */
object ProfileManager {
    fun allowed(tier: Tier, p: PrimeProfile): Boolean =
        p != PrimeProfile.EXTREME || tier.has(Feature.EXTREME_MODE)

    /** Mengembalikan profil yang benar-benar berlaku (turun ke Gaming bila Extreme belum dibuka). */
    fun clamp(tier: Tier, p: PrimeProfile): PrimeProfile =
        if (allowed(tier, p)) p else PrimeProfile.GAMING

    fun select(store: PrimeStore, tier: Tier, p: PrimeProfile): Boolean {
        if (!allowed(tier, p)) return false
        store.profile = p
        store.autoDowngraded = false
        return true
    }
}
