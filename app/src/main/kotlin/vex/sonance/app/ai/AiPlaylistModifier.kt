package vex.sonance.app.ai

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import vex.sonance.app.db.InternalDatabase
import vex.sonance.app.db.entities.PlaylistSong

object AiPlaylistModifier {

  suspend fun modifyPlaylist(
    context: Context,
    playlistId: String,
    currentSongs: List<PlaylistSong>,
    userPrompt: String,
    onLog: suspend (String) -> Unit,
  ) =
    withContext(Dispatchers.IO) {
      val database = InternalDatabase.newInstance(context)
      onLog("Connecting to AI Provider...")

      val currentPlaylistJson =
        JSONArray()
          .apply {
            currentSongs.forEach { playlistSong ->
              put(
                JSONObject().apply {
                  put("id", playlistSong.map.id)
                  put("title", playlistSong.song.song.title)
                  put("artist", playlistSong.song.artists.joinToString { it.name })
                }
              )
            }
          }
          .toString()

      val systemPrompt =
        """
        You are a highly accurate and strict music historian. The user wants to modify an existing playlist based on a specific prompt.
        The user will provide an INSTRUCTION.
        The CURRENT playlist is:
        $currentPlaylistJson

        You must output ONLY a valid JSON object containing exactly two arrays: "remove_ids" (list of internal IDs to remove) and "additions" (list of objects with "title" and "artist").

        CRITICAL RULES:
        1. YOU MUST VERIFY THE RELEASE YEAR, MOVIE, AND ARTIST/ACTOR for EVERY SINGLE TRACK you add or remove.
        2. For removals, ONLY include the "id" from the CURRENT playlist that match the user's removal instruction.
        3. For additions, ONLY include songs that match the user's addition instruction.
        4. You MUST output ONLY raw JSON. Do NOT include any markdown formatting (like ```json), explanations, or conversational text.

        Example format:
        {
          "remove_ids": [123, 456],
          "additions": [
            {"title": "Song Name", "artist": "Artist Name"}
          ]
        }
        """
          .trimIndent()

      val cleanJsonStr =
        AiCompletionClient.requestJsonCompletion(
          context = context,
          systemPrompt = systemPrompt,
          userPrompt = userPrompt,
          emptyFallback = "{}",
          puterFallback = "{}",
          onLog = onLog,
        ) ?: return@withContext

      onLog("Parsing AI response...")
      val parsedJson = runCatching {
        JSONObject(cleanJsonStr)
      }
        .getOrElse {
          onLog("Failed to parse AI output.")
          return@withContext
        }

      val removeIdsArray = parsedJson.optJSONArray("remove_ids")
      val additionsArray = parsedJson.optJSONArray("additions")

      val totalToRemove = removeIdsArray?.length() ?: 0
      if (totalToRemove > 0) {
        onLog("Removing $totalToRemove songs...")
        val mapById = currentSongs.associate { it.map.id to it.map }
        for (i in 0 until totalToRemove) {
          val idToRemove = removeIdsArray?.optInt(i, -1) ?: -1
          mapById[idToRemove]?.let { database.delete(it) }
        }
      }

      val totalToAdd = additionsArray?.length() ?: 0
      if (totalToAdd > 0 && additionsArray != null) {
        onLog("Searching for $totalToAdd new songs on InnerTube...")
        val resolvedSongs = AiCompletionClient.resolveCatalogTracks(additionsArray, onLog)
        if (resolvedSongs.isNotEmpty()) {
          onLog("Adding ${resolvedSongs.size} songs to playlist...")
          val maxPosition = currentSongs.maxOfOrNull { it.map.position } ?: -1
          AiCompletionClient.persistSongsToPlaylist(
            database = database,
            playlistId = playlistId,
            songs = resolvedSongs,
            startPosition = maxPosition + 1,
            upsertSongs = true,
          )
        } else {
          onLog("Failed to find any of the suggested additions.")
        }
      }

      if (totalToRemove == 0 && totalToAdd == 0) {
        onLog("No modifications requested by AI.")
      } else {
        onLog("Done! Playlist modified.")
      }
    }
}
