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
class NavidromeRepository
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val database: MusicDatabase,
  val api: NavidromeApiService,
) {
  companion object {
    private const val TAG = "NavidromeRepo"
    private const val PREFS_NAME = "navidrome_prefs"
    private const val KEY_SERVER_URL = "server_url"
    private const val KEY_USERNAME = "username"
    private const val KEY_PASSWORD = "password"
    private const val KEY_AUTH_METHOD = "auth_method"
  }

  private val session = CloudSessionStore(context, PREFS_NAME, isTokenRequired = false)
  val isLoggedInFlow: StateFlow<Boolean> = session.isLoggedInFlow
  val serverUrlFlow: StateFlow<String?> = session.serverUrlFlow
  val usernameFlow: StateFlow<String?> = session.usernameFlow

  fun getCredentials(): NavidromeCredentials? {
    val prefs = session.prefs
    val server = prefs.getString(KEY_SERVER_URL, null) ?: return null
    val user = prefs.getString(KEY_USERNAME, null) ?: return null
    val pass = prefs.getString(KEY_PASSWORD, null) ?: return null
    val methodStr = prefs.getString(KEY_AUTH_METHOD, NavidromeAuthMethod.TOKEN.name)
    val method = runCatching {
      NavidromeAuthMethod.valueOf(methodStr ?: NavidromeAuthMethod.TOKEN.name)
    }
      .getOrDefault(NavidromeAuthMethod.TOKEN)
    return NavidromeCredentials(
      serverUrl = server,
      username = user,
      password = pass,
      authMethod = method,
    )
  }

  suspend fun login(serverUrl: String, username: String, password: String): Result<Unit> =
    withContext(Dispatchers.IO) {
      val initialCreds =
        NavidromeCredentials(
          serverUrl = serverUrl.trim().trimEnd('/'),
          username = username.trim(),
          password = password,
          authMethod = NavidromeAuthMethod.TOKEN,
        )
      api
        .ping(initialCreds)
        .fold(
          onSuccess = { verifiedCreds ->
            session.markConnected(verifiedCreds.serverUrl, verifiedCreds.username) {
              putString(KEY_PASSWORD, verifiedCreds.password)
              putString(KEY_AUTH_METHOD, verifiedCreds.authMethod.name)
            }
            Timber.d(
              "$TAG: Connected to Subsonic server: ${verifiedCreds.serverUrl} as ${verifiedCreds.username}"
            )
            Result.success(Unit)
          },
          onFailure = {
            Timber.e(it, "$TAG: Connection failed to $serverUrl")
            Result.failure(it)
          },
        )
    }

  fun logout() {
    session.clear()
    Timber.d("$TAG: Logged out from Subsonic")
  }

  suspend fun ping(): Result<String> = withCredentials { creds ->
    api.ping(creds).map { "Subsonic Server Online (${it.serverUrl})" }
  }

  suspend fun getPlaylists(): Result<List<NavidromePlaylist>> = withCredentials { creds ->
    api.getPlaylists(creds)
  }

  suspend fun getPlaylistSongs(playlistId: String): Result<List<NavidromeSong>> =
    withCredentials { creds ->
      api.getPlaylistSongs(creds, playlistId)
    }

  suspend fun getRandomSongs(size: Int = 50): Result<List<NavidromeSong>> =
    withCredentials { creds ->
      api.getRandomSongs(creds, size)
    }

  fun getStreamUrl(songId: String): String? = getCredentials()?.let { api.getStreamUrl(it, songId) }

  fun getCoverArtUrl(coverArtId: String): String? =
    getCredentials()?.let { api.getCoverArtUrl(it, coverArtId) }

  suspend fun syncPlaylistsAndSongs(): Result<Int> =
    withContext(Dispatchers.IO) {
      val creds = getCredentials() ?: return@withContext Result.failure(Exception("Not logged in"))
      try {
        var syncedSongsCount = 0
        val playlists = api.getPlaylists(creds).getOrNull().orEmpty()

        for (pl in playlists) {
          val playlistId = "navidrome_pl_${pl.id}"
          val coverUrl = pl.coverArt?.let { api.getCoverArtUrl(creds, it) }
          CloudLibraryWriter.upsertPlaylist(database, playlistId, "[Subsonic] ${pl.name}", coverUrl)

          val songs = api.getPlaylistSongs(creds, pl.id).getOrNull().orEmpty()
          syncedSongsCount += writeSongs(playlistId, creds, songs)
        }

        if (playlists.isEmpty()) {
          val playlistId = "navidrome_pl_library"
          CloudLibraryWriter.upsertPlaylist(database, playlistId, "[Subsonic] Library", null)
          val randomSongs = api.getRandomSongs(creds, 50).getOrNull().orEmpty()
          syncedSongsCount += writeSongs(playlistId, creds, randomSongs)
        }

        Result.success(syncedSongsCount)
      } catch (e: Exception) {
        Timber.e(e, "$TAG: Failed to sync Subsonic playlists")
        Result.failure(e)
      }
    }

  private fun writeSongs(
    playlistId: String,
    creds: NavidromeCredentials,
    songs: List<NavidromeSong>,
  ): Int =
    CloudLibraryWriter.writePlaylistTracks(
      database = database,
      playlistId = playlistId,
      tracks =
        songs.map { song ->
          CloudTrackRecord(
            mediaId = "navidrome_${song.id}",
            title = song.title,
            artist = song.artist,
            artistId = "navidrome_artist_${song.artist.hashCode()}",
            durationSeconds = song.duration.toInt(),
            thumbnailUrl = song.coverArt?.let { api.getCoverArtUrl(creds, it) },
            albumName = song.album,
            year = song.year,
          )
        },
    )

  private suspend inline fun <T> withCredentials(
    crossinline block: suspend (NavidromeCredentials) -> Result<T>
  ): Result<T> =
    withContext(Dispatchers.IO) {
      val creds = getCredentials() ?: return@withContext Result.failure(Exception("Not logged in"))
      block(creds)
    }
}
