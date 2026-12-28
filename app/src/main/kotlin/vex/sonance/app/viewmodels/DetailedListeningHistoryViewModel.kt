/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import vex.sonance.app.db.MusicDatabase

private const val DAY_MS = 24 * 60 * 60 * 1000L
private const val TOP_ITEMS_LIMIT = 20

/** Provides detailed 24-hour listening metrics and top played entities for a selected day. */
@HiltViewModel
class DetailedListeningHistoryViewModel
@Inject
constructor(database: MusicDatabase, savedStateHandle: SavedStateHandle) : ViewModel() {
  val startTimestamp: Long = savedStateHandle.get<String>("startTimestamp")?.toLongOrNull() ?: 0L
  private val endTimestamp = startTimestamp + DAY_MS

  val totalPlayTime =
    database
      .getTotalPlayTimeInRange(startTimestamp, endTimestamp)
      .map { it ?: 0L }
      .stateIn(viewModelScope, SharingStarted.Lazily, 0L)

  val uniqueSongsCount =
    database
      .getUniqueSongCountInRange(startTimestamp, endTimestamp)
      .stateIn(viewModelScope, SharingStarted.Lazily, 0)

  val uniqueArtistsCount =
    database
      .getUniqueArtistCountInRange(startTimestamp, endTimestamp)
      .stateIn(viewModelScope, SharingStarted.Lazily, 0)

  val uniqueAlbumsCount =
    database
      .getUniqueAlbumCountInRange(startTimestamp, endTimestamp)
      .stateIn(viewModelScope, SharingStarted.Lazily, 0)

  val mostPlayedSongs =
    database
      .mostPlayedSongsStats(
        fromTimeStamp = startTimestamp,
        toTimeStamp = endTimestamp,
        limit = TOP_ITEMS_LIMIT,
      )
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val mostPlayedArtists =
    database
      .mostPlayedArtists(
        fromTimeStamp = startTimestamp,
        toTimeStamp = endTimestamp,
        limit = TOP_ITEMS_LIMIT,
      )
      .map { artists -> artists.filter { it.artist.isYouTubeArtist } }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val mostPlayedAlbums =
    database
      .mostPlayedAlbums(
        fromTimeStamp = startTimestamp,
        toTimeStamp = endTimestamp,
        limit = TOP_ITEMS_LIMIT,
      )
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
}
