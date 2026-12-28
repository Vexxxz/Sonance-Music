package vex.sonance.audio.usb

import androidx.media3.common.AudioAttributes
import androidx.media3.common.AuxEffectInfo
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.audio.AudioSink
import java.nio.ByteBuffer
import vex.sonance.audio.usb.model.DacCapabilities
import vex.sonance.audio.usb.model.DacFormat

/**
 * Custom Media3 [AudioSink] delivering decoded bit-perfect PCM buffers directly to the native USB
 * isochronous streaming engine over Linux usbdevfs.
 */
class UsbDacAudioSink(
  private val driver: UsbAudioDriver,
  var capabilities: DacCapabilities = DacCapabilities(uacVersion = 2),
  private val dacConnectionProvider: (() -> DacDeviceState.Connected?)? = null,
) : AudioSink {

  private var listener: AudioSink.Listener? = null
  private var playing = false
  private var isStreamEnded = false
  private var isStreaming = false
  private var activeConnection: DacDeviceState.Connected? = null
  private var activeStreamSampleRate: Int = 0
  private var activeStreamChannels: Int = 0
  private var startMediaTimeUs: Long = AudioSink.CURRENT_POSITION_NOT_SET
  private var inputFormat: Format? = null
  private var framesWrittenJvm: Long = 0L
  private var scratchBuffer = ByteArray(0)
  private var activeContainerBitDepth: Int = 16
  private var conversionBuffer = ByteArray(0)

  private data class StreamConfig(
    val interfaceNumber: Int,
    val altSetting: Int,
    val dataEp: Int,
    val syncEp: Int,
    val sampleRate: Int,
    val channels: Int,
    val streamBitDepth: Int,
  )

  private fun resolveSampleRate(format: Format?): Int =
    if (format != null && format.sampleRate != Format.NO_VALUE) format.sampleRate
    else DEFAULT_SAMPLE_RATE

  private fun resolveChannels(format: Format?): Int =
    if (format != null && format.channelCount != Format.NO_VALUE) format.channelCount
    else DEFAULT_CHANNELS

  private fun resolveInputBitDepth(format: Format?): Int =
    when (format?.pcmEncoding) {
      C.ENCODING_PCM_24BIT -> 24
      C.ENCODING_PCM_32BIT -> 32
      else -> 16
    }

  private fun convertPcm(
    src: ByteArray,
    srcOffset: Int,
    srcLen: Int,
    srcBitDepth: Int,
    dstBitDepth: Int,
  ): ByteArray {
    if (srcBitDepth == dstBitDepth) {
      return if (srcOffset == 0 && srcLen == src.size) {
        src
      } else {
        src.copyOfRange(srcOffset, srcOffset + srcLen)
      }
    }

    val isSupportedConversion =
      (srcBitDepth == 16 && (dstBitDepth == 24 || dstBitDepth == 32)) ||
        (srcBitDepth == 24 && dstBitDepth == 32)
    require(isSupportedConversion) {
      "Unsupported PCM bit depth conversion: $srcBitDepth -> $dstBitDepth"
    }

    val srcBytesPerSample = srcBitDepth / 8
    val dstBytesPerSample = dstBitDepth / 8
    val numSamples = srcLen / srcBytesPerSample
    val needed = numSamples * dstBytesPerSample
    if (conversionBuffer.size < needed) {
      conversionBuffer = ByteArray(needed)
    }

    val zeroPadBytes = dstBytesPerSample - srcBytesPerSample
    var s = srcOffset
    var d = 0
    repeat(numSamples) {
      for (p in 0 until zeroPadBytes) {
        conversionBuffer[d + p] = 0
      }
      for (b in 0 until srcBytesPerSample) {
        conversionBuffer[d + zeroPadBytes + b] = src[s + b]
      }
      s += srcBytesPerSample
      d += dstBytesPerSample
    }
    return conversionBuffer
  }

  override fun setListener(listener: AudioSink.Listener) {
    this.listener = listener
  }

  override fun supportsFormat(format: Format): Boolean {
    if (format.sampleMimeType != MimeTypes.AUDIO_RAW) return false
    val encoding = format.pcmEncoding
    if (
      encoding != Format.NO_VALUE &&
        encoding != C.ENCODING_PCM_16BIT &&
        encoding != C.ENCODING_PCM_24BIT &&
        encoding != C.ENCODING_PCM_32BIT
    ) {
      return false
    }
    val sampleRate = format.sampleRate
    if (sampleRate == Format.NO_VALUE) return true

    // Match sample rate against DAC capabilities
    return if (capabilities.supportedSampleRates.isNotEmpty()) {
      capabilities.supportedSampleRates.contains(sampleRate)
    } else {
      sampleRate <= MAX_FALLBACK_SAMPLE_RATE
    }
  }

  override fun getFormatSupport(format: Format): Int =
    if (supportsFormat(format)) AudioSink.SINK_FORMAT_SUPPORTED_DIRECTLY
    else AudioSink.SINK_FORMAT_UNSUPPORTED

  override fun getCurrentPositionUs(sourceEnded: Boolean): Long {
    if (startMediaTimeUs == AudioSink.CURRENT_POSITION_NOT_SET) {
      return AudioSink.CURRENT_POSITION_NOT_SET
    }
    val sampleRate = inputFormat?.sampleRate ?: DEFAULT_SAMPLE_RATE
    if (sampleRate <= 0) return startMediaTimeUs
    val frames =
      if (driver.isLoaded() && isStreaming) driver.getFramesPlayed() else framesWrittenJvm
    return startMediaTimeUs + (frames * 1_000_000L) / sampleRate
  }

  override fun configure(
    inputFormat: Format,
    specifiedBufferSize: Int,
    outputChannels: IntArray?,
  ) {
    this.inputFormat = inputFormat
    framesWrittenJvm = 0L
    isStreamEnded = false
    startMediaTimeUs = AudioSink.CURRENT_POSITION_NOT_SET
  }

  override fun play() {
    playing = true
    startStreamIfNeeded()
  }

  private fun startStreamIfNeeded() {
    val connected = dacConnectionProvider?.invoke()
    if (isStreaming && (connected == null || connected !== activeConnection)) {
      stopActiveStream(resetPosition = false)
    }
    if (connected == null) return

    capabilities = connected.capabilities
    val config = resolveStreamConfig(connected.capabilities)

    if (
      isStreaming &&
        (config.sampleRate != activeStreamSampleRate ||
          config.channels != activeStreamChannels ||
          config.streamBitDepth != activeContainerBitDepth)
    ) {
      stopActiveStream(resetPosition = true)
    }
    if (isStreaming) return

    val ret =
      driver.startStream(
        fd = connected.fileDescriptor,
        interfaceNumber = config.interfaceNumber,
        altSetting = config.altSetting,
        dataEp = config.dataEp,
        syncEp = config.syncEp,
        sampleRate = config.sampleRate,
        bitDepth = config.streamBitDepth,
        channels = config.channels,
      )
    if (ret == 0) {
      isStreaming = true
      activeConnection = connected
      activeStreamSampleRate = config.sampleRate
      activeStreamChannels = config.channels
      activeContainerBitDepth = config.streamBitDepth
    } else {
      listener?.onAudioSinkError(IllegalStateException("Failed to start USB audio stream: $ret"))
    }
  }

  private fun stopActiveStream(resetPosition: Boolean) {
    driver.stopStream()
    isStreaming = false
    activeConnection = null
    if (resetPosition) {
      framesWrittenJvm = 0L
      startMediaTimeUs = AudioSink.CURRENT_POSITION_NOT_SET
    }
  }

  private fun resolveStreamConfig(caps: DacCapabilities): StreamConfig {
    val format = inputFormat
    val sampleRate = resolveSampleRate(format)
    val channels = resolveChannels(format)
    val inputBitDepth = resolveInputBitDepth(format)
    val matching =
      selectMatchingFormat(caps.supportedFormats, format, sampleRate, channels, inputBitDepth)

    val bitDepth = matching?.bitDepth ?: inputBitDepth
    // Use subslotBytes for container size (e.g. 24-bit audio inside 4-byte slot)
    val subslot = matching?.subslotBytes ?: ((bitDepth + 7) / 8)
    val containerBytes = if (subslot in 2..4) subslot else ((bitDepth + 7) / 8)

    return StreamConfig(
      interfaceNumber = matching?.interfaceNumber ?: 0,
      altSetting = matching?.altSetting ?: 1,
      dataEp = matching?.endpointAddress ?: 0x01,
      syncEp = matching?.syncEndpointAddress ?: -1,
      sampleRate = sampleRate,
      channels = channels,
      streamBitDepth = containerBytes * 8,
    )
  }

  private fun selectMatchingFormat(
    formats: List<DacFormat>,
    format: Format?,
    sampleRate: Int,
    channels: Int,
    inputBitDepth: Int,
  ): DacFormat? {
    val matchesRateAndChannels: (DacFormat) -> Boolean = { fmt ->
      val rateMatches =
        format?.sampleRate == null ||
          format.sampleRate == Format.NO_VALUE ||
          fmt.sampleRates.isEmpty() ||
          fmt.sampleRates.contains(sampleRate)
      val channelMatches =
        format?.channelCount == null ||
          format.channelCount == Format.NO_VALUE ||
          fmt.channels == channels
      rateMatches && channelMatches
    }

    return formats.firstOrNull { matchesRateAndChannels(it) && it.bitDepth == inputBitDepth }
      ?: formats.firstOrNull(matchesRateAndChannels)
      ?: formats.firstOrNull()
  }

  override fun handleDiscontinuity() {}

  override fun handleBuffer(
    buffer: ByteBuffer,
    presentationTimeUs: Long,
    encodedAccessUnitCount: Int,
  ): Boolean {
    if (!buffer.hasRemaining()) return true
    if (!playing) return false
    startStreamIfNeeded()
    if (dacConnectionProvider != null && !isStreaming) {
      return false // Stream hasn't started yet; backpressure until ready
    }

    if (
      startMediaTimeUs == AudioSink.CURRENT_POSITION_NOT_SET && presentationTimeUs != C.TIME_UNSET
    ) {
      startMediaTimeUs = presentationTimeUs
    }

    val remaining = buffer.remaining()
    val startPos = buffer.position()
    if (scratchBuffer.size < remaining) {
      scratchBuffer = ByteArray(remaining)
    }
    buffer.get(scratchBuffer, 0, remaining)

    val channels = resolveChannels(inputFormat)
    val inputBitDepth = resolveInputBitDepth(inputFormat)
    val targetContainerBitDepth = activeContainerBitDepth

    val inputFrameBytes = maxOf(1, channels * (inputBitDepth / 8))
    val targetFrameBytes = maxOf(1, channels * (targetContainerBitDepth / 8))

    val pcmToSend: ByteArray
    val bytesToSend: Int
    if (targetContainerBitDepth == inputBitDepth) {
      pcmToSend = scratchBuffer
      bytesToSend = remaining
    } else {
      pcmToSend = convertPcm(scratchBuffer, 0, remaining, inputBitDepth, targetContainerBitDepth)
      val numFrames = remaining / inputFrameBytes
      bytesToSend = numFrames * targetFrameBytes
    }

    // Clamp to available ring buffer capacity rounded down to whole target frames
    val available = driver.getAvailableWrite()
    val maxSafeBytes = (available / targetFrameBytes) * targetFrameBytes
    if (maxSafeBytes <= 0) {
      buffer.position(startPos)
      return false // Backpressure: no complete frame can fit
    }

    val written = driver.writeAudio(pcmToSend, minOf(bytesToSend, maxSafeBytes))
    val framesWritten = maxOf(0, written) / targetFrameBytes
    val inputBytesConsumed = framesWritten * inputFrameBytes
    buffer.position(startPos + inputBytesConsumed)
    framesWrittenJvm += framesWritten

    return inputBytesConsumed >= remaining
  }

  override fun playToEndOfStream() {
    isStreamEnded = true
  }

  override fun isEnded(): Boolean = isStreamEnded && !hasPendingData()

  override fun hasPendingData(): Boolean = driver.hasPendingData()

  override fun getAudioTrackBufferSizeUs(): Long = 0L

  override fun setPlaybackParameters(playbackParameters: PlaybackParameters) {}

  override fun getPlaybackParameters(): PlaybackParameters = PlaybackParameters.DEFAULT

  override fun setSkipSilenceEnabled(skipSilenceEnabled: Boolean) {}

  override fun getSkipSilenceEnabled(): Boolean = false

  override fun setAudioAttributes(audioAttributes: AudioAttributes) {}

  override fun getAudioAttributes(): AudioAttributes = AudioAttributes.DEFAULT

  override fun setAudioSessionId(audioSessionId: Int) {}

  override fun setAuxEffectInfo(auxEffectInfo: AuxEffectInfo) {}

  override fun enableTunnelingV21() {}

  override fun disableTunneling() {}

  override fun setVolume(volume: Float) {
    driver.setSoftwareVolumeMultiplier(volume.toDouble().coerceIn(0.0, 1.0))
  }

  override fun pause() {
    playing = false
  }

  override fun flush() {
    driver.flushStream()
    framesWrittenJvm = 0L
    isStreamEnded = false
    startMediaTimeUs = AudioSink.CURRENT_POSITION_NOT_SET
  }

  override fun reset() {
    if (isStreaming) {
      driver.stopStream()
      isStreaming = false
    }
    flush()
    playing = false
    isStreamEnded = false
    inputFormat = null
    activeConnection = null
    activeStreamSampleRate = 0
    activeStreamChannels = 0
    activeContainerBitDepth = 16
    startMediaTimeUs = AudioSink.CURRENT_POSITION_NOT_SET
  }

  private companion object {
    const val DEFAULT_SAMPLE_RATE = 44100
    const val DEFAULT_CHANNELS = 2
    const val MAX_FALLBACK_SAMPLE_RATE = 192000
  }
}
