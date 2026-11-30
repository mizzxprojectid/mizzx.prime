package id.mizzxproject.prime.overlay

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.ContextWrapper
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import android.graphics.drawable.ColorDrawable
import android.view.ViewGroup
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.saveable.rememberSaveable
import java.text.SimpleDateFormat
import java.util.Date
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
    var showLauncher by rememberSaveable { mutableStateOf(false) }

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
        try {
            ctx.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            status = "Kembali ke Home. Proses game dikelola Android."
        } catch (_: Exception) { status = "Tidak dapat kembali ke Home" }
    }

    fun openDisplay() {
        try { ctx.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (_: Exception) { status = "Pengaturan tidak tersedia" }
    }

    val actions = listOf(
        QuickAction("🚀", if (busy) "Optimizing..." else "Optimize", false) { optimize() },
        QuickAction("⟳", "Refresh Rate • $hz Hz", false) { openDisplay() },
        QuickAction("■", "Close Game", false) { closeGame() },
        QuickAction("✕", "Hide HUD", true) { if (running) stopHud() else status = "HUD belum berjalan" },
        QuickAction("⌖", "Crosshair", true) { hudAction(NexusOverlayService.ACTION_CROSSHAIR) },
        QuickAction("✛", "Crosshair Style", true) { hudAction(NexusOverlayService.ACTION_CROSS_STYLE) },
        QuickAction("▤", "Monitoring Info", true) { hudAction(NexusOverlayService.ACTION_MONITOR) },
        QuickAction("⇄", "Position Floating", true) { hudAction(NexusOverlayService.ACTION_SWAP) },
        QuickAction("⚙", "Display Settings / DPI", false) { openDisplay() },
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
                    onClick = { if (running) stopHud() else showLauncher = true },
                    enabled = true,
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

    if (showLauncher) {
        NexusLauncher(
            games = games, selectedPkg = selected?.pkg,
            onSelect = { selectedPkg = it; prefs.edit().putString("last_pkg", it).apply() },
            status = status,
            onStart = { showLauncher = false; launchGame() },
            onOptimize = { optimize() },
            onDisplay = { openDisplay() },
            onReload = { reload++ },
            onClose = { showLauncher = false }
        )
    }
}

private fun Context.findActivity(): Activity? {
    var c = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

private val HexShape = GenericShape { size, _ ->
    val w = size.width; val h = size.height
    moveTo(w / 2, 0f); lineTo(w, h * 0.25f); lineTo(w, h * 0.75f)
    lineTo(w / 2, h); lineTo(0f, h * 0.75f); lineTo(0f, h * 0.25f); close()
}

/** Logo neon MIZZX NEXUS: heksagon bercahaya dengan huruf N, berdenyut pelan. */
@Composable
private fun GlowLogo(size: Dp, pulse: Float) {
    Box(Modifier.size(size).graphicsLayer { scaleX = 0.94f + 0.06f * pulse; scaleY = 0.94f + 0.06f * pulse }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = this.size.width; val h = this.size.height
            val path = Path().apply {
                moveTo(w / 2, h * 0.04f); lineTo(w * 0.94f, h * 0.27f); lineTo(w * 0.94f, h * 0.73f)
                lineTo(w / 2, h * 0.96f); lineTo(w * 0.06f, h * 0.73f); lineTo(w * 0.06f, h * 0.27f); close()
            }
            for ((k, a) in listOf(26f to 0.10f, 16f to 0.16f, 8f to 0.28f)) {
                drawPath(path, Teal.copy(alpha = a * (0.6f + 0.4f * pulse)), style = Stroke(width = k))
            }
            drawPath(path, Color(0xFF2AA3AC), style = Stroke(width = 7f))
        }
        Text("N", color = Color(0xFF2AA3AC), fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.Black)
    }
}

/** Layar penuh bergaya Blue Magic: animasi masuk lalu pemilihan game (landscape). */
@Composable
private fun NexusLauncher(
    games: List<AppItem>, selectedPkg: String?, onSelect: (String) -> Unit, status: String,
    onStart: () -> Unit, onOptimize: () -> Unit, onDisplay: () -> Unit, onReload: () -> Unit, onClose: () -> Unit
) {
    val ctx = LocalContext.current
    DisposableEffect(Unit) {
        val act = ctx.findActivity()
        val prev = act?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose { act?.requestedOrientation = prev }
    }
    var ready by remember { mutableStateOf(false) }
    var listShown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(2200); ready = true; delay(120); listShown = true }

    // Dialog dibuat ulang tiap orientasi/ukuran layar berubah, supaya jendelanya
    // tidak "tertinggal" berukuran portrait saat layar diputar ke landscape.
    val cfg = LocalConfiguration.current
    key(cfg.orientation, cfg.screenWidthDp, cfg.screenHeightDp) {
        Dialog(
            onDismissRequest = onClose,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            FullScreenDialogWindow()
            Box(Modifier.fillMaxSize().background(Color(0xFF050909))) {
                Crossfade(targetState = ready, animationSpec = tween(500), label = "launcher") { isReady ->
                    if (!isReady) SplashPhase() else LauncherPhase(games, selectedPkg, listShown, status, onSelect, onStart, onOptimize, onDisplay, onReload, onClose)
                }
            }
        }
    }
}

