package vex.sonance.app.listentogether

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber
import vex.sonance.app.constants.ListenTogetherSmartResyncKey
import vex.sonance.app.constants.ListenTogetherSyncVolumeKey
import vex.sonance.app.extensions.currentMetadata
import vex.sonance.app.extensions.metadata
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.models.MediaMetadata.Album
import vex.sonance.app.models.MediaMetadata.Artist
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.app.utils.dataStore
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.WatchEndpoint

/**
 * Coordinates local Media3 playback with the remote Listen Together session, handling host
 * broadcast events, guest playback/queue synchronization, buffering barriers, and volume sync.
 */
@Singleton
class ListenTogetherManager
@Inject
constructor(
  private val client: ListenTogetherClient,
  @ApplicationContext private val context: Context,
) {
  companion object {
    private const val TAG = "ListenTogetherManager"
    private const val SYNC_DEBOUNCE_THRESHOLD_MS = 1000L
    private const val POSITION_TOLERANCE_MS = 2000L
    private const val PLAYBACK_POSITION_TOLERANCE_MS = 3000L
    private const val DEFAULT_DURATION_MS = 180000L
    private const val HOST_HEARTBEAT_INTERVAL_MS = 10000L
    private const val READY_POLL_INTERVAL_MS = 50L
    private const val BYPASS_READY_MAX_ATTEMPTS = 100
    private const val TRACK_READY_MAX_ATTEMPTS = 40
  }

  private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

  private var playerConnection: PlayerConnection? = null
  private var eventCollectorJob: Job? = null
  private var queueObserverJob: Job? = null
  private var volumeObserverJob: Job? = null
  private var heartbeatJob: Job? = null
  private var playerListenerRegistered = false

  private val syncHostVolumeEnabled = MutableStateFlow(true)
  private val smartResyncEnabled = MutableStateFlow(true)
  private var lastSyncedVolume: Float? = null
  private var previousMuteState: Boolean? = null

  private var lastRole: RoomRole = RoomRole.NONE

  @Volatile private var isSyncing = false

  private var lastSyncedIsPlaying: Boolean? = null
  private var lastSyncedTrackId: String? = null
  private var lastSyncActionTime: Long = 0L

  private var bufferingTrackId: String? = null
  private var activeSyncJob: Job? = null
  private var currentTrackGeneration: Int = 0
  private var pendingSyncState: SyncStatePayload? = null
  private var bufferCompleteReceivedForTrack: String? = null

  val connectionState = client.connectionState
  val roomState = client.roomState
  val role = client.role
  val userId = client.userId
  val pendingJoinRequests = client.pendingJoinRequests
  val bufferingUsers = client.bufferingUsers
  val logs = client.logs
  val events = client.events
  val blockedUsernames = client.blockedUsernames
  val pendingSuggestions = client.pendingSuggestions
  val rtt = client.rtt

  val isInRoom: Boolean
    get() = client.isInRoom

  val isHost: Boolean
    get() = client.isHost

  val hasPersistedSession: Boolean
    get() = client.hasPersistedSession

  val allowParticipantControl: Boolean
    get() = roomState.value?.allowParticipantControl == true

  val canControlMusic: Boolean
    get() = !isInRoom || isHost || allowParticipantControl

  val isGuestPlaybackRestricted: Boolean
    get() = isInRoom && !canControlMusic

  val guestPlaybackRestricted =
    combine(client.roomState, client.role) { state, role ->
        role == RoomRole.GUEST && state?.allowParticipantControl != true
      }
      .stateIn(scope, SharingStarted.WhileSubscribed(5000), false)

  private val _chatMessages = MutableStateFlow<List<ChatMessagePayload>>(emptyList())
  val chatMessages = _chatMessages

  private val playerListener =
    object : Player.Listener {
      override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        try {
          if (isSyncing || !canControlMusic || !isInRoom) return
          val player = playerConnection?.player ?: return
          Timber.tag(TAG).d("Play state changed: $playWhenReady (reason: $reason)")

          val currentTrackId = player.currentMediaItem?.mediaId
          if (currentTrackId != null && currentTrackId != lastSyncedTrackId) {
            syncNewTrackFromPlayer(player, currentTrackId, playWhenReady)
            return
          }

          sendPlayState(playWhenReady, player.currentPosition)
        } catch (e: Exception) {
          Timber.tag(TAG).e(e, "Error in onPlayWhenReadyChanged")
        }
      }

      override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        try {
          if (isSyncing || !canControlMusic || !isInRoom || mediaItem == null) return
          val player = playerConnection?.player ?: return

          val trackId = mediaItem.mediaId
          if (trackId == lastSyncedTrackId) return

          lastSyncedTrackId = trackId
          lastSyncedIsPlaying = false

          player.currentMetadata?.let { metadata ->
            Timber.tag(TAG).d("Host sending track change: ${metadata.title}")
            sendTrackChange(metadata)
            if (player.playWhenReady) {
              Timber.tag(TAG).d("Host is playing during track change, sending PLAY")
              broadcastPlayAt(player.currentPosition)
            }
          }
        } catch (e: Exception) {
          Timber.tag(TAG).e(e, "Error in onMediaItemTransition")
        }
      }

      override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
      ) {
        try {
          if (isSyncing || !canControlMusic || !isInRoom) return
          if (reason == Player.DISCONTINUITY_REASON_SEEK) {
            Timber.tag(TAG).d("Host sending SEEK to ${newPosition.positionMs}")
            sendPlaybackActionWithSync {
              client.sendPlaybackAction(PlaybackActions.SEEK, position = newPosition.positionMs)
            }
          }
        } catch (e: Exception) {
          Timber.tag(TAG).e(e, "Error in onPositionDiscontinuity")
        }
      }
    }

  init {
    initialize()
    observePreferences()
  }

  fun setPlayerConnection(connection: PlayerConnection?) {
    Timber.tag(TAG).d("setPlayerConnection: ${connection != null}, isInRoom: $isInRoom")

    try {
      detachConnectionCallbacks(playerConnection)
      playerConnection = connection
      refreshSyncCapabilities()
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in setPlayerConnection")
    }
  }

  fun initialize() {
    Timber.tag(TAG).d("Initializing ListenTogetherManager")
    eventCollectorJob?.cancel()
    eventCollectorJob = scope.launch {
      client.events.collect { event ->
        try {
          Timber.tag(TAG).d("Received event: $event")
          handleEvent(event)
        } catch (e: Exception) {
          Timber.tag(TAG).e(e, "Error handling event: $event")
        }
      }
    }

    scope.launch {
      role.collect { newRole ->
        try {
          lastRole = newRole
          refreshSyncCapabilities()
        } catch (e: Exception) {
          Timber.tag(TAG).e(e, "Error in role change handler")
        }
      }
    }

    scope.launch {
      roomState
        .map { it?.allowParticipantControl ?: false }
        .distinctUntilChanged()
        .collect { refreshSyncCapabilities() }
    }
  }

  fun connect() {
    Timber.tag(TAG).d("Connecting to server")
    client.connect()
  }

  fun disconnect() {
    Timber.tag(TAG).d("Disconnecting from server")
    cleanup()
    client.disconnect()
  }

  fun createRoom(username: String) {
    Timber.tag(TAG).d("Creating room with username: $username")
    client.createRoom(username)
  }

  fun joinRoom(roomCode: String, username: String) {
    Timber.tag(TAG).d("Joining room $roomCode as $username")
    client.joinRoom(roomCode, username)
  }

  fun leaveRoom() {
    Timber.tag(TAG).d("Leaving room")
    cleanup()
    client.leaveRoom()
  }

  fun approveJoin(userId: String) = client.approveJoin(userId)

  fun rejectJoin(userId: String, reason: String? = null) = client.rejectJoin(userId, reason)

  fun kickUser(userId: String, reason: String? = null) = client.kickUser(userId, reason)

  fun blockUser(username: String) = client.blockUser(username)

  fun unblockUser(username: String) = client.unblockUser(username)

  fun getBlockedUsernames(): Set<String> = blockedUsernames.value

  fun transferHost(newHostId: String) = client.transferHost(newHostId)

  fun updateRoomSettings(allowParticipantControl: Boolean) {
    client.updateRoomSettings(allowParticipantControl)
    refreshSyncCapabilities()
  }

  fun sendTrackChange(metadata: MediaMetadata) {
    if (!canControlMusic || isSyncing) return
    sendTrackChangeInternal(metadata)
  }

  fun requestSync() {
    if (!isGuestPlaybackRestricted) {
      Timber.tag(TAG)
        .d("requestSync: not applicable (isGuestPlaybackRestricted=$isGuestPlaybackRestricted)")
      return
    }
    Timber.tag(TAG).d("Requesting sync from server")
    client.requestSync()
  }

  fun clearLogs() = client.clearLogs()

  fun suggestTrack(track: TrackInfo) = client.suggestTrack(track)

  fun approveSuggestion(suggestionId: String) {
    if (!isHost) return
    client.approveSuggestion(suggestionId)
  }

  fun rejectSuggestion(suggestionId: String, reason: String? = null) =
    client.rejectSuggestion(suggestionId, reason)

  fun forceReconnect() {
    Timber.tag(TAG).d("Forcing reconnection")
    client.forceReconnect()
  }

  fun getPersistedRoomCode(): String? = client.getPersistedRoomCode()

  fun getSessionAge(): Long = client.getSessionAge()

  fun sendChatMessage(message: String, replyTo: RepliedMessage? = null) {
    if (message.isBlank()) return
    client.sendChatMessage(message, replyTo)
  }

  private fun syncNewTrackFromPlayer(
    player: Player,
    currentTrackId: String,
    playWhenReady: Boolean,
  ) {
    Timber.tag(TAG).d("[SYNC] Sending track change before play state: track = $currentTrackId")
    player.currentMetadata?.let { metadata ->
      sendTrackChangeInternal(metadata)
      lastSyncedTrackId = currentTrackId
      lastSyncedIsPlaying = false
    }

    if (playWhenReady) {
      Timber.tag(TAG).d("[SYNC] Host is playing, sending PLAY after track change")
      broadcastPlayAt(player.currentPosition)
    }
  }

  private fun sendPlayState(playWhenReady: Boolean, position: Long) {
    try {
      if (playWhenReady) {
        Timber.tag(TAG).d("Sending PLAY at position $position")
        broadcastPlayAt(position)
      } else if (lastSyncedIsPlaying == true) {
        Timber.tag(TAG).d("Host sending PAUSE at position $position")
        sendPlaybackActionWithSync {
          client.sendPlaybackAction(PlaybackActions.PAUSE, position = position)
        }
        lastSyncedIsPlaying = false
      }
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in sendPlayState")
    }
  }

  private fun broadcastPlayAt(position: Long) {
    lastSyncedIsPlaying = true
    sendPlaybackActionWithSync {
      client.sendPlaybackAction(PlaybackActions.PLAY, position = position)
    }
  }

  private fun detachConnectionCallbacks(oldConnection: PlayerConnection?) {
    if (playerListenerRegistered && oldConnection != null) {
      try {
        oldConnection.player.removeListener(playerListener)
      } catch (e: Exception) {
        Timber.tag(TAG).e(e, "Error removing old player listener")
      }
      playerListenerRegistered = false
    }
    oldConnection?.shouldBlockPlaybackChanges = null
    oldConnection?.onSkipPrevious = null
    oldConnection?.onSkipNext = null
    oldConnection?.onRestartSong = null
  }

  private fun sendPlaybackActionWithSync(action: () -> Unit) {
    if (!canControlMusic) return
    isSyncing = true
    action()
    scope.launch {
      delay(300)
      isSyncing = false
    }
  }

  private fun refreshSyncCapabilities() {
    val connection = playerConnection ?: return
    bindPlayerNavigationCallbacks(connection)

    if (isInRoom && canControlMusic) {
      attachPlayerListener(connection.player, "room sync")
      startQueueSyncObservation()
      if (isHost) {
        startHeartbeat()
        startVolumeSyncObservation()
      } else if (allowParticipantControl) {
        stopHeartbeat()
        stopVolumeSyncObservation()
      }
    } else {
      if (!isHost) {
        detachPlayerListener(connection.player)
        stopQueueSyncObservation()
      }
      if (!canControlMusic) {
        stopHeartbeat()
        stopVolumeSyncObservation()
      }
    }
    updateGuestMuteState()
  }

  private fun bindPlayerNavigationCallbacks(connection: PlayerConnection) {
    connection.shouldBlockPlaybackChanges = { isGuestPlaybackRestricted }
    connection.onSkipPrevious = {
      dispatchControlAction("onSkipPrevious") {
        Timber.tag(TAG).d("Skip Previous triggered")
        client.sendPlaybackAction(PlaybackActions.SKIP_PREV)
      }
    }
    connection.onSkipNext = {
      dispatchControlAction("onSkipNext") {
        Timber.tag(TAG).d("Skip Next triggered")
        client.sendPlaybackAction(PlaybackActions.SKIP_NEXT)
      }
    }
    connection.onRestartSong = {
      dispatchControlAction("onRestartSong") {
        Timber.tag(TAG).d("Restart Song triggered (sending 1ms as 0ms workaround)")
        client.sendPlaybackAction(PlaybackActions.SEEK, position = 1L)
      }
    }
  }

  private inline fun dispatchControlAction(label: String, crossinline send: () -> Unit) {
    try {
      if (canControlMusic && !isSyncing) {
        sendPlaybackActionWithSync { send() }
      }
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error in $label")
    }
  }

  private fun attachPlayerListener(player: Player, reason: String) {
    if (playerListenerRegistered) return
    try {
      player.addListener(playerListener)
      playerListenerRegistered = true
      Timber.tag(TAG).d("Added player listener ($reason)")
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Failed to add player listener ($reason)")
      playerListenerRegistered = false
    }
  }

  private fun detachPlayerListener(player: Player) {
    if (!playerListenerRegistered) return
    try {
      player.removeListener(playerListener)
      playerListenerRegistered = false
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Failed to remove player listener")
    }
  }

  private fun observePreferences() {
    observeBooleanPreference(ListenTogetherSyncVolumeKey, syncHostVolumeEnabled)
    observeBooleanPreference(ListenTogetherSmartResyncKey, smartResyncEnabled)
  }

  private fun observeBooleanPreference(
    key: Preferences.Key<Boolean>,
    target: MutableStateFlow<Boolean>,
  ) {
    scope.launch {
      context.dataStore.data
        .map { prefs -> runCatching { prefs[key] }.getOrNull() ?: true }
        .distinctUntilChanged()
        .collect { enabled -> target.value = enabled }
    }
  }

  private fun handleEvent(event: ListenTogetherEvent) {
    when (event) {
      is ListenTogetherEvent.Connected ->
        Timber.tag(TAG).d("Connected to server with userId: ${event.userId}")
      is ListenTogetherEvent.RoomCreated -> onRoomCreated(event)
      is ListenTogetherEvent.JoinApproved -> onJoinApproved(event)
      is ListenTogetherEvent.PlaybackSync -> {
        Timber.tag(TAG).d("PlaybackSync received: ${event.action.action}")
        if (!isSyncing) handlePlaybackSync(event.action)
      }
      is ListenTogetherEvent.UserJoined -> onUserJoined(event)
      is ListenTogetherEvent.BufferWait ->
        Timber.tag(TAG).d("BufferWait: waiting for ${event.waitingFor.size} users")
      is ListenTogetherEvent.BufferComplete -> {
        Timber.tag(TAG).d("BufferComplete for track: ${event.trackId}")
        if (!isHost && bufferingTrackId == event.trackId) {
          bufferCompleteReceivedForTrack = event.trackId
          applyPendingSyncIfReady()
        }
      }
      is ListenTogetherEvent.SyncStateReceived -> {
        Timber.tag(TAG)
          .d(
            "SyncStateReceived: playing=${event.state.isPlaying}, pos=${event.state.position}, track=${event.state.currentTrack?.id}"
          )
        if (isGuestPlaybackRestricted) handleSyncState(event.state)
      }
      is ListenTogetherEvent.Kicked -> {
        Timber.tag(TAG).d("Kicked from room: ${event.reason}")
        cleanup()
      }
      is ListenTogetherEvent.Disconnected -> Timber.tag(TAG).d("Disconnected from server")
      is ListenTogetherEvent.Reconnecting ->
        Timber.tag(TAG).d("Reconnecting: attempt ${event.attempt}/${event.maxAttempts}")
      is ListenTogetherEvent.Reconnected -> onReconnected(event)
      is ListenTogetherEvent.UserReconnected ->
        Timber.tag(TAG).d("User reconnected: ${event.username}")
      is ListenTogetherEvent.UserDisconnected ->
        Timber.tag(TAG).d("User temporarily disconnected: ${event.username}")
      is ListenTogetherEvent.HostChanged -> onHostChanged(event)
      is ListenTogetherEvent.JoinRequestReceived ->
        Timber.tag(TAG).d("Join request received from ${event.username}")
      is ListenTogetherEvent.LocalSuggestionApproved -> onLocalSuggestionApproved(event)
      is ListenTogetherEvent.ConnectionError -> {
        Timber.tag(TAG).e("Connection error: ${event.error}")
        cleanup()
      }
      is ListenTogetherEvent.ChatMessageReceived -> {
        Timber.tag(TAG).d("Chat message received from ${event.payload.username}")
        _chatMessages.value = _chatMessages.value + event.payload
      }
      is ListenTogetherEvent.RoomSettingsChanged -> {
        Timber.tag(TAG)
          .d("Room settings changed: allowParticipantControl=${event.allowParticipantControl}")
        refreshSyncCapabilities()
      }
      else -> Unit
    }
  }

  private fun onRoomCreated(event: ListenTogetherEvent.RoomCreated) {
    Timber.tag(TAG).d("Room created: ${event.roomCode}")
    try {
      val player = playerConnection?.player
      if (player != null) {
        attachPlayerListener(player, "as host")
      }
      lastSyncedIsPlaying = player?.playWhenReady
      lastSyncedTrackId = player?.currentMediaItem?.mediaId

      player?.currentMetadata?.let { metadata ->
        Timber.tag(TAG).d("Room created with existing track: ${metadata.title}")
        sendTrackChangeInternal(metadata)
        if (player.playWhenReady) {
          val position = player.currentPosition
          Timber.tag(TAG).d("Host already playing on room create, sending PLAY at $position")
          broadcastPlayAt(position)
        }
      }
      startQueueSyncObservation()
      startHeartbeat()
      startVolumeSyncObservation()
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error handling RoomCreated event")
    }
  }

  private fun onJoinApproved(event: ListenTogetherEvent.JoinApproved) {
    Timber.tag(TAG).d("Join approved for room: ${event.roomCode}")
    saveMuteStateOnJoin()
    applyPlaybackState(
      currentTrack = event.state.currentTrack,
      isPlaying = event.state.isPlaying,
      position = event.state.position,
      queue = event.state.queue,
    )
    applyHostVolumeIfNeeded(event.state.volume)
    updateGuestMuteState()
  }

  private fun onUserJoined(event: ListenTogetherEvent.UserJoined) {
    Timber.tag(TAG).d("[SYNC] User joined: ${event.username}")
    if (!isHost) return
    try {
      val player = playerConnection?.player ?: return
      player.currentMetadata?.let { metadata ->
        Timber.tag(TAG).d("[SYNC] Sending current track to newly joined user: ${metadata.title}")
        sendTrackChangeInternal(metadata)
        if (player.playWhenReady) {
          val pos = player.currentPosition
          Timber.tag(TAG).d("[SYNC] Host playing, sending PLAY at $pos for new joiner")
          client.sendPlaybackAction(PlaybackActions.PLAY, position = pos)
        }
      }
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error handling UserJoined event")
    }
  }

  private fun onReconnected(event: ListenTogetherEvent.Reconnected) {
    Timber.tag(TAG).d("Reconnected to room: ${event.roomCode}, isHost: ${event.isHost}")
    try {
      val player = playerConnection?.player
      if (player != null) {
        attachPlayerListener(player, "after reconnect")
      }

      if (event.isHost) {
        syncHostAfterReconnect(player, event.state)
      } else {
        syncGuestAfterReconnect(event.state)
      }
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error handling Reconnected event")
    }
  }

  private fun syncHostAfterReconnect(player: Player?, state: RoomState) {
    lastSyncedIsPlaying = player?.playWhenReady
    lastSyncedTrackId = player?.currentMediaItem?.mediaId

    val currentMetadata = player?.currentMetadata ?: return
    val serverTrackId = state.currentTrack?.id
    if (serverTrackId != currentMetadata.id) {
      Timber.tag(TAG)
        .d(
          "Reconnected as host, server track ($serverTrackId) differs from local (${currentMetadata.id}), syncing"
        )
      sendTrackChangeInternal(currentMetadata)
    } else {
      Timber.tag(TAG).d("Reconnected as host, server already has current track $serverTrackId")
    }

    scope.launch {
      delay(500)
      try {
        val currentPlayer = playerConnection?.player
        if (currentPlayer?.playWhenReady == true) {
          val pos = currentPlayer.currentPosition
          Timber.tag(TAG).d("Reconnected host is playing, sending PLAY at $pos")
          client.sendPlaybackAction(PlaybackActions.PLAY, position = pos)
        }
      } catch (e: Exception) {
        Timber.tag(TAG).e(e, "Error sending play state after reconnect")
      }
    }
  }

  private fun syncGuestAfterReconnect(state: RoomState) {
    Timber.tag(TAG).d("Reconnected as guest, syncing to host's current state")
    applyPlaybackState(
      currentTrack = state.currentTrack,
      isPlaying = state.isPlaying,
      position = state.position,
      queue = state.queue,
      bypassBuffer = true,
    )
    applyHostVolumeIfNeeded(state.volume)

    scope.launch {
      delay(1000)
      if (isGuestPlaybackRestricted && smartResyncEnabled.value) {
        Timber.tag(TAG).d("Requesting fresh sync after reconnect (Smart Resync)")
        requestSync()
      }
    }
  }

  private fun onHostChanged(event: ListenTogetherEvent.HostChanged) {
    Timber.tag(TAG).d("Host changed: new host is ${event.newHostName} (${event.newHostId})")
    refreshSyncCapabilities()

    if (event.newHostId != userId.value) return
    val player = playerConnection?.player ?: return
    val metadata = player.currentMetadata ?: return

    Timber.tag(TAG).d("New host sending current track: ${metadata.title}")
    sendTrackChangeInternal(metadata)
    if (player.playWhenReady) {
      val position = player.currentPosition
      Timber.tag(TAG).d("New host is playing, sending PLAY at $position")
      broadcastPlayAt(position)
    }
  }

  private fun onLocalSuggestionApproved(event: ListenTogetherEvent.LocalSuggestionApproved) {
    try {
      val mediaMetadata = event.payload.trackInfo.toMediaMetadata()
      playerConnection?.playNext(mediaMetadata.toMediaItem())
      Timber.tag(TAG).d("Approved suggestion added to queue: ${mediaMetadata.title}")
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error adding approved suggestion to queue")
    }
  }

  private fun cleanup() {
    if (lastRole == RoomRole.GUEST) {
      restoreGuestMuteState()
    }
    playerConnection?.player?.let(::detachPlayerListener)
    stopQueueSyncObservation()
    stopHeartbeat()
    stopVolumeSyncObservation()

    lastSyncedIsPlaying = null
    lastSyncedTrackId = null
    bufferingTrackId = null
    isSyncing = false
    bufferCompleteReceivedForTrack = null
    lastRole = RoomRole.NONE
    lastSyncActionTime = 0L
    ++currentTrackGeneration
    _chatMessages.value = emptyList()
  }

  private fun updateGuestMuteState() {
    playerConnection ?: return
    restoreGuestMuteState()
  }

  private fun saveMuteStateOnJoin() {
    val connection = playerConnection ?: return
    if (previousMuteState == null) {
      previousMuteState = connection.isMuted.value
      Timber.tag(TAG).d("Saved mute state on join: $previousMuteState")
    }
  }

  private fun restoreGuestMuteState() {
    val connection = playerConnection ?: return
    val savedState = previousMuteState
    if (savedState != null) {
      Timber.tag(TAG)
        .d(
          "Restoring mute state on leave: was muted=$savedState, currently muted=${connection.isMuted.value}"
        )
      connection.setMuted(savedState)
    } else if (connection.isMuted.value) {
      Timber.tag(TAG).d("No saved mute state on leave, unmuting player as fallback")
      connection.setMuted(false)
    }
    previousMuteState = null
  }

  private fun applyHostVolumeIfNeeded(volume: Float?) {
    if (!syncHostVolumeEnabled.value || isHost || !isInRoom) return
    val connection = playerConnection ?: return
    val target = volume?.coerceIn(0f, 1f) ?: return
    connection.service.playerVolume.value = target
  }

  private fun applyPendingSyncIfReady() {
    val pending = pendingSyncState ?: return
    val pendingTrackId = pending.currentTrack?.id ?: bufferingTrackId ?: return
    if (bufferCompleteReceivedForTrack != pendingTrackId) return

    val connection = playerConnection ?: return
    val player = connection.player

    Timber.tag(TAG)
      .d(
        "Applying pending sync: track=$pendingTrackId, pos=${pending.position}, play=${pending.isPlaying}"
      )
    isSyncing = true

    val targetPos = pending.position
    val posDiff = abs(player.currentPosition - targetPos)
    val willPlay = pending.isPlaying
    val tolerance =
      if (willPlay && player.playWhenReady) PLAYBACK_POSITION_TOLERANCE_MS
      else POSITION_TOLERANCE_MS

    if (posDiff > tolerance) {
      Timber.tag(TAG)
        .d(
          "Applying pending sync: seeking ${player.currentPosition} -> $targetPos (diff ${posDiff}ms > ${tolerance}ms)"
        )
      connection.seekTo(targetPos)
    } else {
      Timber.tag(TAG).d("Applying pending sync: skipping seek (diff ${posDiff}ms < ${tolerance}ms)")
    }

    if (willPlay && !player.playWhenReady) {
      Timber.tag(TAG).d("Applying pending sync: starting playback")
      connection.play()
    } else if (!willPlay && player.playWhenReady) {
      Timber.tag(TAG).d("Applying pending sync: pausing playback")
      connection.pause()
    }

    scope.launch {
      delay(200)
      isSyncing = false
    }

    bufferingTrackId = null
    pendingSyncState = null
    bufferCompleteReceivedForTrack = null
  }

  private fun handlePlaybackSync(action: PlaybackActionPayload) {
    val connection = playerConnection
    if (connection == null) {
      Timber.tag(TAG).w("Cannot sync playback - no player connection")
      return
    }
    val player = connection.player
    Timber.tag(TAG).d("Handling playback sync: ${action.action}, position: ${action.position}")
    isSyncing = true

    try {
      when (action.action) {
        PlaybackActions.PLAY -> handleSyncPlay(connection, player, action)
        PlaybackActions.PAUSE -> handleSyncPause(connection, player, action)
        PlaybackActions.SEEK -> handleSyncSeek(connection, player, action)
        PlaybackActions.CHANGE_TRACK -> handleSyncChangeTrack(action)
        PlaybackActions.SKIP_NEXT -> {
          Timber.tag(TAG).d("Guest: SKIP_NEXT")
          connection.seekToNext()
        }
        PlaybackActions.SKIP_PREV -> {
          Timber.tag(TAG).d("Guest: SKIP_PREV")
          connection.seekToPrevious()
        }
        PlaybackActions.QUEUE_ADD -> handleSyncQueueAdd(connection, action)
        PlaybackActions.QUEUE_REMOVE -> handleSyncQueueRemove(player, action.trackId)
        PlaybackActions.QUEUE_CLEAR -> handleSyncQueueClear(player)
        PlaybackActions.SET_VOLUME -> applyHostVolumeIfNeeded(action.volume)
        PlaybackActions.SYNC_QUEUE -> handleSyncQueue(connection, action)
      }
    } finally {
      scope.launch {
        delay(200)
        isSyncing = false
      }
    }
  }

  private fun handleSyncPlay(
    connection: PlayerConnection,
    player: Player,
    action: PlaybackActionPayload,
  ) {
    val basePos = action.position ?: 0L
    val now = System.currentTimeMillis()
    val adjustedPos =
      action.serverTime?.let { serverTime -> basePos + max(0L, now - serverTime) } ?: basePos

    Timber.tag(TAG)
      .d("Guest: PLAY at position $adjustedPos, currently playing=${player.playWhenReady}")

    if (deferIfBuffering(isPlaying = true, position = adjustedPos, now = now)) return

    val posDiff = abs(player.currentPosition - adjustedPos)
    val alreadyPlaying = player.playWhenReady
    if (
      alreadyPlaying &&
        posDiff < POSITION_TOLERANCE_MS &&
        (now - lastSyncActionTime) < SYNC_DEBOUNCE_THRESHOLD_MS
    ) {
      Timber.tag(TAG).d("Guest: PLAY debounced - already playing and in sync (diff ${posDiff}ms)")
      return
    }

    if (alreadyPlaying) {
      if (posDiff > PLAYBACK_POSITION_TOLERANCE_MS) {
        Timber.tag(TAG)
          .d(
            "Guest: PLAY seeking during playback ${player.currentPosition} -> $adjustedPos (diff ${posDiff}ms)"
          )
        connection.seekTo(adjustedPos)
      } else {
        Timber.tag(TAG)
          .d(
            "Guest: PLAY skipping seek - already playing, drift acceptable (${posDiff}ms < ${PLAYBACK_POSITION_TOLERANCE_MS}ms)"
          )
      }
    } else {
      if (posDiff > POSITION_TOLERANCE_MS) {
        Timber.tag(TAG)
          .d(
            "Guest: PLAY seeking while paused ${player.currentPosition} -> $adjustedPos (diff ${posDiff}ms)"
          )
        connection.seekTo(adjustedPos)
      }
      Timber.tag(TAG).d("Guest: Starting playback")
      connection.play()
    }
    lastSyncActionTime = now
  }

  private fun handleSyncPause(
    connection: PlayerConnection,
    player: Player,
    action: PlaybackActionPayload,
  ) {
    val pos = action.position ?: 0L
    val now = System.currentTimeMillis()
    Timber.tag(TAG).d("Guest: PAUSE at position $pos, currently playing=${player.playWhenReady}")

    if (deferIfBuffering(isPlaying = false, position = pos, now = now)) return

    val posDiff = abs(player.currentPosition - pos)
    val alreadyPaused = !player.playWhenReady
    if (
      alreadyPaused &&
        posDiff < POSITION_TOLERANCE_MS &&
        (now - lastSyncActionTime) < SYNC_DEBOUNCE_THRESHOLD_MS
    ) {
      Timber.tag(TAG).d("Guest: PAUSE debounced - already paused and in sync (diff ${posDiff}ms)")
      return
    }

    if (player.playWhenReady) {
      Timber.tag(TAG).d("Guest: Pausing playback")
      connection.pause()
    }

    if (posDiff > POSITION_TOLERANCE_MS) {
      Timber.tag(TAG)
        .d("Guest: PAUSE seeking ${player.currentPosition} -> $pos (diff ${posDiff}ms)")
      connection.seekTo(pos)
    } else {
      Timber.tag(TAG)
        .d("Guest: PAUSE skipping seek (diff ${posDiff}ms < ${POSITION_TOLERANCE_MS}ms)")
    }
    lastSyncActionTime = now
  }

  private fun deferIfBuffering(isPlaying: Boolean, position: Long, now: Long): Boolean {
    if (bufferingTrackId == null) return false
    pendingSyncState =
      (pendingSyncState
          ?: SyncStatePayload(
            currentTrack = roomState.value?.currentTrack,
            isPlaying = isPlaying,
            position = position,
            lastUpdate = now,
          ))
        .copy(isPlaying = isPlaying, position = position, lastUpdate = now)
    applyPendingSyncIfReady()
    return true
  }

  private fun handleSyncSeek(
    connection: PlayerConnection,
    player: Player,
    action: PlaybackActionPayload,
  ) {
    val pos = action.position ?: 0L
    val now = System.currentTimeMillis()
    if (now - lastSyncActionTime < SYNC_DEBOUNCE_THRESHOLD_MS) {
      Timber.tag(TAG)
        .d("Guest: SEEK debounced (only ${now - lastSyncActionTime}ms since last sync)")
      return
    }

    if (abs(player.currentPosition - pos) > POSITION_TOLERANCE_MS) {
      Timber.tag(TAG)
        .d("Guest: SEEK to $pos from ${player.currentPosition} (diff > ${POSITION_TOLERANCE_MS}ms)")
      connection.seekTo(pos)
      lastSyncActionTime = now
    } else {
      Timber.tag(TAG).d("Guest: SEEK ignored (position diff < ${POSITION_TOLERANCE_MS}ms)")
    }
  }

  private fun handleSyncChangeTrack(action: PlaybackActionPayload) {
    val track = action.trackInfo ?: return
    Timber.tag(TAG).d("Guest: CHANGE_TRACK to ${track.title}, queue size=${action.queue?.size}")
    lastSyncActionTime = 0L

    val queue = action.queue
    if (!queue.isNullOrEmpty()) {
      applyPlaybackState(
        currentTrack = track,
        isPlaying = false,
        position = 0,
        queue = queue,
        queueTitle = action.queueTitle,
      )
    } else {
      bufferingTrackId = track.id
      syncToTrack(track, shouldPlay = false, position = 0)
    }
  }

  private fun handleSyncQueueAdd(connection: PlayerConnection, action: PlaybackActionPayload) {
    val track = action.trackInfo
    if (track == null) {
      Timber.tag(TAG).w("QUEUE_ADD missing trackInfo")
      return
    }
    Timber.tag(TAG).d("Guest: QUEUE_ADD ${track.title}, insertNext=${action.insertNext == true}")
    scope.launch(Dispatchers.IO) {
      YouTube.queue(listOf(track.id))
        .onSuccess { list ->
          val mediaItem =
            list
              .firstOrNull()
              ?.toMediaMetadata()
              ?.copy(suggestedBy = track.suggestedBy)
              ?.toMediaItem()
          if (mediaItem == null) {
            Timber.tag(TAG).w("QUEUE_ADD failed to resolve media item for ${track.id}")
            return@onSuccess
          }
          launch(Dispatchers.Main) {
            connection.allowInternalSync = true
            if (action.insertNext == true) {
              connection.playNext(mediaItem)
            } else {
              connection.addToQueue(mediaItem)
            }
            connection.allowInternalSync = false
          }
        }
        .onFailure { Timber.tag(TAG).e(it, "QUEUE_ADD metadata fetch failed") }
    }
  }

  private fun handleSyncQueueRemove(player: Player, removeId: String?) {
    if (removeId.isNullOrEmpty()) {
      Timber.tag(TAG).w("QUEUE_REMOVE missing trackId")
      return
    }
    val startIndex = player.currentMediaItemIndex + 1
    val removeIndex =
      (startIndex until player.mediaItemCount).firstOrNull { i ->
        player.getMediaItemAt(i).mediaId == removeId
      } ?: -1
    if (removeIndex >= 0) {
      Timber.tag(TAG).d("Guest: QUEUE_REMOVE index=$removeIndex id=$removeId")
      player.removeMediaItem(removeIndex)
    } else {
      Timber.tag(TAG).w("QUEUE_REMOVE id not found in queue: $removeId")
    }
  }

  private fun handleSyncQueueClear(player: Player) {
    val currentIndex = player.currentMediaItemIndex
    val count = player.mediaItemCount
    val itemsAfter = count - (currentIndex + 1)
    if (itemsAfter > 0) {
      Timber.tag(TAG).d("Guest: QUEUE_CLEAR removing $itemsAfter items after current")
      player.removeMediaItems(currentIndex + 1, itemsAfter)
    }
  }

  private fun handleSyncQueue(connection: PlayerConnection, action: PlaybackActionPayload) {
    val queue = action.queue ?: return
    Timber.tag(TAG).d("Guest: SYNC_QUEUE size=${queue.size}")
    activeSyncJob?.cancel()

    scope.launch(Dispatchers.Main) {
      if (playerConnection !== connection) return@launch
      val player = connection.player
      val mediaItems = queue.map { it.toMediaMetadata().toMediaItem() }
      val currentId = player.currentMediaItem?.mediaId
      val newIndex =
        if (currentId != null) mediaItems.indexOfFirst { it.mediaId == currentId } else -1
      val currentPos = player.currentPosition
      val wasPlaying = player.isPlaying

      connection.allowInternalSync = true
      if (newIndex != -1) {
        player.setMediaItems(mediaItems, newIndex, currentPos)
      } else {
        player.setMediaItems(mediaItems)
      }
      connection.allowInternalSync = false

      if (wasPlaying && !player.isPlaying) {
        connection.play()
      }
      updateServiceQueueTitle(connection, action.queueTitle, "SYNC_QUEUE")
    }
  }

  private fun handleSyncState(state: SyncStatePayload) {
    val now = System.currentTimeMillis()
    val adjustedPos =
      if (state.isPlaying) state.position + max(0L, now - state.lastUpdate) else state.position

    Timber.tag(TAG)
      .d(
        "handleSyncState: playing=${state.isPlaying}, pos=${state.position} -> adj=$adjustedPos, track=${state.currentTrack?.id}"
      )

    applyPlaybackState(
      currentTrack = state.currentTrack,
      isPlaying = state.isPlaying,
      position = adjustedPos,
      queue = state.queue,
      bypassBuffer = true,
    )
    applyHostVolumeIfNeeded(state.volume)
  }

  private fun applyPlaybackState(
    currentTrack: TrackInfo?,
    isPlaying: Boolean,
    position: Long,
    queue: List<TrackInfo>?,
    queueTitle: String? = null,
    bypassBuffer: Boolean = false,
  ) {
    val connection = playerConnection
    if (connection == null) {
      Timber.tag(TAG).w("Cannot apply playback state - no player")
      return
    }
    Timber.tag(TAG)
      .d(
        "Applying playback state: track=${currentTrack?.id}, pos=$position, queue=${queue?.size}, bypassBuffer=$bypassBuffer"
      )

    activeSyncJob?.cancel()

    if (currentTrack == null) {
      applyEmptyTrackState(connection, queue, queueTitle)
      return
    }

    bufferingTrackId = currentTrack.id
    val generation = ++currentTrackGeneration

    scope.launch(Dispatchers.Main) {
      if (currentTrackGeneration != generation) {
        Timber.tag(TAG)
          .d(
            "Skipping stale track generation: $generation vs current $currentTrackGeneration (track ${currentTrack.id})"
          )
        return@launch
      }
      if (playerConnection !== connection) return@launch

      isSyncing = true
      connection.allowInternalSync = true

      try {
        if (currentTrackGeneration != generation) {
          Timber.tag(TAG)
            .d(
              "Stale generation detected before setMediaItems: $generation vs $currentTrackGeneration"
            )
          return@launch
        }

        loadQueueIntoPlayer(connection.player, currentTrack, position, queue)
        connection.seekTo(position)
        updateServiceQueueTitle(connection, queueTitle ?: "Listen Together", "applyPlaybackState")

        if (bypassBuffer) {
          applyBypassBufferSync(connection, isPlaying, position)
        } else {
          connection.pause()
          pendingSyncState =
            SyncStatePayload(
              currentTrack = currentTrack,
              isPlaying = isPlaying,
              position = position,
              lastUpdate = System.currentTimeMillis(),
            )
          applyPendingSyncIfReady()
          client.sendBufferReady(currentTrack.id)
        }
      } catch (e: Exception) {
        Timber.tag(TAG).e(e, "Error applying playback state")
      } finally {
        connection.allowInternalSync = false
        delay(200)
        isSyncing = false
      }
    }
  }

  private fun applyEmptyTrackState(
    connection: PlayerConnection,
    queue: List<TrackInfo>?,
    queueTitle: String?,
  ) {
    Timber.tag(TAG).d("No track in state, pausing")
    val generation = ++currentTrackGeneration
    scope.launch(Dispatchers.Main) {
      if (currentTrackGeneration != generation) {
        Timber.tag(TAG)
          .d("Skipping stale track generation: $generation vs current $currentTrackGeneration")
        return@launch
      }
      if (playerConnection !== connection) return@launch

      isSyncing = true
      connection.allowInternalSync = true
      val player = connection.player
      if (!queue.isNullOrEmpty()) {
        player.setMediaItems(queue.map { it.toMediaMetadata().toMediaItem() })
      } else if (queue != null) {
        player.clearMediaItems()
      }
      connection.pause()
      updateServiceQueueTitle(connection, queueTitle, "empty state")
      connection.allowInternalSync = false
      isSyncing = false
    }
  }

  private fun loadQueueIntoPlayer(
    player: Player,
    currentTrack: TrackInfo,
    position: Long,
    queue: List<TrackInfo>?,
  ) {
    if (!queue.isNullOrEmpty()) {
      val mediaItems = queue.map { it.toMediaMetadata().toMediaItem() }
      val startIndex = mediaItems.indexOfFirst { it.mediaId == currentTrack.id }
      if (startIndex == -1) {
        Timber.tag(TAG).w("Current track ${currentTrack.id} not found in queue, defaulting to 0")
        player.setMediaItems(listOf(currentTrack.toMediaMetadata().toMediaItem()), 0, position)
      } else {
        player.setMediaItems(mediaItems, startIndex, position)
      }
    } else {
      Timber.tag(TAG).d("No queue in state, loading single track")
      player.setMediaItems(listOf(currentTrack.toMediaMetadata().toMediaItem()), 0, position)
    }
  }

  private suspend fun applyBypassBufferSync(
    connection: PlayerConnection,
    isPlaying: Boolean,
    position: Long,
  ) {
    Timber.tag(TAG).d("Bypass buffer: immediately applying play=$isPlaying at pos=$position")
    val player = connection.player
    val ready = waitForPlayerReady(player, BYPASS_READY_MAX_ATTEMPTS)
    if (ready) {
      player.seekTo(position)
      if (isPlaying) {
        connection.play()
        Timber.tag(TAG).d("Bypass: PLAY issued")
      } else {
        connection.pause()
        Timber.tag(TAG).d("Bypass: PAUSE issued")
      }
    } else {
      Timber.tag(TAG).w("Player not ready after 5s timeout during bypass sync")
    }

    pendingSyncState = null
    bufferingTrackId = null
    bufferCompleteReceivedForTrack = null
  }

  private fun syncToTrack(track: TrackInfo, shouldPlay: Boolean, position: Long) {
    Timber.tag(TAG).d("syncToTrack: ${track.title}, play: $shouldPlay, pos: $position")
    bufferingTrackId = track.id
    val generation = currentTrackGeneration

    activeSyncJob?.cancel()
    activeSyncJob =
      scope.launch(Dispatchers.IO) {
        try {
          if (currentTrackGeneration != generation) {
            Timber.tag(TAG)
              .d(
                "Skipping stale syncToTrack for ${track.id} (generation $generation vs $currentTrackGeneration)"
              )
            isSyncing = false
            return@launch
          }

          YouTube.queue(listOf(track.id))
            .onSuccess { queue ->
              Timber.tag(TAG).d("Got queue for track ${track.id}")
              launch(Dispatchers.Main) {
                applyResolvedTrackQueue(track, queue, shouldPlay, position, generation)
              }
            }
            .onFailure { e ->
              Timber.tag(TAG).e(e, "Failed to load track ${track.id}")
              playerConnection?.allowInternalSync = false
              isSyncing = false
            }
        } catch (e: Exception) {
          Timber.tag(TAG).e(e, "Error syncing to track")
          playerConnection?.allowInternalSync = false
          isSyncing = false
        }
      }
  }

  private suspend fun applyResolvedTrackQueue(
    track: TrackInfo,
    queue: List<vex.sonance.innertube.models.SongItem>,
    shouldPlay: Boolean,
    position: Long,
    generation: Int,
  ) {
    if (currentTrackGeneration != generation) {
      Timber.tag(TAG)
        .d(
          "Skipping stale track application for ${track.id} (generation $generation vs $currentTrackGeneration)"
        )
      isSyncing = false
      return
    }

    val connection = playerConnection
    if (connection == null || playerConnection !== connection) {
      isSyncing = false
      return
    }

    isSyncing = true
    connection.allowInternalSync = true
    connection.playQueue(
      YouTubeQueue(
        endpoint = WatchEndpoint(videoId = track.id),
        preloadItem = queue.firstOrNull()?.toMediaMetadata(),
      )
    )
    updateServiceQueueTitle(connection, "Listen Together", "syncToTrack")
    connection.allowInternalSync = false

    waitForPlayerReady(connection.player, TRACK_READY_MAX_ATTEMPTS) {
      currentTrackGeneration != generation
    }
    if (currentTrackGeneration != generation) {
      Timber.tag(TAG)
        .d("Generation changed while waiting for player ready - aborting sync for ${track.id}")
      isSyncing = false
      return
    }

    connection.pause()
    pendingSyncState =
      SyncStatePayload(
        currentTrack = track,
        isPlaying = shouldPlay,
        position = position,
        lastUpdate = System.currentTimeMillis(),
      )
    applyPendingSyncIfReady()
    client.sendBufferReady(track.id)
    Timber.tag(TAG)
      .d("Sent buffer ready for ${track.id}, pending sync stored: pos=$position, play=$shouldPlay")

    delay(100)
    isSyncing = false
  }

  private suspend fun waitForPlayerReady(
    player: Player,
    maxAttempts: Int,
    shouldAbort: () -> Boolean = { false },
  ): Boolean {
    var attempts = 0
    while (attempts < maxAttempts) {
      if (shouldAbort()) return false
      try {
        if (player.playbackState == Player.STATE_READY) {
          Timber.tag(TAG).d("Player ready after ${attempts * READY_POLL_INTERVAL_MS}ms")
          return true
        }
      } catch (e: Exception) {
        Timber.tag(TAG).e(e, "Error checking player state")
        return false
      }
      delay(READY_POLL_INTERVAL_MS)
      attempts++
    }
    return false
  }

  private fun updateServiceQueueTitle(
    connection: PlayerConnection,
    title: String?,
    contextLabel: String,
  ) {
    try {
      connection.service.queueTitle = title
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Failed to set queue title during $contextLabel")
    }
  }

  private fun sendTrackChangeInternal(metadata: MediaMetadata) {
    if (!canControlMusic) return
    val trackInfo = metadata.toTrackInfo()
    Timber.tag(TAG).d("Sending track change: ${trackInfo.title}, duration: ${trackInfo.duration}")

    val currentQueue =
      try {
        playerConnection?.queueWindows?.value?.map { it.toTrackInfo() }
      } catch (e: Exception) {
        Timber.tag(TAG).e(e, "Failed to get current queue")
        null
      }
    val currentTitle =
      try {
        playerConnection?.queueTitle?.value
      } catch (e: Exception) {
        Timber.tag(TAG).e(e, "Failed to get current title")
        null
      }

    sendPlaybackActionWithSync {
      client.sendPlaybackAction(
        PlaybackActions.CHANGE_TRACK,
        queueTitle = currentTitle,
        trackInfo = trackInfo,
        queue = currentQueue,
      )
    }
  }

  private fun startQueueSyncObservation() {
    if (queueObserverJob?.isActive == true) return
    Timber.tag(TAG).d("Starting queue sync observation")
    queueObserverJob = scope.launch {
      playerConnection
        ?.queueWindows
        ?.map { windows -> windows.map { it.toTrackInfo() } }
        ?.distinctUntilChanged()
        ?.collectLatest { tracks ->
          if (!canControlMusic || !isInRoom || isSyncing) return@collectLatest
          delay(500)
          Timber.tag(TAG).d("Sending SYNC_QUEUE with ${tracks.size} items")
          val queueTitle =
            try {
              playerConnection?.queueTitle?.value
            } catch (e: Exception) {
              Timber.tag(TAG).e(e, "Failed to get queue title")
              null
            }
          sendPlaybackActionWithSync {
            client.sendPlaybackAction(
              PlaybackActions.SYNC_QUEUE,
              queueTitle = queueTitle,
              queue = tracks,
            )
          }
        }
    }
  }

  private fun stopQueueSyncObservation() {
    queueObserverJob?.cancel()
    queueObserverJob = null
  }

  private fun startVolumeSyncObservation() {
    if (volumeObserverJob?.isActive == true) return
    Timber.tag(TAG).d("Starting volume sync observation")
    volumeObserverJob = scope.launch {
      playerConnection?.service?.playerVolume?.collectLatest { volume ->
        if (!isHost || !isInRoom || !syncHostVolumeEnabled.value) return@collectLatest
        val normalized = volume.coerceIn(0f, 1f)
        val last = lastSyncedVolume
        if (last != null && abs(last - normalized) < 0.01f) return@collectLatest
        lastSyncedVolume = normalized
        client.sendPlaybackAction(PlaybackActions.SET_VOLUME, volume = normalized)
      }
    }
  }

  private fun stopVolumeSyncObservation() {
    volumeObserverJob?.cancel()
    volumeObserverJob = null
    lastSyncedVolume = null
  }

  private fun startHeartbeat() {
    if (heartbeatJob?.isActive == true) return
    heartbeatJob = scope.launch {
      while (heartbeatJob?.isActive == true && isInRoom && isHost) {
        delay(HOST_HEARTBEAT_INTERVAL_MS)
        playerConnection?.player?.let { player ->
          if (player.playWhenReady && player.playbackState == Player.STATE_READY) {
            val pos = player.currentPosition
            Timber.tag(TAG).d("Host heartbeat: sending PLAY at pos $pos")
            client.sendPlaybackAction(PlaybackActions.PLAY, position = pos)
          }
        }
      }
    }
    Timber.tag(TAG).d("Host heartbeat started (10s interval)")
  }

  private fun stopHeartbeat() {
    heartbeatJob?.cancel()
    heartbeatJob = null
    Timber.tag(TAG).d("Host heartbeat stopped")
  }

  private fun MediaMetadata.toTrackInfo(): TrackInfo {
    val durationMs = if (duration > 0) duration.toLong() * 1000 else DEFAULT_DURATION_MS
    return TrackInfo(
      id = id,
      title = title,
      artist = artists.joinToString(", ") { it.name },
      album = album?.title,
      duration = durationMs,
      thumbnail = thumbnailUrl,
      suggestedBy = suggestedBy,
    )
  }

  private fun Timeline.Window.toTrackInfo(): TrackInfo =
    mediaItem.metadata?.toTrackInfo() ?: TrackInfo("unknown", "Unknown", "Unknown", "", 0, "")

  private fun TrackInfo.toMediaMetadata(): MediaMetadata =
    MediaMetadata(
      id = id,
      title = title,
      artists = listOf(Artist(id = "", name = artist)),
      album = album?.let { Album(id = "", title = it) },
      duration = (duration / 1000).toInt(),
      thumbnailUrl = thumbnail,
      suggestedBy = suggestedBy,
    )
}
