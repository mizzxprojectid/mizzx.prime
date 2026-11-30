# MIZZX PRIME — kompatibilitas Android 9–17

- minSdk 28 (Android 9) · compileSdk 36 · targetSdk 35 · AGP 8.13.2 · Gradle 8.13 · JDK 17.
- Android 17 (API 37): berjalan lewat kompatibilitas platform. Jangan naikkan targetSdk ke 37 sebelum diuji.
  Perubahan Android 17 yang relevan: batas memori per app berbasis RAM perangkat → overlay sengaja ringan (View biasa,
  sampling hanya saat panel terbuka, cache ikon ≤ 6 MB). Dari daftar perubahan resmi yang saya periksa tidak ada perubahan
  langsung pada API overlay; tetap validasi di perangkat.

## Matriks per versi

| Android | Overlay | Foreground service | Notifikasi | "Kembali ke game" |
|---|---|---|---|---|
| 9 (28) | `TYPE_APPLICATION_OVERLAY`; izin via Pengaturan | `startForegroundService` + `startForeground(id, n)` | tanpa izin runtime | bebas |
| 10 (29) | sama | sama; `currentThermalStatus` tersedia | sama | dibatasi, tetapi app dengan izin overlay & window terlihat dikecualikan |
| 11 (30) | sama; `maximumWindowMetrics` dipakai untuk batas layar | sama | sama | sama |
| 12/12L (31–32) | sama | service **harus dimulai saat PRIME di layar** (Game Space melakukannya) | sama | sama |
| 13 (33) | sama | sama | `POST_NOTIFICATIONS` runtime (diminta sekali); bila ditolak service tetap jalan tanpa notifikasi | sama |
| 14 (34) | sama | wajib tipe `specialUse` + `FOREGROUND_SERVICE_SPECIAL_USE` (sudah di manifest & `ServiceCompat`) | sama | sama |
| 15 (35, target) | sama; overlay harus *terlihat* agar jadi pengecualian start activity | sama; edge-to-edge dipaksa (UI memakai inset) | sama | sama |
| 16 (36) | sama | sama | sama | sama |
| 17 (37) | sama (lihat catatan memori) | sama | sama | sama |

OEM (MIUI/HyperOS, ColorOS, One UI, FuntouchOS) bisa menambah pembatasan: izin overlay per-app, "autostart", pembatasan baterai.
Bila overlay hilang di game, minta pengguna mengecualikan PRIME dari penghemat baterai.

## Izin
`SYSTEM_ALERT_WINDOW` (overlay), `FOREGROUND_SERVICE` + `_SPECIAL_USE`, `POST_NOTIFICATIONS`, `PACKAGE_USAGE_STATS` (opsional),
`KILL_BACKGROUND_PROCESSES`, `ACCESS_NOTIFICATION_POLICY` (opsional, hanya untuk DND). Shizuku opsional (FPS & suhu).

## Daftar uji perangkat (belum dijalankan)
1. Cold start: intro tampil, LEWATI/ketuk dua kali/Back berfungsi, transisi mulus ke Game Space; animasi sistem dimatikan → intro dilewati.
2. Game Space: game terdeteksi (Play Store & APK manual), ikon muncul, search, favorit (tekan lama & ☆) bertahan setelah app ditutup.
3. START GAME tanpa izin overlay → halaman izin; kembali → pill "OVERLAY SIAP"; START GAME → game terbuka + tombol mengambang.
4. Android 13+: dialog notifikasi sekali; tolak → overlay tetap jalan.
5. Overlay: geser, tempel tepi, rotasi (tidak keluar layar), buka/kecilkan panel, nilai monitoring berubah tiap detik, KEMBALI KE GAME dari app lain, BOOST, DND on/off (mode lama pulih), Akhiri sesi + aksi notifikasi.
6. FPS: dengan Shizuku READY di game 3D → angka masuk akal dibanding developer options/alat lain; tanpa Shizuku → N/A.
7. Kill PRIME dari recents saat sesi: overlay masih ada (service tidak ikut task) → "Akhiri sesi" menutupnya.
