package vex.sonance.innertube.pages

import vex.sonance.innertube.models.Album
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.Artist
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.MusicResponsiveListItemRenderer
import vex.sonance.innertube.models.MusicTwoRowItemRenderer
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.models.oddElements
import vex.sonance.innertube.models.splitBySeparator
import vex.sonance.metadata.cleaner.ApiText

data class RelatedPage(
  val songs: List<SongItem>,
  val albums: List<AlbumItem>,
  val artists: List<ArtistItem>,
  val playlists: List<PlaylistItem>,
) {
  companion object {
    fun fromMusicResponsiveListItemRenderer(renderer: MusicResponsiveListItemRenderer): SongItem? {
      val libraryTokens =
        PageHelper.extractLibraryTokensFromMenuItems(renderer.menu?.menuRenderer?.items)
      val artists =
        renderer.splitSecondaryRuns()?.firstOrNull()?.oddElements()?.toArtists() ?: return null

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
        artists = artists,
        album = album,
        duration = null,
        musicVideoType = renderer.musicVideoType,
        thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
        explicit = renderer.extractExplicitBadge(),
        libraryAddToken = libraryTokens.addToken,
        libraryRemoveToken = libraryTokens.removeToken,
      )
    }

    fun fromMusicTwoRowItemRenderer(renderer: MusicTwoRowItemRenderer): YTItem? =
      when {
        renderer.isAlbum -> parseTwoRowAlbum(renderer)
        renderer.isPlaylist -> parseTwoRowPlaylist(renderer)
        renderer.isArtist -> parseTwoRowArtist(renderer)
        else -> null
      }

    private fun parseTwoRowAlbum(renderer: MusicTwoRowItemRenderer): AlbumItem? =
      AlbumItem(
        browseId = renderer.navigationEndpoint.browseEndpoint?.browseId ?: return null,
        playlistId = renderer.extractAlbumPlaylistId() ?: return null,
        title = renderer.extractTitle() ?: return null,
        artists =
          renderer.subtitle?.runs?.splitBySeparator()?.getOrNull(1)?.oddElements()?.toArtists(),
        year = renderer.subtitle?.runs?.lastOrNull()?.text?.toIntOrNull(),
        thumbnail = renderer.extractThumbnailUrl() ?: return null,
        explicit = renderer.extractExplicitBadge(),
      )

    private fun parseTwoRowPlaylist(renderer: MusicTwoRowItemRenderer): PlaylistItem? =
      PlaylistItem(
        id =
          renderer.navigationEndpoint.browseEndpoint?.browseId?.removePrefix("VL") ?: return null,
        title = renderer.extractTitle() ?: return null,
        author =
          Artist(
            name = ApiText.clean(renderer.subtitle?.runs?.lastOrNull()?.text ?: return null),
            id = null,
          ),
        songCountText =
          renderer.subtitle.runs
            .findLast { it.text.any(Char::isDigit) && !it.text.contains("view", ignoreCase = true) }
            ?.text,
        thumbnail = renderer.extractThumbnailUrl() ?: return null,
        playEndpoint = renderer.playWatchPlaylistEndpoint() ?: return null,
        shuffleEndpoint = renderer.menuWatchPlaylistEndpoint("MUSIC_SHUFFLE") ?: return null,
        radioEndpoint = renderer.menuWatchPlaylistEndpoint("MIX"),
      )

    private fun parseTwoRowArtist(renderer: MusicTwoRowItemRenderer): ArtistItem? =
      ArtistItem(
        id = renderer.navigationEndpoint.browseEndpoint?.browseId ?: return null,
        title = renderer.extractTitle() ?: return null,
        thumbnail = renderer.extractThumbnailUrl() ?: return null,
        shuffleEndpoint = renderer.menuWatchPlaylistEndpoint("MUSIC_SHUFFLE") ?: return null,
        radioEndpoint = renderer.menuWatchPlaylistEndpoint("MIX") ?: return null,
      )
  }
}
