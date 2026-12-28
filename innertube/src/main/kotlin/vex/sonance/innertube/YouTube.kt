package vex.sonance.innertube

import io.ktor.client.call.body
import io.ktor.client.statement.bodyAsText
import java.net.Proxy
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import vex.sonance.innertube.models.AccountInfo
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.BrowseEndpoint
import vex.sonance.innertube.models.IpVersion
import vex.sonance.innertube.models.MediaInfo
import vex.sonance.innertube.models.MusicResponsiveListItemRenderer
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.SearchSuggestions
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.TasteSignals
import vex.sonance.innertube.models.WatchEndpoint
import vex.sonance.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_ATV
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.models.YouTubeAccountEntry
import vex.sonance.innertube.models.YouTubeClient
import vex.sonance.innertube.models.YouTubeClient.Companion.WEB
import vex.sonance.innertube.models.YouTubeClient.Companion.WEB_REMIX
import vex.sonance.innertube.models.YouTubeLocale
import vex.sonance.innertube.models.comment.CommentRenderer
import vex.sonance.innertube.models.comment.CommentResponse
import vex.sonance.innertube.models.comment.CommentThreadRenderer
import vex.sonance.innertube.models.filterBlockedArtists
import vex.sonance.innertube.models.getContinuation
import vex.sonance.innertube.models.getItems
import vex.sonance.innertube.models.response.BrowseResponse
import vex.sonance.innertube.models.response.CreatePlaylistResponse
import vex.sonance.innertube.models.response.EditPlaylistResponse
import vex.sonance.innertube.models.response.FeedbackResponse
import vex.sonance.innertube.models.response.GetQueueResponse
import vex.sonance.innertube.models.response.GetSearchSuggestionsResponse
import vex.sonance.innertube.models.response.GetTranscriptResponse
import vex.sonance.innertube.models.response.ImageUploadResponse
import vex.sonance.innertube.models.response.NextResponse
import vex.sonance.innertube.models.response.PlayerResponse
import vex.sonance.innertube.models.response.SearchResponse
import vex.sonance.innertube.pages.AlbumPage
import vex.sonance.innertube.pages.ArtistItemsContinuationPage
import vex.sonance.innertube.pages.ArtistItemsPage
import vex.sonance.innertube.pages.ArtistPage
import vex.sonance.innertube.pages.BrowseResult
import vex.sonance.innertube.pages.ChartsPage
import vex.sonance.innertube.pages.ExplorePage
import vex.sonance.innertube.pages.HistoryPage
import vex.sonance.innertube.pages.HomePage
import vex.sonance.innertube.pages.LibraryContinuationPage
import vex.sonance.innertube.pages.LibraryPage
import vex.sonance.innertube.pages.MoodAndGenres
import vex.sonance.innertube.pages.NewReleaseAlbumPage
import vex.sonance.innertube.pages.NextPage
import vex.sonance.innertube.pages.NextResult
import vex.sonance.innertube.pages.PlaylistContinuationPage
import vex.sonance.innertube.pages.PlaylistPage
import vex.sonance.innertube.pages.PodcastPage
import vex.sonance.innertube.pages.RelatedPage
import vex.sonance.innertube.pages.SearchPage
import vex.sonance.innertube.pages.SearchResult
import vex.sonance.innertube.pages.SearchSuggestionPage
import vex.sonance.innertube.pages.SearchSummaryPage

/**
 * High-level YouTube Music InnerTube facade that executes requests via [InnerTube] and maps
 * responses into typed domain pages and items.
 */
object YouTube {
  var blockedArtists: Set<String> = emptySet()
  private val innerTube = InnerTube()

  var locale: YouTubeLocale
    get() = innerTube.locale
    set(value) {
      innerTube.locale = value
    }

  var visitorData: String?
    get() = innerTube.visitorData
    set(value) {
      innerTube.visitorData = value
    }

  var dataSyncId: String?
    get() = innerTube.dataSyncId
    set(value) {
      innerTube.dataSyncId = value
    }

  var authUser: String
    get() = innerTube.authUser
    set(value) {
      innerTube.authUser = value
    }

  var cookie: String?
    get() = innerTube.cookie
    set(value) {
      innerTube.cookie = value
    }

  var proxy: Proxy?
    get() = innerTube.proxy
    set(value) {
      innerTube.proxy = value
    }

  var proxyAuth: String?
    get() = innerTube.proxyAuth
    set(value) {
      innerTube.proxyAuth = value
    }

  var useLoginForBrowse: Boolean
    get() = innerTube.useLoginForBrowse
    set(value) {
      innerTube.useLoginForBrowse = value
    }

