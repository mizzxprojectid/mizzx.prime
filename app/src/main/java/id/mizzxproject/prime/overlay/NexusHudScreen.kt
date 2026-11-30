package id.mizzxproject.prime.overlay

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Process
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import id.mizzxproject.prime.boost.BoostEngine
import id.mizzxproject.prime.core.AppItem
import id.mizzxproject.prime.core.DeviceReader
import id.mizzxproject.prime.core.GameDb
import id.mizzxproject.prime.core.PrimeProfile
import id.mizzxproject.prime.core.PrimeStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val Teal = Color(0xFF16B8C0)
private val TealBtn = Color(0xFF0E7384)
private val CardTop = Color(0xFF173038)
private val CardBottom = Color(0xFF111C1F)
private val TileBg = Color(0xFF141E20)
private val RowBg = Color(0xFF1A2224)
private val Muted = Color(0xFF829294)
private val OffWhite = Color(0xFFE8F2F2)

private class QuickAction(val symbol: String, val label: String, val needsHud: Boolean, val active: Boolean = false, val onClick: () -> Unit)

/**
 * Halaman utama MIZZX PRIME NEXUS (gaya Blue Magic): kartu status + Launch,
 * aksi cepat (isi menu HUD), dan perpustakaan game.
 */
@Composable
fun NexusHudScreen(store: PrimeStore) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { ctx.getSharedPreferences("nexus_overlay", Context.MODE_PRIVATE) }

    var games by remember { mutableStateOf(emptyList<AppItem>()) }
    var reload by remember { mutableIntStateOf(0) }
    var selectedPkg by remember { mutableStateOf(prefs.getString("last_pkg", null)) }
    var status by remember { mutableStateOf("Pilih game lalu tekan Launch") }
    var overlayGranted by remember { mutableStateOf(Settings.canDrawOverlays(ctx)) }
    var running by remember { mutableStateOf(NexusOverlayService.running) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var cpu by remember { mutableStateOf("--") }
    var ram by remember { mutableStateOf("--") }
    var hz by remember { mutableIntStateOf(DeviceReader.refreshRate(ctx)) }
    var mode by remember { mutableStateOf(store.profile.tag) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(reload) { games = withContext(Dispatchers.Default) { loadGames(ctx, store) } }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            running = NexusOverlayService.running
            overlayGranted = Settings.canDrawOverlays(ctx)
            val (c, r, h) = withContext(Dispatchers.Default) {
                val mhz = DeviceReader.cpuFreqsMhz().maxOrNull() ?: -1
                val cs = if (mhz > 0) String.format(Locale.US, "%.2f", mhz / 1000f) else "--"
                val rs = String.format(Locale.US, "%.2f", DeviceReader.stats(ctx).ramUsedMb / 1024f)
                Triple(cs, rs, DeviceReader.refreshRate(ctx))
            }
            cpu = c; ram = r; hz = h
            delay(1000)
        }
    }

    val selected = games.firstOrNull { it.pkg == selectedPkg } ?: games.firstOrNull()

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        overlayGranted = Settings.canDrawOverlays(ctx)
        status = if (overlayGranted) "Izin aktif. Tekan Launch lagi" else "Izin overlay belum diberikan"
    }

    fun hudAction(action: String) {
        if (!running) { status = "Jalankan HUD dulu dengan Launch"; return }
        try { ctx.startService(Intent(ctx, NexusOverlayService::class.java).setAction(action)) } catch (_: Exception) { }
    }

    fun launchGame() {
        val g = selected ?: run { status = "Belum ada game. Tambahkan lewat tab GAME"; return }
        if (!Settings.canDrawOverlays(ctx)) {
            permissionLauncher.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
            return
        }
        if (!GameDb.launch(ctx, g.pkg)) { status = "${g.label} tidak dapat dibuka"; return }
        try {
            ContextCompat.startForegroundService(
                ctx, Intent(ctx, NexusOverlayService::class.java).putExtra(NexusOverlayService.EXTRA_PKG, g.pkg)
            )
            prefs.edit().putString("last_pkg", g.pkg).apply()
            status = "Menjalankan ${g.label} dengan HUD"
        } catch (e: Exception) { status = "HUD gagal dijalankan" }
    }

    fun stopHud() {
        ctx.stopService(Intent(ctx, NexusOverlayService::class.java))
        status = "HUD dihentikan"
    }

    fun optimize() {
        if (busy) return
        busy = true; status = "Optimize berjalan..."
        val keep = selected?.pkg
        scope.launch {
            val msg = withContext(Dispatchers.IO) {
                try { BoostEngine.smartBoost(ctx, store, store.profile, keep, "nexus").message } catch (e: Exception) { "Optimize gagal" }
            }
            status = msg; busy = false
        }
    }

    fun closeGame() {
        val g = selected ?: run { status = "Belum ada game dipilih"; return }
        try { (ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).killBackgroundProcesses(g.pkg) } catch (_: Exception) { }
        status = "${g.label}: proses latar dihentikan"
    }

    fun openDisplay() {
        try { ctx.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (_: Exception) { status = "Pengaturan tidak tersedia" }
    }

    val actions = listOf(
        QuickAction("🚀", if (busy) "Optimizing..." else "Optimize", false) { optimize() },
        QuickAction("⟳", "$hz Hz", false) { openDisplay() },
        QuickAction("■", "Close Game", false) { closeGame() },
        QuickAction("✕", "Hide HUD", true) { if (running) stopHud() else status = "HUD belum berjalan" },
        QuickAction("⌖", "Crosshair", true) { hudAction(NexusOverlayService.ACTION_CROSSHAIR) },
        QuickAction("✛", "Crosshair Style", true) { hudAction(NexusOverlayService.ACTION_CROSS_STYLE) },
        QuickAction("▤", "Monitoring Info", true) { hudAction(NexusOverlayService.ACTION_MONITOR) },
        QuickAction("⇄", "Position Floating", true) { hudAction(NexusOverlayService.ACTION_SWAP) },
        QuickAction("⚙", "Display / DPI", false) { openDisplay() },
        QuickAction("♪", "Mute / Unmute", true) { hudAction(NexusOverlayService.ACTION_MUTE) }
    )

    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0B1415), Color(0xFF080D0E))))
            .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ---------- Kartu utama ----------
        val upSec = if (running) ((now - NexusOverlayService.startedAt) / 1000).coerceAtLeast(0) else 0L
        val uptime = String.format(Locale.US, "%02d : %02d : %02d", upSec / 3600, upSec % 3600 / 60, upSec % 60)
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(CardTop, CardBottom)))
                .border(BorderStroke(1.dp, Color(0xFF214550)), RoundedCornerShape(22.dp)).padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text("Game Space", color = Muted, fontSize = 12.sp)
                    Text("MIZZX PRIME NEXUS", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("V3 • Blue Magic Edition", color = Muted, fontSize = 11.sp)
                }
                Box(
                    Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).border(BorderStroke(2.dp, Teal), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) { Text("N", color = Teal, fontSize = 24.sp, fontWeight = FontWeight.Black) }
            }
            Spacer(Modifier.height(22.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        Column {
                            Text("UPTIME", color = Muted, fontSize = 11.sp, letterSpacing = 1.sp)
                            Text(uptime, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Column {
                            Text("PID", color = Muted, fontSize = 11.sp, letterSpacing = 1.sp)
                            Text(if (running) Process.myPid().toString() else "—", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Button(
                    onClick = { if (running && selected != null) stopHud() else launchGame() },
                    enabled = selected != null || running,
                    shape = RoundedCornerShape(26.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TealBtn, contentColor = Color.White, disabledContainerColor = Color(0xFF1E2C2E), disabledContentColor = Muted),
                    contentPadding = PaddingValues(horizontal = 26.dp, vertical = 12.dp)
                ) { Text(if (running) "Stop ■" else "Launch 🚀", fontWeight = FontWeight.Bold, letterSpacing = 1.sp) }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatChip("$cpu", "GHz CPU", Modifier.weight(1f))
                StatChip("$ram", "GB RAM", Modifier.weight(1f))
                StatChip("$hz", "Hz", Modifier.weight(1f))
                StatChip(mode.uppercase(Locale.US), "MODE", Modifier.weight(1f)) {
                    when (store.profile) {
                        PrimeProfile.BALANCED -> store.profile = PrimeProfile.GAMING
                        PrimeProfile.GAMING -> store.profile = PrimeProfile.BALANCED
                        else -> status = "Profil VVIP diatur dari tab BOOST"
                    }
                    mode = store.profile.tag
                }
            }
        }

        // ---------- Aksi cepat ----------
        Text("MENU HUD", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp, modifier = Modifier.padding(start = 4.dp))
        actions.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { a ->
                    val on = !a.needsHud || running
                    Column(
                        Modifier.weight(1f).height(72.dp).clip(RoundedCornerShape(16.dp)).background(TileBg)
                            .alpha(if (on) 1f else 0.4f).clickable { a.onClick() },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                    ) {
                        Text(a.symbol, color = OffWhite, fontSize = 20.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(a.label, color = OffWhite, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (!running) Text("Tombol redup aktif setelah HUD berjalan (tekan Launch).", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(start = 4.dp))

        // ---------- Perpustakaan game ----------
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("PERPUSTAKAAN GAME", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp, modifier = Modifier.weight(1f).padding(start = 4.dp))
            Text("↻ Muat ulang", color = Teal, fontSize = 12.sp, modifier = Modifier.clickable { reload++ }.padding(6.dp))
        }
        if (games.isEmpty()) {
            Text("Tidak ada game terdeteksi. Tambahkan game lewat tab GAME.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(4.dp))
        }
        games.forEach { g ->
            val active = g.pkg == selected?.pkg
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(if (active) Brush.horizontalGradient(listOf(Color(0xFF14444B), RowBg)) else Brush.horizontalGradient(listOf(RowBg, RowBg)))
                    .border(BorderStroke(1.dp, if (active) Teal else Color.Transparent), RoundedCornerShape(16.dp))
                    .clickable { selectedPkg = g.pkg; prefs.edit().putString("last_pkg", g.pkg).apply() }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon(g.pkg, 46.dp)
                Spacer(Modifier.width(14.dp))
                Text(g.label, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (active) Text("✓", color = Teal, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }

        // ---------- Status ----------
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0x44233435)).padding(horizontal = 14.dp, vertical = 9.dp), contentAlignment = Alignment.Center) {
            Text(
                (if (overlayGranted) "" else "Izin overlay belum aktif • ") + status,
                color = Color(0xFFB3C2C2), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun StatChip(value: String, label: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(Color(0x33000000))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, color = Teal, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun AppIcon(pkg: String, size: Dp) {
    val ctx = LocalContext.current
    val bmp = remember(pkg) {
        try { ctx.packageManager.getApplicationIcon(pkg).toBitmap(112, 112).asImageBitmap() } catch (_: Exception) { null }
    }
    if (bmp != null) {
        Image(bmp, contentDescription = null, modifier = Modifier.size(size).clip(RoundedCornerShape(12.dp)))
    } else {
        Box(Modifier.size(size).clip(RoundedCornerShape(12.dp)).background(Color(0xFF263537)))
    }
}

/** Game dari database awal + game favorit pengguna yang terpasang. */
private fun loadGames(ctx: Context, store: PrimeStore): List<AppItem> {
    val pm = ctx.packageManager
    val extra = store.games.mapNotNull { pkg ->
        try { AppItem(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString(), pkg) } catch (_: Exception) { null }
    }
    return (GameDb.installed(ctx) + extra).distinctBy { it.pkg }
}
