package id.mizzxproject.prime.service

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import id.mizzxproject.prime.R
import id.mizzxproject.prime.boost.BoostEngine
import id.mizzxproject.prime.core.PrimeStore

/** Widget layar utama: ketuk untuk Boost memakai profil aktif. */
class BoostWidget : AppWidgetProvider() {
    companion object {
        const val ACTION = "id.mizzxproject.prime.WIDGET_BOOST"

        fun render(ctx: Context, mgr: AppWidgetManager, ids: IntArray, title: String, sub: String) {
            val pi = PendingIntent.getBroadcast(
                ctx, 0, Intent(ctx, BoostWidget::class.java).setAction(ACTION),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            for (id in ids) {
                val v = RemoteViews(ctx.packageName, R.layout.widget_boost)
                v.setTextViewText(R.id.wTitle, title)
                v.setTextViewText(R.id.wSub, sub)
                v.setOnClickPendingIntent(R.id.wRoot, pi)
                mgr.updateAppWidget(id, v)
            }
        }
    }

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        render(ctx, mgr, ids, "BOOST", "MIZZX PRIME")
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        super.onReceive(ctx, intent)
        if (intent.action != ACTION) return
        val mgr = AppWidgetManager.getInstance(ctx)
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, BoostWidget::class.java))
        render(ctx, mgr, ids, "...", "Memproses")
        val pending = goAsync()
        Thread {
            val sub = try {
                val r = BoostEngine.quickBoost(ctx, PrimeStore(ctx), "widget")
                if (r.executed) "RAM bebas ${r.freedMb} MB" else "Ditahan: ${r.guard.level.label}"
            } catch (e: Exception) { "Gagal" }
            render(ctx, mgr, ids, "BOOST", sub)
            pending.finish()
        }.start()
    }
}
