package vex.sonance.innertube

import io.ktor.client.call.body
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.Artist
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.GridRenderer
import vex.sonance.innertube.models.MusicCarouselShelfRenderer
import vex.sonance.innertube.models.MusicShelfRenderer
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.Run
import vex.sonance.innertube.models.SectionListRenderer
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_PODCAST_EPISODE
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.models.YouTubeClient.Companion.WEB_REMIX
import vex.sonance.innertube.models.extractCountText
import vex.sonance.innertube.models.filterBlockedArtists
import vex.sonance.innertube.models.getContinuation
import vex.sonance.innertube.models.getItems
import vex.sonance.innertube.models.oddElements
import vex.sonance.innertube.models.response.BrowseResponse
import vex.sonance.innertube.pages.AlbumPage
import vex.sonance.innertube.pages.ArtistItemsContinuationPage
import vex.sonance.innertube.pages.ArtistItemsPage
import vex.sonance.innertube.pages.ArtistPage
import vex.sonance.innertube.pages.BrowseResult
import vex.sonance.innertube.pages.ExplorePage
import vex.sonance.innertube.pages.HomePage
import vex.sonance.innertube.pages.LibraryContinuationPage
import vex.sonance.innertube.pages.LibraryPage
import vex.sonance.innertube.pages.MoodAndGenres
import vex.sonance.innertube.pages.NewReleaseAlbumPage
import vex.sonance.innertube.pages.PlaylistContinuationPage
import vex.sonance.innertube.pages.PlaylistPage
import vex.sonance.innertube.pages.PodcastPage
import vex.sonance.innertube.pages.RelatedPage
import vex.sonance.innertube.pages.SearchSummaryPage
import vex.sonance.metadata.cleaner.ApiText

/**
 * Parses browse responses (albums, artists, playlists, home, explore, library) into domain page
 * models.
 */
internal object YouTubeBrowseParser {
  private const val MAX_CONTINUATION_REQUESTS = 50

  fun extractAlbumDescriptionRuns(response: BrowseResponse): List<Run>? {
    val tabContents = response.allTabContents()
    val header = response.header
    val rawRuns = sequence {
      tabContents.forEach { content ->
        content.musicDescriptionShelfRenderer?.description?.runs?.let { yield(it) }
      }
      header?.musicDetailHeaderRenderer?.description?.runs?.let { yield(it) }
      header?.musicImmersiveHeaderRenderer?.description?.runs?.let { yield(it) }
      header
        ?.musicEditablePlaylistDetailHeaderRenderer
        ?.header
        ?.musicDetailHeaderRenderer
        ?.description
        ?.runs
        ?.let { yield(it) }
      header
        ?.musicEditablePlaylistDetailHeaderRenderer
        ?.header
        ?.musicResponsiveHeaderRenderer
        ?.description
        ?.runs
        ?.let { yield(it) }
      tabContents.forEach { content ->
        content.musicResponsiveHeaderRenderer?.description?.runs?.let { yield(it) }
      }
    }
      .firstOrNull()
    return rawRuns?.cleanRuns()
  }

  fun parsePrivateAlbum(
    browseId: String,
    response: BrowseResponse,
    description: String?,
    descriptionRuns: List<Run>?,
  ): AlbumPage {
    val detailHeader = response.header?.musicDetailHeaderRenderer!!
    val playlistId =
      detailHeader.menu.menuRenderer.topLevelButtons
        ?.firstOrNull()
        ?.buttonRenderer
        ?.navigationEndpoint
        ?.watchPlaylistEndpoint
        ?.playlistId!!

    val albumItem =
      AlbumItem(
        browseId = browseId,
        playlistId = playlistId,
        title = detailHeader.title.runs?.firstOrNull()?.text?.let(ApiText::clean)!!,
        artists =
          detailHeader.subtitle.runs
            ?.filter { it.navigationEndpoint != null }
            ?.map {
              Artist(
                name = ApiText.clean(it.text),
                id = it.navigationEndpoint?.browseEndpoint?.browseId,
              )
            },
        year = detailHeader.subtitle.runs?.lastOrNull()?.text?.toIntOrNull(),
        thumbnail =
          detailHeader.thumbnail.croppedSquareThumbnailRenderer
            ?.thumbnail
            ?.thumbnails
            ?.lastOrNull()!!
            .url,
        explicit = false,
        description = description,
      )

    val songs =
      response
        .firstSingleColumnSectionList()
        ?.contents
        ?.firstOrNull()
        ?.musicShelfRenderer
        ?.contents
        ?.getItems()
        ?.mapNotNull { AlbumPage.getSong(it, albumItem) }!!
        .toMutableList()

    return AlbumPage(
      album = albumItem,
      songs = songs,
      otherVersions = emptyList(),
      description = description,
      descriptionRuns = descriptionRuns,
    )
  }

