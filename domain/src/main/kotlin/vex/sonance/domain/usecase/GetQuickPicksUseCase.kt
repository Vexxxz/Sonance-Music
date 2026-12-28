package vex.sonance.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import vex.sonance.domain.models.Song
import vex.sonance.domain.repositories.SongRepository

/** Produces ranked quick-pick song recommendations from liked and recently played tracks. */
class GetQuickPicksUseCase(private val songRepository: SongRepository) {

  operator fun invoke(limit: Int = 20): Flow<List<Song>> =
    combine(
      songRepository.getLikedSongs(),
      songRepository.getRecentlyPlayed(limit * 2),
    ) { likedSongs, recentSongs ->
      val likedIds = likedSongs.mapTo(HashSet(likedSongs.size)) { it.id }
      (recentSongs + likedSongs)
        .distinctBy { it.id }
        .sortedByDescending { scoreSong(it, likedIds) }
        .take(limit)
    }

  private fun scoreSong(song: Song, likedIds: Set<String>): Double {
    val likedBonus = if (song.id in likedIds) LIKED_BONUS else 0.0
    val listeningSeconds = (song.totalPlayTimeMs / 1000.0).coerceAtMost(MAX_LISTENING_SECONDS)
    val listeningScore = (listeningSeconds / 60.0) * POINTS_PER_MINUTE
    return likedBonus + listeningScore
  }

  private companion object {
    const val LIKED_BONUS = 50.0
    const val MAX_LISTENING_SECONDS = 3600.0
    const val POINTS_PER_MINUTE = 2.0
  }
}
