package vex.sonance.app.spotify

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import vex.sonance.app.spotify.models.SpotifyEpisode
import vex.sonance.app.spotify.models.SpotifyTrack
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.SongItem

/**
 * Resolves Spotify tracks and podcast episodes to playable YouTube Music [SongItem]s with LRU
 * caching and bounded concurrency.
 */
@Singleton
class SpotifyPlaybackResolver @Inject constructor() {
  private val trackCache =
    object : LinkedHashMap<String, SongItem>(1000, 0.75f, true) {
      override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SongItem>?): Boolean =
        size > 1000
    }
  private val missedCache =
    object : LinkedHashMap<String, Long>(200, 0.75f, true) {
      override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean =
        size > 200
    }
  private val resolutionSemaphore = Semaphore(8)

  suspend fun resolveTrack(
    track: SpotifyTrack,
    hideExplicit: Boolean = false,
  ): SongItem? =
    try {
      resolutionSemaphore.withPermit {
        getCached(track.id)?.let {
          return@withPermit it
        }
        if (isRecentlyMissed(track.id)) {
          return@withPermit null
        }

        val query = SpotifyMapper.buildSearchQuery(track)
        val songResults = searchSongs(query, YouTube.SearchFilter.FILTER_SONG)
        val primaryBest =
          pickBestTrack(
            track,
            scoreTrackCandidates(track, songResults, hideExplicit),
            requireExactVariantCue = true,
          )

        val resolved = primaryBest ?: resolveTrackFallback(track, query, songResults, hideExplicit)
        if (resolved != null) {
          cacheResult(track.id, resolved)
        } else {
          markMissed(track.id)
        }
        resolved
      }
    } catch (_: Exception) {
      null
    }

  fun getCached(trackId: String): SongItem? = synchronized(trackCache) { trackCache[trackId] }

  suspend fun resolveAndFilter(
    tracks: List<SpotifyTrack>,
    hideExplicit: Boolean,
  ): List<SongItem> = coroutineScope {
    tracks
      .filter { !hideExplicit || !it.explicit }
      .map { track -> async { resolveTrack(track, hideExplicit) } }
      .awaitAll()
      .filterNotNull()
  }

  suspend fun resolveEpisode(
    episode: SpotifyEpisode,
    hideExplicit: Boolean = false,
  ): SongItem? =
    try {
      resolutionSemaphore.withPermit {
        val cacheKey = "ep:${episode.id}"
        getCached(cacheKey)?.let {
          return@withPermit it
        }
        if (isRecentlyMissed(cacheKey)) {
          return@withPermit null
        }

        val query =
          listOfNotNull(episode.name, episode.showName?.takeIf { it.isNotBlank() })
            .joinToString(" ")
            .trim()
        val episodeCandidates = searchSongs(query, YouTube.SearchFilter.FILTER_EPISODE)
        val candidates =
          (episodeCandidates +
              if (episodeCandidates.size < 4) searchSongs(query, YouTube.SearchFilter.FILTER_VIDEO)
              else emptyList())
            .distinctBy { it.id }
            .ifEmpty { searchSummarySongs(query) }
            .filter { !hideExplicit || !it.explicit }

        val showArtist = episode.showName.orEmpty()
        val wantedShowArtists =
          if (showArtist.isNotBlank()) listOf(showArtist) else emptyList()
        val bestCandidate =
          candidates
            .mapNotNull { candidate ->
              val candidateArtist = candidate.artists.joinToString(" ") { it.name }
              val titleMatches =
                SpotifyMapper.hasAcceptableTitleMatch(
                  spotifyTitle = episode.name,
                  candidateTitle = candidate.title,
                  candidateArtist = candidateArtist,
                  spotifyArtist = showArtist,
                )
              if (!titleMatches) return@mapNotNull null

              if (wantedShowArtists.isNotEmpty()) {
                val showMatches =
                  SpotifyMapper.hasAcceptableArtistsMatch(
                    wantedArtists = wantedShowArtists,
                    candidateArtists = candidate.artists.map { it.name },
                    candidateTitle = candidate.title,
                  ) ||
                    candidate.title.contains(showArtist, ignoreCase = true) ||
                    (candidateArtist.isNotBlank() &&
                      showArtist.contains(candidateArtist, ignoreCase = true))
                if (!showMatches) return@mapNotNull null
              }

              if (!SpotifyMapper.isAcceptableDuration(episode.durationMs, candidate.duration)) {
                return@mapNotNull null
              }

              val score =
                SpotifyMapper.matchScore(
                  spotifyTitle = episode.name,
                  spotifyArtist = showArtist,
                  spotifyDurationMs = episode.durationMs,
                  candidateTitle = candidate.title,
                  candidateArtist = candidateArtist,
                  candidateDurationSec = candidate.duration,
                )
              if (score < 0.45) return@mapNotNull null
              candidate to score
            }
            .maxByOrNull { it.second }

        val bestEpisode = bestCandidate?.first
        if (bestEpisode != null) {
          cacheResult(cacheKey, bestEpisode)
        } else {
          markMissed(cacheKey)
        }
        bestEpisode
      }
    } catch (_: Exception) {
      null
    }

  suspend fun resolveEpisodes(
    episodes: List<SpotifyEpisode>,
    hideExplicit: Boolean = false,
  ): List<SongItem> = coroutineScope {
    episodes.map { ep -> async { resolveEpisode(ep, hideExplicit) } }.awaitAll().filterNotNull()
  }

  private suspend fun resolveTrackFallback(
    track: SpotifyTrack,
    query: String,
    songResults: List<SongItem>,
    hideExplicit: Boolean,
  ): SongItem? {
    val videoResults = searchSongs(query, YouTube.SearchFilter.FILTER_VIDEO)
    val generalResults = if (videoResults.isEmpty()) searchSummarySongs(query) else emptyList()
    var combinedList = (songResults + videoResults + generalResults).distinctBy { it.id }
    var combined =
      scoreTrackCandidates(track = track, candidates = combinedList, hideExplicit = hideExplicit)

    val directBest =
      pickBestTrack(track, combined, requireExactVariantCue = true)
        ?: pickBestTrack(track, combined, requireExactVariantCue = false)
    if (directBest != null) return directBest

    val coreQuery = SpotifyMapper.buildCoreSearchQuery(track)
    if (!coreQuery.equals(query, ignoreCase = true) && coreQuery.isNotBlank()) {
      val coreSongs = searchSongs(coreQuery, YouTube.SearchFilter.FILTER_SONG)
      val coreVideos = searchSongs(coreQuery, YouTube.SearchFilter.FILTER_VIDEO)
      combinedList = (combinedList + coreSongs + coreVideos).distinctBy { it.id }
      combined =
        scoreTrackCandidates(track = track, candidates = combinedList, hideExplicit = hideExplicit)
      return pickBestTrack(track, combined, requireExactVariantCue = true)
        ?: pickBestTrack(track, combined, requireExactVariantCue = false)
    }
    return null
  }

  private fun scoreTrackCandidates(
    track: SpotifyTrack,
    candidates: List<SongItem>,
    hideExplicit: Boolean,
  ): List<Pair<SongItem, Double>> {
    val spotifyArtist = track.artists.joinToString(" ") { it.name }
    return candidates
      .filter { !hideExplicit || !it.explicit }
      .map { candidate ->
        val candidateArtist = candidate.artists.joinToString(" ") { it.name }
        val baseScore =
          SpotifyMapper.matchScore(
            spotifyTitle = track.name,
            spotifyArtist = spotifyArtist,
            spotifyDurationMs = track.durationMs,
            candidateTitle = candidate.title,
            candidateArtist = candidateArtist,
            candidateDurationSec = candidate.duration,
          )
        val adjustedScore =
          baseScore +
            SpotifyMapper.renditionScoreAdjustment(
              spotifyTitle = track.name,
              candidateTitle = candidate.title,
              spotifyDurationMs = track.durationMs,
              candidateDurationSec = candidate.duration,
            )
        candidate to adjustedScore
      }
  }

  private fun pickBestTrack(
    track: SpotifyTrack,
    scored: List<Pair<SongItem, Double>>,
    requireExactVariantCue: Boolean,
  ): SongItem? {
    val wantedArtists = track.artists.map { it.name }
    val spotifyArtist = wantedArtists.joinToString(" ")
    val eligible = scored.filter { (candidate, _) ->
      val candidateArtists = candidate.artists.map { it.name }
      val candidateArtist = candidateArtists.joinToString(" ")
      SpotifyMapper.hasAcceptableTitleMatch(
        spotifyTitle = track.name,
        candidateTitle = candidate.title,
        candidateArtist = candidateArtist,
        spotifyArtist = spotifyArtist,
      ) &&
        SpotifyMapper.hasAcceptableArtistsMatch(
          wantedArtists = wantedArtists,
          candidateArtists = candidateArtists,
          candidateTitle = candidate.title,
        ) &&
        SpotifyMapper.isAcceptableDuration(track.durationMs, candidate.duration) &&
        !SpotifyMapper.hasHardVariantCueMismatch(track.name, candidate.title) &&
        (!requireExactVariantCue ||
          !SpotifyMapper.hasVariantCueMismatch(track.name, candidate.title))
    }
    val bestCandidate = eligible.maxByOrNull { it.second } ?: return null
    return when {
      bestCandidate.second >= 0.45 -> bestCandidate.first
      eligible.size == 1 && bestCandidate.second >= 0.35 -> bestCandidate.first
      else -> null
    }
  }

  private suspend fun searchSongs(query: String, filter: YouTube.SearchFilter): List<SongItem> =
    YouTube.search(query, filter).getOrNull()?.items?.filterIsInstance<SongItem>().orEmpty()

  private suspend fun searchSummarySongs(query: String): List<SongItem> =
    YouTube.searchSummary(query)
      .getOrNull()
      ?.summaries
      ?.flatMap { it.items }
      ?.filterIsInstance<SongItem>()
      .orEmpty()

  private fun cacheResult(key: String, item: SongItem) {
    synchronized(trackCache) { trackCache[key] = item }
    synchronized(missedCache) { missedCache.remove(key) }
  }

  private fun isRecentlyMissed(key: String): Boolean =
    synchronized(missedCache) {
      val expiresAt = missedCache[key] ?: return@synchronized false
      if (System.currentTimeMillis() >= expiresAt) {
        missedCache.remove(key)
        false
      } else {
        true
      }
    }

  private fun markMissed(key: String) {
    synchronized(missedCache) {
      missedCache[key] = System.currentTimeMillis() + NEGATIVE_MISS_TTL_MS
    }
  }

  private companion object {
    const val NEGATIVE_MISS_TTL_MS = 3L * 60L * 1000L
  }
}