  fun buildPublicAlbumItem(
    browseId: String,
    response: BrowseResponse,
    description: String?,
  ): AlbumItem {
    val playlistId =
      response.microformat?.microformatDataRenderer?.urlCanonical?.substringAfterLast('=')
        ?: AlbumPage.getPlaylistId(response)
        ?: browseId.removePrefix("VL")
    val header = response.firstResponsiveHeader()

    val title =
      header?.title?.runs?.firstOrNull()?.text?.let(ApiText::clean)
        ?: AlbumPage.getTitle(response)
        ?: "Unknown Album"
    val artists =
      header?.straplineTextOne?.runs?.oddElements()?.map {
        Artist(name = ApiText.clean(it.text), id = it.navigationEndpoint?.browseEndpoint?.browseId)
      } ?: AlbumPage.getArtists(response)
    val year =
      header?.subtitle?.runs?.lastOrNull()?.text?.toIntOrNull() ?: AlbumPage.getYear(response)
    val thumbnail =
      header?.thumbnail?.musicThumbnailRenderer?.thumbnail?.thumbnails?.lastOrNull()?.url
        ?: AlbumPage.getThumbnail(response)
        ?: ""

    return AlbumItem(
      browseId = browseId,
      playlistId = playlistId,
      title = title,
      artists = artists,
      year = year,
      thumbnail = thumbnail,
      explicit = false,
      description = description,
    )
  }

  fun parseAlbumCarouselMatches(
    response: BrowseResponse,
    titlePredicate: (String) -> Boolean,
  ): List<AlbumItem> =
    response
      .secondarySectionList()
      ?.contents
      ?.find { content ->
        content.musicCarouselShelfRenderer
          ?.header
          ?.musicCarouselShelfBasicHeaderRenderer
          ?.title
          ?.runs
          ?.any { titlePredicate(it.text) } == true
      }
      ?.musicCarouselShelfRenderer
      ?.contents
      ?.mapNotNull { it.musicTwoRowItemRenderer }
      ?.mapNotNull(NewReleaseAlbumPage::fromMusicTwoRowItemRenderer)
      .orEmpty()

  suspend fun fetchAllAlbumSongs(
    innerTube: InnerTube,
    playlistId: String,
    album: AlbumItem?,
  ): List<SongItem> {
    val browseId = if (playlistId.startsWith("VL")) playlistId else "VL$playlistId"
    var response = innerTube.browse(WEB_REMIX, browseId).body<BrowseResponse>()
    val shelfContents = extractInitialAlbumShelfContents(response)

    val songs =
      shelfContents
        ?.getItems()
        ?.mapNotNull { AlbumPage.getSong(it, album) }
        .orEmpty()
        .toMutableList()
    var continuation = shelfContents?.getContinuation()
    val seenContinuations = mutableSetOf<String>()
    var requestCount = 0

    while (continuation != null && requestCount < MAX_CONTINUATION_REQUESTS) {
      if (!seenContinuations.add(continuation)) break
      requestCount++

      response =
        innerTube.browse(client = WEB_REMIX, continuation = continuation).body<BrowseResponse>()
      songs +=
        response.onResponseReceivedActions
          ?.firstOrNull()
          ?.appendContinuationItemsAction
          ?.continuationItems
          ?.getItems()
          ?.mapNotNull { AlbumPage.getSong(it, album) }
          .orEmpty()
      continuation =
        response.continuationContents
          ?.musicPlaylistShelfContinuation
          ?.continuations
          ?.getContinuation()
    }
    return songs
  }

