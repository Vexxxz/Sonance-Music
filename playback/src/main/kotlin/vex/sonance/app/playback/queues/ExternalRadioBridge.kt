package vex.sonance.app.playback.queues

import androidx.media3.common.MediaItem
import vex.sonance.app.models.MediaMetadata

/** Page of externally curated radio tracks resolved into playable media items. */
data class ExternalRadioResult(
  val title: String? = null,
  val seedItem: MediaItem? = null,
  val items: List<MediaItem>,
  val hasMore: Boolean = false,
)

/**
 * Bridge registered by the app module so playback queues in `:playback` can source Up-Next/radio
 * curation from Spotify while still resolving playable audio streams via YouTube Music.
 */
interface ExternalRadioBridge {
  suspend fun loadInitialRadio(
    seed: MediaMetadata?,
    videoId: String?,
    excludeIds: Set<String>,
    limit: Int = 14,
  ): ExternalRadioResult?

  suspend fun loadNextRadioPage(
    seed: MediaMetadata?,
    videoId: String?,
    excludeIds: Set<String>,
    page: Int,
    limit: Int = 12,
  ): ExternalRadioResult?
}

/** Process-wide registry connecting `:playback` queues to the `:app` Spotify queue engine. */
object ExternalRadioRegistry {
  @Volatile var bridge: ExternalRadioBridge? = null
}

/** Shared pagination helper for album/mix queues transitioning into Spotify radio continuations. */
internal class ExternalRadioContinuation {
  var isActive: Boolean = false
    private set

  var hasMore: Boolean = false
    private set

  private var page: Int = 0
  private val seenIds = HashSet<String>()

  fun seedSeenIds(ids: Collection<String>) {
    seenIds.clear()
    seenIds.addAll(ids)
    page = 0
    isActive = false
    hasMore = false
  }

  suspend fun fetchNext(seed: MediaMetadata?): List<MediaItem>? {
    val bridge = ExternalRadioRegistry.bridge ?: return null
    val resolvedSeed = seed ?: return null
    val result =
      if (page == 0) {
        bridge.loadInitialRadio(seed = resolvedSeed, videoId = resolvedSeed.id, excludeIds = seenIds)
      } else {
        bridge.loadNextRadioPage(
          seed = resolvedSeed,
          videoId = resolvedSeed.id,
          excludeIds = seenIds,
          page = page,
        )
      }
    if (result != null && result.items.isNotEmpty()) {
      val fresh = result.items.filter { seenIds.add(it.mediaId) }
      if (fresh.isNotEmpty()) {
        isActive = true
        page++
        hasMore = result.hasMore
        return fresh
      }
    }
    isActive = false
    hasMore = false
    return null
  }
}
