package id.mizzxproject.prime.nextgen

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import id.mizzxproject.prime.ui.Pal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Cache ikon di memori (maks ~6 MB) agar scroll library tetap mulus. Ikon dimuat di thread background. */
private object IconCache {
    private const val PX = 128
    private val cache = object : LruCache<String, Bitmap>(6 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    fun get(key: String): Bitmap? = cache.get(key)
    fun put(key: String, bmp: Bitmap) { cache.put(key, bmp) }
    fun size() = PX
}

@Composable
fun AppIcon(pkg: String, size: Dp = 52.dp, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val bmp by produceState<ImageBitmap?>(IconCache.get(pkg)?.asImageBitmap(), pkg) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                try {
                    val b = ctx.packageManager.getApplicationIcon(pkg).toBitmap(IconCache.size(), IconCache.size())
                    IconCache.put(pkg, b)
                    b.asImageBitmap()
                } catch (e: Exception) { null }
            }
        }
    }
    val shape = RoundedCornerShape(size / 4.5f)
    val img = bmp
    if (img != null) Image(img, contentDescription = null, modifier = modifier.size(size).clip(shape))
    else Box(modifier.size(size).clip(shape).background(Pal.surfaceHi))
}
