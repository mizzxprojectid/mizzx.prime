package id.mizzxproject.prime.boost

import android.content.Context
import java.io.File

/**
 * Cache Management: hanya mengelola cache MILIK APLIKASI INI.
 * Android tidak mengizinkan app pihak ketiga menghapus cache app lain tanpa izin sistem.
 */
object CacheManager {
    private fun size(f: File?): Long {
        if (f == null || !f.exists()) return 0L
        if (f.isFile) return f.length()
        return f.listFiles()?.sumOf { size(it) } ?: 0L
    }

    fun ownCacheKb(ctx: Context): Long = (size(ctx.cacheDir) + size(ctx.externalCacheDir)) / 1024

    /** Hapus isi cache app sendiri. Mengembalikan KB yang dibebaskan. */
    fun clearOwnCache(ctx: Context): Long {
        val before = ownCacheKb(ctx)
        try { ctx.cacheDir.listFiles()?.forEach { it.deleteRecursively() } } catch (_: Exception) { }
        try { ctx.externalCacheDir?.listFiles()?.forEach { it.deleteRecursively() } } catch (_: Exception) { }
        return (before - ownCacheKb(ctx)).coerceAtLeast(0L)
    }
}
