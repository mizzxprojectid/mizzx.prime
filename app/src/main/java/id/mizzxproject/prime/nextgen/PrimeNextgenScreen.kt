package id.mizzxproject.prime.nextgen

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.window.Dialog
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.material3.HorizontalDivider
import id.mizzxproject.prime.core.AppItem
import id.mizzxproject.prime.core.DeviceReader
import id.mizzxproject.prime.core.GameDb
import id.mizzxproject.prime.touch.PrimeTouch
import id.mizzxproject.prime.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * PRIME NEXTGEN: implementasi aman berbasis API Android yang tersedia.
 * Tidak meniru/menyalin kode proprietary Blue Magic. Fitur yang tidak dapat
 * diakses aplikasi biasa ditandai sebagai terbatas, bukan disimulasikan.
 */
@Composable
fun PrimeNextgenScreen(apps: List<AppItem>) {
    val ctx = LocalContext.current
    var ramUsed by remember { mutableLongStateOf(0L) }
    var ramTotal by remember { mutableLongStateOf(0L) }
    var cpuFreq by remember { mutableStateOf("--") }
    var refresh by remember { mutableIntStateOf(0) }
    var density by remember { mutableIntStateOf(ctx.resources.displayMetrics.densityDpi) }
    var multi by remember { mutableStateOf("Memeriksa…") }
    var status by remember { mutableStateOf("") }
    var gameQuery by remember { mutableStateOf("") }
    var launchingPkg by remember { mutableStateOf<String?>(null) }
    var launchingLabel by remember { mutableStateOf("") }
    val launchScope = rememberCoroutineScope()
    val launcherApps = remember(apps, gameQuery) {
        apps.filter { it.label.contains(gameQuery, ignoreCase = true) || it.pkg.contains(gameQuery, ignoreCase = true) }
    }

    LaunchedEffect(Unit) {
        multi = withContext(Dispatchers.IO) { PrimeTouch.inputInfo(ctx).multitouch }
        while (true) {
            val snap = withContext(Dispatchers.Default) {
                val stats = DeviceReader.stats(ctx)
                val freqs = DeviceReader.cpuFreqsMhz().filter { it > 0 }
                val freq = if (freqs.isNotEmpty()) String.format(Locale.US, "%.2f GHz", freqs.average() / 1000.0) else "Tidak tersedia"
                Triple(stats, freq, DeviceReader.refreshRate(ctx))
            }
            ramUsed = snap.first.ramUsedMb
            ramTotal = snap.first.ramTotalMb
            cpuFreq = snap.second
            refresh = snap.third
            density = ctx.resources.displayMetrics.densityDpi
            delay(1500)
        }
    }

    val ramRatio = if (ramTotal > 0) ramUsed.toFloat() / ramTotal else 0f

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (launchingPkg != null) {
            Dialog(onDismissRequest = { /* Tidak dapat ditutup saat proses launch berlangsung. */ }) {
                Panel(glow = true) {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(color = Pal.accent)
                        Text("PRIME GAME LAUNCHER", fontWeight = FontWeight.Bold, color = Pal.accent)
                        Text("Menyiapkan $launchingLabel…", style = MaterialTheme.typography.bodyMedium)
                        Hint("Mohon tunggu, game sedang dibuka.")
                    }
                }
            }
        }

        ScreenTitle("PRIME NEXTGEN", "Blue Magic-inspired device tools · Android safe mode")

        Panel {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                CardLabel("Game Launcher")
                Spacer(Modifier.weight(1f))
                StatusPill("${apps.size} APP")
            }
            Hint("Pilih game/aplikasi yang terpasang untuk membukanya langsung. Tombol Launch menjalankan activity resmi aplikasi.")
            SearchField(gameQuery) { gameQuery = it }
            if (apps.isEmpty()) {
                Hint("Daftar aplikasi sedang dimuat atau tidak ada aplikasi launcher yang terdeteksi.")
            } else if (launcherApps.isEmpty()) {
                Hint("Tidak ada aplikasi yang cocok dengan pencarian.")
            } else {
                launcherApps.take(30).forEach { app ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(app.label, fontWeight = FontWeight.Medium)
                            Hint(app.pkg)
                        }
                        PrimaryButton(
                            if (launchingPkg == app.pkg) "Membuka…" else "LAUNCH",
                            enabled = launchingPkg == null
                        ) {
                            if (launchingPkg == null) {
                                launchingPkg = app.pkg
                                launchingLabel = app.label
                                status = "Menyiapkan ${app.label}…"
                                launchScope.launch {
                                    // Beri waktu agar dialog loading sempat tampil sebelum activity game dibuka.
                                    delay(700)
                                    val opened = GameDb.launch(ctx, app.pkg)
                                    status = if (opened) "${app.label} berhasil dipanggil." else "Tidak dapat membuka ${app.label}; aplikasi mungkin tidak memiliki launcher activity."
                                    launchingPkg = null
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = Pal.line)
                }
                if (launcherApps.size > 30) Hint("Menampilkan 30 dari ${launcherApps.size} aplikasi. Gunakan pencarian untuk menemukan aplikasi lain.")
            }
        }

        Panel(glow = true) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                CardLabel("Live device monitor")
                StatusPill("LIVE")
            }
            Text("${(ramRatio * 100).toInt()}%", style = MaterialTheme.typography.headlineLarge, color = Pal.accent)
            InfoRow("RAM terpakai", "${ramUsed} / ${ramTotal} MB")
            Meter(ramRatio)
            InfoRow("CPU frequency (rata-rata core aktif)", cpuFreq)
            InfoRow("Refresh rate layar", "$refresh Hz")
        }

        Panel {
            CardLabel("Blue Magic reference · display & DPI")
            InfoRow("Smart DPI / density saat ini", "$density dpi")
            InfoRow("Mode refresh layar", if (refresh > 0) "$refresh Hz (dibaca dari display)" else "Tidak tersedia")
            GhostButton("Buka pengaturan layar Android", Modifier.fillMaxWidth()) {
                try { ctx.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                catch (_: Exception) { status = "Pengaturan layar tidak dapat dibuka pada perangkat ini." }
            }
            Hint("DPI tidak diubah otomatis. Perubahan density sistem membutuhkan akses khusus dan berisiko mengganggu tata letak; PRIME hanya menampilkan nilai dan membuka pengaturan resmi.")
        }

        Panel {
            CardLabel("Touch capability")
            InfoRow("Multi-touch perangkat", multi)
            InfoRow("Single / multi-touch acceleration", "Tidak diubah")
            Hint("APK referensi memuat komponen bentuk sentuhan kiri/kanan dan akselerasi sentuhan. Aplikasi Android biasa tidak dapat membaca seluruh koordinat sentuhan aplikasi lain atau memaksa parameter driver touchscreen tanpa dukungan sistem/vendor. Karena itu kontrol tersebut tidak dipalsukan.")
            GhostButton("Buka pengaturan input & aksesibilitas", Modifier.fillMaxWidth()) {
                try { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                catch (_: Exception) { status = "Pengaturan input tidak tersedia." }
            }
        }

        Panel {
            CardLabel("FPS monitor")
            InfoRow("FPS game eksternal", "Belum tersedia")
            Hint("APK referensi memiliki jejak FPSMonitor dan FrameRateUtils. Pengukuran FPS game lain memerlukan API sistem/vendor atau izin khusus; PRIME tidak menampilkan angka FPS perkiraan sebagai data nyata.")
        }

        if (status.isNotBlank()) Hint(status, Pal.warn)
        Hint("Dashboard, Boost, AI V4, Thermal Guard, Game/History, dan VVIP tetap dipertahankan.")
    }
}
