package vex.sonance.app.ui.screens.playlist

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.spotify.Spotify
import vex.sonance.app.spotify.SpotifyLiveStore
import vex.sonance.app.spotify.SpotifyMapper
import vex.sonance.app.spotify.SpotifyPlaybackResolver
import vex.sonance.app.spotify.SpotifyPlaylistQueue
import vex.sonance.app.spotify.models.SpotifyTrack
import vex.sonance.app.spotifyimport.SpotifyImportRepository
import vex.sonance.app.utils.reportException
import vex.sonance.innertube.models.SongItem

/** UI state for [SpotifyPlaylistDetailScreen]. */
data class SpotifyPlaylistDetailUiState(
  val playlistId: String = "",
  val title: String = "",
  val coverUrl: String? = null,
  val tracks: List<SpotifyTrack> = emptyList(),
  val totalCount: Int = 0,
  val isLoading: Boolean = false,
  val resolvingTrackId: String? = null,
  val error: String? = null,
)

/** ViewModel loading Spotify playlist pages, resolving streams, and adding tracks. */
@HiltViewModel
class SpotifyPlaylistDetailViewModel
@Inject
constructor(
  savedStateHandle: SavedStateHandle,
  private val spotifyImportRepository: SpotifyImportRepository,
  private val spotifyPlaybackResolver: SpotifyPlaybackResolver,
  private val spotifyLiveStore: SpotifyLiveStore,
) : ViewModel() {

  private val playlistId: String = savedStateHandle.get<String>("playlistId").orEmpty()
  private val initialTitle: String = savedStateHandle.get<String>("title") ?: "Playlist"
  private val initialCover: String? =
    savedStateHandle.get<String>("cover")?.takeIf { it.isNotBlank() }

  private val _uiState =
    MutableStateFlow(
      SpotifyPlaylistDetailUiState(
        playlistId = playlistId,
        title = initialTitle,
        coverUrl = initialCover,
        isLoading = true,
      )
    )
  val uiState: StateFlow<SpotifyPlaylistDetailUiState> = _uiState.asStateFlow()

  init {
    val cached = spotifyLiveStore.getTracks(playlistId)
    val cachedTotal = spotifyLiveStore.getTotalCount(playlistId) ?: cached?.size ?: 0
    if (!cached.isNullOrEmpty()) {
      _uiState.update { it.copy(tracks = cached, totalCount = cachedTotal, isLoading = false) }
    }
    loadTracks()
  }

  fun refresh() {
    loadTracks()
  }

  fun loadTracks() {
    viewModelScope.launch { fetchTracks() }
  }

  suspend fun refreshAndAwait(): Boolean = fetchTracks()

  private suspend fun <T> withTokenRetry(block: suspend () -> Result<T>): T {
    val first = block()
    val ex = first.exceptionOrNull()
    if (ex is Spotify.SpotifyException && ex.statusCode == 401) {
      Spotify.accessToken = null
      spotifyImportRepository.restoreSession()
      return block().getOrThrow()
    }
    return first.getOrThrow()
  }

  private suspend fun fetchTracks(): Boolean =
    withContext(Dispatchers.IO) {
      if (_uiState.value.tracks.isEmpty()) {
        _uiState.update { it.copy(isLoading = true, error = null) }
      }
      try {
        spotifyImportRepository.restoreSession()

        val isLiked = playlistId == "liked"
        val firstLimit = if (isLiked) 50 else 100
        val tracksList = mutableListOf<SpotifyTrack>()
        var liveTitle: String? = null
        var liveCover: String? = null
        val total: Int

        if (isLiked) {
          val page = withTokenRetry { Spotify.likedSongs(limit = firstLimit, offset = 0) }
          tracksList.addAll(page.items.map { it.track })
          total = page.total
        } else {
          val (meta, page) =
            coroutineScope {
              val metaDeferred = async {
                runCatching { withTokenRetry { Spotify.playlist(playlistId) } }.getOrNull()
              }
              val pageDeferred = async {
                withTokenRetry {
                  Spotify.playlistTracks(playlistId = playlistId, limit = firstLimit, offset = 0)
                }
              }
              metaDeferred.await() to pageDeferred.await()
            }
          liveTitle = meta?.name?.takeIf { it.isNotBlank() }
          liveCover =
            meta?.let { SpotifyMapper.getPlaylistThumbnail(it) }?.takeIf { it.isNotBlank() }
          tracksList.addAll(page.items.mapNotNull { it.track })
          total = maxOf(page.total, meta?.tracks?.total ?: 0, tracksList.size)
        }

        var offset = tracksList.size
        spotifyLiveStore.putTracks(playlistId, tracksList.toList())
        spotifyLiveStore.putTotalCount(playlistId, total)

        _uiState.update {
          it.copy(
            title = liveTitle ?: it.title,
            coverUrl = liveCover ?: it.coverUrl,
            tracks = tracksList.toList(),
            totalCount = total,
            isLoading = false,
            error = null,
          )
        }

        while (offset < total) {
          val pageLimit = minOf(if (isLiked) 50 else 100, total - offset)
          if (pageLimit <= 0) break

          val nextItems = fetchPageItems(isLiked = isLiked, limit = pageLimit, offset = offset)
          if (nextItems.isEmpty()) break

          tracksList.addAll(nextItems)
          offset += nextItems.size
          spotifyLiveStore.putTracks(playlistId, tracksList.toList())
          _uiState.update { it.copy(tracks = tracksList.toList(), totalCount = total) }
        }
        true
      } catch (e: Exception) {
        reportException(e)
        _uiState.update {
          it.copy(
            isLoading = false,
            error = if (it.tracks.isEmpty()) (e.message ?: "Failed to load tracks") else null,
          )
        }
        false
      }
    }

  private suspend fun fetchPageItems(
    isLiked: Boolean,
    limit: Int,
    offset: Int,
  ): List<SpotifyTrack> =
    if (isLiked) {
      Spotify.likedSongs(limit = limit, offset = offset).getOrThrow().items.map { it.track }
    } else {
      Spotify.playlistTracks(playlistId = playlistId, limit = limit, offset = offset)
        .getOrThrow()
        .items
        .mapNotNull { it.track }
    }

  fun getCachedTrackItem(trackId: String): SongItem? = spotifyPlaybackResolver.getCached(trackId)

  suspend fun resolveTrackItem(track: SpotifyTrack): SongItem? =
    withContext(Dispatchers.IO) { spotifyPlaybackResolver.resolveTrack(track) }

  fun playTrack(
    track: SpotifyTrack,
    onSuccess: (SongItem) -> Unit,
    onError: () -> Unit = {},
  ) {
    viewModelScope.launch {
      _uiState.update { it.copy(resolvingTrackId = track.id) }
      val resolved = withContext(Dispatchers.IO) { spotifyPlaybackResolver.resolveTrack(track) }
      _uiState.update { it.copy(resolvingTrackId = null) }

      if (resolved != null) onSuccess(resolved) else onError()
    }
  }

  fun playPlaylist(
    tracks: List<SpotifyTrack>,
    startIndex: Int,
    title: String,
    playerConnection: PlayerConnection?,
    onError: () -> Unit = {},
  ) {
    if (tracks.isEmpty() || playerConnection == null) return
    val safeIndex = startIndex.coerceIn(0, tracks.size - 1)
    playTrack(
      track = tracks[safeIndex],
      onSuccess = { songItem ->
        playerConnection.playQueue(
          SpotifyPlaylistQueue(
            title = title,
            tracks = tracks,
            startIndex = safeIndex,
            resolver = spotifyPlaybackResolver,
            preloadItem = songItem.toMediaMetadata(),
          )
        )
      },
      onError = onError,
    )
  }

  suspend fun searchTracks(query: String): List<SpotifyTrack> =
    withContext(Dispatchers.IO) {
      if (query.isBlank()) return@withContext emptyList()
      runCatching { Spotify.search(query, listOf("track"), limit = 20).getOrNull()?.tracks?.items }
        .getOrNull()
        .orEmpty()
    }

  suspend fun addTrack(track: SpotifyTrack): Result<Unit> =
    withContext(Dispatchers.IO) {
      runCatching {
        val trackUri = "spotify:track:${track.id}"
        if (playlistId == "liked") {
          Spotify.addToLibrary(listOf(trackUri)).getOrThrow()
          spotifyLiveStore.invalidatePlaylist("liked")
          spotifyLiveStore.invalidatePlaylist("SPOTIFY_LIKED_SONGS")
        } else {
          val targetId = playlistId.removePrefix("SPOTIFY_PLAYLIST_")
          Spotify.addTracksToPlaylist(targetId, listOf(trackUri)).getOrThrow()
          spotifyLiveStore.invalidatePlaylist(targetId)
          spotifyLiveStore.invalidatePlaylist(playlistId)
        }
        spotifyLiveStore.appendTrack(playlistId, track)
        _uiState.update { current ->
          current.copy(tracks = listOf(track) + current.tracks, totalCount = current.totalCount + 1)
        }
      }
    }
}
