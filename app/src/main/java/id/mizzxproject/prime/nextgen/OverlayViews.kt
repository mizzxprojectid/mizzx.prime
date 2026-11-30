package id.mizzxproject.prime.nextgen

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import android.view.View
import android.widget.LinearLayout
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Palet & font overlay PRIME NEXTGEN: hitam + merah neon, tipografi condensed bergaya gaming. */
object Neon {
    val BG = Color.rgb(5, 5, 5)
    val RED = Color.rgb(255, 30, 45)
    val RED_SOFT = Color.rgb(255, 110, 120)
    val RED_DIM = Color.rgb(120, 14, 24)
    val PANEL = Color.argb(205, 16, 4, 7)
    val TEXT = Color.rgb(244, 244, 244)
    val MUTED = Color.rgb(158, 134, 138)
    val WARN = Color.rgb(255, 176, 32)
    val FONT: Typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
}

/** Ikon minimalis yang digambar langsung di Canvas (tanpa aset, tanpa risiko glyph hilang di OEM tertentu). */
enum class Ic { HOME, TIMER, BACK, CLOSE, CROSSHAIR, MONITOR, EMULATOR, DPI, OPTIMIZE, BOOST, BRIGHT, REFRESH, SHOT, TEXT }

private fun dpOf(v: Context, x: Float) = x * v.resources.displayMetrics.density
private fun spOf(v: Context, x: Float) =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, x, v.resources.displayMetrics)

/**
 * Tombol heksagonal bergaya neon. [d] = diameter heksagon (px). Label & sub-label (status) tampil di bawahnya.
 * Bila [label] kosong, hanya heksagon + ikon (dipakai di header).
 */
