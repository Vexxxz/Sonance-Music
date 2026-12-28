package vex.sonance.innertube.pages

import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.MusicTwoRowItemRenderer

data class LibraryAlbumsPage(
  val albums: List<AlbumItem>,
  val continuation: String?,
) {
  companion object {
    fun fromMusicTwoRowItemRenderer(renderer: MusicTwoRowItemRenderer): AlbumItem? =
      AlbumItem(
        browseId = renderer.navigationEndpoint.browseEndpoint?.browseId ?: return null,
        playlistId = renderer.extractAlbumPlaylistId() ?: return null,
        title = renderer.extractTitle() ?: return null,
        artists = null,
        year = renderer.subtitle?.runs?.lastOrNull()?.text?.toIntOrNull(),
        thumbnail = renderer.extractThumbnailUrl() ?: return null,
        explicit = renderer.extractExplicitBadge(),
      )
  }
}
