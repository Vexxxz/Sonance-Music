package vex.sonance.kugou

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.compression.ContentEncoding
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.ContentType
import io.ktor.http.encodeURLParameter
import io.ktor.serialization.kotlinx.json.json
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.math.abs
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import vex.sonance.kugou.models.DownloadLyricsResponse
import vex.sonance.kugou.models.Keyword
import vex.sonance.kugou.models.SearchLyricsResponse
import vex.sonance.kugou.models.SearchSongResponse

@OptIn(ExperimentalSerializationApi::class, ExperimentalEncodingApi::class)
private val client = HttpClient {
  expectSuccess = true

  install(ContentNegotiation) {
    val json = Json {
      ignoreUnknownKeys = true
      explicitNulls = false
      encodeDefaults = true
    }
    json(json)
    json(json, ContentType.Text.Html)
    json(json, ContentType.Text.Plain)
  }

  install(ContentEncoding) {
    gzip()
    deflate()
  }
}

private const val PAGE_SIZE = 8
private const val HEAD_CUT_LIMIT = 30

/** KuGou lyrics client adapted from ViMusic. */
@OptIn(ExperimentalEncodingApi::class)
object KuGou {
  var useTraditionalChinese: Boolean = false

  @Suppress("RegExpRedundantEscape")
  private val ACCEPTED_REGEX = "\\[(\\d\\d):(\\d\\d)\\.(\\d{2,3})\\].*".toRegex()
  private val BANNED_REGEX = ".+].+[:：].+".toRegex()
  private const val DURATION_TOLERANCE = 8

  suspend fun getLyrics(
    title: String,
    artist: String,
    duration: Int,
    album: String? = null,
  ): Result<String> = runCatching {
    val keyword = generateKeyword(title, artist, album)
    val candidate =
      getLyricsCandidate(keyword, duration) ?: throw IllegalStateException("No lyrics candidate")
    fetchNormalizedLyrics(candidate)
  }

  suspend fun getAllPossibleLyricsOptions(
    title: String,
    artist: String,
    duration: Int,
    album: String? = null,
    callback: (String) -> Unit,
  ) {
    val keyword = generateKeyword(title, artist, album)
    searchSongs(keyword).data.info.forEach { song ->
      if (durationMatches(song.duration, duration)) {
        searchLyricsByHash(song.hash).candidates.firstOrNull()?.let { candidate ->
          callback(fetchNormalizedLyrics(candidate))
        }
      }
    }
    searchLyricsByKeyword(keyword, duration).candidates.forEach { candidate ->
      callback(fetchNormalizedLyrics(candidate))
    }
  }

  suspend fun getLyricsCandidate(keyword: Keyword, duration: Int): SearchLyricsResponse.Candidate? {
    searchSongs(keyword).data.info.forEach { song ->
      if (durationMatches(song.duration, duration)) {
        val candidate = searchLyricsByHash(song.hash).candidates.firstOrNull()
        if (candidate != null) return candidate
      }
    }
    return searchLyricsByKeyword(keyword, duration).candidates.firstOrNull()
  }

  suspend fun searchSongs(keyword: Keyword): SearchSongResponse =
    client
      .get("https://mobileservice.kugou.com/api/v3/search/song") {
        parameter("version", 9108)
        parameter("plat", 0)
        parameter("pagesize", PAGE_SIZE)
        parameter("showtype", 0)
        url.encodedParameters.append(
          "keyword",
          keyword.toSearchQuery().encodeURLParameter(spaceToPlus = false),
        )
      }
      .body()

  private suspend fun fetchNormalizedLyrics(candidate: SearchLyricsResponse.Candidate): String =
    Base64.Default.decode(downloadLyrics(candidate.id, candidate.accesskey).content)
      .decodeToString()
      .normalize()

  private fun durationMatches(songDuration: Int, targetDuration: Int): Boolean =
    targetDuration == -1 || abs(songDuration - targetDuration) <= DURATION_TOLERANCE

  private suspend fun searchLyricsByKeyword(keyword: Keyword, duration: Int): SearchLyricsResponse =
    client
      .get("https://lyrics.kugou.com/search") {
        parameter("ver", 1)
        parameter("man", "yes")
        parameter("client", "pc")
        parameter("duration", duration.takeIf { it != -1 }?.times(1000))
        url.encodedParameters.append(
          "keyword",
          keyword.toSearchQuery().encodeURLParameter(spaceToPlus = false),
        )
      }
      .body()

  private suspend fun searchLyricsByHash(hash: String): SearchLyricsResponse =
    client
      .get("https://lyrics.kugou.com/search") {
        parameter("ver", 1)
        parameter("man", "yes")
        parameter("client", "pc")
        parameter("hash", hash)
      }
      .body()

  private suspend fun downloadLyrics(id: Long, accessKey: String): DownloadLyricsResponse =
    client
      .get("https://lyrics.kugou.com/download") {
        parameter("fmt", "lrc")
        parameter("charset", "utf8")
        parameter("client", "pc")
        parameter("ver", 1)
        parameter("id", id)
        parameter("accesskey", accessKey)
      }
      .body()

  private fun Keyword.toSearchQuery(): String = buildString {
    append(title)
    append(" - ")
    append(artist)
    if (!album.isNullOrBlank()) {
      append(" ")
      append(album)
    }
  }

  private fun normalizeTitle(title: String): String =
    title
      .replace("\\(.*\\)".toRegex(), "")
      .replace("（.*）".toRegex(), "")
      .replace("「.*」".toRegex(), "")
      .replace("『.*』".toRegex(), "")
      .replace("<.*>".toRegex(), "")
      .replace("《.*》".toRegex(), "")
      .replace("〈.*〉".toRegex(), "")
      .replace("＜.*＞".toRegex(), "")

  private fun normalizeArtist(artist: String): String =
    artist
      .replace(", ", "、")
      .replace(" & ", "、")
      .replace(".", "")
      .replace("和", "、")
      .replace("\\(.*\\)".toRegex(), "")
      .replace("（.*）".toRegex(), "")

  fun generateKeyword(title: String, artist: String, album: String? = null) =
    Keyword(normalizeTitle(title), normalizeArtist(artist), album)

  private fun String.normalize(): String {
    val validLines = lines().filter { it.matches(ACCEPTED_REGEX) }
    var headCutLine = 0
    for (i in minOf(HEAD_CUT_LIMIT, validLines.lastIndex) downTo 0) {
      if (validLines[i].matches(BANNED_REGEX)) {
        headCutLine = i + 1
        break
      }
    }
    val afterHeadTrim = validLines.drop(headCutLine)

    var tailCutLine = 0
    for (i in minOf(validLines.size - HEAD_CUT_LIMIT, validLines.lastIndex) downTo 0) {
      if (validLines[validLines.lastIndex - i].matches(BANNED_REGEX)) {
        tailCutLine = i + 1
        break
      }
    }
    return afterHeadTrim.dropLast(tailCutLine).joinToString("\n")
  }
}
