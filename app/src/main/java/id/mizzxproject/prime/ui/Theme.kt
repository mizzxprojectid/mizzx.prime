package id.mizzxproject.prime.ui

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Palet Cyberpunk: hitam kebiruan, neon cyan (bisa diganti) dan magenta sebagai aksen kedua. */
object Pal {
    val bg = Color(0xFF04050A)
    val surface = Color(0xFF0A0E18)
    val surfaceHi = Color(0xFF111827)
    val line = Color(0xFF1E2A40)
    var accent by mutableStateOf(Color(0xFF00F0FF))
    var accentHi by mutableStateOf(Color(0xFF9CF8FF))
    var accentLo by mutableStateOf(Color(0xFF0090B8))
    val hot = Color(0xFFFF2BD6)
    val text = Color(0xFFE8F4FF)
    val muted = Color(0xFF7C8AA5)
    val onAccent = Color(0xFF021014)
    val danger = Color(0xFFFF3B5C)
    val ok = Color(0xFF39FF88)
    val warn = Color(0xFFFCEE0A)

    class Accent(val name: String, val base: Color, val hi: Color, val lo: Color)

    val accents = listOf(
        Accent("Cyber Cyan", Color(0xFF00F0FF), Color(0xFF9CF8FF), Color(0xFF0090B8)),
        Accent("Neon Magenta", Color(0xFFFF2BD6), Color(0xFFFF9BEA), Color(0xFFA8008D)),
        Accent("Toxic Green", Color(0xFF39FF88), Color(0xFFA8FFCB), Color(0xFF0F9B4C)),
        Accent("Volt Yellow", Color(0xFFFCEE0A), Color(0xFFFFF79A), Color(0xFFA89B00)),
        Accent("Plasma Red", Color(0xFFFF3B5C), Color(0xFFFF9AAB), Color(0xFFA3001F))
    )

    fun apply(idx: Int) {
        val a = accents[idx.coerceIn(0, accents.size - 1)]
        accent = a.base; accentHi = a.hi; accentLo = a.lo
    }

    fun brush(): Brush = Brush.horizontalGradient(listOf(accentLo, accent, accentHi))
    fun neon(): Brush = Brush.horizontalGradient(listOf(accent, hot))
}

/** Bentuk khas cyberpunk: sudut kanan-atas dan kiri-bawah dipotong miring. */
fun cut(tr: Dp = 14.dp, bl: Dp = 14.dp) =
    CutCornerShape(topStart = 0.dp, topEnd = tr, bottomEnd = 0.dp, bottomStart = bl)

private val mono = FontFamily.Monospace

private val type = Typography(
    headlineMedium = Typography().headlineMedium.copy(
        fontFamily = mono, fontWeight = FontWeight.Bold, fontSize = 24.sp, letterSpacing = 1.sp
    ),
    titleLarge = Typography().titleLarge.copy(fontFamily = mono, fontWeight = FontWeight.Bold, fontSize = 20.sp),
    titleMedium = Typography().titleMedium.copy(fontWeight = FontWeight.Medium, fontSize = 15.sp),
    labelLarge = Typography().labelLarge.copy(
        fontFamily = mono, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 1.6.sp
    ),
    bodyLarge = Typography().bodyLarge.copy(fontSize = 14.sp),
    bodyMedium = Typography().bodyMedium.copy(fontSize = 14.sp)
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = Pal.accent, onPrimary = Pal.onAccent,
        secondary = Pal.hot, onSecondary = Pal.onAccent,
        background = Pal.bg, onBackground = Pal.text,
        surface = Pal.surface, onSurface = Pal.text,
        surfaceVariant = Pal.surfaceHi, onSurfaceVariant = Pal.muted,
        surfaceContainer = Pal.surface, surfaceContainerHigh = Pal.surfaceHi,
        outline = Pal.line, outlineVariant = Pal.line,
        error = Pal.danger
    )
    MaterialTheme(colorScheme = scheme, typography = type, content = content)
}
