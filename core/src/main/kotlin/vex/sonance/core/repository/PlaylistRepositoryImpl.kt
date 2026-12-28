package vex.sonance.core.repository

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.PlaylistSongMap
import vex.sonance.core.mapping.toDomain
import vex.sonance.domain.models.Playlist as DomainPlaylist
import vex.sonance.domain.models.Song as DomainSong
import vex.sonance.domain.repositories.PlaylistRepository

/** Room-backed implementation of [PlaylistRepository]. */
@Singleton
class PlaylistRepositoryImpl @Inject constructor(private val database: MusicDatabase) :
  PlaylistRepository {

  override fun getAllPlaylists(): Flow<List<DomainPlaylist>> =
    database.playlistsByNameAsc().map { playlists -> playlists.map { it.toDomain() } }

  override fun getPlaylistSongs(playlistId: String): Flow<List<DomainSong>> =
    database.playlistSongs(playlistId).map { items -> items.map { it.song.toDomain() } }

  override suspend fun addSongToPlaylist(playlistId: String, songId: String) {
    database.query {
      val existingMaps = playlistSongMaps(playlistId, 0)
      val nextPos = (existingMaps.maxOfOrNull { it.position } ?: -1) + 1
      insert(PlaylistSongMap(songId = songId, playlistId = playlistId, position = nextPos))
    }
  }

  override suspend fun removeSongFromPlaylist(playlistId: String, songId: String) {
    database.query {
      playlistSongMaps(songId).filter { it.playlistId == playlistId }.forEach { delete(it) }
    }
  }
}
