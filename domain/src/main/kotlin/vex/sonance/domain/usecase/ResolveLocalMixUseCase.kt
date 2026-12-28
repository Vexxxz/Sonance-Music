package vex.sonance.domain.usecase

import kotlinx.coroutines.flow.first
import vex.sonance.domain.models.Song
import vex.sonance.domain.repositories.SongRepository

/** Builds a ranked local radio mix seeded by a track's artists, play history, and liked status. */
class ResolveLocalMixUseCase(private val songRepository: SongRepository) {

  /**
   * Resolves a smart queue mix seeded by a specific song. Expands candidate tracks by shared
   * artists, high play count, and like status, while filtering out the seed song from downstream
   * recommendations.
   */
  suspend fun invoke(seedSongId: String, limit: Int = 25): List<Song> {
    val seedSong = songRepository.getSong(seedSongId).first() ?: return emptyList()
    val seedArtistIds = seedSong.artists.mapTo(HashSet()) { it.id }
    val seedArtistNames = seedSong.artists.mapTo(HashSet()) { it.name.trim().lowercase() }

    val likedSongs = songRepository.getLikedSongs().first()
    val recentSongs = songRepository.getRecentlyPlayed(limit * 3).first()

    return (likedSongs + recentSongs)
      .asSequence()
      .filter { it.id != seedSongId }
      .distinctBy { it.id }
      .sortedByDescending { scoreCandidate(it, seedArtistIds, seedArtistNames) }
      .take(limit)
      .toList()
  }

  private fun scoreCandidate(
    candidate: Song,
    seedArtistIds: Set<String>,
    seedArtistNames: Set<String>,
  ): Double {
    val sharesArtist =
      candidate.artists.any { artist ->
        artist.id in seedArtistIds || artist.name.trim().lowercase() in seedArtistNames
      }
    val artistBonus = if (sharesArtist) ARTIST_MATCH_BONUS else 0.0
    val likedBonus = if (candidate.liked) LIKED_BONUS else 0.0
    val playTimeBonus = (candidate.totalPlayTimeMs / 60_000.0).coerceAtMost(MAX_PLAY_TIME_MINUTES)
    return artistBonus + likedBonus + playTimeBonus
  }

  private companion object {
    const val ARTIST_MATCH_BONUS = 100.0
    const val LIKED_BONUS = 30.0
    const val MAX_PLAY_TIME_MINUTES = 60.0
  }
}
