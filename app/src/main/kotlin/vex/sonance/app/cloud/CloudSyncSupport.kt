package vex.sonance.app.cloud

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDateTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.ArtistEntity
import vex.sonance.app.db.entities.PlaylistEntity
import vex.sonance.app.db.entities.PlaylistSongMap
import vex.sonance.app.db.entities.SongArtistMap
import vex.sonance.app.db.entities.SongEntity

/** Normalized cloud track metadata ready for persistence into Room. */
internal data class CloudTrackRecord(
  val mediaId: String,
  val title: String,
  val artist: String,
  val artistId: String,
  val durationSeconds: Int,
  val thumbnailUrl: String?,
  val albumName: String?,
  val year: Int?,
)

/** Shared session state container backed by SharedPreferences for remote media server providers. */
internal class CloudSessionStore(
  context: Context,
  prefsName: String,
  private val keyServerUrl: String = "server_url",
  private val keyUsername: String = "username",
  private val keyConnected: String = "connected",
  isTokenRequired: Boolean = false,
  private val keyAccessToken: String = "access_token",
) {
  val prefs: SharedPreferences = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

  private val _isLoggedIn = MutableStateFlow(false)
  val isLoggedInFlow: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

  private val _serverUrl = MutableStateFlow<String?>(null)
  val serverUrlFlow: StateFlow<String?> = _serverUrl.asStateFlow()

  private val _username = MutableStateFlow<String?>(null)
  val usernameFlow: StateFlow<String?> = _username.asStateFlow()

  init {
    val connected = prefs.getBoolean(keyConnected, false)
    val server = prefs.getString(keyServerUrl, null)
    val user = prefs.getString(keyUsername, null)
    val tokenOk = !isTokenRequired || !prefs.getString(keyAccessToken, null).isNullOrBlank()
    val userOk = isTokenRequired || !user.isNullOrBlank()
    _isLoggedIn.value = connected && !server.isNullOrBlank() && tokenOk && userOk
    _serverUrl.value = server
    _username.value = user
  }

  fun markConnected(
    serverUrl: String,
    username: String,
    extraWrites: SharedPreferences.Editor.() -> Unit,
  ) {
    prefs
      .edit()
      .putString(keyServerUrl, serverUrl)
      .putString(keyUsername, username)
      .putBoolean(keyConnected, true)
      .apply(extraWrites)
      .apply()
    _isLoggedIn.value = true
    _serverUrl.value = serverUrl
    _username.value = username
  }

  fun clear() {
    prefs.edit().clear().apply()
    _isLoggedIn.value = false
    _serverUrl.value = null
    _username.value = null
  }
}

/** Shared Room persistence helper for writing synced remote playlists and tracks. */
internal object CloudLibraryWriter {

  fun upsertPlaylist(
    database: MusicDatabase,
    playlistId: String,
    displayName: String,
    thumbnailUrl: String?,
  ) {
    val now = LocalDateTime.now()
    database.query {
      val entity =
        PlaylistEntity(
          id = playlistId,
          name = displayName,
          thumbnailUrl = thumbnailUrl,
          bookmarkedAt = now,
          createdAt = now,
          lastUpdateTime = now,
          isEditable = false,
        )
      insert(entity)
      update(entity)
    }
  }

  fun writePlaylistTracks(
    database: MusicDatabase,
    playlistId: String,
    tracks: List<CloudTrackRecord>,
  ): Int {
    val now = LocalDateTime.now()
    tracks.forEachIndexed { index, track ->
      database.query {
        insert(
          SongEntity(
            id = track.mediaId,
            title = track.title,
            duration = track.durationSeconds,
            thumbnailUrl = track.thumbnailUrl,
            albumName = track.albumName,
            year = track.year,
            inLibrary = now,
          )
        )
        insert(ArtistEntity(id = track.artistId, name = track.artist))
        insert(SongArtistMap(songId = track.mediaId, artistId = track.artistId, position = 0))
        insert(PlaylistSongMap(playlistId = playlistId, songId = track.mediaId, position = index))
      }
    }
    return tracks.size
  }
}
