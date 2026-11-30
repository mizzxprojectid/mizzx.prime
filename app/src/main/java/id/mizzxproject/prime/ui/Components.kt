package id.mizzxproject.prime.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.mizzxproject.prime.core.PrimeProfile
import id.mizzxproject.prime.vvip.Feature
import id.mizzxproject.prime.vvip.Tier

@Composable
fun accentSwitchColors() = SwitchDefaults.colors(
    checkedTrackColor = Pal.accent, checkedThumbColor = Pal.onAccent,
    uncheckedTrackColor = Pal.surfaceHi, uncheckedThumbColor = Pal.muted,
    uncheckedBorderColor = Pal.line
)

/** Kartu premium: latar hitam hangat, garis emas tipis. [glow] = garis gradasi emas. */
@Composable
fun Panel(modifier: Modifier = Modifier, glow: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val border: Brush = if (glow) Pal.brush() else SolidColor(Pal.line)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Pal.surface,
        border = BorderStroke(1.dp, border)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
    }
}

@Composable
fun ScreenTitle(title: String, subtitle: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        if (subtitle != null) Text(subtitle, color = Pal.muted, fontSize = 13.sp)
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text.uppercase(), color = Pal.accent,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(top = 8.dp)
    )
}

@Composable
fun CardLabel(text: String) {
    Text(text.uppercase(), color = Pal.muted, style = MaterialTheme.typography.labelLarge)
}

@Composable
fun Hint(text: String, color: Color = Pal.muted) {
    Text(text, color = color, fontSize = 12.sp, lineHeight = 17.sp)
}

@Composable
fun InfoRow(label: String, value: String, valueColor: Color = Pal.text) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = Pal.muted, fontSize = 13.sp)
        Text(value, color = valueColor, fontWeight = FontWeight.Medium, fontSize = 14.sp, textAlign = TextAlign.End)
    }
}

@Composable
fun StatusPill(text: String, color: Color = Pal.accent) {
    Text(
        text.uppercase(), color = color, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp,
        modifier = Modifier
            .border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 3.dp)
    )
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier
            .height(48.dp)
            .clip(shape)
            .background(if (enabled) Pal.brush() else SolidColor(Pal.surfaceHi))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp,
            color = if (enabled) Pal.onAccent else Pal.muted, textAlign = TextAlign.Center
        )
    }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier
            .height(48.dp)
            .clip(shape)
            .border(1.dp, if (enabled) Pal.accent.copy(alpha = 0.45f) else Pal.line, shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (enabled) Pal.text else Pal.muted, textAlign = TextAlign.Center, fontSize = 14.sp)
    }
}

@Composable
fun ChoiceRow(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, o ->
            FilterChip(
                selected = selected == i, onClick = { onSelect(i) }, label = { Text(o) },
                shape = RoundedCornerShape(10.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Pal.accent, selectedLabelColor = Pal.onAccent,
                    containerColor = Pal.surface, labelColor = Pal.muted
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true, selected = selected == i,
                    borderColor = Pal.line, selectedBorderColor = Pal.accent
                )
            )
        }
    }
}

@Composable
fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange, colors = accentSwitchColors())
    }
}

/** Toggle yang terkunci bila paket belum cukup: ketuk memunculkan dialog upgrade. */
@Composable
fun GatedToggle(
    label: String, feature: Feature, tier: Tier, checked: Boolean,
    onUpsell: (Feature) -> Unit, onChange: (Boolean) -> Unit
) {
    val ok = tier.has(feature)
    ToggleRow(if (ok) label else "$label · ${feature.min.label}", checked && ok) { on ->
        if (ok) onChange(on) else onUpsell(feature)
    }
}

/** Batang meter tipis dengan isi gradasi emas (atau warna peringatan). */
@Composable
fun Meter(ratio: Float, color: Color? = null) {
    val fill: Brush = if (color != null) SolidColor(color) else Pal.brush()
    Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(Pal.surfaceHi)) {
        Box(Modifier.fillMaxWidth(ratio.coerceIn(0.01f, 1f)).fillMaxHeight().background(fill))
    }
}

@Composable
fun MeterCard(title: String, value: String, ratio: Float, sub: String? = null, color: Color? = null) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CardLabel(title)
            Spacer(Modifier.weight(1f))
            Text(value, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(4.dp))
        Meter(ratio, color)
        if (sub != null) Hint(sub)
    }
}

