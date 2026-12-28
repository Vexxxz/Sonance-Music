<div align="center">
  <img src="assets/banner.png" alt="Sonance, aplikasi musik untuk Android"/>

  <p>
    <a href="https://sonance-web.vercel.app"><b>Website</b></a> ·
    <a href="https://github.com/Vexxxz/Sonance-Music/releases/latest"><b>Unduh</b></a> ·
    <a href="https://discord.gg/DgYqpHJtwy"><b>Discord</b></a> ·
    <a href="CHANGELOG.md"><b>Catatan rilis</b></a>
  </p>

  <p><a href="README.md">English</a> · <b>Bahasa Indonesia</b></p>
</div>

Sonance adalah aplikasi musik untuk Android. Lagunya berasal dari YouTube Music dan diputar tanpa iklan. Kalau tersedia versi FLAC, Sonance memutar versi itu. Playlist Spotify dan YouTube Music juga bisa dibuka di sini.

Aplikasi ini gratis, open source, dan bisa dipakai di Android 8.0 ke atas.

## Yang baru di 1.7

- FLAC bisa langsung diputar tanpa memasang ekstensi.
- Lagu bisa diekspor ke file FLAC, lengkap dengan metadata dan sampulnya.
- Miaw Room, rumah untuk kucing piksel yang menemani selama lagu diputar.
- Lirik bisa dijadikan video MP4 dari dalam aplikasi.
- Backup otomatis ke HP atau Google Drive.
- Dynamic Island, navigasi bawah yang mengambang, dan tampilan baru untuk kedelapan tema.

Daftar lengkapnya ada di [catatan rilis](CHANGELOG.md).

## Fitur

**Pemutar.** Mendukung FLAC sampai 24-bit kalau sumbernya tersedia. Kalau tidak, lagu diputar dalam Opus atau AAC. Lagu bisa diunduh atau diekspor ke FLAC beserta sampulnya. Ada crossfade, Automix (masih beta), ekualiser dengan profil AutoEq, dan Penghemat Data. Dengan USB DAC yang didukung, keluaran audionya bisa bit-perfect.

**Lirik.** Tampil per baris atau per kata, tergantung lirik yang tersedia. Lirik bisa diterjemahkan dan diromanisasi. Lirik juga bisa dijadikan video MP4 sampai 1080p 60 fps.

**Dengar bareng.** Buat room dan bagikan kodenya, lalu semua orang di room mendengar lagu yang sama. Scrobble Last.fm dan status Discord juga didukung.

**Pengenalan lagu.** Cari tahu judul lagu yang sedang terdengar di sekitarmu.

**Backup.** Tersimpan otomatis di HP, dan bisa juga ke Google Drive.

**Miaw.** Kucing piksel yang muncul di layar selama lagu diputar. Miaw punya rumah, aksesori, dan widget sendiri.

**Dynamic Island.** Kontrol lagu di sekitar kamera depan. Fitur ini mati secara bawaan dan bisa dinyalakan di Pengaturan.

## Cara pasang

1. Unduh APK dari [website](https://sonance-web.vercel.app) atau [halaman rilis](https://github.com/Vexxxz/Sonance-Music/releases/latest).
2. Buka file APK-nya. Kalau Android meminta izin untuk memasang dari sumber ini, izinkan.
3. Ketuk **Instal**.

## Server audio sendiri

Opsional. Kalau punya server audio, buka **Pengaturan > Ekstensi Audio**, ketuk **Tambah Ekstensi**, lalu isi nama dan URL-nya. Nyalakan **Utamakan Audio Ekstensi** supaya server itu dicoba lebih dulu.

## Build dari kode sumber

Kamu butuh JDK 21 dan Android SDK.

```bash
git clone https://github.com/Vexxxz/Sonance-Music.git
cd Sonance-Music
echo "sdk.dir=/path/to/your/android/sdk" > local.properties
./gradlew assembleUniversalFossDebug
```

Varian FOSS tidak butuh Firebase. Untuk varian GMS (dengan Cast dan laporan crash) atau APK rilis, ikuti [SETUP.md](SETUP.md) (bahasa Inggris).

## Lapor bug

Laporkan bug atau usulkan fitur lewat [Issues](https://github.com/Vexxxz/Sonance-Music/issues). Untuk bug, sertakan tipe HP dan versi Android. Kalau mau ikut mengembangkan Sonance, baca [CONTRIBUTING.md](CONTRIBUTING.md) dulu.

## Kredit

Sonance dikembangkan dari kode [Echo Music](https://github.com/EchoMusicApp/Echo-Music) dan sudah dimodifikasi sejak 2026.

Terima kasih juga untuk:

- [Metrolist](https://github.com/MetrolistGroup/Metrolist), [Vivi Music](https://github.com/vivizzz007/vivi-music), dan [ArchiveTune](https://github.com/koiverse/ArchiveTune): ide dan referensi
- [Better Lyrics](https://better-lyrics.boidu.dev/) dan [SimpMusic](https://github.com/maxrave-dev/SimpMusic): lirik
- [Music Recognizer](https://github.com/aleksey-saenko/MusicRecognizer): pengenalan lagu
- [BravePipe](https://github.com/bravepipeproject/BravePipe): mesin pemutar cadangan

## Penafian

- Sonance bukan aplikasi resmi dan tidak terkait dengan Google, YouTube, atau Spotify.
- Sonance tidak menyimpan atau menyebarkan file lagu dan video. Semua konten berasal dari layanan aslinya dan tetap milik pemegang hak ciptanya.
- Pengguna bertanggung jawab mematuhi hukum hak cipta setempat dan ketentuan layanan yang dipakai.
- Aplikasi ini disediakan apa adanya, tanpa jaminan.
- Dukung musisi yang kamu suka, misalnya dengan berlangganan [YouTube Premium](https://www.youtube.com/premium).

Pemegang hak cipta yang keberatan dengan kode di repo ini bisa membuat [issue](https://github.com/Vexxxz/Sonance-Music/issues). Kami tidak bisa menghapus lagu atau video karena file-nya tidak ada di server kami.

## Lisensi

[GPL-3.0](LICENSE)
