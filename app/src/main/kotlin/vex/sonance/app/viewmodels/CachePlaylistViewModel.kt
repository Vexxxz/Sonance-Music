package vex.sonance.app.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.datasource.cache.SimpleCache
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import vex.sonance.app.constants.HideExplicitKey
import vex.sonance.app.constants.HideVideoSongsKey
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.Song
import vex.sonance.app.di.DownloadCache
import vex.sonance.app.di.PlayerCache
import vex.sonance.app.extensions.filterExplicit
import vex.sonance.app.extensions.filterVideoSongs
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get

/** ViewModel tracking songs fully buffered in the player cache but not explicitly downloaded. */
@HiltViewModel
class CachePlaylistViewModel
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val database: MusicDatabase,
  @PlayerCache private val playerCache: SimpleCache,
  @DownloadCache private val downloadCache: SimpleCache,
) : ViewModel() {

  private val _cachedSongs = MutableStateFlow<List<Song>>(emptyList())
  val cachedSongs: StateFlow<List<Song>> = _cachedSongs

  init {
    viewModelScope.launch {
      while (isActive) {
        refreshCachedSongs()
        delay(CACHE_POLL_INTERVAL_MS)
      }
    }
  }

  private suspend fun refreshCachedSongs() {
    val hideExplicit = context.dataStore.get(HideExplicitKey, false)
    val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
    val pureCacheIds = playerCache.keys.toSet() - downloadCache.keys.toSet()

    val songs =
      if (pureCacheIds.isEmpty()) emptyList() else database.getSongsByIds(pureCacheIds.toList())

    val completeSongs = songs.filter { song ->
      val contentLength = song.format?.contentLength ?: return@filter false
      playerCache.isCached(song.song.id, 0, contentLength)
    }

    if (completeSongs.isNotEmpty()) {
      val now = LocalDateTime.now()
      database.query {
        completeSongs.forEach { song ->
          if (song.song.dateDownload == null) {
            update(song.song.copy(dateDownload = now))
          }
        }
      }
    }

    _cachedSongs.value =
      completeSongs
        .filter { it.song.dateDownload != null }
        .sortedByDescending { it.song.dateDownload }
        .filterExplicit(hideExplicit)
        .filterVideoSongs(hideVideoSongs)
  }

  fun removeSongFromCache(songId: String) {
    playerCache.removeResource(songId)
  }

  private companion object {
    const val CACHE_POLL_INTERVAL_MS = 1000L
  }
}
