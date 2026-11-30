package id.mizzxproject.prime.nextgen

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
<<<<<<< HEAD
import androidx.compose.ui.unit.sp
=======
import androidx.compose.material3.HorizontalDivider
>>>>>>> 1c1c140b9ec9a72a31ad0b4ad0ea61f2b9d13b44
import id.mizzxproject.prime.core.AppItem
import id.mizzxproject.prime.core.GameDb
import id.mizzxproject.prime.service.PrimeGameOverlayService
import id.mizzxproject.prime.ui.*
import android.provider.Settings.canDrawOverlays
import androidx.core.content.ContextCompat

@Composable
fun PrimeNextgenScreen(apps: List<AppItem>) {
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<AppItem?>(null) }
    var message by remember { mutableStateOf("") }
    var overlayAllowed by remember { mutableStateOf(canDrawOverlays(ctx)) }
    val visibleApps = remember(apps, query) {
        apps.filter { it.label.contains(query, true) || it.pkg.contains(query, true) }
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenTitle("PRIME NEXTGEN", "Gaming control center")
        Panel(glow = true) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    CardLabel("GAME SESSION")
                    Text(selected?.label ?: "Pilih game untuk memulai", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Hint(selected?.pkg ?: "Pilih satu game dari daftar di bawah")
                }
                StatusPill(if (overlayAllowed) "OVERLAY READY" else "OVERLAY OFF")
            }
            if (!overlayAllowed) {
                Hint("Izin tampil di atas aplikasi lain diperlukan agar panel PRIME dapat muncul saat game berjalan.", Pal.warn)
                PrimaryButton("AKTIFKAN IZIN OVERLAY", Modifier.fillMaxWidth()) {
                    ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
                }
            }
            PrimaryButton("START GAME", Modifier.fillMaxWidth(), enabled = selected != null) {
                val game = selected
                if (game != null) {
                    overlayAllowed = canDrawOverlays(ctx)
                    if (!overlayAllowed) {
                        message = "Aktifkan izin overlay dahulu, lalu tekan START GAME lagi."
                        ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
                    } else {
                        val launch = ctx.packageManager.getLaunchIntentForPackage(game.pkg)
                        if (launch == null) message = "Launcher activity game tidak ditemukan."
                        else {
                            val service = Intent(ctx, PrimeGameOverlayService::class.java).apply {
                                action = PrimeGameOverlayService.ACTION_SHOW
                                putExtra(PrimeGameOverlayService.EXTRA_GAME_NAME, game.label)
                                putExtra(PrimeGameOverlayService.EXTRA_PACKAGE, game.pkg)
                            }
                            try {
                                ContextCompat.startForegroundService(ctx, service)
                                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                ctx.startActivity(launch)
                                message = "Memulai ${game.label}. Panel PRIME akan tampil di atas game."
                            } catch (e: Exception) {
                                message = "Gagal memulai sesi: ${e.message ?: "kesalahan Android"}"
                            }
                        }
                    }
                }
            }
        }

        Panel {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                CardLabel("GAME LIBRARY")
                Spacer(Modifier.weight(1f))
                StatusPill("${visibleApps.size} APPS")
            }
            SearchField(query) { query = it }
            if (visibleApps.isEmpty()) Hint("Tidak ada aplikasi launcher yang cocok.")
            else LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                items(visibleApps, key = { it.pkg }) { app ->
                    val active = selected?.pkg == app.pkg
                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable { selected = app },
                        color = if (active) Pal.surfaceHi else Pal.surface,
                        shape = RoundedCornerShape(13.dp),
                        border = BorderStroke(1.dp, if (active) Pal.accent else Pal.line)
                    ) {
                        Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(app.label, fontWeight = FontWeight.SemiBold)
                                Text(app.pkg, color = Pal.muted, fontSize = 10.sp)
                            }
                            Text(if (active) "SELECTED" else "SELECT", color = Pal.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        if (message.isNotBlank()) Hint(message, Pal.warn)
        Hint("Overlay memerlukan izin khusus Android. Gunakan tombol AKTIFKAN IZIN OVERLAY satu kali; PRIME tidak dapat melewati persetujuan sistem.")
    }
}
