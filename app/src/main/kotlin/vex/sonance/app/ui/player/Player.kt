package vex.sonance.app.ui.player

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.Configuration
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.navigation.NavController
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalDownloadUtil
import vex.sonance.app.LocalListenTogetherManager
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.AutomixDebugOverlayKey
import vex.sonance.app.constants.CanvasThumbnailAnimationKey
import vex.sonance.app.constants.CropAlbumArtKey
import vex.sonance.app.constants.DataSaverEnabledKey
import vex.sonance.app.constants.HidePlayerSliderKey
import vex.sonance.app.constants.HidePlayerThumbnailKey
import vex.sonance.app.constants.HideStatusBarOnFullscreenKey
import vex.sonance.app.constants.KeepScreenOn
import vex.sonance.app.constants.MiniPlayerHeight
import vex.sonance.app.constants.PlayerBackgroundStyle
import vex.sonance.app.constants.PlayerBackgroundStyleKey
import vex.sonance.app.constants.PlayerButtonsStyle
import vex.sonance.app.constants.PlayerButtonsStyleKey
import vex.sonance.app.constants.QueuePeekHeight
import vex.sonance.app.constants.ShowLyricsOnPlayerKey
import vex.sonance.app.constants.ShowSeekButtonsKey
import vex.sonance.app.constants.SliderStyle
import vex.sonance.app.constants.SliderStyleKey
import vex.sonance.app.constants.SquigglySliderKey
import vex.sonance.app.constants.SwipeLyricsKey
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.playback.AudioQualityClassifier
import vex.sonance.app.playback.ExoDownloadService
import vex.sonance.app.playback.PlaybackCutoffGuard
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.playback.audio.bluetooth.BluetoothAudioTracker
import vex.sonance.app.playback.seekButtonTarget
import vex.sonance.app.system.getConnectedBluetoothDeviceName
import vex.sonance.app.ui.component.BottomSheet
import vex.sonance.app.ui.component.BottomSheetState
import vex.sonance.app.ui.component.GlassComponent
import vex.sonance.app.ui.component.LocalAppBackdrop
import vex.sonance.app.ui.component.LocalBottomSheetPageState
import vex.sonance.app.ui.component.LocalGlassEffectConfig
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.LocalStaticGlassBackdrop
import vex.sonance.app.ui.component.backdrop.backdrops.rememberLayerBackdrop
import vex.sonance.app.ui.component.glassResolvedContentColor
import vex.sonance.app.ui.component.isGlassSupported
import vex.sonance.app.ui.component.liquidGlass
import vex.sonance.app.ui.component.rememberBottomSheetState
import vex.sonance.app.ui.menu.LyricsMenu
import vex.sonance.app.ui.screens.Screens
import vex.sonance.app.ui.theme.LocalSonancePalette
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.ui.utils.ShowAudioQualityInfo
import vex.sonance.app.ui.utils.ShowMediaInfo
import vex.sonance.app.ui.utils.ShowOffsetDialog
import vex.sonance.app.utils.PodcastProgress
import vex.sonance.app.utils.isLocalMediaId
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.utils.rememberPreference
import vex.sonance.innertube.models.PODCAST_BROWSE_PREFIX
import vex.sonance.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_PODCAST_EPISODE

