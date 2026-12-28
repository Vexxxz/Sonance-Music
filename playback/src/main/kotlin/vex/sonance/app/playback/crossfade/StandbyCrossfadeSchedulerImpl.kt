package vex.sonance.app.playback.crossfade

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Coordinates pre-arming a standby [ExoPlayer] ahead of track end and executing an equal-power
 * crossfade transition before handing off playback to the incoming player.
 */
class StandbyCrossfadeSchedulerImpl(
  private val scope: CoroutineScope,
  override val preArmManager: AdaptivePreArmManager = AdaptivePreArmManager(),
) : StandbyCrossfadeScheduler {

  private val _isCrossfading = MutableStateFlow(false)
  override val isCrossfading: StateFlow<Boolean> = _isCrossfading.asStateFlow()

  private val _armedState = MutableStateFlow<ArmedStatus>(ArmedStatus.Idle)
  override val armedState: StateFlow<ArmedStatus> = _armedState.asStateFlow()

  override var onCrossfadeSwapped:
    ((outgoingPlayer: ExoPlayer, incomingPlayer: ExoPlayer) -> Unit)? =
    null

  private var nextMediaItem: MediaItem? = null
  private var crossfadeDurationMs: Long = 0L
  private var standbyPlayerInstance: ExoPlayer? = null
  private var standbyListener: Player.Listener? = null
  private var activePrimaryPlayer: ExoPlayer? = null
  private var crossfadeJob: Job? = null
  private var prepStartTimeMs: Long = 0L

  override fun onQueueOrTrackChanged(
    primaryPlayer: ExoPlayer,
    nextItem: MediaItem?,
    crossfadeDurationMs: Long,
  ) {
    if (nextMediaItem?.mediaId != nextItem?.mediaId) {
      cancelCrossfade()
    }
    this.nextMediaItem = nextItem
    this.crossfadeDurationMs = crossfadeDurationMs
  }

  override fun onPlaybackPositionTick(
    primaryPlayer: ExoPlayer,
    currentPositionMs: Long,
    durationMs: Long,
    playerFactory: () -> ExoPlayer,
  ) {
    val targetItem = nextMediaItem ?: return
    if (crossfadeDurationMs <= 0 || durationMs <= crossfadeDurationMs) return

    val remainingMs = durationMs - currentPositionMs
    val leadTimeMs = preArmManager.currentLeadTimeMs

    if (
      _armedState.value is ArmedStatus.Idle &&
        remainingMs <= leadTimeMs &&
        remainingMs > crossfadeDurationMs
    ) {
      preArmStandbyPlayer(targetItem, playerFactory)
    }

    if (
      _armedState.value is ArmedStatus.Armed &&
        remainingMs <= crossfadeDurationMs &&
        !_isCrossfading.value
    ) {
      startCrossfade(primaryPlayer)
    }
  }

  fun onStandbyPlayerStateChanged(playbackState: Int) {
    val current = _armedState.value
    if (current !is ArmedStatus.Preparing || playbackState != Player.STATE_READY) return

    val prepDuration = System.currentTimeMillis() - prepStartTimeMs
    if (prepDuration > 0) {
      preArmManager.recordPreparationDuration(prepDuration)
    }
    standbyPlayerInstance?.let { standby ->
      _armedState.value = ArmedStatus.Armed(standby, current.targetMediaId)
    }
  }

  override fun triggerCrossfadeNow(primaryPlayer: ExoPlayer) {
    if (!_isCrossfading.value && _armedState.value is ArmedStatus.Armed) {
      startCrossfade(primaryPlayer)
    }
  }

  override fun cancelCrossfade() {
    crossfadeJob?.cancel()
    crossfadeJob = null
    _isCrossfading.value = false
    _armedState.value = ArmedStatus.Idle

    activePrimaryPlayer?.let { runCatching { it.volume = 1.0f } }
    activePrimaryPlayer = null
    releaseStandbyPlayer()
  }

  override fun release() {
    cancelCrossfade()
  }

  private fun preArmStandbyPlayer(targetItem: MediaItem, playerFactory: () -> ExoPlayer) {
    prepStartTimeMs = System.currentTimeMillis()
    _armedState.value = ArmedStatus.Preparing(targetItem.mediaId, prepStartTimeMs)

    val standby =
      playerFactory().apply {
        volume = 0f
        playWhenReady = false
      }
    val listener =
      object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
          onStandbyPlayerStateChanged(playbackState)
        }
      }

    standbyPlayerInstance = standby
    standbyListener = listener
    standby.addListener(listener)
    standby.setMediaItem(targetItem)
    standby.prepare()

    if (standby.playbackState == Player.STATE_READY) {
      onStandbyPlayerStateChanged(Player.STATE_READY)
    }
  }

  private fun startCrossfade(primaryPlayer: ExoPlayer) {
    val standby = standbyPlayerInstance ?: return
    if (_isCrossfading.value) return

    activePrimaryPlayer = primaryPlayer
    _isCrossfading.value = true
    standby.playWhenReady = true

    crossfadeJob?.cancel()
    crossfadeJob = scope.launch {
      runCrossfadeLoop(primaryPlayer, standby)
      completeCrossfadeSwap(primaryPlayer, standby)
    }
  }

  private suspend fun runCrossfadeLoop(outgoing: ExoPlayer, incoming: ExoPlayer) {
    val steps = (crossfadeDurationMs / FADE_TICK_MS).toInt().coerceAtLeast(MIN_FADE_STEPS)
    for (i in 0..steps) {
      val progress = i.toFloat() / steps.toFloat()
      _armedState.value = ArmedStatus.Fading(progress)
      val gains = EqualPowerCurve.calculateGains(progress)
      runCatching {
        outgoing.volume = gains.outgoingGain
        incoming.volume = gains.incomingGain
      }
      delay(FADE_TICK_MS)
    }

    runCatching {
      outgoing.volume = 1.0f
      incoming.volume = 1.0f
    }
  }

  private fun completeCrossfadeSwap(outgoing: ExoPlayer, incoming: ExoPlayer) {
    _isCrossfading.value = false
    _armedState.value = ArmedStatus.Idle
    standbyListener?.let { incoming.removeListener(it) }
    standbyListener = null
    standbyPlayerInstance = null
    activePrimaryPlayer = null
    onCrossfadeSwapped?.invoke(outgoing, incoming)
  }

  private fun releaseStandbyPlayer() {
    standbyPlayerInstance?.let { standby ->
      runCatching {
        standbyListener?.let { standby.removeListener(it) }
        standby.stop()
        standby.clearMediaItems()
        standby.release()
      }
    }
    standbyListener = null
    standbyPlayerInstance = null
  }

  private companion object {
    const val FADE_TICK_MS = 20L
    const val MIN_FADE_STEPS = 10
  }
}
