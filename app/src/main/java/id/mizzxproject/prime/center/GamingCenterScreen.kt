package id.mizzxproject.prime.center

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.mizzxproject.prime.core.*
import id.mizzxproject.prime.ui.*
import id.mizzxproject.prime.vvip.Feature
import id.mizzxproject.prime.vvip.License
import id.mizzxproject.prime.vvip.Tier
import id.mizzxproject.prime.vvip.UpsellDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val mono = FontFamily.Monospace

private fun tempColor(c: Float) = when {
    c >= 45f -> Pal.danger
    c >= 40f -> Pal.warn
    else -> Pal.accent
}

private fun thermalColor(s: Int) = when {
    s >= 3 -> Pal.danger
    s == 2 -> Pal.warn
    s < 0 -> Pal.muted
    else -> Pal.ok
}

/**
 * GAMING CONTROL CENTER: monitoring perangkat, optimasi performa, pintasan game, dan kontrol sistem
 * dalam satu layar. Hanya ditampilkan bila lisensi valid.
 */
@Composable
fun GamingCenterScreen(tier: Tier, lic: License.Result.Ok, store: PrimeStore, onLicense: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var t by remember { mutableStateOf<Telemetry?>(null) }
    val ramH = remember { mutableStateListOf<Float>() }
    val tempH = remember { mutableStateListOf<Float>() }
    val clockH = remember { mutableStateListOf<Float>() }
    var graphIdx by remember { mutableIntStateOf(0) }

    var mode by remember { mutableStateOf(store.mode) }
    var busy by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<String?>(null) }
    var upsell by remember { mutableStateOf<Feature?>(null) }

    var allApps by remember { mutableStateOf(emptyList<AppItem>()) }
    var detected by remember { mutableStateOf(emptyList<AppItem>()) }
    var extras by remember { mutableStateOf(store.extraGames) }
    var picker by remember { mutableStateOf(false) }
    var accent by remember { mutableIntStateOf(store.accentIdx) }
    var tick by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        val apps = withContext(Dispatchers.Default) { GameDb.allApps(ctx) }
        allApps = apps
        detected = withContext(Dispatchers.Default) { GameDb.detected(ctx, apps) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            val r = withContext(Dispatchers.Default) { try { TelemetryReader.read(ctx) } catch (e: Exception) { null } }
            if (r != null) {
                t = r
                fun push(l: MutableList<Float>, v: Float) { l.add(v); if (l.size > 60) l.removeAt(0) }
                push(ramH, r.ramPct.toFloat())
                push(tempH, r.mainTempC)
                push(clockH, (r.cpuClockPct ?: 0).toFloat())
            }
            tick++
            delay(1500)
        }
    }

    val games = remember(detected, extras, allApps) {
        val ex = allApps.filter { it.pkg in extras && detected.none { d -> d.pkg == it.pkg } }
        (detected + ex).sortedBy { it.label.lowercase() }
    }

    fun runBoost(keep: String?, thenLaunch: String?) {
        if (busy) return
        busy = true
        scope.launch {
            val r = withContext(Dispatchers.Default) {
                try { Optimizer.boost(ctx, store, mode, keep) } catch (e: Exception) { null }
            }
            busy = false
            report = r?.message ?: "Boost gagal dijalankan."
            if (thenLaunch != null && !GameDb.launch(ctx, thenLaunch)) report = "Game tidak bisa dibuka."
        }
    }

    val keepOn = remember { mutableStateOf(false) }
    val view = LocalView.current
    DisposableEffect(keepOn.value) {
        view.keepScreenOn = keepOn.value
        onDispose { view.keepScreenOn = false }
    }

    Box(Modifier.fillMaxSize()) {
        CyberBackdrop()
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ---------- HEADER
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row {
                        Text("MIZZX", fontFamily = mono, fontWeight = FontWeight.Black, fontSize = 24.sp, letterSpacing = 3.sp, color = Pal.text)
                        Text(" PRIME", fontFamily = mono, fontWeight = FontWeight.Black, fontSize = 24.sp, letterSpacing = 3.sp, color = Pal.accent)
                    }
                    Text("GAMING CONTROL CENTER", fontFamily = mono, fontSize = 10.sp, letterSpacing = 2.5.sp, color = Pal.hot)
                }
                Box(Modifier.clickable { onLicense() }) { StatusPill(tier.label, Pal.accent) }
            }
            Text(
                "${TelemetryReader.deviceName()} // ${TelemetryReader.chipset()}",
                color = Pal.muted, fontFamily = mono, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )

            // ---------- HERO: skor performa + mode + boost
            Panel(glow = true) {
                val d = t
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    ArcGauge(
                        value = (d?.score ?: 0) / 100f, big = d?.score?.toString() ?: "--",
                        small = "perf score", spin = busy
                    )
                }
                if (d != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                        StatusPill("THERMAL ${TelemetryReader.thermalLabel(d.thermalStatus)}", thermalColor(d.thermalStatus))
                        if (d.charging) StatusPill("CHARGING", Pal.ok)
                        StatusPill("${d.refreshHz} HZ", Pal.accent)
                    }
                } else {
                    Hint("Menyinkronkan sensor...")
                }
                Spacer(Modifier.height(6.dp))
                CardLabel("Performance mode")
                val modes = PerfMode.values().toList()
                SegmentedSelector(
                    options = modes.map { it.label }, selected = modes.indexOf(mode),
                    locked = if (tier.has(Feature.EXTREME_MODE)) emptySet() else setOf(2)
                ) { i ->
                    val m = modes[i]
                    if (m == PerfMode.EXTREME && !tier.has(Feature.EXTREME_MODE)) upsell = Feature.EXTREME_MODE
                    else { mode = m; store.mode = m }
                }
                Hint(mode.desc)
                Spacer(Modifier.height(4.dp))
                BoostButton(busy, Modifier.fillMaxWidth()) { runBoost(null, null) }
                report?.let { Text(it, color = Pal.accentHi, fontSize = 12.sp, lineHeight = 17.sp, fontFamily = mono) }
                Hint("Total ${store.boostCount}x boost · ${store.totalFreedMb} MB RAM dibebaskan sejak awal.")
            }

            // ---------- LIVE TELEMETRY
            val d = t
            if (d != null) {
                SectionLabel("Live telemetry")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TelemetryTile(
                        "CPU clock", d.cpuClockPct?.let { "$it%" } ?: "N/A", (d.cpuClockPct ?: 0) / 100f,
                        if (d.cpuMaxMhz != null) "${d.cpuMaxMhz} MHz · ${d.cores} core" else "Dibatasi sistem · ${d.cores} core",
                        Modifier.weight(1f)
                    )
                    TelemetryTile(
                        "RAM", "${d.ramPct}%", d.ramPct / 100f,
                        "${"%.1f".format(d.ramUsedMb / 1024f)} / ${"%.1f".format(d.ramTotalMb / 1024f)} GB",
                        Modifier.weight(1f), if (d.ramPct >= 85) Pal.danger else if (d.ramPct >= 70) Pal.warn else Pal.accent
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val tc = d.mainTempC
                    TelemetryTile(
                        d.mainTempLabel, "${"%.1f".format(tc)}°C", ((tc - 25f) / 25f).coerceIn(0f, 1f),
                        d.gpuTempC?.let { "GPU ${"%.1f".format(it)}°C" } ?: "Batt ${"%.1f".format(d.battTempC)}°C",
                        Modifier.weight(1f), tempColor(tc)
                    )
                    TelemetryTile(
                        "Battery", "${d.battPct}%", d.battPct / 100f,
                        (if (d.charging) "Charging" else "Discharge") + " · ${d.currentMa} mA",
                        Modifier.weight(1f), if (d.battPct < 15 && !d.charging) Pal.danger else Pal.ok
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TelemetryTile(
                        "Storage", "${"%.0f".format(d.storUsedGb)} GB", d.storUsedGb / d.storTotalGb.coerceAtLeast(1f),
                        "dari ${"%.0f".format(d.storTotalGb)} GB", Modifier.weight(1f), Pal.hot
                    )
                    TelemetryTile(
                        "Display", "${d.refreshHz} Hz", d.refreshHz / 144f, "Refresh rate aktif",
                        Modifier.weight(1f), Pal.hot
                    )
                }
                Panel {
                    val names = listOf("RAM", "SUHU", "CLOCK")
                    SegmentedSelector(names, graphIdx) { graphIdx = it }
                    val data = when (graphIdx) { 0 -> ramH; 1 -> tempH; else -> clockH }
                    val unit = when (graphIdx) { 0 -> "%"; 1 -> "°C"; else -> "%" }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CardLabel("90 detik terakhir")
                        Spacer(Modifier.weight(1f))
                        Text(
                            (data.lastOrNull()?.let { "%.1f".format(it) } ?: "-") + " $unit",
                            fontFamily = mono, fontWeight = FontWeight.Bold, color = Pal.accent
                        )
                    }
                    NeonGraph(data, color = if (graphIdx == 1) Pal.hot else Pal.accent)
                }
            }

            // ---------- GAME LAUNCHER
            SectionLabel("Game launcher")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                games.forEach { g ->
                    GameCard(
                        g, busy,
                        onPlay = { if (!GameDb.launch(ctx, g.pkg)) report = "Game tidak bisa dibuka." },
                        onBoostPlay = {
                            if (!tier.has(Feature.BOOST_AND_PLAY)) upsell = Feature.BOOST_AND_PLAY
                            else runBoost(g.pkg, g.pkg)
                        },
                        locked = !tier.has(Feature.BOOST_AND_PLAY)
                    )
                }
                Surface(
                    modifier = Modifier.width(110.dp).height(188.dp).clickable { picker = true },
                    shape = cut(14.dp, 14.dp), color = Pal.surface.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, Pal.accent.copy(alpha = 0.4f))
                ) {
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text("+", color = Pal.accent, fontSize = 34.sp, fontFamily = mono)
                        Text("TAMBAH GAME", color = Pal.muted, fontSize = 10.sp, letterSpacing = 1.sp, fontFamily = mono, textAlign = TextAlign.Center)
                    }
                }
            }
            if (games.isEmpty()) Hint("Belum ada game terdeteksi. Ketuk TAMBAH GAME untuk memilih dari aplikasi terpasang.")

            // ---------- SYSTEM CONTROL
            SectionLabel("System control")
            SystemPanel(ctx, tick, keepOn)

            // ---------- TEMA
            SectionLabel("Neon theme")
            Panel {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Pal.accents.forEachIndexed { i, a ->
                        Box(
                            Modifier.size(38.dp).clip(CircleShape).background(a.base)
                                .border(if (accent == i) 2.dp else 0.dp, Pal.text, CircleShape)
                                .clickable {
                                    if (i != 0 && !tier.has(Feature.NEON_THEMES)) upsell = Feature.NEON_THEMES
                                    else { accent = i; store.accentIdx = i; Pal.apply(i) }
                                }
                        )
                    }
                }
                Hint(Pal.accents[accent.coerceIn(0, Pal.accents.size - 1)].name + if (tier.has(Feature.NEON_THEMES)) "" else " · warna lain di paket Experience")
            }

            // ---------- LISENSI
            Panel {
                CardLabel("Lisensi")
                InfoRow("Paket", "${tier.label} · ${License.expiryText(lic.expiryDay)}", Pal.accent)
                GhostButton("Kelola lisensi & paket", Modifier.fillMaxWidth()) { onLicense() }
            }
            Hint(
                "Catatan: Android membatasi aplikasi pihak ketiga. MIZZX PRIME tidak mengubah clock CPU/GPU " +
                    "dan tidak mengukur FPS game lain. Optimasi berupa pembersihan proses latar (best-effort), " +
                    "cache app sendiri, monitor sistem, dan Thermal Guard."
            )
            Spacer(Modifier.navigationBarsPadding().height(8.dp))
        }
    }

    if (picker) {
        val candidates = allApps.filter { a -> detected.none { it.pkg == a.pkg } }
        AlertDialog(
            onDismissRequest = { picker = false },
            containerColor = Pal.surface,
            title = { Text("Tambah game", fontFamily = mono) },
            text = {
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(candidates, key = { it.pkg }) { a ->
                        Row(
                            Modifier.fillMaxWidth().clickable { store.toggleExtraGame(a.pkg); extras = store.extraGames }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIcon(a.pkg, a.label, 36.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(a.label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Checkbox(
                                checked = a.pkg in extras,
                                onCheckedChange = { store.toggleExtraGame(a.pkg); extras = store.extraGames },
                                colors = CheckboxDefaults.colors(checkedColor = Pal.accent, checkmarkColor = Pal.onAccent)
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { picker = false }) { Text("Selesai", color = Pal.accent) } }
        )
    }
    upsell?.let { f ->
        UpsellDialog(f, onPlans = { upsell = null; onLicense() }, onDismiss = { upsell = null })
    }
}

@Composable
private fun GameCard(g: AppItem, busy: Boolean, locked: Boolean, onPlay: () -> Unit, onBoostPlay: () -> Unit) {
    Surface(
        modifier = Modifier.width(132.dp).height(188.dp),
        shape = cut(14.dp, 14.dp), color = Pal.surface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, Pal.accent.copy(alpha = 0.35f))
    ) {
        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AppIcon(g.pkg, g.label, 56.dp)
            Text(
                g.label, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 2, minLines = 2,
                overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
            )
            GhostButton("Play", Modifier.fillMaxWidth().height(36.dp)) { onPlay() }
            Box(
                Modifier.fillMaxWidth().height(36.dp).clip(cut(8.dp, 8.dp))
                    .background(if (locked) Pal.surfaceHi else Pal.hot.copy(alpha = 0.85f))
                    .clickable(enabled = !busy) { onBoostPlay() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (locked) "BOOST+PLAY·LOCK" else "BOOST+PLAY", fontSize = 9.sp, fontFamily = mono,
                    fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp, maxLines = 1,
                    color = if (locked) Pal.muted else Color.White
                )
            }
        }
    }
}

@Composable
private fun SystemPanel(ctx: android.content.Context, tick: Int, keepOn: MutableState<Boolean>) {
    @Suppress("UNUSED_VARIABLE") val poll = tick  // polling: status DND/izin diperbarui tiap siklus telemetri
    val dndGranted = SystemControls.dndGranted(ctx)
    val dndOn = dndGranted && SystemControls.dndOn(ctx)
    val canWrite = SystemControls.canWriteSettings(ctx)
    var bright by remember { mutableFloatStateOf(SystemControls.brightness(ctx) / 255f) }
    var vol by remember { mutableFloatStateOf(SystemControls.volumeRatio(ctx)) }

    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Do Not Disturb", fontWeight = FontWeight.Medium)
                Hint(if (dndGranted) "Blokir notifikasi saat bermain" else "Perlu izin akses Jangan Ganggu")
            }
            if (dndGranted) Switch(checked = dndOn, onCheckedChange = { SystemControls.setDnd(ctx, it) }, colors = accentSwitchColors())
            else TextButton(onClick = { SystemControls.setDnd(ctx, true) }) { Text("IZINKAN", color = Pal.accent, fontFamily = mono, fontSize = 12.sp) }
        }
        HorizontalDivider(color = Pal.line)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Brightness", Modifier.weight(1f), fontWeight = FontWeight.Medium)
            if (canWrite) Text("${(bright * 100).toInt()}%", color = Pal.accent, fontFamily = mono)
            else TextButton(onClick = { SystemControls.askWriteSettings(ctx) }) { Text("IZINKAN", color = Pal.accent, fontFamily = mono, fontSize = 12.sp) }
        }
        Slider(
            value = bright, enabled = canWrite, colors = accentSliderColors(),
            onValueChange = { bright = it; SystemControls.setBrightness(ctx, (it * 255).toInt()) }
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Media volume", Modifier.weight(1f), fontWeight = FontWeight.Medium)
            Text("${(vol * 100).toInt()}%", color = Pal.accent, fontFamily = mono)
        }
        Slider(
            value = vol, colors = accentSliderColors(),
            onValueChange = { vol = it; SystemControls.setVolumeRatio(ctx, it) }
        )
        HorizontalDivider(color = Pal.line)
        ToggleRow("Layar tetap menyala (saat app terbuka)", keepOn.value) { keepOn.value = it }
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GhostButton("Network", Modifier.weight(1f).height(44.dp)) { SystemControls.openNetwork(ctx) }
            GhostButton("Display", Modifier.weight(1f).height(44.dp)) { SystemControls.openDisplay(ctx) }
            GhostButton("Battery", Modifier.weight(1f).height(44.dp)) { SystemControls.openBatterySaver(ctx) }
        }
    }
}
