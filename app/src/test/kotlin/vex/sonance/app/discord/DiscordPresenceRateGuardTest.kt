package vex.sonance.app.discord

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscordPresenceRateGuardTest {

  @Test
  fun skipsDuplicateActivePresenceUnlessDisconnectedOrPositionDrifted() {
    val guard = DiscordPresenceRateGuard()
    val t0 = 100_000L
    guard.recordSent(nowMs = t0, songId = "song_1", isPaused = false, positionMs = 10_000L)

    // After 6s playback progressed to 16s -> expectedStartMs stays 90_000L -> duplicate
    val dup =
      guard.evaluate(
        nowMs = t0 + 6_000L,
        songId = "song_1",
        isPaused = false,
        positionMs = 16_000L,
        isConnected = true,
      )
    assertEquals(PresenceDispatchDecision.SkipDuplicate, dup)

    // User seeks forward by 20s -> timeline shifted beyond tolerance -> delay/send allowed
    val seeked =
      guard.evaluate(
        nowMs = t0 + 6_000L,
        songId = "song_1",
        isPaused = false,
        positionMs = 36_000L,
        isConnected = true,
      )
    assertTrue(seeked is PresenceDispatchDecision.SendNow)

    // Same track/position while disconnected must resend on reconnect
    val disconnected =
      guard.evaluate(
        nowMs = t0 + 6_000L,
        songId = "song_1",
        isPaused = false,
        positionMs = 16_000L,
        isConnected = false,
      )
    assertEquals(PresenceDispatchDecision.SendNow, disconnected)
  }

  @Test
  fun enforcesDebounceMinIntervalAndSlidingWindowCap() {
    val guard =
      DiscordPresenceRateGuard(
        minIntervalMs = 2_000L,
        windowDurationMs = 20_000L,
        maxUpdatesPerWindow = 4,
      )
    val base = 1_000_000L

    // Initial skip requests 500ms debounce so rapid Next presses coalesce
    assertEquals(
      PresenceDispatchDecision.Delay(500L),
      guard.evaluate(
        nowMs = base,
        songId = "s1",
        isPaused = false,
        positionMs = 0L,
        isConnected = true,
        requestedDebounceMs = DiscordPresenceRateGuard.TRACK_CHANGE_DEBOUNCE_MS,
      ),
    )

    // Record 4 sends spaced by 2.5s (inside 20s window)
    guard.recordSent(base, "s1", false, 0L)
    // Immediate change 1s later must wait remaining 1s for minInterval
    assertEquals(
      PresenceDispatchDecision.Delay(1_000L),
      guard.evaluate(base + 1_000L, "s2", false, 0L, isConnected = true),
    )

    guard.recordSent(base + 2_500L, "s2", false, 0L)
    guard.recordSent(base + 5_000L, "s3", false, 0L)
    guard.recordSent(base + 7_500L, "s4", false, 0L)

    // 5th send at base + 10_000L passed minInterval (2.5s), but window has 4 sends until base + 20_000L -> wait 10s
    assertEquals(
      PresenceDispatchDecision.Delay(10_000L),
      guard.evaluate(base + 10_000L, "s5", false, 0L, isConnected = true),
    )

    // Manual refresh bypasses local window/interval throttle
    assertEquals(
      PresenceDispatchDecision.SendNow,
      guard.evaluate(base + 10_000L, "s4", false, 2_500L, isConnected = true, bypassLocalThrottle = true),
    )
  }

  @Test
  fun appliesSixtySecondCooldownOnRateLimitPenalty() {
    val guard = DiscordPresenceRateGuard()
    val now = 500_000L
    assertEquals(0L, guard.remainingRateLimitCooldownMs(now))
    guard.recordSent(now - 10_000L, "s1", false, 5_000L)
    guard.recordRateLimitPenalty(now)
    assertEquals(55_000L, guard.remainingRateLimitCooldownMs(now + 5_000L))

    val decision =
      guard.evaluate(
        nowMs = now + 5_000L,
        songId = "s1",
        isPaused = false,
        positionMs = 10_000L,
        isConnected = false,
      )
    assertEquals(PresenceDispatchDecision.Delay(55_000L), decision)

    // Even manual refresh still respects Discord server 4008 penalty cooldown
    assertEquals(
      PresenceDispatchDecision.Delay(55_000L),
      guard.evaluate(
        nowMs = now + 5_000L,
        songId = "s1",
        isPaused = false,
        positionMs = 10_000L,
        isConnected = false,
        bypassLocalThrottle = true,
      ),
    )
  }
}
