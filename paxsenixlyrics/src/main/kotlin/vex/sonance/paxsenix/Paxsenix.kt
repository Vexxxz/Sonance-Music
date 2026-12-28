package vex.sonance.paxsenix

import android.content.Context
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.serialization.kotlinx.json.json
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.selects.select
import kotlinx.serialization.json.Json
import timber.log.Timber
import vex.sonance.app.betterlyrics.TTMLParser
import vex.sonance.metadata.cleaner.MetadataCleaner
import vex.sonance.paxsenix.models.LyricsContent
import vex.sonance.paxsenix.models.LyricsResponse
import vex.sonance.paxsenix.models.SearchResponse
import vex.sonance.paxsenix.models.SearchResult

/** Client for fetching Apple Music synced/TTML lyrics via the Paxsenix API. */
object Paxsenix {
  @Volatile private var client: HttpClient? = null
  private var appVersion: String = "Unknown"
  private val CLEANUP_PARENS_REGEX = Regex("""\s*\(.*?\)|\s*\[.*?\]""")
  private val WHITESPACE_REGEX = Regex("\\s+")

  fun init(context: Context) {
    if (client != null) return

    synchronized(this) {
      if (client != null) return

      appVersion =
        try {
          context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "Unknown"
        } catch (e: Exception) {
          Timber.e(e, "Failed to get app version")
          "Unknown"
        }

      Timber.d("Initializing Paxsenix with version: $appVersion")

      client =
        HttpClient(CIO) {
          install(HttpTimeout) {
            requestTimeoutMillis = 5_000
            connectTimeoutMillis = 4_000
          }
          install(ContentNegotiation) {
            json(
              Json {
                isLenient = true
                ignoreUnknownKeys = true
              }
            )
          }

          defaultRequest {
            url("https://lyrics.paxsenix.org")
            header("User-Agent", "Sonance/$appVersion")
          }

          expectSuccess = true
        }

      Timber.d("Paxsenix HTTP client initialized")
    }
  }

  private val httpClient: HttpClient
    get() =
      client ?: throw IllegalStateException("Paxsenix.init() must be called before using Paxsenix")

  private suspend fun search(query: String): List<SearchResult> = runCatching {
    Timber.d("Searching for: $query")
    val response =
      httpClient.get("/apple-music/search") { parameter("q", query) }.body<SearchResponse>()
    Timber.d("Search results count: ${response.size}")
    response
  }
    .getOrElse { e ->
      Timber.e(e, "Search error: ${e.message}")
      emptyList()
    }

  suspend fun getLyrics(
    title: String,
    artist: String,
    duration: Int,
    album: String? = null,
  ): Result<String> {
    val (cleanedTitle, cleanedArtist) = MetadataCleaner.clean(title, artist).toSearchQuery()
    Timber.d("getLyrics: title='$title', artist='$artist', duration=$duration")

    val queries = buildList {
      add("$cleanedTitle $cleanedArtist")
      add(cleanedTitle)
      if (!album.isNullOrBlank()) add("$cleanedTitle $cleanedArtist $album")
    }

    val candidates = searchBestCandidates(queries, title, artist, duration).take(5)
    if (candidates.isEmpty()) {
      Timber.w("No tracks found for any query")
      return Result.failure(IllegalStateException("No tracks found on Paxsenix"))
    }

    val lyrics =
      raceCandidatesForLyrics(candidates)
        ?: run {
          Timber.w("No lyrics content from Paxsenix for matched tracks")
          return Result.failure(IllegalStateException("No lyrics available from Paxsenix"))
        }

    return Result.success(lyrics)
  }

  suspend fun getAllLyrics(
    title: String,
    artist: String,
    duration: Int,
    album: String? = null,
    callback: (String) -> Unit,
  ) {
    val (cleanedTitle, cleanedArtist) = MetadataCleaner.clean(title, artist).toSearchQuery()
    val queries = listOf("$cleanedTitle $cleanedArtist", cleanedTitle)
    val candidates = searchBestCandidates(queries, title, artist, duration).take(3)
    if (candidates.isEmpty()) return

    raceCandidatesForLyrics(candidates)?.let(callback)
  }

  private suspend fun searchBestCandidates(
    queries: List<String>,
    title: String,
    artist: String,
    duration: Int,
  ): List<Pair<SearchResult, Double>> {
    for (query in queries) {
      val results = search(query)
      if (results.isEmpty()) continue
      val scored = scoreAndFilterResults(results, title, artist, duration)
      if (scored.isNotEmpty()) return scored
    }
    return emptyList()
  }

  /**
   * Races candidate tracks in parallel and returns as soon as any track yields word-timed lyrics;
   * falls back to the first non-empty line-synced or plain lyrics if none have word timings.
   */
  private suspend fun raceCandidatesForLyrics(
    candidates: List<Pair<SearchResult, Double>>
  ): String? {
    val scope = CoroutineScope(Dispatchers.IO)
    val jobs = candidates.map { (result, score) ->
      scope.async {
        Timber.d("Fetching (parallel): ${result.displayName} (ID: ${result.id}, score: $score)")
        runCatching { fetchLyricsForTrackWithType(result.id) }.getOrDefault("" to false)
      }
    }

    var plainFallback: String? = null
    try {
      val remaining = jobs.toMutableList()
      while (remaining.isNotEmpty()) {
        val (lrc, hasWordTimings) =
          select { remaining.forEach { deferred -> deferred.onAwait { it } } }
        remaining.removeAll { it.isCompleted }
        if (lrc.isEmpty()) continue
        if (hasWordTimings) return lrc
        if (plainFallback == null) plainFallback = lrc
      }
    } finally {
      scope.cancel()
    }

    return plainFallback?.also { Timber.d("Using Paxsenix lyrics without word-level sync") }
  }

