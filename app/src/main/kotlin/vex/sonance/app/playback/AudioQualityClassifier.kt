package vex.sonance.app.playback

import androidx.media3.common.C
import androidx.media3.common.Format
import vex.sonance.app.db.entities.FormatEntity

enum class QualityTier(val label: String) {
  LOSSLESS("Lossless"),
  HIGH("HQ"),
  STANDARD("Standard"),
  @Deprecated("Legacy") AURA("HQ"),
  @Deprecated("Legacy") BITCHORD("Standard"),
}

data class AudioQualityInfo(
  val tier: QualityTier,
  val codec: String,
  val container: String?,
  val bitrateBps: Int,
  val sampleRateHz: Int?,
  val bitDepth: Int?,
  val providerName: String?,
  val isSourceVerified: Boolean,
  val formattedText: String,
)

object AudioQualityClassifier {

  fun classify(
    liveFormat: Format?,
    formatEntity: FormatEntity?,
    isAddonSource: Boolean = false,
    addonName: String? = null,
  ): AudioQualityInfo {
    // 1. Resolve Container Format from stream delivery metadata
    val container = extractContainer(liveFormat, formatEntity)

    // 2. Resolve Codec: Live track format selected by ExoPlayer is the primary ground truth.
    val codec = resolveCodec(liveFormat, formatEntity)

    // 3. Resolve Bitrate: Use live stream bitrate first, falling back to catalog entity
    val bitrate = resolveBitrate(liveFormat, formatEntity, codec)

    // 4. Resolve Sample Rate and Bit Depth
    val sampleRate =
      when {
        liveFormat != null && liveFormat.sampleRate > 0 -> liveFormat.sampleRate
        formatEntity != null && (formatEntity.sampleRate ?: 0) > 0 -> formatEntity.sampleRate
        else -> null
      }
    val bitDepth = formatEntity?.bitDepth

    // 5. Tier Classification based on verified stream delivery profile:
    // Lossless tier represents verified lossless stream compression (FLAC, ALAC, WAV, PCM).
    // Note: Stream compression format does not prove original studio master provenance.
    val isLosslessCodec = codec in setOf("FLAC", "ALAC", "WAV", "PCM")
    val tier =
      when {
        isLosslessCodec -> QualityTier.LOSSLESS
        isAddonSource && bitrate >= 250000 -> QualityTier.HIGH
        bitrate >= 250000 && !isLosslessCodec && codec.isNotEmpty() -> QualityTier.HIGH
        else -> QualityTier.STANDARD
      }

    // 6. Provider Label
    val provider =
      when {
        isLosslessCodec && isAddonSource -> addonName ?: "Lossless"
        isAddonSource -> addonName ?: "HQ Stream"
        else -> "YouTube"
      }

    // 7. Source Authenticity:
    // A FLAC bitstream guarantees lossless stream delivery (no generational loss in transmission),
    // but cannot mathematically verify upstream recording/studio master provenance without
    // cryptographic watermarks or spectral analysis.
    val isSourceVerified = false

    // 8. Build User-Facing Formatted Text
    val formattedText = buildFormattedText(tier, codec, bitrate, sampleRate, bitDepth)

    return AudioQualityInfo(
      tier = tier,
      codec = codec,
      container = container,
      bitrateBps = bitrate,
      sampleRateHz = sampleRate,
      bitDepth = bitDepth,
      providerName = provider,
      isSourceVerified = isSourceVerified,
      formattedText = formattedText,
    )
  }

