package vex.sonance.app.viewmodels

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vex.sonance.app.artistvideo.ArtistVideoCanvasProvider
import vex.sonance.app.constants.HideExplicitKey
import vex.sonance.app.constants.HideVideoSongsKey
import vex.sonance.app.constants.HideYoutubeShortsKey
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.extensions.filterExplicit
import vex.sonance.app.extensions.filterExplicitAlbums
import vex.sonance.app.extensions.filterVideoSongs as filterVideoSongsLocal
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get
import vex.sonance.app.utils.reportException
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.filterExplicit
import vex.sonance.innertube.models.filterVideoSongs
import vex.sonance.innertube.models.filterYoutubeShorts
import vex.sonance.innertube.pages.ArtistPage

/** Coordinates artist catalog loading, content filtering, and motion canvas discovery. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ArtistViewModel
@Inject
constructor(
  @ApplicationContext private val context: Context,
  database: MusicDatabase,
  savedStateHandle: SavedStateHandle,
) : ViewModel() {
  val artistId = savedStateHandle.get<String>("artistId")!!
  var artistPage by mutableStateOf<ArtistPage?>(null)

  private val _artistVideoUrl = MutableStateFlow<String?>(null)
  val artistVideoUrl: StateFlow<String?> = _artistVideoUrl

  private val _artistVideoSong = MutableStateFlow<SongItem?>(null)
  val artistVideoSong: StateFlow<SongItem?> = _artistVideoSong

  val libraryArtist = database.artist(artistId).stateIn(viewModelScope, SharingStarted.Lazily, null)

  val librarySongs =
    context.dataStore.data
      .map { prefs -> prefs.boolFlag(HideExplicitKey) to prefs.boolFlag(HideVideoSongsKey) }
      .distinctUntilChanged()
      .flatMapLatest { (hideExplicit, hideVideoSongs) ->
        database.artistSongsPreview(artistId).map {
          it.filterExplicit(hideExplicit).filterVideoSongsLocal(hideVideoSongs)
        }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val libraryAlbums =
    context.dataStore.data
      .map { prefs -> prefs.boolFlag(HideExplicitKey) }
      .distinctUntilChanged()
      .flatMapLatest { hideExplicit ->
        database.artistAlbumsPreview(artistId).map { it.filterExplicitAlbums(hideExplicit) }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  init {
    observeFilterPreferences()
  }

  fun fetchArtistsFromYTM() {
    if (artistId.startsWith("LOCAL_ARTIST_")) return

    viewModelScope.launch {
      val hideExplicit = context.dataStore.get(HideExplicitKey, false)
      val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
      val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)

      YouTube.artist(artistId)
        .onSuccess { page ->
          artistPage = applyContentFilters(page, hideExplicit, hideVideoSongs, hideYoutubeShorts)
          resolveArtistMotionCanvas(page)
        }
        .onFailure(::reportException)
    }
  }

  private fun observeFilterPreferences() {
    viewModelScope.launch {
      context.dataStore.data
        .map { prefs ->
          Triple(
            prefs.boolFlag(HideExplicitKey),
            prefs.boolFlag(HideVideoSongsKey),
            prefs.boolFlag(HideYoutubeShortsKey),
          )
        }
        .distinctUntilChanged()
        .collect { fetchArtistsFromYTM() }
    }
  }

  private fun applyContentFilters(
    page: ArtistPage,
    hideExplicit: Boolean,
    hideVideoSongs: Boolean,
    hideYoutubeShorts: Boolean,
  ): ArtistPage {
    val filteredSections =
      page.sections
        .map { section ->
          section.copy(
            items =
              section.items
                .filterExplicit(hideExplicit)
                .filterVideoSongs(hideVideoSongs)
                .filterYoutubeShorts(hideYoutubeShorts)
          )
        }
        .filter { it.items.isNotEmpty() }
    return page.copy(sections = filteredSections)
  }

  private suspend fun resolveArtistMotionCanvas(page: ArtistPage) {
    val topSongsSection = page.sections.find { it.items.firstOrNull() is SongItem } ?: return
    val artistName = page.artist.title
    for (item in topSongsSection.items) {
      if (item !is SongItem) continue
      val canvas = ArtistVideoCanvasProvider.getBySongArtist(song = item.title, artist = artistName)
      if (canvas?.preferredAnimationUrl != null) {
        _artistVideoUrl.value = canvas.preferredAnimationUrl
        _artistVideoSong.value = item
        return
      }
    }
  }

  private fun Preferences.boolFlag(key: Preferences.Key<Boolean>): Boolean =
    runCatching { this[key] }.getOrNull() ?: false
}
