package vex.sonance.innertube.pages

import vex.sonance.innertube.models.Album
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.Artist
import vex.sonance.innertube.models.MusicResponsiveHeaderRenderer
import vex.sonance.innertube.models.MusicResponsiveListItemRenderer
import vex.sonance.innertube.models.Run
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.getItems
import vex.sonance.innertube.models.oddElements
import vex.sonance.innertube.models.response.BrowseResponse
import vex.sonance.innertube.models.splitBySeparator
import vex.sonance.metadata.cleaner.ApiText

data class AlbumPage(
  val album: AlbumItem,
  val songs: List<SongItem>,
  val otherVersions: List<AlbumItem>,
  val releasesForYou: List<AlbumItem> = emptyList(),
  val description: String? = null,
  val descriptionRuns: List<Run>? = null,
) {
  companion object {
    fun getPlaylistId(response: BrowseResponse): String? =
      response.microformat?.microformatDataRenderer?.urlCanonical?.substringAfterLast('=')
        ?: response.header
          ?.musicDetailHeaderRenderer
          ?.menu
          ?.menuRenderer
          ?.topLevelButtons
          ?.firstOrNull()
          ?.buttonRenderer
          ?.navigationEndpoint
          ?.watchPlaylistEndpoint
          ?.playlistId

    fun getTitle(response: BrowseResponse): String? =
      (getHeader(response)?.title ?: response.header?.musicDetailHeaderRenderer?.title)
        ?.runs
        ?.firstOrNull()
        ?.text

    fun getYear(response: BrowseResponse): Int? =
      (getHeader(response)?.subtitle ?: response.header?.musicDetailHeaderRenderer?.subtitle)
        ?.runs
        ?.lastOrNull()
        ?.text
        ?.toIntOrNull()

    fun getThumbnail(response: BrowseResponse): String? =
      response.background?.musicThumbnailRenderer?.getThumbnailUrl()
        ?: response.header
          ?.musicDetailHeaderRenderer
          ?.thumbnail
          ?.croppedSquareThumbnailRenderer
          ?.getThumbnailUrl()

    fun getArtists(response: BrowseResponse): List<Artist> =
      getHeader(response)?.straplineTextOne?.runs?.oddElements()?.toArtists()
        ?: response.header
          ?.musicDetailHeaderRenderer
          ?.subtitle
          ?.runs
          ?.splitBySeparator()
          ?.getOrNull(1)
          ?.oddElements()
          ?.toArtists()
        ?: emptyList()

    private fun getHeader(response: BrowseResponse): MusicResponsiveHeaderRenderer? {
      val tabs =
        response.contents?.singleColumnBrowseResultsRenderer?.tabs
          ?: response.contents?.twoColumnBrowseResultsRenderer?.tabs
      return tabs
        ?.firstOrNull()
        ?.tabRenderer
        ?.content
        ?.sectionListRenderer
        ?.contents
        ?.firstOrNull()
        ?.musicResponsiveHeaderRenderer
    }

    fun getSongs(response: BrowseResponse, album: AlbumItem): List<SongItem> {
      val tabs =
        response.contents?.singleColumnBrowseResultsRenderer?.tabs
          ?: response.contents?.twoColumnBrowseResultsRenderer?.tabs
      val shelfRenderer =
        tabs
          ?.firstOrNull()
          ?.tabRenderer
          ?.content
          ?.sectionListRenderer
          ?.contents
          ?.firstOrNull()
          ?.musicShelfRenderer
          ?: response.contents
            ?.twoColumnBrowseResultsRenderer
            ?.secondaryContents
            ?.sectionListRenderer
            ?.contents
            ?.firstOrNull()
            ?.musicShelfRenderer

      return shelfRenderer?.contents?.getItems()?.mapNotNull { getSong(it, album) } ?: emptyList()
    }

    fun getSong(renderer: MusicResponsiveListItemRenderer, album: AlbumItem? = null): SongItem? {
      val libraryTokens =
        PageHelper.extractLibraryTokensFromMenuItems(renderer.menu?.menuRenderer?.items)
      val title =
        PageHelper.extractRuns(renderer.flexColumns, "MUSIC_VIDEO")
          .firstOrNull()
          ?.text
          ?.let(ApiText::clean) ?: renderer.extractTitle() ?: return null
      val artists =
        PageHelper.extractRuns(renderer.flexColumns, "MUSIC_PAGE_TYPE_ARTIST").toArtists().ifEmpty {
          album?.artists ?: emptyList()
        }

      return SongItem(
        id = renderer.extractVideoId() ?: return null,
        title = title,
        artists = artists,
        album = album?.let { Album(it.title, it.browseId) } ?: renderer.extractAlbumFromColumn(2),
        duration = renderer.extractDuration(),
        musicVideoType = renderer.musicVideoType,
        thumbnail =
          renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: album?.thumbnail ?: "",
        explicit = renderer.extractExplicitBadge(),
        libraryAddToken = libraryTokens.addToken,
        libraryRemoveToken = libraryTokens.removeToken,
      )
    }
  }
}
