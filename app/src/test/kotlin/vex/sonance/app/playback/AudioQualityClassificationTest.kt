package vex.sonance.app.playback

import androidx.media3.common.Format
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import vex.sonance.app.db.entities.FormatEntity

class AudioQualityClassificationTest {

  @Test
  fun testFlacWithLowBitrate_PreservesFlacCodecAndLosslessTier() {
    // FLAC is a lossless format with variable bitrate. Speech, ambient, or highly compressible
    // audio can legitimately compress to <250 kbps. The classifier must NEVER guess AAC or OPUS.
    val liveAudioFormat =
      Format.Builder()
        .setSampleMimeType("audio/flac")
        .setCodecs("flac")
        .setAverageBitrate(110000) // 110 kbps
        .setSampleRate(44100)
        .build()

    val qualityInfo =
      AudioQualityClassifier.classify(
        liveFormat = liveAudioFormat,
        formatEntity = null,
        isAddonSource = true,
      )

    assertEquals("Codec must remain FLAC regardless of low bitrate", "FLAC", qualityInfo.codec)
    assertEquals("Container must be flac", "flac", qualityInfo.container)
    assertEquals(
      "Tier must be LOSSLESS for lossless compression stream",
      QualityTier.LOSSLESS,
      qualityInfo.tier,
    )
    assertEquals(110000, qualityInfo.bitrateBps)
    assertEquals("Lossless • FLAC • 44.1 kHz", qualityInfo.formattedText)
  }

  @Test
  fun testFlacWithHighBitrate_HiRes24Bit192kHz() {
    val liveAudioFormat =
      Format.Builder()
        .setSampleMimeType("audio/flac")
        .setCodecs("flac")
        .setAverageBitrate(2500000) // 2500 kbps
        .setSampleRate(192000)
        .build()

    val formatEntity =
      FormatEntity(
        id = "hires_192",
        itag = 0,
        mimeType = "audio/flac",
        codecs = "flac",
        bitrate = 2500000,
        sampleRate = 192000,
        contentLength = 0L,
        loudnessDb = null,
        playbackUrl = null,
        bitDepth = 24,
      )

    val qualityInfo =
      AudioQualityClassifier.classify(
        liveFormat = liveAudioFormat,
        formatEntity = formatEntity,
        isAddonSource = true,
      )

    assertEquals("FLAC", qualityInfo.codec)
    assertEquals("flac", qualityInfo.container)
    assertEquals(QualityTier.LOSSLESS, qualityInfo.tier)
    assertEquals(24, qualityInfo.bitDepth)
    assertEquals(192000, qualityInfo.sampleRateHz)
    assertEquals("Lossless • FLAC • 24-bit / 192 kHz", qualityInfo.formattedText)
  }

  @Test
  fun testAacWithLowBitrate_YouTubeItag139() {
    // YouTube low-bitrate AAC (itag 139 ~49.8 kbps, 22.05 kHz)
    val liveAudioFormat =
      Format.Builder()
        .setSampleMimeType("audio/mp4")
        .setCodecs("mp4a.40.5")
        .setAverageBitrate(49832)
        .setSampleRate(22050)
        .build()

    val qualityInfo =
      AudioQualityClassifier.classify(
        liveFormat = liveAudioFormat,
        formatEntity = null,
        isAddonSource = false,
      )

    assertEquals("AAC", qualityInfo.codec)
    assertEquals("mp4", qualityInfo.container)
    assertEquals(QualityTier.STANDARD, qualityInfo.tier)
    assertEquals(49832, qualityInfo.bitrateBps)
    assertEquals("AAC • 49 kbps", qualityInfo.formattedText)
  }

  @Test
  fun testOpusWithLowBitrate_YouTubeItag249() {
    // YouTube low-bitrate Opus (itag 249 ~50 kbps, 48 kHz)
    val liveAudioFormat =
      Format.Builder()
        .setSampleMimeType("audio/webm")
        .setCodecs("opus")
        .setAverageBitrate(50210)
        .setSampleRate(48000)
        .build()

    val qualityInfo =
      AudioQualityClassifier.classify(
        liveFormat = liveAudioFormat,
        formatEntity = null,
        isAddonSource = false,
      )

    assertEquals("OPUS", qualityInfo.codec)
    assertEquals("webm", qualityInfo.container)
    assertEquals(QualityTier.STANDARD, qualityInfo.tier)
    assertEquals(50210, qualityInfo.bitrateBps)
    assertEquals("OPUS • 50 kbps", qualityInfo.formattedText)
  }

  @Test
  fun testFlacTranscodedFromLossySource_StreamDeliveryLosslessButSourceNotVerified() {
    // A FLAC file that was transcoded from an MP3 source. The stream format received by the player
    // is FLAC, but the source origin cannot be verified as studio master without provenance.
    val liveAudioFormat =
      Format.Builder()
        .setSampleMimeType("audio/flac")
        .setCodecs("flac")
        .setAverageBitrate(750000)
        .setSampleRate(44100)
        .build()

    val qualityInfo =
      AudioQualityClassifier.classify(
        liveFormat = liveAudioFormat,
        formatEntity = null,
        isAddonSource = true,
      )

    assertEquals("Stream delivery codec is FLAC", "FLAC", qualityInfo.codec)
    assertEquals("Stream container is flac", "flac", qualityInfo.container)
    assertEquals("Tier reflects lossless stream delivery", QualityTier.LOSSLESS, qualityInfo.tier)
    assertFalse("Source studio quality is explicitly not verified", qualityInfo.isSourceVerified)
  }

