package vex.sonance.app.playback.queues

import androidx.media3.common.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.models.MediaMetadata
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.WatchEndpoint

/**
 * Generates a one-shot recommendation mix seeded by songs in [playlistId], preferring local
 * related-song edges and falling back to YouTube recommendations when none exist locally.
 */
class LocalMixQueue(
  private val database: MusicDatabase,
  private val playlistId: String,
  private val maxMixSize: Int = 500,
) : Queue {
  override val preloadItem: MediaMetadata? = null

  override suspend fun getInitialStatus(): Queue.Status =
    withContext(Dispatchers.IO) {
      val playlistSongIds = database.playlistSongs(playlistId).first().map { it.map.songId }

      val localMix =
        playlistSongIds
          .flatMap { songId -> database.relatedSongs(songId) }
          .filter { song -> song.id !in playlistSongIds }
          .distinctBy { it.id }
          .take(maxMixSize)

      if (localMix.isNotEmpty()) {
        return@withContext Queue.Status(
          title = MIX_TITLE,
          items = localMix.map { it.toMediaItem() },
          mediaItemIndex = 0,
        )
      }

      val seedSongId =
        playlistSongIds.firstOrNull()
          ?: return@withContext Queue.Status(
            title = MIX_TITLE,
            items = emptyList(),
            mediaItemIndex = 0,
          )

      Queue.Status(
        title = MIX_TITLE,
        items = fetchOnlineMix(seedSongId, playlistSongIds),
        mediaItemIndex = 0,
      )
    }

  override fun hasNextPage(): Boolean = false

  override suspend fun nextPage(): List<MediaItem> = emptyList()

  private suspend fun fetchOnlineMix(
    seedSongId: String,
    excludedIds: List<String>,
  ): List<MediaItem> {
    val externalItems =
      ExternalRadioRegistry.bridge
        ?.loadInitialRadio(
          seed = null,
          videoId = seedSongId,
          excludeIds = excludedIds.toSet() + seedSongId,
          limit = minOf(maxMixSize, 25),
        )
        ?.items
        ?.filter { it.mediaId !in excludedIds }
        .orEmpty()
    if (externalItems.isNotEmpty()) {
      return externalItems.distinctBy { it.mediaId }.take(maxMixSize)
    }

    val nextResult = YouTube.next(WatchEndpoint(videoId = seedSongId)).getOrNull()
    val fromNext =
      nextResult?.items?.map { it.toMediaItem() }?.filter { it.mediaId !in excludedIds }.orEmpty()

    val fromRelated =
      nextResult
        ?.relatedEndpoint
        ?.let { endpoint ->
          YouTube.related(endpoint)
            .getOrNull()
            ?.songs
            ?.map { it.toMediaItem() }
            ?.filter { it.mediaId !in excludedIds }
        }
        .orEmpty()

    return (fromNext + fromRelated).distinctBy { it.mediaId }.take(maxMixSize)
  }

  private companion object {
    const val MIX_TITLE = "Mix from Playlist"
  }
}
