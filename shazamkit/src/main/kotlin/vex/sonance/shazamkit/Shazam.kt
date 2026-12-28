package vex.sonance.shazamkit

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import vex.sonance.shazamkit.models.RecognitionResult
import vex.sonance.shazamkit.models.ShazamRequestJson
import vex.sonance.shazamkit.models.ShazamResponseJson

/** Shazam music recognition client with rate limiting, response caching, and platform fallback. */
object Shazam {
  private const val MIN_REQUEST_INTERVAL_MS = 1_000L
  private const val MAX_RETRIES = 3
  private const val INITIAL_RETRY_DELAY_MS = 2_000L
  private const val CACHE_DURATION_MS = 300_000L
  private const val CACHE_CLEANUP_THRESHOLD = 100

  private val activeRequests = AtomicInteger(0)
  private var lastRequestTime = 0L
  private val requestMutex = Mutex()
  private val resultCache = ConcurrentHashMap<String, CachedResult>()

  private val client by lazy {
    HttpClient(OkHttp) {
      install(ContentNegotiation) {
        json(
          Json {
            isLenient = true
            ignoreUnknownKeys = true
            encodeDefaults = true
          }
        )
      }
      expectSuccess = false
    }
  }

  private val userAgents =
    listOf(
      "Dalvik/2.1.0 (Linux; U; Android 5.0.2; VS980 4G Build/LRX22G)",
      "Dalvik/1.6.0 (Linux; U; Android 4.4.2; SM-T210 Build/KOT49H)",
      "Dalvik/2.1.0 (Linux; U; Android 5.1.1; SM-P905V Build/LMY47X)",
      "Dalvik/2.1.0 (Linux; U; Android 6.0.1; SM-G920F Build/MMB29K)",
      "Dalvik/2.1.0 (Linux; U; Android 5.0; SM-G900F Build/LRX21T)",
    )

  private val timezones =
    listOf(
      "Europe/Paris",
      "Europe/London",
      "America/New_York",
      "America/Los_Angeles",
      "Asia/Tokyo",
      "Asia/Dubai",
    )

  private val endpointTargets = listOf("android" to "ANDROID", "iphone" to "IPHONE")

  /** Recognizes music from an audio [signature] in Shazam DejaVu format with [sampleDurationMs]. */
  suspend fun recognize(signature: String, sampleDurationMs: Long): Result<RecognitionResult> {
    val cacheKey = generateCacheKey(signature)
    getCachedResult(cacheKey)?.let {
      return Result.success(it)
    }

    return requestMutex.withLock {
      getCachedResult(cacheKey)?.let {
        return@withLock Result.success(it)
      }

      activeRequests.incrementAndGet()
      try {
        executeRequest(signature, sampleDurationMs)
      } finally {
        activeRequests.decrementAndGet()
      }
    }
  }

  fun getPendingRequestsCount(): Int = 0

  fun getActiveRequestsCount(): Int = activeRequests.get()

  fun clearCache() {
    resultCache.clear()
  }

  fun cancelPendingRequests() {
    // Mutex-serialized execution leaves no queued requests to cancel.
  }

  fun cleanup() {
    cancelPendingRequests()
    clearCache()
    client.close()
  }

  private suspend fun executeRequest(
    signature: String,
    sampleDurationMs: Long,
  ): Result<RecognitionResult> {
    var lastException: Exception? = null

    for (attempt in 0 until MAX_RETRIES) {
      try {
        enforceRateLimit()
        val result = performRecognition(signature, sampleDurationMs)
        cacheResult(generateCacheKey(signature), result)
        return Result.success(result)
      } catch (e: Exception) {
        lastException = e
        if (!isRateLimitError(e)) throw e
        if (attempt < MAX_RETRIES - 1) {
          delay(calculateBackoffDelay(attempt))
        }
      }
    }

    throw lastException ?: Exception("Recognition failed after $MAX_RETRIES attempts")
  }

  private fun isRateLimitError(error: Exception): Boolean =
    error.message?.contains("429") == true ||
      error.message?.contains("Too many requests", ignoreCase = true) == true

  private suspend fun performRecognition(
    signature: String,
    sampleDurationMs: Long,
  ): RecognitionResult {
    val timestamp = System.currentTimeMillis()
    val uuid1 = UUID.randomUUID().toString().uppercase()
    val uuid2 = UUID.randomUUID().toString()
    val userAgent = userAgents.random()

    val request =
      ShazamRequestJson(
        geolocation =
          ShazamRequestJson.Geolocation(altitude = 300.0, latitude = 45.0, longitude = 2.0),
        signature =
          ShazamRequestJson.Signature(
            samplems = sampleDurationMs,
            timestamp = timestamp,
            uri = signature,
          ),
        timestamp = timestamp,
        timezone = timezones.random(),
      )

    var lastError: Exception? = null
    for ((device, platform) in endpointTargets) {
      try {
        sendRequest(device, uuid1, uuid2, platform, userAgent, request)?.let {
          return it
        }
      } catch (e: Exception) {
        if (lastError == null) lastError = e
      }
    }

    throw lastError ?: Exception("No match found")
  }

