package vex.sonance.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.spotify.Spotify
import vex.sonance.app.spotify.SpotifyEditorial
import vex.sonance.app.spotify.SpotifyLiveStore
import vex.sonance.app.spotify.SpotifyPlaybackResolver
import vex.sonance.app.spotify.SpotifyPlaylistQueue
import vex.sonance.app.spotify.models.SpotifyTrack
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.pages.ChartsPage

data class FallbackChartSection(
  val id: String,
  val title: String,
  val subtitle: String,
  val tracks: List<SpotifyTrack>,
)

/** Manages paginated YouTube Music charts state with Spotify regional charts fallback. */
@HiltViewModel
class ChartsViewModel
@Inject
constructor(
  private val spotifyLiveStore: SpotifyLiveStore,
  private val spotifyPlaybackResolver: SpotifyPlaybackResolver,
) : ViewModel() {
  private val _chartsPage = MutableStateFlow<ChartsPage?>(null)
  val chartsPage = _chartsPage.asStateFlow()

  private val _fallbackCharts = MutableStateFlow<List<FallbackChartSection>>(emptyList())
  val fallbackCharts = _fallbackCharts.asStateFlow()

  private val _resolvingTrackId = MutableStateFlow<String?>(null)
  val resolvingTrackId = _resolvingTrackId.asStateFlow()

  private val _isLoading = MutableStateFlow(false)
  val isLoading = _isLoading.asStateFlow()

  private val _selectedRegion = MutableStateFlow(HomeChartRegion.INDONESIA)
  val selectedRegion = _selectedRegion.asStateFlow()

  private val _indonesiaTracks = MutableStateFlow<List<SpotifyTrack>>(emptyList())
  val indonesiaTracks = _indonesiaTracks.asStateFlow()

  private val _globalTracks = MutableStateFlow<List<SpotifyTrack>>(emptyList())
  val globalTracks = _globalTracks.asStateFlow()

  private val _isLoadingRegional = MutableStateFlow(false)
  val isLoadingRegional = _isLoadingRegional.asStateFlow()

  private val _error = MutableStateFlow<String?>(null)
  val error = _error.asStateFlow()

  /** Loads the initial charts sections, falling back to regional Top 50 charts when unavailable. */
  fun loadCharts() {
    viewModelScope.launch {
      _isLoading.value = true
      _error.value = null

      val ytResult = YouTube.getChartsPage()
      ytResult
        .onSuccess { page -> _chartsPage.value = page }
        .onFailure { err -> _error.value = err.message ?: "Gagal memuat tangga lagu" }

      val hasYtSections = _chartsPage.value?.sections?.isNotEmpty() == true
      if (!hasYtSections) {
        loadRegionalFallback()
      }

      _isLoading.value = false
    }
  }

  private suspend fun loadRegionalFallback() {
    val cachedSections = buildFallbackSectionsFromCache()
    if (cachedSections.isNotEmpty()) {
      _fallbackCharts.value = cachedSections
    }

    val liveSections = withContext(Dispatchers.IO) {
      coroutineScope {
        val idDeferred = async {
          fetchRegionalTracks(SpotifyEditorial.TOP_50_INDONESIA_ID)
        }
        val globalDeferred = async {
          fetchRegionalTracks(SpotifyEditorial.TOP_50_GLOBAL_ID)
        }
        val idTracks = idDeferred.await()
        val globalTracks = globalDeferred.await()
        buildList {
          if (!idTracks.isNullOrEmpty()) {
            add(
              FallbackChartSection(
                id = SpotifyEditorial.TOP_50_INDONESIA_ID,
                title = "Top 50 Indonesia",
                subtitle = "Hits terpopuler di Indonesia",
                tracks = idTracks,
              )
            )
          }
          if (!globalTracks.isNullOrEmpty()) {
            add(
              FallbackChartSection(
                id = SpotifyEditorial.TOP_50_GLOBAL_ID,
                title = "Top 50 Global",
                subtitle = "Paling banyak diputar di dunia",
                tracks = globalTracks,
              )
            )
          }
        }
      }
    }
    if (liveSections.isNotEmpty()) {
      _fallbackCharts.value = liveSections
      _error.value = null
    }
  }

  private fun buildFallbackSectionsFromCache(): List<FallbackChartSection> = buildList {
    spotifyLiveStore.getTracks(SpotifyEditorial.TOP_50_INDONESIA_ID)?.takeIf { it.isNotEmpty() }?.let {
      add(
        FallbackChartSection(
          id = SpotifyEditorial.TOP_50_INDONESIA_ID,
          title = "Top 50 Indonesia",
          subtitle = "Hits terpopuler di Indonesia",
          tracks = it.take(50),
        )
      )
    }
    spotifyLiveStore.getTracks(SpotifyEditorial.TOP_50_GLOBAL_ID)?.takeIf { it.isNotEmpty() }?.let {
      add(
        FallbackChartSection(
          id = SpotifyEditorial.TOP_50_GLOBAL_ID,
          title = "Top 50 Global",
          subtitle = "Paling banyak diputar di dunia",
          tracks = it.take(50),
        )
      )
    }
  }

  private suspend fun fetchRegionalTracks(playlistId: String): List<SpotifyTrack>? {
    val first = Spotify.playlistTracks(playlistId = playlistId, limit = 50, offset = 0)
    val ex = first.exceptionOrNull() as? Spotify.SpotifyException
    val finalResult =
      if (ex?.statusCode == 401) {
        Spotify.accessToken = null
        Spotify.playlistTracks(playlistId = playlistId, limit = 50, offset = 0)
      } else {
        first
      }
    val tracks =
      finalResult.getOrNull()?.items?.mapNotNull { it.track }?.take(50)?.takeIf { it.isNotEmpty() }
    if (tracks != null) {
      spotifyLiveStore.putTracks(playlistId, tracks)
    }
    return tracks
  }

  fun playFallbackTrack(
    section: FallbackChartSection,
    startIndex: Int,
    playerConnection: PlayerConnection?,
  ) {
    if (section.tracks.isEmpty() || playerConnection == null) return
    val safeIndex = startIndex.coerceIn(0, section.tracks.size - 1)
    val track = section.tracks[safeIndex]
    viewModelScope.launch {
      _resolvingTrackId.value = track.id
      val resolved = withContext(Dispatchers.IO) { spotifyPlaybackResolver.resolveTrack(track) }
      _resolvingTrackId.value = null
      if (resolved != null) {
        playerConnection.playQueue(
          SpotifyPlaylistQueue(
            title = section.title,
            tracks = section.tracks,
            startIndex = safeIndex,
            resolver = spotifyPlaybackResolver,
            preloadItem = resolved.toMediaMetadata(),
          )
        )
      }
    }
  }

  /** Ensures regional Top 50 tracks (Indonesia & Global) are hydrated from cache or Spotify. */
  fun loadRegionalCharts(forceRefresh: Boolean = false) {
    if (_indonesiaTracks.value.isEmpty()) {
      spotifyLiveStore.getTracks(SpotifyEditorial.TOP_50_INDONESIA_ID)?.takeIf { it.isNotEmpty() }?.let {
        _indonesiaTracks.value = it.take(50)
      }
    }
    if (_globalTracks.value.isEmpty()) {
      spotifyLiveStore.getTracks(SpotifyEditorial.TOP_50_GLOBAL_ID)?.takeIf { it.isNotEmpty() }?.let {
        _globalTracks.value = it.take(50)
      }
    }

    val needId = forceRefresh || _indonesiaTracks.value.isEmpty()
    val needGlobal = forceRefresh || _globalTracks.value.isEmpty()
    if (!needId && !needGlobal) return

    viewModelScope.launch(Dispatchers.IO) {
      _isLoadingRegional.value = true
      try {
        coroutineScope {
          if (needId) {
            launch {
              fetchRegionalTracks(SpotifyEditorial.TOP_50_INDONESIA_ID)?.let {
                _indonesiaTracks.value = it
              }
            }
          }
          if (needGlobal) {
            launch {
              fetchRegionalTracks(SpotifyEditorial.TOP_50_GLOBAL_ID)?.let {
                _globalTracks.value = it
              }
            }
          }
        }
      } finally {
        _isLoadingRegional.value = false
      }
    }
  }

  fun selectRegion(region: HomeChartRegion) {
    _selectedRegion.value = region
    val current =
      when (region) {
        HomeChartRegion.INDONESIA -> _indonesiaTracks.value
        HomeChartRegion.GLOBAL -> _globalTracks.value
      }
    if (current.isEmpty()) {
      loadRegionalCharts(forceRefresh = false)
    }
  }

  fun playRegionalTrack(
    region: HomeChartRegion,
    startIndex: Int,
    playerConnection: PlayerConnection?,
    onError: () -> Unit = {},
  ) {
    val tracks =
      when (region) {
        HomeChartRegion.INDONESIA -> _indonesiaTracks.value
        HomeChartRegion.GLOBAL -> _globalTracks.value
      }
    playRegionalTrackList(region, tracks, startIndex, playerConnection, onError)
  }

  fun shuffleRegionalChart(
    region: HomeChartRegion,
    playerConnection: PlayerConnection?,
    onError: () -> Unit = {},
  ) {
    val tracks =
      when (region) {
        HomeChartRegion.INDONESIA -> _indonesiaTracks.value
        HomeChartRegion.GLOBAL -> _globalTracks.value
      }.shuffled()
    playRegionalTrackList(region, tracks, 0, playerConnection, onError)
  }

  private fun playRegionalTrackList(
    region: HomeChartRegion,
    tracks: List<SpotifyTrack>,
    startIndex: Int,
    playerConnection: PlayerConnection?,
    onError: () -> Unit,
  ) {
    if (tracks.isEmpty() || playerConnection == null) return
    val safeIndex = startIndex.coerceIn(0, tracks.size - 1)
    val track = tracks[safeIndex]
    val queueTitle = "Top 50 ${region.label}"
    viewModelScope.launch {
      _resolvingTrackId.value = track.id
      val resolved = withContext(Dispatchers.IO) { spotifyPlaybackResolver.resolveTrack(track) }
      _resolvingTrackId.value = null
      if (resolved != null) {
        playerConnection.playQueue(
          SpotifyPlaylistQueue(
            title = queueTitle,
            tracks = tracks,
            startIndex = safeIndex,
            resolver = spotifyPlaybackResolver,
            preloadItem = resolved.toMediaMetadata(),
          )
        )
      } else {
        onError()
      }
    }
  }

  /** Appends additional chart sections using the current continuation token, if present. */
  fun loadMore() {
    viewModelScope.launch {
      val continuation = _chartsPage.value?.continuation ?: return@launch
      _isLoading.value = true

      YouTube.getChartsPage(continuation)
        .onSuccess { nextPage ->
          _chartsPage.value =
            _chartsPage.value?.copy(
              sections = _chartsPage.value?.sections.orEmpty() + nextPage.sections,
              continuation = nextPage.continuation,
            )
        }
        .onFailure { error -> _error.value = "Failed to load more: ${error.message}" }

      _isLoading.value = false
    }
  }
}
