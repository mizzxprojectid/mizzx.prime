package id.mizzxproject.prime

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.mizzxproject.prime.ai.AiScreen
import id.mizzxproject.prime.boost.BoostScreen
import id.mizzxproject.prime.core.AppItem
import id.mizzxproject.prime.core.DeviceReader
import id.mizzxproject.prime.core.PrimeStore
import id.mizzxproject.prime.dashboard.DashboardScreen
import id.mizzxproject.prime.dashboard.Live
import id.mizzxproject.prime.dashboard.LiveLoader
import id.mizzxproject.prime.dashboard.TeleHistory
import id.mizzxproject.prime.gaming.GamePicker
import id.mizzxproject.prime.gaming.GameScreen
import id.mizzxproject.prime.gaming.HistoryScreen
import id.mizzxproject.prime.service.Svc
import id.mizzxproject.prime.thermal.ThermalScreen
import id.mizzxproject.prime.touch.PrimeTouchScreen
import id.mizzxproject.prime.nextgen.PrimeNextgenScreen
import id.mizzxproject.prime.nextgen.CinematicIntro
import id.mizzxproject.prime.ui.*
import id.mizzxproject.prime.vvip.Feature
import id.mizzxproject.prime.vvip.License
import id.mizzxproject.prime.vvip.Plans
import id.mizzxproject.prime.vvip.Tier
import id.mizzxproject.prime.vvip.UpsellDialog
import id.mizzxproject.prime.vvip.VvipScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val crash = getSharedPreferences("crash", MODE_PRIVATE)
        val trace = crash.getString("trace", null)
        val store = PrimeStore(this)
        applyTheme(store)
        setContent {
            var themeRev by remember { mutableIntStateOf(0) }
            AppTheme {
                var showIntro by rememberSaveable { mutableStateOf(trace == null) }
                Box(Modifier.fillMaxSize()) {
                Surface(Modifier.fillMaxSize(), color = Pal.bg) {
                    var lic by remember { mutableStateOf(License.current(this@MainActivity)) }
                    fun refresh() {
                        lic = License.current(this@MainActivity)
                        applyTheme(store)
                        themeRev++
                        Svc.syncMonitor(this@MainActivity, store)
                    }
                    if (trace != null) {
                        CrashScreen(trace) { crash.edit().clear().apply(); recreate() }
                    } else {
                        // Basic gratis: app langsung terbuka tanpa key.
                        key(themeRev) {
                            PrimeRoot(
                                lic = lic, store = store,
                                onLicenseChanged = { refresh() },
                                onLogout = { License.logout(this@MainActivity); refresh() },
                                onThemeChanged = { themeRev++ }
                            )
                        }
                    }
                }
                // Intro sinematik di atas app; PrimeRoot sudah dimuat di bawahnya (library siap saat intro selesai).
                AnimatedVisibility(
                    visible = showIntro,
                    exit = fadeOut(tween(650, easing = FastOutSlowInEasing)) + scaleOut(tween(650), targetScale = 1.06f)
                ) { CinematicIntro { showIntro = false } }
                }
            }
        }
    }
}

/** Tema kustom hanya untuk paket yang membukanya; selain itu Champagne Gold bawaan. */
private fun ComponentActivity.applyTheme(st: PrimeStore) {
    if (License.tier(this).has(Feature.THEMES)) Pal.apply(st.accentIdx, st.amoled) else Pal.apply(0, false)
}

@Composable
fun CrashScreen(trace: String, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Aplikasi sempat crash", style = MaterialTheme.typography.titleLarge)
        Text("Screenshot layar ini dan kirim ke developer (mizzxproject.id).")
        Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text("Hapus laporan & coba lagi") }
        SelectionContainer { Text(trace.take(3500), fontSize = 10.sp) }
    }
}

