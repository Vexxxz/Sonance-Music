package vex.sonance.innertube.pages

import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.Artist
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.MusicResponsiveListItemRenderer
import vex.sonance.innertube.models.MusicTwoRowItemRenderer
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.Run
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.models.oddElements
import vex.sonance.metadata.cleaner.ApiText

data class LibraryPage(
  val items: List<YTItem>,
  val continuation: String?,
) {
  companion object {
    fun fromMusicTwoRowItemRenderer(renderer: MusicTwoRowItemRenderer): YTItem? =
      when {
        renderer.isAlbum -> parseTwoRowAlbum(renderer)
        renderer.isPlaylist -> parseTwoRowPlaylist(renderer)
        renderer.isArtist -> parseTwoRowArtist(renderer)
        else -> null
      }

    fun fromMusicResponsiveListItemRenderer(renderer: MusicResponsiveListItemRenderer): YTItem? =
      when {
        renderer.isSong -> parseListSong(renderer)
        renderer.isArtist -> parseListArtist(renderer)
        else -> null
      }

    private fun parseTwoRowAlbum(renderer: MusicTwoRowItemRenderer): AlbumItem? =
      AlbumItem(
        browseId = renderer.navigationEndpoint.browseEndpoint?.browseId ?: return null,
        playlistId = renderer.extractAlbumPlaylistId() ?: return null,
        title = renderer.extractTitle() ?: return null,
        artists = parseArtists(renderer.subtitle?.runs),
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
          renderer.subtitle?.runs?.firstOrNull()?.let {
            Artist(
              name = ApiText.clean(it.text),
              id = it.navigationEndpoint?.browseEndpoint?.browseId,
            )
          },
        songCountText =
          renderer.subtitle?.runs?.find { it.text.any(Char::isDigit) }?.text
            ?: renderer.subtitle?.runs?.lastOrNull()?.text,
        thumbnail = renderer.extractThumbnailUrl() ?: return null,
        playEndpoint = renderer.playWatchPlaylistEndpoint(),
        shuffleEndpoint = renderer.menuWatchPlaylistEndpoint("MUSIC_SHUFFLE"),
        radioEndpoint = renderer.menuWatchPlaylistEndpoint("MIX"),
        isEditable =
          renderer.menu?.menuRenderer?.items?.any {
            it.menuNavigationItemRenderer?.icon?.iconType == "EDIT"
          } == true,
      )

    private fun parseTwoRowArtist(renderer: MusicTwoRowItemRenderer): ArtistItem? =
      ArtistItem(
        id = renderer.navigationEndpoint.browseEndpoint?.browseId ?: return null,
        title = renderer.extractLastRunTitle() ?: return null,
        thumbnail = renderer.extractThumbnailUrl() ?: return null,
        shuffleEndpoint = renderer.menuWatchPlaylistEndpoint("MUSIC_SHUFFLE") ?: return null,
        radioEndpoint = renderer.menuWatchPlaylistEndpoint("MIX") ?: return null,
      )

    private fun parseListSong(renderer: MusicResponsiveListItemRenderer): SongItem? {
      val videoId = renderer.extractVideoId() ?: return null
      val title = renderer.extractTitle(clean = false) ?: return null
      val thumbnailUrl =
        renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null
      val libraryTokens =
        PageHelper.extractLibraryTokensFromMenuItems(renderer.menu?.menuRenderer?.items)
      val artists =
        renderer.flexColumnRuns(1)?.oddElements()?.toArtists(emptyIdWhenNull = true) ?: emptyList()

      return SongItem(
        id = videoId,
        title = title,
        artists = artists,
        album = renderer.extractAlbumFromColumn(2, emptyIdWhenMissing = true),
        duration = renderer.extractDuration(),
        musicVideoType = renderer.musicVideoType,
        thumbnail = thumbnailUrl,
        explicit = renderer.extractExplicitBadge(),
        endpoint = renderer.playWatchEndpoint(),
        libraryAddToken = libraryTokens.addToken,
        libraryRemoveToken = libraryTokens.removeToken,
      )
    }

    private fun parseListArtist(renderer: MusicResponsiveListItemRenderer): ArtistItem? =
      ArtistItem(
        id = renderer.navigationEndpoint?.browseEndpoint?.browseId ?: return null,
        title = renderer.extractTitle() ?: return null,
        thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
        shuffleEndpoint = renderer.menuWatchPlaylistEndpoint("MUSIC_SHUFFLE"),
        radioEndpoint = renderer.menuWatchPlaylistEndpoint("MIX"),
      )

    private fun parseArtists(runs: List<Run>?): List<Artist> =
      runs.orEmpty().mapNotNull { run ->
        if (run.navigationEndpoint != null) {
          Artist(
            id = run.navigationEndpoint.browseEndpoint?.browseId!!,
            name = ApiText.clean(run.text),
          )
        } else {
          null
        }
      }
  }
}
