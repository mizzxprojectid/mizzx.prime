package id.mizzxproject.prime.overlay

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import id.mizzxproject.prime.core.AppItem
import id.mizzxproject.prime.core.GameDb
import id.mizzxproject.prime.ui.Pal
import id.mizzxproject.prime.ui.ScreenTitle

private val NexusRed = Color(0xFFE52B4F)
private val NexusDark = Color(0xFF080D14)
private val NexusPanel = Color(0xFF111A25)

/**
 * MIZZX PRIME NEXUS: built-in game launcher and Blue-Magic-inspired dual-side HUD.
 * The game remains in the center; separate narrow overlay windows leave center touch input
 * available to the game.
 */
@Composable
fun NexusHudScreen() {
    val context = LocalContext.current
    var overlayGranted by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var installed by remember { mutableStateOf(emptyList<AppItem>()) }
    var selected by remember { mutableStateOf("com.roblox.client") }
    var status by remember { mutableStateOf("Pilih game lalu jalankan NEXUS MODE.") }

    LaunchedEffect(Unit) {
        installed = GameDb.installed(context)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        overlayGranted = Settings.canDrawOverlays(context)
        if (overlayGranted) {
            ContextCompat.startForegroundService(context, Intent(context, NexusOverlayService::class.java))
            status = "NEXUS MODE aktif. Buka game pilihanmu."
        }
    }

    Column(
        Modifier.fillMaxSize().background(NexusDark).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("MIZZX PRIME", color = Color.White, fontSize = 12.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
                Text("NEXUS MODE", color = NexusRed, fontSize = 25.sp, fontWeight = FontWeight.Black)
                Text("DUAL SIDE GAMING HUD", color = Color(0xFF93A4B8), fontSize = 10.sp, letterSpacing = 2.sp)
            }
            Surface(color = Color(0xFF32121C), shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, NexusRed)) {
                Text(if (overlayGranted) "OVERLAY READY" else "PERMISSION", color = Color(0xFFFF8A9E), fontSize = 9.sp, modifier = Modifier.padding(9.dp))
            }
        }

        Surface(
            color = NexusPanel,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color(0xFF263647)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("GAME LAUNCHER", color = NexusRed, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                if (installed.isEmpty()) {
                    Text("Belum ada game yang terdeteksi. Pastikan Roblox / Free Fire terpasang.", color = Color.LightGray, fontSize = 12.sp)
                } else {
                    LazyColumn(Modifier.heightIn(max = 170.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(installed, key = { it.pkg }) { game ->
                            val active = selected == game.pkg
                            Row(
                                Modifier.fillMaxWidth().background(
                                    if (active) Color(0xFF351421) else Color(0xFF0C131C),
                                    RoundedCornerShape(10.dp)
                                ).clickable { selected = game.pkg }.padding(11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(game.label, Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(if (active) "SELECTED" else "SELECT", color = if (active) NexusRed else Color(0xFF8192A6), fontSize = 9.sp)
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            overlayGranted = Settings.canDrawOverlays(context)
                            if (!overlayGranted) {
                                permissionLauncher.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                            } else {
                                ContextCompat.startForegroundService(context, Intent(context, NexusOverlayService::class.java))
                                status = "NEXUS MODE aktif. Panel kiri-kanan siap digunakan."
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = NexusRed)
                    ) { Text("START NEXUS", fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                    OutlinedButton(
                        onClick = {
                            context.stopService(Intent(context, NexusOverlayService::class.java))
                            status = "NEXUS MODE dimatikan."
                        },
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, NexusRed)
                    ) { Text("STOP", color = Color.White, fontSize = 11.sp) }
                }
                Button(
                    onClick = {
                        if (selected.isNotBlank() && GameDb.launch(context, selected)) {
                            Toast.makeText(context, "Game dijalankan melalui MIZZX PRIME", Toast.LENGTH_SHORT).show()
                        } else status = "Game belum terpasang atau tidak dapat dibuka."
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF263647))
                ) { Text("LAUNCH SELECTED GAME", color = Color.White, fontSize = 11.sp) }
            }
        }

        Text("NEXUS CONTROL DECK", color = NexusRed, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ControlPreview("LEFT PANEL", listOf("CPU / RAM", "SMART BOOST", "DPI SWITCH", "DEVICE INFO"), Modifier.weight(1f))
            ControlPreview("RIGHT PANEL", listOf("CROSSHAIR", "REFRESH RATE", "BRIGHTNESS", "SCREENSHOT"), Modifier.weight(1f))
        }
        Text(status, color = Color(0xFF9AAABD), fontSize = 11.sp)
        Text(
            "Panel kiri dan kanan muncul di tepi layar. Area tengah tetap diteruskan ke game. Beberapa pengaturan Android memerlukan izin sistem.",
            color = Color(0xFF73869A), fontSize = 10.sp
        )
    }
}

@Composable
private fun ControlPreview(title: String, actions: List<String>, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = NexusPanel,
        shape = RoundedCornerShape(13.dp),
        border = BorderStroke(1.dp, Color(0xFF263647))
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(title, color = NexusRed, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            actions.forEach {
                Text(
                    it, color = Color(0xFFE1E8F0), fontSize = 10.sp,
                    modifier = Modifier.fillMaxWidth().background(Color(0xFF1B2836), RoundedCornerShape(6.dp)).padding(7.dp)
                )
            }
        }
    }
}
