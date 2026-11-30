package id.mizzxproject.prime.shizuku

import java.util.concurrent.TimeUnit

/**
 * Dijalankan Shizuku sebagai UserService (uid shell), di proses terpisah.
 * Hanya perintah di allowlist yang dieksekusi. Perintah lain ditolak (mengembalikan string kosong),
 * jadi app ini tidak bisa dipakai sebagai pintu shell bebas.
 */
class ShellService : IShellService.Stub() {

    private val allowed = setOf("dumpsys thermalservice")

    override fun destroy() {
        System.exit(0)
    }

    override fun exec(command: String?): String? {
        val c = command?.trim() ?: return ""
        if (c !in allowed) return ""
        return try {
            val proc = Runtime.getRuntime().exec(arrayOf("sh", "-c", c))
            val out = proc.inputStream.bufferedReader().use { it.readText() }
            proc.waitFor(3, TimeUnit.SECONDS)
            out.take(60_000)
        } catch (e: Exception) { "" }
    }
}