class HexButton(
    ctx: Context, private val ic: Ic, var label: String, private val d: Int, private val iconText: String = ""
) : View(ctx) {

    var active: Boolean = false
        set(v) { field = v; invalidate() }
    var sub: String = ""
        set(v) { field = v; invalidate() }

    private val dens = ctx.resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND
    }
    private val icon = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        strokeWidth = 1.7f * dens
    }
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Neon.FONT; textAlign = Paint.Align.CENTER }
    private val path = Path()

    init { isClickable = true }

    private fun labelH() = if (label.isEmpty()) 0 else (dens * 27).toInt()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = resolveSize(max(d + (dens * 8).toInt(), (dens * 60).toInt()), widthMeasureSpec)
        val h = resolveSize(d + (dens * 4).toInt() + labelH(), heightMeasureSpec)
        setMeasuredDimension(w, h)
    }

    override fun drawableStateChanged() { super.drawableStateChanged(); invalidate() }

    override fun onDraw(c: Canvas) {
        val cx = width / 2f
        val cy = d / 2f + 2f * dens
        val r = d / 2f - 2f * dens

        path.reset()
        for (k in 0 until 6) {
            val a = Math.toRadians((60 * k - 90).toDouble())
            val x = cx + r * cos(a).toFloat(); val y = cy + r * sin(a).toFloat()
            if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()

        fill.color = when {
            isPressed -> Color.argb(150, 255, 30, 45)
            active -> Color.argb(95, 255, 30, 45)
            else -> Color.argb(190, 20, 5, 8)
        }
        c.drawPath(path, fill)
        if (active || isPressed) {                                   // pendar neon
            stroke.color = Color.argb(70, 255, 30, 45); stroke.strokeWidth = 5f * dens
            c.drawPath(path, stroke)
        }
        stroke.color = if (active || isPressed) Neon.RED else Color.argb(220, 200, 24, 38)
        stroke.strokeWidth = 1.6f * dens
        c.drawPath(path, stroke)

        icon.color = if (active) Color.WHITE else Neon.RED
        drawIcon(c, cx, cy, r * 0.42f)

        if (label.isNotEmpty()) {
            val maxW = width - 2f * dens
            tp.textSize = spOf(context, 8.5f); tp.color = Neon.TEXT
            c.drawText(TextUtils.ellipsize(label, tp, maxW, TextUtils.TruncateAt.END).toString(), cx, d + 11f * dens, tp)
            if (sub.isNotEmpty()) {
                tp.textSize = spOf(context, 8f); tp.color = if (active) Neon.RED_SOFT else Neon.MUTED
                c.drawText(TextUtils.ellipsize(sub, tp, maxW, TextUtils.TruncateAt.END).toString(), cx, d + 22f * dens, tp)
            }
        }
    }

    private fun line(c: Canvas, x1: Float, y1: Float, x2: Float, y2: Float) = c.drawLine(x1, y1, x2, y2, icon)

    private fun drawIcon(c: Canvas, cx: Float, cy: Float, r: Float) {
        icon.style = Paint.Style.STROKE
        when (ic) {
            Ic.HOME -> {
                path.reset()
                path.moveTo(cx - r, cy); path.lineTo(cx, cy - r); path.lineTo(cx + r, cy)
                path.moveTo(cx - r * 0.7f, cy); path.lineTo(cx - r * 0.7f, cy + r * 0.9f)
                path.lineTo(cx + r * 0.7f, cy + r * 0.9f); path.lineTo(cx + r * 0.7f, cy)
                c.drawPath(path, icon)
            }
            Ic.TIMER -> {
                c.drawCircle(cx, cy + r * 0.1f, r * 0.85f, icon)
                line(c, cx, cy + r * 0.1f, cx, cy - r * 0.45f)
                line(c, cx, cy + r * 0.1f, cx + r * 0.35f, cy + r * 0.1f)
                line(c, cx - r * 0.3f, cy - r, cx + r * 0.3f, cy - r)
            }
            Ic.BACK -> {
                line(c, cx + r * 0.8f, cy, cx - r * 0.8f, cy)
                line(c, cx - r * 0.1f, cy - r * 0.7f, cx - r * 0.8f, cy)
                line(c, cx - r * 0.1f, cy + r * 0.7f, cx - r * 0.8f, cy)
            }
            Ic.CLOSE -> {
                line(c, cx - r * 0.75f, cy - r * 0.75f, cx + r * 0.75f, cy + r * 0.75f)
                line(c, cx + r * 0.75f, cy - r * 0.75f, cx - r * 0.75f, cy + r * 0.75f)
            }
            Ic.CROSSHAIR -> {
                c.drawCircle(cx, cy, r * 0.55f, icon)
                line(c, cx, cy - r, cx, cy - r * 0.25f); line(c, cx, cy + r, cx, cy + r * 0.25f)
                line(c, cx - r, cy, cx - r * 0.25f, cy); line(c, cx + r, cy, cx + r * 0.25f, cy)
            }
            Ic.MONITOR -> {
                val base = cy + r * 0.85f
                icon.strokeWidth = 3.2f * dens
                line(c, cx - r * 0.6f, base, cx - r * 0.6f, cy + r * 0.15f)
                line(c, cx, base, cx, cy - r * 0.75f)
                line(c, cx + r * 0.6f, base, cx + r * 0.6f, cy - r * 0.2f)
                icon.strokeWidth = 1.7f * dens
            }
            Ic.EMULATOR -> {
                c.drawRoundRect(RectF(cx - r, cy - r * 0.75f, cx + r, cy + r * 0.45f), r * 0.15f, r * 0.15f, icon)
                line(c, cx, cy + r * 0.45f, cx, cy + r * 0.85f)
                line(c, cx - r * 0.5f, cy + r * 0.85f, cx + r * 0.5f, cy + r * 0.85f)
            }
            Ic.DPI -> {
                c.drawRect(cx - r * 0.9f, cy - r * 0.9f, cx + r * 0.9f, cy + r * 0.9f, icon)
                c.drawRect(cx - r * 0.35f, cy - r * 0.35f, cx + r * 0.35f, cy + r * 0.35f, icon)
                line(c, cx + r * 0.35f, cy - r * 0.35f, cx + r * 0.9f, cy - r * 0.9f)
            }
            Ic.OPTIMIZE -> {
                path.reset()
                path.moveTo(cx + r * 0.25f, cy - r); path.lineTo(cx - r * 0.6f, cy + r * 0.1f)
                path.lineTo(cx - r * 0.05f, cy + r * 0.1f); path.lineTo(cx - r * 0.25f, cy + r)
                path.lineTo(cx + r * 0.6f, cy - r * 0.2f); path.lineTo(cx + r * 0.05f, cy - r * 0.2f)
                path.close()
                c.drawPath(path, icon)
            }
            Ic.BOOST -> {
                for (k in 0..1) {
                    val o = k * r * 0.8f
                    line(c, cx - r * 0.7f, cy - r * 0.05f + o, cx, cy - r * 0.8f + o)
                    line(c, cx + r * 0.7f, cy - r * 0.05f + o, cx, cy - r * 0.8f + o)
                }
            }
            Ic.BRIGHT -> {
                c.drawCircle(cx, cy, r * 0.42f, icon)
                for (k in 0 until 8) {
                    val a = Math.toRadians(45.0 * k)
                    val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
                    line(c, cx + ca * r * 0.7f, cy + sa * r * 0.7f, cx + ca * r, cy + sa * r)
                }
            }
            Ic.REFRESH -> {
                val rr = r * 0.8f
                c.drawArc(RectF(cx - rr, cy - rr, cx + rr, cy + rr), -60f, 270f, false, icon)
                val endA = Math.toRadians(210.0)
                val px = cx + rr * cos(endA).toFloat(); val py = cy + rr * sin(endA).toFloat()
                // arah singgung (searah jarum jam) di ujung busur
                val tx = -sin(endA).toFloat(); val ty = cos(endA).toFloat()
                val tipX = px + tx * r * 0.2f; val tipY = py + ty * r * 0.2f
                for (s in intArrayOf(-1, 1)) {
                    val ang = Math.toRadians(35.0 * s)
                    val bx = -tx * cos(ang).toFloat() + ty * sin(ang).toFloat()
                    val by = -ty * cos(ang).toFloat() - tx * sin(ang).toFloat()
                    line(c, tipX, tipY, tipX + bx * r * 0.55f, tipY + by * r * 0.55f)
                }
            }
            Ic.SHOT -> {
                val a = r * 0.95f; val b = r * 0.4f
                for (sx in intArrayOf(-1, 1)) for (sy in intArrayOf(-1, 1)) {
                    line(c, cx + sx * a, cy + sy * a, cx + sx * (a - b), cy + sy * a)
                    line(c, cx + sx * a, cy + sy * a, cx + sx * a, cy + sy * (a - b))
                }
                c.drawCircle(cx, cy, r * 0.28f, icon)
            }
            Ic.TEXT -> {
                tp.textSize = r * 1.6f; tp.color = icon.color
                c.drawText(iconText, cx, cy + r * 0.55f, tp)
            }
        }
    }
}

