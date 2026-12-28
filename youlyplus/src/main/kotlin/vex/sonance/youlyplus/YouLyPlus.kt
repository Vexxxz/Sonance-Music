package vex.sonance.youlyplus

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.serialization.kotlinx.json.json
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.selects.select
import kotlinx.serialization.json.Json
import vex.sonance.metadata.cleaner.MetadataCleaner
import vex.sonance.youlyplus.models.LyricsItem
import vex.sonance.youlyplus.models.LyricsResponse

/**
 * YouLyPlus / LyricsPlus KPoe API client that races community-hosted backends, cools down failing
 * mirrors automatically, and falls back to cleaned metadata queries.
 */
object YouLyPlus {
  private val BASE_SERVERS =
    listOf(
      "https://lyricsplus.binimum.org",
      "https://lyricsplus.prjktla.my.id",
      "https://lyricsplus.atomix.one",
      "https://lyricsplus.prjktla.workers.dev",
      "https://lyricsplus-seven.vercel.app",
      "https://lyrics-plus-backend.vercel.app",
    )

  private const val SERVER_COOLDOWN_MS = 10L * 60L * 1000L
  private val lastWorkingServer = AtomicReference<String?>(null)
  private val serverCooldownUntilMs = ConcurrentHashMap<String, Long>()

  private val servers: List<String>
    get() {
      val now = System.currentTimeMillis()
      val active =
        BASE_SERVERS.filter { (serverCooldownUntilMs[it] ?: 0L) <= now }.ifEmpty { BASE_SERVERS }
      val preferred = lastWorkingServer.get()
      return if (preferred != null && preferred in active) {
        listOf(preferred) + active.filter { it != preferred }
      } else {
        active
      }
    }

  private val client by lazy {
    HttpClient(OkHttp) {
      install(HttpTimeout) {
        connectTimeoutMillis = 3_000
        requestTimeoutMillis = 8_000
      }
      install(ContentNegotiation) {
        json(
          Json {
            isLenient = true
            ignoreUnknownKeys = true
          }
        )
      }
      expectSuccess = true
    }
  }

  /** Races configured servers in parallel and falls back to cleaned metadata if needed. */
  suspend fun getLyrics(
    title: String,
    artist: String,
    duration: Int,
    album: String? = null,
    id: String? = null,
    isrc: String? = null,
  ): Result<String> = runCatching {
    raceServersForLrc(title, artist, duration, album, id, isrc)?.let {
      return@runCatching it
    }

    val cleaned = MetadataCleaner.clean(title, artist)
    val cleanTitle = cleaned.cleanTitle
    val cleanArtist = cleaned.primaryArtist.ifBlank { artist }
    val differsFromRaw =
      !cleanTitle.equals(title.trim(), ignoreCase = true) ||
        !cleanArtist.equals(artist.trim(), ignoreCase = true) ||
        !album.isNullOrBlank()
    if (differsFromRaw && cleanTitle.isNotBlank() && cleanArtist.isNotBlank()) {
      raceServersForLrc(
        title = cleanTitle,
        artist = cleanArtist,
        duration = duration,
        album = null,
        id = null,
        isrc = isrc,
      )?.let {
        return@runCatching it
      }
    }

    throw IllegalStateException("No lyrics found from any YouLyPlus server")
  }

  private suspend fun raceServersForLrc(
    title: String,
    artist: String,
    duration: Int,
    album: String?,
    id: String?,
    isrc: String?,
  ): String? {
    val activeServers = servers
    val scope = CoroutineScope(Dispatchers.IO)
    val jobs =
      activeServers.map { server ->
        server to scope.async { fetchFromServer(server, title, artist, duration, album, id, isrc) }
      }

    try {
      val remaining = jobs.toMutableList()
      while (remaining.isNotEmpty()) {
        val (winServer, winLyrics) =
          select {
            remaining.forEach { (srv, deferred) ->
              deferred.onAwait { response -> srv to response }
            }
          }
        remaining.removeAll { it.first == winServer }

        val lrc = winLyrics?.extractLrc()
        if (!lrc.isNullOrBlank()) {
          lastWorkingServer.set(winServer)
          serverCooldownUntilMs.remove(winServer)
          return lrc
        }
      }
      return null
    } finally {
      scope.cancel()
    }
  }

