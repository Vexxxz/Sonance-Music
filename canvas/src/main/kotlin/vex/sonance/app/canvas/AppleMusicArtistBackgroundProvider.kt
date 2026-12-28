package vex.sonance.app.canvas

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.cache.HttpCache
import io.ktor.client.plugins.compression.ContentEncoding
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.KotlinxSerializationConverter
import io.ktor.serialization.kotlinx.json.json
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Fetches Apple Music artist motion artwork (HLS canvas) for the artist screen by searching the
 * catalog by name and inspecting `editorialVideo` / `editorialArtwork` / album motion assets.
 * Results are cached for 24 hours.
 */
object AppleMusicArtistBackgroundProvider {
  private const val AMP_BASE_URL = "https://amp-api.music.apple.com"
  private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
  private const val CACHE_TTL_MS = 1000L * 60 * 60 * 24 // 24 hours

  private val preferredVideoKeys =
    listOf(
      "motionArtistWide16x9",
      "motionArtistFullscreen16x9",
      "motionArtistSquare1x1",
      "motionDetailTall",
      "motionTallVideo3x4",
      "motionDetailSquare",
      "motionSquareVideo1x1",
      "motionDetailRaw",
    )

  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    explicitNulls = false
  }

  private val client by lazy {
    HttpClient(OkHttp) {
      install(ContentNegotiation) {
        json(json)
        register(ContentType.Text.JavaScript, KotlinxSerializationConverter(json))
      }
      install(HttpTimeout) {
        connectTimeoutMillis = 15_000
        requestTimeoutMillis = 25_000
        socketTimeoutMillis = 25_000
      }
      install(ContentEncoding) {
        gzip()
        deflate()
      }
      install(HttpCache)
      expectSuccess = false
    }
  }

  private data class CacheEntry(
    val videoUrl: String?,
    val expiresAtMs: Long,
  )

  private val cache = ConcurrentHashMap<String, CacheEntry>()

  suspend fun getByArtistName(
    artistName: String,
    storefront: String = "us",
  ): String? {
    if (artistName.isBlank()) return null
    val key = cacheKey("artist", artistName, storefront)
    cache[key]
      ?.takeIf { it.expiresAtMs > System.currentTimeMillis() }
      ?.let {
        return it.videoUrl
      }

    val result = searchAndFetchArtistMotion(artistName, storefront)
    cache[key] = CacheEntry(result, System.currentTimeMillis() + CACHE_TTL_MS)
    return result
  }

  private suspend fun searchAndFetchArtistMotion(
    artistName: String,
    storefront: String,
  ): String? {
    val root =
      fetchAmpJson("$AMP_BASE_URL/v1/catalog/$storefront/search") {
        parameter("term", artistName)
        parameter("types", "artists")
        parameter("limit", "3")
      } ?: return null

    val results =
      root["results"]?.jsonObject?.get("artists")?.jsonObject?.get("data")?.jsonArray ?: return null

    val scoredResults =
      results
        .mapNotNull { item ->
          val obj = item.jsonObject
          val resultName =
            obj["attributes"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull.orEmpty()
          val matches =
            resultName.contains(artistName, ignoreCase = true) ||
              artistName.contains(resultName, ignoreCase = true)
          if (!matches) return@mapNotNull null

          val score = if (resultName.equals(artistName, ignoreCase = true)) 10 else 5
          score to obj
        }
        .sortedByDescending { it.first }

    for ((score, obj) in scoredResults) {
      if (score < 4) continue
      val artistId = obj["id"]?.jsonPrimitive?.contentOrNull ?: continue
      fetchArtistMotionByAppleId(artistId, storefront)?.let {
        return it
      }
    }
    return null
  }

  private suspend fun fetchArtistMotionByAppleId(
    artistId: String,
    storefront: String,
  ): String? {
    val root =
      fetchAmpJson("$AMP_BASE_URL/v1/catalog/$storefront/artists/$artistId") {
        parameter("extend", "editorialVideo,editorialArtwork")
        parameter("include", "albums")
        parameter("views", "featured-albums,top-music-videos")
        parameter("platform", "web")
      } ?: return null

    val artistObj = root["data"]?.jsonArray?.firstOrNull()?.jsonObject ?: return null
    val attributes = artistObj["attributes"]?.jsonObject

    attributes
      ?.get("editorialVideo")
      ?.jsonObject
      ?.let(::extractEditorialVideoUrl)
      ?.takeIf { it.isNotBlank() }
      ?.let {
        return it
      }

    attributes
      ?.get("editorialArtwork")
      ?.jsonObject
      ?.let(::extractEditorialVideoUrl)
      ?.takeIf { it.isNotBlank() }
      ?.let {
        return it
      }

    val albums = buildList {
      artistObj["views"]
        ?.jsonObject
        ?.get("featured-albums")
        ?.jsonObject
        ?.get("data")
        ?.jsonArray
        ?.mapNotNullTo(this) { it as? JsonObject }
      artistObj["relationships"]
        ?.jsonObject
        ?.get("albums")
        ?.jsonObject
        ?.get("data")
        ?.jsonArray
        ?.mapNotNullTo(this) { it as? JsonObject }
    }

    return albums.firstNotNullOfOrNull { album ->
      album["attributes"]
        ?.jsonObject
        ?.get("editorialVideo")
        ?.jsonObject
        ?.let(::extractEditorialVideoUrl)
        ?.takeIf { it.isNotBlank() }
    }
  }

  private suspend fun fetchAmpJson(
    url: String,
    configureParams: HttpRequestBuilder.() -> Unit,
  ): JsonObject? = runCatching {
    val token = AppleMusicTokenProvider.getToken()
    val response =
      client.get(url) {
        header("Authorization", "Bearer $token")
        header("Origin", "https://music.apple.com")
        header("Referer", "https://music.apple.com/")
        header("User-Agent", USER_AGENT)
        configureParams()
      }
    if (response.status == HttpStatusCode.Unauthorized) {
      AppleMusicTokenProvider.clearToken()
      return@runCatching null
    }
    if (response.status != HttpStatusCode.OK) return@runCatching null
    response.body<JsonObject>()
  }
    .getOrNull()

  private fun extractEditorialVideoUrl(editorialData: JsonObject): String? {
    preferredVideoKeys.forEach { key ->
      val videoUrl = editorialData[key]?.jsonObject?.get("video")?.jsonPrimitive?.contentOrNull
      if (!videoUrl.isNullOrBlank()) return videoUrl
    }
    return editorialData.values.firstNotNullOfOrNull { value ->
      (value as? JsonObject)?.get("video")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
    }
  }

  private fun cacheKey(prefix: String, vararg parts: String): String =
    "$prefix|" + parts.joinToString("|") { it.trim().lowercase(Locale.ROOT) }
}
