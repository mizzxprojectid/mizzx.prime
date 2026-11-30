package id.mizzxproject.prime.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.IBinder
import rikka.shizuku.Shizuku

enum class ShizukuState { UNAVAILABLE, NEEDS_PERMISSION, READY }

/**
 * Jembatan ke Shizuku. Dipakai untuk membaca suhu CPU/GPU lewat `dumpsys thermalservice`
 * bila sysfs tidak bisa dibaca app biasa. Semua fitur lain tetap jalan tanpa Shizuku.
 */
object ShizukuBridge {
    const val MANAGER_PKG = "moe.shizuku.privileged.api"
    private const val REQ = 4242

    @Volatile private var svc: IShellService? = null
    @Volatile private var binding = false
    private var inited = false

    private val conn = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            svc = if (binder != null && binder.pingBinder()) IShellService.Stub.asInterface(binder) else null
            binding = false
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            svc = null
            binding = false
        }
    }

    fun init(ctx: Context) {
        if (inited) return
        inited = true
        val app = ctx.applicationContext
        try {
            Shizuku.addBinderReceivedListenerSticky { bind(app) }
            Shizuku.addBinderDeadListener { svc = null; binding = false }
            Shizuku.addRequestPermissionResultListener { _, result ->
                if (result == PackageManager.PERMISSION_GRANTED) bind(app)
            }
        } catch (e: Throwable) { }
    }

    fun state(): ShizukuState = try {
        if (!Shizuku.pingBinder()) ShizukuState.UNAVAILABLE
        else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) ShizukuState.READY
        else ShizukuState.NEEDS_PERMISSION
    } catch (e: Throwable) { ShizukuState.UNAVAILABLE }

    fun requestPermission() {
        try { Shizuku.requestPermission(REQ) } catch (e: Throwable) { }
    }

    fun managerInstalled(ctx: Context): Boolean = try {
        ctx.packageManager.getPackageInfo(MANAGER_PKG, 0); true
    } catch (e: Exception) { false }

    /** Intent untuk membuka Shizuku Manager, atau halaman unduhnya bila belum terpasang. */
    fun managerIntent(ctx: Context): Intent =
        (ctx.packageManager.getLaunchIntentForPackage(MANAGER_PKG)
            ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/")))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun bind(ctx: Context) {
        if (binding || svc != null || state() != ShizukuState.READY) return
        binding = true
        try {
            val args = Shizuku.UserServiceArgs(ComponentName(ctx.packageName, ShellService::class.java.name))
                .daemon(false)
                .processNameSuffix("shell")
                .version(1)
            Shizuku.bindUserService(args, conn)
        } catch (e: Throwable) { binding = false }
    }

    /**
     * Jalankan perintah allowlist. Panggilan pertama hanya memicu bind dan mengembalikan null;
     * panggilan berikutnya (poll berikutnya) mendapat hasil. Panggil dari thread background.
     */
    fun exec(ctx: Context, cmd: String): String? {
        if (state() != ShizukuState.READY) return null
        val s = svc
        if (s == null) { bind(ctx.applicationContext); return null }
        return try { s.exec(cmd) } catch (e: Exception) { null }
    }
}
