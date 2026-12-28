package vex.sonance.app.playback

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaConstants
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import vex.sonance.app.R
import vex.sonance.app.constants.HideExplicitKey
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.spotify.Spotify
import vex.sonance.app.spotify.SpotifyCuratedShelf
import vex.sonance.app.spotify.SpotifyEditorial
import vex.sonance.app.spotify.SpotifyMapper
import vex.sonance.app.spotify.SpotifyPlaybackResolver
import vex.sonance.app.spotify.models.SpotifyShow
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get
import vex.sonance.app.utils.reportException
import vex.sonance.innertube.models.SongItem

/**
 * Manages cached Spotify editorial shelves, playlist track resolution, and podcast show/episode
 * recommendations surfaced in the Android Auto browse tree.
 */
@androidx.annotation.OptIn(UnstableApi::class)
internal class MediaLibrarySpotifyRepository(
  private val context: Context,
  private val scope: CoroutineScope,
  private val database: MusicDatabase,
  private val spotifyPlaybackResolver: SpotifyPlaybackResolver,
  private val items: MediaLibraryItemFactory,
  private val onHomeChanged: (List<SpotifyCuratedShelf>) -> Unit,
  private val onPodcastChanged: () -> Unit,
) {
  @Volatile
  var cachedShelves: List<SpotifyCuratedShelf> = SpotifyEditorial.defaultShelves
    private set

  @Volatile private var shelvesRefreshedAtMs = 0L
  private val shelvesRefreshing = AtomicBoolean(false)
  private val playlistSongCache = ConcurrentHashMap<String, Pair<Long, List<SongItem>>>()
  private val showEpisodeCache =
    ConcurrentHashMap<String, Triple<SpotifyShow, Long, List<SongItem>>>()

  @Volatile
  var cachedPodcastShows: List<SpotifyShow> = emptyList()
    private set

  @Volatile
  var cachedPodcastEpisodes: List<SongItem> = emptyList()
    private set

  @Volatile private var podcastRecsAtMs = 0L
  private val podcastRecsRetrying = AtomicBoolean(false)

  fun editorialShelves(): List<SpotifyCuratedShelf> {
    val now = SystemClock.elapsedRealtime()
    if (shelvesRefreshedAtMs == 0L || now - shelvesRefreshedAtMs >= HOME_CACHE_TTL_MS) {
      refreshShelvesInBackground()
    }
    return cachedShelves
  }

  fun prefetchHome() {
    refreshShelvesInBackground()
    val leadPlaylistId = cachedShelves.firstOrNull()?.playlists?.firstOrNull()?.id ?: return
    scope.launch(Dispatchers.IO) { playlistSongs(leadPlaylistId) }
  }

  suspend fun homeShelves(): List<MediaItem> =
    try {
      editorialShelves().flatMap { shelf ->
        shelf.playlists.map { playlist ->
          with(items) { playlist.toBrowsableMediaItem().withGroupTitle(shelf.title) }
        }
      }
    } catch (e: Exception) {
      reportException(e)
      emptyList()
    }

  suspend fun homeSections(): List<MediaItem> =
    editorialShelves().mapNotNull { shelf ->
      val firstPlaylist = shelf.playlists.firstOrNull() ?: return@mapNotNull null
      items.browsableMediaItem(
        "${MusicService.HOME_SECTION}/${homeSectionKey(shelf)}",
        shelf.title,
        "${shelf.playlists.size} playlists",
        firstPlaylist.coverUrl.toUri(),
        MediaMetadata.MEDIA_TYPE_FOLDER_MIXED,
        singleItemStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
      )
    }

  suspend fun homeSectionSongs(sectionId: String): List<MediaItem> {
    if (sectionId == SUGGESTED_SECTION_ID) return suggestedHomeSongs()
    val shelf =
      editorialShelves().firstOrNull { homeSectionKey(it) == sectionId } ?: return emptyList()
    return shelf.playlists.map { with(items) { it.toBrowsableMediaItem() } }
  }

  suspend fun suggestedHomeSongs(): List<MediaItem> =
    try {
      val leadPlaylistId = editorialShelves().firstOrNull()?.playlists?.firstOrNull()?.id
      val songs = leadPlaylistId?.let { playlistSongs(it) }.orEmpty()
      val sectionPath = "${MusicService.HOME_SECTION}/$SUGGESTED_SECTION_ID"
      if (songs.isNotEmpty()) {
        listOf(items.shuffleMediaItem(MusicService.HOME)) +
          songs.map { with(items) { it.toLibraryMediaItem(sectionPath) } }
      } else {
        val localSongs = database.songsByCreateDateAsc().first().take(50)
        if (localSongs.isEmpty()) emptyList()
        else {
          listOf(items.shuffleMediaItem(MusicService.HOME)) +
            localSongs.map { with(items) { it.toLibraryMediaItem(sectionPath) } }
        }
      }
    } catch (e: Exception) {
      reportException(e)
      emptyList()
    }

  suspend fun playlistSongs(playlistId: String): List<SongItem> {
    val now = SystemClock.elapsedRealtime()
    playlistSongCache[playlistId]?.let { (cachedAt, cached) ->
      if (now - cachedAt < SPOTIFY_CACHE_TTL_MS && cached.isNotEmpty()) return cached
    }
    return try {
      val hideExplicit = context.dataStore.get(HideExplicitKey, false)
      val result = withSpotifyAuthRetry {
        Spotify.playlistTracks(playlistId = playlistId, limit = 25, offset = 0)
      }
      val tracks = result.getOrNull()?.items?.mapNotNull { it.track }.orEmpty()
      if (tracks.isEmpty()) return emptyList()

      val resolved =
        withTimeoutOrNull(SPOTIFY_RESOLVE_TIMEOUT_MS) {
            spotifyPlaybackResolver.resolveAndFilter(tracks, hideExplicit)
          }
          .orEmpty()
      if (resolved.isNotEmpty()) {
        persistResolvedItems(resolved)
        playlistSongCache[playlistId] = now to resolved
      }
      resolved
    } catch (e: Exception) {
      reportException(e)
      emptyList()
    }
  }

  suspend fun showEpisodes(showId: String): List<SongItem> {
    val now = SystemClock.elapsedRealtime()
    showEpisodeCache[showId]?.let { (_, cachedAt, cached) ->
      if (now - cachedAt < SPOTIFY_CACHE_TTL_MS && cached.isNotEmpty()) return cached
    }
    return try {
      val hideExplicit = context.dataStore.get(HideExplicitKey, false)
      val (show, rawEpisodes) = Spotify.showEpisodes(showId).getOrNull() ?: return emptyList()
      val resolved =
        withTimeoutOrNull(SPOTIFY_RESOLVE_TIMEOUT_MS) {
            spotifyPlaybackResolver.resolveEpisodes(rawEpisodes.take(12), hideExplicit)
          }
          .orEmpty()
      if (resolved.isNotEmpty()) {
        persistResolvedItems(resolved)
        showEpisodeCache[showId] = Triple(show, now, resolved)
      }
      resolved
    } catch (e: Exception) {
      reportException(e)
      emptyList()
    }
  }

  suspend fun ensurePodcastRecommendations() {
    val now = SystemClock.elapsedRealtime()
    if (
      (cachedPodcastShows.isNotEmpty() || cachedPodcastEpisodes.isNotEmpty()) &&
        now - podcastRecsAtMs < PODCAST_RECOMMENDATIONS_TTL_MS
    ) {
      return
    }
    try {
      val hideExplicit = context.dataStore.get(HideExplicitKey, false)
      val searchResult =
        withSpotifyAuthRetry { Spotify.podcastRecommendations() }.getOrNull() ?: return
      val shows = searchResult.shows?.items.orEmpty().filter { it.name.isNotBlank() }
      val rawEpisodes = searchResult.episodes?.items.orEmpty().take(HOME_SHELF_PREVIEW_SIZE)
      val resolvedEpisodes =
        withTimeoutOrNull(SPOTIFY_RESOLVE_TIMEOUT_MS) {
            spotifyPlaybackResolver.resolveEpisodes(rawEpisodes, hideExplicit)
          }
          .orEmpty()
      if (resolvedEpisodes.isNotEmpty()) {
        persistResolvedItems(resolvedEpisodes)
      }
      if (shows.isNotEmpty()) cachedPodcastShows = shows
      if (resolvedEpisodes.isNotEmpty()) cachedPodcastEpisodes = resolvedEpisodes
      if (shows.isNotEmpty() || resolvedEpisodes.isNotEmpty()) {
        podcastRecsAtMs = now
      }
    } catch (e: Exception) {
      reportException(e)
    }
  }

  fun retryPodcastRecommendations() {
    if (!podcastRecsRetrying.compareAndSet(false, true)) return
    scope.launch(Dispatchers.IO) {
      try {
        repeat(PODCAST_RECOMMENDATIONS_RETRIES) {
          delay(PODCAST_RECOMMENDATIONS_RETRY_MS)
          ensurePodcastRecommendations()
          if (cachedPodcastShows.isNotEmpty() || cachedPodcastEpisodes.isNotEmpty()) {
            onPodcastChanged()
            return@launch
          }
        }
      } finally {
        podcastRecsRetrying.set(false)
      }
    }
  }

  fun playlistMediaItem(playlistId: String): MediaItem =
    cachedShelves
      .flatMap { it.playlists }
      .firstOrNull { it.id == playlistId }
      ?.let { with(items) { it.toBrowsableMediaItem() } }
      ?: items.browsableMediaItem(
        "${MusicService.SPOTIFY_PLAYLIST}/$playlistId",
        playlistId,
        "Spotify",
        null,
        MediaMetadata.MEDIA_TYPE_PLAYLIST,
        singleItemStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
      )

  fun showMediaItem(showId: String): MediaItem =
    showEpisodeCache[showId]?.first?.let { with(items) { it.toBrowsableMediaItem() } }
      ?: cachedPodcastShows
        .firstOrNull { it.id == showId }
        ?.let {
          with(items) { it.toBrowsableMediaItem() }
        }
      ?: items.browsableMediaItem(
        "${MusicService.SPOTIFY_SHOW}/$showId",
        showId,
        context.getString(R.string.podcast),
        null,
        MediaMetadata.MEDIA_TYPE_PODCAST,
        singleItemStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
      )

  fun homeSectionKey(shelf: SpotifyCuratedShelf): String = Uri.encode(shelf.title.trim())

  private fun refreshShelvesInBackground() {
    if (!shelvesRefreshing.compareAndSet(false, true)) return
    scope.launch(Dispatchers.IO) {
      try {
        refreshShelves()
      } finally {
        shelvesRefreshing.set(false)
      }
    }
  }

  private suspend fun refreshShelves() {
    val currentShelves = cachedShelves
    val semaphore = Semaphore(4)
    val results = coroutineScope {
      currentShelves
        .flatMap { it.playlists }
        .map { pl ->
          async {
            semaphore.withPermit {
              val finalRes = withSpotifyAuthRetry { Spotify.playlist(pl.id) }
              val fetched = finalRes.getOrNull()
              if (fetched != null) {
                val trackCount = fetched.tracks?.total ?: 0
                if (trackCount <= 0) {
                  pl.id to Triple(false, null as String?, null as String?)
                } else {
                  val liveCover = SpotifyMapper.getPlaylistThumbnail(fetched)
                  val liveTitle = fetched.name.takeIf { it.isNotBlank() }
                  pl.id to Triple(true, liveTitle, liveCover)
                }
              } else {
                val err = finalRes.exceptionOrNull()
                val isMissing =
                  err is Spotify.SpotifyException && err.statusCode in listOf(400, 403, 404, 410)
                pl.id to Triple(!isMissing, null as String?, null as String?)
              }
            }
          }
        }
        .awaitAll()
        .toMap()
    }

    val hasAnyValid = results.values.any { it.first && (it.second != null || it.third != null) }
    val hasAnyExplicitRemoval = results.values.any { !it.first }
    if (!hasAnyValid && !hasAnyExplicitRemoval) return

    val updated = currentShelves.mapNotNull { shelf ->
      val updatedPlaylists =
        shelf.playlists.mapNotNull { pl ->
          val outcome = results[pl.id]
          when {
            outcome == null -> pl
            !outcome.first -> null
            hasAnyValid && outcome.second == null && outcome.third == null -> null
            else ->
              pl.copy(
                title = outcome.second ?: pl.title,
                coverUrl = outcome.third ?: pl.coverUrl,
              )
          }
        }
      if (updatedPlaylists.isEmpty()) null else shelf.copy(playlists = updatedPlaylists)
    }

    if (updated != cachedShelves) {
      cachedShelves = updated
      onHomeChanged(updated)
    }
    if (hasAnyValid) {
      shelvesRefreshedAtMs = SystemClock.elapsedRealtime()
    }
  }

  private suspend inline fun <T> withSpotifyAuthRetry(block: () -> Result<T>): Result<T> {
    val first = block()
    val statusCode = (first.exceptionOrNull() as? Spotify.SpotifyException)?.statusCode
    if (statusCode != 401) return first
    Spotify.accessToken = null
    return block()
  }

  private suspend fun persistResolvedItems(resolved: List<SongItem>) {
    resolved.forEach { item ->
      runCatching { database.query { insert(item.toMediaMetadata()) } }
    }
  }

  companion object {
    const val SUGGESTED_SECTION_ID = "suggested"
    const val HOME_SHELF_PREVIEW_SIZE = 8
    private const val HOME_CACHE_TTL_MS = 30 * 60 * 1000L
    private const val SPOTIFY_CACHE_TTL_MS = 30 * 60 * 1000L
    private const val SPOTIFY_RESOLVE_TIMEOUT_MS = 12_000L
    private const val PODCAST_RECOMMENDATIONS_TTL_MS = 30 * 60 * 1000L
    private const val PODCAST_RECOMMENDATIONS_RETRIES = 4
    private const val PODCAST_RECOMMENDATIONS_RETRY_MS = 5_000L
  }
}
