package id.mizzxproject.prime.nextgen

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import androidx.compose.material3.HorizontalDivider
import id.mizzxproject.prime.core.AppItem
import id.mizzxproject.prime.core.GameDb
import id.mizzxproject.prime.service.PrimeGameOverlayService
import id.mizzxproject.prime.ui.*
import android.provider.Settings.canDrawOverlays
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import id.mizzxproject.prime.core.PrimeStore
import id.mizzxproject.prime.service.PrimeGameOverlayService
import id.mizzxproject.prime.shizuku.ShizukuBridge
import id.mizzxproject.prime.shizuku.ShizukuState
import id.mizzxproject.prime.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Intent halaman izin "Tampil di atas aplikasi lain" dengan fallback untuk OEM yang tidak punya halaman per-app. */
private fun overlaySettingsIntents(ctx: Context): List<Intent> = listOf(
    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")),
    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
)

private fun openOverlaySettings(ctx: Context): Boolean {
    for (i in overlaySettingsIntents(ctx)) {
        try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true } catch (_: Exception) { }
    }
    return false
}

private fun notifGranted(ctx: Context) =
    Build.VERSION.SDK_INT < 33 ||
        ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PrimeNextgenScreen(store: PrimeStore) {
    val ctx = LocalContext.current
    var rev by remember { mutableIntStateOf(0) }            // naik tiap kembali ke app → rescan + cek izin
    var all by remember { mutableStateOf(emptyList<GameApp>()) }
    var favs by remember { mutableStateOf(store.favorites) }
    var selectedPkg by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var tab by remember { mutableIntStateOf(0) }            // 0 GAME, 1 FAVORIT, 2 SEMUA
    var message by remember { mutableStateOf("") }
    var overlayOk by remember { mutableStateOf(Settings.canDrawOverlays(ctx)) }
    var pendingStart by remember { mutableStateOf<GameApp?>(null) }

    // Segarkan saat kembali dari halaman izin / setelah pasang-hapus game.
    val owner = ctx as? LifecycleOwner
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) { overlayOk = Settings.canDrawOverlays(ctx); rev++ }
        }
        owner?.lifecycle?.addObserver(obs)
        onDispose { owner?.lifecycle?.removeObserver(obs) }
    }
    LaunchedEffect(rev) { all = withContext(Dispatchers.Default) { GameScanner.scan(ctx) } }

    val selected = all.firstOrNull { it.pkg == selectedPkg }
    val gameCount = all.count { it.isGame }
    val favCount = all.count { it.pkg in favs }
    val visible = remember(all, favs, tab, query) {
        all.asSequence()
            .filter { when (tab) { 0 -> it.isGame; 1 -> it.pkg in favs; else -> true } }
            .filter { query.isBlank() || it.label.contains(query, true) || it.pkg.contains(query, true) }
            .sortedWith(compareBy({ it.pkg !in favs }, { it.label.lowercase() }))
            .toList()
    }

    fun toggleFav(pkg: String) { store.toggleFavorite(pkg); favs = store.favorites }

    fun doStart(game: GameApp) {
        val launch = ctx.packageManager.getLaunchIntentForPackage(game.pkg)
        if (launch == null) { message = "Game tidak bisa dibuka (tidak ada launcher activity)."; return }
        try {
            // Service dimulai SELAGI PRIME di layar: wajib di Android 12+ agar foreground service diizinkan.
            ContextCompat.startForegroundService(
                ctx,
                Intent(ctx, PrimeGameOverlayService::class.java).apply {
                    action = PrimeGameOverlayService.ACTION_SHOW
                    putExtra(PrimeGameOverlayService.EXTRA_GAME_NAME, game.label)
                    putExtra(PrimeGameOverlayService.EXTRA_PACKAGE, game.pkg)
                }
            )
            ctx.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            store.markLaunched(game.pkg)
            message = ""
        } catch (e: Exception) {
            message = "Gagal memulai sesi: ${e.message ?: "kesalahan Android"}"
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        // Ditolak pun sesi tetap jalan; hanya notifikasi sesi yang tidak tampil.
        pendingStart?.let { doStart(it) }; pendingStart = null
    }

    fun startGame(game: GameApp) {
        overlayOk = Settings.canDrawOverlays(ctx)
        when {
            !overlayOk -> {
                message = "Aktifkan izin overlay, lalu kembali ke PRIME dan tekan START GAME lagi."
                if (!openOverlaySettings(ctx)) message = "Halaman izin overlay tidak ditemukan. Buka Pengaturan > Aplikasi > MIZZX PRIME."
            }
            !notifGranted(ctx) && !store.prefs.getBoolean("notifAsked", false) -> {
                store.prefs.edit().putBoolean("notifAsked", true).apply()
                pendingStart = game
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            else -> doStart(game)
        }
    }

    val shizuku = remember(rev) { ShizukuBridge.state() }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ScreenTitle("PRIME NEXTGEN", "Game Space")

        // ---- sesi game
        Panel(glow = true) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (selected != null) AppIcon(selected.pkg, 48.dp)
                Column(Modifier.weight(1f)) {
                    CardLabel("GAME SESSION")
                    Text(
                        selected?.label ?: "Pilih game untuk memulai",
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                if (selected != null) {
                    val fav = selected.pkg in favs
                    Text(
                        if (fav) "★" else "☆", color = Pal.accent, fontSize = 26.sp,
                        modifier = Modifier.clickable { toggleFav(selected.pkg) }.padding(8.dp)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(if (overlayOk) "OVERLAY SIAP" else "OVERLAY MATI", if (overlayOk) Pal.ok else Pal.warn)
                StatusPill(
                    when (shizuku) { ShizukuState.READY -> "FPS: SHIZUKU"; ShizukuState.NEEDS_PERMISSION -> "FPS: IZIN SHIZUKU"; else -> "FPS: TIDAK TERSEDIA" },
                    if (shizuku == ShizukuState.READY) Pal.ok else Pal.muted
                )
            }
            if (!overlayOk) {
                Hint("Izin \"Tampil di atas aplikasi lain\" diperlukan agar tombol & panel PRIME muncul di atas game.", Pal.warn)
                GhostButton("AKTIFKAN IZIN OVERLAY", Modifier.fillMaxWidth()) {
                    if (!openOverlaySettings(ctx)) message = "Halaman izin overlay tidak ditemukan di perangkat ini."
                }
            }
            PrimaryButton("START GAME", Modifier.fillMaxWidth(), enabled = selected != null) { selected?.let { startGame(it) } }
            if (message.isNotBlank()) Hint(message, Pal.warn)
        }

        // ---- library
        ChoiceRow(listOf("GAME ($gameCount)", "FAVORIT ($favCount)", "SEMUA (${all.size})"), tab) { tab = it }
        SearchField(query) { query = it }

        if (visible.isEmpty()) {
            Hint(
                when {
                    query.isNotBlank() -> "Tidak ada hasil untuk \"$query\"."
                    tab == 0 -> "Belum ada game terdeteksi. Buka tab SEMUA untuk memilih aplikasi secara manual."
                    tab == 1 -> "Belum ada favorit. Tekan lama sebuah game atau tekan ☆ pada panel sesi."
                    else -> "Tidak ada aplikasi launcher."
                }
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(76.dp),
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                items(visible, key = { it.pkg }) { app ->
                    val active = app.pkg == selectedPkg
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (active) Pal.surfaceHi else Pal.surface,
                        border = BorderStroke(1.dp, if (active) Pal.accent else Pal.line),
                        modifier = Modifier.fillMaxWidth().combinedClickable(
                            onClick = { selectedPkg = app.pkg },
                            onLongClick = { toggleFav(app.pkg) }
                        )
                    ) {
                        Column(
                            Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box {
                                AppIcon(app.pkg, 52.dp)
                                if (app.pkg in favs) Text("★", color = Pal.accent, fontSize = 14.sp, modifier = Modifier.align(Alignment.TopEnd))
                            }
                            Text(
                                app.label, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center, lineHeight = 13.sp,
                                color = if (active) Pal.accent else Pal.text
                            )
                        }
                    }
                }
            }
        }
    }
}
