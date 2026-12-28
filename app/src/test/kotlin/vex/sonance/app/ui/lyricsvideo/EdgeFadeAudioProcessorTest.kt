package vex.sonance.app.ui.lyricsvideo

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EdgeFadeAudioProcessorTest {

  @Test
  fun fadeInAndOut_attenuatesBoundarySamplesAndPreservesMiddle() {
    val sampleRate = 1_000
    val channels = 2
    val totalFrames = 2_000 // 2.0 seconds at 1000 Hz
    val processor = EdgeFadeAudioProcessor(clipDurationUs = 2_000_000L, fadeDurationMs = 400L)
    processor.configure(AudioFormat(sampleRate, channels, C.ENCODING_PCM_16BIT))
    processor.flush()

    val input =
      ByteBuffer.allocateDirect(totalFrames * channels * 2).order(ByteOrder.LITTLE_ENDIAN)
    for (i in 0 until totalFrames * channels) {
      input.putShort(10_000)
    }
    input.flip()

    processor.queueInput(input)
    processor.queueEndOfStream()
    val output = processor.getOutput()

    val samples = ShortArray(totalFrames * channels)
    output.asShortBuffer().get(samples)

    assertEquals(0, samples[0].toInt())
    assertTrue(samples[200 * channels] in 4_800..5_200)
    assertEquals(10_000, samples[1_000 * channels].toInt())
    assertEquals(0, samples[(totalFrames - 1) * channels].toInt())
  }

  @Test
  fun shortClip_clampsFadeWindowWithoutOverflow() {
    val sampleRate = 1_000
    val channels = 1
    val totalFrames = 500 // 500ms < 2 * 400ms
    val processor = EdgeFadeAudioProcessor(clipDurationUs = 500_000L, fadeDurationMs = 400L)
    processor.configure(AudioFormat(sampleRate, channels, C.ENCODING_PCM_16BIT))
    processor.flush()

    val input = ByteBuffer.allocateDirect(totalFrames * 2).order(ByteOrder.LITTLE_ENDIAN)
    for (i in 0 until totalFrames) {
      input.putShort(8_000)
    }
    input.flip()

    processor.queueInput(input)
    processor.queueEndOfStream()
    val output = processor.getOutput()

    assertEquals(totalFrames * 2, output.remaining())
    val first = output.getShort(0)
    val mid = output.getShort(250 * 2)
    val last = output.getShort((totalFrames - 1) * 2)
    assertEquals(0, first.toInt())
    assertTrue(mid > 7_500)
    assertEquals(0, last.toInt())
  }
}
