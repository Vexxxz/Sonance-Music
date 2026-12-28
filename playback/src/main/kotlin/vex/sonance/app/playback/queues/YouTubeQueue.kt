package vex.sonance.app.playback.queues

import androidx.media3.common.MediaItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.withContext
import vex.sonance.app.extensions.metadata
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.models.MediaMetadata
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.WatchEndpoint
import vex.sonance.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_PODCAST_EPISODE
import vex.sonance.innertube.pages.PodcastPage

/**
 * [Queue] backed by Spotify radio/related-artist curation (via [ExternalRadioRegistry]) resolved to
 * playable YouTube Music tracks for single-track/radio seeds, with automatic fallback to YouTube's
 * `next` watch endpoint for playlists, podcasts, or offline/unmatched tracks.
 */
class YouTubeQueue(
  private var endpoint: WatchEndpoint,
  override val preloadItem: MediaMetadata? = null,
) : Queue {
  private var continuation: String? = null
  private val maxRetries = 3
  private val isRadioQueue: Boolean
    get() = endpoint.playlistId?.startsWith("RD") != false

  private val pageFilter = RadioQueuePageFilter()

  /** Started from an episode: YouTube's radio mixes in music, which must not follow it. */
  private var isEpisodeRadio = false

  private var externalRadioActive = false
  private var externalRadioPage = 0
  private var externalHasMore = false
  private var externalSeedMetadata: MediaMetadata? = null
  private val externalQueuedIds = HashSet<String>()

  override suspend fun getInitialStatus(): Queue.Status =
    withContext(IO) {
      continuation = null
      externalRadioActive = false
      externalRadioPage = 0
      externalHasMore = false
      externalQueuedIds.clear()
      pageFilter.reset()

      val isAddon = endpoint.videoId?.startsWith("addon_") == true
      val originalAddonItem = if (isAddon) preloadItem else null

      if (shouldUseExternalRadio()) {
        loadExternalInitialStatus(originalAddonItem)?.let { return@withContext it }
      }

      if (isAddon) {
        resolveAddonEndpoint(preloadItem)
      } else if (endpoint.videoId != null && endpoint.playlistId == null) {
        endpoint = endpoint.copy(playlistId = "RDAMVM${endpoint.videoId}")
      }

      var lastException: Throwable? = null
      for (attempt in 0..maxRetries) {
        try {
          return@withContext fetchInitialStatusAttempt(isAddon, originalAddonItem)
        } catch (e: Exception) {
          if (e is CancellationException) throw e
          lastException = e
          if (attempt == 0 && endpoint.videoId != null && endpoint.playlistId == null) {
            endpoint =
              WatchEndpoint(videoId = endpoint.videoId, playlistId = "RDAMVM${endpoint.videoId}")
          }
        }
      }

      val fallbackItem = originalAddonItem ?: preloadItem
      if (fallbackItem != null) {
        buildFallbackStatus(fallbackItem, isAddon)?.let {
          return@withContext it
        }
      }

      throw lastException ?: Exception("Failed to get initial status")
    }

  override fun hasNextPage(): Boolean =
    if (externalRadioActive) externalHasMore else continuation != null

  override suspend fun nextPage(): List<MediaItem> =
    withContext(IO) {
      if (externalRadioActive) {
        val bridge = ExternalRadioRegistry.bridge
        if (bridge != null) {
          val pageResult =
            bridge.loadNextRadioPage(
              seed = externalSeedMetadata ?: preloadItem,
              videoId = endpoint.videoId,
              excludeIds = externalQueuedIds,
              page = externalRadioPage,
            )
          if (pageResult != null && pageResult.items.isNotEmpty()) {
            val fresh = pageResult.items.filter { externalQueuedIds.add(it.mediaId) }
            externalRadioPage++
            externalHasMore = pageResult.hasMore && fresh.isNotEmpty()
            if (fresh.isNotEmpty()) return@withContext fresh
          }
        }
        externalHasMore = false
        if (continuation == null && endpoint.videoId == null) return@withContext emptyList()
      }

      val visitedContinuations = mutableSetOf<String>()
      repeat(MAX_CONTINUATION_HOPS) {
        val pageContinuation = continuation ?: return@withContext emptyList()
        if (!visitedContinuations.add(pageContinuation)) {
          continuation = null
          return@withContext emptyList()
        }
        val items = fetchNextPageWithRetries(pageContinuation)
        if (items.isNotEmpty()) return@withContext items
      }
      emptyList()
    }

  private fun shouldUseExternalRadio(): Boolean {
    if (ExternalRadioRegistry.bridge == null) return false
    val playlistId = endpoint.playlistId
    val isRadioSeed = playlistId == null || playlistId.startsWith("RD")
    if (!isRadioSeed) return false
    val meta = preloadItem
    if (meta != null) {
      if (meta.musicVideoType == MUSIC_VIDEO_TYPE_PODCAST_EPISODE) return false
      if (meta.artists.any { PodcastPage.isShowBrowseId(it.id) }) return false
    }
    return true
  }

  private suspend fun loadExternalInitialStatus(originalAddonItem: MediaMetadata?): Queue.Status? {
    val bridge = ExternalRadioRegistry.bridge ?: return null
    val initialExclude = setOfNotNull(endpoint.videoId, preloadItem?.id)
    val result =
      bridge.loadInitialRadio(
        seed = preloadItem,
        videoId = endpoint.videoId,
        excludeIds = initialExclude,
      ) ?: return null
    if (result.items.isEmpty()) return null

    val seedMediaItem = (originalAddonItem ?: preloadItem)?.toMediaItem() ?: result.seedItem
    val itemsList = buildList {
      seedMediaItem?.let(::add)
      result.items.forEach { item ->
        if (item.mediaId != seedMediaItem?.mediaId) add(item)
      }
    }.distinctBy { it.mediaId }

    if (itemsList.isEmpty()) return null

    externalRadioActive = true
    externalRadioPage = 1
    externalHasMore = result.hasMore
    externalSeedMetadata = preloadItem ?: seedMediaItem?.metadata ?: result.seedItem?.metadata
    externalQueuedIds.addAll(itemsList.map { it.mediaId })

    return Queue.Status(
      title = result.title ?: preloadItem?.title,
      items = itemsList,
      mediaItemIndex = 0,
    )
  }

  private suspend fun resolveAddonEndpoint(addonItem: MediaMetadata?) {
    try {
      val artistName =
        addonItem?.artists?.firstOrNull()?.name?.replace(" - Topic", "")?.trim().orEmpty()
      val titleName = addonItem?.title?.trim().orEmpty()
      val cleanTitle = titleName.replace(ADDON_NOISE_REGEX, "").trim()
      val query = "$cleanTitle $artistName".trim()
      if (query.isBlank()) return

      val ytTrack = searchSongs(query).firstOrNull() ?: return
      endpoint = WatchEndpoint(videoId = ytTrack.id, playlistId = "RDAMVM${ytTrack.id}")
    } catch (e: Exception) {
      if (e is CancellationException) throw e
    }
  }

  private suspend fun fetchInitialStatusAttempt(
    isAddon: Boolean,
    originalAddonItem: MediaMetadata?,
  ): Queue.Status {
    val nextResult = YouTube.next(endpoint, continuation).getOrThrow()
    endpoint = nextResult.endpoint
    continuation = nextResult.continuation

    val currentItem = nextResult.items.getOrNull(nextResult.currentIndex ?: 0)
    val currentSongId = currentItem?.id
    isEpisodeRadio = currentItem?.isPodcastEpisode == true

    // Its show is known: the service queues the show's next episode instead of a radio.
    if (isEpisodeRadio && preloadItem?.artists?.any { PodcastPage.isShowBrowseId(it.id) } == true) {
      continuation = null
      return Queue.Status(
        title = nextResult.title,
        items = listOf(preloadItem.toMediaItem()),
        mediaItemIndex = 0,
      )
    }

    val songs = filterQueueItems(nextResult.items)
    val itemsList = songs.map { it.toMediaItem() }.toMutableList()
    if (isAddon && originalAddonItem != null) {
      val addonMediaItem = originalAddonItem.toMediaItem()
      if (itemsList.isNotEmpty()) {
        itemsList[0] = addonMediaItem
      } else {
        itemsList.add(addonMediaItem)
      }
    }

    val mediaItemIndex =
      if (isAddon) 0 else songs.indexOfFirst { it.id == currentSongId }.coerceAtLeast(0)

    return Queue.Status(
      title = nextResult.title,
      items = itemsList,
      mediaItemIndex = mediaItemIndex,
    )
  }

  private suspend fun buildFallbackStatus(
    fallbackItem: MediaMetadata,
    isAddon: Boolean,
  ): Queue.Status? {
    val fallbackItems = mutableListOf(fallbackItem.toMediaItem())
    try {
      val artistName = fallbackItem.artists.firstOrNull()?.name.orEmpty()
      val query = artistName.ifBlank { fallbackItem.title }
      val songs = searchSongs(query)
      songs
        .filter { it.title != fallbackItem.title && it.id != fallbackItem.id }
        .mapTo(fallbackItems) { it.toMediaItem() }
    } catch (e: Exception) {
      if (e is CancellationException) throw e
    }

    if (fallbackItems.size <= 1 && !isAddon) return null
    return Queue.Status(
      title = fallbackItem.title,
      items = fallbackItems,
      mediaItemIndex = 0,
    )
  }

  private suspend fun fetchNextPageWithRetries(pageContinuation: String): List<MediaItem> {
    for (attempt in 0..maxRetries) {
      try {
        val nextResult = YouTube.next(endpoint, pageContinuation).getOrThrow()
        endpoint = nextResult.endpoint
        continuation = nextResult.continuation?.takeUnless { it == pageContinuation }
        return filterQueueItems(nextResult.items).map { it.toMediaItem() }
      } catch (e: Exception) {
        if (e is CancellationException) throw e
        if (attempt == maxRetries) throw e
      }
    }
    return emptyList()
  }

  private fun filterQueueItems(items: List<SongItem>): List<SongItem> {
    val deduped = if (isRadioQueue) pageFilter.filter(items) else items
    return if (isEpisodeRadio) deduped.filter { it.isPodcastEpisode } else deduped
  }

  private suspend fun searchSongs(query: String): List<SongItem> {
    val searchResult =
      YouTube.search(query, YouTube.SearchFilter.FILTER_SONG).getOrNull()
        ?: YouTube.search(query, YouTube.SearchFilter.FILTER_VIDEO).getOrNull()
    return searchResult?.items?.filterIsInstance<SongItem>().orEmpty()
  }

  companion object {
    private const val MAX_CONTINUATION_HOPS = 5
    private val ADDON_NOISE_REGEX =
      Regex("""(?i)\(feat\..*?\)|\(with.*?\)|\[.*?\]|\(official.*?\)""")

    fun radio(song: MediaMetadata): YouTubeQueue {
      val playlistId = if (song.id.startsWith("addon_")) null else "RDAMVM${song.id}"
      val endpoint =
        WatchEndpoint(
          videoId = song.id,
          playlistId = playlistId,
        )
      return YouTubeQueue(endpoint, song)
    }
  }
}
