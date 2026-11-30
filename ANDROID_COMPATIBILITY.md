# MIZZX PRIME — kompatibilitas

- minSdk 28 (Android 9) · compileSdk 36 · targetSdk 35 · AGP 8.13.2 · Gradle 8.13 · JDK 17.
- Android 15+ memaksa edge-to-edge: layar memakai inset status/navigation bar.

## Izin (semuanya minimum)
| Izin | Untuk | Catatan |
|---|---|---|
| `KILL_BACKGROUND_PROCESSES` | Smart Boost | Izin normal, tanpa dialog |
| `ACCESS_NOTIFICATION_POLICY` | Do Not Disturb | Opsional, diberikan lewat Pengaturan |
| `WRITE_SETTINGS` | Brightness | Opsional, diberikan lewat Pengaturan |

Tidak ada `INTERNET` (lisensi diverifikasi offline), `QUERY_ALL_PACKAGES`, overlay, foreground service, ataupun root.

## Batasan Android yang berlaku
- Clock CPU dan suhu CPU/GPU dibaca dari sysfs; banyak HP memblokirnya untuk app biasa → tampil **N/A**.
- FPS game lain tidak bisa diukur app pihak ketiga tanpa akses khusus, jadi tidak ditampilkan.
- `killBackgroundProcesses` best-effort: sistem boleh menghidupkan proses itu lagi.
- Cache yang dibersihkan hanya milik app ini.

## Daftar uji perangkat (belum dijalankan)
1. Tanpa key: hanya layar lisensi; Back tidak membuka dashboard.
2. Key Pro valid: dashboard terbuka; EXTREME, BOOST+PLAY, dan warna neon non-default memunculkan dialog upgrade.
3. Key Experience/Lifetime: ketiga fitur terbuka, warna neon tersimpan setelah app ditutup.
4. Hapus lisensi → app kembali terkunci, tema kembali Cyber Cyan.
5. Telemetri berubah tiap ~1,5 dtk; CPU clock/suhu N/A bila sysfs diblokir, tanpa crash.
6. Boost: RAM bebas tampil; saat HP panas (thermal ≥ SEVERE) boost ditahan oleh Thermal Guard.
7. Game Launcher: game terdeteksi, TAMBAH GAME menyimpan pilihan, PLAY dan BOOST+PLAY membuka game.
8. DND, brightness (setelah izin), volume, Network/Display/Battery membuka layar sistem yang benar.
9. Tile Quick Settings "PRIME Boost" aktif hanya bila lisensi valid.
