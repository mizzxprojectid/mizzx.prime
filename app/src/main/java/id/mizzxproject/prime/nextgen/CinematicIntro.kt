package id.mizzxproject.prime.nextgen

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private const val INTRO_SECONDS = 3.6f
private val Gold = Color(0xFFDDBF84)
private val GoldHi = Color(0xFFF7E7CE)
private val GoldLo = Color(0xFFA9843F)

private class Particle(
    val angle: Float, val dist: Float, val size: Float, val phase: Float, val spin: Float, val hi: Boolean
)

private fun easeOut(x: Float) = 1f - (1f - x.coerceIn(0f, 1f)).pow(3)
private fun easeOutBack(x: Float): Float {
    val t = x.coerceIn(0f, 1f) - 1f
    val c = 1.70158f
    return 1f + (c + 1f) * t * t * t + c * t * t
}
private fun seg(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)

/**
 * Intro sinematik: partikel emas + glow → cincin logo tergambar → logo muncul → judul dengan
 * sapuan cahaya → partikel melesat keluar. Pemain bisa melewatinya kapan saja (tombol LEWATI,
 * ketuk dua kali, atau tombol Back). Transisi keluar ditangani pemanggil (AnimatedVisibility).
 *
 * Bila animasi sistem dimatikan (Pengaturan > Aksesibilitas / skala animator 0), intro dilewati.
 */