/** Paksa jendela dialog memenuhi seluruh layar (termasuk area notch/status bar) dan sembunyikan system bar. */
@Composable
private fun FullScreenDialogWindow() {
    val view = LocalView.current
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        window.setBackgroundDrawable(ColorDrawable(0xFF050909.toInt()))
        window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            window.attributes = window.attributes.also {
                it.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, view).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}

@Composable
private fun SplashPhase() {
    val t = rememberInfiniteTransition(label = "pulse")
    val pulse by t.animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "p")
    val dots by t.animateFloat(0f, 3f, infiniteRepeatable(tween(1200, easing = LinearEasing)), label = "d")
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        GlowLogo(96.dp, pulse)
        Spacer(Modifier.height(18.dp))
        Text("MIZZX PRIME NEXUS", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
        Spacer(Modifier.height(6.dp))
        Text("Menyiapkan game space" + ".".repeat(dots.toInt() + 1), color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun LauncherPhase(
    games: List<AppItem>, selectedPkg: String?, listShown: Boolean, status: String,
    onSelect: (String) -> Unit, onStart: () -> Unit, onOptimize: () -> Unit, onDisplay: () -> Unit,
    onReload: () -> Unit, onClose: () -> Unit
) {
    val ctx = LocalContext.current
    var clock by remember { mutableStateOf("") }
    var batt by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            clock = fmt.format(Date())
            batt = withContext(Dispatchers.Default) { DeviceReader.stats(ctx).battPct }
            delay(10_000)
        }
    }
    val selected = games.firstOrNull { it.pkg == selectedPkg } ?: games.firstOrNull()

    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF0E1A1B), Color(0xFF0A1112), Color(0xFF0C1516))))) {
        // header
        Row(Modifier.fillMaxWidth().padding(start = 36.dp, end = 20.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("MIZZX NEXUS", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
            Spacer(Modifier.width(14.dp))
            Text(clock, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(10.dp))
            Box(Modifier.clip(RoundedCornerShape(4.dp)).border(BorderStroke(1.dp, Color.White), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 1.dp)) {
                Text("$batt%", color = if (batt <= 20) Color(0xFFE5736B) else Color(0xFF7CD992), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.weight(1f))
            Text("↻", color = Teal, fontSize = 20.sp, modifier = Modifier.clickable { onReload() }.padding(8.dp))
            Text("✕", color = Color.White, fontSize = 20.sp, modifier = Modifier.clickable { onClose() }.padding(8.dp))
        }

        Row(Modifier.fillMaxSize().padding(top = 64.dp, bottom = 52.dp)) {
            // daftar game (kiri)
            Column(Modifier.weight(1.3f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                if (games.isEmpty()) Text("Tidak ada game terdeteksi. Tambahkan lewat tab GAME.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(start = 36.dp, top = 12.dp))
                games.forEachIndexed { i, g ->
                    val active = g.pkg == selected?.pkg
                    AnimatedVisibility(
                        visible = listShown,
                        enter = slideInHorizontally(tween(380, delayMillis = i * 90)) { -it / 2 } + fadeIn(tween(380, delayMillis = i * 90))
                    ) {
                        Row(
                            Modifier.fillMaxWidth().height(64.dp)
                                .background(if (active) Brush.horizontalGradient(listOf(Color(0xFF0F4E5C), Color.Transparent)) else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)))
                                .clickable { onSelect(g.pkg) }.padding(start = 36.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIcon(g.pkg, if (active) 46.dp else 40.dp)
                            Spacer(Modifier.width(16.dp))
                            Text(g.label, color = if (active) Color.White else Color(0xFF6B7A7C), fontSize = if (active) 20.sp else 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            // game terpilih + Start (kanan)
            Column(Modifier.weight(1f).fillMaxHeight().padding(end = 36.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                AnimatedVisibility(visible = listShown, enter = fadeIn(tween(500)) + slideInVertically(tween(450)) { it / 4 }) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(selected?.label ?: "Pilih Game", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(14.dp))
                        Box(
                            Modifier.fillMaxWidth(0.85f).height(46.dp).clip(RoundedCornerShape(8.dp))
                                .background(if (selected != null) Color(0xFF0F3E48) else Color(0xFF1E2C2E))
                                .border(BorderStroke(1.5.dp, if (selected != null) Color(0xFF1B8CA0) else Color(0xFF2A3A3C)), RoundedCornerShape(8.dp))
                                .clickable(enabled = selected != null) { onStart() },
                            contentAlignment = Alignment.Center
                        ) { Text("Start Game", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                        Spacer(Modifier.height(22.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            HexButton("＋", "Optimize", onOptimize)
                            HexButton("⟳", "Layar", onDisplay)
                            HexButton("↻", "Muat ulang", onReload)
                        }
                    }
                }
            }
        }

        // footer
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp).clip(RoundedCornerShape(20.dp)).border(BorderStroke(1.dp, Color(0xFF2A3A3C)), RoundedCornerShape(20.dp)).padding(horizontal = 18.dp, vertical = 6.dp)) {
            Text(status, color = Color(0xFFB3C2C2), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun HexButton(symbol: String, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
        Box(Modifier.size(44.dp).clip(HexShape).background(Color(0xFF0F2E34)).border(BorderStroke(1.5.dp, Color(0xFF1B8CA0)), HexShape), contentAlignment = Alignment.Center) {
            Text(symbol, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Text(label, color = Muted, fontSize = 8.sp, modifier = Modifier.padding(top = 3.dp))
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
