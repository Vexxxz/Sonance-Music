/*
 * EchoMusic (2026)
 * © Chartreux Westia — github.com/koiverse
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package vex.sonance.app.spotify

import android.util.Base64
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import vex.sonance.app.spotify.models.SpotifyAlbum
import vex.sonance.app.spotify.models.SpotifyArtist
import vex.sonance.app.spotify.models.SpotifyEpisode
import vex.sonance.app.spotify.models.SpotifyHomeFeed
import vex.sonance.app.spotify.models.SpotifyHomeFeedItem
import vex.sonance.app.spotify.models.SpotifyHomeFeedSection
import vex.sonance.app.spotify.models.SpotifyImage
import vex.sonance.app.spotify.models.SpotifyLibraryFolder
import vex.sonance.app.spotify.models.SpotifyLibraryItem
import vex.sonance.app.spotify.models.SpotifyPaging
import vex.sonance.app.spotify.models.SpotifyPlaylist
import vex.sonance.app.spotify.models.SpotifyPlaylistOwner
import vex.sonance.app.spotify.models.SpotifyPlaylistTrack
import vex.sonance.app.spotify.models.SpotifyPlaylistTracksRef
import vex.sonance.app.spotify.models.SpotifySavedTrack
import vex.sonance.app.spotify.models.SpotifySearchResult
import vex.sonance.app.spotify.models.SpotifyShow
import vex.sonance.app.spotify.models.SpotifySimpleAlbum
import vex.sonance.app.spotify.models.SpotifySimpleArtist
import vex.sonance.app.spotify.models.SpotifyTrack
import vex.sonance.app.spotify.models.SpotifyUser

internal fun JsonObject.obj(key: String): JsonObject? = runCatching {
  this[key]?.takeIf { it !is JsonNull }?.jsonObject
}
  .getOrNull()

internal fun JsonObject.str(key: String): String? = runCatching {
  this[key]?.takeIf { it !is JsonNull }?.jsonPrimitive?.contentOrNull
}
  .getOrNull()

internal fun JsonObject.int(key: String): Int? = runCatching {
  this[key]?.takeIf { it !is JsonNull }?.jsonPrimitive?.intOrNull
}
  .getOrNull()

internal fun JsonObject.arr(key: String): JsonArray? = runCatching {
  this[key]?.takeIf { it !is JsonNull }?.jsonArray
}
  .getOrNull()

/**
 * Parsers converting Spotify Pathfinder GraphQL and web initialState payloads into domain models.
 */
