package vex.sonance.app.ui.screens.equalizer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.InputStream
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import vex.sonance.dsp.controller.DspController
import vex.sonance.dsp.core.parser.ParametricEQParser
import vex.sonance.dsp.data.EQProfileRepository

/** Manages parametric EQ profile selection, deletion, and text-file imports. */
@HiltViewModel
class EQViewModel
@Inject
constructor(
  private val eqProfileRepository: EQProfileRepository,
  private val dspController: DspController,
) : ViewModel() {

  private val _state = MutableStateFlow(EQState())
  val state: StateFlow<EQState> = _state.asStateFlow()

  init {
    observeProfiles()
  }

  private fun observeProfiles() {
    viewModelScope.launch {
      eqProfileRepository.profiles.collect {
        val sortedProfiles = eqProfileRepository.getSortedProfiles()
        _state.update { it.copy(profiles = sortedProfiles) }
      }
    }

    viewModelScope.launch {
      eqProfileRepository.activeProfile.collect { activeProfile ->
        _state.update { it.copy(activeProfileId = activeProfile?.id) }
      }
    }
  }

  fun selectProfile(profileId: String?) {
    viewModelScope.launch {
      if (profileId == null) {
        dspController.disableEqualizer()
        eqProfileRepository.setActiveProfile(null)
        return@launch
      }

      val profile = _state.value.profiles.find { it.id == profileId } ?: return@launch
      dspController
        .applyProfile(profile)
        .onSuccess { eqProfileRepository.setActiveProfile(profileId) }
        .onFailure { error ->
          _state.update { it.copy(error = error.message ?: "Unknown error") }
        }
    }
  }

  fun clearError() {
    _state.update { it.copy(error = null) }
  }

  fun deleteProfile(profileId: String) {
    viewModelScope.launch { eqProfileRepository.deleteProfile(profileId) }
  }

  fun importCustomProfile(
    fileName: String,
    inputStream: InputStream,
    onSuccess: () -> Unit,
    onError: (Exception) -> Unit,
  ) {
    viewModelScope.launch {
      try {
        val content = inputStream.bufferedReader().use { it.readText() }
        val parametricEQ = ParametricEQParser.parseText(content)
        val validationErrors = ParametricEQParser.validate(parametricEQ)
        if (validationErrors.isNotEmpty()) {
          onError(Exception("Invalid EQ file: ${validationErrors.first()}"))
          return@launch
        }

        val profileName = fileName.removeSuffix(".txt")
        eqProfileRepository.importCustomProfile(profileName, parametricEQ)
        _state.update { it.copy(importStatus = "Successfully imported $profileName") }
        onSuccess()
      } catch (e: Exception) {
        onError(Exception("Failed to import EQ profile: ${e.message}"))
      }
    }
  }
}
