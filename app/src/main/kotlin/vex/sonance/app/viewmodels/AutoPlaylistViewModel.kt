package vex.sonance.app.viewmodels

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vex.sonance.app.constants.DownloadedSongSortDescendingKey
import vex.sonance.app.constants.DownloadedSongSortTypeKey
import vex.sonance.app.constants.ExportDirectoryUriKey
import vex.sonance.app.constants.ExportedSongIdsKey
import vex.sonance.app.constants.HideExplicitKey
import vex.sonance.app.constants.HideVideoSongsKey
import vex.sonance.app.constants.SongSortDescendingKey
import vex.sonance.app.constants.SongSortType
import vex.sonance.app.constants.SongSortTypeKey
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.Song
import vex.sonance.app.extensions.filterExplicit
import vex.sonance.app.extensions.filterVideoSongs
import vex.sonance.app.extensions.toEnum
import vex.sonance.app.localmedia.ExportDirectoryAccessState
import vex.sonance.app.localmedia.ExportedAudioScanner
import vex.sonance.app.localmedia.ExportedScanResult
import vex.sonance.app.utils.SyncUtils
import vex.sonance.app.utils.dataStore

private data class AutoPlaylistQueryParams(
  val sortType: SongSortType,
  val descending: Boolean,
  val hideExplicit: Boolean,
  val hideVideoSongs: Boolean,
  val exportedSongIds: String,
  val exportDirectoryUri: String,
)

private data class ExportScanTrigger(
  val directoryUri: String,
  val exportedSongIds: String,
  val refreshNonce: Int,
)

/** ViewModel backing auto-generated playlists such as liked, downloaded, uploaded, and exported. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AutoPlaylistViewModel
@Inject
constructor(
  @ApplicationContext context: Context,
  private val database: MusicDatabase,
  savedStateHandle: SavedStateHandle,
  private val syncUtils: SyncUtils,
  private val exportedAudioScanner: ExportedAudioScanner,
) : ViewModel() {
  val playlist = savedStateHandle.get<String>("playlist")!!

  private val isDownloadedPlaylist = playlist == "downloaded"
  private val isExportedPlaylist = playlist == "exported"
  private val sortTypeKey = if (isDownloadedPlaylist) DownloadedSongSortTypeKey else SongSortTypeKey
  private val sortDescendingKey =
    if (isDownloadedPlaylist) DownloadedSongSortDescendingKey else SongSortDescendingKey

  private val _isRefreshing = MutableStateFlow(false)
  val isRefreshing = _isRefreshing.asStateFlow()

  private val _exportAccessState = MutableStateFlow(ExportDirectoryAccessState.NOT_CONFIGURED)
  val exportAccessState = _exportAccessState.asStateFlow()

  private val _isExportScanSettled = MutableStateFlow(!isExportedPlaylist)
  val isExportScanSettled = _isExportScanSettled.asStateFlow()

  private val _exportRefreshNonce = MutableStateFlow(0)

  private val prefsFlow =
    context.dataStore.data
      .map { prefs ->
        AutoPlaylistQueryParams(
          sortType = prefs.readSafe(sortTypeKey).toEnum(SongSortType.CREATE_DATE),
          descending = prefs.readSafe(sortDescendingKey) ?: true,
          hideExplicit = prefs.readSafe(HideExplicitKey) ?: false,
          hideVideoSongs = prefs.readSafe(HideVideoSongsKey) ?: false,
          exportedSongIds = prefs.readSafe(ExportedSongIdsKey) ?: "",
          exportDirectoryUri = prefs.readSafe(ExportDirectoryUriKey) ?: "",
        )
      }
      .distinctUntilChanged()

  private val exportedFolderScanFlow: Flow<ExportedScanResult> =
    if (!isExportedPlaylist) {
      flowOf(ExportedScanResult(ExportDirectoryAccessState.NOT_CONFIGURED, emptyList()))
    } else {
      combine(prefsFlow, _exportRefreshNonce) { params, nonce ->
          ExportScanTrigger(
            directoryUri = params.exportDirectoryUri,
            exportedSongIds = params.exportedSongIds,
            refreshNonce = nonce,
          )
        }
        .distinctUntilChanged()
        .flatMapLatest { trigger ->
          flow {
            val result = exportedAudioScanner.scan(trigger.directoryUri)
            _exportAccessState.value = result.accessState
            _isExportScanSettled.value = true
            _isRefreshing.value = false
            emit(result)
          }
        }
    }

  val likedSongs =
    if (isExportedPlaylist) {
        combine(
          exportedFolderScanFlow,
          prefsFlow.map { it.sortType to it.descending }.distinctUntilChanged(),
        ) { scanResult, (sortType, descending) ->
          ExportedAudioScanner.sortExportedSongs(scanResult.songs, sortType, descending)
        }
      } else {
        prefsFlow.flatMapLatest { params ->
          sourceFlow(params).map { songs ->
            songs.filterExplicit(params.hideExplicit).filterVideoSongs(params.hideVideoSongs)
          }
        }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  private fun sourceFlow(params: AutoPlaylistQueryParams): Flow<List<Song>> =
    when (playlist) {
      "liked" -> database.likedSongs(params.sortType, params.descending)
      "downloaded" -> database.downloadedSongs(params.sortType, params.descending)
      "uploaded" -> database.uploadedSongs(params.sortType, params.descending)
      else -> flowOf(emptyList())
    }

  private fun <T> Preferences.readSafe(key: Preferences.Key<T>): T? =
    try {
      this[key]
    } catch (_: Exception) {
      null
    }

  fun syncLikedSongs() {
    viewModelScope.launch(Dispatchers.IO) { syncUtils.syncLikedSongs() }
  }

  fun syncUploadedSongs() {
    viewModelScope.launch(Dispatchers.IO) { syncUtils.syncUploadedSongs() }
  }

  fun updateExportDirectoryUri(uri: Uri) {
    viewModelScope.launch(Dispatchers.IO) {
      exportedAudioScanner.saveExportDirectoryUri(uri)
      _exportRefreshNonce.value += 1
    }
  }

  fun refreshExportedSongs() {
    if (!isExportedPlaylist) return
    _exportRefreshNonce.value += 1
  }

  fun refresh() {
    viewModelScope.launch(Dispatchers.IO) {
      _isRefreshing.value = true
      var keepRefreshingUntilScan = false
      try {
        when (playlist) {
          "liked" -> syncUtils.syncLikedSongsSuspend()
          "uploaded" -> syncUtils.syncUploadedSongsSuspend()
          "exported" -> {
            keepRefreshingUntilScan = true
            _exportRefreshNonce.value += 1
          }
        }
      } finally {
        if (!keepRefreshingUntilScan) {
          _isRefreshing.value = false
        }
      }
    }
  }
}
