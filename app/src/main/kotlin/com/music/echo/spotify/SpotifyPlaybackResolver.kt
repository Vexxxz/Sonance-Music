package com.music.echo.spotify

import com.music.innertube.YouTube
import echo.music.iad1tya.spotify.SpotifyMapper
import echo.music.iad1tya.spotify.models.SpotifyTrack
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import javax.inject.Inject
import javax.inject.Singleton
import com.music.innertube.models.SongItem

@Singleton
class SpotifyPlaybackResolver @Inject constructor() {
    private val trackCache = object : LinkedHashMap<String, SongItem>(1000, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SongItem>?): Boolean = size > 1000
    }
    private val resolutionSemaphore = Semaphore(8)

    suspend fun resolveTrack(
        track: SpotifyTrack,
        hideExplicit: Boolean = false
    ): SongItem? = try {
        resolutionSemaphore.withPermit {
            val cachedSong = synchronized(trackCache) { trackCache[track.id] }
            if (cachedSong != null) {
                return@withPermit cachedSong
            }

            val query = SpotifyMapper.buildSearchQuery(track)
            val searchResult = YouTube.search(query, YouTube.SearchFilter.FILTER_SONG).getOrNull()
            val candidates = searchResult?.items?.filterIsInstance<SongItem>().orEmpty()
                .filter { !hideExplicit || !it.explicit }

            val spotifyArtist = track.artists.joinToString(" ") { it.name }
            val bestSong = candidates.maxByOrNull { candidate ->
                SpotifyMapper.matchScore(
                    spotifyTitle = track.name,
                    spotifyArtist = spotifyArtist,
                    spotifyDurationMs = track.durationMs,
                    candidateTitle = candidate.title,
                    candidateArtist = candidate.artists.joinToString(" ") { it.name },
                    candidateDurationSec = candidate.duration,
                )
            } ?: candidates.firstOrNull()

            if (bestSong != null) {
                synchronized(trackCache) { trackCache[track.id] = bestSong }
            }
            bestSong
        }
    } catch (e: Exception) {
        null
    }

    fun getCached(trackId: String): SongItem? = synchronized(trackCache) { trackCache[trackId] }

    suspend fun resolveAndFilter(
        tracks: List<SpotifyTrack>,
        hideExplicit: Boolean
    ): List<SongItem> = coroutineScope {
        tracks
            .filter { !hideExplicit || !it.explicit }
            .map { track ->
                async {
                    resolveTrack(track, hideExplicit)
                }
            }.awaitAll().filterNotNull()
    }
}
