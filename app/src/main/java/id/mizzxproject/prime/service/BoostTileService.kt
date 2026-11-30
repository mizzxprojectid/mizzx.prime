package id.mizzxproject.prime.service

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import id.mizzxproject.prime.core.PrimeStore
import id.mizzxproject.prime.boost.BoostEngine

/** Tombol "PRIME Boost" 1 ketuk di panel Quick Settings. */
class BoostTileService : TileService() {

    override fun onStartListening() {
        setTile(Tile.STATE_INACTIVE, "PRIME Boost", "Ketuk untuk optimasi")
    }

    override fun onClick() {
        val ctx = applicationContext
        setTile(Tile.STATE_ACTIVE, "Memproses...", "")
        Thread {
            val result = try {
                val r = BoostEngine.quickBoost(ctx, PrimeStore(ctx), "tile")
                if (r.executed) "-${r.freedMb} MB" else "Ditahan"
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
