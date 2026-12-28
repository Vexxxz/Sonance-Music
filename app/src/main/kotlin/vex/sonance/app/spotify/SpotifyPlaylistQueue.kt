/*
 * Sonance (2026)
 * Built with pride by Vexxxz
 */

package vex.sonance.app.spotify

import androidx.media3.common.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.queues.Queue
import vex.sonance.app.spotify.models.SpotifyTrack

/**
 * Dedicated queue for Spotify playlists and Liked Songs. Resolves a fast window of Spotify tracks
 * around [startIndex] into playable media items with per-track error isolation, and streams
 * remaining tracks progressively via [nextPage].
 */
class SpotifyPlaylistQueue(
  private val title: String?,
  private val tracks: List<SpotifyTrack>,
  private val startIndex: Int,
  private val resolver: SpotifyPlaybackResolver,
  override val preloadItem: MediaMetadata? = null,
) : Queue {

  private var pendingTracks: MutableList<SpotifyTrack> = mutableListOf()

  override suspend fun getInitialStatus(): Queue.Status =
    withContext(Dispatchers.IO) {
      if (tracks.isEmpty()) {
        return@withContext Queue.Status(
          title = title,
          items = preloadItem?.let { listOf(it.toMediaItem()) } ?: emptyList(),
          mediaItemIndex = 0,
        )
      }

      val safeStartIndex = startIndex.coerceIn(0, tracks.size - 1)
      val from = (safeStartIndex - WINDOW_BEFORE).coerceAtLeast(0)
      val to = (safeStartIndex + WINDOW_AFTER + 1).coerceAtMost(tracks.size)

      val initialTracks = tracks.subList(from, to)
      val initialItems =
        resolveTracksToMediaItems(
          trackList = initialTracks,
          startIndexOffset = from,
          safeStartIndex = safeStartIndex,
        )

      pendingTracks =
        if (to < tracks.size) tracks.subList(to, tracks.size).toMutableList() else mutableListOf()

      val selectedTrack = tracks[safeStartIndex]
      val selectedIndexInQueue =
        initialItems
          .indexOfFirst {
            (preloadItem != null && it.mediaId == preloadItem.id) ||
              it.mediaMetadata.title?.toString().equals(selectedTrack.name, ignoreCase = true)
          }
          .takeIf { it >= 0 }
          ?: (safeStartIndex - from).coerceIn(0, (initialItems.size - 1).coerceAtLeast(0))

      Queue.Status(
        title = title,
        items = initialItems,
        mediaItemIndex = selectedIndexInQueue,
      )
    }

  override fun hasNextPage(): Boolean = pendingTracks.isNotEmpty()

  fun hasPendingSongs(): Boolean = pendingTracks.isNotEmpty()

  override suspend fun nextPage(): List<MediaItem> =
    withContext(Dispatchers.IO) {
      if (pendingTracks.isEmpty()) return@withContext emptyList()

      val count = minOf(PAGE_SIZE, pendingTracks.size)
      val chunk = pendingTracks.take(count)
      pendingTracks = pendingTracks.drop(count).toMutableList()

      resolveTracksToMediaItems(chunk)
    }

  private suspend fun resolveTracksToMediaItems(
    trackList: List<SpotifyTrack>,
    startIndexOffset: Int = 0,
    safeStartIndex: Int = -1,
  ): List<MediaItem> = coroutineScope {
    val semaphore = Semaphore(MAX_CONCURRENT_RESOLUTIONS)
    trackList
      .mapIndexed { index, track ->
        async {
          val absoluteIndex = startIndexOffset + index
          if (preloadItem != null && absoluteIndex == safeStartIndex) {
            preloadItem.toMediaItem()
          } else {
            semaphore.withPermit {
              runCatching {
                resolver.resolveTrack(track)?.toMediaMetadata()?.toMediaItem()
              }.getOrNull()
            }
          }
        }
      }
      .awaitAll()
      .filterNotNull()
  }

  companion object {
    private const val WINDOW_BEFORE = 4
    private const val WINDOW_AFTER = 12
    private const val PAGE_SIZE = 15
    private const val MAX_CONCURRENT_RESOLUTIONS = 6
  }
}
