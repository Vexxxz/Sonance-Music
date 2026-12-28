package vex.sonance.app.system

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import timber.log.Timber
import vex.sonance.app.App
import vex.sonance.app.MainActivity
import vex.sonance.app.constants.DynamicIslandEnabledKey
import vex.sonance.app.constants.DynamicIslandLiquidGlassKey
import vex.sonance.app.constants.DynamicIslandOffsetXKey
import vex.sonance.app.constants.DynamicIslandOffsetYKey
import vex.sonance.app.constants.DynamicIslandScaleKey
import vex.sonance.app.constants.DynamicIslandVisualizerStyle
import vex.sonance.app.constants.DynamicIslandVisualizerStyleKey
import vex.sonance.app.constants.SonanceThemeKey
import vex.sonance.app.db.entities.FormatEntity
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.playback.AudioQualityClassifier
import vex.sonance.app.playback.QualityTier
import vex.sonance.app.ui.theme.SonancePalette
import vex.sonance.app.ui.theme.SonanceThemeId
import vex.sonance.app.utils.dataStore

/**
 * System-wide Liquid Glass Dynamic Island overlay managed by MusicService. Anchors below the device
 * DisplayCutout, auto-peeks on track changes, and delegates Compose rendering to
 * [DynamicIslandOverlayUi] and [DynamicIslandExpandedCards].
 */
