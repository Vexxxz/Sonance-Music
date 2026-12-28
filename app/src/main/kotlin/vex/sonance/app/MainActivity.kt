package vex.sonance.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Process
import android.os.SystemClock
import android.provider.MediaStore
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.os.LocaleListCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.util.Consumer
import androidx.core.view.WindowCompat
import androidx.datastore.preferences.core.edit
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.coroutineScope
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.toBitmap
import com.valentinilk.shimmer.LocalShimmerTheme
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import vex.sonance.app.ai.AiRecommendationHelper
import vex.sonance.app.ai.AiRecommendationWorker
import vex.sonance.app.backup.GoogleDriveSyncCoordinator
import vex.sonance.app.buddy.CatAccessory
import vex.sonance.app.buddy.DeskBuddyController
import vex.sonance.app.ui.screens.settings.GoogleDriveGlobalSyncDialogs
import vex.sonance.app.constants.AiRecommendationsKey
import vex.sonance.app.constants.AppBarHeight
import vex.sonance.app.constants.AppLanguageKey
import vex.sonance.app.constants.BlockedArtistsKey
import vex.sonance.app.constants.CropAlbumArtKey
import vex.sonance.app.constants.DarkModeKey
import vex.sonance.app.constants.DefaultOpenTabKey
import vex.sonance.app.constants.DisableScreenshotKey
import vex.sonance.app.constants.DynamicThemeKey
import vex.sonance.app.constants.EnableCronetKey
import vex.sonance.app.constants.EnableHighRefreshRateKey
import vex.sonance.app.constants.ExportProgressKey
import vex.sonance.app.constants.ExportedSongIdsKey
import vex.sonance.app.constants.ExportingSongIdsKey
import vex.sonance.app.constants.FloatingToolbarBottomPadding
import vex.sonance.app.constants.FloatingToolbarHorizontalPadding
import vex.sonance.app.constants.ForceOpusKey
import vex.sonance.app.constants.IsMonochromeThemeKey
import vex.sonance.app.constants.LastAiRecommendationUpdateDayKey
import vex.sonance.app.constants.LastOpenedVersionCodeKey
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
import vex.sonance.app.constants.ListenTogetherInTopBarKey
import vex.sonance.app.constants.ListenTogetherUsernameKey
import vex.sonance.app.constants.MiniPlayerBottomSpacing
import vex.sonance.app.constants.MiniPlayerHeight
import vex.sonance.app.constants.NavigationBarAnimationSpec
import vex.sonance.app.constants.NavigationBarHeight
import vex.sonance.app.constants.PauseListenHistoryKey
import vex.sonance.app.constants.PureBlackKey
import vex.sonance.app.constants.SYSTEM_DEFAULT
import vex.sonance.app.constants.SelectedThemeColorKey
import vex.sonance.app.constants.SonanceThemeKey
import vex.sonance.app.constants.StopMusicOnTaskClearKey
import vex.sonance.app.constants.UseNewMiniPlayerDesignKey
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.extensions.toEnum
import vex.sonance.app.generate.LocalTasteEngine
import vex.sonance.app.listentogether.ListenTogetherManager
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.DownloadUtil
import vex.sonance.app.playback.MusicService
import vex.sonance.app.playback.MusicService.MusicBinder
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.playback.queues.ListQueue
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.app.system.AudioDeviceBottomSheet
import vex.sonance.app.system.UpdateNotificationHelper
import vex.sonance.app.system.component.UpdateAvailableDialog
import vex.sonance.app.system.updater.ChangelogSection
import vex.sonance.app.system.updater.WhatsNewDialog
import vex.sonance.app.system.updater.WhatsNewInfo
import vex.sonance.app.system.updater.checkForUpdate
import vex.sonance.app.system.updater.enqueueUpdateDownload
import vex.sonance.app.system.updater.fetchChangelogForVersion
import vex.sonance.app.system.updater.getAutoUpdateCheckSetting
import vex.sonance.app.system.updater.getLastSeenChangelogVersion
import vex.sonance.app.system.updater.getUpdateNotificationsSetting
import vex.sonance.app.system.updater.saveLastSeenChangelogVersion
import vex.sonance.app.system.updater.saveUpdateAvailableState
import vex.sonance.app.ui.component.AppFloatingNavBar
import vex.sonance.app.ui.buddy.DeskBuddyOverlay
import vex.sonance.app.ui.buddy.LocalDeskBuddyUiState
import vex.sonance.app.ui.buddy.LocalOpenKamarKucing
import vex.sonance.app.ui.buddy.LocalOpenKamarKucingHouse
import vex.sonance.app.ui.buddy.LocalSetHouseCorner
import vex.sonance.app.ui.buddy.MiawMilestoneBanner
import vex.sonance.app.ui.buddy.MiawMilestoneEvent
import vex.sonance.app.ui.buddy.isDeskBuddyHardSuppressed
import vex.sonance.app.ui.buddy.resolveDeskBuddyPlacement
import vex.sonance.app.ui.component.AppNavigationRail
import vex.sonance.app.ui.component.BottomSheetMenu
import vex.sonance.app.ui.component.BottomSheetPage
import vex.sonance.app.ui.component.BottomSheetState
import vex.sonance.app.ui.component.FloatingNavigationToolbar
import vex.sonance.app.ui.component.GlassComponent
import vex.sonance.app.ui.component.GlassEffectConfig
import vex.sonance.app.ui.component.LocalAppBackdrop
import vex.sonance.app.ui.component.LocalBottomSheetPageState
import vex.sonance.app.ui.component.LocalGlassEffectConfig
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.LocalScreenBackdrop
import vex.sonance.app.ui.component.LocalStaticGlassBackdrop
import vex.sonance.app.ui.component.StaticGlassBackdrop
import vex.sonance.app.ui.component.isGlassSupported
import vex.sonance.app.ui.component.RingtoneProgressDialog
import vex.sonance.app.ui.component.RingtoneTrimmerDialog
import vex.sonance.app.ui.component.backdrop.backdrops.layerBackdrop
import vex.sonance.app.ui.component.backdrop.backdrops.rememberLayerBackdrop
import vex.sonance.app.ui.component.floatingtabbar.FloatingTabBarScrollConnection
import vex.sonance.app.ui.component.floatingtabbar.rememberFloatingTabBarScrollConnection
import vex.sonance.app.ui.component.isScreenActive
import vex.sonance.app.ui.component.rememberBottomSheetState
import vex.sonance.app.ui.component.shimmer.getShimmerTheme
import vex.sonance.app.ui.menu.YouTubeSongMenu
import vex.sonance.app.ui.player.BottomSheetPlayer
import vex.sonance.app.ui.player.LocalPlayerMorphCoordinator
import vex.sonance.app.ui.player.PlayerMorphArtworkBridge
import vex.sonance.app.ui.player.PlayerMorphCoordinator
import vex.sonance.app.ui.player.ProvidePlayerMorphCoordinator
import vex.sonance.app.ui.screens.Screens
import vex.sonance.app.ui.screens.SettingDialoge
import vex.sonance.app.ui.screens.WelcomeDialog
import vex.sonance.app.ui.screens.navigationBuilder
import vex.sonance.app.ui.screens.settings.DarkMode
import vex.sonance.app.ui.screens.settings.NavigationTab
import vex.sonance.app.ui.screens.settings.RingtoneUiState
import vex.sonance.app.ui.screens.settings.RingtoneViewModel
import vex.sonance.app.ui.theme.ColorSaver
import vex.sonance.app.ui.theme.DefaultThemeColor
import vex.sonance.app.ui.theme.LocalSonancePalette
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.SonanceTheme
import vex.sonance.app.ui.theme.SonanceThemeId
import vex.sonance.app.ui.theme.buildStaticScreenGlassBackdrop
import vex.sonance.app.ui.theme.extractThemeColor
import vex.sonance.app.ui.theme.rememberStageReducedMotion
import vex.sonance.app.ui.utils.appBarScrollBehavior
import vex.sonance.app.ui.utils.resetHeightOffset
import vex.sonance.app.utils.HapticType
import vex.sonance.app.utils.IconUtils
import vex.sonance.app.utils.SyncUtils
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get
import vex.sonance.app.utils.onlinePlaylistRoute
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.utils.rememberHapticHelper
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.utils.reportException
import vex.sonance.app.utils.setAppLocale
import vex.sonance.app.utils.validOnlinePlaylistId
import vex.sonance.app.viewmodels.HomeViewModel
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.WatchEndpoint

val EmphasizedEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

/**
 * Primary host activity for Sonance. Binds [MusicService], handles deep links, widget actions,
 * voice search intents, splash timing, and hosts the Compose navigation shell and player sheet.
 */
