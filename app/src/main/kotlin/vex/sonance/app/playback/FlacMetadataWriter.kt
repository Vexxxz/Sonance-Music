package vex.sonance.app.playback

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.io.RandomAccessFile

/**
 * Writes native FLAC `VORBIS_COMMENT` and front-cover `PICTURE` metadata blocks into a raw `.flac`
 * stream without re-encoding or requiring FFmpeg.
 */
internal object FlacMetadataWriter {
  private const val BLOCK_TYPE_STREAMINFO = 0
  private const val BLOCK_TYPE_PADDING = 1
  private const val BLOCK_TYPE_VORBIS_COMMENT = 4
  private const val BLOCK_TYPE_PICTURE = 6
  private const val PICTURE_TYPE_FRONT_COVER = 3
  private const val MAX_METADATA_BLOCK_BYTES = 0xFFFFFF
  private const val MAX_PICTURE_BYTES = 8 * 1024 * 1024

  private data class MetadataBlock(val type: Int, val payload: ByteArray)

  /**
   * Copies [sourceFile] to [outputFile] while injecting [title], [artist], [album], [year], and
   * optional [artworkBytes] as native FLAC metadata blocks. Returns `false` if [sourceFile] is not
   * a valid FLAC stream.
   */
  fun writeMetadata(
    sourceFile: File,
    outputFile: File,
    title: String,
    artist: String,
    album: String,
    year: Int? = null,
    artworkBytes: ByteArray? = null,
  ): Boolean {
    if (!sourceFile.isFile || sourceFile.length() < 42L) return false

    RandomAccessFile(sourceFile, "r").use { raf ->
      val flacOffset = findFlacStreamOffset(raf) ?: return false
      raf.seek(flacOffset + 4L)

      val preservedBlocks = mutableListOf<MetadataBlock>()
      var isLast = false
      while (!isLast) {
        val header = ByteArray(4)
        if (!readFully(raf, header)) return false
        isLast = (header[0].toInt() and 0x80) != 0
        val blockType = header[0].toInt() and 0x7F
        val blockLength =
          ((header[1].toInt() and 0xFF) shl 16) or
            ((header[2].toInt() and 0xFF) shl 8) or
            (header[3].toInt() and 0xFF)

        if (raf.filePointer + blockLength > raf.length()) return false

        val shouldReplace =
          blockType == BLOCK_TYPE_VORBIS_COMMENT ||
            blockType == BLOCK_TYPE_PADDING ||
            (blockType == BLOCK_TYPE_PICTURE && artworkBytes != null && artworkBytes.isNotEmpty())

        if (shouldReplace) {
          raf.seek(raf.filePointer + blockLength)
        } else {
          val payload = ByteArray(blockLength)
          if (!readFully(raf, payload)) return false
          preservedBlocks += MetadataBlock(blockType, payload)
        }
      }

      if (preservedBlocks.none { it.type == BLOCK_TYPE_STREAMINFO }) return false
      val audioFramesOffset = raf.filePointer

      val outputBlocks = mutableListOf<MetadataBlock>()
      // RFC 9639 requires STREAMINFO to be the very first metadata block.
      preservedBlocks.filter { it.type == BLOCK_TYPE_STREAMINFO }.forEach { outputBlocks += it }
      preservedBlocks.filter { it.type != BLOCK_TYPE_STREAMINFO }.forEach { outputBlocks += it }

      val vorbisPayload = buildVorbisCommentPayload(title, artist, album, year)
      if (vorbisPayload.size <= MAX_METADATA_BLOCK_BYTES) {
        outputBlocks += MetadataBlock(BLOCK_TYPE_VORBIS_COMMENT, vorbisPayload)
      }

      if (artworkBytes != null && artworkBytes.size in 1..MAX_PICTURE_BYTES) {
        val picturePayload = buildPicturePayload(artworkBytes)
        if (picturePayload.size <= MAX_METADATA_BLOCK_BYTES) {
          outputBlocks += MetadataBlock(BLOCK_TYPE_PICTURE, picturePayload)
        }
      }

      outputFile.outputStream().buffered().use { out ->
        out.write(byteArrayOf(0x66, 0x4C, 0x61, 0x43)) // "fLaC"
        outputBlocks.forEachIndexed { index, block ->
          val lastFlag = if (index == outputBlocks.lastIndex) 0x80 else 0x00
          val len = block.payload.size
          out.write(lastFlag or (block.type and 0x7F))
          out.write((len ushr 16) and 0xFF)
          out.write((len ushr 8) and 0xFF)
          out.write(len and 0xFF)
          out.write(block.payload)
        }
        copyRemainingAudioFrames(raf, audioFramesOffset, out)
        out.flush()
      }
      return true
    }
  }