  var ipVersion: IpVersion
    get() = innerTube.ipVersion
    set(value) {
      innerTube.ipVersion = value
    }

  suspend fun refreshVisitorData(): Result<String> = visitorData().onSuccess { visitorData = it }

  fun clearGuestSession() {
    visitorData = null
    dataSyncId = null
  }

  suspend fun searchSuggestions(query: String): Result<SearchSuggestions> = runCatching {
    val response =
      innerTube.getSearchSuggestions(WEB_REMIX, query).body<GetSearchSuggestionsResponse>()
    SearchSuggestions(
      queries =
        response.contents
          ?.getOrNull(0)
          ?.searchSuggestionsSectionRenderer
          ?.contents
          ?.mapNotNull { content ->
            content.searchSuggestionRenderer?.suggestion?.runs?.joinToString(separator = "") {
              it.text
            }
          }
          .orEmpty(),
      recommendedItems =
        response.contents
          ?.getOrNull(1)
          ?.searchSuggestionsSectionRenderer
          ?.contents
          ?.mapNotNull {
            it.musicResponsiveListItemRenderer?.let(
              SearchSuggestionPage::fromMusicResponsiveListItemRenderer
            )
          }
          .orEmpty()
          .filterBlockedArtists(),
    )
  }

  suspend fun searchSummary(query: String): Result<SearchSummaryPage> = runCatching {
    val response = innerTube.search(WEB_REMIX, query).body<SearchResponse>()
    YouTubeSearchParser.parseSearchSummary(response)
  }

  suspend fun search(query: String, filter: SearchFilter): Result<SearchResult> = runCatching {
    val response = innerTube.search(WEB_REMIX, query, filter.value).body<SearchResponse>()
    val musicShelfRenderer =
      response.contents
        ?.tabbedSearchResultsRenderer
        ?.tabs
        ?.firstOrNull()
        ?.tabRenderer
        ?.content
        ?.sectionListRenderer
        ?.contents
        ?.firstNotNullOfOrNull { it.musicShelfRenderer }
    SearchResult(
      items =
        musicShelfRenderer
          ?.contents
          ?.getItems()
          ?.mapNotNull(SearchPage::toYTItem)
          .orEmpty()
          .filterBlockedArtists(),
      continuation = musicShelfRenderer?.continuations?.getContinuation(),
    )
  }

  suspend fun searchContinuation(continuation: String): Result<SearchResult> = runCatching {
    val response = innerTube.search(WEB_REMIX, continuation = continuation).body<SearchResponse>()
    val items =
      response.continuationContents
        ?.musicShelfContinuation
        ?.contents
        ?.mapNotNull { SearchPage.toYTItem(it.musicResponsiveListItemRenderer) }
        .orEmpty()
    SearchResult(
      items = items.filterBlockedArtists(),
      continuation =
        if (items.isEmpty()) null
        else
          response.continuationContents?.musicShelfContinuation?.continuations?.getContinuation(),
    )
  }

  suspend fun album(browseId: String, withSongs: Boolean = true): Result<AlbumPage> = runCatching {
    val response = innerTube.browse(WEB_REMIX, browseId, setLogin = true).body<BrowseResponse>()
    val descriptionRuns = YouTubeBrowseParser.extractAlbumDescriptionRuns(response)
    val description = descriptionRuns?.joinToString(separator = "") { it.text }

    if (browseId.contains("FEmusic_library_privately_owned_release_detail")) {
      return@runCatching YouTubeBrowseParser.parsePrivateAlbum(
        browseId = browseId,
        response = response,
        description = description,
        descriptionRuns = descriptionRuns,
      )
    }

    val albumItem = YouTubeBrowseParser.buildPublicAlbumItem(browseId, response, description)
    val songs =
      if (withSongs) albumSongs(albumItem.playlistId, albumItem).getOrDefault(emptyList())
      else emptyList()

    AlbumPage(
      album = albumItem,
      songs = songs,
      otherVersions =
        YouTubeBrowseParser.parseAlbumCarouselMatches(response) { text ->
          text.contains("versions", ignoreCase = true)
        },
      releasesForYou =
        YouTubeBrowseParser.parseAlbumCarouselMatches(response) { text ->
          text.contains("releases", ignoreCase = true) ||
            text.contains("more from", ignoreCase = true)
        },
      description = description,
      descriptionRuns = descriptionRuns,
    )
  }

