package echo.music.iad1tya.ui.screens.playlist

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.echo.spotify.SpotifyLiveStore
import com.music.echo.spotify.SpotifyPlaybackResolver
import com.music.innertube.models.SongItem
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.PlayerConnection
import com.music.echo.spotify.SpotifyPlaylistQueue
import dagger.hilt.android.lifecycle.HiltViewModel
import echo.music.iad1tya.spotify.Spotify
import echo.music.iad1tya.spotify.models.SpotifyTrack
import echo.music.iad1tya.spotifyimport.SpotifyImportRepository
import echo.music.iad1tya.utils.reportException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
  private val initialCover: String? = savedStateHandle.get<String>("cover")?.takeIf { it.isNotBlank() }

  private val _uiState = MutableStateFlow(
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
      _uiState.update {
        it.copy(
          tracks = cached,
          totalCount = cachedTotal,
          isLoading = false,
        )
      }
    }
    loadTracks()
  }

  fun refresh() {
    loadTracks()
  }

  fun loadTracks() {
    viewModelScope.launch {
      fetchTracks()
    }
  }

  suspend fun refreshAndAwait(): Boolean = fetchTracks()

  private suspend fun fetchTracks(): Boolean = withContext(Dispatchers.IO) {
    if (_uiState.value.tracks.isEmpty()) {
      _uiState.update { it.copy(isLoading = true, error = null) }
    }
    try {
      spotifyImportRepository.restoreSession()

      val isLiked = playlistId == "liked"
      val firstLimit = if (isLiked) 50 else 100
      val tracksList = mutableListOf<SpotifyTrack>()
      var total = 0

      // 1. Initial page fetch (fast preview)
      if (isLiked) {
        val result = Spotify.likedSongs(limit = firstLimit, offset = 0)
        val page = result.getOrThrow()
        tracksList.addAll(page.items.map { it.track })
        total = page.total
      } else {
        val result = Spotify.playlistTracks(playlistId = playlistId, limit = firstLimit, offset = 0)
        val page = result.getOrThrow()
        tracksList.addAll(page.items.mapNotNull { it.track })
        total = page.total
      }

      var offset = tracksList.size
      spotifyLiveStore.putTracks(playlistId, tracksList.toList())
      spotifyLiveStore.putTotalCount(playlistId, total)

      _uiState.update {
        it.copy(
          tracks = tracksList.toList(),
          totalCount = total,
          isLoading = false,
          error = null,
        )
      }

      // 2. Loop in background through all remaining pages until all songs are loaded
      while (offset < total) {
        val pageLimit = if (isLiked) minOf(50, total - offset) else minOf(100, total - offset)
        if (pageLimit <= 0) break

        val nextItems: List<SpotifyTrack> = if (isLiked) {
          val page = Spotify.likedSongs(limit = pageLimit, offset = offset).getOrThrow()
          page.items.map { it.track }
        } else {
          val page = Spotify.playlistTracks(playlistId = playlistId, limit = pageLimit, offset = offset).getOrThrow()
          page.items.mapNotNull { it.track }
        }

        if (nextItems.isEmpty()) break
        tracksList.addAll(nextItems)
        offset += nextItems.size

        spotifyLiveStore.putTracks(playlistId, tracksList.toList())
        _uiState.update {
          it.copy(
            tracks = tracksList.toList(),
            totalCount = total,
          )
        }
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

  fun playTrack(
    track: SpotifyTrack,
    onSuccess: (SongItem) -> Unit,
    onError: () -> Unit = {},
  ) {
    viewModelScope.launch {
      _uiState.update { it.copy(resolvingTrackId = track.id) }
      val resolved = withContext(Dispatchers.IO) {
        spotifyPlaybackResolver.resolveTrack(track)
      }
      _uiState.update { it.copy(resolvingTrackId = null) }

      if (resolved != null) {
        onSuccess(resolved)
      } else {
        onError()
      }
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
    val selectedTrack = tracks[safeIndex]

    playTrack(
      track = selectedTrack,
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
}
