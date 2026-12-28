/*
 * EchoMusic (2026)
 * © Chartreux Westia — github.com/koiverse
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package vex.sonance.app.spotify

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.serialization.kotlinx.json.json
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * Internal HTTP transport for Spotify GraphQL (Pathfinder) and public REST endpoints, handling
 * anonymous token fallback, persisted-query hash rotation, and 429 retry-after backoff.
 */
internal object SpotifyTransport {
  private const val GQL_URL = "https://api-partner.spotify.com/pathfinder/v2/query"
  private const val MAX_RETRIES = 3
  private const val MAX_REST_RETRY_DELAY_SEC = 3L

  internal val json = Json {
    isLenient = true
    ignoreUnknownKeys = true
    coerceInputValues = true
  }

  internal val restClient by lazy {
    HttpClient(OkHttp) {
      install(ContentNegotiation) { json(json) }
      defaultRequest {
        url("https://api.spotify.com/v1/")
        header("User-Agent", randomUserAgent())
        header("app-platform", "WebPlayer")
        header("Origin", "https://open.spotify.com")
        header("Referer", "https://open.spotify.com/")
      }
      expectSuccess = false
    }
  }

  internal val gqlClient by lazy {
    HttpClient(OkHttp) {
      engine {
        config {
          connectTimeout(15, TimeUnit.SECONDS)
          readTimeout(30, TimeUnit.SECONDS)
          writeTimeout(15, TimeUnit.SECONDS)
        }
      }
      defaultRequest {
        header("User-Agent", randomUserAgent())
        header("app-platform", "WebPlayer")
        header("Origin", "https://open.spotify.com")
        header("Referer", "https://open.spotify.com/")
        header("Accept", "application/json")
      }
      expectSuccess = false
    }
  }

  internal fun log(level: String, message: String) {
    Spotify.logger?.invoke(level, message)
  }

  private fun randomUserAgent(): String {
    val osOptions =
      arrayOf(
        "Windows NT 10.0; Win64; x64",
        "Macintosh; Intel Mac OS X 10_15_7",
        "X11; Linux x86_64",
      )
    val chromeMajor = 140 - (0..4).random()
    val chromePatch = (0..499).random()
    return "Mozilla/5.0 (${osOptions.random()}) AppleWebKit/537.36 (KHTML, like Gecko) " +
      "Chrome/$chromeMajor.0.$chromePatch.0 Safari/537.36"
  }

  internal suspend fun graphqlPost(
    operationName: String,
    variables: JsonObject = buildJsonObject {},
  ): JsonObject {
    val token = resolveOrFetchAnonymousToken(operationName)
    val hashCandidates = buildHashCandidates(operationName)

    for ((index, sha256Hash) in hashCandidates.withIndex()) {
      val body = buildGqlBody(operationName, sha256Hash, variables)
      val result = executeGqlWithRetries(operationName, token, body)

      if (!result.isPersistedQueryNotFound) {
        return result.json!!
      }

      if (index < hashCandidates.lastIndex) {
        log("W", "GQL $operationName hash rejected, trying previous_hash")
        continue
      }

      log("E", "GQL $operationName all known hashes rejected, triggering remote refresh")
      Spotify.onHashExpired?.invoke(operationName)
      throw Spotify.SpotifyException(
        412,
        "PersistedQueryNotFound for $operationName — hash may have rotated",
      )
    }

    throw Spotify.SpotifyException(412, "No valid hash found for $operationName")
  }

  internal suspend inline fun <reified T> authenticatedGet(
    endpoint: String,
    failFastOn429: Boolean = false,
    crossinline block: HttpRequestBuilder.() -> Unit = {},
  ): T {
    val token =
      Spotify.accessToken
        ?: throw Spotify.SpotifyException(401, "Not authenticated").also {
          log("E", "REST $endpoint — no token")
        }

    val maxAttempts = if (failFastOn429) 1 else MAX_RETRIES
    for (attempt in 0 until maxAttempts) {
      log(
        "D",
        "REST GET $endpoint (token: ${token.take(8)}...)" +
          if (attempt > 0) " [retry $attempt]" else "",
      )
      val response =
        restClient.get(endpoint) {
          header("Authorization", "Bearer $token")
          block()
        }
      log("D", "REST GET $endpoint -> ${response.status.value}")

      if (response.status == HttpStatusCode.Unauthorized) {
        throw Spotify.SpotifyException(401, "Token expired or invalid")
      }
      if (response.status == HttpStatusCode.TooManyRequests) {
        val retryAfter = response.headers["Retry-After"]?.toLongOrNull() ?: (2L * (attempt + 1))
        if (failFastOn429 || retryAfter > MAX_REST_RETRY_DELAY_SEC || attempt >= maxAttempts - 1) {
          log("W", "REST $endpoint -> 429, failing fast (retryAfter=${retryAfter}s)")
          throw Spotify.SpotifyException(429, "Rate limited", retryAfterSec = retryAfter)
        }
        log(
          "W",
          "REST $endpoint -> 429, waiting ${retryAfter}s (attempt ${attempt + 1}/$maxAttempts)",
        )
        delay(retryAfter * 1000)
        continue
      }
      if (response.status.value !in 200..299) {
        val bodyText = response.bodyAsText()
        log("E", "REST $endpoint FAILED: ${response.status.value} — ${bodyText.take(200)}")
        throw Spotify.SpotifyException(
          response.status.value,
          "Spotify API error ${response.status.value}: $bodyText",
        )
      }
      return response.body()
    }

    throw Spotify.SpotifyException(429, "Rate limited after $maxAttempts retries")
  }

