@file:Suppress("DEPRECATION")

package vex.sonance.app.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import androidx.annotation.DrawableRes
import androidx.core.app.NotificationCompat
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Player.EVENT_POSITION_DISCONTINUITY
import androidx.media3.common.Player.EVENT_TIMELINE_CHANGED
import androidx.media3.common.Player.REPEAT_MODE_ALL
import androidx.media3.common.Player.REPEAT_MODE_OFF
import androidx.media3.common.Player.REPEAT_MODE_ONE
import androidx.media3.common.Player.STATE_IDLE
import androidx.media3.common.Tracks
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.analytics.PlaybackStats
import androidx.media3.exoplayer.analytics.PlaybackStatsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.SilenceSkippingAudioProcessor
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaController
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.coroutines.coroutineContext
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import vex.sonance.app.MainActivity
import vex.sonance.app.R
import vex.sonance.app.buddy.DeskBuddyController
import vex.sonance.app.buddy.SleepMusicClassifier
import vex.sonance.app.cloud.JellyfinRepository
import vex.sonance.app.cloud.NavidromeRepository
import vex.sonance.app.constants.AudioOffload
import vex.sonance.app.constants.AudioQuality
import vex.sonance.app.constants.AudioQualityCellularKey
import vex.sonance.app.constants.AudioQualityWifiKey
import vex.sonance.app.constants.AutoDownloadOnLikeKey
import vex.sonance.app.constants.AutoLoadMoreKey
import vex.sonance.app.constants.AutomixCrossfadeKey
import vex.sonance.app.constants.CrossfadeDurationKey
import vex.sonance.app.constants.CrossfadeEnabledKey
import vex.sonance.app.constants.CrossfadeGaplessKey
import vex.sonance.app.constants.DataSaverEnabledKey
import vex.sonance.app.constants.DisableLoadMoreWhenRepeatAllKey
import vex.sonance.app.constants.DynamicIslandEnabledKey
import vex.sonance.app.constants.EnableBitPerfectUsbDacKey
import vex.sonance.app.constants.EnableGoogleCastKey
import vex.sonance.app.constants.ForceOpusKey
import vex.sonance.app.constants.HideExplicitKey
import vex.sonance.app.constants.HideVideoSongsKey
import vex.sonance.app.constants.IpVersionKey
import vex.sonance.app.constants.MaxSongCacheSizeKey
import vex.sonance.app.constants.MediaSessionConstants
import vex.sonance.app.constants.MediaSessionConstants.CommandToggleLike
import vex.sonance.app.constants.MediaSessionConstants.CommandToggleRepeatMode
import vex.sonance.app.constants.MediaSessionConstants.CommandToggleShuffle
import vex.sonance.app.constants.MediaSessionConstants.CommandToggleStartRadio
import vex.sonance.app.constants.PauseOnMute
import vex.sonance.app.constants.PersistentQueueKey
import vex.sonance.app.constants.PersistentShuffleAcrossQueuesKey
import vex.sonance.app.constants.PlayerVolumeKey
import vex.sonance.app.constants.PreloadLyricsEnabledKey
import vex.sonance.app.constants.PreloadNextSongEnabledKey
import vex.sonance.app.constants.PreloadNextSongLimitKey
import vex.sonance.app.constants.PreventDuplicateTracksInQueueKey
import vex.sonance.app.constants.RememberShuffleAndRepeatKey
import vex.sonance.app.constants.RepeatModeKey
import vex.sonance.app.constants.ResumeOnBluetoothConnectKey
import vex.sonance.app.constants.ShowLyricsKey
import vex.sonance.app.constants.ShuffleModeKey
import vex.sonance.app.constants.ShufflePlaylistFirstKey
import vex.sonance.app.constants.SimilarContent
import vex.sonance.app.constants.SkipSilenceInstantKey
import vex.sonance.app.constants.SkipSilenceKey
import vex.sonance.app.constants.SpatialAudioKey
import vex.sonance.app.constants.StopMusicOnTaskClearKey
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.LyricsEntity
import vex.sonance.app.db.entities.RelatedSongMap
import vex.sonance.app.db.entities.Song
import vex.sonance.app.di.DownloadCache
import vex.sonance.app.di.PlayerCache
import vex.sonance.app.extensions.ExtensionManager
import vex.sonance.app.extensions.SilentHandler
import vex.sonance.app.extensions.collect
import vex.sonance.app.extensions.collectLatest
import vex.sonance.app.extensions.currentMetadata
import vex.sonance.app.extensions.findNextMediaItemById
import vex.sonance.app.extensions.mediaItems
import vex.sonance.app.extensions.metadata
import vex.sonance.app.extensions.setOffloadEnabled
import vex.sonance.app.extensions.toEnum
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.generate.GenresRepository
import vex.sonance.app.generate.SongPlayStatsRepository
import vex.sonance.app.listentogether.ListenTogetherManager
import vex.sonance.app.lyrics.LyricsHelper
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.audio.SilenceDetectorAudioProcessor
import vex.sonance.app.playback.audio.bluetooth.BluetoothAudioTracker
import vex.sonance.app.playback.queues.EmptyQueue
import vex.sonance.app.playback.queues.ExternalRadioRegistry
import vex.sonance.app.playback.queues.ListQueue
import vex.sonance.app.playback.queues.LocalAlbumRadio
import vex.sonance.app.playback.queues.LocalMixQueue
import vex.sonance.app.playback.queues.Queue
import vex.sonance.app.playback.queues.YouTubeAlbumRadio
import vex.sonance.app.playback.queues.YouTubePlaylistQueue
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.app.playback.queues.filterExplicit
import vex.sonance.app.playback.queues.filterVideoSongs
import vex.sonance.app.spotify.SpotifyPlaylistQueue
import vex.sonance.app.spotify.SpotifyQueueEngine
import vex.sonance.app.system.DynamicIslandOverlayController
import vex.sonance.app.system.updater.downloadmanager.SonanceNotificationProvider
import vex.sonance.app.utils.AutomotiveArtwork
import vex.sonance.app.utils.CoilBitmapLoader
import vex.sonance.app.utils.NetworkConnectivityObserver
import vex.sonance.app.utils.PodcastProgress
import vex.sonance.app.utils.SyncUtils
import vex.sonance.app.utils.YTPlayerUtils
import vex.sonance.app.utils.YTPlayerUtils.PlaybackData
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get
import vex.sonance.app.utils.isLocalMediaId
import vex.sonance.app.utils.reportException
import vex.sonance.app.widget.MusicWidgetReceiver
import vex.sonance.app.widget.SonanceMusicWidgetManager
import vex.sonance.app.widget.WidgetQueueItem
import vex.sonance.audio.usb.DacDeviceState
import vex.sonance.audio.usb.UsbAudioDriver
import vex.sonance.audio.usb.UsbDacAudioSink
import vex.sonance.audio.usb.UsbDacManager
import vex.sonance.dsp.audio.AutomixDuckAudioProcessor
import vex.sonance.dsp.audio.CustomEqualizerAudioProcessor
import vex.sonance.dsp.audio.StereoWidenerAudioProcessor
import vex.sonance.dsp.controller.DspController
import vex.sonance.dsp.data.EQProfileRepository
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.IpVersion
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.WatchEndpoint

private const val INSTANT_SILENCE_SKIP_STEP_MS = 15_000L
private const val INSTANT_SILENCE_SKIP_SETTLE_MS = 350L

internal fun Queue.isBoundedCollectionQueue(): Boolean =
  this is SpotifyPlaylistQueue ||
    this is ListQueue ||
    this is YouTubePlaylistQueue ||
    this is YouTubeAlbumRadio ||
    this is LocalAlbumRadio ||
    this is LocalMixQueue

/**
 * Core foreground media playback service orchestrating ExoPlayer, MediaLibrarySession, stream
 * resolution, offline cache, crossfade/automix transitions, podcasts, and widgets.
 */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@androidx.annotation.OptIn(UnstableApi::class)
@AndroidEntryPoint
class MusicService : MediaLibraryService(), Player.Listener, PlaybackStatsListener.Callback {
  @Inject lateinit var database: MusicDatabase
  @Inject lateinit var extensionManager: ExtensionManager
  @Inject lateinit var lyricsHelper: LyricsHelper
  @Inject lateinit var syncUtils: SyncUtils
  @Inject lateinit var mediaLibrarySessionCallback: MediaLibrarySessionCallback
  @Inject lateinit var dspController: DspController
  @Inject lateinit var eqProfileRepository: EQProfileRepository
  @Inject lateinit var widgetManager: SonanceMusicWidgetManager
  @Inject lateinit var listenTogetherManager: ListenTogetherManager
  @Inject lateinit var songPlayStatsRepository: SongPlayStatsRepository
  @Inject lateinit var navidromeRepository: NavidromeRepository
  @Inject lateinit var jellyfinRepository: JellyfinRepository
  @Inject lateinit var downloadUtil: DownloadUtil
  @Inject lateinit var spotifyQueueEngine: SpotifyQueueEngine
  @Inject lateinit var deskBuddyController: DeskBuddyController
  @Inject lateinit var genresRepository: GenresRepository

  @Inject lateinit var playerCacheEvictor: DynamicLruCacheEvictor
  @Inject @PlayerCache lateinit var playerCache: SimpleCache
  @Inject @DownloadCache lateinit var downloadCache: SimpleCache

  private var trackedMediaItem: MediaItem? = null
  private var trackedDurationMs: Long = 0L
  private var trackedAccumulatedPlayMs: Long = 0L
  private var trackedPlayStartTs: Long = 0L
  @Volatile private var currentPlayingMediaId: String? = null

  fun getCurrentPlayingMediaId(): String? =
    if (::player.isInitialized && Looper.myLooper() == player.applicationLooper) {
      val id = player.currentMediaItem?.mediaId ?: player.currentMetadata?.id
      if (id != null) currentPlayingMediaId = id
      id ?: currentPlayingMediaId ?: currentMediaMetadata.value?.id ?: trackedMediaItem?.mediaId
    } else {
      currentPlayingMediaId ?: currentMediaMetadata.value?.id ?: trackedMediaItem?.mediaId
    }

  private val sessionBitmapLoader by lazy { CoilBitmapLoader(this, scope) }

  private lateinit var audioManager: AudioManager
  private val focusAndWifiCoordinator by lazy {
    PlaybackAudioFocusCoordinator(
      context = this,
      scope = scope,
      playerProvider = { player },
      targetVolumeProvider = { if (isMuted.value) 0f else playerVolume.value },
      isCastingProvider = { castConnectionHandler?.isCasting?.value == true },
    )
  }

  private var wasPlayingBeforeVolumeMute = false
  private var isPausedByVolumeMute = false
  var preferredDeviceId: Int? = null
    private set

  val usbAudioDriver by lazy { UsbAudioDriver() }
  val usbDacManager by lazy {
    UsbDacManager(this, usbAudioDriver).apply {
      onDeviceDetachedCallback = {
        if (isBitPerfectEnabled) player.pause()
      }
    }
  }
  @Volatile private var isBitPerfectEnabled = false

  /** Live state of the automix engine, surfaced in the player debug overlay. */
  data class AutomixDebugInfo(
    val status: String,
    val outBpm: Float? = null,
    val outConfidence: Float? = null,
    val outMixOutMs: Long? = null,
    val inBpm: Float? = null,
    val inConfidence: Float? = null,
    val inMixInMs: Long? = null,
    val triggerTimeMs: Long? = null,
    val incomingStartMs: Long? = null,
    val tempoRatio: Float? = null,
  )

  val automixDebugInfo = MutableStateFlow<AutomixDebugInfo?>(null)

  private var scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
  private val binder = MusicBinder()

  inner class MusicBinder : Binder() {
    val service: MusicService
      get() = this@MusicService
  }

  private lateinit var connectivityManager: ConnectivityManager
  lateinit var connectivityObserver: NetworkConnectivityObserver
  val waitingForNetworkConnection = MutableStateFlow(false)
  private val isNetworkConnected = MutableStateFlow(false)

  private lateinit var audioQuality: AudioQuality
  private lateinit var ipVersion: IpVersion

  fun getEffectiveAudioQuality(): AudioQuality {
    val dataSaver = runCatching { dataStore.get(DataSaverEnabledKey, false) }.getOrDefault(false)
    val isMetered = runCatching { connectivityManager.isActiveNetworkMetered }.getOrDefault(false)
    val wifiQuality = dataStore.get(AudioQualityWifiKey).toEnum(AudioQuality.LOSSLESS)
    val cellularQuality = dataStore.get(AudioQualityCellularKey).toEnum(AudioQuality.MEDIUM)
    val selected = if (isMetered) cellularQuality else wifiQuality
    return when {
      selected == AudioQuality.HIGH -> AudioQuality.MEDIUM
      dataSaver && isMetered && selected == AudioQuality.LOSSLESS -> AudioQuality.MEDIUM
      else -> selected
    }
  }

  private val activeQueueState = MutableStateFlow<Queue>(EmptyQueue)
  val activeQueue: StateFlow<Queue> = activeQueueState.asStateFlow()
  private var pauseAtEndOwner: Queue? = null
  var currentQueue: Queue
    get() = activeQueueState.value
    private set(value) {
      if (pauseAtEndOwner != null && value !== pauseAtEndOwner) {
        pauseAtEndOwner = null
        player.pauseAtEndOfMediaItems = false
      }
      activeQueueState.value = value
    }

  /** Title of the current queue, mirrored into playlist metadata so Android Auto displays it. */
  var queueTitle: String? = null
    set(value) {
      field = value
      if (!::player.isInitialized) return
      val update = {
        player.playlistMetadata =
          androidx.media3.common.MediaMetadata.Builder().setTitle(value).build()
      }
      if (Looper.myLooper() == player.applicationLooper) update()
      else Handler(player.applicationLooper).post(update)
    }

  val currentMediaMetadata = MutableStateFlow<MediaMetadata?>(null)
  private val islandPlaybackStateFlow = MutableStateFlow(false to false)
  private val liveAudioFormatFlow = MutableStateFlow<Format?>(null)
  private val shuffleStateFlow = MutableStateFlow(false)
  private val repeatModeFlow = MutableStateFlow(REPEAT_MODE_OFF)
  private var dynamicIslandController: DynamicIslandOverlayController? = null
  private val islandBluetoothTracker by lazy { BluetoothAudioTracker(this) }

  private val currentSong =
    currentMediaMetadata
      .flatMapLatest { mediaMetadata -> database.song(mediaMetadata?.id) }
      .stateIn(scope, SharingStarted.Lazily, null)
  private val currentFormat = currentMediaMetadata.flatMapLatest { mediaMetadata ->
    database.format(mediaMetadata?.id)
  }
  private val currentLyrics = currentMediaMetadata.flatMapLatest { mediaMetadata ->
    val id = mediaMetadata?.id
    if (id != null) database.lyrics(id) else flowOf(null)
  }

  lateinit var playerVolume: MutableStateFlow<Float>
  val isMuted = MutableStateFlow(false)
  lateinit var sleepTimer: SleepTimer
  lateinit var player: ExoPlayer
    private set

  val isCrossfading = MutableStateFlow(false)
  val isAutomixing = MutableStateFlow(false)
  val shuffleOrderVersion = MutableStateFlow(0L)

  private lateinit var mediaSession: MediaLibrarySession
  private var isSessionReleased = false

  private val playerInitialized = MutableStateFlow(false)
  val isPlayerReady: StateFlow<Boolean> = playerInitialized.asStateFlow()
  private var queueRestored = false

  private val _playerFlow = MutableStateFlow<ExoPlayer?>(null)
  val playerFlow = _playerFlow.asStateFlow()
  val currentStreamIsFromExtension = MutableStateFlow(false)

  private val playerSilenceProcessors = HashMap<Player, SilenceDetectorAudioProcessor>()
  private val playerDuckProcessors = HashMap<Player, AutomixDuckAudioProcessor>()
  private val playerStereoWideners = HashMap<Player, StereoWidenerAudioProcessor>()
  private val playerEqProcessors = HashMap<Player, CustomEqualizerAudioProcessor>()
  private val cutoffGuard = PlaybackCutoffGuard()

