package vex.sonance.app.spotify

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Collections
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import vex.sonance.app.constants.HideExplicitKey
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.queues.ExternalRadioBridge
import vex.sonance.app.playback.queues.ExternalRadioResult
import vex.sonance.app.spotify.models.SpotifyArtist
import vex.sonance.app.spotify.models.SpotifyTrack
import vex.sonance.app.spotifyimport.SpotifyImportRepository
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.WatchEndpoint

/**
 * Sources radio, autoplay, and Up-Next queues from Spotify recommendations/related artists/mixes,
 * then resolves each curated Spotify track back into a playable YouTube Music stream via
 * [SpotifyPlaybackResolver].
 */
@Singleton
class SpotifyQueueEngine
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val database: MusicDatabase,
  private val spotifyImportRepository: SpotifyImportRepository,
  private val spotifyPlaybackResolver: SpotifyPlaybackResolver,
) : ExternalRadioBridge {

  private data class CachedSeedContext(
    val seedMetadata: MediaMetadata,
    val seedTrackId: String?,
    val seedArtistIds: List<String>,
    val seedTopTracks: List<SpotifyTrack>,
    val relatedArtists: List<SpotifyArtist>,
    val initialPlaylistIds: List<String>,
    val seedTitleNormalized: String,
    val seedArtistNormalized: String,
  )

  private val seedContextCache =
    Collections.synchronizedMap(
      object : LinkedHashMap<String, CachedSeedContext>(32, 0.75f, true) {
        override fun removeEldestEntry(
          eldest: MutableMap.MutableEntry<String, CachedSeedContext>?
        ): Boolean = size > 32
      }
    )

  override suspend fun loadInitialRadio(
    seed: MediaMetadata?,
    videoId: String?,
    excludeIds: Set<String>,
    limit: Int,
  ): ExternalRadioResult? =
    withContext(Dispatchers.IO) {
      loadRadioPageInternal(
        seed = seed,
        videoId = videoId,
        excludeIds = excludeIds,
        page = 0,
        limit = limit,
      )
    }

  override suspend fun loadNextRadioPage(
    seed: MediaMetadata?,
    videoId: String?,
    excludeIds: Set<String>,
    page: Int,
    limit: Int,
  ): ExternalRadioResult? =
    withContext(Dispatchers.IO) {
      loadRadioPageInternal(
        seed = seed,
        videoId = videoId,
        excludeIds = excludeIds,
        page = page.coerceAtLeast(1),
        limit = limit,
      )
    }

  private suspend fun loadRadioPageInternal(
    seed: MediaMetadata?,
    videoId: String?,
    excludeIds: Set<String>,
    page: Int,
    limit: Int,
  ): ExternalRadioResult? {
    try {
      ensureSessionRestored()
      val resolvedSeed = resolveSeedMetadata(seed, videoId) ?: return null
      val hideExplicit = context.dataStore.get(HideExplicitKey, false)
      val seedContext = getOrBuildSeedContext(resolvedSeed, videoId) ?: return null

      val candidates =
        collectSpotifyCandidates(
          seedContext = seedContext,
          page = page,
          targetCount = (limit * 2).coerceAtLeast(24),
        )
      if (candidates.isEmpty()) return null

      val filteredCandidates =
        filterCandidateTracks(
          tracks = candidates,
          seedTitleNormalized = seedContext.seedTitleNormalized,
          seedArtistNormalized = seedContext.seedArtistNormalized,
          hideExplicit = hideExplicit,
        ).take(limit)
      if (filteredCandidates.isEmpty()) return null

      val resolvedYouTubeTracks =
        spotifyPlaybackResolver.resolveAndFilter(filteredCandidates, hideExplicit)
      val playableItems =
        resolvedYouTubeTracks
          .filter { item ->
            item.id !in excludeIds &&
              !(normalizeKey(item.title) == seedContext.seedTitleNormalized &&
                normalizeKey(item.artists.firstOrNull()?.name.orEmpty()) ==
                  seedContext.seedArtistNormalized)
          }
          .distinctBy { it.id }
          .map { it.toMediaItem() }

      if (playableItems.isEmpty()) return null

      val hasMore =
        page < MAX_SPOTIFY_RADIO_PAGES &&
          (seedContext.relatedArtists.size > (page + 1) * RELATED_ARTISTS_PER_PAGE ||
            seedContext.initialPlaylistIds.isNotEmpty() ||
            Spotify.isAuthenticated())

      return ExternalRadioResult(
        title = resolvedSeed.title.ifBlank { null },
        seedItem = resolvedSeed.toMediaItem(),
        items = playableItems,
        hasMore = hasMore,
      )
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      return null
    }
  }

  private suspend fun ensureSessionRestored() {
    if (!Spotify.isAuthenticated()) {
      runCatching { spotifyImportRepository.restoreSession() }
    }
  }

  private suspend fun resolveSeedMetadata(seed: MediaMetadata?, videoId: String?): MediaMetadata? {
    if (seed != null && seed.title.isNotBlank()) return seed
    val cleanId = videoId?.takeIf { it.isNotBlank() && !it.startsWith("addon_") } ?: return seed
    database.getSongById(cleanId)?.toMediaMetadata()?.let { return it }
    return runCatching {
        val nextItems = YouTube.next(WatchEndpoint(videoId = cleanId)).getOrNull()?.items.orEmpty()
        (nextItems.firstOrNull { it.id == cleanId } ?: nextItems.firstOrNull())?.toMediaMetadata()
      }
      .getOrNull()
  }

  private suspend fun getOrBuildSeedContext(
    seed: MediaMetadata,
    videoId: String?,
  ): CachedSeedContext? {
    val cleanTitle = cleanTitleForSearch(seed.title)
    val cleanArtist =
      seed.artists.firstOrNull()?.name?.replace(" - Topic", "")?.trim().orEmpty()
    if (cleanTitle.isBlank() && cleanArtist.isBlank()) return null

    val cacheKey = "${videoId ?: seed.id}|${cleanTitle.lowercase()}|${cleanArtist.lowercase()}"
    seedContextCache[cacheKey]?.let { return it }

    val primaryQuery = listOf(cleanTitle, cleanArtist).filter { it.isNotBlank() }.joinToString(" ")
    val primarySearch = Spotify.search(primaryQuery, limit = 10).getOrNull()

    val wantedArtists =
      seed.artists.map { it.name.replace(" - Topic", "").trim() }.filter { it.isNotBlank() }
    val matchedTrack =
      pickBestSpotifyTrack(
        tracks = primarySearch?.tracks?.items.orEmpty(),
        targetTitle = cleanTitle,
        targetArtists = wantedArtists,
        durationSec = seed.duration,
      )
    var artistIds =
      matchedTrack?.artists?.mapNotNull { it.id?.takeIf(String::isNotBlank) }.orEmpty()
    var playlistIds =
      primarySearch?.playlists?.items?.mapNotNull { it.id.takeIf(String::isNotBlank) }.orEmpty()

    if (artistIds.isEmpty()) {
      artistIds =
        primarySearch
          ?.artists
          ?.items
          ?.filter { SpotifyMapper.hasAcceptableArtistMatch(cleanArtist, it.name) }
          ?.mapNotNull { it.id.takeIf(String::isNotBlank) }
          .orEmpty()
    }
    if (artistIds.isEmpty() && cleanArtist.isNotBlank()) {
      val artistSearch = Spotify.search(cleanArtist, limit = 5).getOrNull()
      artistIds =
        artistSearch
          ?.artists
          ?.items
          ?.filter { SpotifyMapper.hasAcceptableArtistMatch(cleanArtist, it.name) }
          ?.mapNotNull { it.id.takeIf(String::isNotBlank) }
          .orEmpty()
      if (playlistIds.isEmpty()) {
        playlistIds =
          artistSearch?.playlists?.items?.mapNotNull { it.id.takeIf(String::isNotBlank) }.orEmpty()
      }
    }

    val primaryArtistId = artistIds.firstOrNull()
    val (seedTopTracks, relatedArtists) =
      if (primaryArtistId != null) {
        Spotify.artistTopAndRelated(primaryArtistId).getOrNull() ?: (emptyList<SpotifyTrack>() to emptyList())
      } else {
        emptyList<SpotifyTrack>() to emptyList()
      }

    if (playlistIds.isEmpty()) {
      val radioQuery =
        if (cleanArtist.isNotBlank()) "$cleanTitle $cleanArtist Radio" else "$cleanTitle Radio"
      playlistIds =
        Spotify.search(radioQuery, limit = 5)
          .getOrNull()
          ?.playlists
          ?.items
          ?.mapNotNull { it.id.takeIf(String::isNotBlank) }
          .orEmpty()
    }

    if (matchedTrack == null && artistIds.isEmpty() && playlistIds.isEmpty()) return null

    val built =
      CachedSeedContext(
        seedMetadata = seed,
        seedTrackId = matchedTrack?.id?.takeIf(String::isNotBlank),
        seedArtistIds = artistIds,
        seedTopTracks = seedTopTracks,
        relatedArtists = relatedArtists,
        initialPlaylistIds = playlistIds,
        seedTitleNormalized = normalizeKey(cleanTitle),
        seedArtistNormalized = normalizeKey(cleanArtist),
      )
    seedContextCache[cacheKey] = built
    return built
  }

  private suspend fun collectSpotifyCandidates(
    seedContext: CachedSeedContext,
    page: Int,
    targetCount: Int,
  ): List<SpotifyTrack> = coroutineScope {
    val recDeferred =
      if (Spotify.isAuthenticated() && (seedContext.seedTrackId != null || seedContext.seedArtistIds.isNotEmpty())) {
        async {
          withTimeoutOrNull(3_500L) {
            Spotify.recommendations(
                seedTrackIds = listOfNotNull(seedContext.seedTrackId),
                seedArtistIds = seedContext.seedArtistIds.take(2),
                limit = targetCount,
              )
              .getOrNull()
              ?.tracks
              .orEmpty()
          }.orEmpty()
        }
      } else {
        null
      }

    val relatedBatch = selectRelatedArtistsForPage(seedContext.relatedArtists, page)
    val relatedTrackLists =
      relatedBatch
        .map { artist ->
          async {
            Spotify.artistTopTracks(artist.id).getOrNull()?.tracks.orEmpty()
          }
        }
        .awaitAll()

    val recommendations = recDeferred?.await().orEmpty()
    val interleaved = mutableListOf<SpotifyTrack>()
    interleaved.addAll(recommendations)

    // Interleave related artists round-robin so consecutive tracks stay varied.
    val maxPerArtist = relatedTrackLists.maxOfOrNull { it.size } ?: 0
    for (i in 0 until maxPerArtist) {
      relatedTrackLists.forEach { list ->
        list.getOrNull(i)?.let(interleaved::add)
      }
    }

    if (page == 0 && seedContext.seedTopTracks.isNotEmpty()) {
      interleaved.addAll(seedContext.seedTopTracks.take(3))
    }

    if (interleaved.size < targetCount && seedContext.initialPlaylistIds.isNotEmpty()) {
      val playlistId = seedContext.initialPlaylistIds[page % seedContext.initialPlaylistIds.size]
      val playlistTracks =
        Spotify.playlistTracks(
            playlistId = playlistId,
            limit = 30,
            offset = (page / seedContext.initialPlaylistIds.size.coerceAtLeast(1)) * 20,
          )
          .getOrNull()
          ?.items
          ?.mapNotNull { it.track }
          .orEmpty()
      interleaved.addAll(playlistTracks)
    }

    interleaved
  }

  private fun selectRelatedArtistsForPage(
    relatedArtists: List<SpotifyArtist>,
    page: Int,
  ): List<SpotifyArtist> {
    if (relatedArtists.isEmpty()) return emptyList()
    val start = (page * RELATED_ARTISTS_PER_PAGE) % relatedArtists.size
    return List(minOf(RELATED_ARTISTS_PER_PAGE, relatedArtists.size)) { offset ->
      relatedArtists[(start + offset) % relatedArtists.size]
    }.distinctBy { it.id }
  }

  private fun filterCandidateTracks(
    tracks: List<SpotifyTrack>,
    seedTitleNormalized: String,
    seedArtistNormalized: String,
    hideExplicit: Boolean,
  ): List<SpotifyTrack> {
    val seenIds = HashSet<String>()
    val seenKeys = HashSet<String>()
    return tracks.filter { track ->
      if (track.isLocal || track.name.isBlank()) return@filter false
      if (hideExplicit && track.explicit) return@filter false
      val normTitle = normalizeKey(track.name)
      val normArtist = normalizeKey(track.artists.firstOrNull()?.name.orEmpty())
      if (normTitle.isEmpty()) return@filter false
      if (
        normTitle == seedTitleNormalized &&
          (seedArtistNormalized.isEmpty() || normArtist == seedArtistNormalized)
      ) {
        return@filter false
      }
      val key = "$normTitle|$normArtist"
      if (track.id.isNotBlank() && !seenIds.add(track.id)) return@filter false
      seenKeys.add(key)
    }
  }

  private fun pickBestSpotifyTrack(
    tracks: List<SpotifyTrack>,
    targetTitle: String,
    targetArtists: List<String>,
    durationSec: Int,
  ): SpotifyTrack? {
    if (tracks.isEmpty()) return null
    val targetArtist = targetArtists.joinToString(" ")
    val precomputed =
      SpotifyMapper.precompute(
        title = targetTitle,
        artist = targetArtist,
        durationMs = durationSec.coerceAtLeast(0) * 1000,
      )
    val best =
      tracks
        .asSequence()
        .filter { track ->
          val trackArtists = track.artists.map { it.name }
          val trackArtistJoined = trackArtists.joinToString(" ")
          SpotifyMapper.hasAcceptableTitleMatch(
            spotifyTitle = targetTitle,
            candidateTitle = track.name,
            candidateArtist = trackArtistJoined,
            spotifyArtist = targetArtists.joinToString(" "),
          ) &&
            SpotifyMapper.hasAcceptableArtistsMatch(
              wantedArtists = targetArtists,
              candidateArtists = trackArtists,
              candidateTitle = track.name,
            ) &&
            !SpotifyMapper.hasVariantCueMismatch(targetTitle, track.name) &&
            SpotifyMapper.isAcceptableDuration(track.durationMs, durationSec.takeIf { it > 0 })
        }
        .map { track ->
          val trackArtist = track.artists.joinToString(" ") { it.name }
          val score =
            SpotifyMapper.matchScorePrecomputed(
              precomputed = precomputed,
              candidateTitle = track.name,
              candidateArtist = trackArtist,
              candidateDurationSec = track.durationMs / 1000,
            ) +
              SpotifyMapper.renditionScoreAdjustment(
                spotifyTitle = targetTitle,
                candidateTitle = track.name,
                spotifyDurationMs = track.durationMs,
                candidateDurationSec = durationSec.takeIf { it > 0 },
              )
          track to score
        }
        .filter { it.second >= 0.45 }
        .maxByOrNull { it.second }
    return best?.first
  }

  private fun cleanTitleForSearch(title: String): String =
    title.replace(TITLE_NOISE_REGEX, "").replace(MULTI_SPACE_REGEX, " ").trim()

  private fun normalizeKey(text: String): String =
    cleanTitleForSearch(text).lowercase()

  companion object {
    private const val RELATED_ARTISTS_PER_PAGE = 5
    private const val MAX_SPOTIFY_RADIO_PAGES = 8
    private val MULTI_SPACE_REGEX = Regex("""\s+""")
    private val TITLE_NOISE_REGEX =
      Regex(
        """(?i)\((?:official\s*(?:music\s*)?(?:video|audio)|lyrics?|lyric\s*video|visualizer)\)|\[(?:official\s*(?:music\s*)?(?:video|audio)|lyrics?|hd|4k)\]"""
      )
  }
}
