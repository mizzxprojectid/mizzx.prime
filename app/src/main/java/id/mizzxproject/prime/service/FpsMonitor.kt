package id.mizzxproject.prime.service

import android.content.Context
import id.mizzxproject.prime.shizuku.ShizukuBridge
import id.mizzxproject.prime.shizuku.ShizukuState

/**
 * FPS game eksternal. Android biasa TIDAK mengizinkan app membaca FPS app lain, jadi satu-satunya
 * jalur yang jujur adalah lewat Shizuku (uid shell): `dumpsys SurfaceFlinger --latency <layer>`.
 * Tanpa Shizuku atau bila layer tidak ketemu, hasilnya null dan UI menampilkan "N/A" — angka tidak dipalsukan.
 * Best-effort: format layer & output SurfaceFlinger berbeda antar versi Android/OEM, jadi wajib diuji per perangkat.
 * BLOCKING (Binder + proses): panggil dari thread background.
 */
class FpsMonitor(private val ctx: Context, private val pkg: String) {
    private var layer: String? = null
    private var lastResolve = 0L

    fun available(): Boolean = ShizukuBridge.state() == ShizukuState.READY

    /** @return FPS satu layar game (0 bila game sedang tidak menggambar), atau null bila tidak bisa diukur. */
    fun sample(): Int? {
        if (!available()) return null
        val now = System.nanoTime()
        var l = layer
        if (l == null) {
            // Batasi pencarian layer ke sekali / 3 detik.
            if (now - lastResolve < 3_000_000_000L) return null
            lastResolve = now
            l = resolveLayer() ?: return null
            layer = l
        }
        val out = ShizukuBridge.exec(ctx, "dumpsys SurfaceFlinger --latency $l")
        if (out == null) return null
        val fps = parseFps(out, now)
        if (fps == null) layer = null // layer berubah (activity baru) → cari ulang di panggilan berikutnya
        return fps
    }

    private fun resolveLayer(): String? {
        val list = ShizukuBridge.exec(ctx, "dumpsys SurfaceFlinger --list") ?: return null
        val cands = list.lineSequence().map { it.trim() }.filter {
            it.contains(pkg) && !it.startsWith("Background for") && !it.startsWith("Bounds for") &&
                !it.startsWith("ActivityRecord")
        }.toList()
        // Game 3D hampir selalu menggambar di SurfaceView; BLAST = Android 12+.
        return cands.firstOrNull { it.startsWith("SurfaceView") && it.contains("BLAST") }
            ?: cands.firstOrNull { it.startsWith("SurfaceView") }
            ?: cands.firstOrNull { it.contains("BLAST") }
            ?: cands.firstOrNull()
    }

    private fun parseFps(out: String, nowNs: Long): Int? {
        val lines = out.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.size < 3) return null
        // Baris 1 = refresh period; sisanya "desiredPresent actualPresent frameReady" (ns, CLOCK_MONOTONIC).
        val presents = lines.drop(1).mapNotNull {
            val f = it.split(Regex("\\s+"))
            if (f.size < 3) null else f[1].toLongOrNull()?.takeIf { v -> v > 0 && v != Long.MAX_VALUE }
        }
        if (presents.size < 2) return null
        val last = presents.max()
        if (nowNs - last > 2_000_000_000L) return 0              // tidak ada frame baru ≥ 2 dtk
        val win = presents.filter { it > last - 1_000_000_000L }.sorted()
        if (win.size < 2) return 0
        val span = (win.last() - win.first()).coerceAtLeast(1L)
        return Math.round((win.size - 1) * 1e9 / span).toInt()
    }
}
