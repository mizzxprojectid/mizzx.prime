package id.mizzxproject.prime.core

import android.content.Context
import android.content.SharedPreferences

class PrimeStore(ctx: Context) {
    val prefs: SharedPreferences =
        ctx.applicationContext.getSharedPreferences("prime", Context.MODE_PRIVATE)
    private val p get() = prefs

    private fun getSet(k: String): Set<String> = HashSet(p.getStringSet(k, emptySet()) ?: emptySet())
    private fun toggle(k: String, pkg: String) {
        val s = HashSet(getSet(k))
        if (!s.add(pkg)) s.remove(pkg)
        p.edit().putStringSet(k, s).apply()
    }
    private fun bool(k: String, d: Boolean = false) = p.getBoolean(k, d)
    private fun setBool(k: String, v: Boolean) { p.edit().putBoolean(k, v).apply() }
    private fun int(k: String, d: Int) = p.getInt(k, d)
    private fun setInt(k: String, v: Int) { p.edit().putInt(k, v).apply() }

    // ---- profil & mode
    var profile: PrimeProfile
        get() = PrimeProfile.from(p.getString("profile", null))
        set(v) { p.edit().putString("profile", v.name).apply() }

    /** True bila Thermal Guard menurunkan profil otomatis dan perlu dipulihkan nanti. */
    var autoDowngraded: Boolean get() = bool("autoDown"); set(v) = setBool("autoDown", v)

    // ---- game
    val games: Set<String> get() = getSet("games")
    val autoGames: Set<String> get() = getSet("autoGames")

    fun toggleGame(pkg: String) {
        toggle("games", pkg)
        if (pkg !in games && pkg in autoGames) toggle("autoGames", pkg)
    }
    fun toggleAuto(pkg: String) = toggle("autoGames", pkg)

    var autoMode: Boolean get() = bool("autoMode"); set(v) = setBool("autoMode", v)

    // ---- NEXTGEN: Game Space & Gaming Overlay
    /** Favorit khusus Game Space (tidak dibatasi paket, terpisah dari daftar game yang dipantau). */
    val favorites: Set<String> get() = getSet("ngFavs")
    fun toggleFavorite(pkg: String) = toggle("ngFavs", pkg)

    /** Game yang terakhir diluncurkan lewat PRIME (paling baru di depan, maks 8). */
    var recentGames: List<String>
        get() = (p.getString("ngRecent", "") ?: "").split("|").filter { it.isNotBlank() }
        set(v) { p.edit().putString("ngRecent", v.take(8).joinToString("|")).apply() }

    fun markLaunched(pkg: String) { recentGames = listOf(pkg) + recentGames.filter { it != pkg } }

    /** Posisi tombol mengambang (px, sudut kiri-atas). -1 = belum pernah dipindah. */
    var overlayX: Int get() = int("ovX", -1); set(v) = setInt("ovX", v)
    var overlayY: Int get() = int("ovY", -1); set(v) = setInt("ovY", v)

    /** "REC" = ikuti rekomendasi PRIME AI, atau nama PrimeProfile. */
    fun gameProfile(pkg: String): String = p.getString("gp_${pkg}_profile", "REC") ?: "REC"
    fun setGameProfile(pkg: String, v: String) { p.edit().putString("gp_${pkg}_profile", v).apply() }

    // ---- tampilan
    var onboarded: Boolean get() = bool("onboarded"); set(v) = setBool("onboarded", v)
    var accentIdx: Int get() = int("accentIdx", 0); set(v) = setInt("accentIdx", v)
    var amoled: Boolean get() = bool("amoled"); set(v) = setBool("amoled", v)

    // ---- pemantauan & peringatan
    var monitorOn: Boolean get() = bool("monitorOn", true); set(v) = setBool("monitorOn", v)
    var alertsOn: Boolean get() = bool("alertsOn", true); set(v) = setBool("alertsOn", v)
    /** Batas suhu baterai level "Peringatan" (Thermal Guard). */
    var alertTemp: Int get() = int("alertTemp", 42); set(v) = setInt("alertTemp", v)

    // ---- riwayat sesi
    fun sessions(): List<GameSession> = (p.getString("sessions", "") ?: "").lines().mapNotNull { l ->
        val f = l.split("|")
        try {
            when (f.size) {
                5 -> GameSession(f[0], f[1].toLong(), f[2].toInt(), f[3].toFloat(), f[4].toInt())
                11 -> GameSession(
                    f[0], f[1].toLong(), f[2].toInt(), f[3].toFloat(), f[4].toInt(),
                    f[5].toFloat(), f[6].toInt(), f[7].toInt(), f[8].toFloat(), f[9].toFloat(), f[10]
                )
                else -> null
            }
        } catch (e: Exception) { null }
    }

    fun addSession(s: GameSession) {
        val all = (sessions() + s).takeLast(200)
        p.edit().putString("sessions", all.joinToString("\n") {
            "${it.pkg}|${it.start}|${it.durSec}|${it.avgTemp}|${it.battUsed}|${it.peakTemp}|" +
                "${it.ramBefore}|${it.ramAfter}|${it.tempBefore}|${it.tempAfter}|${it.profile}"
        }).apply()
    }

    fun clearSessions() { p.edit().remove("sessions").apply() }

    // ---- statistik boost
    val boostCount: Int get() = p.getInt("count", 0)
    val totalKilled: Int get() = p.getInt("killed", 0)
    val lastFreed: Int get() = p.getInt("freed", 0)
    val cacheFreedKb: Long get() = p.getLong("cacheKb", 0L)
    val lastBoostAt: Long get() = p.getLong("lastBoostAt", 0L)

    fun addBoost(killed: Int, freedMb: Int, cacheKb: Long) {
        p.edit().putInt("count", boostCount + 1)
            .putInt("killed", totalKilled + killed)
            .putInt("freed", freedMb)
            .putLong("cacheKb", cacheFreedKb + cacheKb)
            .putLong("lastBoostAt", System.currentTimeMillis()).apply()
    }
}
