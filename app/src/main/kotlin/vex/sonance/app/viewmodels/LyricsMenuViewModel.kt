package vex.sonance.app.viewmodels

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.LyricsEntity
import vex.sonance.app.db.entities.Song
import vex.sonance.app.lyrics.LyricsHelper
import vex.sonance.app.lyrics.LyricsResult
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.utils.NetworkConnectivityObserver

/** Handles manual lyrics search, network status tracking, and lyrics refetching. */
@HiltViewModel
class LyricsMenuViewModel
@Inject
constructor(
  private val lyricsHelper: LyricsHelper,
  val database: MusicDatabase,
  private val networkConnectivity: NetworkConnectivityObserver,
) : ViewModel() {
  private var searchJob: Job? = null
  val results = MutableStateFlow(emptyList<LyricsResult>())
  val isLoading = MutableStateFlow(false)

  private val _isNetworkAvailable = MutableStateFlow(false)
  val isNetworkAvailable: StateFlow<Boolean> = _isNetworkAvailable.asStateFlow()

  private val _currentSong = mutableStateOf<Song?>(null)
  val currentSong: State<Song?> = _currentSong

  init {
    _isNetworkAvailable.value =
      runCatching { networkConnectivity.isCurrentlyConnected() }.getOrDefault(true)

    viewModelScope.launch {
      networkConnectivity.networkStatus.collect { isConnected ->
        _isNetworkAvailable.value = isConnected
      }
    }
  }

  fun setCurrentSong(song: Song) {
    _currentSong.value = song
  }

  fun search(
    mediaId: String,
    title: String,
    artist: String,
    duration: Int,
    album: String? = null,
  ) {
    isLoading.value = true
    results.value = emptyList()
    searchJob?.cancel()
    searchJob =
      viewModelScope.launch(Dispatchers.IO) {
        lyricsHelper.getAllLyrics(mediaId, title, artist, duration, album) { result ->
          results.update { it + result }
        }
        isLoading.value = false
      }
  }

  fun cancelSearch() {
    searchJob?.cancel()
    searchJob = null
  }

  fun refetchLyrics(
    mediaMetadata: MediaMetadata,
    lyricsEntity: LyricsEntity?,
  ) {
    database.query {
      lyricsEntity?.let(::delete)
      val lyricsWithProvider = runBlocking { lyricsHelper.getLyrics(mediaMetadata) }
      upsert(
        LyricsEntity(
          mediaMetadata.id,
          lyricsWithProvider.lyrics.orEmpty(),
          lyricsWithProvider.providerName,
        )
      )
    }
  }
}
