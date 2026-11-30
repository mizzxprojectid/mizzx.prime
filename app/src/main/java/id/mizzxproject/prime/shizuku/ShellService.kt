package id.mizzxproject.prime.shizuku

import java.util.concurrent.TimeUnit

/**
 * Dijalankan Shizuku sebagai UserService (uid shell), di proses terpisah.
 * Hanya perintah di allowlist yang dieksekusi. Perintah lain ditolak (mengembalikan string kosong),
 * jadi app ini tidak bisa dipakai sebagai pintu shell bebas.
 *
 * Allowlist:
 *  - `dumpsys thermalservice`                    (suhu CPU/GPU)
 *  - `dumpsys SurfaceFlinger --list`             (daftar layer, untuk mencari layer game)
 *  - `dumpsys SurfaceFlinger --latency <layer>`  (timestamp frame satu layer, untuk FPS overlay)
 * Perintah berargumen dijalankan TANPA shell (argv langsung) dan argumennya divalidasi ketat,
 * sehingga tidak ada celah injeksi perintah.
 */
class ShellService : IShellService.Stub() {

    private val allowedShell = setOf("dumpsys thermalservice")
    private val sfList = "dumpsys SurfaceFlinger --list"
    private val sfLatencyPrefix = "dumpsys SurfaceFlinger --latency "
    // Nama layer SurfaceFlinger: huruf/angka dan  . _ - / # ( ) [ ] : $ spasi. Tanpa kutip, ; & | ` < > \ newline.
    private val layerRegex = Regex("^[A-Za-z0-9_.\\-/#()\\[\\]:$ ]{1,220}$")

    override fun destroy() {
        System.exit(0)
    }

    override fun exec(command: String?): String? {
        val c = command?.trim() ?: return ""
        return try {
            when {
                c in allowedShell -> run(arrayOf("sh", "-c", c))
                c == sfList -> run(arrayOf("dumpsys", "SurfaceFlinger", "--list"))
                c.startsWith(sfLatencyPrefix) -> {
                    val layer = c.removePrefix(sfLatencyPrefix)
                    if (layerRegex.matches(layer)) run(arrayOf("dumpsys", "SurfaceFlinger", "--latency", layer)) else ""
                }
                else -> ""
            }
        } catch (e: Exception) { "" }
    }

    private fun run(argv: Array<String>): String {
        val proc = Runtime.getRuntime().exec(argv)
        val out = proc.inputStream.bufferedReader().use { it.readText() }
        proc.waitFor(3, TimeUnit.SECONDS)
        return out.take(60_000)
    }
}
