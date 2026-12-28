package vex.sonance.innertube.pages

import vex.sonance.innertube.models.Album
import vex.sonance.innertube.models.Artist
import vex.sonance.innertube.models.BrowseEndpoint
import vex.sonance.innertube.models.PlaylistPanelVideoRenderer
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.WatchEndpoint
import vex.sonance.innertube.models.oddElements
import vex.sonance.innertube.models.splitBySeparator
import vex.sonance.innertube.utils.parseTime
import vex.sonance.metadata.cleaner.ApiText

data class NextResult(
  val title: String? = null,
  val items: List<SongItem>,
  val currentIndex: Int? = null,
  val lyricsEndpoint: BrowseEndpoint? = null,
  val relatedEndpoint: BrowseEndpoint? = null,
  val continuation: String?,
  val endpoint: WatchEndpoint, // current or continuation next endpoint
)

object NextPage {
  fun fromPlaylistPanelVideoRenderer(renderer: PlaylistPanelVideoRenderer): SongItem? {
    val longByLineRuns = renderer.longBylineText?.runs?.splitBySeparator() ?: return null

    // Extract library tokens using the new method that properly handles multiple toggle items
    val libraryTokens =
      PageHelper.extractLibraryTokensFromMenuItems(renderer.menu?.menuRenderer?.items)

    return SongItem(
      id = renderer.videoId ?: return null,
      title = renderer.title?.runs?.firstOrNull()?.text ?: return null,
      artists =
        longByLineRuns.firstOrNull()?.oddElements()?.map {
          Artist(
            name = ApiText.clean(it.text),
            id = it.navigationEndpoint?.browseEndpoint?.browseId,
          )
        } ?: return null,
      album =
        longByLineRuns
          .getOrNull(1)
          ?.firstOrNull()
          ?.takeIf { it.navigationEndpoint?.browseEndpoint != null }
          ?.let {
            Album(
              name = ApiText.clean(it.text),
              id = it.navigationEndpoint?.browseEndpoint?.browseId!!,
            )
          },
      duration = renderer.lengthText?.runs?.firstOrNull()?.text?.parseTime() ?: return null,
      musicVideoType = renderer.navigationEndpoint.musicVideoType,
      thumbnail = renderer.thumbnail.thumbnails.lastOrNull()?.url ?: return null,
      explicit =
        renderer.badges?.find {
          it.musicInlineBadgeRenderer?.icon?.iconType == "MUSIC_EXPLICIT_BADGE"
        } != null,
      libraryAddToken = libraryTokens.addToken,
      libraryRemoveToken = libraryTokens.removeToken,
    )
  }
}
