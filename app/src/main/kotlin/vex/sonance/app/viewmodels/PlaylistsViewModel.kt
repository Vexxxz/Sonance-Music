@file:OptIn(ExperimentalCoroutinesApi::class)

package vex.sonance.app.viewmodels

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vex.sonance.app.constants.AddToPlaylistSortDescendingKey
import vex.sonance.app.constants.AddToPlaylistSortTypeKey
import vex.sonance.app.constants.PlaylistSortType
import vex.sonance.app.constants.SpotifySpDcKey
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.extensions.toEnum
import vex.sonance.app.spotify.SpotifyLiveStore
import vex.sonance.app.spotify.models.SpotifyPlaylist
import vex.sonance.app.spotify.models.SpotifyPlaylistTracksRef
import vex.sonance.app.spotifyimport.SpotifyImportRepository
import vex.sonance.app.utils.SyncUtils
import vex.sonance.app.utils.dataStore

/** Provides local and Spotify playlists for playlist pickers and add-to-playlist sheets. */
@HiltViewModel
class PlaylistsViewModel
@Inject
constructor(
  @ApplicationContext context: Context,
  private val database: MusicDatabase,
  private val syncUtils: SyncUtils,
  private val spotifyLiveStore: SpotifyLiveStore,
  private val spotifyImportRepository: SpotifyImportRepository,
) : ViewModel() {
  val allPlaylists =
    context.dataStore.data
      .map { prefs ->
        val sortType =
          prefs.readPreferenceOrNull(AddToPlaylistSortTypeKey).toEnum(PlaylistSortType.CREATE_DATE)
        val descending = prefs.readPreferenceOrNull(AddToPlaylistSortDescendingKey) ?: true
        sortType to descending
      }
      .distinctUntilChanged()
      .flatMapLatest { (sortType, descending) -> database.playlists(sortType, descending) }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  private val _spotifyPlaylists = MutableStateFlow<List<SpotifyPlaylist>>(emptyList())
  val spotifyPlaylists: StateFlow<List<SpotifyPlaylist>> = _spotifyPlaylists.asStateFlow()

  private val _isSpotifyAuthenticated = MutableStateFlow(false)
  val isSpotifyAuthenticated: StateFlow<Boolean> = _isSpotifyAuthenticated.asStateFlow()

  private var countHydrationJob: Job? = null

  init {
    val snapshot = spotifyLiveStore.ensureDiskCacheLoaded()
    (spotifyLiveStore.cachedPlaylists ?: snapshot?.playlists)
      ?.takeIf { it.isNotEmpty() }
      ?.let { cached -> _spotifyPlaylists.value = spotifyLiveStore.applyCachedCounts(cached) }

    viewModelScope.launch(Dispatchers.IO) {
      context.dataStore.data
        .map { prefs -> prefs[SpotifySpDcKey].orEmpty() }
        .distinctUntilChanged()
        .collect { spDc -> syncSpotifySession(spDc) }
    }
  }

  private suspend fun syncSpotifySession(spDc: String) {
    val authenticated = spDc.isNotBlank()
    _isSpotifyAuthenticated.value = authenticated
    if (!authenticated) {
      countHydrationJob?.cancel()
      _spotifyPlaylists.value = emptyList()
      return
    }

    try {
      val fetched = spotifyImportRepository.fetchAllSpotifyPlaylistsFast()
      _spotifyPlaylists.value = fetched
      hydrateMissingPlaylistCounts(fetched)
    } catch (_: Exception) {
      if (_spotifyPlaylists.value.isEmpty()) {
        val fallback = spotifyLiveStore.cachedPlaylists.orEmpty()
        _spotifyPlaylists.value = spotifyLiveStore.applyCachedCounts(fallback)
      }
      hydrateMissingPlaylistCounts(_spotifyPlaylists.value)
    }
  }

  private fun hydrateMissingPlaylistCounts(playlists: List<SpotifyPlaylist>) {
    if (playlists.none { (it.tracks?.total ?: 0) <= 0 }) return
    countHydrationJob?.cancel()
    countHydrationJob =
      viewModelScope.launch(Dispatchers.IO) {
        spotifyImportRepository.hydrateMissingPlaylistCounts(playlists) { id, total ->
          updateSpotifyPlaylistCount(id, total)
        }
      }
  }

  private fun updateSpotifyPlaylistCount(playlistId: String, total: Int) {
    _spotifyPlaylists.update { list ->
      list.map { playlist ->
        if (playlist.id == playlistId) {
          playlist.copy(
            tracks = SpotifyPlaylistTracksRef(total = total, href = playlist.tracks?.href)
          )
        } else {
          playlist
        }
      }
    }
  }

  suspend fun addSongToSpotify(playlistId: String, title: String, artist: String?): Result<String> {
    val result = spotifyImportRepository.addSongToSpotify(playlistId, title, artist)
    if (result.isSuccess && playlistId != "SPOTIFY_LIKED_SONGS" && playlistId != "liked") {
      val targetId = playlistId.removePrefix("SPOTIFY_PLAYLIST_")
      spotifyLiveStore.getTotalCount(targetId)?.let { cachedTotal ->
        updateSpotifyPlaylistCount(targetId, cachedTotal)
      }
    }
    return result
  }

  suspend fun findLocalDuplicateCounts(
    playlistIds: List<String>,
    songIds: List<String>,
  ): Map<String, Int> {
    val distinctSongIds = songIds.filter { it.isNotBlank() }.distinct()
    if (playlistIds.isEmpty() || distinctSongIds.isEmpty()) return emptyMap()
    return withContext(Dispatchers.IO) {
      buildMap {
        playlistIds.forEach { playlistId ->
          val count = database.playlistDuplicates(playlistId, distinctSongIds).size
          if (count > 0) put(playlistId, count)
        }
      }
    }
  }

  suspend fun findSpotifyDuplicateCounts(
    playlistIds: List<String>,
    songIds: List<String>,
    includeLiked: Boolean = true,
  ): Map<String, Int> {
    val distinctSongIds = songIds.filter { it.isNotBlank() }.distinct()
    if (distinctSongIds.isEmpty() || (!includeLiked && playlistIds.isEmpty())) return emptyMap()
    return withContext(Dispatchers.IO) {
      val resolvedSongs =
        database.getSongsByIds(distinctSongIds).ifEmpty {
          distinctSongIds.mapNotNull { database.getSongById(it) }
        }
      if (resolvedSongs.isEmpty()) return@withContext emptyMap()

      val targets =
        resolvedSongs.mapNotNull { song ->
          val title = normalizeMatchText(song.song.title)
          if (title.isEmpty()) null
          else title to song.artists.map { normalizeMatchText(it.name) }.filter { it.isNotEmpty() }.toSet()
        }
      if (targets.isEmpty()) return@withContext emptyMap()

      fun countTrackMatches(playlistKey: String): Int {
        val tracks = spotifyLiveStore.getTracks(playlistKey).orEmpty()
        if (tracks.isEmpty()) return 0
        val normalizedTracks =
          tracks.mapNotNull { track ->
            val title = normalizeMatchText(track.name)
            if (title.isEmpty()) null
            else title to track.artists.map { normalizeMatchText(it.name) }.filter { it.isNotEmpty() }.toSet()
          }
        return targets.count { (targetTitle, targetArtists) ->
          normalizedTracks.any { (trackTitle, trackArtists) ->
            trackTitle == targetTitle &&
              (targetArtists.isEmpty() ||
                trackArtists.isEmpty() ||
                targetArtists.any { it in trackArtists })
          }
        }
      }

      buildMap {
        if (includeLiked) {
          val likedMatches = countTrackMatches("liked")
          if (likedMatches > 0) put("SPOTIFY_LIKED_SONGS", likedMatches)
        }
        playlistIds.forEach { playlistId ->
          val matches = countTrackMatches(playlistId)
          if (matches > 0) put(playlistId, matches)
        }
      }
    }
  }

  private fun normalizeMatchText(value: String): String =
    value.trim().lowercase().replace(Regex("""\s+"""), " ")

  suspend fun sync() {
    syncUtils.syncSavedPlaylists()
  }

  private inline fun <T> Preferences.readPreferenceOrNull(key: Preferences.Key<T>): T? =
    runCatching {
      this[key]
    }
    .getOrNull()
}
