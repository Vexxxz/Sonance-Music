package vex.sonance.app.ui.screens.wrapped

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDateTime
import java.time.ZoneOffset
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.Artist
import vex.sonance.app.db.entities.PlaylistEntity
import vex.sonance.app.db.entities.PlaylistSongMap
import vex.sonance.app.ui.utils.resize
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.ArtistItem

/** ViewModel computing Sonance Rewind summaries and saving Rewind playlists. */
@HiltViewModel
class SonanceWrappedViewModel
@Inject
constructor(
  @ApplicationContext private val context: Context,
  val database: MusicDatabase,
) : ViewModel() {

  private val _selectedRange = MutableStateFlow(WrappedTimeRange.THIS_YEAR)
  val selectedRange: StateFlow<WrappedTimeRange> = _selectedRange.asStateFlow()

  private val _uiState = MutableStateFlow<WrappedUiState>(WrappedUiState.Loading)
  val uiState: StateFlow<WrappedUiState> = _uiState.asStateFlow()

  private val _isPlaylistSaving = MutableStateFlow(false)
  val isPlaylistSaving: StateFlow<Boolean> = _isPlaylistSaving.asStateFlow()

  private val _playlistSaved = MutableStateFlow(false)
  val playlistSaved: StateFlow<Boolean> = _playlistSaved.asStateFlow()

  private var thumbnailFetchJob: Job? = null

  init {
    loadWrappedData(WrappedTimeRange.THIS_YEAR)
  }

  fun setTimeRange(range: WrappedTimeRange) {
    if (_selectedRange.value == range) return
    _selectedRange.value = range
    loadWrappedData(range)
  }

  fun loadWrappedData(range: WrappedTimeRange) {
    viewModelScope.launch(Dispatchers.IO) {
      _uiState.value = WrappedUiState.Loading

      val (fromTimeStamp, toTimeStamp, yearLabel) = computeTimeBounds(range)
      val uniqueSongsCount = database.getUniqueSongCountInRange(fromTimeStamp, toTimeStamp).first()

      if (uniqueSongsCount < MIN_SONGS_REQUIRED) {
        val allTimeSongs = database.getUniqueSongCountInRange(0L, Long.MAX_VALUE).first()
        if (range != WrappedTimeRange.ALL_TIME && allTimeSongs >= MIN_SONGS_REQUIRED) {
          _selectedRange.value = WrappedTimeRange.ALL_TIME
          loadWrappedData(WrappedTimeRange.ALL_TIME)
          return@launch
        }
        _uiState.value =
          WrappedUiState.InsufficientData(
            songsPlayed = uniqueSongsCount,
            minSongsRequired = MIN_SONGS_REQUIRED,
          )
        return@launch
      }

      val totalPlayTimeMs =
        database.getTotalPlayTimeInRange(fromTimeStamp, toTimeStamp).first() ?: 0L
      val uniqueArtistsCount =
        database.getUniqueArtistCountInRange(fromTimeStamp, toTimeStamp).first()
      val uniqueAlbumsCount =
        database.getUniqueAlbumCountInRange(fromTimeStamp, toTimeStamp).first()

      val topSongsStats =
        database
          .mostPlayedSongsStats(
            fromTimeStamp = fromTimeStamp,
            limit = 50,
            toTimeStamp = toTimeStamp,
          )
          .first()
      val topSongs =
        database
          .mostPlayedSongs(fromTimeStamp = fromTimeStamp, limit = 50, toTimeStamp = toTimeStamp)
          .first()
      val topArtists =
        database
          .mostPlayedArtists(fromTimeStamp = fromTimeStamp, limit = 10, toTimeStamp = toTimeStamp)
          .first()
      val topAlbums =
        database
          .mostPlayedAlbums(fromTimeStamp = fromTimeStamp, limit = 10, toTimeStamp = toTimeStamp)
          .first()

      val topSong = topSongs.firstOrNull()
      val topSongStat =
        topSongsStats.firstOrNull { it.id == topSong?.id } ?: topSongsStats.firstOrNull()
      val topArtist = topArtists.firstOrNull()
      val totalMinutes = totalPlayTimeMs / 60000L

      val wrappedData =
        WrappedData(
          timeRange = range,
          yearLabel = yearLabel,
          totalPlayTimeMs = totalPlayTimeMs,
          totalMinutes = totalMinutes,
          uniqueSongsCount = uniqueSongsCount,
          uniqueArtistsCount = uniqueArtistsCount,
          uniqueAlbumsCount = uniqueAlbumsCount,
          topSong = topSong,
          topSongStats = topSongStat,
          top5Songs = topSongs.take(5),
          top5SongsStats = topSongsStats.take(5),
          topArtist = topArtist,
          top5Artists = topArtists.take(5),
          topAlbum = topAlbums.firstOrNull(),
          top5Albums = topAlbums.take(5),
          dominantVibe =
            resolveDominantVibe(
              totalMinutes = totalMinutes,
              totalPlayTimeMs = totalPlayTimeMs,
              uniqueArtistsCount = uniqueArtistsCount,
              uniqueSongsCount = uniqueSongsCount,
              topArtist = topArtist,
            ),
        )

      _uiState.value = WrappedUiState.Ready(wrappedData)
      enrichMissingArtistThumbnails(range, wrappedData.top5Artists)
    }
  }

  private fun computeTimeBounds(range: WrappedTimeRange): Triple<Long, Long, String> {
    val now = LocalDateTime.now()
    return when (range) {
      WrappedTimeRange.THIS_YEAR -> {
        val start = now.withDayOfYear(1).withHour(0).withMinute(0).withSecond(0)
        Triple(start.toEpochMillis(), now.toEpochMillis(), now.year.toString())
      }
      WrappedTimeRange.LAST_YEAR -> {
        val lastYear = now.minusYears(1)
        val start = lastYear.withDayOfYear(1).withHour(0).withMinute(0).withSecond(0)
        val end =
          lastYear.withMonth(12).withDayOfMonth(31).withHour(23).withMinute(59).withSecond(59)
        Triple(start.toEpochMillis(), end.toEpochMillis(), lastYear.year.toString())
      }
      WrappedTimeRange.ALL_TIME -> Triple(0L, now.toEpochMillis(), "All-Time")
    }
  }

  private fun resolveDominantVibe(
    totalMinutes: Long,
    totalPlayTimeMs: Long,
    uniqueArtistsCount: Int,
    uniqueSongsCount: Int,
    topArtist: Artist?,
  ): String =
    when {
      totalMinutes > 5000L -> "Certified Audiophile"
      uniqueArtistsCount > 30 -> "Musical Nomad"
      uniqueSongsCount > 100 -> "Infinite Playlist Curator"
      topArtist != null && (topArtist.timeListened ?: 0) > (totalPlayTimeMs / 3) ->
        "Devoted Superfan"
      else -> "Sonic Explorer"
    }

  private fun enrichMissingArtistThumbnails(range: WrappedTimeRange, artists: List<Artist>) {
    val missing = artists.filter { it.thumbnailUrl.isNullOrBlank() && it.title.isNotBlank() }
    if (missing.isEmpty()) return

    thumbnailFetchJob?.cancel()
    thumbnailFetchJob =
      viewModelScope.launch(Dispatchers.IO) {
        val resolved = coroutineScope {
          missing.map { artist ->
            async {
              resolveArtistThumbnail(artist)?.takeIf { it.isNotBlank() }?.let { artist.id to it }
            }
          }
        }
          .awaitAll()
          .filterNotNull()
          .toMap()

        if (resolved.isEmpty()) return@launch
        val current = _uiState.value as? WrappedUiState.Ready ?: return@launch
        if (current.data.timeRange != range) return@launch

        fun Artist.withResolvedThumb(): Artist =
          resolved[id]?.let { url -> copy(artist = artist.copy(thumbnailUrl = url)) } ?: this

        _uiState.value =
          WrappedUiState.Ready(
            current.data.copy(
              topArtist = current.data.topArtist?.withResolvedThumb(),
              top5Artists = current.data.top5Artists.map { it.withResolvedThumb() },
            )
          )
      }
  }

  private suspend fun resolveArtistThumbnail(artist: Artist): String? {
    if (artist.artist.isYouTubeArtist) {
      val artistPage = YouTube.artist(artist.id).getOrNull()
      val pageThumb = artistPage?.artist?.thumbnail?.resize(544, 544)
      if (!pageThumb.isNullOrBlank() && artistPage != null) {
        runCatching { database.update(artist.artist, artistPage) }
        return pageThumb
      }
    }

    val candidates =
      YouTube.search(artist.title, YouTube.SearchFilter.FILTER_ARTIST)
        .getOrNull()
        ?.items
        ?.filterIsInstance<ArtistItem>()
        .orEmpty()
    val matched =
      candidates.firstOrNull { it.title.equals(artist.title, ignoreCase = true) }
        ?: candidates.firstOrNull()
    val searchThumb = matched?.thumbnail?.resize(544, 544) ?: return null
    if (searchThumb.isBlank()) return null

    runCatching {
      database.update(
        artist.artist.copy(thumbnailUrl = searchThumb, lastUpdateTime = LocalDateTime.now())
      )
    }
    return searchThumb
  }

  fun createWrappedPlaylist(data: WrappedData, onComplete: (Boolean) -> Unit) {
    if (_isPlaylistSaving.value) return
    _isPlaylistSaving.value = true

    viewModelScope.launch(Dispatchers.IO) {
      val success = runCatching {
        val playlistEntity =
          PlaylistEntity(
            name = "Your ${data.yearLabel} Rewind",
            bookmarkedAt = LocalDateTime.now(),
            isLocal = true,
            isEditable = true,
          )
        database.insert(playlistEntity)

        val fromTimestamp =
          if (data.timeRange == WrappedTimeRange.ALL_TIME) 0L
          else LocalDateTime.now().withDayOfYear(1).withHour(0).withMinute(0).toEpochMillis()

        val songsToInsert =
          if (data.top5Songs.isNotEmpty()) {
            database.mostPlayedSongs(fromTimeStamp = fromTimestamp, limit = 50).first().ifEmpty {
              data.top5Songs
            }
          } else {
            emptyList()
          }

        songsToInsert.take(50).forEachIndexed { index, song ->
          database.insert(
            PlaylistSongMap(playlistId = playlistEntity.id, songId = song.id, position = index)
          )
        }
      }
        .isSuccess

      if (success) _playlistSaved.value = true
      _isPlaylistSaving.value = false
      withContext(Dispatchers.Main) { onComplete(success) }
    }
  }

  private fun LocalDateTime.toEpochMillis(): Long = toInstant(ZoneOffset.UTC).toEpochMilli()

  private companion object {
    const val MIN_SONGS_REQUIRED = 3
  }
}
