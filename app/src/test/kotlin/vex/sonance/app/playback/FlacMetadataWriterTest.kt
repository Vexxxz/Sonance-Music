package vex.sonance.app.playback

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlacMetadataWriterTest {
  @Test
  fun writeMetadataInjectsVorbisCommentAndPictureAndPreservesAudioFrames() {
    val tempDir = Files.createTempDirectory("flac_meta_test").toFile()
    try {
      val source = File(tempDir, "in.flac")
      val output = File(tempDir, "out.flac")
      val streamInfoPayload = ByteArray(34) { (it + 1).toByte() }
      val fakeAudioFrames = byteArrayOf(0xFF.toByte(), 0xF8.toByte(), 0x69, 0x00, 0x11, 0x22, 0x33)

      ByteArrayOutputStream().use { raw ->
        raw.write(byteArrayOf(0x66, 0x4C, 0x61, 0x43)) // "fLaC"
        raw.write(0x80) // isLast=1, STREAMINFO (0)
        raw.write(0x00)
        raw.write(0x00)
        raw.write(34)
        raw.write(streamInfoPayload)
        raw.write(fakeAudioFrames)
        source.writeBytes(raw.toByteArray())
      }

      val fakePng =
        byteArrayOf(
          0x89.toByte(),
          0x50,
          0x4E,
          0x47,
          0x0D,
          0x0A,
          0x1A,
          0x0A,
          0x00,
          0x00,
          0x00,
          0x0D,
          0x49,
          0x48,
          0x44,
          0x52,
          0x00,
          0x00,
          0x01,
          0x90.toByte(), // width = 400
          0x00,
          0x00,
          0x01,
          0x90.toByte(), // height = 400
        )

      val written =
        FlacMetadataWriter.writeMetadata(
          sourceFile = source,
          outputFile = output,
          title = "Test Title",
          artist = "Test Artist",
          album = "Test Album",
          year = 2026,
          artworkBytes = fakePng,
        )

      assertTrue(written)
      val outBytes = output.readBytes()
      assertEquals("fLaC", String(outBytes, 0, 4, Charsets.US_ASCII))

      val parsedTypes = mutableListOf<Int>()
      var offset = 4
      var lastBlock = false
      var vorbisPayload: ByteArray? = null
      var picturePayload: ByteArray? = null
      while (!lastBlock) {
        val header0 = outBytes[offset].toInt() and 0xFF
        lastBlock = (header0 and 0x80) != 0
        val type = header0 and 0x7F
        val length =
          ((outBytes[offset + 1].toInt() and 0xFF) shl 16) or
            ((outBytes[offset + 2].toInt() and 0xFF) shl 8) or
            (outBytes[offset + 3].toInt() and 0xFF)
        offset += 4
        val payload = outBytes.copyOfRange(offset, offset + length)
        parsedTypes += type
        if (type == 4) vorbisPayload = payload
        if (type == 6) picturePayload = payload
        offset += length
      }

      assertEquals(listOf(0, 4, 6), parsedTypes)
      val vorbisText = String(vorbisPayload!!, Charsets.UTF_8)
      assertTrue(vorbisText.contains("TITLE=Test Title"))
      assertTrue(vorbisText.contains("ARTIST=Test Artist"))
      assertTrue(vorbisText.contains("ALBUM=Test Album"))
      assertTrue(vorbisText.contains("DATE=2026"))

      val picMimeLen =
        ((picturePayload!![4].toInt() and 0xFF) shl 24) or
          ((picturePayload[5].toInt() and 0xFF) shl 16) or
          ((picturePayload[6].toInt() and 0xFF) shl 8) or
          (picturePayload[7].toInt() and 0xFF)
      val picMime = String(picturePayload, 8, picMimeLen, Charsets.US_ASCII)
      assertEquals("image/png", picMime)

      val trailingFrames = outBytes.copyOfRange(offset, outBytes.size)
      assertArrayEquals(fakeAudioFrames, trailingFrames)
    } finally {
      tempDir.deleteRecursively()
    }
  }

  @Test
  fun writeMetadataReturnsFalseForNonFlacInput() {
    val tempDir = Files.createTempDirectory("flac_invalid_test").toFile()
    try {
      val source = File(tempDir, "in.m4a").apply { writeBytes(ByteArray(64) { 0x41 }) }
      val output = File(tempDir, "out.flac")
      assertFalse(
        FlacMetadataWriter.writeMetadata(
          sourceFile = source,
          outputFile = output,
          title = "Title",
          artist = "Artist",
          album = "Album",
        )
      )
    } finally {
      tempDir.deleteRecursively()
    }
  }
}