  fun extractContainer(liveFormat: Format?, formatEntity: FormatEntity?): String? {
    val liveContainer = liveFormat?.containerMimeType?.lowercase().orEmpty()
    val liveSample = liveFormat?.sampleMimeType?.lowercase().orEmpty()
    val entityMime = formatEntity?.mimeType?.lowercase().orEmpty()

    return when {
      liveContainer.contains("mp4") || liveSample.contains("mp4") -> "mp4"
      liveContainer.contains("webm") || liveSample.contains("webm") -> "webm"
      liveContainer.contains("ogg") || liveSample.contains("ogg") -> "ogg"
      liveContainer.contains("matroska") || liveContainer.contains("mkv") -> "matroska"
      liveContainer.contains("flac") || liveSample.contains("flac") -> "flac"
      liveContainer.contains("wav") || liveSample.contains("wav") -> "wav"
      entityMime.contains("mp4") || entityMime.contains("m4a") -> "mp4"
      entityMime.contains("webm") -> "webm"
      entityMime.contains("ogg") -> "ogg"
      entityMime.contains("flac") -> "flac"
      entityMime.contains("wav") -> "wav"
      liveContainer.isNotBlank() -> liveContainer.substringAfter("audio/").substringAfter("video/")
      else -> null
    }
  }

  fun resolveCodec(liveFormat: Format?, formatEntity: FormatEntity?): String {
    if (liveFormat != null) {
      val sampleMime = liveFormat.sampleMimeType?.lowercase().orEmpty()
      val containerMime = liveFormat.containerMimeType?.lowercase().orEmpty()
      val codecs = liveFormat.codecs?.lowercase().orEmpty()

      return when {
        sampleMime.contains("flac") || codecs.contains("flac") -> "FLAC"
        sampleMime.contains("alac") || codecs.contains("alac") -> "ALAC"
        sampleMime.contains("wav") || sampleMime.contains("audio/raw") || codecs.contains("pcm") ->
          "WAV"
        sampleMime.contains("opus") ||
          codecs.contains("opus") ||
          (containerMime.contains("webm") && !sampleMime.contains("vorbis")) -> "OPUS"
        sampleMime.contains("mp4a") ||
          sampleMime.contains("aac") ||
          codecs.contains("mp4a") ||
          codecs.contains("aac") ||
          (containerMime.contains("mp4") &&
            !sampleMime.contains("alac") &&
            !codecs.contains("alac")) -> "AAC"
        sampleMime.contains("mpeg") || sampleMime.contains("mp3") || codecs.contains("mp3") -> "MP3"
        sampleMime.contains("vorbis") || codecs.contains("vorbis") -> "VORBIS"
        codecs.isNotBlank() && codecs != "unknown" -> codecs.uppercase()
        sampleMime.isNotBlank() && sampleMime != "audio/unknown" ->
          sampleMime.substringAfter("audio/").uppercase()
        else -> ""
      }
    }

    if (formatEntity != null) {
      val entityMime = formatEntity.mimeType.lowercase()
      val entityCodecs = formatEntity.codecs.lowercase()

      return when {
        entityMime.contains("flac") || entityCodecs.contains("flac") -> "FLAC"
        entityMime.contains("alac") || entityCodecs.contains("alac") -> "ALAC"
        entityMime.contains("wav") || entityCodecs.contains("pcm") -> "WAV"
        entityMime.contains("opus") ||
          entityCodecs.contains("opus") ||
          (entityMime.contains("webm") && !entityCodecs.contains("vorbis")) -> "OPUS"
        entityMime.contains("mp4a") ||
          entityMime.contains("aac") ||
          entityCodecs.contains("mp4a") ||
          entityCodecs.contains("aac") ||
          (entityMime.contains("mp4") &&
            !entityCodecs.contains("alac") &&
            !entityCodecs.contains("flac")) -> "AAC"
        entityMime.contains("mpeg") || entityMime.contains("mp3") || entityCodecs.contains("mp3") ->
          "MP3"
        entityMime.contains("vorbis") || entityCodecs.contains("vorbis") -> "VORBIS"
        entityCodecs.isNotBlank() && entityCodecs != "unknown" -> entityCodecs.uppercase()
        entityMime.isNotBlank() && entityMime != "audio/unknown" ->
          entityMime.substringAfter("audio/").uppercase()
        else -> ""
      }
    }

    return ""
  }

