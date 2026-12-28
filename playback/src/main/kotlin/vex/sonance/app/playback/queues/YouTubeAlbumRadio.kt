package vex.sonance.app.playback.queues

import androidx.media3.common.MediaItem
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.withContext
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.WatchEndpoint

/** Queue backed by a YouTube album playlist that loads Spotify or YouTube radio continuations after album tracks. */
class YouTubeAlbumRadio(private var playlistId: String) : Queue {
  override val preloadItem: MediaMetadata? = null

  private val endpoint: WatchEndpoint
    get() = WatchEndpoint(playlistId = playlistId)

  private var albumSongCount = 0
  private var continuation: String? = null
  private var firstTimeLoaded: Boolean = false
  private var albumSeed: MediaMetadata? = null
  private val externalContinuation = ExternalRadioContinuation()

  override suspend fun getInitialStatus(): Queue.Status =
    withContext(IO) {
      val albumSongs = YouTube.albumSongs(playlistId).getOrThrow()
      albumSongCount = albumSongs.size
      albumSeed = albumSongs.lastOrNull()?.toMediaMetadata()
      externalContinuation.seedSeenIds(albumSongs.map { it.id })
      Queue.Status(
        title = albumSongs.first().album?.name.orEmpty(),
        items = albumSongs.map { it.toMediaItem() },
        mediaItemIndex = 0,
      )
    }

  override fun hasNextPage(): Boolean =
    if (externalContinuation.isActive) externalContinuation.hasMore
    else !firstTimeLoaded || continuation != null

  override suspend fun nextPage(): List<MediaItem> =
    withContext(IO) {
      externalContinuation.fetchNext(albumSeed)?.let { fresh ->
        firstTimeLoaded = true
        return@withContext fresh
      }

      val nextResult = YouTube.next(endpoint, continuation).getOrThrow()
      continuation = nextResult.continuation
      val items =
        if (!firstTimeLoaded) {
          firstTimeLoaded = true
          nextResult.items.subList(albumSongCount, nextResult.items.size)
        } else {
          nextResult.items
        }
      items.map { it.toMediaItem() }
    }
}