  private val instantSilenceSkipEnabled = MutableStateFlow(false)
  private var isSilenceSkipping = false
  private var silenceSkipJob: Job? = null

  private var cachedRepeatMode: Int = REPEAT_MODE_OFF
  private var cachedShuffleEnabled: Boolean = false
  private var cachedPreloadEnabled: Boolean = true
  private var cachedPreloadLimit: Int = 1
  private var cachedPreloadLyrics: Boolean = true
  @Volatile private var cachedPersistentQueueEnabled: Boolean = true
  @Volatile private var cachedStopMusicOnTaskClear: Boolean = false

  val automixItems = MutableStateFlow<List<MediaItem>>(emptyList())

  private var originalQueueSize: Int = 0
  private var queueGeneration = 0L
  private var loadMoreJob: Job? = null
  private var loadMoreQueue: Queue? = null
  private var extendingQueue = false

  @Volatile private var queueTakenOver = false
  private var restoredQueue: Queue? = null

  var castConnectionHandler: CastConnectionHandler? = null
    private set

  private val persistenceHelper by lazy { MusicServicePersistence(this, TAG) }

  private val streamResolver by lazy {
    MusicServiceStreamResolver(
      context = this,
      scope = scope,
      database = database,
      extensionManager = extensionManager,
      lyricsHelper = lyricsHelper,
      navidromeRepository = navidromeRepository,
      jellyfinRepository = jellyfinRepository,
      playerCache = playerCache,
      downloadCache = downloadCache,
      playerCacheEvictor = playerCacheEvictor,
      connectivityManagerProvider = { connectivityManager },
      playerProvider = { player },
      currentPlayingMediaIdProvider = { currentPlayingMediaId },
      trackedItemProvider = { trackedMediaItem to System.currentTimeMillis() },
      effectiveAudioQuality = ::getEffectiveAudioQuality,
      currentAudioQuality = { audioQuality },
      ipVersionProvider = { ipVersion },
      isNetworkConnected = { isNetworkConnected.value },
      currentStreamIsFromExtension = currentStreamIsFromExtension,
      recoverSongCallback = ::recoverSong,
    )
  }

  private val recoveryHelper by lazy {
    MusicServiceRecovery(
      context = this,
      scope = scope,
      playerProvider = { player },
      isPlayerInitialized = { ::player.isInitialized },
      hasAudioFocus = { focusAndWifiCoordinator.hasAudioFocus },
      isCasting = { castConnectionHandler?.isCasting?.value == true },
      isNetworkConnected = { isNetworkConnected.value },
      isCarConnected = ::isCarConnected,
      currentAudioQuality = { audioQuality },
      playerCache = playerCache,
      songUrlCache = streamResolver.songUrlCache,
      waitingForNetworkConnection = waitingForNetworkConnection,
      extensionResolvedMediaIds = streamResolver.extensionResolvedMediaIds,
      attemptingExtensionMediaIds = streamResolver.attemptingExtensionMediaIds,
      bypassExtensionForFallback = streamResolver.bypassExtensionForFallback,
      excludeFailingExtensionSource = streamResolver::excludeCurrentExtensionSource,
    )
  }

  private val scrobbleHelper by lazy {
    MusicServiceScrobbleHelper(
      service = this,
      scope = scope,
      database = database,
      songPlayStatsRepository = songPlayStatsRepository,
      currentFormatFlow = currentFormat,
      playerProvider = { player },
      currentPlayingMediaIdProvider = ::getCurrentPlayingMediaId,
    )
  }

  private val podcastHelper by lazy {
    MusicServicePodcastHelper(
      service = this,
      scope = scope,
      database = database,
      playerProvider = { player },
      updateNotificationCallback = ::updateNotification,
      isMediaSessionReady = { ::mediaSession.isInitialized },
      remainingInPlayOrder = ::remainingInPlayOrder,
      currentQueueProvider = { currentQueue },
      restoredQueueProvider = { restoredQueue },
      isPauseAtEndActive = { pauseAtEndOwner != null },
      currentQueueGeneration = { queueGeneration },
      isExtendingQueue = { extendingQueue },
      setExtendingQueue = { extendingQueue = it },
      applyShuffleOrderCallback = ::applyShuffleOrder,
    )
  }

  private val analysisDataSourceFactory by lazy { streamResolver.createDataSourceFactory() }

  fun createStreamDataSourceFactory(): androidx.media3.datasource.DataSource.Factory =
    streamResolver.createDataSourceFactory()

  private val automixEngine by lazy {
    MusicServiceAutomixEngine(
      service = this,
      scope = scope,
      database = database,
      dspController = dspController,
      usbDacManager = usbDacManager,
      scrobbleHelper = scrobbleHelper,
      podcastHelper = podcastHelper,
      createExoPlayerCallback = ::createExoPlayer,
      playerProvider = { player },
      onPlayerSwapped = { newPlayer ->
        player = newPlayer
        _playerFlow.value = newPlayer
      },
      analysisDataSourceFactoryProvider = { analysisDataSourceFactory },
      playerSilenceProcessors = playerSilenceProcessors,
      playerDuckProcessors = playerDuckProcessors,
      playerStereoWideners = playerStereoWideners,
      playerEqProcessors = playerEqProcessors,
      isCrossfading = isCrossfading,
      isAutomixing = isAutomixing,
      automixDebugInfo = automixDebugInfo,
      isBitPerfectEnabledProvider = { isBitPerfectEnabled },
      cachedRepeatModeProvider = { cachedRepeatMode },
      currentQueueProvider = { currentQueue },
      pauseAtEndOwnerProvider = { pauseAtEndOwner },
      sleepTimerProvider = { sleepTimer },
      isSleepTimerActiveForEnd = { ::sleepTimer.isInitialized && sleepTimer.pauseWhenSongEnd },
      isServiceRunning = { isRunning },
      onTrackSwapped = ::handleCrossfadeTrackSwapped,
      applyShuffleOrderCallback = ::applyShuffleOrder,
    )
  }

  internal val isCurrentEpisode: Boolean
    get() = podcastHelper.isCurrentEpisode

  @Volatile private var isScreenOn = true

