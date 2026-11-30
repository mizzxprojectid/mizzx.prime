package id.mizzxproject.prime.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.mizzxproject.prime.boost.BoostEngine
import id.mizzxproject.prime.boost.ProfileManager
import id.mizzxproject.prime.core.DeviceReader
import id.mizzxproject.prime.core.GameDb
import id.mizzxproject.prime.core.PrimeStore
import id.mizzxproject.prime.service.PrimeState
import id.mizzxproject.prime.ui.*
import id.mizzxproject.prime.vvip.Tier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** PRIME DASHBOARD */
@Composable
fun DashboardScreen(live: Live?, tele: TeleHistory, store: PrimeStore, tier: Tier, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var boosting by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenTitle("PRIME DASHBOARD", "Kondisi perangkat saat ini")
        if (live == null) {
            Panel { Text("Membaca kondisi perangkat...", color = Pal.muted) }
            return@Column
        }
        val st = live.stats
        val th = live.thermal
        val profile = store.profile
        val game = PrimeState.activeGame
        val gameName = game?.let { g -> GameDb.initial.firstOrNull { it.pkg == g }?.name ?: g }

        // ---- BOOST
        Panel(glow = true) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                PrimeBoostButton(live.score, boosting) {
                    scope.launch {
                        boosting = true
                        val r = withContext(Dispatchers.Default) { BoostEngine.quickBoost(ctx, store) }
                        msg = r.message
                        onChanged()
                        boosting = false
                    }
                }
                Text(
                    Perf.label(live.score).uppercase(), color = Pal.accent,
                    fontWeight = FontWeight.SemiBold, letterSpacing = 3.sp, fontSize = 13.sp
                )
                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(profile.label, Pal.accent)
                    StatusPill(th.level.label, levelColor(th.level.rank))
                }
                if (msg.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(msg, color = Pal.accent, fontSize = 12.sp, textAlign = TextAlign.Center)
                }
            }
        }

        // ---- status
        Panel {
            CardLabel("Status")
            InfoRow(
                "Gaming Mode",
                if (game != null) "Aktif · $gameName" else "Nonaktif",
                if (game != null) Pal.accent else Pal.muted
            )
            InfoRow(
                "Optimizer",
                when {
                    boosting -> "Bekerja"
                    !live.guard.allowBoost -> "Dilindungi Thermal Guard"
                    store.lastBoostAt == 0L -> "Siap"
                    else -> "Siap · boost ${(System.currentTimeMillis() - store.lastBoostAt) / 60_000L} menit lalu"
                },
                if (!live.guard.allowBoost) Pal.danger else Pal.text
            )
            InfoRow("Profil aktif", profile.label)
            InfoRow(
                "Background Monitor",
                if (PrimeState.monitorRunning) "Berjalan" else "Mati",
                if (PrimeState.monitorRunning) Pal.ok else Pal.muted
            )
        }

        // ---- rekomendasi AI
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CardLabel("Rekomendasi PRIME AI")
                Spacer(Modifier.weight(1f))
                Text("${live.rec.confidence}%", color = Pal.accent, fontWeight = FontWeight.SemiBold)
            }
            Text(live.rec.profile.label, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = Pal.accent)
            live.rec.reasons.take(2).forEach { Hint(it) }
            if (live.rec.profile != profile) {
                val ok = ProfileManager.allowed(tier, live.rec.profile)
                GhostButton(
                    if (ok) "Gunakan rekomendasi" else "Gunakan rekomendasi · Experience",
                    Modifier.fillMaxWidth(), enabled = ok
                ) {
                    if (ProfileManager.select(store, tier, live.rec.profile)) onChanged()
                }
            }
        }

        // ---- perangkat
        Panel {
            CardLabel("Perangkat")
            InfoRow("Model", DeviceReader.deviceName())
            InfoRow("Android", DeviceReader.androidVersion())
            InfoRow("Chipset", DeviceReader.chipset())
        }

        // ---- RAM
        MeterCard(
            "RAM", "${st.ramUsedMb} / ${st.ramTotalMb} MB", st.ramPct / 100f,
            sub = "Terpakai ${st.ramPct}% · tersedia ${st.ramAvailMb} MB" + if (st.lowMemory) " · memori sistem rendah" else "",
            color = if (st.ramPct >= 90) Pal.danger else null
        )

        // ---- baterai
        Panel {
            CardLabel("Baterai")
            InfoRow("Level", "${st.battPct}%" + if (st.charging) " · mengisi" else "")
            InfoRow("Suhu", "%.1f°C".format(st.battTempC), levelColor(if (st.battTempC >= store.alertTemp) 2 else if (st.battTempC >= store.alertTemp - 3) 1 else 0))
            InfoRow("Kesehatan", st.health)
            InfoRow("Arus / Tegangan", "${st.currentMa} mA · ${st.voltageMv} mV")
        }

        // ---- thermal
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CardLabel("Thermal")
                Spacer(Modifier.weight(1f))
                Text(th.level.label, color = levelColor(th.level.rank), fontWeight = FontWeight.SemiBold)
            }
            InfoRow("Status sistem", id.mizzxproject.prime.thermal.SmartThermal.systemLabel(th.systemStatus))
            InfoRow("CPU", th.cpuC?.let { "%.0f°C".format(it) } ?: "N/A")
            InfoRow("GPU", th.gpuC?.let { "%.0f°C".format(it) } ?: "N/A")
            Hint(live.guard.message)
        }

        // ---- layar
        Panel {
            CardLabel("Layar")
            InfoRow("Refresh rate saat ini", if (live.display.refreshHz > 0) "${live.display.refreshHz} Hz" else "N/A")
            InfoRow(
                "Didukung",
                if (live.display.rates.isEmpty()) "N/A" else live.display.rates.joinToString(" / ") { "$it" } + " Hz"
            )
        }

        // ---- grafik
        SectionLabel("Telemetri live")
        Spark("RAM terpakai", tele.ram, "%", "%.0f")
        Spark("CPU (core tertinggi)", tele.cpu, "MHz", "%.0f")
        Spark(if (live.thermal.cpuC != null) "Suhu CPU" else "Suhu baterai", tele.temp, "°C", "%.1f")
        Spacer(Modifier.height(8.dp))
    }
}