  private fun scoreAndFilterResults(
    results: List<SearchResult>,
    title: String,
    artist: String,
    duration: Int,
  ): List<Pair<SearchResult, Double>> {
    val durationMs = duration * 1000
    val (queryTitle, queryArtist) = MetadataCleaner.clean(title, artist).toSearchQuery()
    val cleanedTitle = queryTitle.replace(CLEANUP_PARENS_REGEX, "").lowercase().trim()
    val cleanedArtist = queryArtist.lowercase()
    val targetIsMixed = title.contains("mixed", ignoreCase = true)
    val targetIsRemix = title.contains("remix", ignoreCase = true)
    val artistWords = cleanedArtist.split(WHITESPACE_REGEX).filter { it.length > 2 }

    return results
      .map { result ->
        var score = 0.0

        result.duration?.let { d ->
          val diff = abs(d - durationMs)
          score +=
            when {
              diff <= 2_000 -> 100.0
              diff <= 5_000 -> 50.0
              diff <= 10_000 -> 10.0
              else -> -50.0
            }
        }

        val resultTitleCleaned =
          result.displayName.replace(CLEANUP_PARENS_REGEX, "").lowercase().trim()
        score +=
          when {
            resultTitleCleaned == cleanedTitle -> 80.0
            resultTitleCleaned.contains(cleanedTitle) ||
              cleanedTitle.contains(resultTitleCleaned) -> 40.0
            else -> 0.0
          }

        if (result.displayName.contains("mixed", ignoreCase = true) && !targetIsMixed) score -= 60.0
        if (result.displayName.contains("remix", ignoreCase = true) && !targetIsRemix) score -= 40.0

        val resultArtistLower = result.displayArtist.lowercase()
        score +=
          when {
            resultArtistLower.contains(cleanedArtist) -> 50.0
            artistWords.any { resultArtistLower.contains(it) } -> 25.0
            else -> 0.0
          }

        result to score
      }
      .filter { it.second > 0 }
      .sortedByDescending { it.second }
      .take(10)
  }

  private suspend fun fetchLyricsForTrackWithType(id: String): Pair<String, Boolean> {
    val lrc = fetchLyricsForTrack(id).getOrNull() ?: return "" to false
    return lrc to (lrc.contains("<") && lrc.contains(">"))
  }

  private suspend fun fetchLyricsForTrack(id: String): Result<String> = runCatching {
    Timber.d("Fetching lyrics for track ID: $id")
    val response =
      httpClient.get("/apple-music/lyrics") { parameter("id", id) }.body<LyricsResponse>()

    Timber.d("Lyrics response: type=${response.type}")

    response.ttmlContent
      ?.takeIf { it.isNotBlank() }
      ?.let(::convertTTMLToAppFormat)
      ?.takeIf { it.isNotEmpty() }
      ?.let {
        Timber.d("Generated LRC from ttmlContent using TTMLParser")
        return@runCatching it
      }

    response.elrcMultiPerson
      ?.takeIf { it.isNotBlank() }
      ?.let {
        Timber.d("Using elrcMultiPerson as fallback")
        return@runCatching it
      }

    response.elrc
      ?.takeIf { it.isNotBlank() }
      ?.let {
        Timber.d("Using elrc as fallback")
        return@runCatching it
      }

    response.plain
      ?.takeIf { it.isNotBlank() }
      ?.let {
        Timber.d("Using plain lyrics field")
        return@runCatching it
      }

    if (response.content.isEmpty()) throw IllegalStateException("No lyrics found")

    val hasWordLevel = response.type == "Syllable"
    Timber.d("Using content array as source, hasWordLevel=$hasWordLevel")

    if (!hasWordLevel) {
      return@runCatching response.content
        .map { line -> line.text.joinToString(" ") { it.text } }
        .filter { it.isNotBlank() }
        .joinToString("\n")
    }

    formatSyllableContent(response.content)
  }

  private fun formatSyllableContent(content: List<LyricsContent>): String = buildString {
    content.forEach { line ->
      val lineText = line.text.joinToString(" ") { it.text }
      if (lineText.isBlank()) return@forEach

      val timeMs = line.timestamp
      val minutes = timeMs / 1000 / 60
      val seconds = (timeMs / 1000) % 60
      val centiseconds = (timeMs % 1000) / 10
      val agent =
        when {
          line.background -> "{bg}"
          line.oppositeTurn -> "{agent:v2}"
          else -> "{agent:v1}"
        }

      appendLine(
        String.format(
          Locale.US,
          "[%02d:%02d.%02d]%s%s",
          minutes,
          seconds,
          centiseconds,
          agent,
          lineText,
        )
      )
      if (line.text.isNotEmpty()) {
        val wordsData =
          line.text.joinToString("|") { word ->
            "${word.text}:${word.timestamp.toDouble() / 1000}:${word.endtime.toDouble() / 1000}"
          }
        if (wordsData.isNotEmpty()) appendLine("<$wordsData>")
      }
    }
  }

  private fun convertTTMLToAppFormat(ttml: String): String =
    try {
      TTMLParser.toLRC(TTMLParser.parseTTML(ttml))
    } catch (e: Exception) {
      Timber.e(e, "TTML conversion failed: ${e.message}")
      ""
    }
}
