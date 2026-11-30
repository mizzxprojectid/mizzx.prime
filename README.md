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


## MIZZX PRIME NEXUS HUD

Menu → **MIZZX PRIME NEXUS HUD** → izinkan *Display over other apps* → aktifkan HUD.
Tombol merah **N** dapat digeser dan diketuk saat game berjalan. Panel menyediakan
monitor RAM, pembacaan frekuensi CPU jika sysfs perangkat mengizinkan, dan crosshair
overlay opsional. Hentikan HUD dari layar NEXUS atau action notifikasi.

**Batasan Android:** FPS game lain tidak dapat dibaca secara andal oleh aplikasi biasa
tanpa akses khusus/perangkat atau API game; karena itu HUD menampilkan `--` dan tidak
mengarang angka. Crosshair adalah overlay visual sederhana, bukan alat bidik otomatis.
