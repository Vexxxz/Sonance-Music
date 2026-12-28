package vex.sonance.simpmusic

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import kotlin.math.abs
import kotlinx.serialization.json.Json
import vex.sonance.simpmusic.models.LyricsData
import vex.sonance.simpmusic.models.SimpMusicApiResponse

/** Client for fetching synced and plain lyrics by YouTube video ID from SimpMusic. */
object SimpMusicLyrics {
  private const val BASE_URL = "https://api-lyrics.simpmusic.org/v1/"
  private const val FALLBACK_URL = "https://vivi-yt-music-server.onrender.com/v1/"
  private const val DURATION_TOLERANCE_SECONDS = 10

  private val client by lazy {
    HttpClient(CIO) {
      install(ContentNegotiation) {
        json(
          Json {
            isLenient = true
            ignoreUnknownKeys = true
            explicitNulls = false
          }
        )
      }

      install(HttpTimeout) {
        requestTimeoutMillis = 15_000
        connectTimeoutMillis = 10_000
        socketTimeoutMillis = 15_000
      }

      defaultRequest {
        url(BASE_URL)
        header(HttpHeaders.Accept, "application/json")
        header(HttpHeaders.UserAgent, "SimpMusicLyrics/1.0")
        header(HttpHeaders.ContentType, "application/json")
      }

      expectSuccess = false
    }
  }

  suspend fun getLyricsByVideoId(videoId: String): List<LyricsData> =
    fetchFromEndpoint(BASE_URL + videoId)
      ?: fetchFromEndpoint(FALLBACK_URL + videoId)
      ?: emptyList()

  private suspend fun fetchFromEndpoint(url: String): List<LyricsData>? = runCatching {
    val response = client.get(url)
    if (response.status != HttpStatusCode.OK) return@runCatching null
    val apiResponse = response.body<SimpMusicApiResponse>()
    if (apiResponse.success) apiResponse.data else emptyList()
  }
    .getOrNull()

  suspend fun getLyrics(
    videoId: String,
    duration: Int = 0,
  ): Result<String> = runCatching {
    val tracks = getLyricsByVideoId(videoId)
    if (tracks.isEmpty()) throw IllegalStateException("Lyrics unavailable")

    val validTracks =
      if (duration > 0) {
        tracks.filter { matchesDuration(it, duration) }
      } else {
        tracks
      }
    if (validTracks.isEmpty()) throw IllegalStateException("Lyrics unavailable")

    val bestMatch =
      if (duration > 0 && validTracks.size > 1) {
        validTracks.minByOrNull { abs((it.duration ?: 0) - duration) }
      } else {
        validTracks.firstOrNull()
      }

    bestMatch?.richSyncLyrics?.takeIf { it.isNotBlank() }
      ?: bestMatch?.syncedLyrics?.takeIf { it.isNotBlank() }
      ?: bestMatch?.plainLyrics?.takeIf { it.isNotBlank() }
      ?: throw IllegalStateException("Lyrics unavailable")
  }

  suspend fun getAllLyrics(
    videoId: String,
    duration: Int = 0,
    callback: (String) -> Unit,
  ) {
    val tracks = getLyricsByVideoId(videoId)
    val sortedTracks =
      if (duration > 0) tracks.sortedBy { abs((it.duration ?: 0) - duration) } else tracks

    var count = 0
    var plainCount = 0
    for (track in sortedTracks) {
      if (count > 4) break
      if (!matchesDuration(track, duration)) continue

      val rich = track.richSyncLyrics?.takeIf { it.isNotBlank() }
      val synced = track.syncedLyrics?.takeIf { it.isNotBlank() }
      when {
        rich != null -> {
          count++
          callback(rich)
        }
        synced != null -> {
          count++
          callback(synced)
        }
      }

      val plain = track.plainLyrics?.takeIf { it.isNotBlank() }
      if (plain != null && plainCount == 0) {
        count++
        plainCount++
        callback(plain)
      }
    }
  }

  private fun matchesDuration(track: LyricsData, targetDuration: Int): Boolean =
    targetDuration <= 0 || abs((track.duration ?: 0) - targetDuration) <= DURATION_TOLERANCE_SECONDS
}
