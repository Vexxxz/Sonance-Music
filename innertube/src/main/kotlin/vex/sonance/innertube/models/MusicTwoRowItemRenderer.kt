package vex.sonance.innertube.models

import kotlinx.serialization.Serializable
import vex.sonance.innertube.models.BrowseEndpoint.BrowseEndpointContextSupportedConfigs.BrowseEndpointContextMusicConfig.Companion.MUSIC_PAGE_TYPE_ALBUM
import vex.sonance.innertube.models.BrowseEndpoint.BrowseEndpointContextSupportedConfigs.BrowseEndpointContextMusicConfig.Companion.MUSIC_PAGE_TYPE_ARTIST
import vex.sonance.innertube.models.BrowseEndpoint.BrowseEndpointContextSupportedConfigs.BrowseEndpointContextMusicConfig.Companion.MUSIC_PAGE_TYPE_AUDIOBOOK
import vex.sonance.innertube.models.BrowseEndpoint.BrowseEndpointContextSupportedConfigs.BrowseEndpointContextMusicConfig.Companion.MUSIC_PAGE_TYPE_PLAYLIST

/**
 * Two-row card item with a thumbnail, title, and subtitle used in [GridRenderer] and
 * [MusicCarouselShelfRenderer].
 */
@Serializable
data class MusicTwoRowItemRenderer(
  val title: Runs,
  val subtitle: Runs?,
  val subtitleBadges: List<Badges>?,
  val menu: Menu?,
  val thumbnailRenderer: ThumbnailRenderer,
  val navigationEndpoint: NavigationEndpoint,
  val thumbnailOverlay: MusicResponsiveListItemRenderer.Overlay?,
) {
  private val pageType: String?
    get() =
      navigationEndpoint.browseEndpoint
        ?.browseEndpointContextSupportedConfigs
        ?.browseEndpointContextMusicConfig
        ?.pageType

  val isSong: Boolean
    get() = navigationEndpoint.endpoint is WatchEndpoint

  val isPlaylist: Boolean
    get() = pageType == MUSIC_PAGE_TYPE_PLAYLIST

  val isAlbum: Boolean
    get() = pageType == MUSIC_PAGE_TYPE_ALBUM || pageType == MUSIC_PAGE_TYPE_AUDIOBOOK

  val isArtist: Boolean
    get() = pageType == MUSIC_PAGE_TYPE_ARTIST

  val musicVideoType: String?
    get() =
      thumbnailOverlay
        ?.musicItemThumbnailOverlayRenderer
        ?.content
        ?.musicPlayButtonRenderer
        ?.playNavigationEndpoint
        ?.musicVideoType ?: navigationEndpoint.musicVideoType
}