  suspend fun albumSongs(playlistId: String, album: AlbumItem? = null): Result<List<SongItem>> =
    runCatching {
      YouTubeBrowseParser.fetchAllAlbumSongs(innerTube, playlistId, album)
    }

  suspend fun artist(browseId: String): Result<ArtistPage> = runCatching {
    val response = innerTube.browse(WEB_REMIX, browseId).body<BrowseResponse>()
    YouTubeBrowseParser.parseArtistPage(browseId, response)
  }

  suspend fun artistItems(endpoint: BrowseEndpoint): Result<ArtistItemsPage> = runCatching {
    val response =
      innerTube.browse(WEB_REMIX, endpoint.browseId, endpoint.params).body<BrowseResponse>()
    YouTubeBrowseParser.parseArtistItems(response)
  }

  suspend fun artistItemsContinuation(continuation: String): Result<ArtistItemsContinuationPage> =
    runCatching {
      val response = innerTube.browse(WEB_REMIX, continuation = continuation).body<BrowseResponse>()
      YouTubeBrowseParser.parseArtistItemsContinuation(response)
    }

  suspend fun playlist(playlistId: String): Result<PlaylistPage> = runCatching {
    val response =
      innerTube
        .browse(client = WEB_REMIX, browseId = "VL$playlistId", setLogin = true)
        .body<BrowseResponse>()
    YouTubeBrowseParser.parsePlaylistPage(innerTube, playlistId, response, ::podcast)
  }

  /** A podcast show page; [showId] is the show's playlist id (without the `MPSP` prefix). */
  suspend fun podcast(showId: String): Result<PlaylistPage> = runCatching {
    val response =
      innerTube
        .browse(
          client = WEB_REMIX,
          browseId = PodcastPage.showBrowseId(showId),
          setLogin = true,
        )
        .body<BrowseResponse>()
    YouTubeBrowseParser.parsePodcastPage(showId, response)
  }

  suspend fun playlistContinuation(continuation: String): Result<PlaylistContinuationPage> =
    runCatching {
      val response =
        innerTube
          .browse(client = WEB_REMIX, continuation = continuation, setLogin = true)
          .body<BrowseResponse>()
      YouTubeBrowseParser.parsePlaylistContinuation(response)
    }

  suspend fun home(
    continuation: String? = null,
    browseId: String = "FEmusic_home",
    params: String? = null,
  ): Result<HomePage> = runCatching {
    if (continuation != null) {
      return@runCatching homeContinuation(continuation).getOrThrow()
    }
    val response =
      innerTube.browse(WEB_REMIX, browseId = browseId, params = params).body<BrowseResponse>()
    YouTubeBrowseParser.parseHomePage(response)
  }

  private suspend fun homeContinuation(continuation: String): Result<HomePage> = runCatching {
    val response = innerTube.browse(WEB_REMIX, continuation = continuation).body<BrowseResponse>()
    YouTubeBrowseParser.parseHomeContinuation(response)
  }

  suspend fun explore(): Result<ExplorePage> = runCatching {
    val response = innerTube.browse(WEB_REMIX, browseId = "FEmusic_explore").body<BrowseResponse>()
    YouTubeBrowseParser.parseExplorePage(response)
  }

  suspend fun newReleaseAlbums(): Result<List<AlbumItem>> = runCatching {
    val response =
      innerTube.browse(WEB_REMIX, browseId = "FEmusic_new_releases_albums").body<BrowseResponse>()
    response
      .firstSingleColumnSectionList()
      ?.contents
      ?.firstOrNull()
      ?.gridRenderer
      ?.items
      ?.mapNotNull { it.musicTwoRowItemRenderer }
      ?.mapNotNull(NewReleaseAlbumPage::fromMusicTwoRowItemRenderer)
      .orEmpty()
  }

  suspend fun moodAndGenres(): Result<List<MoodAndGenres>> = runCatching {
    val response =
      innerTube.browse(WEB_REMIX, browseId = "FEmusic_moods_and_genres").body<BrowseResponse>()
    response
      .firstSingleColumnSectionList()
      ?.contents!!
      .mapNotNull(MoodAndGenres.Companion::fromSectionListRendererContent)
  }

  suspend fun browse(browseId: String, params: String?): Result<BrowseResult> = runCatching {
    val response =
      innerTube.browse(WEB_REMIX, browseId = browseId, params = params).body<BrowseResponse>()
    YouTubeBrowseParser.parseBrowseResult(response)
  }

  suspend fun library(browseId: String, tabIndex: Int = 0): Result<LibraryPage> = runCatching {
    val response =
      innerTube
        .browse(client = WEB_REMIX, browseId = browseId, setLogin = true)
        .body<BrowseResponse>()
    YouTubeBrowseParser.parseLibraryPage(browseId, tabIndex, response)
  }

