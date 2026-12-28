/*
 * EchoMusic (2026)
 * © Chartreux Westia — github.com/koiverse
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package vex.sonance.app.spotify

import io.ktor.client.request.parameter
import java.util.TimeZone
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import vex.sonance.app.spotify.SpotifyTransport.authenticatedGet
import vex.sonance.app.spotify.SpotifyTransport.graphqlPost
import vex.sonance.app.spotify.SpotifyTransport.log
import vex.sonance.app.spotify.models.SpotifyAlbum
import vex.sonance.app.spotify.models.SpotifyArtist
import vex.sonance.app.spotify.models.SpotifyEpisode
import vex.sonance.app.spotify.models.SpotifyHomeFeed
import vex.sonance.app.spotify.models.SpotifyLibraryItem
import vex.sonance.app.spotify.models.SpotifyPaging
import vex.sonance.app.spotify.models.SpotifyPlaylist
import vex.sonance.app.spotify.models.SpotifyPlaylistTrack
import vex.sonance.app.spotify.models.SpotifyRecommendations
import vex.sonance.app.spotify.models.SpotifySavedTrack
import vex.sonance.app.spotify.models.SpotifySearchResult
import vex.sonance.app.spotify.models.SpotifyShow
import vex.sonance.app.spotify.models.SpotifyTrack
import vex.sonance.app.spotify.models.SpotifyUser

/**
 * Spotify API client that uses the internal GraphQL API (api-partner.spotify.com) for most
 * operations, falling back to the public REST API (api.spotify.com/v1/) only for endpoints without
 * a GraphQL equivalent (top tracks/artists, recommendations, related artists).
 */
object Spotify {
  @Volatile var accessToken: String? = null
  @Volatile var isUserSessionToken: Boolean = false

  @Volatile var logger: ((level: String, message: String) -> Unit)? = null

  /**
   * Callback invoked when a GQL hash is rejected (PersistedQueryNotFound). The app module sets this
   * to trigger a remote hash refresh.
   */
  @Volatile var onHashExpired: ((operationName: String) -> Unit)? = null

  class SpotifyException(
    val statusCode: Int,
    override val message: String,
    val retryAfterSec: Long = 0,
  ) : Exception(message)

  /** Reference to a specific item inside a playlist, needed for removal/reorder. */
  data class PlaylistItemRef(
    val uri: String,
    val uid: String,
  )

  suspend fun me(): Result<SpotifyUser> = runCatching {
    try {
      val response = graphqlPost(operationName = "profileAttributes")
      SpotifyGqlParsers.parseUserProfile(response)
    } catch (e: Exception) {
      log("W", "GQL me() failed, falling back to REST: ${e.message}")
      authenticatedGet<SpotifyUser>("me")
    }
  }

  suspend fun myPlaylists(
    limit: Int = 50,
    offset: Int = 0,
  ): Result<SpotifyPaging<SpotifyPlaylist>> = runCatching {
    val vars =
      buildLibraryV3Variables(
        filter = "Playlists",
        limit = limit,
        offset = offset,
        flatten = true,
        folderUri = null,
        includeFoldersWhenFlattening = false,
      )
    val response = graphqlPost(operationName = "libraryV3", variables = vars)
    SpotifyGqlParsers.parseMyPlaylists(response, limit, offset)
  }

  /**
   * Returns one level of the user's library tree. When [folderUri] is null the response is the
   * library root; when set, Spotify returns that folder's direct children.
   */
  suspend fun myLibraryNode(
    folderUri: String? = null,
    limit: Int = 50,
    offset: Int = 0,
  ): Result<SpotifyPaging<SpotifyLibraryItem>> = runCatching {
    val vars =
      buildLibraryV3Variables(
        filter = "Playlists",
        limit = limit,
        offset = offset,
        flatten = false,
        folderUri = folderUri,
        includeFoldersWhenFlattening = true,
      )
    val response = graphqlPost(operationName = "libraryV3", variables = vars)
    SpotifyGqlParsers.parseLibraryNode(response, folderUri, limit, offset)
  }

  suspend fun myArtists(
    limit: Int = 50,
    offset: Int = 0,
  ): Result<SpotifyPaging<SpotifyArtist>> = runCatching {
    val vars =
      buildLibraryV3Variables(
        filter = "Artists",
        limit = limit,
        offset = offset,
        flatten = false,
        folderUri = null,
        includeFoldersWhenFlattening = true,
      )
    val response = graphqlPost(operationName = "libraryV3", variables = vars)
    SpotifyGqlParsers.parseMyArtists(response, limit, offset)
  }

