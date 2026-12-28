package vex.sonance.innertube.pages

import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.MusicTwoRowItemRenderer
import vex.sonance.innertube.models.oddElements
import vex.sonance.innertube.models.splitBySeparator

object NewReleaseAlbumPage {
  fun fromMusicTwoRowItemRenderer(renderer: MusicTwoRowItemRenderer): AlbumItem? =
    AlbumItem(
      browseId = renderer.navigationEndpoint.browseEndpoint?.browseId ?: return null,
      playlistId = renderer.extractAlbumPlaylistId() ?: return null,
      title = renderer.extractTitle() ?: return null,
      artists =
        renderer.subtitle?.runs?.splitBySeparator()?.getOrNull(1)?.oddElements()?.toArtists()
          ?: return null,
      year = renderer.subtitle.runs.lastOrNull()?.text?.toIntOrNull(),
      thumbnail = renderer.extractThumbnailUrl() ?: return null,
      explicit = renderer.extractExplicitBadge(),
    )
}
