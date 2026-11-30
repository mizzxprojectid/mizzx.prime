package id.mizzxproject.prime.touch

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.input.InputManager
import android.provider.Settings
import android.view.InputDevice
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import id.mizzxproject.prime.core.DeviceReader
import id.mizzxproject.prime.core.Perms
import id.mizzxproject.prime.ui.*

/** Pemeriksaan input yang tersedia. Hanya membaca; tidak mengubah pengaturan sistem. */
object PrimeTouch {
    data class InputInfo(val multitouch: String, val gamepads: Int, val keyboards: Int, val stylus: Boolean)

    fun inputInfo(ctx: Context): InputInfo {
        val pm = ctx.packageManager
        val mt = when {
            pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN_MULTITOUCH_JAZZHAND) -> "5+ titik"
            pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN_MULTITOUCH_DISTINCT) -> "2+ titik terpisah"
            pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN_MULTITOUCH) -> "Multitouch dasar"
            pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN) -> "Satu titik"
            else -> "Tidak ada layar sentuh"
        }
        var pads = 0
        var keys = 0
        var stylus = false
        val im = ctx.getSystemService(Context.INPUT_SERVICE) as InputManager
        for (id in im.inputDeviceIds) {
            val d = im.getInputDevice(id) ?: continue
            if (d.isVirtual) continue
            val s = d.sources
            if (s and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
                s and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK) pads++
            if (d.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC) keys++
            if (s and InputDevice.SOURCE_STYLUS == InputDevice.SOURCE_STYLUS) stylus = true
        }
        return InputInfo(mt, pads, keys, stylus)
    }

    val shortcuts = listOf(
        "Pengaturan layar" to Settings.ACTION_DISPLAY_SETTINGS,
        "Pengaturan keyboard / input" to Settings.ACTION_INPUT_METHOD_SETTINGS,
        "Keyboard fisik" to Settings.ACTION_HARD_KEYBOARD_SETTINGS,
        "Aksesibilitas (sentuhan)" to Settings.ACTION_ACCESSIBILITY_SETTINGS
    )
}

/** PRIME TOUCH */
@Composable
fun PrimeTouchScreen() {
    val ctx = LocalContext.current
    val display = remember { DeviceReader.display(ctx) }
    val input = remember { PrimeTouch.inputInfo(ctx) }
    var cur by remember { mutableIntStateOf(DeviceReader.refreshRate(ctx)) }
    LaunchedEffect(Unit) {
        while (true) { cur = DeviceReader.refreshRate(ctx); kotlinx.coroutines.delay(1000) }
    }
    var msg by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenTitle("PRIME TOUCH", "Informasi layar dan input")

        Panel(glow = true) {
            CardLabel("Refresh rate")
            Text("$cur Hz", style = MaterialTheme.typography.headlineMedium, color = Pal.accent)
            InfoRow("Didukung", if (display.rates.isEmpty()) "N/A" else display.rates.joinToString(" / ") + " Hz")
        }

        Panel {
            CardLabel("Resolusi & density")
            InfoRow("Resolusi fisik", "${display.widthPx} x ${display.heightPx} px")
            InfoRow("Density", "${display.densityDpi} dpi")
        }

        Panel {
            CardLabel("Dukungan display")
            InfoRow("Refresh rate tinggi (>60 Hz)", if (display.rates.any { it > 60 }) "Didukung" else "Tidak")
            InfoRow("HDR", if (display.hdr) "Didukung" else "Tidak")
            InfoRow("Wide color gamut", if (display.wideColor) "Didukung" else "Tidak")
            display.modes.forEach { Hint(it) }
        }

        Panel {
            CardLabel("Pemeriksaan input")
            InfoRow("Multitouch", input.multitouch)
            InfoRow("Gamepad terhubung", "${input.gamepads}")
            InfoRow("Keyboard fisik", "${input.keyboards}")
            InfoRow("Stylus", if (input.stylus) "Terdeteksi" else "Tidak")
        }

        SectionLabel("Pintasan pengaturan Android")
        PrimeTouch.shortcuts.forEach { (label, action) ->
            val available = remember(action) { Perms.canResolve(ctx, Intent(action)) }
            GhostButton(
                if (available) label else "$label (tidak tersedia)",
                Modifier.fillMaxWidth(), enabled = available
            ) {
                if (!Perms.open(ctx, Intent(action))) msg = "Tidak bisa membuka pengaturan ini."
            }
        }
        if (msg.isNotEmpty()) Hint(msg, Pal.warn)
        Hint(
            "MIZZX PRIME tidak mengubah refresh rate atau sensitivitas sentuh secara paksa. " +
                "Pengaturan itu dikendalikan sistem, jadi gunakan pintasan di atas."
        )
        Spacer(Modifier.height(8.dp))
    }
}
