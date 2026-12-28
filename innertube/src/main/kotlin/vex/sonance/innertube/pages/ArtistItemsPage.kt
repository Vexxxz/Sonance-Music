package vex.sonance.innertube.pages

import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.Artist
import vex.sonance.innertube.models.MusicResponsiveListItemRenderer
import vex.sonance.innertube.models.MusicTwoRowItemRenderer
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.models.oddElements
import vex.sonance.innertube.models.splitBySeparator
import vex.sonance.metadata.cleaner.ApiText

data class ArtistItemsPage(
  val title: String,
  val items: List<YTItem>,
  val continuation: String?,
) {
  companion object {
    fun fromMusicResponsiveListItemRenderer(renderer: MusicResponsiveListItemRenderer): SongItem? {
      val artists =
        renderer.splitSecondaryRuns()?.firstOrNull()?.oddElements()?.toArtists() ?: return null
      val libraryTokens =
        PageHelper.extractLibraryTokensFromMenuItems(renderer.menu?.menuRenderer?.items)

      return SongItem(
        id = renderer.extractVideoId() ?: return null,
        title = renderer.extractTitle() ?: return null,
        artists = artists,
        album = renderer.extractAlbumFromLastColumn(),
        duration = renderer.extractDuration(),
        musicVideoType = renderer.musicVideoType,
        thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
        explicit = renderer.extractExplicitBadge(),
        endpoint = renderer.playWatchEndpoint(),
        libraryAddToken = libraryTokens.addToken,
        libraryRemoveToken = libraryTokens.removeToken,
      )
    }

    fun fromMusicTwoRowItemRenderer(renderer: MusicTwoRowItemRenderer): YTItem? =
      when {
        renderer.isAlbum -> parseAlbum(renderer)
        renderer.isSong -> parseVideoSong(renderer)
        renderer.isPlaylist -> parsePlaylist(renderer)
        else -> null
      }

    private fun parseAlbum(renderer: MusicTwoRowItemRenderer): AlbumItem? =
      AlbumItem(
        browseId = renderer.navigationEndpoint.browseEndpoint?.browseId ?: return null,
        playlistId = renderer.playAnyWatchEndpoint()?.playlistId ?: return null,
        title = renderer.extractTitle() ?: return null,
        artists = null,
        year = renderer.subtitle?.runs?.lastOrNull()?.text?.toIntOrNull(),
        thumbnail = renderer.extractThumbnailUrl() ?: return null,
        explicit = renderer.extractExplicitBadge(),
      )

    private fun parseVideoSong(renderer: MusicTwoRowItemRenderer): SongItem? =
      SongItem(
        id = renderer.navigationEndpoint.watchEndpoint?.videoId ?: return null,
        title = renderer.extractTitle() ?: return null,
        artists =
          renderer.subtitle?.runs?.splitBySeparator()?.firstOrNull()?.oddElements()?.toArtists()
            ?: return null,
        album = null,
        duration = null,
        musicVideoType = renderer.musicVideoType,
        thumbnail = renderer.extractThumbnailUrl() ?: return null,
        endpoint = renderer.navigationEndpoint.watchEndpoint,
      )

    private fun parsePlaylist(renderer: MusicTwoRowItemRenderer): PlaylistItem? =
      PlaylistItem(
        id =
          renderer.navigationEndpoint.browseEndpoint?.browseId?.removePrefix("VL") ?: return null,
        title = renderer.extractTitle() ?: return null,
        author =
          renderer.subtitle?.runs?.firstOrNull()?.let {
            Artist(
              name = ApiText.clean(it.text),
              id = it.navigationEndpoint?.browseEndpoint?.browseId,
            )
          },
        songCountText = renderer.subtitle?.runs?.getOrNull(4)?.text,
        thumbnail = renderer.extractThumbnailUrl() ?: return null,
        playEndpoint = renderer.playWatchPlaylistEndpoint() ?: return null,
        shuffleEndpoint = renderer.menuWatchPlaylistEndpoint("MUSIC_SHUFFLE") ?: return null,
        radioEndpoint = renderer.menuWatchPlaylistEndpoint("MIX") ?: return null,
      )
  }
}
