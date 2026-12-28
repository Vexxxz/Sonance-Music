/*
 * EchoMusic (2026)
 * © Chartreux Westia — github.com/koiverse
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package vex.sonance.app.spotifyimport

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import vex.sonance.app.utils.reportException

/** ViewModel managing Spotify account authentication and session state. */
@HiltViewModel
class SpotifyImportViewModel @Inject constructor(private val repository: SpotifyImportRepository) :
  ViewModel() {
  private val _uiState = MutableStateFlow(SpotifyImportUiState(isLoading = true))
  val uiState: StateFlow<SpotifyImportUiState> = _uiState.asStateFlow()

  init {
    restoreSession()
  }

  fun restoreSession() {
    viewModelScope.launch(Dispatchers.IO) {
      runCatching { repository.restoreSession() }
        .onSuccess { session ->
          _uiState.update {
            it.copy(
              isAuthenticated = session.isAuthenticated,
              accountName = session.accountName,
              accountAvatarUrl = session.accountAvatarUrl,
              isLoading = false,
            )
          }
        }
        .onFailure { handleFailure(it, clearAuth = true) }
    }
  }

  fun connectWithCookies(spDc: String, spKey: String) {
    if (spDc.isBlank()) return
    viewModelScope.launch(Dispatchers.IO) {
      _uiState.update { it.copy(isLoading = true, errorMessage = null) }
      runCatching { repository.connectWithCookies(spDc = spDc, spKey = spKey) }
        .onSuccess { session ->
          _uiState.update {
            it.copy(
              isAuthenticated = true,
              accountName = session.accountName,
              accountAvatarUrl = session.accountAvatarUrl,
              isLoading = false,
              loginCompleted = true,
            )
          }
        }
        .onFailure { handleFailure(it) }
    }
  }

  fun logout() {
    if (uiState.value.isLoading) return
    viewModelScope.launch(Dispatchers.IO) {
      _uiState.update { it.copy(isLoading = true, errorMessage = null) }
      runCatching { repository.logout() }
        .onSuccess { _uiState.update { SpotifyImportUiState() } }
        .onFailure { handleFailure(it) }
    }
  }

  fun consumeLoginCompleted() {
    _uiState.update { it.copy(loginCompleted = false) }
  }

  fun dismissError() {
    _uiState.update { it.copy(errorMessage = null) }
  }

  private fun handleFailure(error: Throwable, clearAuth: Boolean = false) {
    if (error is CancellationException) throw error
    reportException(error)
    _uiState.update { state ->
      state.copy(
        isAuthenticated = if (clearAuth) false else state.isAuthenticated,
        isLoading = false,
        errorMessage = error.message,
      )
    }
  }
}
