package vex.sonance.app.playback.crossfade

import kotlin.math.max
import kotlin.math.min

/**
 * Dynamically tracks network and media preparation duration to expand or contract the pre-arm lead
 * time window. Ensures the standby player is fully buffered and in STATE_READY before the crossfade
 * trigger instant arrives.
 */
class AdaptivePreArmManager(
  val baseLeadTimeMs: Long = 20_000L,
  val maxLeadTimeMs: Long = 35_000L,
  private val slowPrepThresholdMs: Long = 8_000L,
) {
  init {
    require(baseLeadTimeMs > 0) { "baseLeadTimeMs must be positive" }
    require(slowPrepThresholdMs > 0) { "slowPrepThresholdMs must be positive" }
    require(maxLeadTimeMs >= baseLeadTimeMs) { "maxLeadTimeMs must be at least baseLeadTimeMs" }
  }

  @Volatile
  var currentLeadTimeMs: Long = baseLeadTimeMs
    private set

  private val recentPrepTimes = mutableListOf<Long>()

  @Synchronized
  fun recordPreparationDuration(durationMs: Long) {
    recentPrepTimes.add(durationMs)
    if (recentPrepTimes.size > HISTORY_WINDOW_SIZE) {
      recentPrepTimes.removeAt(0)
    }

    currentLeadTimeMs =
      if (durationMs > slowPrepThresholdMs) {
        expandLeadTime(durationMs)
      } else {
        decayLeadTimeIfFast()
      }
  }

  @Synchronized
  fun reset() {
    currentLeadTimeMs = baseLeadTimeMs
    recentPrepTimes.clear()
  }

  private fun expandLeadTime(durationMs: Long): Long {
    val expansion = ((durationMs - slowPrepThresholdMs) * EXPANSION_MULTIPLIER).toLong()
    return min(maxLeadTimeMs, max(currentLeadTimeMs, baseLeadTimeMs + expansion))
  }

  private fun decayLeadTimeIfFast(): Long {
    if (recentPrepTimes.average() >= slowPrepThresholdMs) {
      return currentLeadTimeMs
    }
    return max(baseLeadTimeMs, currentLeadTimeMs - DECAY_STEP_MS)
  }

  private companion object {
    const val HISTORY_WINDOW_SIZE = 5
    const val EXPANSION_MULTIPLIER = 1.5
    const val DECAY_STEP_MS = 2_000L
  }
}