  /** Queries all servers in parallel and streams every non-blank result to [callback]. */
  suspend fun getAllLyrics(
    title: String,
    artist: String,
    duration: Int,
    album: String? = null,
    id: String? = null,
    isrc: String? = null,
    callback: (String) -> Unit,
  ) {
    val scope = CoroutineScope(Dispatchers.IO)
    val jobs = servers.map { server ->
      scope.async {
        runCatching {
          fetchFromServer(server, title, artist, duration, album, id, isrc)?.extractLrc()
        }
          .getOrNull()
      }
    }
    try {
      val remaining = jobs.toMutableList()
      while (remaining.isNotEmpty()) {
        val lrc = select { remaining.forEach { deferred -> deferred.onAwait { it } } }
        remaining.removeAll { it.isCompleted }
        if (!lrc.isNullOrBlank()) callback(lrc)
      }
    } finally {
      scope.cancel()
    }
  }

  private fun LyricsResponse.extractLrc(): String? {
    val rawSynced = syncedLyrics?.takeIf { it.isNotBlank() }
    if (rawSynced != null && RICH_WORD_TAG_REGEX.containsMatchIn(rawSynced)) {
      return rawSynced
    }
    val syllableSynced =
      lyrics
        ?.takeIf { items -> items.any { !it.syllabus.isNullOrEmpty() } }
        ?.convertToLrc()
        ?.takeIf { it.isNotBlank() }
    return syllableSynced
      ?: rawSynced
      ?: lyrics?.convertToLrc()?.takeIf { it.isNotBlank() }
      ?: plainLyrics?.takeIf { it.isNotBlank() }
  }

  private val RICH_WORD_TAG_REGEX = Regex("""<\d{1,2}:\d{2}\.\d{2,3}>""")

  private fun List<LyricsItem>.convertToLrc(): String? {
    if (isEmpty()) return null
    return joinToString("\n") { item ->
      val lineTime = item.time ?: 0L
      val isBg = item.syllabus?.any { it.isBackground == true } == true
      val lineTimestamp = formatTime(lineTime)
      val bgMarker = if (isBg) "{bg}" else ""

      val syllabus = item.syllabus
      if (syllabus.isNullOrEmpty()) {
        return@joinToString lineTimestamp + bgMarker + item.text.orEmpty()
      }

      buildString {
        append(lineTimestamp)
        append(bgMarker)
        val word = StringBuilder()
        var wordTime = 0L

        fun flushWord() {
          val wordText = word.toString().trim()
          if (wordText.isNotEmpty()) {
            append(formatTime(wordTime, isSyllable = true))
            append(wordText)
            append(' ')
          }
          word.clear()
        }

        syllabus.forEach { syl ->
          val text = syl.text.orEmpty()
          if (text.startsWith(" ")) flushWord()
          if (word.isBlank()) wordTime = syl.time ?: 0L
          word.append(text)
          if (text.endsWith(" ")) flushWord()
        }
        flushWord()
      }
        .trim()
    }
  }

  private fun formatTime(timeMs: Long, isSyllable: Boolean = false): String {
    val minutes = (timeMs / 1000) / 60
    val seconds = (timeMs / 1000) % 60
    val millis = timeMs % 1000
    val prefix = if (isSyllable) "<" else "["
    val suffix = if (isSyllable) ">" else "]"
    return String.format(Locale.US, "%s%02d:%02d.%03d%s", prefix, minutes, seconds, millis, suffix)
  }

  private suspend fun fetchFromServer(
    baseUrl: String,
    title: String,
    artist: String,
    duration: Int,
    album: String? = null,
    id: String? = null,
    isrc: String? = null,
  ): LyricsResponse? =
    try {
      val normalizedBase = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
      val result =
        client
          .get("${normalizedBase}v2/lyrics/get") {
            parameter("title", title)
            parameter("artist", artist)
            parameter("duration", duration)
            if (album != null) parameter("album", album)
            if (id != null) parameter("id", id)
            if (isrc != null) parameter("isrc", isrc)
          }
          .body<LyricsResponse>()
      serverCooldownUntilMs.remove(baseUrl)
      result
    } catch (e: CancellationException) {
      throw e
    } catch (_: Throwable) {
      serverCooldownUntilMs[baseUrl] = System.currentTimeMillis() + SERVER_COOLDOWN_MS
      null
    }
}
