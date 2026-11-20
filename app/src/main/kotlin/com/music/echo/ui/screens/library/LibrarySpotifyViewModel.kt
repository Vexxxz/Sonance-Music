package echo.music.iad1tya.ui.screens.library

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import com.music.echo.spotify.SpotifyLiveStore
import echo.music.iad1tya.constants.SpotifySpDcKey
import echo.music.iad1tya.spotify.Spotify
import echo.music.iad1tya.spotify.models.SpotifyPlaylist
import echo.music.iad1tya.spotify.models.SpotifyTrack
import echo.music.iad1tya.spotifyimport.SpotifyImportRepository
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.reportException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SpotifyLibraryUiState(
  val isAuthenticated: Boolean = false,
  val accountName: String? = null,
  val avatarUrl: String? = null,
  val playlists: List<SpotifyPlaylist> = emptyList(),
  val likedSongsCount: Int? = null,
  val isLoading: Boolean = false,
  val error: String? = null,
)

@HiltViewModel
class LibrarySpotifyViewModel
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val spotifyImportRepository: SpotifyImportRepository,
  private val spotifyLiveStore: SpotifyLiveStore,
) : ViewModel() {

  private val _uiState = MutableStateFlow(SpotifyLibraryUiState(isLoading = true))
  val uiState: StateFlow<SpotifyLibraryUiState> = _uiState.asStateFlow()
  private var backgroundSyncJob: Job? = null

  init {
    val cached = spotifyLiveStore.cachedPlaylists
    if (!cached.isNullOrEmpty()) {
      _uiState.update { it.copy(playlists = cached, isLoading = false) }
    }
    viewModelScope.launch {
      context.dataStore.data
        .map { prefs -> prefs[SpotifySpDcKey].orEmpty() }
        .distinctUntilChanged()
        .collect {
          loadLibrary()
        }
    }
  }

  fun refresh() {
    loadLibrary(forceRefresh = true)
  }

  fun loadLibrary(forceRefresh: Boolean = false) {
    viewModelScope.launch {
      fetchLibrary()
    }
  }

  suspend fun refreshAndAwait(): Boolean = fetchLibrary()

  private suspend fun fetchLibrary(): Boolean = withContext(Dispatchers.IO) {
    if (_uiState.value.playlists.isEmpty()) {
      _uiState.update { it.copy(isLoading = true, error = null) }
    }
    try {
      val session = spotifyImportRepository.restoreSession()
      if (!session.isAuthenticated) {
        spotifyLiveStore.clear()
        _uiState.update {
          it.copy(
            isAuthenticated = false,
            isLoading = false,
            accountName = null,
            avatarUrl = null,
            playlists = emptyList(),
            likedSongsCount = null,
          )
        }
        return@withContext false
      }

      // Fetch liked songs count
      val likedResult = runCatching { Spotify.likedSongs(limit = 1, offset = 0).getOrNull()?.total }
      val likedCount = likedResult.getOrNull()

      // Fetch user playlists with full pagination (no 50 limit)
      val allPlaylists = mutableListOf<SpotifyPlaylist>()
      var pOffset = 0
      val pLimit = 50
      while (true) {
        val pPage = Spotify.myPlaylists(limit = pLimit, offset = pOffset).getOrThrow()
        if (pPage.items.isEmpty()) break
        allPlaylists.addAll(pPage.items)
        pOffset += pPage.items.size
        if (pOffset >= pPage.total || pPage.items.size < pLimit) break
      }
      spotifyLiveStore.cachedPlaylists = allPlaylists

      _uiState.update {
        it.copy(
          isAuthenticated = true,
          accountName = session.accountName,
          avatarUrl = session.accountAvatarUrl,
          playlists = allPlaylists,
          likedSongsCount = likedCount ?: it.likedSongsCount,
          isLoading = false,
          error = null,
        )
      }

      // Auto-fetch all Liked Songs in background immediately from start
      startAutomaticBackgroundSync(likedCount ?: 0)

      true
    } catch (e: Exception) {
      reportException(e)
      _uiState.update {
        it.copy(
          isLoading = false,
          error = if (it.playlists.isEmpty()) (e.message ?: "Failed to load Spotify library") else null,
        )
      }
      false
    }
  }

  private fun startAutomaticBackgroundSync(totalLiked: Int) {
    if (totalLiked <= 0) return
    backgroundSyncJob?.cancel()
    backgroundSyncJob = viewModelScope.launch(Dispatchers.IO) {
      try {
        val cached = spotifyLiveStore.getTracks("liked")
        if (cached == null || cached.size < totalLiked) {
          val allLiked = mutableListOf<SpotifyTrack>()
          var offset = 0
          while (isActive) {
            val page = Spotify.likedSongs(limit = 50, offset = offset).getOrNull() ?: break
            if (page.items.isEmpty()) break
            allLiked.addAll(page.items.map { it.track })
            offset += page.items.size
            spotifyLiveStore.putTracks("liked", allLiked.toList())
            spotifyLiveStore.putTotalCount("liked", page.total)
            if (offset >= page.total) break
          }
        }
      } catch (e: Exception) {
        if (e !is CancellationException) {
          reportException(e)
        }
      }
    }
  }
}
