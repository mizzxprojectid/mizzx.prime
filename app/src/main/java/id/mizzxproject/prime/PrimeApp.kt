package id.mizzxproject.prime

import android.app.Application
import android.content.Context
import android.util.Log
import id.mizzxproject.prime.shizuku.ShizukuBridge

class PrimeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ShizukuBridge.init(this)
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                getSharedPreferences("crash", Context.MODE_PRIVATE).edit()
                    .putString("trace", Log.getStackTraceString(e)).commit()
            } catch (_: Throwable) {}
            prev?.uncaughtException(t, e)
        }
    }
}
