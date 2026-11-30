package id.mizzxproject.prime.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

private val mono = FontFamily.Monospace

/** Latar penuh layar: grid tipis, cahaya neon di sudut, dan garis pindai yang bergerak pelan. */
@Composable
fun CyberBackdrop(modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "scan")
    val scan by inf.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing)), label = "y"
    )
    val a = Pal.accent
    val h = Pal.hot
    Canvas(modifier.fillMaxSize()) {
        drawRect(Pal.bg)
        drawRect(
            Brush.radialGradient(
                listOf(a.copy(alpha = 0.16f), Color.Transparent),
                center = Offset(size.width * 0.9f, 0f), radius = size.width * 0.95f
            )
        )
        drawRect(
            Brush.radialGradient(
                listOf(h.copy(alpha = 0.11f), Color.Transparent),
                center = Offset(0f, size.height * 0.6f), radius = size.width * 0.9f
            )
        )
        val step = 36.dp.toPx()
        val gridColor = Color.White.copy(alpha = 0.025f)
        var x = 0f
        while (x < size.width) { drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), 1f); x += step }
        var y = 0f
        while (y < size.height) { drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1f); y += step }
        val band = 70.dp.toPx()
        val sy = size.height * scan
        drawRect(
            Brush.verticalGradient(
                listOf(Color.Transparent, a.copy(alpha = 0.07f), Color.Transparent),
                startY = sy - band, endY = sy + band
            ),
            topLeft = Offset(0f, sy - band), size = Size(size.width, band * 2)
        )
    }
}

/** Gauge busur 270° dengan tick, cahaya neon, dan cincin putar saat [spin]. */
@Composable
fun ArcGauge(
    value: Float, big: String, small: String,
    modifier: Modifier = Modifier, diameter: Dp = 220.dp, spin: Boolean = false
) {
    val anim by animateFloatAsState(targetValue = value.coerceIn(0f, 1f), animationSpec = tween(900), label = "gauge")
    val inf = rememberInfiniteTransition(label = "spin")
    val rot by inf.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "rot"
    )
    val a = Pal.accent
    val hot = Pal.hot
    val track = Pal.line
    Box(modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = 13.dp.toPx()
            val pad = 20.dp.toPx()
            val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
            val tl = Offset(pad, pad)
            val col = when {
                anim >= 0.7f -> a
                anim >= 0.4f -> Pal.warn
                else -> Pal.danger
            }
            // tick luar
            val c = Offset(size.width / 2, size.height / 2)
            val rOut = size.minDimension / 2 - 2.dp.toPx()
            for (i in 0..40) {
                val ang = Math.toRadians(135.0 + 270.0 * i / 40)
                val len = if (i % 5 == 0) 9.dp.toPx() else 5.dp.toPx()
                val dx = Math.cos(ang).toFloat()
                val dy = Math.sin(ang).toFloat()
                drawLine(
                    if (i / 40f <= anim) col.copy(alpha = 0.9f) else track,
                    Offset(c.x + dx * (rOut - len), c.y + dy * (rOut - len)),
                    Offset(c.x + dx * rOut, c.y + dy * rOut),
                    strokeWidth = if (i % 5 == 0) 2.5f else 1.5f
                )
            }
            drawArc(track, 135f, 270f, false, tl, arcSize, style = Stroke(sw))
            drawArc(col.copy(alpha = 0.22f), 135f, 270f * anim, false, tl, arcSize, style = Stroke(sw + 12.dp.toPx()))
            drawArc(col, 135f, 270f * anim, false, tl, arcSize, style = Stroke(sw, cap = StrokeCap.Butt))
            if (spin) {
                rotate(rot, pivot = c) {
                    drawArc(hot, 0f, 70f, false, Offset(pad - 10.dp.toPx(), pad - 10.dp.toPx()),
                        Size(arcSize.width + 20.dp.toPx(), arcSize.height + 20.dp.toPx()),
                        style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(big, fontFamily = mono, fontWeight = FontWeight.Bold, fontSize = 52.sp, color = Pal.text)
            Text(small.uppercase(), fontFamily = mono, fontSize = 11.sp, letterSpacing = 2.sp, color = Pal.muted)
        }
    }
}

/** Meter bersegmen ala HUD. */
@Composable
fun SegBar(ratio: Float, color: Color = Pal.accent, segments: Int = 14) {
    val on = (ratio.coerceIn(0f, 1f) * segments).toInt()
    Row(Modifier.fillMaxWidth().height(5.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        for (i in 0 until segments) {
            Box(Modifier.weight(1f).fillMaxHeight().background(if (i < on) color else Pal.line))
        }
    }
}

/** Ubin telemetri kecil untuk grid 2 kolom. */
@Composable
fun TelemetryTile(
    title: String, value: String, ratio: Float, sub: String,
    modifier: Modifier = Modifier, color: Color = Pal.accent
) {
    Surface(
        modifier = modifier.height(104.dp),
        shape = cut(12.dp, 12.dp), color = Pal.surface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(title.uppercase(), color = Pal.muted, fontFamily = mono, fontSize = 10.sp, letterSpacing = 1.6.sp)
            Text(value, color = color, fontFamily = mono, fontWeight = FontWeight.Bold, fontSize = 22.sp, maxLines = 1)
            SegBar(ratio, color)
            Text(sub, color = Pal.muted, fontSize = 10.sp, maxLines = 1)
        }
    }
}

/** Grafik garis neon dengan area gradasi. */
@Composable
fun NeonGraph(data: List<Float>, modifier: Modifier = Modifier, color: Color = Pal.accent) {
    Canvas(modifier.fillMaxWidth().height(72.dp)) {
        if (data.size > 1) {
            val lo = data.min()
            val hi = data.max()
            val rng = (hi - lo).coerceAtLeast(0.001f)
            val line = Path()
            data.forEachIndexed { i, v ->
                val x = size.width * i / (data.size - 1)
                val y = size.height * 0.9f * (1f - (v - lo) / rng) + size.height * 0.05f
                if (i == 0) line.moveTo(x, y) else line.lineTo(x, y)
            }
            val area = Path().apply {
                addPath(line)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.30f), Color.Transparent)))
            drawPath(line, color.copy(alpha = 0.35f), style = Stroke(width = 9f, cap = StrokeCap.Round))
            drawPath(line, color, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
        }
    }
}

