package vex.sonance.app.extensions

import android.net.Uri
import android.os.Bundle
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata as Media3Metadata
import androidx.media3.common.MediaMetadata.MEDIA_TYPE_MUSIC
import java.util.Locale
import vex.sonance.app.db.entities.Song
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.ui.utils.resize
import vex.sonance.innertube.models.SongItem

/** Extracts [MediaMetadata] from the item's tag, or falls back to its Media3 metadata fields. */
val MediaItem.metadata: MediaMetadata?
  get() {
    (localConfiguration?.tag as? MediaMetadata)?.let {
      return it
    }

    val meta = mediaMetadata
    val titleStr = (meta.title ?: meta.displayTitle)?.toString()
    if (titleStr.isNullOrBlank() && mediaId.isBlank()) return null

    val artist =
      meta.artist
        ?.toString()
        ?.takeIf { it.isNotBlank() }
        ?.let { MediaMetadata.Artist(id = null, name = it) }

    return MediaMetadata(
      id = mediaId,
      title = titleStr.orEmpty(),
      artists = listOfNotNull(artist),
      duration = 0,
      thumbnailUrl = meta.artworkUri?.toString() ?: meta.extras?.getString("artwork_uri"),
    )
  }

/** Converts a local/library [Song] to a playable Media3 [MediaItem]. */
fun Song.toMediaItem(): MediaItem =
  buildMusicMediaItem(
    id = song.id,
    title = song.title,
    artistNames = artists.map { it.name },
    artworkUrl = song.thumbnailUrl,
    albumTitle = song.albumName,
    tag = toMediaMetadata(),
    extrasArtworkUrl = song.thumbnailUrl,
    includeArtworkExtra = true,
  )

/** Converts an InnerTube [SongItem] to a playable Media3 [MediaItem]. */
fun SongItem.toMediaItem(): MediaItem {
  val artworkUrl = thumbnail.resize(1200, 1200)
  return buildMusicMediaItem(
    id = id,
    title = title,
    artistNames = artists.map { it.name },
    artworkUrl = artworkUrl,
    albumTitle = album?.name,
    tag = toMediaMetadata(),
    extrasArtworkUrl = artworkUrl,
    includeArtworkExtra = true,
  )
}

/** Converts a [MediaMetadata] model to a playable Media3 [MediaItem]. */
fun MediaMetadata.toMediaItem(): MediaItem =
  buildMusicMediaItem(
    id = id,
    title = title,
    artistNames = artists.map { it.name },
    artworkUrl = thumbnailUrl,
    albumTitle = album?.title,
    tag = this,
    extrasArtworkUrl = thumbnailUrl,
    includeArtworkExtra = thumbnailUrl != null,
  )

private fun playbackSeedUri(mediaId: String): String {
  val scheme = mediaId.toUri().scheme?.lowercase(Locale.US)
  return when (scheme) {
    "content",
    "file",
    "android.resource",
    "http",
    "https" -> mediaId
    else -> "https://music.youtube.com/watch?v=${Uri.encode(mediaId)}"
  }
}

private fun buildMusicMediaItem(
  id: String,
  title: String,
  artistNames: List<String>,
  artworkUrl: String?,
  albumTitle: String?,
  tag: MediaMetadata,
  extrasArtworkUrl: String?,
  includeArtworkExtra: Boolean,
): MediaItem {
  val joinedArtists = artistNames.joinToString()
  val extras =
    Bundle().apply {
      if (includeArtworkExtra) {
        putString("artwork_uri", extrasArtworkUrl)
      }
    }

  return MediaItem.Builder()
    .setMediaId(id)
    .setUri(playbackSeedUri(id))
    .setCustomCacheKey(id)
    .setTag(tag)
    .setMediaMetadata(
      Media3Metadata.Builder()
        .setTitle(title)
        .setSubtitle(joinedArtists)
        .setArtist(joinedArtists)
        .setArtworkUri(artworkUrl?.toUri())
        .setAlbumTitle(albumTitle)
        .setAlbumArtist(artistNames.firstOrNull())
        .setDisplayTitle(title)
        .setMediaType(MEDIA_TYPE_MUSIC)
        .setIsBrowsable(false)
        .setIsPlayable(true)
        .setExtras(extras)
        .build()
    )
    .build()
}