  suspend fun libraryContinuation(continuation: String): Result<LibraryContinuationPage> =
    runCatching {
      val response =
        innerTube
          .browse(client = WEB_REMIX, continuation = continuation, setLogin = true)
          .body<BrowseResponse>()
      YouTubeBrowseParser.parseLibraryContinuation(response)
    }

  suspend fun libraryRecentActivity(): Result<LibraryPage> = runCatching {
    val response =
      innerTube
        .browse(
          client = WEB_REMIX,
          continuation = LibraryFilter.FILTER_RECENT_ACTIVITY.value,
          setLogin = true,
        )
        .body<BrowseResponse>()

    val gridItems =
      response.continuationContents
        ?.sectionListContinuation
        ?.contents
        ?.firstOrNull()
        ?.gridRenderer
        ?.items ?: return@runCatching LibraryPage(items = emptyList(), continuation = null)

    val items =
      gridItems
        .mapNotNull {
          it.musicTwoRowItemRenderer?.let(LibraryPage.Companion::fromMusicTwoRowItemRenderer)
        }
        .toMutableList()

    // Fetch each artist page to populate its playEndpoint while retaining the square grid
    // thumbnail.
    items.forEachIndexed { index, item ->
      if (item is ArtistItem) {
        artist(item.id).getOrNull()?.artist?.let { fetchedArtist ->
          items[index] = fetchedArtist.copy(thumbnail = item.thumbnail)
        }
      }
    }

    LibraryPage(items = items, continuation = null)
  }

  suspend fun getChartsPage(continuation: String? = null): Result<ChartsPage> = runCatching {
    val response =
      innerTube
        .browse(
          client = WEB_REMIX,
          browseId = "FEmusic_charts",
          params = "ggMGCgQIgAQ%3D",
          continuation = continuation,
        )
        .body<BrowseResponse>()
    YouTubeChartsParser.parseChartsPage(response)
  }

  suspend fun musicHistory() = runCatching {
    val response =
      innerTube
        .browse(client = WEB_REMIX, browseId = "FEmusic_history", setLogin = true)
        .body<BrowseResponse>()

    HistoryPage(
      sections =
        response.firstSingleColumnSectionList()?.contents?.mapNotNull {
          it.musicShelfRenderer?.let(HistoryPage.Companion::fromMusicShelfRenderer)
        }
    )
  }

  suspend fun likeVideo(videoId: String, like: Boolean) = runCatching {
    if (like) innerTube.likeVideo(WEB_REMIX, videoId) else innerTube.unlikeVideo(WEB_REMIX, videoId)
  }

  suspend fun likePlaylist(playlistId: String, like: Boolean) = runCatching {
    if (like) innerTube.likePlaylist(WEB_REMIX, playlistId)
    else innerTube.unlikePlaylist(WEB_REMIX, playlistId)
  }

  suspend fun subscribeChannel(channelId: String, subscribe: Boolean) = runCatching {
    if (subscribe) innerTube.subscribeChannel(WEB_REMIX, channelId)
    else innerTube.unsubscribeChannel(WEB_REMIX, channelId)
  }

  suspend fun getChannelId(browseId: String): String =
    artist(browseId).getOrNull()?.artist?.channelId ?: ""

  suspend fun addToPlaylist(playlistId: String, videoId: String) = runCatching {
    innerTube.addToPlaylist(WEB_REMIX, playlistId, videoId)
  }

  suspend fun addPlaylistToPlaylist(playlistId: String, addPlaylistId: String) = runCatching {
    innerTube.addPlaylistToPlaylist(WEB_REMIX, playlistId, addPlaylistId)
  }

  suspend fun removeFromPlaylist(playlistId: String, videoId: String, setVideoId: String) =
    runCatching {
      innerTube.removeFromPlaylist(WEB_REMIX, playlistId, videoId, setVideoId)
    }

  suspend fun moveSongPlaylist(
    playlistId: String,
    setVideoId: String,
    successorSetVideoId: String?,
  ) = runCatching {
    innerTube.moveSongPlaylist(WEB_REMIX, playlistId, setVideoId, successorSetVideoId)
  }

  fun createPlaylist(title: String) = runBlocking {
    innerTube.createPlaylist(WEB_REMIX, title).body<CreatePlaylistResponse>().playlistId
  }

  suspend fun renamePlaylist(playlistId: String, name: String) = runCatching {
    innerTube.renamePlaylist(WEB_REMIX, playlistId, name)
  }

