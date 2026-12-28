package vex.sonance.app.ui.screens.equalizer

import vex.sonance.dsp.core.models.SavedEQProfile

/** UI state for the quick equalizer profile selector dialog. */
data class EQState(
  val profiles: List<SavedEQProfile> = emptyList(),
  val activeProfileId: String? = null,
  val importStatus: String? = null,
  val error: String? = null,
)