class DynamicIslandOverlayController(
  private val context: Context,
  private val scope: CoroutineScope,
  private val callbacks: Callbacks,
) {
  interface Callbacks {
    fun onPlayPause()

    fun onSkipNext()

    fun onSkipPrevious()

    fun onSeekTo(positionMs: Long)

    fun onToggleLike()

    fun onToggleShuffle()

    fun onToggleRepeat()

    fun onToggleMute()

    fun onCycleSleepTimer()

    fun getPositionMs(): Long

    fun getDurationMs(): Long

    fun getSleepTimerSummary(): String?

    fun getActiveDownloadSummary(): Pair<Int, Float>
  }

  enum class IslandMode {
    COMPACT,
    PEEK,
    MINI,
    EXPANDED,
  }

  private enum class ExpandedLevel {
    NONE,
    MINI,
    FULL,
  }

  data class UiState(
    val mediaMetadata: MediaMetadata? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isLiked: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val isMuted: Boolean = false,
    val qualityLabel: String? = null,
    val isLossless: Boolean = false,
    val outputLabel: String? = null,
    val lyricsText: String? = null,
    val lyricsOffsetMs: Long = 0L,
    val sleepTimerLabel: String? = null,
    val activeDownloadCount: Int = 0,
    val activeDownloadPercent: Float = 0f,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val accentFallback: Color = Color(0xFFC084FC),
    val liquidGlass: Boolean = true,
    val offsetXdp: Int = 0,
    val offsetYdp: Int = 2,
    val scale: Float = 1.0f,
    val visualizerStyle: DynamicIslandVisualizerStyle = DynamicIslandVisualizerStyle.BARS,
    val isPreviewing: Boolean = false,
    val mode: IslandMode = IslandMode.COMPACT,
  ) {
    val isExpanded: Boolean
      get() = mode == IslandMode.EXPANDED

    val isInteractive: Boolean
      get() = mode == IslandMode.MINI || mode == IslandMode.EXPANDED
  }

  private data class SettingsConfig(
    val enabled: Boolean = true,
    val liquidGlass: Boolean = true,
    val offsetXdp: Int = 0,
    val offsetYdp: Int = 2,
    val scale: Float = 1.0f,
    val visualizerStyle: DynamicIslandVisualizerStyle = DynamicIslandVisualizerStyle.BARS,
    val fallbackAccent: Color = Color(0xFFC084FC),
  )

  private data class EnvSnapshot(
    val inForeground: Boolean,
    val screenOn: Boolean,
    val expandedLevel: ExpandedLevel,
    val peeking: Boolean,
    val previewing: Boolean,
    val hasOverlayPermission: Boolean,
  )

  private data class TrackSnapshot(
    val mediaMetadata: MediaMetadata? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isLiked: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val isMuted: Boolean = false,
    val formatEntity: FormatEntity? = null,
    val liveFormat: Format? = null,
    val lyricsText: String? = null,
    val lyricsOffsetMs: Long = 0L,
    val outputLabel: String? = null,
    val activeDownloadCount: Int = 0,
    val activeDownloadPercent: Float = 0f,
  )

  companion object {
    private val previewPingFlow = MutableStateFlow(0L)
    private val previewClearFlow = MutableStateFlow(0L)

    fun triggerSettingsPreview() {
      previewPingFlow.value = previewPingFlow.value + 1L
    }

    fun clearSettingsPreview() {
      previewClearFlow.value = previewClearFlow.value + 1L
    }
  }

  private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
  private val uiState = MutableStateFlow(UiState())
  private val trackInfoFlow = MutableStateFlow(TrackSnapshot())
  private val isScreenOnFlow = MutableStateFlow(true)
  private val expandedLevelFlow = MutableStateFlow(ExpandedLevel.NONE)
  private val isPeekingFlow = MutableStateFlow(false)
  private val isPreviewingFlow = MutableStateFlow(false)

  private var overlayView: ComposeView? = null
  private var lifecycleOwner: OverlayLifecycleOwner? = null
  private var layoutParams: WindowManager.LayoutParams? = null

  private var observerJob: Job? = null
  private var previewObserverJob: Job? = null
  private var previewClearJob: Job? = null
  private var previewTimeoutJob: Job? = null
  private var positionTickerJob: Job? = null
  private var tickerIsFast: Boolean = false
  private var autoCollapseJob: Job? = null
  private var peekJob: Job? = null
  private var lastSeenTrackId: String? = null

  fun start() {
    ensurePreviewObservers()
    if (observerJob != null) return

    observerJob =
      scope.launch(Dispatchers.Main) {
        val envFlow =
          combine(
            App.isAppInForeground,
            isScreenOnFlow,
            expandedLevelFlow,
            isPeekingFlow,
            isPreviewingFlow,
          ) { inForeground, screenOn, expandedLevel, peeking, previewing ->
            EnvSnapshot(
              inForeground = inForeground,
              screenOn = screenOn,
              expandedLevel = expandedLevel,
              peeking = peeking,
              previewing = previewing,
              hasOverlayPermission = Settings.canDrawOverlays(context),
            )
          }

        val configFlow =
          context.dataStore.data
            .map(::readSettingsConfig)
            .distinctUntilChanged()

        combine(configFlow, trackInfoFlow, envFlow) { config, track, env ->
            Triple(config, track, env)
          }
          .distinctUntilChanged()
          .collect { (config, track, env) -> applyStateSnapshot(config, track, env) }
      }
  }

  private fun ensurePreviewObservers() {
    if (previewObserverJob != null) return
    previewObserverJob =
      scope.launch(Dispatchers.Main) {
        previewPingFlow.drop(1).collect {
          isPreviewingFlow.value = true
          previewTimeoutJob?.cancel()
          previewTimeoutJob =
            scope.launch(Dispatchers.Main) {
              delay(2_600L)
              isPreviewingFlow.value = false
            }
        }
      }
    previewClearJob =
      scope.launch(Dispatchers.Main) {
        previewClearFlow.drop(1).collect {
          previewTimeoutJob?.cancel()
          isPreviewingFlow.value = false
        }
      }
  }

  private fun readSettingsConfig(prefs: Preferences): SettingsConfig {
    val themeId = SonanceThemeId.fromString(prefs[SonanceThemeKey])
    val palette = SonancePalette.fromThemeId(themeId)
    return SettingsConfig(
      enabled = prefs[DynamicIslandEnabledKey] ?: false,
      liquidGlass = prefs[DynamicIslandLiquidGlassKey] ?: true,
      offsetXdp = (prefs[DynamicIslandOffsetXKey] ?: 0).coerceIn(-80, 80),
      offsetYdp = (prefs[DynamicIslandOffsetYKey] ?: 2).coerceIn(-48, 40),
      scale = (prefs[DynamicIslandScaleKey] ?: 1.0f).coerceIn(0.8f, 1.25f),
      visualizerStyle =
        DynamicIslandVisualizerStyle.fromString(prefs[DynamicIslandVisualizerStyleKey]),
      fallbackAccent = palette.accent,
    )
  }

  private fun applyStateSnapshot(
    config: SettingsConfig,
    track: TrackSnapshot,
    env: EnvSnapshot,
  ) {
    val hasTrack = track.mediaMetadata != null
    val hasActiveDownloads = track.activeDownloadCount > 0
    val allowedByForeground = !env.inForeground || env.previewing
    val shouldShow =
      config.enabled &&
        env.hasOverlayPermission &&
        env.screenOn &&
        (hasTrack || hasActiveDownloads || env.previewing) &&
        allowedByForeground

    updateTrackPeekState(track.mediaMetadata?.id, shouldShow, env.expandedLevel)

    val qualityInfo =
      if (track.formatEntity != null || track.liveFormat != null) {
        AudioQualityClassifier.classify(
          liveFormat = track.liveFormat,
          formatEntity = track.formatEntity,
          isAddonSource = track.formatEntity?.itag == 0,
        )
      } else {
        null
      }
    val isLossless = qualityInfo?.tier == QualityTier.LOSSLESS
    val qualityLabel =
      qualityInfo?.formattedText?.replace("—", "-")?.takeIf { it.isNotBlank() && isLossless }

    val resolvedMode =
      when {
        !hasTrack -> IslandMode.COMPACT
        env.expandedLevel == ExpandedLevel.FULL -> IslandMode.EXPANDED
        env.expandedLevel == ExpandedLevel.MINI -> IslandMode.MINI
        env.peeking -> IslandMode.PEEK
        else -> IslandMode.COMPACT
      }

    val liveDownload = callbacks.getActiveDownloadSummary()
    val dlCount = if (liveDownload.first > 0) liveDownload.first else track.activeDownloadCount
    val dlPercent = if (liveDownload.first > 0) liveDownload.second else track.activeDownloadPercent

    uiState.value =
      uiState.value.copy(
        mediaMetadata = track.mediaMetadata,
        isPlaying = track.isPlaying,
        isBuffering = track.isBuffering,
        isLiked = track.isLiked,
        shuffleEnabled = track.shuffleEnabled,
        repeatMode = track.repeatMode,
        isMuted = track.isMuted,
        qualityLabel = qualityLabel,
        isLossless = isLossless,
        outputLabel = track.outputLabel,
        lyricsText = track.lyricsText,
        lyricsOffsetMs = track.lyricsOffsetMs,
        sleepTimerLabel = callbacks.getSleepTimerSummary(),
        activeDownloadCount = dlCount,
        activeDownloadPercent = dlPercent,
        positionMs = callbacks.getPositionMs().coerceAtLeast(0L),
        durationMs = callbacks.getDurationMs().coerceAtLeast(0L),
        accentFallback = config.fallbackAccent,
        liquidGlass = config.liquidGlass,
        offsetXdp = config.offsetXdp,
        offsetYdp = config.offsetYdp,
        scale = config.scale,
        visualizerStyle = config.visualizerStyle,
        isPreviewing = env.previewing,
        mode = resolvedMode,
      )

    if (shouldShow) {
      val effectiveOffsetXdp = clampHorizontalOffsetDp(resolvedMode, config.scale, config.offsetXdp)
      val isInteractive = resolvedMode == IslandMode.MINI || resolvedMode == IslandMode.EXPANDED
      ensureAttached(effectiveOffsetXdp, config.offsetYdp, isInteractive)
      val needsTicker =
        (isInteractive &&
          (track.isPlaying || dlCount > 0 || callbacks.getSleepTimerSummary() != null)) ||
          dlCount > 0
      updatePositionTicker(
        active = needsTicker,
        fast = isInteractive && track.isPlaying && !track.isBuffering,
      )
    } else {
      if (env.expandedLevel != ExpandedLevel.NONE) expandedLevelFlow.value = ExpandedLevel.NONE
      if (env.peeking) isPeekingFlow.value = false
      updatePositionTicker(active = false, fast = false)
      detach()
    }
  }

  private fun updateTrackPeekState(
    currentTrackId: String?,
    shouldShow: Boolean,
    expandedLevel: ExpandedLevel,
  ) {
    if (currentTrackId == null) {
      lastSeenTrackId = null
      return
    }
    if (currentTrackId != lastSeenTrackId) {
      val shouldAutoPeek =
        lastSeenTrackId != null && shouldShow && expandedLevel == ExpandedLevel.NONE
      lastSeenTrackId = currentTrackId
      if (shouldAutoPeek) triggerSongChangePeek()
    }
  }

  private fun clampHorizontalOffsetDp(
    mode: IslandMode,
    scale: Float,
    requestedOffsetXdp: Int,
  ): Int {
    val metrics = context.resources.displayMetrics
    val screenWidthDp = (metrics.widthPixels / metrics.density).coerceAtLeast(320f)
    val activeCardWidthDp =
      when (mode) {
        IslandMode.COMPACT -> (216f * scale).coerceAtMost(screenWidthDp - 32f)
        IslandMode.PEEK -> (296f * scale).coerceAtMost(screenWidthDp - 24f)
        IslandMode.MINI -> (316f * scale).coerceAtMost(screenWidthDp - 22f)
        IslandMode.EXPANDED -> (348f * scale).coerceAtMost(screenWidthDp - 16f)
      }
    val maxOffsetXdp =
      (((screenWidthDp - activeCardWidthDp) / 2f) - 12f).coerceAtLeast(0f).roundToInt()
    return requestedOffsetXdp.coerceIn(-maxOffsetXdp, maxOffsetXdp)
  }

  fun updateTrackState(
    mediaMetadata: MediaMetadata?,
    isPlaying: Boolean,
    isBuffering: Boolean = false,
    isLiked: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    isMuted: Boolean,
    formatEntity: FormatEntity?,
    liveFormat: Format? = null,
    lyricsText: String?,
    lyricsOffsetMs: Long = 0L,
    outputLabel: String?,
    activeDownloadCount: Int,
    activeDownloadPercent: Float,
  ) {
    trackInfoFlow.value =
      TrackSnapshot(
        mediaMetadata = mediaMetadata,
        isPlaying = isPlaying,
        isBuffering = isBuffering,
        isLiked = isLiked,
        shuffleEnabled = shuffleEnabled,
        repeatMode = repeatMode,
        isMuted = isMuted,
        formatEntity = formatEntity,
        liveFormat = liveFormat,
        lyricsText = lyricsText,
        lyricsOffsetMs = lyricsOffsetMs,
        outputLabel = outputLabel,
        activeDownloadCount = activeDownloadCount,
        activeDownloadPercent = activeDownloadPercent,
      )
  }

  fun setScreenOn(screenOn: Boolean) {
    isScreenOnFlow.value = screenOn
  }

  fun refreshPosition() {
    if (overlayView == null) return
    val dl = callbacks.getActiveDownloadSummary()
    uiState.value =
      uiState.value.copy(
        positionMs = callbacks.getPositionMs().coerceAtLeast(0L),
        durationMs = callbacks.getDurationMs().coerceAtLeast(0L),
        sleepTimerLabel = callbacks.getSleepTimerSummary(),
        activeDownloadCount = dl.first,
        activeDownloadPercent = dl.second,
      )
  }

  fun destroy() {
    observerJob?.cancel()
    observerJob = null
    previewObserverJob?.cancel()
    previewObserverJob = null
    previewClearJob?.cancel()
    previewClearJob = null
    previewTimeoutJob?.cancel()
    previewTimeoutJob = null
    isPreviewingFlow.value = false
    positionTickerJob?.cancel()
    positionTickerJob = null
    autoCollapseJob?.cancel()
    autoCollapseJob = null
    peekJob?.cancel()
    peekJob = null
    detach()
  }

  private fun triggerSongChangePeek() {
    peekJob?.cancel()
    isPeekingFlow.value = true
    peekJob =
      scope.launch(Dispatchers.Main) {
        delay(2_600L)
        isPeekingFlow.value = false
      }
  }

  private fun autoCollapseDelayMs(level: ExpandedLevel): Long =
    when (level) {
      ExpandedLevel.FULL -> 14_000L
      ExpandedLevel.MINI -> 10_000L
      ExpandedLevel.NONE -> 0L
    }

  private fun setExpandedLevel(level: ExpandedLevel) {
    if (level != ExpandedLevel.NONE) {
      peekJob?.cancel()
      isPeekingFlow.value = false
    }
    expandedLevelFlow.value = level
    autoCollapseJob?.cancel()
    if (level != ExpandedLevel.NONE) {
      refreshPosition()
      val waitMs = autoCollapseDelayMs(level)
      autoCollapseJob =
        scope.launch(Dispatchers.Main) {
          delay(waitMs)
          expandedLevelFlow.value = ExpandedLevel.NONE
        }
    }
  }

  private fun resetAutoCollapseTimer() {
    val current = expandedLevelFlow.value
    if (current == ExpandedLevel.NONE) return
    autoCollapseJob?.cancel()
    val waitMs = autoCollapseDelayMs(current)
    autoCollapseJob =
      scope.launch(Dispatchers.Main) {
        delay(waitMs)
        expandedLevelFlow.value = ExpandedLevel.NONE
      }
  }

  private fun updatePositionTicker(active: Boolean, fast: Boolean) {
    if (!active) {
      positionTickerJob?.cancel()
      positionTickerJob = null
      tickerIsFast = false
      return
    }
    if (positionTickerJob?.isActive == true && tickerIsFast == fast) return
    positionTickerJob?.cancel()
    tickerIsFast = fast
    positionTickerJob =
      scope.launch(Dispatchers.Main) {
        while (isActive) {
          refreshPosition()
          delay(if (fast) 250L else 900L)
        }
      }
  }

  private fun openNowPlaying() {
    setExpandedLevel(ExpandedLevel.NONE)
    val intent =
      Intent(context, MainActivity::class.java).apply {
        action = MainActivity.ACTION_NOW_PLAYING
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
      }
    runCatching { context.startActivity(intent) }
      .onFailure { Timber.w(it, "Failed to open Now Playing from Dynamic Island") }
  }

  private fun resolveCutoutBottomPx(): Int {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val metrics = windowManager.currentWindowMetrics
      val cutout = metrics.windowInsets.displayCutout
      if (cutout != null && cutout.safeInsetTop > 0) return cutout.safeInsetTop
      val statusTop =
        metrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top
      if (statusTop > 0) return statusTop
    }
    val resId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
    val barPx = if (resId > 0) context.resources.getDimensionPixelSize(resId) else 0
    return barPx.takeIf { it > 0 } ?: (32f * context.resources.displayMetrics.density).roundToInt()
  }

  @SuppressLint("ClickableViewAccessibility")
  private fun ensureAttached(offsetXdp: Int, offsetYdp: Int, expanded: Boolean) {
    val density = context.resources.displayMetrics.density
    val xPx = (offsetXdp * density).roundToInt()
    val yPx = (resolveCutoutBottomPx() + (offsetYdp * density).roundToInt()).coerceAtLeast(0)
    val baseFlags =
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
        (if (expanded) WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH else 0)

    val existingView = overlayView
    val existingParams = layoutParams
    if (existingView != null && existingParams != null) {
      if (existingParams.x != xPx || existingParams.y != yPx || existingParams.flags != baseFlags) {
        existingParams.x = xPx
        existingParams.y = yPx
        existingParams.flags = baseFlags
        runCatching { windowManager.updateViewLayout(existingView, existingParams) }
      }
      return
    }

    val overlayType =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
      } else {
        @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
      }

    val params =
      WindowManager.LayoutParams(
          WindowManager.LayoutParams.WRAP_CONTENT,
          WindowManager.LayoutParams.WRAP_CONTENT,
          overlayType,
          baseFlags,
          PixelFormat.TRANSLUCENT,
        )
        .apply {
          gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
          x = xPx
          y = yPx
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutInDisplayCutoutMode =
              WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
          }
        }

    val owner = OverlayLifecycleOwner().apply { performCreate() }
    val view =
      ComposeView(context).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        setViewTreeLifecycleOwner(owner)
        setViewTreeViewModelStoreOwner(owner)
        setViewTreeSavedStateRegistryOwner(owner)
        setOnTouchListener { _, event ->
          if (
            event.action == MotionEvent.ACTION_OUTSIDE &&
              expandedLevelFlow.value != ExpandedLevel.NONE
          ) {
            setExpandedLevel(ExpandedLevel.NONE)
          }
          false
        }
        setContent {
          val state by uiState.collectAsState()
          DynamicIslandOverlayContent(
            state = state,
            onOpenMini = { setExpandedLevel(ExpandedLevel.MINI) },
            onExpandFull = { setExpandedLevel(ExpandedLevel.FULL) },
            onCollapse = { setExpandedLevel(ExpandedLevel.NONE) },
            onOpenApp = ::openNowPlaying,
            onPlayPause = {
              resetAutoCollapseTimer()
              callbacks.onPlayPause()
            },
            onSkipNext = {
              resetAutoCollapseTimer()
              callbacks.onSkipNext()
            },
            onSkipPrevious = {
              resetAutoCollapseTimer()
              callbacks.onSkipPrevious()
            },
            onSeekTo = { pos ->
              resetAutoCollapseTimer()
              callbacks.onSeekTo(pos)
            },
            onToggleLike = {
              resetAutoCollapseTimer()
              callbacks.onToggleLike()
            },
            onToggleShuffle = {
              resetAutoCollapseTimer()
              callbacks.onToggleShuffle()
            },
            onToggleRepeat = {
              resetAutoCollapseTimer()
              callbacks.onToggleRepeat()
            },
            onToggleMute = {
              resetAutoCollapseTimer()
              callbacks.onToggleMute()
            },
            onCycleSleepTimer = {
              resetAutoCollapseTimer()
              callbacks.onCycleSleepTimer()
              refreshPosition()
            },
            onInteraction = ::resetAutoCollapseTimer,
          )
        }
      }

    runCatching {
      windowManager.addView(view, params)
      overlayView = view
      lifecycleOwner = owner
      layoutParams = params
    }
      .onFailure { err ->
        Timber.e(err, "Failed attaching Dynamic Island overlay")
        owner.performDestroy()
      }
  }

  private fun detach() {
    val view = overlayView ?: return
    overlayView = null
    layoutParams = null
    runCatching {
      if (view.isAttachedToWindow) windowManager.removeViewImmediate(view)
    }
      .onFailure { runCatching { windowManager.removeView(view) } }
    lifecycleOwner?.performDestroy()
    lifecycleOwner = null
  }
}

private class OverlayLifecycleOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
  private val lifecycleRegistry = LifecycleRegistry(this)
  private val savedStateRegistryController = SavedStateRegistryController.create(this)
  override val viewModelStore: ViewModelStore = ViewModelStore()
  override val lifecycle: Lifecycle
    get() = lifecycleRegistry

  override val savedStateRegistry: SavedStateRegistry
    get() = savedStateRegistryController.savedStateRegistry

  fun performCreate() {
    savedStateRegistryController.performRestore(null)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
  }

  fun performDestroy() {
    if (lifecycleRegistry.currentState != Lifecycle.State.DESTROYED) {
      lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
      lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
      lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    }
    viewModelStore.clear()
  }
}
