package vex.sonance.app.canvas

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import java.util.Base64
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Provides a cached public Apple Music web-player JWT, scraping fresh tokens from the Apple Music
 * bundle on demand and falling back to a known-good embedded token if unavailable.
 */
object AppleMusicTokenProvider {
  private var cachedToken: String? = null
  private var tokenExpiry: Long = 0L
  private val mutex = Mutex()

  private const val TOKEN_REFRESH_BUFFER_MS = 300_000L
  private const val FALLBACK_TTL_MS = 86_400_000L
  private const val FALLBACK_TOKEN =
    "eyJ0eXAiOiJKV1QiLCJhbGciOiJFUzI1NiIsImtpZCI6IldlYlBsYXlLaWQifQ.eyJpc3MiOiJBTVBXZWJQbGF5IiwiaWF0IjoxNzkzOTAwNzA4LCJleHAiOjE3OTk5NDg3MDgsInJvb3RfaHR0cHNfb3JpZ2luIjpbImFwcGxlLmNvbSJdfQ.7L-PYJHjO8PpFdhKS-OSkf_snyFvg5cq-JDERUs_N_UcUX9Vk0kf1WLatgDeEvhB_Arg1b5Tl-99G1v6hUwH0A"

  private const val USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

  private val candidateUrls =
    listOf("https://music.apple.com/us/browse", "https://beta.music.apple.com")
  private val bundleRegex = Regex("""/assets/index[^"'\s]*\.js""")
  private val tokenRegex = Regex("""eyJ[A-Za-z0-9_-]{20,}\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+""")

  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
  }

  private val httpClient by lazy {
    HttpClient(OkHttp) {
      install(HttpTimeout) {
        connectTimeoutMillis = 10_000
        requestTimeoutMillis = 15_000
        socketTimeoutMillis = 15_000
      }
      expectSuccess = false
    }
  }

  suspend fun clearToken() {
    mutex.withLock {
      cachedToken = null
      tokenExpiry = 0L
    }
  }

  suspend fun getToken(): String = mutex.withLock {
    val now = System.currentTimeMillis()
    cachedToken
      ?.takeIf { tokenExpiry > now + TOKEN_REFRESH_BUFFER_MS }
      ?.let {
        return@withLock it
      }

    val liveToken = runCatching { fetchLiveToken() }.getOrNull()
    if (!liveToken.isNullOrBlank()) {
      cachedToken = liveToken
      return@withLock liveToken
    }

    cachedToken = FALLBACK_TOKEN
    tokenExpiry = now + FALLBACK_TTL_MS
    FALLBACK_TOKEN
  }

  private suspend fun fetchLiveToken(): String? {
    for (pageUrl in candidateUrls) {
      val validToken = runCatching { fetchBundleToken(pageUrl) }.getOrNull() ?: continue
      tokenExpiry = validToken.second
      return validToken.first
    }
    return null
  }

  private suspend fun fetchBundleToken(pageUrl: String): Pair<String, Long>? {
    val htmlBody =
      httpClient
        .get(pageUrl) {
          header("User-Agent", USER_AGENT)
          header("Accept", "text/html")
        }
        .bodyAsText()
    val bundleMatch = bundleRegex.find(htmlBody)?.value ?: return null
    val jsUrl =
      if (bundleMatch.startsWith("http")) bundleMatch else "https://music.apple.com$bundleMatch"

    val jsBody = httpClient.get(jsUrl) { header("User-Agent", USER_AGENT) }.bodyAsText()

    val now = System.currentTimeMillis()
    return tokenRegex
      .findAll(jsBody)
      .mapNotNull { parseAmpToken(it.value, now) }
      .maxByOrNull { it.second }
  }

  private fun parseAmpToken(candidate: String, nowMs: Long): Pair<String, Long>? {
    val parts = candidate.split('.')
    if (parts.size != 3) return null
    return runCatching {
      val payloadJson = String(Base64.getUrlDecoder().decode(parts[1]))
      val obj = json.parseToJsonElement(payloadJson).jsonObject
      val iss = obj["iss"]?.jsonPrimitive?.content
      val exp = obj["exp"]?.jsonPrimitive?.content?.toLongOrNull()?.times(1000L) ?: 0L
      if (iss == "AMPWebPlay" && exp > nowMs + TOKEN_REFRESH_BUFFER_MS) {
        candidate to exp
      } else {
        null
      }
    }
      .getOrNull()
  }
}
