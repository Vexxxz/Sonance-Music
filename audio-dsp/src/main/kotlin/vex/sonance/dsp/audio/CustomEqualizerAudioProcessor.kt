package vex.sonance.dsp.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.pow
import timber.log.Timber
import vex.sonance.dsp.core.BiquadFilter
import vex.sonance.dsp.core.models.ParametricEQ
import vex.sonance.dsp.core.models.ParametricEQBand

/**
 * Media3 [AudioProcessor] applying a cascade of biquad parametric EQ filters and preamp gain to
 * 16-bit PCM mono or stereo audio streams.
 */
@UnstableApi
@SuppressWarnings("Deprecated")
class CustomEqualizerAudioProcessor : AudioProcessor {

  private var sampleRate = 0
  private var channelCount = 0
  private var encoding = C.ENCODING_INVALID
  private var isActive = false
  private var equalizerEnabled = false

  private var outputBuffer: ByteBuffer = EMPTY_BUFFER
  private var inputEnded = false

  private var filters: List<BiquadFilter> = emptyList()
  private var preampGain: Double = 1.0
  private var pendingProfile: ParametricEQ? = null

  companion object {
    private const val TAG = "CustomEqualizerAudioProcessor"
    private const val PCM16_SCALE = 32768.0
    private val EMPTY_BUFFER: ByteBuffer =
      ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())
  }

  @Synchronized
  fun applyProfile(parametricEQ: ParametricEQ) {
    if (sampleRate == 0) {
      Timber.tag(TAG)
        .d(
          "Audio processor not configured yet. Storing profile as pending with ${parametricEQ.bands.size} bands"
        )
      pendingProfile = parametricEQ
      return
    }

    activateProfile(parametricEQ, resetFilters = true)
    Timber.tag(TAG)
      .d("Applied EQ profile with ${filters.size} bands and ${parametricEQ.preamp} dB preamp")
  }

  @Synchronized
  fun disable() {
    equalizerEnabled = false
    filters = emptyList()
    preampGain = 1.0
    pendingProfile = null
    Timber.tag(TAG).d("Equalizer disabled")
  }

  fun isEnabled(): Boolean = equalizerEnabled

  private fun activateProfile(profile: ParametricEQ, resetFilters: Boolean) {
    preampGain = 10.0.pow(profile.preamp / 20.0)
    createFilters(profile.bands)
    equalizerEnabled = true
    if (resetFilters) {
      filters.forEach { it.reset() }
    }
  }

  private fun createFilters(bands: List<ParametricEQBand>) {
    if (sampleRate == 0) {
      Timber.tag(TAG).w("Cannot create filters: sample rate not set")
      return
    }

    filters =
      bands
        .filter { it.enabled && it.frequency < sampleRate / 2.0 }
        .map { band ->
          BiquadFilter(
            sampleRate = sampleRate,
            frequency = band.frequency,
            gain = band.gain,
            q = band.q,
            filterType = band.filterType,
          )
        }

    Timber.tag(TAG)
      .d("Created ${filters.size} biquad filters from ${bands.size} bands (PK/LSC/HSC)")
  }

  override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
    sampleRate = inputAudioFormat.sampleRate
    channelCount = inputAudioFormat.channelCount
    encoding = inputAudioFormat.encoding

    Timber.tag(TAG)
      .d("Configured: sampleRate=$sampleRate, channels=$channelCount, encoding=$encoding")

    pendingProfile?.let { profile ->
      activateProfile(profile, resetFilters = false)
      pendingProfile = null
      Timber.tag(TAG)
        .d("Applied pending profile with ${filters.size} bands and ${profile.preamp} dB preamp")
    }

    if (encoding != C.ENCODING_PCM_16BIT || channelCount > 2) {
      throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
    }

    isActive = true
    return inputAudioFormat
  }

  override fun isActive(): Boolean = isActive

  override fun queueInput(inputBuffer: ByteBuffer) {
    val inputSize = inputBuffer.remaining()
    if (inputSize == 0) return

    val out = prepareOutputBuffer(inputSize, inputBuffer)

    if (
      !equalizerEnabled ||
        (filters.isEmpty() && preampGain == 1.0) ||
        encoding != C.ENCODING_PCM_16BIT
    ) {
      out.put(inputBuffer)
      out.flip()
      return
    }

    processAudioBuffer16Bit(inputBuffer, out)
    out.flip()
  }

  private fun prepareOutputBuffer(requiredBytes: Int, inputBuffer: ByteBuffer): ByteBuffer {
    if (
      outputBuffer === EMPTY_BUFFER ||
        outputBuffer === inputBuffer ||
        outputBuffer.capacity() < requiredBytes
    ) {
      outputBuffer = ByteBuffer.allocateDirect(requiredBytes).order(ByteOrder.nativeOrder())
    } else {
      outputBuffer.clear()
    }
    return outputBuffer
  }

  private fun processAudioBuffer16Bit(input: ByteBuffer, output: ByteBuffer) {
    val sampleCount = input.remaining() / 2
    val frameCount = sampleCount / channelCount

    when (channelCount) {
      1 -> repeat(frameCount) { processMonoFrame(input, output) }
      2 -> repeat(frameCount) { processStereoFrame(input, output) }
      else -> repeat(sampleCount) { output.putShort(input.getShort()) }
    }
  }

  private fun processMonoFrame(input: ByteBuffer, output: ByteBuffer) {
    var processed = input.getShort().toDouble() / PCM16_SCALE
    for (filter in filters) {
      processed = filter.processSample(processed)
    }
    output.putShort(doubleToPcm16(processed * preampGain))
  }

  private fun processStereoFrame(input: ByteBuffer, output: ByteBuffer) {
    var processedLeft = input.getShort().toDouble() / PCM16_SCALE
    var processedRight = input.getShort().toDouble() / PCM16_SCALE

    for (filter in filters) {
      val (left, right) = filter.processStereo(processedLeft, processedRight)
      processedLeft = left
      processedRight = right
    }

    output.putShort(doubleToPcm16(processedLeft * preampGain))
    output.putShort(doubleToPcm16(processedRight * preampGain))
  }

  private fun doubleToPcm16(sample: Double): Short =
    (sample * PCM16_SCALE).coerceIn(-32768.0, 32767.0).toInt().toShort()

  override fun getOutput(): ByteBuffer {
    val buffer = outputBuffer
    outputBuffer = EMPTY_BUFFER
    return buffer
  }

  override fun isEnded(): Boolean = inputEnded && outputBuffer.remaining() == 0

  @Deprecated("Deprecated in Java")
  override fun flush() {
    outputBuffer = EMPTY_BUFFER
    inputEnded = false
    filters.forEach { it.reset() }
  }

  override fun reset() {
    @Suppress("DEPRECATION") flush()
    sampleRate = 0
    channelCount = 0
    encoding = C.ENCODING_INVALID
    isActive = false
    filters.forEach { it.reset() }
  }

  override fun queueEndOfStream() {
    inputEnded = true
  }
}
