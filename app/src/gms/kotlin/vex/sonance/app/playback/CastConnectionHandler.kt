package vex.sonance.app.playback

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.google.android.gms.cast.MediaError
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.MediaQueueItem
import com.google.android.gms.cast.MediaSeekOptions
import com.google.android.gms.cast.MediaStatus
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManager
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import com.google.android.gms.cast.framework.media.RemoteMediaClient.MediaChannelResult
import com.google.android.gms.common.api.PendingResult
import com.google.android.gms.common.images.WebImage
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import timber.log.Timber
import vex.sonance.app.extensions.metadata
import vex.sonance.app.models.MediaMetadata as AppMediaMetadata
import vex.sonance.app.ui.utils.resize

/**
 * Manages Google Cast connections and media playback on Cast devices.
 *
 * Uses [CastContext] and [SessionManager] for session lifecycle and keeps an occurrence-counted
 * mirror of the Cast queue so dynamic forward/backward queue extensions stay consistent with
 * [MusicService].
 */
class CastConnectionHandler(
  private val context: Context,
  private val scope: CoroutineScope,
  private val musicService: MusicService,
) {
  private var castContext: CastContext? = null
  private var sessionManager: SessionManager? = null
  private var remoteMediaClient: RemoteMediaClient? = null
  private var castSession: CastSession? = null

  private val _isCasting = MutableStateFlow(false)
  val isCasting: StateFlow<Boolean> = _isCasting.asStateFlow()

  private val _isConnecting = MutableStateFlow(false)
  val isConnecting: StateFlow<Boolean> = _isConnecting.asStateFlow()

  private val _castDeviceName = MutableStateFlow<String?>(null)
  val castDeviceName: StateFlow<String?> = _castDeviceName.asStateFlow()

  private val _deviceType = MutableStateFlow(CastDeviceKind.UNKNOWN)
  internal val deviceType: StateFlow<CastDeviceKind> = _deviceType.asStateFlow()

  private val _castPosition = MutableStateFlow(0L)
  val castPosition: StateFlow<Long> = _castPosition.asStateFlow()

  private val _castDuration = MutableStateFlow(0L)
  val castDuration: StateFlow<Long> = _castDuration.asStateFlow()

  private val _castIsPlaying = MutableStateFlow(false)
  val castIsPlaying: StateFlow<Boolean> = _castIsPlaying.asStateFlow()

  private val _castIsBuffering = MutableStateFlow(false)
  val castIsBuffering: StateFlow<Boolean> = _castIsBuffering.asStateFlow()

  private val _castVolume = MutableStateFlow(1.0f)
  val castVolume: StateFlow<Float> = _castVolume.asStateFlow()

  private val _autoReconnecting = MutableStateFlow(false)
  val autoReconnecting: StateFlow<Boolean> = _autoReconnecting.asStateFlow()

  private var positionUpdateJob: Job? = null
  private var currentMediaId: String? = null
  private var lastCastItemId: Int = -1
  @Volatile private var isReloadingQueue: Boolean = false

  private val mirroredQueueCounts: MutableMap<String, Int> = ConcurrentHashMap()
  private val queueMutationMutex = Mutex()

  private fun mirroredOccurrences(mediaId: String): Int = mirroredQueueCounts[mediaId] ?: 0

  private fun markOccurrenceMirrored(mediaId: String) {
    mirroredQueueCounts[mediaId] = mirroredOccurrences(mediaId) + 1
  }

  private fun mirroredTotal(): Int = mirroredQueueCounts.values.sum()

  private fun applyCastDevice(session: CastSession) {
    val device = session.castDevice
    _castDeviceName.value = device?.friendlyName
    _deviceType.value =
      device?.let { CastDeviceKind.fromName(it.friendlyName, it.modelName) }
        ?: CastDeviceKind.UNKNOWN
  }

  @Volatile
  var isSyncingFromCast: Boolean = false
    private set

  private var pendingSyncOperation: CompletableDeferred<Unit>? = null
  private val maxQueueLoadRetries = 2
  private var mediaErrorRetryCount = 0
  private val maxMediaErrorRetries = 2
  private val _queueItems = MutableStateFlow<List<MediaQueueItem>>(emptyList())

  private val remoteMediaClientCallback =
    object : RemoteMediaClient.Callback() {
      override fun onStatusUpdated() {
        val client = remoteMediaClient ?: return
        val mediaStatus = client.mediaStatus
        val playerState = mediaStatus?.playerState
        _castIsPlaying.value =
          playerState == MediaStatus.PLAYER_STATE_PLAYING ||
            playerState == MediaStatus.PLAYER_STATE_BUFFERING ||
            playerState == MediaStatus.PLAYER_STATE_LOADING
        _castIsBuffering.value =
          playerState == MediaStatus.PLAYER_STATE_BUFFERING ||
            playerState == MediaStatus.PLAYER_STATE_LOADING
        _castDuration.value = client.streamDuration

        castSession?.let { s -> _castVolume.value = s.volume.toFloat() }

        val currentItemId = mediaStatus?.currentItemId ?: -1
        if (
          currentItemId != -1 &&
            currentItemId != lastCastItemId &&
            lastCastItemId != -1 &&
            !isReloadingQueue &&
            mediaStatus != null
        ) {
          Timber.d("Cast item changed: $lastCastItemId -> $currentItemId")
          handleCastItemChanged(mediaStatus)
        }
        lastCastItemId = currentItemId
        pendingSyncOperation?.complete(Unit)

        Timber.d(
          "Cast status: playing=${_castIsPlaying.value}, buffering=${_castIsBuffering.value}, itemId=$currentItemId, deviceVolume=${_castVolume.value}"
        )
      }

      override fun onMediaError(error: MediaError) {
        Timber.e("Cast media error: reason=${error.reason}, error=$error")
        handleMediaError(error)
      }

      override fun onQueueStatusUpdated() {
        Timber.d("Cast queue status updated")
        remoteMediaClient?.mediaStatus?.let { status ->
          _queueItems.value = status.queueItems?.toList().orEmpty()
        }
        pendingSyncOperation?.complete(Unit)
      }
    }

  private val sessionManagerListener: SessionManagerListener<CastSession> =
    object : SessionManagerListener<CastSession> {
      override fun onSessionStarting(session: CastSession) {
        Timber.d("Cast session starting")
        _isConnecting.value = true
      }

      override fun onSessionStarted(session: CastSession, sessionId: String) {
        Timber.d("Cast session started: $sessionId")
        attachSession(session)
        loadCurrentMedia()
        scheduleVolumeSync(resumed = false)
      }

      override fun onSessionStartFailed(session: CastSession, error: Int) {
        Timber.e("Cast session start failed: $error")
        resetSessionFlags()
      }

      override fun onSessionEnding(session: CastSession) {
        Timber.d("Cast session ending")
        val castPosition = remoteMediaClient?.approximateStreamPosition ?: _castPosition.value
        if (castPosition > 0) {
          musicService.player.seekTo(castPosition)
        }
      }

      override fun onSessionEnded(session: CastSession, error: Int) {
        Timber.d("Cast session ended: error=$error")
        _isCasting.value = false
        _isConnecting.value = false
        _castDeviceName.value = null

        remoteMediaClient?.unregisterCallback(remoteMediaClientCallback)
        remoteMediaClient = null
        castSession = null
        mirroredQueueCounts.clear()
        _deviceType.value = CastDeviceKind.UNKNOWN

        stopPositionUpdates()
        musicService.player.pause()
      }

      override fun onSessionResuming(session: CastSession, sessionId: String) {
        _isConnecting.value = true
        applyCastDevice(session)
      }

      override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) {
        attachSession(session)
        if (wasSuspended) {
          scope.launch {
            delay(1000L)
            loadCurrentMedia()
          }
        }
        scheduleVolumeSync(resumed = true)
      }

      override fun onSessionResumeFailed(session: CastSession, error: Int) {
        Timber.d("Cast session resume failed: error=$error")
        resetSessionFlags()
      }

      override fun onSessionSuspended(session: CastSession, reason: Int) {
        Timber.d("Cast session suspended: reason=$reason")
      }
    }

  private fun attachSession(session: CastSession) {
    _isCasting.value = true
    _isConnecting.value = false
    _autoReconnecting.value = false
    applyCastDevice(session)
    castSession = session
    remoteMediaClient = session.remoteMediaClient
    remoteMediaClient?.registerCallback(remoteMediaClientCallback)
    _castVolume.value = session.volume.toFloat()
    startPositionUpdates()
  }

  private fun resetSessionFlags() {
    _isCasting.value = false
    _isConnecting.value = false
    _autoReconnecting.value = false
  }

  private fun scheduleVolumeSync(resumed: Boolean) {
    scope.launch {
      delay(2000L)
      castSession?.let { s ->
        val realVolume = s.volume.toFloat()
        if (realVolume != _castVolume.value) {
          val label = if (resumed) "Cast volume re-sync (resumed)" else "Cast volume re-sync"
          Timber.d("$label: ${_castVolume.value} -> $realVolume")
          _castVolume.value = realVolume
        }
      }
    }
  }

  fun initialize(): Boolean =
    try {
      castContext = CastContext.getSharedInstance(context)
      sessionManager = castContext?.sessionManager
      sessionManager?.addSessionManagerListener(sessionManagerListener, CastSession::class.java)
      sessionManager?.currentCastSession?.let { session -> attachSession(session) }
      true
    } catch (e: RuntimeException) {
      Timber.e(e, "Failed to initialize Cast - Google Play Services may not be available")
      false
    } catch (e: Exception) {
      Timber.e(e, "Failed to initialize Cast")
      false
    }

  fun isCastAvailable(): Boolean =
    try {
      CastContext.getSharedInstance(context)
      true
    } catch (_: Exception) {
      false
    }

  fun disconnect() {
    _autoReconnecting.value = false
    sessionManager?.endCurrentSession(true)
  }

  fun loadCurrentMedia() {
    val metadata = musicService.currentMediaMetadata.value
    Timber.d("CastFlow.loadCurrentMedia: metadata=${metadata?.id}, isCasting=${isCasting.value}")
    if (metadata == null) {
      Timber.w("CastFlow.loadCurrentMedia: no current metadata")
      return
    }
    loadMediaWithQueue(metadata)
  }

  fun loadMedia(metadata: AppMediaMetadata) {
    loadMediaWithQueue(metadata)
  }

  suspend fun insertItemsAfterCurrent(items: List<MediaItem>) {
    Timber.d("CastFlow.insertItemsAfterCurrent: items=${items.size}, isCasting=${isCasting.value}")
    if (!isCasting.value) return
    val client =
      remoteMediaClient
        ?: run {
          Timber.w("CastFlow.insertItemsAfterCurrent: remoteMediaClient is null")
          return
        }
    val mediaStatus =
      client.mediaStatus
        ?: run {
          Timber.w("CastFlow.insertItemsAfterCurrent: mediaStatus is null")
          return
        }

    val currentItemId = mediaStatus.currentItemId
    val queueItems = mediaStatus.queueItems
    val currentIndex = queueItems.indexOfFirst { it.itemId == currentItemId }
    val nextItemId =
      if (currentIndex in 0 until queueItems.size - 1) queueItems[currentIndex + 1].itemId else 0
    Timber.d("CastFlow.insertItemsAfterCurrent: currentIndex=$currentIndex, nextItemId=$nextItemId")

    for ((idx, item) in items.withIndex()) {
      val queueItem = buildQueueItem(item, "insertItemsAfterCurrent", idx) ?: continue
      val success =
        runQueueOperation("insertItemsAfterCurrent ${item.mediaId}") { c ->
          if (nextItemId != 0) {
            c.queueInsertItems(arrayOf(queueItem), nextItemId, JSONObject())
          } else {
            c.queueAppendItem(queueItem, JSONObject())
          }
        }
      if (success) {
        markOccurrenceMirrored(item.mediaId)
        Timber.d(
          "CastFlow.insertItemsAfterCurrent: SUCCESS mediaId=${item.mediaId}, mirrored=${mirroredTotal()}"
        )
      } else {
        Timber.w(
          "CastFlow.insertItemsAfterCurrent: FAILED mediaId=${item.mediaId}, not added to mirror"
        )
      }
    }
  }

  suspend fun appendItemsToCastQueue(items: List<MediaItem>) {
    Timber.d("CastFlow.appendItemsToCastQueue: items=${items.size}, isCasting=${isCasting.value}")
    if (!isCasting.value) return
    if (remoteMediaClient == null) {
      Timber.w("CastFlow.appendItemsToCastQueue: remoteMediaClient is null")
      return
    }

    for ((idx, item) in items.withIndex()) {
      val queueItem = buildQueueItem(item, "appendItemsToCastQueue", idx) ?: continue
      val success =
        runQueueOperation("appendItemsToCastQueue ${item.mediaId}") { c ->
          c.queueAppendItem(queueItem, null)
        }
      if (success) {
        markOccurrenceMirrored(item.mediaId)
        Timber.d(
          "CastFlow.appendItemsToCastQueue: SUCCESS mediaId=${item.mediaId}, mirrored=${mirroredTotal()}"
        )
      } else {
        Timber.w(
          "CastFlow.appendItemsToCastQueue: FAILED mediaId=${item.mediaId}, not added to mirror"
        )
      }
    }
  }

  private suspend fun buildQueueItem(
    item: MediaItem,
    caller: String,
    index: Int,
  ): MediaQueueItem? {
    val metadata =
      item.metadata
        ?: run {
          Timber.w("CastFlow.$caller: item[$index] metadata is null, skipping")
          return null
        }
    val mediaInfo =
      buildMediaInfo(metadata)
        ?: run {
          Timber.w("CastFlow.$caller: buildMediaInfo returned null for ${item.mediaId}")
          return null
        }
    return MediaQueueItem.Builder(mediaInfo).build()
  }

  fun play() {
    remoteMediaClient?.play()
  }

  fun pause() {
    remoteMediaClient?.pause()
  }

  fun seekTo(position: Long) {
    remoteMediaClient?.seek(MediaSeekOptions.Builder().setPosition(position).build())
  }

  fun setVolume(volume: Float) {
    try {
      castSession?.volume = volume.coerceIn(0f, 1f).toDouble()
      castSession?.let { s -> _castVolume.value = s.volume.toFloat() }
    } catch (e: Exception) {
      Timber.e(e, "Failed to set Cast volume")
    }
  }

  fun navigateToMediaIfInQueue(mediaId: String): Boolean {
    val client = remoteMediaClient ?: return false
    val mediaStatus = client.mediaStatus ?: return false
    val queueItems = mediaStatus.queueItems
    if (queueItems.isEmpty()) return false

    val targetIndex = queueItems.indexOfFirst {
      it.media?.customData?.optString("mediaId") == mediaId
    }
    if (targetIndex < 0) {
      Timber.d("Media $mediaId not found in Cast queue")
      return false
    }

    val currentIndex = queueItems.indexOfFirst { it.itemId == mediaStatus.currentItemId }
    if (targetIndex == currentIndex) {
      currentMediaId = mediaId
      musicService.player.pause()
      return true
    }

    val targetItem = queueItems[targetIndex]
    Timber.d("Navigating Cast to item at index $targetIndex (mediaId=$mediaId)")
    executeWithSyncFlag {
      val player = musicService.player
      for (i in 0 until player.mediaItemCount) {
        if (player.getMediaItemAt(i).mediaId == mediaId) {
          player.seekTo(i, 0)
          break
        }
      }
      player.pause()
      client.queueJumpToItem(targetItem.itemId, JSONObject())
      currentMediaId = mediaId
    }
    return true
  }

  fun skipToNext() = skipQueueDirection(isNext = true)

  fun skipToPrevious() = skipQueueDirection(isNext = false)

  private fun skipQueueDirection(isNext: Boolean) {
    val client = remoteMediaClient
    val mediaStatus = client?.mediaStatus
    if (mediaStatus != null && mediaStatus.queueItemCount > 0) {
      val queueItems = mediaStatus.queueItems
      val currentIndex = queueItems.indexOfFirst { it.itemId == mediaStatus.currentItemId }
      val canCastSkip =
        if (isNext) currentIndex in 0 until queueItems.size - 1 else currentIndex > 0
      if (canCastSkip) {
        if (isNext) client.queueNext(JSONObject()) else client.queuePrev(JSONObject())
        musicService.player.pause()
        return
      }
    }

    val player = musicService.player
    val hasLocalTarget = if (isNext) player.hasNextMediaItem() else player.hasPreviousMediaItem()
    if (hasLocalTarget) {
      player.pause()
      if (isNext) player.seekToNextMediaItem() else player.seekToPreviousMediaItem()
    }
  }

  fun removeItemFromQueue(itemId: Int) {
    val client = remoteMediaClient ?: return
    scope.launch {
      try {
        client.queueRemoveItem(itemId, JSONObject())
        Timber.d("Removed item $itemId from Cast queue")
      } catch (e: Exception) {
        Timber.e(e, "Failed to remove item $itemId from Cast queue")
      }
    }
  }

  fun moveItemInQueue(itemId: Int, newIndex: Int) {
    val client = remoteMediaClient ?: return
    scope.launch {
      try {
        client.queueMoveItemToNewIndex(itemId, newIndex, JSONObject())
        Timber.d("Moved item $itemId to index $newIndex in Cast queue")
      } catch (e: Exception) {
        Timber.e(e, "Failed to move item $itemId in Cast queue")
      }
    }
  }

  fun clearQueue() {
    val client = remoteMediaClient ?: return
    scope.launch {
      val mediaStatus = client.mediaStatus
      val itemIds =
        if (mediaStatus != null && mediaStatus.queueItemCount > 0) {
          mediaStatus.queueItems.map { it.itemId }.toIntArray()
        } else {
          intArrayOf()
        }
      val success =
        if (itemIds.isEmpty()) {
          true
        } else {
          runQueueOperation("clearQueue") { c -> c.queueRemoveItems(itemIds, JSONObject()) }
        }
      if (success) {
        mirroredQueueCounts.clear()
        Timber.d("Cleared Cast queue")
      } else {
        Timber.w("Failed to clear Cast queue, mirror left unchanged")
      }
    }
  }

  private fun executeWithSyncFlag(block: () -> Unit) {
    isSyncingFromCast = true
    pendingSyncOperation = CompletableDeferred()

    try {
      block()
    } catch (e: Exception) {
      Timber.e(e, "Error during sync operation")
      pendingSyncOperation?.completeExceptionally(e)
    }

    scope.launch {
      try {
        withTimeout(5000L) { pendingSyncOperation?.await() }
      } catch (_: Exception) {
        Timber.w("Sync operation timed out, resetting flag anyway")
      } finally {
        isSyncingFromCast = false
        pendingSyncOperation = null
      }
    }
  }

  private suspend fun runQueueOperation(
    opName: String,
    execute: (RemoteMediaClient) -> PendingResult<MediaChannelResult>,
  ): Boolean = queueMutationMutex.withLock {
    val client = remoteMediaClient ?: return@withLock false
    withContext(Dispatchers.Main) {
      val outcome =
        withTimeoutOrNull(10_000L) {
          suspendCancellableCoroutine { cont ->
            val pending =
              try {
                execute(client)
              } catch (e: Exception) {
                Timber.e(e, "Cast queue op ($opName) threw")
                if (cont.isActive) cont.resume(false) {}
                return@suspendCancellableCoroutine
              }
            pending.setResultCallback { result ->
              val ok = result.status.isSuccess
              if (!ok) {
                Timber.w(
                  "Cast queue op ($opName) rejected by receiver: code=${result.status.statusCode}"
                )
              }
              if (cont.isActive) cont.resume(ok) {}
            }
          }
        } ?: false
      if (!outcome) Timber.w("Cast queue op ($opName) failed or timed out")
      outcome
    }
  }

  private fun handleCastItemChanged(mediaStatus: MediaStatus) {
    val queueItems = mediaStatus.queueItems
    val currentItemId = mediaStatus.currentItemId
    if (currentItemId == 0 || queueItems.isEmpty()) {
      Timber.d("Cast queue exhausted (currentItemId=$currentItemId)")
      return
    }

    val currentIndex = queueItems.indexOfFirst { it.itemId == currentItemId }
    if (currentIndex < 0) return

    val castMediaId = queueItems[currentIndex].media?.customData?.optString("mediaId")
    Timber.d(
      "Cast item changed: index=$currentIndex, mediaId=$castMediaId, mirrored=${mirroredTotal()}"
    )

    if (castMediaId == null || castMediaId == currentMediaId) return

    currentMediaId = castMediaId
    executeWithSyncFlag {
      val player = musicService.player
      val playerItemCount = player.mediaItemCount
      for (i in 0 until playerItemCount) {
        if (player.getMediaItemAt(i).mediaId == castMediaId) {
          player.pause()
          player.seekTo(i, 0)
          player.pause()
          scope.launch { extendQueueIfNeeded(i, playerItemCount) }
          break
        }
      }
    }
  }

  private suspend fun extendQueueIfNeeded(localPlayerIndex: Int, playerItemCount: Int) {
    Timber.d(
      "CastFlow.extendQueueIfNeeded: localPlayerIndex=$localPlayerIndex, playerItemCount=$playerItemCount, isReloadingQueue=$isReloadingQueue, mirrored=${mirroredTotal()}"
    )
    if (isReloadingQueue || remoteMediaClient == null || mirroredTotal() == 0) return

    val client = remoteMediaClient ?: return
    isReloadingQueue = true
    try {
      val forwardCount = extendQueueForward(localPlayerIndex, playerItemCount)
      val backwardCount = extendQueueBackward(client, localPlayerIndex)
      if (forwardCount + backwardCount > 0) {
        Timber.d(
          "Cast queue extended: +$forwardCount fwd, +$backwardCount bwd, mirrored=${mirroredTotal()}"
        )
      }
    } catch (e: Exception) {
      Timber.e(e, "Failed to extend Cast queue")
    } finally {
      delay(500)
      isReloadingQueue = false
    }
  }

  private fun localOccurrencesUpTo(mediaId: String, index: Int): Int {
    var count = 0
    for (i in 0..index) {
      if (musicService.player.getMediaItemAt(i).mediaId == mediaId) count++
    }
    return count
  }

  private suspend fun extendQueueForward(localPlayerIndex: Int, playerItemCount: Int): Int {
    var count = 0
    var nextLocalIndex = localPlayerIndex + 1
    while (count < 2 && nextLocalIndex < playerItemCount) {
      if (mirroredTotal() >= playerItemCount) break
      val nextItem = musicService.player.getMediaItemAt(nextLocalIndex)
      val nextMediaId = nextItem.mediaId
      if (mirroredOccurrences(nextMediaId) < localOccurrencesUpTo(nextMediaId, nextLocalIndex)) {
        count += appendTrackForward(nextItem, nextMediaId)
      }
      nextLocalIndex++
    }
    return count
  }

  private suspend fun appendTrackForward(item: MediaItem, mediaId: String): Int {
    val metadata = item.metadata ?: return 0
    val mediaInfo = buildMediaInfo(metadata) ?: return 0
    val queueItem = MediaQueueItem.Builder(mediaInfo).build()
    val ok =
      runQueueOperation("extendQueue forward $mediaId") { c -> c.queueAppendItem(queueItem, null) }
    if (ok) markOccurrenceMirrored(mediaId)
    return if (ok) 1 else 0
  }

  private suspend fun extendQueueBackward(client: RemoteMediaClient, localPlayerIndex: Int): Int {
    if (localPlayerIndex <= 0) return 0
    val firstCastItemId = client.mediaStatus?.queueItems?.firstOrNull()?.itemId ?: 0
    if (firstCastItemId == 0) return 0

    val toInsert = mutableListOf<Pair<MediaQueueItem, String>>()
    var prevLocalIndex = localPlayerIndex - 1
    while (toInsert.size < 2 && prevLocalIndex >= 0) {
      val prevItem = musicService.player.getMediaItemAt(prevLocalIndex)
      val prevMediaId = prevItem.mediaId
      if (mirroredOccurrences(prevMediaId) < localOccurrencesUpTo(prevMediaId, prevLocalIndex)) {
        prevItem.metadata?.let { metadata ->
          buildMediaInfo(metadata)?.let { mediaInfo ->
            toInsert.add(MediaQueueItem.Builder(mediaInfo).build() to prevMediaId)
          }
        }
      }
      prevLocalIndex--
    }

    var count = 0
    for ((queueItem, mediaId) in toInsert.asReversed()) {
      val success =
        runQueueOperation("extendQueue backward $mediaId") { ctx ->
          ctx.queueInsertItems(arrayOf(queueItem), firstCastItemId, JSONObject())
        }
      if (success) {
        markOccurrenceMirrored(mediaId)
        count++
      }
    }
    return count
  }

  private suspend fun buildMediaInfo(metadata: AppMediaMetadata): MediaInfo? {
    val streamUrl = musicService.getStreamUrl(metadata.id) ?: return null
    val castMetadata =
      MediaMetadata(MediaMetadata.MEDIA_TYPE_MUSIC_TRACK).apply {
        putString(MediaMetadata.KEY_TITLE, metadata.title)
        putString(MediaMetadata.KEY_ARTIST, metadata.artists.joinToString(", ") { it.name })
        metadata.album?.title?.let { putString(MediaMetadata.KEY_ALBUM_TITLE, it) }
        metadata.thumbnailUrl?.let { thumbUrl ->
          addImage(WebImage(Uri.parse(thumbUrl.resize(1080, 1080))))
        }
      }
    return MediaInfo.Builder(streamUrl)
      .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
      .setContentType("audio/mp4")
      .setMetadata(castMetadata)
      .setCustomData(JSONObject().put("mediaId", metadata.id))
      .build()
  }

  private fun loadMediaWithQueue(metadata: AppMediaMetadata) {
    Timber.d(
      "CastFlow.loadMediaWithQueue: mediaId=${metadata.id}, title=${metadata.title}, isCasting=${_isCasting.value}"
    )
    if (!_isCasting.value || isReloadingQueue) return
    isReloadingQueue = true

    scope.launch {
      var retries = 0
      var success = false
      while (!success && retries <= maxQueueLoadRetries) {
        try {
          if (retries > 0) {
            Timber.d("Retrying Cast queue load (attempt ${retries + 1})")
            delay(1000L * retries)
          }
          val loaded = attemptQueueLoad(metadata)
          if (loaded == null) {
            _castIsBuffering.value = false
            isReloadingQueue = false
            return@launch
          }
          success = loaded
        } catch (e: Exception) {
          retries++
          Timber.e(e, "Failed to load media on Cast (attempt $retries/$maxQueueLoadRetries)")
          if (retries > maxQueueLoadRetries) {
            _castIsBuffering.value = false
            handleCastLoadFailure()
          }
        }
      }

      if (success) {
        _castIsBuffering.value = false
        mediaErrorRetryCount = 0
        delay(1500)
      }
      isReloadingQueue = false
    }
  }

  /** Returns `true` on load success, `null` if current track stream URL could not be resolved. */
  private suspend fun attemptQueueLoad(metadata: AppMediaMetadata): Boolean? {
    currentMediaId = metadata.id
    _castIsBuffering.value = true
    lastCastItemId = -1

    val (queueItems, startIndex) = buildQueueAroundCurrent(metadata) ?: return null
    val player = musicService.player
    val startPosition =
      if (player.currentMediaItem?.mediaId == metadata.id) player.currentPosition else 0L

    Timber.d(
      "Loading Cast queue: ${queueItems.size} items, startIndex=$startIndex, shuffle=${player.shuffleModeEnabled}"
    )

    val loadSucceeded =
      runQueueOperation("loadMediaWithQueue ${metadata.id}") { c ->
        c.queueLoad(
          queueItems.toTypedArray(),
          startIndex,
          MediaStatus.REPEAT_MODE_REPEAT_OFF,
          startPosition,
          JSONObject(),
        )
      }
    if (!loadSucceeded) throw IllegalStateException("queueLoad rejected by receiver")

    mirroredQueueCounts.clear()
    for (item in queueItems) {
      item.media?.customData?.optString("mediaId")?.let(::markOccurrenceMirrored)
    }
    musicService.player.pause()
    Timber.d("Loaded media on Cast: ${metadata.title}")
    return true
  }

  private suspend fun buildQueueAroundCurrent(
    metadata: AppMediaMetadata
  ): Pair<List<MediaQueueItem>, Int>? {
    val player = musicService.player
    val currentIndex = player.currentMediaItemIndex
    val shuffleEnabled = player.shuffleModeEnabled
    val timeline = player.currentTimeline

    val prevItems = mutableListOf<MediaItem>()
    if (!timeline.isEmpty) {
      var prevIdx = currentIndex
      for (i in 0 until 2) {
        prevIdx = timeline.getPreviousWindowIndex(prevIdx, Player.REPEAT_MODE_OFF, shuffleEnabled)
        if (prevIdx == C.INDEX_UNSET) break
        prevItems.add(0, player.getMediaItemAt(prevIdx))
      }
    }

    val queueItems = mutableListOf<MediaQueueItem>()
    for (prevItem in prevItems) {
      prevItem.metadata?.let { prevMeta ->
        buildMediaInfo(prevMeta)?.let { queueItems.add(MediaQueueItem.Builder(it).build()) }
      }
    }

    val startIndex = queueItems.size
    val currentMediaInfo =
      buildMediaInfo(metadata)
        ?: run {
          Timber.e("Failed to get stream URL for Cast")
          return null
        }
    queueItems.add(MediaQueueItem.Builder(currentMediaInfo).build())

    if (!timeline.isEmpty) {
      var nextIdx = currentIndex
      for (i in 0 until 2) {
        nextIdx = timeline.getNextWindowIndex(nextIdx, Player.REPEAT_MODE_OFF, shuffleEnabled)
        if (nextIdx == C.INDEX_UNSET) break
        player.getMediaItemAt(nextIdx).metadata?.let { nextMeta ->
          buildMediaInfo(nextMeta)?.let { queueItems.add(MediaQueueItem.Builder(it).build()) }
        }
      }
    }
    return queueItems to startIndex
  }

  private fun handleCastLoadFailure() {
    Timber.w("Cast load failed after retries, falling back to local playback")
    scope.launch { runCatching { musicService.player.playWhenReady = true } }
    showToast("Cast playback failed, switching to local playback")
  }

  private fun handleMediaError(error: MediaError) {
    Timber.e("Cast media error: reason=${error.reason}")
    if (mediaErrorRetryCount < maxMediaErrorRetries) {
      mediaErrorRetryCount++
      Timber.d("Recoverable Cast error, retrying ($mediaErrorRetryCount/$maxMediaErrorRetries)")
      scope.launch {
        delay(1000L * mediaErrorRetryCount)
        loadCurrentMedia()
      }
    } else {
      Timber.w("Unrecoverable Cast media error, falling back to local playback")
      mediaErrorRetryCount = 0
      handleCastLoadFailure()
    }
  }

  private fun startPositionUpdates() {
    positionUpdateJob?.cancel()
    positionUpdateJob = scope.launch {
      while (isActive && _isCasting.value) {
        remoteMediaClient?.let { _castPosition.value = it.approximateStreamPosition }
        delay(500)
      }
    }
  }

  private fun stopPositionUpdates() {
    positionUpdateJob?.cancel()
    positionUpdateJob = null
  }

  private fun showToast(message: String) {
    runCatching { Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
  }

  fun release() {
    stopPositionUpdates()
    remoteMediaClient?.unregisterCallback(remoteMediaClientCallback)
    sessionManager?.removeSessionManagerListener(sessionManagerListener, CastSession::class.java)
  }

  companion object {
    fun isCastAvailable(context: Context): Boolean =
      try {
        CastContext.getSharedInstance(context)
        true
      } catch (e: Exception) {
        Timber.d("Cast not available: ${e.message}")
        false
      }
  }
}
