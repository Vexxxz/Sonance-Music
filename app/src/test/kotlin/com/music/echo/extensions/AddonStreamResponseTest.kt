package com.music.echo.extensions

import echo.music.iad1tya.constants.AudioQuality
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AddonStreamResponseTest {
  private val json = Json { ignoreUnknownKeys = true }

  @Test
  fun testDecodesHiResMetadataFromLosslessExtension() {
    val payload =
      """
      {
        "url": "https://lossless-extension-one-sigma.vercel.app/stream/test_123",
        "format": "flac",
        "quality": "LOSSLESS",
        "codec": "flac",
        "sampleRate": 176400,
        "bitDepth": 24
      }
      """.trimIndent()

    val response = json.decodeFromString<AddonStreamResponse>(payload)

    assertEquals("https://lossless-extension-one-sigma.vercel.app/stream/test_123", response.url)
    assertEquals("flac", response.format)
    assertEquals("LOSSLESS", response.quality)
    assertEquals("flac", response.codec)
    assertEquals(176400, response.sampleRate)
    assertEquals(24, response.bitDepth)
    assertNull(response.bitrate)
  }

  @Test
  fun testDecodesPayloadWithExplicitBitrate() {
    val payload =
      """
      {
        "url": "https://aura-extension.example.com/stream/test_789",
        "format": "m4a",
        "quality": "320kbps",
        "codec": "aac",
        "bitrate": 320000,
        "sampleRate": 44100
      }
      """.trimIndent()

    val response = json.decodeFromString<AddonStreamResponse>(payload)

    assertEquals("https://aura-extension.example.com/stream/test_789", response.url)
    assertEquals("m4a", response.format)
    assertEquals("320kbps", response.quality)
    assertEquals("aac", response.codec)
    assertEquals(320000, response.bitrate)
    assertEquals(44100, response.sampleRate)
    assertNull(response.bitDepth)
  }

  @Test
  fun testDecodesLegacyAddonPayloadWithoutSampleRateAndBitDepth() {
    val payload =
      """
      {
        "url": "https://legacy-addon.example.com/stream/test_456",
        "format": "flac",
        "quality": "LOSSLESS"
      }
      """.trimIndent()

    val response = json.decodeFromString<AddonStreamResponse>(payload)

    assertEquals("https://legacy-addon.example.com/stream/test_456", response.url)
    assertEquals("flac", response.format)
    assertEquals("LOSSLESS", response.quality)
    assertNull(response.codec)
    assertNull(response.sampleRate)
    assertNull(response.bitDepth)
  }

  @Test
  fun testDefaultAddonsAreConfigured() {
    val defaults = ExtensionManager.DEFAULT_ADDONS
    assertEquals(2, defaults.size)
    assertEquals("Lossless", defaults[0].name)
    assertEquals("https://lossless-extension-one-sigma.vercel.app", defaults[0].url)
    assertEquals("Aura", defaults[1].name)
    assertEquals("https://saavn-extension.yahya-daputra.workers.dev", defaults[1].url)
    assertEquals(true, ExtensionManager.isBuiltIn(defaults[0].id))
    assertEquals(true, ExtensionManager.isBuiltIn(defaults[1].id))
  }

  @Test
  fun testDecodesAddonSearchResponse() {
    val payload =
      """
      {
        "tracks": [
          {
            "id": "trk_001",
            "title": "Wyw My Sweetie",
            "artist": "Special Artist",
            "duration": 195,
            "artworkURL": "https://example.com/art.jpg"
          }
        ]
      }
      """.trimIndent()

    val response = json.decodeFromString<AddonSearchResponse>(payload)
    assertEquals(1, response.tracks.size)
    assertEquals("trk_001", response.tracks[0].id)
    assertEquals("Wyw My Sweetie", response.tracks[0].title)
    assertEquals("Special Artist", response.tracks[0].artist)
    assertEquals(195, response.tracks[0].duration)
  }

  @Test
  fun testFlacStreamOnlyMatchesLosslessQuality() {
    val flacStream = AddonStreamResponse(
      url = "https://tracks.monochrome.st/flac/track.flac",
      format = "flac",
      quality = "LOSSLESS",
      codec = "flac"
    )

    assertTrue(ExtensionManager.isStreamMatchingQuality(flacStream, AudioQuality.LOSSLESS))
    assertTrue(ExtensionManager.isStreamMatchingQuality(flacStream, AudioQuality.AUTO))
    assertFalse(ExtensionManager.isStreamMatchingQuality(flacStream, AudioQuality.HIGH))
    assertFalse(ExtensionManager.isStreamMatchingQuality(flacStream, AudioQuality.MEDIUM))
    assertFalse(ExtensionManager.isStreamMatchingQuality(flacStream, AudioQuality.LOW))
  }

  @Test
  fun testSaavn320MatchesHighAndLosslessFallbackOnly() {
    val saavnStream = AddonStreamResponse(
      url = "https://aac.saavncdn.com/song_320.mp4",
      format = "m4a",
      quality = "320kbps",
      streamQuality = "320kbps",
      audioQuality = "AUDIO_QUALITY_HIGH",
      codec = "aac"
    )

    assertTrue(ExtensionManager.isStreamMatchingQuality(saavnStream, AudioQuality.HIGH))
    assertTrue(ExtensionManager.isStreamMatchingQuality(saavnStream, AudioQuality.LOSSLESS))
    assertFalse(ExtensionManager.isStreamMatchingQuality(saavnStream, AudioQuality.MEDIUM))
    assertFalse(ExtensionManager.isStreamMatchingQuality(saavnStream, AudioQuality.LOW))
  }

  @Test
  fun testDurationGateDisqualifiesTracksExceeding12s() {
    val candidates = listOf(
      AddonTrack(id = "trk_diff_30s", title = "Style", artist = "Taylor Swift", duration = 240),
      AddonTrack(id = "trk_exact", title = "Style", artist = "Taylor Swift", duration = 211)
    )

    // Requested duration is 210s (210_000 ms)
    val match = ExtensionManager.selectBestMatch(
      tracks = listOf(candidates[0]),
      title = "Style",
      artist = "Taylor Swift",
      durationMs = 210_000L
    )
    assertNull("Track differing by 30s must be rejected by duration gate", match)

    val validMatch = ExtensionManager.selectBestMatch(
      tracks = candidates,
      title = "Style",
      artist = "Taylor Swift",
      durationMs = 210_000L
    )
    assertEquals("trk_exact", validMatch?.id)
  }

  @Test
  fun testDisqualifyingQualifiersRejectedWhenNotRequested() {
    val candidates = listOf(
      AddonTrack(id = "trk_karaoke", title = "Satu Bulan (Karaoke Version)", artist = "Bernadya", duration = 205),
      AddonTrack(id = "trk_live", title = "Satu Bulan (Live)", artist = "Bernadya", duration = 205),
      AddonTrack(id = "trk_remix", title = "Satu Bulan (Remix)", artist = "Bernadya", duration = 205),
      AddonTrack(id = "trk_acoustic", title = "Satu Bulan (Acoustic)", artist = "Bernadya", duration = 205)
    )

    val match = ExtensionManager.selectBestMatch(
      tracks = candidates,
      title = "Satu Bulan",
      artist = "Bernadya",
      durationMs = 205_000L
    )
    assertNull("Remix, live, acoustic, karaoke must be rejected when user asked for studio version", match)

    val candidatesWithOriginal = candidates + AddonTrack(id = "trk_original", title = "Satu Bulan", artist = "Bernadya", duration = 205)
    val matchOriginal = ExtensionManager.selectBestMatch(
      tracks = candidatesWithOriginal,
      title = "Satu Bulan",
      artist = "Bernadya",
      durationMs = 205_000L
    )
    assertEquals("trk_original", matchOriginal?.id)
  }

  @Test
  fun testSingleWordTitleRejectsUnrelatedLongerTitles() {
    val candidates = listOf(
      AddonTrack(id = "trk_wrong", title = "Dan Bintang Terang Malam Ini", artist = "Sheila On 7", duration = 280),
      AddonTrack(id = "trk_correct", title = "Dan", artist = "Sheila On 7", duration = 280)
    )

    val matchWrongOnly = ExtensionManager.selectBestMatch(
      tracks = listOf(candidates[0]),
      title = "Dan",
      artist = "Sheila On 7",
      durationMs = 280_000L
    )
    assertNull("Single-word title 'Dan' must not match 'Dan Bintang Terang Malam Ini'", matchWrongOnly)

    val matchCorrect = ExtensionManager.selectBestMatch(
      tracks = candidates,
      title = "Dan",
      artist = "Sheila On 7",
      durationMs = 280_000L
    )
    assertEquals("trk_correct", matchCorrect?.id)
  }

  @Test
  fun testArtistDashTitleYouTubeFormatMatchesCorrectly() {
    val candidates = listOf(
      AddonTrack(id = "trk_clean", title = "Satu Bulan", artist = "Bernadya", duration = 205)
    )

    val match = ExtensionManager.selectBestMatch(
      tracks = candidates,
      title = "Bernadya - Satu Bulan (Official Music Video)",
      artist = "Musica Studio's",
      durationMs = 205_000L
    )
    assertEquals("trk_clean", match?.id)
  }

  @Test
  fun testMismatchedArtistIsDisqualified() {
    val candidates = listOf(
      AddonTrack(id = "trk_other_artist", title = "Satu Bulan", artist = "Random Cover Singer", duration = 205)
    )

    val match = ExtensionManager.selectBestMatch(
      tracks = candidates,
      title = "Satu Bulan",
      artist = "Bernadya",
      durationMs = 205_000L
    )
    assertNull("Track with completely different artist must be rejected", match)
  }
}