  private fun extractInitialAlbumShelfContents(
    response: BrowseResponse
  ): List<MusicShelfRenderer.Content>? {
    val secondaryFirst = response.secondarySectionList()?.contents?.firstOrNull()
    val primaryFirst = response.firstSingleColumnSectionList()?.contents?.firstOrNull()
    return secondaryFirst?.musicPlaylistShelfRenderer?.contents
      ?: primaryFirst?.musicPlaylistShelfRenderer?.contents
      ?: secondaryFirst?.musicShelfRenderer?.contents
      ?: primaryFirst?.musicShelfRenderer?.contents
  }

  fun parseArtistPage(browseId: String, response: BrowseResponse): ArtistPage {
    val descriptionRuns =
      response.contents
        ?.sectionListRenderer
        ?.contents
        ?.firstOrNull { it.musicDescriptionShelfRenderer != null }
        ?.musicDescriptionShelfRenderer
        ?.description
        ?.runs
        ?.cleanRuns()
        ?: response.header?.musicImmersiveHeaderRenderer?.description?.runs?.cleanRuns()

    val header = response.header
    val firstSectionItem =
      response
        .firstSingleColumnSectionList()
        ?.contents
        ?.firstOrNull()
        ?.musicShelfRenderer
        ?.contents
        ?.firstOrNull()
        ?.musicResponsiveListItemRenderer

    val title =
      header?.musicImmersiveHeaderRenderer?.title?.runs?.firstOrNull()?.text?.let(ApiText::clean)
        ?: header?.musicVisualHeaderRenderer?.title?.runs?.firstOrNull()?.text?.let(ApiText::clean)
        ?: header?.musicHeaderRenderer?.title?.runs?.firstOrNull()?.text?.let(ApiText::clean)!!

    val thumbnail =
      header?.musicImmersiveHeaderRenderer?.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl()
        ?: header
          ?.musicVisualHeaderRenderer
          ?.foregroundThumbnail
          ?.musicThumbnailRenderer
          ?.getThumbnailUrl()
        ?: header?.musicDetailHeaderRenderer?.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl()

    val immersive = header?.musicImmersiveHeaderRenderer
    val subscriberCountText =
      immersive
        ?.subscriptionButton2
        ?.subscribeButtonRenderer
        ?.subscriberCountWithSubscribeText
        .extractCountText()
        ?: immersive
          ?.subscriptionButton
          ?.subscribeButtonRenderer
          ?.longSubscriberCountText
          .extractCountText()
        ?: immersive
          ?.subscriptionButton
          ?.subscribeButtonRenderer
          ?.shortSubscriberCountText
          .extractCountText()

    return ArtistPage(
      artist =
        ArtistItem(
          id = browseId,
          title = title,
          thumbnail = thumbnail,
          channelId = immersive?.subscriptionButton?.subscribeButtonRenderer?.channelId,
          playEndpoint =
            firstSectionItem
              ?.overlay
              ?.musicItemThumbnailOverlayRenderer
              ?.content
              ?.musicPlayButtonRenderer
              ?.playNavigationEndpoint
              ?.watchEndpoint,
          shuffleEndpoint =
            immersive?.playButton?.buttonRenderer?.navigationEndpoint?.watchEndpoint
              ?: firstSectionItem?.navigationEndpoint?.watchPlaylistEndpoint,
          radioEndpoint =
            immersive?.startRadioButton?.buttonRenderer?.navigationEndpoint?.watchEndpoint,
        ),
      sections =
        response
          .firstSingleColumnSectionList()
          ?.contents
          ?.mapNotNull(ArtistPage::fromSectionListRendererContent)!!,
      description = descriptionRuns?.joinToString(separator = "") { it.text },
      subscriberCountText = subscriberCountText,
      monthlyListenerCount = immersive?.monthlyListenerCount.extractCountText(),
      descriptionRuns = descriptionRuns,
    )
  }

