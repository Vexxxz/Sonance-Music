package vex.sonance.innertube.pages

import vex.sonance.innertube.models.Album
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.MusicResponsiveListItemRenderer
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.models.clean
import vex.sonance.innertube.models.oddElements
import vex.sonance.metadata.cleaner.ApiText

object SearchSuggestionPage {
  fun fromMusicResponsiveListItemRenderer(renderer: MusicResponsiveListItemRenderer): YTItem? =
    when {
      renderer.isSong -> parseSong(renderer)
      renderer.isArtist -> parseArtist(renderer)
      renderer.isAlbum -> parseAlbum(renderer)
      else -> null
    }

  private fun parseSong(renderer: MusicResponsiveListItemRenderer): SongItem? {
    val secondaryLine = renderer.splitSecondaryRuns()?.clean()
    val album =
      renderer.flexColumnRuns(2)?.firstOrNull()?.let { run ->
        Album(
          name = ApiText.clean(run.text),
          id = run.navigationEndpoint?.browseEndpoint?.browseId ?: return null,
        )
      }

    return SongItem(
      id = renderer.extractVideoId() ?: return null,
      title = renderer.extractTitle() ?: return null,
      artists = secondaryLine?.firstOrNull()?.oddElements()?.toArtists() ?: return null,
      album = album,
      duration = null,
      musicVideoType = renderer.musicVideoType,
      thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
      explicit = renderer.extractExplicitBadge(),
    )
  }

  private fun parseArtist(renderer: MusicResponsiveListItemRenderer): ArtistItem? =
    ArtistItem(
      id = renderer.navigationEndpoint?.browseEndpoint?.browseId ?: return null,
      title = renderer.extractTitle() ?: return null,
      thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
      shuffleEndpoint = renderer.menuWatchPlaylistEndpoint("MUSIC_SHUFFLE"),
      radioEndpoint = renderer.menuWatchPlaylistEndpoint("MIX"),
    )

  private fun parseAlbum(renderer: MusicResponsiveListItemRenderer): AlbumItem? {
    val secondaryLine = renderer.splitSecondaryRuns() ?: return null
    return AlbumItem(
      browseId = renderer.navigationEndpoint?.browseEndpoint?.browseId ?: return null,
      playlistId = renderer.menuWatchPlaylistEndpoint("MUSIC_SHUFFLE")?.playlistId ?: return null,
      title = renderer.extractTitle() ?: return null,
      artists = secondaryLine.getOrNull(1)?.oddElements()?.toArtists() ?: return null,
      year = secondaryLine.lastOrNull()?.firstOrNull()?.text?.toIntOrNull(),
      thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
      explicit = renderer.extractExplicitBadge(),
    )
  }
}
