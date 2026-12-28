/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.ui.screens.settings

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import kotlin.math.abs
import kotlin.math.roundToInt
import vex.sonance.app.R
import vex.sonance.app.constants.AppFont
import vex.sonance.app.constants.CanvasSourcePriority
import vex.sonance.app.constants.CanvasSourcePriorityKey
import vex.sonance.app.constants.CanvasThumbnailAnimationKey
import vex.sonance.app.constants.ChipSortTypeKey
import vex.sonance.app.constants.CropAlbumArtKey
import vex.sonance.app.constants.DefaultOpenTabKey
import vex.sonance.app.constants.DensityScale
import vex.sonance.app.constants.DensityScaleKey
import vex.sonance.app.constants.DynamicIslandEnabledKey
import vex.sonance.app.constants.DynamicIslandLiquidGlassKey
import vex.sonance.app.constants.DynamicIslandOffsetXKey
import vex.sonance.app.constants.DynamicIslandOffsetYKey
import vex.sonance.app.constants.DynamicIslandScaleKey
import vex.sonance.app.constants.DynamicIslandVisualizerStyle
import vex.sonance.app.constants.DynamicIslandVisualizerStyleKey
import vex.sonance.app.constants.EnableHighRefreshRateKey
import vex.sonance.app.constants.EnableLyricsThumbnailPlayPauseKey
import vex.sonance.app.constants.GridItemSize
import vex.sonance.app.constants.GridItemsSizeKey
import vex.sonance.app.constants.HidePlayerThumbnailKey
import vex.sonance.app.constants.HideStatusBarOnFullscreenKey
import vex.sonance.app.constants.LibraryFilter
import vex.sonance.app.constants.LiquidGlassGlobalEnabledKey
import vex.sonance.app.constants.ListenTogetherInTopBarKey
import vex.sonance.app.constants.LyricsAnimationStyle
import vex.sonance.app.constants.LyricsAnimationStyleKey
import vex.sonance.app.constants.LyricsClickKey
import vex.sonance.app.constants.LyricsGlowEffectKey
import vex.sonance.app.constants.LyricsLineSpacingKey
import vex.sonance.app.constants.LyricsScrollKey
import vex.sonance.app.constants.LyricsStandardBlurKey
import vex.sonance.app.constants.LyricsTextPositionKey
import vex.sonance.app.constants.LyricsTextSizeKey
import vex.sonance.app.constants.MiniPlayerBackgroundStyleKey
import vex.sonance.app.constants.PlayerBackgroundStyle
import vex.sonance.app.constants.PlayerBackgroundStyleKey
import vex.sonance.app.constants.PlayerButtonsStyle
import vex.sonance.app.constants.PlayerButtonsStyleKey
import vex.sonance.app.constants.RotatingThumbnailKey
import vex.sonance.app.constants.SelectedFontKey
import vex.sonance.app.constants.ShowCachedPlaylistKey
import vex.sonance.app.constants.ShowCommentButtonKey
import vex.sonance.app.constants.ShowDownloadedPlaylistKey
import vex.sonance.app.constants.ShowExportedPlaylistKey
import vex.sonance.app.constants.ShowLikedPlaylistKey
import vex.sonance.app.constants.ShowTopPlaylistKey
import vex.sonance.app.constants.SliderStyle
import vex.sonance.app.constants.SliderStyleKey
import vex.sonance.app.constants.SquigglySliderKey
import vex.sonance.app.constants.SwipeLyricsKey
import vex.sonance.app.constants.SwipeSensitivityKey
import vex.sonance.app.constants.SwipeThumbnailKey
import vex.sonance.app.constants.SwipeToRemoveSongKey
import vex.sonance.app.constants.SwipeToSongKey
import vex.sonance.app.constants.ThumbnailCornerRadiusKey
import vex.sonance.app.system.DynamicIslandOverlayController
import vex.sonance.app.system.DynamicIslandVisualizerGraphic
import vex.sonance.app.ui.component.DefaultDialog
import vex.sonance.app.ui.component.PlayerSliderTrack
import vex.sonance.app.ui.component.SquigglySlider
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageSegmentedTabs
import vex.sonance.app.ui.component.StageSettingsChoiceDialog
import vex.sonance.app.ui.component.StageSettingsGroup
import vex.sonance.app.ui.component.StageSettingsNavRow
import vex.sonance.app.ui.component.StageSettingsScaffold
import vex.sonance.app.ui.component.StageSettingsSliderRow
import vex.sonance.app.ui.component.StageSettingsToggleRow
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.component.ThumbnailCornerRadiusModal
import vex.sonance.app.ui.component.WavySlider
import vex.sonance.app.ui.theme.PlayerSliderColors
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.utils.rememberPreference

