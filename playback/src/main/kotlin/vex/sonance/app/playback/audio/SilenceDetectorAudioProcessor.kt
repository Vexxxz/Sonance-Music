package vex.sonance.app.playback.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/**
 * Monitors PCM16 audio buffers and invokes [onLongSilence] once continuous silence reaches
 * [minSilenceDurationUs] while [instantModeEnabled] is active.
 */
@UnstableApi
@Suppress("DEPRECATION")
class SilenceDetectorAudioProcessor(
  private val minSilenceDurationUs: Long = 2_000_000L,
  private val silenceThreshold: Int = 256,
  private val onLongSilence: () -> Unit,
) : AudioProcessor {

  private var sampleRate = 0
  private var channelCount = 0
  private var encoding = C.ENCODING_INVALID

  private var outputBuffer: ByteBuffer = EMPTY_BUFFER
  private var inputEnded = false

  @Volatile var instantModeEnabled: Boolean = false
  @Volatile private var consecutiveSilentFrames: Long = 0
  @Volatile private var inSilence: Boolean = false
  private var notifiedThisSilence = false

  override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
    sampleRate = inputAudioFormat.sampleRate
    channelCount = inputAudioFormat.channelCount
    encoding = inputAudioFormat.encoding

    if (encoding != C.ENCODING_PCM_16BIT) {
      throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
    }
    return inputAudioFormat
  }

  override fun isActive(): Boolean = true

  override fun queueInput(inputBuffer: ByteBuffer) {
    if (!inputBuffer.hasRemaining()) {
      outputBuffer = EMPTY_BUFFER
      return
    }

    if (instantModeEnabled && sampleRate > 0 && channelCount > 0) {
      detectSilence(inputBuffer)
    } else {
      clearSilenceState()
    }

    ensureOutputBuffer(inputBuffer.remaining()).apply {
      put(inputBuffer)
      flip()
    }
  }

  fun resetTracking() {
    clearSilenceState()
  }

  fun isCurrentlySilent(): Boolean = inSilence

  override fun queueEndOfStream() {
    inputEnded = true
  }

  override fun getOutput(): ByteBuffer = outputBuffer.also { outputBuffer = EMPTY_BUFFER }

  override fun isEnded(): Boolean = inputEnded && outputBuffer === EMPTY_BUFFER

  @Deprecated("Deprecated in AudioProcessor")
  override fun flush() {
    outputBuffer = EMPTY_BUFFER
    inputEnded = false
    clearSilenceState()
  }

  @Deprecated("Deprecated in AudioProcessor")
  override fun reset() {
    flush()
    sampleRate = 0
    channelCount = 0
    encoding = C.ENCODING_INVALID
  }

  private fun detectSilence(inputBuffer: ByteBuffer) {
    inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
    val frameCount = inputBuffer.remaining() / 2 / channelCount
    val basePosition = inputBuffer.position()

    repeat(frameCount) { frameIndex ->
      val framePeak = measureFramePeak(inputBuffer, basePosition, frameIndex)
      if (framePeak < silenceThreshold) {
        recordSilentFrame()
      } else {
        clearSilenceState()
      }
    }
  }

  private fun measureFramePeak(buffer: ByteBuffer, basePosition: Int, frameIndex: Int): Int {
    var peak = 0
    repeat(channelCount) { channelIndex ->
      val sampleOffset = basePosition + (frameIndex * channelCount + channelIndex) * 2
      val amplitude = abs(buffer.getShort(sampleOffset).toInt())
      if (amplitude > peak) peak = amplitude
    }
    return peak
  }

  private fun recordSilentFrame() {
    consecutiveSilentFrames++
    val silentDurationUs = (consecutiveSilentFrames * 1_000_000L) / sampleRate
    if (silentDurationUs < minSilenceDurationUs) return

    inSilence = true
    if (!notifiedThisSilence) {
      notifiedThisSilence = true
      onLongSilence()
    }
  }

  private fun clearSilenceState() {
    consecutiveSilentFrames = 0
    inSilence = false
    notifiedThisSilence = false
  }

  private fun ensureOutputBuffer(size: Int): ByteBuffer {
    if (outputBuffer.capacity() < size) {
      outputBuffer = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())
    } else {
      outputBuffer.clear()
    }
    return outputBuffer
  }

  companion object {
    private val EMPTY_BUFFER: ByteBuffer =
      ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())
  }
}