@Suppress("DEPRECATION", "ASSIGNED_BUT_NEVER_ACCESSED_VARIABLE")
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
  companion object {
    private const val MIN_SPLASH_MS = 1480L
    private const val EXTRA_VOICE_REQUEST_HANDLED = "vex.sonance.voice_request_handled"
    const val ACTION_SEARCH = "vex.sonance.app.action.SEARCH"
    const val ACTION_LIBRARY = "vex.sonance.app.action.LIBRARY"
    const val ACTION_RECOGNITION = "vex.sonance.app.action.RECOGNITION"
    const val ACTION_NOW_PLAYING = "vex.sonance.app.action.NOW_PLAYING"
    const val ACTION_QUEUE = "vex.sonance.app.action.QUEUE"
    const val ACTION_OUTPUT_SWITCHER = "vex.sonance.app.action.OUTPUT_SWITCHER"
    const val ACTION_SONG_OPTIONS = "vex.sonance.app.action.SONG_OPTIONS"
    const val ACTION_LYRICS = "vex.sonance.app.action.LYRICS"
    const val ACTION_MEDIA_OUTPUT = "com.android.settings.panel.action.MEDIA_OUTPUT"
    const val EXTRA_MEDIA_OUTPUT_PACKAGE_NAME = "com.android.settings.panel.extra.PACKAGE_NAME"
    const val EXTRA_AUTO_START_RECOGNITION = "auto_start_recognition"
  }

  @Inject lateinit var database: MusicDatabase
  @Inject lateinit var localTasteEngine: LocalTasteEngine
  @Inject lateinit var downloadUtil: DownloadUtil
  @Inject lateinit var syncUtils: SyncUtils
  @Inject lateinit var listenTogetherManager: ListenTogetherManager
  @Inject lateinit var deskBuddyController: DeskBuddyController
  @Inject lateinit var driveSyncCoordinator: GoogleDriveSyncCoordinator

  private lateinit var navController: NavHostController
  private var pendingIntent: Intent? = null
  private var playerConnection by mutableStateOf<PlayerConnection?>(null)

  /** Voice requests seen so far; only the latest one may start playback. */
  private var voiceRequestCount = 0

  private var isMusicServiceBound = false
  private var pendingBindRunnable: Runnable? = null

  private val serviceConnection =
    object : ServiceConnection {
      override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
        if (service !is MusicBinder) return
        attachMusicBinder(service)
      }

      override fun onServiceDisconnected(name: ComponentName?) {
        listenTogetherManager.setPlayerConnection(null)
        playerConnection?.dispose()
        playerConnection = null
      }
    }

  private fun attachMusicBinder(binder: MusicBinder) {
    try {
      playerConnection = PlayerConnection(this, binder, database, lifecycleScope)
      Timber.tag("MainActivity").d("PlayerConnection created successfully")
      listenTogetherManager.setPlayerConnection(playerConnection)
    } catch (e: Exception) {
      Timber.tag("MainActivity").e(e, "Failed to create PlayerConnection")
      lifecycleScope.launch {
        delay(500)
        runCatching {
          playerConnection = PlayerConnection(this@MainActivity, binder, database, lifecycleScope)
          listenTogetherManager.setPlayerConnection(playerConnection)
        }
          .onFailure { retryErr ->
            Timber.tag("MainActivity").e(retryErr, "Failed to create PlayerConnection on retry")
          }
      }
    }
  }

  override fun onStart() {
    super.onStart()
    requestNotificationPermissionIfNeeded()

    val bindRunnable = Runnable {
      if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return@Runnable
      val serviceIntent = Intent(this, MusicService::class.java)
      runCatching { startService(serviceIntent) }
        .onFailure { Timber.e(it, "Failed to pre-start MusicService for warmup") }

      if (!isMusicServiceBound) {
        bindService(serviceIntent, serviceConnection, BIND_AUTO_CREATE)
        isMusicServiceBound = true
      }
      MusicService.showAppActiveNotification(this)
    }
    pendingBindRunnable = bindRunnable
    window.decorView.post(bindRunnable)
  }

  private fun requestNotificationPermissionIfNeeded() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val granted =
      ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    if (!granted) {
      ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1000)
    }
  }

  override fun onResume() {
    super.onResume()
    if (isMusicServiceBound) {
      MusicService.showAppActiveNotification(this)
    }
  }

  override fun onStop() {
    pendingBindRunnable?.let { window.decorView.removeCallbacks(it) }
    pendingBindRunnable = null
    if (isMusicServiceBound) {
      runCatching { unbindService(serviceConnection) }
      isMusicServiceBound = false
    }
    super.onStop()
  }

  override fun onDestroy() {
    super.onDestroy()
    val wasPlaying = playerConnection?.isPlaying?.value == true
    listenTogetherManager.setPlayerConnection(null)
    playerConnection?.dispose()
    if (isFinishing) {
      MusicService.dismissAppActiveNotification(this)
    }
    if (dataStore.get(StopMusicOnTaskClearKey, false) && wasPlaying && isFinishing) {
      stopService(Intent(this, MusicService::class.java))
      playerConnection = null
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    if (::navController.isInitialized) {
      dispatchNavigationIntent(intent, navController)
    } else {
      pendingIntent = intent
    }
  }

  override fun startForegroundService(service: Intent): android.content.ComponentName? =
    try {
      super.startForegroundService(service)
    } catch (e: Exception) {
      if (
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
          e is android.app.ForegroundServiceStartNotAllowedException
      ) {
        Timber.e(e, "Suppressed ForegroundServiceStartNotAllowedException in MainActivity")
        null
      } else {
        throw e
      }
    }

  @SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
  @OptIn(ExperimentalMaterial3Api::class)
  override fun onCreate(savedInstanceState: Bundle?) {
    configureSplashScreen()
    super.onCreate(savedInstanceState)

    syncThemeSplashIcon()
    window.decorView.layoutDirection = View.LAYOUT_DIRECTION_LTR
    WindowCompat.setDecorFitsSystemWindows(window, false)
    listenTogetherManager.initialize()
    applyConfiguredLocale()
    clearPendingExportStateIfNeeded()
    observeSecurityFlag()
    observeAiRecommendationsSchedule()

    setContent {
      SonanceApp(
        playerConnection = playerConnection,
        database = database,
        downloadUtil = downloadUtil,
        syncUtils = syncUtils,
      )
    }
  }

  private fun configureSplashScreen() {
    val splash = installSplashScreen()
    val processStartUptime = Process.getStartUptimeMillis()
    val activityStartUptime = SystemClock.uptimeMillis()
    val isColdStart = (activityStartUptime - processStartUptime) < 2500L
    val splashTargetUptime =
      if (isColdStart) processStartUptime + MIN_SPLASH_MS else activityStartUptime + MIN_SPLASH_MS
    splash.setKeepOnScreenCondition { SystemClock.uptimeMillis() < splashTargetUptime }
  }

  private fun syncThemeSplashIcon() {
    lifecycleScope.launch {
      val storedIcon =
        dataStore.data
          .map { prefs ->
            val themeId = SonanceThemeId.fromString(prefs[SonanceThemeKey])
            IconUtils.iconForTheme(themeId)
          }
          .first()
      IconUtils.syncSplashTheme(this@MainActivity, storedIcon)
    }
  }

  private fun applyConfiguredLocale() {
    val appLang = dataStore[AppLanguageKey]
    val locale =
      appLang?.takeUnless { it == SYSTEM_DEFAULT }?.let(Locale::forLanguageTag)
        ?: Locale.getDefault()
    setAppLocale(this, locale)
    runCatching {
      if (appLang != null && appLang != SYSTEM_DEFAULT) {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(appLang))
      }
    }
  }

  private fun clearPendingExportStateIfNeeded() {
    val marker = File(filesDir, "clear_export_state")
    if (!marker.exists()) return
    lifecycleScope.launch {
      dataStore.edit { preferences ->
        preferences.remove(ExportingSongIdsKey)
        preferences.remove(ExportedSongIdsKey)
        preferences.remove(ExportProgressKey)
      }
      marker.delete()
    }
  }

  private fun observeSecurityFlag() {
    lifecycleScope.launch {
      dataStore.data
        .map { prefs -> runCatching { prefs[DisableScreenshotKey] }.getOrNull() ?: false }
        .distinctUntilChanged()
        .collectLatest { disableScreenshots ->
          if (disableScreenshots) {
            window.setFlags(
              WindowManager.LayoutParams.FLAG_SECURE,
              WindowManager.LayoutParams.FLAG_SECURE,
            )
          } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
          }
        }
    }
  }

  private fun observeAiRecommendationsSchedule() {
    lifecycleScope.launch {
      val aiRecommendationsEnabled =
        dataStore.data.map { it[AiRecommendationsKey] ?: false }.first()
      if (aiRecommendationsEnabled) {
        val lastUpdate = dataStore.data.map { it[LastAiRecommendationUpdateDayKey] ?: 0L }.first()
        val currentDay = System.currentTimeMillis() / (1000 * 60 * 60 * 24)
        if (lastUpdate != currentDay) {
          dataStore.edit { it[LastAiRecommendationUpdateDayKey] = currentDay }
          AiRecommendationHelper.generateRecommendations(this@MainActivity)
        }
      }

      dataStore.data
        .map { prefs -> runCatching { prefs[AiRecommendationsKey] }.getOrNull() ?: false }
        .distinctUntilChanged()
        .collectLatest { enabled ->
          runCatching {
            val workManager = WorkManager.getInstance(this@MainActivity)
            if (enabled) {
              val request =
                PeriodicWorkRequestBuilder<AiRecommendationWorker>(1, TimeUnit.DAYS)
                  .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                  )
                  .build()
              workManager.enqueueUniquePeriodicWork(
                "AiRecommendationWorker",
                ExistingPeriodicWorkPolicy.KEEP,
                request,
              )
            } else {
              workManager.cancelUniqueWork("AiRecommendationWorker")
            }
          }
            .onFailure { Timber.e(it, "Failed to update AiRecommendationWorker schedule") }
        }
    }
  }

  @SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
  @OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
  @Composable
  private fun SonanceApp(
    playerConnection: PlayerConnection?,
    database: MusicDatabase,
    downloadUtil: DownloadUtil,
    syncUtils: SyncUtils,
  ) {
    val context = LocalContext.current
    val enableDynamicTheme by rememberPreference(DynamicThemeKey, defaultValue = true)
    val enableHighRefreshRate by rememberPreference(EnableHighRefreshRateKey, defaultValue = true)
    val darkTheme by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.AUTO)
    val isSystemDark = isSystemInDarkTheme()
    val useDarkTheme =
      remember(darkTheme, isSystemDark) {
        if (darkTheme == DarkMode.AUTO) isSystemDark else darkTheme == DarkMode.ON
      }
    val pureBlackEnabled by rememberPreference(PureBlackKey, defaultValue = false)
    val sonanceThemeValue by
      rememberPreference(SonanceThemeKey, defaultValue = SonanceThemeId.OBSIDIAN.name)
    val pureBlack =
      remember(pureBlackEnabled, useDarkTheme, sonanceThemeValue) {
        pureBlackEnabled && useDarkTheme && sonanceThemeValue == SonanceThemeId.OBSIDIAN.name
      }
    val isMonochrome by rememberPreference(IsMonochromeThemeKey, defaultValue = false)
    val (selectedThemeColorInt) =
      rememberPreference(SelectedThemeColorKey, defaultValue = DefaultThemeColor.toArgb())
    val selectedThemeColor = Color(selectedThemeColorInt)

    var showUpdateDialog by remember { mutableStateOf(false) }
    var availableUpdateVersion by remember { mutableStateOf("") }
    var availableUpdateSize by remember { mutableStateOf("") }
    var availableUpdateApkUrl by remember { mutableStateOf<String?>(null) }
    var availableUpdateChangelog by remember { mutableStateOf<List<ChangelogSection>>(emptyList()) }
    var availableUpdateDescription by remember { mutableStateOf<String?>(null) }
    var whatsNewInfo by remember { mutableStateOf<WhatsNewInfo?>(null) }

    LaunchedEffect(Unit) {
      val currentVersion = BuildConfig.VERSION_NAME
      val seenKey = "$currentVersion+${BuildConfig.VERSION_CODE}"
      val lastSeenVersion = getLastSeenChangelogVersion(context)
      val isSameMajorRelease =
        lastSeenVersion == currentVersion || lastSeenVersion.startsWith("$currentVersion+")
      if (lastSeenVersion.isEmpty() || !isSameMajorRelease) {
        context.dataStore.edit { preferences ->
          preferences[ForceOpusKey] = true
          preferences[EnableCronetKey] = true
        }
      }
      if (lastSeenVersion != seenKey) {
        whatsNewInfo =
          fetchChangelogForVersion(
            context = context,
            currentVersion = currentVersion,
            preferPatch = isSameMajorRelease,
          )
      }
    }

    /* Dinonaktifkan sementara untuk build experimental agar tidak memunculkan notif update dari web
    LaunchedEffect(Unit) {
      if (!getAutoUpdateCheckSetting(context)) return@LaunchedEffect
      delay(2000L)
      checkForUpdate(
        context = context,
        onSuccess = { latestVersion, isAvailable, changelog, size, _, description, _, apkUrl ->
          saveUpdateAvailableState(context, isAvailable)
          if (isAvailable) {
            availableUpdateVersion = latestVersion
            availableUpdateSize = size
            availableUpdateApkUrl = apkUrl
            availableUpdateChangelog = changelog
            availableUpdateDescription = description
            showUpdateDialog = true
            if (getUpdateNotificationsSetting(context)) {
              UpdateNotificationHelper.showUpdateNotification(context, latestVersion)
            }
          }
        },
        onError = { Timber.tag("UpdateCheck").e("Startup check failed") },
      )
    }
    */

    LaunchedEffect(enableHighRefreshRate) { applyDisplayRefreshRate(enableHighRefreshRate) }
    LaunchedEffect(useDarkTheme) { setSystemBarAppearance(useDarkTheme) }

    val themeColor =
      rememberDynamicThemeColor(
        playerConnection = playerConnection,
        enableDynamicTheme = enableDynamicTheme,
        selectedThemeColor = selectedThemeColor,
      )

    val navController = rememberNavController()
    this@MainActivity.navController = navController

    SonanceTheme(
      darkTheme = useDarkTheme,
      pureBlack = pureBlack,
      isMonochrome = isMonochrome,
      themeColor = themeColor,
    ) {
      StartupUpdateDialogs(
        showUpdateDialog = showUpdateDialog,
        availableUpdateVersion = availableUpdateVersion,
        availableUpdateChangelog = availableUpdateChangelog,
        availableUpdateDescription = availableUpdateDescription,
        whatsNewInfo = whatsNewInfo,
        onDismissUpdate = { showUpdateDialog = false },
        onNavigateUpdate = {
          showUpdateDialog = false
          val apkUrl = availableUpdateApkUrl
          if (!apkUrl.isNullOrBlank()) {
            enqueueUpdateDownload(context, apkUrl, availableUpdateVersion, availableUpdateSize)
          }
          navController.navigate("settings/about")
        },
        onDismissWhatsNew = {
          saveLastSeenChangelogVersion(
            context,
            "${BuildConfig.VERSION_NAME}+${BuildConfig.VERSION_CODE}",
          )
          whatsNewInfo = null
        },
      )

      SonanceShell(
        navController = navController,
        playerConnection = playerConnection,
        database = database,
        downloadUtil = downloadUtil,
        syncUtils = syncUtils,
        pureBlack = pureBlack,
      )
    }
  }

  private fun applyDisplayRefreshRate(enableHighRefreshRate: Boolean) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val layoutParams = window.attributes
      if (enableHighRefreshRate) {
        layoutParams.preferredDisplayModeId = 0
      } else {
        val modes = window.windowManager.defaultDisplay.supportedModes
        val mode60 =
          modes.firstOrNull { kotlin.math.abs(it.refreshRate - 60f) < 1f }
            ?: modes.minByOrNull { kotlin.math.abs(it.refreshRate - 60f) }
        if (mode60 != null) {
          layoutParams.preferredDisplayModeId = mode60.modeId
        }
      }
      window.attributes = layoutParams
    } else {
      val params = window.attributes
      params.preferredRefreshRate = if (enableHighRefreshRate) 0f else 60f
      window.attributes = params
    }
  }

  @Composable
  private fun rememberDynamicThemeColor(
    playerConnection: PlayerConnection?,
    enableDynamicTheme: Boolean,
    selectedThemeColor: Color,
  ): Color {
    var themeColor by
      rememberSaveable(stateSaver = ColorSaver) { mutableStateOf(selectedThemeColor) }

    LaunchedEffect(selectedThemeColor) {
      if (!enableDynamicTheme) {
        themeColor = selectedThemeColor
      }
    }

    LaunchedEffect(playerConnection, enableDynamicTheme, selectedThemeColor) {
      if (!enableDynamicTheme || playerConnection == null) {
        themeColor = selectedThemeColor
        return@LaunchedEffect
      }

      playerConnection.service.currentMediaMetadata.collectLatest { song ->
        val thumbnailUrl = song?.thumbnailUrl
        if (thumbnailUrl == null) {
          themeColor = selectedThemeColor
          return@collectLatest
        }
        themeColor =
          withContext(Dispatchers.IO) {
            runCatching {
                val result =
                  imageLoader.execute(
                    ImageRequest.Builder(this@MainActivity)
                      .data(thumbnailUrl)
                      .allowHardware(false)
                      .memoryCachePolicy(CachePolicy.ENABLED)
                      .diskCachePolicy(CachePolicy.ENABLED)
                      .networkCachePolicy(CachePolicy.ENABLED)
                      .crossfade(false)
                      .build()
                  )
                result.image?.toBitmap()?.extractThemeColor() ?: selectedThemeColor
              }
              .getOrDefault(selectedThemeColor)
          }
      }
    }

    return themeColor
  }

  @OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
  @Composable
  private fun SonanceShell(
    navController: NavHostController,
    playerConnection: PlayerConnection?,
    database: MusicDatabase,
    downloadUtil: DownloadUtil,
    syncUtils: SyncUtils,
    pureBlack: Boolean,
  ) {
    val context = LocalContext.current
    val hapticHelper = rememberHapticHelper()
    val morphCoordinator = remember { PlayerMorphCoordinator() }
    val reducedMotion = rememberStageReducedMotion()
    var rootWidthPx by remember { mutableFloatStateOf(0f) }
    var rootHeightPx by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(
      modifier =
        Modifier.fillMaxSize()
          .onGloballyPositioned { coords -> morphCoordinator.rootOriginInWindow = coords.positionInWindow() }
          .onSizeChanged { size ->
            rootWidthPx = size.width.toFloat()
            rootHeightPx = size.height.toFloat()
          }
          .background(if (pureBlack) Color.Black else MaterialTheme.colorScheme.surface)
          .pointerInput(hapticHelper) {
            if (!hapticHelper.masterEnabled || !hapticHelper.clickEnabled) return@pointerInput
            awaitPointerEventScope {
              while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.any { it.changedToDown() }) {
                  hapticHelper.performHaptic(HapticType.CLICK)
                }
              }
            }
          }
    ) {
      val density = LocalDensity.current
      val configuration = LocalWindowInfo.current
      val cutoutInsets = WindowInsets.displayCutout
      val windowsInsets = WindowInsets.systemBars
      val bottomInset = with(density) { windowsInsets.getBottom(density).toDp() }
      val bottomInsetDp = windowsInsets.asPaddingValues().calculateBottomPadding()

      val blockedArtists by
        dataStore.data
          .map { it[BlockedArtistsKey] ?: emptySet() }
          .collectAsState(initial = emptySet())
      LaunchedEffect(blockedArtists) { YouTube.blockedArtists = blockedArtists }

      val homeViewModel: HomeViewModel = hiltViewModel()
      val accountImageUrl by homeViewModel.accountImageUrl.collectAsState()
      val navBackStackEntry by navController.currentBackStackEntryAsState()
      val onRailSearchLongClick: () -> Unit = remember(navController) { {} }
      val (previousTab, setPreviousTab) = rememberSaveable { mutableStateOf("home") }
      val (listenTogetherInTopBar) =
        rememberPreference(ListenTogetherInTopBarKey, defaultValue = true)
      val navigationItems =
        remember(listenTogetherInTopBar) {
          if (listenTogetherInTopBar) Screens.MainScreens.filter { it != Screens.ListenTogether }
          else Screens.MainScreens
        }
      val (useNewMiniPlayerDesign) =
        rememberPreference(UseNewMiniPlayerDesignKey, defaultValue = true)
      val (cropAlbumArt) = rememberPreference(CropAlbumArtKey, defaultValue = true)
      val defaultOpenTab = remember {
        dataStore[DefaultOpenTabKey].toEnum(defaultValue = NavigationTab.HOME)
      }
      val tabOpenedFromShortcut = remember {
        when (intent?.action) {
          ACTION_SEARCH -> NavigationTab.LIBRARY
          ACTION_LIBRARY -> NavigationTab.SEARCH
          else -> null
        }
      }
      val topLevelScreens = remember {
        listOf(Screens.Home.route, Screens.Library.route, Screens.ListenTogether.route, "settings")
      }
      val currentRoute by remember { derivedStateOf { navBackStackEntry?.destination?.route } }
      val inSearchScreen by remember {
        derivedStateOf { currentRoute?.startsWith("search/") == true }
      }
      val navigationItemRoutes =
        remember(navigationItems) { navigationItems.map { it.route }.toSet() }
      val shouldShowNavigationBar =
        remember(currentRoute, navigationItemRoutes) {
          isNavigationBarVisible(currentRoute, navigationItemRoutes)
        }
      val isLandscape = configuration.containerDpSize.width > configuration.containerDpSize.height
      val showRail =
        isLandscape &&
          !inSearchScreen &&
          currentRoute != "ambient_mode" &&
          currentRoute != "wrapped" &&
          currentRoute != "podcast_video"
      val navPadding =
        if (shouldShowNavigationBar && !showRail) {
          NavigationBarHeight + FloatingToolbarBottomPadding
        } else {
          0.dp
        }
      val navigationBarHeight by
        animateDpAsState(
          targetValue = if (shouldShowNavigationBar && !showRail) NavigationBarHeight else 0.dp,
          animationSpec = NavigationBarAnimationSpec,
          label = "navBarHeight",
        )
      val useUnifiedFloatingDock = !showRail && shouldShowNavigationBar
      val floatingNavBarScrollConnection = rememberFloatingTabBarScrollConnection()
      val playerBottomSheetState =
        rememberBottomSheetState(
          dismissedBound = 0.dp,
          collapsedBound =
            if (useUnifiedFloatingDock || !shouldShowBottomPlayer(currentRoute)) {
              0.dp
            } else {
              bottomInset +
                (if (useNewMiniPlayerDesign) MiniPlayerBottomSpacing else 0.dp) +
                MiniPlayerHeight
            },
          expandedBound = maxHeight,
        )
      morphCoordinator.sheetProgress = playerBottomSheetState.progress
      morphCoordinator.isScrollCondensed = floatingNavBarScrollConnection.isInline
      morphCoordinator.isActivelyScrolling = floatingNavBarScrollConnection.isScrollingNow
      morphCoordinator.scrollVelocityImpulse = floatingNavBarScrollConnection.velocityImpulse

      val imeVisible = WindowInsets.ime.getBottom(density) > 0
      val menuVisible = LocalMenuState.current.isVisible
      val pageSheetVisible = LocalBottomSheetPageState.current.isVisible
      LaunchedEffect(imeVisible, playerBottomSheetState.progress > 0.05f, menuVisible, pageSheetVisible) {
        floatingNavBarScrollConnection.updateArbitration(
          imeVisible = imeVisible,
          overlayBlocking = playerBottomSheetState.progress > 0.05f || menuVisible || pageSheetVisible,
        )
      }

      var expandQueueRequested by remember { mutableStateOf(false) }
      var showPlayerMenuRequested by remember { mutableStateOf(false) }
      var showAudioDeviceBottomSheet by remember { mutableStateOf(false) }
      var showLyricsRequested by remember { mutableStateOf(false) }
      var miniPlayerBoundsPx by remember { mutableStateOf(Rect.Zero) }
      var navBarBoundsPx by remember { mutableStateOf(Rect.Zero) }
      var miniPlayerDismissSignal by remember { mutableIntStateOf(0) }
      var isQueueExpanded by remember { mutableStateOf(false) }
      var kamarKucingSignal by remember { mutableIntStateOf(0) }
      var kamarKucingHouseSignal by remember { mutableIntStateOf(0) }
      var kamarKucingAccSignal by remember { mutableIntStateOf(0) }
      var activeMiawMilestone by remember { mutableStateOf<MiawMilestoneEvent?>(null) }
      var miawMilestoneSeq by remember { mutableIntStateOf(0) }
      val deskBuddyUiState by deskBuddyController.uiState.collectAsState()

      val handleWidgetAction: (Intent) -> Unit = remember {
        { targetIntent ->
          when (targetIntent.action) {
            ACTION_NOW_PLAYING -> playerBottomSheetState.expandSoft()
            ACTION_QUEUE -> {
              playerBottomSheetState.expandSoft()
              expandQueueRequested = true
            }
            ACTION_SONG_OPTIONS -> {
              playerBottomSheetState.expandSoft()
              showPlayerMenuRequested = true
            }
            ACTION_OUTPUT_SWITCHER ->
              openMediaOutputPanelOrFallback { showAudioDeviceBottomSheet = true }
            ACTION_LYRICS -> {
              playerBottomSheetState.expandSoft()
              showLyricsRequested = true
            }
          }
        }
      }

      val onShuffleClick: (() -> Unit)? =
        remember(playerConnection, playerBottomSheetState) {
          playerConnection?.let { connection ->
            {
              if (playerBottomSheetState.isExpanded) playerBottomSheetState.collapseSoft()
              connection.player.shuffleModeEnabled = !connection.player.shuffleModeEnabled
            }
          }
        }
      val shuffleEnabled by
        playerConnection?.shuffleModeEnabled?.collectAsState() ?: remember { mutableStateOf(false) }
      val onMusicRecognitionClick: () -> Unit =
        remember(navController, playerBottomSheetState) {
          {
            if (playerBottomSheetState.isExpanded) playerBottomSheetState.collapseSoft()
            navController.navigate("recognition") { launchSingleTop = true }
          }
        }
      val mediaMetadata by
        playerConnection?.mediaMetadata?.collectAsState() ?: remember { mutableStateOf(null) }
      val isEffectivelyPlaying by
        playerConnection?.isEffectivelyPlaying?.collectAsState() ?: remember { mutableStateOf(false) }
      val shouldTickMiniVinyl =
        isEffectivelyPlaying &&
          !reducedMotion &&
          mediaMetadata != null &&
          playerBottomSheetState.progress < 0.99f
      LaunchedEffect(shouldTickMiniVinyl, mediaMetadata?.id) {
        if (!shouldTickMiniVinyl) return@LaunchedEffect
        var lastFrameMs = 0L
        while (isActive) {
          withFrameMillis { ms ->
            if (lastFrameMs != 0L) {
              val dt = (ms - lastFrameMs).coerceIn(0L, 64L)
              val speedDegPerMs =
                0.048f +
                  (if (morphCoordinator.isActivelyScrolling) {
                    0.14f * morphCoordinator.scrollVelocityImpulse
                  } else 0f)
              morphCoordinator.vinylAngleDeg =
                (morphCoordinator.vinylAngleDeg + dt * speedDegPerMs) % 360f
            }
            lastFrameMs = ms
          }
        }
      }
      val hasDockedPlayerAccessory =
        useUnifiedFloatingDock && mediaMetadata != null
      morphCoordinator.hasExpandedDockAccessory =
        hasDockedPlayerAccessory &&
          shouldShowBottomPlayer(currentRoute) &&
          !floatingNavBarScrollConnection.isInline
      val playerAwareWindowInsets =
        remember(
          bottomInset,
          shouldShowNavigationBar,
          playerBottomSheetState.isDismissed,
          showRail,
        ) {
          var bottom = bottomInset
          if (shouldShowNavigationBar && !showRail) {
            bottom += NavigationBarHeight
          } else if (!playerBottomSheetState.isDismissed) {
            bottom += MiniPlayerHeight
          }
          windowsInsets
            .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
            .add(WindowInsets(top = AppBarHeight, bottom = bottom))
        }
      val topAppBarScrollBehavior =
        appBarScrollBehavior(
          canScroll = {
            !inSearchScreen &&
              (playerBottomSheetState.isCollapsed || playerBottomSheetState.isDismissed)
          }
        )

      LaunchedEffect(navBackStackEntry) {
        if (navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route }) {
          if (navigationItems.fastAny { it.route == previousTab }) {
            topAppBarScrollBehavior.state.resetHeightOffset()
          }
        }
        topAppBarScrollBehavior.state.resetHeightOffset()
        navController.currentBackStackEntry?.destination?.route?.let { setPreviousTab(it) }
      }

      LaunchedEffect(mediaMetadata, playerBottomSheetState, currentRoute) {
        if (mediaMetadata == null) {
          if (!playerBottomSheetState.isDismissed) playerBottomSheetState.dismiss()
        } else if (
          currentRoute != "wrapped" &&
            playerBottomSheetState.isDismissed &&
            playerBottomSheetState.collapsedBound > 0.dp
        ) {
          playerBottomSheetState.collapseSoft()
        }
      }

      var shouldShowTopBar by rememberSaveable { mutableStateOf(false) }
      LaunchedEffect(navBackStackEntry, listenTogetherInTopBar) {
        val route = navBackStackEntry?.destination?.route
        val isListenTogetherScreen =
          route == Screens.ListenTogether.route || route == "listen_together_from_topbar"
        shouldShowTopBar =
          route in topLevelScreens &&
            route != Screens.Home.route &&
            route != Screens.Library.route &&
            route != Screens.Search.route &&
            route != "settings" &&
            !(isListenTogetherScreen && listenTogetherInTopBar)
      }

      val coroutineScope = rememberCoroutineScope()
      var sharedSong: SongItem? by remember { mutableStateOf(null) }
      val snackbarHostState = remember { SnackbarHostState() }
      var showSettingDialoge by remember { mutableStateOf(false) }
      var showWelcomeDialog by remember { mutableStateOf(false) }

      LaunchedEffect(Unit) {
        val lastOpened = context.dataStore.data.first()[LastOpenedVersionCodeKey] ?: -1
        if (lastOpened < BuildConfig.VERSION_CODE) {
          showWelcomeDialog = true
        }
      }

      LaunchedEffect(Unit) {
        val activeIntent = pendingIntent ?: intent
        if (activeIntent != null) handleWidgetAction(activeIntent)
        val pending = pendingIntent
        if (pending != null) {
          dispatchNavigationIntent(pending, navController)
          pendingIntent = null
        } else if (intent != null) {
          dispatchNavigationIntent(intent, navController)
        }
      }

      DisposableEffect(Unit) {
        val listener =
          Consumer<Intent> { newIntent ->
            handleWidgetAction(newIntent)
            dispatchNavigationIntent(newIntent, navController)
          }
        addOnNewIntentListener(listener)
        onDispose { removeOnNewIntentListener(listener) }
      }

      val currentTitle =
        when (navBackStackEntry?.destination?.route) {
          Screens.Home.route -> stringResource(R.string.app_name)
          Screens.Search.route -> stringResource(R.string.search)
          Screens.Library.route -> stringResource(R.string.filter_library)
          Screens.ListenTogether.route -> stringResource(R.string.together)
          Screens.Settings.route -> stringResource(R.string.settings)
          else -> ""
        }

      val pauseListenHistory by rememberPreference(PauseListenHistoryKey, defaultValue = false)
      val eventCount by database.eventCount().collectAsState(initial = 0)
      val showHistoryButton =
        remember(pauseListenHistory, eventCount) { !(pauseListenHistory && eventCount == 0) }
      val baseBg = if (pureBlack) Color.Black else MaterialTheme.colorScheme.surfaceContainer
      val screenCanvasColor = SonanceStageTokens.colors.canvas
      val glassEffectConfig = rememberGlassEffectConfig()
      val appBackdrop = rememberLayerBackdrop {
        drawRect(baseBg)
        drawContent()
      }
      val screenBackdrop = rememberLayerBackdrop {
        drawRect(screenCanvasColor)
        drawContent()
      }
      val staticGlassNeeded =
        isGlassSupported() &&
          glassEffectConfig.globalEnabled &&
          (glassEffectConfig.cardsEnabled || glassEffectConfig.controlsEnabled) &&
          rootWidthPx > 0f &&
          rootHeightPx > 0f
      val rootPalette = LocalSonancePalette.current
      var staticScreenGlass by remember { mutableStateOf<StaticGlassBackdrop?>(null) }
      LaunchedEffect(
        staticGlassNeeded,
        rootPalette.themeId,
        rootPalette.background,
        rootPalette.accent,
        rootPalette.isDark,
        density.density,
        rootWidthPx.toInt(),
        rootHeightPx.toInt(),
        glassEffectConfig.blurRadius,
        glassEffectConfig.vibrancy,
      ) {
        staticScreenGlass =
          if (!staticGlassNeeded) {
            null
          } else {
            buildStaticScreenGlassBackdrop(
              themeId = rootPalette.themeId,
              bgColor = rootPalette.background,
              strokeColor = rootPalette.accent,
              isDark = rootPalette.isDark,
              density = density.density,
              widthPx = rootWidthPx.toInt(),
              heightPx = rootHeightPx.toInt(),
              blurRadiusDp = glassEffectConfig.blurRadius,
              vibrancy = glassEffectConfig.vibrancy,
            )
          }
      }
      val ringtoneViewModel: RingtoneViewModel = viewModel()
      val ringtoneUiState by ringtoneViewModel.uiState.collectAsState()
      val customHapticFeedback = rememberCustomHapticFeedback(hapticHelper)
      val expandPlayer =
        remember(playerBottomSheetState) { { playerBottomSheetState.expandSoft() } }
      val openKamarKucing =
        remember {
          {
            deskBuddyController.reportUserActivity()
            kamarKucingSignal += 1
          }
        }
      val openKamarKucingHouse =
        remember {
          {
            deskBuddyController.reportUserActivity()
            kamarKucingHouseSignal += 1
          }
        }
      val openKamarKucingAcc =
        remember {
          {
            deskBuddyController.reportUserActivity()
            kamarKucingAccSignal += 1
          }
        }
      var buddyProgressionSeeded by remember { mutableStateOf(false) }
      var lastNotifiedBuddyLevel by remember { mutableIntStateOf(deskBuddyUiState.level) }
      var lastNotifiedBuddyHouses by remember { mutableStateOf(deskBuddyUiState.unlockedHouseStyles) }
      var lastNotifiedBuddyAccs by remember { mutableStateOf(deskBuddyUiState.unlockedAccessories) }
      LaunchedEffect(
        deskBuddyUiState.hasLoadedFromDisk,
        deskBuddyUiState.level,
        deskBuddyUiState.unlockedHouseStyles,
        deskBuddyUiState.unlockedAccessories,
      ) {
        if (!deskBuddyUiState.hasLoadedFromDisk) return@LaunchedEffect
        if (!buddyProgressionSeeded) {
          buddyProgressionSeeded = true
          lastNotifiedBuddyLevel = deskBuddyUiState.level
          lastNotifiedBuddyHouses = deskBuddyUiState.unlockedHouseStyles
          lastNotifiedBuddyAccs = deskBuddyUiState.unlockedAccessories
          return@LaunchedEffect
        }
        val previousLevel = lastNotifiedBuddyLevel
        val newHouses = deskBuddyUiState.unlockedHouseStyles - lastNotifiedBuddyHouses
        val newAccs = deskBuddyUiState.unlockedAccessories - lastNotifiedBuddyAccs
        val leveledUp = deskBuddyUiState.level > previousLevel
        lastNotifiedBuddyLevel = deskBuddyUiState.level
        lastNotifiedBuddyHouses = deskBuddyUiState.unlockedHouseStyles
        lastNotifiedBuddyAccs = deskBuddyUiState.unlockedAccessories

        if (newHouses.isNotEmpty() || newAccs.isNotEmpty() || leveledUp) {
          val catName =
            deskBuddyUiState.state.resolvedCatName(
              context.getString(R.string.desk_buddy_default_cat_name)
            )
          miawMilestoneSeq += 1
          activeMiawMilestone =
            MiawMilestoneEvent(
              id = miawMilestoneSeq.toLong(),
              catName = catName,
              previousLevel = previousLevel,
              newLevel = deskBuddyUiState.level,
              unlockedHouse = newHouses.lastOrNull(),
              unlockedAccessory = newAccs.lastOrNull(),
              nextXpTarget = deskBuddyUiState.currentLevelXpTarget,
            )
        }
      }
      val isMiniPlayerInline = useUnifiedFloatingDock && floatingNavBarScrollConnection.isInline
      val isBottomDockVisible =
        shouldShowBottomPlayer(currentRoute) && !showRail && shouldShowNavigationBar
      LaunchedEffect(mediaMetadata == null, isBottomDockVisible) {
        if (mediaMetadata == null || !isBottomDockVisible) {
          miniPlayerBoundsPx = Rect.Zero
        }
        if (!isBottomDockVisible) {
          navBarBoundsPx = Rect.Zero
        }
      }
      val statusBarTopPx = with(density) { windowsInsets.getTop(density).toFloat() }
      val hasSideProp = deskBuddyUiState.resolvedProps.hasSideProp
      val catScale = deskBuddyUiState.state.sizePreset.scale
      val catSizePx = with(density) { (56.dp * catScale).toPx() }
      val catWidthPx = with(density) { ((if (hasSideProp) 74.dp else 56.dp) * catScale).toPx() }
      val pawOverlapPx = with(density) { (5.dp * catScale).toPx() }
      val isPlayerExpanded = playerBottomSheetState.progress >= 0.85f
      val topSafePx =
        statusBarTopPx + with(density) { (if (isPlayerExpanded) 76.dp else 16.dp).toPx() }
      val bottomSafePx =
        with(density) {
          when {
            isPlayerExpanded -> (bottomInset + 236.dp).toPx()
            mediaMetadata != null &&
              shouldShowBottomPlayer(currentRoute) &&
              miniPlayerBoundsPx != Rect.Zero -> {
              val miniPlayerClearancePx = rootHeightPx - miniPlayerBoundsPx.top - pawOverlapPx
              maxOf((bottomInset + 24.dp).toPx(), miniPlayerClearancePx)
            }
            isBottomDockVisible && navBarBoundsPx != Rect.Zero -> {
              val navBarClearancePx = rootHeightPx - navBarBoundsPx.top - pawOverlapPx
              maxOf((bottomInset + 24.dp).toPx(), navBarClearancePx)
            }
            useUnifiedFloatingDock -> (bottomInset + 72.dp).toPx()
            else -> (bottomInset + 24.dp).toPx()
          }
        }
      val leftSafePx =
        with(density) {
          if (showRail && playerBottomSheetState.progress < 0.02f) 88.dp.toPx() else 0f
        }
      val isPopoverSuppressed =
        isDeskBuddyHardSuppressed(
          currentRoute = currentRoute,
          imeVisible = false,
          menuVisible = menuVisible,
          pageSheetVisible = pageSheetVisible,
          queueExpanded = isQueueExpanded,
        )
      val deskBuddyPlacement =
        resolveDeskBuddyPlacement(
          isBuddyVisible = deskBuddyUiState.state.isVisible,
          roamMode = deskBuddyUiState.state.roamMode,
          currentRoute = currentRoute,
          imeVisible = imeVisible,
          menuVisible = menuVisible,
          pageSheetVisible = pageSheetVisible,
          hasMedia = mediaMetadata != null,
          isMiniPlayerInline = isMiniPlayerInline,
          playerProgress = playerBottomSheetState.progress,
          miniPlayerBoundsPx = miniPlayerBoundsPx,
          screenWidthPx = rootWidthPx,
          screenHeightPx = rootHeightPx,
          catSizePx = catSizePx,
          topSafePx = topSafePx,
          bottomSafePx = bottomSafePx,
          pawOverlapPx = pawOverlapPx,
          catWidthPx = catWidthPx,
          leftSafePx = leftSafePx,
          queueExpanded = isQueueExpanded,
          navBarBoundsPx = navBarBoundsPx,
        )

      CompositionLocalProvider(
        LocalHapticFeedback provides customHapticFeedback,
        LocalGlassEffectConfig provides glassEffectConfig,
        LocalAppBackdrop provides appBackdrop,
        LocalScreenBackdrop provides screenBackdrop,
        LocalStaticGlassBackdrop provides staticScreenGlass,
        LocalRingtoneViewModel provides ringtoneViewModel,
        LocalDatabase provides database,
        LocalContentColor provides
          if (pureBlack) Color.White else contentColorFor(MaterialTheme.colorScheme.surface),
        LocalPlayerConnection provides playerConnection,
        LocalPlayerAwareWindowInsets provides playerAwareWindowInsets,
        LocalDownloadUtil provides downloadUtil,
        LocalShimmerTheme provides getShimmerTheme(),
        LocalSyncUtils provides syncUtils,
        LocalListenTogetherManager provides listenTogetherManager,
        LocalExpandPlayer provides expandPlayer,
        LocalPlayerMorphCoordinator provides morphCoordinator,
        LocalOpenKamarKucing provides openKamarKucing,
        LocalOpenKamarKucingHouse provides openKamarKucingHouse,
        LocalDeskBuddyUiState provides deskBuddyUiState,
        LocalSetHouseCorner provides { deskBuddyController.setHouseCorner(it) },
      ) {
        val currentBackStack by navController.currentBackStack.collectAsState()
        val activeOwnerTab =
          remember(currentBackStack, navigationItems) {
            currentBackStack.asReversed().firstNotNullOfOrNull { entry ->
              navigationItems.firstOrNull { isScreenActive(it, entry.destination.route) }
            }
          }
        val navSelectedRoute = activeOwnerTab?.route ?: currentRoute
        val onTabClick =
          rememberTabClickHandler(
            navController = navController,
            navigationItems = navigationItems,
            coroutineScope = coroutineScope,
            topAppBarScrollBehavior = topAppBarScrollBehavior,
            playerBottomSheetState = playerBottomSheetState,
          )

        Scaffold(
          snackbarHost = { SnackbarHost(snackbarHostState) },
          topBar = {
            SonanceTopBar(
              visible = shouldShowTopBar,
              title = currentTitle,
              showHistoryButton = showHistoryButton,
              listenTogetherInTopBar = listenTogetherInTopBar,
              accountImageUrl = accountImageUrl,
              showRail = showRail,
              cutoutInsets = cutoutInsets,
              scrollBehavior = topAppBarScrollBehavior,
              onHistoryClick = { navController.navigate("history") },
              onStatsClick = { navController.navigate("stats") },
              onListenTogetherClick = { navController.navigate("listen_together_from_topbar") },
              onSettingsClick = { showSettingDialoge = true },
            )
          },
          bottomBar = {},
          modifier =
            Modifier.fillMaxSize()
              .nestedScroll(topAppBarScrollBehavior.nestedScrollConnection)
              .nestedScroll(floatingNavBarScrollConnection),
        ) {
          Row(Modifier.fillMaxSize()) {
            if (showRail && currentRoute != "update") {
              AppNavigationRail(
                navigationItems = navigationItems,
                currentRoute = navSelectedRoute,
                onItemClick = onTabClick,
                pureBlack = pureBlack,
                onSearchLongClick = onRailSearchLongClick,
                onMusicRecognitionClick = onMusicRecognitionClick,
                musicRecognitionContentDescription = stringResource(R.string.recognition),
                onShuffleClick = onShuffleClick,
                shuffleEnabled = shuffleEnabled,
                shuffleIconRes = R.drawable.shuffle,
                shuffleContentDescription = stringResource(R.string.shuffle),
                onAiHubClick = {
                  navController.navigate("settings/ai") { launchSingleTop = true }
                },
                aiHubIconRes = R.drawable.sparks,
                aiHubContentDescription = stringResource(R.string.ai_lyrics_translation),
              )
            }
            val navSquishTolerancePx = with(density) { 8.dp.toPx() }
        var isDockScrollSettling by remember { mutableStateOf(false) }
        val isDockScrollingNow = floatingNavBarScrollConnection.isScrollingNow
        LaunchedEffect(isDockScrollingNow) {
          if (isDockScrollingNow) {
            isDockScrollSettling = true
          } else if (isDockScrollSettling) {
            kotlinx.coroutines.delay(450L)
            isDockScrollSettling = false
          }
        }
        Box(Modifier.weight(1f)) {
              val captureAppBackdrop =
                isGlassSupported() &&
                  ((useUnifiedFloatingDock &&
                    glassEffectConfig.isEnabledFor(GlassComponent.NAV_BAR)) ||
                    (isBottomDockVisible &&
                      mediaMetadata != null &&
                      (glassEffectConfig.isEnabledFor(GlassComponent.MINI_PLAYER) ||
                        glassEffectConfig.isEnabledFor(GlassComponent.PLAYER))))
              SonanceNavHost(
                navController = navController,
                startDestination =
                  when (tabOpenedFromShortcut ?: defaultOpenTab) {
                    NavigationTab.HOME -> Screens.Home
                    NavigationTab.LIBRARY -> Screens.Library
                    else -> Screens.Home
                  }.route,
                navigationItems = navigationItems,
                appBackdrop = appBackdrop,
                captureAppBackdrop = captureAppBackdrop,
                topAppBarScrollBehavior = topAppBarScrollBehavior,
                snackbarHostState = snackbarHostState,
              )
            }
          }
        }

        if (shouldShowBottomPlayer(currentRoute)) {
          val navSquishTolerancePx = with(density) { 8.dp.toPx() }
        var isDockScrollSettling by remember { mutableStateOf(false) }
        val isDockScrollingNow = floatingNavBarScrollConnection.isScrollingNow
        LaunchedEffect(isDockScrollingNow) {
          if (isDockScrollingNow) {
            isDockScrollSettling = true
          } else if (isDockScrollSettling) {
            kotlinx.coroutines.delay(450L)
            isDockScrollSettling = false
          }
        }
        Box(modifier = Modifier.fillMaxSize().zIndex(1f)) {
            BottomSheetPlayer(
              state = playerBottomSheetState,
              navController = navController,
              pureBlack = pureBlack,
              expandQueueRequested = expandQueueRequested,
              onQueueExpanded = { expandQueueRequested = false },
              showPlayerMenuRequested = showPlayerMenuRequested,
              onPlayerMenuShown = { showPlayerMenuRequested = false },
              showLyricsRequested = showLyricsRequested,
              onLyricsShown = { showLyricsRequested = false },
              onExpandedMiniPlayerBoundsChanged = { miniPlayerBoundsPx = it },
              onQueueExpandedChanged = { isQueueExpanded = it },
            )
            PlayerMorphArtworkBridge(
              mediaMetadata = mediaMetadata,
              coordinator = morphCoordinator,
              containerWidthPx = rootWidthPx,
              containerHeightPx = rootHeightPx,
              cropAlbumArt = cropAlbumArt,
              reducedMotion = reducedMotion,
            )
          }
        }

        val navSquishTolerancePx = with(density) { 8.dp.toPx() }
        var isDockScrollSettling by remember { mutableStateOf(false) }
        val isDockScrollingNow = floatingNavBarScrollConnection.isScrollingNow
        LaunchedEffect(isDockScrollingNow) {
          if (isDockScrollingNow) {
            isDockScrollSettling = true
          } else if (isDockScrollSettling) {
            kotlinx.coroutines.delay(450L)
            isDockScrollSettling = false
          }
        }
        Box(
          modifier =
            Modifier.align(Alignment.BottomCenter)
              .fillMaxWidth()
              .zIndex(if (playerBottomSheetState.progress > 0.02f) 0f else 2f)
        ) {
          SonanceBottomBar(
            showRail = showRail,
            currentRoute = currentRoute,
            navSelectedRoute = navSelectedRoute,
            shouldShowNavigationBar = shouldShowNavigationBar,
            useNewMiniPlayerDesign = useNewMiniPlayerDesign,
            hasDockedPlayerAccessory = hasDockedPlayerAccessory,
            pureBlack = pureBlack,
            baseBg = baseBg,
            bottomInset = bottomInset,
            bottomInsetDp = bottomInsetDp,
            navigationBarHeight = navigationBarHeight,
            navigationItems = navigationItems,
            activeOwnerTab = activeOwnerTab,
            shuffleEnabled = shuffleEnabled,
            playerBottomSheetState = playerBottomSheetState,
            floatingNavBarScrollConnection = floatingNavBarScrollConnection,
            navController = navController,
            onTabClick = onTabClick,
            onShuffleClick = onShuffleClick,
            onMusicRecognitionClick = onMusicRecognitionClick,
            onRailSearchLongClick = onRailSearchLongClick,
            onExpandedMiniPlayerBoundsChanged = { miniPlayerBoundsPx = it },
            onNavBarBoundsChanged = { nextBounds ->
              val current = navBarBoundsPx
              val freezeForScroll =
                current != Rect.Zero &&
                  (floatingNavBarScrollConnection.isScrollingNow || isDockScrollSettling)
              val isMinorScrollSquish =
                current != Rect.Zero &&
                  nextBounds != Rect.Zero &&
                  kotlin.math.abs(nextBounds.center.x - current.center.x) <= navSquishTolerancePx &&
                  nextBounds.width <= current.width + navSquishTolerancePx &&
                  nextBounds.top > current.top + 1f &&
                  (nextBounds.top - current.top) <= navSquishTolerancePx
              if (!freezeForScroll && !isMinorScrollSquish) {
                navBarBoundsPx = nextBounds
              }
            },
            onDismissMiniPlayer =
              playerConnection?.let { connection ->
                {
                  miniPlayerDismissSignal += 1
                  connection.service.clearAutomix()
                  connection.player.stop()
                  connection.player.clearMediaItems()
                  connection.service.clearPersistedQueueFiles()
                }
              },
          )
        }

        DeskBuddyOverlay(
          controller = deskBuddyController,
          placement = deskBuddyPlacement,
          isHardSuppressed = isPopoverSuppressed,
          openKamarSignal = kamarKucingSignal,
          miniPlayerDismissSignal = miniPlayerDismissSignal,
          isImeVisible = imeVisible,
          onClearHiddenRequested = { deskBuddyController.setVisible(true) },
          modifier = Modifier.fillMaxSize().zIndex(3f),
          openKamarHouseSignal = kamarKucingHouseSignal,
          openKamarAccSignal = kamarKucingAccSignal,
        )

        MiawMilestoneBanner(
          event = activeMiawMilestone,
          uiState = deskBuddyUiState,
          onOpenRoom = { milestone ->
            activeMiawMilestone = null
            when {
              milestone.unlockedHouse != null -> openKamarKucingHouse()
              milestone.unlockedAccessory != null -> openKamarKucingAcc()
              else -> openKamarKucing()
            }
          },
          onDismiss = { activeMiawMilestone = null },
          modifier = Modifier.align(Alignment.TopCenter).zIndex(4f),
        )

        BottomSheetMenu(
          state = LocalMenuState.current,
          modifier = Modifier.align(Alignment.BottomCenter),
        )
        BottomSheetPage(
          state = LocalBottomSheetPageState.current,
          modifier = Modifier.align(Alignment.BottomCenter),
        )

        SonanceOverlayDialogs(
          navController = navController,
          playerConnection = playerConnection,
          homeViewModel = homeViewModel,
          showAudioDeviceBottomSheet = showAudioDeviceBottomSheet,
          onDismissAudioDeviceBottomSheet = { showAudioDeviceBottomSheet = false },
          sharedSong = sharedSong,
          onDismissSharedSong = { sharedSong = null },
          ringtoneUiState = ringtoneUiState,
          ringtoneViewModel = ringtoneViewModel,
          showSettingDialoge = showSettingDialoge,
          onDismissSettingDialoge = { showSettingDialoge = false },
          showWelcomeDialog = showWelcomeDialog,
          onDismissWelcomeDialog = {
            showWelcomeDialog = false
            coroutineScope.launch {
              context.dataStore.edit { it[LastOpenedVersionCodeKey] = BuildConfig.VERSION_CODE }
            }
          },
        )

        GoogleDriveGlobalSyncDialogs(coordinator = driveSyncCoordinator)
      }
    }
  }

  private fun dispatchNavigationIntent(intent: Intent, navController: NavHostController) {
    when (intent.action) {
      Intent.ACTION_VIEW,
      Intent.ACTION_SEND -> handleDeepLinkIntent(intent, navController)
      ACTION_RECOGNITION -> handleRecognitionIntent(intent, navController)
      MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH ->
        handleAssistantSearchIntent(intent, navController)
      else -> {
        if (intent.data != null || intent.hasExtra("navigate_to")) {
          handleDeepLinkIntent(intent, navController)
        }
      }
    }
  }

  private fun openMediaOutputPanelOrFallback(onFallback: () -> Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val launched = runCatching {
        val panelIntent =
          Intent(ACTION_MEDIA_OUTPUT).apply {
            putExtra(EXTRA_MEDIA_OUTPUT_PACKAGE_NAME, packageName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
          }
        if (packageManager.resolveActivity(panelIntent, 0) != null) {
          startActivity(panelIntent)
          true
        } else {
          false
        }
      }
        .getOrDefault(false)
      if (launched) return
    }
    onFallback()
  }

  private fun handleDeepLinkIntent(intent: Intent, navController: NavHostController) {
    val targetRoute = intent.getStringExtra("navigate_to")
    if (targetRoute == "settings/update" || targetRoute == "settings/about") {
      intent.removeExtra("navigate_to")
      navController.navigate("settings/about")
      return
    }

    val uri = resolveIntentUri(intent) ?: return
    if (driveSyncCoordinator.isDriveRedirectUri(uri)) {
      intent.data = null
      driveSyncCoordinator.handleOAuthRedirect(uri)
      return
    }
    val scheme = uri.scheme?.lowercase() ?: return
    if (scheme == "sonance" && uri.host?.equals("oauth-return", ignoreCase = true) == true) {
      intent.data = null
      return
    }
    val allowedSchemes =
      setOf("http", "https", "sonance", "echomusic", "vnd.youtube", "vnd.youtube.launch")
    if (scheme !in allowedSchemes) {
      Timber.tag("MainActivity").w("Blocked unsupported/unsafe deep link scheme: %s", scheme)
      return
    }

    intent.data = null
    intent.removeExtra(Intent.EXTRA_TEXT)

    if (
      (scheme == "sonance" || scheme == "echomusic") &&
        (uri.host?.equals("update", ignoreCase = true) == true ||
          uri.pathSegments.any { it.equals("update", ignoreCase = true) || it.equals("about", ignoreCase = true) })
    ) {
      navController.navigate("settings/about")
      return
    }

    val listenCode =
      uri.getQueryParameter("code")
        ?: uri.getQueryParameter("room")
        ?: uri.pathSegments.getOrNull(1)
    val isListenLink =
      uri.pathSegments.firstOrNull() == "listen" ||
        uri.host?.equals("listen", ignoreCase = true) == true
    if (!listenCode.isNullOrBlank() && isListenLink) {
      val username = dataStore.get(ListenTogetherUsernameKey, "").ifBlank { "Guest" }
      listenTogetherManager.joinRoom(listenCode, username)
      return
    }

    when (val path = uri.pathSegments.firstOrNull()) {
      "playlist" -> handlePlaylistDeepLink(uri, navController)
      "browse" ->
        uri.lastPathSegment?.let { browseId ->
          navController.navigate("album/${URLEncoder.encode(browseId, "UTF-8")}")
        }
      "channel",
      "c" ->
        uri.lastPathSegment?.let { artistId ->
          navController.navigate("artist/${URLEncoder.encode(artistId, "UTF-8")}")
        }
      "search" ->
        uri.getQueryParameter("q")?.let { query ->
          navController.navigate("search/${URLEncoder.encode(query, "UTF-8")}")
        }
      else -> {
        val videoId =
          when {
            path == "watch" -> uri.getQueryParameter("v")
            uri.host == "youtu.be" -> uri.pathSegments.firstOrNull()
            else -> null
          }
        val playlistId = uri.getQueryParameter("list")
        if (videoId != null) {
          launchYouTubeQueue(listOf(videoId), playlistId)
        } else if (playlistId != null) {
          launchYouTubeQueue(null, playlistId)
        }
      }
    }
  }

  private fun resolveIntentUri(intent: Intent): Uri? {
    intent.data?.let {
      return it
    }
    val extraText = intent.extras?.getString(Intent.EXTRA_TEXT) ?: return null
    return "(https?://[^\\s]+)".toRegex().find(extraText)?.value?.toUri()
  }

  private fun handlePlaylistDeepLink(uri: Uri, navController: NavHostController) {
    val playlistId = validOnlinePlaylistId(uri.getQueryParameter("list"))
    if (playlistId == null) {
      Toast.makeText(this, R.string.invalid_playlist_url, Toast.LENGTH_SHORT).show()
      return
    }
    if (playlistId.startsWith("OLAK5uy_")) {
      lifecycle.coroutineScope.launch(Dispatchers.IO) {
        YouTube.albumSongs(playlistId)
          .onSuccess { songs ->
            songs.firstOrNull()?.album?.id?.let { browseId ->
              withContext(Dispatchers.Main) {
                navController.navigate("album/${URLEncoder.encode(browseId, "UTF-8")}")
              }
            }
          }
          .onFailure(::reportException)
      }
    } else {
      onlinePlaylistRoute(playlistId)?.let(navController::navigate)
    }
  }

  private fun launchYouTubeQueue(videoIds: List<String>?, playlistId: String?) {
    lifecycle.coroutineScope.launch(Dispatchers.IO) {
      YouTube.queue(videoIds, playlistId)
        .onSuccess { queue ->
          val firstItem = queue.firstOrNull()
          withContext(Dispatchers.Main) {
            var attempts = 0
            while (playerConnection == null && attempts < 20) {
              delay(100)
              attempts++
            }
            playerConnection?.playQueue(
              YouTubeQueue(
                WatchEndpoint(videoId = firstItem?.id, playlistId = playlistId),
                firstItem?.toMediaMetadata(),
              )
            )
          }
        }
        .onFailure(::reportException)
    }
  }

  @SuppressLint("ObsoleteSdkInt")
  private fun setSystemBarAppearance(isDark: Boolean) {
    WindowCompat.getInsetsController(window, window.decorView.rootView).apply {
      isAppearanceLightStatusBars = !isDark
      isAppearanceLightNavigationBars = !isDark
    }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
      window.statusBarColor =
        (if (isDark) Color.Transparent else Color.Black.copy(alpha = 0.2f)).toArgb()
    }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
      window.navigationBarColor =
        (if (isDark) Color.Transparent else Color.Black.copy(alpha = 0.2f)).toArgb()
    }
  }

  private fun handleRecognitionIntent(intent: Intent, navController: NavHostController) {
    if (intent.action != ACTION_RECOGNITION) return
    val autoStart = intent.getBooleanExtra(EXTRA_AUTO_START_RECOGNITION, false)
    intent.removeExtra(EXTRA_AUTO_START_RECOGNITION)
    navController.navigate(if (autoStart) "recognition?autoStart=true" else "recognition") {
      launchSingleTop = true
    }
  }

  private fun handleAssistantSearchIntent(intent: Intent, navController: NavHostController) {
    if (intent.action != MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) return
    if (intent.getBooleanExtra(EXTRA_VOICE_REQUEST_HANDLED, false)) return
    intent.putExtra(EXTRA_VOICE_REQUEST_HANDLED, true)

    val query = intent.getStringExtra(android.app.SearchManager.QUERY)
    val extras = intent.extras
    val request = ++voiceRequestCount

    lifecycleScope.launch {
      val connection = snapshotFlow { playerConnection }.filterNotNull().first()
      val queue =
        withContext(Dispatchers.IO) {
          runCatching {
              connection.service.mediaLibrarySessionCallback.voiceSearchQueue(query, extras)
            }
            .onFailure(::reportException)
            .getOrNull()
        }
      queue?.mediaItems?.getOrNull(queue.startIndex)?.let {
        connection.service.warmArtwork(it.mediaMetadata.artworkUri)
      }
      if (request != voiceRequestCount) return@launch
      when {
        queue != null ->
          connection.playQueue(
            ListQueue(
              items = queue.mediaItems,
              startIndex = queue.startIndex,
              position = queue.startPositionMs.coerceAtLeast(0L),
            )
          )
        !query.isNullOrBlank() ->
          navController.navigate("search/${URLEncoder.encode(query, "UTF-8")}")
      }
    }
  }

  @Composable
  private fun StartupUpdateDialogs(
    showUpdateDialog: Boolean,
    availableUpdateVersion: String,
    availableUpdateChangelog: List<ChangelogSection>,
    availableUpdateDescription: String?,
    whatsNewInfo: WhatsNewInfo?,
    onDismissUpdate: () -> Unit,
    onNavigateUpdate: () -> Unit,
    onDismissWhatsNew: () -> Unit,
  ) {
    if (showUpdateDialog) {
      UpdateAvailableDialog(
        version = availableUpdateVersion,
        changelog = availableUpdateChangelog,
        description = availableUpdateDescription,
        onDismiss = onDismissUpdate,
        onUpdate = onNavigateUpdate,
      )
    } else if (whatsNewInfo != null) {
      WhatsNewDialog(
        version = whatsNewInfo.versionLabel.ifBlank { BuildConfig.VERSION_NAME },
        info = whatsNewInfo,
        onDismiss = onDismissWhatsNew,
      )
    }
  }

  @Composable
  private fun SonanceOverlayDialogs(
    navController: NavHostController,
    playerConnection: PlayerConnection?,
    homeViewModel: HomeViewModel,
    showAudioDeviceBottomSheet: Boolean,
    onDismissAudioDeviceBottomSheet: () -> Unit,
    sharedSong: SongItem?,
    onDismissSharedSong: () -> Unit,
    ringtoneUiState: RingtoneUiState,
    ringtoneViewModel: RingtoneViewModel,
    showSettingDialoge: Boolean,
    onDismissSettingDialoge: () -> Unit,
    showWelcomeDialog: Boolean,
    onDismissWelcomeDialog: () -> Unit,
  ) {
    if (showAudioDeviceBottomSheet) {
      AudioDeviceBottomSheet(onDismiss = onDismissAudioDeviceBottomSheet)
    }

    if (sharedSong != null && playerConnection != null) {
      Dialog(
        onDismissRequest = onDismissSharedSong,
        properties = DialogProperties(usePlatformDefaultWidth = false),
      ) {
        Surface(
          modifier = Modifier.padding(24.dp),
          shape = RoundedCornerShape(16.dp),
          color = AlertDialogDefaults.containerColor,
          tonalElevation = AlertDialogDefaults.TonalElevation,
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            YouTubeSongMenu(
              song = sharedSong,
              navController = navController,
              onDismiss = onDismissSharedSong,
            )
          }
        }
      }
    }

    RingtoneTrimmerDialog(
      isVisible = ringtoneUiState.showTrimmer,
      songId = ringtoneUiState.targetSongId,
      songTitle = ringtoneUiState.targetSongTitle,
      duration = ringtoneUiState.targetSongDuration,
      onDismiss = { ringtoneViewModel.hideTrimmer() },
      onResolveStreamUrl = { ringtoneViewModel.getStreamUrl(this@MainActivity, it) },
      onConfirm = { start, end ->
        ringtoneViewModel.setAsRingtone(this@MainActivity, start, end)
      },
    )

    if (ringtoneUiState.showProgress) {
      RingtoneProgressDialog(
        isVisible = ringtoneUiState.showProgress,
        progress = ringtoneUiState.progress,
        statusMessage = ringtoneUiState.statusMessage,
        isComplete = ringtoneUiState.isComplete,
        isSuccess = ringtoneUiState.isSuccess,
        onDismiss = { ringtoneViewModel.dismissProgress() },
        onOpenSettings = { ringtoneViewModel.openRingtoneSettings(this@MainActivity) },
      )
    }

    if (showSettingDialoge) {
      SettingDialoge(
        onDismissRequest = onDismissSettingDialoge,
        onNavigate = { route ->
          onDismissSettingDialoge()
          navController.navigate(route)
        },
        homeViewModel = homeViewModel,
      )
    }

    if (showWelcomeDialog) {
      WelcomeDialog(onDismissRequest = onDismissWelcomeDialog)
    }
  }
}

