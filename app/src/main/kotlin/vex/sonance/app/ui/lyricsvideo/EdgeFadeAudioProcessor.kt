package vex.sonance.app.ui.lyricsvideo

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.UnhandledAudioFormatException
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Applies smooth linear fade-in and fade-out ramps at the boundaries of a clipped audio segment
 * so exported lyric video clips never start or end with abrupt clicks.
 */
@OptIn(UnstableApi::class)
class EdgeFadeAudioProcessor(
  private val clipDurationUs: Long,
  private val fadeDurationMs: Long = 400L,
) : BaseAudioProcessor() {

  private var processedFrames = 0L
  private var totalClipFrames = 0L
  private var fadeFrames = 0L

  override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
    if (
      inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
        inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
    ) {
      throw UnhandledAudioFormatException(inputAudioFormat)
    }
    return inputAudioFormat
  }

  override fun onFlush() {
    processedFrames = 0L
    recomputeFrameBounds()
  }

  override fun onReset() {
    processedFrames = 0L
    totalClipFrames = 0L
    fadeFrames = 0L
  }

  override fun queueInput(inputBuffer: ByteBuffer) {
    val remaining = inputBuffer.remaining()
    if (remaining == 0) return

    val bytesPerFrame = inputAudioFormat.bytesPerFrame
    if (bytesPerFrame <= 0 || inputAudioFormat.channelCount <= 0) {
      inputBuffer.position(inputBuffer.limit())
      return
    }

    if (totalClipFrames == 0L && inputAudioFormat.sampleRate > 0) {
      recomputeFrameBounds()
    }

    val frameCount = remaining / bytesPerFrame
    val outBuffer = replaceOutputBuffer(frameCount * bytesPerFrame)
    val channels = inputAudioFormat.channelCount

    when (inputAudioFormat.encoding) {
      C.ENCODING_PCM_16BIT -> {
        for (frame in 0 until frameCount) {
          val gain = gainForFrame(processedFrames + frame)
          for (ch in 0 until channels) {
            val sample = inputBuffer.short
            val scaled = (sample * gain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            outBuffer.putShort(scaled)
          }
        }
      }

      C.ENCODING_PCM_FLOAT -> {
        for (frame in 0 until frameCount) {
          val gain = gainForFrame(processedFrames + frame)
          for (ch in 0 until channels) {
            val sample = inputBuffer.float
            outBuffer.putFloat(sample * gain)
          }
        }
      }
    }

    val leftover = remaining - (frameCount * bytesPerFrame)
    if (leftover > 0) {
      inputBuffer.position(inputBuffer.position() + leftover)
    }
    processedFrames += frameCount
    outBuffer.flip()
  }

  private fun recomputeFrameBounds() {
    val sr = inputAudioFormat.sampleRate
    if (sr <= 0 || clipDurationUs <= 0L) {
      totalClipFrames = 0L
      fadeFrames = 0L
      return
    }
    totalClipFrames = ((clipDurationUs / 1_000_000.0) * sr).toLong().coerceAtLeast(1L)
    val requestedFadeFrames = ((fadeDurationMs.coerceAtLeast(0L) / 1_000.0) * sr).toLong()
    fadeFrames = min(requestedFadeFrames, totalClipFrames / 2L)
  }

  private fun gainForFrame(frameIndex: Long): Float {
    if (fadeFrames <= 0L || totalClipFrames <= 1L) return 1f
    val fadeIn =
      if (frameIndex < fadeFrames) {
        (frameIndex.toFloat() / fadeFrames.toFloat()).coerceIn(0f, 1f)
      } else {
        1f
      }
    val fadeOut =
      if (frameIndex >= totalClipFrames - fadeFrames) {
        ((totalClipFrames - 1L - frameIndex).coerceAtLeast(0L).toFloat() / fadeFrames.toFloat())
          .coerceIn(0f, 1f)
      } else {
        1f
      }
    return min(fadeIn, fadeOut)
  }
}