/**
 * Full-screen expandable Listening Stage player orchestrator uniting collapsed mini-player docks,
 * vinyl-sleeve artwork stage, precision timeline scrubbing, tactile transport orb, and Queue.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BottomSheetPlayer(
  state: BottomSheetState,
  navController: NavController,
  modifier: Modifier = Modifier,
  pureBlack: Boolean,
  expandQueueRequested: Boolean = false,
  onQueueExpanded: () -> Unit = {},
  showPlayerMenuRequested: Boolean = false,
  onPlayerMenuShown: () -> Unit = {},
  showLyricsRequested: Boolean = false,
  onLyricsShown: () -> Unit = {},
  onExpandedMiniPlayerBoundsChanged: (Rect) -> Unit = {},
  onQueueExpandedChanged: (Boolean) -> Unit = {},
) {
  val colors = SonanceStageTokens.colors
  val context = LocalContext.current
  val database = LocalDatabase.current
  val haptics = LocalHapticFeedback.current
  val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
  val menuState = LocalMenuState.current
  val bottomSheetPageState = LocalBottomSheetPageState.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val reducedMotion = rememberPlayerReducedMotion(context)

  val hidePlayerSlider by rememberPreference(HidePlayerSliderKey, false)
  val (hidePlayerThumbnail, _) = rememberPreference(HidePlayerThumbnailKey, false)
  val showSeekButtons by rememberPreference(ShowSeekButtonsKey, false)
  val cropAlbumArt by rememberPreference(CropAlbumArtKey, true)
  val showLyricsOnPlayer by rememberPreference(ShowLyricsOnPlayerKey, false)

  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
  val isEpisode =
    mediaMetadata?.let { metadata ->
      val durationMs = maxOf(playerConnection.player.duration, metadata.duration * 1000L)
      PodcastProgress.get(metadata.id) != null ||
        PodcastProgress.isEpisode(metadata, durationMs) ||
        metadata.musicVideoType == MUSIC_VIDEO_TYPE_PODCAST_EPISODE ||
        metadata.artists.any { it.id?.startsWith(PODCAST_BROWSE_PREFIX) == true }
    } == true
  val isLocalMedia = mediaMetadata?.id?.isLocalMediaId() == true

  val playerBackground by
    rememberEnumPreference(
      key = PlayerBackgroundStyleKey,
      defaultValue = PlayerBackgroundStyle.GRADIENT,
    )

  val useDarkTheme = colors.isDark

  val dataSaverEnabled by rememberPreference(key = DataSaverEnabledKey, defaultValue = false)
  val enableCanvasPref by rememberPreference(CanvasThumbnailAnimationKey, defaultValue = false)
  val enableCanvas = if (dataSaverEnabled) false else enableCanvasPref

  val isPlaying by playerConnection.isPlaying.collectAsState()
  val isCrossfading by playerConnection.isCrossfading.collectAsState()
  val isAutomixing by playerConnection.isAutomixing.collectAsState()
  val automixDebug by playerConnection.automixDebugInfo.collectAsState()
  val automixDebugOverlayEnabled by rememberPreference(AutomixDebugOverlayKey, false)
  val currentAudioFormat by playerConnection.currentLiveAudioFormat.collectAsState()
  val swipeLyrics by rememberPreference(SwipeLyricsKey, false)
  val isKeepScreenOn by rememberPreference(KeepScreenOn, false)
  val keepScreenOn = isPlaying && isKeepScreenOn

  PlayerWindowEffects(
    context = context,
    isExpanded = state.isExpanded,
    useDarkTheme = useDarkTheme,
    keepScreenOn = keepScreenOn,
    mediaId = mediaMetadata?.id,
  )

  val playbackState by playerConnection.playbackState.collectAsState()
  val playerError by playerConnection.error.collectAsState()
  val waitingForNetwork by playerConnection.waitingForNetworkConnection.collectAsState()
  val currentFormatEntity by database.format(mediaMetadata?.id).collectAsState(initial = null)
  val currentSong by playerConnection.currentSong.collectAsState(initial = null)
  val automix by playerConnection.service.automixItems.collectAsState()
  val repeatMode by playerConnection.repeatMode.collectAsState()
  val shuffleModeEnabled by playerConnection.shuffleModeEnabled.collectAsState()
  val canSkipPrevious by playerConnection.canSkipPrevious.collectAsState()
  val canSkipNext by playerConnection.canSkipNext.collectAsState()
  val isMuted by playerConnection.isMuted.collectAsState()
  val isCurrentStreamFromExtension by playerConnection.isCurrentStreamFromExtension.collectAsState()

  val sliderStyle by rememberEnumPreference(SliderStyleKey, SliderStyle.SLIM)
  val squigglySlider by rememberPreference(SquigglySliderKey, defaultValue = false)
  val playerButtonsStyle by
    rememberEnumPreference(PlayerButtonsStyleKey, PlayerButtonsStyle.DEFAULT)

  val listenTogetherManager = LocalListenTogetherManager.current
  val isListenTogetherGuest by
    listenTogetherManager?.guestPlaybackRestricted?.collectAsState(initial = false)
      ?: remember { mutableStateOf(false) }

  val castHandler =
    remember(playerConnection) {
      runCatching { playerConnection.service.castConnectionHandler }.getOrNull()
    }
  val isCasting by castHandler?.isCasting?.collectAsState() ?: remember { mutableStateOf(false) }
  val castDeviceName by
    castHandler?.castDeviceName?.collectAsState() ?: remember { mutableStateOf(null) }
  val castPosition by
    castHandler?.castPosition?.collectAsState() ?: remember { mutableLongStateOf(0L) }
  val castDuration by
    castHandler?.castDuration?.collectAsState() ?: remember { mutableLongStateOf(0L) }
  val castIsPlaying by
    castHandler?.castIsPlaying?.collectAsState() ?: remember { mutableStateOf(false) }
  val effectiveIsPlaying = if (isCasting) castIsPlaying else isPlaying

  val positionState = remember { mutableLongStateOf(0L) }
  val durationState = remember { mutableLongStateOf(0L) }
  var position by positionState
  var duration by durationState
  val effectivePosition by remember {
    derivedStateOf { if (isCasting) castPosition else position }
  }
  var sliderPosition by remember { mutableStateOf<Long?>(null) }
  var lastManualSeekTime by remember { mutableLongStateOf(0L) }

  LaunchedEffect(canSkipNext, automix.firstOrNull()?.mediaId) {
    if (!canSkipNext && automix.isNotEmpty()) {
      playerConnection.service.addToQueueAutomix(automix[0], 0)
    }
  }

  val bluetoothTracker = remember(context) { BluetoothAudioTracker(context) }
  DisposableEffect(bluetoothTracker) {
    bluetoothTracker.start()
    onDispose { bluetoothTracker.stop() }
  }
  val bluetoothTelemetry by bluetoothTracker.telemetry.collectAsState()
  val dacDeviceState by playerConnection.service.usbDacManager.activeDacFlow.collectAsState()
  val bluetoothDeviceName by
    rememberAudioRouteState(context) { getConnectedBluetoothDeviceName(context) }

  var gradientColors by remember { mutableStateOf<List<Color>>(emptyList()) }
  val gradientColorsCache = remember {
    object : LinkedHashMap<String, List<Color>>(64, 0.75f, true) {
      override fun removeEldestEntry(
        eldest: MutableMap.MutableEntry<String, List<Color>>?
      ): Boolean = size > 64
    }
  }
  val stageCanvasColor = if (useDarkTheme && pureBlack) Color.Black else colors.canvas
  val fallbackColor = stageCanvasColor.toArgb()

  LaunchedEffect(mediaMetadata?.id, playerBackground) {
    if (
      playerBackground != PlayerBackgroundStyle.GRADIENT &&
        playerBackground != PlayerBackgroundStyle.GLOW_ANIMATED
    ) {
      gradientColors = emptyList()
      return@LaunchedEffect
    }
    val currentMetadata = mediaMetadata ?: return@LaunchedEffect
    val thumbnailUrl = currentMetadata.thumbnailUrl ?: return@LaunchedEffect
    gradientColorsCache[currentMetadata.id]?.let { cached ->
      gradientColors = cached
      return@LaunchedEffect
    }
    extractArtworkGradientColors(
        context = context,
        thumbnailUrl = thumbnailUrl,
        style = playerBackground,
        fallbackColor = fallbackColor,
        memoryCacheKey = "gradient_${currentMetadata.id}",
      )
      ?.let { extracted ->
        gradientColorsCache[currentMetadata.id] = extracted
        withContext(Dispatchers.Main) { gradientColors = extracted }
      }
  }

  val canvasArtwork by
    rememberResolvedCanvasArtwork(
      context = context,
      mediaMetadata = mediaMetadata,
      enableCanvas = enableCanvas,
      playerConnection = playerConnection,
    )

  val download by
    LocalDownloadUtil.current.getDownload(mediaMetadata?.id ?: "").collectAsState(initial = null)

  val sleepTimerEnabled =
    remember(
      playerConnection.service.sleepTimer.triggerTime,
      playerConnection.service.sleepTimer.pauseWhenSongEnd,
    ) {
      playerConnection.service.sleepTimer.isActive
    }
  var sleepTimerTimeLeft by remember { mutableLongStateOf(0L) }

  LaunchedEffect(sleepTimerEnabled) {
    if (!sleepTimerEnabled) return@LaunchedEffect
    while (isActive) {
      sleepTimerTimeLeft =
        if (playerConnection.service.sleepTimer.pauseWhenSongEnd) {
          playerConnection.player.duration - playerConnection.player.currentPosition
        } else {
          playerConnection.service.sleepTimer.triggerTime - System.currentTimeMillis()
        }
      delay(1000L)
    }
  }

  var showSleepTimerDialog by remember { mutableStateOf(false) }
  var sleepTimerValue by remember { mutableFloatStateOf(30f) }
  var feedbackBanner by remember { mutableStateOf<String?>(null) }
  LaunchedEffect(feedbackBanner) {
    if (feedbackBanner != null) {
      delay(1800L)
      feedbackBanner = null
    }
  }

  if (showSleepTimerDialog) {
    PlayerSleepTimerDialog(
      sleepTimerMinutes = sleepTimerValue,
      onMinutesChange = { sleepTimerValue = it },
      onStartMinutes = { mins ->
        showSleepTimerDialog = false
        playerConnection.service.sleepTimer.start(mins)
      },
      onStartEndOfSong = {
        showSleepTimerDialog = false
        playerConnection.service.sleepTimer.start(-1)
      },
      onDismiss = { showSleepTimerDialog = false },
    )
  }

  var showInlineLyrics by rememberSaveable { mutableStateOf(false) }
  var isFullScreen by rememberSaveable { mutableStateOf(false) }
  val hideStatusBarOnFullscreen by
    rememberPreference(HideStatusBarOnFullscreenKey, defaultValue = false)

  FullscreenStatusBarEffect(
    context = context,
    isFullScreen = isFullScreen,
    hideStatusBarOnFullscreen = hideStatusBarOnFullscreen,
  )

  PlaybackPositionSyncEffects(
    playerConnection = playerConnection,
    mediaMetadata = mediaMetadata,
    playbackState = playbackState,
    isPlaying = isPlaying,
    isPlayerActive = state.isExpanded,
    isCasting = isCasting,
    castPosition = castPosition,
    castDuration = castDuration,
    sliderPosition = sliderPosition,
    lastManualSeekTime = lastManualSeekTime,
    onPositionUpdate = { pos, dur ->
      position = pos
      if (dur != null) duration = dur
    },
  )

  val dismissedBound =
    QueuePeekHeight + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()
  val queueSheetState =
    rememberBottomSheetState(
      dismissedBound = dismissedBound,
      expandedBound = state.expandedBound,
      collapsedBound = dismissedBound + 1.dp,
      initialAnchor = 1,
    )

  val isQueueExpanded = queueSheetState.progress > 0.02f
  LaunchedEffect(isQueueExpanded) {
    onQueueExpandedChanged(isQueueExpanded)
  }
  DisposableEffect(Unit) {
    onDispose { onQueueExpandedChanged(false) }
  }

  LaunchedEffect(expandQueueRequested) {
    if (expandQueueRequested) {
      state.expandSoft()
      queueSheetState.expandSoft()
      onQueueExpanded()
    }
  }

  LaunchedEffect(showPlayerMenuRequested, mediaMetadata) {
    if (showPlayerMenuRequested && mediaMetadata != null) {
      state.expandSoft()
      menuState.show {
        SonancePlayerMenuSheet(
          mediaMetadata = mediaMetadata!!,
          navController = navController,
          playerBottomSheetState = state,
          onShowDetailsDialog = {
            mediaMetadata?.id?.let { id -> bottomSheetPageState.show { ShowMediaInfo(id) } }
          },
          onShowQualityInfo = {
            mediaMetadata?.id?.let { id -> bottomSheetPageState.show { ShowAudioQualityInfo(id) } }
          },
          onShowSleepTimer = { showSleepTimerDialog = true },
          onDismiss = menuState::dismiss,
        )
      }
      onPlayerMenuShown()
    }
  }

  LaunchedEffect(showLyricsRequested) {
    if (showLyricsRequested) {
      state.expandSoft()
      showInlineLyrics = true
      onLyricsShown()
    }
  }

  val backgroundAlphaProvider = remember(state) { { state.progress.coerceIn(0f, 1f) } }
  val showCanvas by remember(state) { derivedStateOf { backgroundAlphaProvider() > 0.01f } }
  val isCanvasActive by
    remember(enableCanvas, canvasArtwork, showCanvas) {
      derivedStateOf { enableCanvas && canvasArtwork != null && showCanvas }
    }

  val glassConfig = LocalGlassEffectConfig.current
  val useGlassPlayer = glassConfig.isEnabledFor(GlassComponent.PLAYER) && isGlassSupported()
  val playerBackdrop = rememberLayerBackdrop {
    drawRect(stageCanvasColor)
    drawContent()
  }

  BottomSheet(
    state = state,
    modifier = modifier,
    morphFromFloating = true,
    background = {
      val backgroundThumbnailUrl =
        mediaMetadata?.thumbnailUrl
          ?: playerConnection.player.currentMediaItem?.mediaMetadata?.artworkUri?.toString()
      Box(Modifier.fillMaxSize().background(stageCanvasColor)) {
        if (!useDarkTheme || !pureBlack) {
          ThematicFullPageBackground(
            modifier = Modifier.fillMaxSize(),
            captureBackdrop = false,
          )
        }
        val shouldRenderStageLayer =
          isCanvasActive ||
            when (playerBackground) {
              PlayerBackgroundStyle.GRADIENT,
              PlayerBackgroundStyle.GLOW_ANIMATED -> gradientColors.isNotEmpty()
              PlayerBackgroundStyle.BLUR,
              PlayerBackgroundStyle.APPLE_MUSIC,
              PlayerBackgroundStyle.LIVE_MESH,
              PlayerBackgroundStyle.LIQUID_GLASS -> backgroundThumbnailUrl != null
              PlayerBackgroundStyle.DEFAULT -> false
            }
        if (shouldRenderStageLayer && state.progress > 0.002f) {
          PlayerBackgroundLayer(
            context = context,
            playerBackground = playerBackground,
            bottomSheetBackgroundColor = stageCanvasColor,
            useGlassPlayer = useGlassPlayer,
            playerBackdrop = playerBackdrop,
            backgroundThumbnailUrl = backgroundThumbnailUrl,
            gradientColors = gradientColors,
            useDarkTheme = useDarkTheme,
            showInlineLyrics = showInlineLyrics,
            isCanvasActive = isCanvasActive,
            enableCanvas = enableCanvas,
            canvasArtwork = canvasArtwork,
            showCanvas = showCanvas,
            isPlaying = isPlaying,
            backgroundAlphaProvider = backgroundAlphaProvider,
          )
        }
      }
    },
    onDismiss = {
      playerConnection.service.clearAutomix()
      playerConnection.player.stop()
      playerConnection.player.clearMediaItems()
      playerConnection.service.clearPersistedQueueFiles()
    },
    collapsedContent = {
      if (state.collapsedBound > 0.dp) {
        val deckShape = SonanceStageTokens.shapes.deck
        val collapsedContentColor =
          if (useGlassPlayer) glassResolvedContentColor(glassConfig) else colors.inkPrimary
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(MiniPlayerHeight)
              .padding(horizontal = 12.dp, vertical = 4.dp)
              .clip(deckShape)
              .then(
                if (useGlassPlayer) {
                  Modifier.liquidGlass(config = glassConfig, shape = deckShape)
                } else {
                  Modifier.background(if (useDarkTheme && pureBlack) Color.Black else colors.dock)
                }
              )
              .border(1.dp, colors.border, deckShape),
          contentAlignment = Alignment.Center,
        ) {
          FloatingMiniPlayer(
            isInline = false,
            contentColor = collapsedContentColor,
            onClick = { state.expandSoft() },
            modifier =
              Modifier.fillMaxWidth().onGloballyPositioned {
                onExpandedMiniPlayerBoundsChanged(it.boundsInRoot())
              },
          )
        }
      }
    },
  ) {
    val basePalette = LocalSonancePalette.current
    val expandedPalette =
      remember(basePalette, isCanvasActive) {
        if (isCanvasActive && !basePalette.isDark) {
          basePalette.copy(
            isDark = true,
            background = Color(0xFF0A0A0E),
            surface = Color(0xCC16161D),
            card = Color(0xCC1E1E26),
            elevated = Color(0xCC282832),
            dock = Color(0xF0121217),
            border = Color.White.copy(alpha = 0.16f),
            borderHighlight = Color.White.copy(alpha = 0.30f),
            textHigh = Color.White,
            textMedium = Color.White.copy(alpha = 0.78f),
            textLow = Color.White.copy(alpha = 0.56f),
          )
        } else {
          basePalette
        }
      }
    CompositionLocalProvider(
      LocalAppBackdrop provides playerBackdrop,
      LocalStaticGlassBackdrop provides null,
      LocalPlayerButtonsStyle provides playerButtonsStyle,
      LocalSonancePalette provides expandedPalette,
    ) {
      val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
      val bottomPadding by
        animateDpAsState(
          targetValue = if (isFullScreen) 0.dp else queueSheetState.collapsedBound,
          animationSpec =
            SonanceStageTokens.motion.spec(SonanceStageTokens.motion.panelMs, reducedMotion),
          label = "stageBottomPadding",
        )

      val openVideoAction = {
        if (isLocalMedia) {
          feedbackBanner = "Video tidak tersedia untuk file lokal"
        } else {
          navController.navigate("podcast_video") { launchSingleTop = true }
        }
      }

      val toggleLikeAction = {
        playerConnection.toggleLike()
        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
      }

      val toggleDownloadAction = {
        val meta = mediaMetadata
        if (meta != null) {
          haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
          when (download?.state) {
            Download.STATE_COMPLETED,
            Download.STATE_QUEUED,
            Download.STATE_DOWNLOADING -> {
              DownloadService.sendRemoveDownload(
                context,
                ExoDownloadService::class.java,
                meta.id,
                false,
              )
            }
            else -> {
              database.transaction { insert(meta) }
              val request =
                DownloadRequest.Builder(meta.id, meta.id.toUri())
                  .setCustomCacheKey(meta.id)
                  .setData(meta.title.toByteArray())
                  .build()
              DownloadService.sendAddDownload(
                context,
                ExoDownloadService::class.java,
                request,
                false,
              )
            }
          }
        }
      }

      val openPlayerMenuAction: () -> Unit = {
        mediaMetadata?.let { meta ->
          menuState.show {
            SonancePlayerMenuSheet(
              mediaMetadata = meta,
              navController = navController,
              playerBottomSheetState = state,
              onShowDetailsDialog = {
                bottomSheetPageState.show { ShowMediaInfo(meta.id) }
              },
              onShowQualityInfo = {
                bottomSheetPageState.show { ShowAudioQualityInfo(meta.id) }
              },
              onShowSleepTimer = { showSleepTimerDialog = true },
              onDismiss = menuState::dismiss,
            )
          }
        }
      }

      val openLyricsMenuAction: () -> Unit = {
        val meta = mediaMetadata
        if (meta != null) {
          val currentLyricsFlow = playerConnection.currentLyrics
          menuState.show {
            val lyricsSnapshot by currentLyricsFlow.collectAsState(initial = null)
            LyricsMenu(
              lyricsProvider = { lyricsSnapshot },
              songProvider = { currentSong?.song },
              mediaMetadataProvider = { meta },
              onDismiss = menuState::dismiss,
              onShowOffsetDialog = {
                bottomSheetPageState.show { ShowOffsetDialog(songProvider = { currentSong?.song }) }
              },
            )
          }
        }
      }

      val qualityInfo =
        remember(currentAudioFormat, currentFormatEntity, isCurrentStreamFromExtension) {
          AudioQualityClassifier.classify(
            liveFormat = currentAudioFormat,
            formatEntity = currentFormatEntity,
            isAddonSource = isCurrentStreamFromExtension,
          )
        }

      val commitSeek: (Long) -> Unit = { targetMs ->
        if (isCasting) {
          castHandler?.seekTo(targetMs)
          lastManualSeekTime = System.currentTimeMillis()
        } else {
          playerConnection.player.seekTo(targetMs)
        }
        position = targetMs
        sliderPosition = null
      }

      val seekByOffset: (Long) -> Unit = { offsetMs ->
        val currentPos = if (isCasting) castPosition else playerConnection.player.currentPosition
        val currentDur = if (isCasting) castDuration else playerConnection.player.duration
        commitSeek(seekButtonTarget(currentPos, currentDur, offsetMs))
      }

      val seekEnabled =
        !isListenTogetherGuest &&
          if (isCasting) castDuration > 0 else playerConnection.player.isCurrentMediaItemSeekable

      val sourceChannelLabel =
        when {
          playerError != null -> "Gagal memutar"
          waitingForNetwork -> "Menghubungkan..."
          isCasting -> castDeviceName?.takeIf { it.isNotBlank() }?.let { "Cast $it" } ?: "Cast"
          isListenTogetherGuest -> "Mode Tamu"
          isLocalMedia -> mediaMetadata?.album?.title?.takeIf { it.isNotBlank() } ?: "File Lokal"
          isEpisode -> mediaMetadata?.album?.title?.takeIf { it.isNotBlank() } ?: "Episode"
          else -> mediaMetadata?.album?.title?.takeIf { it.isNotBlank() } ?: "Sedang Diputar"
        }

      val topAlbumId =
        mediaMetadata?.album?.id?.takeIf {
          it.isNotBlank() &&
            playerError == null &&
            !waitingForNetwork &&
            !isCasting &&
            !isListenTogetherGuest
        }
      val openTopAlbumAction: (() -> Unit)? =
        topAlbumId?.let { albumId ->
          {
            navController.navigate("album/$albumId")
            state.collapseSoft()
          }
        }

      val signalLine =
        buildConsolidatedSignalLine(
          qualityInfo = qualityInfo,
          dacDeviceState = dacDeviceState,
          bluetoothTelemetry = bluetoothTelemetry,
          bluetoothDeviceName = bluetoothDeviceName,
          isCasting = isCasting,
          castDeviceName = castDeviceName,
          sleepTimerEnabled = sleepTimerEnabled,
          sleepTimerTimeLeft = sleepTimerTimeLeft,
          isCrossfading = isCrossfading,
          isAutomixing = isAutomixing,
          automixDebug = automixDebug,
          sliderPosition = sliderPosition,
          effectivePosition = effectivePosition,
        )

      if (isLandscape) {
        val density = LocalDensity.current
        val verticalPadding =
          max(WindowInsets.systemBars.getTop(density), WindowInsets.systemBars.getBottom(density))
        val verticalPaddingDp = with(density) { verticalPadding.toDp() }
        val verticalWindowInsets =
          WindowInsets(left = 0.dp, top = verticalPaddingDp, right = 0.dp, bottom = verticalPaddingDp)

        Row(
          modifier =
            Modifier.fillMaxSize()
              .windowInsetsPadding(
                WindowInsets.systemBars.only(WindowInsetsSides.Horizontal).add(verticalWindowInsets)
              )
              .padding(bottom = bottomPadding.coerceAtMost(72.dp))
        ) {
          Column(
            modifier =
              Modifier.weight(0.95f)
                .fillMaxHeight()
                .nestedScroll(state.preUpPostDownNestedScrollConnection)
          ) {
            StageTopUtilityBar(
              channelLabel = sourceChannelLabel,
              isLive = effectiveIsPlaying,
              isError = playerError != null,
              hasTrack = mediaMetadata != null,
              reducedMotion = reducedMotion,
              onCollapse = { state.collapseSoft() },
              onOpenVideo = openVideoAction,
              onOpenMenu = openPlayerMenuAction,
              onLabelClick = openTopAlbumAction,
              showDivider = false,
            )

            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(12.dp)) {
              StageHeroStage(
                mediaMetadata = mediaMetadata,
                playerConnection = playerConnection,
                playbackError = playerError,
                playbackState = playbackState,
                effectiveIsPlaying = effectiveIsPlaying,
                waitingForNetwork = waitingForNetwork,
                isLiked = currentSong?.song?.liked == true,
                downloadState = download?.state,
                showInlineLyrics = showInlineLyrics,
                isFullScreen = isFullScreen,
                hidePlayerThumbnail = hidePlayerThumbnail,
                cropAlbumArt = cropAlbumArt,
                isCanvasActive = isCanvasActive,
                isListenTogetherGuest = isListenTogetherGuest,
                effectivePosition = effectivePosition,
                reducedMotion = reducedMotion,
                onRetry = {
                  playerConnection.player.prepare()
                  playerConnection.player.play()
                },
                onBrowseLibrary = {
                  navController.navigate(Screens.Library.route) { launchSingleTop = true }
                  state.collapseSoft()
                },
                onToggleLike = toggleLikeAction,
                onToggleDownload = toggleDownloadAction,
                onToggleLyrics = { showInlineLyrics = !showInlineLyrics },
                onToggleFullScreen = { isFullScreen = !isFullScreen },
                onOpenLyricsMenu = openLyricsMenuAction,
                onSeekFeedback = {},
              )
            }
          }

          Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier =
              Modifier.weight(1.05f)
                .fillMaxHeight()
                .padding(horizontal = 16.dp, vertical = 12.dp),
          ) {
            StageEditorialMetadata(
              mediaMetadata = mediaMetadata,
              qualityText = signalLine,
              isCompact = true,
              swipeLyrics = isFullScreen && swipeLyrics,
              reducedMotion = reducedMotion,
              onTitleClick = {
                mediaMetadata?.album?.let { album ->
                  navController.navigate("album/${album.id}")
                  state.collapseSoft()
                }
              },
              onTitleLongClick = { title ->
                clipboardManager.setPrimaryClip(
                  ClipData.newPlainText(context.getString(R.string.copied_title), title)
                )
                feedbackBanner = "Judul disalin"
              },
              onArtistClick = { artistId ->
                navController.navigate("artist/$artistId")
                state.collapseSoft()
              },
              onArtistLongClick = { artistText ->
                clipboardManager.setPrimaryClip(
                  ClipData.newPlainText(context.getString(R.string.copied_artist), artistText)
                )
                feedbackBanner = "Nama artis disalin"
              },
              onSwipePrevious = { playerConnection.seekToPrevious() },
              onSwipeNext = { playerConnection.seekToNext() },
              onInspectSignal = {
                mediaMetadata?.id?.let { id ->
                  bottomSheetPageState.show { ShowAudioQualityInfo(id) }
                }
              },
            )

            if (showLyricsOnPlayer && !showInlineLyrics) {
              PlayerSyncedLyricsView(
                mediaMetadata = mediaMetadata,
                positionProvider = { effectivePosition },
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
              )
            }

            StageFeedbackStrip(
              message = feedbackBanner,
              isError = playerError != null,
              reducedMotion = reducedMotion,
            )

            Column {
              if (!hidePlayerSlider) {
                StageTimelineSection(
                  sliderStyle = sliderStyle,
                  squigglySlider = squigglySlider,
                  effectivePosition = effectivePosition,
                  duration = duration,
                  sliderPosition = sliderPosition,
                  effectiveIsPlaying = effectiveIsPlaying && state.progress > 0.01f,
                  isListenTogetherGuest = isListenTogetherGuest,
                  playerBackground = playerBackground,
                  useDarkTheme = useDarkTheme,
                  reducedMotion = reducedMotion,
                  onSliderPositionChange = { sliderPosition = it },
                  onCommitSeek = commitSeek,
                )
              }

              Spacer(Modifier.height(10.dp))

              AnimatedVisibility(
                visible = !isFullScreen,
                enter = if (reducedMotion) EnterTransition.None else fadeIn() + expandVertically(),
                exit = if (reducedMotion) ExitTransition.None else fadeOut() + shrinkVertically(),
              ) {
                StageTransportConsole(
                  playerConnection = playerConnection,
                  castHandler = castHandler,
                  playbackState = playbackState,
                  effectiveIsPlaying = effectiveIsPlaying,
                  isCasting = isCasting,
                  castIsPlaying = castIsPlaying,
                  isListenTogetherGuest = isListenTogetherGuest,
                  isMuted = isMuted,
                  hasTrack = mediaMetadata != null,
                  canSkipPrevious = canSkipPrevious,
                  canSkipNext = canSkipNext,
                  shuffleModeEnabled = shuffleModeEnabled,
                  repeatMode = repeatMode,
                  showSeekButtons = showSeekButtons || isEpisode,
                  seekButtonsEnabled = seekEnabled,
                  sleepTimerEnabled = sleepTimerEnabled,
                  sleepTimerTimeLeft = sleepTimerTimeLeft,
                  reducedMotion = reducedMotion,
                  onSeekBy = seekByOffset,
                  onShowSleepTimerDialog = { showSleepTimerDialog = true },
                  onFeedback = {},
                )
              }
            }
          }
        }
      } else {
        Column(
          modifier =
            Modifier.fillMaxSize()
              .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
              .statusBarsPadding()
              .padding(bottom = bottomPadding)
        ) {
          StageTopUtilityBar(
            channelLabel = sourceChannelLabel,
            isLive = effectiveIsPlaying,
            isError = playerError != null,
            hasTrack = mediaMetadata != null,
            reducedMotion = reducedMotion,
            onCollapse = { state.collapseSoft() },
            onOpenVideo = openVideoAction,
            onOpenMenu = openPlayerMenuAction,
            onLabelClick = openTopAlbumAction,
            showDivider = false,
          )

          Box(
            modifier =
              Modifier.weight(1f)
                .fillMaxWidth()
                .nestedScroll(state.preUpPostDownNestedScrollConnection)
                .graphicsLayer {
                  if (!reducedMotion) {
                    val p = state.progress.coerceIn(0f, 1f)
                    val s = 0.90f + 0.10f * p
                    scaleX = s
                    scaleY = s
                    alpha = (0.35f + 0.65f * p).coerceIn(0f, 1f)
                  }
                }
                .padding(horizontal = 14.dp, vertical = 6.dp)
          ) {
            StageHeroStage(
              mediaMetadata = mediaMetadata,
              playerConnection = playerConnection,
              playbackError = playerError,
              playbackState = playbackState,
              effectiveIsPlaying = effectiveIsPlaying,
              waitingForNetwork = waitingForNetwork,
              isLiked = currentSong?.song?.liked == true,
              downloadState = download?.state,
              showInlineLyrics = showInlineLyrics,
              isFullScreen = isFullScreen,
              hidePlayerThumbnail = hidePlayerThumbnail,
              cropAlbumArt = cropAlbumArt,
              isCanvasActive = isCanvasActive,
              isListenTogetherGuest = isListenTogetherGuest,
              effectivePosition = effectivePosition,
              reducedMotion = reducedMotion,
              onRetry = {
                playerConnection.player.prepare()
                playerConnection.player.play()
              },
              onBrowseLibrary = {
                navController.navigate(Screens.Library.route) { launchSingleTop = true }
                state.collapseSoft()
              },
              onToggleLike = toggleLikeAction,
              onToggleDownload = toggleDownloadAction,
              onToggleLyrics = { showInlineLyrics = !showInlineLyrics },
              onToggleFullScreen = { isFullScreen = !isFullScreen },
              onOpenLyricsMenu = openLyricsMenuAction,
              onSeekFeedback = {},
            )
          }

          Column(
            modifier =
              Modifier.fillMaxWidth()
                .animateContentSize(SonanceStageTokens.motion.springSnappy(reducedMotion))
                .graphicsLayer {
                  if (!reducedMotion) {
                    val p = state.progress.coerceIn(0f, 1f)
                    translationY = (1f - p) * 28f * density
                    alpha = ((p - 0.12f) / 0.88f).coerceIn(0f, 1f)
                  }
                }
                .padding(horizontal = 16.dp, vertical = 14.dp)
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Box(modifier = Modifier.weight(1f)) {
                StageEditorialMetadata(
                  mediaMetadata = mediaMetadata,
                  qualityText = signalLine,
                  isCompact = false,
                  swipeLyrics = isFullScreen && swipeLyrics,
                  reducedMotion = reducedMotion,
                  onTitleClick = {
                    mediaMetadata?.album?.let { album ->
                      navController.navigate("album/${album.id}")
                      state.collapseSoft()
                    }
                  },
                  onTitleLongClick = { title ->
                    clipboardManager.setPrimaryClip(
                      ClipData.newPlainText(context.getString(R.string.copied_title), title)
                    )
                    feedbackBanner = "Judul disalin"
                  },
                  onArtistClick = { artistId ->
                    navController.navigate("artist/$artistId")
                    state.collapseSoft()
                  },
                  onArtistLongClick = { artistText ->
                    clipboardManager.setPrimaryClip(
                      ClipData.newPlainText(context.getString(R.string.copied_artist), artistText)
                    )
                    feedbackBanner = "Nama artis disalin"
                  },
                  onSwipePrevious = { playerConnection.seekToPrevious() },
                  onSwipeNext = { playerConnection.seekToNext() },
                  onInspectSignal = {
                    mediaMetadata?.id?.let { id ->
                      bottomSheetPageState.show { ShowAudioQualityInfo(id) }
                    }
                  },
                )
              }

              Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                val liked = currentSong?.song?.liked == true
                StageTransportKey(
                  iconRes = if (liked) R.drawable.favorite else R.drawable.favorite_border,
                  contentDescription = "Favorit",
                  width = 38.dp,
                  height = 38.dp,
                  enabled = mediaMetadata != null,
                  isActive = liked,
                  isPrimaryActuator = false,
                  reducedMotion = reducedMotion,
                  shape = CircleShape,
                  onClick = toggleLikeAction,
                )
                StageTransportKey(
                  iconRes = R.drawable.lyrics,
                  contentDescription = stringResource(R.string.lyrics),
                  width = 38.dp,
                  height = 38.dp,
                  enabled = mediaMetadata != null,
                  isActive = showInlineLyrics,
                  isPrimaryActuator = false,
                  reducedMotion = reducedMotion,
                  shape = CircleShape,
                  onClick = { showInlineLyrics = !showInlineLyrics },
                )
              }
            }

            if (showLyricsOnPlayer && !showInlineLyrics) {
              Spacer(Modifier.height(8.dp))
              PlayerSyncedLyricsView(
                mediaMetadata = mediaMetadata,
                positionProvider = { effectivePosition },
                modifier = Modifier.fillMaxWidth(),
              )
            }

            if (automixDebugOverlayEnabled && automixDebug != null) {
              Spacer(Modifier.height(6.dp))
              StageAutomixDiagnosticStrip(
                debugInfo = automixDebug!!,
                currentPositionMs = sliderPosition ?: effectivePosition,
              )
            }

            StageFeedbackStrip(
              message = feedbackBanner,
              isError = playerError != null,
              reducedMotion = reducedMotion,
            )

            if (!hidePlayerSlider) {
              Spacer(Modifier.height(12.dp))
              StageTimelineSection(
                sliderStyle = sliderStyle,
                squigglySlider = squigglySlider,
                effectivePosition = effectivePosition,
                duration = duration,
                sliderPosition = sliderPosition,
                effectiveIsPlaying = effectiveIsPlaying && state.progress > 0.01f,
                isListenTogetherGuest = isListenTogetherGuest,
                playerBackground = playerBackground,
                useDarkTheme = useDarkTheme,
                reducedMotion = reducedMotion,
                onSliderPositionChange = { sliderPosition = it },
                onCommitSeek = commitSeek,
              )
            }

            AnimatedVisibility(
              visible = !isFullScreen,
              enter =
                if (reducedMotion) EnterTransition.None
                else slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
              exit =
                if (reducedMotion) ExitTransition.None
                else shrinkVertically(shrinkTowards = Alignment.Top) +
                  slideOutVertically(targetOffsetY = { it / 2 }) +
                  fadeOut(),
            ) {
              Column {
                Spacer(Modifier.height(14.dp))
                StageTransportConsole(
                  playerConnection = playerConnection,
                  castHandler = castHandler,
                  playbackState = playbackState,
                  effectiveIsPlaying = effectiveIsPlaying,
                  isCasting = isCasting,
                  castIsPlaying = castIsPlaying,
                  isListenTogetherGuest = isListenTogetherGuest,
                  isMuted = isMuted,
                  hasTrack = mediaMetadata != null,
                  canSkipPrevious = canSkipPrevious,
                  canSkipNext = canSkipNext,
                  shuffleModeEnabled = shuffleModeEnabled,
                  repeatMode = repeatMode,
                  showSeekButtons = showSeekButtons || isEpisode,
                  seekButtonsEnabled = seekEnabled,
                  sleepTimerEnabled = sleepTimerEnabled,
                  sleepTimerTimeLeft = sleepTimerTimeLeft,
                  reducedMotion = reducedMotion,
                  onSeekBy = seekByOffset,
                  onShowSleepTimerDialog = { showSleepTimerDialog = true },
                  onFeedback = {},
                )
              }
            }
          }
        }
      }

      AnimatedVisibility(
        visible = !isFullScreen,
        enter =
          if (reducedMotion) EnterTransition.None
          else slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit =
          if (reducedMotion) ExitTransition.None
          else shrinkVertically(shrinkTowards = Alignment.Top) +
            slideOutVertically(targetOffsetY = { it }) +
            fadeOut(),
      ) {
        CompositionLocalProvider(LocalSonancePalette provides basePalette) {
          Queue(
            state = queueSheetState,
            playerBottomSheetState = state,
            navController = navController,
            background = stageCanvasColor,
            onBackgroundColor = colors.inkPrimary,
            TextBackgroundColor = colors.inkPrimary,
            textButtonColor = colors.inkPrimary,
            iconButtonColor = colors.onAccent,
            pureBlack = pureBlack,
            showInlineLyrics = showInlineLyrics,
            playerBackground = PlayerBackgroundStyle.DEFAULT,
            downloadState = download?.state,
            onToggleDownload = toggleDownloadAction,
            onToggleLyrics = { showInlineLyrics = !showInlineLyrics },
          )
        }
      }
    }
  }
}

@Composable
private fun PlayerWindowEffects(
  context: Context,
  isExpanded: Boolean,
  useDarkTheme: Boolean,
  keepScreenOn: Boolean,
  mediaId: String?,
) {
  DisposableEffect(isExpanded, useDarkTheme, keepScreenOn, mediaId) {
    val window = (context as? Activity)?.window
    if (window != null && isExpanded) {
      val insetsController = WindowCompat.getInsetsController(window, window.decorView)
      insetsController.isAppearanceLightStatusBars = false
      if (keepScreenOn) {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
      } else {
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
      }
    }
    onDispose {
      if (window != null) {
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars =
          !useDarkTheme
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
      }
    }
  }
}

@Composable
private fun FullscreenStatusBarEffect(
  context: Context,
  isFullScreen: Boolean,
  hideStatusBarOnFullscreen: Boolean,
) {
  DisposableEffect(isFullScreen, hideStatusBarOnFullscreen) {
    val window = (context as? Activity)?.window
    if (window != null) {
      val insetsController = WindowCompat.getInsetsController(window, window.decorView)
      if (isFullScreen && hideStatusBarOnFullscreen) {
        insetsController.hide(WindowInsetsCompat.Type.statusBars())
        insetsController.systemBarsBehavior =
          WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      } else {
        insetsController.show(WindowInsetsCompat.Type.statusBars())
      }
    }
    onDispose {
      if (window != null) {
        WindowCompat.getInsetsController(window, window.decorView)
          .show(WindowInsetsCompat.Type.statusBars())
      }
    }
  }
}

@Composable
private fun PlaybackPositionSyncEffects(
  playerConnection: PlayerConnection,
  mediaMetadata: MediaMetadata?,
  playbackState: Int,
  isPlaying: Boolean,
  isPlayerActive: Boolean,
  isCasting: Boolean,
  castPosition: Long,
  castDuration: Long,
  sliderPosition: Long?,
  lastManualSeekTime: Long,
  onPositionUpdate: (position: Long, duration: Long?) -> Unit,
) {
  val latestMediaMetadata by rememberUpdatedState(mediaMetadata)
  val latestPlaybackState by rememberUpdatedState(playbackState)
  val latestSliderPosition by rememberUpdatedState(sliderPosition)

  fun computeSyncedPositionAndDuration(): Pair<Long, Long> {
    val activeMeta = latestMediaMetadata
    val playerItemId = playerConnection.player.currentMediaItem?.mediaId
    val itemMatchesMeta = activeMeta == null || playerItemId == null || playerItemId == activeMeta.id
    val rawPlayerDuration =
      if (itemMatchesMeta) playerConnection.player.duration else C.TIME_UNSET
    val rawPosition =
      if (itemMatchesMeta) playerConnection.player.currentPosition.coerceAtLeast(0L) else 0L
    val effectiveDuration =
      PlaybackCutoffGuard.computeEffectiveDuration(
        canonicalDurationSeconds = activeMeta?.duration,
        playerDurationMs = rawPlayerDuration,
        isPlayerReady = itemMatchesMeta && latestPlaybackState == Player.STATE_READY,
      )
    return rawPosition to effectiveDuration
  }

  LaunchedEffect(isPlaying, isPlayerActive, isCasting, mediaMetadata?.id) {
    if (!isCasting && isPlaying && isPlayerActive) {
      val (initialPos, initialDur) = computeSyncedPositionAndDuration()
      if (latestSliderPosition == null) {
        onPositionUpdate(initialPos, initialDur)
      }
      while (isActive) {
        delay(200)
        if (latestSliderPosition == null) {
          val (pos, dur) = computeSyncedPositionAndDuration()
          onPositionUpdate(pos, dur)
        }
      }
    }
  }

  LaunchedEffect(playbackState, isPlayerActive, mediaMetadata?.id, mediaMetadata?.duration, isCasting) {
    if (!isCasting && isPlayerActive) {
      val (pos, dur) = computeSyncedPositionAndDuration()
      onPositionUpdate(pos, dur)
    }
  }

  LaunchedEffect(isCasting, castPosition, castDuration) {
    if (
      isCasting &&
        latestSliderPosition == null &&
        System.currentTimeMillis() - lastManualSeekTime > 1500
    ) {
      onPositionUpdate(castPosition, if (castDuration > 0) castDuration else null)
    }
  }
}
