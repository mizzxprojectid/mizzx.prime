package id.mizzxproject.prime.vvip

/** Paket: Basic gratis untuk semua pengguna; Pro, Experience, dan Lifetime berbayar (pakai key lisensi). */
enum class Tier(val label: String, val rank: Int) {
    BASIC("Basic", 0),
    PRO("Pro", 1),
    EXPERIENCE("Experience", 2),
    LIFETIME("Lifetime", 3);

    /** Lifetime = semua fitur Experience, tanpa masa berlaku. */
    fun has(f: Feature) = rank >= f.min.rank
}

/** Fitur berbayar. `min` = paket terendah yang membukanya. Thermal Guard TIDAK pernah dikunci. */
enum class Feature(val title: String, val desc: String, val min: Tier) {
    UNLIMITED_GAMES("Game favorit tanpa batas", "Basic dibatasi ${Plans.BASIC_MAX_GAMES} game favorit.", Tier.PRO),
    AUTO_MODE("Mode Gaming Otomatis", "Boost jalan sendiri saat game bertanda Auto dibuka.", Tier.PRO),
    GAME_PROFILE("Profil per game", "Pilih Balanced, Gaming, atau Extreme untuk tiap game.", Tier.PRO),
    THEMES("Tema & AMOLED", "Pilih varian warna emas dan mode hitam pekat.", Tier.PRO),
    FULL_HISTORY("Riwayat lengkap", "Daftar sesi lebih panjang dan statistik per game.", Tier.PRO),
    AI_INSIGHTS("Wawasan PRIME AI lengkap", "Pola penggunaan, anomali, baseline, dan seluruh log keputusan.", Tier.EXPERIENCE),
    EXTREME_MODE("PRIME EXTREME VVIP", "Optimasi adaptif dengan pengawasan suhu dan RAM.", Tier.EXPERIENCE)
}

data class Plan(val tier: Tier, val tagline: String, val items: List<String>)

object Plans {
    const val BASIC_MAX_GAMES = 2
    const val BASIC_HISTORY_ROWS = 5
    const val BASIC_DECISION_ROWS = 5

    val all = listOf(
        Plan(
            Tier.BASIC, "Gratis untuk semua pengguna",
            listOf(
                "PRIME Dashboard: RAM, baterai, thermal, refresh rate",
                "Smart Boost, Cache Management, mode Balanced & Gaming",
                "Smart Thermal & Thermal Guard (wajib, semua paket)",
                "PRIME Touch: info layar dan pemeriksaan input",
                "Deteksi game dan analisis sebelum/sesudah bermain",
                "PRIME AI: rekomendasi profil",
                "Maksimal $BASIC_MAX_GAMES game favorit",
                "Riwayat $BASIC_HISTORY_ROWS sesi terakhir",
                "Peringatan suhu & baterai"
            )
        ),
        Plan(
            Tier.PRO, "Berbayar · berlangganan",
            listOf("Semua fitur Basic") + Feature.values().filter { it.min == Tier.PRO }.map { it.title }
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
