/*
 * EchoMusic (2026)
 * © Chartreux Westia — github.com/koiverse
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package vex.sonance.app.spotifyimport

import android.content.Context
import androidx.datastore.preferences.core.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDateTime
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import timber.log.Timber
import vex.sonance.app.R
import vex.sonance.app.constants.SpotifyAccessTokenExpiresAtKey
import vex.sonance.app.constants.SpotifyAccessTokenKey
import vex.sonance.app.constants.SpotifyAccountAvatarUrlKey
import vex.sonance.app.constants.SpotifyAccountNameKey
import vex.sonance.app.constants.SpotifySpDcKey
import vex.sonance.app.constants.SpotifySpKeyKey
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.PlaylistEntity
import vex.sonance.app.db.entities.PlaylistSong
import vex.sonance.app.db.entities.PlaylistSongMap
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.spotify.Spotify
import vex.sonance.app.spotify.SpotifyAuth
import vex.sonance.app.spotify.SpotifyLiveStore
import vex.sonance.app.spotify.SpotifyMapper
import vex.sonance.app.spotify.models.SpotifyPlaylist
import vex.sonance.app.spotify.models.SpotifyPlaylistTracksRef
import vex.sonance.app.spotify.models.SpotifyTrack
import vex.sonance.app.utils.clearWebAuthSession
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.reportException
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.SongItem

/**
 * Coordinates Spotify cookie authentication, library discovery, track-to-YouTube matching, and
 * local playlist mirroring.
 */