  internal suspend fun fetchWebPageHtml(url: String, errorLabel: String): String {
    val response = gqlClient.get(url) { header("Accept", "text/html,application/xhtml+xml") }
    if (response.status.value !in 200..299) {
      throw Spotify.SpotifyException(response.status.value, errorLabel)
    }
    return response.bodyAsText()
  }

  private suspend fun resolveOrFetchAnonymousToken(operationName: String): String =
    Spotify.accessToken
      ?: SpotifyAuth.fetchAnonymousToken().getOrNull()?.accessToken?.also {
        Spotify.isUserSessionToken = false
        Spotify.accessToken = it
      }
      ?: throw Spotify.SpotifyException(401, "Not authenticated").also {
        log("E", "GQL $operationName — no token")
      }

  private fun buildHashCandidates(operationName: String): List<String> {
    val primary = SpotifyHashProvider.getHash(operationName)
    return buildList {
      add(primary)
      SpotifyHashProvider.getPreviousHash(operationName)?.let { prev ->
        if (prev != primary) add(prev)
      }
    }
  }

  private fun buildGqlBody(
    operationName: String,
    sha256Hash: String,
    variables: JsonObject,
  ): JsonObject = buildJsonObject {
    put("variables", variables)
    put("operationName", operationName)
    putJsonObject("extensions") {
      putJsonObject("persistedQuery") {
        put("version", 1)
        put("sha256Hash", sha256Hash)
      }
    }
  }

  private suspend fun executeGqlWithRetries(
    operationName: String,
    token: String,
    body: JsonObject,
  ): GqlResult {
    for (attempt in 0 until MAX_RETRIES) {
      log(
        "D",
        "GQL POST $operationName (token: ${token.take(8)}...)" +
          if (attempt > 0) " [retry $attempt]" else "",
      )

      val response =
        gqlClient.post(GQL_URL) {
          header("Authorization", "Bearer $token")
          setBody(
            TextContent(
              body.toString(),
              ContentType.Application.Json.withParameter("charset", "UTF-8"),
            )
          )
        }
      log("D", "GQL POST $operationName -> ${response.status.value}")

      if (response.status == HttpStatusCode.Unauthorized) {
        throw Spotify.SpotifyException(401, "Token expired or invalid")
      }
      if (response.status == HttpStatusCode.TooManyRequests) {
        val retryAfter = response.headers["Retry-After"]?.toLongOrNull() ?: (2L * (attempt + 1))
        if (attempt < MAX_RETRIES - 1) {
          log(
            "W",
            "GQL $operationName -> 429, waiting ${retryAfter}s (attempt ${attempt + 1}/$MAX_RETRIES)",
          )
          delay(retryAfter * 1000)
          continue
        }
        throw Spotify.SpotifyException(429, "Rate limited", retryAfterSec = retryAfter)
      }
      if (response.status == HttpStatusCode.PreconditionFailed) {
        return GqlResult(json = null, isPersistedQueryNotFound = true)
      }
      if (response.status.value !in 200..299) {
        val bodyText = response.bodyAsText()
        log("E", "GQL $operationName FAILED: ${response.status.value} — ${bodyText.take(200)}")
        throw Spotify.SpotifyException(
          response.status.value,
          "GraphQL error ${response.status.value}: $bodyText",
        )
      }

      val responseJson = json.parseToJsonElement(response.bodyAsText()).jsonObject
      val firstError = responseJson.arr("errors")?.firstOrNull()?.jsonObject
      if (firstError != null) {
        val errorMsg = firstError.str("message") ?: "Unknown GraphQL error"
        if (errorMsg.contains("PersistedQueryNotFound", ignoreCase = true)) {
          return GqlResult(json = null, isPersistedQueryNotFound = true)
        }
        log("E", "GQL $operationName returned error: $errorMsg")
        throw Spotify.SpotifyException(400, "GraphQL: $errorMsg")
      }

      return GqlResult(json = responseJson, isPersistedQueryNotFound = false)
    }

    throw Spotify.SpotifyException(429, "Rate limited after $MAX_RETRIES retries")
  }

  private class GqlResult(
    val json: JsonObject?,
    val isPersistedQueryNotFound: Boolean,
  )
}
