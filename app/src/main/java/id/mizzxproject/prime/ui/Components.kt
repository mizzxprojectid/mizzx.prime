package id.mizzxproject.prime.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun accentSwitchColors() = SwitchDefaults.colors(
    checkedTrackColor = Pal.accent, checkedThumbColor = Pal.onAccent,
    uncheckedTrackColor = Pal.surfaceHi, uncheckedThumbColor = Pal.muted,
    uncheckedBorderColor = Pal.line
)

@Composable
fun accentSliderColors() = SliderDefaults.colors(
    thumbColor = Pal.accent, activeTrackColor = Pal.accent, inactiveTrackColor = Pal.line
)

/** Kartu cyberpunk: sudut miring, garis neon tipis. [glow] = garis gradasi neon. */
@Composable
fun Panel(modifier: Modifier = Modifier, glow: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val border: Brush = if (glow) Pal.neon() else SolidColor(Pal.line)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = cut(),
        color = Pal.surface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, border)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
    }
}

@Composable
fun ScreenTitle(title: String, subtitle: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, color = Pal.text)
        if (subtitle != null) Text(subtitle.uppercase(), color = Pal.accent, fontSize = 11.sp, letterSpacing = 2.sp, fontFamily = FontFamily.Monospace)
    }
}

/** Judul seksi: balok neon + teks + garis. */
@Composable
fun SectionLabel(text: String) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(4.dp).height(14.dp).background(Pal.accent))
        Spacer(Modifier.width(8.dp))
        Text(text.uppercase(), color = Pal.text, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(Pal.line, Color.Transparent))))
    }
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
        text.uppercase(), color = color, fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp, fontFamily = FontFamily.Monospace,
        modifier = Modifier
            .border(1.dp, color.copy(alpha = 0.7f), cut(6.dp, 6.dp))
            .background(color.copy(alpha = 0.08f), cut(6.dp, 6.dp))
            .padding(horizontal = 9.dp, vertical = 3.dp)
    )
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = cut(14.dp, 14.dp)
    Box(
        modifier
            .height(48.dp)
            .clip(shape)
            .background(if (enabled) Pal.brush() else SolidColor(Pal.surfaceHi))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text.uppercase(), fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, fontFamily = FontFamily.Monospace,
            color = if (enabled) Pal.onAccent else Pal.muted, textAlign = TextAlign.Center, fontSize = 13.sp
        )
    }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = cut(14.dp, 14.dp)
    Box(
        modifier
            .height(48.dp)
            .clip(shape)
            .border(1.dp, if (enabled) Pal.accent.copy(alpha = 0.55f) else Pal.line, shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text.uppercase(), color = if (enabled) Pal.text else Pal.muted, textAlign = TextAlign.Center,
            fontSize = 12.sp, letterSpacing = 1.2.sp, fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange, colors = accentSwitchColors())
    }
}

