package vex.sonance.lrclib.models

import kotlin.math.abs
import kotlinx.serialization.Serializable

@Serializable
data class Track(
  val id: Int,
  val trackName: String,
  val artistName: String,
  val duration: Double,
  val plainLyrics: String?,
  val syncedLyrics: String?,
)

internal fun List<Track>.bestMatchingFor(duration: Int): Track? {
  if (isEmpty()) return null
  if (duration == -1) return firstOrNull { it.syncedLyrics != null } ?: firstOrNull()

  return minByOrNull { abs(it.duration.toInt() - duration) }
    ?.takeIf { abs(it.duration.toInt() - duration) <= 2 }
}

/** Matches the closest track within a ±5 second duration tolerance, preferring synced lyrics. */
internal fun List<Track>.bestMatchingForRelaxed(duration: Int): Track? {
  if (isEmpty()) return null
  if (duration == -1) return firstOrNull { it.syncedLyrics != null } ?: firstOrNull()

  val syncedMatch = filter {
    it.syncedLyrics != null
  }
    .minByOrNull { abs(it.duration.toInt() - duration) }
    ?.takeIf { abs(it.duration.toInt() - duration) <= 5 }

  return syncedMatch
    ?: minByOrNull { abs(it.duration.toInt() - duration) }
      ?.takeIf { abs(it.duration.toInt() - duration) <= 5 }
}

internal fun List<Track>.bestMatchingFor(
  duration: Int,
  trackName: String? = null,
  artistName: String? = null,
): Track? {
  if (isEmpty()) return null

  if (duration == -1) {
    if (trackName != null && artistName != null) {
      return findBestMatch(trackName, artistName)
    }
    return firstOrNull { it.syncedLyrics != null } ?: firstOrNull()
  }

  return bestMatchingForRelaxed(duration)
}

private fun List<Track>.findBestMatch(trackName: String, artistName: String): Track? {
  val normalizedTrackName = trackName.trim().lowercase()
  val normalizedArtistName = artistName.trim().lowercase()

  fun averageSimilarity(track: Track): Double {
    val trackSimilarity =
      calculateSimilarity(normalizedTrackName, track.trackName.trim().lowercase())
    val artistSimilarity =
      calculateSimilarity(normalizedArtistName, track.artistName.trim().lowercase())
    return (trackSimilarity + artistSimilarity) / 2.0
  }

  return maxByOrNull { track ->
    averageSimilarity(track) + if (track.syncedLyrics != null) 0.1 else 0.0
  }
    ?.takeIf { averageSimilarity(it) > 0.6 }
}

private fun calculateSimilarity(str1: String, str2: String): Double {
  if (str1 == str2) return 1.0
  if (str1.isEmpty() || str2.isEmpty()) return 0.0

  val containsScore = if (str1.contains(str2) || str2.contains(str1)) 0.8 else 0.0
  val maxLength = maxOf(str1.length, str2.length)
  val distanceScore = 1.0 - (levenshteinDistance(str1, str2).toDouble() / maxLength)
  return maxOf(containsScore, distanceScore)
}

internal fun levenshteinDistance(str1: String, str2: String): Int {
  val len1 = str1.length
  val len2 = str2.length
  val matrix = Array(len1 + 1) { IntArray(len2 + 1) }

  for (i in 0..len1) matrix[i][0] = i
  for (j in 0..len2) matrix[0][j] = j

  for (i in 1..len1) {
    for (j in 1..len2) {
      val cost = if (str1[i - 1] == str2[j - 1]) 0 else 1
      matrix[i][j] = minOf(matrix[i - 1][j] + 1, matrix[i][j - 1] + 1, matrix[i - 1][j - 1] + cost)
    }
  }

  return matrix[len1][len2]
}
