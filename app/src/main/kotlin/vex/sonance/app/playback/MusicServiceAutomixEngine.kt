package vex.sonance.app.playback

import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Player.REPEAT_MODE_OFF
import androidx.media3.common.Player.REPEAT_MODE_ONE
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import java.util.Collections
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import vex.sonance.app.constants.ShufflePlaylistFirstKey
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.BeatInfoEntity
import vex.sonance.app.extensions.setOffloadEnabled
import vex.sonance.app.playback.audio.BeatAnalyzer
import vex.sonance.app.playback.audio.SilenceDetectorAudioProcessor
import vex.sonance.app.playback.crossfade.AdaptivePreArmManager
import vex.sonance.app.playback.crossfade.EqualPowerCurve
import vex.sonance.app.playback.queues.Queue
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get
import vex.sonance.app.utils.isLocalMediaId
import vex.sonance.audio.usb.DacDeviceState
import vex.sonance.audio.usb.UsbDacManager
import vex.sonance.dsp.audio.AutomixDuckAudioProcessor
import vex.sonance.dsp.audio.CustomEqualizerAudioProcessor
import vex.sonance.dsp.audio.StereoWidenerAudioProcessor
import vex.sonance.dsp.controller.DspController

/**
 * Coordinates crossfade transitions, beat-aligned DJ automix planning, lookahead beat analysis,
 * secondary player prebuffering, and equal-power bass-swap fades.
 */
