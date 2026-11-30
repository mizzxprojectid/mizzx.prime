package id.mizzxproject.prime.ui

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Palet Luxury VVIP: hitam elegan dengan aksen champagne gold. Varian emas bisa dipilih (paket Pro). */
object Pal {
    var bg by mutableStateOf(Color(0xFF050505))
    var surface by mutableStateOf(Color(0xFF0E0D0B))
    var surfaceHi by mutableStateOf(Color(0xFF181611))
    var line by mutableStateOf(Color(0xFF2E2819))
    var accent by mutableStateOf(Color(0xFFDDBF84))
    var accentHi by mutableStateOf(Color(0xFFF7E7CE))
    var accentLo by mutableStateOf(Color(0xFFA9843F))
    val text = Color(0xFFF5EFE4)
    val muted = Color(0xFF9C9482)
    val onAccent = Color(0xFF1A1405)
    val danger = Color(0xFFE5736B)
    val ok = Color(0xFF8FCB9B)
    val warn = Color(0xFFE6B655)

    class Accent(val name: String, val base: Color, val hi: Color, val lo: Color)

    val accents = listOf(
        Accent("Champagne Gold", Color(0xFFDDBF84), Color(0xFFF7E7CE), Color(0xFFA9843F)),
        Accent("Rose Gold", Color(0xFFE3B4A0), Color(0xFFF6DCCF), Color(0xFFA9715B)),
        Accent("Platinum", Color(0xFFD3D7DE), Color(0xFFF2F4F7), Color(0xFF8B919C)),
        Accent("Royal Amber", Color(0xFFF0B24D), Color(0xFFFFDE9C), Color(0xFFB07414)),
        Accent("Bronze", Color(0xFFC9915A), Color(0xFFE9C79E), Color(0xFF8A5A2B))
    )

    fun apply(accentIdx: Int, amoled: Boolean) {
        val a = accents[accentIdx.coerceIn(0, accents.size - 1)]
        accent = a.base; accentHi = a.hi; accentLo = a.lo
        if (amoled) {
            bg = Color(0xFF000000); surface = Color(0xFF080807)
            surfaceHi = Color(0xFF12110D); line = Color(0xFF241F13)
        } else {
            bg = Color(0xFF050505); surface = Color(0xFF0E0D0B)
            surfaceHi = Color(0xFF181611); line = Color(0xFF2E2819)
        }
    }

    fun brush(): Brush = Brush.linearGradient(listOf(accentHi, accent, accentLo))
}

private val serif = FontFamily.Serif

private val type = Typography(
    headlineMedium = Typography().headlineMedium.copy(
        fontFamily = serif, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, letterSpacing = 0.5.sp
    ),
    titleLarge = Typography().titleLarge.copy(fontFamily = serif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
    titleMedium = Typography().titleMedium.copy(fontWeight = FontWeight.Medium, fontSize = 15.sp),
    labelLarge = Typography().labelLarge.copy(fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 1.4.sp),
    bodyLarge = Typography().bodyLarge.copy(fontSize = 14.sp),
    bodyMedium = Typography().bodyMedium.copy(fontSize = 14.sp)
)

private val shapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp)
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = Pal.accent, onPrimary = Pal.onAccent,
        secondary = Pal.accent, onSecondary = Pal.onAccent,
        background = Pal.bg, onBackground = Pal.text,
        surface = Pal.surface, onSurface = Pal.text,
        surfaceVariant = Pal.surfaceHi, onSurfaceVariant = Pal.muted,
        surfaceContainer = Pal.surface, surfaceContainerHigh = Pal.surfaceHi,
        outline = Pal.line, outlineVariant = Pal.line,
        error = Pal.danger
    )
    MaterialTheme(colorScheme = scheme, typography = type, shapes = shapes, content = content)
}
