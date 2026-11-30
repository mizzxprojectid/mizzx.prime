# MIZZX PRIME — Gaming Control Center (v2.0.0)

App Android (Kotlin + Jetpack Compose) dengan dua bagian saja:

1. **Lisensi & paket berbayar** — key offline (ECDSA P-256) terikat ID perangkat. Pro, Experience, Lifetime. Tidak ada paket gratis: tanpa key, app hanya menampilkan layar lisensi.
2. **Gaming Control Center** — satu layar bergaya futuristik/cyberpunk:
   - **Hero**: Perf Score (gauge), mode BALANCED / GAMING / EXTREME, tombol BOOST NOW.
   - **Live telemetry**: CPU clock, RAM, suhu, baterai, storage, refresh rate + grafik 90 detik.
   - **Game Launcher**: deteksi game otomatis, tambah manual, PLAY dan BOOST+PLAY.
   - **System control**: Do Not Disturb, brightness, volume, layar tetap menyala, pintasan Network/Display/Battery.
   - **Neon theme**: 5 warna aksen.
   - Quick Settings tile "PRIME Boost".

## Paket
| Paket | Isi |
|---|---|
| Pro | Dashboard lengkap, telemetri, Boost Balanced & Gaming, Game Launcher, System Control |
| Experience | Pro + mode EXTREME, BOOST+PLAY 1 ketuk, tema neon |
| Lifetime | Experience, tanpa masa berlaku |

## Konfigurasi
- `vvip/Config.kt`: `CONTACT_URL` (WhatsApp/kontak jual) dan harga `PRICE_*`.
- `vvip/License.kt`: `PUBLIC_KEY` tidak diubah, jadi key lama tetap valid. Key paket "B" (Basic) lama ditolak. Key tanpa kolom paket dianggap Pro.
- `vvip/Tier.kt`: pemetaan fitur → paket minimum.

## Build
`gradle assembleDebug` (JDK 17, Gradle 8.13) atau lewat GitHub Actions (`.github/workflows/build.yml`).

## Jujur soal batasan
Android membatasi app pihak ketiga. App ini **tidak** menaikkan clock CPU/GPU dan **tidak** mengukur FPS game lain. Optimasi = pembersihan proses latar (best-effort), cache app sendiri, dan Thermal Guard. Lihat `ANDROID_COMPATIBILITY.md`.
