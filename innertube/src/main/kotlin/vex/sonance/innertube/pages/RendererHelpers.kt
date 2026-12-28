package vex.sonance.innertube.pages

import vex.sonance.innertube.models.Album
import vex.sonance.innertube.models.Artist
import vex.sonance.innertube.models.Menu
import vex.sonance.innertube.models.MusicResponsiveListItemRenderer
import vex.sonance.innertube.models.MusicTwoRowItemRenderer
import vex.sonance.innertube.models.Run
import vex.sonance.innertube.models.WatchEndpoint
import vex.sonance.innertube.models.oddElements
import vex.sonance.innertube.models.splitBySeparator
import vex.sonance.innertube.utils.parseTime
import vex.sonance.metadata.cleaner.ApiText

private const val EXPLICIT_BADGE_ICON = "MUSIC_EXPLICIT_BADGE"

internal fun MusicResponsiveListItemRenderer.flexColumnRuns(index: Int): List<Run>? =
  flexColumns.getOrNull(index)?.musicResponsiveListItemFlexColumnRenderer?.text?.runs

internal fun MusicResponsiveListItemRenderer.splitSecondaryRuns(): List<List<Run>>? =
  flexColumnRuns(1)?.splitBySeparator()

internal fun MusicResponsiveListItemRenderer.extractTitle(clean: Boolean = true): String? =
  flexColumnRuns(0)?.firstOrNull()?.text?.let { if (clean) ApiText.clean(it) else it }

internal fun MusicResponsiveListItemRenderer.extractVideoId(): String? =
  playlistItemData?.videoId
    ?: navigationEndpoint?.watchEndpoint?.videoId
    ?: playWatchEndpoint()?.videoId
    ?: flexColumnRuns(0)?.firstOrNull()?.navigationEndpoint?.watchEndpoint?.videoId

internal fun MusicResponsiveListItemRenderer.extractSetVideoId(): String? =
  playlistItemData?.playlistSetVideoId
    ?: navigationEndpoint?.watchEndpoint?.playlistSetVideoId
    ?: playWatchEndpoint()?.playlistSetVideoId
    ?: flexColumnRuns(0)?.firstOrNull()?.navigationEndpoint?.watchEndpoint?.playlistSetVideoId

internal fun MusicResponsiveListItemRenderer.extractDuration(): Int? =
  fixedColumns
    ?.firstOrNull()
    ?.musicResponsiveListItemFlexColumnRenderer
    ?.text
    ?.runs
    ?.firstOrNull()
    ?.text
    ?.parseTime()

internal fun MusicResponsiveListItemRenderer.extractExplicitBadge(): Boolean =
  badges?.any { it.musicInlineBadgeRenderer?.icon?.iconType == EXPLICIT_BADGE_ICON } == true

internal fun MusicResponsiveListItemRenderer.playWatchEndpoint(): WatchEndpoint? =
  overlay
    ?.musicItemThumbnailOverlayRenderer
    ?.content
    ?.musicPlayButtonRenderer
    ?.playNavigationEndpoint
    ?.watchEndpoint

internal fun MusicResponsiveListItemRenderer.playWatchPlaylistEndpoint(): WatchEndpoint? =
  overlay
    ?.musicItemThumbnailOverlayRenderer
    ?.content
    ?.musicPlayButtonRenderer
    ?.playNavigationEndpoint
    ?.watchPlaylistEndpoint

internal fun MusicResponsiveListItemRenderer.playAnyWatchEndpoint(): WatchEndpoint? =
  overlay
    ?.musicItemThumbnailOverlayRenderer
    ?.content
    ?.musicPlayButtonRenderer
    ?.playNavigationEndpoint
    ?.anyWatchEndpoint

internal fun MusicResponsiveListItemRenderer.menuWatchPlaylistEndpoint(
  iconType: String
): WatchEndpoint? = menu?.menuRenderer?.items?.menuWatchPlaylistEndpoint(iconType)

