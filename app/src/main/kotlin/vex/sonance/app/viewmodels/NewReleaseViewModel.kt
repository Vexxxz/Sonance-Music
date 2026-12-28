package vex.sonance.app.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import vex.sonance.app.constants.HideExplicitKey
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get
import vex.sonance.app.utils.reportException
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.filterExplicit

/** Loads new release albums and orders them by user artist affinity. */
@HiltViewModel
class NewReleaseViewModel
@Inject
constructor(
  @ApplicationContext val context: Context,
  private val database: MusicDatabase,
) : ViewModel() {
  private val _newReleaseAlbums = MutableStateFlow<List<AlbumItem>>(emptyList())
  val newReleaseAlbums = _newReleaseAlbums.asStateFlow()

  init {
    viewModelScope.launch { loadNewReleases() }
  }

  private suspend fun loadNewReleases() {
    YouTube.newReleaseAlbums()
      .onSuccess { albums ->
        val hideExplicit = context.dataStore.get(HideExplicitKey, false)
        _newReleaseAlbums.value =
          prioritizeAlbumsByArtistAffinity(albums).filterExplicit(hideExplicit)
      }
      .onFailure { reportException(it) }
  }

  private suspend fun prioritizeAlbumsByArtistAffinity(albums: List<AlbumItem>): List<AlbumItem> {
    val allArtists = database.allArtistsByPlayTime().first()
    val artistRankById = HashMap<String, Int>(allArtists.size)
    val favouriteRankById = HashMap<String, Int>()
    var favRank = 0
    allArtists.forEachIndexed { index, artist ->
      artistRankById[artist.id] = index
      if (artist.artist.bookmarkedAt != null) {
        favouriteRankById[artist.id] = favRank++
      }
    }

    return albums.sortedBy { album ->
      album.artists
        .orEmpty()
        .mapNotNull { it.id }
        .firstNotNullOfOrNull { artistId ->
          favouriteRankById[artistId] ?: artistRankById[artistId]
        } ?: Int.MAX_VALUE
    }
  }
}
