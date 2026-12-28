package vex.sonance.app.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import vex.sonance.app.constants.HideVideoSongsKey
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.Album
import vex.sonance.app.db.entities.Artist
import vex.sonance.app.db.entities.LocalItem
import vex.sonance.app.db.entities.Playlist
import vex.sonance.app.db.entities.Song
import vex.sonance.app.utils.dataStore

/** Queries local Room library entities across filter categories. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LocalSearchViewModel
@Inject
constructor(
  @ApplicationContext context: Context,
  private val database: MusicDatabase,
) : ViewModel() {
  val query = MutableStateFlow("")
  val filter = MutableStateFlow(LocalFilter.ALL)

  private val hideVideoSongsFlow: Flow<Boolean> =
    context.dataStore.data
      .map { prefs -> runCatching { prefs[HideVideoSongsKey] }.getOrNull() ?: false }
      .distinctUntilChanged()

  val result =
    combine(query, filter, hideVideoSongsFlow, ::Triple)
      .flatMapLatest { (currentQuery, currentFilter, hideVideoSongs) ->
        if (currentQuery.isEmpty()) {
          flowOf(LocalSearchResult("", currentFilter, emptyMap()))
        } else {
          queryLocalItems(currentQuery, currentFilter, hideVideoSongs).map { items ->
            LocalSearchResult(
              query = currentQuery,
              filter = currentFilter,
              map = items.groupBy { it.toFilterCategory() },
            )
          }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.Lazily,
        initialValue = LocalSearchResult("", filter.value, emptyMap()),
      )

  private fun queryLocalItems(
    currentQuery: String,
    currentFilter: LocalFilter,
    hideVideoSongs: Boolean,
  ): Flow<List<LocalItem>> =
    when (currentFilter) {
      LocalFilter.ALL ->
        combine(
          database.searchSongs(currentQuery, PREVIEW_SIZE),
          database.searchAlbums(currentQuery, PREVIEW_SIZE),
          database.searchArtists(currentQuery, PREVIEW_SIZE),
          database.searchPlaylists(currentQuery, PREVIEW_SIZE),
        ) { songs, albums, artists, playlists ->
          val visibleSongs = if (hideVideoSongs) songs.filterNot { it.song.isVideo } else songs
          visibleSongs + albums + artists + playlists
        }
      LocalFilter.SONG ->
        database.searchSongs(currentQuery).map { songs ->
          if (hideVideoSongs) songs.filterNot { it.song.isVideo } else songs
        }
      LocalFilter.ALBUM -> database.searchAlbums(currentQuery)
      LocalFilter.ARTIST -> database.searchArtists(currentQuery)
      LocalFilter.PLAYLIST -> database.searchPlaylists(currentQuery)
    }

  private fun LocalItem.toFilterCategory(): LocalFilter =
    when (this) {
      is Song -> LocalFilter.SONG
      is Album -> LocalFilter.ALBUM
      is Artist -> LocalFilter.ARTIST
      is Playlist -> LocalFilter.PLAYLIST
    }

  companion object {
    const val PREVIEW_SIZE = 3
  }
}

enum class LocalFilter {
  ALL,
  SONG,
  ALBUM,
  ARTIST,
  PLAYLIST,
}

data class LocalSearchResult(
  val query: String,
  val filter: LocalFilter,
  val map: Map<LocalFilter, List<LocalItem>>,
)
