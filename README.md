# MIZZX PRIME — Flagship Edition

mizzxproject.id · Android Performance Optimizer · *Unlock Your Device Potential*

- Project: `MIZZX_PRIME`
- Package ID: `id.mizzxproject.prime`
- minSdk 28 (Android 9) · compileSdk 36 · targetSdk 35 · Kotlin + Jetpack Compose
- Build: push ke GitHub (Actions) atau `gradle assembleDebug` (Gradle 8.9, JDK 17)

## Struktur source (`app/src/main/java/id/mizzxproject/prime`)

| Paket | Tahap | Isi |
|---|---|---|
| `core` | — | Model, `DeviceReader` (ActivityManager, BatteryManager, PowerManager, DisplayManager), `PrimeStore`, `Perms`, `GameDb` |
| `dashboard` | 2 | `DashboardScreen`, `Live` (loader tunggal semua layar), `TeleHistory` (grafik) |
| `boost` | 3 | `BoostEngine` (Smart Boost), `CacheManager`, `ProfileManager`, `RestoreManager`, `BoostScreen` |
| `thermal` | 4, 8 | `ThermalReader`, `SmartThermal` (level + adaptive), `ThermalGuard` (respons + proteksi berlebihan), `ThermalScreen` |
| `touch` | 5 | `PrimeTouchScreen` (refresh rate, resolusi, density, dukungan display, input, pintasan) |
| `nextgen` | 12 | `CinematicIntro` (intro), `PrimeNextgenScreen` (Game Space), `GameScanner`, `AppIcons` |
| `ai` | 6 | `IntelligenceEngine`, `PatternDetector`, `AnomalyDetector`, `LearningEngine`, `LearningEvaluator`, `RecommendationEngine`, `DecisionLogger`, `AiScreen` |
| `gaming` | 7 | `GameSessionTracker`, `GameAnalysis`, `GameScreen`, `GamePicker`, `HistoryScreen` |
| `vvip` | 9 | `License` (tidak diubah), `Tier`/`Feature`/`Plans`, `Config`, `VvipScreen`, `UpsellDialog` |
| `service` | 3, 7, 12 | `PrimeMonitorService` (Background Monitor), `PrimeGameOverlayService` (floating button + panel), `FpsMonitor`, `BoostTileService`, `BoostWidget`, `Notifier`, `Svc`, `PrimeState` |
| `shizuku` | 11 | `ShizukuBridge`, `ShellService` + AIDL (allowlist: `dumpsys thermalservice`, `dumpsys SurfaceFlinger --list`, `--latency <layer>` tanpa shell) |
| `ui` | — | `Theme` (Black + Champagne Gold), `Components`, `Nav`, `SettingsScreens`, `PermissionPanels` |

Nama modul AI di spesifikasi (`intelligence_engine`, `pattern_detector`, …) dipetakan ke class Kotlin PascalCase dengan nama yang sama.

## Izin (minimum permission)

`INTERNET`, `PACKAGE_USAGE_STATS`, `FOREGROUND_SERVICE` (+ `_SPECIAL_USE` wajib di Android 14), `POST_NOTIFICATIONS`,
`KILL_BACKGROUND_PROCESSES` (izin normal untuk Smart Boost). `QUERY_ALL_PACKAGES` tidak dipakai (diganti `<queries>`). Root tidak diperlukan.


## MIZZX PRIME NEXTGEN

NEXTGEN menggantikan halaman awal dan HUD NEXUS lama. Bilah navigasi bawah kini menampilkan
**NEXTGEN · PRIME · BOOST · GAME · MENU**. Modul Dashboard, Smart Boost, AI, Thermal Guard,
Game/History, Prime Touch, dan VVIP tetap berada di jalur masing-masing.

