package vex.sonance.app.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.Album
import vex.sonance.app.utils.AppleMusicAboutAlbum
import vex.sonance.app.utils.Wikipedia
import vex.sonance.app.utils.reportException
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.Run
import vex.sonance.innertube.pages.AlbumPage

/** Manages album metadata, track listing, and fallback descriptions for the album screen. */
@HiltViewModel
class AlbumViewModel
@Inject
constructor(
  private val database: MusicDatabase,
  savedStateHandle: SavedStateHandle,
) : ViewModel() {
  val albumId = savedStateHandle.get<String>("albumId")!!
  val playlistId = MutableStateFlow("")
  val albumWithSongs =
    database.albumWithSongs(albumId).stateIn(viewModelScope, SharingStarted.Eagerly, null)
  val isLoading = MutableStateFlow(true)
  val isError = MutableStateFlow(false)
  val errorMessage = MutableStateFlow<String?>(null)
  var otherVersions = MutableStateFlow<List<AlbumItem>>(emptyList())
  var releasesForYou = MutableStateFlow<List<AlbumItem>>(emptyList())
  var description = MutableStateFlow<String?>(null)
  var descriptionRuns = MutableStateFlow<List<Run>?>(null)

  init {
    fetchAlbum()
  }

  fun retry() {
    fetchAlbum()
  }

  private fun fetchAlbum() {
    viewModelScope.launch {
      isLoading.value = true
      isError.value = false
      errorMessage.value = null

      val cachedAlbum = database.album(albumId).first()
      cachedAlbum?.description?.let { description.value = it }

      if (albumId.startsWith("LOCAL_ALBUM_") || cachedAlbum?.album?.isLocal == true) {
        isLoading.value = false
        return@launch
      }

      YouTube.album(albumId)
        .onSuccess { page -> handleAlbumSuccess(page, cachedAlbum) }
        .onFailure { error -> handleAlbumFailure(error, cachedAlbum) }
    }
  }

  private fun handleAlbumSuccess(page: AlbumPage, cachedAlbum: Album?) {
    isLoading.value = false
    isError.value = false
    playlistId.value = page.album.playlistId
    otherVersions.value = page.otherVersions
    releasesForYou.value = page.releasesForYou
    page.description?.let { description.value = it }
    descriptionRuns.value = page.descriptionRuns

    database.transaction {
      if (cachedAlbum == null) {
        insert(page)
      } else {
        update(cachedAlbum.album, page, cachedAlbum.artists)
      }
    }

    fetchSingleArtistAvatarIfMissing(page)
    fetchFallbackDescriptionIfMissing(page, cachedAlbum)
  }

  private fun fetchSingleArtistAvatarIfMissing(page: AlbumPage) {
    val singleArtistId = page.album.artists?.singleOrNull()?.id ?: return
    viewModelScope.launch(Dispatchers.IO) {
      val artistEntity = database.getArtistById(singleArtistId)
      if (artistEntity?.thumbnailUrl != null) return@launch

      YouTube.artist(singleArtistId).onSuccess { artistPage ->
        database.query {
          getArtistById(singleArtistId)?.let { currentArtist -> update(currentArtist, artistPage) }
        }
      }
    }
  }

  private fun fetchFallbackDescriptionIfMissing(page: AlbumPage, cachedAlbum: Album?) {
    if (description.value != null || descriptionRuns.value != null) return

    viewModelScope.launch(Dispatchers.IO) {
      val artistName =
        cachedAlbum?.artists?.firstOrNull()?.name
          ?: database.albumWithSongs(albumId).first()?.artists?.firstOrNull()?.name

      val resolvedDescription =
        Wikipedia.fetchAlbumInfo(page.album.title, artistName)
          ?: AppleMusicAboutAlbum.fetchAlbumDescription(page.album.title, artistName)
          ?: return@launch

      description.value = resolvedDescription
      persistAlbumDescription(resolvedDescription)
    }
  }

  private suspend fun persistAlbumDescription(resolvedDescription: String) {
    val currentAlbum = database.album(albumId).first() ?: return
    database.query { update(currentAlbum.album.copy(description = resolvedDescription)) }
  }

  private fun handleAlbumFailure(error: Throwable, cachedAlbum: Album?) {
    isLoading.value = false
    isError.value = true
    errorMessage.value = error.localizedMessage ?: "Gagal memuat album"
    reportException(error)

    if (error.message?.contains("NOT_FOUND") == true) {
      cachedAlbum?.album?.let { albumToDelete -> database.query { delete(albumToDelete) } }
    }
  }
}
