package vex.sonance.app.ai

import android.content.Context
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import vex.sonance.app.ai.weather.WeatherInfo
import vex.sonance.app.ai.weather.toSnapshotString
import vex.sonance.app.db.InternalDatabase
import vex.sonance.app.db.entities.PlaylistEntity

object AiPlaylistGenerator {

  suspend fun generatePlaylist(
    context: Context,
    userPrompt: String,
    numberOfSongs: Int = 15,
    weatherInfo: WeatherInfo? = null,
    onLog: suspend (String) -> Unit,
  ): String? =
    withContext(Dispatchers.IO) {
      val database = InternalDatabase.newInstance(context)
      onLog("Connecting to AI Provider...")

      val systemPrompt = buildSystemPrompt(numberOfSongs, weatherInfo)
      val fullUserPrompt = buildUserPrompt(userPrompt, numberOfSongs, weatherInfo)

      val cleanJsonStr =
        AiCompletionClient.requestJsonCompletion(
          context = context,
          systemPrompt = systemPrompt,
          userPrompt = fullUserPrompt,
          emptyFallback = "{}",
          puterFallback = "{}",
          onLog = onLog,
        ) ?: return@withContext null

      onLog("Parsing AI response...")
      val parsedJson = runCatching {
        JSONObject(cleanJsonStr)
      }
        .getOrElse {
          onLog("Failed to parse AI output.")
          return@withContext null
        }

      val playlistName = parsedJson.optString("name", "AI Playlist")
      val songsArray = parsedJson.optJSONArray("songs") ?: return@withContext null
      onLog("Found ${songsArray.length()} songs. Searching InnerTube...")

      val resolvedSongs = AiCompletionClient.resolveCatalogTracks(songsArray, onLog)
      if (resolvedSongs.isEmpty()) {
        onLog("Failed to find any of the suggested songs.")
        return@withContext null
      }

      onLog("Creating playlist...")
      val playlistEntity =
        PlaylistEntity(
          name = playlistName,
          radioEndpointParams = weatherInfo?.toSnapshotString(),
          bookmarkedAt = LocalDateTime.now(),
          isLocal = true,
          isEditable = true,
        )
      database.insert(playlistEntity)

      AiCompletionClient.persistSongsToPlaylist(
        database = database,
        playlistId = playlistEntity.id,
        songs = resolvedSongs,
      )

      AiLogger.log(context, "Prompt Playlist", "Generated playlist with AI: $playlistName")
      onLog("Done!")
      playlistEntity.id
    }

  private fun buildSystemPrompt(numberOfSongs: Int, weatherInfo: WeatherInfo?): String {
    val weatherDirective =
      if (weatherInfo != null) {
        """
        METEOROLOGICAL ATMOSPHERIC DIRECTIVE:
        Current Weather: ${weatherInfo.condition} (${weatherInfo.weatherEmoji})
        Temperature: ${weatherInfo.temperature}°C (Feels like ${weatherInfo.feelsLike}°C)
        Humidity: ${weatherInfo.humidity}%
        Wind Speed: ${weatherInfo.windSpeed} km/h
        Time of Day: ${if (weatherInfo.isDay) "Daytime" else "Nighttime"}

        ACOUSTIC SELECTION GUIDANCE:
        Match acoustic properties (tempo, genre, instruments, energy, valence) to these meteorological conditions:
        - Rainy/Gloomy/Thunderstorm: Lofi, acoustic indie, melancholic ambient, cozy jazz, warm piano, soft folk.
        - Sunny/Bright/Clear: Upbeat pop, vibrant indie, summer anthems, energetic dance, cheerful acoustic.
        - Foggy/Cold/Snowy: Soft ambient, chill synth, warm acoustic, atmospheric instrumental.
        - Nighttime: Late night synthwave, chill beats, smooth R&B, ambient lounge, nocturnal jazz.
        """
          .trimIndent()
      } else {
        ""
      }

    return """
      You are a highly accurate music curator and historian. The user will ask for an AI playlist.
      You must output ONLY a valid JSON object with a creative playlist name and a list of exactly $numberOfSongs songs.

      $weatherDirective

      CRITICAL RULES:
      1. YOU MUST VERIFY THE RELEASE YEAR, MOVIE, AND ARTIST for EVERY SINGLE TRACK.
      2. Include songs that EXACTLY match the user's prompt and atmospheric weather directive.
      3. You MUST output ONLY raw JSON. Do NOT include markdown formatting (like ```json), explanations, or conversational text.

      Example format:
      {
        "name": "Creative Playlist Name",
        "songs": [
          {"title": "Song Name", "artist": "Artist Name"}
        ]
      }
    """
      .trimIndent()
  }

  private fun buildUserPrompt(
    userPrompt: String,
    numberOfSongs: Int,
    weatherInfo: WeatherInfo?,
  ): String = buildString {
    append("Mood: ")
    append(userPrompt.ifBlank { "Unspecified - drive solely by the weather vibe" })
    append("\n")
    if (weatherInfo != null) {
      append(
        "Weather: ${weatherInfo.condition}, ${weatherInfo.temperature}°C (Feels like ${weatherInfo.feelsLike}°C), Humidity: ${weatherInfo.humidity}%, ${if (weatherInfo.isDay) "Daytime" else "Nighttime"}\n"
      )
    }
    append("Desired playlist length: $numberOfSongs")
  }
}
