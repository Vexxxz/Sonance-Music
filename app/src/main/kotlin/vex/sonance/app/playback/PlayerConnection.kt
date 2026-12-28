package vex.sonance.app.playback

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM
import androidx.media3.common.Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM
import androidx.media3.common.Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM
import androidx.media3.common.Player.REPEAT_MODE_OFF
import androidx.media3.common.Player.STATE_ENDED
import androidx.media3.common.Timeline
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import timber.log.Timber
import vex.sonance.app.constants.SponsorBlockEnabledKey
import vex.sonance.app.data.SponsorBlockRepository
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.extensions.currentMetadata
import vex.sonance.app.extensions.getCurrentQueueIndex
import vex.sonance.app.extensions.getQueueWindows
import vex.sonance.app.extensions.metadata
import vex.sonance.app.extensions.togglePlayPause
import vex.sonance.app.models.SponsorBlockSegment
import vex.sonance.app.playback.MusicService.MusicBinder
import vex.sonance.app.playback.queues.Queue
import vex.sonance.app.utils.PlaybackLogLevel
import vex.sonance.app.utils.PlaybackLogManager
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.reportException

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerConnection(
  context: Context,
  binder: MusicBinder,
  val database: MusicDatabase,
  val scope: CoroutineScope,
) : Player.Listener {
  val context: Context = context.applicationContext

  private companion object {
    private const val TAG = "PlayerConnection"
    private const val PLAYER_INIT_TIMEOUT_MS = 5000L
  }

  val service = binder.service
  private val playerReadinessFlow = service.isPlayerReady

  private fun getPlayerSafe(): ExoPlayer {
    return try {
      if (!playerReadinessFlow.value) {
        Timber.tag(TAG)
          .w(
            "Player accessed before service initialization complete; returning best-effort reference"
          )
      }
      service.player
    } catch (e: UninitializedPropertyAccessException) {
      Timber.tag(TAG).e(e, "Fatal: player property accessed but not initialized")
      throw IllegalStateException(
        "MusicService.player not initialized; possible race condition in service startup",
        e,
      )
    }
  }

  val player: ExoPlayer
    get() = getPlayerSafe()

  private val isPlayerInitialized = MutableStateFlow(service.isPlayerReady.value)

  val playbackState: MutableStateFlow<Int>
  private val playWhenReady: MutableStateFlow<Boolean>
  val isPlaying: kotlinx.coroutines.flow.StateFlow<Boolean>

  init {
    Timber.tag(TAG).d("PlayerConnection init: playerReady=${playerReadinessFlow.value}")

    val initialState =
      try {
        val initialPlayer = getPlayerSafe()
        Triple(
          initialPlayer.playbackState,
          initialPlayer.playWhenReady,
          initialPlayer.playWhenReady && initialPlayer.playbackState != STATE_ENDED,
        )
      } catch (e: Exception) {
        Timber.tag(TAG).e(e, "Error during PlayerConnection initialization, using defaults")
        Triple(Player.STATE_IDLE, false, false)
      }

    playbackState = MutableStateFlow(initialState.first)
    playWhenReady = MutableStateFlow(initialState.second)
    isPlaying =
      combine(playbackState, playWhenReady) { state, ready -> ready && state != STATE_ENDED }
        .stateIn(scope, SharingStarted.Lazily, initialState.third)

    scope.launch {
      playerReadinessFlow.collect { ready ->
        isPlayerInitialized.value = ready
        if (ready) {
          Timber.tag(TAG).d("Service player initialization detected by PlayerConnection")
        }
      }
    }

    Timber.tag(TAG).d("PlayerConnection state flows initialized successfully")
  }

  val isEffectivelyPlaying =
    combine(
        isPlaying,
        service.castConnectionHandler?.isCasting ?: MutableStateFlow(false),
        service.castConnectionHandler?.castIsPlaying ?: MutableStateFlow(false),
      ) { localPlaying, isCasting, castPlaying ->
        if (isCasting) castPlaying else localPlaying
      }
      .stateIn(
        scope,
        SharingStarted.Lazily,
        player.playbackState != STATE_ENDED && player.playWhenReady,
      )

  val mediaMetadata = MutableStateFlow(player.currentMetadata)
  val currentSong = mediaMetadata.flatMapLatest { database.song(it?.id) }
  val currentLyrics = mediaMetadata.flatMapLatest { mediaMetadata ->
    database.lyrics(mediaMetadata?.id)
  }
  val currentFormat = mediaMetadata.flatMapLatest { mediaMetadata ->
    database.format(mediaMetadata?.id)
  }
  val currentLiveAudioFormat = MutableStateFlow<Format?>(null)
  val isCurrentStreamFromExtension: kotlinx.coroutines.flow.StateFlow<Boolean> =
    service.currentStreamIsFromExtension

  val duration: kotlinx.coroutines.flow.StateFlow<Long> =
    combine(mediaMetadata, playbackState) { meta, state ->
        val playerDur =
          try {
            player.duration
          } catch (_: Exception) {
            androidx.media3.common.C.TIME_UNSET
          }
        vex.sonance.app.playback.PlaybackCutoffGuard.computeEffectiveDuration(
          canonicalDurationSeconds = meta?.duration,
          playerDurationMs = playerDur,
          isPlayerReady = state == Player.STATE_READY,
        )
      }
      .stateIn(scope, SharingStarted.Lazily, 0L)

  val queueTitle = MutableStateFlow<String?>(null)
  val queueWindows = MutableStateFlow<List<Timeline.Window>>(emptyList())
  val currentMediaItemIndex = MutableStateFlow(-1)
  val currentWindowIndex = MutableStateFlow(-1)

  val shuffleModeEnabled = MutableStateFlow(false)
  val repeatMode = MutableStateFlow(REPEAT_MODE_OFF)

  val canSkipPrevious = MutableStateFlow(true)
  val canSkipNext = MutableStateFlow(true)

  val error = MutableStateFlow<PlaybackException?>(null)
  val isMuted = service.isMuted

  val waitingForNetworkConnection = service.waitingForNetworkConnection
  val isCrossfading: kotlinx.coroutines.flow.StateFlow<Boolean> = service.isCrossfading
  val isAutomixing: kotlinx.coroutines.flow.StateFlow<Boolean> = service.isAutomixing
  val automixDebugInfo: kotlinx.coroutines.flow.StateFlow<MusicService.AutomixDebugInfo?> =
    service.automixDebugInfo

  var shouldBlockPlaybackChanges: (() -> Boolean)? = null

  @Volatile var allowInternalSync: Boolean = false

  var onSkipPrevious: (() -> Unit)? = null
  var onSkipNext: (() -> Unit)? = null

  private var attachedPlayer: Player? = null

  private val sponsorBlockRepository = SponsorBlockRepository()
  private var sponsorBlockJob: Job? = null
  private val sponsorBlockSegments = MutableStateFlow<List<SponsorBlockSegment>>(emptyList())

  init {
    try {

      scope.launch {
        service.playerFlow.collect { newPlayer ->
          if (newPlayer != null && newPlayer != attachedPlayer) {
            updateAttachedPlayer(newPlayer)
          }
        }
      }

      scope.launch {
        service.currentMediaMetadata.collect { newMeta ->
          if (newMeta != null) {
            mediaMetadata.value = newMeta
          }
        }
      }

      scope.launch {
        service.shuffleOrderVersion.collect {
          if (playerReadinessFlow.value && player.shuffleModeEnabled) {
            queueWindows.value = player.getQueueWindows()
            currentWindowIndex.value = player.getCurrentQueueIndex()
            updateCanSkipPreviousAndNext()
          }
        }
      }

      if (attachedPlayer == null && service.isPlayerReady.value) {
        updateAttachedPlayer(player)
      }

      Timber.tag(TAG).d("PlayerConnection flow observer registered")
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Failed to initialize PlayerConnection listener or state")

      throw e
    }
  }

  private fun updateAttachedPlayer(newPlayer: Player) {
    attachedPlayer?.removeListener(this)
    attachedPlayer = newPlayer
    newPlayer.addListener(this)

    playbackState.value = newPlayer.playbackState
    playWhenReady.value = newPlayer.playWhenReady
    mediaMetadata.value = newPlayer.currentMetadata
    queueTitle.value = service.queueTitle
    queueWindows.value = newPlayer.getQueueWindows()
    currentWindowIndex.value = newPlayer.getCurrentQueueIndex()
    currentMediaItemIndex.value = newPlayer.currentMediaItemIndex
    shuffleModeEnabled.value = newPlayer.shuffleModeEnabled
    repeatMode.value = newPlayer.repeatMode

    currentLiveAudioFormat.value = extractSelectedAudioFormat(newPlayer.currentTracks)

    Timber.tag(TAG).d("Attached to new player instance: $newPlayer")

    startSponsorBlockPolling()
  }

  fun playQueue(queue: Queue) {
    if (!playerReadinessFlow.value) {
      Timber.tag(TAG).w("playQueue called before player ready; delegating to service")
    }
    try {
      service.playQueue(queue)
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in playQueue")
      throw e
    }
  }

  fun startRadioSeamlessly() {

    if (shouldBlockPlaybackChanges?.invoke() == true) {
      Timber.tag("PlayerConnection").d("startRadioSeamlessly blocked - Listen Together guest")
      return
    }
    if (!playerReadinessFlow.value) {
      Timber.tag(TAG).w("startRadioSeamlessly called before player ready; delegating to service")
    }
    try {
      service.startRadioSeamlessly()
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in startRadioSeamlessly")
      throw e
    }
  }

  fun playNext(item: MediaItem) = playNext(listOf(item))

  fun playNext(items: List<MediaItem>) {

    if (!allowInternalSync && shouldBlockPlaybackChanges?.invoke() == true) {
      Timber.tag("PlayerConnection").d("playNext blocked - Listen Together guest")
      return
    }
    try {
      service.playNext(items)
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in playNext")
      throw e
    }
  }

  fun addToQueue(item: MediaItem) = addToQueue(listOf(item))

  fun addToQueue(items: List<MediaItem>) {

    if (!allowInternalSync && shouldBlockPlaybackChanges?.invoke() == true) {
      Timber.tag("PlayerConnection").d("addToQueue blocked - Listen Together guest")
      return
    }
    try {
      service.addToQueue(items)
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in addToQueue")
      throw e
    }
  }

  fun clearQueue(): MusicService.ClearedQueueState? {
    if (!allowInternalSync && shouldBlockPlaybackChanges?.invoke() == true) {
      Timber.tag("PlayerConnection").d("clearQueue blocked - Listen Together guest")
      return null
    }
    return try {
      service.clearQueue()
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in clearQueue")
      null
    }
  }

  fun restoreQueue(state: MusicService.ClearedQueueState) {
    if (!allowInternalSync && shouldBlockPlaybackChanges?.invoke() == true) {
      Timber.tag("PlayerConnection").d("restoreQueue blocked - Listen Together guest")
      return
    }
    try {
      service.restoreQueue(state)
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in restoreQueue")
    }
  }

  fun toggleLike() {
    try {
      service.toggleLike()
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in toggleLike")
    }
  }

  fun toggleMute() {
    service.toggleMute()
  }

  fun setMuted(muted: Boolean) {
    service.setMuted(muted)
  }

  fun toggleLibrary() {
    try {
      service.toggleLibrary()
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in toggleLibrary")
    }
  }

  fun togglePlayPause() {
    try {
      val castHandler = service.castConnectionHandler
      if (castHandler?.isCasting?.value == true) {
        if (castHandler.castIsPlaying.value) {
          castHandler.pause()
        } else {
          castHandler.play()
        }
      } else {
        player.togglePlayPause()
      }
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in togglePlayPause")
    }
  }

  fun play() {
    try {
      val castHandler = service.castConnectionHandler
      if (castHandler?.isCasting?.value == true) {
        castHandler.play()
      } else {
        if (player.playbackState == Player.STATE_IDLE) {
          player.prepare()
        }
        player.playWhenReady = true
      }
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in play")
    }
  }

  fun pause() {
    try {
      val castHandler = service.castConnectionHandler
      if (castHandler?.isCasting?.value == true) {
        castHandler.pause()
      } else {
        player.playWhenReady = false
      }
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in pause")
    }
  }

  fun seekTo(position: Long) {
    try {
      val castHandler = service.castConnectionHandler
      if (castHandler?.isCasting?.value == true) {
        castHandler.seekTo(position)
      } else {
        player.seekTo(position)
      }
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in seekTo")
    }
  }

  fun seekToNext() {
    try {

      val castHandler = service.castConnectionHandler
      if (castHandler?.isCasting?.value == true) {
        castHandler.skipToNext()
        return
      }
      val isBoundedQueue = service.currentQueue.isBoundedCollectionQueue()

      if (player.hasNextMediaItem()) {
        player.seekToNext()
      } else if (isBoundedQueue) {
        if (player.mediaItemCount > 0) {
          val firstWindow =
            player.currentTimeline
              .getFirstWindowIndex(player.shuffleModeEnabled)
              .takeIf { it != C.INDEX_UNSET } ?: 0
          player.seekToDefaultPosition(firstWindow)
        } else {
          return
        }
      } else if (service.automixItems.value.isNotEmpty()) {
        service.addToQueueAutomix(service.automixItems.value[0], 0)
        player.seekToNext()
      } else {
        service.startRadioSeamlessly(jumpToFirst = true)
      }
      if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) {
        player.prepare()
      }
      player.playWhenReady = true
      onSkipNext?.invoke()
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in seekToNext")
    }
  }

  var onRestartSong: (() -> Unit)? = null

  fun seekToPrevious() {
    try {

      val castHandler = service.castConnectionHandler
      if (castHandler?.isCasting?.value == true) {
        castHandler.skipToPrevious()
        return
      }

      if (player.currentPosition > 3000 || !player.hasPreviousMediaItem()) {
        player.seekTo(0)
        if (
          player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED
        ) {
          player.prepare()
        }
        player.playWhenReady = true
        onRestartSong?.invoke()
      } else {

        player.seekToPreviousMediaItem()
        if (
          player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED
        ) {
          player.prepare()
        }
        player.playWhenReady = true
        onSkipPrevious?.invoke()
      }
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in seekToPrevious")
    }
  }

  fun skipToPreviousItem() {
    try {
      val castHandler = service.castConnectionHandler
      if (castHandler?.isCasting?.value == true) {
        castHandler.skipToPrevious()
        return
      }
      if (!player.hasPreviousMediaItem()) return
      player.seekToPreviousMediaItem()
      if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) {
        player.prepare()
      }
      player.playWhenReady = true
      onSkipPrevious?.invoke()
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in skipToPreviousItem")
    }
  }

  override fun onPlaybackStateChanged(state: Int) {
    playbackState.value = state
    error.value = player.playerError
    if (state == Player.STATE_IDLE) {
      currentLiveAudioFormat.value = null
    }
    if (mediaMetadata.value == null) {
      mediaMetadata.value = player.currentMetadata
    }
    updateCanSkipPreviousAndNext()
  }

  override fun onPlayWhenReadyChanged(
    newPlayWhenReady: Boolean,
    reason: Int,
  ) {
    playWhenReady.value = newPlayWhenReady
  }

  override fun onPositionDiscontinuity(
    oldPosition: Player.PositionInfo,
    newPosition: Player.PositionInfo,
    reason: Int,
  ) {
    val meta = player.currentMetadata
    if (meta != null) {
      mediaMetadata.value = meta
    }
    currentMediaItemIndex.value = player.currentMediaItemIndex
    currentWindowIndex.value = player.getCurrentQueueIndex()
    updateCanSkipPreviousAndNext()
  }

  override fun onMediaMetadataChanged(mediaMetadata: androidx.media3.common.MediaMetadata) {
    val meta = player.currentMetadata
    if (meta != null) {
      this.mediaMetadata.value = meta
    }
  }

  override fun onMediaItemTransition(
    mediaItem: MediaItem?,
    reason: Int,
  ) {
    currentLiveAudioFormat.value = null
    mediaMetadata.value = mediaItem?.metadata ?: player.currentMetadata
    currentMediaItemIndex.value = player.currentMediaItemIndex
    currentWindowIndex.value = player.getCurrentQueueIndex()
    updateCanSkipPreviousAndNext()
  }

  override fun onTracksChanged(tracks: Tracks) {
    currentLiveAudioFormat.value = extractSelectedAudioFormat(tracks)
  }

  private fun extractSelectedAudioFormat(tracks: Tracks): Format? {
    for (group in tracks.groups) {
      if (group.type == C.TRACK_TYPE_AUDIO && group.isSelected) {
        for (i in 0 until group.length) {
          if (group.isTrackSelected(i)) {
            return group.getTrackFormat(i)
          }
        }
      }
    }
    return null
  }

  override fun onTimelineChanged(
    timeline: Timeline,
    reason: Int,
  ) {
    mediaMetadata.value = player.currentMediaItem?.metadata ?: player.currentMetadata
    queueWindows.value = player.getQueueWindows()
    queueTitle.value = service.queueTitle
    currentMediaItemIndex.value = player.currentMediaItemIndex
    currentWindowIndex.value = player.getCurrentQueueIndex()
    updateCanSkipPreviousAndNext()
  }

  override fun onShuffleModeEnabledChanged(enabled: Boolean) {
    shuffleModeEnabled.value = enabled
    queueWindows.value = player.getQueueWindows()
    currentWindowIndex.value = player.getCurrentQueueIndex()
    updateCanSkipPreviousAndNext()
  }

  override fun onRepeatModeChanged(mode: Int) {
    repeatMode.value = mode
    updateCanSkipPreviousAndNext()
  }

  override fun onPlayerErrorChanged(playbackError: PlaybackException?) {
    if (playbackError != null) {
      currentLiveAudioFormat.value = null
      reportException(playbackError)
      PlaybackLogManager.log(PlaybackLogLevel.ERROR, "Player Error", playbackError.message)
    }
    error.value = playbackError
  }

  private fun updateCanSkipPreviousAndNext() {
    if (
      !player.currentTimeline.isEmpty &&
        player.currentMediaItemIndex != androidx.media3.common.C.INDEX_UNSET &&
        player.currentMediaItemIndex >= 0 &&
        player.currentMediaItemIndex < player.currentTimeline.windowCount
    ) {
      val window = player.currentTimeline.getWindow(player.currentMediaItemIndex, Timeline.Window())
      canSkipPrevious.value =
        player.isCommandAvailable(COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM) ||
          !window.isLive ||
          player.isCommandAvailable(COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
      val isBoundedQueue = service.currentQueue.isBoundedCollectionQueue()
      canSkipNext.value =
        if (isBoundedQueue) {
          player.hasNextMediaItem() || player.mediaItemCount > 1
        } else {
          window.isLive && window.isDynamic ||
            player.isCommandAvailable(COMMAND_SEEK_TO_NEXT_MEDIA_ITEM) ||
            service.automixItems.value.isNotEmpty() ||
            mediaMetadata.value != null ||
            player.mediaItemCount > 0
        }
    } else {
      canSkipPrevious.value = false
      canSkipNext.value = false
    }
  }

  fun reshuffle() {
    service.reshuffle()
  }

  private fun startSponsorBlockPolling() {
    sponsorBlockJob?.cancel()
    sponsorBlockJob = scope.launch {
      val sponsorBlockEnabledFlow =
        context.dataStore.data.map {
          (try {
            it[SponsorBlockEnabledKey]
          } catch (e: Exception) {
            null
          }) ?: false
        }

      launch {
        combine(mediaMetadata, sponsorBlockEnabledFlow.distinctUntilChanged()) { metadata, enabled ->
            metadata?.id to enabled
          }
          .distinctUntilChanged()
          .collect { (videoId, enabled) ->
            if (enabled && videoId != null) {
              sponsorBlockSegments.value = sponsorBlockRepository.getSkipSegments(videoId)
            } else {
              sponsorBlockSegments.value = emptyList()
            }
          }
      }

      launch {
        combine(sponsorBlockSegments, isPlaying) { segments, playing ->
            segments to playing
          }
          .collectLatest { (currentSegments, playing) ->
            if (!playing || currentSegments.isEmpty()) return@collectLatest
            while (isActive) {
              if (player.isPlaying) {
                val currentPosSec = player.currentPosition / 1000f
                for (segment in currentSegments) {
                  if (currentPosSec >= segment.segment[0] && currentPosSec < segment.segment[1]) {
                    Timber.d(
                      "SponsorBlock: skipping segment ${segment.category} from ${segment.segment[0]} to ${segment.segment[1]}"
                    )
                    player.seekTo((segment.segment[1] * 1000).toLong())
                    break
                  }
                }
              }
              delay(500)
            }
          }
      }
    }
  }

  fun dispose() {
    try {
      sponsorBlockJob?.cancel()
      attachedPlayer?.removeListener(this)
      attachedPlayer = null
      Timber.tag(TAG).d("PlayerConnection disposed successfully")
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error during PlayerConnection disposal")
    }
  }
}
