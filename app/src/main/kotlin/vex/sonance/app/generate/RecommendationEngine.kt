package vex.sonance.app.generate

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.daos.RecommendationExclusionDao
import vex.sonance.app.db.daos.SongPlayStatsDao
import vex.sonance.app.db.entities.SongPlayStatsEntity
import vex.sonance.app.utils.lastfm.LastFmTasteApi
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.SongItem

const val SIMILAR_TRACK_BONUS = 2.0f
const val SIMILAR_ARTIST_BONUS = 1.0f
const val TAG_MATCH_BONUS = 1.5f
const val GENRE_MATCH_BONUS = 1.0f

fun scoreCandidateWithExternals(
  baseScore: Float,
  isSimilarTrack: Boolean = false,
  isSimilarArtist: Boolean = false,
  matchesTopGenre: Boolean = false,
  matchesGenrePreference: Boolean = false,
): Float {
  var score = baseScore
  if (isSimilarTrack) score += SIMILAR_TRACK_BONUS
  if (isSimilarArtist) score += SIMILAR_ARTIST_BONUS
  if (matchesTopGenre) score += TAG_MATCH_BONUS
  if (matchesGenrePreference) score += GENRE_MATCH_BONUS
  return score
}

/**
 * Hybrid recommendation engine combining local listening stats, Last.fm taste/similarity signals,
 * genre weights, and YouTube Music expansion.
 */
