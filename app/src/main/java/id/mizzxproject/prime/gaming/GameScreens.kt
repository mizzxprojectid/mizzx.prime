package id.mizzxproject.prime.gaming

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.mizzxproject.prime.boost.BoostEngine
import id.mizzxproject.prime.boost.ProfileManager
import id.mizzxproject.prime.core.AppItem
import id.mizzxproject.prime.core.GameDb
import id.mizzxproject.prime.core.Perms
import id.mizzxproject.prime.core.PrimeProfile
import id.mizzxproject.prime.core.PrimeStore
import id.mizzxproject.prime.dashboard.Live
import id.mizzxproject.prime.service.PrimeState
import id.mizzxproject.prime.service.Svc
import id.mizzxproject.prime.ui.*
import id.mizzxproject.prime.vvip.Feature
import id.mizzxproject.prime.vvip.Plans
import id.mizzxproject.prime.vvip.Tier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun labelOf(apps: List<AppItem>, pkg: String): String =
    GameDb.initial.firstOrNull { it.pkg == pkg }?.name ?: apps.firstOrNull { it.pkg == pkg }?.label ?: pkg

/** PRIME GAMING ENGINE */
@Composable
fun GameScreen(
    live: Live?, store: PrimeStore, apps: List<AppItem>, favs: Set<String>, autos: Set<String>, tier: Tier,
    onUpsell: (Feature) -> Unit, onAuto: (String) -> Unit, onToggle: (String) -> Unit,
    onManage: () -> Unit, onChanged: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("") }
    var profileFor by remember { mutableStateOf<String?>(null) }
    var autoMode by remember { mutableStateOf(store.autoMode) }
    var usage by remember { mutableStateOf(Perms.hasUsageAccess(ctx)) }
    var sessions by remember { mutableStateOf(store.sessions()) }
    LaunchedEffect(live?.snap?.time) {
        usage = Perms.hasUsageAccess(ctx)
        sessions = store.sessions()
    }
    val detected = remember(apps) { GameDb.installed(ctx).filter { it.pkg !in favs } }
    val favApps = favs.map { AppItem(labelOf(apps, it), it) }.sortedBy { it.label.lowercase() }
    val active = PrimeState.activeGame

    fun play(app: AppItem) {
        scope.launch {
            busy = app.pkg
            val pref = if (tier.has(Feature.GAME_PROFILE)) store.gameProfile(app.pkg) else "REC"
            val wanted = if (pref == "REC") live?.rec?.profile ?: PrimeProfile.GAMING else PrimeProfile.from(pref)
            val prof = ProfileManager.clamp(tier, wanted)
            val r = withContext(Dispatchers.Default) { BoostEngine.smartBoost(ctx, store, prof, app.pkg, "play") }
            status = r.message + if (r.executed) "" else " Game tetap dibuka."
            if (!GameDb.launch(ctx, app.pkg)) status = "Game tidak bisa dibuka."
            onChanged()
            busy = null
        }
    }

    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenTitle("PRIME GAMING ENGINE", "Deteksi, profil, peluncur, dan analisis bermain")

        if (!usage) {
            Panel {
                CardLabel("Deteksi game belum aktif")
                Hint("Izinkan Usage Access agar MIZZX PRIME bisa mendeteksi game yang dibuka dan mencatat sesi.")
                PrimaryButton("Izinkan Usage Access", Modifier.fillMaxWidth()) { Perms.open(ctx, Perms.usageAccessIntent()) }
            }
        }

        Panel(glow = active != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CardLabel("Sesi sekarang")
                Spacer(Modifier.weight(1f))
                StatusPill(if (active != null) "Bermain" else "Idle", if (active != null) Pal.accent else Pal.muted)
            }
            if (active != null) {
                Text(labelOf(apps, active), fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                PrimeState.activeProfile?.let { InfoRow("Profil", it.label) }
                live?.let { InfoRow("Thermal", it.thermal.level.label, levelColor(it.thermal.level.rank)) }
            } else Hint("Belum ada game yang berjalan.")
            live?.let {
                Spacer(Modifier.height(2.dp))
                InfoRow("Rekomendasi profil", it.rec.profile.label, Pal.accent)
                it.rec.reasons.take(2).forEach { r -> Hint(r) }
            }
        }

        SectionLabel("Mode gaming otomatis")
        Panel {
            GatedToggle("Gaming otomatis saat game Auto dibuka", Feature.AUTO_MODE, tier, autoMode, onUpsell) { on ->
                if (on && !Perms.hasUsageAccess(ctx)) {
                    Perms.open(ctx, Perms.usageAccessIntent())
                    status = "Izinkan Usage Access, lalu aktifkan lagi."
                } else {
                    autoMode = on; store.autoMode = on; Svc.syncMonitor(ctx, store)
                }
            }
            Hint("Saat game bertanda Auto dibuka: Smart Boost dijalankan dengan profil game, dibatasi Thermal Guard.")
        }

        SectionLabel("Game kamu")
        if (!tier.has(Feature.UNLIMITED_GAMES)) Hint("Basic: ${favs.size}/${Plans.BASIC_MAX_GAMES} game favorit. Pro untuk tanpa batas.")
        if (favApps.isEmpty()) Hint("Belum ada game favorit. Tambahkan dari daftar terdeteksi atau 'Tambah / kelola game'.")
        favApps.forEach { app ->
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(app.label, Modifier.weight(1f), fontWeight = FontWeight.Medium)
                    Text(if (tier.has(Feature.AUTO_MODE)) "Auto" else "Auto · Pro", fontSize = 12.sp, color = Pal.muted)
                    Spacer(Modifier.width(6.dp))
                    Switch(checked = app.pkg in autos, onCheckedChange = { onAuto(app.pkg) }, colors = accentSwitchColors())
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(if (busy == app.pkg) "Memproses..." else "Mainkan", Modifier.weight(1f), enabled = busy == null) { play(app) }
                    GhostButton(if (tier.has(Feature.GAME_PROFILE)) "Profil" else "Profil · Pro", Modifier.weight(1f)) {
                        if (tier.has(Feature.GAME_PROFILE)) profileFor = app.pkg else onUpsell(Feature.GAME_PROFILE)
                    }
                }
            }
        }
        GhostButton("Tambah / kelola game", Modifier.fillMaxWidth()) { onManage() }

        if (detected.isNotEmpty()) {
            SectionLabel("Terdeteksi di HP ini")
            detected.forEach { app ->
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(app.label, fontWeight = FontWeight.Medium)
                            Hint(app.pkg)
                        }
                        TextButton(onClick = { onToggle(app.pkg) }) { Text("Tambah", color = Pal.accent) }
                    }
                }
            }
        }

        sessions.lastOrNull()?.let { s ->
            SectionLabel("Analisis sesi terakhir")
            Panel {
                val fmt = remember { SimpleDateFormat("d MMM, HH:mm", Locale("id", "ID")) }
                Row {
                    Text(labelOf(apps, s.pkg), Modifier.weight(1f), fontWeight = FontWeight.Medium)
                    Text("${s.durSec / 60} menit", color = Pal.accent, fontSize = 13.sp)
                }
                Hint(fmt.format(Date(s.start)))
                if (s.ramBefore > 0 || s.tempBefore > 0f) {
                    GameAnalysis.summary(s).forEach { Text(it, fontSize = 13.sp) }
                    Hint(GameAnalysis.verdict(s, store.alertTemp), Pal.accent)
                } else Hint("Sesi lama: data sebelum/sesudah belum tersedia.")
            }
        }

        if (status.isNotEmpty()) Text(status, color = Pal.accent, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
    }

    profileFor?.let { pkg ->
        GameProfileDialog(labelOf(apps, pkg), pkg, store, tier, onUpsell) { profileFor = null }
    }
}

