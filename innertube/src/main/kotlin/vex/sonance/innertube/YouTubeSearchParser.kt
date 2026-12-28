package vex.sonance.innertube

import java.text.Normalizer
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.SectionListRenderer
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.models.filterBlockedArtists
import vex.sonance.innertube.models.getItems
import vex.sonance.innertube.models.response.SearchResponse
import vex.sonance.innertube.pages.SearchSummary
import vex.sonance.innertube.pages.SearchSummaryPage

/**
 * Parses and ranks YouTube Music search summary responses, promoting matching album tracks ahead of
 * music videos when both appear for the same song.
 */
internal object YouTubeSearchParser {
  private val COMBINING_MARKS_REGEX = Regex("\\p{M}+")
  private val NON_ALNUM_REGEX = Regex("[^\\p{L}\\p{N}]+")

  fun parseSearchSummary(response: SearchResponse): SearchSummaryPage {
    val contents =
      response.contents
        ?.tabbedSearchResultsRenderer
        ?.tabs
        ?.firstOrNull()
        ?.tabRenderer
        ?.content
        ?.sectionListRenderer
        ?.contents
        .orEmpty()

    val shelfSummaries = contents.mapNotNull(::parseShelfSummary)
    val flatItems =
      contents
        .mapNotNull { it.itemSectionRenderer }
        .flatMap { it.contents.orEmpty() }
        .mapNotNull { it.musicResponsiveListItemRenderer }
        .mapNotNull(SearchSummaryPage.Companion::fromMusicResponsiveListItemRenderer)

    val groupedSummaries = buildGroupedSummaries(flatItems)
    val ranked = (shelfSummaries.flatMap { it.items } + flatItems).distinctBy { it.id }

    return SearchSummaryPage(summaries = withTrackOnTop(shelfSummaries, ranked) + groupedSummaries)
      .filterBlockedArtists()
      .copy(ranked = tracksBeforeVideos(ranked).filterBlockedArtists())
  }

  private fun parseShelfSummary(content: SectionListRenderer.Content): SearchSummary? {
    content.musicCardShelfRenderer?.let { card ->
      val items = buildList {
        SearchSummaryPage.fromMusicCardShelfRenderer(card)?.let(::add)
        card.contents
          ?.mapNotNull { it.musicResponsiveListItemRenderer }
          ?.mapNotNull(SearchSummaryPage.Companion::fromMusicResponsiveListItemRenderer)
          ?.let(::addAll)
      }
        .distinctBy { it.id }
        .ifEmpty {
          return null
        }

      val title =
        card.header?.musicCardShelfHeaderBasicRenderer?.title?.runs?.firstOrNull()?.text
          ?: YouTubeConstants.DEFAULT_TOP_RESULT

      return SearchSummary(title = title, items = items)
    }

    content.musicShelfRenderer?.let { shelf ->
      val items =
        shelf.contents
          ?.getItems()
          ?.mapNotNull(SearchSummaryPage.Companion::fromMusicResponsiveListItemRenderer)
          ?.distinctBy { it.id }
          ?.ifEmpty {
            return null
          } ?: return null

      val title = shelf.title?.runs?.firstOrNull()?.text ?: YouTubeConstants.DEFAULT_OTHER_RESULTS

      return SearchSummary(title = title, items = items)
    }

    return null
  }

  private fun buildGroupedSummaries(flatItems: List<YTItem>): List<SearchSummary> = buildList {
    val songItems = flatItems.filterIsInstance<SongItem>()
    addGroup("Songs", songItems.filter { !it.isVideoSong })
    addGroup("Videos", songItems.filter { it.isVideoSong && !it.isPodcastEpisode })
    addGroup("Episodes", songItems.filter { it.isPodcastEpisode })
    addGroup("Albums", flatItems.filterIsInstance<AlbumItem>())
    addGroup("Artists", flatItems.filterIsInstance<ArtistItem>())
    addGroup("Playlists", flatItems.filterIsInstance<PlaylistItem>())
  }

  private fun MutableList<SearchSummary>.addGroup(title: String, items: List<YTItem>) {
    if (items.isNotEmpty()) {
      add(SearchSummary(title = title, items = items))
    }
  }

  /** Returns the album track of the same song as [video] by the same artist, if present. */
  private fun trackOf(video: SongItem, items: List<YTItem>): SongItem? {
    val title = comparableText(video.title)
    val artists = video.artists.map { comparableText(it.name) }.toSet()
    return items.filterIsInstance<SongItem>().firstOrNull { track ->
      !track.isVideoSong &&
        comparableText(track.title) == title &&
        track.artists.any { comparableText(it.name) in artists }
    }
  }

  private fun comparableText(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD)
      .replace(COMBINING_MARKS_REGEX, "")
      .lowercase()
      .replace(NON_ALNUM_REGEX, " ")
      .trim()

  /** Moves matching album tracks ahead of music videos in ranked search results. */
  private fun tracksBeforeVideos(items: List<YTItem>): List<YTItem> {
    val ordered = items.toMutableList()
    var index = 0
    while (index < ordered.size) {
      val item = ordered[index]
      if (item is SongItem && item.isVideoSong && !item.isPodcastEpisode) {
        val track = trackOf(item, ordered.drop(index + 1))
        if (track != null) {
          ordered.remove(track)
          ordered.add(index, track)
          index++
        }
      }
      index++
    }
    return ordered
  }

  /** Promotes a matching album track to the top of the top-result card shelf. */
  private fun withTrackOnTop(
    shelves: List<SearchSummary>,
    ranked: List<YTItem>,
  ): List<SearchSummary> {
    val top = shelves.firstOrNull() ?: return shelves
    val first = top.items.firstOrNull() as? SongItem ?: return shelves
    if (!first.isVideoSong || first.isPodcastEpisode) return shelves
    val track = trackOf(first, ranked) ?: return shelves
    return listOf(top.copy(items = (listOf(track) + top.items).distinctBy { it.id })) +
      shelves.drop(1)
  }
}
