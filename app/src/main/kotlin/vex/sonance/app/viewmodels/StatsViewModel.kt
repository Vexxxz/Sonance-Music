package vex.sonance.app.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneOffset
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vex.sonance.app.constants.HideVideoSongsKey
import vex.sonance.app.constants.statToPeriod
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.Album
import vex.sonance.app.db.entities.Artist
import vex.sonance.app.ui.screens.OptionStats
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.reportException
import vex.sonance.innertube.YouTube

/** Aggregates listening statistics and refreshes stale artist/album metadata on demand. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatsViewModel
@Inject
constructor(
  @ApplicationContext private val context: Context,
  val database: MusicDatabase,
) : ViewModel() {
  val selectedOption = MutableStateFlow(OptionStats.CONTINUOUS)
  val indexChips = MutableStateFlow(0)

  private val periodRange =
    combine(selectedOption, indexChips) { selection, index ->
      computePeriodBounds(selection, index)
    }

  private val hideVideoSongsFlow =
    context.dataStore.data
      .map { prefs -> runCatching { prefs[HideVideoSongsKey] }.getOrNull() ?: false }
      .distinctUntilChanged()

  val totalPlayTime =
    periodRange
      .flatMapLatest { (from, to) -> database.getTotalPlayTimeInRange(from, to) }
      .map { it ?: 0L }
      .stateIn(viewModelScope, SharingStarted.Lazily, 0L)

  val allTimePlayTime =
    database
      .getTotalPlayTimeInRange(0, Long.MAX_VALUE)
      .map { it ?: 0L }
      .stateIn(viewModelScope, SharingStarted.Lazily, 0L)

  val uniqueSongsCount =
    periodRange
      .flatMapLatest { (from, to) -> database.getUniqueSongCountInRange(from, to) }
      .stateIn(viewModelScope, SharingStarted.Lazily, 0)

  val uniqueArtistsCount =
    periodRange
      .flatMapLatest { (from, to) -> database.getUniqueArtistCountInRange(from, to) }
      .stateIn(viewModelScope, SharingStarted.Lazily, 0)

  val uniqueAlbumsCount =
    periodRange
      .flatMapLatest { (from, to) -> database.getUniqueAlbumCountInRange(from, to) }
      .stateIn(viewModelScope, SharingStarted.Lazily, 0)

  val allTimeSongsCount =
    database
      .getUniqueSongCountInRange(0, Long.MAX_VALUE)
      .stateIn(viewModelScope, SharingStarted.Lazily, 0)

  val allTimeArtistsCount =
    database
      .getUniqueArtistCountInRange(0, Long.MAX_VALUE)
      .stateIn(viewModelScope, SharingStarted.Lazily, 0)

  val allTimeAlbumsCount =
    database
      .getUniqueAlbumCountInRange(0, Long.MAX_VALUE)
      .stateIn(viewModelScope, SharingStarted.Lazily, 0)

  val mostPlayedSongsStats =
    combine(periodRange, hideVideoSongsFlow) { range, hideVideo -> range to hideVideo }
      .flatMapLatest { (range, hideVideo) ->
        database
          .mostPlayedSongsStats(fromTimeStamp = range.first, limit = -1, toTimeStamp = range.second)
          .map { songs -> if (hideVideo) songs.filterNot { it.isVideo } else songs }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val mostPlayedSongs =
    combine(periodRange, hideVideoSongsFlow) { range, hideVideo -> range to hideVideo }
      .flatMapLatest { (range, hideVideo) ->
        database
          .mostPlayedSongs(fromTimeStamp = range.first, limit = -1, toTimeStamp = range.second)
          .map { songs -> if (hideVideo) songs.filterNot { it.song.isVideo } else songs }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val mostPlayedArtists =
    periodRange
      .flatMapLatest { (from, to) ->
        database.mostPlayedArtists(from, limit = -1, toTimeStamp = to).map { artists ->
          artists.filter { it.artist.isYouTubeArtist }
        }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val mostPlayedAlbums =
    periodRange
      .flatMapLatest { (from, to) -> database.mostPlayedAlbums(from, limit = -1, toTimeStamp = to) }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val firstEvent = database.firstEvent().stateIn(viewModelScope, SharingStarted.Lazily, null)

  init {
    viewModelScope.launch { mostPlayedArtists.collect(::refreshStaleArtists) }
    viewModelScope.launch { mostPlayedAlbums.collect(::refreshEmptyAlbums) }
  }

  private fun computePeriodBounds(selection: OptionStats, index: Int): Pair<Long, Long> {
    val fromTimestamp = statToPeriod(selection, index)
    val toTimestamp =
      if (selection == OptionStats.CONTINUOUS || index == 0) {
        LocalDateTime.now().toInstant(ZoneOffset.UTC).toEpochMilli()
      } else {
        statToPeriod(selection, index - 1)
      }
    return fromTimestamp to toTimestamp
  }

  private suspend fun refreshStaleArtists(artists: List<Artist>) {
    val now = LocalDateTime.now()
    artists
      .map { it.artist }
      .filter {
        it.thumbnailUrl == null || Duration.between(it.lastUpdateTime, now) > Duration.ofDays(10)
      }
      .forEach { artist ->
        YouTube.artist(artist.id).onSuccess { artistPage ->
          database.query { update(artist, artistPage) }
        }
      }
  }

  private suspend fun refreshEmptyAlbums(albums: List<Album>) {
    albums
      .filter { it.album.songCount == 0 }
      .forEach { album ->
        YouTube.album(album.id)
          .onSuccess { albumPage ->
            database.query { update(album.album, albumPage, album.artists) }
          }
          .onFailure { error ->
            reportException(error)
            if (error.message?.contains("NOT_FOUND") == true) {
              database.query { delete(album.album) }
            }
          }
      }
  }
}
