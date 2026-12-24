<div align="center">
  <img src="assets/banner.png" alt="Sonance: lossless music, synced lyrics and your playlists, on Android"/>

  <p>
    <a href="https://sonance-web.vercel.app"><b>Website</b></a> ·
    <a href="https://github.com/Vexxxz/Sonance-Music/releases/latest"><b>Download</b></a> ·
    <a href="https://discord.gg/DgYqpHJtwy"><b>Discord</b></a> ·
    <a href="CHANGELOG.md"><b>Release notes</b></a>
  </p>

  <p><b>English</b> · <a href="README.id.md">Bahasa Indonesia</a></p>
</div>

Sonance is a music app for Android. The songs come from YouTube Music, minus the ads. Lyrics follow the song, and you can import your Spotify playlists.

It's free, open source, and runs on Android 8.0 or newer.

## What it does

**Playing music.** Songs can be downloaded for offline listening. There's crossfade, Automix (still in beta), an equalizer with AutoEq profiles, and a Data Saver. For FLAC you'll need an audio extension; see below.

**Lyrics.** Line by line or word by word, depending on what's available for the song. They can be translated and romanized.

**Listening with friends.** Make a room, send them the code, and the music plays in sync. Last.fm scrobbling and Discord status are there too.

**Finding out what's playing.** Let it listen for a moment and it tells you the song.

**Music on your own server.** Connects to Jellyfin and Navidrome.

**Themes.** Eight of them, dark and light.

## Installing

1. Get the APK from the [website](https://sonance-web.vercel.app) or the [releases page](https://github.com/Vexxxz/Sonance-Music/releases/latest).
2. Open it. If Android asks whether to allow installs from this source, allow it.
3. Tap **Install**.

## Using your own audio server

This is optional, but you need it for FLAC. Open **Settings**, go to **Extensions**, and add your server's address.

## Building it yourself

You'll need JDK 21 and the Android SDK. Then:

```bash
git clone https://github.com/Vexxxz/Sonance-Music.git
cd Sonance-Music
echo "sdk.dir=/path/to/your/android/sdk" > local.properties
./gradlew assembleUniversalFossDebug
```

The FOSS variant doesn't need Firebase. For the GMS variant (Cast and crash reports) or a release APK, follow [SETUP.md](SETUP.md).

## Found a bug?

Open an [issue](https://github.com/Vexxxz/Sonance-Music/issues) and mention your phone model and Android version. Feature ideas are fine too. If you want to send code, read [CONTRIBUTING.md](CONTRIBUTING.md) first.

## Credits

Sonance is a modified version of Echo Music. These projects helped a lot too:

| Project                                                                                                                   | Description                                         |
| :------------------------------------------------------------------------------------------------------------------------ | :-------------------------------------------------- |
| **[Echo Music](https://github.com/EchoMusicApp/Echo-Music)**                                                              | Original GPL-3.0 upstream codebase and base architecture |
| **[Metrolist](https://github.com/MetrolistGroup/Metrolist)** & **[Vivi Music](https://github.com/vivizzz007/vivi-music)** | Foundational inspiration and architecture reference |
| **[ArchiveTune](https://github.com/koiverse/ArchiveTune)**                                                                | Material You UI inspiration                         |
| **[Better Lyrics](https://better-lyrics.boidu.dev/)**                                                                     | Lyrics enhancement and synchronization              |
| **[SimpMusic](https://github.com/maxrave-dev/SimpMusic)**                                                                 | Lyrics implementation reference                     |
| **[Music Recognizer](https://github.com/aleksey-saenko/MusicRecognizer)**                                                 | Audio recognition (Sonance Find)                    |
| **[BravePipe](https://github.com/bravepipeproject/BravePipe)**                                                            | Decryption handling and backup playback engine      |

---

## Legal Disclaimer & Terms of Use

### 1. 100% Free, Open-Source & Strictly Non-Commercial

Sonance is a fully open-source project (FOSS) created purely for educational purposes and personal use. We do not sell this application, nor do we monetize it in any way. There are no advertisements, no premium features, no subscriptions, and no hidden fees within the app. This project has absolutely no commercial value or financial intent.

### 2. A Custom Browser with Content Filtering

Sonance acts strictly as a specialized, third-party web browser and client. It simply parses the publicly available website content and APIs of YouTube and YouTube Music, rendering them in a custom user interface. The ad-free experience it provides is fundamentally no different from using a standard web browser (like Chrome, Firefox, or Brave) equipped with a common ad-blocking extension (such as uBlock Origin).

### 3. Support Content Creators

We deeply respect the hard work of artists, musicians, and content creators. We strongly encourage all users to subscribe to [YouTube Premium](https://www.youtube.com/premium). Purchasing a Premium subscription is the best way to financially support the creators you listen to and ensure the continued growth of the platform. Sonance is built as a proof-of-concept for developers and enthusiasts, not to harm creators' revenues.

### 4. No Hosting of Copyrighted Material

We do not host, upload, distribute, or store any audio, video, or copyrighted media files on our own servers. All content accessed through this application is stored entirely on Google's/YouTube's servers and remains the property of their respective copyright owners. The app merely acts as a conduit to stream publicly accessible links.

### 5. User Responsibility & Legal Contact

The software is provided "AS IS", without warranty of any kind. The developers of Sonance do not encourage or condone piracy. Users are solely responsible for ensuring their usage of this app complies with their local copyright laws and the Terms of Service of the platforms they access.

Because we do not host any media files, we cannot process DMCA takedown requests for audio or video content. However, if you represent a copyright holder or have legal concerns regarding the open-source code itself, please open an issue at: [https://github.com/Vexxxz/Sonance-Music/issues](https://github.com/Vexxxz/Sonance-Music/issues)

---

<div align="center">
  <p>Licensed under <a href="LICENSE">GPL-3.0</a> — Modified derivative fork of <a href="https://github.com/EchoMusicApp/Echo-Music">Echo Music</a> (updated 2026).</p>
</div>
