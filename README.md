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

## Cara pakai
1. Buka ZR, izinkan Overlay (wajib), Mikrofon, Notifikasi.
2. Tap **BUKA PANEL ZR**. Panel melayang muncul di atas aplikasi apa pun.
3. Pilih FPS, audio, bitrate, lalu **MULAI REKAM**. Countdown 3 detik, lalu pill timer muncul. Tap kotak merah untuk berhenti.