internal fun MusicResponsiveListItemRenderer.extractAlbumFromColumn(
  columnIndex: Int,
  emptyIdWhenMissing: Boolean = false,
): Album? {
  val run = flexColumnRuns(columnIndex)?.firstOrNull() ?: return null
  val browseId = run.navigationEndpoint?.browseEndpoint?.browseId
  return when {
    browseId != null -> Album(name = ApiText.clean(run.text), id = browseId)
    emptyIdWhenMissing -> Album(name = ApiText.clean(run.text), id = "")
    else -> null
  }
}

internal fun MusicResponsiveListItemRenderer.extractAlbumFromLastColumn(): Album? {
  val run =
    flexColumns.lastOrNull()?.musicResponsiveListItemFlexColumnRenderer?.text?.runs?.firstOrNull()
      ?: return null
  val browseId = run.navigationEndpoint?.browseEndpoint?.browseId ?: return null
  return Album(name = ApiText.clean(run.text), id = browseId)
}

internal fun MusicTwoRowItemRenderer.extractTitle(clean: Boolean = true): String? =
  title.runs?.firstOrNull()?.text?.let { if (clean) ApiText.clean(it) else it }

internal fun MusicTwoRowItemRenderer.extractLastRunTitle(clean: Boolean = true): String? =
  title.runs?.lastOrNull()?.text?.let { if (clean) ApiText.clean(it) else it }

internal fun MusicTwoRowItemRenderer.extractThumbnailUrl(): String? =
  thumbnailRenderer.musicThumbnailRenderer?.getThumbnailUrl()

internal fun MusicTwoRowItemRenderer.extractExplicitBadge(): Boolean =
  subtitleBadges?.any { it.musicInlineBadgeRenderer?.icon?.iconType == EXPLICIT_BADGE_ICON } == true

internal fun MusicTwoRowItemRenderer.playWatchPlaylistEndpoint(): WatchEndpoint? =
  thumbnailOverlay
    ?.musicItemThumbnailOverlayRenderer
    ?.content
    ?.musicPlayButtonRenderer
    ?.playNavigationEndpoint
    ?.watchPlaylistEndpoint

internal fun MusicTwoRowItemRenderer.playAnyWatchEndpoint(): WatchEndpoint? =
  thumbnailOverlay
    ?.musicItemThumbnailOverlayRenderer
    ?.content
    ?.musicPlayButtonRenderer
    ?.playNavigationEndpoint
    ?.anyWatchEndpoint

internal fun MusicTwoRowItemRenderer.menuWatchPlaylistEndpoint(iconType: String): WatchEndpoint? =
  menu?.menuRenderer?.items?.menuWatchPlaylistEndpoint(iconType)

internal fun List<Menu.MenuRenderer.Item>.menuWatchPlaylistEndpoint(
  iconType: String
): WatchEndpoint? = find {
  it.menuNavigationItemRenderer?.icon?.iconType == iconType
}
  ?.menuNavigationItemRenderer
  ?.navigationEndpoint
  ?.watchPlaylistEndpoint

internal fun List<Run>.toArtists(emptyIdWhenNull: Boolean = false): List<Artist> = map { run ->
  val browseId = run.navigationEndpoint?.browseEndpoint?.browseId
  Artist(
    name = ApiText.clean(run.text),
    id = if (emptyIdWhenNull) browseId ?: "" else browseId,
  )
}

internal fun List<Run>.extractSongArtists(): List<Artist> = mapNotNull { run ->
  run.navigationEndpoint?.browseEndpoint?.browseId?.let { id ->
    Artist(name = ApiText.clean(run.text), id = id)
  }
}

internal fun List<Run>.extractAlbumArtists(): List<Artist> =
  oddElements().drop(1).mapNotNull { run ->
    run.navigationEndpoint?.browseEndpoint?.browseId?.let { id ->
      Artist(name = ApiText.clean(run.text), id = id)
    }
  }

internal fun MusicTwoRowItemRenderer.extractAlbumPlaylistId(): String? =
  playWatchPlaylistEndpoint()?.playlistId
