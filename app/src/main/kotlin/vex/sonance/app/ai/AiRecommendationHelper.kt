package vex.sonance.app.ai

import android.content.Context
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import org.json.JSONArray
import vex.sonance.app.db.InternalDatabase
import vex.sonance.app.db.entities.PlaylistEntity
import vex.sonance.app.db.entities.Song

object AiRecommendationHelper {

  private const val PLAYLIST_NAME = "From your taste by Sonance"

  suspend fun generateRecommendations(
    context: Context,
    onLog: (suspend (String) -> Unit)? = null,
  ) =
    withContext(Dispatchers.IO) {
      val database = InternalDatabase.newInstance(context)

      onLog?.invoke("Analyzing your listening history...")
      val topSongs: List<Song> = database.topSongs(20).firstOrNull().orEmpty()
      val likedSongs: List<Song> =
        database.likedSongsByPlayTimeAsc().firstOrNull()?.take(20).orEmpty()

      if (topSongs.isEmpty() && likedSongs.isEmpty()) {
        onLog?.invoke("Not enough listening history found.")
        return@withContext
      }

      val tasteList =
        (topSongs + likedSongs)
          .distinctBy { it.song.id }
          .take(30)
          .map { songObj ->
            "${songObj.song.title} by ${songObj.artists.joinToString { it.name }}"
          }

      val prompt =
        """
        Based on the following list of songs the user likes:
        ${tasteList.joinToString("\n")}

        Please recommend 20 similar but different songs.
        CRITICAL RULES:
        1. You MUST output ONLY a valid JSON array of objects.
        2. Do NOT include any markdown formatting (like ```json).
        3. Do NOT include any conversational text or explanations. Just the raw JSON array.

        Example format:
        [
          {"title": "Song Name", "artist": "Artist Name"}
        ]
        """
          .trimIndent()

      onLog?.invoke("Connecting to AI Provider...")
      val cleanJsonStr =
        AiCompletionClient.requestJsonCompletion(
          context = context,
          systemPrompt = null,
          userPrompt = prompt,
          emptyFallback = "[]",
          puterFallback = "[]",
          onLog = onLog,
        ) ?: return@withContext

      val jsonArray =
        try {
          onLog?.invoke("Parsing AI response...")
          JSONArray(cleanJsonStr)
        } catch (e: Exception) {
          e.printStackTrace()
          onLog?.invoke("Failed to parse AI output.")
          return@withContext
        }

      onLog?.invoke("Found ${jsonArray.length()} songs. Searching InnerTube...")
      val resolvedSongs = AiCompletionClient.resolveCatalogTracks(jsonArray, onLog)
      if (resolvedSongs.isEmpty()) {
        onLog?.invoke("Failed to find any of the suggested songs.")
        return@withContext
      }

      onLog?.invoke("Updating playlist...")
      var playlist =
        database
          .searchPlaylists(PLAYLIST_NAME)
          .firstOrNull()
          ?.find { it.playlist.name == PLAYLIST_NAME }
          ?.playlist
      if (playlist == null) {
        playlist =
          PlaylistEntity(
            name = PLAYLIST_NAME,
            bookmarkedAt = LocalDateTime.now(),
            isLocal = true,
            isEditable = true,
          )
        database.insert(playlist)
      } else {
        database.clearPlaylist(playlist.id)
      }

      AiCompletionClient.persistSongsToPlaylist(
        database = database,
        playlistId = playlist.id,
        songs = resolvedSongs,
      )

      AiLogger.log(
        context,
        "Playlist Generation",
        "Generated daily AI recommendations playlist with ${resolvedSongs.size} songs.",
      )
      onLog?.invoke("Done!")
    }
}
