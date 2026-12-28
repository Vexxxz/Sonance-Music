package vex.sonance.app.ui.screens.library

import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vex.sonance.app.constants.SpotifySpDcKey
import vex.sonance.app.spotify.Spotify
import vex.sonance.app.spotify.SpotifyLiveStore
import vex.sonance.app.spotify.models.SpotifyPlaylist
import vex.sonance.app.spotify.models.SpotifyPlaylistTracksRef
import vex.sonance.app.spotify.models.SpotifyTrack
import vex.sonance.app.spotifyimport.SpotifyImportRepository
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.reportException

/** UI state for the Library Spotify tab. */
data class SpotifyLibraryUiState(
  val isAuthenticated: Boolean = false,
  val accountName: String? = null,
  val avatarUrl: String? = null,
  val playlists: List<SpotifyPlaylist> = emptyList(),
  val likedSongsCount: Int? = null,
  val isLoading: Boolean = false,
  val error: String? = null,
)

/** Loads Spotify profile metadata, playlists, and background Liked Songs caching. */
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
  private var countHydrationJob: Job? = null
  private var libraryFetchJob: Job? = null
  @Volatile private var lastSyncedAtElapsedMs: Long = 0L

  init {
    val snapshot = spotifyLiveStore.ensureDiskCacheLoaded()
    val initialPlaylists =
      spotifyLiveStore.cachedPlaylists ?: snapshot?.playlists.orEmpty()
    if (initialPlaylists.isNotEmpty()) {
      _uiState.update {
        it.copy(
          isAuthenticated = true,
          accountName = spotifyLiveStore.cachedAccountName ?: snapshot?.accountName,
          avatarUrl = spotifyLiveStore.cachedAvatarUrl ?: snapshot?.avatarUrl,
          playlists = spotifyLiveStore.applyCachedCounts(initialPlaylists),
          likedSongsCount = spotifyLiveStore.cachedLikedSongsCount ?: snapshot?.likedSongsCount,
          isLoading = false,
        )
      }
    }

    viewModelScope.launch {
      context.dataStore.data
        .map { prefs -> prefs[SpotifySpDcKey].orEmpty() }
        .distinctUntilChanged()
        .collect { spDc ->
          if (spDc.isBlank()) {
            clearSessionState()
          } else {
            loadLibrary(forceRefresh = true)
          }
        }
    }
  }

  fun refresh(forceRefresh: Boolean = false) {
    loadLibrary(forceRefresh = forceRefresh)
  }

  fun loadLibrary(forceRefresh: Boolean = false) {
    val now = SystemClock.elapsedRealtime()
    if (!forceRefresh) {
      if (libraryFetchJob?.isActive == true) return
      if (
        _uiState.value.playlists.isNotEmpty() &&
          lastSyncedAtElapsedMs > 0L &&
          now - lastSyncedAtElapsedMs < SYNC_MIN_INTERVAL_MS
      ) {
        return
      }
    } else {
      libraryFetchJob?.cancel()
    }
    libraryFetchJob = viewModelScope.launch { fetchLibrary() }
  }

  suspend fun refreshAndAwait(): Boolean {
    libraryFetchJob?.cancel()
    val job = viewModelScope.launch { fetchLibrary() }
    libraryFetchJob = job
    job.join()
    return _uiState.value.error == null && _uiState.value.isAuthenticated
  }

  private suspend fun fetchLibrary(): Boolean =
    withContext(Dispatchers.IO) {
      if (_uiState.value.playlists.isEmpty()) {
        _uiState.update { it.copy(isLoading = true, error = null) }
      }
      try {
        val session = spotifyImportRepository.restoreSession()
        if (!session.isAuthenticated) {
          clearSessionState()
          return@withContext false
        }

        val (likedCount, fetchedPlaylists) =
          coroutineScope {
            val likedDeferred = async {
              runCatching {
                spotifyImportRepository.withTokenRetry {
                  Spotify.likedSongs(limit = 1, offset = 0).getOrThrow()
                }
                  .total
              }
                .getOrNull()
            }
            val playlistsDeferred = async { fetchAllUserPlaylists() }
            likedDeferred.await() to playlistsDeferred.await()
          }

        val enrichedPlaylists = spotifyLiveStore.applyCachedCounts(fetchedPlaylists)
        val resolvedLikedCount = likedCount ?: _uiState.value.likedSongsCount
        spotifyLiveStore.saveLibrarySnapshot(
          playlists = enrichedPlaylists,
          likedSongsCount = resolvedLikedCount,
          accountName = session.accountName,
          avatarUrl = session.accountAvatarUrl,
        )
        lastSyncedAtElapsedMs = SystemClock.elapsedRealtime()

        _uiState.update { state ->
          state.copy(
            isAuthenticated = true,
            accountName = session.accountName.ifBlank { state.accountName.orEmpty() },
            avatarUrl = session.accountAvatarUrl ?: state.avatarUrl,
            playlists = enrichedPlaylists,
            likedSongsCount = resolvedLikedCount,
            isLoading = false,
            error = null,
          )
        }

        hydrateMissingPlaylistCounts(enrichedPlaylists)
        startAutomaticBackgroundSync(resolvedLikedCount ?: 0)
        true
      } catch (e: Exception) {
        if (e is CancellationException) throw e
        reportException(e)
        _uiState.update { state ->
          state.copy(
            isLoading = false,
            error =
              if (state.playlists.isEmpty()) e.message ?: "Failed to load Spotify library"
              else null,
          )
        }
        false
      }
    }

  private fun clearSessionState() {
    libraryFetchJob?.cancel()
    lastSyncedAtElapsedMs = 0L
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
  }

  private suspend fun fetchAllUserPlaylists(): List<SpotifyPlaylist> {
    val allPlaylists = mutableListOf<SpotifyPlaylist>()
    var offset = 0
    while (true) {
      val page =
        spotifyImportRepository.withTokenRetry {
          Spotify.myPlaylists(limit = PAGE_SIZE, offset = offset).getOrThrow()
        }
      if (page.items.isEmpty()) break
      allPlaylists.addAll(page.items)
      offset += page.items.size
      if (offset >= page.total || page.items.size < PAGE_SIZE) break
    }
    return allPlaylists
  }

  private fun hydrateMissingPlaylistCounts(playlists: List<SpotifyPlaylist>) {
    if (playlists.none { (it.tracks?.total ?: 0) <= 0 }) return

    countHydrationJob?.cancel()
    countHydrationJob =
      viewModelScope.launch(Dispatchers.IO) {
        spotifyImportRepository.hydrateMissingPlaylistCounts(playlists) { id, total ->
          updatePlaylistCount(id, total)
        }
      }
  }

  private fun updatePlaylistCount(playlistId: String, total: Int) {
    _uiState.update { state ->
      val updated =
        state.playlists.map { playlist ->
          if (playlist.id == playlistId) {
            playlist.copy(
              tracks = SpotifyPlaylistTracksRef(total = total, href = playlist.tracks?.href)
            )
          } else {
            playlist
          }
        }
      state.copy(playlists = updated)
    }
  }

  private fun startAutomaticBackgroundSync(totalLiked: Int) {
    if (totalLiked <= 0) return
    backgroundSyncJob?.cancel()
    backgroundSyncJob =
      viewModelScope.launch(Dispatchers.IO) {
        try {
          val cached = spotifyLiveStore.getTracks("liked")
          if (cached != null && cached.size >= totalLiked) return@launch

          val allLiked = mutableListOf<SpotifyTrack>()
          var offset = 0
          while (isActive) {
            val page = Spotify.likedSongs(limit = PAGE_SIZE, offset = offset).getOrNull() ?: break
            if (page.items.isEmpty()) break
            allLiked.addAll(page.items.map { it.track })
            offset += page.items.size
            spotifyLiveStore.putTracks("liked", allLiked.toList())
            spotifyLiveStore.putTotalCount("liked", page.total)
            if (offset >= page.total) break
          }
        } catch (e: Exception) {
          if (e !is CancellationException) {
            reportException(e)
          }
        }
      }
  }

  private companion object {
    const val PAGE_SIZE = 50
    const val SYNC_MIN_INTERVAL_MS = 30_000L
  }
}