@Singleton
class SpotifyImportRepository
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val database: MusicDatabase,
  private val spotifyLiveStore: SpotifyLiveStore,
) {
  private val mapperMutex = Mutex()

  suspend fun addSongToSpotify(
    playlistId: String,
    title: String,
    artist: String?,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        ensureAuthenticated()
        val cleanTitle = title.replace(TITLE_NOISE_REGEX, "").trim()
        val query = if (!artist.isNullOrBlank()) "$cleanTitle $artist" else cleanTitle
        Timber.d("addSongToSpotify: Searching track on Spotify with query: $query")

        val searchResult = spotifyCallWithTokenRetry {
          Spotify.search(query, listOf("track"), limit = 5).getOrThrow()
        }
        val track =
          searchResult.tracks?.items?.firstOrNull()
            ?: throw IllegalStateException("Lagu \"$title\" tidak ditemukan di katalog Spotify")

        val trackUri = "spotify:track:${track.id}"
        if (playlistId == "SPOTIFY_LIKED_SONGS" || playlistId == "liked") {
          spotifyCallWithTokenRetry { Spotify.addToLibrary(listOf(trackUri)).getOrThrow() }
          spotifyLiveStore.invalidatePlaylist("liked")
          spotifyLiveStore.invalidatePlaylist("SPOTIFY_LIKED_SONGS")
        } else {
          val targetId = playlistId.removePrefix("SPOTIFY_PLAYLIST_")
          spotifyCallWithTokenRetry {
            Spotify.addTracksToPlaylist(targetId, listOf(trackUri)).getOrThrow()
          }
          invalidatePlaylistCachePreservingCount(targetId, playlistId)
        }

        track.name
      }
    }

  suspend fun fetchAllSpotifyPlaylistsFast(): List<SpotifyPlaylist> =
    withContext(Dispatchers.IO) {
      ensureAuthenticated()
      val allPlaylists = fetchPlaylistPages(enrichCounts = false)
      val enriched = spotifyLiveStore.applyCachedCounts(allPlaylists)
      spotifyLiveStore.cachedPlaylists = enriched
      enriched
    }

  suspend fun hydrateMissingPlaylistCounts(
    playlists: List<SpotifyPlaylist>,
    onCountResolved: (playlistId: String, total: Int) -> Unit,
  ) =
    withContext(Dispatchers.IO) {
      val missingIds =
        playlists.filter { (it.tracks?.total ?: 0) <= 0 }.map { it.id }.distinct()
      if (missingIds.isEmpty()) return@withContext

      val semaphore = Semaphore(4)
      var updatedAny = false
      coroutineScope {
        missingIds
          .map { id ->
            async {
              semaphore.withPermit {
                val fromDetail =
                  runCatching { spotifyCallWithTokenRetry { Spotify.playlist(id).getOrThrow() } }
                    .getOrNull()
                    ?.tracks
                    ?.total
                    ?.takeIf { it > 0 }
                val total = fromDetail ?: playlistTrackCount(id)?.takeIf { it > 0 }
                if (total != null) {
                  spotifyLiveStore.updateCachedPlaylistCount(id, total)
                  updatedAny = true
                  onCountResolved(id, total)
                }
              }
            }
          }
          .awaitAll()
      }
      if (updatedAny) {
        spotifyLiveStore.persistSnapshotNow()
      }
    }

  suspend fun restoreSession(): SpotifyImportSession =
    withContext(Dispatchers.IO) {
      val prefs = context.dataStore.data.first()
      val token = prefs[SpotifyAccessTokenKey].orEmpty()
      val expiresAt = prefs[SpotifyAccessTokenExpiresAtKey] ?: 0L

      if (token.isNotBlank() && expiresAt > System.currentTimeMillis() + TOKEN_EXPIRY_GRACE_MS) {
        Spotify.isUserSessionToken = true
        Spotify.accessToken = token
        return@withContext SpotifyImportSession(
          isAuthenticated = true,
          accountName = prefs[SpotifyAccountNameKey].orEmpty(),
          accountAvatarUrl = prefs[SpotifyAccountAvatarUrlKey],
        )
      }

      val spDc = prefs[SpotifySpDcKey].orEmpty()
      if (spDc.isBlank()) return@withContext SpotifyImportSession()

      refreshAccessToken(spDc = spDc, spKey = prefs[SpotifySpKeyKey].orEmpty())
        .fold(
          onSuccess = { readAuthenticatedSessionFromPrefs() },
          onFailure = {
            if (it is CancellationException) throw it
            reportException(it)
            SpotifyImportSession()
          },
        )
    }

  suspend fun connectWithCookies(spDc: String, spKey: String): SpotifyImportSession =
    withContext(Dispatchers.IO) {
      context.dataStore.edit { prefs ->
        prefs[SpotifySpDcKey] = spDc
        if (spKey.isNotBlank()) prefs[SpotifySpKeyKey] = spKey else prefs.remove(SpotifySpKeyKey)
      }
      refreshAccessToken(spDc = spDc, spKey = spKey).getOrThrow()
      readAuthenticatedSessionFromPrefs()
    }

  suspend fun logout() {
    withContext(Dispatchers.IO) {
      context.dataStore.edit { prefs ->
        prefs.remove(SpotifySpDcKey)
        prefs.remove(SpotifySpKeyKey)
        prefs.remove(SpotifyAccessTokenKey)
        prefs.remove(SpotifyAccessTokenExpiresAtKey)
        prefs.remove(SpotifyAccountNameKey)
        prefs.remove(SpotifyAccountAvatarUrlKey)
      }
      Spotify.accessToken = null
      runCatching { clearWebAuthSession(context) }.onFailure(::reportException)
    }
  }

  suspend fun loadSources(): List<SpotifyImportSource> =
    withContext(Dispatchers.IO) {
      ensureAuthenticated()
      refreshProfile()

      val likedSongs = spotifyCallWithTokenRetry {
        Spotify.likedSongs(limit = 1, offset = 0).getOrThrow()
      }
      val playlists = fetchPlaylistPages(enrichCounts = true)

      buildList {
        add(
          SpotifyImportSource.LikedSongs(
            title = context.getString(R.string.spotify_liked_songs),
            trackCount = likedSongs.total,
          )
        )
        playlists.filter { it.id.isNotBlank() }.forEach { add(SpotifyImportSource.Playlist(it)) }
      }
    }

  suspend fun addPlaylistByUrl(url: String): SpotifyImportSource.Playlist =
    withContext(Dispatchers.IO) {
      val playlistId =
        parsePlaylistId(url)
          ?: throw IllegalArgumentException(
            context.getString(R.string.spotify_invalid_playlist_link)
          )
      ensureAuthenticated()

      val playlist = spotifyCallWithTokenRetry { Spotify.playlist(playlistId).getOrThrow() }
      val resolved =
        if (playlist.tracks?.total != null) {
          playlist
        } else {
          playlistTrackCount(playlist.id)?.let { count ->
            playlist.copy(tracks = SpotifyPlaylistTracksRef(total = count))
          } ?: playlist
        }
      SpotifyImportSource.Playlist(resolved)
    }

  suspend fun importSources(
    sources: List<SpotifyImportSource>,
    onProgress: (SpotifyImportProgressUi) -> Unit,
  ): SpotifyImportSummaryUi =
    withContext(Dispatchers.IO) {
      ensureAuthenticated()
      val summaries = sources.mapIndexed { sourceIndex, source ->
        importSingleSource(
          source = source,
          sourceIndex = sourceIndex,
          totalSources = sources.size,
          onProgress = onProgress,
        )
      }
      SpotifyImportSummaryUi(summaries)
    }

  suspend fun syncPlaylistFast(localPlaylistId: String) =
    withContext(Dispatchers.IO) {
      ensureAuthenticated()
      val source = resolveSyncSource(localPlaylistId) ?: return@withContext

      val remoteTracks = fetchAllTracks(source)
      Timber.d("SyncPlaylist: Fetched ${remoteTracks.size} tracks from Spotify")
      val existingSongs = database.playlistSongs(localPlaylistId).first()

      val finalTracks = remoteTracks.mapIndexedNotNull { index, track ->
        findExistingTrackMatch(track, existingSongs)?.song?.toMediaMetadata()
          ?: run {
            Timber.d("SyncPlaylist: Searching for new track ${track.name}")
            matchTrack(track, index)?.metadata?.also {
              Timber.d("SyncPlaylist: Found match for ${track.name}")
            }
              ?: run {
                Timber.e("SyncPlaylist: Failed to find match for ${track.name}")
                null
              }
          }
      }

      Timber.d("SyncPlaylist: Final tracks count: ${finalTracks.size}")
      mirrorPlaylist(source, finalTracks)
    }

  private fun invalidatePlaylistCachePreservingCount(targetId: String, playlistId: String) {
    val previousCount = spotifyLiveStore.getTotalCount(targetId)
    spotifyLiveStore.invalidatePlaylist(targetId)
    spotifyLiveStore.invalidatePlaylist(playlistId)
    if (previousCount != null) {
      spotifyLiveStore.updateCachedPlaylistCount(targetId, previousCount + 1)
    }
  }

  private suspend fun readAuthenticatedSessionFromPrefs(): SpotifyImportSession {
    val prefs = context.dataStore.data.first()
    return SpotifyImportSession(
      isAuthenticated = true,
      accountName = prefs[SpotifyAccountNameKey].orEmpty(),
      accountAvatarUrl = prefs[SpotifyAccountAvatarUrlKey],
    )
  }

  private suspend fun resolveSyncSource(localPlaylistId: String): SpotifyImportSource? =
    when {
      localPlaylistId == "SPOTIFY_LIKED_SONGS" -> SpotifyImportSource.LikedSongs("Liked Songs", 0)
      localPlaylistId.startsWith("SPOTIFY_PLAYLIST_") -> {
        val spotifyId = localPlaylistId.removePrefix("SPOTIFY_PLAYLIST_")
        val playlist = spotifyCallWithTokenRetry { Spotify.playlist(spotifyId).getOrThrow() }
        SpotifyImportSource.Playlist(playlist)
      }
      else -> null
    }

  private fun findExistingTrackMatch(
    track: SpotifyTrack,
    existingSongs: List<PlaylistSong>,
  ): PlaylistSong? {
    val spotifyArtist = track.artists.joinToString(" ") { it.name }
    return existingSongs.find { entry ->
      val candidateArtist = entry.song.artists.joinToString(" ") { it.name }
      SpotifyMapper.matchScore(
        spotifyTitle = track.name,
        spotifyArtist = spotifyArtist,
        spotifyDurationMs = track.durationMs,
        candidateTitle = entry.song.song.title,
        candidateArtist = candidateArtist,
        candidateDurationSec = entry.song.song.duration,
      ) > 0.80 &&
        SpotifyMapper.hasAcceptableTitleMatch(
          spotifyTitle = track.name,
          candidateTitle = entry.song.song.title,
          candidateArtist = candidateArtist,
        )
    }
  }

  private suspend fun importSingleSource(
    source: SpotifyImportSource,
    sourceIndex: Int,
    totalSources: Int,
    onProgress: (SpotifyImportProgressUi) -> Unit,
  ): SpotifyImportSourceSummaryUi {
    emitProgress(
      sourceTitle = source.title,
      completedSources = sourceIndex,
      totalSources = totalSources,
      matchedTracks = 0,
      totalTracks = source.trackCount ?: 0,
      onProgress = onProgress,
    )

    val tracks = fetchAllTracks(source)
    if (tracks.isEmpty()) {
      mirrorPlaylist(source, emptyList())
      emitProgress(
        sourceTitle = source.title,
        completedSources = sourceIndex + 1,
        totalSources = totalSources,
        matchedTracks = 0,
        totalTracks = 0,
        onProgress = onProgress,
      )
      return SpotifyImportSourceSummaryUi(
        title = source.title,
        totalTracks = 0,
        importedTracks = 0,
        failedTracks = 0,
      )
    }

    val matched =
      matchTracks(
        sourceIndex = sourceIndex,
        sourceCount = totalSources,
        sourceTitle = source.title,
        tracks = tracks,
        onProgress = onProgress,
      )

    mirrorPlaylist(source, matched.map { it.metadata })
    emitProgress(
      sourceTitle = source.title,
      completedSources = sourceIndex + 1,
      totalSources = totalSources,
      matchedTracks = matched.size,
      totalTracks = tracks.size,
      percentOverride = progressPercent(sourceIndex + 1, totalSources, 0, 0),
      onProgress = onProgress,
    )

    return SpotifyImportSourceSummaryUi(
      title = source.title,
      totalTracks = tracks.size,
      importedTracks = matched.size,
      failedTracks = tracks.size - matched.size,
    )
  }

  private fun emitProgress(
    sourceTitle: String,
    completedSources: Int,
    totalSources: Int,
    matchedTracks: Int,
    totalTracks: Int,
    percentOverride: Int? = null,
    onProgress: (SpotifyImportProgressUi) -> Unit,
  ) {
    onProgress(
      SpotifyImportProgressUi(
        sourceTitle = sourceTitle,
        completedSources = completedSources,
        totalSources = totalSources,
        matchedTracks = matchedTracks,
        totalTracks = totalTracks,
        percent =
          percentOverride
            ?: progressPercent(completedSources, totalSources, matchedTracks, totalTracks),
      )
    )
  }

  private suspend fun ensureAuthenticated() {
    val prefs = context.dataStore.data.first()
    val token = prefs[SpotifyAccessTokenKey].orEmpty()
    val expiresAt = prefs[SpotifyAccessTokenExpiresAtKey] ?: 0L
    if (token.isNotBlank() && expiresAt > System.currentTimeMillis() + TOKEN_EXPIRY_GRACE_MS) {
      Spotify.isUserSessionToken = true
      Spotify.accessToken = token
      return
    }

    val spDc = prefs[SpotifySpDcKey].orEmpty()
    if (spDc.isBlank()) {
      throw IllegalStateException(context.getString(R.string.spotify_not_connected))
    }
    refreshAccessToken(spDc = spDc, spKey = prefs[SpotifySpKeyKey].orEmpty()).getOrThrow()
  }

  suspend fun <T> withTokenRetry(block: suspend () -> T): T = spotifyCallWithTokenRetry(block)

  private suspend fun refreshAccessToken(spDc: String, spKey: String): Result<Unit> =
    SpotifyAuth.fetchAccessToken(spDc = spDc, spKey = spKey).mapCatching { token ->
      val hasSavedName = !context.dataStore.data.first()[SpotifyAccountNameKey].isNullOrBlank()
      Spotify.isUserSessionToken = true
      Spotify.accessToken = token.accessToken
      context.dataStore.edit { prefs ->
        prefs[SpotifyAccessTokenKey] = token.accessToken
        prefs[SpotifyAccessTokenExpiresAtKey] = token.accessTokenExpirationTimestampMs
      }
      if (!hasSavedName) {
        refreshProfile()
      }
    }

  private suspend fun refreshProfile() {
    Spotify.me()
      .onSuccess { user ->
        context.dataStore.edit { prefs ->
          prefs[SpotifyAccountNameKey] = user.displayName.orEmpty()
          user.images.firstOrNull()?.url?.let { prefs[SpotifyAccountAvatarUrlKey] = it }
            ?: prefs.remove(SpotifyAccountAvatarUrlKey)
        }
      }
      .onFailure { error ->
        if (error is CancellationException) throw error
      }
  }

  private suspend fun fetchPlaylistPages(enrichCounts: Boolean): List<SpotifyPlaylist> {
    val playlists = ArrayList<SpotifyPlaylist>()
    var offset = 0
    val limit = 50

    while (true) {
      val page = spotifyCallWithTokenRetry {
        Spotify.myPlaylists(limit = limit, offset = offset).getOrThrow()
      }
      if (page.items.isEmpty()) break
      playlists += if (enrichCounts) enrichPlaylistTrackCounts(page.items) else page.items
      offset += page.items.size
      if (offset >= page.total || page.items.size < limit) break
    }
    return playlists
  }

  private suspend fun enrichPlaylistTrackCounts(
    playlists: List<SpotifyPlaylist>
  ): List<SpotifyPlaylist> = coroutineScope {
    val semaphore = Semaphore(MAX_CONCURRENT_SPOTIFY_COUNT_REQUESTS)
    playlists
      .map { playlist ->
        async {
          if (playlist.tracks?.total != null) {
            playlist
          } else {
            semaphore.withPermit {
              playlistTrackCount(playlist.id)?.let { count ->
                playlist.copy(tracks = SpotifyPlaylistTracksRef(total = count))
              } ?: playlist
            }
          }
        }
      }
      .awaitAll()
  }

  private suspend fun playlistTrackCount(playlistId: String): Int? =
    try {
      spotifyCallWithTokenRetry {
        Spotify.playlistTracks(playlistId = playlistId, limit = 1, offset = 0).getOrThrow()
      }
        .total
    } catch (error: CancellationException) {
      throw error
    } catch (error: Throwable) {
      reportException(error)
      null
    }

  private suspend fun fetchAllTracks(source: SpotifyImportSource): List<SpotifyTrack> {
    val tracks = ArrayList<SpotifyTrack>()
    var offset = 0
    val limit = 50

    while (true) {
      val page =
        when (source) {
          is SpotifyImportSource.LikedSongs -> {
            val paging = spotifyCallWithTokenRetry {
              Spotify.likedSongs(limit = limit, offset = offset).getOrThrow()
            }
            SpotifyTrackPage(items = paging.items.map { it.track }, total = paging.total)
          }
          is SpotifyImportSource.Playlist -> {
            val paging = spotifyCallWithTokenRetry {
              Spotify.playlistTracks(
                  playlistId = source.spotifyId,
                  limit = limit,
                  offset = offset,
                )
                .getOrThrow()
            }
            SpotifyTrackPage(items = paging.items.mapNotNull { it.track }, total = paging.total)
          }
        }

      if (page.items.isEmpty()) break
      tracks += page.items.filter { it.name.isNotBlank() }
      offset += page.items.size
      if (offset >= page.total || page.items.size < limit) break
    }

    return tracks
  }

  /**
   * Extracts a Spotify playlist id from a share URL, localized URL, URI, or bare base62 id. Returns
   * null when [input] is not a recognizable playlist reference.
   */
  private fun parsePlaylistId(input: String): String? {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return null
    PLAYLIST_REFERENCE_REGEX.find(trimmed)?.let {
      return it.groupValues[1]
    }
    return trimmed.takeIf { it.matches(BARE_ID_REGEX) }
  }

  private suspend fun <T> spotifyCallWithTokenRetry(block: suspend () -> T): T = runCatching {
    block()
  }
    .getOrElse { error ->
      if ((error as? Spotify.SpotifyException)?.statusCode != 401) throw error
      val prefs = context.dataStore.data.first()
      val spDc = prefs[SpotifySpDcKey].orEmpty()
      if (spDc.isBlank()) throw error
      refreshAccessToken(spDc = spDc, spKey = prefs[SpotifySpKeyKey].orEmpty()).getOrThrow()
      block()
    }

  private suspend fun matchTracks(
    sourceIndex: Int,
    sourceCount: Int,
    sourceTitle: String,
    tracks: List<SpotifyTrack>,
    onProgress: (SpotifyImportProgressUi) -> Unit,
  ): List<MatchedTrack> = coroutineScope {
    val semaphore = Semaphore(MAX_CONCURRENT_MATCHES)
    val completed = AtomicInteger(0)

    tracks
      .mapIndexed { index, track ->
        async {
          semaphore.withPermit {
            val matched =
              try {
                matchTrack(track, index)
              } catch (error: CancellationException) {
                throw error
              } catch (error: Throwable) {
                reportException(error)
                null
              }
            emitProgress(
              sourceTitle = sourceTitle,
              completedSources = sourceIndex,
              totalSources = sourceCount,
              matchedTracks = completed.incrementAndGet(),
              totalTracks = tracks.size,
              onProgress = onProgress,
            )
            matched
          }
        }
      }
      .awaitAll()
      .filterNotNull()
      .sortedBy { it.index }
  }

  private suspend fun matchTrack(track: SpotifyTrack, index: Int): MatchedTrack? {
    val query = SpotifyMapper.buildSearchQuery(track)
    val songResult =
      YouTube.search(query = query, filter = YouTube.SearchFilter.FILTER_SONG).getOrElse { error ->
        if (error is CancellationException) throw error
        return null
      }
    val songCandidates = songResult.items.filterIsInstance<SongItem>().distinctBy { it.id }

    var best = pickBestCandidate(track, songCandidates, requireExactVariantCue = true)
    if (best == null) {
      val videoCandidates =
        YouTube.search(query = query, filter = YouTube.SearchFilter.FILTER_VIDEO)
          .getOrNull()
          ?.items
          ?.filterIsInstance<SongItem>()
          .orEmpty()
      var allCandidates = (songCandidates + videoCandidates).distinctBy { it.id }
      best =
        pickBestCandidate(track, allCandidates, requireExactVariantCue = true)
          ?: pickBestCandidate(track, allCandidates, requireExactVariantCue = false)
      if (best == null) {
        val coreQuery = SpotifyMapper.buildCoreSearchQuery(track)
        if (!coreQuery.equals(query, ignoreCase = true) && coreQuery.isNotBlank()) {
          val coreSongs =
            YouTube.search(query = coreQuery, filter = YouTube.SearchFilter.FILTER_SONG)
              .getOrNull()
              ?.items
              ?.filterIsInstance<SongItem>()
              .orEmpty()
          val coreVideos =
            YouTube.search(query = coreQuery, filter = YouTube.SearchFilter.FILTER_VIDEO)
              .getOrNull()
              ?.items
              ?.filterIsInstance<SongItem>()
              .orEmpty()
          allCandidates = (allCandidates + coreSongs + coreVideos).distinctBy { it.id }
          best =
            pickBestCandidate(track, allCandidates, requireExactVariantCue = true)
              ?: pickBestCandidate(track, allCandidates, requireExactVariantCue = false)
        }
      }
    }

    return best?.let { MatchedTrack(index = index, metadata = it.toMediaMetadata()) }
  }

  private suspend fun pickBestCandidate(
    track: SpotifyTrack,
    candidates: List<SongItem>,
    requireExactVariantCue: Boolean,
  ): SongItem? = mapperMutex.withLock {
    val spotifyArtist = track.artists.joinToString(" ") { it.name }
    candidates
      .filter { candidate ->
        val candidateArtist = candidate.artists.joinToString(" ") { it.name }
        SpotifyMapper.hasAcceptableTitleMatch(
          spotifyTitle = track.name,
          candidateTitle = candidate.title,
          candidateArtist = candidateArtist,
          spotifyArtist = spotifyArtist,
        ) &&
          (!requireExactVariantCue ||
            !SpotifyMapper.hasVariantCueMismatch(track.name, candidate.title))
      }
      .maxByOrNull { candidate ->
        SpotifyMapper.matchScore(
          spotifyTitle = track.name,
          spotifyArtist = spotifyArtist,
          spotifyDurationMs = track.durationMs,
          candidateTitle = candidate.title,
          candidateArtist = candidate.artists.joinToString(" ") { it.name },
          candidateDurationSec = candidate.duration,
        ) +
          SpotifyMapper.renditionScoreAdjustment(
            spotifyTitle = track.name,
            candidateTitle = candidate.title,
            spotifyDurationMs = track.durationMs,
            candidateDurationSec = candidate.duration,
          )
      }
  }

  private suspend fun mirrorPlaylist(source: SpotifyImportSource, tracks: List<MediaMetadata>) {
    database.withTransaction {
      val existing = getPlaylistById(source.localPlaylistId)
      val now = LocalDateTime.now()
      val entity = buildMirrorPlaylistEntity(existing?.playlist, source, now)

      if (existing == null) insert(entity) else update(entity)

      tracks.forEach { insert(it) }
      clearPlaylist(source.localPlaylistId)
      tracks.forEachIndexed { index, metadata ->
        insert(
          PlaylistSongMap(
            playlistId = source.localPlaylistId,
            songId = metadata.id,
            position = index,
            setVideoId = metadata.setVideoId,
          )
        )
      }
      update(entity.copy(lastUpdateTime = now))
    }
  }

  private fun buildMirrorPlaylistEntity(
    existingPlaylist: PlaylistEntity?,
    source: SpotifyImportSource,
    now: LocalDateTime,
  ): PlaylistEntity =
    existingPlaylist?.copy(
      name = source.title,
      bookmarkedAt = existingPlaylist.bookmarkedAt ?: now,
      lastUpdateTime = now,
      thumbnailUrl = source.thumbnailUrl,
      isEditable = true,
    )
      ?: PlaylistEntity(
        id = source.localPlaylistId,
        name = source.title,
        bookmarkedAt = now,
        lastUpdateTime = now,
        thumbnailUrl = source.thumbnailUrl,
        isEditable = true,
      )

  private fun progressPercent(
    completedSources: Int,
    totalSources: Int,
    completedTracks: Int,
    totalTracks: Int,
  ): Int {
    if (totalSources <= 0) return 0
    val sourceProgress =
      if (totalTracks <= 0) 0f else completedTracks.toFloat() / totalTracks.toFloat()
    return (((completedSources + sourceProgress) / totalSources.toFloat()) * 100f)
      .roundToInt()
      .coerceIn(0, 100)
  }

  private data class SpotifyTrackPage(val items: List<SpotifyTrack>, val total: Int)

  private data class MatchedTrack(val index: Int, val metadata: MediaMetadata)

  companion object {
    private const val MAX_CONCURRENT_MATCHES = 4
    private const val MAX_CONCURRENT_SPOTIFY_COUNT_REQUESTS = 4
    private const val TOKEN_EXPIRY_GRACE_MS = 60_000L
    private val PLAYLIST_REFERENCE_REGEX = Regex("""playlist[/:]([A-Za-z0-9]+)""")
    private val BARE_ID_REGEX = Regex("""[A-Za-z0-9]{16,}""")
    private val TITLE_NOISE_REGEX =
      Regex(
        """\s*[\(\[](?:Official|Music Video|Audio|Lyric|MV|Video|Full|HD|4K)[^\)\]]*[\)\]]""",
        RegexOption.IGNORE_CASE,
      )
  }
}

