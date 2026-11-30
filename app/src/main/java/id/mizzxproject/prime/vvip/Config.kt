package id.mizzxproject.prime.vvip

import android.content.Context
import android.content.Intent
import android.net.Uri

object Config {
    const val BRAND = "MIZZX PRIME"
    const val TAGLINE = "Unlock Your Device Potential"
    const val SITE = "mizzxproject.id"
    const val VERSION = "1.0.0 Flagship Edition"

    /**
     * GANTI dengan link kontakmu, contoh WhatsApp: "https://wa.me/6282129386452".
     * Selama masih berisi XXXX, tombol "Hubungi" otomatis disembunyikan.
     */
    const val CONTACT_URL = "https://wa.me/62X82129386452"

    /** Harga tampil di layar VVIP. Kosong = tampil "Hubungi untuk harga". Contoh: "Rp25.000 / bulan". */
    const val PRICE_PRO = "25.000"
    const val PRICE_EXPERIENCE = "50.000"
    const val PRICE_LIFETIME = "80.000"

    fun price(t: Tier): String = when (t) {
        Tier.BASIC -> "Gratis"
        Tier.PRO -> PRICE_PRO
        Tier.EXPERIENCE -> PRICE_EXPERIENCE
        Tier.LIFETIME -> PRICE_LIFETIME
    }.ifBlank { "Hubungi untuk harga" }

    fun contactReady() = !CONTACT_URL.contains("XXXX")

    fun openContact(ctx: Context, deviceId: String, plan: String? = null) {
        val sep = if (CONTACT_URL.contains("?")) "&" else "?"
        val url = CONTACT_URL + sep + "text=" +
            Uri.encode("Halo, saya mau beli paket ${plan ?: ""} $BRAND. ID perangkat: $deviceId")
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) { }
    }
}