  suspend fun playlist(playlistId: String): Result<SpotifyPlaylist> = runCatching {
    val vars =
      buildFetchPlaylistVariables(
        playlistId = playlistId,
        offset = 0,
        limit = 25,
        enableWatchFeedEntrypoint = true,
      )
    val response = graphqlPost(operationName = "fetchPlaylist", variables = vars)
    SpotifyGqlParsers.parsePlaylistDetail(response, playlistId)
  }

  suspend fun playlistTracks(
    playlistId: String,
    limit: Int = 100,
    offset: Int = 0,
  ): Result<SpotifyPaging<SpotifyPlaylistTrack>> = runCatching {
    val vars =
      buildFetchPlaylistVariables(
        playlistId = playlistId,
        offset = offset,
        limit = limit,
        enableWatchFeedEntrypoint = false,
      )
    val response = graphqlPost(operationName = "fetchPlaylist", variables = vars)
    SpotifyGqlParsers.parsePlaylistTracks(response, limit, offset)
  }

  /** Adds tracks to a Spotify playlist via GQL mutation. */
  suspend fun addTracksToPlaylist(
    playlistId: String,
    trackUris: List<String>,
  ): Result<Unit> = runCatching {
    val vars = buildJsonObject {
      put("playlistUri", "spotify:playlist:$playlistId")
      putJsonArray("playlistItemUris") { trackUris.forEach { add(it) } }
      putJsonObject("newPosition") {
        put("moveType", "BOTTOM_OF_PLAYLIST")
        put("fromUid", JsonNull)
      }
    }
    log(
      "D",
      "addTracksToPlaylist: sending mutation for $playlistId with ${trackUris.size} tracks, vars=$vars",
    )
    withTimeout(20_000L) { graphqlPost(operationName = "addToPlaylist", variables = vars) }
    log("D", "addTracksToPlaylist: added ${trackUris.size} tracks to $playlistId")
  }

  /**
   * Removes tracks from a Spotify playlist via GQL mutation using each item's playlist-scoped uid.
   */
  suspend fun removeTracksFromPlaylist(
    playlistId: String,
    items: List<PlaylistItemRef>,
  ): Result<Unit> = runCatching {
    val vars = buildJsonObject {
      put("playlistUri", "spotify:playlist:$playlistId")
      putJsonArray("uids") { items.forEach { add(it.uid) } }
    }
    graphqlPost(operationName = "removeFromPlaylist", variables = vars)
    log("D", "removeTracksFromPlaylist: removed ${items.size} items from $playlistId")
  }

  /** Moves items within a Spotify playlist before [beforeUid], or to the end when null. */
  suspend fun moveItemsInPlaylist(
    playlistId: String,
    uids: List<String>,
    beforeUid: String?,
  ): Result<Unit> = runCatching {
    val vars = buildJsonObject {
      put("playlistUri", "spotify:playlist:$playlistId")
      putJsonArray("uids") { uids.forEach { add(it) } }
      putJsonObject("newPosition") {
        if (beforeUid != null) {
          put("moveType", "BEFORE_UID")
          put("fromUid", beforeUid)
        } else {
          put("moveType", "BOTTOM_OF_PLAYLIST")
          put("fromUid", JsonNull)
        }
      }
    }
    graphqlPost(operationName = "moveItemsInPlaylist", variables = vars)
    log("D", "moveItemsInPlaylist: moved ${uids.size} items (before=$beforeUid) in $playlistId")
  }

  /** Renames a playlist and/or updates its description via GQL mutation. */
  suspend fun editPlaylistAttributes(
    playlistId: String,
    newName: String? = null,
    newDescription: String? = null,
  ): Result<Unit> = runCatching {
    val vars = buildJsonObject {
      put("playlistUri", "spotify:playlist:$playlistId")
      if (newName != null) put("newName", newName)
      if (newDescription != null) put("newDescription", newDescription)
    }
    graphqlPost(operationName = "editPlaylistAttributes", variables = vars)
    log("D", "editPlaylistAttributes: updated $playlistId (name=$newName)")
  }

  suspend fun likedSongs(
    limit: Int = 50,
    offset: Int = 0,
  ): Result<SpotifyPaging<SpotifySavedTrack>> = runCatching {
    val vars = buildJsonObject {
      put("offset", offset)
      put("limit", limit)
    }
    val response = graphqlPost(operationName = "fetchLibraryTracks", variables = vars)
    SpotifyGqlParsers.parseLikedSongs(response, limit, offset)
  }

