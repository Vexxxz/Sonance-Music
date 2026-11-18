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
}
