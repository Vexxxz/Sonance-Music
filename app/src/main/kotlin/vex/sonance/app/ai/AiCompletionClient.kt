package vex.sonance.app.ai

import android.content.Context
import java.util.concurrent.TimeUnit
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import vex.sonance.app.api.OpenRouterService
import vex.sonance.app.constants.AiProviderKey
import vex.sonance.app.constants.OpenRouterApiKey
import vex.sonance.app.constants.OpenRouterBaseUrlKey
import vex.sonance.app.constants.OpenRouterModelKey
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.PlaylistSongMap
import vex.sonance.app.db.entities.SongEntity
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.SongItem

/**
 * Shared AI chat-completion transport and InnerTube track resolution helper for Sonance AI
 * features.
 */
internal object AiCompletionClient {

  private const val DEFAULT_BASE_URL = "https://openrouter.ai/api/v1/chat/completions"
  private const val DEFAULT_MODEL = "openrouter/free"

  private val httpClient =
    OkHttpClient.Builder()
      .connectTimeout(30, TimeUnit.SECONDS)
      .readTimeout(90, TimeUnit.SECONDS)
      .writeTimeout(30, TimeUnit.SECONDS)
      .build()

  suspend fun requestJsonCompletion(
    context: Context,
    systemPrompt: String?,
    userPrompt: String,
    emptyFallback: String,
    puterFallback: String,
    onLog: (suspend (String) -> Unit)? = null,
  ): String? {
    val aiProvider = context.dataStore.get(AiProviderKey, "OpenRouter")
    if (aiProvider == "Puter") {
      onLog?.invoke("Puter is not implemented yet. Using dummy data.")
      return puterFallback
    }

    val apiKey = context.dataStore.get(OpenRouterApiKey, "")
    if (apiKey.isEmpty()) {
      onLog?.invoke("API Key is missing. Please set it in Settings.")
      return null
    }

    val baseUrl = context.dataStore.get(OpenRouterBaseUrlKey, DEFAULT_BASE_URL)
    if (!OpenRouterService.isUrlSafe(baseUrl)) {
      onLog?.invoke("Restricted or unsafe AI endpoint destination.")
      return null
    }

    val model = context.dataStore.get(OpenRouterModelKey, DEFAULT_MODEL)
    val messages =
      JSONArray().apply {
        if (!systemPrompt.isNullOrBlank()) {
          put(
            JSONObject().apply {
              put("role", "system")
              put("content", systemPrompt)
            }
          )
        }
        put(
          JSONObject().apply {
            put("role", "user")
            put("content", userPrompt)
          }
        )
      }

    val payload =
      JSONObject()
        .apply {
          put("model", model)
          put("messages", messages)
        }
        .toString()
        .toRequestBody("application/json".toMediaType())

    val request =
      Request.Builder()
        .url(baseUrl)
        .addHeader("Authorization", "Bearer $apiKey")
        .post(payload)
        .build()

    return try {
      httpClient.newCall(request).execute().use { response ->
        if (!response.isSuccessful) {
          onLog?.invoke("AI Request failed: ${response.code}")
          return null
        }
        val bodyText = response.body.string()
        val choices = JSONObject(bodyText).optJSONArray("choices") ?: return null
        val content = choices.optJSONObject(0)?.optJSONObject("message")?.optString("content")
        stripMarkdownFences(content ?: emptyFallback)
      }
    } catch (e: Exception) {
      onLog?.invoke("Network error: ${e.message}")
      null
    }
  }

  fun stripMarkdownFences(raw: String): String =
    raw.replace("```json", "").replace("```", "").trim()

  suspend fun resolveCatalogTracks(
    entries: JSONArray,
    onLog: (suspend (String) -> Unit)? = null,
  ): List<SongItem> {
    val total = entries.length()
    val resolved = ArrayList<SongItem>(total)
    for (index in 0 until total) {
      val item = entries.optJSONObject(index) ?: continue
      val title = item.optString("title")
      val artist = item.optString("artist")
      if (title.isEmpty()) continue
      onLog?.invoke("Searching [${index + 1}/$total]: $title - $artist")
      val result = YouTube.search("$title $artist", YouTube.SearchFilter.FILTER_SONG).getOrNull()
      val topMatch = result?.items?.firstOrNull() as? SongItem
      if (topMatch != null) {
        resolved.add(topMatch)
      }
    }
    return resolved
  }

  fun persistSongsToPlaylist(
    database: MusicDatabase,
    playlistId: String,
    songs: List<SongItem>,
    startPosition: Int = 0,
    upsertSongs: Boolean = false,
  ) {
    songs.forEachIndexed { index, songItem ->
      val entity =
        SongEntity(
          id = songItem.id,
          title = songItem.title,
          duration = songItem.duration ?: 0,
          thumbnailUrl = songItem.thumbnail,
        )
      if (upsertSongs) {
        database.upsert(entity)
      } else {
        database.insert(entity)
      }
      database.insert(
        PlaylistSongMap(
          playlistId = playlistId,
          songId = songItem.id,
          position = startPosition + index,
        )
      )
    }
  }
}
