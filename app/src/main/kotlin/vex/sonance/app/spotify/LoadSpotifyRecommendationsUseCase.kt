package vex.sonance.app.spotify

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.Artist
import vex.sonance.app.db.entities.ArtistEntity
import vex.sonance.app.db.entities.LocalItem
import vex.sonance.app.db.entities.Song
import vex.sonance.app.models.SimilarRecommendation
import vex.sonance.app.spotify.models.SpotifyArtist
import vex.sonance.app.spotify.models.SpotifyTrack
import vex.sonance.app.spotifyimport.SpotifyImportRepository
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.YTItem

/**
 * Generates adaptive Home recommendation shelves seeded by the user's DB taste:
 * - "Mirip dengan [Artis]" returns real similar ArtistItems (never albums/tracks mixed in).
 * - "Mirip dengan [Lagu]" returns different tracks by other artists (never re-uploads of the seed).
 */
@Singleton
class LoadSpotifyRecommendationsUseCase
@Inject
constructor(
  private val spotifyImportRepository: SpotifyImportRepository,
  private val database: MusicDatabase,
  private val spotifyPlaybackResolver: SpotifyPlaybackResolver,
) {
  suspend operator fun invoke(
    hideExplicit: Boolean,
    fromTimeStamp: Long,
  ): List<SimilarRecommendation>? =
    withContext(Dispatchers.IO) {
      val session = spotifyImportRepository.restoreSession()
      if (!session.isAuthenticated) return@withContext null

      val rawArtists =
        database
          .mostPlayedArtists(fromTimeStamp, limit = 15)
          .first()
          .filter { it.artist.isYouTubeArtist || !it.artist.thumbnailUrl.isNullOrBlank() }
      val rawSongs =
        database
          .mostPlayedSongs(fromTimeStamp, limit = 25)
          .first()
          .filter { it.song.title.isNotBlank() && !it.song.isLocal }
          .distinctBy { SpotifyMapper.coreTitleKey(it.song.title) }

      val distinctArtistKeys =
        (rawArtists.map { it.artist.name.trim().lowercase() } +
            rawSongs.flatMap { it.artists.map { a -> a.name.trim().lowercase() } })
          .filter { it.isNotBlank() }
          .distinct()

      val (artistTarget, songTarget) =
        when {
          distinctArtistKeys.isEmpty() -> 0 to 0
          distinctArtistKeys.size <= 2 -> minOf(rawArtists.size, 2) to if (rawArtists.isEmpty()) 1 else 1
          distinctArtistKeys.size <= 5 -> minOf(rawArtists.size, 3) to 2
          else -> 3 to 3
        }

      val localArtists = rawArtists.shuffled().take(artistTarget)
      val chosenArtistNames = localArtists.map { it.artist.name.trim().lowercase() }.toSet()
      val localSongs =
        pickDiverseSongSeeds(
          songs = rawSongs,
          preferDifferentFromArtists = chosenArtistNames,
          limit = songTarget,
        )

      val artistRecs =
        resolveParallel(localArtists) { artist ->
          buildArtistRecommendation(artist)
        }
      val songRecs =
        resolveParallel(localSongs) { song ->
          buildSongRecommendation(song, hideExplicit)
        }

      val interleaved = buildList {
        val maxLen = maxOf(artistRecs.size, songRecs.size)
        for (i in 0 until maxLen) {
          artistRecs.getOrNull(i)?.let(::add)
          songRecs.getOrNull(i)?.let(::add)
        }
      }

      if (interleaved.isNotEmpty()) {
        return@withContext interleaved
      }

      val topArtists = Spotify.topArtists(limit = 3).getOrNull()?.items.orEmpty()
      val fallback =
        resolveParallel(topArtists) { topArtist ->
          val fakeArtist =
            Artist(
              artist =
                ArtistEntity(
                  id = topArtist.id,
                  name = topArtist.name,
                  thumbnailUrl = topArtist.images.firstOrNull()?.url,
                ),
              songCount = 0,
            )
          buildArtistRecommendation(fakeArtist, knownSpotifyId = topArtist.id)
        }

      fallback.takeIf { it.isNotEmpty() }
    }

  private suspend fun buildArtistRecommendation(
    artist: Artist,
    knownSpotifyId: String? = null,
  ): SimilarRecommendation? {
    val spotifyArtistId = knownSpotifyId ?: getSpotifyArtistId(artist.artist.name) ?: return null
    val related = Spotify.artistRelatedArtists(spotifyArtistId).getOrNull().orEmpty()
      .filter { !SpotifyMapper.hasAcceptableArtistMatch(artist.artist.name, it.name) }
      .take(10)
    if (related.isEmpty()) return null

    val resolvedArtists =
      coroutineScope {
        related
          .map { rel -> async { resolveYouTubeArtist(rel) } }
          .awaitAll()
          .filterNotNull()
          .distinctBy { it.id }
      }
    if (resolvedArtists.isEmpty()) return null
    return SimilarRecommendation(title = artist, items = resolvedArtists)
  }

  private suspend fun buildSongRecommendation(
    song: Song,
    hideExplicit: Boolean,
  ): SimilarRecommendation? {
    val seedArtist = song.artists.firstOrNull()?.name
    val spotifyTrackId = getSpotifyTrackId(song.song.title, seedArtist) ?: return null
    val tracks =
      Spotify.recommendations(seedTrackIds = listOf(spotifyTrackId), limit = 16)
        .getOrNull()
        ?.tracks
        .orEmpty()
        .filter { candidate ->
          !SpotifyMapper.isSameCoreSongTitle(candidate.name, song.song.title)
        }
    if (tracks.isEmpty()) return null

    val otherArtistTracks =
      if (seedArtist.isNullOrBlank()) tracks
      else tracks.filter { t ->
        !SpotifyMapper.hasAcceptableArtistMatch(
          seedArtist,
          t.artists.joinToString(", ") { it.name },
        )
      }
    val prioritized =
      if (otherArtistTracks.size >= 5) otherArtistTracks.take(12)
      else (otherArtistTracks + tracks).distinctBy { it.id }.take(12)

    val resolved =
      spotifyPlaybackResolver
        .resolveAndFilter(prioritized, hideExplicit)
        .filter { item ->
          item.id != song.id && !SpotifyMapper.isSameCoreSongTitle(item.title, song.song.title)
        }
        .distinctBy { SpotifyMapper.coreTitleKey(it.title) }
    if (resolved.isEmpty()) return null
    return SimilarRecommendation(title = song, items = resolved)
  }

  private suspend fun resolveYouTubeArtist(spotifyArtist: SpotifyArtist): ArtistItem? {
    val results =
      YouTube.search(spotifyArtist.name, YouTube.SearchFilter.FILTER_ARTIST)
        .getOrNull()
        ?.items
        .orEmpty()
        .filterIsInstance<ArtistItem>()
    return results.firstOrNull { SpotifyMapper.hasAcceptableArtistMatch(spotifyArtist.name, it.title) }
  }

  private fun pickDiverseSongSeeds(
    songs: List<Song>,
    preferDifferentFromArtists: Set<String>,
    limit: Int,
  ): List<Song> {
    if (limit <= 0 || songs.isEmpty()) return emptyList()
    val picked = mutableListOf<Song>()
    val usedArtists = mutableSetOf<String>()

    val firstPass =
      songs.shuffled().filter { song ->
        val primary = song.artists.firstOrNull()?.name?.trim()?.lowercase().orEmpty()
        primary.isNotBlank() && primary !in preferDifferentFromArtists
      }
    for (candidate in firstPass) {
      if (picked.size >= limit) break
      val primary = candidate.artists.firstOrNull()?.name?.trim()?.lowercase().orEmpty()
      if (usedArtists.add(primary)) {
        picked.add(candidate)
      }
    }
    if (picked.size < limit) {
      for (candidate in songs.shuffled()) {
        if (picked.size >= limit) break
        if (picked.none { it.id == candidate.id }) {
          val primary = candidate.artists.firstOrNull()?.name?.trim()?.lowercase().orEmpty()
          if (primary.isBlank() || usedArtists.add(primary)) {
            picked.add(candidate)
          }
        }
      }
    }
    return picked
  }

  private suspend inline fun <T> resolveParallel(
    seeds: List<T>,
    crossinline block: suspend (T) -> SimilarRecommendation?,
  ): List<SimilarRecommendation> = coroutineScope {
    seeds
      .map { seed ->
        async {
          try {
            block(seed)
          } catch (_: Exception) {
            null
          }
        }
      }
      .awaitAll()
      .filterNotNull()
  }

  private suspend fun getSpotifyArtistId(artistName: String): String? =
    Spotify.search(artistName, listOf("artist"))
      .getOrNull()
      ?.artists
      ?.items
      ?.firstOrNull { SpotifyMapper.hasAcceptableArtistMatch(artistName, it.name) }
      ?.id

  private suspend fun getSpotifyTrackId(title: String, artist: String?): String? {
    val query = if (!artist.isNullOrBlank()) "$title $artist" else title
    return Spotify.search(query, listOf("track"))
      .getOrNull()
      ?.tracks
      ?.items
      ?.firstOrNull { track ->
        SpotifyMapper.isSameCoreSongTitle(track.name, title) &&
          (artist.isNullOrBlank() ||
            SpotifyMapper.hasAcceptableArtistMatch(
              artist,
              track.artists.joinToString(", ") { it.name },
            ))
      }
      ?.id
  }
}