  suspend fun uploadCustomThumbnailLink(playlistId: String, image: ByteArray) = runCatching {
    val uploadUrl =
      innerTube.getUploadCustomThumbnailLink(WEB_REMIX, image.size).headers["x-guploader-uploadid"]
    val blobReq = innerTube.uploadCustomThumbnail(WEB_REMIX, uploadUrl!!, image)
    val blobId = Json.decodeFromString<ImageUploadResponse>(blobReq.bodyAsText()).encryptedBlobId
    innerTube
      .setThumbnailPlaylist(WEB_REMIX, playlistId, blobId)
      .body<EditPlaylistResponse>()
      .extractThumbnailUrl()
  }

  suspend fun removeThumbnailPlaylist(playlistId: String) = runCatching {
    innerTube
      .removeThumbnailPlaylist(WEB_REMIX, playlistId)
      .body<EditPlaylistResponse>()
      .extractThumbnailUrl()
  }

  private fun EditPlaylistResponse.extractThumbnailUrl(): String? =
    newHeader
      ?.musicEditablePlaylistDetailHeaderRenderer
      ?.header
      ?.musicResponsiveHeaderRenderer
      ?.thumbnail
      ?.musicThumbnailRenderer
      ?.getThumbnailUrl()

  suspend fun deletePlaylist(playlistId: String) = runCatching {
    innerTube.deletePlaylist(WEB_REMIX, playlistId)
  }

  suspend fun player(
    videoId: String,
    playlistId: String? = null,
    client: YouTubeClient,
    signatureTimestamp: Int? = null,
    poToken: String? = null,
  ): Result<PlayerResponse> = runCatching {
    innerTube
      .player(client, videoId, playlistId, signatureTimestamp, poToken)
      .body<PlayerResponse>()
  }

  /** A client playback nonce that ties together reports for a single playback session. */
  fun newPlaybackNonce(): String =
    (1..16)
      .map { NONCE_ALPHABET[Random.Default.nextInt(0, NONCE_ALPHABET.length)] }
      .joinToString("")

  /** Reports playback progress to YouTube, updating episode watch progress. */
  suspend fun reportWatchtime(
    watchtimeUrl: String,
    cpn: String,
    startSeconds: Double,
    positionSeconds: Double,
    lengthSeconds: Double,
    elapsedSeconds: Double,
    paused: Boolean,
  ): Result<Int> = runCatching {
    innerTube
      .reportWatchtime(
        url = watchtimeUrl.replace("https://s.youtube.com", "https://music.youtube.com"),
        cpn = cpn,
        startSeconds = startSeconds,
        positionSeconds = positionSeconds,
        lengthSeconds = lengthSeconds,
        elapsedSeconds = elapsedSeconds,
        state = if (paused) "paused" else "playing",
      )
      .status
      .value
  }

  suspend fun registerPlayback(
    playlistId: String? = null,
    playbackTracking: String,
    cpn: String = newPlaybackNonce(),
  ) = runCatching {
    val playbackUrl = playbackTracking.replace("https://s.youtube.com", "https://music.youtube.com")
    innerTube.registerPlayback(url = playbackUrl, playlistId = playlistId, cpn = cpn)
  }

