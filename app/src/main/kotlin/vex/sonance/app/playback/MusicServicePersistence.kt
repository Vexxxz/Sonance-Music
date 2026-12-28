package vex.sonance.app.playback

import android.content.Context
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder
import java.io.File
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import vex.sonance.app.extensions.mediaItems
import vex.sonance.app.extensions.metadata
import vex.sonance.app.models.PersistPlayerState
import vex.sonance.app.models.PersistQueue
import vex.sonance.app.playback.queues.Queue
import vex.sonance.app.utils.reportException

/**
 * Serializes and restores the active playback queue, automix suggestions, and player state across
 * process restarts.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@androidx.annotation.OptIn(UnstableApi::class)
internal class MusicServicePersistence(
  private val context: Context,
  private val tag: String,
) {
  private val writeDispatcher = Dispatchers.IO.limitedParallelism(1)

  private data class PersistedSnapshot(
    val persistQueue: PersistQueue,
    val persistAutomix: PersistQueue,
    val persistPlayerState: PersistPlayerState,
  )

  data class RestoredFiles(
    val queue: PersistQueue?,
    val automix: PersistQueue?,
    val playerState: PersistPlayerState?,
  )

  suspend fun readPersistedFiles(): RestoredFiles =
    withContext(Dispatchers.IO) {
      RestoredFiles(
        queue = readObjectSafe(MusicService.PERSISTENT_QUEUE_FILE, "persisted queue"),
        automix = readObjectSafe(MusicService.PERSISTENT_AUTOMIX_FILE, "automix queue"),
        playerState = readObjectSafe(MusicService.PERSISTENT_PLAYER_STATE_FILE, "player state"),
      )
    }

  fun saveQueueToDisk(
    queueRestored: Boolean,
    player: ExoPlayer,
    currentQueue: Queue,
    queueTitle: String?,
    automixItems: List<androidx.media3.common.MediaItem>,
    playerVolume: Float,
    restoreVolume: (Float) -> Float,
  ) {
    val snapshot =
      captureSnapshot(
        queueRestored = queueRestored,
        player = player,
        currentQueue = currentQueue,
        queueTitle = queueTitle,
        automixItems = automixItems,
        playerVolume = playerVolume,
        restoreVolume = restoreVolume,
      ) ?: return
    writeSnapshot(snapshot)
  }

  fun saveQueueToDiskAsync(
    scope: CoroutineScope,
    queueRestored: Boolean,
    player: ExoPlayer,
    currentQueue: Queue,
    queueTitle: String?,
    automixItems: List<androidx.media3.common.MediaItem>,
    playerVolume: Float,
    restoreVolume: (Float) -> Float,
  ) {
    val snapshot =
      captureSnapshot(
        queueRestored = queueRestored,
        player = player,
        currentQueue = currentQueue,
        queueTitle = queueTitle,
        automixItems = automixItems,
        playerVolume = playerVolume,
        restoreVolume = restoreVolume,
      ) ?: return
    scope.launch(writeDispatcher) { writeSnapshot(snapshot) }
  }

  private fun captureSnapshot(
    queueRestored: Boolean,
    player: ExoPlayer,
    currentQueue: Queue,
    queueTitle: String?,
    automixItems: List<androidx.media3.common.MediaItem>,
    playerVolume: Float,
    restoreVolume: (Float) -> Float,
  ): PersistedSnapshot? {
    if (!queueRestored || player.mediaItemCount == 0) return null

    return try {
      val timeline = player.currentTimeline
      val shuffledIndicesList =
        if (!timeline.isEmpty && player.shuffleModeEnabled) {
          buildList<Int> {
            var index = timeline.getFirstWindowIndex(true)
            while (index != androidx.media3.common.C.INDEX_UNSET) {
              add(index)
              index = timeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, true)
            }
          }
        } else {
          null
        }

      val persistQueue =
        currentQueue
          .toPersistQueue(
            title = queueTitle,
            items = player.mediaItems.mapNotNull { it.metadata },
            mediaItemIndex = player.currentMediaItemIndex,
            position = player.currentPosition,
          )
          .copy(shuffledIndices = shuffledIndicesList)

      val persistAutomix =
        PersistQueue(
          title = "automix",
          items = automixItems.mapNotNull { it.metadata },
          mediaItemIndex = 0,
          position = 0,
        )

      val persistPlayerState =
        PersistPlayerState(
          playWhenReady = player.playWhenReady,
          repeatMode = player.repeatMode,
          shuffleModeEnabled = player.shuffleModeEnabled,
          volume = restoreVolume(playerVolume),
          currentPosition = player.currentPosition,
          currentMediaItemIndex = player.currentMediaItemIndex,
          playbackState = player.playbackState,
        )

      PersistedSnapshot(
        persistQueue = persistQueue,
        persistAutomix = persistAutomix,
        persistPlayerState = persistPlayerState,
      )
    } catch (e: Exception) {
      Timber.tag(tag).e(e, "Error capturing queue snapshot")
      reportException(e)
      null
    }
  }

  private fun writeSnapshot(snapshot: PersistedSnapshot) {
    try {
      writeObjectSafe(MusicService.PERSISTENT_QUEUE_FILE, snapshot.persistQueue, "queue")
      writeObjectSafe(MusicService.PERSISTENT_AUTOMIX_FILE, snapshot.persistAutomix, "automix")
      writeObjectSafe(
        MusicService.PERSISTENT_PLAYER_STATE_FILE,
        snapshot.persistPlayerState,
        "player state",
      )
    } catch (e: Exception) {
      Timber.tag(tag).e(e, "Error during queue save operation")
      reportException(e)
    }
  }

  fun clearPersistedQueueFiles(): Boolean {
    val filesDir = context.filesDir
    val queueDeleted = runCatching {
      val file = filesDir.resolve(MusicService.PERSISTENT_QUEUE_FILE)
      if (!file.exists()) true else file.delete()
    }
      .getOrDefault(false)

    runCatching {
      val file = filesDir.resolve(MusicService.PERSISTENT_AUTOMIX_FILE)
      if (file.exists()) file.delete()
    }
    runCatching {
      val file = filesDir.resolve(MusicService.PERSISTENT_PLAYER_STATE_FILE)
      if (file.exists()) file.delete()
    }

    if (!queueDeleted) {
      runCatching { filesDir.resolve(MusicService.PERSISTENT_QUEUE_FILE).writeBytes(byteArrayOf()) }
    }
    return queueDeleted
  }

  fun applyRestoredShuffleOrder(
    player: ExoPlayer,
    shuffledIndices: List<Int>,
    shuffleOrderVersion: MutableStateFlow<Long>,
  ) {
    player.setShuffleOrder(
      DefaultShuffleOrder(shuffledIndices.toIntArray(), System.currentTimeMillis())
    )
    shuffleOrderVersion.value++
  }

  private inline fun <reified T> readObjectSafe(fileName: String, label: String): T? {
    val file = File(context.filesDir, fileName)
    if (!file.exists()) return null
    return runCatching {
      file.inputStream().use { fis -> ObjectInputStream(fis).use { oos -> oos.readObject() as T } }
    }
      .onFailure { error ->
        Timber.tag(tag).w(error, "Failed to read %s, deleting corrupted file", label)
        runCatching { file.delete() }
      }
      .getOrNull()
  }

  private fun writeObjectSafe(fileName: String, payload: Any, label: String) {
    runCatching {
      context.filesDir.resolve(fileName).outputStream().use { fos ->
        ObjectOutputStream(fos).use { oos -> oos.writeObject(payload) }
      }
      Timber.tag(tag).d("%s saved successfully", label)
    }
      .onFailure {
        Timber.tag(tag).e(it, "Failed to save %s", label)
        reportException(it)
      }
  }
}