  /** Saves tracks, albums, or playlists to the user's Spotify library. */
  suspend fun addToLibrary(uris: List<String>): Result<Unit> = runCatching {
    val vars = buildJsonObject { putJsonArray("libraryItemUris") { uris.forEach { add(it) } } }
    graphqlPost(operationName = "addToLibrary", variables = vars)
    log("D", "addToLibrary: added ${uris.size} items")
  }

  /** Removes tracks, albums, or playlists from the user's Spotify library. */
  suspend fun removeFromLibrary(uris: List<String>): Result<Unit> = runCatching {
    val vars = buildJsonObject { putJsonArray("libraryItemUris") { uris.forEach { add(it) } } }
    graphqlPost(operationName = "removeFromLibrary", variables = vars)
    log("D", "removeFromLibrary: removed ${uris.size} items")
  }

  suspend fun topTracks(
    timeRange: String = "medium_term",
    limit: Int = 50,
    offset: Int = 0,
  ): Result<SpotifyPaging<SpotifyTrack>> = runCatching {
    authenticatedGet("me/top/tracks", failFastOn429 = true) {
      parameter("time_range", timeRange)
      parameter("limit", limit)
      parameter("offset", offset)
    }
  }

  suspend fun topArtists(
    timeRange: String = "medium_term",
    limit: Int = 50,
    offset: Int = 0,
  ): Result<SpotifyPaging<SpotifyArtist>> = runCatching {
    authenticatedGet("me/top/artists", failFastOn429 = true) {
      parameter("time_range", timeRange)
      parameter("limit", limit)
      parameter("offset", offset)
    }
  }

  suspend fun recommendations(
    seedTrackIds: List<String> = emptyList(),
    seedArtistIds: List<String> = emptyList(),
    seedGenres: List<String> = emptyList(),
    limit: Int = 50,
  ): Result<SpotifyRecommendations> = runCatching {
    authenticatedGet("recommendations") {
      if (seedTrackIds.isNotEmpty()) parameter("seed_tracks", seedTrackIds.joinToString(","))
      if (seedArtistIds.isNotEmpty()) parameter("seed_artists", seedArtistIds.joinToString(","))
      if (seedGenres.isNotEmpty()) parameter("seed_genres", seedGenres.joinToString(","))
      parameter("limit", limit)
    }
  }

  suspend fun search(
    query: String,
    types: List<String> = listOf("track"),
    limit: Int = 20,
    offset: Int = 0,
  ): Result<SpotifySearchResult> = runCatching {
    val vars = buildJsonObject {
      put("searchTerm", query)
      put("offset", offset)
      put("limit", limit)
      put("numberOfTopResults", 5)
      put("includeAudiobooks", false)
      put("includeArtistHasConcertsField", false)
      put("includePreReleases", false)
      put("includeLocalConcertsField", false)
      put("includeAuthors", false)
    }
    val response = graphqlPost(operationName = "searchDesktop", variables = vars)
    SpotifyGqlParsers.parseSearchResult(response, limit, offset)
  }

  /** Searches Spotify podcasts and episodes across diverse topics using `searchDesktop`. */
  suspend fun podcastRecommendations(
    query: String? = null,
    limit: Int = 15,
  ): Result<SpotifySearchResult> = runCatching {
    if (!query.isNullOrBlank()) {
      val primary =
        search(query = query, types = listOf("show", "episode"), limit = limit).getOrThrow()
      val hasPrimary =
        !primary.shows?.items.isNullOrEmpty() || !primary.episodes?.items.isNullOrEmpty()
      return@runCatching if (hasPrimary || query == "podcast") {
        primary
      } else {
        search(query = "podcast", types = listOf("show", "episode"), limit = limit).getOrThrow()
      }
    }

    val topicPool =
      listOf(
        "podcast indonesia",
        "podcast komedi indonesia",
        "podcast edukasi indonesia",
        "podcast teknologi",
        "podcast ngobrol santai",
        "podcast horor indonesia",
      ).shuffled()
    val perTopicLimit = maxOf(6, (limit + 1) / 2)
    val mergedShows = linkedMapOf<String, SpotifyShow>()
    val mergedEpisodes = linkedMapOf<String, SpotifyEpisode>()

    for (topic in topicPool.take(3)) {
      val res =
        search(query = topic, types = listOf("show", "episode"), limit = perTopicLimit).getOrNull()
          ?: continue
      res.shows?.items.orEmpty().forEach { show -> mergedShows.putIfAbsent(show.id, show) }
      res.episodes?.items.orEmpty().forEach { ep -> mergedEpisodes.putIfAbsent(ep.id, ep) }
    }

    if (mergedShows.isEmpty() && mergedEpisodes.isEmpty()) {
      search(query = "podcast", types = listOf("show", "episode"), limit = limit).getOrThrow()
    } else {
      val showsList = mergedShows.values.shuffled().take(limit)
      val episodesList = mergedEpisodes.values.shuffled().take(limit)
      SpotifySearchResult(
        shows = SpotifyPaging(items = showsList, total = showsList.size, limit = limit),
        episodes = SpotifyPaging(items = episodesList, total = episodesList.size, limit = limit),
      )
    }
  }

