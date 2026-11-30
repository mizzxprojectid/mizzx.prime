package id.mizzxproject.prime.ui

import androidx.compose.ui.unit.dp
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import id.mizzxproject.prime.core.Perms
import id.mizzxproject.prime.shizuku.ShizukuBridge
import id.mizzxproject.prime.shizuku.ShizukuState
import kotlinx.coroutines.delay

private class PermItem(val title: String, val desc: String, val granted: Boolean, val actionLabel: String, val action: () -> Unit)

/** Daftar izin minimum. Semua opsional kecuali yang tertulis; status diperbarui otomatis. */
@Composable
fun PermissionList() {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(800); tick++ } }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    val t = tick  // memaksa rekomposisi tiap polling
    val shz = if (t >= 0) ShizukuBridge.state() else ShizukuState.UNAVAILABLE

    val items = listOf(
        PermItem("Notifikasi", "Status dan peringatan suhu, baterai, dan Thermal Guard.", Perms.notifGranted(ctx), "Izinkan") {
            if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        },
        PermItem("Usage Access", "Mendeteksi game yang dibuka dan mencatat sesi bermain.", Perms.hasUsageAccess(ctx), "Izinkan") {
            Perms.open(ctx, Perms.usageAccessIntent())
        },
        PermItem(
            "Shizuku · diperlukan untuk suhu CPU/GPU",
            "Membaca suhu CPU/GPU lewat perintah allowlist. Tanpa ini, suhu CPU/GPU tampil N/A; fitur lain tetap jalan.",
            shz == ShizukuState.READY,
            if (shz == ShizukuState.NEEDS_PERMISSION) "Beri izin"
            else if (ShizukuBridge.managerInstalled(ctx)) "Buka" else "Unduh"
        ) {
            if (shz == ShizukuState.NEEDS_PERMISSION) ShizukuBridge.requestPermission()
            else Perms.open(ctx, ShizukuBridge.managerIntent(ctx))
        }
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEach {
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(it.title, fontWeight = FontWeight.Medium)
                        Hint(it.desc)
                    }
                    if (it.granted) Text("Aktif", color = Pal.ok, fontSize = 13.sp)
                    else TextButton(onClick = it.action) { Text(it.actionLabel, color = Pal.accent) }
                }
            }
        }
    }
}
