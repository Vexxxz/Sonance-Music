package vex.sonance.app.cloud

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import timber.log.Timber
import vex.sonance.app.db.MusicDatabase

@Singleton
class JellyfinRepository
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val database: MusicDatabase,
  val api: JellyfinApiService,
) {
  companion object {
    private const val TAG = "JellyfinRepo"
    private const val PREFS_NAME = "jellyfin_prefs"
    private const val KEY_SERVER_URL = "server_url"
    private const val KEY_USERNAME = "username"
    private const val KEY_ACCESS_TOKEN = "access_token"
    private const val KEY_USER_ID = "user_id"
    private const val KEY_SERVER_ID = "server_id"
  }

  private val session = CloudSessionStore(context, PREFS_NAME, isTokenRequired = true)
  val isLoggedInFlow: StateFlow<Boolean> = session.isLoggedInFlow
  val serverUrlFlow: StateFlow<String?> = session.serverUrlFlow
  val usernameFlow: StateFlow<String?> = session.usernameFlow

  fun getCredentials(): JellyfinCredentials? {
    val prefs = session.prefs
    val server = prefs.getString(KEY_SERVER_URL, null) ?: return null
    val user = prefs.getString(KEY_USERNAME, null) ?: return null
    val token = prefs.getString(KEY_ACCESS_TOKEN, null) ?: return null
    return JellyfinCredentials(
      serverUrl = server,
      username = user,
      accessToken = token,
      userId = prefs.getString(KEY_USER_ID, null),
      serverId = prefs.getString(KEY_SERVER_ID, null),
    )
  }

  suspend fun login(serverUrl: String, username: String, password: String): Result<Unit> =
    withContext(Dispatchers.IO) {
      api
        .authenticate(serverUrl, username, password)
        .fold(
          onSuccess = { creds ->
            session.markConnected(creds.serverUrl, creds.username) {
              putString(KEY_ACCESS_TOKEN, creds.accessToken)
              putString(KEY_USER_ID, creds.userId)
              putString(KEY_SERVER_ID, creds.serverId)
            }
            Timber.d("$TAG: Connected to Jellyfin server: ${creds.serverUrl} as ${creds.username}")
            Result.success(Unit)
          },
          onFailure = {
            Timber.e(it, "$TAG: Authentication failed to $serverUrl")
            Result.failure(it)
          },
        )
    }

  fun logout() {
    session.clear()
    Timber.d("$TAG: Logged out from Jellyfin")
  }

  suspend fun ping(): Result<String> = withCredentials { creds -> api.ping(creds) }

  suspend fun getPlaylists(): Result<List<JellyfinPlaylist>> = withCredentials { creds ->
    api.getPlaylists(creds)
  }

  suspend fun getPlaylistSongs(playlistId: String): Result<List<JellyfinSong>> =
    withCredentials { creds ->
      api.getPlaylistSongs(creds, playlistId)
    }

  suspend fun getSongs(limit: Int = 100): Result<List<JellyfinSong>> = withCredentials { creds ->
    api.getSongs(creds, limit)
  }

  fun getStreamUrl(songId: String): String? = getCredentials()?.let { api.getStreamUrl(it, songId) }

  fun getItemImageUrl(itemId: String): String? =
    getCredentials()?.let { api.getItemImageUrl(it, itemId) }

  suspend fun syncPlaylistsAndSongs(): Result<Int> =
    withContext(Dispatchers.IO) {
      val creds = getCredentials() ?: return@withContext Result.failure(Exception("Not logged in"))
      try {
        var syncedSongsCount = 0
        val playlists = api.getPlaylists(creds).getOrNull().orEmpty()

        for (pl in playlists) {
          val playlistId = "jellyfin_pl_${pl.id}"
          val coverUrl = if (pl.hasCover) api.getItemImageUrl(creds, pl.id) else null
          CloudLibraryWriter.upsertPlaylist(database, playlistId, "[Jellyfin] ${pl.name}", coverUrl)

          val songs = api.getPlaylistSongs(creds, pl.id).getOrNull().orEmpty()
          syncedSongsCount += writeSongs(playlistId, creds, songs)
        }

        if (playlists.isEmpty()) {
          val playlistId = "jellyfin_pl_library"
          CloudLibraryWriter.upsertPlaylist(database, playlistId, "[Jellyfin] Library", null)
          val songs = api.getSongs(creds, 100).getOrNull().orEmpty()
          syncedSongsCount += writeSongs(playlistId, creds, songs)
        }

        Result.success(syncedSongsCount)
      } catch (e: Exception) {
        Timber.e(e, "$TAG: Failed to sync Jellyfin items")
        Result.failure(e)
      }
    }

  private fun writeSongs(
    playlistId: String,
    creds: JellyfinCredentials,
    songs: List<JellyfinSong>,
  ): Int =
    CloudLibraryWriter.writePlaylistTracks(
      database = database,
      playlistId = playlistId,
      tracks =
        songs.map { song ->
          CloudTrackRecord(
            mediaId = "jellyfin_${song.id}",
            title = song.title,
            artist = song.artist,
            artistId = "jellyfin_artist_${song.artist.hashCode()}",
            durationSeconds = (song.durationMs / 1000L).toInt(),
            thumbnailUrl = if (song.hasCover) api.getItemImageUrl(creds, song.id) else null,
            albumName = song.album,
            year = song.year,
          )
        },
    )

  private suspend inline fun <T> withCredentials(
    crossinline block: suspend (JellyfinCredentials) -> Result<T>
  ): Result<T> =
    withContext(Dispatchers.IO) {
      val creds = getCredentials() ?: return@withContext Result.failure(Exception("Not logged in"))
      block(creds)
    }
}
