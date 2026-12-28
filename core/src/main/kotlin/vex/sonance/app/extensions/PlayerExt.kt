package vex.sonance.app.extensions

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Player.REPEAT_MODE_ALL
import androidx.media3.common.Player.REPEAT_MODE_OFF
import androidx.media3.common.Player.REPEAT_MODE_ONE
import androidx.media3.common.Timeline
import androidx.media3.common.TrackSelectionParameters
import java.util.ArrayDeque
import vex.sonance.app.models.MediaMetadata

/** Toggles playback, preparing the player first if it is currently idle. */
fun Player.togglePlayPause() {
  if (!playWhenReady && playbackState == Player.STATE_IDLE) {
    prepare()
  }
  playWhenReady = !playWhenReady
}

/** Cycles repeat mode through OFF -> ALL -> ONE -> OFF. */
fun Player.toggleRepeatMode() {
  repeatMode =
    when (repeatMode) {
      REPEAT_MODE_OFF -> REPEAT_MODE_ALL
      REPEAT_MODE_ALL -> REPEAT_MODE_ONE
      REPEAT_MODE_ONE -> REPEAT_MODE_OFF
      else -> throw IllegalStateException()
    }
}

/** Returns the ordered queue windows around the current item, respecting shuffle order. */
fun Player.getQueueWindows(): List<Timeline.Window> {
  val timeline = currentTimeline
  val currentIndex = currentMediaItemIndex
  if (!timeline.isValidWindowIndex(currentIndex)) return emptyList()

  val queue = ArrayDeque<Timeline.Window>()
  val queueSize = timeline.windowCount
  queue.add(timeline.getWindow(currentIndex, Timeline.Window()))

  var firstIndex = currentIndex
  var lastIndex = currentIndex
  val shuffled = shuffleModeEnabled

  while ((firstIndex != C.INDEX_UNSET || lastIndex != C.INDEX_UNSET) && queue.size < queueSize) {
    if (lastIndex != C.INDEX_UNSET) {
      lastIndex = timeline.getNextWindowIndex(lastIndex, REPEAT_MODE_OFF, shuffled)
      if (lastIndex != C.INDEX_UNSET) {
        queue.add(timeline.getWindow(lastIndex, Timeline.Window()))
      }
    }
    if (firstIndex != C.INDEX_UNSET && queue.size < queueSize) {
      firstIndex = timeline.getPreviousWindowIndex(firstIndex, REPEAT_MODE_OFF, shuffled)
      if (firstIndex != C.INDEX_UNSET) {
        queue.addFirst(timeline.getWindow(firstIndex, Timeline.Window()))
      }
    }
  }
  return queue.toList()
}

/** Returns the 0-based position of the current item in the logical queue, or -1 if unavailable. */
fun Player.getCurrentQueueIndex(): Int {
  val timeline = currentTimeline
  var cursor = currentMediaItemIndex
  if (!timeline.isValidWindowIndex(cursor)) return -1

  var index = 0
  while (cursor != C.INDEX_UNSET) {
    cursor = timeline.getPreviousWindowIndex(cursor, REPEAT_MODE_OFF, shuffleModeEnabled)
    if (cursor != C.INDEX_UNSET) {
      index++
    }
  }
  return index
}

/** Metadata associated with the currently loaded [MediaItem], if any. */
val Player.currentMetadata: MediaMetadata?
  get() = currentMediaItem?.metadata

/** Live read-only [List] view over the player's media items. */
val Player.mediaItems: List<MediaItem>
  get() =
    object : AbstractList<MediaItem>() {
      override val size: Int
        get() = mediaItemCount

      override fun get(index: Int): MediaItem = getMediaItemAt(index)
    }

/** Finds the first [MediaItem] matching [mediaId] starting from [currentMediaItemIndex]. */
fun Player.findNextMediaItemById(mediaId: String): MediaItem? {
  for (i in currentMediaItemIndex until mediaItemCount) {
    val item = getMediaItemAt(i)
    if (item.mediaId == mediaId) return item
  }
  return null
}

/** Enables or disables audio offload in the player's [TrackSelectionParameters]. */
fun Player.setOffloadEnabled(enabled: Boolean) {
  val mode =
    if (enabled) {
      TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED
    } else {
      TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED
    }

  trackSelectionParameters =
    trackSelectionParameters
      .buildUpon()
      .setAudioOffloadPreferences(
        TrackSelectionParameters.AudioOffloadPreferences.Builder().setAudioOffloadMode(mode).build()
      )
      .build()
}

private fun Timeline.isValidWindowIndex(index: Int): Boolean =
  !isEmpty && index != C.INDEX_UNSET && index in 0 until windowCount
