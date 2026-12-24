<div align="center">
  <img src="assets/banner.png" alt="Sonance: musik lossless, lirik sinkron, dan semua playlist kamu di Android"/>

  <p>
    <a href="https://sonance-web.vercel.app"><b>Website</b></a> ·
    <a href="https://github.com/Vexxxz/Sonance-Music/releases/latest"><b>Unduh</b></a> ·
    <a href="https://discord.gg/DgYqpHJtwy"><b>Discord</b></a> ·
    <a href="CHANGELOG.md"><b>Catatan rilis</b></a>
  </p>

  <p><a href="README.md">English</a> · <b>Bahasa Indonesia</b></p>
</div>

Sonance itu aplikasi musik buat Android. Lagunya dari YouTube Music, tapi tanpa iklan. Liriknya jalan ngikutin lagu, dan playlist Spotify kamu bisa diimpor ke sini.

Gratis, open source, jalan di Android 8.0 ke atas.

## Bisa apa aja

**Muter lagu.** Lagunya bisa diunduh buat didengerin offline. Ada crossfade, Automix (masih beta), ekualiser dengan profil AutoEq, dan Penghemat Data. Mau FLAC? Sambungin dulu ekstensi audionya, caranya ada di bawah.

**Lirik.** Jalan per baris atau per kata, tergantung lirik yang ketemu. Bisa diterjemahin dan diromanisasi.

**Dengerin bareng.** Bikin room, kirim kodenya ke teman, nanti lagunya jalan barengan. Ada scrobble Last.fm dan status Discord juga.

**Cari lagu yang lagi keputar.** Dengerin sebentar, nanti ketahuan judulnya.

**Musik di server sendiri.** Bisa nyambung ke Jellyfin dan Navidrome.

**Tema.** Ada delapan, gelap dan terang.

## Cara pasang

1. Unduh APK-nya dari [website](https://sonance-web.vercel.app) atau [halaman rilis](https://github.com/Vexxxz/Sonance-Music/releases/latest).
2. Buka file-nya. Kalau Android minta izin pasang dari sumber ini, izinin.
3. Ketuk **Pasang** atau **Install**.

## Pakai server audio sendiri

Ini opsional, tapi perlu kalau mau FLAC. Buka **Pengaturan**, masuk ke **Extensions**, terus tambahin alamat server kamu.

## Build sendiri

Siapin JDK 21 dan Android SDK, terus:

```bash
git clone https://github.com/Vexxxz/Sonance-Music.git
cd Sonance-Music
echo "sdk.dir=/path/to/your/android/sdk" > local.properties
./gradlew assembleUniversalFossDebug
```

Varian FOSS nggak butuh Firebase. Kalau mau varian GMS (ada Cast dan laporan crash), atau mau bikin APK rilis, langkahnya ada di [SETUP.md](SETUP.md), dalam bahasa Inggris.

## Nemu bug?

Tulis di [Issues](https://github.com/Vexxxz/Sonance-Music/issues), sebutin tipe HP dan versi Android-nya. Ide fitur juga boleh. Kalau mau kirim kode, baca [CONTRIBUTING.md](CONTRIBUTING.md) dulu.

## Kredit

Sonance dibikin dari kode Echo Music yang dimodifikasi. Proyek-proyek ini juga banyak ngebantu:

| Proyek | Keterangan |
| :-- | :-- |
| **[Echo Music](https://github.com/EchoMusicApp/Echo-Music)** | Kode asal berlisensi GPL-3.0 dan arsitektur dasar |
| **[Metrolist](https://github.com/MetrolistGroup/Metrolist)** & **[Vivi Music](https://github.com/vivizzz007/vivi-music)** | Inspirasi dasar dan referensi arsitektur |
| **[ArchiveTune](https://github.com/koiverse/ArchiveTune)** | Inspirasi tampilan Material You |
| **[Better Lyrics](https://better-lyrics.boidu.dev/)** | Penyempurnaan dan sinkronisasi lirik |
| **[SimpMusic](https://github.com/maxrave-dev/SimpMusic)** | Referensi implementasi lirik |
| **[Music Recognizer](https://github.com/aleksey-saenko/MusicRecognizer)** | Pengenalan lagu (Sonance Find) |
| **[BravePipe](https://github.com/bravepipeproject/BravePipe)** | Penanganan dekripsi dan mesin pemutaran cadangan |

---

## Penafian Hukum & Ketentuan Penggunaan

### 1. 100% Gratis, Open Source, dan Nonkomersial

Sonance sepenuhnya adalah proyek open source (FOSS) yang dibuat murni untuk tujuan edukasi dan penggunaan pribadi. Kami tidak menjual aplikasi ini dan tidak mengambil keuntungan darinya dalam bentuk apa pun. Di dalam aplikasi tidak ada iklan, fitur premium, langganan, maupun biaya tersembunyi. Proyek ini sama sekali tidak memiliki nilai komersial atau tujuan finansial.

### 2. Browser Khusus dengan Penyaringan Konten

Sonance semata-mata berfungsi sebagai browser dan klien pihak ketiga yang khusus. Aplikasi ini hanya mengolah konten situs dan API YouTube serta YouTube Music yang tersedia untuk umum, lalu menampilkannya dalam antarmuka sendiri. Pengalaman tanpa iklan yang diberikan pada dasarnya tidak berbeda dari memakai browser biasa (seperti Chrome, Firefox, atau Brave) dengan ekstensi pemblokir iklan yang umum (seperti uBlock Origin).

### 3. Dukung Kreator Konten

Kami sangat menghargai kerja keras para artis, musisi, dan kreator konten. Kami sangat menganjurkan semua pengguna untuk berlangganan [YouTube Premium](https://www.youtube.com/premium). Berlangganan Premium adalah cara terbaik untuk mendukung kreator yang kamu dengarkan secara finansial dan menjaga platform tersebut terus berkembang. Sonance dibuat sebagai pembuktian konsep untuk pengembang dan penggemar, bukan untuk merugikan pendapatan kreator.

### 4. Tidak Menyimpan Materi Berhak Cipta

Kami tidak meng-host, mengunggah, mendistribusikan, atau menyimpan file audio, video, atau media berhak cipta apa pun di server kami. Semua konten yang diakses lewat aplikasi ini sepenuhnya tersimpan di server Google/YouTube dan tetap menjadi milik pemegang hak ciptanya masing-masing. Aplikasi ini hanya menjadi perantara untuk memutar tautan yang bisa diakses publik.

### 5. Tanggung Jawab Pengguna & Kontak Hukum

Perangkat lunak ini disediakan "APA ADANYA", tanpa jaminan apa pun. Pengembang Sonance tidak mendorong atau membenarkan pembajakan. Pengguna bertanggung jawab penuh untuk memastikan penggunaan aplikasi ini sesuai dengan hukum hak cipta setempat dan Ketentuan Layanan platform yang diakses.

Karena kami tidak meng-host file media apa pun, kami tidak bisa memproses permintaan penghapusan DMCA untuk konten audio atau video. Namun, jika kamu mewakili pemegang hak cipta atau punya keberatan hukum terkait kode open source-nya, silakan buat issue di: [https://github.com/Vexxxz/Sonance-Music/issues](https://github.com/Vexxxz/Sonance-Music/issues)

---

<div align="center">
  <p>Berlisensi <a href="LICENSE">GPL-3.0</a>. Turunan yang dimodifikasi dari <a href="https://github.com/EchoMusicApp/Echo-Music">Echo Music</a> (diperbarui 2026).</p>
</div>
