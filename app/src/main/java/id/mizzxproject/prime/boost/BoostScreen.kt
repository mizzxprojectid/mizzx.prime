package id.mizzxproject.prime.boost

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.mizzxproject.prime.core.PrimeProfile
import id.mizzxproject.prime.core.PrimeStore
import id.mizzxproject.prime.dashboard.Live
import id.mizzxproject.prime.service.PrimeState
import id.mizzxproject.prime.service.Svc
import id.mizzxproject.prime.ui.*
import id.mizzxproject.prime.vvip.Feature
import id.mizzxproject.prime.vvip.Tier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** PRIME BOOST ENGINE: Smart Boost, Cache Management, Profile Manager, Background Monitor, Restore Manager. */
@Composable
fun BoostScreen(
    live: Live?, store: PrimeStore, tier: Tier,
    onChanged: () -> Unit, onUpsell: (Feature) -> Unit, onOpenGames: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var sel by remember { mutableStateOf(store.profile) }
    LaunchedEffect(live?.snap?.time) { sel = store.profile }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var cacheKb by remember { mutableLongStateOf(CacheManager.ownCacheKb(ctx)) }
    var monitor by remember { mutableStateOf(store.monitorOn) }

    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenTitle("PRIME BOOST ENGINE", "Optimasi yang diizinkan Android, diawasi Thermal Guard")

        SectionLabel("Profile Manager")
        PrimeProfile.values().forEach { p ->
            ModeCard(p, selected = sel == p, locked = !ProfileManager.allowed(tier, p)) {
                if (ProfileManager.select(store, tier, p)) { sel = p; onChanged() }
                else onUpsell(Feature.EXTREME_MODE)
            }
        }

        SectionLabel("Smart Boost")
        Panel {
            Text("Menjalankan optimasi sesuai profil ${sel.tag}.", fontSize = 13.sp)
            live?.let { if (!it.guard.allowBoost || it.guard.intensityPct < 100) Hint(it.guard.message, Pal.warn) }
            PrimaryButton(if (busy) "Memproses..." else "Smart Boost", Modifier.fillMaxWidth(), enabled = !busy) {
                scope.launch {
                    busy = true
                    val r = withContext(Dispatchers.Default) { BoostEngine.smartBoost(ctx, store, sel, null) }
                    status = r.message
                    cacheKb = CacheManager.ownCacheKb(ctx)
                    onChanged()
                    busy = false
                }
            }
            if (status.isNotEmpty()) Text(status, color = Pal.accent, fontSize = 12.sp)
            Hint("Penghentian proses latar bersifat best-effort: Android boleh menjalankannya lagi, hasil berbeda tiap HP.")
        }

        SectionLabel("Game Launcher")
        GhostButton("Buka daftar game", Modifier.fillMaxWidth(), onClick = onOpenGames)

        SectionLabel("Cache Management")
        Panel {
            InfoRow("Cache PRIME saat ini", "$cacheKb KB")
            InfoRow("Total dibebaskan", "${store.cacheFreedKb} KB")
            GhostButton("Bersihkan cache PRIME", Modifier.fillMaxWidth()) {
                val kb = CacheManager.clearOwnCache(ctx)
                cacheKb = CacheManager.ownCacheKb(ctx)
                status = "Cache PRIME dibersihkan: $kb KB."
            }
            Hint("Hanya cache milik MIZZX PRIME. Android tidak mengizinkan app pihak ketiga menghapus cache app lain.")
        }

        SectionLabel("Background Monitor")
        Panel {
            ToggleRow("Pantau sistem & game di latar", monitor) {
                monitor = it; store.monitorOn = it; Svc.syncMonitor(ctx, store)
            }
            InfoRow("Status", if (PrimeState.monitorRunning) "Berjalan" else "Mati")
            PrimeState.activeGame?.let { InfoRow("Sesi game", it) }
            if (PrimeState.lastEvent.isNotEmpty()) Hint(PrimeState.lastEvent)
        }

        SectionLabel("Restore Manager")
        Panel {
            Hint(
                if (RestoreManager.hasSnapshot(store)) "Ada pengaturan tersimpan: ${RestoreManager.savedProfile(store)?.label}."
                else "Belum ada pengaturan tersimpan. Snapshot dibuat otomatis saat game dibuka atau Thermal Guard menurunkan profil."
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton("Pulihkan", Modifier.weight(1f)) {
                    status = RestoreManager.restore(store); sel = store.profile; onChanged()
                }
                GhostButton("Reset bawaan", Modifier.weight(1f)) {
                    status = RestoreManager.resetDefaults(store); sel = store.profile
                    monitor = store.monitorOn; Svc.syncMonitor(ctx, store); onChanged()
                }
            }
        }

        Panel {
            CardLabel("Statistik")
            InfoRow("Total boost", "${store.boostCount}")
            InfoRow("Aplikasi dihentikan", "${store.totalKilled}")
            InfoRow("RAM dibebaskan (terakhir)", "${store.lastFreed} MB")
        }
        Spacer(Modifier.height(8.dp))
    }
}
