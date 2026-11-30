package id.mizzxproject.prime.shizuku

import java.io.File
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
 *  - `prime-dpi <160..800|reset>`                (Smart Switch DPI di overlay NEXTGEN → `wm density`)
 *  - `prime-hz <30..240|auto>`                   (Refresh Rate di overlay NEXTGEN → min/peak_refresh_rate)
 *  - `prime-screenshot`                          (Screenshot overlay → `screencap -p` ke Pictures/PRIME)
 * Tiga perintah `prime-*` bukan perintah shell: ShellService sendiri yang menyusun argv-nya dari angka tervalidasi
 * (path screenshot ditentukan di sini, bukan dari input). Hasil: \"OK[:detail]\" atau \"ERR:alasan\".
 * Perintah berargumen dijalankan TANPA shell (argv langsung) dan argumennya divalidasi ketat,
 * sehingga tidak ada celah injeksi perintah.
 */
class ShellService : IShellService.Stub() {

    private val allowedShell = setOf("dumpsys thermalservice")
    private val sfList = "dumpsys SurfaceFlinger --list"
    private val sfLatencyPrefix = "dumpsys SurfaceFlinger --latency "
    // Nama layer SurfaceFlinger: huruf/angka dan  . _ - / # ( ) [ ] : $ spasi. Tanpa kutip, ; & | ` < > \ newline.
    private val dpiRegex = Regex("^prime-dpi (reset|[0-9]{3})$")
    private val hzRegex = Regex("^prime-hz (auto|[0-9]{2,3})$")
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
                c.startsWith("prime-dpi ") -> setDpi(c)
                c.startsWith("prime-hz ") -> setHz(c)
                c == "prime-screenshot" -> screenshot()
                else -> ""
            }
        } catch (e: Exception) { "ERR:${e.javaClass.simpleName}" }
    }

    private fun setDpi(c: String): String {
        val v = dpiRegex.matchEntire(c)?.groupValues?.get(1) ?: return "ERR:format"
        if (v == "reset") { run(arrayOf("wm", "density", "reset")); return "OK" }
        val n = v.toInt()
        if (n !in 160..800) return "ERR:range"
        run(arrayOf("wm", "density", n.toString()))
        return "OK"
    }

    private fun setHz(c: String): String {
        val v = hzRegex.matchEntire(c)?.groupValues?.get(1) ?: return "ERR:format"
        if (v == "auto") {
            run(arrayOf("settings", "delete", "system", "min_refresh_rate"))
            run(arrayOf("settings", "delete", "system", "peak_refresh_rate"))
            return "OK"
        }
        val n = v.toInt()
        if (n !in 30..240) return "ERR:range"
        run(arrayOf("settings", "put", "system", "min_refresh_rate", "$n.0"))
        run(arrayOf("settings", "put", "system", "peak_refresh_rate", "$n.0"))
        return "OK"
    }

    private fun screenshot(): String {
        val dir = File("/sdcard/Pictures/PRIME")
        dir.mkdirs()
        val f = File(dir, "PRIME_${System.currentTimeMillis()}.png")
        run(arrayOf("screencap", "-p", f.absolutePath))
        return if (f.exists() && f.length() > 0) "OK:${f.absolutePath}" else "ERR:screencap"
    }

    private fun run(argv: Array<String>): String {
        val proc = Runtime.getRuntime().exec(argv)
        val out = proc.inputStream.bufferedReader().use { it.readText() }
        proc.waitFor(3, TimeUnit.SECONDS)
        return out.take(60_000)
    }
}
