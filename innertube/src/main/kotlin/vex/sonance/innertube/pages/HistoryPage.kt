package vex.sonance.innertube.pages

import vex.sonance.innertube.models.MusicResponsiveListItemRenderer
import vex.sonance.innertube.models.MusicShelfRenderer
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.getItems
import vex.sonance.innertube.models.oddElements
import vex.sonance.metadata.cleaner.ApiText

data class HistoryPage(val sections: List<HistorySection>?) {
  data class HistorySection(val title: String, val songs: List<SongItem>)

  companion object {
    fun fromMusicShelfRenderer(renderer: MusicShelfRenderer): HistorySection =
      HistorySection(
        title = renderer.title?.runs?.firstOrNull()?.text?.let(ApiText::clean)!!,
        songs = renderer.contents?.getItems()?.mapNotNull(::fromMusicResponsiveListItemRenderer)!!,
      )

    private fun fromMusicResponsiveListItemRenderer(
      renderer: MusicResponsiveListItemRenderer
    ): SongItem? {
      val libraryTokens =
        PageHelper.extractLibraryTokensFromMenuItems(renderer.menu?.menuRenderer?.items)
      val artists =
        renderer.splitSecondaryRuns()?.firstOrNull()?.oddElements()?.toArtists() ?: emptyList()

      return SongItem(
        id = renderer.extractVideoId() ?: return null,
        title = renderer.extractTitle() ?: return null,
        artists = artists,
        album = renderer.extractAlbumFromColumn(3),
        duration = renderer.extractDuration(),
        musicVideoType = renderer.musicVideoType,
        thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
        explicit = renderer.extractExplicitBadge(),
        endpoint = renderer.playWatchEndpoint(),
        libraryAddToken = libraryTokens.addToken,
        libraryRemoveToken = libraryTokens.removeToken,
        historyRemoveToken =
          renderer.menu
            ?.menuRenderer
            ?.items
            ?.find { it.menuServiceItemRenderer?.icon?.iconType == "REMOVE_FROM_HISTORY" }
            ?.menuServiceItemRenderer
            ?.serviceEndpoint
            ?.feedbackEndpoint
            ?.feedbackToken,
      )
    }
  }
}
