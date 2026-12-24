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

Sonance berawal dari kode [Echo Music](https://github.com/EchoMusicApp/Echo-Music), lalu diubah jadi aplikasi sendiri sejak 2026.

Makasih juga buat [Metrolist](https://github.com/MetrolistGroup/Metrolist), [Vivi Music](https://github.com/vivizzz007/vivi-music), dan [ArchiveTune](https://github.com/koiverse/ArchiveTune) buat ide dan rujukannya, [Better Lyrics](https://better-lyrics.boidu.dev/) dan [SimpMusic](https://github.com/maxrave-dev/SimpMusic) buat urusan lirik, [Music Recognizer](https://github.com/aleksey-saenko/MusicRecognizer) buat pengenalan lagu, dan [BravePipe](https://github.com/bravepipeproject/BravePipe) buat mesin pemutaran cadangan.

## Sebelum dipakai

- Sonance bukan aplikasi resmi, dan nggak ada hubungannya sama Google, YouTube, atau Spotify.
- Aplikasinya gratis, tanpa iklan dan tanpa langganan.
- Kami nggak nyimpen atau nyebarin file lagu dan video. Isinya diambil dari layanan aslinya, dan hak ciptanya tetap punya pemiliknya.
- Kamu sendiri yang tanggung jawab buat ngikutin hukum hak cipta di tempatmu dan aturan layanan yang kamu pakai.
- Aplikasi ini disediakan apa adanya, tanpa jaminan.
- Suka sama musisinya? Dukung mereka, misalnya lewat [YouTube Premium](https://www.youtube.com/premium).

Pemegang hak cipta yang keberatan soal kode di repo ini bisa nulis di [Issues](https://github.com/Vexxxz/Sonance-Music/issues). Kalau soal lagu atau video, kami nggak bisa ngehapusnya karena nggak ada di server kami.

## Lisensi

[GPL-3.0](LICENSE). Kodenya boleh dipakai dan diubah, asal ngikutin lisensi yang sama.
