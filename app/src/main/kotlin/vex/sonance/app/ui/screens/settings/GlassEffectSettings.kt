/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.ui.screens.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlin.math.abs
import kotlin.math.roundToInt
import vex.sonance.app.R
import vex.sonance.app.constants.LiquidGlassBlurRadiusKey
import vex.sonance.app.constants.LiquidGlassCardsEnabledKey
import vex.sonance.app.constants.LiquidGlassChromaticAberrationKey
import vex.sonance.app.constants.LiquidGlassControlsEnabledKey
import vex.sonance.app.constants.LiquidGlassDepthEffectKey
import vex.sonance.app.constants.LiquidGlassGlobalEnabledKey
import vex.sonance.app.constants.LiquidGlassLensAmountKey
import vex.sonance.app.constants.LiquidGlassLensHeightKey
import vex.sonance.app.constants.LiquidGlassMiniPlayerEnabledKey
import vex.sonance.app.constants.LiquidGlassNavBarEnabledKey
import vex.sonance.app.constants.LiquidGlassPlayerEnabledKey
import vex.sonance.app.constants.LiquidGlassSurfaceOpacityKey
import vex.sonance.app.constants.LiquidGlassSurfaceTintColorKey
import vex.sonance.app.constants.LiquidGlassTextColorKey
import vex.sonance.app.constants.LiquidGlassVibrancyKey
import vex.sonance.app.ui.component.ColorPickerDialog
import vex.sonance.app.ui.component.GlassEffectConfig
import vex.sonance.app.ui.component.GlassPreset
import vex.sonance.app.ui.component.LocalAppBackdrop
import vex.sonance.app.ui.component.LocalStaticGlassBackdrop
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageSegmentedTabs
import vex.sonance.app.ui.component.StageSettingsGroup
import vex.sonance.app.ui.component.StageSettingsScaffold
import vex.sonance.app.ui.component.StageSettingsSliderRow
import vex.sonance.app.ui.component.StageSettingsToggleRow
import vex.sonance.app.ui.component.StageStatusStrip
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.component.backdrop.backdrops.layerBackdrop
import vex.sonance.app.ui.component.backdrop.backdrops.rememberLayerBackdrop
import vex.sonance.app.ui.component.glassResolvedContentColor
import vex.sonance.app.ui.component.isGlassSupported
import vex.sonance.app.ui.component.liquidGlass
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.StageSurfaceRole
import vex.sonance.app.ui.theme.resolveStageCardSurface
import vex.sonance.app.ui.theme.stageCardSurface
import vex.sonance.app.utils.rememberPreference

private enum class GlassColorDialog {
  SURFACE_TINT,
  TEXT_COLOR,
}