@Composable
fun GameProfileDialog(
    name: String, pkg: String, store: PrimeStore, tier: Tier,
    onUpsell: (Feature) -> Unit, onClose: () -> Unit
) {
    val options = listOf("REC", "BALANCED", "GAMING", "EXTREME")
    val names = listOf("Rekomendasi AI", "Balanced", "Gaming", "Extreme")
    var idx by remember { mutableIntStateOf(options.indexOf(store.gameProfile(pkg)).coerceAtLeast(0)) }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Pal.surface,
        title = { Text(name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Hint("Profil yang dipakai saat game ini dimainkan. 'Rekomendasi AI' memilih sesuai kondisi perangkat.")
                ChoiceRow(names, idx) { i ->
                    if (options[i] == "EXTREME" && !tier.has(Feature.EXTREME_MODE)) onUpsell(Feature.EXTREME_MODE)
                    else idx = i
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { store.setGameProfile(pkg, options[idx]); onClose() }) { Text("Simpan", color = Pal.accent) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Batal", color = Pal.muted) } }
    )
}

/** Daftar semua aplikasi untuk memilih game favorit. */
@Composable
fun GamePicker(store: PrimeStore, apps: List<AppItem>, favs: Set<String>, onToggle: (String) -> Unit, onDone: () -> Unit) {
    var q by remember { mutableStateOf("") }
    val known = GameDb.initial.map { it.pkg }.toSet()
    val sorted = remember(apps) { apps.sortedWith(compareByDescending<AppItem> { it.pkg in known }.thenBy { it.label.lowercase() }) }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ScreenTitle("Kelola game", "Centang untuk menjadikan game favorit")
        SearchField(q) { q = it }
        LazyColumn(Modifier.weight(1f)) {
            items(sorted.filter { it.label.contains(q, ignoreCase = true) }, key = { it.pkg }) { a ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = a.pkg in favs, onCheckedChange = { onToggle(a.pkg) },
                        colors = CheckboxDefaults.colors(checkedColor = Pal.accent, checkmarkColor = Pal.onAccent, uncheckedColor = Pal.muted)
                    )
                    Text(a.label, Modifier.weight(1f))
                    if (a.pkg in known) StatusPill("Game", Pal.accent)
                }
            }
        }
        PrimaryButton("Selesai", Modifier.fillMaxWidth(), onClick = onDone)
    }
}