private fun isNavigationBarVisible(
  currentRoute: String?,
  navigationItemRoutes: Set<String>,
): Boolean =
  currentRoute == null ||
    currentRoute in navigationItemRoutes ||
    currentRoute.startsWith("search/") ||
    currentRoute.startsWith("album/") ||
    currentRoute.startsWith("online_playlist/") ||
    currentRoute.startsWith("local_playlist/") ||
    currentRoute.startsWith("spotify_playlist/") ||
    currentRoute.startsWith("artist/")

private fun shouldShowBottomPlayer(currentRoute: String?): Boolean =
  currentRoute != "update" &&
    currentRoute != "listen_together/chat" &&
    currentRoute != "ambient_mode" &&
    currentRoute != "podcast_video" &&
    currentRoute != "uptime" &&
    currentRoute != "wrapped" &&
    currentRoute?.startsWith("login") != true &&
    currentRoute != "settings/spotify_import" &&
    currentRoute != "settings/youtube_music" &&
    currentRoute != "settings/navidrome_login" &&
    currentRoute != "settings/jellyfin_login" &&
    currentRoute != "settings/equalizer" &&
    currentRoute != "settings/audio"

@Composable
private fun rememberGlassEffectConfig(): GlassEffectConfig {
  val (globalEnabled) = rememberPreference(LiquidGlassGlobalEnabledKey, defaultValue = false)
  val (vibrancy) = rememberPreference(LiquidGlassVibrancyKey, defaultValue = 1f)
  val (blurRadius) = rememberPreference(LiquidGlassBlurRadiusKey, defaultValue = 8f)
  val (lensHeight) = rememberPreference(LiquidGlassLensHeightKey, defaultValue = 0.5f)
  val (lensAmount) = rememberPreference(LiquidGlassLensAmountKey, defaultValue = 0.5f)
  val (chromaticAberration) =
    rememberPreference(LiquidGlassChromaticAberrationKey, defaultValue = true)
  val (depthEffect) = rememberPreference(LiquidGlassDepthEffectKey, defaultValue = true)
  val (surfaceTintColorInt) = rememberPreference(LiquidGlassSurfaceTintColorKey, defaultValue = 0)
  val (surfaceOpacity) = rememberPreference(LiquidGlassSurfaceOpacityKey, defaultValue = 0.4f)
  val (textColorInt) = rememberPreference(LiquidGlassTextColorKey, defaultValue = 0)
  val (playerEnabled) = rememberPreference(LiquidGlassPlayerEnabledKey, defaultValue = true)
  val (miniPlayerEnabled) = rememberPreference(LiquidGlassMiniPlayerEnabledKey, defaultValue = true)
  val (navBarEnabled) = rememberPreference(LiquidGlassNavBarEnabledKey, defaultValue = true)
  val (cardsEnabled) = rememberPreference(LiquidGlassCardsEnabledKey, defaultValue = true)
  val (controlsEnabled) = rememberPreference(LiquidGlassControlsEnabledKey, defaultValue = true)

  return remember(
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
}

@Composable
private fun rememberCustomHapticFeedback(
  hapticHelper: vex.sonance.app.utils.HapticHelper
): HapticFeedback =
  remember(hapticHelper) {
    object : HapticFeedback {
      override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        when (hapticFeedbackType) {
          HapticFeedbackType.LongPress -> hapticHelper.performHaptic(HapticType.LONG_PRESS)
          HapticFeedbackType.TextHandleMove -> Unit
          else -> hapticHelper.performHaptic(HapticType.CLICK)
        }
      }
    }
  }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun rememberTabClickHandler(
  navController: NavHostController,
  navigationItems: List<Screens>,
  coroutineScope: kotlinx.coroutines.CoroutineScope,
  topAppBarScrollBehavior: TopAppBarScrollBehavior,
  playerBottomSheetState: BottomSheetState,
): (Screens, Boolean) -> Unit =
  remember(
    navController,
    navigationItems,
    coroutineScope,
    topAppBarScrollBehavior,
    playerBottomSheetState,
  ) {
    { screen: Screens, _ ->
      if (playerBottomSheetState.isExpanded) {
        playerBottomSheetState.collapseSoft()
      }

      val activeRoute = navController.currentBackStackEntry?.destination?.route
      val currentTab =
        navController.currentBackStack.value.asReversed().firstNotNullOfOrNull { entry ->
          navigationItems.firstOrNull { isScreenActive(it, entry.destination.route) }
        }

      if (currentTab == screen) {
        val isAtRoot =
          when (screen) {
            Screens.Search -> activeRoute == Screens.Search.route || activeRoute == "search"
            Screens.Settings -> activeRoute == Screens.Settings.route || activeRoute == "settings"
            else -> activeRoute == screen.route
          }
        if (!isAtRoot) {
          val popped = navController.popBackStack(screen.route, inclusive = false)
          if (!popped) {
            navController.navigate(screen.route) {
              popUpTo(navController.graph.startDestinationId) { saveState = true }
              launchSingleTop = true
              restoreState = false
            }
          }
        }
        val resetKey = if (screen == Screens.Search) "resetToDiscovery" else "resetToInitial"
        navController.currentBackStackEntry?.savedStateHandle?.apply {
          set(resetKey, true)
          set("scrollToTop", true)
        }
        coroutineScope.launch { topAppBarScrollBehavior.state.resetHeightOffset() }
      } else {
        navController.navigate(screen.route) {
          popUpTo(navController.graph.startDestinationId) { saveState = true }
          launchSingleTop = true
          restoreState = true
        }
      }
    }
  }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SonanceTopBar(
  visible: Boolean,
  title: String,
  showHistoryButton: Boolean,
  listenTogetherInTopBar: Boolean,
  accountImageUrl: String?,
  showRail: Boolean,
  cutoutInsets: WindowInsets,
  scrollBehavior: TopAppBarScrollBehavior,
  onHistoryClick: () -> Unit,
  onStatsClick: () -> Unit,
  onListenTogetherClick: () -> Unit,
  onSettingsClick: () -> Unit,
) {
  val stageColors = vex.sonance.app.ui.theme.SonanceStageTokens.colors
  val stageType = vex.sonance.app.ui.theme.SonanceStageTokens.type
  val reducedMotion = vex.sonance.app.ui.theme.rememberStageReducedMotion()

  AnimatedVisibility(
    visible = visible,
    enter =
      if (reducedMotion) fadeIn()
      else fadeIn(animationSpec = tween(durationMillis = 220)),
    exit =
      if (reducedMotion) fadeOut()
      else fadeOut(animationSpec = tween(durationMillis = 160)),
  ) {
    Row {
      TopAppBar(
        title = {
          Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
              text = stringResource(R.string.app_name).uppercase(),
              style = stageType.microTag,
              color = stageColors.accent,
            )
            Text(
              text = title,
              style = stageType.stageTitle,
              color = stageColors.inkPrimary,
            )
          }
        },
        actions = {
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(end = 6.dp),
          ) {
            if (showHistoryButton) {
              vex.sonance.app.ui.component.StageKeyButton(
                contentDescription = stringResource(R.string.history),
                onClick = onHistoryClick,
                size = 38.dp,
                shape = vex.sonance.app.ui.theme.SonanceStageTokens.shapes.control,
              ) {
                Icon(
                  painter = painterResource(R.drawable.music_history),
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
            vex.sonance.app.ui.component.StageKeyButton(
              contentDescription = stringResource(R.string.stats),
              onClick = onStatsClick,
              size = 38.dp,
              shape = vex.sonance.app.ui.theme.SonanceStageTokens.shapes.control,
            ) {
              Icon(
                painter = painterResource(R.drawable.stats),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
            }
            if (listenTogetherInTopBar) {
              vex.sonance.app.ui.component.StageKeyButton(
                contentDescription = stringResource(R.string.together),
                onClick = onListenTogetherClick,
                size = 38.dp,
                shape = vex.sonance.app.ui.theme.SonanceStageTokens.shapes.control,
              ) {
                Icon(
                  painter = painterResource(R.drawable.group_outlined),
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
            AnimatedProfileActionButton(
              accountImageUrl = accountImageUrl,
              onClick = onSettingsClick,
            )
          }
        },
        scrollBehavior = scrollBehavior,
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = stageColors.canvas,
            scrolledContainerColor = stageColors.tray,
            titleContentColor = stageColors.inkPrimary,
            actionIconContentColor = stageColors.inkPrimary,
            navigationIconContentColor = stageColors.inkPrimary,
          ),
        windowInsets = WindowInsets.systemBars.only(WindowInsetsSides.Top),
        modifier =
          Modifier.windowInsetsPadding(
            if (showRail) {
              WindowInsets(left = NavigationBarHeight)
                .add(cutoutInsets.only(WindowInsetsSides.Start))
            } else {
              cutoutInsets.only(WindowInsetsSides.Start + WindowInsetsSides.End)
            }
          ),
      )
    }
  }
}

@Composable
private fun AnimatedProfileActionButton(
  accountImageUrl: String?,
  onClick: () -> Unit,
) {
  val stageColors = vex.sonance.app.ui.theme.SonanceStageTokens.colors
  val reducedMotion = vex.sonance.app.ui.theme.rememberStageReducedMotion()
  val profileRingTransition = rememberInfiniteTransition(label = "TopBarProfileRing")
  val profileRingAngle by
    profileRingTransition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(12000, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "profileRingAngle",
    )

  vex.sonance.app.ui.component.StageKeyButton(
    contentDescription = stringResource(R.string.account),
    onClick = onClick,
    size = 38.dp,
    shape = CircleShape,
  ) {
    Box(modifier = Modifier.size(34.dp), contentAlignment = Alignment.Center) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .then(if (reducedMotion) Modifier else Modifier.rotate(profileRingAngle))
            .border(
              width = 1.8.dp,
              brush =
                Brush.sweepGradient(
                  listOf(
                    stageColors.accent,
                    stageColors.secondary,
                    stageColors.accent.copy(alpha = 0.55f),
                    stageColors.accent,
                  )
                ),
              shape = CircleShape,
            )
      )
      if (accountImageUrl != null) {
        AsyncImage(
          model = accountImageUrl,
          contentDescription = stringResource(R.string.account),
          modifier = Modifier.size(26.dp).clip(CircleShape),
        )
      } else {
        Icon(
          painter = painterResource(R.drawable.settings),
          contentDescription = stringResource(R.string.account),
          modifier = Modifier.size(18.dp),
          tint = stageColors.inkPrimary,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SonanceBottomBar(
  showRail: Boolean,
  currentRoute: String?,
  navSelectedRoute: String?,
  shouldShowNavigationBar: Boolean,
  useNewMiniPlayerDesign: Boolean,
  hasDockedPlayerAccessory: Boolean,
  pureBlack: Boolean,
  baseBg: Color,
  bottomInset: Dp,
  bottomInsetDp: Dp,
  navigationBarHeight: Dp,
  navigationItems: List<Screens>,
  activeOwnerTab: Screens?,
  shuffleEnabled: Boolean,
  playerBottomSheetState: BottomSheetState,
  floatingNavBarScrollConnection: FloatingTabBarScrollConnection,
  navController: NavHostController,
  onTabClick: (Screens, Boolean) -> Unit,
  onShuffleClick: (() -> Unit)?,
  onMusicRecognitionClick: () -> Unit,
  onRailSearchLongClick: () -> Unit,
  onExpandedMiniPlayerBoundsChanged: (Rect) -> Unit = {},
  onNavBarBoundsChanged: (Rect) -> Unit = {},
  onDismissMiniPlayer: (() -> Unit)? = null,
) {
  val showBottomPlayer = shouldShowBottomPlayer(currentRoute)

  if (!showRail && showBottomPlayer) {
    Box(modifier = Modifier.fillMaxWidth()) {
      AppFloatingNavBar(
        navigationItems = navigationItems,
        currentRoute = navSelectedRoute,
        onItemClick = onTabClick,
        scrollConnection = floatingNavBarScrollConnection,
        pureBlack = pureBlack,
        enableLiquidGlass = true,
        showPlayerAccessory = hasDockedPlayerAccessory,
        onAccessoryClick = { playerBottomSheetState.expandSoft() },
        onAccessoryVerticalDragDelta = { delta -> playerBottomSheetState.dispatchRawDelta(delta) },
        onAccessoryVerticalDragEnd = { vy -> playerBottomSheetState.performFling(vy, null) },
        onAccessoryDismiss = onDismissMiniPlayer,
        onMusicRecognitionClick = onMusicRecognitionClick,
        musicRecognitionContentDescription = stringResource(R.string.recognition),
        onSearchLongClick = onRailSearchLongClick,
        onShuffleClick = onShuffleClick,
        shuffleEnabled = shuffleEnabled,
        onAiHubClick = { navController.navigate("settings/ai") { launchSingleTop = true } },
        onSettingsClick = { navController.navigate("settings") { launchSingleTop = true } },
        onExpandedMiniPlayerBoundsChanged = onExpandedMiniPlayerBoundsChanged,
        onNavBarBoundsChanged = onNavBarBoundsChanged,
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .padding(horizontal = 16.dp)
            .padding(bottom = bottomInset + 8.dp)
            .graphicsLayer {
              val hiddenOffset = size.height + (bottomInset + 8.dp).toPx()
              val navBarHeightPx = navigationBarHeight.toPx()
              val progress = playerBottomSheetState.progress.coerceIn(0f, 1f)
              translationY =
                if (navBarHeightPx == 0f) {
                  hiddenOffset
                } else {
                  val hideOffset =
                    hiddenOffset * (1f - navBarHeightPx / NavigationBarHeight.toPx())
                  hideOffset + (12.dp.toPx() * progress)
                }
              val dockScale = 1f - 0.04f * progress
              scaleX = dockScale
              scaleY = dockScale
              alpha = if (navBarHeightPx == 0f) 0f else (1f - progress * 4.5f).coerceIn(0f, 1f)
            },
      )
    }
    return
  }

  Box {
    BottomInsetScrim(
      bottomInsetDp = bottomInsetDp,
      baseBg = baseBg,
      playerProgress = playerBottomSheetState.progress,
      shouldShowNavigationBar = shouldShowNavigationBar,
      useNewMiniPlayerDesign = useNewMiniPlayerDesign,
      modifier = Modifier.align(Alignment.BottomCenter),
    )
  }
}

@Composable
private fun BottomInsetScrim(
  bottomInsetDp: Dp,
  baseBg: Color,
  playerProgress: Float,
  shouldShowNavigationBar: Boolean,
  useNewMiniPlayerDesign: Boolean,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .height(bottomInsetDp)
        .graphicsLayer {
          alpha =
            if (
              playerProgress > 0f ||
                !shouldShowNavigationBar ||
                (useNewMiniPlayerDesign && !shouldShowNavigationBar)
            ) {
              0f
            } else {
              1f
            }
        }
        .background(baseBg)
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SonanceNavHost(
  navController: NavHostController,
  startDestination: String,
  navigationItems: List<Screens>,
  appBackdrop: vex.sonance.app.ui.component.backdrop.backdrops.LayerBackdrop,
  captureAppBackdrop: Boolean,
  topAppBarScrollBehavior: TopAppBarScrollBehavior,
  snackbarHostState: SnackbarHostState,
) {
  val activity = LocalContext.current as MainActivity
  val reducedMotion = rememberStageReducedMotion()
  val motion = SonanceStageTokens.motion

  NavHost(
    navController = navController,
    startDestination = startDestination,
    enterTransition = {
      val targetRoute = targetState.destination.route
      val initialRoute = initialState.destination.route
      val targetIndex = navigationItems.indexOfFirst { it.route == targetRoute }
      val initialIndex = navigationItems.indexOfFirst { it.route == initialRoute }
      when {
        targetIndex != -1 && initialIndex != -1 ->
          motion.tabSlideEnter(forward = targetIndex > initialIndex, reducedMotion = reducedMotion)
        isSettingsHierarchyRoute(targetRoute) ->
          motion.settingsPushEnter(reducedMotion = reducedMotion)
        else -> motion.detailLiftEnter(reducedMotion = reducedMotion)
      }
    },
    exitTransition = {
      val initialRoute = initialState.destination.route
      val targetRoute = targetState.destination.route
      val initialIndex = navigationItems.indexOfFirst { it.route == initialRoute }
      val targetIndex = navigationItems.indexOfFirst { it.route == targetRoute }
      when {
        targetIndex != -1 && initialIndex != -1 ->
          motion.tabSlideExit(forward = targetIndex > initialIndex, reducedMotion = reducedMotion)
        isSettingsHierarchyRoute(targetRoute) ->
          motion.settingsBackdropExit(reducedMotion = reducedMotion)
        else -> motion.detailBackdropExit(reducedMotion = reducedMotion)
      }
    },
    popEnterTransition = {
      val targetRoute = targetState.destination.route
      val initialRoute = initialState.destination.route
      val targetIndex = navigationItems.indexOfFirst { it.route == targetRoute }
      val initialIndex = navigationItems.indexOfFirst { it.route == initialRoute }
      when {
        targetIndex != -1 && initialIndex != -1 ->
          motion.tabSlideEnter(forward = initialIndex < targetIndex, reducedMotion = reducedMotion)
        isSettingsHierarchyRoute(initialRoute) ->
          motion.settingsBackdropPopEnter(reducedMotion = reducedMotion)
        else -> motion.detailBackdropPopEnter(reducedMotion = reducedMotion)
      }
    },
    popExitTransition = {
      val initialRoute = initialState.destination.route
      val targetRoute = targetState.destination.route
      val initialIndex = navigationItems.indexOfFirst { it.route == initialRoute }
      val targetIndex = navigationItems.indexOfFirst { it.route == targetRoute }
      when {
        targetIndex != -1 && initialIndex != -1 ->
          motion.tabSlideExit(forward = initialIndex < targetIndex, reducedMotion = reducedMotion)
        isSettingsHierarchyRoute(initialRoute) ->
          motion.settingsPushPopExit(reducedMotion = reducedMotion)
        else -> motion.detailLiftPopExit(reducedMotion = reducedMotion)
      }
    },
    modifier =
      (if (captureAppBackdrop) Modifier.layerBackdrop(appBackdrop) else Modifier)
        .nestedScroll(topAppBarScrollBehavior.nestedScrollConnection),
  ) {
    navigationBuilder(
      navController = navController,
      scrollBehavior = topAppBarScrollBehavior,
      activity = activity,
      snackbarHostState = snackbarHostState,
      reducedMotion = reducedMotion,
    )
  }
}

private fun isSettingsHierarchyRoute(route: String?): Boolean {
  if (route == null) return false
  return route == "settings" ||
    route.startsWith("settings/") ||
    route == "blocked_artists" ||
    route == "ambient_settings" ||
    route == "uptime"
}

val LocalDatabase = staticCompositionLocalOf<MusicDatabase> { error("No database provided") }
val LocalRingtoneViewModel =
  compositionLocalOf<RingtoneViewModel> { error("No RingtoneViewModel provided") }

val LocalPlayerConnection =
  staticCompositionLocalOf<PlayerConnection?> { error("No PlayerConnection provided") }

val LocalPlayerAwareWindowInsets =
  compositionLocalOf<WindowInsets> { error("No WindowInsets provided") }
val LocalDownloadUtil = staticCompositionLocalOf<DownloadUtil> { error("No DownloadUtil provided") }
val LocalSyncUtils = staticCompositionLocalOf<SyncUtils> { error("No SyncUtils provided") }
val LocalListenTogetherManager =
  staticCompositionLocalOf<vex.sonance.app.listentogether.ListenTogetherManager?> { null }
val LocalIsPlayerExpanded = compositionLocalOf { false }
val LocalExpandPlayer = staticCompositionLocalOf<() -> Unit> { {} }
