package vex.sonance.innertube.pages

import vex.sonance.innertube.models.Album
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.Artist
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.MusicResponsiveListItemRenderer
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.Run
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.models.oddElements
import vex.sonance.innertube.utils.parseTime
import vex.sonance.metadata.cleaner.ApiText

data class SearchResult(
  val items: List<YTItem>,
  val continuation: String? = null,
)

object SearchPage {
  fun toYTItem(renderer: MusicResponsiveListItemRenderer): YTItem? {
    PodcastPage.show(renderer)?.let {
      return it
    }
    PodcastPage.episode(renderer)?.let {
      return it
    }
    val secondaryLine = renderer.splitSecondaryRuns() ?: return null
    return when {
      renderer.isSong -> parseSong(renderer, secondaryLine)
      renderer.isArtist -> parseArtist(renderer)
      renderer.isAlbum -> parseAlbum(renderer, secondaryLine)
      renderer.isPlaylist -> parsePlaylist(renderer, secondaryLine)
      else -> null
    }
  }

  private fun parseSong(
    renderer: MusicResponsiveListItemRenderer,
    secondaryLine: List<List<Run>>,
  ): SongItem? {
    val libraryTokens =
      PageHelper.extractLibraryTokensFromMenuItems(renderer.menu?.menuRenderer?.items)
    return SongItem(
      id = renderer.extractVideoId() ?: return null,
      title = renderer.extractTitle() ?: return null,
      artists = secondaryLine.firstOrNull()?.oddElements()?.toArtists() ?: return null,
      album =
        secondaryLine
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

  private fun parseArtist(renderer: MusicResponsiveListItemRenderer): ArtistItem? =
    ArtistItem(
      id = renderer.navigationEndpoint?.browseEndpoint?.browseId ?: return null,
      title = renderer.extractTitle() ?: return null,
      thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
      shuffleEndpoint = renderer.menuWatchPlaylistEndpoint("MUSIC_SHUFFLE") ?: return null,
      radioEndpoint = renderer.menuWatchPlaylistEndpoint("MIX") ?: return null,
    )

  private fun parseAlbum(
    renderer: MusicResponsiveListItemRenderer,
    secondaryLine: List<List<Run>>,
  ): AlbumItem? =
    AlbumItem(
      browseId = renderer.navigationEndpoint?.browseEndpoint?.browseId ?: return null,
      playlistId = renderer.playAnyWatchEndpoint()?.playlistId ?: return null,
      title = renderer.extractTitle() ?: return null,
      artists = secondaryLine.getOrNull(1)?.oddElements()?.toArtists() ?: return null,
      year = secondaryLine.getOrNull(2)?.firstOrNull()?.text?.toIntOrNull(),
      thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
      explicit = renderer.extractExplicitBadge(),
    )

  private fun parsePlaylist(
    renderer: MusicResponsiveListItemRenderer,
    secondaryLine: List<List<Run>>,
  ): PlaylistItem? =
    PlaylistItem(
      id = renderer.navigationEndpoint?.browseEndpoint?.browseId?.removePrefix("VL") ?: return null,
      title = renderer.extractTitle() ?: return null,
      author =
        secondaryLine.firstOrNull()?.firstOrNull()?.let {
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
}