  private val screenStateReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
          Intent.ACTION_SCREEN_OFF -> {
            isScreenOn = false
            dynamicIslandController?.setScreenOn(false)
            scrobbleHelper.onScreenStateChanged(screenOn = false)
          }
          Intent.ACTION_SCREEN_ON -> {
            isScreenOn = true
            dynamicIslandController?.setScreenOn(true)
            scrobbleHelper.onScreenStateChanged(screenOn = true)
            if (::player.isInitialized) updateWidgetUI(player.isPlaying)
          }
        }
      }
    }

  private val audioDeviceCallback =
    object : AudioDeviceCallback() {
      override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
        super.onAudioDevicesAdded(addedDevices)
        val hasBluetooth =
          addedDevices?.any {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
              it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
          } == true

        if (
          hasBluetooth &&
            dataStore.get(ResumeOnBluetoothConnectKey, false) &&
            player.playbackState == Player.STATE_READY &&
            !player.isPlaying
        ) {
          player.play()
        }
        syncDeskBuddyPlaybackSignals()
      }

      override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
        super.onAudioDevicesRemoved(removedDevices)
        syncDeskBuddyPlaybackSignals()
      }
    }

  override fun startForegroundService(service: Intent): ComponentName? {
    return try {
      super.startForegroundService(service)
    } catch (e: Exception) {
      if (
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
          e is android.app.ForegroundServiceStartNotAllowedException
      ) {
        Timber.e(e, "Suppressed ForegroundServiceStartNotAllowedException in MusicService")
        null
      } else {
        throw e
      }
    }
  }

  override fun onCreate() {
    super.onCreate()
    isRunning = true
    ExternalRadioRegistry.bridge = spotifyQueueEngine

    setListener(
      object : Listener {
        override fun onForegroundServiceStartNotAllowedException() {
          Timber.tag(TAG)
            .e("ForegroundServiceStartNotAllowedException caught by MediaSessionService listener")
          reportException(
            Exception(
              "ForegroundServiceStartNotAllowedException caught by MediaSessionService listener"
            )
          )
        }
      }
    )

    playerInitialized.value = false
    initializeForegroundNotification()

    setMediaNotificationProvider(
      SonanceNotificationProvider(this, { NOTIFICATION_ID }, CHANNEL_ID, R.string.music_player)
        .apply { setSmallIcon(R.drawable.ic_launcher_nobg) }
    )

    audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
    isScreenOn = getSystemService(PowerManager::class.java)?.isInteractive ?: true
    connectivityManager = getSystemService()!!
    connectivityObserver = NetworkConnectivityObserver(this)
    audioQuality = getEffectiveAudioQuality()
    ipVersion = dataStore.get(IpVersionKey).toEnum(IpVersion.AUTO)
    playerVolume = MutableStateFlow(restorePlayerVolume(dataStore.get(PlayerVolumeKey, 1f)))

    player = createExoPlayer()
    _playerFlow.value = player
    player.addListener(this@MusicService)
    sleepTimer = SleepTimer(scope, player) { syncDeskBuddyPlaybackSignals() }
    player.addListener(sleepTimer)
    playerInitialized.value = true
    scrobbleHelper.startObservers()
    initDynamicIslandOverlay()
    Timber.tag(TAG).d("Player successfully initialized")

    focusAndWifiCoordinator.initialize()
    initializeMediaSession()

    registerReceiver(
      screenStateReceiver,
      IntentFilter().apply {
        addAction(Intent.ACTION_SCREEN_ON)
        addAction(Intent.ACTION_SCREEN_OFF)
      },
    )
    audioManager.registerAudioDeviceCallback(audioDeviceCallback, null)
    usbDacManager.register()

    initializeCast()
    observePlaybackPreferences()
    restorePersistedQueueIfEnabled()
    startBackgroundLoops()
    syncDeskBuddyPlaybackSignals()
  }

  private fun initializeForegroundNotification() {
    try {
      val nm = getSystemService(NotificationManager::class.java)
      nm?.createNotificationChannel(
        NotificationChannel(
          CHANNEL_ID,
          getString(R.string.music_player),
          NotificationManager.IMPORTANCE_LOW,
        )
      )
      val pending =
        PendingIntent.getActivity(
          this,
          0,
          Intent(this, MainActivity::class.java),
          PendingIntent.FLAG_IMMUTABLE,
        )
      val notification: Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
          .setContentTitle(getString(R.string.music_player))
          .setContentText("")
          .setSmallIcon(R.drawable.ic_launcher_nobg)
          .setContentIntent(pending)
          .setOngoing(true)
          .build()
      startForeground(NOTIFICATION_ID, notification)
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Failed to create foreground notification")
      reportException(e)
    }
    showAppActiveNotification(this)
  }

  private fun initializeMediaSession() {
    mediaLibrarySessionCallback.apply {
      service = this@MusicService
      toggleLike = ::toggleLike
      toggleStartRadio = ::toggleStartRadio
      toggleLibrary = ::toggleLibrary
      onAutomotiveConnected = { prefetchQueueArtwork() }
    }
    mediaSession =
      MediaLibrarySession.Builder(
          this,
          SessionArtworkPlayer(this, player),
          mediaLibrarySessionCallback,
        )
        .setSessionActivity(
          PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
          )
        )
        .setBitmapLoader(sessionBitmapLoader)
        .setCommandButtonsForMediaItems(automotiveItemActions())
        .build()

    player.repeatMode = dataStore.get(RepeatModeKey, REPEAT_MODE_OFF)
    if (dataStore.get(RememberShuffleAndRepeatKey, true)) {
      player.shuffleModeEnabled = dataStore.get(ShuffleModeKey, false)
    }
    repeatModeFlow.value = player.repeatMode
    shuffleStateFlow.value = player.shuffleModeEnabled

    val sessionToken = SessionToken(this, ComponentName(this, MusicService::class.java))
    val controllerFuture = MediaController.Builder(this, sessionToken).buildAsync()
    controllerFuture.addListener({ controllerFuture.get() }, MoreExecutors.directExecutor())
  }

  private fun observePlaybackPreferences() {
    scope.launch {
      eqProfileRepository.activeProfile.collect { profile ->
        if (profile != null) dspController.applyProfile(profile)
        else dspController.disableEqualizer()
      }
    }

    scope.launch {
      usbDacManager.activeDacFlow.collect {
        syncDeskBuddyPlaybackSignals()
        if (player.playbackState == Player.STATE_READY && player.isPlaying) {
          player.seekTo(player.currentPosition)
        }
      }
    }

    scope.launch {
      islandBluetoothTracker.telemetry.collect {
        syncDeskBuddyPlaybackSignals()
      }
    }

    observePref(EnableBitPerfectUsbDacKey, false) { enabled ->
      isBitPerfectEnabled = enabled
      if (player.playbackState == Player.STATE_READY && player.isPlaying) {
        player.seekTo(player.currentPosition)
      }
    }

    scope.launch {
      connectivityObserver.networkStatus.collect { isConnected ->
        isNetworkConnected.value = isConnected
        if (isConnected) recoveryHelper.onNetworkRestored()
        if (isConnected && player.isPlaying) {
          val mediaId = player.currentMetadata?.id
          if (mediaId != null && database.song(mediaId).first() != null) {
            scrobbleHelper.ensurePresenceManager()
          }
        }
      }
    }

    var isFirstQualityEmit = true
    scope.launch {
      dataStore.data
        .map { getEffectiveAudioQuality() }
        .distinctUntilChanged()
        .collect { newQuality ->
          val oldQuality = audioQuality
          audioQuality = newQuality
          if (isFirstQualityEmit) {
            isFirstQualityEmit = false
            Timber.tag(TAG).i("QUALITY INIT: $newQuality")
            return@collect
          }

          Timber.tag(TAG).i("QUALITY CHANGED: $oldQuality -> $newQuality")
          streamResolver.songUrlCache.clear()
          streamResolver.bypassExtensionForFallback.clear()
          streamResolver.activeExtensionProviderByMediaId.clear()
          streamResolver.activeExtensionUrlByMediaId.clear()
          streamResolver.excludedExtensionProvidersByMediaId.clear()
          streamResolver.excludedExtensionUrlsByMediaId.clear()
          val mediaId = player.currentMediaItem?.mediaId
          val currentIndex = player.currentMediaItemIndex
          val currentPosition = player.currentPosition
          val wasPlaying = player.isPlaying

          if (mediaId != null && !mediaId.isLocalMediaId() && currentIndex >= 0) {
            streamResolver.bypassCacheForQualityChange.add(mediaId)
            player.stop()
            withContext(Dispatchers.IO) { runCatching { playerCache.removeResource(mediaId) } }
            reprepareAtPosition(currentIndex, currentPosition, wasPlaying)
          }
          preloadUpcomingItems()
        }
    }

    scope.launch {
      dataStore.data
        .map {
          runCatching { it[IpVersionKey] }.getOrNull()?.toEnum(IpVersion.AUTO) ?: IpVersion.AUTO
        }
        .distinctUntilChanged()
        .collect { newIpVersion ->
          val oldIpVersion = ipVersion
          ipVersion = newIpVersion
          if (isFirstQualityEmit) return@collect
          Timber.tag(TAG).i("IP VERSION CHANGED: $oldIpVersion -> $newIpVersion")
          val mediaId = player.currentMediaItem?.mediaId ?: return@collect
          streamResolver.songUrlCache.remove("${mediaId}_${audioQuality.name}")
          reprepareAtPosition(
            player.currentMediaItemIndex,
            player.currentPosition,
            player.isPlaying,
          )
        }
    }

    combine(playerVolume, isMuted) { volume, muted -> if (muted) 0f else volume }
      .collectLatest(scope) { player.volume = it }

    currentSong.debounce(1000).collect(scope) {
      updateNotification()
      updateWidgetUI(player.isPlaying)
    }

    scope.launch {
      deskBuddyController.uiState
        .map { snap ->
          listOf(
            snap.level,
            snap.mood,
            snap.animation,
            snap.state.furPalette,
            snap.state.modelStyle,
            snap.state.catName,
            snap.resolvedProps,
          )
        }
        .distinctUntilChanged()
        .drop(1)
        .collect {
          updateDeskBuddyWidgetOnly()
        }
    }

    combine(
        currentMediaMetadata.distinctUntilChangedBy { it?.id },
        dataStore.data
          .map { prefs ->
            val showLyrics = runCatching { prefs[ShowLyricsKey] }.getOrNull() ?: false
            val dynamicIslandEnabled =
              runCatching { prefs[DynamicIslandEnabledKey] }.getOrNull() ?: false
            val shouldLoad = showLyrics || dynamicIslandEnabled
            shouldLoad to showLyrics
          }
          .distinctUntilChanged(),
      ) { mediaMetadata, flags ->
        mediaMetadata to flags
      }
      .collectLatest(scope) { (mediaMetadata, flags) ->
        val (shouldLoad, showLyrics) = flags
        if (!shouldLoad || mediaMetadata == null) return@collectLatest
        val existing = database.lyrics(mediaMetadata.id).first()
        if (
          existing == null ||
            existing.lyrics.isBlank() ||
            existing.lyrics == LyricsEntity.LYRICS_NOT_FOUND
        ) {
          val lyricsWithProvider = lyricsHelper.getLyrics(mediaMetadata)
          val fetched = lyricsWithProvider.lyrics?.trim().orEmpty()
          if (fetched.isNotBlank() && fetched != LyricsEntity.LYRICS_NOT_FOUND) {
            database.query {
              upsert(
                LyricsEntity(
                  id = mediaMetadata.id,
                  lyrics = fetched,
                  provider = lyricsWithProvider.providerName,
                )
              )
            }
          } else if (existing == null && showLyrics) {
            database.query {
              upsert(
                LyricsEntity(
                  id = mediaMetadata.id,
                  lyrics = LyricsEntity.LYRICS_NOT_FOUND,
                  provider = lyricsWithProvider.providerName,
                )
              )
            }
          }
        }
      }

    observePref(SpatialAudioKey, false) { spatialAudioEnabled ->
      val width = if (spatialAudioEnabled) SPATIAL_AUDIO_WIDTH else 1f
      playerStereoWideners.values.forEach { it.width = width }
    }

    dataStore.data
      .map { prefs ->
        (runCatching { prefs[SkipSilenceKey] }.getOrNull() ?: false) to
          (runCatching { prefs[SkipSilenceInstantKey] }.getOrNull() ?: false)
      }
      .distinctUntilChanged()
      .collectLatest(scope) { (skipSilence, instantSkip) ->
        player.skipSilenceEnabled = skipSilence
        automixEngine.setSecondarySkipSilence(skipSilence)
        val enableInstant = skipSilence && instantSkip
        instantSilenceSkipEnabled.value = enableInstant
        playerSilenceProcessors.values.forEach { processor ->
          processor.instantModeEnabled = enableInstant
          if (!enableInstant) processor.resetTracking()
        }
        if (!enableInstant) silenceSkipJob?.cancel()
      }

    combine(
        dataStore.data.map { runCatching { it[AudioOffload] }.getOrNull() ?: false },
        dataStore.data.map { runCatching { it[CrossfadeEnabledKey] }.getOrNull() ?: false },
      ) { offloadPref, crossfadeEnabled ->
        if (crossfadeEnabled) false else offloadPref
      }
      .distinctUntilChanged()
      .collectLatest(scope) { useOffload ->
        player.setOffloadEnabled(useOffload)
        automixEngine.setSecondaryOffloadEnabled(useOffload)
      }

    combine(
        dataStore.data.map { prefs ->
          Triple(
            prefs[CrossfadeEnabledKey] ?: false,
            prefs[CrossfadeDurationKey] ?: 5f,
            prefs[CrossfadeGaplessKey] ?: true,
          )
        },
        listenTogetherManager.roomState,
      ) { (enabled, duration, gapless), roomState ->
        Triple(enabled && roomState == null, duration, gapless)
      }
      .distinctUntilChanged()
      .collect(scope) { (enabled, duration, gapless) ->
        automixEngine.onCrossfadePreferenceChanged(enabled, duration, gapless)
      }

    observePref(ForceOpusKey, true) { YTPlayerUtils.forceOpusEnabled = it }
    observePref(AutomixCrossfadeKey, false) { automixEngine.onAutomixPreferenceChanged(it) }
    observePref(RepeatModeKey, REPEAT_MODE_OFF) { cachedRepeatMode = it }
    observePref(ShuffleModeKey, false) { cachedShuffleEnabled = it }

    scope.launch {
      dataStore.data
        .map { prefs ->
          val dataSaver = prefs[DataSaverEnabledKey] ?: false
          val preload = runCatching { prefs[PreloadNextSongEnabledKey] }.getOrNull() ?: true
          val preloadLyrics = runCatching { prefs[PreloadLyricsEnabledKey] }.getOrNull() ?: true
          Triple(dataSaver, !dataSaver && preload, !dataSaver && preloadLyrics)
        }
        .distinctUntilChanged()
        .collect { (dataSaver, effectivePreload, effectivePreloadLyrics) ->
          cachedPreloadEnabled = effectivePreload
          cachedPreloadLyrics = effectivePreloadLyrics
          if (dataSaver || !effectivePreload) {
            streamResolver.cancelPreload()
          }
          scrobbleHelper.ensurePresenceManager()
        }
    }

    observePref(PreloadNextSongLimitKey, 1) { cachedPreloadLimit = it }
    observePref(PersistentQueueKey, true) { cachedPersistentQueueEnabled = it }
    observePref(StopMusicOnTaskClearKey, false) { cachedStopMusicOnTaskClear = it }

    observePref(MaxSongCacheSizeKey, 128) { sizeMb ->
      playerCacheEvictor.maxBytes = if (sizeMb < 0) Long.MAX_VALUE else sizeMb * 1024L * 1024L
      withContext(Dispatchers.IO) { runCatching { playerCacheEvictor.applyNow(playerCache) } }
    }
  }

  private fun <T> observePref(
    key: Preferences.Key<T>,
    defaultValue: T,
    onChanged: suspend (T) -> Unit,
  ) {
    scope.launch {
      dataStore.data
        .map { runCatching { it[key] }.getOrNull() ?: defaultValue }
        .distinctUntilChanged()
        .collect { onChanged(it) }
    }
  }

  private fun reprepareAtPosition(index: Int, positionMs: Long, resumePlaying: Boolean) {
    player.stop()
    player.seekTo(index, positionMs)
    player.prepare()
    if (player.playWhenReady || resumePlaying) {
      player.play()
    }
  }

  private fun restorePersistedQueueIfEnabled() {
    if (!dataStore.get(PersistentQueueKey, true)) {
      queueRestored = true
      return
    }
    scope.launch(Dispatchers.IO) {
      playerInitialized.first { it }
      if (!isActive) return@launch
      val restored = persistenceHelper.readPersistedFiles()

      withContext(Dispatchers.Main) {
        if (!isActive) return@withContext
        restored.automix?.let { automix ->
          runCatching { automixItems.value = automix.items.map { it.toMediaItem() } }
        }
        restored.playerState?.let { state ->
          playerVolume.value = restorePlayerVolume(state.volume)
        }
        val persistQueue = restored.queue
        if (persistQueue != null && !queueTakenOver) {
          runCatching {
            val loadedQueue = persistQueue.toQueue()
            restoredQueue = loadedQueue
            playQueue(
                queue = loadedQueue,
                playWhenReady = false,
                restoredShuffledIndices = persistQueue.shuffledIndices,
              )
              .join()
            val playerState = restored.playerState
            if (
              !queueTakenOver &&
                playerState != null &&
                playerState.currentMediaItemIndex < player.mediaItemCount
            ) {
              player.seekTo(playerState.currentMediaItemIndex, playerState.currentPosition)
            }
            currentMediaMetadata.value = player.currentMetadata
            currentPlayingMediaId = player.currentMediaItem?.mediaId ?: player.currentMetadata?.id
          }
            .onFailure { Timber.tag(TAG).w(it, "Failed to restore persisted queue into player") }
        }
        queueRestored = true
      }
    }
  }

  private fun startBackgroundLoops() {
    scope.launch {
      while (isActive) {
        delay(15.seconds)
        if (cachedPersistentQueueEnabled && player.isPlaying) saveQueueToDisk(async = true)
      }
    }
    scope.launch {
      while (isActive) {
        delay(PODCAST_SAVE_INTERVAL_MS)
        if (player.isPlaying) {
          podcastHelper.savePodcastPosition()
          podcastHelper.reportEpisodeProgress(paused = false)
        }
      }
    }
    scope.launch { PodcastProgress.speed.collect { podcastHelper.applyEpisodeSpeed() } }
  }

  internal suspend fun awaitQueueRestored() {
    withTimeoutOrNull(QUEUE_RESTORE_WAIT_MS) { while (!queueRestored) delay(100) }
  }

  internal fun releaseQueueToSession() {
    queueTakenOver = true
    loadMoreJob?.cancel()
    queueGeneration++
    currentQueue = EmptyQueue
  }

  internal suspend fun warmArtwork(artworkUri: Uri?) {
    if (artworkUri == null) return
    warmProviderArtwork(artworkUri)
    withTimeoutOrNull(ARTWORK_WARM_TIMEOUT_MS) {
      runCatching { sessionBitmapLoader.loadBitmap(artworkUri).await() }
    }
  }

  private fun hasActivePlaybackIntent(): Boolean =
    player.isPlaying ||
      (player.playWhenReady &&
        player.playbackState != Player.STATE_ENDED &&
        !(player.playbackState == STATE_IDLE && player.playerError != null))

  private fun initDynamicIslandOverlay() {
    if (dynamicIslandController != null) return
    runCatching { islandBluetoothTracker.start() }
    val controller =
      DynamicIslandOverlayController(
        context = this,
        scope = scope,
        callbacks =
          object : DynamicIslandOverlayController.Callbacks {
            override fun onPlayPause() {
              if (!::player.isInitialized) return
              if (hasActivePlaybackIntent()) {
                player.pause()
              } else {
                if (player.playbackState == Player.STATE_ENDED) player.seekTo(0, 0)
                if (
                  player.playbackState == STATE_IDLE || player.playbackState == Player.STATE_ENDED
                ) {
                  player.prepare()
                }
                player.play()
              }
            }

            override fun onSkipNext() {
              if (!::player.isInitialized) return
              if (player.hasNextMediaItem()) player.seekToNextMediaItem() else player.seekToNext()
            }

            override fun onSkipPrevious() {
              if (!::player.isInitialized) return
              when {
                player.currentPosition > 3000L -> player.seekTo(0L)
                player.hasPreviousMediaItem() -> player.seekToPreviousMediaItem()
                else -> player.seekToPrevious()
              }
            }

            override fun onSeekTo(positionMs: Long) {
              if (::player.isInitialized) player.seekTo(positionMs)
            }

            override fun onToggleLike() = toggleLike()

            override fun onToggleShuffle() {
              if (::player.isInitialized) player.shuffleModeEnabled = !player.shuffleModeEnabled
            }

            override fun onToggleRepeat() {
              if (!::player.isInitialized) return
              player.repeatMode =
                when (player.repeatMode) {
                  REPEAT_MODE_OFF -> REPEAT_MODE_ALL
                  REPEAT_MODE_ALL -> REPEAT_MODE_ONE
                  else -> REPEAT_MODE_OFF
                }
            }

            override fun onToggleMute() = toggleMute()

            override fun onCycleSleepTimer() {
              if (!::sleepTimer.isInitialized) return
              when {
                sleepTimer.pauseWhenSongEnd -> sleepTimer.clear()
                sleepTimer.triggerTime > 0L -> {
                  val remainingMs = sleepTimer.triggerTime - System.currentTimeMillis()
                  if (remainingMs > 20L * 60_000L) sleepTimer.start(-1) else sleepTimer.start(30)
                }
                else -> sleepTimer.start(15)
              }
            }

            override fun getPositionMs(): Long =
              if (::player.isInitialized) player.currentPosition else 0L

            override fun getDurationMs(): Long = if (::player.isInitialized) player.duration else 0L

            override fun getSleepTimerSummary(): String? {
              if (!::sleepTimer.isInitialized || !sleepTimer.isActive) return null
              if (sleepTimer.pauseWhenSongEnd) return "Akhir"
              val remainingMs =
                (sleepTimer.triggerTime - System.currentTimeMillis()).coerceAtLeast(0L)
              val mins = ((remainingMs + 59_999L) / 60_000L).coerceAtLeast(1L)
              return "${mins}m"
            }

            override fun getActiveDownloadSummary(): Pair<Int, Float> {
              val active = downloadUtil.downloadManager.currentDownloads
              if (active.isEmpty()) return 0 to 0f
              val avgPct =
                active
                  .map { dl ->
                    dl.percentDownloaded.let { if (it < 0f) 0f else it.coerceIn(0f, 100f) }
                  }
                  .average()
                  .toFloat()
              return active.size to avgPct
            }
          },
      )
    dynamicIslandController = controller
    controller.start()
    observeDynamicIslandState(controller)
  }

  private fun observeDynamicIslandState(controller: DynamicIslandOverlayController) {
    scope.launch {
      val formatPairFlow = combine(currentFormat, liveAudioFormatFlow) { fmt, live -> fmt to live }
      val mediaFlow =
        combine(
          currentMediaMetadata,
          islandPlaybackStateFlow,
          currentSong,
          formatPairFlow,
          currentLyrics,
        ) { meta, playback, song, fmtPair, lyrics ->
          Triple(
            meta,
            playback,
            Triple(
              song?.song?.liked == true,
              fmtPair,
              lyrics?.lyrics to (song?.song?.lyricsOffset?.toLong() ?: 0L),
            ),
          )
        }
      val controlFlow =
        combine(
          isMuted,
          shuffleStateFlow,
          repeatModeFlow,
          usbDacManager.activeDacFlow,
          islandBluetoothTracker.telemetry,
        ) { muted, shuffle, repeat, dacState, bt ->
          val outputLabel =
            when {
              dacState is DacDeviceState.Connected ->
                dacState.device.productName?.takeIf { it.isNotBlank() } ?: "USB DAC"
              bt.isConnected -> {
                val name = bt.deviceName?.takeIf { it.isNotBlank() } ?: "Bluetooth"
                if (bt.hasNamedCodec) "$name · ${bt.codecName}" else name
              }
              else -> null
            }
          Triple(muted, shuffle to repeat, outputLabel)
        }
      combine(mediaFlow, controlFlow, downloadUtil.downloads) { media, ctrl, dlMap ->
          val activeDownloads =
            dlMap.values.filter {
              it.state == Download.STATE_DOWNLOADING || it.state == Download.STATE_QUEUED
            }
          val avgDl =
            if (activeDownloads.isEmpty()) 0f
            else {
              activeDownloads
                .map { it.percentDownloaded.let { p -> if (p < 0f) 0f else p.coerceIn(0f, 100f) } }
                .average()
                .toFloat()
            }
          Triple(media, ctrl, activeDownloads.size to avgDl)
        }
        .collect { (media, ctrl, dlSummary) ->
          controller.updateTrackState(
            mediaMetadata = media.first,
            isPlaying = media.second.first,
            isBuffering = media.second.second,
            isLiked = media.third.first,
            shuffleEnabled = ctrl.second.first,
            repeatMode = ctrl.second.second,
            isMuted = ctrl.first,
            formatEntity = media.third.second.first,
            liveFormat = media.third.second.second,
            lyricsText = media.third.third.first,
            lyricsOffsetMs = media.third.third.second,
            outputLabel = ctrl.third,
            activeDownloadCount = dlSummary.first,
            activeDownloadPercent = dlSummary.second,
          )
        }
    }
  }

  private fun restorePlayerVolume(volume: Float): Float =
    if (volume.isNaN() || volume <= 0f) 1f else volume.coerceAtMost(1f)

  fun toggleMute() {
    val newMutedState = !isMuted.value
    isMuted.value = newMutedState
    player.volume = if (newMutedState) 0f else playerVolume.value
    if (::player.isInitialized) updateWidgetUI(player.isPlaying)
  }

  fun setMuted(muted: Boolean) {
    isMuted.value = muted
    player.volume = if (muted) 0f else playerVolume.value
    if (::player.isInitialized) updateWidgetUI(player.isPlaying)
  }

  fun setPreferredAudioDevice(deviceId: Int?) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      val deviceInfo =
        audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).find { it.id == deviceId }
      player.setPreferredAudioDevice(deviceInfo)
      preferredDeviceId = deviceId
    }
  }

  private fun createExoPlayer(): ExoPlayer {
    val eqProcessor = CustomEqualizerAudioProcessor().also { dspController.addAudioProcessor(it) }
    val duckProcessor = AutomixDuckAudioProcessor()
    val silenceProcessor = SilenceDetectorAudioProcessor { handleLongSilenceDetected() }
    val stereoWidener = StereoWidenerAudioProcessor()

    runBlocking {
      val skipSilence = dataStore.get(SkipSilenceKey, false)
      val instantSkip = dataStore.get(SkipSilenceInstantKey, false)
      silenceProcessor.instantModeEnabled = skipSilence && instantSkip
      stereoWidener.width = if (dataStore.get(SpatialAudioKey, false)) SPATIAL_AUDIO_WIDTH else 1f
    }

    val created =
      ExoPlayer.Builder(this)
        .setMediaSourceFactory(streamResolver.createMediaSourceFactory())
        .setRenderersFactory(
          createRenderersFactory(eqProcessor, silenceProcessor, duckProcessor, stereoWidener)
        )
        .setLoadControl(
          DefaultLoadControl.Builder()
            .setBufferDurationsMs(60_000, 90_000, 150, 500)
            .setTargetBufferBytes(24 * 1024 * 1024)
            .setPrioritizeTimeOverSizeThresholds(false)
            .build()
        )
        .setHandleAudioBecomingNoisy(true)
        .setWakeMode(C.WAKE_MODE_NETWORK)
        .setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build(),
          false,
        )
        .setSeekBackIncrementMs(5000)
        .setSeekForwardIncrementMs(5000)
        .setDeviceVolumeControlEnabled(true)
        .build()

    playerSilenceProcessors[created] = silenceProcessor
    playerDuckProcessors[created] = duckProcessor
    playerStereoWideners[created] = stereoWidener
    playerEqProcessors[created] = eqProcessor

    created.apply {
      runBlocking {
        val offload = dataStore.get(AudioOffload, false)
        val crossfade = dataStore.get(CrossfadeEnabledKey, false)
        setOffloadEnabled(if (crossfade) false else offload)
        skipSilenceEnabled = dataStore.get(SkipSilenceKey, false)
      }
      addAnalyticsListener(PlaybackStatsListener(false, this@MusicService))
    }
    return created
  }

  private fun createRenderersFactory(
    eqProcessor: CustomEqualizerAudioProcessor,
    silenceProcessor: SilenceDetectorAudioProcessor,
    duckProcessor: AutomixDuckAudioProcessor,
    stereoWidener: StereoWidenerAudioProcessor,
  ) =
    object : DefaultRenderersFactory(this) {
        override fun buildAudioSink(
          context: Context,
          enableFloatOutput: Boolean,
          enableAudioTrackPlaybackParams: Boolean,
        ): AudioSink {
          val defaultSink =
            DefaultAudioSink.Builder(this@MusicService)
              .setEnableFloatOutput(enableFloatOutput)
              .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
              .setAudioProcessorChain(
                DefaultAudioSink.DefaultAudioProcessorChain(
                  arrayOf(eqProcessor, duckProcessor, silenceProcessor, stereoWidener),
                  SilenceSkippingAudioProcessor(2_000_000, 20_000, 256),
                  SonicAudioProcessor(),
                )
              )
              .build()

          val usbSink =
            UsbDacAudioSink(
              driver = usbAudioDriver,
              dacConnectionProvider = {
                usbDacManager.activeDacFlow.value as? DacDeviceState.Connected
              },
            )

          return AudioSinkSelector.createRoutingSink(
            defaultAudioSink = defaultSink,
            usbDacAudioSink = usbSink,
            isBitPerfectActive = {
              isBitPerfectEnabled && usbDacManager.activeDacFlow.value is DacDeviceState.Connected
            },
          )
        }
      }
      .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)

  fun clearPersistedQueueFiles(): Boolean = persistenceHelper.clearPersistedQueueFiles()

  fun hasAudioFocusForPlayback(): Boolean = focusAndWifiCoordinator.hasAudioFocus

  private fun isCarConnected(): Boolean =
    ::mediaSession.isInitialized &&
      mediaSession.connectedControllers.any { it.packageName in AUTOMOTIVE_PACKAGES }

  private fun automotiveItemActions(): List<CommandButton> =
    listOf(
      CommandButton.Builder(CommandButton.ICON_HEART_UNFILLED)
        .setDisplayName(getString(R.string.action_like))
        .setIconUri(resourceUri(R.drawable.favorite_border))
        .setSessionCommand(MediaSessionConstants.CommandItemLike)
        .build(),
      CommandButton.Builder(CommandButton.ICON_PLAYLIST_ADD)
        .setDisplayName(getString(R.string.play_next))
        .setIconUri(resourceUri(R.drawable.playlist_play))
        .setSessionCommand(MediaSessionConstants.CommandItemPlayNext)
        .build(),
      CommandButton.Builder(CommandButton.ICON_UNDEFINED)
        .setDisplayName(getString(R.string.remove_from_continue_listening))
        .setIconUri(resourceUri(R.drawable.close))
        .setSessionCommand(MediaSessionConstants.CommandItemDismiss)
        .build(),
      CommandButton.Builder(CommandButton.ICON_UNDEFINED)
        .setDisplayName(getString(R.string.follow))
        .setIconUri(resourceUri(R.drawable.favorite_border))
        .setSessionCommand(MediaSessionConstants.CommandItemFollow)
        .build(),
      CommandButton.Builder(CommandButton.ICON_UNDEFINED)
        .setDisplayName(getString(R.string.unfollow))
        .setIconUri(resourceUri(R.drawable.favorite))
        .setSessionCommand(MediaSessionConstants.CommandItemUnfollow)
        .build(),
    )

  private fun resourceUri(@DrawableRes id: Int): Uri =
    Uri.Builder()
      .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
      .authority(resources.getResourcePackageName(id))
      .appendPath(resources.getResourceTypeName(id))
      .appendPath(resources.getResourceEntryName(id))
      .build()

  private fun updateNotification() {
    if (!::mediaSession.isInitialized) return
    if (isCurrentEpisode) {
      mediaSession.setCustomLayout(episodePlayerButtons())
      return
    }
    val isLiked = currentSong.value?.song?.liked == true
    mediaSession.setCustomLayout(
      listOf(
        CommandButton.Builder()
          .setDisplayName(
            getString(if (isLiked) R.string.action_remove_like else R.string.action_like)
          )
          .setIconResId(if (isLiked) R.drawable.ic_heart else R.drawable.ic_heart_outline)
          .setSessionCommand(CommandToggleLike)
          .setEnabled(currentSong.value != null)
          .build(),
        CommandButton.Builder()
          .setDisplayName(
            getString(
              if (player.shuffleModeEnabled) R.string.action_shuffle_off
              else R.string.action_shuffle_on
            )
          )
          .setIconResId(
            if (player.shuffleModeEnabled) R.drawable.shuffle_on else R.drawable.shuffle
          )
          .setSessionCommand(CommandToggleShuffle)
          .build(),
        CommandButton.Builder()
          .setDisplayName(
            getString(
              when (player.repeatMode) {
                REPEAT_MODE_OFF -> R.string.repeat_mode_off
                REPEAT_MODE_ONE -> R.string.repeat_mode_one
                REPEAT_MODE_ALL -> R.string.repeat_mode_all
                else -> throw IllegalStateException()
              }
            )
          )
          .setIconResId(
            when (player.repeatMode) {
              REPEAT_MODE_OFF -> R.drawable.repeat
              REPEAT_MODE_ONE -> R.drawable.repeat_one_on
              REPEAT_MODE_ALL -> R.drawable.repeat_on
              else -> throw IllegalStateException()
            }
          )
          .setSessionCommand(CommandToggleRepeatMode)
          .build(),
        CommandButton.Builder()
          .setDisplayName(getString(R.string.start_radio))
          .setIconResId(R.drawable.radio)
          .setSessionCommand(CommandToggleStartRadio)
          .setEnabled(currentSong.value != null)
          .build(),
      )
    )
  }

  private fun episodePlayerButtons(): List<CommandButton> =
    listOf(
      CommandButton.Builder()
        .setDisplayName(getString(R.string.episode_skip_back))
        .setIconResId(R.drawable.replay)
        .setSessionCommand(MediaSessionConstants.CommandEpisodeSkipBack)
        .build(),
      CommandButton.Builder()
        .setDisplayName(getString(R.string.episode_skip_forward))
        .setIconResId(R.drawable.fast_forward)
        .setSessionCommand(MediaSessionConstants.CommandEpisodeSkipForward)
        .build(),
      CommandButton.Builder()
        .setDisplayName(PodcastProgress.speedLabel(PodcastProgress.speed.value))
        .setIconResId(speedIcon(PodcastProgress.speed.value))
        .setSessionCommand(MediaSessionConstants.CommandEpisodeSpeed)
        .build(),
    )

  private fun speedIcon(speed: Float): Int =
    when (speed) {
      0.75f -> R.drawable.speed_0_75x
      1f -> R.drawable.speed_1x
      1.25f -> R.drawable.speed_1_25x
      1.5f -> R.drawable.speed_1_5x
      1.75f -> R.drawable.speed_1_75x
      2f -> R.drawable.speed_2x
      else -> R.drawable.speed
    }

  private suspend fun recoverSong(
    mediaId: String,
    playbackData: PlaybackData? = null,
    isOfflinePlayback: Boolean = false,
  ) {
    val song = database.song(mediaId).first()
    val mediaMetadata =
      withContext(Dispatchers.Main) { player.findNextMediaItemById(mediaId)?.metadata } ?: return
    val duration =
      song?.song?.duration?.takeIf { it != -1 }
        ?: mediaMetadata.duration.takeIf { it != -1 }
        ?: if (isOfflinePlayback) -1
        else
          (playbackData?.videoDetails
              ?: YTPlayerUtils.playerResponseForMetadata(mediaId, null).getOrNull()?.videoDetails)
            ?.lengthSeconds
            ?.toInt() ?: -1

    database.query {
      if (song == null) {
        insert(mediaMetadata.copy(duration = duration))
      } else {
        var updatedSong = song.song
        if (song.song.duration == -1) updatedSong = updatedSong.copy(duration = duration)
        if (song.song.isVideo != mediaMetadata.isVideoSong) {
          updatedSong = updatedSong.copy(isVideo = mediaMetadata.isVideoSong)
        }
        if (updatedSong != song.song) update(updatedSong)
      }
    }

    if (!isOfflinePlayback && !database.hasRelatedSongs(mediaId)) {
      val relatedEndpoint =
        YouTube.next(WatchEndpoint(videoId = mediaId)).getOrNull()?.relatedEndpoint ?: return
      val relatedPage = YouTube.related(relatedEndpoint).getOrNull() ?: return
      database.query {
        relatedPage.songs
          .map(SongItem::toMediaMetadata)
          .onEach(::insert)
          .map { RelatedSongMap(songId = mediaId, relatedSongId = it.id) }
          .forEach(::insert)
      }
    }
  }

  fun playQueue(
    queue: Queue,
    playWhenReady: Boolean = true,
    restoredShuffledIndices: List<Int>? = null,
  ): Job {
    if (!scope.isActive) scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    if (!playerInitialized.value) {
      Timber.tag(TAG).w("playQueue called before player initialization, queuing request")
      return scope.launch {
        playerInitialized.first { it }
        playQueue(queue, playWhenReady, restoredShuffledIndices).join()
      }
    }

    queueGeneration++
    loadMoreJob?.cancel()
    loadMoreJob = null
    streamResolver.cancelPreload()
    currentQueue = queue
    queueTitle = null
    if (queue.isBoundedCollectionQueue()) {
      automixItems.value = emptyList()
    }
    if (!dataStore.get(PersistentShuffleAcrossQueuesKey, false)) {
      player.shuffleModeEnabled = false
    }

    originalQueueSize = 0
    queue.preloadItem?.let { preload ->
      currentPlayingMediaId = preload.id
      player.setMediaItem(preload.toMediaItem())
      player.playWhenReady = playWhenReady
      player.prepare()
      if (playWhenReady) player.play()
    }

    val currentGeneration = queueGeneration
    val queueErrorHandler = CoroutineExceptionHandler { _, throwable ->
      Timber.tag(TAG).e(throwable, "playQueue failed")
    }
    return scope.launch(queueErrorHandler) {
      val initialStatus =
        withContext(Dispatchers.IO) {
          queue
            .getInitialStatus()
            .filterExplicit(dataStore.get(HideExplicitKey, false))
            .filterVideoSongs(
              dataStore.get(HideVideoSongsKey, false) || dataStore.get(DataSaverEnabledKey, false)
            )
        }
      if (queueGeneration != currentGeneration) return@launch
      if (initialStatus.title != null) queueTitle = initialStatus.title
      if (initialStatus.items.isEmpty()) return@launch

      originalQueueSize = initialStatus.items.size
      val safeIndex =
        initialStatus.mediaItemIndex.coerceIn(0, (initialStatus.items.size - 1).coerceAtLeast(0))

      if (queue.preloadItem != null) {
        player.addMediaItems(0, initialStatus.items.subList(0, safeIndex))
        player.addMediaItems(
          initialStatus.items.subList(
            (safeIndex + 1).coerceAtMost(initialStatus.items.size),
            initialStatus.items.size,
          )
        )
        resyncCastQueueIfCasting()
      } else {
        currentPlayingMediaId = initialStatus.items.getOrNull(safeIndex)?.mediaId
        player.setMediaItems(initialStatus.items, safeIndex, initialStatus.position)
        player.playWhenReady = playWhenReady
        player.prepare()
        if (playWhenReady) player.play()
      }

      if (player.shuffleModeEnabled) {
        if (
          restoredShuffledIndices != null && restoredShuffledIndices.size == player.mediaItemCount
        ) {
          persistenceHelper.applyRestoredShuffleOrder(
            player,
            restoredShuffledIndices,
            shuffleOrderVersion,
          )
        } else {
          applyShuffleOrder(
            player.currentMediaItemIndex,
            player.mediaItemCount,
            dataStore.get(ShufflePlaylistFirstKey, false),
          )
        }
      }
      podcastHelper.queueNextEpisodeIfLast()
      maybeLoadNextQueuePage(Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED)
    }
  }

  private fun resyncCastQueueIfCasting() {
    if (castConnectionHandler?.isCasting?.value == true) {
      castConnectionHandler?.loadCurrentMedia()
    }
  }

  private var isStartingRadioSeamlessly = false

  fun startRadioSeamlessly(jumpToFirst: Boolean = false) {
    if (!playerInitialized.value) {
      Timber.tag(TAG).w("startRadioSeamlessly called before player initialization")
      return
    }

    val currentMediaMetadata =
      player.currentMetadata
        ?: player.currentMediaItem?.metadata
        ?: (if (player.mediaItemCount > 0)
          player
            .getMediaItemAt(player.currentMediaItemIndex.coerceIn(0, player.mediaItemCount - 1))
            .metadata
        else null)
        ?: return

    val currentMediaId = currentMediaMetadata.id
    if (isStartingRadioSeamlessly) return
    isStartingRadioSeamlessly = true

    scope.launch(SilentHandler) {
      try {
        val currentQueuedIds =
          (0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId }.toSet() +
            currentMediaId
        val radioQueue = YouTubeQueue.radio(currentMediaMetadata)
        val fetchedItems =
          fetchRadioFallbackItems(
            radioQueue = radioQueue,
            seedId = currentMediaId,
            seedMetadata = currentMediaMetadata,
            excludeIds = currentQueuedIds,
            allowPopularFallback = true,
          )

        var radioItems = fetchedItems.filter { it.mediaId != currentMediaId }
        if (radioItems.isEmpty() && fetchedItems.isNotEmpty()) {
          radioItems = fetchedItems
        }

        if (radioItems.isNotEmpty()) {
          val currentIdx = player.currentMediaItemIndex
          val itemCount = player.mediaItemCount
          if (itemCount > currentIdx + 1) {
            player.removeMediaItems(currentIdx + 1, itemCount)
          }
          player.addMediaItems(currentIdx + 1, radioItems)
          if (player.shuffleModeEnabled) {
            applyShuffleOrder(
              player.currentMediaItemIndex,
              player.mediaItemCount,
              dataStore.get(ShufflePlaylistFirstKey, false),
            )
          }
          if (jumpToFirst) {
            player.seekToDefaultPosition(currentIdx + 1)
            player.prepare()
            player.play()
          }

          queueGeneration++
          loadMoreJob?.cancel()
          loadMoreJob = null
          currentQueue = radioQueue
        }
      } catch (e: Exception) {
        Timber.tag(TAG).e(e, "Error in startRadioSeamlessly")
      } finally {
        isStartingRadioSeamlessly = false
      }
    }
  }

  private suspend fun fetchRadioFallbackItems(
    radioQueue: YouTubeQueue,
    seedId: String,
    seedMetadata: MediaMetadata?,
    excludeIds: Set<String> = setOf(seedId),
    allowPopularFallback: Boolean,
  ): List<MediaItem> =
    withContext(Dispatchers.IO) {
      val isPodcastSeed =
        seedMetadata?.musicVideoType ==
          WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig
            .MUSIC_VIDEO_TYPE_PODCAST_EPISODE
      var fetchedItems =
        if (!isPodcastSeed) {
          spotifyQueueEngine
            .loadInitialRadio(
              seed = seedMetadata,
              videoId = seedId,
              excludeIds = excludeIds,
            )
            ?.items
            .orEmpty()
        } else {
          emptyList()
        }

      if (fetchedItems.isEmpty()) {
        fetchedItems = runCatching {
          radioQueue
            .getInitialStatus()
            .filterExplicit(dataStore.get(HideExplicitKey, false))
            .filterVideoSongs(
              dataStore.get(HideVideoSongsKey, false) || dataStore.get(DataSaverEnabledKey, false)
            )
            .items
        }
          .getOrDefault(emptyList())
      }

      if (fetchedItems.isEmpty() && seedId.isNotBlank() && !seedId.startsWith("addon_")) {
        fetchedItems =
          runCatching {
              val nextResult = YouTube.next(WatchEndpoint(videoId = seedId)).getOrNull()
              nextResult
                ?.relatedEndpoint
                ?.let { related ->
                  YouTube.related(related).getOrNull()?.songs?.map { it.toMediaItem() }
                }
                .orEmpty()
            }
            .getOrDefault(emptyList())
      }

      if (fetchedItems.isEmpty()) {
        fetchedItems =
          runCatching {
              val artistName = seedMetadata?.artists?.firstOrNull()?.name.orEmpty()
              val query =
                if (artistName.isNotBlank()) "$artistName songs" else seedMetadata?.title.orEmpty()
              if (query.isNotBlank()) {
                val searchResult =
                  YouTube.search(query, YouTube.SearchFilter.FILTER_SONG).getOrNull()
                    ?: YouTube.search(query, YouTube.SearchFilter.FILTER_VIDEO).getOrNull()
                searchResult
                  ?.items
                  ?.filterIsInstance<SongItem>()
                  ?.map { it.toMediaItem() }
                  .orEmpty()
              } else {
                emptyList()
              }
            }
            .getOrDefault(emptyList())
      }

      if (fetchedItems.isEmpty() && allowPopularFallback) {
        fetchedItems =
          runCatching {
              YouTube.search("popular songs", YouTube.SearchFilter.FILTER_SONG)
                .getOrNull()
                ?.items
                ?.filterIsInstance<SongItem>()
                ?.map { it.toMediaItem() }
                .orEmpty()
            }
            .getOrDefault(emptyList())
      }

      fetchedItems
    }

  fun getAutomixAlbum(albumId: String) {
    val queuedIds =
      if (::player.isInitialized && Looper.myLooper() == player.applicationLooper) {
        player.mediaItems.map { it.mediaId }.toSet()
      } else emptySet()
    scope.launch(SilentHandler) {
      val albumPage = YouTube.album(albumId).getOrNull()
      val seed = albumPage?.songs?.lastOrNull()?.toMediaMetadata()
      if (seed != null && shouldUseSpotifyAutomix()) {
        val spotifyItems =
          spotifyQueueEngine
            .loadInitialRadio(seed = seed, videoId = seed.id, excludeIds = queuedIds + seed.id)
            ?.items
            .orEmpty()
        if (spotifyItems.isNotEmpty()) {
          automixItems.value = spotifyItems
          return@launch
        }
      }
      albumPage?.album?.playlistId?.let { getAutomix(it) }
    }
  }

  private fun shouldUseSpotifyAutomix(): Boolean =
    dataStore.get(SimilarContent, true) &&
      !(dataStore.get(DisableLoadMoreWhenRepeatAllKey, false) &&
        player.repeatMode == REPEAT_MODE_ALL)

  fun getAutomix(playlistId: String) {
    if (shouldUseSpotifyAutomix()) {
      val fallbackPlayerSong =
        if (::player.isInitialized && Looper.myLooper() == player.applicationLooper) {
          player.currentMetadata ?: player.mediaItems.lastOrNull()?.metadata
        } else null
      val queuedIds =
        if (::player.isInitialized && Looper.myLooper() == player.applicationLooper) {
          player.mediaItems.map { it.mediaId }.toSet()
        } else emptySet()
      scope.launch(SilentHandler) {
        runCatching {
          val firstResult = YouTube.next(WatchEndpoint(playlistId = playlistId)).getOrNull()
          val seed =
            firstResult?.items?.lastOrNull()?.toMediaMetadata() ?: fallbackPlayerSong
          if (seed != null) {
            val playlistSeedIds = firstResult?.items?.map { it.id }?.toSet().orEmpty()
            val spotifyItems =
              spotifyQueueEngine
                .loadInitialRadio(
                  seed = seed,
                  videoId = seed.id,
                  excludeIds = queuedIds + playlistSeedIds + seed.id,
                )
                ?.items
                .orEmpty()
            if (spotifyItems.isNotEmpty()) {
              automixItems.value = spotifyItems
              return@launch
            }
          }

          if (firstResult != null) {
            YouTube.next(WatchEndpoint(playlistId = firstResult.endpoint.playlistId))
              .onSuccess { secondResult ->
                automixItems.value = secondResult.items.map { it.toMediaItem() }
              }
              .onFailure {
                if (firstResult.items.isNotEmpty()) {
                  automixItems.value = firstResult.items.map { it.toMediaItem() }
                }
              }
          } else {
            val currentSong = player.currentMetadata ?: return@launch
            YouTube.next(WatchEndpoint(videoId = currentSong.id))
              .onSuccess { radioResult ->
                val filtered =
                  radioResult.items.filter { it.id != currentSong.id }.map { it.toMediaItem() }
                if (filtered.isNotEmpty()) automixItems.value = filtered
              }
              .onFailure {
                YouTube.next(WatchEndpoint(videoId = currentSong.id))
                  .getOrNull()
                  ?.relatedEndpoint
                  ?.let { relatedEndpoint ->
                    YouTube.related(relatedEndpoint).onSuccess { relatedPage ->
                      val relatedItems =
                        relatedPage.songs
                          .filter { it.id != currentSong.id }
                          .map { it.toMediaItem() }
                      if (relatedItems.isNotEmpty()) automixItems.value = relatedItems
                    }
                  }
              }
          }
        }
      }
    }
  }

  fun addToQueueAutomix(item: MediaItem, position: Int) {
    automixItems.value = automixItems.value.toMutableList().apply { removeAt(position) }
    addToQueue(listOf(item))
  }

  fun playNextAutomix(item: MediaItem, position: Int) {
    automixItems.value = automixItems.value.toMutableList().apply { removeAt(position) }
    playNext(listOf(item))
  }

  fun clearAutomix() {
    automixItems.value = emptyList()
  }

  data class ClearedQueueState(
    val removedItems: List<MediaItem>,
    val startIndex: Int,
    val previousQueue: Queue,
    val previousQueueTitle: String?,
    val originalQueueSize: Int,
    val currentMediaId: String?,
    val queueGeneration: Long,
    val wasShuffled: Boolean,
    val preservedPlaybackOrder: List<Int>?,
  )

  fun clearQueue(): ClearedQueueState? {
    if (!playerInitialized.value) return null
    val timeline = player.currentTimeline
    if (timeline.isEmpty) return null
    val currentIndex = player.currentMediaItemIndex
    if (currentIndex == C.INDEX_UNSET) return null

    val isShuffled = player.shuffleModeEnabled
    val upcomingIndices = buildList {
      var nextIdx = timeline.getNextWindowIndex(currentIndex, REPEAT_MODE_OFF, isShuffled)
      while (nextIdx != C.INDEX_UNSET) {
        add(nextIdx)
        nextIdx = timeline.getNextWindowIndex(nextIdx, REPEAT_MODE_OFF, isShuffled)
      }
    }
    if (upcomingIndices.isEmpty()) return null

    val removedItems = upcomingIndices.map { player.getMediaItemAt(it) }
    loadMoreJob?.cancel()
    loadMoreJob = null

    val prevQueue = currentQueue
    val prevQueueTitle = queueTitle
    val currentMediaId = player.currentMediaItem?.mediaId
    val currentGen = queueGeneration
    val savedOriginalQueueSize = originalQueueSize

    val preservedOrder: List<Int>? =
      if (isShuffled) {
        val prevIndices = collectPreviousWindowIndices(timeline, currentIndex)
        val originalPlaybackOrder = prevIndices + currentIndex
        val toRemove = upcomingIndices.toSet()
        toRemove.sortedDescending().forEach { player.removeMediaItem(it) }

        val newOrder = originalPlaybackOrder.map { oldIdx ->
          oldIdx - toRemove.count { it < oldIdx }
        }
        player.setShuffleOrder(
          DefaultShuffleOrder(newOrder.toIntArray(), System.currentTimeMillis())
        )
        shuffleOrderVersion.value++
        newOrder
      } else {
        player.removeMediaItems(currentIndex + 1, player.mediaItemCount)
        null
      }

    currentQueue = EmptyQueue
    originalQueueSize = originalQueueSize.coerceAtMost(player.mediaItemCount)
    resyncCastQueueIfCasting()
    if (cachedPersistentQueueEnabled) saveQueueToDisk(async = true)

    return ClearedQueueState(
      removedItems = removedItems,
      startIndex = currentIndex + 1,
      previousQueue = prevQueue,
      previousQueueTitle = prevQueueTitle,
      originalQueueSize = savedOriginalQueueSize,
      currentMediaId = currentMediaId,
      queueGeneration = currentGen,
      wasShuffled = isShuffled,
      preservedPlaybackOrder = preservedOrder,
    )
  }

  fun restoreQueue(state: ClearedQueueState) {
    if (!playerInitialized.value || state.removedItems.isEmpty()) return
    if (
      queueGeneration != state.queueGeneration ||
        currentQueue != EmptyQueue ||
        player.currentMediaItem?.mediaId != state.currentMediaId
    ) {
      Timber.tag(TAG).d("restoreQueue declined: queue has changed or was replaced")
      return
    }

    if (state.wasShuffled && state.preservedPlaybackOrder != null) {
      val currentCount = player.mediaItemCount
      player.addMediaItems(currentCount, state.removedItems)
      val restoredOrder =
        IntArray(currentCount + state.removedItems.size).apply {
          var pos = 0
          state.preservedPlaybackOrder.forEach { this[pos++] = it }
          for (i in currentCount until (currentCount + state.removedItems.size)) this[pos++] = i
        }
      player.setShuffleOrder(DefaultShuffleOrder(restoredOrder, System.currentTimeMillis()))
      shuffleOrderVersion.value++
    } else {
      player.addMediaItems(state.startIndex.coerceAtMost(player.mediaItemCount), state.removedItems)
      if (player.shuffleModeEnabled) {
        applyShuffleOrder(
          player.currentMediaItemIndex,
          player.mediaItemCount,
          dataStore.get(ShufflePlaylistFirstKey, false),
        )
      }
    }

    currentQueue = state.previousQueue
    queueTitle = state.previousQueueTitle
    originalQueueSize = state.originalQueueSize
    resyncCastQueueIfCasting()
    if (cachedPersistentQueueEnabled) saveQueueToDisk(async = true)
  }

  data class QueueSnapshot(
    val items: List<MediaItem>,
    val mediaItemIndex: Int,
    val positionMs: Long,
    val queue: Queue,
    val title: String?,
  )

  fun snapshotQueue(): QueueSnapshot? {
    if (!playerInitialized.value || player.mediaItemCount == 0) return null
    return QueueSnapshot(
      items = List(player.mediaItemCount) { player.getMediaItemAt(it) },
      mediaItemIndex = player.currentMediaItemIndex.coerceAtLeast(0),
      positionMs = player.currentPosition.coerceAtLeast(0L),
      queue = currentQueue,
      title = queueTitle,
    )
  }

  fun restoreQueueSnapshot(snapshot: QueueSnapshot, playWhenReady: Boolean) {
    if (!playerInitialized.value) {
      if (!scope.isActive) scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
      scope.launch {
        playerInitialized.first { it }
        restoreQueueSnapshot(snapshot, playWhenReady)
      }
      return
    }
    playQueue(
      ListQueue(snapshot.title, snapshot.items, snapshot.mediaItemIndex, snapshot.positionMs),
      playWhenReady,
    )
    currentQueue = snapshot.queue
  }

  fun setPauseAtEndOfItems(queue: Queue, pause: Boolean) {
    if (!playerInitialized.value || currentQueue !== queue) return
    pauseAtEndOwner = if (pause) queue else null
    player.pauseAtEndOfMediaItems = pause
  }

  fun playNext(items: List<MediaItem>) {
    val isCasting = castConnectionHandler?.isCasting?.value == true
    if ((player.mediaItemCount == 0 || player.playbackState == STATE_IDLE) && !isCasting) {
      player.setMediaItems(items)
      player.prepare()
      if (player.playWhenReady) player.play()
      player.play()
      return
    }

    removeDuplicateTracksIfConfigured(items)
    val insertIndex = player.currentMediaItemIndex + 1
    val shuffleEnabled = player.shuffleModeEnabled

    player.addMediaItems(insertIndex, items)
    player.prepare()
    if (player.playWhenReady) player.play()

    if (isCasting) {
      scope.launch { castConnectionHandler?.insertItemsAfterCurrent(items) }
    }

    if (shuffleEnabled) {
      updateShuffleOrderForInsertedNext(insertIndex, items.size)
    }
  }

  fun addToQueue(items: List<MediaItem>) {
    val isCasting = castConnectionHandler?.isCasting?.value == true
    removeDuplicateTracksIfConfigured(items)
    player.addMediaItems(items)

    if (isCasting) {
      scope.launch { castConnectionHandler?.appendItemsToCastQueue(items) }
    }
    if (player.shuffleModeEnabled) {
      applyShuffleOrder(
        player.currentMediaItemIndex,
        player.mediaItemCount,
        dataStore.get(ShufflePlaylistFirstKey, false),
      )
    }
    player.prepare()
    if (player.playWhenReady) player.play()
  }

  private fun removeDuplicateTracksIfConfigured(items: List<MediaItem>) {
    if (!dataStore.get(PreventDuplicateTracksInQueueKey, false)) return
    val itemIds = items.map { it.mediaId }.toSet()
    val currentIndex = player.currentMediaItemIndex
    val indicesToRemove =
      (0 until player.mediaItemCount).filter { i ->
        i != currentIndex && player.getMediaItemAt(i).mediaId in itemIds
      }
    indicesToRemove.sortedDescending().forEach { player.removeMediaItem(it) }
  }

  private fun updateShuffleOrderForInsertedNext(insertIndex: Int, itemCount: Int) {
    val timeline = player.currentTimeline
    if (timeline.isEmpty) return
    val size = timeline.windowCount
    val currentIndex = player.currentMediaItemIndex
    val newIndices = (insertIndex until (insertIndex + itemCount)).toSet()

    val orderAfter = buildList {
      var idx = currentIndex
      while (true) {
        idx = timeline.getNextWindowIndex(idx, REPEAT_MODE_OFF, true)
        if (idx == C.INDEX_UNSET) break
        if (idx != currentIndex) add(idx)
      }
    }
    val prevList = collectPreviousWindowIndices(timeline, currentIndex)
    val existingOrder = (prevList + orderAfter).filter { it != currentIndex && it !in newIndices }

    val finalOrder = IntArray(size)
    var pos = 0
    finalOrder[pos++] = currentIndex
    newIndices.forEach { if (it in 0 until size) finalOrder[pos++] = it }
    existingOrder.forEach { if (pos < size) finalOrder[pos++] = it }
    if (pos < size) {
      for (i in 0 until size) {
        if (!finalOrder.contains(i)) {
          finalOrder[pos++] = i
          if (pos == size) break
        }
      }
    }

    player.setShuffleOrder(DefaultShuffleOrder(finalOrder, System.currentTimeMillis()))
    shuffleOrderVersion.value++
  }

  private fun collectPreviousWindowIndices(
    timeline: androidx.media3.common.Timeline,
    currentIndex: Int,
  ): List<Int> {
    val result = mutableListOf<Int>()
    var pIdx = currentIndex
    while (true) {
      pIdx = timeline.getPreviousWindowIndex(pIdx, REPEAT_MODE_OFF, true)
      if (pIdx == C.INDEX_UNSET || pIdx == currentIndex) break
      result.add(pIdx)
    }
    result.reverse()
    return result
  }

  fun toggleLibrary() {
    scope.launch {
      val songToToggle = currentSong.first() ?: return@launch
      val isInLibrary = songToToggle.song.inLibrary != null
      val token =
        if (isInLibrary) songToToggle.song.libraryRemoveToken else songToToggle.song.libraryAddToken
      token?.let { YouTube.feedback(listOf(it)) }
      database.query { update(songToToggle.song.toggleLibrary()) }
      currentMediaMetadata.value = player.currentMetadata
    }
  }

  fun toggleLike() {
    scope.launch { toggleLike(currentSong.first()) }
  }

  fun toggleLike(songId: String) {
    scope.launch { toggleLike(database.song(songId).first()) }
  }

  private suspend fun toggleLike(songToToggle: Song?) {
    val target = songToToggle ?: return
    val updated = target.song.toggleLike()
    database.query {
      update(updated)
      syncUtils.likeSong(updated)
      val dataSaverActive = dataStore.get(DataSaverEnabledKey, false)
      if (!dataSaverActive && dataStore.get(AutoDownloadOnLikeKey, false) && updated.liked) {
        val downloadRequest =
          DownloadRequest.Builder(updated.id, updated.id.toUri())
            .setCustomCacheKey(updated.id)
            .setData(updated.title.toByteArray())
            .build()
        DownloadService.sendAddDownload(
          this@MusicService,
          ExoDownloadService::class.java,
          downloadRequest,
          false,
        )
      }
    }
    currentMediaMetadata.value = player.currentMetadata
    deskBuddyController.onSongLiked(updated.liked)
  }

  fun toggleStartRadio() {
    startRadioSeamlessly(jumpToFirst = true)
  }

  private var previousMediaItemIndex = C.INDEX_UNSET

  override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
    currentStreamIsFromExtension.value = false
    liveAudioFormatFlow.value = null
    cutoffGuard.onTrackChanged(mediaItem?.mediaId)

    val prevItem = trackedMediaItem
    podcastHelper.resumePodcastPosition(mediaItem, prevItem, reason)
    podcastHelper.applyEpisodeSpeed()
    recordSkipIfPremature(prevItem, reason)

    trackedMediaItem = mediaItem
    currentPlayingMediaId = mediaItem?.mediaId
    trackedDurationMs =
      player.duration.takeIf { it > 0 && it != C.TIME_UNSET }
        ?: (mediaItem?.metadata?.duration?.takeIf { it > 0 }?.times(1000L) ?: 0L)
    trackedAccumulatedPlayMs = 0L
    trackedPlayStartTs = if (player.isPlaying) System.currentTimeMillis() else 0L

    if (!isCrossfading.value) automixDebugInfo.value = null
    automixEngine.prepareAutomixForCurrentPair()

    if (
      reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
        cachedRepeatMode == REPEAT_MODE_ONE &&
        previousMediaItemIndex != C.INDEX_UNSET &&
        previousMediaItemIndex != player.currentMediaItemIndex
    ) {
      player.seekTo(previousMediaItemIndex, 0)
    }
    previousMediaItemIndex = player.currentMediaItemIndex

    preloadUpcomingItems()
    scrobbleHelper.onMediaItemTransitionReset()
    syncCastTransitionIfNeeded(mediaItem)
    maybeLoadNextQueuePage(reason)

    if (isCurrentEpisode) {
      podcastHelper.queueNextEpisodeIfLast()
    } else if (
      dataStore.get(AutoLoadMoreKey, true) &&
        reason != Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT &&
        player.repeatMode == REPEAT_MODE_OFF &&
        !currentQueue.isBoundedCollectionQueue() &&
        !currentQueue.hasNextPage() &&
        remainingInPlayOrder(QUEUE_EXTEND_THRESHOLD + 1) <= QUEUE_EXTEND_THRESHOLD
    ) {
      extendQueueWithRelated()
    }

    if (cachedPersistentQueueEnabled) saveQueueToDisk(async = true)
    prefetchQueueArtwork()
    refreshDeskBuddySleepGenreTags(mediaItem)
    deskBuddyController.flushPendingPlayTime()
    syncDeskBuddyPlaybackSignals()
  }

  private fun recordSkipIfPremature(prevItem: MediaItem?, reason: Int) {
    if (prevItem == null) return
    if (trackedPlayStartTs > 0L) {
      trackedAccumulatedPlayMs += (System.currentTimeMillis() - trackedPlayStartTs)
      trackedPlayStartTs = 0L
    }
    val durationMs =
      if (trackedDurationMs > 0L) trackedDurationMs
      else (prevItem.metadata?.duration?.takeIf { it > 0 }?.times(1000L) ?: 0L)
    val completionRatio =
      if (durationMs > 0L) trackedAccumulatedPlayMs.toFloat() / durationMs else 0f
    val wasSkip = reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && completionRatio < 0.85f

    if (wasSkip && trackedAccumulatedPlayMs > 0L) {
      val prevMeta = prevItem.metadata
      val title = prevMeta?.title ?: prevItem.mediaMetadata.title?.toString().orEmpty()
      val artist =
        prevMeta?.artists?.joinToString(", ") { it.name }
          ?: prevItem.mediaMetadata.artist?.toString().orEmpty()
      val artworkUrl = prevMeta?.thumbnailUrl ?: prevItem.mediaMetadata.artworkUri?.toString()
      val videoId = prevItem.mediaId
      scope.launch(Dispatchers.IO) {
        songPlayStatsRepository.recordSkip(
          title = title,
          artist = artist,
          videoId = videoId,
          artworkUrl = artworkUrl,
          listenedMs = 0L,
        )
      }
    }
  }

  private fun syncCastTransitionIfNeeded(mediaItem: MediaItem?) {
    val cast = castConnectionHandler ?: return
    if (!cast.isCasting.value || cast.isSyncingFromCast || mediaItem == null) return
    val metadata = mediaItem.metadata ?: return
    if (!cast.navigateToMediaIfInQueue(metadata.id)) {
      cast.loadMedia(metadata)
    }
  }

  private fun maybeLoadNextQueuePage(reason: Int) {
    val hasPendingSongs =
      (currentQueue as? YouTubePlaylistQueue)?.hasPendingSongs() == true ||
        (currentQueue as? SpotifyPlaylistQueue)?.hasPendingSongs() == true
    val shouldAutoLoad =
      hasPendingSongs ||
        (dataStore.get(AutoLoadMoreKey, true) &&
          !(dataStore.get(DisableLoadMoreWhenRepeatAllKey, false) &&
            player.repeatMode == REPEAT_MODE_ALL))

    if (
      reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT ||
        player.mediaItemCount - player.currentMediaItemIndex > 8 ||
        !currentQueue.hasNextPage() ||
        !shouldAutoLoad ||
        (loadMoreJob?.isActive == true && loadMoreQueue === currentQueue)
    ) {
      return
    }

    loadMoreJob?.cancel()
    val queueAtStart = currentQueue
    val startGeneration = queueGeneration
    loadMoreQueue = queueAtStart
    loadMoreJob =
      scope.launch(SilentHandler) {
        val mediaItems =
          withContext(Dispatchers.IO) {
            queueAtStart
              .nextPage()
              .filterExplicit(dataStore.get(HideExplicitKey, false))
              .filterVideoSongs(
                dataStore.get(HideVideoSongsKey, false) || dataStore.get(DataSaverEnabledKey, false)
              )
          }
        if (
          isActive &&
            player.playbackState != STATE_IDLE &&
            mediaItems.isNotEmpty() &&
            queueGeneration == startGeneration &&
            currentQueue === queueAtStart &&
            currentQueue != EmptyQueue
        ) {
          player.addMediaItems(mediaItems)
          if (player.shuffleModeEnabled) {
            applyShuffleOrder(
              player.currentMediaItemIndex,
              player.mediaItemCount,
              dataStore.get(ShufflePlaylistFirstKey, false),
            )
          }
        }
      }
  }

  private fun warmProviderArtwork(artworkUri: Uri?) {
    if (!isCarConnected()) return
    val url = artworkUri?.toString()?.takeIf { it.startsWith("http") } ?: return
    scope.launch(Dispatchers.IO) { AutomotiveArtwork.artworkFile(this@MusicService, url) }
  }

  private fun remainingInPlayOrder(limit: Int): Int {
    val timeline = player.currentTimeline
    var index = player.currentMediaItemIndex
    if (timeline.isEmpty || index == C.INDEX_UNSET) return 0
    var count = 0
    while (count < limit) {
      index = timeline.getNextWindowIndex(index, REPEAT_MODE_OFF, player.shuffleModeEnabled)
      if (index == C.INDEX_UNSET) break
      count++
    }
    return count
  }

  private fun extendQueueWithRelated() {
    if (extendingQueue || player.mediaItemCount == 0 || pauseAtEndOwner != null) return
    if (currentQueue is SpotifyPlaylistQueue || currentQueue is ListQueue) return
    val seed = player.getMediaItemAt(player.mediaItemCount - 1)
    if (
      seed.metadata?.musicVideoType ==
        WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig
          .MUSIC_VIDEO_TYPE_PODCAST_EPISODE || PodcastProgress.get(seed.mediaId) != null
    ) {
      return
    }
    val seedId = seed.mediaId
    val seedMetadata = seed.metadata
    if (!YOUTUBE_VIDEO_ID.matches(seedId) && seedMetadata == null) return

    extendingQueue = true
    val startGeneration = queueGeneration
    val queueAtStart = currentQueue
    scope.launch(SilentHandler) {
      try {
        val radioQueue =
          if (seedMetadata != null) YouTubeQueue.radio(seedMetadata)
          else YouTubeQueue(endpoint = WatchEndpoint(videoId = seedId))
        val alreadyQueuedIds =
          (0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId }.toSet() + seedId

        val fetchedItems =
          fetchRadioFallbackItems(
            radioQueue = radioQueue,
            seedId = seedId,
            seedMetadata = seedMetadata,
            excludeIds = alreadyQueuedIds,
            allowPopularFallback = false,
          )
        if (queueGeneration != startGeneration || currentQueue !== queueAtStart) return@launch

        val queued =
          (0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId }.toHashSet()
        var newItems = fetchedItems.filter { it.mediaId !in queued }
        if (newItems.isEmpty() && fetchedItems.isNotEmpty()) {
          val recentQueued =
            (maxOf(0, player.mediaItemCount - 10) until player.mediaItemCount)
              .map { player.getMediaItemAt(it).mediaId }
              .toHashSet()
          newItems = fetchedItems.filter { it.mediaId !in recentQueued && it.mediaId != seedId }
          if (newItems.isEmpty()) newItems = fetchedItems.filter { it.mediaId != seedId }
        }
        if (newItems.isEmpty()) return@launch

        player.addMediaItems(newItems)
        currentQueue = radioQueue
        if (player.shuffleModeEnabled) {
          applyShuffleOrder(
            player.currentMediaItemIndex,
            player.mediaItemCount,
            dataStore.get(ShufflePlaylistFirstKey, false),
          )
        }
      } finally {
        extendingQueue = false
      }
    }
  }

  private fun prefetchQueueArtwork() {
    if (!::player.isInitialized) return
    val timeline = player.currentTimeline
    var index = player.currentMediaItemIndex
    if (timeline.isEmpty || index == C.INDEX_UNSET) return
    repeat(ARTWORK_PREFETCH_COUNT + 1) {
      if (index == C.INDEX_UNSET || index >= player.mediaItemCount) return
      val artworkUri = player.getMediaItemAt(index).mediaMetadata.artworkUri
      sessionBitmapLoader.prefetch(artworkUri)
      warmProviderArtwork(artworkUri)
      index = timeline.getNextWindowIndex(index, player.repeatMode, player.shuffleModeEnabled)
    }
  }

  override fun onPlaybackStateChanged(@Player.State playbackState: Int) {
    if (playbackState == Player.STATE_ENDED) {
      podcastHelper.savePodcastPosition()
      if (handlePlaybackEndedCutoffOrContinue()) return
    }

    if (cachedPersistentQueueEnabled && !isSilenceSkipping) saveQueueToDisk(async = true)

    if (playbackState == Player.STATE_READY) {
      recoveryHelper.onPlaybackReady(player.currentMediaItem?.mediaId)
      automixEngine.scheduleCrossfade()
      automixEngine.prepareAutomixForCurrentPair()
    }

    if (playbackState == STATE_IDLE || playbackState == Player.STATE_ENDED) {
      if (playbackState == STATE_IDLE) liveAudioFormatFlow.value = null
      scrobbleHelper.onSongStoppedOrEnded()
    }
  }

  private fun handlePlaybackEndedCutoffOrContinue(): Boolean {
    val isCasting = castConnectionHandler?.isCasting?.value == true
    val isSleepTimerStopping = ::sleepTimer.isInitialized && sleepTimer.pauseWhenSongEnd
    val currentItem = player.currentMediaItem
    val canonicalDurationMs = (currentItem?.metadata?.duration ?: 0) * 1000L

    val decision =
      if (!isCasting && !isSleepTimerStopping) {
        cutoffGuard.verifyTrackCompletion(
          currentPositionMs = player.currentPosition,
          canonicalDurationMs = canonicalDurationMs,
          playerDurationMs = player.duration,
        )
      } else {
        CutoffDecision.AllowEnd
      }

    if (decision is CutoffDecision.RecoverPrematureCutoff) {
      val shouldPlay = player.playWhenReady
      player.seekTo(decision.resumePositionMs)
      player.prepare()
      if (player.playWhenReady || shouldPlay) player.play()
      return true
    }

    if (cachedRepeatMode == REPEAT_MODE_ALL && player.mediaItemCount > 0) {
      player.seekTo(0, 0)
      player.prepare()
      player.play()
    } else if (
      player.repeatMode == REPEAT_MODE_OFF && !player.hasNextMediaItem() && !isSleepTimerStopping
    ) {
      startRadioSeamlessly(jumpToFirst = true)
    }
    return false
  }

  override fun onTracksChanged(tracks: Tracks) {
    val liveFormat =
      tracks.groups
        .firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.isSelected }
        ?.let { group ->
          (0 until group.length)
            .firstOrNull { group.isTrackSelected(it) }
            ?.let { group.getTrackFormat(it) }
        }
    liveAudioFormatFlow.value = liveFormat
    val mediaId = getCurrentPlayingMediaId()
    if (liveFormat != null && !mediaId.isNullOrBlank()) {
      backfillFormatFromLiveTrack(mediaId, liveFormat)
    }
  }

  private fun backfillFormatFromLiveTrack(mediaId: String, liveFormat: Format) {
    scope.launch(Dispatchers.IO) {
      val existing = database.format(mediaId).firstOrNull() ?: return@launch
      val songDurationSec = database.song(mediaId).firstOrNull()?.song?.duration
      val cachedLength =
        listOf(playerCache, downloadCache)
          .asSequence()
          .mapNotNull { cache ->
            runCatching {
              ContentMetadata.getContentLength(cache.getContentMetadata(mediaId))
                .takeIf { it != C.LENGTH_UNSET.toLong() && it > 0L }
            }
              .getOrNull()
          }
          .firstOrNull()

      val nextContentLength = existing.contentLength.takeIf { it > 0L } ?: cachedLength ?: 0L
      val nextSampleRate = existing.sampleRate?.takeIf { it > 0 } ?: liveFormat.sampleRate.takeIf { it > 0 }
      val nextBitDepth =
        existing.bitDepth?.takeIf { it > 0 }
          ?: AudioQualityClassifier.bitDepthFromPcmEncoding(liveFormat.pcmEncoding)
      val liveBitrate =
        liveFormat.bitrate.takeIf { it > 0 } ?: liveFormat.averageBitrate.takeIf { it > 0 }
      val nextBitrate =
        existing.bitrate.takeIf { it > 0 }
          ?: liveBitrate
          ?: AudioQualityClassifier.estimateBitrateBps(
            contentLengthBytes = nextContentLength.takeIf { it > 0L },
            durationMs = songDurationSec?.toLong(),
          )
          ?: existing.bitrate

      if (
        nextContentLength != existing.contentLength ||
          nextSampleRate != existing.sampleRate ||
          nextBitDepth != existing.bitDepth ||
          nextBitrate != existing.bitrate
      ) {
        database.query {
          upsert(
            existing.copy(
              contentLength = nextContentLength,
              sampleRate = nextSampleRate,
              bitDepth = nextBitDepth,
              bitrate = nextBitrate,
            )
          )
        }
      }
    }
  }

  override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
    if (!playWhenReady) {
      podcastHelper.savePodcastPosition()
      podcastHelper.reportEpisodeProgress(paused = true)
    }
    if (playWhenReady && castConnectionHandler?.isCasting?.value == true) {
      player.pause()
      return
    }
    if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) {
      if (playWhenReady) isPausedByVolumeMute = false
      else if (!isPausedByVolumeMute) wasPlayingBeforeVolumeMute = false
    }
    if (playWhenReady) scrobbleHelper.setupLoudnessEnhancer()
  }

  override fun onEvents(player: Player, events: Player.Events) {
    if (
      events.containsAny(
        Player.EVENT_PLAYBACK_STATE_CHANGED,
        Player.EVENT_PLAY_WHEN_READY_CHANGED,
        Player.EVENT_MEDIA_ITEM_TRANSITION,
        EVENT_TIMELINE_CHANGED,
        EVENT_POSITION_DISCONTINUITY,
      )
    ) {
      automixEngine.prepareAutomixForCurrentPair()
      automixEngine.scheduleCrossfade()
      val isBufferingOrReady =
        player.playbackState == Player.STATE_BUFFERING || player.playbackState == Player.STATE_READY
      if (isBufferingOrReady && player.playWhenReady) {
        if (focusAndWifiCoordinator.requestAudioFocus()) {
          scrobbleHelper.openAudioEffectSession()
        }
      } else {
        scrobbleHelper.closeAudioEffectSession()
      }
    }

    if (
      events.containsAny(
        EVENT_TIMELINE_CHANGED,
        EVENT_POSITION_DISCONTINUITY,
        Player.EVENT_MEDIA_ITEM_TRANSITION,
      )
    ) {
      currentMediaMetadata.value = player.currentMetadata
      currentPlayingMediaId =
        player.currentMediaItem?.mediaId ?: player.currentMetadata?.id ?: currentPlayingMediaId
      dynamicIslandController?.refreshPosition()
    }

    if (
      events.containsAny(
        Player.EVENT_IS_PLAYING_CHANGED,
        Player.EVENT_PLAYBACK_STATE_CHANGED,
        Player.EVENT_PLAY_WHEN_READY_CHANGED,
        Player.EVENT_PLAYER_ERROR,
      )
    ) {
      val isIslandPlaying = hasActivePlaybackIntent()
      val isIslandBuffering = player.playWhenReady && player.playbackState == Player.STATE_BUFFERING
      islandPlaybackStateFlow.value = isIslandPlaying to isIslandBuffering
    }

    if (events.containsAny(Player.EVENT_IS_PLAYING_CHANGED)) {
      if (!player.isPlaying) {
        deskBuddyController.flushPendingPlayTime()
      }
      syncDeskBuddyPlaybackSignals(isPlaying = player.isPlaying)
      updateWidgetUI(player.isPlaying)
      if (player.isPlaying) {
        startWidgetUpdates()
        focusAndWifiCoordinator.acquireWifiLock()
      } else {
        stopWidgetUpdates()
        focusAndWifiCoordinator.releaseWifiLock()
      }
    }

    if (
      events.containsAny(
        Player.EVENT_MEDIA_ITEM_TRANSITION,
        Player.EVENT_IS_PLAYING_CHANGED,
        EVENT_POSITION_DISCONTINUITY,
      )
    ) {
      scrobbleHelper.syncPresenceWithMetadata()
    }

    if (
      events.containsAny(Player.EVENT_PLAYBACK_STATE_CHANGED) &&
        player.playbackState == Player.STATE_READY &&
        trackedDurationMs <= 0L &&
        player.duration > 0 &&
        player.duration != C.TIME_UNSET
    ) {
      trackedDurationMs = player.duration
    }

    if (
      events.containsAny(
        Player.EVENT_IS_PLAYING_CHANGED,
        Player.EVENT_PLAYBACK_STATE_CHANGED,
        Player.EVENT_MEDIA_ITEM_TRANSITION,
      )
    ) {
      if (player.isPlaying) {
        if (trackedPlayStartTs == 0L) trackedPlayStartTs = System.currentTimeMillis()
      } else if (trackedPlayStartTs > 0L) {
        trackedAccumulatedPlayMs += (System.currentTimeMillis() - trackedPlayStartTs)
        trackedPlayStartTs = 0L
      }
      scrobbleHelper.handlePlayerStateScrobble()
    }
  }

  override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
    shuffleStateFlow.value = shuffleModeEnabled
    updateNotification()
    if (shuffleModeEnabled && player.mediaItemCount > 0) {
      applyShuffleOrder(
        player.currentMediaItemIndex,
        player.mediaItemCount,
        dataStore.get(ShufflePlaylistFirstKey, false),
      )
    }
    if (dataStore.get(RememberShuffleAndRepeatKey, true)) {
      scope.launch { dataStore.edit { it[ShuffleModeKey] = shuffleModeEnabled } }
    }
    if (cachedPersistentQueueEnabled) saveQueueToDisk(async = true)
    updateWidgetUI(player.isPlaying)
  }

  override fun onRepeatModeChanged(repeatMode: Int) {
    repeatModeFlow.value = repeatMode
    updateNotification()
    scope.launch { dataStore.edit { it[RepeatModeKey] = repeatMode } }
    if (cachedPersistentQueueEnabled) saveQueueToDisk(async = true)
    updateWidgetUI(player.isPlaying)
  }

  private fun applyShuffleOrder(currentIndex: Int, totalCount: Int, shufflePlaylistFirst: Boolean) {
    if (totalCount == 0) return
    val random = Random(System.nanoTime())
    val shuffledIndices = IntArray(totalCount)
    shuffledIndices[0] = currentIndex

    if (shufflePlaylistFirst && originalQueueSize > 0 && originalQueueSize < totalCount) {
      val original = (0 until originalQueueSize).filter { it != currentIndex }.shuffled(random)
      val added =
        (originalQueueSize until totalCount).filter { it != currentIndex }.shuffled(random)
      var pos = 1
      original.forEach { shuffledIndices[pos++] = it }
      added.forEach { shuffledIndices[pos++] = it }
    } else {
      val remaining = (0 until totalCount).filter { it != currentIndex }.shuffled(random)
      remaining.forEachIndexed { idx, value -> shuffledIndices[idx + 1] = value }
    }
    player.setShuffleOrder(DefaultShuffleOrder(shuffledIndices, System.currentTimeMillis()))
    shuffleOrderVersion.value++
  }

  fun reshuffle() {
    if (player.shuffleModeEnabled && player.mediaItemCount > 0) {
      applyShuffleOrder(
        player.currentMediaItemIndex,
        player.mediaItemCount,
        dataStore.get(ShufflePlaylistFirstKey, false),
      )
    }
  }

  override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
    super.onPlaybackParametersChanged(playbackParameters)
    scrobbleHelper.onPlaybackParametersChanged(playbackParameters)
  }

  override fun onAudioSessionIdChanged(audioSessionId: Int) {
    super.onAudioSessionIdChanged(audioSessionId)
    Timber.tag(TAG).d("onAudioSessionIdChanged: $audioSessionId")
    scrobbleHelper.onAudioSessionIdChanged(audioSessionId)
  }

  override fun onPlayerError(error: PlaybackException) {
    super.onPlayerError(error)
    recoveryHelper.handlePlayerError(error)
  }

  override fun onDeviceVolumeChanged(volume: Int, muted: Boolean) {
    super.onDeviceVolumeChanged(volume, muted)
    val pauseOnMute = dataStore.get(PauseOnMute, false)
    if (!pauseOnMute) return

    if (volume == 0 || muted) {
      if (player.isPlaying) {
        wasPlayingBeforeVolumeMute = true
        isPausedByVolumeMute = true
        player.pause()
      }
    } else if (
      wasPlayingBeforeVolumeMute &&
        !player.isPlaying &&
        castConnectionHandler?.isCasting?.value != true
    ) {
      wasPlayingBeforeVolumeMute = false
      isPausedByVolumeMute = false
      player.play()
    }
  }

  private fun handleLongSilenceDetected() {
    if (!instantSilenceSkipEnabled.value || silenceSkipJob?.isActive == true) return
    silenceSkipJob = scope.launch {
      delay(200)
      performInstantSilenceSkip()
    }
  }

  private suspend fun performInstantSilenceSkip() {
    val duration = player.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: return
    if (duration <= INSTANT_SILENCE_SKIP_STEP_MS) return

    isSilenceSkipping = true
    try {
      var hops = 0
      val silenceProcessor = playerSilenceProcessors[player] ?: return
      while (
        coroutineContext.isActive &&
          instantSilenceSkipEnabled.value &&
          silenceProcessor.isCurrentlySilent()
      ) {
        val current = player.currentPosition
        val target = (current + INSTANT_SILENCE_SKIP_STEP_MS).coerceAtMost(duration - 500)
        if (target <= current) break
        silenceProcessor.resetTracking()
        player.seekTo(target)
        hops++
        if (hops >= 80 || target >= duration - 500) break
        delay(INSTANT_SILENCE_SKIP_SETTLE_MS)
      }
    } finally {
      isSilenceSkipping = false
    }
  }

  override fun onPlaybackStatsReady(
    eventTime: AnalyticsListener.EventTime,
    playbackStats: PlaybackStats,
  ) {
    scrobbleHelper.onPlaybackStatsReady(eventTime, playbackStats)
  }

  private fun saveQueueToDisk(async: Boolean = false) {
    if (!queueRestored || !::player.isInitialized || !::playerVolume.isInitialized) return
    if (async) {
      persistenceHelper.saveQueueToDiskAsync(
        scope = scope,
        queueRestored = queueRestored,
        player = player,
        currentQueue = currentQueue,
        queueTitle = queueTitle,
        automixItems = automixItems.value,
        playerVolume = playerVolume.value,
        restoreVolume = ::restorePlayerVolume,
      )
    } else {
      persistenceHelper.saveQueueToDisk(
        queueRestored = queueRestored,
        player = player,
        currentQueue = currentQueue,
        queueTitle = queueTitle,
        automixItems = automixItems.value,
        playerVolume = playerVolume.value,
        restoreVolume = ::restorePlayerVolume,
      )
    }
  }

  private fun releaseMediaSessionSafely() {
    if (::mediaSession.isInitialized && !isSessionReleased) {
      isSessionReleased = true
      runCatching { mediaSession.release() }
    }
  }

  override fun onDestroy() {
    isRunning = false
    deskBuddyController.flushPendingPlayTime()
    syncDeskBuddyPlaybackSignals(isPlaying = false)
    if (ExternalRadioRegistry.bridge === spotifyQueueEngine) {
      ExternalRadioRegistry.bridge = null
    }
    runCatching { islandBluetoothTracker.stop() }
    dynamicIslandController?.destroy()
    dynamicIslandController = null
    podcastHelper.savePodcastPosition()
    streamResolver.cancelPreload()
    automixEngine.destroy()

    runCatching { unregisterReceiver(screenStateReceiver) }
    audioManager.unregisterAudioDeviceCallback(audioDeviceCallback)
    usbDacManager.unregister()
    castConnectionHandler?.release()
    if (cachedPersistentQueueEnabled) saveQueueToDisk(async = false)

    connectivityObserver.unregister()
    focusAndWifiCoordinator.releaseWifiLock()
    focusAndWifiCoordinator.abandonAudioFocus()
    scrobbleHelper.release()
    releaseMediaSessionSafely()

    player.removeListener(this)
    player.removeListener(sleepTimer)
    playerSilenceProcessors.remove(player)
    playerDuckProcessors.remove(player)
    playerStereoWideners.remove(player)
    playerEqProcessors.remove(player)?.let { dspController.removeAudioProcessor(it) }
    widgetManager.clearMemoryCaches()
    player.release()

    scope.cancel()
    dismissAppActiveNotification(this)
    super.onDestroy()
  }

  override fun onBind(intent: Intent?) = super.onBind(intent) ?: binder

  override fun onTaskRemoved(rootIntent: Intent?) {
    val shouldStopOnTaskClear =
      cachedStopMusicOnTaskClear ||
        runCatching { dataStore.get(StopMusicOnTaskClearKey, false) }.getOrDefault(false)
    val isActivelyPlaying =
      ::player.isInitialized && (player.isPlaying || player.playWhenReady)

    if (!shouldStopOnTaskClear && isActivelyPlaying) {
      super.onTaskRemoved(rootIntent)
      runCatching {
        if (cachedPersistentQueueEnabled) saveQueueToDisk(async = true)
        dismissAppActiveNotification(this)
      }
      Timber.tag(TAG).d("onTaskRemoved: Keeping background playback active while task cleared.")
      return
    }

    super.onTaskRemoved(rootIntent)
    Timber.tag(TAG).d("onTaskRemoved: App task cleared from recents. Terminating completely.")

    runCatching {
      if (::player.isInitialized) {
        if (cachedPersistentQueueEnabled) saveQueueToDisk(async = false)
        streamResolver.cancelPreload()
        automixEngine.pauseAndCancelForTaskRemoved()
        player.playWhenReady = false
        player.stop()
      }
    }

    runCatching {
      dismissAppActiveNotification(this)
      stopForeground(STOP_FOREGROUND_REMOVE)
      val nm = getSystemService(NotificationManager::class.java)
      nm?.cancel(NOTIFICATION_ID)
      nm?.cancel(APP_ACTIVE_NOTIFICATION_ID)
      nm?.cancelAll()
    }

    runCatching {
      dynamicIslandController?.destroy()
      dynamicIslandController = null
      releaseMediaSessionSafely()
    }

    stopSelf()
    Process.killProcess(Process.myPid())
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) =
    if (::mediaSession.isInitialized && !isSessionReleased) mediaSession else null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    showAppActiveNotification(this)
    when (intent?.action) {
      MusicWidgetReceiver.ACTION_PLAY_PAUSE -> {
        if (player.isPlaying) player.pause() else player.play()
        updateWidgetUI(player.isPlaying)
      }
      MusicWidgetReceiver.ACTION_LIKE -> toggleLike()
      MusicWidgetReceiver.ACTION_NEXT -> {
        if (player.hasNextMediaItem()) player.seekToNext()
        else startRadioSeamlessly(jumpToFirst = true)
        updateWidgetUI(player.isPlaying)
      }
      MusicWidgetReceiver.ACTION_PREVIOUS -> {
        player.seekToPrevious()
        updateWidgetUI(player.isPlaying)
      }
      MusicWidgetReceiver.ACTION_SHUFFLE -> {
        player.shuffleModeEnabled = !player.shuffleModeEnabled
        updateWidgetUI(player.isPlaying)
      }
      MusicWidgetReceiver.ACTION_REPEAT -> {
        player.repeatMode =
          when (player.repeatMode) {
            REPEAT_MODE_OFF -> REPEAT_MODE_ALL
            REPEAT_MODE_ALL -> REPEAT_MODE_ONE
            else -> REPEAT_MODE_OFF
          }
        updateWidgetUI(player.isPlaying)
      }
      MusicWidgetReceiver.ACTION_MUTE -> {
        toggleMute()
        updateWidgetUI(player.isPlaying)
      }
      MusicWidgetReceiver.ACTION_SKIP_TO_QUEUE_ITEM -> {
        val targetIndex = intent.getIntExtra(MusicWidgetReceiver.EXTRA_QUEUE_INDEX, -1)
        if (targetIndex in 0 until player.mediaItemCount) {
          player.seekToDefaultPosition(targetIndex)
          if (!player.isPlaying) player.play()
          updateWidgetUI(true)
        }
      }
      MusicWidgetReceiver.ACTION_UPDATE_WIDGET -> updateWidgetUI(player.isPlaying)
      "vex.sonance.app.ACTION_CLEAR_SONG_CACHE" -> {
        val songId = intent.getStringExtra("songId")
        if (songId != null) {
          streamResolver.songUrlCache.keys
            .filter { it.startsWith("${songId}_") }
            .forEach { streamResolver.songUrlCache.remove(it) }
        }
      }
    }
    return super.onStartCommand(intent, flags, startId)
  }

  private fun updateWidgetUI(isPlaying: Boolean) {
    scope.launch {
      runCatching {
        val songData = currentSong.value
        val song = songData?.song
        val songTitle = song?.title ?: getString(R.string.no_song_playing)
        val artistName =
          songData?.artists?.joinToString(", ") { it.name } ?: getString(R.string.tap_to_open)
        val isLiked = songData?.song?.liked == true

        widgetManager.updateWidgets(
          title = songTitle,
          artist = artistName,
          artworkUri = song?.thumbnailUrl,
          isPlaying = isPlaying,
          isLiked = isLiked,
          duration = if (player.duration != C.TIME_UNSET) player.duration else 0,
          currentPosition = player.currentPosition,
          isShuffle = if (::player.isInitialized) player.shuffleModeEnabled else false,
          repeatMode = if (::player.isInitialized) player.repeatMode else REPEAT_MODE_OFF,
          isMuted = isMuted.value,
          queueItems = buildWidgetQueueItems(),
        )
      }
    }
  }

  private fun updateDeskBuddyWidgetOnly() {
    scope.launch {
      runCatching {
        val songData = currentSong.value
        val song = songData?.song
        val songTitle = song?.title ?: getString(R.string.no_song_playing)
        val artistName =
          songData?.artists?.joinToString(", ") { it.name } ?: getString(R.string.tap_to_open)
        val playing = ::player.isInitialized && player.isPlaying
        val duration =
          if (::player.isInitialized && player.duration != C.TIME_UNSET) player.duration else 0L
        val position = if (::player.isInitialized) player.currentPosition else 0L
        widgetManager.updateDeskBuddyOnly(
          title = songTitle,
          artist = artistName,
          artworkUri = song?.thumbnailUrl,
          isPlaying = playing,
          duration = duration,
          currentPosition = position,
        )
      }
    }
  }

  private fun buildWidgetQueueItems(): List<WidgetQueueItem> {
    if (!::player.isInitialized || player.mediaItemCount <= 0) return emptyList()
    val currentIndex = player.currentMediaItemIndex
    val timeline = player.currentTimeline
    val queueItems = mutableListOf<WidgetQueueItem>()
    val visited = mutableSetOf<Int>()

    if (!timeline.isEmpty) {
      val repeatForQueue =
        if (player.repeatMode == REPEAT_MODE_ALL) REPEAT_MODE_ALL else REPEAT_MODE_OFF
      var nextIdx =
        timeline.getNextWindowIndex(currentIndex, repeatForQueue, player.shuffleModeEnabled)
      while (
        nextIdx != C.INDEX_UNSET &&
          nextIdx != currentIndex &&
          nextIdx !in visited &&
          queueItems.size < 50
      ) {
        visited.add(nextIdx)
        val item = player.getMediaItemAt(nextIdx)
        queueItems.add(
          WidgetQueueItem(
            index = nextIdx,
            title = item.mediaMetadata.title?.toString() ?: "Track ${nextIdx + 1}",
            artist = item.mediaMetadata.artist?.toString() ?: "",
            isCurrent = false,
          )
        )
        nextIdx = timeline.getNextWindowIndex(nextIdx, repeatForQueue, player.shuffleModeEnabled)
      }
    }

    if (queueItems.isEmpty() && player.mediaItemCount > 1) {
      val count = player.mediaItemCount
      for (i in 1..minOf(50, count - 1)) {
        val idx = (currentIndex + i) % count
        val item = player.getMediaItemAt(idx)
        queueItems.add(
          WidgetQueueItem(
            index = idx,
            title = item.mediaMetadata.title?.toString() ?: "Track ${idx + 1}",
            artist = item.mediaMetadata.artist?.toString() ?: "",
            isCurrent = false,
          )
        )
      }
    }
    return queueItems
  }

  private var widgetUpdateJob: Job? = null
  private var sleepTagLookupJob: Job? = null
  @Volatile private var cachedTrackGenreKey: String? = null
  @Volatile private var cachedTrackGenreTags: List<String> = emptyList()

  private fun hasDeskBuddyExternalAudioOutput(): Boolean =
    islandBluetoothTracker.telemetry.value.isConnected ||
      usbDacManager.activeDacFlow.value is DacDeviceState.Connected

  private fun isDeskBuddySleepTimerActive(): Boolean =
    ::sleepTimer.isInitialized && (sleepTimer.pauseWhenSongEnd || sleepTimer.triggerTime > 0L)

  private fun resolveCurrentDeskBuddyMetadata(): MediaMetadata? =
    trackedMediaItem?.metadata ?: currentMediaMetadata.value

  private fun resolveIsDeskBuddySleepMusic(): Boolean {
    val meta = resolveCurrentDeskBuddyMetadata()
    val artist = meta?.artists?.joinToString(", ") { it.name }.orEmpty()
    val trackKey = "${meta?.title.orEmpty()}|$artist"
    val genreTags = if (cachedTrackGenreKey == trackKey) cachedTrackGenreTags else emptyList()
    return SleepMusicClassifier.isSleepTrack(
      title = meta?.title.orEmpty(),
      artist = artist,
      album = meta?.album?.title.orEmpty(),
      queueTitle = queueTitle.orEmpty(),
      genreTags = genreTags,
    )
  }

  private fun refreshDeskBuddySleepGenreTags(mediaItem: MediaItem?) {
    sleepTagLookupJob?.cancel()
    val meta = mediaItem?.metadata ?: currentMediaMetadata.value
    val title = meta?.title.orEmpty()
    val artist = meta?.artists?.joinToString(", ") { it.name }.orEmpty()
    val trackKey = "$title|$artist"
    if (artist.isBlank()) {
      cachedTrackGenreKey = trackKey
      cachedTrackGenreTags = emptyList()
      return
    }
    if (cachedTrackGenreKey == trackKey && cachedTrackGenreTags.isNotEmpty()) return
    cachedTrackGenreKey = trackKey
    cachedTrackGenreTags = emptyList()
    sleepTagLookupJob =
      scope.launch(Dispatchers.IO) {
        val tags = runCatching { genresRepository.genresForTrack(trackKey) }.getOrDefault(emptyList())
        if (cachedTrackGenreKey == trackKey && tags.isNotEmpty()) {
          cachedTrackGenreTags = tags
          withContext(Dispatchers.Main) { syncDeskBuddyPlaybackSignals() }
        }
      }
  }

  private fun syncDeskBuddyPlaybackSignals(
    isPlaying: Boolean = ::player.isInitialized && player.isPlaying,
  ) {
    deskBuddyController.updatePlaybackSignals(
      isPlaying = isPlaying,
      hasExternalAudioOutput = hasDeskBuddyExternalAudioOutput(),
      isSleepTimerActive = isDeskBuddySleepTimerActive(),
      isSleepMusic = resolveIsDeskBuddySleepMusic(),
    )
  }

  private fun startWidgetUpdates() {
    widgetUpdateJob?.cancel()
    widgetUpdateJob = scope.launch {
      while (isActive) {
        if (player.isPlaying) {
          if (isScreenOn) {
            updateWidgetUI(true)
          }
          deskBuddyController.onActivePlaybackTick(1)
        }
        delay(1000)
      }
    }
  }

  private fun stopWidgetUpdates() {
    widgetUpdateJob?.cancel()
    widgetUpdateJob = null
  }

  suspend fun getStreamUrl(mediaId: String): String? = streamResolver.getStreamUrl(mediaId)

  private fun initializeCast() {
    if (!dataStore.get(EnableGoogleCastKey, true)) return
    try {
      castConnectionHandler = CastConnectionHandler(this, scope, this)
      if (castConnectionHandler?.initialize() != true) {
        castConnectionHandler?.release()
        castConnectionHandler = null
        Timber.w("Google Cast not available on this device")
      }
    } catch (e: Exception) {
      Timber.e(e, "Failed to initialize Google Cast")
      castConnectionHandler?.release()
      castConnectionHandler = null
    }
  }

  override fun onPositionDiscontinuity(
    oldPosition: Player.PositionInfo,
    newPosition: Player.PositionInfo,
    reason: Int,
  ) {
    if (reason == Player.DISCONTINUITY_REASON_SEEK) {
      automixEngine.prepareAutomixForCurrentPair()
      automixEngine.scheduleCrossfade()
    }
  }

  private fun handleCrossfadeTrackSwapped(newPlayer: ExoPlayer, oldPlayer: ExoPlayer) {
    try {
      (mediaSession as MediaSession).player = SessionArtworkPlayer(this, newPlayer)
    } catch (e: Exception) {
      Timber.e(e, "Failed to swap player in MediaSession")
    }

    trackedMediaItem = newPlayer.currentMediaItem
    currentPlayingMediaId = newPlayer.currentMediaItem?.mediaId
    trackedDurationMs =
      newPlayer.duration.takeIf { it > 0 && it != C.TIME_UNSET }
        ?: (newPlayer.currentMediaItem?.metadata?.duration?.takeIf { it > 0 }?.times(1000L) ?: 0L)
    trackedAccumulatedPlayMs = 0L
    trackedPlayStartTs = if (newPlayer.isPlaying) System.currentTimeMillis() else 0L
    currentMediaMetadata.value = newPlayer.currentMetadata
    prefetchQueueArtwork()
    scrobbleHelper.syncPresenceWithMetadata()
  }

  private fun preloadUpcomingItems() {
    streamResolver.preloadUpcomingItems(
      preloadEnabled = cachedPreloadEnabled,
      preloadLimit = cachedPreloadLimit,
      preloadLyrics = cachedPreloadLyrics,
    )
  }

  companion object {
    private val AUTOMOTIVE_PACKAGES =
      setOf("com.google.android.projection.gearhead", "com.google.android.gms.car")

    private const val QUEUE_EXTEND_THRESHOLD = 6
    private const val PODCAST_SAVE_INTERVAL_MS = 5_000L
    private const val QUEUE_RESTORE_WAIT_MS = 8_000L
    private const val ARTWORK_WARM_TIMEOUT_MS = 2_000L

    private val YOUTUBE_VIDEO_ID = Regex("[A-Za-z0-9_-]{11}")
    private const val ARTWORK_PREFETCH_COUNT = 2

    const val ROOT = "root"
    const val SONG = "song"
    const val ARTIST = "artist"
    const val ALBUM = "album"
    const val PLAYLIST = "playlist"
    const val SPOTIFY_PLAYLIST = "spotify_playlist"
    const val SPOTIFY_SHOW = "spotify_show"
    const val YOUTUBE_PLAYLIST = "youtube_playlist"
    const val YOUTUBE_ARTIST = "youtube_artist"
    const val HOME = "home"
    const val HOME_SECTION = "home_section"
    const val LIBRARY = "library"
    const val HISTORY = "history"
    const val PODCAST = "podcast"
    const val SEARCH = "search"
    const val SHUFFLE_ACTION = "__shuffle__"

    const val CHANNEL_ID = "music_channel_01"
    const val NOTIFICATION_ID = 888
    const val APP_ACTIVE_CHANNEL_ID = "sonance_active_channel"
    const val APP_ACTIVE_NOTIFICATION_ID = 777
    const val ERROR_CODE_NO_STREAM = 1000001
    const val CHUNK_LENGTH = 512 * 1024L
    const val PERSISTENT_QUEUE_FILE = "persistent_queue.data"
    const val PERSISTENT_AUTOMIX_FILE = "persistent_automix.data"
    const val PERSISTENT_PLAYER_STATE_FILE = "persistent_player_state.data"
    const val MAX_CONSECUTIVE_ERR = 5
    const val MAX_RETRY_COUNT = 10

    private const val SPATIAL_AUDIO_WIDTH = 1.4f
    private const val TAG = "MusicService"

    @Volatile
    var isRunning = false
      private set

    fun showAppActiveNotification(context: Context) {
      try {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          val channel =
            NotificationChannel(
                APP_ACTIVE_CHANNEL_ID,
                context.getString(R.string.app_name),
                NotificationManager.IMPORTANCE_LOW,
              )
              .apply {
                description = context.getString(R.string.status_active)
                setShowBadge(false)
              }
          nm.createNotificationChannel(channel)
        }

        val pending =
          PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
              flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE,
          )

        val notification =
          NotificationCompat.Builder(context, APP_ACTIVE_CHANNEL_ID)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(context.getString(R.string.status_active))
            .setSmallIcon(R.drawable.ic_launcher_nobg)
            .setContentIntent(pending)
            .setOngoing(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        nm.notify(APP_ACTIVE_NOTIFICATION_ID, notification)
      } catch (e: Exception) {
        Timber.tag(TAG).e(e, "Failed to show app active notification")
      }
    }

    fun dismissAppActiveNotification(context: Context) {
      try {
        context
          .getSystemService(NotificationManager::class.java)
          ?.cancel(APP_ACTIVE_NOTIFICATION_ID)
      } catch (e: Exception) {
        Timber.tag(TAG).e(e, "Failed to dismiss app active notification")
      }
    }
  }
}
