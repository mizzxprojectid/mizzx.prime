package id.mizzxproject.prime.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.mizzxproject.prime.core.PrimeStore
import id.mizzxproject.prime.service.Svc
import id.mizzxproject.prime.vvip.Config
import id.mizzxproject.prime.vvip.Feature
import id.mizzxproject.prime.vvip.License
import id.mizzxproject.prime.vvip.Tier

@Composable
fun AccentPicker(selected: Int, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Pal.accents.forEachIndexed { i, a ->
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(a.base)
                        .border(if (selected == i) 2.dp else 0.dp, Pal.text, CircleShape)
                        .clickable { onSelect(i) }
                )
            }
        }
        Hint(Pal.accents[selected.coerceIn(0, Pal.accents.size - 1)].name)
    }
}

@Composable
fun SettingsScreen(
    store: PrimeStore, lic: License.Result.Ok?, tier: Tier,
    onVvip: () -> Unit, onUpsell: (Feature) -> Unit, onLogout: () -> Unit, onChanged: () -> Unit
) {
    val ctx = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    var accent by remember { mutableIntStateOf(store.accentIdx) }
    var amoled by remember { mutableStateOf(store.amoled) }
    var alerts by remember { mutableStateOf(store.alertsOn) }
    var monitor by remember { mutableStateOf(store.monitorOn) }

    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenTitle("Pengaturan & Izin")

        Panel {
            CardLabel("Lisensi")
            InfoRow("Paket", if (lic == null) "Basic · Gratis" else "${tier.label} · ${License.expiryText(lic.expiryDay)}", Pal.accent)
            Hint("ID perangkat: ${License.deviceId(ctx)}")
            if (tier != Tier.LIFETIME) GhostButton("Lihat Prime VVIP", Modifier.fillMaxWidth()) { onVvip() }
        }

        Panel {
            CardLabel("Tampilan")
            AccentPicker(accent) {
                if (it != 0 && !tier.has(Feature.THEMES)) onUpsell(Feature.THEMES)
                else { accent = it; store.accentIdx = it; Pal.apply(it, amoled && tier.has(Feature.THEMES)); onChanged() }
            }
            Spacer(Modifier.height(4.dp))
            GatedToggle("Mode AMOLED (hitam pekat)", Feature.THEMES, tier, amoled, onUpsell) {
                amoled = it; store.amoled = it; Pal.apply(accent, it); onChanged()
            }
        }

        Panel {
            CardLabel("Pemantauan")
            ToggleRow("Background Monitor", monitor) {
                monitor = it; store.monitorOn = it; Svc.syncMonitor(ctx, store)
            }
            ToggleRow("Notifikasi peringatan", alerts) { alerts = it; store.alertsOn = it }
            Hint("Monitor mendeteksi game, mencatat sesi, menjalankan Thermal Guard, dan melatih PRIME AI. Ambang suhu diatur di Smart Thermal.")
        }

        SectionLabel("Izin")
        PermissionList()
        Hint("Prinsip minimum permission. Root tidak diperlukan. QUERY_ALL_PACKAGES tidak dipakai.")

        Panel {
            CardLabel("Tentang")
            Text(Config.BRAND, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = Pal.accent)
            Text(Config.TAGLINE, color = Pal.muted, fontSize = 13.sp)
            InfoRow("Versi", Config.VERSION)
            InfoRow("Brand", Config.SITE)
            Hint(
                "Catatan: Android membatasi aplikasi pihak ketiga. MIZZX PRIME tidak mengubah kecepatan CPU/GPU " +
                    "atau mengukur FPS game lain. Fitur bekerja lewat pembersihan proses, cache app sendiri, " +
                    "monitor sistem, dan perlindungan suhu."
            )
        }
        if (lic != null) GhostButton("Hapus lisensi dari HP ini", Modifier.fillMaxWidth()) { confirm = true }
        Spacer(Modifier.height(8.dp))
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        containerColor = Pal.surface,
        title = { Text("Hapus lisensi?") },
        text = { Text("Key akan dihapus dari HP ini dan app kembali ke paket Basic. Masukkan key lagi untuk mengaktifkan paket berbayar.") },
        confirmButton = { TextButton(onClick = { confirm = false; onLogout() }) { Text("Hapus", color = Pal.danger) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Batal", color = Pal.muted) } }
    )
}

/** Layar pembuka: identitas brand + izin. */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Pal.bg).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "MIZZX PRIME", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold,
                fontSize = 30.sp, letterSpacing = 4.sp, color = Pal.accent
            )
            Text(Config.TAGLINE, color = Pal.muted, fontSize = 13.sp, letterSpacing = 1.sp, textAlign = TextAlign.Center)
            Text(Config.SITE, color = Pal.accentLo, fontSize = 11.sp, letterSpacing = 2.sp)
        }
        Spacer(Modifier.height(6.dp))
        Hint("Siapkan izin minimum. Semuanya bisa diatur nanti di Pengaturan, dan app tetap berjalan tanpa Shizuku.")
        PermissionList()
        Spacer(Modifier.height(8.dp))
        PrimaryButton("Mulai", Modifier.fillMaxWidth(), onClick = onDone)
    }
}
