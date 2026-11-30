package id.mizzxproject.prime

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.mizzxproject.prime.center.GamingCenterScreen
import id.mizzxproject.prime.core.PrimeStore
import id.mizzxproject.prime.ui.AppTheme
import id.mizzxproject.prime.ui.Pal
import id.mizzxproject.prime.vvip.Feature
import id.mizzxproject.prime.vvip.License
import id.mizzxproject.prime.vvip.VvipScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val crash = getSharedPreferences("crash", MODE_PRIVATE)
        val trace = crash.getString("trace", null)
        val store = PrimeStore(this)
        applyTheme(store, License.tier(this)?.has(Feature.NEON_THEMES) == true)

        setContent {
            AppTheme {
                Surface(Modifier.fillMaxSize(), color = Pal.bg) {
                    var lic by remember { mutableStateOf(License.current(this@MainActivity)) }
                    if (trace != null) {
                        CrashScreen(trace) { crash.edit().clear().apply(); recreate() }
                    } else {
                        PrimeRoot(
                            lic = lic, store = store,
                            onLicenseChanged = {
                                lic = License.current(this@MainActivity)
                                applyTheme(store, (lic as? License.Result.Ok)?.tier?.has(Feature.NEON_THEMES) == true)
                            },
                            onLogout = {
                                License.logout(this@MainActivity)
                                lic = License.current(this@MainActivity)
                                applyTheme(store, false)
                            }
                        )
                    }
                }
            }
        }
    }
}

/** Warna neon pilihan hanya untuk paket yang membukanya; selain itu Cyber Cyan bawaan. */
private fun applyTheme(st: PrimeStore, allowed: Boolean) = Pal.apply(if (allowed) st.accentIdx else 0)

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

/** Tanpa key valid: hanya layar lisensi. Dengan key valid: Gaming Control Center. */
@Composable
fun PrimeRoot(lic: License.Result?, store: PrimeStore, onLicenseChanged: () -> Unit, onLogout: () -> Unit) {
    val ok = lic as? License.Result.Ok
    var showPlans by rememberSaveable { mutableStateOf(false) }

    if (ok == null) {
        VvipScreen(
            tier = null, lic = null, failReason = (lic as? License.Result.Fail)?.reason, locked = true,
            onBack = null, onChanged = onLicenseChanged, onLogout = onLogout
        )
    } else if (showPlans) {
        BackHandler { showPlans = false }
        VvipScreen(
            tier = ok.tier, lic = ok, failReason = null, locked = false,
            onBack = { showPlans = false }, onChanged = onLicenseChanged,
            onLogout = { showPlans = false; onLogout() }
        )
    } else {
        GamingCenterScreen(tier = ok.tier, lic = ok, store = store, onLicense = { showPlans = true })
    }
}
