package id.mizzxproject.prime.vvip

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.mizzxproject.prime.ui.*

@Composable
fun UpsellDialog(feature: Feature, onPlans: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Pal.surface,
        title = { Text("Fitur ${feature.min.label}", fontFamily = FontFamily.Monospace) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(feature.title, fontWeight = FontWeight.Medium)
                Text(feature.desc, color = Pal.muted)
                Text("Tersedia di paket Experience dan Lifetime.", fontSize = 13.sp)
            }
        },
        confirmButton = { TextButton(onClick = onPlans) { Text("LIHAT PAKET", color = Pal.accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("NANTI", color = Pal.muted) } }
    )
}

/**
 * Layar lisensi & paket berbayar. [locked] = belum ada key valid: ini satu-satunya layar yang bisa dibuka.
 * Sistem lisensi (License.kt) tidak berubah: key offline terikat ID perangkat, ditandatangani ECDSA.
 */
@Composable
fun VvipScreen(
    tier: Tier?, lic: License.Result.Ok?, failReason: String?, locked: Boolean,
    onBack: (() -> Unit)?, onChanged: () -> Unit, onLogout: () -> Unit
) {
    val ctx = LocalContext.current
    val deviceId = remember { License.deviceId(ctx) }
    var key by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var copied by remember { mutableStateOf(false) }
    var ok by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf(false) }

    fun clipboard() = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

    fun submit() {
        when (val r = License.activate(ctx, key)) {
            is License.Result.Ok -> {
                ok = "Paket ${r.tier.label} aktif · ${License.expiryText(r.expiryDay)}"
                error = null; key = ""; onChanged()
            }
            is License.Result.Fail -> { error = r.reason; ok = null }
        }
    }

    Box(Modifier.fillMaxSize()) {
        CyberBackdrop()
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (onBack != null) {
                Text("‹ KEMBALI", color = Pal.accent, fontFamily = FontFamily.Monospace, fontSize = 13.sp,
                    modifier = Modifier.clickable { onBack() }.padding(vertical = 4.dp))
            }
            ScreenTitle("PRIME VVIP", if (locked) "Lisensi diperlukan" else Config.TAGLINE)
            Hint(
                if (locked) "Semua paket berbayar. Masukkan key lisensi untuk membuka Gaming Control Center."
                else "Pro, Experience, dan Lifetime dibuka lewat key lisensi."
            )

            Panel(glow = true) {
                CardLabel("Paket kamu")
                Text(
                    if (tier == null) "Belum aktif" else tier.label + if (lic != null) " · ${License.expiryText(lic.expiryDay)}" else "",
                    fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = Pal.accent
                )
                if (failReason != null && lic == null) Text(failReason, color = Pal.danger, fontSize = 13.sp)
            }

            Plans.all.forEach { plan ->
                val current = plan.tier == tier
                Panel(glow = current) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(plan.tier.label.uppercase(), Modifier.weight(1f), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        if (current) StatusPill("Aktif", Pal.accent)
                    }
                    Text(Config.price(plan.tier), color = Pal.accent, fontWeight = FontWeight.Medium)
                    Hint(plan.tagline)
                    Spacer(Modifier.height(2.dp))
                    plan.items.forEach { Text("› $it", fontSize = 13.sp) }
                    if (plan.tier.rank > (tier?.rank ?: 0) && Config.contactReady()) {
                        Spacer(Modifier.height(6.dp))
                        PrimaryButton("Beli ${plan.tier.label}", Modifier.fillMaxWidth()) {
                            Config.openContact(ctx, deviceId, plan.tier.label)
                        }
                    }
                }
            }

            Panel {
                CardLabel("Aktifkan key")
                Hint("Kirim ID perangkat ini saat beli. Key hanya berlaku di HP ini.")
                Surface(
                    shape = cut(12.dp, 12.dp), color = Pal.surfaceHi,
                    border = BorderStroke(1.dp, Pal.line),
                    modifier = Modifier.fillMaxWidth().clickable {
                        clipboard().setPrimaryClip(ClipData.newPlainText("device", deviceId)); copied = true
                    }
                ) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(deviceId, Modifier.weight(1f), fontFamily = FontFamily.Monospace, fontSize = 16.sp, letterSpacing = 1.sp)
                        Text(if (copied) "Tersalin" else "Salin", color = Pal.accent, fontSize = 12.sp)
                    }
                }
                OutlinedTextField(
                    value = key, onValueChange = { key = it; error = null; ok = null },
                    placeholder = { Text("Tempel key di sini", color = Pal.muted) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
                    shape = cut(12.dp, 12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = Pal.text),
                    isError = error != null,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Pal.accent, unfocusedBorderColor = Pal.line,
                        errorBorderColor = Pal.danger, cursorColor = Pal.accent,
                        focusedContainerColor = Pal.surface, unfocusedContainerColor = Pal.surface,
                        errorContainerColor = Pal.surface
                    )
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(error ?: ok ?: "", color = if (error != null) Pal.danger else Pal.accent, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        val t = clipboard().primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString().orEmpty()
                        if (t.isNotBlank()) { key = t; error = null; ok = null }
                    }) { Text("Tempel", color = Pal.accent, fontSize = 12.sp) }
                }
                PrimaryButton("Aktifkan", Modifier.fillMaxWidth(), enabled = key.isNotBlank()) { submit() }
                if (Config.contactReady()) {
                    GhostButton("Minta key via chat", Modifier.fillMaxWidth()) { Config.openContact(ctx, deviceId) }
                }
            }
            if (lic != null) GhostButton("Hapus lisensi dari HP ini", Modifier.fillMaxWidth()) { confirm = true }
            Spacer(Modifier.navigationBarsPadding().height(8.dp))
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        containerColor = Pal.surface,
        title = { Text("Hapus lisensi?") },
        text = { Text("Key dihapus dari HP ini dan app terkunci lagi. Masukkan key lagi untuk membukanya.") },
        confirmButton = { TextButton(onClick = { confirm = false; onLogout() }) { Text("Hapus", color = Pal.danger) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Batal", color = Pal.muted) } }
    )
}