/**
 * Appearance settings screen covering theme, Dynamic Island, player UI, lyrics, navigation, and
 * home visibility.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceSettings(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
  activity: Activity,
  @Suppress("UNUSED_PARAMETER") snackbarHostState: SnackbarHostState,
  highlightKey: String? = null,
) {
  val context = activity as Context
  val highlightMatch = highlightKey?.lowercase()

  val (selectedFontValue) = rememberPreference(SelectedFontKey, defaultValue = AppFont.SYSTEM.value)

  val (enableHighRefreshRate, onEnableHighRefreshRateChange) =
    rememberPreference(EnableHighRefreshRateKey, defaultValue = true)
  val (liquidGlassEnabled) = rememberPreference(LiquidGlassGlobalEnabledKey, defaultValue = false)

  val (playerBackground, onPlayerBackgroundChange) =
    rememberEnumPreference(PlayerBackgroundStyleKey, defaultValue = PlayerBackgroundStyle.GRADIENT)
  LaunchedEffect(playerBackground) {
    if (playerBackground == PlayerBackgroundStyle.APPLE_MUSIC) {
      onPlayerBackgroundChange(PlayerBackgroundStyle.GRADIENT)
    }
  }
  val (miniPlayerBackground, onMiniPlayerBackgroundChange) =
    rememberEnumPreference(
      MiniPlayerBackgroundStyleKey,
      defaultValue = PlayerBackgroundStyle.DEFAULT,
    )
  val (playerButtonsStyle, onPlayerButtonsStyleChange) =
    rememberEnumPreference(PlayerButtonsStyleKey, defaultValue = PlayerButtonsStyle.DEFAULT)
  val (sliderStyle, onSliderStyleChange) =
    rememberEnumPreference(SliderStyleKey, defaultValue = SliderStyle.SLIM)
  val (squigglySlider, onSquigglySliderChange) =
    rememberPreference(SquigglySliderKey, defaultValue = false)
  val (thumbnailCornerRadius, onThumbnailCornerRadiusChange) =
    rememberPreference(ThumbnailCornerRadiusKey, defaultValue = 3f)

  val (lyricsAnimationStyle, onLyricsAnimationStyleChange) =
    rememberEnumPreference(LyricsAnimationStyleKey, defaultValue = LyricsAnimationStyle.echomusic_1)

  val (defaultChip, onDefaultChipChange) =
    rememberEnumPreference(ChipSortTypeKey, defaultValue = LibraryFilter.LIBRARY)
  val (gridItemSize, onGridItemSizeChange) =
    rememberEnumPreference(GridItemsSizeKey, defaultValue = GridItemSize.SMALL)

  val sharedPreferences = remember {
    context.getSharedPreferences("echomusic_settings", Context.MODE_PRIVATE)
  }
  val prefDensityScale =
    remember(sharedPreferences) { sharedPreferences.getFloat("density_scale_factor", 1.0f) }
  val (densityScale, setDensityScale) =
    rememberPreference(DensityScaleKey, defaultValue = prefDensityScale)
  var showRestartDialog by rememberSaveable { mutableStateOf(false) }
  var showDensityScaleDialog by rememberSaveable { mutableStateOf(false) }

  val onDensityScaleChange: (Float) -> Unit = { newScale ->
    setDensityScale(newScale)
    sharedPreferences.edit { putFloat("density_scale_factor", newScale) }
    showRestartDialog = true
  }

  val availableBackgroundStyles =
    PlayerBackgroundStyle.entries.filter {
      it != PlayerBackgroundStyle.BLUR || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    }
  val availableMiniPlayerBackgroundStyles = availableBackgroundStyles.filter {
    it != PlayerBackgroundStyle.APPLE_MUSIC && it != PlayerBackgroundStyle.GRADIENT
  }

  var showSliderOptionDialog by rememberSaveable { mutableStateOf(false) }
  var showPlayerBackgroundDialog by rememberSaveable { mutableStateOf(false) }
  var showMiniPlayerBackgroundDialog by rememberSaveable { mutableStateOf(false) }
  var showPlayerButtonsStyleDialog by rememberSaveable { mutableStateOf(false) }
  var showLyricsAnimationStyleDialog by rememberSaveable { mutableStateOf(false) }
  var showDefaultChipDialog by rememberSaveable { mutableStateOf(false) }
  var showGridSizeDialog by rememberSaveable { mutableStateOf(false) }
  var showThumbnailCornerRadiusDialog by rememberSaveable { mutableStateOf(false) }

  if (showThumbnailCornerRadiusDialog) {
    ThumbnailCornerRadiusModal(
      initialRadius = thumbnailCornerRadius,
      onDismiss = { showThumbnailCornerRadiusDialog = false },
      onRadiusSelected = { radius ->
        onThumbnailCornerRadiusChange(radius)
        showThumbnailCornerRadiusDialog = false
      },
    )
  }

  if (showLyricsAnimationStyleDialog) {
    StageSettingsChoiceDialog(
      title = stringResource(R.string.lyrics_animation_style),
      values = LyricsAnimationStyle.entries,
      current = lyricsAnimationStyle,
      valueText = { lyricsAnimationStyleLabel(it, useKineticLabels = false) },
      onSelect = {
        onLyricsAnimationStyleChange(it)
        showLyricsAnimationStyleDialog = false
      },
      onDismiss = { showLyricsAnimationStyleDialog = false },
    )
  }

  if (showPlayerButtonsStyleDialog) {
    StageSettingsChoiceDialog(
      title = stringResource(R.string.player_buttons_style),
      values = PlayerButtonsStyle.entries,
      current = playerButtonsStyle,
      valueText = { playerButtonsStyleLabel(it) },
      onSelect = {
        onPlayerButtonsStyleChange(it)
        showPlayerButtonsStyleDialog = false
      },
      onDismiss = { showPlayerButtonsStyleDialog = false },
    )
  }

  if (showPlayerBackgroundDialog) {
    StageSettingsChoiceDialog(
      title = stringResource(R.string.player_background_style),
      values = availableBackgroundStyles,
      current = playerBackground,
      valueText = { playerBackgroundLabel(it) },
      onSelect = {
        onPlayerBackgroundChange(it)
        showPlayerBackgroundDialog = false
      },
      onDismiss = { showPlayerBackgroundDialog = false },
    )
  }

  if (showMiniPlayerBackgroundDialog) {
    StageSettingsChoiceDialog(
      title = stringResource(R.string.miniplayer_background_style),
      values = availableMiniPlayerBackgroundStyles,
      current = miniPlayerBackground,
      valueText = { playerBackgroundLabel(it) },
      onSelect = {
        onMiniPlayerBackgroundChange(it)
        showMiniPlayerBackgroundDialog = false
      },
      onDismiss = { showMiniPlayerBackgroundDialog = false },
    )
  }

  if (showDefaultChipDialog) {
    StageSettingsChoiceDialog(
      title = stringResource(R.string.default_lib_chips),
      values = LibraryFilter.entries.filter { it != LibraryFilter.SPOTIFY },
      current = defaultChip,
      valueText = { libraryFilterLabel(it) },
      onSelect = {
        onDefaultChipChange(it)
        showDefaultChipDialog = false
      },
      onDismiss = { showDefaultChipDialog = false },
    )
  }

  if (showGridSizeDialog) {
    StageSettingsChoiceDialog(
      title = stringResource(R.string.grid_cell_size),
      values = GridItemSize.entries,
      current = gridItemSize,
      valueText = { gridItemSizeLabel(it) },
      onSelect = {
        onGridItemSizeChange(it)
        showGridSizeDialog = false
      },
      onDismiss = { showGridSizeDialog = false },
    )
  }

  if (showRestartDialog) {
    DensityRestartDialog(
      onDismiss = { showRestartDialog = false },
      onRestart = {
        showRestartDialog = false
        restartApplication(context)
      },
    )
  }

  if (showDensityScaleDialog) {
    DensityScaleDialog(
      currentScale = densityScale,
      onSelectScale = { scale ->
        onDensityScaleChange(scale)
        showDensityScaleDialog = false
      },
      onDismiss = { showDensityScaleDialog = false },
    )
  }

  if (showSliderOptionDialog) {
    SliderStylePickerDialog(
      sliderStyle = sliderStyle,
      squigglySlider = squigglySlider,
      onSelect = { style, squiggly ->
        onSliderStyleChange(style)
        onSquigglySliderChange(squiggly)
        showSliderOptionDialog = false
      },
      onDismiss = { showSliderOptionDialog = false },
    )
  }

  StageSettingsScaffold(
    kicker = stringResource(R.string.theme_visual_section),
    title = stringResource(R.string.appearance),
    navController = navController,
  ) {
    ThemeAndVisualSection(
      navController = navController,
      selectedFontValue = selectedFontValue,
      liquidGlassEnabled = liquidGlassEnabled,
      enableHighRefreshRate = enableHighRefreshRate,
      onEnableHighRefreshRateChange = onEnableHighRefreshRateChange,
      densityScale = densityScale,
      onOpenDensityScaleDialog = { showDensityScaleDialog = true },
      highlightMatch = highlightMatch,
    )

    DynamicIslandSection(context = context, highlightMatch = highlightMatch)

    PlayerInterfaceSection(
      playerBackground = playerBackground,
      miniPlayerBackground = miniPlayerBackground,
      playerButtonsStyle = playerButtonsStyle,
      sliderStyle = sliderStyle,
      squigglySlider = squigglySlider,
      thumbnailCornerRadius = thumbnailCornerRadius,
      onOpenPlayerBackgroundDialog = { showPlayerBackgroundDialog = true },
      onOpenMiniPlayerBackgroundDialog = { showMiniPlayerBackgroundDialog = true },
      onOpenPlayerButtonsStyleDialog = { showPlayerButtonsStyleDialog = true },
      onOpenSliderOptionDialog = { showSliderOptionDialog = true },
      onOpenThumbnailCornerRadiusDialog = { showThumbnailCornerRadiusDialog = true },
    )

    LyricsDisplaySection(
      lyricsAnimationStyle = lyricsAnimationStyle,
      onOpenLyricsAnimationStyleDialog = { showLyricsAnimationStyleDialog = true },
    )

    NavigationAndGesturesSection(
      defaultChip = defaultChip,
      gridItemSize = gridItemSize,
      onOpenDefaultChipDialog = { showDefaultChipDialog = true },
      onOpenGridSizeDialog = { showGridSizeDialog = true },
    )

    HomePlaylistsVisibilitySection()
  }
}

private fun restartApplication(context: Context) {
  val intent =
    context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
  context.startActivity(intent)
  Runtime.getRuntime().exit(0)
}

private fun openOverlayPermissionSettings(context: Context) {
  val intent =
    Intent(
      Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
      Uri.parse("package:${context.packageName}"),
    )
  runCatching { context.startActivity(intent) }
}

@Composable
private fun DensityRestartDialog(onDismiss: () -> Unit, onRestart: () -> Unit) {
  val colors = SonanceStageTokens.colors
  DefaultDialog(
    onDismiss = onDismiss,
    title = {
      Text(
        text = stringResource(R.string.restart_required),
        style = SonanceStageTokens.type.title.copy(fontSize = 18.sp),
        color = colors.inkPrimary,
      )
    },
    buttons = {
      StageActionButton(
        label = stringResource(android.R.string.cancel),
        onClick = onDismiss,
        tone = StageButtonTone.Ghost,
      )
      StageActionButton(
        label = stringResource(R.string.restart),
        onClick = onRestart,
        tone = StageButtonTone.Primary,
      )
    },
  ) {
    Text(
      text = stringResource(R.string.density_restart_message),
      style = SonanceStageTokens.type.body,
      color = colors.inkSecondary,
    )
  }
}

@Composable
private fun DensityScaleDialog(
  currentScale: Float,
  onSelectScale: (Float) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  DefaultDialog(
    onDismiss = onDismiss,
    title = {
      Text(
        text = stringResource(R.string.display_density),
        style = SonanceStageTokens.type.title.copy(fontSize = 18.sp),
        color = colors.inkPrimary,
      )
    },
    buttons = {
      StageActionButton(
        label = stringResource(android.R.string.cancel),
        onClick = onDismiss,
        tone = StageButtonTone.Ghost,
      )
    },
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      DensityScale.entries.forEach { scale ->
        val selected = currentScale == scale.value
        StageSurfaceRow(
          onClick = { onSelectScale(scale.value) },
          selected = selected,
        ) {
          Text(
            text = scale.label,
            style =
              SonanceStageTokens.type.body.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
              ),
            color = if (selected) colors.accent else colors.inkPrimary,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SliderStylePickerDialog(
  sliderStyle: SliderStyle,
  squigglySlider: Boolean,
  onSelect: (SliderStyle, Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
  val sliderPreviewColors =
    PlayerSliderColors.getSliderColors(
      colors.accent,
      PlayerBackgroundStyle.DEFAULT,
      colors.isDark,
    )

  DefaultDialog(
    title = {
      Text(
        text = stringResource(R.string.player_slider_style),
        style = SonanceStageTokens.type.title.copy(fontSize = 18.sp),
        color = colors.inkPrimary,
      )
    },
    buttons = {
      StageActionButton(
        label = stringResource(android.R.string.cancel),
        onClick = onDismiss,
        tone = StageButtonTone.Ghost,
      )
    },
    onDismiss = onDismiss,
  ) {
    val barTile: @Composable (Modifier) -> Unit = { mod ->
      SliderOptionTile(
        label = "Bar",
        selected = sliderStyle == SliderStyle.DEFAULT && !squigglySlider,
        modifier = mod,
        onPick = { onSelect(SliderStyle.DEFAULT, false) },
      ) {
        Slider(
          value = 0.35f,
          valueRange = 0f..1f,
          onValueChange = {},
          colors = sliderPreviewColors,
          enabled = false,
        )
      }
    }
    val wavyTile: @Composable (Modifier) -> Unit = { mod ->
      SliderOptionTile(
        label = stringResource(R.string.wavy),
        selected = sliderStyle == SliderStyle.WAVY && !squigglySlider,
        modifier = mod,
        onPick = { onSelect(SliderStyle.WAVY, false) },
      ) {
        WavySlider(
          value = 0.5f,
          valueRange = 0f..1f,
          onValueChange = {},
          colors = sliderPreviewColors,
          isPlaying = true,
          enabled = false,
        )
      }
    }
    val slimTile: @Composable (Modifier) -> Unit = { mod ->
      SliderOptionTile(
        label = stringResource(R.string.slim),
        selected = sliderStyle == SliderStyle.SLIM,
        modifier = mod,
        onPick = { onSelect(SliderStyle.SLIM, false) },
      ) {
        Slider(
          value = 0.65f,
          valueRange = 0f..1f,
          onValueChange = {},
          thumb = { Spacer(modifier = Modifier.size(0.dp)) },
          track = { sliderState ->
            PlayerSliderTrack(sliderState = sliderState, colors = sliderPreviewColors)
          },
          colors = sliderPreviewColors,
          enabled = false,
        )
      }
    }
    val squigglyTile: @Composable (Modifier) -> Unit = { mod ->
      SliderOptionTile(
        label = stringResource(R.string.squiggly),
        selected = sliderStyle == SliderStyle.WAVY && squigglySlider,
        modifier = mod,
        onPick = { onSelect(SliderStyle.WAVY, true) },
      ) {
        SquigglySlider(
          value = 0.5f,
          valueRange = 0f..1f,
          onValueChange = {},
          enabled = false,
          colors = sliderPreviewColors,
          isPlaying = true,
        )
      }
    }

    if (isLandscape) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        barTile(Modifier.weight(1f))
        wavyTile(Modifier.weight(1f))
        slimTile(Modifier.weight(1f))
        squigglyTile(Modifier.weight(1f))
      }
    } else {
      Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          barTile(Modifier.weight(1f))
          wavyTile(Modifier.weight(1f))
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          slimTile(Modifier.weight(1f))
          squigglyTile(Modifier.weight(1f))
        }
      }
    }
  }
}

@Composable
private fun SliderOptionTile(
  label: String,
  selected: Boolean,
  modifier: Modifier,
  onPick: () -> Unit,
  preview: @Composable () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(4.dp),
    modifier =
      modifier
        .height(84.dp)
        .clip(SonanceStageTokens.shapes.row)
        .background(if (selected) colors.accent.copy(alpha = 0.12f) else colors.tray)
        .border(
          if (selected) 1.5.dp else 1.dp,
          if (selected) colors.accent else colors.border,
          SonanceStageTokens.shapes.row,
        )
        .clickable(onClick = onPick)
        .padding(12.dp),
  ) {
    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) { preview() }
    Text(
      text = label,
      style = SonanceStageTokens.type.microTag,
      color = if (selected) colors.accent else colors.inkSecondary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun ThemeAndVisualSection(
  navController: NavController,
  selectedFontValue: String,
  liquidGlassEnabled: Boolean,
  enableHighRefreshRate: Boolean,
  onEnableHighRefreshRateChange: (Boolean) -> Unit,
  densityScale: Float,
  onOpenDensityScaleDialog: () -> Unit,
  highlightMatch: String?,
) {
  StageSettingsGroup(title = stringResource(R.string.theme_visual_section)) {
    StageSettingsNavRow(
      iconRes = R.drawable.alphabet_cyrillic,
      title = stringResource(R.string.app_font),
      subtitle = stringResource(R.string.app_font_desc_ui),
      valueBadge = appFontLabel(selectedFontValue),
      selected = highlightMatch?.contains("font") == true,
      onClick = { navController.navigate("settings/appearance/font") },
    )
    StageSettingsNavRow(
      iconRes = R.drawable.water_drop,
      title = stringResource(R.string.liquid_glass),
      subtitle = stringResource(R.string.liquid_glass_desc_ui),
      valueBadge =
        if (liquidGlassEnabled) stringResource(R.string.status_active)
        else stringResource(R.string.status_inactive),
      selected = highlightMatch?.contains("glass") == true,
      onClick = { navController.navigate("settings/appearance/liquidglass") },
    )
    StageSettingsNavRow(
      iconRes = R.drawable.vibration,
      title = stringResource(R.string.haptics),
      subtitle = stringResource(R.string.haptics_desc_ui),
      selected = highlightMatch?.contains("haptic") == true,
      onClick = { navController.navigate("settings/appearance/haptics") },
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.speed,
      title = stringResource(R.string.enable_high_refresh_rate),
      subtitle = stringResource(R.string.enable_high_refresh_rate_desc),
      checked = enableHighRefreshRate,
      onCheckedChange = onEnableHighRefreshRateChange,
    )
    StageSettingsNavRow(
      iconRes = R.drawable.grid_view,
      title = stringResource(R.string.display_density),
      subtitle = stringResource(R.string.display_density_desc_ui),
      valueBadge = DensityScale.fromValue(densityScale).label,
      onClick = onOpenDensityScaleDialog,
    )
  }
}

@Composable
private fun DynamicIslandSection(context: Context, highlightMatch: String?) {
  val colors = SonanceStageTokens.colors
  val (dynamicIslandEnabled, onDynamicIslandEnabledChange) =
    rememberPreference(DynamicIslandEnabledKey, defaultValue = false)
  val (dynamicIslandLiquidGlass, onDynamicIslandLiquidGlassChange) =
    rememberPreference(DynamicIslandLiquidGlassKey, defaultValue = true)
  val (dynamicIslandOffsetX, onDynamicIslandOffsetXChange) =
    rememberPreference(DynamicIslandOffsetXKey, defaultValue = 0)
  val (dynamicIslandOffsetY, onDynamicIslandOffsetYChange) =
    rememberPreference(DynamicIslandOffsetYKey, defaultValue = 2)
  val (dynamicIslandScale, onDynamicIslandScaleChange) =
    rememberPreference(DynamicIslandScaleKey, defaultValue = 1.0f)
  val (dynamicIslandVisualizerStyle, onDynamicIslandVisualizerStyleChange) =
    rememberEnumPreference(
      DynamicIslandVisualizerStyleKey,
      defaultValue = DynamicIslandVisualizerStyle.BARS,
    )

  DisposableEffect(Unit) {
    onDispose { DynamicIslandOverlayController.clearSettingsPreview() }
  }

  val lifecycleOwner = LocalLifecycleOwner.current
  var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
  DisposableEffect(lifecycleOwner, context) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        hasOverlayPermission = Settings.canDrawOverlays(context)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  StageSettingsGroup(title = stringResource(R.string.dynamic_island_title)) {
    StageSettingsToggleRow(
      iconRes = R.drawable.dock_to_top,
      title = stringResource(R.string.dynamic_island_title),
      subtitle = stringResource(R.string.dynamic_island_desc_ui),
      checked = dynamicIslandEnabled,
      onCheckedChange = { enabled ->
        onDynamicIslandEnabledChange(enabled)
        if (enabled && !hasOverlayPermission) {
          openOverlayPermissionSettings(context)
        }
      },
      selected =
        highlightMatch?.contains("dynamic") == true || highlightMatch?.contains("island") == true,
    )

    if (dynamicIslandEnabled && !hasOverlayPermission) {
      OverlayPermissionWarningBanner(onClick = { openOverlayPermissionSettings(context) })
    }

    if (dynamicIslandEnabled) {
      DynamicIslandLivePreviewCard(
        liquidGlass = dynamicIslandLiquidGlass,
        visualizerStyle = dynamicIslandVisualizerStyle,
        offsetX = dynamicIslandOffsetX,
        offsetY = dynamicIslandOffsetY,
        scale = dynamicIslandScale,
        onTestOverlay = { DynamicIslandOverlayController.triggerSettingsPreview() },
      )
      StageSettingsToggleRow(
        iconRes = R.drawable.water_drop,
        title = stringResource(R.string.liquid_glass_style_title),
        subtitle = stringResource(R.string.liquid_glass_style_desc),
        checked = dynamicIslandLiquidGlass,
        onCheckedChange = {
          onDynamicIslandLiquidGlassChange(it)
          DynamicIslandOverlayController.triggerSettingsPreview()
        },
      )
      VisualizerStylePickerRow(
        selectedStyle = dynamicIslandVisualizerStyle,
        onSelectStyle = { style ->
          onDynamicIslandVisualizerStyleChange(style)
          DynamicIslandOverlayController.triggerSettingsPreview()
        },
      )
      StageSettingsSliderRow(
        title = stringResource(R.string.position_horizontal),
        valueText = "${if (dynamicIslandOffsetX > 0) "+" else ""}$dynamicIslandOffsetX dp",
        value = dynamicIslandOffsetX.toFloat(),
        valueRange = -80f..80f,
        onValueChange = {
          onDynamicIslandOffsetXChange(it.roundToInt())
          DynamicIslandOverlayController.triggerSettingsPreview()
        },
      )
      StageSettingsSliderRow(
        title = stringResource(R.string.position_vertical),
        valueText = "${if (dynamicIslandOffsetY > 0) "+" else ""}$dynamicIslandOffsetY dp",
        value = dynamicIslandOffsetY.toFloat(),
        valueRange = -48f..40f,
        onValueChange = {
          onDynamicIslandOffsetYChange(it.roundToInt())
          DynamicIslandOverlayController.triggerSettingsPreview()
        },
      )
      StageSettingsSliderRow(
        title = stringResource(R.string.capsule_size),
        valueText = "${(dynamicIslandScale * 100f).roundToInt()}%",
        value = dynamicIslandScale,
        valueRange = 0.80f..1.25f,
        onValueChange = {
          onDynamicIslandScaleChange((it * 20f).roundToInt() / 20f)
          DynamicIslandOverlayController.triggerSettingsPreview()
        },
      )

      if (
        dynamicIslandOffsetX != 0 ||
          dynamicIslandOffsetY != 2 ||
          abs(dynamicIslandScale - 1.0f) > 0.01f
      ) {
        StageActionButton(
          label = stringResource(R.string.reset_position_and_size),
          onClick = {
            onDynamicIslandOffsetXChange(0)
            onDynamicIslandOffsetYChange(2)
            onDynamicIslandScaleChange(1.0f)
            DynamicIslandOverlayController.triggerSettingsPreview()
          },
          modifier = Modifier.fillMaxWidth(),
          fillWidth = true,
          tone = StageButtonTone.Secondary,
        )
      }
    }
  }
}

@Composable
private fun DynamicIslandLivePreviewCard(
  liquidGlass: Boolean,
  visualizerStyle: DynamicIslandVisualizerStyle,
  offsetX: Int,
  offsetY: Int,
  scale: Float,
  onTestOverlay: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  var isExpandedPreview by remember { mutableStateOf(false) }

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(SonanceStageTokens.shapes.row)
        .background(colors.sleeve)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.row)
        .padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
          text = stringResource(R.string.preview).uppercase(),
          style = SonanceStageTokens.type.microTag,
          color = colors.accent,
        )
        Text(
          text = "Ketuk kapsul untuk lihat mode",
          style = SonanceStageTokens.type.caption,
          color = colors.inkSecondary,
        )
      }
      StageActionButton(
        label = "Tes Overlay",
        onClick = onTestOverlay,
        tone = StageButtonTone.Secondary,
        minHeight = 32.dp,
      )
    }

    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(if (isExpandedPreview) 118.dp else 72.dp)
          .clip(SonanceStageTokens.shapes.control)
          .background(Color(0xFF0A0B10))
          .border(1.dp, colors.borderStrong.copy(alpha = 0.7f), SonanceStageTokens.shapes.control)
          .padding(horizontal = 12.dp, vertical = 10.dp),
      contentAlignment = Alignment.TopCenter,
    ) {
      val capsuleShape = RoundedCornerShape(if (isExpandedPreview) 20.dp else 99.dp)
      val bgModifier =
        if (liquidGlass) {
          Modifier.background(
            Brush.verticalGradient(
              listOf(
                colors.accent.copy(alpha = 0.24f),
                Color(0xE011131B),
              )
            )
          )
        } else {
          Modifier.background(Color(0xFF050507))
        }

      Box(
        modifier =
          Modifier
            .offset(
              x = (offsetX * 0.35f).dp,
              y = ((offsetY - 2) * 0.25f).dp,
            )
            .graphicsLayer {
              scaleX = scale
              scaleY = scale
            }
            .clip(capsuleShape)
            .then(bgModifier)
            .border(
              1.dp,
              if (liquidGlass) colors.accent.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.14f),
              capsuleShape,
            )
            .clickable { isExpandedPreview = !isExpandedPreview }
            .padding(
              horizontal = if (isExpandedPreview) 12.dp else 10.dp,
              vertical = if (isExpandedPreview) 10.dp else 6.dp,
            ),
      ) {
        if (isExpandedPreview) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.width(236.dp),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(40.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(colors.accent.copy(alpha = 0.22f))
                  .border(1.dp, colors.accent.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
            ) {
              Icon(
                painter = painterResource(R.drawable.music_note),
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(18.dp),
              )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "Sonance",
                style = SonanceStageTokens.type.labelStrong,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = if (liquidGlass) "Liquid Glass · Active" else "Matte Capsule · Active",
                style = SonanceStageTokens.type.caption,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            DynamicIslandVisualizerGraphic(
              style = visualizerStyle,
              isPlaying = true,
              color = colors.accent,
              barWidthDp = 2.4f,
              maxHeightDp = 16f,
            )
          }
        } else {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(18.dp)
                  .clip(CircleShape)
                  .background(colors.accent.copy(alpha = 0.22f)),
            ) {
              Icon(
                painter = painterResource(R.drawable.music_note),
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(11.dp),
              )
            }
            Text(
              text = "Sonance",
              style = SonanceStageTokens.type.caption,
              color = Color.White,
              maxLines = 1,
            )
            DynamicIslandVisualizerGraphic(
              style = visualizerStyle,
              isPlaying = true,
              color = colors.accent,
              barWidthDp = 2.2f,
              maxHeightDp = 12f,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun OverlayPermissionWarningBanner(onClick: () -> Unit) {
  val colors = SonanceStageTokens.colors
  StageSurfaceRow(
    onClick = onClick,
    shape = SonanceStageTokens.shapes.control,
  ) {
    Icon(
      painter = painterResource(R.drawable.info),
      contentDescription = null,
      tint = colors.accent,
      modifier = Modifier.size(18.dp),
    )
    Spacer(Modifier.width(10.dp))
    Text(
      text = stringResource(R.string.overlay_permission_banner),
      style = SonanceStageTokens.type.caption,
      color = colors.inkPrimary,
      modifier = Modifier.weight(1f),
    )
  }
}

@Composable
private fun VisualizerStylePickerRow(
  selectedStyle: DynamicIslandVisualizerStyle,
  onSelectStyle: (DynamicIslandVisualizerStyle) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val visualizerOptions =
    listOf(
      DynamicIslandVisualizerStyle.BARS to stringResource(R.string.visualizer_bars),
      DynamicIslandVisualizerStyle.LIQUID_WAVE to stringResource(R.string.visualizer_liquid_wave),
      DynamicIslandVisualizerStyle.DROPLETS to stringResource(R.string.visualizer_droplets),
      DynamicIslandVisualizerStyle.RIPPLE to stringResource(R.string.visualizer_ripple),
    )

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
      text = stringResource(R.string.capsule_visualizer_shape),
      style = SonanceStageTokens.type.labelStrong,
      color = colors.inkPrimary,
    )
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      visualizerOptions.forEach { (style, label) ->
        val selected = selectedStyle == style
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(6.dp),
          modifier =
            Modifier.weight(1f)
              .clip(SonanceStageTokens.shapes.control)
              .background(if (selected) colors.accent.copy(alpha = 0.14f) else colors.tray)
              .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) colors.accent else colors.border,
                shape = SonanceStageTokens.shapes.control,
              )
              .clickable { onSelectStyle(style) }
              .padding(vertical = 10.dp, horizontal = 6.dp),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.clip(CircleShape)
                .background(Color(0xFF0E0E15))
                .padding(horizontal = 10.dp, vertical = 6.dp),
          ) {
            DynamicIslandVisualizerGraphic(
              style = style,
              isPlaying = true,
              color = colors.accent,
              barWidthDp = 2.6f,
              maxHeightDp = 16f,
            )
          }
          Text(
            text = label,
            style =
              SonanceStageTokens.type.microTag.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              ),
            color = if (selected) colors.accent else colors.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
private fun PlayerInterfaceSection(
  playerBackground: PlayerBackgroundStyle,
  miniPlayerBackground: PlayerBackgroundStyle,
  playerButtonsStyle: PlayerButtonsStyle,
  sliderStyle: SliderStyle,
  squigglySlider: Boolean,
  thumbnailCornerRadius: Float,
  onOpenPlayerBackgroundDialog: () -> Unit,
  onOpenMiniPlayerBackgroundDialog: () -> Unit,
  onOpenPlayerButtonsStyleDialog: () -> Unit,
  onOpenSliderOptionDialog: () -> Unit,
  onOpenThumbnailCornerRadiusDialog: () -> Unit,
) {
  val (hidePlayerThumbnail, onHidePlayerThumbnailChange) =
    rememberPreference(HidePlayerThumbnailKey, defaultValue = false)
  val (cropAlbumArt, onCropAlbumArtChange) =
    rememberPreference(CropAlbumArtKey, defaultValue = true)
  val (rotatingThumbnail, onRotatingThumbnailChange) =
    rememberPreference(RotatingThumbnailKey, defaultValue = false)
  val (canvasThumbnailAnimation, onCanvasThumbnailAnimationChange) =
    rememberPreference(CanvasThumbnailAnimationKey, defaultValue = false)
  val (canvasSourcePriority, onCanvasSourcePriorityChange) =
    rememberEnumPreference(
      CanvasSourcePriorityKey,
      defaultValue = CanvasSourcePriority.APPLE_MUSIC,
    )
  val (hideStatusBarOnFullscreen, onHideStatusBarOnFullscreenChange) =
    rememberPreference(HideStatusBarOnFullscreenKey, defaultValue = false)

  StageSettingsGroup(title = stringResource(R.string.player_interface_section)) {
    StageSettingsNavRow(
      iconRes = R.drawable.gradient,
      title = stringResource(R.string.player_background_style),
      subtitle = stringResource(R.string.player_bg_style_desc_ui),
      valueBadge = playerBackgroundLabel(playerBackground),
      onClick = onOpenPlayerBackgroundDialog,
    )
    StageSettingsNavRow(
      iconRes = R.drawable.dock_to_top,
      title = stringResource(R.string.miniplayer_background_style),
      subtitle = stringResource(R.string.miniplayer_bg_style_desc_ui),
      valueBadge = playerBackgroundLabel(miniPlayerBackground),
      onClick = onOpenMiniPlayerBackgroundDialog,
    )
    StageSettingsNavRow(
      iconRes = R.drawable.palette,
      title = stringResource(R.string.player_buttons_style),
      subtitle = stringResource(R.string.player_buttons_style_desc_ui),
      valueBadge = playerButtonsStyleLabel(playerButtonsStyle),
      onClick = onOpenPlayerButtonsStyleDialog,
    )
    StageSettingsNavRow(
      iconRes = R.drawable.sliders,
      title = stringResource(R.string.player_slider_style),
      subtitle = stringResource(R.string.player_slider_style_desc_ui),
      valueBadge = sliderStyleLabel(sliderStyle, squigglySlider),
      onClick = onOpenSliderOptionDialog,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.hide_image,
      title = stringResource(R.string.hide_player_thumbnail),
      subtitle = stringResource(R.string.hide_player_thumbnail_desc),
      checked = hidePlayerThumbnail,
      onCheckedChange = onHidePlayerThumbnailChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.crop,
      title = stringResource(R.string.crop_album_art),
      subtitle = stringResource(R.string.crop_album_art_desc),
      checked = cropAlbumArt,
      onCheckedChange = onCropAlbumArtChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.sync,
      title = stringResource(R.string.rotating_thumbnail),
      subtitle = stringResource(R.string.rotating_thumbnail_desc),
      checked = rotatingThumbnail,
      onCheckedChange = onRotatingThumbnailChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.ic_canvas,
      title = stringResource(R.string.sonance_canvas),
      subtitle = stringResource(R.string.sonance_canvas_desc),
      checked = canvasThumbnailAnimation,
      onCheckedChange = onCanvasThumbnailAnimationChange,
    )
    AnimatedVisibility(visible = canvasThumbnailAnimation) {
      AppearanceSegmentedBlock(
        title = stringResource(R.string.canvas_source_priority),
        options =
          listOf(
            CanvasSourcePriority.APPLE_MUSIC to stringResource(R.string.canvas_source_apple_music),
            CanvasSourcePriority.SPOTIFY to "Spotify",
          ),
        selected = canvasSourcePriority,
        onSelect = onCanvasSourcePriorityChange,
      )
    }
    StageSettingsToggleRow(
      iconRes = R.drawable.fullscreen,
      title = stringResource(R.string.hide_status_bar_on_fullscreen),
      subtitle = stringResource(R.string.hide_status_bar_on_fullscreen_desc),
      checked = hideStatusBarOnFullscreen,
      onCheckedChange = onHideStatusBarOnFullscreenChange,
    )
    StageSettingsNavRow(
      iconRes = R.drawable.image,
      title = stringResource(R.string.thumbnail_corner_radius),
      subtitle = stringResource(R.string.thumbnail_corner_radius_desc_ui),
      valueBadge = "${thumbnailCornerRadius.roundToInt()} dp",
      onClick = onOpenThumbnailCornerRadiusDialog,
    )
  }
}

@Composable
private fun LyricsDisplaySection(
  lyricsAnimationStyle: LyricsAnimationStyle,
  onOpenLyricsAnimationStyleDialog: () -> Unit,
) {
  val (lyricsPosition, onLyricsPositionChange) =
    rememberEnumPreference(LyricsTextPositionKey, defaultValue = LyricsPosition.LEFT)
  val (lyricsTextSize, onLyricsTextSizeChange) =
    rememberPreference(LyricsTextSizeKey, defaultValue = 24f)
  val (lyricsLineSpacing, onLyricsLineSpacingChange) =
    rememberPreference(LyricsLineSpacingKey, defaultValue = 1.3f)
  val (lyricsGlowEffect, onLyricsGlowEffectChange) =
    rememberPreference(LyricsGlowEffectKey, defaultValue = false)
  val (lyricsStandardBlur, onLyricsStandardBlurChange) =
    rememberPreference(LyricsStandardBlurKey, defaultValue = false)
  val (lyricsClick, onLyricsClickChange) = rememberPreference(LyricsClickKey, defaultValue = true)
  val (lyricsScroll, onLyricsScrollChange) =
    rememberPreference(LyricsScrollKey, defaultValue = true)
  val (swipeLyrics, onSwipeLyricsChange) = rememberPreference(SwipeLyricsKey, defaultValue = false)
  val (enableLyricsThumbnailPlayPause, onEnableLyricsThumbnailPlayPauseChange) =
    rememberPreference(EnableLyricsThumbnailPlayPauseKey, defaultValue = false)

  StageSettingsGroup(title = stringResource(R.string.lyrics_display_section)) {
    AppearanceSegmentedBlock(
      title = stringResource(R.string.lyrics_text_position),
      options =
        listOf(
          LyricsPosition.LEFT to stringResource(R.string.left),
          LyricsPosition.CENTER to stringResource(R.string.center),
          LyricsPosition.RIGHT to stringResource(R.string.right),
        ),
      selected = lyricsPosition,
      onSelect = onLyricsPositionChange,
    )
    StageSettingsNavRow(
      iconRes = R.drawable.lyrics,
      title = stringResource(R.string.lyrics_animation_style),
      subtitle = stringResource(R.string.lyrics_animation_desc_ui),
      valueBadge = lyricsAnimationStyleLabel(lyricsAnimationStyle, useKineticLabels = true),
      onClick = onOpenLyricsAnimationStyleDialog,
    )
    StageSettingsSliderRow(
      title = stringResource(R.string.lyrics_text_size),
      valueText = "${lyricsTextSize.roundToInt()} sp",
      value = lyricsTextSize,
      valueRange = 16f..36f,
      onValueChange = onLyricsTextSizeChange,
    )
    StageSettingsSliderRow(
      title = stringResource(R.string.lyrics_line_spacing),
      valueText = "%.1fx".format(lyricsLineSpacing),
      value = lyricsLineSpacing,
      valueRange = 1.0f..3.0f,
      onValueChange = onLyricsLineSpacingChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.star,
      title = stringResource(R.string.lyrics_glow_effect),
      subtitle = stringResource(R.string.lyrics_glow_effect_desc),
      checked = lyricsGlowEffect,
      onCheckedChange = onLyricsGlowEffectChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.lyrics,
      title = stringResource(R.string.standard_lyrics_blur),
      subtitle = stringResource(R.string.apple_music_lyrics_blur_desc),
      checked = lyricsStandardBlur,
      onCheckedChange = onLyricsStandardBlurChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.lyrics,
      title = stringResource(R.string.lyrics_click_change),
      subtitle = stringResource(R.string.lyrics_click_change_desc),
      checked = lyricsClick,
      onCheckedChange = onLyricsClickChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.lyrics,
      title = stringResource(R.string.lyrics_auto_scroll),
      subtitle = stringResource(R.string.lyrics_auto_scroll_desc),
      checked = lyricsScroll,
      onCheckedChange = onLyricsScrollChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.swipe,
      title = stringResource(R.string.lyrics_swipe_to_change_song),
      subtitle = stringResource(R.string.lyrics_swipe_to_change_song_desc),
      checked = swipeLyrics,
      onCheckedChange = onSwipeLyricsChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.play,
      title = stringResource(R.string.lyrics_thumbnail_play_pause),
      subtitle = stringResource(R.string.lyrics_thumbnail_play_pause_desc),
      checked = enableLyricsThumbnailPlayPause,
      onCheckedChange = onEnableLyricsThumbnailPlayPauseChange,
    )
  }
}

@Composable
private fun NavigationAndGesturesSection(
  defaultChip: LibraryFilter,
  gridItemSize: GridItemSize,
  onOpenDefaultChipDialog: () -> Unit,
  onOpenGridSizeDialog: () -> Unit,
) {
  val (defaultOpenTab, onDefaultOpenTabChange) =
    rememberEnumPreference(DefaultOpenTabKey, defaultValue = NavigationTab.HOME)
  val (listenTogetherInTopBar, onListenTogetherInTopBarChange) =
    rememberPreference(ListenTogetherInTopBarKey, defaultValue = true)
  val (swipeThumbnail, onSwipeThumbnailChange) =
    rememberPreference(SwipeThumbnailKey, defaultValue = true)
  val (swipeSensitivity, onSwipeSensitivityChange) =
    rememberPreference(SwipeSensitivityKey, defaultValue = 0.73f)
  val (swipeToSong, onSwipeToSongChange) = rememberPreference(SwipeToSongKey, defaultValue = true)
  val (swipeToRemoveSong, onSwipeToRemoveSongChange) =
    rememberPreference(SwipeToRemoveSongKey, defaultValue = false)
  val (showCommentButton, onShowCommentButtonChange) =
    rememberPreference(ShowCommentButtonKey, defaultValue = false)

  StageSettingsGroup(title = stringResource(R.string.navigation_gestures_section)) {
    AppearanceSegmentedBlock(
      title = stringResource(R.string.default_open_tab),
      options =
        listOf(
          NavigationTab.HOME to stringResource(R.string.home),
          NavigationTab.SEARCH to stringResource(R.string.search),
          NavigationTab.LIBRARY to stringResource(R.string.filter_library),
        ),
      selected = defaultOpenTab,
      onSelect = onDefaultOpenTabChange,
    )
    StageSettingsNavRow(
      iconRes = R.drawable.tune,
      title = stringResource(R.string.default_lib_chips),
      subtitle = stringResource(R.string.default_lib_chips_desc_ui),
      valueBadge = libraryFilterLabel(defaultChip),
      onClick = onOpenDefaultChipDialog,
    )
    StageSettingsNavRow(
      iconRes = R.drawable.grid_view,
      title = stringResource(R.string.grid_cell_size),
      subtitle = stringResource(R.string.grid_cell_size_desc_ui),
      valueBadge = gridItemSizeLabel(gridItemSize),
      onClick = onOpenGridSizeDialog,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.group,
      title = stringResource(R.string.listen_together_in_top_bar),
      subtitle = stringResource(R.string.listen_together_in_top_bar_desc),
      checked = listenTogetherInTopBar,
      onCheckedChange = onListenTogetherInTopBarChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.swipe,
      title = stringResource(R.string.enable_swipe_thumbnail),
      subtitle = stringResource(R.string.enable_swipe_thumbnail_desc),
      checked = swipeThumbnail,
      onCheckedChange = onSwipeThumbnailChange,
    )
    StageSettingsSliderRow(
      title = stringResource(R.string.swipe_sensitivity),
      valueText = "${(swipeSensitivity * 100).roundToInt()}%",
      value = swipeSensitivity,
      valueRange = 0.1f..1.0f,
      onValueChange = onSwipeSensitivityChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.swipe,
      title = stringResource(R.string.swipe_song_to_add),
      subtitle = stringResource(R.string.swipe_song_to_add_desc),
      checked = swipeToSong,
      onCheckedChange = onSwipeToSongChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.delete,
      title = stringResource(R.string.swipe_song_to_remove),
      subtitle = stringResource(R.string.swipe_song_to_remove_desc),
      checked = swipeToRemoveSong,
      onCheckedChange = onSwipeToRemoveSongChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.chat_msg,
      title = stringResource(R.string.show_comment_button),
      subtitle = stringResource(R.string.show_comment_button_desc),
      checked = showCommentButton,
      onCheckedChange = onShowCommentButtonChange,
    )
  }
}

@Composable
private fun HomePlaylistsVisibilitySection() {
  val (showLikedPlaylist, onShowLikedPlaylistChange) =
    rememberPreference(ShowLikedPlaylistKey, defaultValue = true)
  val (showDownloadedPlaylist, onShowDownloadedPlaylistChange) =
    rememberPreference(ShowDownloadedPlaylistKey, defaultValue = true)
  val (showExportedPlaylist, onShowExportedPlaylistChange) =
    rememberPreference(ShowExportedPlaylistKey, defaultValue = true)
  val (showTopPlaylist, onShowTopPlaylistChange) =
    rememberPreference(ShowTopPlaylistKey, defaultValue = true)
  val (showCachedPlaylist, onShowCachedPlaylistChange) =
    rememberPreference(ShowCachedPlaylistKey, defaultValue = true)

  StageSettingsGroup(title = stringResource(R.string.home_playlists_section)) {
    StageSettingsToggleRow(
      iconRes = R.drawable.favorite,
      title = stringResource(R.string.show_liked_playlist),
      subtitle = stringResource(R.string.show_liked_playlist_desc),
      checked = showLikedPlaylist,
      onCheckedChange = onShowLikedPlaylistChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.download,
      title = stringResource(R.string.show_downloaded_playlist),
      subtitle = stringResource(R.string.show_downloaded_playlist_desc),
      checked = showDownloadedPlaylist,
      onCheckedChange = onShowDownloadedPlaylistChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.folder_managed,
      title = stringResource(R.string.action_exported),
      subtitle = stringResource(R.string.action_exported_desc),
      checked = showExportedPlaylist,
      onCheckedChange = onShowExportedPlaylistChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.trending_up,
      title = stringResource(R.string.show_top_playlist),
      subtitle = stringResource(R.string.show_top_playlist_desc),
      checked = showTopPlaylist,
      onCheckedChange = onShowTopPlaylistChange,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.cached,
      title = stringResource(R.string.show_cached_playlist),
      subtitle = stringResource(R.string.show_cached_playlist_desc),
      checked = showCachedPlaylist,
      onCheckedChange = onShowCachedPlaylistChange,
    )
  }
}

@Composable
private fun <T> AppearanceSegmentedBlock(
  title: String,
  options: List<Pair<T, String>>,
  selected: T,
  onSelect: (T) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val optionMap = options.toMap()
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(SonanceStageTokens.shapes.row)
        .background(colors.sleeve)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.row)
        .padding(14.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = title,
      style = SonanceStageTokens.type.labelStrong,
      color = colors.inkPrimary,
    )
    StageSegmentedTabs(
      items = options.map { it.first },
      selectedItem = selected,
      onSelect = onSelect,
      labelProvider = { optionMap[it].orEmpty() },
      modifier = Modifier.fillMaxWidth(),
    )
  }
}

@Composable
private fun appFontLabel(selectedFontValue: String): String =
  when (AppFont.fromValue(selectedFontValue)) {
    AppFont.SYSTEM -> stringResource(R.string.font_system)
    AppFont.GOOGLE_SANS -> stringResource(R.string.font_google_sans)
    AppFont.SANS_FLEX -> stringResource(R.string.font_sans_flex)
    AppFont.OUTFIT -> stringResource(R.string.font_outfit)
    AppFont.PLUS_JAKARTA_SANS -> stringResource(R.string.font_plus_jakarta_sans)
    AppFont.CUSTOM -> stringResource(R.string.font_custom)
  }

@Composable
private fun playerBackgroundLabel(style: PlayerBackgroundStyle): String =
  when (style) {
    PlayerBackgroundStyle.DEFAULT -> stringResource(R.string.follow_theme)
    PlayerBackgroundStyle.GRADIENT -> stringResource(R.string.gradient)
    PlayerBackgroundStyle.BLUR -> stringResource(R.string.player_background_blur)
    PlayerBackgroundStyle.GLOW_ANIMATED -> stringResource(R.string.glow_animated)
    PlayerBackgroundStyle.LIVE_MESH -> stringResource(R.string.live_mesh)
    PlayerBackgroundStyle.LIQUID_GLASS -> stringResource(R.string.player_background_liquid_glass)
    else -> stringResource(R.string.follow_theme)
  }

@Composable
private fun playerButtonsStyleLabel(style: PlayerButtonsStyle): String =
  when (style) {
    PlayerButtonsStyle.DEFAULT -> stringResource(R.string.default_style)
    PlayerButtonsStyle.PRIMARY -> stringResource(R.string.primary_color_style)
    PlayerButtonsStyle.TERTIARY -> stringResource(R.string.tertiary_color_style)
    PlayerButtonsStyle.MINIMAL -> stringResource(R.string.minimal_style)
  }

@Composable
private fun sliderStyleLabel(style: SliderStyle, squigglySlider: Boolean): String =
  when (style) {
    SliderStyle.DEFAULT -> stringResource(R.string.slider_bar)
    SliderStyle.WAVY ->
      if (squigglySlider) stringResource(R.string.squiggly) else stringResource(R.string.wavy)
    SliderStyle.SLIM -> stringResource(R.string.slim)
  }

@Composable
private fun lyricsAnimationStyleLabel(
  style: LyricsAnimationStyle,
  useKineticLabels: Boolean,
): String =
  when (style) {
    LyricsAnimationStyle.NONE -> stringResource(R.string.none)
    LyricsAnimationStyle.FADE -> stringResource(R.string.fade)
    LyricsAnimationStyle.GLOW -> stringResource(R.string.glow)
    LyricsAnimationStyle.SLIDE -> stringResource(R.string.slide)
    LyricsAnimationStyle.KARAOKE -> stringResource(R.string.karaoke)
    LyricsAnimationStyle.APPLE ->
      stringResource(if (useKineticLabels) R.string.kinetic_glow else R.string.apple_music_style)
    LyricsAnimationStyle.APPLE_V2 ->
      stringResource(
        if (useKineticLabels) R.string.kinetic_letters else R.string.apple_music_style_letter
      )
    LyricsAnimationStyle.echomusic_1 -> stringResource(R.string.lyrics_style_fluid)
    LyricsAnimationStyle.LYRICS_V2 -> stringResource(R.string.lyrics_v2_fluid)
    LyricsAnimationStyle.METRO_LYRICS -> stringResource(R.string.lyrics_animation_metro)
  }

@Composable
private fun libraryFilterLabel(filter: LibraryFilter): String =
  when (filter) {
    LibraryFilter.SONGS -> stringResource(R.string.songs)
    LibraryFilter.ARTISTS -> stringResource(R.string.artists)
    LibraryFilter.ALBUMS -> stringResource(R.string.albums)
    LibraryFilter.PLAYLISTS -> stringResource(R.string.playlists)
    LibraryFilter.LIBRARY -> stringResource(R.string.filter_library)
    LibraryFilter.LOCAL -> stringResource(R.string.filter_local)
    LibraryFilter.SPOTIFY -> "Spotify"
    LibraryFilter.PODCASTS -> stringResource(R.string.filter_podcasts)
  }

@Composable
private fun gridItemSizeLabel(size: GridItemSize): String =
  when (size) {
    GridItemSize.BIG -> stringResource(R.string.big)
    GridItemSize.SMALL -> stringResource(R.string.small)
  }

enum class DarkMode {
  ON,
  OFF,
  AUTO,
}

enum class NavigationTab {
  HOME,
  SEARCH,
  LIBRARY,
}

enum class LyricsPosition {
  LEFT,
  CENTER,
  RIGHT,
}

enum class PlayerTextAlignment {
  SIDED,
  CENTER,
}