data class SpotifyImportSession(
  val isAuthenticated: Boolean = false,
  val accountName: String = "",
  val accountAvatarUrl: String? = null,
)

sealed interface SpotifyImportSource {
  val id: String
  val title: String
  val subtitle: String
  val thumbnailUrl: String?
  val trackCount: Int?
  val localPlaylistId: String
  val type: SpotifyImportSourceType

  data class Playlist(val playlist: SpotifyPlaylist) : SpotifyImportSource {
    val spotifyId: String = playlist.id
    override val id: String = "playlist:${playlist.id}"
    override val title: String = playlist.name
    override val subtitle: String = playlist.owner?.displayName.orEmpty()
    override val thumbnailUrl: String? = SpotifyMapper.getPlaylistThumbnail(playlist)
    override val trackCount: Int? = playlist.tracks?.total
    override val localPlaylistId: String = "SPOTIFY_PLAYLIST_${playlist.id}"
    override val type: SpotifyImportSourceType = SpotifyImportSourceType.PLAYLIST
  }

  data class LikedSongs(override val title: String, override val trackCount: Int) :
    SpotifyImportSource {
    override val id: String = "liked_songs"
    override val subtitle: String = ""
    override val thumbnailUrl: String? = null
    override val localPlaylistId: String = "SPOTIFY_LIKED_SONGS"
    override val type: SpotifyImportSourceType = SpotifyImportSourceType.LIKED_SONGS
  }
}
