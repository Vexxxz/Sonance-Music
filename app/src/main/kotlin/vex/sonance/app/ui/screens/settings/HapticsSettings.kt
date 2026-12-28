/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.ui.screens.settings

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import vex.sonance.app.R
import vex.sonance.app.constants.EnableClickHapticsKey
import vex.sonance.app.constants.EnableHapticsKey
import vex.sonance.app.constants.EnableLongPressHapticsKey
import vex.sonance.app.constants.EnableScrollEdgeHapticsKey
import vex.sonance.app.constants.EnableSliderHapticsKey
import vex.sonance.app.constants.HapticIntensity
import vex.sonance.app.constants.HapticIntensityKey
import vex.sonance.app.ui.component.StageSegmentedTabs
import vex.sonance.app.ui.component.StageSettingsGroup
import vex.sonance.app.ui.component.StageSettingsScaffold
import vex.sonance.app.ui.component.StageSettingsToggleRow
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.rememberPreference

private data class HapticInteractionOption(
  val iconRes: Int,
  val titleRes: Int,
  val subtitleRes: Int,
  val checked: Boolean,
  val onCheckedChange: (Boolean) -> Unit,
)

/** Settings screen for tactile feedback strength and per-gesture triggers. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HapticsSettings(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
  @Suppress("UNUSED_PARAMETER") activity: Activity,
  @Suppress("UNUSED_PARAMETER") snackbarHostState: SnackbarHostState,
  highlightKey: String? = null,
) {
  val highlightMatch = highlightKey?.lowercase()
  val (enableHaptics, onEnableHapticsChange) =
    rememberPreference(EnableHapticsKey, defaultValue = false)

  StageSettingsScaffold(
    kicker = stringResource(R.string.haptics),
    title = stringResource(R.string.haptics),
    navController = navController,
  ) {
    StageSettingsGroup(title = stringResource(R.string.haptic_section_response)) {
      StageSettingsToggleRow(
        iconRes = R.drawable.vibration,
        title = stringResource(R.string.enable_haptics),
        subtitle = stringResource(R.string.enable_haptics_desc),
        checked = enableHaptics,
        onCheckedChange = onEnableHapticsChange,
        selected = highlightMatch?.contains("haptic") == true,
      )
    }

    if (enableHaptics) {
      HapticStrengthSection()
      HapticInteractionsSection()
    }
  }
}

@Composable
private fun HapticStrengthSection() {
  val colors = SonanceStageTokens.colors
  val (hapticIntensityName, onHapticIntensityChange) =
    rememberPreference(HapticIntensityKey, defaultValue = HapticIntensity.MEDIUM.name)
  val hapticIntensity =
    remember(hapticIntensityName) { HapticIntensity.fromName(hapticIntensityName) }
  val options =
    listOf(
      HapticIntensity.LIGHT to stringResource(R.string.haptic_intensity_light),
      HapticIntensity.MEDIUM to stringResource(R.string.haptic_intensity_medium),
      HapticIntensity.STRONG to stringResource(R.string.haptic_intensity_strong),
    )
  val labelMap = options.toMap()

  StageSettingsGroup(
    title = stringResource(R.string.haptic_section_strength),
    badge = labelMap[hapticIntensity],
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .clip(SonanceStageTokens.shapes.row)
          .background(colors.sleeve)
          .border(1.dp, colors.border, SonanceStageTokens.shapes.row)
          .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = stringResource(R.string.haptics_intensity),
        style = SonanceStageTokens.type.title.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
        color = colors.inkPrimary,
      )
      Text(
        text = stringResource(R.string.haptics_intensity_desc),
        style = SonanceStageTokens.type.caption,
        color = colors.inkSecondary,
      )
      StageSegmentedTabs(
        items = options.map { it.first },
        selectedItem = hapticIntensity,
        onSelect = { onHapticIntensityChange(it.name) },
        labelProvider = { labelMap[it].orEmpty() },
        modifier = Modifier.fillMaxWidth(),
      )
    }
  }
}

@Composable
private fun HapticInteractionsSection() {
  val (enableClickHaptics, onEnableClickHapticsChange) =
    rememberPreference(EnableClickHapticsKey, defaultValue = true)
  val (enableLongPressHaptics, onEnableLongPressHapticsChange) =
    rememberPreference(EnableLongPressHapticsKey, defaultValue = true)
  val (enableScrollEdgeHaptics, onEnableScrollEdgeHapticsChange) =
    rememberPreference(EnableScrollEdgeHapticsKey, defaultValue = true)
  val (enableSliderHaptics, onEnableSliderHapticsChange) =
    rememberPreference(EnableSliderHapticsKey, defaultValue = true)

  val options =
    listOf(
      HapticInteractionOption(
        R.drawable.radio_button_checked,
        R.string.haptic_click_feedback,
        R.string.haptic_click_feedback_desc,
        enableClickHaptics,
        onEnableClickHapticsChange,
      ),
      HapticInteractionOption(
        R.drawable.drag_handle,
        R.string.haptic_long_press_feedback,
        R.string.haptic_long_press_feedback_desc,
        enableLongPressHaptics,
        onEnableLongPressHapticsChange,
      ),
      HapticInteractionOption(
        R.drawable.swipe,
        R.string.haptic_scroll_edge_feedback,
        R.string.haptic_scroll_edge_feedback_desc,
        enableScrollEdgeHaptics,
        onEnableScrollEdgeHapticsChange,
      ),
      HapticInteractionOption(
        R.drawable.sliders,
        R.string.haptic_slider_feedback,
        R.string.haptic_slider_feedback_desc,
        enableSliderHaptics,
        onEnableSliderHapticsChange,
      ),
    )

  StageSettingsGroup(title = stringResource(R.string.haptic_section_interactions)) {
    options.forEach { option ->
      StageSettingsToggleRow(
        iconRes = option.iconRes,
        title = stringResource(option.titleRes),
        subtitle = stringResource(option.subtitleRes),
        checked = option.checked,
        onCheckedChange = option.onCheckedChange,
      )
    }
  }
}
