package vex.sonance.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.localmedia.LocalSongScanConfig
import vex.sonance.app.localmedia.LocalSongScanSummary
import vex.sonance.app.localmedia.LocalSongScanner
import vex.sonance.app.utils.reportException

/** Manages device audio scanning and exposes locally indexed songs. */
@HiltViewModel
class LocalSongsViewModel
@Inject
constructor(
  database: MusicDatabase,
  private val localSongScanner: LocalSongScanner,
) : ViewModel() {
  private val _scanState = MutableStateFlow(LocalSongsScanState())
  val scanState = _scanState.asStateFlow()

  val songs =
    database
      .localSongs()
      .stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
      )

  fun scanDevice(scanConfig: LocalSongScanConfig = LocalSongScanConfig()) {
    if (_scanState.value.isScanning) return

    viewModelScope.launch(Dispatchers.IO) {
      _scanState.update { it.copy(isScanning = true, errorMessage = null) }
      runCatching { localSongScanner.scanDevice(scanConfig) }
        .onSuccess { summary ->
          _scanState.value =
            LocalSongsScanState(
              isScanning = false,
              lastSummary = summary,
              errorMessage = null,
            )
        }
        .onFailure { error ->
          reportException(error)
          _scanState.update { it.copy(isScanning = false, errorMessage = error.message) }
        }
    }
  }
}

/** UI state representing an active or completed local media scan. */
data class LocalSongsScanState(
  val isScanning: Boolean = false,
  val lastSummary: LocalSongScanSummary? = null,
  val errorMessage: String? = null,
)
