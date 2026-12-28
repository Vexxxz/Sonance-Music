package vex.sonance.app.recognition

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import java.util.zip.CRC32
import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShazamRecognitionTest {

  @Test
  fun testSignatureGeneratorHeaderAndChecksum() {
    // Generate 12 seconds of 16 kHz 16-bit PCM audio with a 440Hz + 1000Hz tone
    val sampleRate = 16000
    val durationSeconds = 12
    val totalSamples = sampleRate * durationSeconds
    val pcmBytes = ByteArray(totalSamples * 2)
    val bb = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)

    for (i in 0 until totalSamples) {
      val t = i.toDouble() / sampleRate
      val sample =
        (sin(2.0 * PI * 440.0 * t) * 10000 + sin(2.0 * PI * 1000.0 * t) * 10000).toInt().toShort()
      bb.putShort(sample)
    }

    val uri = ShazamSignatureGenerator.fromI16(pcmBytes)
    assertTrue(
      "URI must start with shazam prefix",
      uri.startsWith("data:audio/vnd.shazam.sig;base64,"),
    )

    val base64Str = uri.removePrefix("data:audio/vnd.shazam.sig;base64,")
    val binary = Base64.getDecoder().decode(base64Str)
    assertTrue("Signature binary must be at least 48 + 8 bytes", binary.size >= 56)

    val buf = ByteBuffer.wrap(binary).order(ByteOrder.LITTLE_ENDIAN)
    val magic1 = buf.getInt()
    val storedCrc = buf.getInt()
    val sizeMinusHeader = buf.getInt()
    val magic2 = buf.getInt()

    assertEquals("magic1 must be 0xcafe2580", 0xcafe2580.toInt(), magic1)
    assertEquals("magic2 must be 0x94119c00", 0x94119c00.toInt(), magic2)
    assertEquals("sizeMinusHeader must equal binary.size - 48", binary.size - 48, sizeMinusHeader)

    // Verify CRC32
    val crc = CRC32()
    crc.update(binary, 8, binary.size - 8)
    assertEquals("Stored CRC must match calculated CRC32", crc.value.toInt(), storedCrc)
  }
}
