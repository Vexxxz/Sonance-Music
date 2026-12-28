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

Sonance is a music app for Android. The songs come from YouTube Music, minus the ads. If it can find a FLAC version, it plays that instead. Your Spotify and YouTube Music playlists open here too.

It's free, open source, and runs on Android 8.0 or newer.

## New in 1.7

- FLAC now plays without setting up an extension first.
- Songs can be exported as FLAC files, tags and cover included.
- Miaw Room is here: a pixel cat that keeps you company while you listen.
- Lyrics can be turned into MP4 videos inside the app.
- Backups run on their own, to your phone or Google Drive.
- There's a Dynamic Island, a floating navigation bar, and all eight themes have been redrawn.

The [release notes](CHANGELOG.md) (in Indonesian) have the details.

## What it does

**Playing music.** FLAC up to 24-bit when a source has it, Opus or AAC when none does. You can download songs, or export them as FLAC files with the cover included. There's crossfade, Automix (still in beta), an equalizer with AutoEq profiles, and a Data Saver. With a supported USB DAC, output can be bit-perfect.

**Lyrics.** Line by line or word by word, depending on what's available for the song. They can be translated and romanized, or turned into an MP4 for your story, up to 1080p at 60 fps.

**Listening with friends.** Make a room, send them the code, and the music plays in sync. Last.fm scrobbling and Discord status are there too.

**Finding out what's playing.** Let it listen for a moment and it tells you the song.

**Backups.** Saved on your phone automatically, and to Google Drive if you want.

**Miaw.** A pixel cat that hangs around on screen while you listen. It has its own house, accessories and widget.

**Dynamic Island.** Playback controls around the front camera. It's off by default; turn it on in Settings.

## Installing

1. Get the APK from the [website](https://sonance-web.vercel.app) or the [releases page](https://github.com/Vexxxz/Sonance-Music/releases/latest).
2. Open it. If Android asks whether to allow installs from this source, allow it.
3. Tap **Install**.

## Using your own audio server

This is optional. If you run an audio server, go to **Settings > Audio Extensions**, tap **Add Extension**, and enter its name and URL. Turn on **Prefer Extension Audio** if you want it tried first.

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

Sonance started from the [Echo Music](https://github.com/EchoMusicApp/Echo-Music) code and has been modified into its own app since 2026.

Thanks also to [Metrolist](https://github.com/MetrolistGroup/Metrolist), [Vivi Music](https://github.com/vivizzz007/vivi-music) and [ArchiveTune](https://github.com/koiverse/ArchiveTune) for ideas and reference, [Better Lyrics](https://better-lyrics.boidu.dev/) and [SimpMusic](https://github.com/maxrave-dev/SimpMusic) for help with lyrics, [Music Recognizer](https://github.com/aleksey-saenko/MusicRecognizer) for song recognition, and [BravePipe](https://github.com/bravepipeproject/BravePipe) for the backup playback engine.

## Before you use it

- Sonance is unofficial. It has no connection to Google, YouTube or Spotify.
- It's free, with no ads and no subscription.
- We don't store or distribute any songs or videos. They come from the original services and still belong to their owners.
- It's up to you to follow your local copyright law and the terms of the services you use.
- The app comes as is, with no warranty.
- Like an artist? Support them, for example through [YouTube Premium](https://www.youtube.com/premium).

If you hold a copyright and have a concern about the code in this repo, open an [issue](https://github.com/Vexxxz/Sonance-Music/issues). We can't take down songs or videos, because they aren't on our servers.

## License

[GPL-3.0](LICENSE). You can use and change the code as long as you keep it under the same license.
