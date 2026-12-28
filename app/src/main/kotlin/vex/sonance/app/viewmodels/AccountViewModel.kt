package vex.sonance.app.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import vex.sonance.app.constants.HideYoutubeShortsKey
import vex.sonance.app.ui.utils.resize
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get
import vex.sonance.app.utils.reportException
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.filterYoutubeShorts
import vex.sonance.innertube.utils.completed

enum class AccountContentType {
  PLAYLISTS,
  ALBUMS,
  ARTISTS,
}

/** Provides the user's YouTube Music account playlists, liked albums, and library artists. */
@HiltViewModel
class AccountViewModel @Inject constructor(@ApplicationContext private val context: Context) :
  ViewModel() {
  val playlists = MutableStateFlow<List<PlaylistItem>?>(null)
  val albums = MutableStateFlow<List<AlbumItem>?>(null)
  val artists = MutableStateFlow<List<ArtistItem>?>(null)
  val selectedContentType = MutableStateFlow(AccountContentType.PLAYLISTS)

  init {
    loadInitialAccountLibrary()
    observeShortsFilterChanges()
  }

  fun setSelectedContentType(contentType: AccountContentType) {
    selectedContentType.value = contentType
  }

  private fun loadInitialAccountLibrary() {
    viewModelScope.launch {
      loadPlaylists()
      loadLikedAlbums()
      loadCorpusArtists()
    }
  }

  private suspend fun loadPlaylists() {
    val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)
    YouTube.library("FEmusic_liked_playlists")
      .completed()
      .onSuccess { page ->
        playlists.value =
          page.items
            .filterIsInstance<PlaylistItem>()
            .filterNot { it.id == "SE" }
            .filterYoutubeShorts(hideYoutubeShorts)
      }
      .onFailure(::reportException)
  }

  private suspend fun loadLikedAlbums() {
    YouTube.library("FEmusic_liked_albums")
      .completed()
      .onSuccess { page -> albums.value = page.items.filterIsInstance<AlbumItem>() }
      .onFailure(::reportException)
  }

  private suspend fun loadCorpusArtists() {
    YouTube.library("FEmusic_library_corpus_artists")
      .completed()
      .onSuccess { page ->
        artists.value =
          page.items.filterIsInstance<ArtistItem>().map { artist ->
            artist.copy(thumbnail = artist.thumbnail?.resize(1200, 1200))
          }
      }
      .onFailure(::reportException)
  }

  private fun observeShortsFilterChanges() {
    viewModelScope.launch(Dispatchers.IO) {
      context.dataStore.data
        .map { prefs -> runCatching { prefs[HideYoutubeShortsKey] }.getOrNull() ?: false }
        .distinctUntilChanged()
        .collect {
          if (playlists.value != null) {
            loadPlaylists()
          }
        }
    }
  }
}