### Fitur yang sudah diimplementasikan pada source ini
- Monitor RAM live memakai `ActivityManager.MemoryInfo`.
- Pembacaan frekuensi CPU core yang dapat diakses melalui sysfs (ditampilkan sebagai rata-rata core yang terbaca).
- Refresh rate dan density layar dibaca dari Android.
- Pemeriksaan kemampuan multi-touch dari fitur perangkat.
- Pintasan menuju pengaturan layar dan aksesibilitas/input Android.

### Batasan yang belum dipindahkan dari APK Blue Magic
Pemeriksaan string DEX APK referensi menemukan nama kelas `CpuIndicatorView`, `RamIndicatorView`,
`TouchShapeViewLeft`, `TouchShapeViewRight`, `SmartDPITile`, `FPSMonitor`, serta nama
`SingleTouchAcceleration` dan `MultiTouchAcceleration`. Temuan string ini bukan bukti perilaku
lengkap atau izin yang dipakai implementasi aslinya.

NEXTGEN belum mengklaim menyediakan overlay bentuk sentuhan kiri/kanan, akselerasi driver sentuh,
perubahan Smart DPI otomatis, atau FPS game eksternal. Android biasa membatasi akses tersebut;
angka FPS game tidak dipalsukan dan DPI sistem tidak diubah diam-diam. Implementasi lanjutan
memerlukan reverse engineering perilaku yang lebih lengkap, pengujian perangkat, dan jalur izin
sistem/vendor yang sah.

### Penghapusan NEXUS
Halaman `NexusHudScreen`, service `NexusOverlayService`, registrasi service manifest, dan permission
overlay/write-settings yang hanya dipakai HUD lama telah dihapus dari project source ini.

**Status validasi:** source sudah diperbarui dan pemeriksaan referensi statis dilakukan. Build APK
belum dijalankan di lingkungan ini karena Gradle/Gradle Wrapper tidak tersedia; jalankan build
melalui workflow GitHub Actions atau lingkungan Android Gradle Plugin yang sesuai sebelum instalasi.

## PRIME NEXTGEN — alur & fitur

**Alur:** buka app → *Cinematic Intro* (bisa dilewati) → *Game Space* → pilih game → **START GAME** →
game terbuka dengan *Gaming Overlay* (tombol mengambang) di atasnya.

### 1. Cinematic Intro (`nextgen/CinematicIntro.kt`)
- Logo "M": cincin emas tergambar, logo muncul dengan overshoot, judul dengan sapuan cahaya (shimmer).
- Glow ambient + 72 partikel emas (Canvas; dibaca di fase draw saja, tanpa recompose per frame).
- Transisi keluar: partikel melesat, logo/judul memudar, lalu layar intro fade + scale-out ke Game Space (dipasang di `MainActivity`).
- **Lewati:** tombol LEWATI (pojok kanan atas, area sentuh ≥ 48dp), ketuk dua kali, atau tombol Back.
- Aksesibilitas: bila skala animator sistem = 0 (animasi dimatikan), intro dilewati otomatis.
- Durasi 3,6 dtk (`INTRO_SECONDS`).

### 2. Game Space (`nextgen/PrimeNextgenScreen.kt`, `GameScanner.kt`, `AppIcons.kt`)
- **Deteksi game:** semua app berlauncher, ditandai game bila `ApplicationInfo.CATEGORY_GAME`, `FLAG_IS_GAME`, atau ada di `GameDb`.
  Tanpa `QUERY_ALL_PACKAGES` (memakai `<queries>`). App yang tidak terdeteksi tetap bisa dipilih di tab SEMUA.
- **Library** grid dengan ikon app asli (dimuat di background + LruCache ≈ 6 MB), tab GAME / FAVORIT / SEMUA.
- **Search** nama atau package.
- **Favorit:** tekan lama pada game, atau ☆ di panel sesi. Disimpan di `PrimeStore.favorites` (terpisah dari daftar
  game yang dipantau `PrimeStore.games`, jadi tidak terkena batas paket Basic).
