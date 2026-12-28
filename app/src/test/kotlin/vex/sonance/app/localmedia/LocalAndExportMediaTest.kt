package vex.sonance.app.localmedia

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vex.sonance.app.constants.SongSortType
import vex.sonance.app.db.entities.ArtistEntity
import vex.sonance.app.db.entities.Song
import vex.sonance.app.db.entities.SongEntity

class LocalAndExportMediaTest {
  @Test
  fun supportedLocalAudioFiltersVoiceNotesAndVideoContainers() {
    assertTrue(SupportedLocalAudio.isSupported("Track 01.flac", "audio/flac"))
    assertTrue(SupportedLocalAudio.isSupported("Track 02.mp3", "audio/mpeg"))
    assertTrue(SupportedLocalAudio.isSupported("Track 03.m4a", "audio/mp4"))
    assertTrue(SupportedLocalAudio.isSupported("Track 04.opus", "audio/opus"))

    assertFalse(SupportedLocalAudio.isSupported("PTT-20260401-WA0001.amr", "audio/amr"))
    assertFalse(SupportedLocalAudio.isSupported("voice_note.3ga", "audio/mp4"))
    assertFalse(SupportedLocalAudio.isSupported("clip.3gp", "video/3gpp"))
    assertFalse(SupportedLocalAudio.isSupported("ringtone.mid", "audio/midi"))
    assertFalse(SupportedLocalAudio.isSupported("video.mp4", "video/mp4"))
    assertFalse(SupportedLocalAudio.isSupported("stream.webm", "video/webm"))

    assertTrue(SupportedLocalAudio.isSupportedExport("exported_yt.webm", "audio/webm"))
    assertFalse(SupportedLocalAudio.isSupportedExport("clip.3gp", "video/3gpp"))
  }

  @Test
  fun localSongScanConfigDefaultsExcludeChatAndSystemAudioFolders() {
    val config = LocalSongScanConfig()
    assertEquals(30, config.sanitizedMinimumDurationSeconds)
    assertEquals(LocalFolderFilterMode.EXCLUDE, config.filterMode)
    assertTrue("WhatsApp Voice Notes" in config.sanitizedExcludedFolders)
    assertTrue("WhatsApp Audio" in config.sanitizedExcludedFolders)
    assertTrue("Telegram Audio" in config.sanitizedExcludedFolders)
    assertTrue("Recordings" in config.sanitizedExcludedFolders)
    assertTrue("Ringtones" in config.sanitizedExcludedFolders)
    assertTrue("Notifications" in config.sanitizedExcludedFolders)
    assertTrue("Alarms" in config.sanitizedExcludedFolders)
  }

  @Test
  fun exportedScannerSkipsTempFilesAndSortsCleanly() {
    assertTrue(ExportedAudioScanner.isTemporaryOrHiddenExportName(".trashed-song.flac"))
    assertTrue(ExportedAudioScanner.isTemporaryOrHiddenExportName("export_12345.flac"))
    assertTrue(ExportedAudioScanner.isTemporaryOrHiddenExportName("download.tmp"))
    assertFalse(ExportedAudioScanner.isTemporaryOrHiddenExportName("My Song.flac"))

    assertEquals("audio/flac", ExportedAudioScanner.inferMimeType("song.FLAC"))
    assertEquals("audio/mp4", ExportedAudioScanner.inferMimeType("song.m4a"))
    assertEquals("audio/webm", ExportedAudioScanner.inferMimeType("song.webm"))

    val older = fakeExportSong("content://doc/1", "Beta", "Zeta", 240, LocalDateTime.of(2026, 1, 1, 10, 0))
    val newer = fakeExportSong("content://doc/2", "Alpha", "Aaron", 180, LocalDateTime.of(2026, 2, 1, 10, 0))

    assertEquals(
      listOf("content://doc/2", "content://doc/1"),
      ExportedAudioScanner.sortExportedSongs(listOf(older, newer), SongSortType.CREATE_DATE, descending = true)
        .map { it.id },
    )
    assertEquals(
      listOf("content://doc/2", "content://doc/1"),
      ExportedAudioScanner.sortExportedSongs(listOf(older, newer), SongSortType.NAME, descending = false)
        .map { it.id },
    )
    assertEquals(
      listOf("content://doc/1", "content://doc/2"),
      ExportedAudioScanner.sortExportedSongs(listOf(older, newer), SongSortType.PLAY_TIME, descending = true)
        .map { it.id },
    )
  }

  private fun fakeExportSong(
    uriId: String,
    title: String,
    artist: String,
    durationSec: Int,
    modified: LocalDateTime,
  ): Song =
    Song(
      song =
        SongEntity(
          id = uriId,
          title = title,
          duration = durationSec,
          dateModified = modified,
          isLocal = true,
        ),
      artists = listOf(ArtistEntity(id = "art_$artist", name = artist, isLocal = true)),
    )
}
