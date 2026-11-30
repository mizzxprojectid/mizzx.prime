package id.mizzxproject.prime.vvip

/** Semua paket berbayar dan dibuka lewat key lisensi. Tanpa key, app terkunci. */
enum class Tier(val label: String, val rank: Int) {
    PRO("Pro", 1),
    EXPERIENCE("Experience", 2),
    LIFETIME("Lifetime", 3);

    /** Lifetime = semua fitur Experience, tanpa masa berlaku. */
    fun has(f: Feature) = rank >= f.min.rank
}

/** Fitur tambahan di atas Pro. `min` = paket terendah yang membukanya. */
enum class Feature(val title: String, val desc: String, val min: Tier) {
    EXTREME_MODE("Mode EXTREME", "Pembersihan penuh dengan pengawasan suhu otomatis.", Tier.EXPERIENCE),
    BOOST_AND_PLAY("Boost & Play 1 ketuk", "Optimasi lalu langsung membuka game pilihanmu.", Tier.EXPERIENCE),
    NEON_THEMES("Tema Neon", "Ganti warna aksen: Magenta, Toxic Green, Volt Yellow, Plasma Red.", Tier.EXPERIENCE)
}

data class Plan(val tier: Tier, val tagline: String, val items: List<String>)

object Plans {
    val all = listOf(
        Plan(
            Tier.PRO, "Berbayar · berlangganan",
            listOf(
                "Gaming Control Center lengkap",
                "Live monitoring: CPU, RAM, suhu, baterai, storage, layar",
                "Smart Boost mode Balanced & Gaming",
                "Game Launcher dengan deteksi otomatis",
                "System Control: DND, brightness, volume, jaringan"
            )
        ),
        Plan(
            Tier.EXPERIENCE, "Berbayar · berlangganan",
            listOf("Semua fitur Pro") + Feature.values().filter { it.min == Tier.EXPERIENCE }.map { it.title }
        ),
        Plan(
            Tier.LIFETIME, "Berbayar · sekali bayar",
            listOf("Semua fitur Experience", "Tanpa masa berlaku, tidak perlu perpanjang")
        )
    )
}