@Composable
fun PrimeRoot(
    lic: License.Result?, store: PrimeStore,
    onLicenseChanged: () -> Unit, onLogout: () -> Unit, onThemeChanged: () -> Unit
) {
    val okLic = lic as? License.Result.Ok
    val tier = okLic?.tier ?: Tier.BASIC
    val ctx = LocalContext.current
    var upsell by remember { mutableStateOf<Feature?>(null) }
    var tab by remember { mutableIntStateOf(Dest.START) }
    var apps by remember { mutableStateOf(emptyList<AppItem>()) }
    var favs by remember { mutableStateOf(store.games) }
    var autos by remember { mutableStateOf(store.autoGames) }
    var wizard by remember { mutableStateOf(!store.onboarded) }
    var live by remember { mutableStateOf<Live?>(null) }
    var rev by remember { mutableIntStateOf(0) }
    val tele = remember { TeleHistory() }

    LaunchedEffect(Unit) { apps = withContext(Dispatchers.Default) { DeviceReader.installedApps(ctx) } }
    LaunchedEffect(Unit) { Svc.syncMonitor(ctx, store) }
    LaunchedEffect(tier, rev) {
        while (true) {
            val l = withContext(Dispatchers.Default) {
                try { LiveLoader.load(ctx, store, tier) } catch (e: Exception) { null }
            }
            if (l != null) { live = l; tele.push(l) }
            delay(1500)
        }
    }

    if (wizard) {
        OnboardingScreen { store.onboarded = true; wizard = false }
        return
    }

    BackHandler(enabled = tab != Dest.START) { tab = Dest.back(tab) }

    val onToggleGame: (String) -> Unit = { pkg ->
        if (pkg !in favs && !tier.has(Feature.UNLIMITED_GAMES) && favs.size >= Plans.BASIC_MAX_GAMES) {
            upsell = Feature.UNLIMITED_GAMES
        } else {
            store.toggleGame(pkg)
            favs = store.games
            autos = store.autoGames
        }
    }
    val onAutoGame: (String) -> Unit = { pkg ->
        if (pkg !in autos && !tier.has(Feature.AUTO_MODE)) upsell = Feature.AUTO_MODE
        else { store.toggleAuto(pkg); autos = store.autoGames }
    }
    val changed: () -> Unit = { rev++ }
    val showUpsell: (Feature) -> Unit = { upsell = it }

    Scaffold(
        containerColor = Pal.bg,
        topBar = {
            Column(Modifier.background(Pal.bg).statusBarsPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "MIZZX PRIME", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold,
                        fontSize = 17.sp, letterSpacing = 3.sp, color = Pal.accent
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        tier.label.uppercase(), color = Pal.accent, fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp,
                        modifier = Modifier.clickable { tab = Dest.VVIP }
                    )
                }
                HorizontalDivider(color = Pal.line)
            }
        },
        bottomBar = { BottomBar(tab) { tab = it } }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            Crossfade(
                targetState = tab,
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                label = "screen"
            ) { dest ->
                when (dest) {
                    Dest.DASH -> DashboardScreen(live, tele, store, tier, changed)
                    Dest.BOOST -> BoostScreen(live, store, tier, changed, showUpsell) { tab = Dest.GAME }
                    Dest.GAME -> GameScreen(
                        live, store, apps, favs, autos, tier, showUpsell, onAutoGame, onToggleGame,
                        onManage = { tab = Dest.GAME_PICKER }, onChanged = changed
                    )
                    Dest.GAME_PICKER -> GamePicker(store, apps, favs, onToggleGame) { tab = Dest.GAME }
                    Dest.AI -> AiScreen(live, tier, showUpsell)
                    Dest.THERMAL -> ThermalScreen(live, store, changed)
                    Dest.TOUCH -> PrimeTouchScreen()
                    Dest.NEXTGEN -> PrimeNextgenScreen(store)
                    Dest.HISTORY -> HistoryScreen(store, apps, tier, showUpsell)
                    Dest.VVIP -> VvipScreen(tier, okLic, (lic as? License.Result.Fail)?.reason, onLicenseChanged)
                    Dest.SETTINGS -> SettingsScreen(
                        store, okLic, tier, onVvip = { tab = Dest.VVIP }, onUpsell = showUpsell,
                        onLogout = onLogout, onChanged = onThemeChanged
                    )
                    else -> MenuTab(tier) { tab = it }
                }
            }
        }
    }
    upsell?.let { f ->
        UpsellDialog(f, onPlans = { upsell = null; tab = Dest.VVIP }, onDismiss = { upsell = null })
    }
}
