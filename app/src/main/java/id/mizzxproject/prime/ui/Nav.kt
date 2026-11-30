package id.mizzxproject.prime.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.mizzxproject.prime.vvip.Tier

/** Indeks layar. Bilah bawah: NEXTGEN, PRIME, BOOST, GAME, MENU. Sisanya lewat MENU. */
object Dest {
    const val DASH = 0
    const val BOOST = 1
    const val GAME = 2
    const val AI = 3
    const val MENU = 4
    const val THERMAL = 5
    const val TOUCH = 6
    const val HISTORY = 7
    const val VVIP = 8
    const val SETTINGS = 9
    const val GAME_PICKER = 10
    const val NEXTGEN = 11
    const val HOME = 12

    /** Layar awal setelah intro sinematik: Game Space. (HOME lama dipertahankan agar indeks stabil.) */
    const val START = NEXTGEN

    fun root(d: Int) = when (d) {
        NEXTGEN, DASH, BOOST, GAME -> d
        GAME_PICKER -> GAME
        else -> MENU
    }

    fun back(d: Int) = when (d) {
        GAME_PICKER -> GAME
        THERMAL, TOUCH, HISTORY, VVIP, SETTINGS, AI -> MENU
        else -> NEXTGEN
    }
}

private val bottomItems = listOf(
    "NEXTGEN" to Dest.NEXTGEN,
    "PRIME" to Dest.DASH,
    "BOOST" to Dest.BOOST,
    "GAME" to Dest.GAME,
    "MENU" to Dest.MENU
)

@Composable
fun BottomBar(current: Int, onSelect: (Int) -> Unit) {
    val sel = Dest.root(current)
    Column(Modifier.background(Pal.bg).navigationBarsPadding()) {
        HorizontalDivider(color = Pal.line)
        Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            bottomItems.forEach { (label, dest) ->
                val on = sel == dest
                Column(
                    Modifier.weight(1f).fillMaxHeight().clickable { onSelect(dest) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        label, fontSize = 11.sp, letterSpacing = 1.4.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (on) Pal.accent else Pal.muted, maxLines = 1
                    )
                    Spacer(Modifier.height(5.dp))
                    Box(
                        Modifier.height(2.dp).width(20.dp).clip(RoundedCornerShape(2.dp))
                            .background(if (on) Pal.accent else Color.Transparent)
                    )
                }
            }
        }
    }
}

@Composable
fun MenuTab(tier: Tier, onGo: (Int) -> Unit) {
    val rows = listOf(
        Triple("Smart Thermal & Thermal Guard", "Suhu CPU/GPU, level, dan respons perlindungan", Dest.THERMAL),
        Triple("Prime AI", "Rekomendasi, pola pemakaian, dan deteksi anomali", Dest.AI),
        Triple("Prime Touch", "Refresh rate, resolusi, dukungan layar, input", Dest.TOUCH),
        Triple("Riwayat & Analisis Game", "Durasi main, sebelum/sesudah, statistik", Dest.HISTORY),
        Triple("Prime VVIP", "Paket kamu: ${tier.label}", Dest.VVIP),
        Triple("Pengaturan & Izin", "Tampilan, pemantauan, izin, Shizuku", Dest.SETTINGS)
    )
    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ScreenTitle("Menu")
        rows.forEach { (title, desc, dest) ->
            Surface(
                shape = RoundedCornerShape(16.dp), color = Pal.surface,
                border = BorderStroke(1.dp, Pal.line),
                modifier = Modifier.fillMaxWidth().clickable { onGo(dest) }
            ) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(title, fontWeight = FontWeight.Medium)
                        Hint(desc)
                    }
                    Text("›", color = Pal.accent, fontSize = 22.sp)
                }
            }
        }
    }
}
