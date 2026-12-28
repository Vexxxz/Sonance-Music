package vex.sonance.dsp.data

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import vex.sonance.dsp.core.models.ParametricEQ
import vex.sonance.dsp.core.models.SavedEQProfile

/** Persists saved parametric EQ profiles and the active profile selection in SharedPreferences. */
@Singleton
class EQProfileRepository @Inject constructor(@param:ApplicationContext context: Context) {
  private val prefs: SharedPreferences =
    context.getSharedPreferences("nanosonic_eq_profiles", Context.MODE_PRIVATE)

  private val json = Json {
    ignoreUnknownKeys = true
    prettyPrint = true
  }

  private val _profiles = MutableStateFlow<List<SavedEQProfile>>(emptyList())
  val profiles: StateFlow<List<SavedEQProfile>> = _profiles.asStateFlow()

  private val _activeProfile = MutableStateFlow<SavedEQProfile?>(null)
  val activeProfile: StateFlow<SavedEQProfile?> = _activeProfile.asStateFlow()

  companion object {
    private const val KEY_PROFILES = "eq_profiles"
    private const val KEY_ACTIVE_PROFILE_ID = "active_profile_id"
    private const val TAG = "EQProfileRepository"
  }

  init {
    loadProfiles()
  }

  private fun loadProfiles() {
    try {
      val profilesJson = prefs.getString(KEY_PROFILES, null) ?: return
      val loadedProfiles = json.decodeFromString<List<SavedEQProfile>>(profilesJson)
      _profiles.value = loadedProfiles

      val activeId = prefs.getString(KEY_ACTIVE_PROFILE_ID, null)
      _activeProfile.value = loadedProfiles.find { it.id == activeId }
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error loading EQ profiles")
      _profiles.value = emptyList()
      _activeProfile.value = null
    }
  }

  private fun persistProfiles(profiles: List<SavedEQProfile>) {
    val profilesJson = json.encodeToString<List<SavedEQProfile>>(profiles)
    prefs.edit().putString(KEY_PROFILES, profilesJson).apply()
    _profiles.value = profiles
  }

  private fun clearActiveProfile() {
    _activeProfile.value = null
    prefs.edit().remove(KEY_ACTIVE_PROFILE_ID).apply()
  }

  suspend fun saveProfile(profile: SavedEQProfile) =
    withContext(Dispatchers.IO) {
      val currentProfiles = _profiles.value.toMutableList()
      val existingIndex = currentProfiles.indexOfFirst { it.id == profile.id }

      if (existingIndex >= 0) {
        currentProfiles[existingIndex] = profile
      } else {
        currentProfiles.add(profile)
      }

      persistProfiles(currentProfiles)
    }

  suspend fun deleteProfile(profileId: String) =
    withContext(Dispatchers.IO) {
      val currentProfiles = _profiles.value.filterNot { it.id == profileId }
      persistProfiles(currentProfiles)

      if (_activeProfile.value?.id == profileId) {
        clearActiveProfile()
      }
    }

  suspend fun setActiveProfile(profileId: String?) =
    withContext(Dispatchers.IO) {
      if (profileId == null) {
        clearActiveProfile()
        return@withContext
      }

      _activeProfile.value = _profiles.value.find { it.id == profileId }
      prefs.edit().putString(KEY_ACTIVE_PROFILE_ID, profileId).apply()
    }

  fun getAllProfiles(): List<SavedEQProfile> = _profiles.value

  fun getActiveProfile(): SavedEQProfile? = _activeProfile.value

  suspend fun importCustomProfile(name: String, parametricEQ: ParametricEQ) =
    withContext(Dispatchers.IO) {
      val id = "custom_${System.currentTimeMillis()}_${name.hashCode()}"
      val customProfile =
        SavedEQProfile(
          id = id,
          name = name,
          deviceModel = name,
          bands = parametricEQ.bands,
          preamp = parametricEQ.preamp,
          isActive = false,
          isCustom = true,
        )
      saveProfile(customProfile)
    }

  fun getSortedProfiles(): List<SavedEQProfile> =
    _profiles.value.filter { it.isCustom }.sortedByDescending { it.addedTimestamp }
}
