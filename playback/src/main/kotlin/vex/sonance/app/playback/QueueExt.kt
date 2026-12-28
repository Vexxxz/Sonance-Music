package vex.sonance.app.playback

import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.models.PersistQueue
import vex.sonance.app.models.QueueData
import vex.sonance.app.models.QueueType
import vex.sonance.app.playback.queues.ListQueue
import vex.sonance.app.playback.queues.LocalAlbumRadio
import vex.sonance.app.playback.queues.Queue
import vex.sonance.app.playback.queues.YouTubeAlbumRadio
import vex.sonance.app.playback.queues.YouTubeQueue

/** Serializes an active [Queue] into a [PersistQueue] snapshot for storage. */
fun Queue.toPersistQueue(
  title: String?,
  items: List<MediaMetadata>,
  mediaItemIndex: Int,
  position: Long,
): PersistQueue {
  val (queueType, queueData) =
    when (this) {
      is YouTubeQueue -> QueueType.YOUTUBE to QueueData.YouTubeData(endpoint = "youtube_queue")
      is YouTubeAlbumRadio ->
        QueueType.YOUTUBE_ALBUM_RADIO to
          QueueData.YouTubeAlbumRadioData(playlistId = "youtube_album_radio")
      is LocalAlbumRadio ->
        QueueType.LOCAL_ALBUM_RADIO to
          QueueData.LocalAlbumRadioData(albumId = "local_album_radio", startIndex = 0)
      else -> QueueType.LIST to null
    }
  return PersistQueue(
    title = title,
    items = items,
    mediaItemIndex = mediaItemIndex,
    position = position,
    queueType = queueType,
    queueData = queueData,
  )
}

/** Restores a [PersistQueue] snapshot as a playable [Queue]. */
fun PersistQueue.toQueue(): Queue =
  when (queueType) {
    is QueueType.LIST,
    is QueueType.YOUTUBE,
    is QueueType.YOUTUBE_ALBUM_RADIO,
    is QueueType.LOCAL_ALBUM_RADIO ->
      ListQueue(
        title = title,
        items = items.map { it.toMediaItem() },
        startIndex = mediaItemIndex,
        position = position,
      )
  }
