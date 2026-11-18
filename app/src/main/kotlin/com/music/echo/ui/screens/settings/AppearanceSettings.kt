package echo.music.iad1tya.ui.screens.settings

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.navigation.NavController
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.AppFont
import echo.music.iad1tya.constants.AppIconTypeKey
import echo.music.iad1tya.constants.AppleMusicLyricsBlurKey
import echo.music.iad1tya.constants.CanvasThumbnailAnimationKey
import echo.music.iad1tya.constants.ChipSortTypeKey
import echo.music.iad1tya.constants.CropAlbumArtKey
import echo.music.iad1tya.constants.DefaultOpenTabKey
import echo.music.iad1tya.constants.DensityScale
import echo.music.iad1tya.constants.DensityScaleKey
import echo.music.iad1tya.constants.DynamicThemeKey
import echo.music.iad1tya.constants.EnableClickHapticsKey
import echo.music.iad1tya.constants.EnableHapticsKey
import echo.music.iad1tya.constants.EnableHighRefreshRateKey
import echo.music.iad1tya.constants.EnableLongPressHapticsKey
import echo.music.iad1tya.constants.EnableLyricsThumbnailPlayPauseKey
import echo.music.iad1tya.constants.EnableScrollEdgeHapticsKey
import echo.music.iad1tya.constants.EnableSliderHapticsKey
import echo.music.iad1tya.constants.GridItemSize
import echo.music.iad1tya.constants.GridItemsSizeKey
import echo.music.iad1tya.constants.HapticIntensity
import echo.music.iad1tya.constants.HapticIntensityKey
import echo.music.iad1tya.constants.HidePlayerThumbnailKey
import echo.music.iad1tya.constants.HideStatusBarOnFullscreenKey
import echo.music.iad1tya.constants.LibraryFilter
import echo.music.iad1tya.constants.ListenTogetherInTopBarKey
import echo.music.iad1tya.constants.LyricsAnimationStyle
import echo.music.iad1tya.constants.LyricsAnimationStyleKey
import echo.music.iad1tya.constants.LyricsClickKey
import echo.music.iad1tya.constants.LyricsGlowEffectKey
import echo.music.iad1tya.constants.LyricsLineSpacingKey
import echo.music.iad1tya.constants.LyricsScrollKey
import echo.music.iad1tya.constants.LyricsStandardBlurKey
import echo.music.iad1tya.constants.LyricsTextPositionKey
import echo.music.iad1tya.constants.LyricsTextSizeKey
import echo.music.iad1tya.constants.MiniPlayerBackgroundStyleKey
import echo.music.iad1tya.constants.PlayerBackgroundStyle
import echo.music.iad1tya.constants.PlayerBackgroundStyleKey
import echo.music.iad1tya.constants.PlayerButtonsStyle
import echo.music.iad1tya.constants.PlayerButtonsStyleKey
import echo.music.iad1tya.constants.RotatingThumbnailKey
import echo.music.iad1tya.constants.SelectedFontKey
import echo.music.iad1tya.constants.SelectedThemeColorKey
import echo.music.iad1tya.constants.ShowBottomPlaylistKey
import echo.music.iad1tya.constants.ShowCachedPlaylistKey
import echo.music.iad1tya.constants.ShowCommentButtonKey
import echo.music.iad1tya.constants.ShowDownloadedPlaylistKey
import echo.music.iad1tya.constants.ShowExportedPlaylistKey
import echo.music.iad1tya.constants.ShowLikedPlaylistKey
import echo.music.iad1tya.constants.ShowTopPlaylistKey
import echo.music.iad1tya.constants.SliderStyle
import echo.music.iad1tya.constants.SliderStyleKey
import echo.music.iad1tya.constants.SquigglySliderKey
import echo.music.iad1tya.constants.WavyPlayPauseKey
import echo.music.iad1tya.constants.SwipeLyricsKey
import echo.music.iad1tya.constants.SwipeSensitivityKey
import echo.music.iad1tya.constants.SwipeThumbnailKey
import echo.music.iad1tya.constants.SwipeToRemoveSongKey
import echo.music.iad1tya.constants.SwipeToSongKey
import echo.music.iad1tya.constants.ThumbnailCornerRadiusKey
import echo.music.iad1tya.constants.UseNewPlayerDesignKey
import echo.music.iad1tya.ui.component.DefaultDialog
import echo.music.iad1tya.ui.component.EnumDialog
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.SonanceCard
import echo.music.iad1tya.ui.component.SonanceDivider
import echo.music.iad1tya.ui.component.SonanceNavRow
import echo.music.iad1tya.ui.component.SonanceSectionHeader
import echo.music.iad1tya.ui.component.SonanceSegmentedControl
import echo.music.iad1tya.ui.component.SonanceSliderTile
import echo.music.iad1tya.ui.component.SonanceToggleRow
import echo.music.iad1tya.ui.theme.SonanceColors
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.ui.component.Material3SettingsGroup
import echo.music.iad1tya.ui.component.Material3SettingsItem
import echo.music.iad1tya.ui.component.PlayerSliderTrack
import echo.music.iad1tya.ui.component.SquigglySlider
import echo.music.iad1tya.ui.component.ThumbnailCornerRadiusModal
import echo.music.iad1tya.ui.component.WavySlider
import echo.music.iad1tya.ui.theme.DefaultThemeColor
import echo.music.iad1tya.ui.theme.PlayerSliderColors
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.AppIconType
import echo.music.iad1tya.utils.IconUtils
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceSettings(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  activity: Activity,
  snackbarHostState: SnackbarHostState,
  highlightKey: String? = null
) {
  val scrollState = androidx.compose.foundation.rememberScrollState()

  val (selectedFontValue) = rememberPreference(SelectedFontKey, defaultValue = AppFont.SYSTEM.value)
  val (dynamicTheme, onDynamicThemeChange) =
    rememberPreference(DynamicThemeKey, defaultValue = true)
  val (enableLegacyIcon, onEnableLegacyIconChange) =
    rememberPreference(echo.music.iad1tya.constants.EnableLegacyIconKey, defaultValue = false)

  val (appIconType, onAppIconTypeChange) =
    rememberEnumPreference(
      echo.music.iad1tya.constants.AppIconTypeKey,
      defaultValue = echo.music.iad1tya.utils.AppIconType.DEFAULT
    )

  var showAppIconDialog by rememberSaveable { mutableStateOf(false) }
  val (enableHighRefreshRate, onEnableHighRefreshRateChange) =
    rememberPreference(echo.music.iad1tya.constants.EnableHighRefreshRateKey, defaultValue = true)
  val (liveBlurDensity, onLiveBlurDensityChange) =
    rememberPreference(echo.music.iad1tya.constants.LiveBlurDensityKey, defaultValue = 50f)
  val (selectedThemeColorInt) =
    rememberPreference(SelectedThemeColorKey, defaultValue = DefaultThemeColor.toArgb())

  val isUsingCustomColor = selectedThemeColorInt != DefaultThemeColor.toArgb()
  val coroutineScope = rememberCoroutineScope()

  fun handleIconChange(iconType: echo.music.iad1tya.utils.AppIconType) {
    onAppIconTypeChange(iconType)
    IconUtils.setIcon(activity, iconType)
    coroutineScope.launch {
      val result =
        snackbarHostState.showSnackbar(
          message = "Icon updated, restart to apply",
          actionLabel = "Restart"
        )
      if (result == SnackbarResult.ActionPerformed) {
        val packageManager = activity.packageManager
        val intent = packageManager.getLaunchIntentForPackage(activity.packageName)
        val componentName = intent?.component
        val mainIntent = Intent.makeRestartActivityTask(componentName)
        activity.startActivity(mainIntent)
        Runtime.getRuntime().exit(0)
      }
    }
  }

  val (useNewPlayerDesign, onUseNewPlayerDesignChange) =
    rememberPreference(UseNewPlayerDesignKey, defaultValue = true)
  val (showCodecOnPlayer, onShowCodecOnPlayerChange) =
    rememberPreference(echo.music.iad1tya.constants.ShowCodecOnPlayerKey, defaultValue = false)
  val (hidePlayerSlider, onHidePlayerSliderChange) =
    rememberPreference(echo.music.iad1tya.constants.HidePlayerSliderKey, defaultValue = false)
  val (hidePlayerThumbnail, onHidePlayerThumbnailChange) =
    rememberPreference(HidePlayerThumbnailKey, defaultValue = false)
  val (cropAlbumArt, onCropAlbumArtChange) =
    rememberPreference(CropAlbumArtKey, defaultValue = false)
  val (playerBackground, onPlayerBackgroundChange) =
    rememberEnumPreference(PlayerBackgroundStyleKey, defaultValue = PlayerBackgroundStyle.GRADIENT)
  androidx.compose.runtime.LaunchedEffect(playerBackground) {
    if (playerBackground == PlayerBackgroundStyle.APPLE_MUSIC) {
      onPlayerBackgroundChange(PlayerBackgroundStyle.GRADIENT)
    }
  }
  val (miniPlayerBackground, onMiniPlayerBackgroundChange) =
    rememberEnumPreference(
      MiniPlayerBackgroundStyleKey,
      defaultValue = PlayerBackgroundStyle.DEFAULT
    )

  val (defaultOpenTab, onDefaultOpenTabChange) =
    rememberEnumPreference(DefaultOpenTabKey, defaultValue = NavigationTab.HOME)
  val (playerButtonsStyle, onPlayerButtonsStyleChange) =
    rememberEnumPreference(PlayerButtonsStyleKey, defaultValue = PlayerButtonsStyle.DEFAULT)
  val (lyricsPosition, onLyricsPositionChange) =
    rememberEnumPreference(LyricsTextPositionKey, defaultValue = LyricsPosition.LEFT)
  val (lyricsClick, onLyricsClickChange) = rememberPreference(LyricsClickKey, defaultValue = true)
  val (lyricsScroll, onLyricsScrollChange) =
    rememberPreference(LyricsScrollKey, defaultValue = true)
  val (lyricsAnimationStyle, onLyricsAnimationStyleChange) =
    rememberEnumPreference(LyricsAnimationStyleKey, defaultValue = LyricsAnimationStyle.echomusic_1)
  val (lyricsTextSize, onLyricsTextSizeChange) =
    rememberPreference(LyricsTextSizeKey, defaultValue = 24f)
  val (lyricsLineSpacing, onLyricsLineSpacingChange) =
    rememberPreference(LyricsLineSpacingKey, defaultValue = 1.3f)
  val (lyricsGlowEffect, onLyricsGlowEffectChange) =
    rememberPreference(LyricsGlowEffectKey, defaultValue = false)
  val (appleMusicLyricsBlur, onAppleMusicLyricsBlurChange) =
    rememberPreference(AppleMusicLyricsBlurKey, defaultValue = true)
  val (lyricsStandardBlur, onLyricsStandardBlurChange) =
    rememberPreference(LyricsStandardBlurKey, defaultValue = false)
  val (swipeLyrics, onSwipeLyricsChange) = rememberPreference(SwipeLyricsKey, defaultValue = false)
  val (enableLyricsThumbnailPlayPause, onEnableLyricsThumbnailPlayPauseChange) =
    rememberPreference(EnableLyricsThumbnailPlayPauseKey, defaultValue = false)
  val (hideStatusBarOnFullscreen, onHideStatusBarOnFullscreenChange) =
    rememberPreference(HideStatusBarOnFullscreenKey, defaultValue = false)

  val (sliderStyle, onSliderStyleChange) =
    rememberEnumPreference(SliderStyleKey, defaultValue = SliderStyle.SLIM)
  val (squigglySlider, onSquigglySliderChange) =
    rememberPreference(SquigglySliderKey, defaultValue = false)
  val (wavyPlayPause, onWavyPlayPauseChange) =
    rememberPreference(WavyPlayPauseKey, defaultValue = true)
  val (swipeThumbnail, onSwipeThumbnailChange) =
    rememberPreference(SwipeThumbnailKey, defaultValue = true)
  val (swipeSensitivity, onSwipeSensitivityChange) =
    rememberPreference(SwipeSensitivityKey, defaultValue = 0.73f)
  val (canvasThumbnailAnimation, onCanvasThumbnailAnimationChange) =
    rememberPreference(CanvasThumbnailAnimationKey, defaultValue = false)
  val (rotatingThumbnail, onRotatingThumbnailChange) =
    rememberPreference(RotatingThumbnailKey, defaultValue = false)
  val (gridItemSize, onGridItemSizeChange) =
    rememberEnumPreference(GridItemsSizeKey, defaultValue = GridItemSize.SMALL)

  val context = activity as Context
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

  val (listenTogetherInTopBar, onListenTogetherInTopBarChange) =
    rememberPreference(ListenTogetherInTopBarKey, defaultValue = true)

  val (swipeToSong, onSwipeToSongChange) = rememberPreference(SwipeToSongKey, defaultValue = true)

  val (swipeToRemoveSong, onSwipeToRemoveSongChange) =
    rememberPreference(SwipeToRemoveSongKey, defaultValue = false)

  val (showLikedPlaylist, onShowLikedPlaylistChange) =
    rememberPreference(ShowLikedPlaylistKey, defaultValue = true)
  val (showDownloadedPlaylist, onShowDownloadedPlaylistChange) =
    rememberPreference(ShowDownloadedPlaylistKey, defaultValue = true)
  val (showExportedPlaylist, onShowExportedPlaylistChange) =
    rememberPreference(ShowExportedPlaylistKey, defaultValue = true)
  val (showTopPlaylist, onShowTopPlaylistChange) =
    rememberPreference(ShowTopPlaylistKey, defaultValue = true)
  val (showBottomPlaylist, onShowBottomPlaylistChange) =
    rememberPreference(ShowBottomPlaylistKey, defaultValue = true)
  val (showCachedPlaylist, onShowCachedPlaylistChange) =
    rememberPreference(ShowCachedPlaylistKey, defaultValue = true)
  val (showCommentButton, onShowCommentButtonChange) =
    rememberPreference(ShowCommentButtonKey, defaultValue = false)

  val availableBackgroundStyles =
    PlayerBackgroundStyle.entries.filter {
      it != PlayerBackgroundStyle.BLUR || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    }

  val availableMiniPlayerBackgroundStyles =
    availableBackgroundStyles.filter {
      it != PlayerBackgroundStyle.APPLE_MUSIC && it != PlayerBackgroundStyle.GRADIENT
    }

  val (defaultChip, onDefaultChipChange) =
    rememberEnumPreference(key = ChipSortTypeKey, defaultValue = LibraryFilter.LIBRARY)

  var showSliderOptionDialog by rememberSaveable { mutableStateOf(false) }

  var showPlayerBackgroundDialog by rememberSaveable { mutableStateOf(false) }

  var showMiniPlayerBackgroundDialog by rememberSaveable { mutableStateOf(false) }

  var showPlayerButtonsStyleDialog by rememberSaveable { mutableStateOf(false) }

  var showLyricsPositionDialog by rememberSaveable { mutableStateOf(false) }

  var showLyricsAnimationStyleDialog by rememberSaveable { mutableStateOf(false) }

  var showLyricsTextSizeDialog by rememberSaveable { mutableStateOf(false) }

  var showLyricsLineSpacingDialog by rememberSaveable { mutableStateOf(false) }

  if (showLyricsPositionDialog) {
    EnumDialog(
      onDismiss = { showLyricsPositionDialog = false },
      onSelect = {
        onLyricsPositionChange(it)
        showLyricsPositionDialog = false
      },
      title = stringResource(R.string.lyrics_text_position),
      current = lyricsPosition,
      values = LyricsPosition.values().toList(),
      valueText = {
        when (it) {
          LyricsPosition.LEFT -> stringResource(R.string.left)
          LyricsPosition.CENTER -> stringResource(R.string.center)
          LyricsPosition.RIGHT -> stringResource(R.string.right)
        }
      }
    )
  }

  if (showLyricsAnimationStyleDialog) {
    EnumDialog(
      onDismiss = { showLyricsAnimationStyleDialog = false },
      onSelect = {
        onLyricsAnimationStyleChange(it)
        showLyricsAnimationStyleDialog = false
      },
      title = stringResource(R.string.lyrics_animation_style),
      current = lyricsAnimationStyle,
      values = LyricsAnimationStyle.values().toList(),
      valueText = {
        when (it) {
          LyricsAnimationStyle.NONE -> stringResource(R.string.none)
          LyricsAnimationStyle.FADE -> stringResource(R.string.fade)
          LyricsAnimationStyle.GLOW -> stringResource(R.string.glow)
          LyricsAnimationStyle.SLIDE -> stringResource(R.string.slide)
          LyricsAnimationStyle.KARAOKE -> stringResource(R.string.karaoke)
          LyricsAnimationStyle.APPLE -> stringResource(R.string.apple_music_style)
          LyricsAnimationStyle.APPLE_V2 -> stringResource(R.string.apple_music_style_letter)
          LyricsAnimationStyle.echomusic_1 -> stringResource(R.string.echomusic_1)
          LyricsAnimationStyle.LYRICS_V2 -> stringResource(R.string.lyrics_v2_fluid)
          LyricsAnimationStyle.METRO_LYRICS -> stringResource(R.string.lyrics_animation_metro)
        }
      }
    )
  }

  if (showLyricsTextSizeDialog) {
    var tempTextSize by remember { mutableFloatStateOf(lyricsTextSize) }

    DefaultDialog(
      onDismiss = {
        tempTextSize = lyricsTextSize
        showLyricsTextSizeDialog = false
      },
      buttons = {
        TextButton(onClick = { tempTextSize = 24f }) { Text(stringResource(R.string.reset)) }

        Spacer(modifier = Modifier.weight(1f))

        TextButton(
          onClick = {
            tempTextSize = lyricsTextSize
            showLyricsTextSizeDialog = false
          }
        ) {
          Text(stringResource(android.R.string.cancel))
        }
        TextButton(
          onClick = {
            onLyricsTextSizeChange(tempTextSize)
            showLyricsTextSizeDialog = false
          }
        ) {
          Text(stringResource(android.R.string.ok))
        }
      }
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(16.dp)
      ) {
        Text(
          text = stringResource(R.string.lyrics_text_size),
          style = MaterialTheme.typography.headlineSmall,
          modifier = Modifier.padding(bottom = 16.dp)
        )

        Text(
          text = "${tempTextSize.roundToInt()} sp",
          style = MaterialTheme.typography.bodyLarge,
          modifier = Modifier.padding(bottom = 16.dp)
        )

        Slider(
          value = tempTextSize,
          onValueChange = { tempTextSize = it },
          valueRange = 16f..36f,
          steps = 19,
          modifier = Modifier.fillMaxWidth()
        )
      }
    }
  }

  if (showLyricsLineSpacingDialog) {
    var tempLineSpacing by remember { mutableFloatStateOf(lyricsLineSpacing) }

    DefaultDialog(
      onDismiss = {
        tempLineSpacing = lyricsLineSpacing
        showLyricsLineSpacingDialog = false
      },
      buttons = {
        TextButton(onClick = { tempLineSpacing = 1.3f }) { Text(stringResource(R.string.reset)) }

        Spacer(modifier = Modifier.weight(1f))

        TextButton(
          onClick = {
            tempLineSpacing = lyricsLineSpacing
            showLyricsLineSpacingDialog = false
          }
        ) {
          Text(stringResource(android.R.string.cancel))
        }
        TextButton(
          onClick = {
            onLyricsLineSpacingChange(tempLineSpacing)
            showLyricsLineSpacingDialog = false
          }
        ) {
          Text(stringResource(android.R.string.ok))
        }
      }
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(16.dp)
      ) {
        Text(
          text = stringResource(R.string.lyrics_line_spacing),
          style = MaterialTheme.typography.headlineSmall,
          modifier = Modifier.padding(bottom = 16.dp)
        )

        Text(
          text = "${String.format("%.1f", tempLineSpacing)}x",
          style = MaterialTheme.typography.bodyLarge,
          modifier = Modifier.padding(bottom = 16.dp)
        )

        Slider(
          value = tempLineSpacing,
          onValueChange = { tempLineSpacing = it },
          valueRange = 1.0f..4.0f,
          steps = 59,
          modifier = Modifier.fillMaxWidth()
        )
      }
    }
  }

  if (showPlayerButtonsStyleDialog) {
    EnumDialog(
      onDismiss = { showPlayerButtonsStyleDialog = false },
      onSelect = {
        onPlayerButtonsStyleChange(it)
        showPlayerButtonsStyleDialog = false
      },
      title = stringResource(R.string.player_buttons_style),
      current = playerButtonsStyle,
      values = PlayerButtonsStyle.values().toList(),
      valueText = {
        when (it) {
          PlayerButtonsStyle.DEFAULT -> stringResource(R.string.default_style)
          PlayerButtonsStyle.PRIMARY -> stringResource(R.string.primary_color_style)
          PlayerButtonsStyle.TERTIARY -> stringResource(R.string.tertiary_color_style)
        }
      }
    )
  }

  if (showPlayerBackgroundDialog) {
    EnumDialog(
      onDismiss = { showPlayerBackgroundDialog = false },
      onSelect = {
        onPlayerBackgroundChange(it)
        showPlayerBackgroundDialog = false
      },
      title = stringResource(R.string.player_background_style),
      current = playerBackground,
      values = availableBackgroundStyles,
      valueText = {
        when (it) {
          PlayerBackgroundStyle.DEFAULT -> stringResource(R.string.follow_theme)
          PlayerBackgroundStyle.GRADIENT -> stringResource(R.string.gradient)
          PlayerBackgroundStyle.BLUR -> stringResource(R.string.player_background_blur)
          PlayerBackgroundStyle.GLOW_ANIMATED -> stringResource(R.string.glow_animated)
          PlayerBackgroundStyle.LIVE_MESH -> stringResource(R.string.live_mesh)
          PlayerBackgroundStyle.LIQUID_GLASS ->
            stringResource(R.string.player_background_liquid_glass)
          else -> stringResource(R.string.follow_theme)
        }
      }
    )
  }

  if (showMiniPlayerBackgroundDialog) {
    EnumDialog(
      onDismiss = { showMiniPlayerBackgroundDialog = false },
      onSelect = {
        onMiniPlayerBackgroundChange(it)
        showMiniPlayerBackgroundDialog = false
      },
      title = stringResource(R.string.miniplayer_background_style),
      current = miniPlayerBackground,
      values = availableMiniPlayerBackgroundStyles,
      valueText = {
        when (it) {
          PlayerBackgroundStyle.DEFAULT -> stringResource(R.string.follow_theme)
          PlayerBackgroundStyle.GRADIENT -> stringResource(R.string.gradient)
          PlayerBackgroundStyle.BLUR -> stringResource(R.string.player_background_blur)
          PlayerBackgroundStyle.GLOW_ANIMATED -> stringResource(R.string.glow_animated)
          PlayerBackgroundStyle.LIVE_MESH -> stringResource(R.string.live_mesh)
          PlayerBackgroundStyle.LIQUID_GLASS ->
            stringResource(R.string.player_background_liquid_glass)
          else -> stringResource(R.string.unknown)
        }
      }
    )
  }

  var showDefaultOpenTabDialog by rememberSaveable { mutableStateOf(false) }

  if (showDefaultOpenTabDialog) {
    EnumDialog(
      onDismiss = { showDefaultOpenTabDialog = false },
      onSelect = {
        onDefaultOpenTabChange(it)
        showDefaultOpenTabDialog = false
      },
      title = stringResource(R.string.default_open_tab),
      current = defaultOpenTab,
      values = NavigationTab.values().toList(),
      valueText = {
        when (it) {
          NavigationTab.HOME -> stringResource(R.string.home)
          NavigationTab.SEARCH -> stringResource(R.string.search)
          NavigationTab.LIBRARY -> stringResource(R.string.filter_library)
        }
      }
    )
  }

  var showDefaultChipDialog by rememberSaveable { mutableStateOf(false) }

  if (showDefaultChipDialog) {
    EnumDialog(
      onDismiss = { showDefaultChipDialog = false },
      onSelect = {
        onDefaultChipChange(it)
        showDefaultChipDialog = false
      },
      title = stringResource(R.string.default_lib_chips),
      current = defaultChip,
      values = LibraryFilter.entries.filter { it != LibraryFilter.SPOTIFY },
      valueText = {
        when (it) {
          LibraryFilter.SONGS -> stringResource(R.string.songs)
          LibraryFilter.ARTISTS -> stringResource(R.string.artists)
          LibraryFilter.ALBUMS -> stringResource(R.string.albums)
          LibraryFilter.PLAYLISTS -> stringResource(R.string.playlists)
          LibraryFilter.LIBRARY -> stringResource(R.string.filter_library)
          LibraryFilter.LOCAL -> stringResource(R.string.filter_local)
          LibraryFilter.SPOTIFY -> "Spotify"
          LibraryFilter.PODCASTS -> stringResource(R.string.filter_podcasts)
        }
      }
    )
  }


  var showGridSizeDialog by rememberSaveable { mutableStateOf(false) }

  if (showGridSizeDialog) {
    EnumDialog(
      onDismiss = { showGridSizeDialog = false },
      onSelect = {
        onGridItemSizeChange(it)
        showGridSizeDialog = false
      },
      title = stringResource(R.string.grid_cell_size),
      current = gridItemSize,
      values = GridItemSize.values().toList(),
      valueText = {
        when (it) {
          GridItemSize.BIG -> stringResource(R.string.big)
          GridItemSize.SMALL -> stringResource(R.string.small)
        }
      }
    )
  }

  if (showRestartDialog) {
    DefaultDialog(
      onDismiss = { showRestartDialog = false },
      buttons = {
        TextButton(onClick = { showRestartDialog = false }) {
          Text(text = stringResource(android.R.string.cancel))
        }
        TextButton(
          onClick = {
            showRestartDialog = false
            val intent =
              context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
              }
            context.startActivity(intent)
            Runtime.getRuntime().exit(0)
          }
        ) {
          Text(text = stringResource(R.string.restart))
        }
      }
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
          text = stringResource(R.string.restart_required),
          style = MaterialTheme.typography.titleLarge
        )
        Text(
          text = stringResource(R.string.density_restart_message),
          style = MaterialTheme.typography.bodyMedium
        )
      }
    }
  }

  if (showDensityScaleDialog) {
    DefaultDialog(
      onDismiss = { showDensityScaleDialog = false },
      buttons = {
        TextButton(onClick = { showDensityScaleDialog = false }) {
          Text(text = stringResource(android.R.string.cancel))
        }
      }
    ) {
      Column {
        DensityScale.entries.forEach { scale ->
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clickable {
                  onDensityScaleChange(scale.value)
                  showDensityScaleDialog = false
                }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = scale.label,
              style = MaterialTheme.typography.bodyLarge,
              color =
                if (densityScale == scale.value) {
                  MaterialTheme.colorScheme.primary
                } else {
                  MaterialTheme.colorScheme.onSurface
                }
            )
          }
        }
      }
    }
  }

  if (showSliderOptionDialog) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    DefaultDialog(
      buttons = {
        TextButton(onClick = { showSliderOptionDialog = false }) {
          Text(text = stringResource(android.R.string.cancel))
        }
      },
      onDismiss = { showSliderOptionDialog = false }
    ) {
      val sliderPreviewColors =
        PlayerSliderColors.getSliderColors(
          MaterialTheme.colorScheme.primary,
          PlayerBackgroundStyle.DEFAULT,
          isSystemInDarkTheme()
        )

      val barItem: @Composable (Modifier) -> Unit = { modifier ->
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(4.dp),
          modifier =
            modifier
              .height(84.dp)
              .clip(RoundedCornerShape(16.dp))
              .border(
                1.dp,
                if (sliderStyle == SliderStyle.DEFAULT && !squigglySlider)
                  MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(16.dp)
              )
              .clickable {
                onSliderStyleChange(SliderStyle.DEFAULT)
                onSquigglySliderChange(false)
                showSliderOptionDialog = false
              }
              .padding(12.dp)
        ) {
          Slider(
            value = 0.35f,
            valueRange = 0f..1f,
            onValueChange = {},
            colors = sliderPreviewColors,
            enabled = false,
            modifier = Modifier.weight(1f)
          )
          Text(
            text = "Bar",
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }

      val wavyItem: @Composable (Modifier) -> Unit = { modifier ->
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(4.dp),
          modifier =
            modifier
              .height(84.dp)
              .clip(RoundedCornerShape(16.dp))
              .border(
                1.dp,
                if (sliderStyle == SliderStyle.WAVY && !squigglySlider)
                  MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(16.dp)
              )
              .clickable {
                onSliderStyleChange(SliderStyle.WAVY)
                onSquigglySliderChange(false)
                showSliderOptionDialog = false
              }
              .padding(12.dp)
        ) {
          WavySlider(
            value = 0.5f,
            valueRange = 0f..1f,
            onValueChange = {},
            colors = sliderPreviewColors,
            modifier = Modifier.weight(1f),
            isPlaying = true,
            enabled = false
          )
          Text(
            text = stringResource(R.string.wavy),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }

      val slimItem: @Composable (Modifier) -> Unit = { modifier ->
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(4.dp),
          modifier =
            modifier
              .height(84.dp)
              .clip(RoundedCornerShape(16.dp))
              .border(
                1.dp,
                if (sliderStyle == SliderStyle.SLIM) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(16.dp)
              )
              .clickable {
                onSliderStyleChange(SliderStyle.SLIM)
                onSquigglySliderChange(false)
                showSliderOptionDialog = false
              }
              .padding(12.dp)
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
            modifier = Modifier.weight(1f)
          )
          Text(
            text = stringResource(R.string.slim),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }

      val squigglyItem: @Composable (Modifier) -> Unit = { modifier ->
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(4.dp),
          modifier =
            modifier
              .height(84.dp)
              .clip(RoundedCornerShape(16.dp))
              .border(
                1.dp,
                if (sliderStyle == SliderStyle.WAVY && squigglySlider)
                  MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(16.dp)
              )
              .clickable {
                onSliderStyleChange(SliderStyle.WAVY)
                onSquigglySliderChange(true)
                showSliderOptionDialog = false
              }
              .padding(12.dp)
        ) {
          SquigglySlider(
            value = 0.5f,
            valueRange = 0f..1f,
            onValueChange = {},
            modifier = Modifier.weight(1f),
            enabled = false,
            colors = sliderPreviewColors,
            isPlaying = true
          )
          Text(
            text = stringResource(R.string.squiggly),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }

      if (isLandscape) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          barItem(Modifier.weight(1f))
          wavyItem(Modifier.weight(1f))
          slimItem(Modifier.weight(1f))
          squigglyItem(Modifier.weight(1f))
        }
      } else {
        Column(
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            barItem(Modifier.weight(1f))
            wavyItem(Modifier.weight(1f))
          }
          Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            slimItem(Modifier.weight(1f))
            squigglyItem(Modifier.weight(1f))
          }
        }
      }
    }
  }

  Column(
    Modifier.windowInsetsPadding(
        LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal)
      )
      .verticalScroll(scrollState)
      .padding(horizontal = 16.dp)
  ) {
    Spacer(
      Modifier.windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top))
    )

    Spacer(modifier = Modifier.height(16.dp))

    val (thumbnailCornerRadius, onThumbnailCornerRadiusChange) =
      rememberPreference(ThumbnailCornerRadiusKey, defaultValue = 3f)
    var showThumbnailCornerRadiusDialog by rememberSaveable { mutableStateOf(false) }

    if (showThumbnailCornerRadiusDialog) {
      ThumbnailCornerRadiusModal(
        initialRadius = thumbnailCornerRadius,
        onDismiss = { showThumbnailCornerRadiusDialog = false },
        onRadiusSelected = { radius ->
          onThumbnailCornerRadiusChange(radius)
          showThumbnailCornerRadiusDialog = false
        }
      )
    }

    // 1. TEMA & VISUAL
    SonanceSectionHeader("Tema & Visual")
    SonanceCard {
      SonanceNavRow(
        icon = painterResource(R.drawable.palette),
        title = stringResource(R.string.theme),
        subtitle = "Palet warna antarmuka dan aksen dinamis",
        onClick = { navController.navigate("settings/appearance/theme") }
      )
      SonanceDivider()
      SonanceNavRow(
        icon = painterResource(R.drawable.grid_view),
        title = "Kustomisasi Ikon Peluncur",
        subtitle = "Pilih ikon aplikasi Sonance favorit",
        onClick = { navController.navigate("settings/appearance/app_icon") }
      )
      SonanceDivider()
      SonanceNavRow(
        icon = painterResource(R.drawable.alphabet_cyrillic),
        title = stringResource(R.string.app_font),
        subtitle = "Tipografi teks antarmuka",
        value = when (AppFont.fromValue(selectedFontValue)) {
          AppFont.SYSTEM -> stringResource(R.string.font_system)
          AppFont.GOOGLE_SANS -> stringResource(R.string.font_google_sans)
          AppFont.SANS_FLEX -> stringResource(R.string.font_sans_flex)
          AppFont.OUTFIT -> stringResource(R.string.font_outfit)
          AppFont.PLUS_JAKARTA_SANS -> stringResource(R.string.font_plus_jakarta_sans)
          AppFont.CUSTOM -> stringResource(R.string.font_custom)
        },
        onClick = { navController.navigate("settings/appearance/font") }
      )
      SonanceDivider()
      SonanceNavRow(
        icon = painterResource(R.drawable.water_drop),
        title = stringResource(R.string.liquid_glass),
        subtitle = stringResource(R.string.liquid_glass_settings),
        onClick = { navController.navigate("settings/appearance/liquidglass") }
      )
      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.speed),
        title = stringResource(R.string.enable_high_refresh_rate),
        subtitle = stringResource(R.string.enable_high_refresh_rate_desc),
        checked = enableHighRefreshRate,
        onCheckedChange = onEnableHighRefreshRateChange
      )
      SonanceDivider()
      SonanceNavRow(
        icon = painterResource(R.drawable.grid_view),
        title = stringResource(R.string.display_density),
        subtitle = "Skala kerapatan antarmuka pengguna",
        value = DensityScale.fromValue(densityScale).label,
        onClick = { showDensityScaleDialog = true }
      )
    }

    Spacer(modifier = Modifier.height(18.dp))

    // 2. ANTARMUKA PEMUTAR
    SonanceSectionHeader("Antarmuka Pemutar Musik")
    SonanceCard {
      SonanceNavRow(
        icon = painterResource(R.drawable.gradient),
        title = stringResource(R.string.player_background_style),
        subtitle = "Gaya efek visual latar belakang pemutar",
        value = when (playerBackground) {
          PlayerBackgroundStyle.DEFAULT -> stringResource(R.string.follow_theme)
          PlayerBackgroundStyle.GRADIENT -> stringResource(R.string.gradient)
          PlayerBackgroundStyle.BLUR -> stringResource(R.string.player_background_blur)
          PlayerBackgroundStyle.GLOW_ANIMATED -> stringResource(R.string.glow_animated)
          PlayerBackgroundStyle.LIVE_MESH -> stringResource(R.string.live_mesh)
          PlayerBackgroundStyle.LIQUID_GLASS -> stringResource(R.string.player_background_liquid_glass)
          else -> stringResource(R.string.gradient)
        },
        onClick = { showPlayerBackgroundDialog = true }
      )
      SonanceDivider()
      SonanceNavRow(
        icon = painterResource(R.drawable.dock_to_top),
        title = stringResource(R.string.miniplayer_background_style),
        subtitle = "Gaya latar belakang mini player dock",
        value = when (miniPlayerBackground) {
          PlayerBackgroundStyle.DEFAULT -> stringResource(R.string.follow_theme)
          PlayerBackgroundStyle.GRADIENT -> stringResource(R.string.gradient)
          PlayerBackgroundStyle.BLUR -> stringResource(R.string.player_background_blur)
          PlayerBackgroundStyle.GLOW_ANIMATED -> stringResource(R.string.glow_animated)
          PlayerBackgroundStyle.LIVE_MESH -> stringResource(R.string.live_mesh)
          PlayerBackgroundStyle.LIQUID_GLASS -> stringResource(R.string.player_background_liquid_glass)
          else -> stringResource(R.string.follow_theme)
        },
        onClick = { showMiniPlayerBackgroundDialog = true }
      )
      SonanceDivider()
      SonanceNavRow(
        icon = painterResource(R.drawable.palette),
        title = stringResource(R.string.player_buttons_style),
        subtitle = "Warna aksen tombol kendali pemutar",
        value = when (playerButtonsStyle) {
          PlayerButtonsStyle.DEFAULT -> stringResource(R.string.default_style)
          PlayerButtonsStyle.PRIMARY -> stringResource(R.string.primary_color_style)
          PlayerButtonsStyle.TERTIARY -> stringResource(R.string.tertiary_color_style)
        },
        onClick = { showPlayerButtonsStyleDialog = true }
      )
      SonanceDivider()
      SonanceNavRow(
        icon = painterResource(R.drawable.sliders),
        title = stringResource(R.string.player_slider_style),
        subtitle = "Bentuk bilah durasi lagu pada pemutar",
        value = when (sliderStyle) {
          SliderStyle.DEFAULT -> "Bar"
          SliderStyle.WAVY ->
            if (squigglySlider) stringResource(R.string.squiggly)
            else stringResource(R.string.wavy)
          SliderStyle.SLIM -> stringResource(R.string.slim)
        },
        onClick = { showSliderOptionDialog = true }
      )
      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.linear_scale),
        title = "Sembunyikan Slider Volume",
        subtitle = "Hapus bilah volume horizontal di bawah pemutar",
        checked = hidePlayerSlider,
        onCheckedChange = onHidePlayerSliderChange
      )
      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.hide_image),
        title = stringResource(R.string.hide_player_thumbnail),
        subtitle = stringResource(R.string.hide_player_thumbnail_desc),
        checked = hidePlayerThumbnail,
        onCheckedChange = onHidePlayerThumbnailChange
      )
      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.crop),
        title = stringResource(R.string.crop_album_art),
        subtitle = stringResource(R.string.crop_album_art_desc),
        checked = cropAlbumArt,
        onCheckedChange = onCropAlbumArtChange
      )
      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.sync),
        title = stringResource(R.string.rotating_thumbnail),
        subtitle = stringResource(R.string.rotating_thumbnail_desc),
        checked = rotatingThumbnail,
        onCheckedChange = onRotatingThumbnailChange
      )
      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.ic_canvas),
        title = stringResource(R.string.echomusic_canvas),
        subtitle = stringResource(R.string.echomusic_canvas_desc),
        checked = canvasThumbnailAnimation,
        onCheckedChange = onCanvasThumbnailAnimationChange
      )
      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.fullscreen),
        title = stringResource(R.string.hide_status_bar_on_fullscreen),
        subtitle = stringResource(R.string.hide_status_bar_on_fullscreen_desc),
        checked = hideStatusBarOnFullscreen,
        onCheckedChange = onHideStatusBarOnFullscreenChange
      )
      SonanceDivider()
      SonanceNavRow(
        icon = painterResource(R.drawable.image),
        title = stringResource(R.string.thumbnail_corner_radius),
        subtitle = "Kelengkungan sudut sampul album",
        value = "${thumbnailCornerRadius.roundToInt()} dp",
        onClick = { showThumbnailCornerRadiusDialog = true }
      )
    }

    Spacer(modifier = Modifier.height(18.dp))

    // 3. TAMPILAN LIRIK
    SonanceSectionHeader("Tampilan dan Animasi Lirik")
    SonanceCard {
      Column(modifier = Modifier.padding(16.dp)) {
        Text(
          text = stringResource(R.string.lyrics_text_position),
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
          color = MaterialTheme.colorScheme.onSurface
        )
        Text(
          text = "Penjajaran horizontal teks lirik lagu",
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        SonanceSegmentedControl(
          options = listOf(
            LyricsPosition.LEFT to "Kiri",
            LyricsPosition.CENTER to "Tengah",
            LyricsPosition.RIGHT to "Kanan"
          ),
          selected = lyricsPosition,
          onSelect = onLyricsPositionChange
        )
      }
      SonanceDivider()
      SonanceNavRow(
        icon = painterResource(R.drawable.lyrics),
        title = stringResource(R.string.lyrics_animation_style),
        subtitle = "Gaya transisi animasi baris lirik aktif",
        value = when (lyricsAnimationStyle) {
          LyricsAnimationStyle.NONE -> stringResource(R.string.none)
          LyricsAnimationStyle.FADE -> stringResource(R.string.fade)
          LyricsAnimationStyle.GLOW -> stringResource(R.string.glow)
          LyricsAnimationStyle.SLIDE -> stringResource(R.string.slide)
          LyricsAnimationStyle.KARAOKE -> stringResource(R.string.karaoke)
          LyricsAnimationStyle.APPLE -> "Kinetic Glow"
          LyricsAnimationStyle.APPLE_V2 -> "Kinetic Letters"
          LyricsAnimationStyle.echomusic_1 -> stringResource(R.string.echomusic_1)
          LyricsAnimationStyle.LYRICS_V2 -> stringResource(R.string.lyrics_v2_fluid)
          LyricsAnimationStyle.METRO_LYRICS -> stringResource(R.string.lyrics_animation_metro)
        },
        onClick = { showLyricsAnimationStyleDialog = true }
      )
      SonanceDivider()
      SonanceSliderTile(
        title = stringResource(R.string.lyrics_text_size),
        valueText = "${lyricsTextSize.roundToInt()} sp",
        value = lyricsTextSize,
        valueRange = 16f..36f,
        onValueChange = onLyricsTextSizeChange
      )
      SonanceDivider()
      SonanceSliderTile(
        title = stringResource(R.string.lyrics_line_spacing),
        valueText = "%.1fx".format(lyricsLineSpacing),
        value = lyricsLineSpacing,
        valueRange = 1.0f..3.0f,
        onValueChange = onLyricsLineSpacingChange
      )
      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.star),
        title = stringResource(R.string.lyrics_glow_effect),
        subtitle = stringResource(R.string.lyrics_glow_effect_desc),
        checked = lyricsGlowEffect,
        onCheckedChange = onLyricsGlowEffectChange
      )
      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.lyrics),
        title = stringResource(R.string.standard_lyrics_blur),
        subtitle = stringResource(R.string.apple_music_lyrics_blur_desc),
        checked = lyricsStandardBlur,
        onCheckedChange = onLyricsStandardBlurChange
      )
      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.lyrics),
        title = stringResource(R.string.lyrics_click_change),
        subtitle = stringResource(R.string.lyrics_click_change_desc),
        checked = lyricsClick,
        onCheckedChange = onLyricsClickChange
      )
      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.lyrics),
        title = stringResource(R.string.lyrics_auto_scroll),
        subtitle = stringResource(R.string.lyrics_auto_scroll_desc),
        checked = lyricsScroll,
        onCheckedChange = onLyricsScrollChange
      )
      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.swipe),
        title = stringResource(R.string.lyrics_swipe_to_change_song),
        subtitle = stringResource(R.string.lyrics_swipe_to_change_song_desc),
        checked = swipeLyrics,
        onCheckedChange = onSwipeLyricsChange
      )
      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.play),
        title = stringResource(R.string.lyrics_thumbnail_play_pause),
        subtitle = stringResource(R.string.lyrics_thumbnail_play_pause_desc),
        checked = enableLyricsThumbnailPlayPause,
        onCheckedChange = onEnableLyricsThumbnailPlayPauseChange
      )
    }

    Spacer(modifier = Modifier.height(18.dp))

    // 4. NAVIGASI & GESTUR
    SonanceSectionHeader("Navigasi dan Gestur Sentuhan")
    SonanceCard {
      Column(modifier = Modifier.padding(16.dp)) {
        Text(
          text = stringResource(R.string.default_open_tab),
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
          color = MaterialTheme.colorScheme.onSurface
        )
        Text(
          text = "Halaman pertama yang terbuka saat aplikasi dimulai",
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        SonanceSegmentedControl(
          options = listOf(
            NavigationTab.HOME to stringResource(R.string.home),
            NavigationTab.SEARCH to stringResource(R.string.search),
            NavigationTab.LIBRARY to stringResource(R.string.filter_library)
          ),
          selected = defaultOpenTab,
          onSelect = onDefaultOpenTabChange
        )
      }
      SonanceDivider()
      SonanceNavRow(
        icon = painterResource(R.drawable.tune),
        title = stringResource(R.string.default_lib_chips),
        subtitle = "Filter kategori awal pada tab Koleksi",
        value = when (defaultChip) {
          LibraryFilter.SONGS -> stringResource(R.string.songs)
          LibraryFilter.ARTISTS -> stringResource(R.string.artists)
          LibraryFilter.ALBUMS -> stringResource(R.string.albums)
          LibraryFilter.PLAYLISTS -> stringResource(R.string.playlists)
          LibraryFilter.LIBRARY -> stringResource(R.string.filter_library)
          LibraryFilter.LOCAL -> stringResource(R.string.filter_local)
          LibraryFilter.SPOTIFY -> "Spotify"
          LibraryFilter.PODCASTS -> stringResource(R.string.filter_podcasts)
        },
        onClick = { showDefaultChipDialog = true }
      )
      SonanceDivider()
      SonanceNavRow(
        icon = painterResource(R.drawable.grid_view),
        title = stringResource(R.string.grid_cell_size),
        subtitle = "Ukuran kartu tampilan grid perpustakaan",
        value = when (gridItemSize) {
          GridItemSize.BIG -> stringResource(R.string.big)
          GridItemSize.SMALL -> stringResource(R.string.small)
        },
        onClick = { showGridSizeDialog = true }
      )
      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.group),
        title = stringResource(R.string.listen_together_in_top_bar),
        subtitle = stringResource(R.string.listen_together_in_top_bar_desc),
        checked = listenTogetherInTopBar,
        onCheckedChange = onListenTogetherInTopBarChange
      )
      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.swipe),
        title = stringResource(R.string.enable_swipe_thumbnail),
        subtitle = stringResource(R.string.enable_swipe_thumbnail_desc),
        checked = swipeThumbnail,
        onCheckedChange = onSwipeThumbnailChange
      )
      SonanceDivider()
      SonanceSliderTile(
        title = stringResource(R.string.swipe_sensitivity),
        valueText = "${(swipeSensitivity * 100).roundToInt()}%",
        value = swipeSensitivity,
        valueRange = 0.1f..1.0f,
        onValueChange = onSwipeSensitivityChange
      )
      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.swipe),
        title = stringResource(R.string.swipe_song_to_add),
        subtitle = stringResource(R.string.swipe_song_to_add_desc),
        checked = swipeToSong,
        onCheckedChange = onSwipeToSongChange
      )
      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.delete),
        title = stringResource(R.string.swipe_song_to_remove),
        subtitle = stringResource(R.string.swipe_song_to_remove_desc),
        checked = swipeToRemoveSong,
        onCheckedChange = onSwipeToRemoveSongChange
      )
      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.chat_msg),
        title = stringResource(R.string.show_comment_button),
        subtitle = stringResource(R.string.show_comment_button_desc),
        checked = showCommentButton,
        onCheckedChange = onShowCommentButtonChange
      )
    }

    Spacer(modifier = Modifier.height(18.dp))

    // 5. VISIBILITAS PLAYLIST BERANDA
    SonanceSectionHeader("Visibilitas Playlist Beranda")
    SonanceCard {
      SonanceToggleRow(
        icon = painterResource(R.drawable.favorite),
        title = stringResource(R.string.show_liked_playlist),
        subtitle = stringResource(R.string.show_liked_playlist_desc),
        checked = showLikedPlaylist,
        onCheckedChange = onShowLikedPlaylistChange
      )
      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.offline),
        title = stringResource(R.string.show_downloaded_playlist),
        subtitle = stringResource(R.string.show_downloaded_playlist_desc),
        checked = showDownloadedPlaylist,
        onCheckedChange = onShowDownloadedPlaylistChange
      )
      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.download),
        title = stringResource(R.string.action_exported),
        subtitle = stringResource(R.string.action_exported_desc),
        checked = showExportedPlaylist,
        onCheckedChange = onShowExportedPlaylistChange
      )
      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.trending_up),
        title = stringResource(R.string.show_top_playlist),
        subtitle = stringResource(R.string.show_top_playlist_desc),
        checked = showTopPlaylist,
        onCheckedChange = onShowTopPlaylistChange
      )
      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.cached),
        title = stringResource(R.string.show_cached_playlist),
        subtitle = stringResource(R.string.show_cached_playlist_desc),
        checked = showCachedPlaylist,
        onCheckedChange = onShowCachedPlaylistChange
      )
      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.trending_down),
        title = stringResource(R.string.show_bottom_playlist),
        subtitle = stringResource(R.string.show_bottom_playlist_desc),
        checked = showBottomPlaylist,
        onCheckedChange = onShowBottomPlaylistChange
      )
    }

    Spacer(modifier = Modifier.height(28.dp))

    Spacer(
      Modifier.windowInsetsPadding(
        LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom)
      )
    )
  }

  TopAppBar(
    title = { Text(stringResource(R.string.appearance)) },
    navigationIcon = {
      IconButton(onClick = navController::navigateUp, onLongClick = navController::backToMain) {
        Icon(painterResource(R.drawable.arrow_back), contentDescription = null)
      }
    }
  )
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
