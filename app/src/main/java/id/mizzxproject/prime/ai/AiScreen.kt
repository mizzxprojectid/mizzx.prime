package id.mizzxproject.prime.ai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.mizzxproject.prime.core.GameDb
import id.mizzxproject.prime.core.PrimeProfile
import id.mizzxproject.prime.dashboard.Live
import id.mizzxproject.prime.ui.*
import id.mizzxproject.prime.vvip.Feature
import id.mizzxproject.prime.vvip.Plans
import id.mizzxproject.prime.vvip.Tier
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** PRIME AI ENGINE: rekomendasi, pola, anomali, baseline, evaluasi, dan log keputusan. */
@Composable
fun AiScreen(live: Live?, tier: Tier, onUpsell: (Feature) -> Unit) {
    val ctx = LocalContext.current
    val full = tier.has(Feature.AI_INSIGHTS)
    var logTick by remember { mutableIntStateOf(0) }
    val fmt = remember { SimpleDateFormat("d MMM HH:mm", Locale("id", "ID")) }
    val decisions = remember(logTick, live?.snap?.time) {
        DecisionLogger.recent(ctx, if (full) 50 else Plans.BASIC_DECISION_ROWS)
    }

    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenTitle("PRIME AI ENGINE", "Analisis di perangkat. Tidak ada data dikirim ke server.")
        if (live == null) { Panel { Text("Mengumpulkan data...", color = Pal.muted) }; return@Column }

        Panel(glow = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CardLabel("Rekomendasi profil")
                Spacer(Modifier.weight(1f))
                Text("${live.rec.confidence}%", color = Pal.accent, fontWeight = FontWeight.SemiBold)
            }
            Text(live.rec.profile.label, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, color = Pal.accent)
            Meter(live.rec.confidence / 100f)
            live.rec.reasons.forEach { Hint("• $it", Pal.text) }
            Hint("Keyakinan adalah skor heuristik, bukan probabilitas statistik.")
        }

        Panel {
            CardLabel("Kondisi terkini (intelligence engine)")
            InfoRow("RAM", "${live.snap.ramPct}%")
            InfoRow("Suhu baterai", "%.1f°C".format(live.snap.tempC))
            InfoRow("Baterai", "${live.snap.battPct}%" + if (live.snap.charging) " · mengisi" else "")
            InfoRow("Thermal", live.snap.thermal.label, levelColor(live.snap.thermal.rank))
            InfoRow("Konteks", if (live.snap.game != null) "Bermain game" else "Harian")
        }

        if (!full) {
            Panel {
                CardLabel("Wawasan lengkap")
                Hint("Pola penggunaan, deteksi anomali, baseline historis, dan seluruh log keputusan ada di paket Experience.")
                GhostButton("Buka wawasan lengkap", Modifier.fillMaxWidth()) { onUpsell(Feature.AI_INSIGHTS) }
            }
        } else {
            val p = live.pattern
            Panel {
                CardLabel("Pola penggunaan (pattern detector)")
                if (p.sessionCount == 0) Hint("Belum ada sesi game tercatat.")
                else {
                    InfoRow("Sesi tercatat", "${p.sessionCount}")
                    InfoRow("Rata-rata durasi", "${p.avgSessionMin} menit")
                    InfoRow("Game utama", p.topGamePkg?.let { k -> GameDb.initial.firstOrNull { it.pkg == k }?.name ?: k } ?: "-")
                    InfoRow("Jam bermain", if (p.peakHours.isEmpty()) "Data belum cukup (min. 3 sesi)" else p.peakHours.joinToString(", ") { "%02d:00".format(it) })
                }
            }

            Panel {
                CardLabel("Anomali (anomaly detector)")
                if (live.anomalies.isEmpty()) Text("Tidak ada kondisi tidak normal.", color = Pal.ok, fontSize = 13.sp)
                live.anomalies.forEach { Text("• ${it.detail}", color = if (it.severity >= 3) Pal.danger else Pal.warn, fontSize = 13.sp) }
            }

            Panel {
                CardLabel("Baseline historis (learning engine)")
                listOf("idle" to "Harian", "game" to "Game").forEach { (k, name) ->
                    val b = LearningEngine.baseline(ctx, k)
                    if (b == null) InfoRow(name, "Mengumpulkan (${LearningEngine.baselineCount(ctx, k)}/5)")
                    else InfoRow(name, "RAM %.0f±%.0f%% · %.1f±%.1f°C · n=%d".format(b.ramMean, b.ramStd, b.tempMean, b.tempStd, b.n))
                }
            }

            Panel {
                CardLabel("Hasil evaluasi profil (learning evaluator)")
                PrimeProfile.values().forEach { pr ->
                    val (s, n) = LearningEngine.profileScore(ctx, pr)
                    InfoRow(pr.tag, if (n == 0) "Belum ada evaluasi" else "${(s * 100).toInt()}% efektif dari $n")
                }
            }
        }

        SectionLabel("Log keputusan")
        if (decisions.isEmpty()) Hint("Belum ada keputusan tercatat.")
        decisions.forEach { d ->
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(d.profile.tag.uppercase(), color = Pal.accent, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    Spacer(Modifier.width(8.dp))
                    StatusPill(d.source, Pal.muted)
                    Spacer(Modifier.weight(1f))
                    Text(fmt.format(Date(d.time)), color = Pal.muted, fontSize = 11.sp)
                }
                Text(d.reason, fontSize = 13.sp)
            }
        }
        if (!full) Hint("Basic: ${Plans.BASIC_DECISION_ROWS} keputusan terakhir.")
        if (decisions.isNotEmpty()) GhostButton("Hapus log keputusan", Modifier.fillMaxWidth()) {
            DecisionLogger.clear(ctx); logTick++
        }
        Spacer(Modifier.height(8.dp))
    }
}
