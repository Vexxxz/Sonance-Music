package vex.sonance.app.utils

import android.content.ContentUris
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri as AndroidUri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import coil3.ImageLoader
import coil3.Uri
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.request.Options
import coil3.toAndroidUri

/**
 * Loads local album artwork either from MediaStore album art URIs or embedded cover art inside
 * local/exported audio files addressed via [EMBEDDED_SCHEME].
 */
class LocalAlbumArtFetcher(
  private val request: ArtRequest,
  private val options: Options,
) : Fetcher {
  sealed interface ArtRequest {
    data class MediaStoreAlbum(val albumId: Long) : ArtRequest

    data class EmbeddedAudio(val audioUri: AndroidUri) : ArtRequest
  }

  override suspend fun fetch(): FetchResult? =
    when (request) {
      is ArtRequest.MediaStoreAlbum -> fetchMediaStoreAlbumArt(request.albumId)
      is ArtRequest.EmbeddedAudio -> fetchEmbeddedAudioArt(request.audioUri)
    }

  private fun fetchMediaStoreAlbumArt(albumId: Long): FetchResult? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
    val albumUri = ContentUris.withAppendedId(MediaStore.Audio.Albums.EXTERNAL_CONTENT_URI, albumId)
    val bitmap =
      runCatching {
        options.context.contentResolver.loadThumbnail(albumUri, Size(SIZE, SIZE), null)
      }
        .getOrNull() ?: return null
    return ImageFetchResult(
      image = bitmap.asImage(),
      isSampled = false,
      dataSource = DataSource.DISK,
    )
  }

  private fun fetchEmbeddedAudioArt(audioUri: AndroidUri): FetchResult? {
    val retriever = MediaMetadataRetriever()
    val pictureBytes =
      try {
        when (audioUri.scheme?.lowercase()) {
          "file" -> audioUri.path?.let { retriever.setDataSource(it) } ?: return null
          else -> retriever.setDataSource(options.context, audioUri)
        }
        retriever.embeddedPicture
      } catch (_: Exception) {
        null
      } finally {
        runCatching { retriever.release() }
      }
    if (pictureBytes == null || pictureBytes.isEmpty()) return null

    val decoded = decodeDownsampledBitmap(pictureBytes, SIZE) ?: return null
    return ImageFetchResult(
      image = decoded.bitmap.asImage(),
      isSampled = decoded.isSampled,
      dataSource = DataSource.DISK,
    )
  }

  private data class DecodedArt(val bitmap: Bitmap, val isSampled: Boolean)

  private fun decodeDownsampledBitmap(bytes: ByteArray, maxDimension: Int): DecodedArt? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
    val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions) ?: return null
    return DecodedArt(bitmap = bitmap, isSampled = sampleSize > 1)
  }

  private fun calculateInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
    if (width <= 0 || height <= 0) return 1
    var sampleSize = 1
    while (width / sampleSize > maxDimension || height / sampleSize > maxDimension) {
      sampleSize *= 2
    }
    return sampleSize.coerceAtLeast(1)
  }

  class Factory : Fetcher.Factory<Uri> {
    override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
      val uri = data.toAndroidUri()
      if (uri.scheme == EMBEDDED_SCHEME && uri.authority == EMBEDDED_HOST) {
        val targetUri = uri.getQueryParameter(PARAM_URI)?.takeIf(String::isNotBlank) ?: return null
        return LocalAlbumArtFetcher(
          request = ArtRequest.EmbeddedAudio(AndroidUri.parse(targetUri)),
          options = options,
        )
      }
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
      if (uri.scheme != "content" || uri.authority != MediaStore.AUTHORITY) return null
      val segments = uri.pathSegments
      if (segments.size < 2 || segments[segments.size - 2] != ALBUM_ART_SEGMENT) return null
      val albumId = segments.last().toLongOrNull() ?: return null
      return LocalAlbumArtFetcher(
        request = ArtRequest.MediaStoreAlbum(albumId),
        options = options,
      )
    }
  }

  companion object {
    const val EMBEDDED_SCHEME = "sonance-audio-art"
    private const val EMBEDDED_HOST = "embedded"
    private const val PARAM_URI = "uri"
    private const val SIZE = 1024
    private const val ALBUM_ART_SEGMENT = "albumart"

    fun embeddedArtUri(audioUri: AndroidUri): String =
      AndroidUri.Builder()
        .scheme(EMBEDDED_SCHEME)
        .authority(EMBEDDED_HOST)
        .appendQueryParameter(PARAM_URI, audioUri.toString())
        .build()
        .toString()
  }
}
