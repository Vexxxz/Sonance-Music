package vex.sonance.innertube.pages

import vex.sonance.innertube.models.MusicResponsiveListItemRenderer
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.models.oddElements

data class PlaylistPage(
  val playlist: PlaylistItem,
  val songs: List<SongItem>,
  val songsContinuation: String?,
  val continuation: String?,
  val related: List<YTItem>? = null,
) {
  companion object {
    fun fromMusicResponsiveListItemRenderer(renderer: MusicResponsiveListItemRenderer): SongItem? {
      val libraryTokens =
        PageHelper.extractLibraryTokensFromMenuItems(renderer.menu?.menuRenderer?.items)
      val artists =
        renderer.splitSecondaryRuns()?.firstOrNull()?.oddElements()?.toArtists().orEmpty()

      return SongItem(
        id = renderer.extractVideoId() ?: return null,
        title = renderer.extractTitle() ?: return null,
        artists = artists,
        album = renderer.extractAlbumFromColumn(2),
        duration = renderer.extractDuration(),
        musicVideoType = renderer.musicVideoType,
        thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
        explicit = renderer.extractExplicitBadge(),
        endpoint = renderer.playWatchEndpoint(),
        setVideoId = renderer.extractSetVideoId(),
        libraryAddToken = libraryTokens.addToken,
        libraryRemoveToken = libraryTokens.removeToken,
      )
    }
  }
}
