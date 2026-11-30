package id.mizzxproject.prime.vvip

import android.content.Context
import android.provider.Settings
import android.util.Base64
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

/**
 * Lisensi offline: key = base64url(payload) + "." + base64url(tanda tangan ECDSA P-256).
 * payload = "<ID-PERANGKAT>|<hari-kedaluwarsa>|<paket>"  (0 = permanen).
 * paket: P = Pro, E = Experience, L = Lifetime (selalu permanen). Semua paket berbayar.
 * Key lama tanpa kolom paket dianggap Pro. Tidak ada paket gratis: tanpa key app terkunci.
 * Key hanya bisa dibuat pemilik (private key ada di keygen, tidak ikut di APK)
 * dan hanya berlaku di 1 HP karena terikat ID perangkat.
 */
object License {
    private const val PUBLIC_KEY = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEpFOJGBrUtdQIEZNaEUxtSfwUayMPHGxFvpjWbiYEjliXeFzuH5Q2I6RtliMFotEg4EPG7XGmtXOKTDObQ+mtfA=="

    sealed class Result {
        data class Ok(val expiryDay: Long, val tier: Tier) : Result()
        data class Fail(val reason: String) : Result()
    }

    /** ID perangkat 12 karakter, tampil sebagai XXXX-XXXX-XXXX. */
    fun deviceId(ctx: Context): String {
        val raw = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"
        val h = MessageDigest.getInstance("SHA-256").digest(("mizzx|" + raw).toByteArray())
        val hex = h.joinToString("") { "%02X".format(it) }.take(12)
        return hex.chunked(4).joinToString("-")
    }

    private fun b64(s: String): ByteArray =
        Base64.decode(s, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

    fun verify(ctx: Context, rawKey: String): Result {
        val key = rawKey.filter { !it.isWhitespace() }
        val parts = key.split(".")
        if (parts.size != 2) return Result.Fail("Format key tidak valid.")
        return try {
            val payload = b64(parts[0])
            val sig = b64(parts[1])
            val pub = KeyFactory.getInstance("EC")
                .generatePublic(X509EncodedKeySpec(Base64.decode(PUBLIC_KEY, Base64.DEFAULT)))
            val ok = Signature.getInstance("SHA256withECDSA").run {
                initVerify(pub); update(payload); verify(sig)
            }
            if (!ok) return Result.Fail("Key tidak valid.")
            val f = String(payload).split("|")
            if (f.size != 2 && f.size != 3) return Result.Fail("Key tidak valid.")
            if (f[0] != deviceId(ctx)) return Result.Fail("Key ini untuk perangkat lain.")
            val exp = f[1].toLongOrNull() ?: return Result.Fail("Key tidak valid.")
            val tier = if (f.size == 2) Tier.PRO else when (f[2]) {
                "B" -> return Result.Fail("Paket Basic sudah tidak tersedia.")
                "P" -> Tier.PRO
                "E" -> Tier.EXPERIENCE
                "L" -> Tier.LIFETIME
                else -> return Result.Fail("Key tidak valid.")
            }
            val expEff = if (tier == Tier.LIFETIME) 0L else exp
            val today = System.currentTimeMillis() / 86_400_000L
            if (expEff != 0L && today > expEff) Result.Fail("Key sudah kedaluwarsa.") else Result.Ok(expEff, tier)
        } catch (e: Exception) {
            Result.Fail("Key tidak valid.")
        }
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("lic", Context.MODE_PRIVATE)

    fun saved(ctx: Context): String? = prefs(ctx).getString("key", null)

    /** Cek ulang key tersimpan tiap app dibuka, jadi mengedit file prefs tidak berguna. */
    fun current(ctx: Context): Result? = saved(ctx)?.let { verify(ctx, it) }

    fun activate(ctx: Context, key: String): Result {
        val r = verify(ctx, key)
        if (r is Result.Ok) prefs(ctx).edit().putString("key", key.filter { !it.isWhitespace() }).apply()
        return r
    }

    /** Paket aktif, atau null bila belum ada key valid (app terkunci). */
    fun tier(ctx: Context): Tier? = (current(ctx) as? Result.Ok)?.tier

    fun logout(ctx: Context) { prefs(ctx).edit().clear().apply() }

    fun expiryText(day: Long): String {
        if (day == 0L) return "Permanen"
        val left = day - System.currentTimeMillis() / 86_400_000L
        return "Sisa $left hari"
    }
}
