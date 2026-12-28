package vex.sonance.domain.repositories

import kotlinx.coroutines.flow.Flow
import vex.sonance.domain.models.Playlist
import vex.sonance.domain.models.Song

interface PlaylistRepository {
  fun getAllPlaylists(): Flow<List<Playlist>>

  fun getPlaylistSongs(playlistId: String): Flow<List<Song>>

  suspend fun addSongToPlaylist(playlistId: String, songId: String)

  suspend fun removeSongFromPlaylist(playlistId: String, songId: String)
}
