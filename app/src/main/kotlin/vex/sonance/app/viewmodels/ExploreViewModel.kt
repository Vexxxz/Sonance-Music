package vex.sonance.app.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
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
import vex.sonance.innertube.pages.ExplorePage

/** Loads the YouTube Music explore feed and prioritizes releases from played/bookmarked artists. */
@HiltViewModel
class ExploreViewModel
@Inject
constructor(
  @ApplicationContext val context: Context,
  val database: MusicDatabase,
) : ViewModel() {
  val explorePage = MutableStateFlow<ExplorePage?>(null)

  init {
    viewModelScope.launch(Dispatchers.IO) { loadExplorePage() }
  }

  private suspend fun loadExplorePage() {
    YouTube.explore()
      .onSuccess { page ->
        val hideExplicit = context.dataStore.get(HideExplicitKey, false)
        val rankedAlbums = prioritizeAlbumsByArtistAffinity(page.newReleaseAlbums)
        explorePage.value = page.copy(newReleaseAlbums = rankedAlbums.filterExplicit(hideExplicit))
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
