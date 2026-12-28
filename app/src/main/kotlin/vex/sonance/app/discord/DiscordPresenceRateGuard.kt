package vex.sonance.app.discord

import kotlin.math.abs

internal sealed interface PresenceDispatchDecision {
  data object SendNow : PresenceDispatchDecision

  data object SkipDuplicate : PresenceDispatchDecision

  data class Delay(val waitMs: Long) : PresenceDispatchDecision
}

private data class PresenceSnapshot(
  val songId: String?,
  val isPaused: Boolean,
  val startedAtEpochMs: Long,
)

/**
 * Client-side rate limiter and deduplicator for Discord Gateway `PRESENCE_UPDATE` frames.
 *
 * Keeps automatic track-switch, seek, and preference updates well below Discord Gateway burst
 * limits by debouncing rapid skips, enforcing a minimum send interval plus a 20-second sliding
 * window cap, skipping identical active snapshots, and backing off on Gateway code `4008`.
 */
internal class DiscordPresenceRateGuard(
  private val minIntervalMs: Long = DEFAULT_MIN_INTERVAL_MS,
  private val windowDurationMs: Long = DEFAULT_WINDOW_DURATION_MS,
  private val maxUpdatesPerWindow: Int = DEFAULT_MAX_UPDATES_PER_WINDOW,
  private val duplicateDriftToleranceMs: Long = DEFAULT_DUPLICATE_DRIFT_TOLERANCE_MS,
) {
  companion object {
    const val TRACK_CHANGE_DEBOUNCE_MS = 500L
    const val DEFAULT_MIN_INTERVAL_MS = 2_000L
    const val DEFAULT_WINDOW_DURATION_MS = 20_000L
    const val DEFAULT_MAX_UPDATES_PER_WINDOW = 4
    const val DEFAULT_DUPLICATE_DRIFT_TOLERANCE_MS = 5_000L
    const val RATE_LIMIT_PENALTY_MS = 60_000L
  }

  private val sentTimestampsMs = ArrayDeque<Long>()
  private var lastSentAtMs: Long = 0L
  private var lastSentSnapshot: PresenceSnapshot? = null
  private var cooldownUntilMs: Long = 0L

  @Synchronized
  fun evaluate(
    nowMs: Long,
    songId: String?,
    isPaused: Boolean,
    positionMs: Long,
    isConnected: Boolean,
    requestedDebounceMs: Long = 0L,
    bypassLocalThrottle: Boolean = false,
  ): PresenceDispatchDecision {
    if (bypassLocalThrottle) {
      val serverWaitMs = cooldownUntilMs - nowMs
      return if (serverWaitMs > 0L) {
        PresenceDispatchDecision.Delay(serverWaitMs)
      } else {
        PresenceDispatchDecision.SendNow
      }
    }

    val normalizedPos = positionMs.coerceAtLeast(0L)
    val expectedStartMs = nowMs - normalizedPos

    val previous = lastSentSnapshot
    if (isConnected && previous != null && previous.songId == songId && previous.isPaused == isPaused) {
      val sameTimeline =
        isPaused || abs(previous.startedAtEpochMs - expectedStartMs) < duplicateDriftToleranceMs
      if (sameTimeline) {
        return PresenceDispatchDecision.SkipDuplicate
      }
    }

    evictExpiredTimestamps(nowMs)

    val earliestFromInterval = if (lastSentAtMs > 0L) lastSentAtMs + minIntervalMs else 0L
    val earliestFromWindow =
      if (sentTimestampsMs.size >= maxUpdatesPerWindow) {
        sentTimestampsMs.first() + windowDurationMs
      } else {
        0L
      }
    val earliestFromDebounce = if (requestedDebounceMs > 0L) nowMs + requestedDebounceMs else 0L

    val earliestAllowedMs =
      maxOf(cooldownUntilMs, earliestFromInterval, earliestFromWindow, earliestFromDebounce)
    val waitMs = earliestAllowedMs - nowMs
    return if (waitMs > 0L) {
      PresenceDispatchDecision.Delay(waitMs)
    } else {
      PresenceDispatchDecision.SendNow
    }
  }

  @Synchronized
  fun recordSent(
    nowMs: Long,
    songId: String?,
    isPaused: Boolean,
    positionMs: Long,
  ) {
    evictExpiredTimestamps(nowMs)
    sentTimestampsMs.addLast(nowMs)
    lastSentAtMs = nowMs
    lastSentSnapshot =
      PresenceSnapshot(
        songId = songId,
        isPaused = isPaused,
        startedAtEpochMs = nowMs - positionMs.coerceAtLeast(0L),
      )
  }

  @Synchronized
  fun recordCleared(nowMs: Long) {
    evictExpiredTimestamps(nowMs)
    sentTimestampsMs.addLast(nowMs)
    lastSentAtMs = nowMs
    lastSentSnapshot = null
  }

  @Synchronized
  fun recordRateLimitPenalty(nowMs: Long, penaltyMs: Long = RATE_LIMIT_PENALTY_MS) {
    cooldownUntilMs = maxOf(cooldownUntilMs, nowMs + penaltyMs.coerceAtLeast(0L))
    lastSentSnapshot = null
  }

  @Synchronized
  fun clearSnapshot() {
    lastSentSnapshot = null
  }

  @Synchronized
  fun remainingRateLimitCooldownMs(nowMs: Long): Long = (cooldownUntilMs - nowMs).coerceAtLeast(0L)

  @Synchronized
  fun reset() {
    sentTimestampsMs.clear()
    lastSentAtMs = 0L
    lastSentSnapshot = null
    cooldownUntilMs = 0L
  }

  private fun evictExpiredTimestamps(nowMs: Long) {
    val cutoff = nowMs - windowDurationMs
    while (sentTimestampsMs.isNotEmpty() && sentTimestampsMs.first() <= cutoff) {
      sentTimestampsMs.removeFirst()
    }
  }
}