  suspend fun next(endpoint: WatchEndpoint, continuation: String? = null): Result<NextResult> =
    runCatching {
      val response =
        innerTube
          .next(
            WEB_REMIX,
            endpoint.videoId,
            endpoint.playlistId,
            endpoint.playlistSetVideoId,
            endpoint.index,
            endpoint.params,
            continuation,
          )
          .body<NextResponse>()

      val tabs =
        response.contents.singleColumnMusicWatchNextResultsRenderer
          ?.tabbedRenderer
          ?.watchNextTabbedResultsRenderer
          ?.tabs
      val firstQueue = tabs?.getOrNull(0)?.tabRenderer?.content?.musicQueueRenderer
      val playlistPanelRenderer =
        response.continuationContents?.playlistPanelContinuation
          ?: firstQueue?.content?.playlistPanelRenderer!!
      val title = firstQueue?.header?.musicQueueHeaderRenderer?.subtitle?.runs?.firstOrNull()?.text
      val lyricsEndpoint = tabs?.getOrNull(1)?.tabRenderer?.endpoint?.browseEndpoint
      val relatedEndpoint = tabs?.getOrNull(2)?.tabRenderer?.endpoint?.browseEndpoint

      val items =
        playlistPanelRenderer.contents.mapNotNull { content ->
          content.playlistPanelVideoRenderer?.let(NextPage::fromPlaylistPanelVideoRenderer)?.let {
            it to content.playlistPanelVideoRenderer.selected
          }
        }
      val songs = items.map { it.first }
      val currentIndex = items.indexOfFirst { it.second }.takeIf { it != -1 }

      // Follow automix continuation when present at the tail of the panel.
      val automixEndpoint =
        playlistPanelRenderer.contents
          .lastOrNull()
          ?.automixPreviewVideoRenderer
          ?.content
          ?.automixPlaylistVideoRenderer
          ?.navigationEndpoint
          ?.watchPlaylistEndpoint
      if (automixEndpoint != null) {
        val automixResult = next(automixEndpoint).getOrThrow()
        return@runCatching automixResult.copy(
          title = title,
          items = songs + automixResult.items,
          lyricsEndpoint = lyricsEndpoint,
          relatedEndpoint = relatedEndpoint,
          currentIndex = currentIndex,
          endpoint = automixEndpoint,
        )
      }

      NextResult(
        title = title,
        items = songs.filterBlockedArtists(),
        currentIndex = currentIndex,
        lyricsEndpoint = lyricsEndpoint,
        relatedEndpoint = relatedEndpoint,
        continuation = playlistPanelRenderer.continuations?.getContinuation(),
        endpoint = endpoint,
      )
    }

  suspend fun fetchTasteSignals(videoId: String): Result<TasteSignals> = runCatching {
    val response =
      innerTube
        .next(
          WEB_REMIX,
          videoId = videoId,
          playlistId = null,
          playlistSetVideoId = null,
          index = null,
          params = null,
        )
        .body<NextResponse>()
    parseTasteSignals(videoId, response)
  }

  fun parseTasteSignals(videoId: String, response: NextResponse): TasteSignals =
    YouTubeTasteParser.parse(videoId, response)

  suspend fun lyrics(endpoint: BrowseEndpoint): Result<String?> = runCatching {
    val response =
      innerTube.browse(WEB_REMIX, endpoint.browseId, endpoint.params).body<BrowseResponse>()
    response.contents
      ?.sectionListRenderer
      ?.contents
      ?.firstOrNull { it.musicDescriptionShelfRenderer != null }
      ?.musicDescriptionShelfRenderer
      ?.description
      ?.runs
      ?.joinToString(separator = "") { it.text }
  }

  suspend fun related(endpoint: BrowseEndpoint): Result<RelatedPage> = runCatching {
    val response = innerTube.browse(WEB_REMIX, endpoint.browseId).body<BrowseResponse>()
    val songs = mutableListOf<SongItem>()
    val albums = mutableListOf<AlbumItem>()
    val artists = mutableListOf<ArtistItem>()
    val playlists = mutableListOf<PlaylistItem>()

    fun addItem(item: YTItem, renderer: MusicResponsiveListItemRenderer?) {
      when (item) {
        is SongItem -> {
          val isAudioTrack =
            renderer
              ?.overlay
              ?.musicItemThumbnailOverlayRenderer
              ?.content
              ?.musicPlayButtonRenderer
              ?.playNavigationEndpoint
              ?.watchEndpoint
              ?.watchEndpointMusicSupportedConfigs
              ?.watchEndpointMusicConfig
              ?.musicVideoType == MUSIC_VIDEO_TYPE_ATV
          if (isAudioTrack) songs.add(item)
        }
        is AlbumItem -> albums.add(item)
        is ArtistItem -> artists.add(item)
        is PlaylistItem -> playlists.add(item)
      }
    }

    response.contents?.sectionListRenderer?.contents?.forEach { sectionContent ->
      sectionContent.musicCarouselShelfRenderer?.contents?.forEach { content ->
        val item =
          content.musicResponsiveListItemRenderer?.let(
            RelatedPage.Companion::fromMusicResponsiveListItemRenderer
          )
            ?: content.musicTwoRowItemRenderer?.let(
              RelatedPage.Companion::fromMusicTwoRowItemRenderer
            )
        if (item != null) addItem(item, content.musicResponsiveListItemRenderer)
      }

      sectionContent.musicShelfRenderer?.contents?.forEach { content ->
        content.musicResponsiveListItemRenderer
          ?.let(RelatedPage.Companion::fromMusicResponsiveListItemRenderer)
          ?.let { addItem(it, content.musicResponsiveListItemRenderer) }
      }

      sectionContent.itemSectionRenderer?.contents?.forEach { content ->
        content.musicResponsiveListItemRenderer
          ?.let(RelatedPage.Companion::fromMusicResponsiveListItemRenderer)
          ?.let { addItem(it, content.musicResponsiveListItemRenderer) }
      }
    }

    RelatedPage(songs, albums, artists, playlists)
  }

