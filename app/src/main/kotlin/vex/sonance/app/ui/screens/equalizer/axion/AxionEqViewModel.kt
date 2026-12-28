package vex.sonance.app.ui.screens.equalizer.axion

import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vex.sonance.dsp.controller.DspController
import vex.sonance.dsp.core.models.FilterType
import vex.sonance.dsp.core.models.ParametricEQBand
import vex.sonance.dsp.core.models.SavedEQProfile
import vex.sonance.dsp.data.EQProfileRepository

private const val LIVE_TUNING_PROFILE_ID = "echo_tuning"
private const val AUTOEQ_DEVICE_PREFIX = "AutoEq"
private const val MAX_AUTOEQ_PRESETS = 5

/** Manages 5/10-band studio equalizer state, presets, custom profiles, and DSP updates. */
@HiltViewModel
class AxionEqViewModel
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val dspController: DspController,
  private val eqProfileRepository: EQProfileRepository,
) : ViewModel() {

  private val prefs = context.getSharedPreferences("echo_eq_prefs", Context.MODE_PRIVATE)
  private val bandFrequencies =
    doubleArrayOf(31.0, 62.0, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16000.0)

  private val _enabled = MutableStateFlow(prefs.getBoolean("enabled", false))
  val enabled = _enabled.asStateFlow()

  private val _bandGains = MutableStateFlow(FloatArray(10) { prefs.getFloat("band_$it", 0f) })
  val bandGains = _bandGains.asStateFlow()

  private val _mode = MutableStateFlow(prefs.getInt("mode", 0))
  val mode = _mode.asStateFlow()

  private val _isDirty = MutableStateFlow(false)
  val isDirty = _isDirty.asStateFlow()

  private val _activeProfileTitle =
    MutableStateFlow(prefs.getString("active_profile_title", "Pure Flat") ?: "Pure Flat")
  val activeProfileTitle = _activeProfileTitle.asStateFlow()

  val customProfiles =
    eqProfileRepository.profiles
      .map { profiles ->
        profiles
          .filter { it.isCustom && it.id != LIVE_TUNING_PROFILE_ID }
          .sortedByDescending { it.addedTimestamp }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  init {
    if (_enabled.value) {
      applyToService()
    }
  }

  fun setEnabled(enabled: Boolean) {
    _enabled.value = enabled
    prefs.edit().putBoolean("enabled", enabled).apply()
    if (enabled) {
      applyToService()
    } else {
      viewModelScope.launch { eqProfileRepository.setActiveProfile(null) }
      dspController.disableEqualizer()
    }
  }

  fun setMode(mode: Int) {
    _mode.value = mode
    prefs.edit().putInt("mode", mode).apply()
    _isDirty.value = false
  }

  fun setBandGain(index: Int, gain: Float) {
    if (index !in _bandGains.value.indices) return
    val updated = _bandGains.value.copyOf().also { it[index] = gain }
    _bandGains.value = updated
    prefs.edit().putFloat("band_$index", gain).apply()
    markCustomTuning()
  }

  fun setMultipleBandsGains(indices: List<Int>, gain: Float) {
    val updated = _bandGains.value.copyOf()
    val editor = prefs.edit()
    for (idx in indices) {
      if (idx in updated.indices) {
        updated[idx] = gain
        editor.putFloat("band_$idx", gain)
      }
    }
    editor.apply()
    _bandGains.value = updated
    markCustomTuning()
  }

  fun setBandsGains(gains: FloatArray, fromUser: Boolean = false) {
    _bandGains.value = gains
    prefs.edit().apply { writeBandGains(gains) }.apply()
    _isDirty.value = fromUser
    if (fromUser) {
      _activeProfileTitle.value = "Tuning Kustom"
    }
    if (_enabled.value) {
      applyToService()
    }
  }

  fun applyPresetOrProfile(name: String, gains: FloatArray) {
    _bandGains.value = gains
    prefs
      .edit()
      .apply {
        writeBandGains(gains)
        putString("active_profile_title", name)
      }
      .apply()
    _activeProfileTitle.value = name
    _isDirty.value = false
    if (_enabled.value) {
      applyToService()
    }
  }

  fun applyAutoEqProfile(name: String, sourceLabel: String, gains: FloatArray) {
    _enabled.value = true
    prefs.edit().putBoolean("enabled", true).apply()
    applyPresetOrProfile(name, gains)

    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val existingAutoEq =
        eqProfileRepository
          .getAllProfiles()
          .filter { it.isCustom && it.deviceModel.startsWith(AUTOEQ_DEVICE_PREFIX) }
          .sortedByDescending { it.addedTimestamp }

      val matched = existingAutoEq.find { it.name == name }
      val profileId = matched?.id ?: "autoeq_${now}_${name.hashCode()}"
      val deviceLabel = "$AUTOEQ_DEVICE_PREFIX • $sourceLabel"
      val profile =
        SavedEQProfile(
          id = profileId,
          name = name,
          deviceModel = deviceLabel,
          bands = buildParametricBands(gains),
          preamp = 0.0,
          isCustom = true,
          isActive = true,
          addedTimestamp = now,
        )

      eqProfileRepository.saveProfile(profile)
      eqProfileRepository.setActiveProfile(profile.id)

      val overflowIds =
        eqProfileRepository
          .getAllProfiles()
          .filter { it.isCustom && it.deviceModel.startsWith(AUTOEQ_DEVICE_PREFIX) }
          .sortedByDescending { it.addedTimestamp }
          .drop(MAX_AUTOEQ_PRESETS)
          .map { it.id }
      overflowIds.forEach { eqProfileRepository.deleteProfile(it) }
    }
  }

  fun reset() {
    applyPresetOrProfile("Pure Flat", FloatArray(10) { 0f })
  }

  fun saveCustomProfile(name: String) {
    viewModelScope.launch {
      val profile =
        SavedEQProfile(
          id = "custom_${System.currentTimeMillis()}",
          name = name,
          deviceModel = "Equalizer",
          bands = buildParametricBands(_bandGains.value),
          preamp = 0.0,
          isCustom = true,
          isActive = true,
        )

      eqProfileRepository.saveProfile(profile)
      eqProfileRepository.setActiveProfile(profile.id)
      _activeProfileTitle.value = name
      prefs.edit().putString("active_profile_title", name).apply()
      _isDirty.value = false
    }
  }

  fun deleteProfiles(ids: List<String>) {
    viewModelScope.launch { ids.forEach { eqProfileRepository.deleteProfile(it) } }
  }

  private fun markCustomTuning() {
    _isDirty.value = true
    _activeProfileTitle.value = "Tuning Kustom"
    if (_enabled.value) {
      applyToService()
    }
  }

  private fun applyToService() {
    viewModelScope.launch {
      val profile =
        SavedEQProfile(
          id = LIVE_TUNING_PROFILE_ID,
          name = "Echo Tuning",
          deviceModel = "Equalizer",
          bands = buildParametricBands(_bandGains.value),
          preamp = 0.0,
          isCustom = false,
          isActive = true,
        )

      eqProfileRepository.saveProfile(profile)
      eqProfileRepository.setActiveProfile(profile.id)
      dspController.applyProfile(profile)
    }
  }

  private fun buildParametricBands(gains: FloatArray): List<ParametricEQBand> =
    gains.mapIndexed { index, rawGain ->
      ParametricEQBand(
        frequency = bandFrequencies[index],
        gain = rawGain.toDouble() / 50.0,
        q = 1.41,
        filterType = FilterType.PK,
        enabled = true,
      )
    }

  private fun SharedPreferences.Editor.writeBandGains(gains: FloatArray) {
    gains.forEachIndexed { index, value -> putFloat("band_$index", value) }
  }
}
