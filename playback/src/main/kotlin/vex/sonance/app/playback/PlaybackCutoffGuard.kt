package vex.sonance.app.playback

import androidx.media3.common.C

sealed interface CutoffDecision {
  data object AllowEnd : CutoffDecision

  data class RecoverPrematureCutoff(val resumePositionMs: Long, val retryAttempt: Int) :
    CutoffDecision
}

/**
 * Guards against premature `STATE_ENDED` transitions on streaming tracks by comparing the current
 * playback position against player and canonical track durations.
 */
class PlaybackCutoffGuard(
  private val thresholdMs: Long = 3000L,
  private val maxRetriesPerTrack: Int = 2,
) {
  private var retryCount = 0

  fun onTrackChanged(mediaId: String?) {
    retryCount = 0
  }

  /**
   * Evaluates whether a `STATE_ENDED` transition is genuine or premature. Returns
   * [CutoffDecision.AllowEnd] if genuine, or [CutoffDecision.RecoverPrematureCutoff] if premature.
   */
  fun verifyTrackCompletion(
    currentPositionMs: Long,
    canonicalDurationMs: Long,
    playerDurationMs: Long = -1L,
  ): CutoffDecision {
    val safePosition = currentPositionMs.coerceAtLeast(0L)
    if (playerDurationMs > 0L && (playerDurationMs - safePosition) <= thresholdMs) {
      return CutoffDecision.AllowEnd
    }

    if (canonicalDurationMs <= 0L) return CutoffDecision.AllowEnd

    val discrepancy = canonicalDurationMs - safePosition
    if (discrepancy > thresholdMs && retryCount < maxRetriesPerTrack) {
      retryCount++
      return CutoffDecision.RecoverPrematureCutoff(
        resumePositionMs = safePosition,
        retryAttempt = retryCount,
      )
    }
    return CutoffDecision.AllowEnd
  }

  fun getRetryCount(): Int = retryCount

  companion object {
    fun computeEffectiveDuration(
      canonicalDurationSeconds: Int?,
      playerDurationMs: Long,
      isPlayerReady: Boolean = false,
    ): Long {
      val validPlayerMs =
        if (playerDurationMs != C.TIME_UNSET && playerDurationMs > 0L) playerDurationMs else 0L
      val canonicalMs =
        if ((canonicalDurationSeconds ?: 0) > 0) canonicalDurationSeconds!! * 1000L else 0L
      return when {
        isPlayerReady && validPlayerMs > 0L -> validPlayerMs
        validPlayerMs > canonicalMs -> validPlayerMs
        canonicalMs > 0L -> canonicalMs
        else -> validPlayerMs
      }
    }
  }
}
