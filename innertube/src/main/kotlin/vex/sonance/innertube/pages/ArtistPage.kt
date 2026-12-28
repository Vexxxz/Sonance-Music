package vex.sonance.innertube.pages

import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.Artist
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.BrowseEndpoint
import vex.sonance.innertube.models.MusicCarouselShelfRenderer
import vex.sonance.innertube.models.MusicResponsiveListItemRenderer
import vex.sonance.innertube.models.MusicShelfRenderer
import vex.sonance.innertube.models.MusicTwoRowItemRenderer
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.Run
import vex.sonance.innertube.models.SectionListRenderer
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.models.getItems
import vex.sonance.innertube.models.oddElements
import vex.sonance.metadata.cleaner.ApiText

data class ArtistSection(
  val title: String,
  val items: List<YTItem>,
  val moreEndpoint: BrowseEndpoint?,
)

data class ArtistPage(
  val artist: ArtistItem,
  val sections: List<ArtistSection>,
  val description: String?,
  val subscriberCountText: String?,
  val monthlyListenerCount: String? = null,
  val descriptionRuns: List<Run>? = null,
) {
  companion object {
    fun fromSectionListRendererContent(content: SectionListRenderer.Content): ArtistSection? =
      when {
        content.musicShelfRenderer != null -> fromMusicShelfRenderer(content.musicShelfRenderer)
        content.musicCarouselShelfRenderer != null ->
          fromMusicCarouselShelfRenderer(content.musicCarouselShelfRenderer)
        else -> null
      }

    private fun fromMusicShelfRenderer(renderer: MusicShelfRenderer): ArtistSection? =
      ArtistSection(
        title = renderer.title?.runs?.firstOrNull()?.text?.let(ApiText::clean) ?: "",
        items =
          renderer.contents
            ?.getItems()
            ?.mapNotNull(::fromMusicResponsiveListItemRenderer)
            ?.ifEmpty { null } ?: return null,
        moreEndpoint = renderer.title?.runs?.firstOrNull()?.navigationEndpoint?.browseEndpoint,
      )

    private fun fromMusicCarouselShelfRenderer(
      renderer: MusicCarouselShelfRenderer
    ): ArtistSection? =
      ArtistSection(
        title =
          renderer.header?.musicCarouselShelfBasicHeaderRenderer?.title?.runs?.firstOrNull()?.text
            ?: return null,
        items =
          renderer.contents
            .mapNotNull { content ->
              content.musicTwoRowItemRenderer?.let(::fromMusicTwoRowItemRenderer)
                ?: content.musicResponsiveListItemRenderer?.let(
                  ::fromMusicResponsiveListItemRenderer
                )
            }
            .ifEmpty { null } ?: return null,
        moreEndpoint =
          renderer.header.musicCarouselShelfBasicHeaderRenderer.moreContentButton
            ?.buttonRenderer
            ?.navigationEndpoint
            ?.browseEndpoint,
      )

    private fun fromMusicResponsiveListItemRenderer(
      renderer: MusicResponsiveListItemRenderer
    ): SongItem? {
      val secondaryLineRuns = renderer.splitSecondaryRuns()
      val artists = secondaryLineRuns?.firstOrNull()?.oddElements()?.toArtists() ?: return null
      val libraryTokens =
        PageHelper.extractLibraryTokensFromMenuItems(renderer.menu?.menuRenderer?.items)

      return SongItem(
        id = renderer.extractVideoId() ?: return null,
        title = renderer.extractTitle() ?: return null,
        artists = artists,
        album = renderer.extractAlbumFromLastColumn(),
        duration = null,
        musicVideoType = renderer.musicVideoType,
        thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
        explicit = renderer.extractExplicitBadge(),
        endpoint = renderer.playWatchEndpoint(),
        libraryAddToken = libraryTokens.addToken,
        libraryRemoveToken = libraryTokens.removeToken,
      )
    }

    private fun fromMusicTwoRowItemRenderer(renderer: MusicTwoRowItemRenderer): YTItem? =
      when {
        renderer.isSong -> parseTwoRowSong(renderer)
        renderer.isAlbum -> parseTwoRowAlbum(renderer)
        renderer.isPlaylist -> parseTwoRowPlaylist(renderer)
        renderer.isArtist -> parseTwoRowArtist(renderer)
        else -> null
      }

    private fun parseTwoRowSong(renderer: MusicTwoRowItemRenderer): SongItem? {
      val subtitleRuns = renderer.subtitle?.runs?.oddElements() ?: return null
      val artists =
        subtitleRuns
          .filter {
            it.navigationEndpoint?.browseEndpoint?.browseId?.startsWith("UC") == true ||
              it.navigationEndpoint?.browseEndpoint != null
          }
          .toArtists()
          .ifEmpty {
            subtitleRuns.firstOrNull()?.let {
              listOf(Artist(name = ApiText.clean(it.text), id = null))
            } ?: emptyList()
          }

      return SongItem(
        id = renderer.navigationEndpoint.watchEndpoint?.videoId ?: return null,
        title = renderer.extractTitle() ?: return null,
        artists = artists,
        album = null,
        duration = null,
        musicVideoType = renderer.musicVideoType,
        thumbnail = renderer.extractThumbnailUrl() ?: return null,
        explicit = renderer.extractExplicitBadge(),
      )
    }

    private fun parseTwoRowAlbum(renderer: MusicTwoRowItemRenderer): AlbumItem? =
      AlbumItem(
        browseId = renderer.navigationEndpoint.browseEndpoint?.browseId ?: return null,
        playlistId = renderer.playAnyWatchEndpoint()?.playlistId ?: return null,
        title = renderer.extractTitle() ?: return null,
        artists = null,
        year = renderer.subtitle?.runs?.lastOrNull()?.text?.toIntOrNull(),
        thumbnail = renderer.extractThumbnailUrl() ?: return null,
        explicit = renderer.extractExplicitBadge(),
      )

    private fun parseTwoRowPlaylist(renderer: MusicTwoRowItemRenderer): PlaylistItem? =
      PlaylistItem(
        id =
          renderer.navigationEndpoint.browseEndpoint?.browseId?.removePrefix("VL") ?: return null,
        title = renderer.extractTitle() ?: return null,
        author =
          Artist(
            name = renderer.subtitle?.runs?.firstOrNull()?.text?.let(ApiText::clean) ?: return null,
            id = null,
          ),
        songCountText = null,
        thumbnail = renderer.extractThumbnailUrl() ?: return null,
        playEndpoint = renderer.playWatchPlaylistEndpoint() ?: return null,
        shuffleEndpoint = renderer.menuWatchPlaylistEndpoint("MUSIC_SHUFFLE") ?: return null,
        radioEndpoint = renderer.menuWatchPlaylistEndpoint("MIX") ?: return null,
      )

    private fun parseTwoRowArtist(renderer: MusicTwoRowItemRenderer): ArtistItem? =
      ArtistItem(
        id = renderer.navigationEndpoint.browseEndpoint?.browseId ?: return null,
        title = renderer.extractLastRunTitle() ?: return null,
        thumbnail = renderer.extractThumbnailUrl() ?: return null,
        channelId =
          renderer.menu
            ?.menuRenderer
            ?.items
            ?.find { it.toggleMenuServiceItemRenderer?.defaultIcon?.iconType == "SUBSCRIBE" }
            ?.toggleMenuServiceItemRenderer
            ?.defaultServiceEndpoint
            ?.subscribeEndpoint
            ?.channelIds
            ?.firstOrNull(),
        shuffleEndpoint = renderer.menuWatchPlaylistEndpoint("MUSIC_SHUFFLE") ?: return null,
        radioEndpoint = renderer.menuWatchPlaylistEndpoint("MIX") ?: return null,
      )
  }
}
