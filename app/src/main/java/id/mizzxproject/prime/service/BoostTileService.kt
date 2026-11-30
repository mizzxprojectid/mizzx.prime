package id.mizzxproject.prime.service

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import id.mizzxproject.prime.core.Optimizer
import id.mizzxproject.prime.core.PrimeStore
import id.mizzxproject.prime.vvip.License

/** Pintasan "PRIME Boost" 1 ketuk di panel Quick Settings. Hanya jalan bila lisensi valid. */
class BoostTileService : TileService() {

    override fun onStartListening() {
        if (License.tier(applicationContext) == null) setTile(Tile.STATE_UNAVAILABLE, "PRIME Boost", "Aktifkan lisensi")
        else setTile(Tile.STATE_INACTIVE, "PRIME Boost", "Ketuk untuk optimasi")
    }

    override fun onClick() {
        val ctx = applicationContext
        if (License.tier(ctx) == null) return
        setTile(Tile.STATE_ACTIVE, "Memproses...", "")
        Thread {
            val result = try {
                val store = PrimeStore(ctx)
                val r = Optimizer.boost(ctx, store, store.mode)
                if (r.ran) "-${r.freedMb} MB" else "Ditahan"
            } catch (e: Exception) { "Gagal" }
            Handler(Looper.getMainLooper()).post { setTile(Tile.STATE_INACTIVE, "PRIME Boost", result) }
        }.start()
    }

    private fun setTile(state: Int, label: String, sub: String) {
        val t = qsTile ?: return
        t.state = state
        t.label = label
        if (Build.VERSION.SDK_INT >= 29) t.subtitle = sub
        t.updateTile()
    }
}
