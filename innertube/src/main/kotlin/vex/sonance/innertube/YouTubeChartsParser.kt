package vex.sonance.innertube

import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.Artist
import vex.sonance.innertube.models.MusicCarouselShelfRenderer
import vex.sonance.innertube.models.MusicResponsiveListItemRenderer
import vex.sonance.innertube.models.MusicShelfRenderer
import vex.sonance.innertube.models.MusicTwoRowItemRenderer
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.models.getContinuation
import vex.sonance.innertube.models.response.BrowseResponse
import vex.sonance.innertube.pages.ChartsPage
import vex.sonance.innertube.pages.extractAlbumArtists
import vex.sonance.innertube.pages.extractAlbumPlaylistId
import vex.sonance.innertube.pages.extractExplicitBadge
import vex.sonance.innertube.pages.extractSongArtists
import vex.sonance.innertube.pages.extractTitle
import vex.sonance.metadata.cleaner.ApiText

/** Parses YouTube Music charts browse responses into [ChartsPage] sections. */
internal object YouTubeChartsParser {
  fun parseChartsPage(response: BrowseResponse): ChartsPage {
    val contents =
      response.firstSingleColumnSectionList()?.contents
        ?: response.continuationContents?.sectionListContinuation?.contents.orEmpty()
    val sections = buildList {
      for (content in contents) {
        content.musicCarouselShelfRenderer?.let { parseCarouselSection(it)?.let(::add) }
        content.musicShelfRenderer?.let { parseShelfSection(it)?.let(::add) }
        content.gridRenderer?.let { grid ->
          val title =
            grid.header?.gridHeaderRenderer?.title?.runs?.firstOrNull()?.text ?: return@let
          val items =
            grid.items.mapNotNull { it.musicTwoRowItemRenderer?.let(::convertMusicTwoRowItem) }
          if (items.isNotEmpty()) {
            add(
              ChartsPage.ChartSection(
                title = title,
                items = items,
                chartType = ChartsPage.ChartType.NEW_RELEASES,
              )
            )
          }
        }
      }
    }

    return ChartsPage(
      sections = sections,
      continuation =
        response.continuationContents?.sectionListContinuation?.continuations?.getContinuation(),
    )
  }

  private fun parseShelfSection(renderer: MusicShelfRenderer): ChartsPage.ChartSection? {
    val title = renderer.title?.runs?.firstOrNull()?.text ?: return null
    val items =
      renderer.contents?.mapNotNull { item ->
        item.musicResponsiveListItemRenderer?.let(::convertToChartItem)
      } ?: return null
    if (items.isEmpty()) return null
    return ChartsPage.ChartSection(
      title = title,
      items = items,
      chartType = determineChartType(title),
    )
  }

  private fun parseCarouselSection(renderer: MusicCarouselShelfRenderer): ChartsPage.ChartSection? {
    val title =
      renderer.header?.musicCarouselShelfBasicHeaderRenderer?.title?.runs?.firstOrNull()?.text
        ?: return null
    val items =
      renderer.contents.mapNotNull { item ->
        item.musicResponsiveListItemRenderer?.let(::convertToChartItem)
          ?: item.musicTwoRowItemRenderer?.let(::convertMusicTwoRowItem)
      }
    if (items.isEmpty()) return null
    return ChartsPage.ChartSection(
      title = title,
      items = items,
      chartType = determineChartType(title),
    )
  }

  private fun determineChartType(title: String): ChartsPage.ChartType =
    when {
      title.contains("Trending", ignoreCase = true) -> ChartsPage.ChartType.TRENDING
      title.contains("Top", ignoreCase = true) -> ChartsPage.ChartType.TOP
      else -> ChartsPage.ChartType.GENRE
    }

  private fun convertToChartItem(renderer: MusicResponsiveListItemRenderer): YTItem? =
    try {
      if (renderer.flexColumns.size < 2 || renderer.playlistItemData?.videoId == null) {
        null
      } else {
        val firstColumn =
          renderer.flexColumns.getOrNull(0)?.musicResponsiveListItemFlexColumnRenderer?.text
            ?: return null
        val secondColumn =
          renderer.flexColumns.getOrNull(1)?.musicResponsiveListItemFlexColumnRenderer?.text
            ?: return null
        val title =
          firstColumn.runs?.firstOrNull()?.text?.takeIf { it.isNotBlank() }?.let(ApiText::clean)
            ?: return null
        val thirdColumn =
          renderer.flexColumns.getOrNull(2)?.musicResponsiveListItemFlexColumnRenderer?.text

        SongItem(
          id = renderer.playlistItemData.videoId,
          title = title,
          artists =
            secondColumn.runs?.mapNotNull { run ->
              run.text
                .takeIf { it.isNotBlank() }
                ?.let { name ->
                  Artist(
                    name = ApiText.clean(name),
                    id = run.navigationEndpoint?.browseEndpoint?.browseId,
                  )
                }
            } ?: emptyList(),
          thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
          musicVideoType = renderer.musicVideoType,
          explicit = renderer.extractExplicitBadge(),
          chartPosition = thirdColumn?.runs?.firstOrNull()?.text?.toIntOrNull(),
          chartChange = thirdColumn?.runs?.getOrNull(1)?.text,
        )
      }
    } catch (_: Exception) {
      null
    }

  private fun convertMusicTwoRowItem(renderer: MusicTwoRowItemRenderer): YTItem? =
    try {
      when {
        renderer.isSong -> {
          val subtitle = renderer.subtitle?.runs ?: return null
          SongItem(
            id = renderer.navigationEndpoint.watchEndpoint?.videoId ?: return null,
            title = renderer.extractTitle() ?: return null,
            artists = subtitle.extractSongArtists(),
            thumbnail =
              renderer.thumbnailRenderer.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
            musicVideoType = renderer.musicVideoType,
            explicit = renderer.extractExplicitBadge(),
          )
        }
        renderer.isAlbum -> {
          AlbumItem(
            browseId = renderer.navigationEndpoint.browseEndpoint?.browseId ?: return null,
            playlistId = renderer.extractAlbumPlaylistId() ?: return null,
            title = renderer.extractTitle() ?: return null,
            artists = renderer.subtitle?.runs?.extractAlbumArtists(),
            year = renderer.subtitle?.runs?.lastOrNull()?.text?.toIntOrNull(),
            thumbnail =
              renderer.thumbnailRenderer.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
            explicit = renderer.extractExplicitBadge(),
          )
        }
        else -> null
      }
    } catch (_: Exception) {
      null
    }
}