  suspend fun queue(
    videoIds: List<String>? = null,
    playlistId: String? = null,
  ): Result<List<SongItem>> = runCatching {
    if (videoIds != null) {
      assert(videoIds.size <= MAX_GET_QUEUE_SIZE)
    }
    innerTube
      .getQueue(WEB_REMIX, videoIds, playlistId)
      .body<GetQueueResponse>()
      .queueDatas
      .mapNotNull {
        it.content.playlistPanelVideoRenderer?.let(NextPage::fromPlaylistPanelVideoRenderer)
      }
  }

  suspend fun transcript(videoId: String): Result<String> = runCatching {
    val response = innerTube.getTranscript(WEB, videoId).body<GetTranscriptResponse>()
    response.actions
      ?.firstOrNull()
      ?.updateEngagementPanelAction
      ?.content
      ?.transcriptRenderer
      ?.body
      ?.transcriptBodyRenderer
      ?.cueGroups
      ?.joinToString(separator = "\n") { group ->
        val cue = group.transcriptCueGroupRenderer.cues[0].transcriptCueRenderer
        val time = cue.startOffsetMs
        val text = cue.cue.simpleText.trim('♪').trim(' ')
        "[%02d:%02d.%03d]$text".format(time / 60000, (time / 1000) % 60, time % 1000)
      }!!
  }

  suspend fun visitorData(): Result<String> = runCatching {
    Json.parseToJsonElement(innerTube.getSwJsData().bodyAsText().substring(5))
      .jsonArray[0]
      .jsonArray[2]
      .jsonArray
      .first {
        (it as? JsonPrimitive)?.contentOrNull?.let { candidate ->
          VISITOR_DATA_REGEX.containsMatchIn(candidate)
        } ?: false
      }
      .jsonPrimitive
      .content
  }

  suspend fun accountInfo(): Result<AccountInfo> = runCatching {
    YouTubeAccountParser.parseAccountInfo(innerTube.accountMenu(WEB_REMIX).bodyAsText())
  }

  suspend fun accountsList(): Result<List<YouTubeAccountEntry>> = runCatching {
    YouTubeAccountParser.parseAccountsList(innerTube.accountsList().bodyAsText())
  }

  suspend fun feedback(tokens: List<String>): Result<Boolean> = runCatching {
    innerTube.feedback(WEB_REMIX, tokens).body<FeedbackResponse>().feedbackResponses.all {
      it.isProcessed
    }
  }

  /** Adds a song to the user's library using a fresh feedback token from the `next` endpoint. */
  suspend fun addSongToLibrary(videoId: String): Result<Boolean> = runCatching {
    val nextResult = next(WatchEndpoint(videoId = videoId)).getOrThrow()
    val song =
      nextResult.items.find { it.id == videoId }
        ?: throw Exception("Song not found in next response")
    val addToken = song.libraryAddToken ?: throw Exception("Add to library token not available")
    feedback(listOf(addToken)).getOrThrow()
  }

  /**
   * Removes a song from the user's library using a fresh feedback token from the `next` endpoint.
   */
  suspend fun removeSongFromLibrary(videoId: String): Result<Boolean> = runCatching {
    val nextResult = next(WatchEndpoint(videoId = videoId)).getOrThrow()
    val song =
      nextResult.items.find { it.id == videoId }
        ?: throw Exception("Song not found in next response")
    val removeToken =
      song.libraryRemoveToken ?: throw Exception("Remove from library token not available")
    feedback(listOf(removeToken)).getOrThrow()
  }

  /** Toggles a song's library state using fresh tokens fetched from the API. */
  suspend fun toggleSongLibrary(videoId: String, addToLibrary: Boolean): Result<Boolean> =
    runCatching {
      if (addToLibrary) addSongToLibrary(videoId).getOrThrow()
      else removeSongFromLibrary(videoId).getOrThrow()
    }

  suspend fun getMediaInfo(videoId: String): Result<MediaInfo> = runCatching {
    return innerTube.getMediaInfo(videoId)
  }