internal object SpotifyGqlParsers {
  private val INITIAL_STATE_REGEX =
    Regex("""<script id="initialState"[^>]*>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)

  fun parseUserProfile(response: JsonObject): SpotifyUser {
    val profile =
      response.obj("data")?.obj("me")?.obj("profile")
        ?: throw Spotify.SpotifyException(500, "Invalid profileAttributes response")
    val uri = profile.str("uri").orEmpty()
    return SpotifyUser(
      id = uri.substringAfterLast(":"),
      displayName = profile.str("name"),
      email = null,
      images = parseImages(profile.obj("avatar")?.arr("sources")),
    )
  }

  fun parseMyPlaylists(
    response: JsonObject,
    limit: Int,
    offset: Int,
  ): SpotifyPaging<SpotifyPlaylist> {
    val libraryData = requireLibraryData(response)
    val playlists =
      libraryData
        .arr("items")
        ?.mapNotNull { itemElem ->
          val wrapper = itemElem.jsonObject.obj("item") ?: return@mapNotNull null
          val typeName = wrapper.str("__typename").orEmpty()
          if (typeName != "PlaylistResponseWrapper" && !typeName.contains("Playlist", ignoreCase = true)) {
            return@mapNotNull null
          }
          parsePlaylistWrapper(wrapper)
        }
        .orEmpty()
    return buildLibraryPaging(libraryData, playlists, limit, offset)
  }

  fun parseLibraryNode(
    response: JsonObject,
    folderUri: String?,
    limit: Int,
    offset: Int,
  ): SpotifyPaging<SpotifyLibraryItem> {
    val libraryData = requireLibraryData(response)
    val rawItems = libraryData.arr("items").orEmpty()
    SpotifyTransport.log("D", "myLibraryNode(folder=$folderUri): ${rawItems.size} raw items")
    val typeCounts =
      buildMap<String, Int> {
        rawItems.forEach { itemElem ->
          val tn = itemElem.jsonObject.obj("item")?.str("__typename") ?: "<missing>"
          put(tn, (this[tn] ?: 0) + 1)
        }
      }
    SpotifyTransport.log("D", "myLibraryNode: typename counts = $typeCounts")

    val items = rawItems.mapNotNull { itemElem ->
      val wrapper = itemElem.jsonObject.obj("item") ?: return@mapNotNull null
      val typeName = wrapper.str("__typename").orEmpty()
      when {
        typeName == "PlaylistResponseWrapper" || typeName.contains("Playlist", ignoreCase = true) ->
          parsePlaylistWrapper(wrapper)?.let { SpotifyLibraryItem.Playlist(it) }
        typeName == "FolderResponseWrapper" || typeName.contains("Folder", ignoreCase = true) ->
          parseFolderWrapper(wrapper)?.let { SpotifyLibraryItem.Folder(it) }
            ?: run {
              SpotifyTransport.log(
                "W",
                "myLibraryNode: failed to parse folder wrapper, keys=${wrapper.keys}, dataKeys=${wrapper.obj("data")?.keys}",
              )
              null
            }
        else -> {
          SpotifyTransport.log("D", "myLibraryNode: skipping unknown __typename='$typeName'")
          null
        }
      }
    }
    return buildLibraryPaging(libraryData, items, limit, offset)
  }

  fun parseMyArtists(response: JsonObject, limit: Int, offset: Int): SpotifyPaging<SpotifyArtist> {
    val libraryData = requireLibraryData(response)
    val artists =
      libraryData
        .arr("items")
        ?.mapNotNull { itemElem ->
          val wrapper = itemElem.jsonObject.obj("item") ?: return@mapNotNull null
          val typeName = wrapper.str("__typename").orEmpty()
          if (!typeName.contains("Artist", ignoreCase = true)) return@mapNotNull null
          val data = wrapper.obj("data") ?: return@mapNotNull null
          val artistUri = wrapper.str("_uri") ?: data.str("uri") ?: return@mapNotNull null
          val name = data.obj("profile")?.str("name") ?: data.str("name") ?: return@mapNotNull null
          val images = parseImages(data.obj("visuals")?.obj("avatarImage")?.arr("sources"))
          SpotifyArtist(
            id = artistUri.substringAfterLast(":"),
            name = name,
            images = images,
            uri = artistUri,
          )
        }
        .orEmpty()
    return buildLibraryPaging(libraryData, artists, limit, offset)
  }

  fun parsePlaylistDetail(response: JsonObject, playlistId: String): SpotifyPlaylist {
    val playlist =
      response.obj("data")?.obj("playlistV2")
        ?: throw Spotify.SpotifyException(500, "Invalid fetchPlaylist response")
    val ownerData = playlist.obj("ownerV2")?.obj("data")
    val ownerUri = ownerData?.str("uri").orEmpty()
    val images =
      playlist
        .obj("images")
        ?.arr("items")
        ?.firstOrNull()
        ?.let {
          parseImages(it.jsonObject.arr("sources"))
        }
        .orEmpty()

    return SpotifyPlaylist(
      id = playlistId,
      name = playlist.str("name").orEmpty(),
      description = playlist.str("description"),
      images = images,
      owner =
        SpotifyPlaylistOwner(
          id = ownerUri.substringAfterLast(":"),
          displayName = ownerData?.str("name"),
          uri = ownerUri.ifEmpty { null },
        ),
      tracks = SpotifyPlaylistTracksRef(total = parsePlaylistTrackCount(playlist)),
      collaborative = (playlist.obj("members")?.arr("items")?.size ?: 0) > 1,
    )
  }

  fun parsePlaylistTracks(
    response: JsonObject,
    limit: Int,
    offset: Int,
  ): SpotifyPaging<SpotifyPlaylistTrack> {
    val content =
      response.obj("data")?.obj("playlistV2")?.obj("content")
        ?: throw Spotify.SpotifyException(500, "No content in fetchPlaylist response")
    val tracks =
      content
        .arr("items")
        ?.mapNotNull { elem ->
          val itemWrapper = elem.jsonObject.obj("itemV2") ?: return@mapNotNull null
          val itemData = itemWrapper.obj("data") ?: return@mapNotNull null
          val wrapperUri = itemWrapper.str("_uri") ?: itemWrapper.str("uri")
          val uid = elem.jsonObject.str("uid") ?: itemWrapper.str("uid")
          SpotifyPlaylistTrack(
            track = parseTrack(itemData, uriOverride = wrapperUri),
            uid = uid,
          )
        }
        .orEmpty()
    return SpotifyPaging(
      items = tracks,
      total = content.int("totalCount") ?: 0,
      limit = limit,
      offset = offset,
    )
  }

  fun parseLikedSongs(
    response: JsonObject,
    limit: Int,
    offset: Int,
  ): SpotifyPaging<SpotifySavedTrack> {
    val tracksData =
      response.obj("data")?.obj("me")?.obj("library")?.obj("tracks")
        ?: throw Spotify.SpotifyException(500, "Invalid fetchLibraryTracks response")
    val savedTracks =
      tracksData
        .arr("items")
        ?.mapNotNull { elem ->
          val trackWrapper = elem.jsonObject.obj("track") ?: return@mapNotNull null
          val trackData = trackWrapper.obj("data") ?: return@mapNotNull null
          val wrapperUri = trackWrapper.str("_uri") ?: trackWrapper.str("uri")
          SpotifySavedTrack(track = parseTrack(trackData, uriOverride = wrapperUri))
        }
        .orEmpty()
    return SpotifyPaging(
      items = savedTracks,
      total = tracksData.int("totalCount") ?: 0,
      limit = limit,
      offset = offset,
    )
  }

  fun parseSearchResult(response: JsonObject, limit: Int, offset: Int): SpotifySearchResult {
    val searchData =
      response.obj("data")?.obj("searchV2")
        ?: throw Spotify.SpotifyException(500, "Invalid searchDesktop response")

    val tracksSection = searchData.obj("tracksV2")
    val trackItems =
      tracksSection
        ?.arr("items")
        ?.mapNotNull { elem ->
          val itemWrapper = elem.jsonObject.obj("item") ?: return@mapNotNull null
          if (itemWrapper.str("__typename") != "TrackResponseWrapper") return@mapNotNull null
          val data = itemWrapper.obj("data") ?: return@mapNotNull null
          if (data.str("__typename") != "Track") return@mapNotNull null
          val wrapperUri = itemWrapper.str("_uri") ?: itemWrapper.str("uri")
          parseTrack(data, uriOverride = wrapperUri)
        }
        .orEmpty()

    return SpotifySearchResult(
      tracks =
        SpotifyPaging(
          items = trackItems,
          total = tracksSection?.int("totalCount") ?: 0,
          limit = limit,
          offset = offset,
        ),
      albums =
        parseSearchSection(
          searchData.obj("albumsV2"),
          "AlbumResponseWrapper",
          "Album",
          limit,
          offset,
          transform = ::parseSearchAlbum,
        ),
      artists =
        parseSearchSection(
          searchData.obj("artists"),
          "ArtistResponseWrapper",
          "Artist",
          limit,
          offset,
          transform = ::parseSearchArtist,
        ),
      playlists =
        parseSearchSection(
          searchData.obj("playlists"),
          "PlaylistResponseWrapper",
          "Playlist",
          limit,
          offset,
          transform = ::parseSearchPlaylist,
        ),
      shows =
        parseSearchSection(
          searchData.obj("podcasts"),
          "PodcastResponseWrapper",
          "Podcast",
          limit,
          offset,
          fallbackTotalToSize = true,
          transform = ::parseShow,
        ),
      episodes =
        parseSearchSection(
          searchData.obj("episodes"),
          "EpisodeResponseWrapper",
          "Episode",
          limit,
          offset,
          fallbackTotalToSize = true,
        ) {
          parseEpisode(it)
        },
    )
  }

  fun parseShowPageHtml(html: String, showId: String): Pair<SpotifyShow, List<SpotifyEpisode>> {
    val stateMatch =
      INITIAL_STATE_REGEX.find(html)
        ?: throw Spotify.SpotifyException(500, "Missing Spotify show initialState")
    val decoded =
      String(Base64.decode(stateMatch.groupValues[1].trim(), Base64.DEFAULT), Charsets.UTF_8)
    val root = SpotifyTransport.json.parseToJsonElement(decoded).jsonObject
    val showObj =
      root.obj("entities")?.obj("items")?.obj("spotify:show:$showId")
        ?: throw Spotify.SpotifyException(404, "Spotify show not found: $showId")
    val show = parseShow(showObj)
    val episodes =
      showObj
        .obj("pages")
        ?.arr("items")
        ?.mapNotNull { elem ->
          val epData = elem.jsonObject.obj("entity")?.obj("data") ?: return@mapNotNull null
          if (epData.str("__typename") != "Episode") return@mapNotNull null
          parseEpisode(epData, fallbackShowId = show.id, fallbackShowName = show.name)
        }
        .orEmpty()
    return show to episodes
  }

  fun parseNewReleases(response: JsonObject, limit: Int, offset: Int): NewReleasesResponse {
    val feedData =
      response.obj("data")?.obj("whatsNewFeedItems")
        ?: throw Spotify.SpotifyException(500, "Invalid queryWhatsNewFeed response")
    val pagingInfo = feedData.obj("pagingInfo")
    val albums =
      feedData
        .arr("items")
        ?.mapNotNull { elem ->
          val content = elem.jsonObject.obj("content") ?: return@mapNotNull null
          if (content.str("__typename") != "AlbumResponseWrapper") return@mapNotNull null
          val data = content.obj("data") ?: return@mapNotNull null
          if (data.str("__typename") != "Album") return@mapNotNull null
          val uri = data.str("uri") ?: return@mapNotNull null
          SpotifyAlbum(
            id = uri.substringAfterLast(":"),
            name = data.str("name").orEmpty(),
            albumType = data.str("albumType")?.lowercase(),
            artists =
              data
                .obj("artists")
                ?.arr("items")
                ?.mapNotNull { parseSimpleArtist(it.jsonObject) }
                .orEmpty(),
            images = parseImages(data.obj("coverArt")?.arr("sources")),
            releaseDate = data.obj("date")?.str("isoString"),
            uri = uri,
          )
        }
        .orEmpty()

    return NewReleasesResponse(
      albums =
        SpotifyPaging(
          items = albums,
          total = feedData.int("totalCount") ?: 0,
          limit = pagingInfo?.int("limit") ?: limit,
          offset = pagingInfo?.int("offset") ?: offset,
        )
    )
  }

  fun parseHomeFeed(response: JsonObject): SpotifyHomeFeed {
    val homeData =
      response.obj("data")?.obj("home")
        ?: run {
          SpotifyTransport.log(
            "E",
            "spotifyHome: GQL response has no data.home — keys=${response.obj("data")?.keys}",
          )
          throw Spotify.SpotifyException(500, "Invalid home response")
        }

    val greeting = homeData.obj("greeting")?.str("transformedLabel")
    SpotifyTransport.log("D", "spotifyHome: GQL home() OK greeting='$greeting'")

    val sectionElements =
      homeData.obj("sectionContainer")?.obj("sections")?.arr("items")
        ?: run {
          SpotifyTransport.log("W", "spotifyHome: no sectionContainer.sections.items in response")
          return SpotifyHomeFeed(greeting = greeting, sections = emptyList())
        }

    SpotifyTransport.log("D", "spotifyHome: parsing ${sectionElements.size} raw sections")
    val sections = sectionElements.mapNotNull { parseHomeSection(it.jsonObject) }
    SpotifyTransport.log(
      "D",
      "spotifyHome: parsed ${sections.size}/${sectionElements.size} sections successfully",
    )
    return SpotifyHomeFeed(greeting = greeting, sections = sections)
  }

  fun parseAlbum(response: JsonObject, albumId: String): SpotifyAlbum {
    val albumData =
      response.obj("data")?.obj("albumUnion")
        ?: throw Spotify.SpotifyException(500, "Invalid getAlbum response")
    val artists =
      albumData
        .obj("artists")
        ?.arr("items")
        ?.mapNotNull { parseSimpleArtist(it.jsonObject) }
        .orEmpty()
    val albumImages = parseImages(albumData.obj("coverArt")?.arr("sources"))
    val releaseDate = albumData.obj("date")?.str("isoString")
    val albumType = albumData.str("type")?.lowercase()
    val albumName = albumData.str("name").orEmpty()
    val albumUri = "spotify:album:$albumId"

    val albumSimple =
      SpotifySimpleAlbum(
        id = albumId,
        name = albumName,
        images = albumImages,
        releaseDate = releaseDate,
        albumType = albumType,
        artists = artists,
        uri = albumUri,
      )

    val tracksData = albumData.obj("tracksV2")
    val trackItems =
      tracksData
        ?.arr("items")
        ?.mapNotNull { elem ->
          val trackObj = elem.jsonObject.obj("track") ?: return@mapNotNull null
          parseTrack(trackObj, albumOverride = albumSimple)
        }
        .orEmpty()
    val totalTracks = tracksData?.int("totalCount") ?: 0

    return SpotifyAlbum(
      id = albumId,
      name = albumName,
      albumType = albumType,
      artists = artists,
      images = albumImages,
      releaseDate = releaseDate,
      totalTracks = totalTracks,
      tracks = SpotifyPaging(items = trackItems, total = totalTracks),
      uri = albumUri,
    )
  }

  fun parseArtist(response: JsonObject, artistId: String): SpotifyArtist {
    val artistData = requireArtistUnion(response)
    return SpotifyArtist(
      id = artistId,
      name = artistData.obj("profile")?.str("name").orEmpty(),
      images = parseImages(artistData.obj("visuals")?.obj("avatarImage")?.arr("sources")),
      uri = "spotify:artist:$artistId",
    )
  }

  fun parseArtistTopTracks(response: JsonObject): ArtistTopTracksResponse {
    val artistData = requireArtistUnion(response)
    val topTracksItems =
      artistData.obj("discography")?.obj("topTracks")?.arr("items") ?: JsonArray(emptyList())
    val tracks = topTracksItems.mapNotNull { elem ->
      val trackObj = elem.jsonObject.obj("track") ?: return@mapNotNull null
      parseTrack(trackObj)
    }
    return ArtistTopTracksResponse(tracks = tracks)
  }

  fun parseArtistRelatedArtists(response: JsonObject): List<SpotifyArtist> {
    val artistData = requireArtistUnion(response)
    val relatedItems =
      artistData.obj("relatedContent")?.obj("relatedArtists")?.arr("items")
        ?: JsonArray(emptyList())
    return relatedItems.mapNotNull { elem ->
      val obj = elem.jsonObject
      val uri = obj.str("uri") ?: return@mapNotNull null
      val name = obj.obj("profile")?.str("name") ?: return@mapNotNull null
      SpotifyArtist(
        id = uri.substringAfterLast(":"),
        name = name,
        images = parseImages(obj.obj("visuals")?.obj("avatarImage")?.arr("sources")),
        uri = uri,
      )
    }
  }

  private fun requireLibraryData(response: JsonObject): JsonObject =
    response.obj("data")?.obj("me")?.obj("libraryV3")
      ?: throw Spotify.SpotifyException(500, "Invalid libraryV3 response")

  private fun requireArtistUnion(response: JsonObject): JsonObject =
    response.obj("data")?.obj("artistUnion")
      ?: throw Spotify.SpotifyException(500, "Invalid queryArtistOverview response")

  private fun <T> buildLibraryPaging(
    libraryData: JsonObject,
    items: List<T>,
    limit: Int,
    offset: Int,
  ): SpotifyPaging<T> {
    val pagingInfo = libraryData.obj("pagingInfo")
    return SpotifyPaging(
      items = items,
      total = libraryData.int("totalCount") ?: 0,
      limit = pagingInfo?.int("limit") ?: limit,
      offset = pagingInfo?.int("offset") ?: offset,
    )
  }

  private inline fun <T> parseSearchSection(
    section: JsonObject?,
    wrapperTypename: String,
    dataTypename: String,
    limit: Int,
    offset: Int,
    fallbackTotalToSize: Boolean = false,
    transform: (JsonObject) -> T?,
  ): SpotifyPaging<T>? {
    val items =
      section
        ?.arr("items")
        ?.mapNotNull { elem ->
          val wrapper = elem.jsonObject
          if (wrapper.str("__typename") != wrapperTypename) return@mapNotNull null
          val data = wrapper.obj("data") ?: return@mapNotNull null
          if (data.str("__typename") != dataTypename) return@mapNotNull null
          transform(data)
        }
        .orEmpty()
    if (items.isEmpty()) return null
    val fallbackTotal = if (fallbackTotalToSize) items.size else 0
    return SpotifyPaging(
      items = items,
      total = section?.int("totalCount") ?: fallbackTotal,
      limit = limit,
      offset = offset,
    )
  }

  private fun parseImages(sources: JsonArray?): List<SpotifyImage> =
    sources
      ?.mapNotNull { elem ->
        val obj = elem.jsonObject
        val url = obj.str("url") ?: return@mapNotNull null
        SpotifyImage(url = url, height = obj.int("height"), width = obj.int("width"))
      }
      .orEmpty()

  private fun parsePlaylistImages(imagesObj: JsonObject?): List<SpotifyImage> =
    imagesObj
      ?.arr("items")
      ?.flatMap { imageGroup ->
        parseImages(imageGroup.jsonObject.arr("sources"))
      }
      .orEmpty()

  private fun parseSimpleArtist(artistObj: JsonObject): SpotifySimpleArtist? {
    val uri = artistObj.str("uri") ?: return null
    return SpotifySimpleArtist(
      id = uri.substringAfterLast(":"),
      name = artistObj.obj("profile")?.str("name").orEmpty(),
      uri = uri,
    )
  }

  private fun parseTrack(
    trackData: JsonObject,
    albumOverride: SpotifySimpleAlbum? = null,
    uriOverride: String? = null,
  ): SpotifyTrack {
    val uri = uriOverride ?: trackData.str("uri") ?: trackData.str("_uri").orEmpty()
    val artists =
      trackData
        .obj("artists")
        ?.arr("items")
        ?.mapNotNull { parseSimpleArtist(it.jsonObject) }
        .orEmpty()
    val album =
      albumOverride
        ?: run {
          val albumData = trackData.obj("albumOfTrack")
          val albumUri = albumData?.str("uri").orEmpty()
          SpotifySimpleAlbum(
            id = albumUri.substringAfterLast(":"),
            name = albumData?.str("name").orEmpty(),
            images = parseImages(albumData?.obj("coverArt")?.arr("sources")),
            uri = albumUri.ifEmpty { null },
          )
        }

    return SpotifyTrack(
      id = uri.substringAfterLast(":"),
      name = trackData.str("name").orEmpty(),
      artists = artists,
      album = album,
      durationMs = parseTrackDurationMs(trackData),
      uri = uri.ifEmpty { null },
    )
  }

  private fun parseTrackDurationMs(trackData: JsonObject): Int {
    val nested = trackData.obj("track")
    val msCandidates =
      listOfNotNull(
        trackData.obj("trackDuration")?.int("totalMilliseconds"),
        trackData.obj("duration")?.int("totalMilliseconds"),
        nested?.obj("trackDuration")?.int("totalMilliseconds"),
        nested?.obj("duration")?.int("totalMilliseconds"),
        trackData.int("durationMs"),
        trackData.int("duration_ms"),
        nested?.int("duration_ms"),
        nested?.int("durationMs"),
      )
    msCandidates
      .firstOrNull { it > 0 }
      ?.let {
        return it
      }

    val secondsCandidates = listOfNotNull(trackData.int("duration"), nested?.int("duration"))
    secondsCandidates
      .firstOrNull { it > 0 }
      ?.let {
        return it * 1000
      }
    return 0
  }

  private fun parsePlaylistWrapper(wrapper: JsonObject): SpotifyPlaylist? {
    val data = wrapper.obj("data") ?: return null
    val dataType = data.str("__typename").orEmpty()
    if (dataType != "Playlist" && !dataType.contains("Playlist", ignoreCase = true)) return null
    val playlistUri =
      wrapper.str("_uri") ?: wrapper.str("uri") ?: data.str("uri") ?: return null
    val ownerData = data.obj("ownerV2")?.obj("data")
    val ownerId = ownerData?.str("uri")?.substringAfterLast(":") ?: ownerData?.str("id").orEmpty()
    return SpotifyPlaylist(
      id = playlistUri.substringAfterLast(":"),
      name = data.str("name").orEmpty(),
      description = data.str("description"),
      images = parsePlaylistImages(data.obj("images")),
      owner =
        SpotifyPlaylistOwner(
          id = ownerId,
          displayName = ownerData?.str("name"),
          uri = ownerData?.str("uri"),
        ),
      tracks = SpotifyPlaylistTracksRef(total = parsePlaylistTrackCount(data)),
      uri = playlistUri,
    )
  }

  private fun parsePlaylistTrackCount(data: JsonObject): Int? {
    val pagingCount = data.obj("content")?.obj("pagingInfo")?.int("totalCount")
    val directCount =
      data.obj("content")?.int("totalCount")
        ?: data.obj("content")?.int("total")
        ?: pagingCount
        ?: data.obj("contents")?.int("totalCount")
        ?: data.obj("tracks")?.int("totalCount")
        ?: data.obj("tracks")?.int("total")
        ?: data.obj("tracksV2")?.int("totalCount")
        ?: data.int("totalCount")
        ?: data.int("trackCount")
        ?: data.int("numTracks")
        ?: data.int("totalLength")
        ?: data.int("length")
    return directCount ?: data.obj("playlist")?.let(::parsePlaylistTrackCount)
  }

  private fun parseFolderWrapper(wrapper: JsonObject): SpotifyLibraryFolder? {
    val uri = wrapper.str("_uri") ?: return null
    val data = wrapper.obj("data")
    val name = data?.str("name") ?: wrapper.str("name") ?: return null
    val total =
      data?.int("totalLength") ?: data?.int("numberOfItems") ?: wrapper.int("totalLength") ?: 0
    return SpotifyLibraryFolder(uri = uri, name = name, totalChildren = total)
  }

  private fun parseShow(data: JsonObject): SpotifyShow {
    val uri = data.str("uri").orEmpty()
    return SpotifyShow(
      id = data.str("id") ?: uri.substringAfterLast(":"),
      name = data.str("name").orEmpty(),
      publisher = data.obj("publisher")?.str("name"),
      images = parseImages(data.obj("coverArt")?.arr("sources")),
      uri = uri.ifEmpty { null },
    )
  }

  private fun parseEpisode(
    data: JsonObject,
    fallbackShowId: String? = null,
    fallbackShowName: String? = null,
  ): SpotifyEpisode? {
    val uri = data.str("uri").orEmpty()
    val id = data.str("id") ?: uri.substringAfterLast(":").takeIf { it.isNotEmpty() } ?: return null
    val name = data.str("name")?.takeIf { it.isNotBlank() } ?: return null
    val showData = data.obj("podcastV2")?.obj("data")
    val showId =
      showData?.str("uri")?.substringAfterLast(":")?.takeIf { it.isNotEmpty() } ?: fallbackShowId
    val showName = showData?.str("name")?.takeIf { it.isNotBlank() } ?: fallbackShowName
    val images =
      parseImages(data.obj("coverArt")?.arr("sources")).ifEmpty {
        parseImages(showData?.obj("coverArt")?.arr("sources"))
      }
    return SpotifyEpisode(
      id = id,
      name = name,
      showId = showId,
      showName = showName,
      durationMs = data.obj("duration")?.int("totalMilliseconds") ?: 0,
      images = images,
      releaseDate = data.obj("releaseDate")?.str("isoString"),
      uri = uri.ifEmpty { "spotify:episode:$id" },
    )
  }

  private fun parseSearchAlbum(data: JsonObject): SpotifyAlbum {
    val uri = data.str("uri").orEmpty()
    return SpotifyAlbum(
      id = uri.substringAfterLast(":"),
      name = data.str("name").orEmpty(),
      albumType = data.str("type")?.lowercase(),
      artists =
        data
          .obj("artists")
          ?.arr("items")
          ?.mapNotNull { parseSimpleArtist(it.jsonObject) }
          .orEmpty(),
      images = parseImages(data.obj("coverArt")?.arr("sources")),
      releaseDate = data.obj("date")?.int("year")?.toString(),
      uri = uri.ifEmpty { null },
    )
  }

  private fun parseSearchArtist(data: JsonObject): SpotifyArtist {
    val uri = data.str("uri").orEmpty()
    return SpotifyArtist(
      id = uri.substringAfterLast(":"),
      name = data.obj("profile")?.str("name").orEmpty(),
      images = parseImages(data.obj("visuals")?.obj("avatarImage")?.arr("sources")),
      uri = uri.ifEmpty { null },
    )
  }

  private fun parseSearchPlaylist(data: JsonObject): SpotifyPlaylist {
    val uri = data.str("uri").orEmpty()
    val ownerData = data.obj("ownerV2")?.obj("data")
    val ownerUri = ownerData?.str("uri").orEmpty()
    return SpotifyPlaylist(
      id = uri.substringAfterLast(":"),
      name = data.str("name").orEmpty(),
      description = data.str("description"),
      images = parsePlaylistImages(data.obj("images")),
      owner =
        SpotifyPlaylistOwner(
          id = ownerUri.substringAfterLast(":"),
          displayName = ownerData?.str("name"),
          uri = ownerUri.ifEmpty { null },
        ),
      uri = uri.ifEmpty { null },
    )
  }

  private fun parseHomeSection(sectionObj: JsonObject): SpotifyHomeFeedSection? {
    val sectionData = sectionObj.obj("data") ?: return null
    val typename = sectionData.str("__typename") ?: return null
    val titleObj = sectionData.obj("title")
    val title =
      titleObj?.str("transformedLabel")
        ?: titleObj?.str("translatedBaseText")
        ?: titleObj?.str("text")

    val sectionItems = sectionObj.obj("sectionItems") ?: return null
    val items = sectionItems.arr("items")?.mapNotNull { parseHomeItem(it.jsonObject) }.orEmpty()
    if (items.isEmpty()) return null

    return SpotifyHomeFeedSection(
      sectionUri = sectionObj.str("uri").orEmpty(),
      title = title,
      typename = typename,
      totalCount = sectionItems.int("totalCount") ?: 0,
      items = items,
    )
  }

  private fun parseHomeItem(itemObj: JsonObject): SpotifyHomeFeedItem? {
    val content = itemObj.obj("content") ?: return null
    val wrapper = content.str("__typename") ?: return null
    val data = content.obj("data") ?: return null
    return when (wrapper) {
      "PlaylistResponseWrapper" -> parseHomePlaylist(data)
      "AlbumResponseWrapper" -> parseHomeAlbum(data)
      "ArtistResponseWrapper" -> parseHomeArtist(data)
      else -> null
    }
  }

  private fun parseHomePlaylist(data: JsonObject): SpotifyHomeFeedItem.Playlist? {
    val uri = data.str("uri") ?: return null
    val imageItem = data.obj("images")?.arr("items")?.firstOrNull()?.jsonObject
    val imageUrl = imageItem?.arr("sources")?.firstOrNull()?.jsonObject?.str("url")
    val colorHex = imageItem?.obj("extractedColors")?.obj("colorDark")?.str("hex")
    val madeFor =
      data
        .arr("attributes")
        ?.firstOrNull { it.jsonObject.str("key") == "madeFor.username" }
        ?.jsonObject
        ?.str("value")

    return SpotifyHomeFeedItem.Playlist(
      uri = uri,
      id = uri.substringAfterLast(":"),
      name = data.str("name").orEmpty(),
      description = data.str("description"),
      format = data.str("format"),
      totalCount = data.obj("content")?.int("totalCount") ?: 0,
      imageUrl = imageUrl,
      extractedColorHex = colorHex,
      ownerName = data.obj("ownerV2")?.obj("data")?.str("name"),
      madeForUsername = madeFor,
    )
  }

  private fun parseHomeAlbum(data: JsonObject): SpotifyHomeFeedItem.Album? {
    val uri = data.str("uri") ?: return null
    val artists =
      data.obj("artists")?.arr("items")?.mapNotNull { parseSimpleArtist(it.jsonObject) }.orEmpty()
    val imageUrl = data.obj("coverArt")?.arr("sources")?.firstOrNull()?.jsonObject?.str("url")
    return SpotifyHomeFeedItem.Album(
      uri = uri,
      id = uri.substringAfterLast(":"),
      name = data.str("name").orEmpty(),
      albumType = data.str("type")?.lowercase(),
      artists = artists,
      imageUrl = imageUrl,
    )
  }

  private fun parseHomeArtist(data: JsonObject): SpotifyHomeFeedItem.Artist? {
    val uri = data.str("uri") ?: return null
    val imageUrl =
      data.obj("visuals")?.obj("avatarImage")?.arr("sources")?.firstOrNull()?.jsonObject?.str("url")
    return SpotifyHomeFeedItem.Artist(
      uri = uri,
      id = uri.substringAfterLast(":"),
      name = data.obj("profile")?.str("name").orEmpty(),
      imageUrl = imageUrl,
    )
  }
}
