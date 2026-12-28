package vex.sonance.lrclib

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.serialization.kotlinx.json.json
import kotlin.math.abs
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.json.Json
import vex.sonance.lrclib.models.Track
import vex.sonance.lrclib.models.bestMatchingFor
import vex.sonance.lrclib.models.bestMatchingForRelaxed
import vex.sonance.lrclib.models.levenshteinDistance
import vex.sonance.metadata.cleaner.MetadataCleaner

/** Client for searching and retrieving synced/plain lyrics from LRCLIB. */
object LrcLib {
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

      defaultRequest { url("https://lrclib.net") }

      expectSuccess = true
    }
  }

  private suspend fun queryLyricsWithParams(
    trackName: String? = null,
    artistName: String? = null,
    albumName: String? = null,
    query: String? = null,
  ): List<Track> = runCatching {
    client
      .get("/api/search") {
        if (query != null) parameter("q", query)
        if (trackName != null) parameter("track_name", trackName)
        if (artistName != null) parameter("artist_name", artistName)
        if (albumName != null) parameter("album_name", albumName)
      }
      .body<List<Track>>()
      .filter { it.syncedLyrics != null || it.plainLyrics != null }
  }
    .getOrDefault(emptyList())

  private suspend fun queryLyrics(
    artist: String,
    title: String,
    album: String? = null,
  ): List<Track> {
    val cleaned = MetadataCleaner.clean(title, artist)
    val (cleanedTitle, cleanedArtist) = cleaned.toSearchQuery()
    val primaryArtist = cleaned.primaryArtist

    val attempts = buildList {
      add(
        suspend {
          queryLyricsWithParams(
            trackName = cleanedTitle,
            artistName = primaryArtist,
            albumName = album,
          )
        }
      )
      if (primaryArtist != cleanedArtist) {
        add(
          suspend {
            queryLyricsWithParams(
              trackName = cleanedTitle,
              artistName = cleanedArtist,
              albumName = album,
            )
          }
        )
      }
      add(suspend { queryLyricsWithParams(trackName = cleanedTitle) })
      add(suspend { queryLyricsWithParams(query = "$cleanedArtist $cleanedTitle") })
      add(suspend { queryLyricsWithParams(query = cleanedTitle) })
      if (cleanedTitle != title.trim()) {
        add(suspend { queryLyricsWithParams(trackName = title.trim(), artistName = artist.trim()) })
      }
    }

    for (attempt in attempts) {
      val results = attempt()
      if (results.isNotEmpty()) return results
    }
    return emptyList()
  }

  suspend fun getLyrics(
    title: String,
    artist: String,
    duration: Int,
    album: String? = null,
  ): Result<String> = runCatching {
    val (cleanedTitle, cleanedArtist) = MetadataCleaner.clean(title, artist).toSearchQuery()
    val tracks = queryLyrics(artist, title, album)

    val matched =
      if (duration == -1) {
        tracks.bestMatchingFor(duration, cleanedTitle, cleanedArtist)
      } else {
        tracks.bestMatchingForRelaxed(duration)
      }

    val lyricsText = matched?.let { it.syncedLyrics ?: it.plainLyrics }
    lyricsText?.let(LrcLib::Lyrics)?.text ?: throw IllegalStateException("Lyrics unavailable")
  }

  suspend fun getAllLyrics(
    title: String,
    artist: String,
    duration: Int,
    album: String? = null,
    callback: (String) -> Unit,
  ) {
    val (cleanedTitle, cleanedArtist) = MetadataCleaner.clean(title, artist).toSearchQuery()
    val tracks = queryLyrics(artist, title, album)

    val sortedTracks =
      if (duration == -1) {
        tracks.sortedByDescending { track ->
          val titleSimilarity = calculateStringSimilarity(cleanedTitle, track.trackName)
          val artistSimilarity = calculateStringSimilarity(cleanedArtist, track.artistName)
          (if (track.syncedLyrics != null) 1.0 else 0.0) +
            (titleSimilarity + artistSimilarity) / 2.0
        }
      } else {
        tracks.sortedBy { abs(it.duration.toInt() - duration) }
      }

    var count = 0
    var plainCount = 0
    for (track in sortedTracks) {
      currentCoroutineContext().ensureActive()
      if (count > 4) break

      if (track.syncedLyrics != null && duration == -1) {
        count++
        callback(track.syncedLyrics)
        continue
      }

      if (abs(track.duration.toInt() - duration) > 5) continue

      track.syncedLyrics?.let {
        count++
        callback(it)
      }
      if (track.plainLyrics != null && plainCount == 0) {
        count++
        plainCount++
        callback(track.plainLyrics)
      }
    }
  }

  private fun calculateStringSimilarity(str1: String, str2: String): Double {
    val s1 = str1.trim().lowercase()
    val s2 = str2.trim().lowercase()

    if (s1 == s2) return 1.0
    if (s1.isEmpty() || s2.isEmpty()) return 0.0
    if (s1.contains(s2) || s2.contains(s1)) return 0.8

    val maxLength = maxOf(s1.length, s2.length)
    return 1.0 - (levenshteinDistance(s1, s2).toDouble() / maxLength)
  }

  suspend fun lyrics(
    artist: String,
    title: String,
  ): Result<List<Track>> = runCatching { queryLyrics(artist = artist, title = title, album = null) }

  @JvmInline
  value class Lyrics(val text: String) {
    val sentences: Map<Long, String>?
      get() = runCatching {
        buildMap {
          put(0L, "")
          text
            .trim()
            .lines()
            .filter { it.length >= 10 }
            .forEach { line ->
              put(
                line[8].digitToInt() * 10L +
                  line[7].digitToInt() * 100 +
                  line[5].digitToInt() * 1000 +
                  line[4].digitToInt() * 10000 +
                  line[2].digitToInt() * 60 * 1000 +
                  line[1].digitToInt() * 600 * 1000,
                line.substring(10),
              )
            }
        }
      }
        .getOrNull()
  }
}
