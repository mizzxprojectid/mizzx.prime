package id.mizzxproject.prime.service

import android.content.Context
import android.content.Intent
import id.mizzxproject.prime.core.PrimeStore

/** Pengendali service pemantau (Background Monitor). Panggil dari app yang sedang di layar. */
object Svc {
    fun syncMonitor(ctx: Context, store: PrimeStore) {
        val i = Intent(ctx, PrimeMonitorService::class.java)
        try {
            if (store.monitorOn) ctx.startForegroundService(i) else ctx.stopService(i)
        } catch (e: Exception) { }
    }
}
