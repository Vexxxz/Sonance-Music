package vex.sonance.app.canvas

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.cache.HttpCache
import io.ktor.client.plugins.compression.ContentEncoding
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Canvas provider that fetches Tidal video covers directly from `api.tidal.com` using the public
 * embed player token. Results are cached for 24 hours.
 */
object TidalCanvasProvider {
  private const val BASE_URL = "https://api.tidal.com/v1/"
  private const val TIDAL_TOKEN = "vNVdglQOjFJJGG2U"
  private const val CACHE_TTL_MS = 1000L * 60 * 60 * 24 // 24 hours

  private val ARTIST_SPLIT_REGEX =
    Regex(
      "(?:\\s*,\\s*|\\s*&\\s*|\\s+×\\s+|\\s+x\\s+|\\bfeat\\.?\\b|\\bft\\.?\\b|\\bfeaturing\\b|\\bwith\\b)",
      RegexOption.IGNORE_CASE,
    )
  private val MULTI_SPACE_REGEX = Regex("\\s+")
  private val NON_ALNUM_REGEX = Regex("[^a-z0-9\\s]")
  private val VARIANT_CUE_WORDS =
    listOf(
      "remix",
      "live",
      "karaoke",
      "instrumental",
      "acoustic",
      "cover",
      "sped",
      "slowed",
      "reverb",
      "nightcore",
      "8d",
    )

  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    explicitNulls = false
  }

  private val client by lazy {
    HttpClient(OkHttp) {
      install(ContentNegotiation) { json(json) }
      install(HttpTimeout) {
        connectTimeoutMillis = 15_000
        requestTimeoutMillis = 30_000
        socketTimeoutMillis = 30_000
      }
      install(ContentEncoding) {
        gzip()
        deflate()
      }
      install(HttpCache)
      expectSuccess = false
    }
  }

  private val cache = ConcurrentHashMap<String, CacheEntry>()

  private data class CacheEntry(val value: CanvasArtwork?, val expiresAtMs: Long)

  private val countryCode by lazy {
    Locale.getDefault().country.takeIf { it.length == 2 }?.uppercase(Locale.ROOT) ?: "US"
  }

  suspend fun getBySongArtist(song: String, artist: String, album: String? = null): CanvasArtwork? {
    val key = cacheKey("search_song", song, artist, album.orEmpty())
    cache[key]
      ?.takeIf { it.expiresAtMs > System.currentTimeMillis() }
      ?.let {
        return it.value
      }

    val query = if (!album.isNullOrBlank()) "$album $artist $song" else "$artist $song"
    val result =
      searchOnTidal(
        query = query,
        types = "TRACKS",
        songValidation = song,
        artistValidation = artist,
      )
    if (result != null) {
      cache[key] = CacheEntry(result, System.currentTimeMillis() + CACHE_TTL_MS)
    }
    return result
  }

  suspend fun getByAlbumArtist(album: String, artist: String): CanvasArtwork? {
    val key = cacheKey("search_album", album, artist)
    cache[key]
      ?.takeIf { it.expiresAtMs > System.currentTimeMillis() }
      ?.let {
        return it.value
      }

    val result =
      searchOnTidal(
        query = "$album $artist",
        types = "ALBUMS",
        songValidation = null,
        artistValidation = artist,
        albumValidation = album,
      )
    if (result != null) {
      cache[key] = CacheEntry(result, System.currentTimeMillis() + CACHE_TTL_MS)
    }
    return result
  }

  private suspend fun searchOnTidal(
    query: String,
    types: String,
    songValidation: String? = null,
    artistValidation: String? = null,
    albumValidation: String? = null,
  ): CanvasArtwork? = runCatching {
    val response =
      client.get("${BASE_URL}search") {
        header("X-Tidal-Token", TIDAL_TOKEN)
        parameter("query", query)
        parameter("limit", "10")
        parameter("types", types)
        parameter("countryCode", countryCode)
      }
    if (response.status != HttpStatusCode.OK) return@runCatching null

    val root = response.body<JsonObject>()
    val section = findSearchSection(root, types.lowercase(Locale.ROOT)) ?: return@runCatching null
    val items = section.jsonObject["items"]?.jsonArray ?: return@runCatching null

    items.firstNotNullOfOrNull { item ->
      parseMatchingArtwork(
        obj = item.jsonObject,
        types = types,
        songValidation = songValidation,
        artistValidation = artistValidation,
        albumValidation = albumValidation,
      )
    }
  }
    .getOrNull()

  private fun parseMatchingArtwork(
    obj: JsonObject,
    types: String,
    songValidation: String?,
    artistValidation: String?,
    albumValidation: String?,
  ): CanvasArtwork? {
    val resultTitle = obj["title"]?.jsonPrimitive?.contentOrNull
    if (!matchesOptionalText(resultTitle, songValidation)) return null
    if (!matchesOptionalText(resultTitle, albumValidation)) return null

    val primaryArtist =
      obj["artist"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull
        ?: obj["artists"]
          ?.jsonArray
          ?.firstOrNull()
          ?.jsonObject
          ?.get("name")
          ?.jsonPrimitive
          ?.contentOrNull
    if (!matchesArtists(primaryArtist, artistValidation)) return null

    val albumObj = if (types == "TRACKS") obj["album"]?.jsonObject else obj
    val videoCover = albumObj?.get("videoCover")?.jsonPrimitive?.contentOrNull
    val videoUrl = videoCover?.takeIf { it.isNotBlank() }?.let(::formatVideoUrl) ?: return null

    return CanvasArtwork(
      name = resultTitle ?: songValidation ?: albumValidation ?: "",
      artist = primaryArtist ?: artistValidation ?: "",
      videoUrl = videoUrl,
      albumName =
        if (types == "TRACKS") albumObj["title"]?.jsonPrimitive?.contentOrNull else resultTitle,
    )
  }

  private fun matchesOptionalText(actual: String?, expected: String?): Boolean {
    if (expected == null) return true
    if (actual == null) return false
    for (cue in VARIANT_CUE_WORDS) {
      val cueRegex = Regex("\\b${Regex.escape(cue)}\\b", RegexOption.IGNORE_CASE)
      if (cueRegex.containsMatchIn(actual) && !cueRegex.containsMatchIn(expected)) {
        return false
      }
    }
    val normActual =
      actual.lowercase(Locale.ROOT).replace(NON_ALNUM_REGEX, " ").replace(MULTI_SPACE_REGEX, " ").trim()
    val normExpected =
      expected.lowercase(Locale.ROOT).replace(NON_ALNUM_REGEX, " ").replace(MULTI_SPACE_REGEX, " ").trim()
    if (normActual.isEmpty() || normExpected.isEmpty()) return false
    if (normActual == normExpected) return true

    val actualWords = normActual.split(' ').filter { it.isNotBlank() }
    val expectedWords = normExpected.split(' ').filter { it.isNotBlank() }
    val (shorter, longer) =
      if (actualWords.size <= expectedWords.size) actualWords to expectedWords
      else expectedWords to actualWords
    if (shorter.size == 1) return actualWords == expectedWords
    return longer.containsAll(shorter) && shorter.size.toDouble() / longer.size.toDouble() >= 0.7
  }

  private fun matchesArtists(primaryArtist: String?, artistValidation: String?): Boolean {
    if (artistValidation == null) return true
    if (primaryArtist == null) return false
    val requested = normalizeArtistTokens(artistValidation)
    val returned = normalizeArtistTokens(primaryArtist)
    return requested.any { req ->
      val reqWords = req.replace(NON_ALNUM_REGEX, " ").trim().split(' ').filter { it.isNotBlank() }
      returned.any { res ->
        val resWords = res.replace(NON_ALNUM_REGEX, " ").trim().split(' ').filter { it.isNotBlank() }
        if (reqWords.isEmpty() || resWords.isEmpty()) return@any false
        if (reqWords == resWords) return@any true
        if (reqWords.size == 1 || resWords.size == 1) return@any false
        val (shorter, longer) =
          if (reqWords.size <= resWords.size) reqWords to resWords else resWords to reqWords
        longer.containsAll(shorter) && shorter.size.toDouble() / longer.size.toDouble() >= 0.65
      }
    }
  }

  private fun normalizeArtistTokens(raw: String): List<String> =
    raw
      .split(ARTIST_SPLIT_REGEX)
      .map { it.replace(MULTI_SPACE_REGEX, " ").trim().lowercase(Locale.ROOT) }
      .filter { it.isNotBlank() }

  private fun findSearchSection(source: JsonElement, key: String): JsonElement? =
    when (source) {
      is JsonObject -> {
        if (source.containsKey("items") && source["items"] is JsonArray) {
          source
        } else {
          source[key]?.let { findSearchSection(it, key) }
            ?: source.values.firstNotNullOfOrNull { findSearchSection(it, key) }
        }
      }
      is JsonArray -> source.firstNotNullOfOrNull { findSearchSection(it, key) }
      else -> null
    }

  internal fun formatVideoUrl(id: String): String? {
    val parts = id.split("-")
    if (parts.size != 5) return null
    return "https://resources.tidal.com/videos/${parts[0]}/${parts[1]}/${parts[2]}/${parts[3]}/${parts[4]}/1280x1280.mp4"
  }

  private fun cacheKey(prefix: String, vararg parts: String): String =
    "$prefix|" + parts.joinToString("|") { it.trim().lowercase(Locale.ROOT) }
}