/** Panel geometris: sudut dipotong diagonal + garis tepi merah neon. [mirror] membalik arah potongan (panel kanan). */
class CutPanel(ctx: Context, private val mirror: Boolean = false) : LinearLayout(ctx) {
    private val dens = ctx.resources.displayMetrics.density
    private val cut = 14f * dens
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.MITER }
    private val path = Path()

    init { setWillNotDraw(false); orientation = VERTICAL }

    override fun drawableStateChanged() { super.drawableStateChanged(); invalidate() }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val o = 1f * dens
        path.reset()
        if (!mirror) {
            path.moveTo(cut, o); path.lineTo(w - o, o); path.lineTo(w - o, h - cut)
            path.lineTo(w - cut, h - o); path.lineTo(o, h - o); path.lineTo(o, cut)
        } else {
            path.moveTo(o, o); path.lineTo(w - cut, o); path.lineTo(w - o, cut)
            path.lineTo(w - o, h - o); path.lineTo(cut, h - o); path.lineTo(o, h - cut)
        }
        path.close()
        fill.color = if (isPressed) Color.argb(220, 70, 8, 14) else Neon.PANEL
        c.drawPath(path, fill)
        edge.color = Color.argb(150, 255, 30, 45); edge.strokeWidth = 1.2f * dens
        c.drawPath(path, edge)
        // aksen terang di sudut yang tidak dipotong
        edge.color = Neon.RED; edge.strokeWidth = 2.4f * dens
        val a = 22f * dens
        if (!mirror) {
            c.drawLine(o, h - o, o + a, h - o, edge); c.drawLine(o, h - o, o, h - o - a, edge)
            c.drawLine(w - o, o, w - o - a, o, edge); c.drawLine(w - o, o, w - o, o + a, edge)
        } else {
            c.drawLine(w - o, h - o, w - o - a, h - o, edge); c.drawLine(w - o, h - o, w - o, h - o - a, edge)
            c.drawLine(o, o, o + a, o, edge); c.drawLine(o, o, o, o + a, edge)
        }
    }
}

