package vex.sonance.app.viewmodels

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.text.Collator
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import vex.sonance.app.constants.HideVideoSongsKey
import vex.sonance.app.constants.PlaylistSongSortDescendingKey
import vex.sonance.app.constants.PlaylistSongSortType
import vex.sonance.app.constants.PlaylistSongSortTypeKey
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.PlaylistSong
import vex.sonance.app.extensions.reversed
import vex.sonance.app.extensions.toEnum
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.spotifyimport.SpotifyImportRepository
import vex.sonance.app.utils.SyncUtils
import vex.sonance.app.utils.dataStore
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.WatchEndpoint

/** ViewModel managing a local or synced playlist, sorting, suggestions, and Spotify sync. */
@HiltViewModel
class LocalPlaylistViewModel
@Inject
constructor(
  @ApplicationContext context: Context,
  private val database: MusicDatabase,
  private val syncUtils: SyncUtils,
  val spotifyImportRepository: SpotifyImportRepository,
  savedStateHandle: SavedStateHandle,
) : ViewModel() {
  val playlistId = savedStateHandle.get<String>("playlistId")!!
  val playlist = database.playlist(playlistId).stateIn(viewModelScope, SharingStarted.Lazily, null)

  private val sortPrefsFlow =
    context.dataStore.data
      .map { prefs ->
        val sortType = runCatching {
          prefs[PlaylistSongSortTypeKey]
        }
          .getOrNull()
          .toEnum(PlaylistSongSortType.CUSTOM)
        val sortDesc = runCatching { prefs[PlaylistSongSortDescendingKey] }.getOrNull() ?: true
        val hideVideo = runCatching { prefs[HideVideoSongsKey] }.getOrNull() ?: false
        Triple(sortType, sortDesc, hideVideo)
      }
      .distinctUntilChanged()

  val playlistSongs: StateFlow<List<PlaylistSong>> =
    combine(database.playlistSongs(playlistId), sortPrefsFlow) { songs, (sortType, desc, hideVideo)
        ->
        sortPlaylistSongs(songs, sortType, desc, hideVideo)
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  private val _suggestions = MutableStateFlow<List<SongItem>>(emptyList())
  val suggestions = _suggestions.asStateFlow()

  val isSpotifySyncing = MutableStateFlow(false)

  private var hasFetchedSuggestions = false

  init {
    viewModelScope.launch {
      val current = playlist.first { it != null } ?: return@launch
      current.playlist.browseId?.let { browseId -> syncUtils.syncPlaylist(browseId, playlistId) }
      val id = current.playlist.id
      if (id.startsWith("SPOTIFY_PLAYLIST_") || id == "SPOTIFY_LIKED_SONGS") {
        syncWithSpotify()
      }
    }

    viewModelScope.launch { normalizePositions() }
  }

  private fun sortPlaylistSongs(
    songs: List<PlaylistSong>,
    sortType: PlaylistSongSortType,
    sortDescending: Boolean,
    hideVideoSongs: Boolean,
  ): List<PlaylistSong> {
    val visible = if (hideVideoSongs) songs.filterNot { it.song.song.isVideo } else songs
    val collator by lazy {
      Collator.getInstance(Locale.getDefault()).apply { strength = Collator.PRIMARY }
    }
    val sorted =
      when (sortType) {
        PlaylistSongSortType.CUSTOM -> visible
        PlaylistSongSortType.CREATE_DATE -> visible.sortedBy { it.map.id }
        PlaylistSongSortType.NAME ->
          visible.sortedWith(compareBy(collator) { it.song.song.title.trim() })
        PlaylistSongSortType.ARTIST ->
          visible.sortedWith(
            compareBy(collator) { item: PlaylistSong ->
                item.song.artists.joinToString(", ") { it.name }.trim()
              }
              .thenBy(collator) { it.song.album?.title.orEmpty().trim() }
              .thenBy(collator) { it.song.song.title.trim() }
          )
        PlaylistSongSortType.PLAY_TIME -> visible.sortedBy { it.song.song.totalPlayTime }
      }
    return sorted.reversed(sortDescending && sortType != PlaylistSongSortType.CUSTOM)
  }

  private suspend fun normalizePositions() {
    val ordered = playlistSongs.first().sortedWith(compareBy({ it.map.position }, { it.map.id }))
    database.transaction {
      ordered.forEachIndexed { index, playlistSong ->
        if (playlistSong.map.position != index) {
          update(playlistSong.map.copy(position = index))
        }
      }
    }
  }

  fun fetchSuggestions() {
    if (hasFetchedSuggestions) return
    hasFetchedSuggestions = true

    viewModelScope.launch(Dispatchers.IO) {
      val songs = playlistSongs.value
      val seedSongId = songs.lastOrNull()?.song?.song?.id.orEmpty()
      if (seedSongId.isEmpty()) return@launch

      YouTube.next(WatchEndpoint(videoId = seedSongId)).onSuccess { nextResult ->
        val existingIds = songs.mapTo(HashSet()) { it.song.song.id }
        _suggestions.value =
          nextResult.items.filterIsInstance<SongItem>().filterNot { it.id in existingIds }.take(10)
      }
    }
  }

  fun addSuggestedSong(song: SongItem) {
    viewModelScope.launch(Dispatchers.IO) { addSongToCurrentPlaylist(song) }
  }

  suspend fun searchSongsForPlaylist(query: String): List<SongItem> =
    withContext(Dispatchers.IO) {
      val trimmed = query.trim()
      if (trimmed.length < 2) return@withContext emptyList()
      val existingIds = playlistSongs.value.mapTo(HashSet()) { it.song.song.id }
      YouTube.search(trimmed, YouTube.SearchFilter.FILTER_SONG)
        .getOrNull()
        ?.items
        ?.filterIsInstance<SongItem>()
        ?.filterNot { it.id in existingIds }
        .orEmpty()
        .distinctBy { it.id }
    }

  suspend fun addSongToCurrentPlaylist(song: SongItem): Result<Unit> =
    withContext(Dispatchers.IO) {
      runCatching {
        val currentPlaylist =
          playlist.value
            ?: database.getPlaylistById(playlistId)
            ?: error("Playlist tidak ditemukan")
        val duplicates = database.playlistDuplicates(currentPlaylist.id, listOf(song.id))
        if (duplicates.isEmpty()) {
          database.transaction {
            insert(song.toMediaMetadata())
            addSongToPlaylist(currentPlaylist, listOf(song.id))
          }
        }
        _suggestions.value = _suggestions.value.filterNot { it.id == song.id }
      }
    }

  suspend fun syncWithSpotify(): Boolean {
    isSpotifySyncing.value = true
    return try {
      spotifyImportRepository.syncPlaylistFast(playlistId)
      true
    } catch (e: Exception) {
      Timber.e(e, "Spotify sync error")
      false
    } finally {
      isSpotifySyncing.value = false
    }
  }
}