  private fun findFlacStreamOffset(raf: RandomAccessFile): Long? {
    raf.seek(0L)
    val prefix = ByteArray(10)
    if (!readFully(raf, prefix)) return null

    if (
      prefix[0] == 0x66.toByte() &&
        prefix[1] == 0x4C.toByte() &&
        prefix[2] == 0x61.toByte() &&
        prefix[3] == 0x43.toByte()
    ) {
      return 0L
    }

    // Some encoders prepend an ID3v2 header before the "fLaC" marker.
    if (
      prefix[0] == 0x49.toByte() &&
        prefix[1] == 0x44.toByte() &&
        prefix[2] == 0x33.toByte()
    ) {
      val flags = prefix[5].toInt() and 0xFF
      val tagSize =
        ((prefix[6].toInt() and 0x7F) shl 21) or
          ((prefix[7].toInt() and 0x7F) shl 14) or
          ((prefix[8].toInt() and 0x7F) shl 7) or
          (prefix[9].toInt() and 0x7F)
      val footerSize = if ((flags and 0x10) != 0) 10L else 0L
      val candidateOffset = 10L + tagSize + footerSize
      if (candidateOffset + 4L <= raf.length()) {
        raf.seek(candidateOffset)
        val marker = ByteArray(4)
        if (
          readFully(raf, marker) &&
            marker[0] == 0x66.toByte() &&
            marker[1] == 0x4C.toByte() &&
            marker[2] == 0x61.toByte() &&
            marker[3] == 0x43.toByte()
        ) {
          return candidateOffset
        }
      }
    }
    return null
  }

  private fun buildVorbisCommentPayload(
    title: String,
    artist: String,
    album: String,
    year: Int?,
  ): ByteArray {
    val comments = buildList {
      if (title.isNotBlank()) add("TITLE=$title")
      if (artist.isNotBlank()) add("ARTIST=$artist")
      if (album.isNotBlank()) add("ALBUM=$album")
      if (year != null) add("DATE=$year")
    }
    val out = ByteArrayOutputStream()
    val vendor = "Sonance".toByteArray(Charsets.UTF_8)
    writeInt32Le(out, vendor.size)
    out.write(vendor)
    writeInt32Le(out, comments.size)
    comments.forEach { comment ->
      val bytes = comment.toByteArray(Charsets.UTF_8)
      writeInt32Le(out, bytes.size)
      out.write(bytes)
    }
    return out.toByteArray()
  }

  private fun buildPicturePayload(artworkBytes: ByteArray): ByteArray {
    val mimeBytes = sniffImageMime(artworkBytes).toByteArray(Charsets.US_ASCII)
    val (width, height) = readPngDimensions(artworkBytes) ?: (0 to 0)
    val out = ByteArrayOutputStream(32 + mimeBytes.size + artworkBytes.size)
    writeInt32Be(out, PICTURE_TYPE_FRONT_COVER)
    writeInt32Be(out, mimeBytes.size)
    out.write(mimeBytes)
    writeInt32Be(out, 0) // description length
    writeInt32Be(out, width)
    writeInt32Be(out, height)
    writeInt32Be(out, 0) // color depth (0 = unspecified per FLAC spec)
    writeInt32Be(out, 0) // indexed colors
    writeInt32Be(out, artworkBytes.size)
    out.write(artworkBytes)
    return out.toByteArray()
  }

  private fun sniffImageMime(bytes: ByteArray): String =
    if (
      bytes.size >= 8 &&
        bytes[0] == 0x89.toByte() &&
        bytes[1] == 0x50.toByte() &&
        bytes[2] == 0x4E.toByte() &&
        bytes[3] == 0x47.toByte()
    ) {
      "image/png"
    } else {
      "image/jpeg"
    }

  private fun readPngDimensions(bytes: ByteArray): Pair<Int, Int>? {
    if (
      bytes.size < 24 ||
        bytes[0] != 0x89.toByte() ||
        bytes[1] != 0x50.toByte() ||
        bytes[2] != 0x4E.toByte() ||
        bytes[3] != 0x47.toByte()
    ) {
      return null
    }
    val width =
      ((bytes[16].toInt() and 0xFF) shl 24) or
        ((bytes[17].toInt() and 0xFF) shl 16) or
        ((bytes[18].toInt() and 0xFF) shl 8) or
        (bytes[19].toInt() and 0xFF)
    val height =
      ((bytes[20].toInt() and 0xFF) shl 24) or
        ((bytes[21].toInt() and 0xFF) shl 16) or
        ((bytes[22].toInt() and 0xFF) shl 8) or
        (bytes[23].toInt() and 0xFF)
    return if (width > 0 && height > 0) width to height else null
  }

  private fun copyRemainingAudioFrames(raf: RandomAccessFile, offset: Long, out: OutputStream) {
    raf.seek(offset)
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    while (true) {
      val read = raf.read(buffer)
      if (read == -1) break
      out.write(buffer, 0, read)
    }
  }

  private fun readFully(raf: RandomAccessFile, dest: ByteArray): Boolean {
    var offset = 0
    while (offset < dest.size) {
      val read = raf.read(dest, offset, dest.size - offset)
      if (read == -1) return false
      offset += read
    }
    return true
  }

  private fun writeInt32Le(out: ByteArrayOutputStream, value: Int) {
    out.write(value and 0xFF)
    out.write((value ushr 8) and 0xFF)
    out.write((value ushr 16) and 0xFF)
    out.write((value ushr 24) and 0xFF)
  }

  private fun writeInt32Be(out: ByteArrayOutputStream, value: Int) {
    out.write((value ushr 24) and 0xFF)
    out.write((value ushr 16) and 0xFF)
    out.write((value ushr 8) and 0xFF)
    out.write(value and 0xFF)
  }
}