/** Latar dashboard: hitam pekat, pendar merah di sisi kiri & kanan, garis diagonal halus, garis neon atas/bawah. */
class DashBackground(ctx: Context) : View(ctx) {
    private val dens = ctx.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var left: LinearGradient? = null
    private var right: LinearGradient? = null

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val gw = w * 0.30f
        left = LinearGradient(0f, 0f, gw, 0f, Color.argb(130, 255, 30, 45), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        right = LinearGradient(w.toFloat(), 0f, w - gw, 0f, Color.argb(130, 255, 30, 45), Color.TRANSPARENT, Shader.TileMode.CLAMP)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        c.drawColor(Color.argb(244, 5, 5, 5))
        p.shader = left; c.drawRect(0f, 0f, w * 0.30f, h, p)
        p.shader = right; c.drawRect(w * 0.70f, 0f, w, h, p)
        p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = 1f * dens; p.color = Color.argb(16, 255, 60, 70)
        val step = 28f * dens
        var x = -h
        while (x < w) { c.drawLine(x, h, x + h * 0.6f, 0f, p); x += step }
        p.strokeWidth = 2f * dens; p.color = Color.argb(200, 255, 30, 45)
        c.drawLine(0f, 1f * dens, w, 1f * dens, p)
        c.drawLine(0f, h - 1f * dens, w, h - 1f * dens, p)
        p.style = Paint.Style.FILL
    }
}

/** Visualisasi performa: busur luar = CPU (frekuensi / frekuensi maks), busur dalam = RAM terpakai. */
class GaugeView(ctx: Context) : View(ctx) {
    var cpu: Float = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    var ram: Float = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }

    private val dens = ctx.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val rect = RectF()

    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f
        val outer = min(width, height) / 2f - 9f * dens
        val start = 135f; val sweep = 270f

        // tick di sekeliling busur luar
        val n = 40
        for (i in 0..n) {
            val f = i / n.toFloat()
            val a = Math.toRadians((start + sweep * f).toDouble())
            val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            p.strokeWidth = 1.4f * dens
            p.color = if (f <= cpu) Neon.RED else Color.argb(90, 255, 30, 45)
            c.drawLine(cx + ca * (outer + 3f * dens), cy + sa * (outer + 3f * dens),
                cx + ca * (outer + 7f * dens), cy + sa * (outer + 7f * dens), p)
        }

        fun arc(radius: Float, frac: Float, color: Int, w: Float) {
            rect.set(cx - radius, cy - radius, cx + radius, cy + radius)
            p.strokeWidth = w * dens
            p.color = Color.argb(70, 255, 30, 45)
            c.drawArc(rect, start, sweep, false, p)
            if (frac > 0.005f) { p.color = color; c.drawArc(rect, start, sweep * frac, false, p) }
        }
        arc(outer, cpu, Neon.RED, 5f)
        arc(outer * 0.82f, ram, Neon.RED_SOFT, 4f)
    }
}

/** Titik bidik kecil di tengah layar (overlay tidak bisa disentuh). */
class CrosshairView(ctx: Context) : View(ctx) {
    private val dens = ctx.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; color = Neon.RED
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val s = (40 * dens).toInt(); setMeasuredDimension(s, s)
    }

    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f
        val gap = 4f * dens; val len = 9f * dens
        p.strokeWidth = 4.5f * dens; p.color = Color.argb(90, 0, 0, 0)       // kontur gelap agar terlihat di latar terang
        for (pass in 0..1) {
            if (pass == 1) { p.strokeWidth = 2f * dens; p.color = Neon.RED }
            c.drawLine(cx, cy - gap, cx, cy - gap - len, p); c.drawLine(cx, cy + gap, cx, cy + gap + len, p)
            c.drawLine(cx - gap, cy, cx - gap - len, cy, p); c.drawLine(cx + gap, cy, cx + gap + len, cy, p)
        }
        p.style = Paint.Style.FILL; c.drawCircle(cx, cy, 1.6f * dens, p); p.style = Paint.Style.STROKE
    }
}