  @JvmInline
  value class SearchFilter(val value: String) {
    companion object {
      val FILTER_SONG = SearchFilter("EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D")
      val FILTER_VIDEO = SearchFilter("EgWKAQIQAWoKEAkQChAFEAMQBA%3D%3D")
      val FILTER_ALBUM = SearchFilter("EgWKAQIYAWoKEAkQChAFEAMQBA%3D%3D")
      val FILTER_ARTIST = SearchFilter("EgWKAQIgAWoKEAkQChAFEAMQBA%3D%3D")
      val FILTER_FEATURED_PLAYLIST = SearchFilter("EgeKAQQoADgBagwQDhAKEAMQBRAJEAQ%3D")
      val FILTER_COMMUNITY_PLAYLIST = SearchFilter("EgeKAQQoAEABagoQAxAEEAoQCRAF")
      val FILTER_PODCAST = SearchFilter("EgWKAQJQAWoKEAkQBRAKEAMQBA%3D%3D")
      val FILTER_EPISODE = SearchFilter("EgWKAQJIAWoKEAkQBRAKEAMQBA%3D%3D")
    }
  }

  @JvmInline
  value class LibraryFilter(val value: String) {
    companion object {
      val FILTER_RECENT_ACTIVITY =
        LibraryFilter("4qmFsgIrEhdGRW11c2ljX2xpYnJhcnlfbGFuZGluZxoQZ2dNR0tnUUlCaEFCb0FZQg%3D%3D")
      val FILTER_RECENTLY_PLAYED =
        LibraryFilter("4qmFsgIrEhdGRW11c2ljX2xpYnJhcnlfbGFuZGluZxoQZ2dNR0tnUUlCUkFCb0FZQg%3D%3D")
      val FILTER_PLAYLISTS_ALPHABETICAL =
        LibraryFilter("4qmFsgIrEhdGRW11c2ljX2xpa2VkX3BsYXlsaXN0cxoQZ2dNR0tnUUlBUkFBb0FZQg%3D%3D")
      val FILTER_PLAYLISTS_RECENTLY_SAVED =
        LibraryFilter("4qmFsgIrEhdGRW11c2ljX2xpa2VkX3BsYXlsaXN0cxoQZ2dNR0tnUUlBQkFCb0FZQg%3D%3D")
    }
  }

  const val MAX_GET_QUEUE_SIZE = 1000

  private val VISITOR_DATA_REGEX = Regex("^Cg[t|s]")
  private const val NONCE_ALPHABET =
    "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-_"

  fun getNewPipeStreamUrls(videoId: String): List<Pair<Int, String>> =
    NewPipeExtractor.newPipePlayer(videoId)

  suspend fun newPipePlayer(
    videoId: String,
    tempRes: PlayerResponse,
  ): PlayerResponse? {
    if (tempRes.playabilityStatus.status != "OK") return null

    val streamsList = getNewPipeStreamUrls(videoId)
    if (streamsList.isEmpty()) return null
    val urlByItag = streamsList.toMap()

    val decodedSigResponse =
      tempRes.copy(
        streamingData =
          tempRes.streamingData?.copy(
            formats =
              tempRes.streamingData.formats?.map { format ->
                format.copy(url = urlByItag[format.itag] ?: format.url)
              },
            adaptiveFormats =
              tempRes.streamingData.adaptiveFormats.map { adaptiveFormat ->
                adaptiveFormat.copy(url = urlByItag[adaptiveFormat.itag] ?: adaptiveFormat.url)
              },
          )
      )

    val hasAnyUrl =
      decodedSigResponse.streamingData?.adaptiveFormats?.any { it.url != null } == true ||
        decodedSigResponse.streamingData?.formats?.any { it.url != null } == true

    return if (hasAnyUrl) decodedSigResponse else null
  }

  suspend fun comments(videoId: String): Result<Pair<List<CommentThreadRenderer>, String?>> =
    runCatching {
      val response = innerTube.next(WEB, videoId, null, null, null, null, null).body<NextResponse>()
      val token =
        YouTubeCommentParser.extractInitialCommentsToken(response)
          ?: throw Exception("No comment continuation token found for videoId=$videoId")
      commentContinuation(token).getOrThrow()
    }

  suspend fun commentContinuation(
    continuationToken: String
  ): Result<Pair<List<CommentThreadRenderer>, String?>> = runCatching {
    val response =
      innerTube.next(WEB, null, null, null, null, null, continuationToken).body<CommentResponse>()
    YouTubeCommentParser.parseCommentContinuation(response)
  }

  suspend fun commentReplies(replyToken: String): Result<Pair<List<CommentRenderer>, String?>> =
    runCatching {
      val response =
        innerTube.next(WEB, null, null, null, null, null, replyToken).body<CommentResponse>()
      YouTubeCommentParser.parseCommentReplies(response)
    }
}
