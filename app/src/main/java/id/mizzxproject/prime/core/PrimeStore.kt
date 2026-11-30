package id.mizzxproject.prime.core

import android.content.Context

class PrimeStore(ctx: Context) {
    private val p = ctx.applicationContext.getSharedPreferences("prime", Context.MODE_PRIVATE)

    var mode: PerfMode
        get() = PerfMode.from(p.getString("mode", null))
        set(v) { p.edit().putString("mode", v.name).apply() }

    var accentIdx: Int
        get() = p.getInt("accentIdx", 0)
        set(v) { p.edit().putInt("accentIdx", v).apply() }

    /** Game yang ditambahkan pengguna sendiri (di luar deteksi otomatis). */
    val extraGames: Set<String> get() = HashSet(p.getStringSet("extraGames", emptySet()) ?: emptySet())

    fun toggleExtraGame(pkg: String) {
        val s = HashSet(extraGames)
        if (!s.add(pkg)) s.remove(pkg)
        p.edit().putStringSet("extraGames", s).apply()
    }

    val boostCount: Int get() = p.getInt("count", 0)
    val totalFreedMb: Long get() = p.getLong("freedTotal", 0L)

    fun addBoost(freedMb: Int) {
        p.edit().putInt("count", boostCount + 1)
            .putLong("freedTotal", totalFreedMb + freedMb).apply()
    }
}