  fun parseArtistItems(response: BrowseResponse): ArtistItemsPage {
    val sectionContent = response.firstSingleColumnSectionList()?.contents?.firstOrNull()
    val gridRenderer = sectionContent?.gridRenderer
    val carouselRenderer = sectionContent?.musicCarouselShelfRenderer
    val playlistShelfRenderer = sectionContent?.musicPlaylistShelfRenderer
    val musicShelfRenderer = sectionContent?.musicShelfRenderer

    return when {
      gridRenderer != null ->
        ArtistItemsPage(
          title =
            gridRenderer.header?.gridHeaderRenderer?.title?.runs?.firstOrNull()?.text.orEmpty(),
          items =
            gridRenderer.items.mapNotNull {
              it.musicTwoRowItemRenderer?.let(
                ArtistItemsPage.Companion::fromMusicTwoRowItemRenderer
              )
            },
          continuation = gridRenderer.continuations?.getContinuation(),
        )
      carouselRenderer != null ->
        ArtistItemsPage(
          title =
            carouselRenderer.header
              ?.musicCarouselShelfBasicHeaderRenderer
              ?.title
              ?.runs
              ?.firstOrNull()
              ?.text
              .orEmpty(),
          items =
            carouselRenderer.contents.mapNotNull { content ->
              content.musicTwoRowItemRenderer?.let(
                ArtistItemsPage.Companion::fromMusicTwoRowItemRenderer
              )
                ?: content.musicResponsiveListItemRenderer?.let(
                  ArtistItemsPage.Companion::fromMusicResponsiveListItemRenderer
                )
            },
          continuation = null,
        )
      musicShelfRenderer != null ->
        ArtistItemsPage(
          title =
            musicShelfRenderer.title?.runs?.firstOrNull()?.text
              ?: response.header?.musicHeaderRenderer?.title?.runs?.firstOrNull()?.text
              ?: "",
          items =
            musicShelfRenderer.contents
              ?.getItems()
              ?.mapNotNull(ArtistItemsPage.Companion::fromMusicResponsiveListItemRenderer)
              ?: emptyList(),
          continuation = musicShelfRenderer.continuations?.getContinuation(),
        )
      else ->
        ArtistItemsPage(
          title =
            response.header
              ?.musicHeaderRenderer
              ?.title
              ?.runs
              ?.firstOrNull()
              ?.text
              ?.let(ApiText::clean) ?: "",
          items =
            playlistShelfRenderer
              ?.contents
              ?.getItems()
              ?.mapNotNull(ArtistItemsPage.Companion::fromMusicResponsiveListItemRenderer)
              ?: emptyList(),
          continuation = playlistShelfRenderer?.contents?.getContinuation(),
        )
    }
  }

  fun parseArtistItemsContinuation(response: BrowseResponse): ArtistItemsContinuationPage {
    response.continuationContents?.gridContinuation?.let { gridContinuation ->
      val items =
        gridContinuation.items.mapNotNull {
          it.musicTwoRowItemRenderer?.let(ArtistItemsPage.Companion::fromMusicTwoRowItemRenderer)
        }
      return ArtistItemsContinuationPage(
        items = items,
        continuation =
          if (items.isEmpty()) null else gridContinuation.continuations?.getContinuation(),
      )
    }

    response.continuationContents?.musicPlaylistShelfContinuation?.let { shelfContinuation ->
      val items =
        shelfContinuation.contents
          .getItems()
          .mapNotNull(ArtistItemsPage.Companion::fromMusicResponsiveListItemRenderer)
      return ArtistItemsContinuationPage(
        items = items,
        continuation =
          if (items.isEmpty()) null else shelfContinuation.continuations?.getContinuation(),
      )
    }

    val continuationItems =
      response.onResponseReceivedActions
        ?.firstOrNull()
        ?.appendContinuationItemsAction
        ?.continuationItems
    val items =
      continuationItems
        ?.getItems()
        ?.mapNotNull(ArtistItemsPage.Companion::fromMusicResponsiveListItemRenderer) ?: emptyList()
    return ArtistItemsContinuationPage(
      items = items,
      continuation = if (items.isEmpty()) null else continuationItems?.getContinuation(),
    )
  }