@androidx.annotation.OptIn(UnstableApi::class)
internal class MusicServiceAutomixEngine(
  private val service: MusicService,
  private val scope: CoroutineScope,
  private val database: MusicDatabase,
  private val dspController: DspController,
  private val usbDacManager: UsbDacManager,
  private val scrobbleHelper: MusicServiceScrobbleHelper,
  private val podcastHelper: MusicServicePodcastHelper,
  private val createExoPlayerCallback: () -> ExoPlayer,
  private val playerProvider: () -> ExoPlayer,
  private val onPlayerSwapped: (ExoPlayer) -> Unit,
  private val analysisDataSourceFactoryProvider: () -> DataSource.Factory,
  private val playerSilenceProcessors: MutableMap<Player, SilenceDetectorAudioProcessor>,
  private val playerDuckProcessors: MutableMap<Player, AutomixDuckAudioProcessor>,
  private val playerStereoWideners: MutableMap<Player, StereoWidenerAudioProcessor>,
  private val playerEqProcessors: MutableMap<Player, CustomEqualizerAudioProcessor>,
  private val isCrossfading: MutableStateFlow<Boolean>,
  private val isAutomixing: MutableStateFlow<Boolean>,
  private val automixDebugInfo: MutableStateFlow<MusicService.AutomixDebugInfo?>,
  private val isBitPerfectEnabledProvider: () -> Boolean,
  private val cachedRepeatModeProvider: () -> Int,
  private val currentQueueProvider: () -> Queue,
  private val pauseAtEndOwnerProvider: () -> Queue?,
  private val sleepTimerProvider: () -> SleepTimer,
  private val isSleepTimerActiveForEnd: () -> Boolean,
  private val isServiceRunning: () -> Boolean,
  private val onTrackSwapped: (newPlayer: ExoPlayer, oldPlayer: ExoPlayer) -> Unit,
  private val applyShuffleOrderCallback: (Int, Int, Boolean) -> Unit,
) {
  private enum class BeatAnalysisPriority {
    IMMEDIATE,
    LOOKAHEAD,
  }

  private data class BeatAnalysisHandle(
    val priority: BeatAnalysisPriority,
    val job: Job,
  )

  private data class AutomixPair(
    val currentId: String,
    val nextId: String,
  )

  private data class AutomixPlan(
    val currentId: String,
    val nextId: String,
    val triggerTimeMs: Long,
    val incomingStartMs: Long,
    val tempoRatio: Float,
    val pitchRatio: Float = 1f,
    val overlapMs: Long,
  )

  private data class AutomixPlanResult(
    val plan: AutomixPlan?,
    val pairAnalyzed: Boolean,
  )

  private data class PrebufferedTransition(
    val player: ExoPlayer,
    val plan: AutomixPlan?,
    val targetMediaId: String,
    val prepStartTimeMs: Long = System.currentTimeMillis(),
  )

  var secondaryPlayer: ExoPlayer? = null
    private set

  var fadingPlayer: ExoPlayer? = null
    private set

  private var crossfadeEnabled = false
  private var crossfadeDuration = 5000f
  private var crossfadeGapless = true
  private var crossfadeTriggerJob: Job? = null
  private var crossfadeJob: Job? = null

  private val preArmManager by lazy { AdaptivePreArmManager() }
  private var automixEnabled = false
  private var activeAutomixPlan: AutomixPlan? = null
  private var prebuffered: PrebufferedTransition? = null

  private val beatAnalysisJobs =
    Collections.synchronizedMap(mutableMapOf<String, BeatAnalysisHandle>())
  private val immediateBeatAnalysisMutex = Mutex()
  private val lookaheadBeatAnalysisMutex = Mutex()

  private val secondaryPlayerListener =
    object : Player.Listener {
      override fun onPlayerError(error: PlaybackException) {
        Timber.tag(TAG).e(error, "Secondary player error")
        secondaryPlayer?.stop()
        secondaryPlayer?.clearMediaItems()
        secondaryPlayer = null
      }
    }

  fun onCrossfadePreferenceChanged(enabled: Boolean, durationSeconds: Float, gapless: Boolean) {
    crossfadeEnabled = enabled
    crossfadeDuration = durationSeconds * 1000f
    crossfadeGapless = gapless
    if (enabled) {
      prepareAutomixForCurrentPair()
      scheduleCrossfade()
    } else {
      crossfadeTriggerJob?.cancel()
      crossfadeTriggerJob = null
      automixDebugInfo.value = null
    }
  }

  fun onAutomixPreferenceChanged(enabled: Boolean) {
    automixEnabled = enabled
    if (enabled) {
      prepareAutomixForCurrentPair()
      scheduleCrossfade()
    } else {
      crossfadeTriggerJob?.cancel()
      crossfadeTriggerJob = null
      activeAutomixPlan = null
      automixDebugInfo.value = null
      scheduleCrossfade()
    }
  }

  fun setSecondarySkipSilence(skipSilence: Boolean) {
    secondaryPlayer?.skipSilenceEnabled = skipSilence
  }

  fun setSecondaryOffloadEnabled(useOffload: Boolean) {
    secondaryPlayer?.setOffloadEnabled(useOffload)
  }

  fun prepareAutomixForCurrentPair() {
    if (!automixEnabled || !crossfadeEnabled || isCrossfading.value) return
    val pair = currentAutomixPair() ?: return
    maybeAnalyzeBeat(pair.currentId, BeatAnalysisPriority.IMMEDIATE)
    if (pair.nextId != pair.currentId) {
      maybeAnalyzeBeat(pair.nextId, BeatAnalysisPriority.IMMEDIATE)
    }
  }

  fun scheduleCrossfade() {
    crossfadeTriggerJob?.cancel()
    crossfadeTriggerJob = null
    releasePrebuffered()

    val currentQueue = currentQueueProvider()
    val pauseAtEndOwner = pauseAtEndOwnerProvider()
    if (pauseAtEndOwner != null && pauseAtEndOwner === currentQueue) return

    val player = playerProvider()
    if (
      !crossfadeEnabled || player.duration == C.TIME_UNSET || player.duration <= crossfadeDuration
    ) {
      return
    }
    if (podcastHelper.isCurrentEpisode || podcastHelper.isNextItemEpisode()) return
    if (crossfadeGapless && isNextItemGapless()) return
    if (!player.hasNextMediaItem() && player.repeatMode != REPEAT_MODE_ONE) return

    val baseTriggerTime = player.duration - crossfadeDuration.toLong()
    if (baseTriggerTime - player.currentPosition <= 0) return

    val targetMediaId = player.currentMediaItem?.mediaId
    val trackDuration = player.duration

    crossfadeTriggerJob = scope.launch {
      if (!automixEnabled) automixDebugInfo.value = null
      val planResult =
        if (automixEnabled) {
          computeAutomixPlan(trackDuration)
        } else {
          AutomixPlanResult(plan = null, pairAnalyzed = false)
        }
      val plan = planResult.plan
      if (automixEnabled && planResult.pairAnalyzed) analyzeUpcomingTracks()

      val triggerTime = plan?.triggerTimeMs ?: baseTriggerTime
      if (triggerTime - player.currentPosition <= 0) return@launch

      var prebufferStarted = false
      while (isActive) {
        if (player.currentMediaItem?.mediaId != targetMediaId) return@launch
        val remaining = triggerTime - player.currentPosition
        if (remaining <= 0) break
        if (!prebufferStarted && remaining <= preArmManager.currentLeadTimeMs) {
          prebufferStarted = true
          prebufferSecondaryPlayer(plan)
        }
        delay(minOf(remaining, 100L))
      }

      if (
        isActive &&
          player.isPlaying &&
          player.currentMediaItem?.mediaId == targetMediaId &&
          !isSleepTimerActiveForEnd()
      ) {
        if (plan != null && !isAutomixPlanCurrent(plan)) {
          scheduleCrossfade()
          return@launch
        }
        startCrossfade(plan)
      }
    }
  }

  fun pauseAndCancelForTaskRemoved() {
    crossfadeTriggerJob?.cancel()
    crossfadeJob?.cancel()
    releasePrebuffered()
    fadingPlayer?.pause()
    secondaryPlayer?.pause()
  }

  fun destroy() {
    crossfadeTriggerJob?.cancel()
    crossfadeJob?.cancel()
    releasePrebuffered()
    secondaryPlayer?.release()
    secondaryPlayer = null
    if (fadingPlayer != null) cleanupCrossfade()
  }

  private fun currentAutomixPair(): AutomixPair? {
    val player = playerProvider()
    val currentId = player.currentMediaItem?.mediaId ?: return null
    val nextId =
      if (cachedRepeatModeProvider() == REPEAT_MODE_ONE) {
        currentId
      } else {
        val nextIndex = player.nextMediaItemIndex
        if (nextIndex == C.INDEX_UNSET) return null
        player.getMediaItemAt(nextIndex).mediaId
      }
    return AutomixPair(currentId, nextId)
  }

  private fun isAutomixPlanCurrent(plan: AutomixPlan): Boolean {
    val pair = currentAutomixPair() ?: return false
    return pair.currentId == plan.currentId && pair.nextId == plan.nextId
  }

  private suspend fun computeAutomixPlan(trackDuration: Long): AutomixPlanResult {
    val pair = currentAutomixPair() ?: return AutomixPlanResult(plan = null, pairAnalyzed = false)
    val (outBeat, inBeat) =
      withContext(Dispatchers.IO) {
        database.beatInfo(pair.currentId) to database.beatInfo(pair.nextId)
      }

    if (outBeat == null) maybeAnalyzeBeat(pair.currentId, BeatAnalysisPriority.IMMEDIATE)
    if (inBeat == null && pair.nextId != pair.currentId) {
      maybeAnalyzeBeat(pair.nextId, BeatAnalysisPriority.IMMEDIATE)
    }

    val partialDebug =
      MusicService.AutomixDebugInfo(
        status = "",
        outBpm = outBeat?.bpm,
        outConfidence = outBeat?.confidence,
        outMixOutMs = outBeat?.mixOutPointMs,
        inBpm = inBeat?.bpm,
        inConfidence = inBeat?.confidence,
        inMixInMs = inBeat?.mixInPointMs,
      )

    if (outBeat == null || inBeat == null) {
      val missingLabel =
        listOfNotNull(
            if (outBeat == null) "current" else null,
            if (inBeat == null) "next" else null,
          )
          .joinToString("+")
      automixDebugInfo.value =
        partialDebug.copy(status = "fallback: analysis pending ($missingLabel)")
      return AutomixPlanResult(plan = null, pairAnalyzed = false)
    }

    if (
      outBeat.confidence < 0.3f || inBeat.confidence < 0.3f || outBeat.bpm <= 0f || inBeat.bpm <= 0f
    ) {
      automixDebugInfo.value = partialDebug.copy(status = "fallback: low confidence")
      return AutomixPlanResult(plan = null, pairAnalyzed = true)
    }

    val phraseWindow = computePhraseWindow(outBeat, trackDuration)
    if (phraseWindow == null) {
      automixDebugInfo.value = partialDebug.copy(status = "fallback: trigger out of range")
      return AutomixPlanResult(plan = null, pairAnalyzed = true)
    }

    val plan =
      AutomixPlan(
        currentId = pair.currentId,
        nextId = pair.nextId,
        triggerTimeMs = phraseWindow.first,
        incomingStartMs = computeIncomingStartMs(inBeat),
        tempoRatio = computeTempoRatio(outBeat.bpm, inBeat.bpm),
        pitchRatio = computeHarmonicPitchRatio(outBeat, inBeat),
        overlapMs = phraseWindow.second,
      )

    Timber.tag(TAG)
      .d(
        "Automix plan: trigger=%dms incomingStart=%dms tempoRatio=%.3f pitchRatio=%.3f overlap=%dms",
        plan.triggerTimeMs,
        plan.incomingStartMs,
        plan.tempoRatio,
        plan.pitchRatio,
        plan.overlapMs,
      )
    automixDebugInfo.value =
      partialDebug.copy(
        status = "plan ready",
        triggerTimeMs = plan.triggerTimeMs,
        incomingStartMs = plan.incomingStartMs,
        tempoRatio = plan.tempoRatio,
      )
    return AutomixPlanResult(plan = plan, pairAnalyzed = true)
  }

  private fun computePhraseWindow(
    outBeat: BeatInfoEntity,
    trackDuration: Long,
  ): Pair<Long, Long>? {
    val periodMs = (60_000f / outBeat.bpm).toDouble()
    val overlapMs = (16 * periodMs).toLong().coerceIn(6_000L, 16_000L)
    val latestTrigger = trackDuration - overlapMs
    val mixOut = outBeat.mixOutPointMs?.takeIf { it > 0 }
    val effectiveTrigger = mixOut?.coerceAtMost(latestTrigger) ?: latestTrigger

    val phraseMs = periodMs * 8
    val anchor = maxOf(effectiveTrigger, playerProvider().currentPosition + 1000)
    val k = ((anchor - outBeat.firstBeatOffsetMs) / phraseMs).toLong()
    var triggerTime = (outBeat.firstBeatOffsetMs + k * phraseMs).toLong()
    if (triggerTime < anchor) {
      triggerTime = (outBeat.firstBeatOffsetMs + (k + 1) * phraseMs).toLong()
    }

    val roomMs = trackDuration - 500 - triggerTime
    val effectiveOverlapMs = overlapMs.coerceAtMost(roomMs)
    if (effectiveOverlapMs < 3000L || triggerTime >= trackDuration - 3000) return null
    return triggerTime to effectiveOverlapMs
  }

  private fun computeTempoRatio(outBpm: Float, inBpm: Float): Float {
    var ratio = outBpm / inBpm
    while (ratio > 1.5f) ratio /= 2f
    while (ratio < 0.667f) ratio *= 2f
    return if (ratio in 0.92f..1.08f) ratio else 1f
  }

  private fun computeHarmonicPitchRatio(outBeat: BeatInfoEntity, inBeat: BeatInfoEntity): Float {
    val outKeyClass = outBeat.keyPitchClass ?: return 1f
    val inKeyClass = inBeat.keyPitchClass ?: return 1f
    val outEffective = if (outBeat.keyIsMinor == true) (outKeyClass + 3) % 12 else outKeyClass
    val inEffective = if (inBeat.keyIsMinor == true) (inKeyClass + 3) % 12 else inKeyClass
    var semitoneShift = (outEffective - inEffective) % 12
    if (semitoneShift > 6) semitoneShift -= 12
    if (semitoneShift < -6) semitoneShift += 12
    return if (semitoneShift != 0 && kotlin.math.abs(semitoneShift) <= 3) {
      Math.pow(2.0, semitoneShift / 12.0).toFloat()
    } else {
      1f
    }
  }

  private fun computeIncomingStartMs(inBeat: BeatInfoEntity): Long {
    val inPeriodMs = (60_000f / inBeat.bpm).toDouble()
    val rawStart = inBeat.mixInPointMs?.takeIf { it > 0 } ?: inBeat.firstBeatOffsetMs
    val inPhraseMs = inPeriodMs * 8
    val inK =
      kotlin.math.ceil((rawStart - inBeat.firstBeatOffsetMs) / inPhraseMs).toLong().coerceAtLeast(0)
    return (inBeat.firstBeatOffsetMs + inK * inPhraseMs).toLong()
  }

  private fun analyzeUpcomingTracks() {
    val player = playerProvider()
    val timeline = player.currentTimeline
    if (timeline.isEmpty) return
    var index =
      timeline.getNextWindowIndex(
        player.currentMediaItemIndex,
        REPEAT_MODE_OFF,
        player.shuffleModeEnabled,
      )
    if (index == C.INDEX_UNSET) return
    repeat(2) {
      index = timeline.getNextWindowIndex(index, REPEAT_MODE_OFF, player.shuffleModeEnabled)
      if (index == C.INDEX_UNSET) return
      maybeAnalyzeBeat(player.getMediaItemAt(index).mediaId, BeatAnalysisPriority.LOOKAHEAD)
    }
  }

  private fun maybeAnalyzeBeat(
    mediaId: String,
    priority: BeatAnalysisPriority = BeatAnalysisPriority.IMMEDIATE,
  ) {
    synchronized(beatAnalysisJobs) {
      val existing = beatAnalysisJobs[mediaId]
      if (existing != null) {
        if (
          priority == BeatAnalysisPriority.IMMEDIATE &&
            existing.priority == BeatAnalysisPriority.LOOKAHEAD
        ) {
          Timber.tag(TAG).d("Beat analysis priority promoted in place for %s", mediaId)
          beatAnalysisJobs[mediaId] = existing.copy(priority = BeatAnalysisPriority.IMMEDIATE)
        }
        return
      }

      val job =
        scope.launch(Dispatchers.IO) {
          val mutex =
            when (priority) {
              BeatAnalysisPriority.IMMEDIATE -> immediateBeatAnalysisMutex
              BeatAnalysisPriority.LOOKAHEAD -> lookaheadBeatAnalysisMutex
            }
          mutex.withLock {
            try {
              runBeatAnalysis(mediaId)
            } catch (e: CancellationException) {
              Timber.tag(TAG).d("Beat analysis cancelled for %s (%s)", mediaId, priority)
              throw e
            } catch (e: Exception) {
              Timber.tag(TAG).w(e, "Beat analysis failed for $mediaId")
            } finally {
              synchronized(beatAnalysisJobs) {
                val current = beatAnalysisJobs[mediaId]
                if (current?.job == coroutineContext[Job]) {
                  beatAnalysisJobs.remove(mediaId)
                }
              }
            }
          }
        }
      beatAnalysisJobs[mediaId] = BeatAnalysisHandle(priority, job)
    }
  }

  private suspend fun runBeatAnalysis(mediaId: String) {
    val existing = database.beatInfo(mediaId)
    if (existing != null && !(existing.bpm > 0f && existing.mixOutPointMs == null)) return

    val startedAt = SystemClock.elapsedRealtime()
    val analysisContext = coroutineContext
    fun timedOutOrCancelled(): Boolean =
      !analysisContext.isActive ||
        SystemClock.elapsedRealtime() - startedAt > BEAT_ANALYSIS_TIMEOUT_MS

    val result: BeatAnalyzer.Result?
    val dataComplete: Boolean
    if (mediaId.isLocalMediaId()) {
      result =
        BeatAnalyzer.analyzeUri(
          service,
          android.net.Uri.parse(mediaId),
          shouldCancel = ::timedOutOrCancelled,
        )
      dataComplete = true
    } else {
      val fetched =
        BeatAnalyzer.analyzeStream(
          analysisDataSourceFactoryProvider(),
          mediaId,
          service.cacheDir,
          shouldCancel = ::timedOutOrCancelled,
        ) ?: return
      result = fetched.result
      dataComplete = fetched.complete
    }

    if (result == null && !dataComplete) return

    val entity =
      result?.let {
        BeatInfoEntity(
          mediaId,
          it.bpm,
          it.firstBeatOffsetMs,
          it.confidence,
          mixInPointMs = it.mixInPointMs ?: -1L,
          mixOutPointMs = it.mixOutPointMs ?: -1L,
          keyPitchClass = it.keyPitchClass,
          keyIsMinor = it.keyIsMinor,
        )
      } ?: BeatInfoEntity(mediaId, 0f, 0L, 0f, mixInPointMs = -1L, mixOutPointMs = -1L)
    withContext(Dispatchers.IO) { database.upsert(entity) }

    withContext(Dispatchers.Main) {
      val player = playerProvider()
      val currentId = player.currentMediaItem?.mediaId
      val nextIndex = player.nextMediaItemIndex
      val nextId =
        if (nextIndex != C.INDEX_UNSET) player.getMediaItemAt(nextIndex).mediaId else null
      if (mediaId == currentId || mediaId == nextId) scheduleCrossfade()
    }
  }

  private fun isNextItemGapless(): Boolean {
    val player = playerProvider()
    val currentMediaItem = player.currentMediaItem ?: return false
    if (currentMediaItem.mediaId.isLocalMediaId()) return false
    val nextIndex = player.nextMediaItemIndex
    if (nextIndex == C.INDEX_UNSET) return false
    val currentAlbum = currentMediaItem.mediaMetadata.albumTitle
    val nextAlbum = player.getMediaItemAt(nextIndex).mediaMetadata.albumTitle
    return currentAlbum != null && currentAlbum == nextAlbum
  }

  private fun releasePrebuffered() {
    val pb = prebuffered ?: return
    prebuffered = null
    removePlayerProcessors(pb.player)
    runCatching {
      pb.player.removeListener(secondaryPlayerListener)
      pb.player.stop()
      pb.player.clearMediaItems()
      pb.player.release()
    }
  }

  private fun prebufferSecondaryPlayer(plan: AutomixPlan?) {
    if (isCrossfading.value || secondaryPlayer != null || prebuffered != null) return
    if (isBitPerfectUsbActive()) return

    val player = playerProvider()
    val savedRepeatMode = player.repeatMode
    val savedShuffleEnabled = player.shuffleModeEnabled
    val targetIndex =
      if (savedRepeatMode == REPEAT_MODE_ONE) player.currentMediaItemIndex
      else player.nextMediaItemIndex
    if (targetIndex == C.INDEX_UNSET) return
    val targetMediaId = player.getMediaItemAt(targetIndex).mediaId

    val startTime = SystemClock.elapsedRealtime()
    val secPlayer =
      buildPreparedSecondaryPlayer(
        sourcePlayer = player,
        targetIndex = targetIndex,
        plan = plan,
        savedRepeatMode = savedRepeatMode,
        savedShuffleEnabled = savedShuffleEnabled,
      )
    secPlayer.addListener(
      object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
          if (playbackState == Player.STATE_READY) {
            val bufferTime = SystemClock.elapsedRealtime() - startTime
            if (bufferTime > 0) preArmManager.recordPreparationDuration(bufferTime)
            secPlayer.removeListener(this)
          }
        }
      }
    )

    prebuffered = PrebufferedTransition(secPlayer, plan, targetMediaId, startTime)
  }

  private fun startCrossfade(plan: AutomixPlan? = null) {
    if (isCrossfading.value || isBitPerfectUsbActive()) return

    val player = playerProvider()
    val savedRepeatMode = player.repeatMode
    val savedShuffleEnabled = player.shuffleModeEnabled
    val targetIndex =
      if (savedRepeatMode == REPEAT_MODE_ONE) player.currentMediaItemIndex
      else player.nextMediaItemIndex
    if (targetIndex == C.INDEX_UNSET) return
    val targetMediaId = player.getMediaItemAt(targetIndex).mediaId

    activeAutomixPlan = plan

    val pb = prebuffered
    val secPlayer: ExoPlayer
    if (pb != null && pb.targetMediaId == targetMediaId) {
      secPlayer = pb.player
      activeAutomixPlan = pb.plan
      prebuffered = null
    } else {
      releasePrebuffered()
      secPlayer =
        buildPreparedSecondaryPlayer(
          sourcePlayer = player,
          targetIndex = targetIndex,
          plan = plan,
          savedRepeatMode = savedRepeatMode,
          savedShuffleEnabled = savedShuffleEnabled,
        )
    }

    secondaryPlayer = secPlayer
    secPlayer.playWhenReady = true
    performCrossfadeSwap()

    if (savedShuffleEnabled) {
      val updatedPlayer = playerProvider()
      applyShuffleOrderCallback(
        updatedPlayer.currentMediaItemIndex,
        updatedPlayer.mediaItemCount,
        service.dataStore.get(ShufflePlaylistFirstKey, false),
      )
    }
  }

  private fun buildPreparedSecondaryPlayer(
    sourcePlayer: ExoPlayer,
    targetIndex: Int,
    plan: AutomixPlan?,
    savedRepeatMode: Int,
    savedShuffleEnabled: Boolean,
  ): ExoPlayer {
    val secPlayer = createExoPlayerCallback()
    secPlayer.addListener(secondaryPlayerListener)

    val items = List(sourcePlayer.mediaItemCount) { sourcePlayer.getMediaItemAt(it) }
    secPlayer.setMediaItems(items)
    secPlayer.seekTo(targetIndex, plan?.incomingStartMs ?: 0)
    if (plan != null) {
      val base = runCatching {
        sourcePlayer.playbackParameters
      }
        .getOrDefault(PlaybackParameters.DEFAULT)
      if (base != PlaybackParameters.DEFAULT) secPlayer.playbackParameters = base
    }
    secPlayer.volume = 0f
    secPlayer.repeatMode = savedRepeatMode
    secPlayer.shuffleModeEnabled = savedShuffleEnabled
    secPlayer.prepare()
    return secPlayer
  }

  private fun performCrossfadeSwap() {
    isCrossfading.value = true
    isAutomixing.value = activeAutomixPlan != null
    if (activeAutomixPlan != null) {
      automixDebugInfo.value = automixDebugInfo.value?.copy(status = "automixing now")
    }

    val nextPlayer = secondaryPlayer ?: return
    val currentPlayer = playerProvider()
    val sleepTimer = sleepTimerProvider()

    fadingPlayer = currentPlayer
    onPlayerSwapped(nextPlayer)
    nextPlayer.playlistMetadata = currentPlayer.playlistMetadata
    nextPlayer.pauseAtEndOfMediaItems =
      pauseAtEndOwnerProvider() != null && pauseAtEndOwnerProvider() === currentQueueProvider()
    secondaryPlayer = null

    currentPlayer.removeListener(service)
    currentPlayer.removeListener(sleepTimer)

    runCatching {
      val idx = currentPlayer.currentMediaItemIndex
      if (idx != C.INDEX_UNSET && idx + 1 < currentPlayer.mediaItemCount) {
        currentPlayer.removeMediaItems(idx + 1, currentPlayer.mediaItemCount)
      }
      currentPlayer.repeatMode = REPEAT_MODE_OFF
    }

    nextPlayer.addListener(
      object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
          syncFadingPlayerState(isPlaying)
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
          syncFadingPlayerState(nextPlayer.isPlaying)
        }

        private fun syncFadingPlayerState(isPlaying: Boolean) {
          if (isCrossfading.value && fadingPlayer != null) {
            runCatching {
              if (isPlaying) {
                fadingPlayer?.play()
              } else if (
                !nextPlayer.playWhenReady ||
                  nextPlayer.playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE
              ) {
                fadingPlayer?.pause()
              }
            }
          } else {
            nextPlayer.removeListener(this)
          }
        }
      }
    )

    nextPlayer.removeListener(secondaryPlayerListener)
    nextPlayer.addListener(service)
    nextPlayer.addListener(sleepTimer)
    sleepTimer.player = nextPlayer

    onTrackSwapped(nextPlayer, currentPlayer)
    scrobbleHelper.transferAudioEffectToIncomingPlayer(fadingPlayer?.audioSessionId)

    crossfadeJob = scope.launch {
      val djPlan = activeAutomixPlan
      val duration = djPlan?.overlapMs ?: crossfadeDuration.toLong()
      val steps = (duration / 15L).toInt().coerceIn(50, 800)
      val stepTime = duration / steps
      val startVolume = runCatching { fadingPlayer?.volume ?: 1f }.getOrDefault(1f)

      val outDuck = fadingPlayer?.let { playerDuckProcessors[it] }
      val inDuck = playerDuckProcessors[nextPlayer]

      try {
        for (i in 0..steps) {
          if (!isActive) break

          while (
            !nextPlayer.isPlaying &&
              isActive &&
              nextPlayer.playerError == null &&
              fadingPlayer?.playbackState != Player.STATE_ENDED
          ) {
            delay(15)
          }
          if (!isActive || nextPlayer.playerError != null) break

          val fadingState = fadingPlayer?.playbackState
          if (fadingState == Player.STATE_ENDED || fadingState == Player.STATE_IDLE) {
            nextPlayer.volume = startVolume
            break
          }

          val progress = (i / steps.toFloat()).coerceIn(0f, 1f)
          val gains = EqualPowerCurve.calculateGains(progress)
          val wroteGain = runCatching {
            nextPlayer.volume = startVolume * gains.incomingGain
            fadingPlayer?.volume = startVolume * gains.outgoingGain
            true
          }
            .getOrDefault(false)
          if (!wroteGain) break

          if (djPlan != null) {
            outDuck?.setMix(windowedEqualPowerIn(0.45f, 1f, progress))
            inDuck?.setMix(1f - windowedEqualPowerIn(0f, 0.55f, progress))
          }

          delay(stepTime)
        }
      } finally {
        runCatching {
          fadingPlayer?.volume = 0f
          nextPlayer.volume = startVolume
        }
        outDuck?.resetGain()
        inDuck?.resetGain()
        cleanupCrossfade()
        activeAutomixPlan = null
      }
    }
  }

  private fun windowedEqualPowerIn(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return EqualPowerCurve.calculateGains(t).incomingGain
  }

  private fun cleanupCrossfade() {
    scrobbleHelper.releaseFadingLoudnessEnhancer()
    fadingPlayer?.let { fading ->
      removePlayerProcessors(fading)
      fading.stop()
      fading.clearMediaItems()
      fading.release()
    }
    fadingPlayer = null
    isCrossfading.value = false
    isAutomixing.value = false
    if (isServiceRunning()) sleepTimerProvider().notifySongTransition()
  }

  private fun removePlayerProcessors(target: Player) {
    playerDuckProcessors.remove(target)
    playerSilenceProcessors.remove(target)
    playerStereoWideners.remove(target)
    playerEqProcessors.remove(target)?.let { dspController.removeAudioProcessor(it) }
  }

  private fun isBitPerfectUsbActive(): Boolean =
    isBitPerfectEnabledProvider() && usbDacManager.activeDacFlow.value is DacDeviceState.Connected

  private companion object {
    const val TAG = "MusicService"
    const val BEAT_ANALYSIS_TIMEOUT_MS = 45_000L
  }
}