  /**
   * Fetches a Spotify podcast show and its latest public episodes from
   * `open.spotify.com/show/{id}`.
   */
  suspend fun showEpisodes(showId: String): Result<Pair<SpotifyShow, List<SpotifyEpisode>>> =
    runCatching {
      val html =
        SpotifyTransport.fetchWebPageHtml(
          url = "https://open.spotify.com/show/$showId",
          errorLabel = "Failed to load Spotify show $showId",
        )
      SpotifyGqlParsers.parseShowPageHtml(html, showId)
    }

  suspend fun newReleases(
    limit: Int = 20,
    offset: Int = 0,
  ): Result<NewReleasesResponse> = runCatching {
    val vars = buildJsonObject {
      put("offset", offset)
      put("limit", limit)
      put("onlyUnPlayedItems", false)
      putJsonArray("includedContentTypes") { add("ALBUM") }
    }
    val response = graphqlPost(operationName = "queryWhatsNewFeed", variables = vars)
    SpotifyGqlParsers.parseNewReleases(response, limit, offset)
  }

  suspend fun home(
    sectionItemsLimit: Int = 10,
    timeZone: String = TimeZone.getDefault().id,
  ): Result<SpotifyHomeFeed> = runCatching {
    log("D", "spotifyHome: GQL home() request — timeZone=$timeZone limit=$sectionItemsLimit")
    val vars = buildJsonObject {
      put("homeEndUserIntegration", "INTEGRATION_WEB_PLAYER")
      put("timeZone", timeZone)
      put("sp_t", "")
      put("facet", "")
      put("sectionItemsLimit", sectionItemsLimit)
      put("includeEpisodeContentRatingsV2", false)
    }
    val response = graphqlPost(operationName = "home", variables = vars)
    SpotifyGqlParsers.parseHomeFeed(response)
  }

  suspend fun album(albumId: String): Result<SpotifyAlbum> = runCatching {
    val vars = buildJsonObject {
      put("uri", "spotify:album:$albumId")
      put("locale", "")
      put("offset", 0)
      put("limit", 50)
    }
    val response = graphqlPost(operationName = "getAlbum", variables = vars)
    SpotifyGqlParsers.parseAlbum(response, albumId)
  }

  suspend fun artist(artistId: String): Result<SpotifyArtist> = runCatching {
    SpotifyGqlParsers.parseArtist(fetchArtistOverview(artistId), artistId)
  }

  suspend fun artistTopTracks(
    artistId: String,
    market: String = "US",
  ): Result<ArtistTopTracksResponse> = runCatching {
    SpotifyGqlParsers.parseArtistTopTracks(fetchArtistOverview(artistId))
  }

  /** Extracts both top tracks and related artists from a single `queryArtistOverview` GQL call. */
  suspend fun artistTopAndRelated(
    artistId: String,
  ): Result<Pair<List<SpotifyTrack>, List<SpotifyArtist>>> = runCatching {
    val overview = fetchArtistOverview(artistId)
    val topTracks = SpotifyGqlParsers.parseArtistTopTracks(overview).tracks
    val related = SpotifyGqlParsers.parseArtistRelatedArtists(overview)
    topTracks to related
  }

  /** Extracts related artists from the GQL queryArtistOverview endpoint. */
  suspend fun artistRelatedArtists(artistId: String): Result<List<SpotifyArtist>> = runCatching {
    SpotifyGqlParsers.parseArtistRelatedArtists(fetchArtistOverview(artistId))
  }

  suspend fun relatedArtists(artistId: String): Result<RelatedArtistsResponse> = runCatching {
    authenticatedGet("artists/$artistId/related-artists")
  }

