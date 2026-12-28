package vex.sonance.innertube.pages

import vex.sonance.innertube.models.Album
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.Artist
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.MusicCardShelfRenderer
import vex.sonance.innertube.models.MusicResponsiveListItemRenderer
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.Run
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.models.clean
import vex.sonance.innertube.models.filterBlockedArtists
import vex.sonance.innertube.models.filterExplicit
import vex.sonance.innertube.models.filterVideoSongs
import vex.sonance.innertube.models.filterYoutubeShorts
import vex.sonance.innertube.models.oddElements
import vex.sonance.innertube.models.splitBySeparator
import vex.sonance.innertube.utils.parseTime
import vex.sonance.metadata.cleaner.ApiText

data class SearchSummary(
  val title: String,
  val items: List<YTItem>,
)

data class SearchSummaryPage(
  val summaries: List<SearchSummary>,
  /** Every result in the order YouTube ranks them, top result first, not grouped by kind. */
  val ranked: List<YTItem> = emptyList(),
) {
  fun filterBlockedArtists(): SearchSummaryPage = filterSummaries { it.filterBlockedArtists() }

  fun filterExplicit(enabled: Boolean): SearchSummaryPage =
    if (enabled) filterSummaries { it.filterExplicit() } else this

  fun filterVideoSongs(disableVideos: Boolean): SearchSummaryPage =
    if (disableVideos) {
      SearchSummaryPage(
        summaries.mapNotNull { summary ->
          if (summary.title == "Videos") summary
          else {
            val filtered =
              summary.items.filterVideoSongs(true).ifEmpty {
                return@mapNotNull null
              }
            summary.copy(items = filtered)
          }
        }
      )
    } else {
      this
    }

  fun filterYoutubeShorts(enabled: Boolean = false): SearchSummaryPage =
    if (enabled) filterSummaries { it.filterYoutubeShorts(true) } else this

  private inline fun filterSummaries(transform: (List<YTItem>) -> List<YTItem>): SearchSummaryPage =
    SearchSummaryPage(
      summaries.mapNotNull { summary ->
        val filtered =
          transform(summary.items).ifEmpty {
            return@mapNotNull null
          }
        SearchSummary(title = summary.title, items = filtered)
      }
    )

  companion object {
    fun fromMusicCardShelfRenderer(renderer: MusicCardShelfRenderer): YTItem? {
      val subtitle = renderer.subtitle.runs?.splitBySeparator()
      val browseEndpoint = renderer.onTap.browseEndpoint
      return when {
        renderer.onTap.watchEndpoint != null -> parseCardSong(renderer, subtitle)
        browseEndpoint?.isArtistEndpoint == true ->
          parseCardArtist(renderer, browseEndpoint.browseId)
        browseEndpoint?.isAlbumEndpoint == true ->
          parseCardAlbum(renderer, browseEndpoint.browseId, subtitle)
        browseEndpoint?.isPlaylistEndpoint == true ->
          parseCardPlaylist(renderer, browseEndpoint.browseId)
        else -> null
      }
    }

    fun fromMusicResponsiveListItemRenderer(renderer: MusicResponsiveListItemRenderer): YTItem? {
      PodcastPage.show(renderer)?.let {
        return it
      }
      PodcastPage.episode(renderer)?.let {
        return it
      }

      val secondaryLine = renderer.splitSecondaryRuns() ?: return null
      val thirdLine = renderer.flexColumnRuns(2)?.splitBySeparator() ?: emptyList()
      val listRun = (secondaryLine + thirdLine).clean()

      return when {
        renderer.isSong -> parseListSong(renderer, secondaryLine, listRun)
        renderer.isArtist -> parseListArtist(renderer)
        renderer.isAlbum -> parseListAlbum(renderer, secondaryLine)
        renderer.isPlaylist -> parseListPlaylist(renderer, secondaryLine)
        else -> null
      }
    }

    private fun parseCardSong(
      renderer: MusicCardShelfRenderer,
      subtitle: List<List<Run>>?,
    ): SongItem? {
      val watchEndpoint = renderer.onTap.watchEndpoint ?: return null
      return SongItem(
        id = watchEndpoint.videoId ?: return null,
        title = renderer.title.runs?.firstOrNull()?.text?.let(ApiText::clean) ?: return null,
        artists = subtitle?.getOrNull(1)?.oddElements()?.toArtists() ?: return null,
        album =
          subtitle
            .getOrNull(2)
            ?.firstOrNull()
            ?.takeIf { it.navigationEndpoint?.browseEndpoint != null }
            ?.let {
              Album(
                name = ApiText.clean(it.text),
                id = it.navigationEndpoint?.browseEndpoint?.browseId!!,
              )
            },
        duration = subtitle.lastOrNull()?.firstOrNull()?.text?.parseTime(),
        musicVideoType = renderer.onTap.musicVideoType,
        thumbnail = renderer.thumbnail.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
        explicit = renderer.hasExplicitSubtitleBadge(),
      )
    }

    private fun parseCardArtist(
      renderer: MusicCardShelfRenderer,
      browseId: String,
    ): ArtistItem? =
      ArtistItem(
        id = browseId,
        title = renderer.title.runs?.firstOrNull()?.text?.let(ApiText::clean) ?: return null,
        thumbnail = renderer.thumbnail.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
        shuffleEndpoint = renderer.cardButtonWatchPlaylistEndpoint("MUSIC_SHUFFLE") ?: return null,
        radioEndpoint = renderer.cardButtonWatchPlaylistEndpoint("MIX") ?: return null,
      )

    private fun parseCardAlbum(
      renderer: MusicCardShelfRenderer,
      browseId: String,
      subtitle: List<List<Run>>?,
    ): AlbumItem? =
      AlbumItem(
        browseId = browseId,
        playlistId =
          renderer.buttons.firstOrNull()?.buttonRenderer?.command?.anyWatchEndpoint?.playlistId
            ?: return null,
        title = renderer.title.runs?.firstOrNull()?.text?.let(ApiText::clean) ?: return null,
        artists = subtitle?.getOrNull(1)?.oddElements()?.toArtists() ?: return null,
        year = null,
        thumbnail = renderer.thumbnail.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
        explicit = renderer.hasExplicitSubtitleBadge(),
      )

    private fun parseCardPlaylist(
      renderer: MusicCardShelfRenderer,
      browseId: String,
    ): PlaylistItem? =
      PlaylistItem(
        id = browseId.removePrefix("VL"),
        title =
          renderer.header?.musicCardShelfHeaderBasicRenderer?.title?.runs?.joinToString(
            separator = ""
          ) {
            ApiText.clean(it.text)
          } ?: return null,
        author =
          Artist(
            id = null,
            name = renderer.subtitle.runs?.joinToString { ApiText.clean(it.text) } ?: return null,
          ),
        songCountText = null,
        thumbnail = renderer.thumbnail.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
        playEndpoint = renderer.cardButtonWatchPlaylistEndpoint("PLAY_ARROW") ?: return null,
        shuffleEndpoint = renderer.cardButtonWatchPlaylistEndpoint("MUSIC_SHUFFLE") ?: return null,
        radioEndpoint = null,
      )

    private fun parseListSong(
      renderer: MusicResponsiveListItemRenderer,
      secondaryLine: List<List<Run>>,
      listRun: List<List<Run>>,
    ): SongItem? {
      val libraryTokens =
        PageHelper.extractLibraryTokensFromMenuItems(renderer.menu?.menuRenderer?.items)
      return SongItem(
        id = renderer.extractVideoId() ?: return null,
        title = renderer.extractTitle() ?: return null,
        artists = listRun.getOrNull(0)?.oddElements()?.toArtists() ?: return null,
        album =
          listRun
            .getOrNull(1)
            ?.firstOrNull()
            ?.takeIf { it.navigationEndpoint?.browseEndpoint != null }
            ?.let {
              Album(
                name = ApiText.clean(it.text),
                id = it.navigationEndpoint?.browseEndpoint?.browseId!!,
              )
            },
        duration = secondaryLine.lastOrNull()?.firstOrNull()?.text?.parseTime(),
        musicVideoType = renderer.musicVideoType,
        thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
        explicit = renderer.extractExplicitBadge(),
        libraryAddToken = libraryTokens.addToken,
        libraryRemoveToken = libraryTokens.removeToken,
      )
    }

    private fun parseListArtist(renderer: MusicResponsiveListItemRenderer): ArtistItem? =
      ArtistItem(
        id = renderer.navigationEndpoint?.browseEndpoint?.browseId ?: return null,
        title = renderer.extractTitle() ?: return null,
        thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
        shuffleEndpoint = renderer.menuWatchPlaylistEndpoint("MUSIC_SHUFFLE") ?: return null,
        radioEndpoint = renderer.menuWatchPlaylistEndpoint("MIX") ?: return null,
      )

    private fun parseListAlbum(
      renderer: MusicResponsiveListItemRenderer,
      secondaryLine: List<List<Run>>,
    ): AlbumItem? =
      AlbumItem(
        browseId = renderer.navigationEndpoint?.browseEndpoint?.browseId ?: return null,
        playlistId = renderer.playWatchPlaylistEndpoint()?.playlistId ?: return null,
        title = renderer.extractTitle() ?: return null,
        artists = secondaryLine.getOrNull(1)?.oddElements()?.toArtists() ?: return null,
        year = secondaryLine.getOrNull(2)?.firstOrNull()?.text?.toIntOrNull(),
        thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
        explicit = renderer.extractExplicitBadge(),
      )

    private fun parseListPlaylist(
      renderer: MusicResponsiveListItemRenderer,
      secondaryLine: List<List<Run>>,
    ): PlaylistItem? =
      PlaylistItem(
        id =
          renderer.navigationEndpoint?.browseEndpoint?.browseId?.removePrefix("VL") ?: return null,
        title = renderer.extractTitle() ?: return null,
        author =
          secondaryLine.getOrNull(1)?.firstOrNull()?.let {
            Artist(
              name = ApiText.clean(it.text),
              id = it.navigationEndpoint?.browseEndpoint?.browseId,
            )
          } ?: return null,
        songCountText = renderer.flexColumnRuns(1)?.lastOrNull()?.text ?: return null,
        thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
        playEndpoint = renderer.playWatchPlaylistEndpoint() ?: return null,
        shuffleEndpoint = renderer.menuWatchPlaylistEndpoint("MUSIC_SHUFFLE") ?: return null,
        radioEndpoint = renderer.menuWatchPlaylistEndpoint("MIX") ?: return null,
      )

    private fun MusicCardShelfRenderer.hasExplicitSubtitleBadge(): Boolean =
      subtitleBadges?.any {
        it.musicInlineBadgeRenderer?.icon?.iconType == "MUSIC_EXPLICIT_BADGE"
      } == true

    private fun MusicCardShelfRenderer.cardButtonWatchPlaylistEndpoint(iconType: String) =
      buttons
        .find { it.buttonRenderer.icon?.iconType == iconType }
        ?.buttonRenderer
        ?.command
        ?.watchPlaylistEndpoint
  }
}
