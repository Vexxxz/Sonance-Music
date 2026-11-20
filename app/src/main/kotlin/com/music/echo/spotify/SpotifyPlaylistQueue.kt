/*
 * Sonance (2026)
 * Built with pride by Vexxxz
 */

package com.music.echo.spotify

import androidx.media3.common.MediaItem
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.queues.Queue
import echo.music.iad1tya.spotify.models.SpotifyTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/**
 * Dedicated queue for Spotify playlists and Liked Songs.
 * Resolves Spotify tracks dynamically into playable media items without
 * delegating to YouTube Radio (automix), ensuring that only tracks from the
 * user's Spotify playlist are played, shuffled, and repeated.
 */
class SpotifyPlaylistQueue(
  private val title: String?,
  private val tracks: List<SpotifyTrack>,
  private val startIndex: Int,
  private val resolver: SpotifyPlaybackResolver,
  override val preloadItem: MediaMetadata? = null,
) : Queue {

  private var pendingTracks: MutableList<SpotifyTrack> = mutableListOf()

  override suspend fun getInitialStatus(): Queue.Status = withContext(Dispatchers.IO) {
    if (tracks.isEmpty()) {
      return@withContext Queue.Status(
        title = title,
        items = preloadItem?.let { listOf(it.toMediaItem()) } ?: emptyList(),
        mediaItemIndex = 0,
      )
    }

    val safeStartIndex = startIndex.coerceIn(0, tracks.size - 1)
    val from = (safeStartIndex - WINDOW_BEFORE).coerceAtLeast(0)
    val to = (safeStartIndex + WINDOW_AFTER).coerceAtMost(tracks.size)

    val windowTracks = tracks.subList(from, to)
    val initialItems = resolveTracksToMediaItems(windowTracks)

    // Store remaining tracks to be loaded progressively by nextPage()
    val remainingAfter = tracks.subList(to, tracks.size)
    val remainingBefore = tracks.subList(0, from)
    pendingTracks = (remainingAfter + remainingBefore).toMutableList()

    // Determine the mediaItemIndex of the current track
    val selectedTrack = tracks[safeStartIndex]
    val selectedIndexInWindow = initialItems.indexOfFirst {
      it.mediaId == preloadItem?.id ||
        it.mediaMetadata.title?.toString().equals(selectedTrack.name, ignoreCase = true)
    }.takeIf { it >= 0 } ?: (safeStartIndex - from).coerceIn(0, (initialItems.size - 1).coerceAtLeast(0))

    Queue.Status(
      title = title,
      items = initialItems,
      mediaItemIndex = selectedIndexInWindow,
    )
  }

  override fun hasNextPage(): Boolean = pendingTracks.isNotEmpty()

  fun hasPendingSongs(): Boolean = pendingTracks.isNotEmpty()

  override suspend fun nextPage(): List<MediaItem> = withContext(Dispatchers.IO) {
    if (pendingTracks.isEmpty()) return@withContext emptyList()

    val count = minOf(PAGE_SIZE, pendingTracks.size)
    val chunk = pendingTracks.take(count)
    pendingTracks = pendingTracks.drop(count).toMutableList()

    resolveTracksToMediaItems(chunk)
  }

  private suspend fun resolveTracksToMediaItems(trackList: List<SpotifyTrack>): List<MediaItem> =
    coroutineScope {
      trackList
        .map { track ->
          async {
            val resolved = resolver.resolveTrack(track)
            resolved?.toMediaMetadata()?.toMediaItem()
          }
        }
        .awaitAll()
        .filterNotNull()
    }

  companion object {
    private const val WINDOW_BEFORE = 3
    private const val WINDOW_AFTER = 8
    private const val PAGE_SIZE = 10
  }
}
