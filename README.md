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


## MIZZX PRIME NEXUS HUD (V3)

Buka aplikasi → tab **NEXUS** (halaman utama) → pilih game di Perpustakaan → **Launch**. Tab merah di tepi layar bisa digeser
(menempel ke kiri/kanan); ketuk untuk membuka panel.

- **Kiri:** Home (buka MIZZX PRIME), timer sesi, Crosshair (overlay visual statis), Monitoring Info (CPU/RAM),
  Position Floating, Display/DPI (buka pengaturan Android), gauge CPU GHz, slider kecerahan.
- **Kanan:** gauge RAM GB, chip mode (Balanced/Gaming), slider volume, Optimize (Smart Boost), Open Game,
  Refresh Rate (buka pengaturan), Close Game (kembali ke Home + hentikan proses latar), Hide HUD.

**Batasan jujur:** FPS game lain tidak dapat dibaca aplikasi biasa, jadi tidak ditampilkan dan tidak dipalsukan.
Panel tidak mengubah parameter/sensitivitas di dalam game. Tombol Screenshot dan slot SOON dihapus sampai benar-benar berfungsi.
Kode belum dikompilasi di sandbox; build lewat GitHub Actions.
