package vex.sonance.innertube.pages

import org.junit.Assert.assertEquals
import org.junit.Test
import vex.sonance.innertube.models.Artist
import vex.sonance.innertube.models.BrowseEndpoint
import vex.sonance.innertube.models.MusicResponsiveListItemRenderer
import vex.sonance.innertube.models.MusicResponsiveListItemRenderer.FlexColumn
import vex.sonance.innertube.models.MusicResponsiveListItemRenderer.FlexColumn.MusicResponsiveListItemFlexColumnRenderer
import vex.sonance.innertube.models.MusicResponsiveListItemRenderer.PlaylistItemData
import vex.sonance.innertube.models.NavigationEndpoint
import vex.sonance.innertube.models.Run
import vex.sonance.innertube.models.Runs
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.Thumbnail
import vex.sonance.innertube.models.ThumbnailRenderer
import vex.sonance.innertube.models.ThumbnailRenderer.MusicThumbnailRenderer
import vex.sonance.innertube.models.Thumbnails

/**
 * YouTube splits "Sabin Rai & The Pharaoh" into the runs `Sabin Rai` / ` & ` / `amp; The Pharaoh`
 * (verbatim from a live `youtubei/v1/search` response). The parser must not surface the `amp;`
 * fragment as an artist.
 */
class SearchPageAmpTest {

  private fun browseRun(text: String, browseId: String) =
    Run(
      text = text,
      navigationEndpoint = NavigationEndpoint(browseEndpoint = BrowseEndpoint(browseId)),
    )

  private fun songRenderer() =
    MusicResponsiveListItemRenderer(
      badges = null,
      fixedColumns = null,
      flexColumns =
        listOf(
          FlexColumn(
            MusicResponsiveListItemFlexColumnRenderer(
              Runs(listOf(Run(text = "Samjhanchu", navigationEndpoint = null)))
            )
          ),
          FlexColumn(
            MusicResponsiveListItemFlexColumnRenderer(
              Runs(
                listOf(
                  browseRun("Sabin Rai", "UCdwRx_HpCXEEs87u9-Ug7Rg"),
                  Run(text = " & ", navigationEndpoint = null),
                  browseRun("amp; The Pharaoh", "UCyCHmG9WYYWptTfqDucYA4Q"),
                  Run(text = " • ", navigationEndpoint = null),
                  browseRun("Dhanyavaad", "MPREb_9nNk6xXyZzA"),
                  Run(text = " • ", navigationEndpoint = null),
                  Run(text = "4:34", navigationEndpoint = null),
                )
              )
            )
          ),
        ),
      thumbnail =
        ThumbnailRenderer(
          musicThumbnailRenderer =
            MusicThumbnailRenderer(
              thumbnail = Thumbnails(listOf(Thumbnail("https://example.com/t.jpg", 544, 544))),
              thumbnailCrop = null,
              thumbnailScale = null,
            ),
          musicAnimatedThumbnailRenderer = null,
          croppedSquareThumbnailRenderer = null,
        ),
      menu = null,
      playlistItemData = PlaylistItemData(playlistSetVideoId = null, videoId = "vid123"),
      overlay = null,
      navigationEndpoint = null,
    )

  @Test
  fun testAmpFragmentIsNotSurfacedAsArtist() {
    val item = SearchPage.toYTItem(songRenderer()) as SongItem

    assertEquals(
      listOf("Sabin Rai", "The Pharaoh"),
      item.artists.map(Artist::name),
    )
    assertEquals(
      listOf("UCdwRx_HpCXEEs87u9-Ug7Rg", "UCyCHmG9WYYWptTfqDucYA4Q"),
      item.artists.map(Artist::id),
    )
  }
}
