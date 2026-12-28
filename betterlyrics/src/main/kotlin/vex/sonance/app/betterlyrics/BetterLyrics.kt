package vex.sonance.app.betterlyrics

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import vex.sonance.app.betterlyrics.models.BinimumSearchResponse
import vex.sonance.app.betterlyrics.models.BinimumTrack
import vex.sonance.app.betterlyrics.models.TTMLResponse
import vex.sonance.metadata.cleaner.MetadataCleaner

/**
 * Client for fetching TTML lyrics from BetterLyrics (`lyrics-api.boidu.dev`) and Binimum
 * (`lyrics-api.binimum.org`), converting them to LRC with cleaned metadata fallbacks.
 */
object BetterLyrics {
  private const val BOIDU_BASE_URL = "https://lyrics-api.boidu.dev"
  private const val BINIMUM_SEARCH_URL = "https://lyrics-api.binimum.org/"

  private val client by lazy {
    HttpClient(CIO) {
      install(ContentNegotiation) {
        json(
          Json {
            isLenient = true
            ignoreUnknownKeys = true
          }
        )
      }

      install(HttpTimeout) {
        requestTimeoutMillis = 12_000
        connectTimeoutMillis = 8_000
        socketTimeoutMillis = 12_000
      }

      expectSuccess = false
    }
  }

  private suspend fun fetchBoiduTTML(
    artist: String,
    title: String,
    duration: Int = -1,
    album: String? = null,
  ): String? = runCatching {
    val response =
      client.get("$BOIDU_BASE_URL/getLyrics") {
        parameter("s", title)
        parameter("a", artist)
        if (duration > 0) parameter("d", duration)
        if (!album.isNullOrBlank()) parameter("al", album)
      }
    if (response.status == HttpStatusCode.OK) {
      response.body<TTMLResponse>().ttml
    } else {
      null
    }
  }
    .getOrNull()

  private suspend fun searchBinimumCandidates(
    artist: String,
    title: String,
    duration: Int,
  ): List<BinimumTrack> = runCatching {
    val response =
      client.get(BINIMUM_SEARCH_URL) {
        parameter("track", title)
        parameter("artist", artist)
      }
    if (!response.status.isSuccess()) return@runCatching emptyList()
    val items =
      response.body<BinimumSearchResponse>().results.filter {
        !it.lyricsUrl.isNullOrBlank()
      }
    if (items.isEmpty()) return@runCatching emptyList()

    val wantAlt =
      title.contains("acoustic", ignoreCase = true) ||
        title.contains("live", ignoreCase = true) ||
        title.contains("remix", ignoreCase = true)

    val filtered =
      items.filter { cand ->
        val durOk = duration <= 0 || cand.duration == null || abs(cand.duration - duration) <= 12
        val nameLower = (cand.track_name.orEmpty() + " " + cand.album_name.orEmpty()).lowercase()
        val isAlt =
          nameLower.contains("acoustic") ||
            nameLower.contains("live ") ||
            nameLower.contains("(live") ||
            nameLower.contains("remix")
        durOk && (wantAlt || !isAlt)
      }.ifEmpty { items }

    filtered.sortedWith(
      compareByDescending<BinimumTrack> { it.timing_type.equals("word", ignoreCase = true) }
        .thenBy { cand ->
          if (duration > 0 && cand.duration != null) abs(cand.duration - duration) else 0
        }
    )
  }
    .getOrDefault(emptyList())

  private suspend fun fetchTtmlUrl(url: String): String? = runCatching {
    val resp = client.get(url)
    if (resp.status.isSuccess()) resp.bodyAsText().takeIf { it.isNotBlank() } else null
  }
    .getOrNull()

  private suspend fun fetchBinimumLrc(
    artist: String,
    title: String,
    duration: Int,
  ): String? {
    val candidates = searchBinimumCandidates(artist, title, duration)
    for (cand in candidates.take(2)) {
      val ttmlUrl = cand.lyricsUrl ?: continue
      val ttml = fetchTtmlUrl(ttmlUrl) ?: continue
      val parsed = TTMLParser.parseTTML(ttml)
      if (parsed.isNotEmpty()) {
        return TTMLParser.toLRC(parsed)
      }
    }
    return null
  }

  private fun convertTtmlToLrc(ttml: String?): String? {
    if (ttml.isNullOrBlank()) return null
    val parsedLines = TTMLParser.parseTTML(ttml)
    if (parsedLines.isEmpty()) return null
    return TTMLParser.toLRC(parsedLines)
  }

  suspend fun getLyrics(
    title: String,
    artist: String,
    duration: Int,
    album: String? = null,
  ): Result<String> = runCatching {
    val rawHit = coroutineScope {
      val boiduDeferred = async { convertTtmlToLrc(fetchBoiduTTML(artist, title, duration, album)) }
      val binimumDeferred = async { fetchBinimumLrc(artist, title, duration) }
      boiduDeferred.await() ?: binimumDeferred.await()
    }
    if (!rawHit.isNullOrBlank()) return@runCatching rawHit

    val cleaned = MetadataCleaner.clean(title, artist)
    val cleanTitle = cleaned.cleanTitle
    val cleanArtist = cleaned.primaryArtist.ifBlank { artist }
    val differs =
      !cleanTitle.equals(title.trim(), ignoreCase = true) ||
        !cleanArtist.equals(artist.trim(), ignoreCase = true) ||
        !album.isNullOrBlank()
    if (differs && cleanTitle.isNotBlank() && cleanArtist.isNotBlank()) {
      val cleanHit = coroutineScope {
        val boiduClean = async {
          convertTtmlToLrc(fetchBoiduTTML(cleanArtist, cleanTitle, duration, album = null))
        }
        val binimumClean = async { fetchBinimumLrc(cleanArtist, cleanTitle, duration) }
        boiduClean.await() ?: binimumClean.await()
      }
      if (!cleanHit.isNullOrBlank()) return@runCatching cleanHit
    }

    throw IllegalStateException("Lyrics unavailable")
  }

  suspend fun getAllLyrics(
    title: String,
    artist: String,
    duration: Int,
    album: String? = null,
    callback: (String) -> Unit,
  ) {
    val seen = ConcurrentHashMap.newKeySet<String>()
    fun emitIfNew(lrc: String?) {
      if (!lrc.isNullOrBlank() && seen.add(lrc)) callback(lrc)
    }

    val cleaned = MetadataCleaner.clean(title, artist)
    val cleanTitle = cleaned.cleanTitle.ifBlank { title }
    val cleanArtist = cleaned.primaryArtist.ifBlank { artist }

    coroutineScope {
      val boiduJob = async {
        emitIfNew(convertTtmlToLrc(fetchBoiduTTML(artist, title, duration, album)))
        if (cleanTitle != title || cleanArtist != artist || !album.isNullOrBlank()) {
          emitIfNew(convertTtmlToLrc(fetchBoiduTTML(cleanArtist, cleanTitle, duration, album = null)))
        }
      }
      val binimumJob = async {
        val cands =
          searchBinimumCandidates(cleanArtist, cleanTitle, duration)
            .ifEmpty { searchBinimumCandidates(artist, title, duration) }
        for (cand in cands.take(3)) {
          val ttml = cand.lyricsUrl?.let { fetchTtmlUrl(it) } ?: continue
          emitIfNew(convertTtmlToLrc(ttml))
        }
      }
      boiduJob.await()
      binimumJob.await()
    }
  }
}
