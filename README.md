# ZR Screen Recorder

Perekam layar dengan panel overlay.

- FPS 30 / 60 / 90 / 120 (90 dan 120 butuh layar HP yang mendukung; jika encoder menolak, otomatis turun ke 60 lalu 30)
- Audio: Mute, Mic, Internal (Android 10+), Mic+Internal
- Bitrate: Auto (menyesuaikan resolusi x FPS, maks 24 Mbps), 8M, 16M, 24M
- Hasil di `Movies/ZR`

## Build APK lewat GitHub Actions
1. Buat repo baru di GitHub, upload semua isi folder ini.
2. Buka tab **Actions** → workflow **Build ZR APK** (jalan otomatis saat push, atau klik *Run workflow*).
3. Setelah selesai, download artifact **ZR-apk** di bagian bawah halaman run.

## Tampilan
- Beranda: daftar rekaman (thumbnail, durasi, resolusi, ukuran) + tombol FAB (Settings, Rekam)
- Settings: Video Quality (720p/1080p/1440p/Native), Countdown 0-10 detik
- Overlay: panel 2x2 (START/STOP, FPS, AUDIO, BITRATE) + bubble IDLE/REC (tap bubble = buka/tutup panel)

## Cara pakai
1. Buka ZR, tekan chevron di kanan bawah, lalu ikon kamera. Izinkan Overlay, Mikrofon, Notifikasi.
2. Panel melayang muncul. Tap tombol FPS / AUDIO / BITRATE untuk ganti pilihan.
3. Tap **START**. Setelah countdown, rekaman mulai. Tap **STOP** untuk berhenti.
