package vex.sonance.domain.repositories

import kotlinx.coroutines.flow.Flow
import vex.sonance.domain.models.Song

interface SongRepository {
  fun getSong(id: String): Flow<Song?>

  fun getLikedSongs(): Flow<List<Song>>

  fun getRecentlyPlayed(limit: Int): Flow<List<Song>>

  suspend fun updateLiked(id: String, isLiked: Boolean)

  suspend fun incrementPlayTime(id: String, durationMs: Long)
}