/** Settings screen for configuring Liquid Glass optical profiles, refraction, and tinting. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassEffectSettings(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
) {
  val colors = SonanceStageTokens.colors
  val glassSupported = remember { isGlassSupported() }
  val lensSupported = remember { Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU }

  val (globalEnabled, onGlobalEnabledChange) =
    rememberPreference(LiquidGlassGlobalEnabledKey, defaultValue = false)
  val (vibrancy, onVibrancyChange) = rememberPreference(LiquidGlassVibrancyKey, defaultValue = 1f)
  val (blurRadius, onBlurRadiusChange) =
    rememberPreference(LiquidGlassBlurRadiusKey, defaultValue = 8f)
  val (lensHeight, onLensHeightChange) =
    rememberPreference(LiquidGlassLensHeightKey, defaultValue = 0.5f)
  val (lensAmount, onLensAmountChange) =
    rememberPreference(LiquidGlassLensAmountKey, defaultValue = 0.5f)
  val (chromaticAberration, onChromaticAberrationChange) =
    rememberPreference(LiquidGlassChromaticAberrationKey, defaultValue = true)
  val (depthEffect, onDepthEffectChange) =
    rememberPreference(LiquidGlassDepthEffectKey, defaultValue = true)
  val (surfaceTintColorInt, onSurfaceTintColorChange) =
    rememberPreference(LiquidGlassSurfaceTintColorKey, defaultValue = 0)
  val (surfaceOpacity, onSurfaceOpacityChange) =
    rememberPreference(LiquidGlassSurfaceOpacityKey, defaultValue = 0.4f)
  val (textColorInt, onTextColorChange) =
    rememberPreference(LiquidGlassTextColorKey, defaultValue = 0)
  val (playerEnabled, onPlayerEnabledChange) =
    rememberPreference(LiquidGlassPlayerEnabledKey, defaultValue = true)
  val (miniPlayerEnabled, onMiniPlayerEnabledChange) =
    rememberPreference(LiquidGlassMiniPlayerEnabledKey, defaultValue = true)
  val (navBarEnabled, onNavBarEnabledChange) =
    rememberPreference(LiquidGlassNavBarEnabledKey, defaultValue = true)
  val (cardsEnabled, onCardsEnabledChange) =
    rememberPreference(LiquidGlassCardsEnabledKey, defaultValue = true)
  val (controlsEnabled, onControlsEnabledChange) =
    rememberPreference(LiquidGlassControlsEnabledKey, defaultValue = true)

  val adaptiveTintColor = if (colors.isDark) Color(0xFF121212) else Color(0xFFFAFAFA)
  val surfaceTintColor =
    if (surfaceTintColorInt == 0) adaptiveTintColor else Color(surfaceTintColorInt)
  val adaptiveTextColor = if (colors.isDark) Color.White else Color.Black
  val textColor = if (textColorInt == 0) adaptiveTextColor else Color(textColorInt)

  val previewConfig =
    remember(
      globalEnabled,
      vibrancy,
      blurRadius,
      lensHeight,
      lensAmount,
      chromaticAberration,
      depthEffect,
      surfaceTintColorInt,
      surfaceOpacity,
      textColorInt,
      playerEnabled,
      miniPlayerEnabled,
      navBarEnabled,
      cardsEnabled,
      controlsEnabled,
    ) {
      GlassEffectConfig(
        globalEnabled = globalEnabled,
        vibrancy = vibrancy,
        blurRadius = blurRadius,
        lensHeight = lensHeight,
        lensAmount = lensAmount,
        chromaticAberration = chromaticAberration,
        depthEffect = depthEffect,
        surfaceTintColor =
          if (surfaceTintColorInt == 0) Color.Unspecified else Color(surfaceTintColorInt),
        surfaceOpacity = surfaceOpacity,
        textColor = if (textColorInt == 0) Color.Unspecified else Color(textColorInt),
        playerEnabled = playerEnabled,
        miniPlayerEnabled = miniPlayerEnabled,
        navBarEnabled = navBarEnabled,
        cardsEnabled = cardsEnabled,
        controlsEnabled = controlsEnabled,
      )
    }

  val activePreset =
    remember(
      blurRadius,
      vibrancy,
      lensHeight,
      lensAmount,
      surfaceOpacity,
      chromaticAberration,
      depthEffect,
    ) {
      GlassPreset.fromValues(
        blurRadius = blurRadius,
        vibrancy = vibrancy,
        lensHeight = lensHeight,
        lensAmount = lensAmount,
        surfaceOpacity = surfaceOpacity,
        chromaticAberration = chromaticAberration,
        depthEffect = depthEffect,
      )
    }

  val defaults = GlassEffectConfig.Default
  val hasCustomTuning =
    remember(
      vibrancy,
      blurRadius,
      lensHeight,
      lensAmount,
      chromaticAberration,
      depthEffect,
      surfaceTintColorInt,
      surfaceOpacity,
      textColorInt,
      playerEnabled,
      miniPlayerEnabled,
      navBarEnabled,
    ) {
      hasCustomGlassTuning(
        defaults = defaults,
        vibrancy = vibrancy,
        blurRadius = blurRadius,
        lensHeight = lensHeight,
        lensAmount = lensAmount,
        chromaticAberration = chromaticAberration,
        depthEffect = depthEffect,
        surfaceTintColorInt = surfaceTintColorInt,
        surfaceOpacity = surfaceOpacity,
        textColorInt = textColorInt,
        playerEnabled = playerEnabled,
        miniPlayerEnabled = miniPlayerEnabled,
        navBarEnabled = navBarEnabled,
      )
    }

  val applyPreset: (GlassPreset) -> Unit = { preset ->
    if (!globalEnabled) onGlobalEnabledChange(true)
    onBlurRadiusChange(preset.blurRadius)
    onVibrancyChange(preset.vibrancy)
    onLensHeightChange(preset.lensHeight)
    onLensAmountChange(preset.lensAmount)
    onSurfaceOpacityChange(preset.surfaceOpacity)
    onChromaticAberrationChange(preset.chromaticAberration)
    onDepthEffectChange(preset.depthEffect)
  }

  val resetToDefaults: () -> Unit = {
    onBlurRadiusChange(defaults.blurRadius)
    onVibrancyChange(defaults.vibrancy)
    onLensHeightChange(defaults.lensHeight)
    onLensAmountChange(defaults.lensAmount)
    onSurfaceOpacityChange(defaults.surfaceOpacity)
    onChromaticAberrationChange(defaults.chromaticAberration)
    onDepthEffectChange(defaults.depthEffect)
    onSurfaceTintColorChange(0)
    onTextColorChange(0)
    onPlayerEnabledChange(true)
    onMiniPlayerEnabledChange(true)
    onNavBarEnabledChange(true)
    onCardsEnabledChange(true)
    onControlsEnabledChange(true)
  }

  var activeColorDialog by rememberSaveable { mutableStateOf<GlassColorDialog?>(null) }

  GlassColorDialogs(
    activeDialog = activeColorDialog,
    surfaceTintColor = surfaceTintColor,
    textColor = textColor,
    onDismiss = { activeColorDialog = null },
    onSelectSurfaceTint = { colorInt ->
      onSurfaceTintColorChange(colorInt)
      activeColorDialog = null
    },
    onSelectTextColor = { colorInt ->
      onTextColorChange(colorInt)
      activeColorDialog = null
    },
  )

  StageSettingsScaffold(
    kicker = stringResource(R.string.glass_optical_profile),
    title = stringResource(R.string.liquid_glass_settings),
    navController = navController,
  ) {
    GlassLivePreviewCard(
      config = previewConfig,
      glassSupported = glassSupported,
      lensSupported = lensSupported,
    )

    GlassMainProfileSection(
      globalEnabled = globalEnabled,
      glassSupported = glassSupported,
      activePreset = activePreset,
      onGlobalEnabledChange = { enabled ->
        onGlobalEnabledChange(enabled)
        if (enabled) {
          onCardsEnabledChange(true)
          onControlsEnabledChange(true)
        }
      },
      onSelectPreset = applyPreset,
    )

    GlassComponentsSection(
      globalEnabled = globalEnabled,
      glassSupported = glassSupported,
      playerEnabled = playerEnabled,
      miniPlayerEnabled = miniPlayerEnabled,
      navBarEnabled = navBarEnabled,
      cardsEnabled = cardsEnabled,
      controlsEnabled = controlsEnabled,
      onPlayerEnabledChange = onPlayerEnabledChange,
      onMiniPlayerEnabledChange = onMiniPlayerEnabledChange,
      onNavBarEnabledChange = onNavBarEnabledChange,
      onCardsEnabledChange = onCardsEnabledChange,
      onControlsEnabledChange = onControlsEnabledChange,
    )

    GlassOpticsSection(
      controlsEnabled = globalEnabled && glassSupported,
      lensControlsEnabled = globalEnabled && glassSupported && lensSupported,
      blurRadius = blurRadius,
      vibrancy = vibrancy,
      surfaceOpacity = surfaceOpacity,
      lensHeight = lensHeight,
      lensAmount = lensAmount,
      chromaticAberration = chromaticAberration,
      depthEffect = depthEffect,
      onBlurRadiusChange = onBlurRadiusChange,
      onVibrancyChange = onVibrancyChange,
      onSurfaceOpacityChange = onSurfaceOpacityChange,
      onLensHeightChange = onLensHeightChange,
      onLensAmountChange = onLensAmountChange,
      onChromaticAberrationChange = onChromaticAberrationChange,
      onDepthEffectChange = onDepthEffectChange,
    )

    GlassAppearanceSection(
      surfaceTintColor = surfaceTintColor,
      isSurfaceTintAuto = surfaceTintColorInt == 0,
      textColor = textColor,
      isTextColorAuto = textColorInt == 0,
      hasCustomTuning = hasCustomTuning,
      onOpenSurfaceTint = { activeColorDialog = GlassColorDialog.SURFACE_TINT },
      onOpenTextColor = { activeColorDialog = GlassColorDialog.TEXT_COLOR },
      onReset = resetToDefaults,
    )

    Text(
      text = stringResource(R.string.liquid_glass_performance_warning),
      style = SonanceStageTokens.type.caption,
      color = colors.inkMuted,
      modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
    )
  }
}

@Composable
private fun GlassColorDialogs(
  activeDialog: GlassColorDialog?,
  surfaceTintColor: Color,
  textColor: Color,
  onDismiss: () -> Unit,
  onSelectSurfaceTint: (Int) -> Unit,
  onSelectTextColor: (Int) -> Unit,
) {
  when (activeDialog) {
    GlassColorDialog.SURFACE_TINT ->
      ColorPickerDialog(
        initialColor = surfaceTintColor,
        title = stringResource(R.string.liquid_glass_surface_tint),
        onDismiss = onDismiss,
        onConfirm = { color -> onSelectSurfaceTint(color.toArgb()) },
        onReset = { onSelectSurfaceTint(0) },
      )
    GlassColorDialog.TEXT_COLOR ->
      ColorPickerDialog(
        initialColor = textColor,
        title = stringResource(R.string.liquid_glass_text_color),
        onDismiss = onDismiss,
        onConfirm = { color -> onSelectTextColor(color.toArgb()) },
        onReset = { onSelectTextColor(0) },
      )
    null -> Unit
  }
}

@Composable
private fun GlassMainProfileSection(
  globalEnabled: Boolean,
  glassSupported: Boolean,
  activePreset: GlassPreset?,
  onGlobalEnabledChange: (Boolean) -> Unit,
  onSelectPreset: (GlassPreset) -> Unit,
) {
  val colors = SonanceStageTokens.colors

  StageSettingsGroup(
    title = stringResource(R.string.glass_main_profile_section),
    badge = activePreset?.label ?: stringResource(R.string.glass_custom_label),
  ) {
    StageSettingsToggleRow(
      iconRes = R.drawable.water_drop,
      title = stringResource(R.string.liquid_glass_global_enabled),
      subtitle = stringResource(R.string.glass_global_desc_ui),
      checked = globalEnabled,
      onCheckedChange = onGlobalEnabledChange,
      enabled = glassSupported,
    )
    val profileSurfaceSpec =
      resolveStageCardSurface(
        role = StageSurfaceRole.SETTINGS_ROW,
        colors = colors,
      )
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .stageCardSurface(profileSurfaceSpec, SonanceStageTokens.shapes.row)
          .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.glass_optical_profile),
          style = SonanceStageTokens.type.labelStrong,
          color = colors.inkPrimary,
        )
        Text(
          text = activePreset?.label ?: stringResource(R.string.glass_custom_label),
          style = SonanceStageTokens.type.microTag,
          color = colors.accent,
        )
      }
      StageSegmentedTabs<GlassPreset?>(
        items = GlassPreset.entries,
        selectedItem = activePreset,
        onSelect = { chosen -> if (chosen != null) onSelectPreset(chosen) },
        labelProvider = { it?.label.orEmpty() },
        modifier = Modifier.fillMaxWidth(),
      )
    }
  }
}

@Composable
private fun GlassComponentsSection(
  globalEnabled: Boolean,
  glassSupported: Boolean,
  playerEnabled: Boolean,
  miniPlayerEnabled: Boolean,
  navBarEnabled: Boolean,
  cardsEnabled: Boolean,
  controlsEnabled: Boolean,
  onPlayerEnabledChange: (Boolean) -> Unit,
  onMiniPlayerEnabledChange: (Boolean) -> Unit,
  onNavBarEnabledChange: (Boolean) -> Unit,
  onCardsEnabledChange: (Boolean) -> Unit,
  onControlsEnabledChange: (Boolean) -> Unit,
) {
  val componentEnabled = globalEnabled && glassSupported

  StageSettingsGroup(title = stringResource(R.string.liquid_glass_per_component)) {
    StageSettingsToggleRow(
      iconRes = R.drawable.play,
      title = stringResource(R.string.liquid_glass_player),
      subtitle = stringResource(R.string.glass_player_desc_ui),
      checked = playerEnabled,
      onCheckedChange = onPlayerEnabledChange,
      enabled = componentEnabled,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.drag_handle,
      title = stringResource(R.string.liquid_glass_mini_player),
      subtitle = stringResource(R.string.glass_miniplayer_desc_ui),
      checked = miniPlayerEnabled,
      onCheckedChange = onMiniPlayerEnabledChange,
      enabled = componentEnabled,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.nav_bar,
      title = stringResource(R.string.liquid_glass_nav_bar),
      subtitle = stringResource(R.string.glass_navbar_desc_ui),
      checked = navBarEnabled,
      onCheckedChange = onNavBarEnabledChange,
      enabled = componentEnabled,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.palette,
      title = stringResource(R.string.liquid_glass_cards),
      subtitle = stringResource(R.string.glass_cards_desc_ui),
      checked = cardsEnabled,
      onCheckedChange = onCardsEnabledChange,
      enabled = componentEnabled,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.tune,
      title = stringResource(R.string.liquid_glass_controls),
      subtitle = stringResource(R.string.glass_controls_desc_ui),
      checked = controlsEnabled,
      onCheckedChange = onControlsEnabledChange,
      enabled = componentEnabled,
    )
  }
}

@Composable
private fun GlassOpticsSection(
  controlsEnabled: Boolean,
  lensControlsEnabled: Boolean,
  blurRadius: Float,
  vibrancy: Float,
  surfaceOpacity: Float,
  lensHeight: Float,
  lensAmount: Float,
  chromaticAberration: Boolean,
  depthEffect: Boolean,
  onBlurRadiusChange: (Float) -> Unit,
  onVibrancyChange: (Float) -> Unit,
  onSurfaceOpacityChange: (Float) -> Unit,
  onLensHeightChange: (Float) -> Unit,
  onLensAmountChange: (Float) -> Unit,
  onChromaticAberrationChange: (Boolean) -> Unit,
  onDepthEffectChange: (Boolean) -> Unit,
) {
  StageSettingsGroup(title = stringResource(R.string.liquid_glass_effects)) {
    StageSettingsSliderRow(
      title = stringResource(R.string.liquid_glass_blur_radius),
      valueText = "${blurRadius.roundToInt()} dp",
      value = blurRadius,
      valueRange = 0f..100f,
      onValueChange = onBlurRadiusChange,
      enabled = controlsEnabled,
    )
    StageSettingsSliderRow(
      title = stringResource(R.string.liquid_glass_vibrancy),
      valueText = "%.2fx".format(vibrancy),
      value = vibrancy,
      valueRange = 0f..2f,
      onValueChange = onVibrancyChange,
      enabled = controlsEnabled,
    )
    StageSettingsSliderRow(
      title = stringResource(R.string.liquid_glass_surface_opacity),
      valueText = "${(surfaceOpacity * 100).roundToInt()}%",
      value = surfaceOpacity,
      valueRange = 0f..1f,
      onValueChange = onSurfaceOpacityChange,
      enabled = controlsEnabled,
    )
    StageSettingsSliderRow(
      title = stringResource(R.string.liquid_glass_lens_height),
      valueText = "%.2f".format(lensHeight),
      value = lensHeight,
      valueRange = 0f..1f,
      onValueChange = onLensHeightChange,
      enabled = lensControlsEnabled,
    )
    StageSettingsSliderRow(
      title = stringResource(R.string.liquid_glass_lens_amount),
      valueText = "%.2f".format(lensAmount),
      value = lensAmount,
      valueRange = 0f..1f,
      onValueChange = onLensAmountChange,
      enabled = lensControlsEnabled,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.tune,
      title = stringResource(R.string.liquid_glass_chromatic_aberration),
      subtitle = stringResource(R.string.glass_chromatic_desc_ui),
      checked = chromaticAberration,
      onCheckedChange = onChromaticAberrationChange,
      enabled = lensControlsEnabled,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.contrast,
      title = stringResource(R.string.liquid_glass_depth_effect),
      subtitle = stringResource(R.string.glass_depth_desc_ui),
      checked = depthEffect,
      onCheckedChange = onDepthEffectChange,
      enabled = lensControlsEnabled,
    )
  }
}

@Composable
private fun GlassAppearanceSection(
  surfaceTintColor: Color,
  isSurfaceTintAuto: Boolean,
  textColor: Color,
  isTextColorAuto: Boolean,
  hasCustomTuning: Boolean,
  onOpenSurfaceTint: () -> Unit,
  onOpenTextColor: () -> Unit,
  onReset: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  StageSettingsGroup(title = stringResource(R.string.liquid_glass_appearance)) {
    ColorSwatchRow(
      iconRes = R.drawable.contrast,
      title = stringResource(R.string.liquid_glass_surface_tint),
      subtitle = stringResource(R.string.liquid_glass_surface_tint_desc),
      color = surfaceTintColor,
      isAuto = isSurfaceTintAuto,
      onClick = onOpenSurfaceTint,
    )
    ColorSwatchRow(
      iconRes = R.drawable.ic_text_color,
      title = stringResource(R.string.liquid_glass_text_color),
      subtitle = stringResource(R.string.liquid_glass_text_color_desc),
      color = textColor,
      isAuto = isTextColorAuto,
      onClick = onOpenTextColor,
    )
    StageSurfaceRow(
      onClick = onReset,
      enabled = hasCustomTuning,
    ) {
      Icon(
        painter = painterResource(R.drawable.restore),
        contentDescription = null,
        tint = if (hasCustomTuning) colors.accent else colors.disabledInk,
        modifier = Modifier.size(20.dp),
      )
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = stringResource(R.string.glass_reset_defaults),
          style = SonanceStageTokens.type.labelStrong,
          color = if (hasCustomTuning) colors.inkPrimary else colors.disabledInk,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = stringResource(R.string.glass_reset_defaults_desc),
          style = SonanceStageTokens.type.caption,
          color = if (hasCustomTuning) colors.inkSecondary else colors.disabledInk,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(Modifier.width(8.dp))
      StageActionButton(
        label = stringResource(R.string.reset),
        onClick = onReset,
        enabled = hasCustomTuning,
        tone = StageButtonTone.Secondary,
      )
    }
  }
}

@Composable
private fun GlassLivePreviewCard(
  config: GlassEffectConfig,
  glassSupported: Boolean,
  lensSupported: Boolean,
) {
  val colors = SonanceStageTokens.colors
  val previewBackdrop = rememberLayerBackdrop {
    drawRect(colors.tray)
    drawContent()
  }

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(122.dp)
          .clip(SonanceStageTokens.shapes.sleeve)
          .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.sleeve)
    ) {
      GlassPreviewBackdropPattern(modifier = Modifier.fillMaxSize().layerBackdrop(previewBackdrop))

      CompositionLocalProvider(
        LocalAppBackdrop provides previewBackdrop,
        LocalStaticGlassBackdrop provides null,
      ) {
        GlassPreviewSamplePill(
          config = config,
          glassSupported = glassSupported,
          modifier = Modifier.align(Alignment.Center),
        )
      }
    }

    if (!glassSupported || !lensSupported) {
      StageStatusStrip(
        message =
          if (!glassSupported) {
            "Perangkat Anda di bawah Android 12 sehingga efek buram dan refraksi tidak tersedia."
          } else {
            "Buram latar aktif; refraksi lensa tepi membutuhkan Android 13 ke atas."
          },
        isError = !glassSupported,
      )
    }
  }
}

@Composable
private fun GlassPreviewBackdropPattern(modifier: Modifier = Modifier) {
  val colors = SonanceStageTokens.colors
  Box(
    modifier = modifier.background(colors.tray).padding(horizontal = 16.dp, vertical = 14.dp)
  ) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          Modifier.width(88.dp)
            .height(10.dp)
            .clip(SonanceStageTokens.shapes.tag)
            .background(colors.accent.copy(alpha = 0.85f))
        )
        Box(
          Modifier.width(54.dp)
            .height(10.dp)
            .clip(SonanceStageTokens.shapes.tag)
            .background(colors.inkSecondary.copy(alpha = 0.4f))
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          Modifier.size(28.dp)
            .clip(SonanceStageTokens.shapes.tag)
            .background(colors.accent.copy(alpha = 0.35f))
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Box(
            Modifier.width(140.dp)
              .height(8.dp)
              .clip(SonanceStageTokens.shapes.tag)
              .background(colors.inkPrimary.copy(alpha = 0.55f))
          )
          Box(
            Modifier.width(96.dp)
              .height(7.dp)
              .clip(SonanceStageTokens.shapes.tag)
              .background(colors.secondary.copy(alpha = 0.55f))
          )
        }
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
          Modifier.weight(1f)
            .height(8.dp)
            .clip(SonanceStageTokens.shapes.tag)
            .background(colors.elevated)
        )
        Box(
          Modifier.weight(0.6f)
            .height(8.dp)
            .clip(SonanceStageTokens.shapes.tag)
            .background(colors.accent.copy(alpha = 0.5f))
        )
      }
    }
  }
}

@Composable
private fun GlassPreviewSamplePill(
  config: GlassEffectConfig,
  glassSupported: Boolean,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val isActivePreview = config.globalEnabled && glassSupported
  val resolvedInk = if (isActivePreview) glassResolvedContentColor(config) else colors.inkPrimary
  val pillShape = SonanceStageTokens.shapes.row

  val surfaceModifier =
    if (isActivePreview) {
      Modifier.liquidGlass(config = config, shape = pillShape)
    } else {
      Modifier.background(colors.sleeve).border(1.dp, colors.borderStrong, pillShape)
    }

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        .clip(pillShape)
        .then(surfaceModifier)
        .padding(horizontal = 16.dp, vertical = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = if (isActivePreview) "Pratinjau Langsung" else "Permukaan Solid",
        style = SonanceStageTokens.type.labelStrong,
        color = resolvedInk,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.height(2.dp))
      Text(
        text =
          when {
            isActivePreview ->
              "Blur ${config.blurRadius.roundToInt()}dp · Opasitas ${(config.surfaceOpacity * 100).roundToInt()}%"
            !glassSupported -> "RenderEffect memerlukan Android 12 ke atas"
            else -> "Aktifkan Liquid Glass untuk melihat refraksi"
          },
        style = SonanceStageTokens.type.caption,
        color = resolvedInk.copy(alpha = 0.80f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Spacer(Modifier.width(12.dp))
    Icon(
      painter = painterResource(R.drawable.water_drop),
      contentDescription = null,
      tint = if (isActivePreview) resolvedInk else colors.accent,
      modifier = Modifier.size(20.dp),
    )
  }
}

@Composable
private fun ColorSwatchRow(
  iconRes: Int,
  title: String,
  subtitle: String,
  color: Color,
  isAuto: Boolean,
  onClick: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  StageSurfaceRow(onClick = onClick) {
    Box(
      modifier =
        Modifier.size(32.dp)
          .clip(SonanceStageTokens.shapes.tag)
          .background(colors.tray)
          .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.tag),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        tint = colors.accent,
        modifier = Modifier.size(18.dp),
      )
    }
    Spacer(Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = SonanceStageTokens.type.labelStrong,
        color = colors.inkPrimary,
      )
      Text(
        text = subtitle,
        style = SonanceStageTokens.type.caption,
        color = colors.inkSecondary,
      )
    }
    Spacer(Modifier.width(10.dp))
    if (isAuto) {
      Text(
        text = "Otomatis",
        style = SonanceStageTokens.type.microTag.copy(fontWeight = FontWeight.Medium),
        color = colors.inkSecondary,
        modifier =
          Modifier.clip(SonanceStageTokens.shapes.tag)
            .background(colors.tray)
            .border(1.dp, colors.border, SonanceStageTokens.shapes.tag)
            .padding(horizontal = 7.dp, vertical = 3.dp),
      )
      Spacer(Modifier.width(8.dp))
    }
    Box(
      modifier =
        Modifier.size(24.dp)
          .clip(CircleShape)
          .background(color)
          .border(1.dp, colors.borderStrong, CircleShape)
    )
  }
}

private fun hasCustomGlassTuning(
  defaults: GlassEffectConfig,
  vibrancy: Float,
  blurRadius: Float,
  lensHeight: Float,
  lensAmount: Float,
  chromaticAberration: Boolean,
  depthEffect: Boolean,
  surfaceTintColorInt: Int,
  surfaceOpacity: Float,
  textColorInt: Int,
  playerEnabled: Boolean,
  miniPlayerEnabled: Boolean,
  navBarEnabled: Boolean,
): Boolean =
  abs(vibrancy - defaults.vibrancy) > 0.02f ||
    abs(blurRadius - defaults.blurRadius) > 0.25f ||
    abs(lensHeight - defaults.lensHeight) > 0.02f ||
    abs(lensAmount - defaults.lensAmount) > 0.02f ||
    chromaticAberration != defaults.chromaticAberration ||
    depthEffect != defaults.depthEffect ||
    surfaceTintColorInt != 0 ||
    abs(surfaceOpacity - defaults.surfaceOpacity) > 0.02f ||
    textColorInt != 0 ||
    !playerEnabled ||
    !miniPlayerEnabled ||
    !navBarEnabled
