# MIZZX PRIME — Flagship Edition

mizzxproject.id · Android Performance Optimizer · *Unlock Your Device Potential*

- Project: `MIZZX_PRIME`
- Package ID: `id.mizzxproject.prime`
- minSdk 26 · targetSdk 34 · Kotlin + Jetpack Compose
- Build: push ke GitHub (Actions) atau `gradle assembleDebug` (Gradle 8.9, JDK 17)

## Struktur source (`app/src/main/java/id/mizzxproject/prime`)

| Paket | Tahap | Isi |
|---|---|---|
| `core` | — | Model, `DeviceReader` (ActivityManager, BatteryManager, PowerManager, DisplayManager), `PrimeStore`, `Perms`, `GameDb` |
| `dashboard` | 2 | `DashboardScreen`, `Live` (loader tunggal semua layar), `TeleHistory` (grafik) |
| `boost` | 3 | `BoostEngine` (Smart Boost), `CacheManager`, `ProfileManager`, `RestoreManager`, `BoostScreen` |
| `thermal` | 4, 8 | `ThermalReader`, `SmartThermal` (level + adaptive), `ThermalGuard` (respons + proteksi berlebihan), `ThermalScreen` |
| `touch` | 5 | `PrimeTouchScreen` (refresh rate, resolusi, density, dukungan display, input, pintasan) |
| `nextgen` | 12 | `PrimeNextgenScreen` (monitor CPU frequency/RAM, display density, kemampuan multitouch, status FPS terbatas) |
| `ai` | 6 | `IntelligenceEngine`, `PatternDetector`, `AnomalyDetector`, `LearningEngine`, `LearningEvaluator`, `RecommendationEngine`, `DecisionLogger`, `AiScreen` |
| `gaming` | 7 | `GameSessionTracker`, `GameAnalysis`, `GameScreen`, `GamePicker`, `HistoryScreen` |
| `vvip` | 9 | `License` (tidak diubah), `Tier`/`Feature`/`Plans`, `Config`, `VvipScreen`, `UpsellDialog` |
| `service` | 3, 7 | `PrimeMonitorService` (Background Monitor), `BoostTileService`, `BoostWidget`, `Notifier`, `Svc`, `PrimeState` |
| `shizuku` | 11 | `ShizukuBridge`, `ShellService` + AIDL (allowlist: `dumpsys thermalservice`) |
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

## PRIME NEXTGEN game-mode flow

- The app's first screen is a single **LAUNCH** entry point.
- Tapping it runs a short MIZZX PRIME logo transition, then opens the PRIME NEXTGEN game center.
- Select an installed launcher app from the searchable game library and tap **START GAME**.
- PRIME starts a small floating game-session panel above the game using Android `TYPE_APPLICATION_OVERLAY`.
- Android requires the user to grant **Display over other apps** permission. PRIME opens the official system permission page and asks the user to return and tap START GAME again.
- The overlay can be dismissed with its × control. It does not claim to apply undocumented touch-driver or FPS tweaks.
