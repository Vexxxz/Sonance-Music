package vex.sonance.unison

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.json.Json
import vex.sonance.metadata.cleaner.MetadataCleaner
import vex.sonance.unison.models.UnisonEntry
import vex.sonance.unison.models.UnisonResponse
import vex.sonance.unison.models.UnisonSearchResponse

/** Client for fetching and searching lyrics from the Unison API. */
object Unison {
  private const val API_BASE_URL = "https://unison.boidu.dev/"
  private const val MAX_SEARCH_RESULTS = 5

  private val jsonFormat by lazy {
    Json {
      isLenient = true
      ignoreUnknownKeys = true
      coerceInputValues = true
    }
  }

  private val client by lazy {
    HttpClient(OkHttp) {
      install(ContentNegotiation) { json(jsonFormat) }

      install(HttpTimeout) {
        requestTimeoutMillis = 20_000
        connectTimeoutMillis = 15_000
        socketTimeoutMillis = 20_000
      }

      defaultRequest { url(API_BASE_URL) }

      expectSuccess = false
    }
  }

  var logger: ((String) -> Unit)? = null

  private suspend fun fetchEntry(
    videoId: String?,
    title: String,
    artist: String,
    album: String?,
    durationSeconds: Int,
  ): UnisonEntry? {
    if (!videoId.isNullOrBlank()) {
      logger?.invoke("Fetching Unison lyrics by videoId: $videoId")
      fetchByVideoId(videoId)?.let {
        return it
      }
      logger?.invoke("No match by videoId, falling back to metadata search")
    }

    val (cleanTitle, cleanArtist) = MetadataCleaner.clean(title, artist).toSearchQuery()
    if (cleanTitle.isBlank() || cleanArtist.isBlank()) return null

    fetchByMetadata(cleanTitle, cleanArtist, album?.trim(), durationSeconds)?.let {
      return it
    }
    if (!album.isNullOrBlank()) {
      fetchByMetadata(cleanTitle, cleanArtist, null, durationSeconds)?.let {
        return it
      }
    }
    val searched = searchEntries(cleanTitle, cleanArtist, null, durationSeconds)
    return searched.firstOrNull {
      it.syncType.contains("word", ignoreCase = true) ||
        it.syncType.contains("syllable", ignoreCase = true) ||
        it.format.equals("ttml", ignoreCase = true)
    } ?: searched.firstOrNull()
  }

  private suspend fun fetchByVideoId(videoId: String): UnisonEntry? =
    fetchSingleEntry("videoId") { parameter("v", videoId) }

  private suspend fun fetchByMetadata(
    title: String,
    artist: String,
    album: String?,
    durationSeconds: Int,
  ): UnisonEntry? {
    logger?.invoke(
      "Fetching Unison lyrics by metadata: title=$title, artist=$artist, album=$album, duration=$durationSeconds"
    )
    return fetchSingleEntry("metadata") {
      parameter("song", title)
      parameter("artist", artist)
      if (!album.isNullOrBlank()) parameter("album", album)
      if (durationSeconds > 0) parameter("duration", durationSeconds)
    }
  }

  private suspend fun fetchSingleEntry(
    label: String,
    configureParams: HttpRequestBuilder.() -> Unit,
  ): UnisonEntry? =
    try {
      val response = client.get("lyrics", configureParams)
      logger?.invoke("Unison $label response status: ${response.status}")
      if (!response.status.isSuccess()) return null

      val body = response.bodyAsText()
      logger?.invoke("Unison $label raw response: $body")
      val parsed = runCatching { jsonFormat.decodeFromString<UnisonResponse>(body) }.getOrNull()
      parsed?.takeIf { it.success }?.data?.takeIf { it.lyrics.isNotBlank() }
    } catch (e: Exception) {
      logger?.invoke("Unison $label fetch error: ${e.message}")
      null
    }

  private suspend fun searchEntries(
    title: String,
    artist: String,
    album: String?,
    durationSeconds: Int,
  ): List<UnisonEntry> {
    val (cleanTitle, cleanArtist) = MetadataCleaner.clean(title, artist).toSearchQuery()
    if (cleanTitle.isBlank() || cleanArtist.isBlank()) return emptyList()

    logger?.invoke("Searching Unison lyrics: title=$cleanTitle, artist=$cleanArtist")
    return try {
      val response =
        client.get("lyrics/search") {
          parameter("song", cleanTitle)
          parameter("artist", cleanArtist)
          if (!album.isNullOrBlank()) parameter("album", album.trim())
          if (durationSeconds > 0) parameter("duration", durationSeconds)
        }
      logger?.invoke("Unison search response status: ${response.status}")
      if (!response.status.isSuccess()) return emptyList()

      val body = response.bodyAsText()
      logger?.invoke("Unison search raw response: ${body.take(200)}")
      val parsed = runCatching {
        jsonFormat.decodeFromString<UnisonSearchResponse>(body)
      }
        .getOrNull()
      parsed?.takeIf { it.success }?.data?.filter { it.lyrics.isNotBlank() } ?: emptyList()
    } catch (e: Exception) {
      logger?.invoke("Unison search fetch error: ${e.message}")
      emptyList()
    }
  }

  suspend fun getLyrics(
    videoId: String? = null,
    title: String,
    artist: String,
    album: String? = null,
    durationSeconds: Int = -1,
  ): Result<String> = runCatching {
    require(title.isNotBlank() && artist.isNotBlank()) { "Song title and artist are required" }
    val entry =
      fetchEntry(videoId, title, artist, album, durationSeconds)
        ?: throw IllegalStateException("Lyrics unavailable")
    logger?.invoke(
      "Unison got lyrics: format=${entry.format}, syncType=${entry.syncType}, length=${entry.lyrics.length}"
    )
    entry.lyrics
  }

  suspend fun getAllLyrics(
    videoId: String? = null,
    title: String,
    artist: String,
    album: String? = null,
    durationSeconds: Int = -1,
    callback: (String) -> Unit,
  ) {
    val results = searchEntries(title, artist, album, durationSeconds).take(MAX_SEARCH_RESULTS)
    if (results.isNotEmpty()) {
      results.forEachIndexed { index, entry ->
        currentCoroutineContext().ensureActive()
        logger?.invoke(
          "Unison search result ${index + 1}: format=${entry.format}, syncType=${entry.syncType}"
        )
        callback(entry.lyrics)
      }
      return
    }

    currentCoroutineContext().ensureActive()
    fetchEntry(videoId, title, artist, album, durationSeconds)?.let { single ->
      logger?.invoke("Unison getAllLyrics fallback to single fetch: format=${single.format}")
      callback(single.lyrics)
    }
  }
}