  fun resolveBitrate(liveFormat: Format?, formatEntity: FormatEntity?, resolvedCodec: String): Int {
    val liveBitrate =
      when {
        liveFormat != null && liveFormat.bitrate > 0 -> liveFormat.bitrate
        liveFormat != null && liveFormat.averageBitrate > 0 -> liveFormat.averageBitrate
        else -> 0
      }

    if (liveBitrate > 0) {
      return liveBitrate
    }

    if (formatEntity != null && formatEntity.bitrate > 0) {
      // Guard against legacy poisoned or hardcoded fake bitrates:
      // In older versions, 1411000 or 1411200 was hardcoded for all FLAC.
      // For FLAC, 0 represents variable lossless bitrate.
      return if (
        resolvedCodec == "FLAC" &&
          (formatEntity.bitrate == 1411000 || formatEntity.bitrate == 1411200)
      ) {
        0
      } else if (
        (resolvedCodec == "OPUS" || resolvedCodec == "AAC") && formatEntity.bitrate > 400000
      ) {
        if (resolvedCodec == "OPUS") 130000 else 256000
      } else {
        formatEntity.bitrate
      }
    }

    return 0
  }

  private fun buildFormattedText(
    tier: QualityTier,
    codec: String,
    bitrateBps: Int,
    sampleRateHz: Int?,
    bitDepth: Int?,
  ): String {
    if (codec.isBlank() && bitrateBps <= 0) return ""

    val codecLabel = codec.ifBlank { "" }
    val bitrateKbps = if (bitrateBps > 0) "${bitrateBps / 1000} kbps" else ""

    return when (tier) {
      QualityTier.LOSSLESS -> {
        val extra =
          when {
            bitDepth != null && bitDepth > 0 && sampleRateHz != null && sampleRateHz > 0 -> {
              val srKhz = formatSampleRateKhz(sampleRateHz)
              "${bitDepth}-bit / $srKhz kHz"
            }
            sampleRateHz != null && sampleRateHz > 0 -> {
              val srKhz = formatSampleRateKhz(sampleRateHz)
              "$srKhz kHz"
            }
            bitrateKbps.isNotEmpty() -> bitrateKbps
            else -> ""
          }
        listOf("Lossless", codecLabel, extra).filter { it.isNotEmpty() }.joinToString(" • ")
      }

      QualityTier.HIGH,
      QualityTier.AURA,
      QualityTier.STANDARD,
      QualityTier.BITCHORD -> {
        listOf(codecLabel, bitrateKbps).filter { it.isNotEmpty() }.joinToString(" • ")
      }
    }
  }

  private fun formatSampleRateKhz(sampleRateHz: Int): String {
    val khz = sampleRateHz / 1000f
    return if (sampleRateHz % 1000 == 0) {
      (sampleRateHz / 1000).toString()
    } else {
      String.format(java.util.Locale.US, "%.1f", khz)
    }
  }

  fun bitDepthFromPcmEncoding(pcmEncoding: Int?): Int? =
    when (pcmEncoding) {
      C.ENCODING_PCM_8BIT -> 8
      C.ENCODING_PCM_16BIT -> 16
      C.ENCODING_PCM_24BIT,
      C.ENCODING_PCM_24BIT_BIG_ENDIAN -> 24
      C.ENCODING_PCM_32BIT,
      C.ENCODING_PCM_32BIT_BIG_ENDIAN,
      C.ENCODING_PCM_FLOAT -> 32
      else -> null
    }

  fun estimateBitrateBps(contentLengthBytes: Long?, durationMs: Long?): Int? {
    if (contentLengthBytes == null || contentLengthBytes <= 0L) return null
    if (durationMs == null || durationMs <= 0L) return null
    val normalizedMs = if (durationMs > 10_000L) durationMs else durationMs * 1000L
    val bps = ((contentLengthBytes * 8L * 1000L) / normalizedMs).toInt()
    return bps.takeIf { it > 0 }
  }
}