/** Grafik garis sederhana dengan area gradasi. */
@Composable
fun Spark(title: String, data: List<Float>, unit: String, fmt: String = "%.1f") {
    val cur = data.lastOrNull()
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CardLabel(title)
            Spacer(Modifier.weight(1f))
            Text((cur?.let { fmt.format(it) } ?: "-") + " $unit", fontWeight = FontWeight.Medium)
        }
        if (data.size > 1) {
            Hint("min ${fmt.format(data.min())} · rata-rata ${fmt.format(data.average())} · maks ${fmt.format(data.max())}")
        }
        val a = Pal.accent
        val aHi = Pal.accentHi
        Canvas(Modifier.fillMaxWidth().height(64.dp)) {
            if (data.size > 1) {
                val lo = data.min()
                val hi = data.max()
                val rng = (hi - lo).coerceAtLeast(0.001f)
                val line = Path()
                data.forEachIndexed { i, v ->
                    val x = size.width * i / (data.size - 1)
                    val y = size.height * 0.92f * (1f - (v - lo) / rng) + size.height * 0.04f
                    if (i == 0) line.moveTo(x, y) else line.lineTo(x, y)
                }
                val area = Path().apply {
                    addPath(line)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(area, Brush.verticalGradient(listOf(a.copy(alpha = 0.28f), Color.Transparent)))
                drawPath(line, Brush.horizontalGradient(listOf(a, aHi)), style = Stroke(width = 4f, cap = StrokeCap.Round))
            }
        }
    }
}

/** Tombol BOOST besar: cincin skor emas, denyut halus saat siaga, putar saat bekerja. */
@Composable
fun PrimeBoostButton(score: Int, busy: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val anim by animateFloatAsState(targetValue = score / 100f, animationSpec = tween(900), label = "score")
    val inf = rememberInfiniteTransition(label = "boost")
    val pulse by inf.animateFloat(
        initialValue = 1f, targetValue = 1.045f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )
    val spin by inf.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "spin"
    )
    val glow = Pal.accent
    val ringBrush = Pal.brush()
    val track = Pal.line
    Box(Modifier.size(232.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(listOf(glow.copy(alpha = 0.20f), Color.Transparent)),
                radius = size.minDimension / 2f
            )
            val stroke = 6.dp.toPx()
            val inset = 14.dp.toPx()
            val tl = Offset(inset, inset)
            val sz = Size(size.width - inset * 2, size.height - inset * 2)
            drawArc(
                color = track, startAngle = 0f, sweepAngle = 360f, useCenter = false,
                topLeft = tl, size = sz, style = Stroke(width = stroke)
            )
            if (busy) {
                drawArc(
                    brush = ringBrush, startAngle = spin, sweepAngle = 90f, useCenter = false,
                    topLeft = tl, size = sz, style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            } else {
                drawArc(
                    brush = ringBrush, startAngle = -90f, sweepAngle = 360f * anim, useCenter = false,
                    topLeft = tl, size = sz, style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        Box(
            Modifier
                .size(152.dp)
                .scale(if (busy) 1f else pulse)
                .clip(CircleShape)
                .background(if (enabled) Pal.brush() else SolidColor(Pal.surfaceHi))
                .clickable(enabled = enabled && !busy, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (busy) "···" else "BOOST",
                    fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold,
                    fontSize = 28.sp, letterSpacing = 4.sp,
                    color = if (enabled) Pal.onAccent else Pal.muted
                )
                Text(
                    if (busy) "Memproses" else "Skor ${(anim * 100).toInt()}",
                    fontSize = 11.sp, letterSpacing = 1.sp,
                    color = (if (enabled) Pal.onAccent else Pal.muted).copy(alpha = 0.75f)
                )
            }
        }
    }
}

/** Kartu pilihan mode performa. */
@Composable
fun ModeCard(p: PrimeProfile, selected: Boolean, locked: Boolean, onClick: () -> Unit) {
    val border: Brush = if (selected) Pal.brush() else SolidColor(Pal.line)
    Surface(
        shape = RoundedCornerShape(18.dp), color = if (selected) Pal.surfaceHi else Pal.surface,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, border),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        p.label, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
                        color = if (selected) Pal.accent else Pal.text
                    )
                    StatusPill(p.tag, if (selected) Pal.accent else Pal.muted)
                }
                Hint(p.desc)
            }
            if (locked) Text("Experience", color = Pal.muted, fontSize = 11.sp)
            else if (selected) Text("AKTIF", color = Pal.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
        }
    }
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onChange, singleLine = true,
        placeholder = { Text("Cari aplikasi", color = Pal.muted) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Pal.accent, unfocusedBorderColor = Pal.line, cursorColor = Pal.accent,
            focusedContainerColor = Pal.surface, unfocusedContainerColor = Pal.surface,
            focusedTextColor = Pal.text, unfocusedTextColor = Pal.text
        )
    )
}

/** Warna status untuk level suhu / skor. */
fun levelColor(rank: Int): Color = when (rank) {
    0 -> Pal.ok
    1 -> Pal.warn
    else -> Pal.danger
}