@Singleton
open class RecommendationEngine
@Inject
constructor(
  private val songPlayStatsDao: SongPlayStatsDao,
  private val recommendationExclusionDao: RecommendationExclusionDao,
  private val tasteProfileProvider: TasteProfileProvider,
  private val lastFmTasteApi: LastFmTasteApi,
  private val genresRepository: GenresRepository? = null,
  private val database: MusicDatabase? = null,
) : LocalTasteEngine(songPlayStatsDao, recommendationExclusionDao, database) {
  var allowNullDatabaseForTesting: Boolean = false

  private data class ExternalSignals(
    val similarTrackKeys: Set<String> = emptySet(),
    val similarArtistNames: Set<String> = emptySet(),
    val externalCandidates: List<SongItem> = emptyList(),
  )

  override suspend fun generate(count: Int): Result<String> =
    withContext(Dispatchers.IO) {
      try {
        val context =
          loadSeedContext().getOrElse {
            return@withContext Result.failure(it)
          }
        val userTopGenres = loadUserTopGenres()
        val externalSignals =
          fetchExternalSignals(context.eligibleSeeds.take(3), context.exclusions)
        val localCandidates =
          context.eligibleSeeds
            .mapNotNull { it.videoId }
            .distinct()
            .take(5)
            .flatMap { fetchYouTubeCandidates(it) }

        val maxCandidatesToScore = (count * 3).coerceAtLeast(30)
        val combinedCandidates =
          deduplicateCandidates(
            externalCandidates = externalSignals.externalCandidates,
            localCandidates = localCandidates,
            exclusions = context.exclusions,
            limit = maxCandidatesToScore,
          )

        val sortedSongs =
          rankCandidates(
            candidates = combinedCandidates,
            context = context,
            externalSignals = externalSignals,
            userTopGenres = userTopGenres,
          )

        val finalSongs =
          if (sortedSongs.size >= 5) {
            sortedSongs.take(count)
          } else {
            val localFallbackItems = buildLocalFallbackSongs(context.eligibleSeeds, count)
            (sortedSongs + localFallbackItems).distinctBy { it.id }.take(count)
          }

        if (finalSongs.isEmpty()) {
          return@withContext super.generate(count)
        }

        if (database == null && !allowNullDatabaseForTesting) {
          return@withContext Result.failure(
            IllegalStateException("Database not available to persist playlist")
          )
        }

        val playlistId = "local_taste_${System.currentTimeMillis()}"
        val playlistName = "Taste Mix (${context.timeOfDay.replaceFirstChar { it.uppercase() }})"
        persistPlaylist(playlistId, playlistName, finalSongs)

        Result.success(playlistId)
      } catch (e: Exception) {
        if (e is CancellationException) throw e
        Timber.e(e, "RecommendationEngine generation failed, attempting local fallback")
        super.generate(count)
      }
    }

  private suspend fun loadUserTopGenres(): Set<String> = buildSet {
    runCatching { tasteProfileProvider.get() }
      .getOrNull()
      ?.topGenres
      ?.forEach { add(it.lowercase()) }
    genresRepository?.let { repo ->
      runCatching { repo.topGenres(15).forEach { add(it.genre.lowercase()) } }
    }
  }

  private suspend fun fetchExternalSignals(
    topSeeds: List<SongPlayStatsEntity>,
    exclusions: Set<String>,
  ): ExternalSignals {
    val similarTrackKeys = mutableSetOf<String>()
    val similarArtistNames = mutableSetOf<String>()
    val externalCandidates = mutableListOf<SongItem>()

    try {
      coroutineScope {
        val results =
          topSeeds
            .map { seed ->
              async {
                val tracks =
                  lastFmTasteApi.getSimilarTracks(seed.artist, seed.title).getOrNull().orEmpty()
                val artists = lastFmTasteApi.getSimilarArtists(seed.artist).getOrNull().orEmpty()
                tracks to artists
              }
            }
            .map { it.await() }

        for ((tracks, artists) in results) {
          tracks.forEach { similarTrackKeys.add(trackKeyOf(it.name, it.artist)) }
          artists.forEach { similarArtistNames.add(it.name.trim().lowercase()) }

          for (track in tracks.take(5)) {
            if (trackKeyOf(track.name, track.artist) in exclusions) continue
            resolveYouTubeSong("${track.artist} ${track.name}")?.let(externalCandidates::add)
          }
        }
      }
    } catch (e: Exception) {
      Timber.d(e, "External signal expansion failed, falling back to local seeds")
    }

    return ExternalSignals(similarTrackKeys, similarArtistNames, externalCandidates)
  }

  private suspend fun resolveYouTubeSong(query: String): SongItem? {
    val searchResult = runCatching {
      YouTube.search(query = query, filter = YouTube.SearchFilter.FILTER_SONG).getOrNull()
    }
      .getOrNull()
    return searchResult?.items?.filterIsInstance<SongItem>()?.firstOrNull()
  }

  private fun deduplicateCandidates(
    externalCandidates: List<SongItem>,
    localCandidates: List<SongItem>,
    exclusions: Set<String>,
    limit: Int,
  ): List<SongItem> {
    val seenKeys = exclusions.toMutableSet()
    return (externalCandidates + localCandidates)
      .distinctBy { it.id }
      .filter { songItem ->
        val artistName = songItem.artists.joinToString(", ") { it.name }.trim()
        seenKeys.add(trackKeyOf(songItem.title, artistName))
      }
      .take(limit)
  }

  private suspend fun rankCandidates(
    candidates: List<SongItem>,
    context: TasteSeedContext,
    externalSignals: ExternalSignals,
    userTopGenres: Set<String>,
  ): List<SongItem> {
    val candidateKeys = candidates.map { songItem ->
      val artistName = songItem.artists.joinToString(", ") { it.name }.trim()
      trackKeyOf(songItem.title, artistName)
    }
    val statsByKey = songPlayStatsDao.findByKeys(candidateKeys).associateBy { it.trackKey }
    val genresByArtist = resolveArtistGenres(candidates)

    return candidates
      .map { songItem ->
        val artistName = songItem.artists.joinToString(", ") { it.name }.trim()
        val key = trackKeyOf(songItem.title, artistName)
        val localStats = statsByKey[key]
        val baseScore =
          localStats?.let { scoreStats(it, context.likedKeys, context.timeOfDay) } ?: 5.0f

        val leadArtist = songItem.artists.firstOrNull()?.name?.trim()?.lowercase().orEmpty()
        val candidateGenres = genresByArtist[leadArtist].orEmpty()
        val hasGenreIntersection =
          userTopGenres.isNotEmpty() && candidateGenres.any { it.lowercase() in userTopGenres }

        val matchesGenrePref =
          userTopGenres.isNotEmpty() &&
            (hasGenreIntersection ||
              userTopGenres.any { genre ->
                val regex = "\\b${Regex.escape(genre)}\\b".toRegex(RegexOption.IGNORE_CASE)
                regex.containsMatchIn(songItem.title) || regex.containsMatchIn(artistName)
              })

        val score =
          scoreCandidateWithExternals(
            baseScore = baseScore,
            isSimilarTrack = key in externalSignals.similarTrackKeys,
            isSimilarArtist = artistName.lowercase() in externalSignals.similarArtistNames,
            matchesTopGenre = hasGenreIntersection,
            matchesGenrePreference = matchesGenrePref,
          )
        songItem to score
      }
      .sortedByDescending { it.second }
      .map { it.first }
  }

  private suspend fun resolveArtistGenres(candidates: List<SongItem>): Map<String, List<String>> {
    val repo = genresRepository ?: return emptyMap()
    val distinctArtists =
      candidates
        .mapNotNull { it.artists.firstOrNull()?.name?.trim()?.takeIf { name -> name.isNotBlank() } }
        .distinct()
    if (distinctArtists.isEmpty()) return emptyMap()

    return withTimeoutOrNull(2000L) {
      coroutineScope {
        distinctArtists
          .map { artist ->
            async {
              val genres = runCatching {
                repo.genresForTrack("track|${artist.lowercase()}")
              }
                .getOrDefault(emptyList())
              artist.lowercase() to genres
            }
          }
          .map { it.await() }
          .toMap()
      }
    } ?: emptyMap()
  }
}
