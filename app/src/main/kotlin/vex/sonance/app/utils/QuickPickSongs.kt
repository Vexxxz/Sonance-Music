package vex.sonance.app.utils

import kotlin.random.Random
import vex.sonance.app.db.entities.Song
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.models.filterBlockedArtists
import vex.sonance.innertube.models.filterExplicit
import vex.sonance.innertube.models.filterVideoSongs

fun filterQuickPickSongs(
  songs: List<Song>,
  excludedSongIds: Set<String>,
  blockedArtists: Set<String>,
  hideExplicit: Boolean,
  hideVideoSongs: Boolean,
): List<Song> {
  val visible = songs.filterNot { it.song.hideFromQuickPicks || it.id in excludedSongIds }
  val allowedIds =
    visible
      .map { it.toCarouselSong() }
      .filterBlockedArtists(blockedArtists)
      .filterExplicit(hideExplicit)
      .filterVideoSongs(hideVideoSongs)
      .mapTo(mutableSetOf()) { it.id }
  return visible.filter { it.id in allowedIds }.distinctBy { it.id }
}

/**
 * Builds the Speed Dial items in priority order:
 * 1. Manually pinned items
 * 2. Local DB listening favorites (most played, recent, quick picks, forgotten favorites)
 * 3. Randomly shuffled viral chart tracks & new releases when DB history is sparse or empty.
 */
fun selectSpeedDialItems(
  pinnedItems: List<YTItem>,
  dbCandidates: List<YTItem>,
  chartViralItems: List<YTItem>,
  newReleaseItems: List<YTItem>,
  targetSize: Int = 27,
  shuffleSeed: Int = Random.nextInt(),
): List<YTItem> {
  if (targetSize <= 0) return emptyList()
  val filled = ArrayList<YTItem>(targetSize)
  val seenIds = HashSet<String>()

  fun appendUnique(candidates: Iterable<YTItem>) {
    if (filled.size >= targetSize) return
    for (candidate in candidates) {
      if (seenIds.add(candidate.id)) {
        filled.add(candidate)
        if (filled.size >= targetSize) break
      }
    }
  }

  appendUnique(pinnedItems)
  appendUnique(dbCandidates)

  if (filled.size < targetSize) {
    val shuffledViral = chartViralItems.distinctBy { it.id }.shuffled(Random(shuffleSeed))
    appendUnique(shuffledViral)
  }
  if (filled.size < targetSize) {
    val shuffledNewReleases = newReleaseItems.distinctBy { it.id }.shuffled(Random(shuffleSeed + 1))
    appendUnique(shuffledNewReleases)
  }

  return filled
}