  suspend fun getCanvas(trackId: String): String? = runCatching {
    if (!isAuthenticated()) return@runCatching null
    val vars = buildJsonObject { put("trackUri", "spotify:track:$trackId") }
    val response = graphqlPost("canvas", vars)
    response.obj("data")?.obj("trackUnion")?.obj("canvas")?.str("url")
  }
    .getOrNull()

  data class SpotifyCanvasMatch(val trackName: String, val artistName: String, val url: String)

  suspend fun getCanvasForSong(title: String, artist: String): String? =
    getCanvasMatchForSong(title = title, artist = artist)?.url

  suspend fun getCanvasMatchForSong(title: String, artist: String): SpotifyCanvasMatch? = runCatching {
    if (!isAuthenticated()) return@runCatching null
    val searchResult =
      search(query = "$title $artist".trim(), types = listOf("track"), limit = 8).getOrNull()
    val wantedArtists = SpotifyMapper.splitArtistNames(artist).ifEmpty { listOf(artist) }
    val candidates =
      searchResult
        ?.tracks
        ?.items
        .orEmpty()
        .mapNotNull { track ->
          val trackArtists = track.artists.map { it.name }
          val trackArtist = trackArtists.joinToString(" ")
          val validTitle =
            SpotifyMapper.hasAcceptableTitleMatch(
              spotifyTitle = title,
              candidateTitle = track.name,
              candidateArtist = trackArtist,
              spotifyArtist = artist,
            )
          val validArtist =
            SpotifyMapper.hasAcceptableArtistsMatch(
              wantedArtists = wantedArtists,
              candidateArtists = trackArtists,
              candidateTitle = track.name,
            )
          val variantMismatch = SpotifyMapper.hasVariantCueMismatch(title, track.name)
          if (!validTitle || !validArtist || variantMismatch) return@mapNotNull null

          val score =
            SpotifyMapper.matchScore(
              spotifyTitle = title,
              spotifyArtist = artist,
              spotifyDurationMs = 0,
              candidateTitle = track.name,
              candidateArtist = trackArtist,
              candidateDurationSec = null,
            )
          if (score < 0.50) return@mapNotNull null
          track to score
        }
        .sortedByDescending { it.second }
        .take(3)

    for ((track, _) in candidates) {
      val canvasUrl = getCanvas(track.id)
      if (!canvasUrl.isNullOrBlank()) {
        return@runCatching SpotifyCanvasMatch(
          trackName = track.name,
          artistName = track.artists.joinToString(", ") { it.name },
          url = canvasUrl,
        )
      }
    }
    null
  }
    .getOrNull()

  fun isAuthenticated(): Boolean = accessToken != null

  private suspend fun fetchArtistOverview(artistId: String): JsonObject {
    val vars = buildJsonObject {
      put("uri", "spotify:artist:$artistId")
      put("locale", "")
    }
    return graphqlPost(operationName = "queryArtistOverview", variables = vars)
  }

  private fun buildLibraryV3Variables(
    filter: String,
    limit: Int,
    offset: Int,
    flatten: Boolean,
    folderUri: String?,
    includeFoldersWhenFlattening: Boolean,
  ): JsonObject = buildJsonObject {
    putJsonArray("filters") { add(filter) }
    put("order", null as String?)
    put("textFilter", "")
    putJsonArray("features") {
      add("LIKED_SONGS")
      add("YOUR_EPISODES_V2")
      add("PRERELEASES")
      add("EVENTS")
    }
    put("limit", limit)
    put("offset", offset)
    put("flatten", flatten)
    putJsonArray("expandedFolders") {}
    put("folderUri", folderUri)
    put("includeFoldersWhenFlattening", includeFoldersWhenFlattening)
  }

  private fun buildFetchPlaylistVariables(
    playlistId: String,
    offset: Int,
    limit: Int,
    enableWatchFeedEntrypoint: Boolean,
  ): JsonObject = buildJsonObject {
    put("uri", "spotify:playlist:$playlistId")
    put("offset", offset)
    put("limit", limit)
    put("enableWatchFeedEntrypoint", enableWatchFeedEntrypoint)
  }
}

@Serializable data class ArtistTopTracksResponse(val tracks: List<SpotifyTrack> = emptyList())

@Serializable data class RelatedArtistsResponse(val artists: List<SpotifyArtist> = emptyList())

@Serializable data class NewReleasesResponse(val albums: SpotifyPaging<SpotifyAlbum>? = null)