- **Launcher:** START GAME memeriksa izin overlay (fallback halaman pengaturan untuk OEM), meminta izin notifikasi sekali
  (Android 13+), memulai service overlay *selagi PRIME di layar*, lalu membuka game.

### 3. Gaming Overlay (`service/PrimeGameOverlayService.kt`, `FpsMonitor.kt`)
- **Floating button** bisa digeser, menempel ke tepi kiri/kanan, posisi diingat. Ketuk → panel; "–" → kembali jadi tombol.
- **Panel:** FPS, RAM %, rata-rata frekuensi CPU, suhu & level baterai, refresh rate layar, status termal (Android 10+).
  Sampling 1 dtk **hanya saat panel terbuka**.
- **Quick settings:** BOOST (memakai `BoostEngine`, game dikecualikan), DND (alarm tetap bunyi; mode lama dipulihkan saat
  dimatikan/sesi berakhir; perlu akses "Jangan ganggu"), BUKA PRIME.
- **KEMBALI KE GAME** membawa task game yang sudah berjalan ke depan.
- **Akhiri sesi:** tombol ×, "Akhiri sesi", atau aksi "Hentikan" di notifikasi.

### Batasan yang jujur
- **FPS game lain tidak bisa dibaca app biasa.** Angka FPS hanya muncul bila Shizuku aktif dan layer game ditemukan lewat
  `dumpsys SurfaceFlinger --latency`; selain itu tampil **N/A** (tidak dipalsukan). Format output SurfaceFlinger berbeda antar
  Android/OEM, jadi wajib diuji per perangkat.
- **CPU usage (%)** tidak tersedia sejak Android 8 (`/proc/stat` diblokir); yang ditampilkan adalah frekuensi core yang terbaca sysfs.
- Overlay tidak menutup sendiri saat game ditutup (tanpa Usage Access tidak ada sinyal yang andal); gunakan "Akhiri sesi".
- Tidak ada akselerasi sentuh/driver, perubahan DPI, atau perubahan refresh rate sistem.

### Status validasi
Source ditulis dan dicek statis (keseimbangan sintaks, referensi simbol). **Belum dikompilasi dan belum diuji di perangkat** —
lingkungan penulisan tidak punya Android SDK/Gradle/jaringan. Jalankan `gradle assembleDebug` / GitHub Actions dan ikuti
daftar uji di `ANDROID_COMPATIBILITY.md`.

## PRIME NEXTGEN — Gaming Control Center (overlay)

Muncul otomatis setelah **START GAME** di Game Space (dashboard layar penuh di atas game). Tombol ◀ / ✕ di header:
kembali ke game (dashboard mengecil jadi tombol "P" yang bisa digeser; ketuk untuk membuka lagi) / akhiri sesi.

| Area | Isi |
|---|---|
| Header | Home (buka PRIME), Timer sesi (ketuk = jeda/lanjut, tekan lama = reset), Kembali ke game, Akhiri sesi |
| Panel kiri | Crosshair Assistant, Monitor Info (HUD FPS/CPU/RAM/suhu), Monitor Emu (deteksi emulator + frekuensi tiap core), Smart DPI (100/90/80%) |
| Tengah | Logo, CPU (GHz), RAM (GB), tombol Performance (boost sesuai profil aktif), gauge CPU+RAM |
| Panel kanan | Optimize, Tingkatkan (ganti profil), Brightness, Refresh Rate (Auto/…Hz), Screenshot, Feature 6 (Jangan Ganggu), Feature 7, Feature 8 (slot kosong) |

Ketergantungan: **Shizuku** untuk Smart DPI, Refresh Rate, Screenshot, dan FPS game. Brightness memakai izin
"Ubah pengaturan sistem". DPI & refresh rate dikembalikan otomatis saat sesi berakhir.

Logo tengah: otomatis memakai ikon aplikasi game yang sedang dimainkan (fallback: ikon PRIME).
Dashboard tampil kompak di tengah layar dan semi-transparan; sentuhan di luar jendelanya tetap sampai ke game.
