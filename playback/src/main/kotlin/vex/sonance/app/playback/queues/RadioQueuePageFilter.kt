package vex.sonance.app.playback.queues

import vex.sonance.innertube.models.SongItem

/** Deduplicates radio continuation pages by tracking previously emitted song IDs. */
internal class RadioQueuePageFilter {
  private val seenSongIds = mutableSetOf<String>()

  fun reset() = seenSongIds.clear()

  fun filter(songs: List<SongItem>): List<SongItem> = songs.filter { seenSongIds.add(it.id) }
}
