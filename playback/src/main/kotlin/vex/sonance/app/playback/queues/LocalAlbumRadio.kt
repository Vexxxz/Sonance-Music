package vex.sonance.app.playback.queues

import androidx.media3.common.MediaItem
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.withContext
import vex.sonance.app.db.entities.AlbumWithSongs
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.WatchEndpoint

/** Queue backed by a local library album that continues into Spotify or YouTube radio pages. */
class LocalAlbumRadio(
  private val albumWithSongs: AlbumWithSongs,
  private val startIndex: Int = 0,
) : Queue {
  override val preloadItem: MediaMetadata? = null

  private lateinit var playlistId: String
  private val endpoint: WatchEndpoint
    get() = WatchEndpoint(playlistId = playlistId)

  private var continuation: String? = null
  private var firstTimeLoaded: Boolean = false
  private val albumSeed: MediaMetadata? = albumWithSongs.songs.lastOrNull()?.toMediaMetadata()
  private val externalContinuation =
    ExternalRadioContinuation().apply { seedSeenIds(albumWithSongs.songs.map { it.id }) }

  override suspend fun getInitialStatus(): Queue.Status =
    withContext(IO) {
      Queue.Status(
        title = albumWithSongs.album.title,
        items = albumWithSongs.songs.map { it.toMediaItem() },
        mediaItemIndex = startIndex,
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

      val isInitialFetch = !firstTimeLoaded
      if (isInitialFetch) {
        playlistId = YouTube.album(albumWithSongs.album.id).getOrThrow().album.playlistId
      }

      val nextResult = YouTube.next(endpoint, continuation).getOrThrow()
      continuation = nextResult.continuation
      firstTimeLoaded = true

      val items =
        if (isInitialFetch) {
          nextResult.items.subList(albumWithSongs.songs.size, nextResult.items.size)
        } else {
          nextResult.items
        }
      items.map { it.toMediaItem() }
    }
}
