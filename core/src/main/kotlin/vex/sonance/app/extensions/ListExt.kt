package vex.sonance.app.extensions

import vex.sonance.app.db.entities.Album
import vex.sonance.app.db.entities.Playlist
import vex.sonance.app.db.entities.Song

fun <T> List<T>.reversed(reversed: Boolean): List<T> = if (reversed) asReversed() else this

fun <T> MutableList<T>.move(
  fromIndex: Int,
  toIndex: Int,
): MutableList<T> = apply { add(toIndex, removeAt(fromIndex)) }

/** Merges adjacent elements that share the same [key], preserving relative order. */
fun <T : Any> List<T>.mergeNearbyElements(
  key: (T) -> Any = { it },
  merge: (first: T, second: T) -> T = { first, _ -> first },
): List<T> {
  if (isEmpty()) return emptyList()

  return buildList {
    var currentItem = this@mergeNearbyElements[0]
    for (i in 1 until this@mergeNearbyElements.size) {
      val nextItem = this@mergeNearbyElements[i]
      if (key(currentItem) == key(nextItem)) {
        currentItem = merge(currentItem, nextItem)
      } else {
        add(currentItem)
        currentItem = nextItem
      }
    }
    add(currentItem)
  }
}

fun List<Song>.filterExplicit(enabled: Boolean = true): List<Song> =
  if (enabled) filter { !it.song.explicit } else this

fun List<Song>.filterVideoSongs(enabled: Boolean = true): List<Song> =
  if (enabled) filter { !it.song.isVideo } else this

fun List<Album>.filterExplicitAlbums(enabled: Boolean = true): List<Album> =
  if (enabled) filter { !it.album.explicit } else this

fun List<Playlist>.filterYoutubeShorts(enabled: Boolean = false): List<Playlist> =
  if (enabled) filterNot { it.playlist.browseId?.startsWith("SS") == true } else this
