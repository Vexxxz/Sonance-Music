package vex.sonance.innertube.pages

import vex.sonance.innertube.models.Album
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.Artist
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.BrowseEndpoint
import vex.sonance.innertube.models.MusicCarouselShelfRenderer
import vex.sonance.innertube.models.MusicTwoRowItemRenderer
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.SectionListRenderer
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.models.filterBlockedArtists
import vex.sonance.innertube.models.filterExplicit
import vex.sonance.innertube.models.filterVideoSongs
import vex.sonance.innertube.models.oddElements
import vex.sonance.metadata.cleaner.ApiText

data class HomePage(
  val chips: List<Chip>?,
  val sections: List<Section>,
  val continuation: String? = null,
) {
  data class Chip(
    val title: String,
    val endpoint: BrowseEndpoint?,
    val deselectEndPoint: BrowseEndpoint?,
  ) {
    companion object {
      fun fromChipCloudChipRenderer(
        renderer: SectionListRenderer.Header.ChipCloudRenderer.Chip
      ): Chip? =
        Chip(
          title = renderer.chipCloudChipRenderer.text?.runs?.firstOrNull()?.text ?: return null,
          endpoint = renderer.chipCloudChipRenderer.navigationEndpoint.browseEndpoint,
          deselectEndPoint = renderer.chipCloudChipRenderer.onDeselectedCommand?.browseEndpoint,
        )
    }
  }

  data class Section(
    val title: String,
    val label: String?,
    val thumbnail: String?,
    val endpoint: BrowseEndpoint?,
    val items: List<YTItem>,
    /** "Casuale" card leading the shelf, when YouTube ships one. */
    val shuffle: Shuffle? = null,
  ) {
    /** Shuffle entry point for the shelf, e.g. for Automotive "play all". */
    data class Shuffle(val title: String, val thumbnail: String?)

    companion object {
      fun fromMusicCarouselShelfRenderer(renderer: MusicCarouselShelfRenderer): Section? {
        val header = renderer.header?.musicCarouselShelfBasicHeaderRenderer ?: return null
        val title = header.title.runs?.firstOrNull()?.text ?: return null
        val items =
          renderer.contents
            .mapNotNull { content ->
              content.musicTwoRowItemRenderer?.let(::fromMusicTwoRowItemRenderer)
                ?: content.musicMultiRowListItemRenderer?.let { PodcastPage.episode(it) }
            }
            .ifEmpty {
              return null
            }

        return Section(
          title = title,
          label = header.strapline?.runs?.firstOrNull()?.text,
          thumbnail = resolveSectionThumbnail(renderer, header),
          endpoint = header.moreContentButton?.buttonRenderer?.navigationEndpoint?.browseEndpoint,
          items = items,
          shuffle =
            renderer.contents.firstNotNullOfOrNull { content ->
              content.musicShuffleRenderer?.let { shuffleRenderer ->
                Shuffle(
                  title =
                    shuffleRenderer.title?.runs?.firstOrNull()?.text?.let(ApiText::clean)
                      ?: "Shuffle",
                  thumbnail = shuffleRenderer.getThumbnailUrl(),
                )
              }
            },
        )
      }

      private fun resolveSectionThumbnail(
        renderer: MusicCarouselShelfRenderer,
        header: MusicCarouselShelfRenderer.Header.MusicCarouselShelfBasicHeaderRenderer,
      ): String? =
        header.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl()
          ?: renderer.contents.firstNotNullOfOrNull { it.musicShuffleRenderer?.getThumbnailUrl() }
          ?: renderer.contents
            .mapNotNull { it.musicTwoRowItemRenderer }
            .firstNotNullOfOrNull(::itemThumbnailUrl)
          ?: renderer.contents.firstNotNullOfOrNull {
            it.musicMultiRowListItemRenderer?.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl()
          }

      private fun itemThumbnailUrl(renderer: MusicTwoRowItemRenderer): String? =
        renderer.thumbnailRenderer.musicThumbnailRenderer?.getThumbnailUrl()
          ?: renderer.thumbnailRenderer.croppedSquareThumbnailRenderer?.getThumbnailUrl()

      private fun fromMusicTwoRowItemRenderer(renderer: MusicTwoRowItemRenderer): YTItem? {
        PodcastPage.show(renderer)?.let {
          return it
        }
        return when {
          renderer.isSong -> parseSong(renderer)
          renderer.isAlbum -> parseAlbum(renderer)
          renderer.isPlaylist -> parsePlaylist(renderer)
          renderer.isArtist -> parseArtist(renderer)
          else -> null
        }
      }

      private fun parseSong(renderer: MusicTwoRowItemRenderer): SongItem? {
        val subtitleRuns = renderer.subtitle?.runs?.oddElements() ?: return null
        val artists =
          subtitleRuns
            .filter { run ->
              val browseId = run.navigationEndpoint?.browseEndpoint?.browseId
              browseId?.startsWith("UC") == true ||
                (browseId != null && !browseId.startsWith("MPREb_"))
            }
            .toArtists()
            .ifEmpty {
              subtitleRuns.firstOrNull()?.let { run ->
                listOf(Artist(name = ApiText.clean(run.text), id = null))
              } ?: emptyList()
            }

        val album =
          subtitleRuns
            .firstOrNull {
              it.navigationEndpoint?.browseEndpoint?.browseId?.startsWith("MPREb_") == true
            }
            ?.let { run ->
              val id = run.navigationEndpoint?.browseEndpoint?.browseId ?: return@let null
              Album(name = ApiText.clean(run.text), id = id)
            }

        return SongItem(
          id = renderer.navigationEndpoint.watchEndpoint?.videoId ?: return null,
          title = renderer.extractTitle() ?: return null,
          artists = artists,
          album = album,
          duration = null,
          thumbnail = renderer.extractThumbnailUrl() ?: return null,
          explicit = renderer.extractExplicitBadge(),
        )
      }

      private fun parseAlbum(renderer: MusicTwoRowItemRenderer): AlbumItem? =
        AlbumItem(
          browseId = renderer.navigationEndpoint.browseEndpoint?.browseId ?: return null,
          playlistId = renderer.extractAlbumPlaylistId() ?: return null,
          title = renderer.extractTitle() ?: return null,
          artists = renderer.subtitle?.runs?.oddElements()?.drop(1)?.toArtists(),
          year = null,
          thumbnail = renderer.extractThumbnailUrl() ?: return null,
          explicit = renderer.extractExplicitBadge(),
        )

      private fun parsePlaylist(renderer: MusicTwoRowItemRenderer): PlaylistItem? =
        PlaylistItem(
          id =
            renderer.navigationEndpoint.browseEndpoint?.browseId?.removePrefix("VL") ?: return null,
          title = renderer.extractTitle() ?: return null,
          author =
            Artist(
              name =
                renderer.subtitle?.runs?.firstOrNull()?.text?.let(ApiText::clean) ?: return null,
              id = null,
            ),
          songCountText = null,
          thumbnail = renderer.extractThumbnailUrl() ?: return null,
          playEndpoint = renderer.playWatchPlaylistEndpoint() ?: return null,
          shuffleEndpoint = renderer.menuWatchPlaylistEndpoint("MUSIC_SHUFFLE") ?: return null,
          radioEndpoint = renderer.menuWatchPlaylistEndpoint("MIX"),
        )

      private fun parseArtist(renderer: MusicTwoRowItemRenderer): ArtistItem? =
        ArtistItem(
          id = renderer.navigationEndpoint.browseEndpoint?.browseId ?: return null,
          title = renderer.extractLastRunTitle() ?: return null,
          thumbnail = renderer.extractThumbnailUrl() ?: return null,
          shuffleEndpoint = renderer.menuWatchPlaylistEndpoint("MUSIC_SHUFFLE") ?: return null,
          radioEndpoint = renderer.menuWatchPlaylistEndpoint("MIX") ?: return null,
        )
    }
  }

  fun filterBlockedArtists(): HomePage =
    copy(sections = sections.map { it.copy(items = it.items.filterBlockedArtists()) })

  fun filterExplicit(enabled: Boolean = true): HomePage =
    if (enabled) {
      copy(sections = sections.map { it.copy(items = it.items.filterExplicit()) })
    } else {
      this
    }

  fun filterVideoSongs(disableVideos: Boolean = false): HomePage =
    if (disableVideos) {
      copy(sections = sections.map { it.copy(items = it.items.filterVideoSongs(true)) })
    } else {
      this
    }
}