@Composable
fun CinematicIntro(onFinished: () -> Unit) {
    val ctx = LocalContext.current
    val animationsOff = remember {
        try { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
        catch (e: Exception) { false }
    }
    val finish by rememberUpdatedState(onFinished)
    var done by remember { mutableStateOf(false) }
    fun complete() { if (!done) { done = true; finish() } }

    BackHandler(enabled = !done) { complete() }

    // t = detik sejak intro mulai. Dibaca hanya di fase draw/graphicsLayer agar tidak memicu recompose per frame.
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        if (animationsOff) { complete(); return@LaunchedEffect }
        val start = withFrameNanos { it }
        while (t < INTRO_SECONDS) {
            withFrameNanos { now -> t = (now - start) / 1_000_000_000f }
        }
        complete()
    }

    val particles = remember {
        val r = Random(7)
        List(72) {
            Particle(
                angle = r.nextFloat() * 2f * PI.toFloat(), dist = 0.18f + r.nextFloat() * 0.82f,
                size = 0.8f + r.nextFloat() * 2.2f, phase = r.nextFloat() * 6.28f,
                spin = 0.03f + r.nextFloat() * 0.12f, hi = r.nextFloat() > 0.55f
            )
        }
    }

    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF05060A), Color(0xFF0B0F18), Color(0xFF030304))))
            // Konsumsi sentuhan agar layar di bawah intro tidak ikut terketuk; ketuk dua kali = lewati.
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { complete() }) }
    ) {
        // ---- latar: glow + partikel + cincin logo
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height * 0.42f)
            val maxR = size.minDimension * 0.62f
            val fade = easeOut(seg(t, 0f, 1.2f))
            val burst = seg(t, 2.7f, 3.5f)
            val pulse = 0.5f + 0.5f * sin(t * 2.4f)

            // glow ambient (membesar saat logo muncul, flash tipis saat burst)
            val glowR = maxR * (0.55f + 0.25f * easeOut(seg(t, 0.4f, 1.8f)) + 0.35f * burst)
            val glowA = (0.30f * fade * (0.8f + 0.2f * pulse) + 0.25f * sin(burst * PI.toFloat())).coerceIn(0f, 0.6f)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Gold.copy(alpha = glowA), GoldLo.copy(alpha = glowA * 0.35f), Color.Transparent),
                    center = c, radius = glowR
                ),
                radius = glowR, center = c
            )

            // partikel
            val conv = easeOut(seg(t, 0f, 2.6f))
            for (p in particles) {
                val ang = p.angle + t * p.spin
                val r = p.dist * maxR * (1f - 0.32f * conv) + burst * burst * maxR * (0.5f + p.dist)
                val pos = Offset(c.x + cos(ang) * r, c.y + sin(ang) * r * 0.82f)
                val tw = 0.35f + 0.65f * abs(sin(t * 1.6f + p.phase))
                val a = (tw * fade * (1f - burst * 0.85f)).coerceIn(0f, 1f)
                if (a <= 0.01f) continue
                val col = if (p.hi) GoldHi else Gold
                val rad = p.size.dp.toPx()
                drawCircle(col.copy(alpha = a * 0.18f), rad * 3.2f, pos)
                drawCircle(col.copy(alpha = a), rad, pos)
            }

            // cincin logo: tergambar 0→360° lalu berdenyut
            val ringP = easeOut(seg(t, 0.5f, 1.6f))
            if (ringP > 0f) {
                val rr = 66.dp.toPx()
                val sw = 2.2.dp.toPx()
                rotate(-90f + t * 20f, c) {
                    drawArc(
                        brush = Brush.sweepGradient(listOf(GoldLo, GoldHi, Gold, GoldLo), center = c),
                        startAngle = 0f, sweepAngle = 360f * ringP, useCenter = false,
                        topLeft = Offset(c.x - rr, c.y - rr), size = Size(rr * 2, rr * 2),
                        style = Stroke(width = sw, cap = StrokeCap.Round), alpha = 0.95f
                    )
                }
                if (ringP >= 1f) {
                    val rp = 66.dp.toPx() + (6 + 4 * pulse).dp.toPx()
                    drawCircle(Gold.copy(alpha = 0.10f + 0.08f * pulse), rp, c, style = Stroke(1.dp.toPx()))
                }
            }
        }

        // ---- logo + judul, sejajar dengan pusat cincin Canvas (42% tinggi layar)
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val centerY = maxHeight * 0.42f
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = centerY - 66.dp)
                    .size(132.dp)
                    .graphicsLayer {
                        val p = easeOutBack(seg(t, 0.7f, 1.5f))
                        val b = seg(t, 2.7f, 3.5f)
                        val s = (0.55f + 0.45f * p) * (1f + 0.14f * easeOut(b))
                        scaleX = s; scaleY = s
                        alpha = (easeOut(seg(t, 0.7f, 1.3f)) * (1f - seg(t, 3.2f, 3.6f))).coerceIn(0f, 1f)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "M", fontSize = 84.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold,
                    color = Gold,
                    modifier = Modifier.shimmer { seg(t, 1.5f, 2.4f) }
                )
            }
            Column(
                Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = centerY + 66.dp + 26.dp)
                    .padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "MIZZX PRIME", fontSize = 28.sp, letterSpacing = 6.sp, fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif, color = GoldHi, textAlign = TextAlign.Center,
                    modifier = Modifier
                        .graphicsLayer {
                            val p = easeOut(seg(t, 1.5f, 2.2f))
                            alpha = p * (1f - seg(t, 3.2f, 3.6f))
                            translationY = (1f - p) * 14.dp.toPx()
                        }
                        .shimmer { seg(t, 1.9f, 2.9f) }
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "NEXTGEN GAMING EXPERIENCE", fontSize = 10.sp, letterSpacing = 3.sp,
                    color = Color(0xFFB9B5AC), textAlign = TextAlign.Center,
                    modifier = Modifier.graphicsLayer {
                        alpha = easeOut(seg(t, 2.1f, 2.8f)) * (1f - seg(t, 3.2f, 3.6f))
                    }
                )
            }
        }

        // ---- tombol lewati (muncul cepat, selalu bisa ditekan)
        Text(
            "LEWATI  ›", color = Color(0xFFB9B5AC), fontSize = 12.sp, letterSpacing = 2.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(8.dp)
                .graphicsLayer { alpha = easeOut(seg(t, 0.3f, 0.8f)) }
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { complete() }
                .padding(horizontal = 14.dp, vertical = 12.dp) // area sentuh ≥ 48dp
        )
        Text(
            "MIZZXPROJECT.ID  •  VVIP PERFORMANCE", color = Color(0xFF77736B), fontSize = 9.sp, letterSpacing = 1.2.sp,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 28.dp)
                .graphicsLayer { alpha = easeOut(seg(t, 1f, 2f)) * (1f - seg(t, 3.2f, 3.6f)) }
        )
    }
}

/** Sapuan cahaya diagonal di atas konten (hanya mewarnai piksel konten via SrcAtop). */
private fun Modifier.shimmer(progress: () -> Float): Modifier =
    this.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val p = progress()
            if (p > 0f && p < 1f) {
                val w = size.width
                val x = -w * 0.4f + p * w * 1.8f
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.85f), Color.Transparent),
                        start = Offset(x, 0f), end = Offset(x + w * 0.4f, size.height)
                    ),
                    blendMode = BlendMode.SrcAtop
                )
            }
        }
