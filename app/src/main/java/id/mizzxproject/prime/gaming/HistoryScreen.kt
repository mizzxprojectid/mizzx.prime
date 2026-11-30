package id.mizzxproject.prime.gaming

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.mizzxproject.prime.core.AppItem
import id.mizzxproject.prime.core.GameDb
import id.mizzxproject.prime.core.PrimeStore
import id.mizzxproject.prime.ui.*
import id.mizzxproject.prime.vvip.Feature
import id.mizzxproject.prime.vvip.Plans
import id.mizzxproject.prime.vvip.Tier
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private fun dayStart(t: Long): Long = Calendar.getInstance().apply {
    timeInMillis = t
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun fmtDur(sec: Int): String =
    if (sec >= 3600) "${sec / 3600} j ${(sec % 3600) / 60} m" else "${sec / 60} menit"

@Composable
fun HistoryScreen(store: PrimeStore, apps: List<AppItem>, tier: Tier, onUpsell: (Feature) -> Unit) {
    val full = tier.has(Feature.FULL_HISTORY)
    var list by remember { mutableStateOf(store.sessions()) }
    val labels = remember(apps) { apps.associate { it.pkg to it.label } + GameDb.initial.associate { it.pkg to it.name } }
    val dayMs = 86_400_000L
    val today = remember(list) { dayStart(System.currentTimeMillis()) }
    val days = remember(list) { (6 downTo 0).map { today - it * dayMs } }
    val mins = remember(list) { days.map { d -> list.filter { dayStart(it.start) == d }.sumOf { it.durSec } / 60f } }
    val week = list.filter { it.start >= days.first() }
    val weekMin = week.sumOf { it.durSec } / 60
    val temps = week.filter { it.avgTemp > 0f }.map { it.avgTemp }
    val dayFmt = remember { SimpleDateFormat("EEE", Locale("id", "ID")) }
    val rowFmt = remember { SimpleDateFormat("d MMM, HH:mm", Locale("id", "ID")) }
    val accent = Pal.accent

    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenTitle("Riwayat & Analisis", "Durasi main 7 hari terakhir")

        Panel {
            val maxM = maxOf(mins.maxOrNull() ?: 0f, 1f)
            Canvas(Modifier.fillMaxWidth().height(110.dp)) {
                val slot = size.width / 7f
                val barW = slot * 0.5f
                mins.forEachIndexed { i, m ->
                    val h = (size.height * (m / maxM)).coerceAtLeast(4.dp.toPx())
                    drawRoundRect(
                        color = if (i == 6) accent else accent.copy(alpha = 0.35f),
                        topLeft = Offset(slot * i + (slot - barW) / 2f, size.height - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
            }
            Row(Modifier.fillMaxWidth()) {
                days.forEach { d ->
                    Text(
                        dayFmt.format(Date(d)), Modifier.weight(1f), textAlign = TextAlign.Center,
                        color = Pal.muted, fontSize = 11.sp
                    )
                }
            }
        }

        Panel {
            CardLabel("Minggu ini")
            InfoRow("Total main", fmtDur(weekMin * 60))
            InfoRow("Jumlah sesi", "${week.size}")
            InfoRow("Suhu rata-rata", if (temps.isEmpty()) "-" else "%.1f°C".format(temps.average()))
            InfoRow("Baterai terpakai", "${week.sumOf { it.battUsed }}%")
        }

        if (full) {
            val perGame = list.groupBy { it.pkg }.map { (k, v) -> k to v.sumOf { it.durSec } }
                .sortedByDescending { it.second }.take(5)
            if (perGame.isNotEmpty()) {
                Panel {
                    CardLabel("Game paling sering")
                    perGame.forEach { (pkg, sec) -> InfoRow(labels[pkg] ?: pkg, fmtDur(sec), Pal.accent) }
                }
            }
        } else {
            Hint("Basic: ${Plans.BASIC_HISTORY_ROWS} sesi terakhir. Riwayat lengkap & statistik per game di paket Pro.")
            GhostButton("Buka riwayat lengkap", Modifier.fillMaxWidth()) { onUpsell(Feature.FULL_HISTORY) }
        }

        SectionLabel("Sesi terakhir")
        if (list.isEmpty()) {
            Hint("Belum ada sesi. Izinkan Usage Access dan aktifkan Background Monitor. Sesi di bawah 1 menit tidak dicatat.")
        }
        list.takeLast(if (full) 30 else Plans.BASIC_HISTORY_ROWS).reversed().forEach { s ->
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(labels[s.pkg] ?: s.pkg, Modifier.weight(1f), fontWeight = FontWeight.Medium)
                    Text(fmtDur(s.durSec), color = Pal.accent, fontSize = 13.sp)
                }
                Hint(rowFmt.format(Date(s.start)) + (if (s.avgTemp > 0f) " · %.1f°C".format(s.avgTemp) else "") + " · -${s.battUsed}%")
                if (s.ramBefore > 0 || s.tempBefore > 0f) {
                    GameAnalysis.summary(s).take(2).forEach { Hint(it, Pal.text) }
                }
            }
        }
        if (list.isNotEmpty()) GhostButton("Hapus riwayat", Modifier.fillMaxWidth()) { store.clearSessions(); list = emptyList() }
        Spacer(Modifier.height(8.dp))
    }
}