  @Test
  fun testUnavailableCodecMetadata_DoesNotGuessCodec() {
    // When codec metadata is completely unavailable, the system must NOT guess AAC, OPUS, or FLAC.
    val liveAudioFormat = Format.Builder().setAverageBitrate(128000).build()

    val formatEntity =
      FormatEntity(
        id = "unknown_codec_track",
        itag = 0,
        mimeType = "",
        codecs = "unknown",
        bitrate = 128000,
        sampleRate = null,
        contentLength = 0L,
        loudnessDb = null,
        playbackUrl = null,
      )

    val qualityInfo =
      AudioQualityClassifier.classify(
        liveFormat = liveAudioFormat,
        formatEntity = formatEntity,
        isAddonSource = false,
      )

    assertEquals("Codec must remain empty when unknown", "", qualityInfo.codec)
    assertEquals("Standard", qualityInfo.tier.label)
    assertEquals("128 kbps", qualityInfo.formattedText)
  }

  @Test
  fun testCatalogAndStreamMetadataDivergence_LiveStreamTakesAbsolutePrecedence() {
    // Root cause bug scenario: Catalog in Room DB has stale "flac", but live player format is AAC
    // 49 kbps.
    // Live stream MUST take absolute precedence over stale catalog metadata.
    val liveAudioFormat =
      Format.Builder()
        .setSampleMimeType("audio/mp4")
        .setCodecs("mp4a.40.5")
        .setAverageBitrate(49832)
        .setSampleRate(22050)
        .build()

    val staleCatalogEntity =
      FormatEntity(
        id = "stale_track",
        itag = 0,
        mimeType = "audio/flac",
        codecs = "flac",
        bitrate = 1411000,
        sampleRate = 44100,
        contentLength = 0L,
        loudnessDb = null,
        playbackUrl = null,
      )

    val qualityInfo =
      AudioQualityClassifier.classify(
        liveFormat = liveAudioFormat,
        formatEntity = staleCatalogEntity,
        isAddonSource = false,
      )

    assertEquals("Live stream takes precedence: must be AAC", "AAC", qualityInfo.codec)
    assertEquals("mp4", qualityInfo.container)
    assertEquals(QualityTier.STANDARD, qualityInfo.tier)
    assertEquals(49832, qualityInfo.bitrateBps)
    assertFalse(
      "Must never display FLAC when playing live AAC stream",
      qualityInfo.formattedText.contains("FLAC"),
    )
    assertEquals("AAC • 49 kbps", qualityInfo.formattedText)
  }

  @Test
  fun testProviderFallbackWithDifferentFormat() {
    // User requested lossless addon, but addon failed/timed out and fell back to YouTube Opus 160
    // kbps.
    val liveAudioFormat =
      Format.Builder()
        .setSampleMimeType("audio/webm")
        .setCodecs("opus")
        .setAverageBitrate(160000)
        .setSampleRate(48000)
        .build()

    val fallbackCatalogEntity =
      FormatEntity(
        id = "fallback_track",
        itag = 251,
        mimeType = "audio/webm",
        codecs = "opus",
        bitrate = 160000,
        sampleRate = 48000,
        contentLength = 0L,
        loudnessDb = null,
        playbackUrl = null,
      )

    val qualityInfo =
      AudioQualityClassifier.classify(
        liveFormat = liveAudioFormat,
        formatEntity = fallbackCatalogEntity,
        isAddonSource = false,
      )

    assertEquals("OPUS", qualityInfo.codec)
    assertEquals("webm", qualityInfo.container)
    assertEquals(QualityTier.STANDARD, qualityInfo.tier)
    assertEquals("OPUS • 160 kbps", qualityInfo.formattedText)
  }

  @Test
  fun testHighBitrateAddonTier_320kbpsAac() {
    val liveAudioFormat =
      Format.Builder()
        .setSampleMimeType("audio/mp4")
        .setCodecs("mp4a.40.2")
        .setAverageBitrate(320000)
        .setSampleRate(44100)
        .build()

    val qualityInfo =
      AudioQualityClassifier.classify(
        liveFormat = liveAudioFormat,
        formatEntity = null,
        isAddonSource = true,
        addonName = "Custom HQ",
      )

    assertEquals(QualityTier.HIGH, qualityInfo.tier)
    assertEquals("AAC", qualityInfo.codec)
    assertEquals("mp4", qualityInfo.container)
    assertEquals(320000, qualityInfo.bitrateBps)
    assertEquals("AAC • 320 kbps", qualityInfo.formattedText)
  }

  @Test
  fun testVariableLosslessWithoutFake1411kbps() {
    val liveAudioFormat = Format.Builder().setSampleMimeType("audio/flac").setCodecs("flac").build()

    val formatEntity =
      FormatEntity(
        id = "var_flac",
        itag = 0,
        mimeType = "audio/flac",
        codecs = "flac",
        bitrate = 1411000, // legacy hardcoded 1411000 must be stripped to 0
        sampleRate = null,
        contentLength = 0L,
        loudnessDb = null,
        playbackUrl = null,
      )

    val qualityInfo =
      AudioQualityClassifier.classify(
        liveFormat = liveAudioFormat,
        formatEntity = formatEntity,
        isAddonSource = true,
      )

    assertEquals(QualityTier.LOSSLESS, qualityInfo.tier)
    assertEquals("FLAC", qualityInfo.codec)
    assertEquals(0, qualityInfo.bitrateBps)
    assertEquals("Lossless • FLAC", qualityInfo.formattedText)
  }
}
