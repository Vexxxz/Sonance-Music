package vex.sonance.app.playback.queues

import androidx.media3.common.MediaItem
import vex.sonance.app.extensions.metadata
import vex.sonance.app.models.MediaMetadata
import vex.sonance.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_PODCAST_EPISODE

/**
 * Abstraction for paginated playback queues that provide initial items and optional radio pages.
 */
interface Queue {
  val preloadItem: MediaMetadata?

  suspend fun getInitialStatus(): Status

  fun hasNextPage(): Boolean

  suspend fun nextPage(): List<MediaItem>

  data class Status(
    val title: String?,
    val items: List<MediaItem>,
    val mediaItemIndex: Int,
    val position: Long = 0L,
  ) {
    fun filterExplicit(enabled: Boolean = true): Status {
      if (!enabled) return this
      val currentMediaId = items.getOrNull(mediaItemIndex)?.mediaId
      return withFilteredItems(items.filterExplicit(true, keepMediaId = currentMediaId))
    }

    fun filterVideoSongs(disableVideos: Boolean = false): Status {
      if (!disableVideos) return this
      val currentMediaId = items.getOrNull(mediaItemIndex)?.mediaId
      return withFilteredItems(items.filterVideoSongs(true, keepMediaId = currentMediaId))
    }

    /**
     * Re-points [mediaItemIndex] at the item it originally selected (matched by mediaId) after
     * [newItems] has had entries removed, instead of leaving it as a raw position into a
     * now-shorter list — which would silently select and play a different song than the one the
     * user tapped.
     *
     * Matches by occurrence rather than the first same-mediaId hit, so a queue with the same song
     * listed more than once still re-points at the exact occurrence that was selected instead of
     * always snapping to the first one.
     */
    private fun withFilteredItems(newItems: List<MediaItem>): Status {
      val mappedIndex = findMappedIndex(newItems)
      val resolvedIndex =
        if (mappedIndex >= 0) {
          mappedIndex
        } else {
          mediaItemIndex.coerceIn(0, (newItems.size - 1).coerceAtLeast(0))
        }
      return copy(items = newItems, mediaItemIndex = resolvedIndex)
    }

    private fun findMappedIndex(newItems: List<MediaItem>): Int {
      val currentItem = items.getOrNull(mediaItemIndex) ?: return -1
      val occurrence =
        items.take(mediaItemIndex + 1).count { it.mediaId == currentItem.mediaId } - 1
      return newItems
        .withIndex()
        .filter { (_, item) -> item.mediaId == currentItem.mediaId }
        .getOrNull(occurrence)
        ?.index ?: -1
    }
  }
}

fun List<MediaItem>.filterExplicit(enabled: Boolean = true, keepMediaId: String? = null) =
  if (enabled) {
    filterNot { it.mediaId != keepMediaId && it.metadata?.explicit == true }
  } else {
    this
  }

fun List<MediaItem>.filterVideoSongs(disableVideos: Boolean = false, keepMediaId: String? = null) =
  if (disableVideos) {
    // Podcast episodes are video-typed but are audio content, so keep them.
    filterNot {
      it.mediaId != keepMediaId &&
        it.metadata?.isVideoSong == true &&
        it.metadata?.musicVideoType != MUSIC_VIDEO_TYPE_PODCAST_EPISODE
    }
  } else {
    this
  }