  suspend fun parsePlaylistPage(
    innerTube: InnerTube,
    playlistId: String,
    response: BrowseResponse,
    fetchPodcastFallback: suspend (String) -> Result<PlaylistPage>,
  ): PlaylistPage {
    val base = response.firstTwoColumnSectionList()?.contents?.firstOrNull()
    val header =
      base?.musicResponsiveHeaderRenderer
        ?: base?.musicEditablePlaylistDetailHeaderRenderer?.header?.musicResponsiveHeaderRenderer

    val secondarySectionList = response.secondarySectionList()
    val firstSecondary = secondarySectionList?.contents?.firstOrNull()
    val vlItems =
      firstSecondary
        ?.let {
          it.musicPlaylistShelfRenderer?.contents?.getItems()
            ?: it.musicShelfRenderer?.contents?.getItems()
        }
        .orEmpty()

    val isPodcastPlaylist =
      vlItems
        .mapNotNull { it.musicVideoType }
        .let { types ->
          types.isNotEmpty() && types.all { it == MUSIC_VIDEO_TYPE_PODCAST_EPISODE }
        }
    if (header == null || isPodcastPlaylist) {
      fetchPodcastFallback(playlistId)
        .getOrNull()
        ?.takeIf { it.songs.isNotEmpty() }
        ?.let {
          return it
        }
    }

    var related = secondarySectionList?.contents?.let { parseRelatedItems(it.drop(1)) }
    if (related.isNullOrEmpty()) {
      secondarySectionList?.continuations?.getContinuation()?.let { continuationToken ->
        val continuationResponse =
          innerTube
            .browse(client = WEB_REMIX, continuation = continuationToken, setLogin = true)
            .body<BrowseResponse>()
        continuationResponse.continuationContents?.sectionListContinuation?.contents?.let {
          val parsed = parseRelatedItems(it)
          if (parsed.isNotEmpty()) related = parsed
        }
      }
    }

    val songsContinuation = firstSecondary?.let { content ->
      content.musicPlaylistShelfRenderer?.contents?.getContinuation()
        ?: content.musicPlaylistShelfRenderer?.continuations?.getContinuation()
        ?: content.musicShelfRenderer?.contents?.getContinuation()
        ?: content.musicShelfRenderer?.continuations?.getContinuation()
    }

    return PlaylistPage(
      playlist =
        PlaylistItem(
          id = playlistId,
          title = header?.title?.runs?.firstOrNull()?.text?.let(ApiText::clean) ?: "",
          author =
            header?.straplineTextOne?.runs?.firstOrNull()?.let {
              Artist(
                name = ApiText.clean(it.text),
                id = it.navigationEndpoint?.browseEndpoint?.browseId,
              )
            },
          songCountText = header?.secondSubtitle?.runs?.firstOrNull()?.text,
          thumbnail =
            header?.thumbnail?.musicThumbnailRenderer?.thumbnail?.thumbnails?.lastOrNull()?.url
              ?: "",
          playEndpoint = null,
          shuffleEndpoint =
            header
              ?.buttons
              ?.lastOrNull()
              ?.menuRenderer
              ?.items
              ?.firstOrNull()
              ?.menuNavigationItemRenderer
              ?.navigationEndpoint
              ?.watchPlaylistEndpoint,
          radioEndpoint =
            header
              ?.buttons
              ?.getOrNull(2)
              ?.menuRenderer
              ?.items
              ?.find { it.menuNavigationItemRenderer?.icon?.iconType == "MIX" }
              ?.menuNavigationItemRenderer
              ?.navigationEndpoint
              ?.watchPlaylistEndpoint,
          isEditable = base?.musicEditablePlaylistDetailHeaderRenderer != null,
        ),
      songs = vlItems.mapNotNull(PlaylistPage.Companion::fromMusicResponsiveListItemRenderer),
      songsContinuation = songsContinuation,
      continuation = secondarySectionList?.continuations?.getContinuation(),
      related = related?.ifEmpty { null },
    )
  }

  fun parsePodcastPage(showId: String, response: BrowseResponse): PlaylistPage {
    val header = response.firstResponsiveHeader()
    val shelf = response.secondarySectionList()?.contents?.firstOrNull()?.musicShelfRenderer
    val title = header?.title?.runs?.firstOrNull()?.text?.let(ApiText::clean) ?: ""
    val show = Artist(name = title, id = PodcastPage.showBrowseId(showId))

    return PlaylistPage(
      playlist =
        PlaylistItem(
          id = showId,
          title = title,
          author =
            header?.straplineTextOne?.runs?.firstOrNull()?.let {
              Artist(
                name = ApiText.clean(it.text),
                id = it.navigationEndpoint?.browseEndpoint?.browseId,
              )
            },
          songCountText = null,
          thumbnail =
            header?.thumbnail?.musicThumbnailRenderer?.thumbnail?.thumbnails?.lastOrNull()?.url,
          playEndpoint = null,
          shuffleEndpoint = null,
          radioEndpoint = null,
          isPodcast = true,
        ),
      songs =
        shelf?.contents.orEmpty().mapNotNull { content ->
          content.musicMultiRowListItemRenderer?.let { PodcastPage.episode(it, show) }
        },
      songsContinuation = shelf?.continuations?.getContinuation(),
      continuation = null,
    )
  }