/** Pemilih segmen miring (mode, jenis grafik). Item bertanda [locked] tetap bisa diketuk untuk upsell. */
@Composable
fun SegmentedSelector(
    options: List<String>, selected: Int, modifier: Modifier = Modifier,
    locked: Set<Int> = emptySet(), onSelect: (Int) -> Unit
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEachIndexed { i, o ->
            val on = i == selected
            val lk = i in locked
            Box(
                Modifier.weight(1f).height(42.dp)
                    .clip(cut(10.dp, 10.dp))
                    .background(if (on) Pal.accent.copy(alpha = 0.16f) else Pal.surfaceHi.copy(alpha = 0.6f))
                    .border(1.dp, if (on) Pal.accent else Pal.line, cut(10.dp, 10.dp))
                    .clickable { onSelect(i) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (lk) "$o ·LOCK" else o,
                    color = if (on) Pal.accent else if (lk) Pal.hot else Pal.muted,
                    fontFamily = mono, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp,
                    textAlign = TextAlign.Center, maxLines = 1
                )
            }
        }
    }
}

/** Tombol BOOST utama: gradasi neon, denyut halus, shimmer saat bekerja. */
@Composable
fun BoostButton(busy: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val inf = rememberInfiniteTransition(label = "boostBtn")
    val pulse by inf.animateFloat(
        initialValue = 0.55f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "pulse"
    )
    val a = Pal.accent
    val hot = Pal.hot
    Box(
        modifier.height(58.dp)
            .border(1.5.dp, Brush.horizontalGradient(listOf(a.copy(alpha = pulse), hot.copy(alpha = pulse))), cut(18.dp, 18.dp))
            .clip(cut(18.dp, 18.dp))
            .background(Brush.horizontalGradient(listOf(a.copy(alpha = 0.22f), hot.copy(alpha = 0.22f))))
            .clickable(enabled = !busy, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            if (busy) "OPTIMIZING..." else "⚡ BOOST NOW",
            color = Pal.text, fontFamily = mono, fontWeight = FontWeight.Bold, fontSize = 17.sp, letterSpacing = 3.sp
        )
    }
}

private object IconCache {
    val map = ConcurrentHashMap<String, ImageBitmap>()
}

/** Ikon aplikasi (dimuat di background, di-cache). Cadangan: huruf pertama. */
@Composable
fun AppIcon(pkg: String, label: String, size: Dp, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val bmp by produceState<ImageBitmap?>(IconCache.map[pkg], pkg) {
        if (value == null) {
            value = withContext(Dispatchers.Default) {
                try {
                    val b = ctx.packageManager.getApplicationIcon(pkg).toBitmap(112, 112).asImageBitmap()
                    IconCache.map[pkg] = b
                    b
                } catch (e: Exception) { null }
            }
        }
    }
    val shape = RoundedCornerShape(14.dp)
    val b = bmp
    if (b != null) {
        Image(bitmap = b, contentDescription = label, modifier = modifier.size(size).clip(shape))
    } else {
        Box(
            modifier.size(size).clip(shape).background(Pal.surfaceHi).border(1.dp, Pal.line, shape),
            contentAlignment = Alignment.Center
        ) {
            Text(label.take(1).uppercase(), color = Pal.accent, fontFamily = mono, fontWeight = FontWeight.Bold)
        }
    }
}
