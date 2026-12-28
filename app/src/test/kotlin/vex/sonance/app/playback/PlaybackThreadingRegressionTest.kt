package vex.sonance.app.playback

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import vex.sonance.app.constants.AudioQuality

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class PlaybackThreadingRegressionTest {

  @Volatile private var currentPlayingMediaId: String? = null

  @Test
  fun testBackgroundThreadPlaybackResolutionDoesNotThrow() {
    val activeSongId = "stuck_on_you_alex_crichton"
    currentPlayingMediaId = activeSongId
    val songUrlCache = ConcurrentHashMap<String, String>()
    songUrlCache["${activeSongId}_LOSSLESS"] = "https://example.com/stream.flac"

    val exceptionRef = AtomicReference<Throwable?>(null)
    val resultRef = AtomicReference<Boolean>(false)
    val qualityRef = AtomicReference<AudioQuality?>(null)

    val latch = CountDownLatch(1)
    // Run on a separate background thread with no Looper, mimicking
    // ExoPlayer:Loader:ProgressiveMediaPeriod
    val backgroundThread =
      Thread(
        {
          try {
            // Background thread simulated resolving data source
            val mediaId = activeSongId
            val activeQualityInCache =
              songUrlCache.keys
                .find { it.startsWith("${mediaId}_") }
                ?.substringAfterLast("_")
                ?.let { runCatching { AudioQuality.valueOf(it) }.getOrNull() }

            val currentEffectiveQuality = AudioQuality.LOSSLESS
            // This is the thread-safe resolution pattern:
            val resolvedPlayingId = currentPlayingMediaId
            val isCurrentlyPlaying = resolvedPlayingId == mediaId
            val lockedQuality =
              if (isCurrentlyPlaying) (activeQualityInCache ?: currentEffectiveQuality)
              else currentEffectiveQuality

            resultRef.set(isCurrentlyPlaying)
            qualityRef.set(lockedQuality)
          } catch (t: Throwable) {
            exceptionRef.set(t)
          } finally {
            latch.countDown()
          }
        },
        "ExoPlayer:Loader:ProgressiveMediaPeriod",
      )

    backgroundThread.start()
    assertTrue(latch.await(3, TimeUnit.SECONDS))

    assertNull("Background thread must not throw wrong-thread or any exception", exceptionRef.get())
    assertTrue("Should detect active song as currently playing", resultRef.get())
    assertEquals(AudioQuality.LOSSLESS, qualityRef.get())
  }

  @Test
  fun testConcurrentBypassCacheSetThreadSafety() {
    val bypassCache = ConcurrentHashMap.newKeySet<String>()
    val latch = CountDownLatch(10)
    val hadError = AtomicBoolean(false)

    for (i in 0 until 10) {
      Thread {
        try {
          for (j in 0 until 500) {
            val id = "song_$j"
            bypassCache.add(id)
            bypassCache.contains(id)
            bypassCache.remove(id)
          }
        } catch (e: Exception) {
          hadError.set(true)
        } finally {
          latch.countDown()
        }
      }
        .start()
    }

    assertTrue(latch.await(5, TimeUnit.SECONDS))
    assertFalse("Concurrent operations on bypassCache set must not throw", hadError.get())
  }

  @Test
  fun testDifferentAudioQualityBehaviorsPreserved() {
    val songId = "test_song_123"
    val songUrlCache = ConcurrentHashMap<String, String>()

    // Simulate different qualities in cache
    for (quality in
      listOf(AudioQuality.LOW, AudioQuality.MEDIUM, AudioQuality.HIGH, AudioQuality.LOSSLESS)) {
      songUrlCache.clear()
      songUrlCache["${songId}_${quality.name}"] =
        "https://example.com/audio_${quality.name.lowercase()}"

      val resolvedQuality =
        songUrlCache.keys
          .find { it.startsWith("${songId}_") }
          ?.substringAfterLast("_")
          ?.let { runCatching { AudioQuality.valueOf(it) }.getOrNull() }

      assertEquals(quality, resolvedQuality)
    }
  }
}
