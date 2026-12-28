package vex.sonance.app.utils.lastfm

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import timber.log.Timber
import vex.sonance.app.BuildConfig

data class SimilarTrack(
  val name: String,
  val artist: String,
  val match: Double? = null,
)

data class SimilarArtist(
  val name: String,
  val match: Double? = null,
)

data class Tag(
  val name: String,
  val count: Int = 0,
)

interface LastFmTasteApi {
  suspend fun getSimilarTracks(artist: String, track: String): Result<List<SimilarTrack>>

  suspend fun getSimilarArtists(artist: String): Result<List<SimilarArtist>>

  suspend fun getTopTags(artist: String): Result<List<Tag>>

  suspend fun getUserTopArtists(user: String, limit: Int = 30): Result<List<String>>

  suspend fun getUserTopTracks(user: String, limit: Int = 50): Result<List<SimilarTrack>>

  suspend fun getUserTopTags(user: String, limit: Int = 15): Result<List<Tag>>
}

/** Last.fm REST client for track/artist similarity, tags, and user taste queries. */
@Singleton
open class RealLastFmTasteApi @Inject constructor() : LastFmTasteApi {

  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
  }

  protected open fun getHttpClient(): HttpClient = LastFM.getKtorClient()

  protected open fun getApiKey(): String = LastFM.getApiKey().ifBlank { BuildConfig.LASTFM_API_KEY }

  private suspend fun fetchLastFmRoot(
    method: String,
    vararg params: Pair<String, String>,
  ): JsonObject? {
    val apiKey = getApiKey()
    if (apiKey.isBlank()) return null

    val response =
      getHttpClient().get {
        parameter("method", method)
        params.forEach { (key, value) -> parameter(key, value) }
        parameter("api_key", apiKey)
        parameter("format", "json")
      }
    val root = json.parseToJsonElement(response.bodyAsText()).jsonObject
    return if (root.containsKey("error")) null else root
  }

  private fun asObjectList(element: JsonElement?): List<JsonObject> =
    when (element) {
      is JsonArray -> element.filterIsInstance<JsonObject>()
      is JsonObject -> listOf(element)
      else -> emptyList()
    }

  private fun JsonObject.parseTrackArtist(): String? =
    when (val artistElement = this["artist"]) {
      is JsonObject -> artistElement["name"]?.jsonPrimitive?.content
      else -> artistElement?.jsonPrimitive?.content
    }

  private fun JsonObject.parseMatchScore(): Double? =
    this["match"]?.jsonPrimitive?.doubleOrNull
      ?: this["match"]?.jsonPrimitive?.content?.toDoubleOrNull()

  private fun parseTagList(root: JsonObject): List<Tag> =
    asObjectList(root["toptags"]?.jsonObject?.get("tag")).mapNotNull { item ->
      val name = item["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
      val count =
        item["count"]?.jsonPrimitive?.intOrNull
          ?: item["count"]?.jsonPrimitive?.content?.toIntOrNull()
          ?: 0
      Tag(name = name, count = count)
    }

  override suspend fun getSimilarTracks(artist: String, track: String): Result<List<SimilarTrack>> =
    runCatching {
      if (artist.isBlank() || track.isBlank()) return@runCatching emptyList()
      val root =
        fetchLastFmRoot("track.getsimilar", "artist" to artist, "track" to track, "limit" to "30")
          ?: return@runCatching emptyList()

      asObjectList(root["similartracks"]?.jsonObject?.get("track")).mapNotNull { item ->
        val name = item["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
        val artistName = item.parseTrackArtist() ?: return@mapNotNull null
        SimilarTrack(name = name, artist = artistName, match = item.parseMatchScore())
      }
    }
    .onFailure { Timber.d(it, "Failed to get similar tracks for $artist - $track") }

  override suspend fun getSimilarArtists(artist: String): Result<List<SimilarArtist>> =
    runCatching {
      if (artist.isBlank()) return@runCatching emptyList()
      val root =
        fetchLastFmRoot("artist.getsimilar", "artist" to artist, "limit" to "20")
          ?: return@runCatching emptyList()

      asObjectList(root["similarartists"]?.jsonObject?.get("artist")).mapNotNull { item ->
        val name = item["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
        SimilarArtist(name = name, match = item.parseMatchScore())
      }
    }
    .onFailure { Timber.d(it, "Failed to get similar artists for $artist") }

  override suspend fun getTopTags(artist: String): Result<List<Tag>> = runCatching {
    if (artist.isBlank()) return@runCatching emptyList()
    val root =
      fetchLastFmRoot("artist.gettoptags", "artist" to artist) ?: return@runCatching emptyList()
    parseTagList(root)
  }
    .onFailure { Timber.d(it, "Failed to get top tags for $artist") }

  override suspend fun getUserTopArtists(user: String, limit: Int): Result<List<String>> =
    runCatching {
      if (user.isBlank()) return@runCatching emptyList()
      val root =
        fetchLastFmRoot(
          "user.gettopartists",
          "user" to user,
          "period" to "overall",
          "limit" to limit.toString(),
        ) ?: return@runCatching emptyList()

      asObjectList(root["topartists"]?.jsonObject?.get("artist")).mapNotNull { item ->
        item["name"]?.jsonPrimitive?.content
      }
    }
    .onFailure { Timber.d(it, "Failed to get user top artists for $user") }

  override suspend fun getUserTopTracks(user: String, limit: Int): Result<List<SimilarTrack>> =
    runCatching {
      if (user.isBlank()) return@runCatching emptyList()
      val root =
        fetchLastFmRoot(
          "user.gettoptracks",
          "user" to user,
          "period" to "overall",
          "limit" to limit.toString(),
        ) ?: return@runCatching emptyList()

      asObjectList(root["toptracks"]?.jsonObject?.get("track")).mapNotNull { item ->
        val name = item["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
        val artistName = item.parseTrackArtist() ?: return@mapNotNull null
        SimilarTrack(name = name, artist = artistName)
      }
    }
    .onFailure { Timber.d(it, "Failed to get user top tracks for $user") }

  override suspend fun getUserTopTags(user: String, limit: Int): Result<List<Tag>> = runCatching {
    if (user.isBlank()) return@runCatching emptyList()
    val root =
      fetchLastFmRoot("user.gettoptags", "user" to user, "limit" to limit.toString())
        ?: return@runCatching emptyList()
    parseTagList(root)
  }
    .onFailure { Timber.d(it, "Failed to get user top tags for $user") }
}