  fun parsePlaylistContinuation(response: BrowseResponse): PlaylistContinuationPage {
    val shelfContents =
      response.continuationContents?.musicPlaylistShelfContinuation?.contents.orEmpty()
    val appendedContents =
      response.onResponseReceivedActions
        ?.firstOrNull()
        ?.appendContinuationItemsAction
        ?.continuationItems
        .orEmpty()
    // Podcast show pages continue with a plain shelf of episode rows.
    val episodeContents = response.continuationContents?.musicShelfContinuation?.contents.orEmpty()
    val allContents = shelfContents + appendedContents + episodeContents

    val songs = allContents.mapNotNull { content ->
      content.musicResponsiveListItemRenderer?.let(
        PlaylistPage.Companion::fromMusicResponsiveListItemRenderer
      ) ?: content.musicMultiRowListItemRenderer?.let { PodcastPage.episode(it) }
    }

    val nextContinuation =
      if (songs.isEmpty()) {
        null
      } else {
        response.continuationContents
          ?.musicPlaylistShelfContinuation
          ?.continuations
          ?.getContinuation()
          ?: response.continuationContents?.musicShelfContinuation?.continuations?.getContinuation()
          ?: response.onResponseReceivedActions
            ?.firstOrNull()
            ?.appendContinuationItemsAction
            ?.continuationItems
            ?.getContinuation()
      }

    return PlaylistContinuationPage(songs = songs, continuation = nextContinuation)
  }

  fun parseRelatedItems(contents: List<SectionListRenderer.Content>): List<YTItem> =
    contents.flatMap { content ->
      content.musicCarouselShelfRenderer?.let { renderer ->
        renderer.contents
          .mapNotNull { it.musicTwoRowItemRenderer }
          .mapNotNull(RelatedPage.Companion::fromMusicTwoRowItemRenderer)
      }
        ?: content.musicShelfRenderer
          ?.contents
          ?.getItems()
          ?.mapNotNull(SearchSummaryPage.Companion::fromMusicResponsiveListItemRenderer)
        ?: emptyList()
    }

  fun parseHomePage(response: BrowseResponse): HomePage {
    val sectionList = response.firstSingleColumnSectionList()
    val continuation = sectionList?.continuations?.getContinuation()
    val sections =
      sectionList
        ?.contents
        .orEmpty()
        .mapNotNull { it.musicCarouselShelfRenderer }
        .mapNotNull(HomePage.Section.Companion::fromMusicCarouselShelfRenderer)
    val chips =
      sectionList
        ?.header
        ?.chipCloudRenderer
        ?.chips
        ?.mapNotNull(HomePage.Chip.Companion::fromChipCloudChipRenderer)
    return HomePage(chips, sections, continuation).filterBlockedArtists()
  }

  fun parseHomeContinuation(response: BrowseResponse): HomePage {
    val sectionListContinuation = response.continuationContents?.sectionListContinuation
    return HomePage(
      chips = null,
      sections =
        sectionListContinuation
          ?.contents
          ?.mapNotNull { it.musicCarouselShelfRenderer }
          ?.mapNotNull(HomePage.Section.Companion::fromMusicCarouselShelfRenderer)
          .orEmpty(),
      continuation = sectionListContinuation?.continuations?.getContinuation(),
    )
  }

  fun parseExplorePage(response: BrowseResponse): ExplorePage {
    val contents = response.firstSingleColumnSectionList()?.contents.orEmpty()
    val newReleasesCarousel =
      contents
        .find {
          it.musicCarouselShelfRenderer
            ?.header
            ?.musicCarouselShelfBasicHeaderRenderer
            ?.moreContentButton
            ?.buttonRenderer
            ?.navigationEndpoint
            ?.browseEndpoint
            ?.browseId == "FEmusic_new_releases_albums"
        }
        ?.musicCarouselShelfRenderer

    val moodGenresCarousel =
      contents
        .find {
          it.musicCarouselShelfRenderer
            ?.header
            ?.musicCarouselShelfBasicHeaderRenderer
            ?.moreContentButton
            ?.buttonRenderer
            ?.navigationEndpoint
            ?.browseEndpoint
            ?.browseId == "FEmusic_moods_and_genres"
        }
        ?.musicCarouselShelfRenderer

    return ExplorePage(
      newReleaseAlbums =
        newReleasesCarousel
          ?.contents
          ?.mapNotNull { it.musicTwoRowItemRenderer }
          ?.mapNotNull(NewReleaseAlbumPage::fromMusicTwoRowItemRenderer)
          .orEmpty(),
      moodAndGenres =
        moodGenresCarousel
          ?.contents
          ?.mapNotNull { it.musicNavigationButtonRenderer }
          ?.mapNotNull(MoodAndGenres.Companion::fromMusicNavigationButtonRenderer)
          .orEmpty(),
    )
  }

