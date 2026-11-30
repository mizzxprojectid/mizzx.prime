package id.mizzxproject.prime.thermal

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.mizzxproject.prime.core.Perms
import id.mizzxproject.prime.core.PrimeStore
import id.mizzxproject.prime.dashboard.Live
import id.mizzxproject.prime.shizuku.ShizukuBridge
import id.mizzxproject.prime.shizuku.ShizukuState
import id.mizzxproject.prime.ui.*

/** SMART THERMAL + PRIME THERMAL GUARD */
@Composable
fun ThermalScreen(live: Live?, store: PrimeStore, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    val temps = listOf(40, 42, 45)
    var tempIdx by remember { mutableIntStateOf(temps.indexOf(store.alertTemp).coerceAtLeast(0)) }

    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenTitle("SMART THERMAL", "Thermal Guard aktif di semua paket")
        if (live == null) { Panel { Text("Membaca suhu...", color = Pal.muted) }; return@Column }
        val th = live.thermal

        Panel(glow = true) {
            CardLabel("Level saat ini")
            Text(
                th.level.label, style = MaterialTheme.typography.headlineMedium,
                color = levelColor(th.level.rank)
            )
            Hint(live.guard.message)
            InfoRow("Intensitas optimasi", "${live.guard.intensityPct}%")
            InfoRow("Tindakan tambahan", if (live.guard.allowExtra) "Diizinkan" else "Dihentikan")
            InfoRow("Profil efektif", live.guard.effectiveProfile.label)
        }

        Panel {
            CardLabel("Monitoring suhu")
            InfoRow("Baterai", "%.1f°C".format(th.battTempC))
            InfoRow("CPU", th.cpuC?.let { "%.0f°C".format(it) } ?: "N/A")
            InfoRow("GPU", th.gpuC?.let { "%.0f°C".format(it) } ?: "N/A")
            InfoRow("Skin / casing", th.skinC?.let { "%.0f°C".format(it) } ?: "N/A")
            InfoRow("Status sistem Android", SmartThermal.systemLabel(th.systemStatus))
            InfoRow("Sumber CPU/GPU", when (th.source) {
                "sysfs" -> "sysfs"
                "shizuku" -> "Shizuku"
                else -> "Tidak tersedia"
            })
            if (th.cpuC == null && th.gpuC == null) {
                Hint("Suhu CPU/GPU tidak bisa dibaca app biasa di HP ini. Aktifkan Shizuku di bawah untuk mencobanya lewat dumpsys thermalservice.")
            }
        }

        SectionLabel("Respons Thermal Guard")
        Panel {
            val rows = listOf(
                Triple("Normal", "Optimasi sesuai profil", ThermalLevel.NORMAL),
                Triple("Suhu meningkat", "Kurangi intensitas optimasi", ThermalLevel.RISING),
                Triple("Thermal warning", "Hentikan tindakan tambahan", ThermalLevel.WARNING),
                Triple("Thermal critical", "Prioritaskan perlindungan perangkat", ThermalLevel.CRITICAL)
            )
            rows.forEach { (name, act, lvl) ->
                val on = th.level == lvl
                InfoRow(name, act, if (on) levelColor(lvl.rank) else Pal.muted)
            }
            InfoRow("Suhu kembali normal", "Evaluasi ulang profil", Pal.muted)
        }

        Panel {
            CardLabel("Ambang suhu baterai")
            val w = store.alertTemp
            Text("Peringatan mulai dari")
            ChoiceRow(temps.map { "$it°C" }, tempIdx) { tempIdx = it; store.alertTemp = temps[it]; onChanged() }
            Hint("Meningkat ≥ ${w - 3}°C · Warning ≥ $w°C · Critical ≥ ${w + 4}°C. CPU/GPU: 70 / 80 / 90°C. Turun level butuh margin 2°C.")
        }

        Panel {
            CardLabel("Perlindungan optimasi berlebihan")
            val block = ThermalGuard.overOptimizationBlock()
            InfoRow("Status", if (block == null) "Siap" else "Ditahan", if (block == null) Pal.ok else Pal.warn)
            if (block != null) Hint(block)
            Hint("Jeda minimal 20 detik antar optimasi, maksimal 6 kali per 10 menit.")
        }

        Panel {
            CardLabel("Shizuku")
            val state = ShizukuBridge.state()
            InfoRow(
                "Status",
                when (state) {
                    ShizukuState.READY -> "Aktif"
                    ShizukuState.NEEDS_PERMISSION -> "Perlu izin"
                    ShizukuState.UNAVAILABLE -> if (ShizukuBridge.managerInstalled(ctx)) "Belum dijalankan" else "Belum terpasang"
                },
                if (state == ShizukuState.READY) Pal.ok else Pal.warn
            )
            Hint("Hanya dipakai untuk membaca suhu CPU/GPU. Perintah dibatasi allowlist, tidak ada shell bebas.")
            when (state) {
                ShizukuState.READY -> {}
                ShizukuState.NEEDS_PERMISSION ->
                    PrimaryButton("Beri izin Shizuku", Modifier.fillMaxWidth()) { ShizukuBridge.requestPermission() }
                ShizukuState.UNAVAILABLE ->
                    GhostButton(
                        if (ShizukuBridge.managerInstalled(ctx)) "Buka Shizuku" else "Unduh Shizuku",
                        Modifier.fillMaxWidth()
                    ) { Perms.open(ctx, ShizukuBridge.managerIntent(ctx)) }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