  private suspend fun sendRequest(
    device: String,
    uuid1: String,
    uuid2: String,
    platform: String,
    userAgent: String,
    request: ShazamRequestJson,
  ): RecognitionResult? {
    val response =
      client.post("https://amp.shazam.com/discovery/v5/en/US/$device/-/tag/$uuid1/$uuid2") {
        parameter("sync", "true")
        parameter("webv3", "true")
        parameter("sampling", "true")
        parameter("connected", "")
        parameter("shazamapiversion", "v3")
        parameter("sharehub", "true")
        parameter("hubv5minorversion", "v5.1")
        parameter("hidelb", "true")
        parameter("video", "v3")
        header("X-Shazam-Platform", platform)
        header("X-Shazam-AppVersion", "14.1.0")
        header("User-Agent", userAgent)
        header("Content-Language", "en_US")
        header("Accept", "*/*")
        header("Accept-Language", "en-US,en;q=0.9")
        contentType(ContentType.Application.Json)
        setBody(request)
      }

    if (!response.status.isSuccess()) {
      when (val statusCode = response.status.value) {
        429 -> throw Exception("Too many requests")
        404 -> return null
        in 500..599 -> throw Exception("Shazam service temporarily unavailable")
        else -> throw Exception("Recognition failed (error $statusCode)")
      }
    }

    return response.body<ShazamResponseJson>().toRecognitionResult()
  }

  private suspend fun enforceRateLimit() {
    val elapsed = System.currentTimeMillis() - lastRequestTime
    if (elapsed < MIN_REQUEST_INTERVAL_MS) {
      delay(MIN_REQUEST_INTERVAL_MS - elapsed)
    }
    lastRequestTime = System.currentTimeMillis()
  }

  private fun calculateBackoffDelay(attempt: Int): Long = INITIAL_RETRY_DELAY_MS * (1 shl attempt)

  private fun generateCacheKey(signature: String): String = signature.hashCode().toString()

  private fun getCachedResult(key: String): RecognitionResult? {
    val cached = resultCache[key] ?: return null
    if (System.currentTimeMillis() - cached.timestamp > CACHE_DURATION_MS) {
      resultCache.remove(key)
      return null
    }
    return cached.result
  }

  private fun cacheResult(key: String, result: RecognitionResult) {
    resultCache[key] = CachedResult(timestamp = System.currentTimeMillis(), result = result)
    cleanupCache()
  }

  private fun cleanupCache() {
    if (resultCache.size < CACHE_CLEANUP_THRESHOLD) return
    val currentTime = System.currentTimeMillis()
    resultCache.entries.removeIf { (_, entry) ->
      currentTime - entry.timestamp > CACHE_DURATION_MS
    }
  }

  private fun ShazamResponseJson.toRecognitionResult(): RecognitionResult? {
    val track = this.track ?: return null
    val songMetadata = track.sections?.find { it?.type == "SONG" }?.metadata

    fun metadataValue(title: String): String? = songMetadata?.find { it?.title == title }?.text

    val lyrics = track.sections?.find { it?.type == "LYRICS" }?.text
    val appleAction =
      track.hub
        ?.options
        ?.firstOrNull { it?.providername?.contains("apple", ignoreCase = true) == true }
        ?.actions
        ?.firstOrNull()
    val spotifyProvider =
      track.hub?.providers?.find { it?.caption?.contains("spotify", ignoreCase = true) == true }
    val youtubeAction =
      track.hub
        ?.options
        ?.find { it?.type?.contains("video", ignoreCase = true) == true }
        ?.actions
        ?.firstOrNull()

    return RecognitionResult(
      trackId = track.key ?: tagid.orEmpty(),
      title = track.title.orEmpty(),
      artist = track.subtitle.orEmpty(),
      album = metadataValue("Album"),
      coverArtUrl = track.images?.coverart,
      coverArtHqUrl = track.images?.coverarthq,
      genre = track.genres?.primary,
      releaseDate = metadataValue("Released"),
      label = metadataValue("Label"),
      lyrics = lyrics,
      shazamUrl = track.url,
      appleMusicUrl = appleAction?.uri,
      spotifyUrl = spotifyProvider?.actions?.firstOrNull()?.uri,
      isrc = track.isrc,
      youtubeVideoId = extractYoutubeVideoId(youtubeAction?.uri),
    )
  }

  private fun extractYoutubeVideoId(uri: String?): String? = uri?.let {
    it.substringAfterLast("v=", "").takeIf(String::isNotEmpty)
      ?: it.substringAfterLast("/", "").takeIf { id -> id.length == 11 }
  }

  private data class CachedResult(val timestamp: Long, val result: RecognitionResult)
}