  fun parseBrowseResult(response: BrowseResponse): BrowseResult =
    BrowseResult(
      title = response.header?.musicHeaderRenderer?.title?.runs?.firstOrNull()?.text,
      items =
        response
          .firstSingleColumnSectionList()
          ?.contents
          ?.mapNotNull { content ->
            when {
              content.gridRenderer != null ->
                BrowseResult.Item(
                  title =
                    content.gridRenderer.header
                      ?.gridHeaderRenderer
                      ?.title
                      ?.runs
                      ?.firstOrNull()
                      ?.text,
                  items =
                    content.gridRenderer.items
                      .mapNotNull(GridRenderer.Item::musicTwoRowItemRenderer)
                      .mapNotNull(RelatedPage.Companion::fromMusicTwoRowItemRenderer),
                )
              content.musicCarouselShelfRenderer != null ->
                BrowseResult.Item(
                  title =
                    content.musicCarouselShelfRenderer.header
                      ?.musicCarouselShelfBasicHeaderRenderer
                      ?.title
                      ?.runs
                      ?.firstOrNull()
                      ?.text,
                  items =
                    content.musicCarouselShelfRenderer.contents
                      .mapNotNull(MusicCarouselShelfRenderer.Content::musicTwoRowItemRenderer)
                      .mapNotNull(RelatedPage.Companion::fromMusicTwoRowItemRenderer),
                )
              else -> null
            }
          }
          .orEmpty(),
    )

  fun parseLibraryPage(browseId: String, tabIndex: Int, response: BrowseResponse): LibraryPage {
    val tabs = response.contents?.singleColumnBrowseResultsRenderer?.tabs
    val content =
      tabs?.getOrNull(tabIndex)?.tabRenderer?.content?.sectionListRenderer?.contents?.firstOrNull()

    return when {
      content?.gridRenderer != null ->
        LibraryPage(
          items =
            content.gridRenderer.items
              .mapNotNull(GridRenderer.Item::musicTwoRowItemRenderer)
              .mapNotNull(LibraryPage.Companion::fromMusicTwoRowItemRenderer),
          continuation = content.gridRenderer.continuations?.getContinuation(),
        )
      else -> {
        val shelfContents =
          content?.musicShelfRenderer?.contents
            ?: throw IllegalStateException("No content found for browseId=$browseId")
        val parsedItems =
          shelfContents
            .mapNotNull(MusicShelfRenderer.Content::musicResponsiveListItemRenderer)
            .mapNotNull(LibraryPage.Companion::fromMusicResponsiveListItemRenderer)
        LibraryPage(
          items = parsedItems,
          continuation = content.musicShelfRenderer.continuations?.getContinuation(),
        )
      }
    }
  }

  fun parseLibraryContinuation(response: BrowseResponse): LibraryContinuationPage {
    val contents = response.continuationContents
    return when {
      contents?.gridContinuation != null ->
        LibraryContinuationPage(
          items =
            contents.gridContinuation.items
              .mapNotNull(GridRenderer.Item::musicTwoRowItemRenderer)
              .mapNotNull(LibraryPage.Companion::fromMusicTwoRowItemRenderer),
          continuation = contents.gridContinuation.continuations?.getContinuation(),
        )
      else ->
        LibraryContinuationPage(
          items =
            contents
              ?.musicShelfContinuation
              ?.contents!!
              .mapNotNull(MusicShelfRenderer.Content::musicResponsiveListItemRenderer)
              .mapNotNull(LibraryPage.Companion::fromMusicResponsiveListItemRenderer),
          continuation = contents.musicShelfContinuation.continuations?.getContinuation(),
        )
    }
  }
}
