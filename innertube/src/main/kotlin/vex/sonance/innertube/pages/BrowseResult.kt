package vex.sonance.innertube.pages

import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.models.filterBlockedArtists
import vex.sonance.innertube.models.filterExplicit
import vex.sonance.innertube.models.filterVideoSongs
import vex.sonance.innertube.models.filterYoutubeShorts

data class BrowseResult(
  val title: String?,
  val items: List<Item>,
) {
  data class Item(
    val title: String?,
    val items: List<YTItem>,
  )

  fun filterBlockedArtists(): BrowseResult = filterItems { it.filterBlockedArtists() }

  fun filterExplicit(enabled: Boolean = true): BrowseResult =
    if (enabled) filterItems { it.filterExplicit() } else this

  fun filterVideoSongs(disableVideos: Boolean = false): BrowseResult =
    if (disableVideos) filterItems { it.filterVideoSongs(true) } else this

  fun filterYoutubeShorts(enabled: Boolean = false): BrowseResult =
    if (enabled) filterItems { it.filterYoutubeShorts(true) } else this

  private inline fun filterItems(transform: (List<YTItem>) -> List<YTItem>): BrowseResult =
    copy(
      items =
        items.mapNotNull { section ->
          val filtered =
            transform(section.items).ifEmpty {
              return@mapNotNull null
            }
          section.copy(items = filtered)
        }
    )
}
