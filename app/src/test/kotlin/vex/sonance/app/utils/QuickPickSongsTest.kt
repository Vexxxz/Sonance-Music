package vex.sonance.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vex.sonance.app.db.entities.ArtistEntity
import vex.sonance.app.db.entities.Song
import vex.sonance.app.db.entities.SongEntity
import vex.sonance.innertube.models.SongItem

class QuickPickSongsTest {
  private fun song(id: String, hidden: Boolean = false) =
    Song(SongEntity(id = id, title = id, hideFromQuickPicks = hidden), emptyList())

  @Test
  fun fallbackSongsCannotRestoreHiddenSongs() {
    val result =
      filterQuickPickSongs(
        listOf(song("hidden", true), song("stale"), song("visible"), song("visible")),
        setOf("stale"),
        emptySet(),
        false,
        false,
      )

    assertEquals(listOf("visible"), result.map { it.id })
  }

  @Test
  fun changingHiddenSongIdsRemovesSongsFromTheAlreadyLoadedFeed() {
    val loaded = listOf(song("first"), song("second"))
    val initial = filterQuickPickSongs(loaded, emptySet(), emptySet(), false, false)
    val updated = filterQuickPickSongs(loaded, setOf("first"), emptySet(), false, false)

    assertEquals(listOf("first", "second"), initial.map { it.id })
    assertEquals(listOf("second"), updated.map { it.id })
  }

  @Test
  fun blockedArtistsAreExcludedFromLocalRecommendations() {
    val blocked =
      Song(
        SongEntity(id = "blocked", title = "Blocked"),
        listOf(ArtistEntity(id = "artist-id", name = "Blocked Artist")),
      )
    val result =
      filterQuickPickSongs(
        listOf(blocked, song("visible")),
        emptySet(),
        setOf("artist-id||Blocked Artist"),
        false,
        false,
      )

    assertEquals(listOf("visible"), result.map { it.id })
  }

  @Test
  fun speedDialPrioritizesPinnedThenDbFavoritesThenRandomViralWhenDbEmpty() {
    fun songItem(id: String) =
      SongItem(id = id, title = id, artists = emptyList(), thumbnail = "")

    val pinned = listOf(songItem("pin1"))
    val dbFavs = listOf(songItem("freq1"), songItem("pin1"), songItem("recent1"))
    val viral = (1..12).map { songItem("viral$it") }

    val richResult =
      selectSpeedDialItems(
        pinnedItems = pinned,
        dbCandidates = dbFavs,
        chartViralItems = viral,
        newReleaseItems = emptyList(),
        targetSize = 6,
        shuffleSeed = 42,
      )
    assertEquals(listOf("pin1", "freq1", "recent1"), richResult.take(3).map { it.id })
    assertEquals(6, richResult.size)

    val emptyDbA =
      selectSpeedDialItems(
        pinnedItems = emptyList(),
        dbCandidates = emptyList(),
        chartViralItems = viral,
        newReleaseItems = emptyList(),
        targetSize = 8,
        shuffleSeed = 101,
      )
    val emptyDbB =
      selectSpeedDialItems(
        pinnedItems = emptyList(),
        dbCandidates = emptyList(),
        chartViralItems = viral,
        newReleaseItems = emptyList(),
        targetSize = 8,
        shuffleSeed = 202,
      )
    assertEquals(8, emptyDbA.size)
    assertTrue(emptyDbA.all { it.id.startsWith("viral") })
    assertNotEquals(emptyDbA.map { it.id }, emptyDbB.map { it.id })
  }
}
