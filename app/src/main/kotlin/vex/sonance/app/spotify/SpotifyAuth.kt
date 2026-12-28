/*
 * EchoMusic (2026)
 * © Chartreux Westia — github.com/koiverse
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package vex.sonance.app.spotify

import java.net.HttpURLConnection
import java.net.URL
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.floor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import vex.sonance.app.spotify.models.SpotifyInternalToken

/**
 * Handles Spotify authentication via the web player's internal `/api/token` endpoint using `sp_dc`
 * cookies and a TOTP derived from the rotated secret.
 */
object SpotifyAuth {
  private const val TOKEN_URL = "https://open.spotify.com/api/token"
  private const val SERVER_TIME_URL = "https://open.spotify.com/api/server-time"
  private const val NUANCE_GIST_URL =
    "https://gist.githubusercontent.com/sonic-liberation/22ed9c6ba463899e933427f7de1f0eef/raw/"
  private const val USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
  private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

  const val LOGIN_URL =
    "https://accounts.spotify.com/login?continue=https%3A%2F%2Fopen.spotify.com%2F"

  private val json = Json {
    isLenient = true
    ignoreUnknownKeys = true
  }

  private const val NUANCE_CACHE_TTL_MS = 6 * 60 * 60 * 1000L

  @Volatile private var cachedNuance: Nuance? = null
  @Volatile private var cachedNuanceFetchedAtMs: Long = 0L

  @Serializable private data class Nuance(val s: String, val v: Int)

  @Serializable private data class ServerTimeResponse(val serverTime: Long)

  /** Fetches an internal web-player access token using session cookies and TOTP. */
  suspend fun fetchAccessToken(
    spDc: String,
    spKey: String = "",
  ): Result<SpotifyInternalToken> = runCatching {
    val cookieHeader = buildString {
      append("sp_dc=$spDc")
      if (spKey.isNotEmpty()) append("; sp_key=$spKey")
    }
    val token = requestWebPlayerToken(mapOf("Cookie" to cookieHeader))
    if (token.isAnonymous || token.accessToken.isBlank()) {
      throw Spotify.SpotifyException(
        401,
        "Received anonymous token — sp_dc cookie is invalid or expired",
      )
    }
    token
  }

  /** Fetches an anonymous web-player access token for public metadata and chart queries. */
  suspend fun fetchAnonymousToken(): Result<SpotifyInternalToken> = runCatching {
    val token = requestWebPlayerToken(emptyMap())
    if (token.accessToken.isBlank()) {
      throw Spotify.SpotifyException(500, "Received empty anonymous token from Spotify")
    }
    token
  }

  private suspend fun requestWebPlayerToken(headers: Map<String, String>): SpotifyInternalToken =
    coroutineScope {
      val nuanceDeferred = async { fetchNuance() }
      val serverTimeDeferred = async { fetchServerTime() }
      val nuance = nuanceDeferred.await()
      val serverTimeSec = serverTimeDeferred.await()
      val totp = generateTotp(nuance.s, serverTimeSec)
      val tokenUrl =
        "$TOKEN_URL?reason=transport&productType=web-player" +
          "&totp=$totp&totpServer=$totp&totpVer=${nuance.v}"

      val body =
        try {
          withContext(Dispatchers.IO) { httpGet(tokenUrl, headers) }
        } catch (e: Exception) {
          cachedNuance = null
          cachedNuanceFetchedAtMs = 0L
          throw e
        }
      json.decodeFromString(body)
    }

  private suspend fun fetchNuance(): Nuance {
    val existing = cachedNuance
    if (existing != null && System.currentTimeMillis() - cachedNuanceFetchedAtMs < NUANCE_CACHE_TTL_MS) {
      return existing
    }
    return withContext(Dispatchers.IO) {
      val body =
        try {
          httpGet(NUANCE_GIST_URL, emptyMap())
        } catch (e: Exception) {
          if (existing != null) {
            return@withContext existing
          }
          throw Spotify.SpotifyException(
            503,
            "Failed to fetch TOTP secret from gist: ${e.message}",
          )
        }
      val resolved =
        json.decodeFromString<List<Nuance>>(body).maxByOrNull { it.v }
          ?: existing
          ?: throw Spotify.SpotifyException(500, "No nuance data found in gist")
      cachedNuance = resolved
      cachedNuanceFetchedAtMs = System.currentTimeMillis()
      resolved
    }
  }

  private suspend fun fetchServerTime(): Long =
    withContext(Dispatchers.IO) {
      val body =
        try {
          httpGet(SERVER_TIME_URL, emptyMap())
        } catch (e: Exception) {
          throw Spotify.SpotifyException(
            503,
            "Failed to fetch Spotify server time: ${e.message}",
          )
        }
      json.decodeFromString<ServerTimeResponse>(body).serverTime
    }

  /** Generates a 6-digit RFC 6238 HMAC-SHA1 TOTP for [serverTimeSec]. */
  private fun generateTotp(secret: String, serverTimeSec: Long): String {
    val key = base32Decode(secret)
    val timeStep = floor(serverTimeSec.toDouble() / 30L).toLong()

    val timeBytes = ByteArray(8)
    var value = timeStep
    for (i in 7 downTo 0) {
      timeBytes[i] = (value and 0xFF).toByte()
      value = value shr 8
    }

    val mac = Mac.getInstance("HmacSHA1").apply { init(SecretKeySpec(key, "HmacSHA1")) }
    val hash = mac.doFinal(timeBytes)

    val offset = hash.last().toInt() and 0x0F
    val code =
      ((hash[offset].toInt() and 0x7F) shl 24) or
        ((hash[offset + 1].toInt() and 0xFF) shl 16) or
        ((hash[offset + 2].toInt() and 0xFF) shl 8) or
        (hash[offset + 3].toInt() and 0xFF)

    return (code % 1_000_000).toString().padStart(6, '0')
  }

  private fun base32Decode(input: String): ByteArray {
    val cleaned = input.uppercase().replace("=", "")
    val output = ArrayList<Byte>((cleaned.length * 5) / 8)
    var buffer = 0
    var bitsLeft = 0

    for (ch in cleaned) {
      val value = BASE32_ALPHABET.indexOf(ch)
      if (value < 0) continue
      buffer = (buffer shl 5) or value
      bitsLeft += 5
      if (bitsLeft >= 8) {
        bitsLeft -= 8
        output.add(((buffer shr bitsLeft) and 0xFF).toByte())
      }
    }

    return output.toByteArray()
  }

  private fun httpGet(urlString: String, extraHeaders: Map<String, String>): String {
    val connection = URL(urlString).openConnection() as HttpURLConnection
    try {
      connection.requestMethod = "GET"
      connection.instanceFollowRedirects = true
      connection.connectTimeout = 15_000
      connection.readTimeout = 15_000
      connection.setRequestProperty("User-Agent", USER_AGENT)
      connection.setRequestProperty("Accept", "application/json, text/plain, */*")
      connection.setRequestProperty("Accept-Language", "en")
      extraHeaders.forEach { (key, value) -> connection.setRequestProperty(key, value) }

      val responseCode = connection.responseCode
      if (responseCode !in 200..299) {
        val errorBody = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
        throw Spotify.SpotifyException(responseCode, "HTTP $responseCode: $errorBody")
      }

      return connection.inputStream.bufferedReader().use { it.readText() }
    } finally {
      connection.disconnect()
    }
  }
}
