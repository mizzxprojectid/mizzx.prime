package id.mizzxproject.prime.overlay

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import id.mizzxproject.prime.ui.Hint
import id.mizzxproject.prime.ui.Pal
import id.mizzxproject.prime.ui.ScreenTitle

@Composable
fun NexusHudScreen() {
    val context = LocalContext.current
    var overlayGranted by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var running by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        overlayGranted = Settings.canDrawOverlays(context)
        if (overlayGranted) {
            val service = Intent(context, NexusOverlayService::class.java)
            ContextCompat.startForegroundService(context, service)
            running = true
        }
    }

    Column(
        Modifier.fillMaxSize().background(Pal.bg).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenTitle("NEXUS HUD")
        Text("IN-GAME FLOATING CONTROL", color = Color(0xFFE83B59), fontSize = 10.sp, letterSpacing = 2.sp)
        Surface(
            color = Pal.surface,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, Color(0xFF5A1C2A)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("MIZZX PRIME", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Black)
                Text("NEXUS", color = Color(0xFFFF4565), fontSize = 27.sp, fontWeight = FontWeight.Black)
                Text(
                    "Panel mini yang tetap tampil di atas game. Geser tombol N untuk memindahkan, ketuk untuk membuka kontrol.",
                    color = Pal.muted, fontSize = 12.sp
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Izin overlay", color = Pal.text, modifier = Modifier.weight(1f))
                    Text(
                        if (overlayGranted) "DIIZINKAN" else "BELUM AKTIF",
                        color = if (overlayGranted) Color(0xFF80D69A) else Color(0xFFFFB45C),
                        fontSize = 10.sp, fontWeight = FontWeight.Bold
                    )
                }
                Button(
                    onClick = {
                        overlayGranted = Settings.canDrawOverlays(context)
                        if (overlayGranted) {
                            ContextCompat.startForegroundService(context, Intent(context, NexusOverlayService::class.java))
                            running = true
                        } else {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                            permissionLauncher.launch(intent)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFBE123C))
                ) {
                    Text(if (overlayGranted) "AKTIFKAN NEXUS HUD" else "BERI IZIN & AKTIFKAN HUD")
                }
                OutlinedButton(
                    onClick = {
                        context.stopService(Intent(context, NexusOverlayService::class.java))
                        running = false
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("MATIKAN HUD") }
                Text(
                    if (running) "HUD diminta aktif. Tombol N akan muncul di layar." else "HUD belum dijalankan.",
                    color = Pal.muted, fontSize = 11.sp
                )
            }
        }
        Text("FITUR SAAT INI", color = Pal.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        FeatureRow("Floating N button", "Tombol mengambang yang dapat digeser di atas aplikasi lain")
        FeatureRow("CPU & RAM monitor", "Frekuensi CPU jika dapat dibaca dan penggunaan RAM perangkat")
        FeatureRow("Crosshair overlay", "Crosshair sederhana opsional; dapat dimatikan dari panel")
        FeatureRow("FPS status", "Ditandai -- karena Android standar tidak memberi akses FPS aplikasi game lain")
        Hint("Catatan: izinkan 'Tampil di atas aplikasi lain'. Android dapat membatasi overlay pada layar tertentu atau aplikasi yang memblokir overlay.")
    }
}

@Composable
private fun FeatureRow(title: String, desc: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(title, color = Pal.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Text(desc, color = Pal.muted, fontSize = 11.sp)
    }
}
