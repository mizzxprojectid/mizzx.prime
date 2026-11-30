package id.mizzxproject.prime.overlay

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import id.mizzxproject.prime.core.AppItem
import id.mizzxproject.prime.core.GameDb

private val Teal = Color(0xFF16B8C0)
private val TealDim = Color(0xFF0D4148)
private val Back = Color(0xFF080F10)
private val Muted = Color(0xFF829294)

/** Full-screen game launcher based on the supplied Blue Magic reference. */
@Composable
fun NexusHudScreen() {
    val context = LocalContext.current
    var overlayGranted by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var games by remember { mutableStateOf(emptyList<AppItem>()) }
    var selectedPkg by remember { mutableStateOf("com.roblox.client") }
    var status by remember { mutableStateOf("Pilih game untuk memulai") }

    LaunchedEffect(Unit) { games = GameDb.installed(context) }
    val selected = games.firstOrNull { it.pkg == selectedPkg } ?: games.firstOrNull()
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        overlayGranted = Settings.canDrawOverlays(context)
        if (overlayGranted) startSelectedGame(context, selected, statusSetter = { status = it })
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF0B1718), Back, Color(0xFF071012))))) {
        val compact = maxWidth < 500.dp
        Column(Modifier.fillMaxSize().padding(horizontal = if (compact) 14.dp else 22.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("MIZZX", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Spacer(Modifier.width(6.dp))
                Text("PRIME", color = Teal, fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Spacer(Modifier.weight(1f))
                Text("NEXUS  •  ${if (overlayGranted) "READY" else "SETUP"}", color = Teal, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("FPS --", color = Color.White.copy(alpha = .75f), fontSize = 9.sp)
                Spacer(Modifier.weight(1f))
                Text("GAMING ENVIRONMENT", color = Muted, fontSize = 8.sp, letterSpacing = 1.4.sp)
            }
            Spacer(Modifier.height(18.dp))

            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // Game selector, intentionally narrow like the reference's left rail.
                Column(Modifier.weight(0.9f).fillMaxHeight()) {
                    Text("YOUR GAMES", color = Muted, fontSize = 9.sp, letterSpacing = 1.5.sp, modifier = Modifier.padding(start = 8.dp, bottom = 9.dp))
                    if (games.isEmpty()) {
                        Text("Tidak ada game terdeteksi", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(8.dp))
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            items(games, key = { it.pkg }) { game ->
                                val active = (selected?.pkg ?: selectedPkg) == game.pkg
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(5.dp))
                                        .background(if (active) Brush.horizontalGradient(listOf(TealDim, Color.Transparent)) else Brush.horizontalGradient(listOf(Color(0x221A3537), Color.Transparent)))
                                        .clickable { selectedPkg = game.pkg }.padding(horizontal = 8.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(Modifier.size(29.dp).clip(RoundedCornerShape(8.dp)).background(if (active) Teal else Color(0xFF263537)), contentAlignment = Alignment.Center) {
                                        Text(game.label.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                    }
                                    if (!compact) {
                                        Spacer(Modifier.width(8.dp))
                                        Text(game.label, color = if (active) Color.White else Muted, fontSize = 11.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }

                // Selected game area and launch controls, aligned to the right.
                Column(Modifier.weight(1.1f).fillMaxHeight(), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.Center) {
                    Text(selected?.label ?: "Pilih Game", color = Color.White, fontSize = if (compact) 20.sp else 25.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            overlayGranted = Settings.canDrawOverlays(context)
                            if (!overlayGranted) permissionLauncher.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                            else startSelectedGame(context, selected) { status = it }
                        },
                        enabled = selected != null,
                        modifier = Modifier.widthIn(min = 122.dp, max = 180.dp).fillMaxWidth().height(42.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D454A), contentColor = Color.White)
                    ) { Text("Start Game", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    Spacer(Modifier.height(13.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        NexusQuickButton("＋", "BOOST") { status = "Smart Boost dapat dijalankan dari menu Boost PRIME" }
                        NexusQuickButton("▧", "TOOLS") { status = "Tools NEXUS siap" }
                        NexusQuickButton("⚙", "SETTINGS") { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }
                }
            }

            Spacer(Modifier.height(9.dp))
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0x44233435)).padding(horizontal = 12.dp, vertical = 7.dp), contentAlignment = Alignment.Center) {
                Text(status, color = Color(0xFFB3C2C2), fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(5.dp))
            Text("MIZZX PRIME NEXUS  •  GAME LAUNCHER", color = Color(0xFF526768), fontSize = 8.sp, letterSpacing = 1.2.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

@Composable
private fun NexusQuickButton(symbol: String, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
        Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF102B2E)), contentAlignment = Alignment.Center) {
            Text(symbol, color = Color(0xFFD7F4F2), fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        Text(label, color = Muted, fontSize = 6.sp, modifier = Modifier.padding(top = 3.dp))
    }
}

private fun startSelectedGame(context: android.content.Context, game: AppItem?, statusSetter: (String) -> Unit) {
    if (game == null || !GameDb.launch(context, game.pkg)) {
        statusSetter("Game tidak dapat dibuka")
        Toast.makeText(context, "Game tidak dapat dibuka", Toast.LENGTH_SHORT).show()
        return
    }
    try {
        ContextCompat.startForegroundService(context, Intent(context, NexusOverlayService::class.java).putExtra(NexusOverlayService.EXTRA_PKG, game.pkg))
    } catch (_: Exception) { }
    statusSetter("Menjalankan ${game.label}...")
}
