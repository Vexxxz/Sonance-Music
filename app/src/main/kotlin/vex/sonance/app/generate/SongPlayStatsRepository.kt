package vex.sonance.app.generate

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import vex.sonance.app.db.daos.SongPlayStatsDao
import vex.sonance.app.db.entities.SongPlayStatsEntity

fun trackKeyOf(title: String, artist: String): String =
  "${title.trim()}|${artist.trim()}".lowercase()

/** Records per-track listening duration, completions, and skips into Room. */
@Singleton
class SongPlayStatsRepository @Inject constructor(private val songPlayStatsDao: SongPlayStatsDao) {
  private val mutex = Mutex()

  suspend fun recordListenedMs(
    title: String,
    artist: String,
    videoId: String?,
    artworkUrl: String?,
    listenedMs: Long,
    completed: Boolean,
  ) =
    updateStats(
      title = title,
      artist = artist,
      videoId = videoId,
      artworkUrl = artworkUrl,
      listenedMs = listenedMs,
      playIncrement = if (completed) 1 else 0,
      skipIncrement = 0,
      errorLabel = "listened ms",
    )

  suspend fun recordSkip(
    title: String,
    artist: String,
    videoId: String?,
    artworkUrl: String?,
    listenedMs: Long,
  ) =
    updateStats(
      title = title,
      artist = artist,
      videoId = videoId,
      artworkUrl = artworkUrl,
      listenedMs = listenedMs,
      playIncrement = 0,
      skipIncrement = 1,
      errorLabel = "skip",
    )

  private suspend fun updateStats(
    title: String,
    artist: String,
    videoId: String?,
    artworkUrl: String?,
    listenedMs: Long,
    playIncrement: Int,
    skipIncrement: Int,
    errorLabel: String,
  ) =
    withContext(Dispatchers.IO) {
      if (title.isBlank()) return@withContext
      val key = trackKeyOf(title, artist)
      try {
        mutex.withLock {
          val existing = songPlayStatsDao.find(key)
          val now = System.currentTimeMillis()
          val updated =
            existing?.copy(
              videoId = videoId ?: existing.videoId,
              artworkUrl = artworkUrl ?: existing.artworkUrl,
              totalPlayTimeMs = existing.totalPlayTimeMs + listenedMs,
              playCount = existing.playCount + playIncrement,
              skipCount = existing.skipCount + skipIncrement,
              lastPlayedAtMillis = now,
            )
              ?: SongPlayStatsEntity(
                trackKey = key,
                title = title,
                artist = artist,
                videoId = videoId,
                artworkUrl = artworkUrl,
                totalPlayTimeMs = listenedMs,
                playCount = playIncrement,
                skipCount = skipIncrement,
                lastPlayedAtMillis = now,
              )
          songPlayStatsDao.upsert(updated)
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Timber.e(e, "Failed to record $errorLabel for $key")
      }
    }
}
