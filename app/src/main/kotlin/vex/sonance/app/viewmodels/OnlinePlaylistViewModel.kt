package vex.sonance.app.viewmodels

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vex.sonance.app.constants.HideVideoSongsKey
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.utils.PodcastProgress
import vex.sonance.app.utils.PodcastShowStore
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get
import vex.sonance.app.utils.reportException
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.Artist
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.models.filterVideoSongs
import vex.sonance.innertube.pages.PodcastPage

/** ViewModel loading remote YouTube playlists and podcast shows with paginated continuation. */
@HiltViewModel
class OnlinePlaylistViewModel
@Inject
constructor(
  @ApplicationContext private val context: Context,
  savedStateHandle: SavedStateHandle,
  database: MusicDatabase,
  private val podcastShows: PodcastShowStore,
) : ViewModel() {
  private val playlistId = savedStateHandle.get<String>("playlistId")!!

  val playlist = MutableStateFlow<PlaylistItem?>(null)
  val playlistSongs = MutableStateFlow<List<SongItem>>(emptyList())
  val relatedItems = MutableStateFlow<List<YTItem>>(emptyList())

  private val _isLoading = MutableStateFlow(true)
  val isLoading = _isLoading.asStateFlow()

  private val _error = MutableStateFlow<String?>(null)
  val error = _error.asStateFlow()

  private val _isLoadingMore = MutableStateFlow(false)
  val isLoadingMore = _isLoadingMore.asStateFlow()

  val dbPlaylist =
    database.playlistByBrowseId(playlistId).stateIn(viewModelScope, SharingStarted.Lazily, null)

  var continuation: String? = null
    private set

  private var proactiveLoadJob: Job? = null

  init {
    fetchInitialPlaylistData()
  }

  private fun fetchInitialPlaylistData() {
    viewModelScope.launch(Dispatchers.IO) {
      _isLoading.value = true
      _error.value = null
      continuation = null
      proactiveLoadJob?.cancel()

      YouTube.playlist(playlistId)
        .onSuccess { page ->
          playlist.value = page.playlist
          if (page.playlist.isPodcast) podcastShows.add(playlistId)
          playlistSongs.value = applySongFilters(page.songs)
          relatedItems.value = page.related ?: emptyList()
          continuation = page.songsContinuation
          _isLoading.value = false
          if (continuation != null) {
            startProactiveBackgroundLoading()
          }
        }
        .onFailure { throwable ->
          _error.value =
            throwable.message?.takeIf { it.isNotBlank() }
              ?: throwable::class.java.simpleName
              ?: "Failed to load playlist"
          _isLoading.value = false
          reportException(throwable)
        }
    }
  }

  /**
   * Loads further pages in the background up to [PROACTIVE_LOAD_LIMIT] songs so personal mixes
   * remain bounded while scrolling handles the rest via [loadMoreSongs].
   */
  private fun startProactiveBackgroundLoading() {
    proactiveLoadJob?.cancel()
    proactiveLoadJob =
      viewModelScope.launch(Dispatchers.IO) {
        var nextToken = continuation
        while (
          nextToken != null &&
            isActive &&
            playlistSongs.value.size < PROACTIVE_LOAD_LIMIT &&
            !_isLoadingMore.value
        ) {
          val result = YouTube.playlistContinuation(nextToken)
          val page = result.getOrNull()
          if (page == null) {
            result.exceptionOrNull()?.let(::reportException)
            break
          }
          appendSongs(page.songs)
          nextToken = page.continuation
          continuation = nextToken
        }
      }
  }

  fun loadMoreSongs() {
    if (_isLoadingMore.value) return
    val token = continuation ?: return

    proactiveLoadJob?.cancel()
    _isLoadingMore.value = true

    viewModelScope.launch(Dispatchers.IO) {
      try {
        YouTube.playlistContinuation(token)
          .onSuccess { page ->
            appendSongs(page.songs)
            continuation = page.continuation
          }
          .onFailure(::reportException)
      } finally {
        _isLoadingMore.value = false
        if (continuation != null && playlistSongs.value.size < PROACTIVE_LOAD_LIMIT) {
          startProactiveBackgroundLoading()
        }
      }
    }
  }

  /**
   * Loads remaining pages up to [FULL_LOAD_LIMIT] songs for operations requiring the full list such
   * as search, bookmarking, or offline downloads.
   */
  suspend fun loadAllSongs(): List<SongItem> =
    withContext(Dispatchers.IO) {
      proactiveLoadJob?.cancel()
      _isLoadingMore.first { !it }
      while (playlistSongs.value.size < FULL_LOAD_LIMIT) {
        val token = continuation ?: break
        val result = YouTube.playlistContinuation(token)
        val page = result.getOrNull()
        if (page == null) {
          result.exceptionOrNull()?.let(::reportException)
          break
        }
        appendSongs(page.songs)
        continuation = page.continuation
      }
      playlistSongs.value
    }

  fun retry() {
    proactiveLoadJob?.cancel()
    fetchInitialPlaylistData()
  }

  private fun appendSongs(newSongs: List<SongItem>) {
    playlistSongs.value = applySongFilters(playlistSongs.value + newSongs)
  }

  private fun applySongFilters(songs: List<SongItem>): List<SongItem> {
    val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
    val uniqueSongs = songs.distinctBy { it.id }.withPodcastShow()
    if (!hideVideoSongs) return uniqueSongs

    val filtered = uniqueSongs.filterVideoSongs(true)
    // Preserve the original list if filtering removes every track.
    return if (filtered.isEmpty() && uniqueSongs.isNotEmpty()) uniqueSongs else filtered
  }

  private fun List<SongItem>.withPodcastShow(): List<SongItem> {
    val show = playlist.value?.takeIf { it.isPodcast } ?: return this
    val showArtist = Artist(name = show.title, id = PodcastPage.showBrowseId(show.id))
    return map { item ->
        if (item.artists.isEmpty()) item.copy(artists = listOf(showArtist)) else item
      }
      .onEach(PodcastProgress::mergeRemote)
  }

  override fun onCleared() {
    super.onCleared()
    proactiveLoadJob?.cancel()
  }

  private companion object {
    const val PROACTIVE_LOAD_LIMIT = 200
    const val FULL_LOAD_LIMIT = 5000
  }
}
