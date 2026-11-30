package id.mizzxproject.prime.boost

import id.mizzxproject.prime.core.PrimeProfile
import id.mizzxproject.prime.core.PrimeStore

/**
 * Restore Manager: menyimpan dan memulihkan PENGATURAN APLIKASI ini
 * (profil aktif, mode otomatis). Tidak menyentuh pengaturan sistem Android.
 */
object RestoreManager {
    private const val K_PROFILE = "restore_profile"
    private const val K_AUTO = "restore_auto"

    fun snapshot(store: PrimeStore) {
        store.prefs.edit()
            .putString(K_PROFILE, store.profile.name)
            .putBoolean(K_AUTO, store.autoMode)
            .apply()
    }

    fun hasSnapshot(store: PrimeStore) = store.prefs.contains(K_PROFILE)

    fun savedProfile(store: PrimeStore): PrimeProfile? =
        store.prefs.getString(K_PROFILE, null)?.let { PrimeProfile.from(it) }

    fun clear(store: PrimeStore) {
        store.prefs.edit().remove(K_PROFILE).remove(K_AUTO).apply()
    }

    /** Pulihkan ke snapshot terakhir. */
    fun restore(store: PrimeStore): String {
        val p = savedProfile(store) ?: return "Belum ada pengaturan tersimpan untuk dipulihkan."
        store.profile = p
        store.autoMode = store.prefs.getBoolean(K_AUTO, store.autoMode)
        store.autoDowngraded = false
        clear(store)
        return "Pengaturan dipulihkan: profil ${p.label}."
    }

    /** Kembalikan semua pengaturan optimasi ke bawaan. */
    fun resetDefaults(store: PrimeStore): String {
        store.profile = PrimeProfile.BALANCED
        store.autoMode = false
        store.autoDowngraded = false
        store.alertTemp = 42
        store.alertsOn = true
        store.monitorOn = true
        clear(store)
        return "Pengaturan optimasi dikembalikan ke bawaan (Balanced)."
    }
}
