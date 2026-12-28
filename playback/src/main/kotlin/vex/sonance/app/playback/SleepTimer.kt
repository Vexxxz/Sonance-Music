package vex.sonance.app.playback

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Schedules a playback sleep fade-out after a fixed duration or at the end of the current track.
 */
class SleepTimer(
  private val scope: CoroutineScope,
  var player: Player,
  private val onStateChanged: () -> Unit = {},
) : Player.Listener {
  private var sleepTimerJob: Job? = null

  var triggerTime by mutableLongStateOf(-1L)
    private set

  var pauseWhenSongEnd by mutableStateOf(false)
    private set

  val isActive: Boolean
    get() = triggerTime != -1L || pauseWhenSongEnd

  fun start(minute: Int) {
    sleepTimerJob?.cancel()
    sleepTimerJob = null
    if (minute == -1) {
      pauseWhenSongEnd = true
      triggerTime = -1L
      onStateChanged()
      return
    }

    pauseWhenSongEnd = false
    triggerTime = System.currentTimeMillis() + minute.minutes.inWholeMilliseconds
    onStateChanged()
    sleepTimerJob = scope.launch {
      val delayTime = triggerTime - System.currentTimeMillis()
      if (delayTime > 0) {
        delay(delayTime)
      }
      fadeOutAndPause()
      triggerTime = -1L
      onStateChanged()
    }
  }

  fun notifySongTransition() {
    triggerEndOfSongFadeIfArmed()
  }

  fun clear() {
    sleepTimerJob?.cancel()
    sleepTimerJob = null
    pauseWhenSongEnd = false
    triggerTime = -1L
    onStateChanged()
  }

  override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
    triggerEndOfSongFadeIfArmed()
  }

  override fun onPlaybackStateChanged(@Player.State playbackState: Int) {
    if (playbackState == Player.STATE_ENDED) {
      triggerEndOfSongFadeIfArmed()
    }
  }

  private fun triggerEndOfSongFadeIfArmed() {
    if (!pauseWhenSongEnd) return
    pauseWhenSongEnd = false
    onStateChanged()
    scope.launch { fadeOutAndPause() }
  }

  private suspend fun fadeOutAndPause() {
    val initialVolume = player.volume
    val stepDelay = FADE_DURATION_MS / FADE_STEPS
    for (i in FADE_STEPS downTo 1) {
      player.volume = initialVolume * (i.toFloat() / FADE_STEPS)
      delay(stepDelay)
    }
    player.pause()
    player.volume = initialVolume
  }

  private companion object {
    const val FADE_DURATION_MS = 3000L
    const val FADE_STEPS = 30
  }
}
