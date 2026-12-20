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

## Tampilan (v1.1)
- Tema gelap hijau-hitam, satu aksen mint, merah hanya untuk tanda rekam
- Loading: maskot membal masuk, cincin menyebar, busur progres, kilau anime, logo ZR + titik REC berkedip (digambar di Canvas)
- Beranda: header maskot, kartu "Mulai Rekam" + status izin, daftar rekaman dengan thumbnail dan badge durasi
- Settings: kualitas, FPS, audio, bitrate (segmen), countdown, goyang untuk berhenti
- Overlay: bubble maskot (menempel ke tepi layar) + panel Mulai Rekam dan tile FPS / AUDIO / BITRATE

## Saat merekam
Bubble dan panel dicopot dari layar sehingga tidak masuk ke video. Ikon notifikasi juga disembunyikan dari status bar (channel prioritas minimum).
Cara berhenti:
1. Tombol **Berhenti** di notifikasi (ada timer)
2. Tile **ZR Recorder** di Quick Settings (edit panel QS, tambahkan tile ZR)
3. Goyang HP 3 kali (bisa dimatikan di Settings)

## Cara pakai
1. Buka ZR, tekan **Mulai Rekam**. Izinkan Overlay, Mikrofon, Notifikasi.
2. Panel melayang muncul. Tap tile FPS / AUDIO / BITRATE untuk ganti pilihan.
3. Tap **Mulai Rekam** di panel. Setelah countdown, rekaman mulai dan ikon hilang.
4. Berhenti lewat salah satu cara di atas.

## Ikon
`python3 tools_mascot_generator.py` membuat ulang maskot (ic_mascot, ic_launcher_foreground, ic_launcher_bg) dan preview.svg.
