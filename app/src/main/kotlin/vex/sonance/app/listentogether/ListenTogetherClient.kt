package vex.sonance.app.listentogether

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.PowerManager
import android.util.Base64
import android.widget.Toast
import androidx.annotation.RequiresPermission
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.getSystemService
import androidx.datastore.preferences.core.edit
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import timber.log.Timber
import vex.sonance.app.R
import vex.sonance.app.constants.ListenTogetherAutoApprovalKey
import vex.sonance.app.constants.ListenTogetherBlockedUsersKey
import vex.sonance.app.constants.ListenTogetherIsHostKey
import vex.sonance.app.constants.ListenTogetherRoomCodeKey
import vex.sonance.app.constants.ListenTogetherServerUrlKey
import vex.sonance.app.constants.ListenTogetherSessionTimestampKey
import vex.sonance.app.constants.ListenTogetherSessionTokenKey
import vex.sonance.app.constants.ListenTogetherUserIdKey
import vex.sonance.app.utils.NetworkConnectivityObserver
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get

enum class ConnectionState {
  DISCONNECTED,
  CONNECTING,
  CONNECTED,
  RECONNECTING,
  ERROR,
}

enum class RoomRole {
  HOST,
  GUEST,
  NONE,
}

data class LogEntry(
  val timestamp: String,
  val level: LogLevel,
  val message: String,
  val details: String? = null,
)

enum class LogLevel {
  INFO,
  WARNING,
  ERROR,
  DEBUG,
}

sealed class PendingAction {
  data class CreateRoom(val username: String) : PendingAction()

  data class JoinRoom(val roomCode: String, val username: String) : PendingAction()
}

sealed class ListenTogetherEvent {
  data class Connected(val userId: String) : ListenTogetherEvent()

  data object Disconnected : ListenTogetherEvent()

  data class ConnectionError(val error: String) : ListenTogetherEvent()

  data class Reconnecting(val attempt: Int, val maxAttempts: Int) : ListenTogetherEvent()

  data class RoomCreated(val roomCode: String, val userId: String) : ListenTogetherEvent()

  data class JoinRequestReceived(val userId: String, val username: String) : ListenTogetherEvent()

  data class JoinApproved(val roomCode: String, val userId: String, val state: RoomState) :
    ListenTogetherEvent()

  data class JoinRejected(val reason: String) : ListenTogetherEvent()

  data class UserJoined(val userId: String, val username: String) : ListenTogetherEvent()

  data class UserLeft(val userId: String, val username: String) : ListenTogetherEvent()

  data class HostChanged(val newHostId: String, val newHostName: String) : ListenTogetherEvent()

  data class Kicked(val reason: String) : ListenTogetherEvent()

  data class Reconnected(
    val roomCode: String,
    val userId: String,
    val state: RoomState,
    val isHost: Boolean,
  ) : ListenTogetherEvent()

  data class UserReconnected(val userId: String, val username: String) : ListenTogetherEvent()

  data class UserDisconnected(val userId: String, val username: String) : ListenTogetherEvent()

  data class PlaybackSync(val action: PlaybackActionPayload) : ListenTogetherEvent()

  data class BufferWait(val trackId: String, val waitingFor: List<String>) : ListenTogetherEvent()

  data class BufferComplete(val trackId: String) : ListenTogetherEvent()

  data class SyncStateReceived(val state: SyncStatePayload) : ListenTogetherEvent()

  data class ServerError(val code: String, val message: String) : ListenTogetherEvent()

  data class ChatMessageReceived(val payload: ChatMessagePayload) : ListenTogetherEvent()

  data class LocalSuggestionApproved(val payload: SuggestionReceivedPayload) : ListenTogetherEvent()

  data class RoomSettingsChanged(val allowParticipantControl: Boolean) : ListenTogetherEvent()
}

/**
 * WebSocket client managing Listen Together room connections, reconnection backoff, session
 * persistence, host approval notifications, and protocol message dispatch.
 */
@Singleton
class ListenTogetherClient @Inject constructor(private val context: Context) {
  companion object {
    private const val TAG = "ListenTogether"
    private val DEFAULT_SERVER_URL = ListenTogetherServers.defaultServerUrl
    private const val MAX_RECONNECT_ATTEMPTS = 15
    private const val INITIAL_RECONNECT_DELAY_MS = 1000L
    private const val MAX_RECONNECT_DELAY_MS = 120000L
    private const val PING_INTERVAL_MS = 25000L
    private const val MAX_LOG_ENTRIES = 500
    private const val SESSION_GRACE_PERIOD_MS = 10 * 60 * 1000L
    private const val WAKE_LOCK_TIMEOUT_MS = 10 * 60 * 1000L
    private const val REPLY_PREFIX = "\u200B[RPLY:"
    private const val REPLY_SUFFIX = "]\u200B"

    private const val NOTIFICATION_CHANNEL_ID = "listen_together_channel"
    const val ACTION_APPROVE_JOIN = "vex.sonance.app.LISTEN_TOGETHER_APPROVE_JOIN"
    const val ACTION_REJECT_JOIN = "vex.sonance.app.LISTEN_TOGETHER_REJECT_JOIN"
    const val ACTION_APPROVE_SUGGESTION = "vex.sonance.app.LISTEN_TOGETHER_APPROVE_SUGGESTION"
    const val ACTION_REJECT_SUGGESTION = "vex.sonance.app.LISTEN_TOGETHER_REJECT_SUGGESTION"
    const val EXTRA_USER_ID = "extra_user_id"
    const val EXTRA_SUGGESTION_ID = "extra_suggestion_id"
    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"

    private val LOG_TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")

    @Volatile private var instance: ListenTogetherClient? = null

    fun getInstance(): ListenTogetherClient? = instance

    fun setInstance(client: ListenTogetherClient) {
      instance = client
    }
  }

  private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

  private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
  val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

  private val _roomState = MutableStateFlow<RoomState?>(null)
  val roomState: StateFlow<RoomState?> = _roomState.asStateFlow()

  private val _role = MutableStateFlow(RoomRole.NONE)
  val role: StateFlow<RoomRole> = _role.asStateFlow()

  private val _userId = MutableStateFlow<String?>(null)
  val userId: StateFlow<String?> = _userId.asStateFlow()

  private val _pendingJoinRequests = MutableStateFlow<List<JoinRequestPayload>>(emptyList())
  val pendingJoinRequests: StateFlow<List<JoinRequestPayload>> = _pendingJoinRequests.asStateFlow()

  private val _bufferingUsers = MutableStateFlow<List<String>>(emptyList())
  val bufferingUsers: StateFlow<List<String>> = _bufferingUsers.asStateFlow()

  private val _pendingSuggestions = MutableStateFlow<List<SuggestionReceivedPayload>>(emptyList())
  val pendingSuggestions: StateFlow<List<SuggestionReceivedPayload>> =
    _pendingSuggestions.asStateFlow()

  private val _blockedUsernames = MutableStateFlow<Set<String>>(emptySet())
  val blockedUsernames: StateFlow<Set<String>> = _blockedUsernames.asStateFlow()

  private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
  val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

  private val _events =
    MutableSharedFlow<ListenTogetherEvent>(
      extraBufferCapacity = 64,
      onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
  val events: SharedFlow<ListenTogetherEvent> = _events.asSharedFlow()

  private val _rtt = MutableStateFlow(0L)
  val rtt: StateFlow<Long> = _rtt.asStateFlow()

  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  private val codec = MessageCodec(MessageFormat.JSON, false)

  @Volatile private var webSocket: WebSocket? = null
  private var pingJob: Job? = null
  private var pingSentTime: Long = 0L
  private var reconnectAttempts = 0

  @Volatile private var sessionToken: String? = null
  @Volatile private var storedUsername: String? = null
  @Volatile private var storedRoomCode: String? = null
  private var wasHost: Boolean = false
  private var sessionStartTime: Long = 0

  @Volatile private var pendingAction: PendingAction? = null

  private var wakeLock: PowerManager.WakeLock? = null
  private val joinRequestNotifications = ConcurrentHashMap<String, Int>()
  private val suggestionNotifications = ConcurrentHashMap<String, Int>()

  private val connectivityObserver: NetworkConnectivityObserver? by lazy {
    try {
      NetworkConnectivityObserver(context)
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Failed to create NetworkConnectivityObserver")
      null
    }
  }

  private var isNetworkAvailable =
    try {
      connectivityObserver?.isCurrentlyConnected() ?: true
    } catch (_: Exception) {
      true
    }

  private val client =
    OkHttpClient.Builder()
      .connectTimeout(30, TimeUnit.SECONDS)
      .readTimeout(60, TimeUnit.SECONDS)
      .writeTimeout(30, TimeUnit.SECONDS)
      .pingInterval(30, TimeUnit.SECONDS)
      .build()

  val isInRoom: Boolean
    get() = _roomState.value != null

  val isHost: Boolean
    get() = _role.value == RoomRole.HOST

  val hasPersistedSession: Boolean
    get() = sessionToken != null && storedRoomCode != null

  init {
    setInstance(this)
    ensureNotificationChannel()

    scope.launch {
      loadPersistedSession()
      observeNetworkChanges()
    }
  }

  fun clearLogs() {
    _logs.value = emptyList()
  }

  fun connect() {
    val state = _connectionState.value
    if (state == ConnectionState.CONNECTED || state == ConnectionState.CONNECTING) {
      log(LogLevel.WARNING, "Already connected or connecting")
      return
    }

    _connectionState.value = ConnectionState.CONNECTING
    val serverUrl = getServerUrl()
    log(LogLevel.INFO, "Connecting to server", serverUrl)

    codec.format = MessageFormat.JSON
    codec.compressionEnabled = false

    val request = Request.Builder().url(serverUrl).build()
    webSocket = client.newWebSocket(request, createWebSocketListener())
  }

  fun disconnect() {
    log(LogLevel.INFO, "Disconnecting from server")
    releaseWakeLock()
    stopPingJob()
    webSocket?.close(1000, "User disconnected")
    webSocket = null
    _connectionState.value = ConnectionState.DISCONNECTED

    resetRoomSessionState(clearPersisted = true)
    reconnectAttempts = 0

    emitEvent(ListenTogetherEvent.Disconnected)
  }

  fun createRoom(username: String) {
    queueOrExecuteRoomAction(username, PendingAction.CreateRoom(username)) {
      sendMessage(MessageTypes.CREATE_ROOM, CreateRoomPayload(username))
    }
  }

  fun joinRoom(roomCode: String, username: String) {
    queueOrExecuteRoomAction(username, PendingAction.JoinRoom(roomCode, username)) {
      sendMessage(MessageTypes.JOIN_ROOM, JoinRoomPayload(roomCode.uppercase(), username))
    }
  }

  fun leaveRoom() {
    sendMessageNoPayload(MessageTypes.LEAVE_ROOM)
    resetRoomSessionState(clearPersisted = true)
    releaseWakeLock()
  }

  fun approveJoin(userId: String) {
    if (!requireHost("approve join")) return
    sendMessage(MessageTypes.APPROVE_JOIN, ApproveJoinPayload(userId))
    cancelTrackedNotification(joinRequestNotifications, userId)
  }

  fun rejectJoin(userId: String, reason: String? = null) {
    if (!requireHost("reject join")) return
    sendMessage(MessageTypes.REJECT_JOIN, RejectJoinPayload(userId, reason))
    _pendingJoinRequests.value = _pendingJoinRequests.value.filter { it.userId != userId }
    cancelTrackedNotification(joinRequestNotifications, userId)
  }

  fun kickUser(userId: String, reason: String? = null) {
    if (!requireHost("kick user")) return
    sendMessage(MessageTypes.KICK_USER, KickUserPayload(userId, reason))
  }

  fun transferHost(newHostId: String) {
    if (!requireHost("transfer host")) return
    sendMessage(MessageTypes.TRANSFER_HOST, TransferHostPayload(newHostId))
  }

  fun updateRoomSettings(allowParticipantControl: Boolean) {
    if (!requireHost("update room settings")) return
    sendMessage(
      MessageTypes.UPDATE_ROOM_SETTINGS,
      UpdateRoomSettingsPayload(allowParticipantControl),
    )
    _roomState.value = _roomState.value?.copy(allowParticipantControl = allowParticipantControl)
  }

  fun sendPlaybackAction(
    action: String,
    trackId: String? = null,
    position: Long? = null,
    trackInfo: TrackInfo? = null,
    insertNext: Boolean? = null,
    queue: List<TrackInfo>? = null,
    queueTitle: String? = null,
    volume: Float? = null,
  ) {
    val canControl =
      _role.value == RoomRole.HOST ||
        (_role.value == RoomRole.GUEST && _roomState.value?.allowParticipantControl == true)
    if (!canControl) {
      log(LogLevel.ERROR, "Cannot control playback", "Not allowed")
      return
    }
    sendMessage(
      MessageTypes.PLAYBACK_ACTION,
      PlaybackActionPayload(
        action = action,
        trackId = trackId,
        position = position,
        trackInfo = trackInfo,
        insertNext = insertNext,
        queue = queue,
        queueTitle = queueTitle,
        volume = volume,
      ),
    )
  }

  fun sendChatMessage(message: String, replyTo: RepliedMessage? = null) {
    if (!isInRoom) {
      log(LogLevel.ERROR, "Cannot send chat message", "Not in room")
      return
    }

    val finalMessage =
      if (replyTo != null) {
        val metadata = "${replyTo.username}|${replyTo.message}"
        val encoded = Base64.encodeToString(metadata.toByteArray(), Base64.NO_WRAP)
        "$REPLY_PREFIX$encoded$REPLY_SUFFIX$message"
      } else {
        message
      }

    sendMessage(MessageTypes.CHAT, ChatPayload(finalMessage, replyTo))
  }

  fun sendBufferReady(trackId: String) {
    sendMessage(MessageTypes.BUFFER_READY, BufferReadyPayload(trackId))
  }

  fun suggestTrack(trackInfo: TrackInfo) {
    if (!isInRoom) {
      log(LogLevel.ERROR, "Cannot suggest track", "Not in room")
      return
    }
    if (_role.value == RoomRole.HOST) {
      log(LogLevel.WARNING, "Host should not suggest tracks")
      return
    }
    sendMessage(MessageTypes.SUGGEST_TRACK, SuggestTrackPayload(trackInfo))
    showToast(context.getString(R.string.listen_together_suggestion_sent), Toast.LENGTH_SHORT)
  }

  fun approveSuggestion(suggestionId: String) {
    if (!requireHost("approve suggestion")) return

    val suggestion = _pendingSuggestions.value.find { it.suggestionId == suggestionId }
    sendMessage(MessageTypes.APPROVE_SUGGESTION, ApproveSuggestionPayload(suggestionId))

    suggestion?.let { emitEvent(ListenTogetherEvent.LocalSuggestionApproved(it)) }
    _pendingSuggestions.value = _pendingSuggestions.value.filter { it.suggestionId != suggestionId }
    cancelTrackedNotification(suggestionNotifications, suggestionId)
  }

  fun rejectSuggestion(suggestionId: String, reason: String? = null) {
    if (!requireHost("reject suggestion")) return
    sendMessage(MessageTypes.REJECT_SUGGESTION, RejectSuggestionPayload(suggestionId, reason))
    _pendingSuggestions.value = _pendingSuggestions.value.filter { it.suggestionId != suggestionId }
    cancelTrackedNotification(suggestionNotifications, suggestionId)
  }

  fun requestSync() {
    if (_roomState.value == null) {
      log(LogLevel.ERROR, "Cannot request sync", "Not in room")
      return
    }
    log(LogLevel.INFO, "Requesting sync state from server")
    sendMessageNoPayload(MessageTypes.REQUEST_SYNC)
  }

  fun blockUser(username: String) {
    _blockedUsernames.value = _blockedUsernames.value + username
    _pendingJoinRequests.value =
      _pendingJoinRequests.value.filter { it.username !in _blockedUsernames.value }
    _pendingSuggestions.value =
      _pendingSuggestions.value.filter { it.fromUsername !in _blockedUsernames.value }
    scope.launch { saveBlockedUsernames() }
    log(LogLevel.INFO, "User blocked", username)
  }

  fun unblockUser(username: String) {
    _blockedUsernames.value = _blockedUsernames.value - username
    scope.launch { saveBlockedUsernames() }
    log(LogLevel.INFO, "User unblocked", username)
  }

  fun isUserBlocked(username: String): Boolean = username in _blockedUsernames.value

  fun forceReconnect() {
    log(LogLevel.INFO, "Forcing reconnection to server")
    reconnectAttempts = 0

    if (webSocket != null) {
      try {
        webSocket?.close(1000, "Forcing reconnection")
      } catch (e: Exception) {
        log(LogLevel.DEBUG, "Error closing WebSocket", e.message)
      }
      webSocket = null
    }

    _connectionState.value = ConnectionState.DISCONNECTED
    scope.launch {
      delay(500)
      connect()
    }
  }

  fun getPersistedRoomCode(): String? = storedRoomCode

  fun getSessionAge(): Long =
    if (sessionStartTime > 0) System.currentTimeMillis() - sessionStartTime else 0L

  private fun queueOrExecuteRoomAction(
    username: String,
    action: PendingAction,
    immediateSend: () -> Unit,
  ) {
    clearPersistedSession()
    sessionToken = null
    storedRoomCode = null
    wasHost = false
    storedUsername = username

    if (_connectionState.value == ConnectionState.CONNECTED) {
      immediateSend()
      return
    }

    val actionLabel = if (action is PendingAction.CreateRoom) "create room" else "join room"
    log(LogLevel.INFO, "Not connected, queueing $actionLabel action")
    pendingAction = action

    val state = _connectionState.value
    if (state == ConnectionState.DISCONNECTED || state == ConnectionState.ERROR) {
      connect()
    }
    if (_connectionState.value == ConnectionState.CONNECTED) {
      executePendingAction()
    }
  }

  private fun requireHost(actionName: String): Boolean {
    if (_role.value == RoomRole.HOST) return true
    log(LogLevel.ERROR, "Cannot $actionName", "Not host")
    return false
  }

  private fun resetRoomSessionState(clearPersisted: Boolean) {
    sessionToken = null
    storedRoomCode = null
    storedUsername = null
    pendingAction = null
    _roomState.value = null
    _role.value = RoomRole.NONE
    _userId.value = null
    _pendingJoinRequests.value = emptyList()
    _bufferingUsers.value = emptyList()
    if (clearPersisted) {
      clearPersistedSession()
    }
  }

  private fun createWebSocketListener(): WebSocketListener =
    object : WebSocketListener() {
      override fun onOpen(webSocket: WebSocket, response: Response) {
        log(LogLevel.INFO, "Connected to server")
        this@ListenTogetherClient.webSocket = webSocket
        _connectionState.value = ConnectionState.CONNECTED
        reconnectAttempts = 0
        startPingJob()

        val token = sessionToken
        if (token != null && storedRoomCode != null) {
          log(
            LogLevel.INFO,
            "Attempting to reconnect to previous session",
            "Room: $storedRoomCode",
          )
          sendMessage(MessageTypes.RECONNECT, ReconnectPayload(token))
        } else {
          executePendingAction()
        }
      }

      override fun onMessage(webSocket: WebSocket, text: String) {
        handleMessage(text.toByteArray())
      }

      override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
        handleMessage(bytes.toByteArray())
      }

      override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
        log(LogLevel.INFO, "Server closing connection", "Code: $code, Reason: $reason")
        webSocket.close(1000, null)
      }

      override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
        log(LogLevel.INFO, "Connection closed", "Code: $code, Reason: $reason")
        handleDisconnect()
      }

      override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
        log(LogLevel.ERROR, "Connection failure", t.message)
        handleConnectionFailure(t)
      }
    }

  private fun executePendingAction() {
    val action = pendingAction ?: return
    pendingAction = null

    when (action) {
      is PendingAction.CreateRoom -> {
        log(LogLevel.INFO, "Executing pending create room", action.username)
        sendMessage(MessageTypes.CREATE_ROOM, CreateRoomPayload(action.username))
      }
      is PendingAction.JoinRoom -> {
        log(
          LogLevel.INFO,
          "Executing pending join room",
          "${action.roomCode} as ${action.username}",
        )
        sendMessage(
          MessageTypes.JOIN_ROOM,
          JoinRoomPayload(action.roomCode.uppercase(), action.username),
        )
      }
    }
  }

  private suspend fun observeNetworkChanges() {
    try {
      val observer = connectivityObserver ?: return
      observer.networkStatus.collect { available ->
        val previous = isNetworkAvailable
        isNetworkAvailable = available

        if (available && !previous) {
          log(LogLevel.INFO, "Network restored, checking if reconnection needed")
          val state = _connectionState.value
          val canReconnect =
            (state == ConnectionState.ERROR || state == ConnectionState.DISCONNECTED) &&
              (sessionToken != null || _roomState.value != null || pendingAction != null)
          if (canReconnect) {
            log(LogLevel.INFO, "Network restored, triggering reconnection")
            reconnectAttempts = 0
            connect()
          }
        } else if (!available && previous) {
          log(LogLevel.WARNING, "Network lost")
        }
      }
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error observing network changes")
    }
  }

  private fun loadPersistedSession() {
    try {
      val token = context.dataStore.get(ListenTogetherSessionTokenKey, "")
      val roomCode = context.dataStore.get(ListenTogetherRoomCodeKey, "")
      val userId = context.dataStore.get(ListenTogetherUserIdKey, "")
      val isHost = context.dataStore.get(ListenTogetherIsHostKey, false)
      val timestamp = context.dataStore.get(ListenTogetherSessionTimestampKey, 0L)
      val ageMs = System.currentTimeMillis() - timestamp

      if (token.isNotEmpty() && roomCode.isNotEmpty() && ageMs < SESSION_GRACE_PERIOD_MS) {
        sessionToken = token
        storedRoomCode = roomCode
        _userId.value = userId.ifEmpty { null }
        wasHost = isHost
        sessionStartTime = timestamp
        log(LogLevel.INFO, "Loaded persisted session", "Room: $roomCode, Host: $isHost")
      } else if (token.isNotEmpty()) {
        log(LogLevel.WARNING, "Session expired", "Age: ${ageMs}ms")
        clearPersistedSession()
      }
    } catch (e: Exception) {
      log(LogLevel.ERROR, "Failed to load persisted session", e.message)
    }

    loadBlockedUsernames()
  }

  private fun loadBlockedUsernames() {
    try {
      val blockedJson = context.dataStore.get(ListenTogetherBlockedUsersKey, "")
      val blockedList =
        if (blockedJson.isNotEmpty()) json.decodeFromString<List<String>>(blockedJson)
        else emptyList()
      _blockedUsernames.value = blockedList.toSet()
    } catch (e: Exception) {
      log(LogLevel.ERROR, "Failed to load blocked usernames", e.message)
      _blockedUsernames.value = emptySet()
    }
  }

  private suspend fun saveBlockedUsernames() {
    try {
      val blockedJson = json.encodeToString(_blockedUsernames.value.toList())
      context.dataStore.edit { prefs -> prefs[ListenTogetherBlockedUsersKey] = blockedJson }
    } catch (e: Exception) {
      log(LogLevel.ERROR, "Failed to save blocked usernames", e.message)
    }
  }

  private fun savePersistedSession() {
    try {
      scope.launch {
        context.dataStore.edit { prefs ->
          val token = sessionToken ?: return@edit
          prefs[ListenTogetherSessionTokenKey] = token
          prefs[ListenTogetherRoomCodeKey] = storedRoomCode.orEmpty()
          prefs[ListenTogetherUserIdKey] = _userId.value.orEmpty()
          prefs[ListenTogetherIsHostKey] = wasHost
          prefs[ListenTogetherSessionTimestampKey] = System.currentTimeMillis()
        }
      }
    } catch (e: Exception) {
      log(LogLevel.ERROR, "Failed to save persisted session", e.message)
    }
  }

  private fun clearPersistedSession() {
    try {
      scope.launch {
        context.dataStore.edit { prefs ->
          prefs.remove(ListenTogetherSessionTokenKey)
          prefs.remove(ListenTogetherRoomCodeKey)
          prefs.remove(ListenTogetherUserIdKey)
          prefs.remove(ListenTogetherIsHostKey)
          prefs.remove(ListenTogetherSessionTimestampKey)
        }
      }
    } catch (e: Exception) {
      log(LogLevel.ERROR, "Failed to clear persisted session", e.message)
    }
  }

  private fun getServerUrl(): String =
    context.dataStore.get(ListenTogetherServerUrlKey, DEFAULT_SERVER_URL)

  private fun calculateBackoffDelay(attempt: Int): Long {
    val exponentialDelay = INITIAL_RECONNECT_DELAY_MS * (2 shl minOf(attempt - 1, 4))
    val cappedDelay = minOf(exponentialDelay, MAX_RECONNECT_DELAY_MS)
    val jitter = (cappedDelay * 0.2 * Math.random()).toLong()
    return cappedDelay + jitter
  }

  private fun log(level: LogLevel, message: String, details: String? = null) {
    val timestamp = LocalDateTime.now().format(LOG_TIME_FORMATTER)
    _logs.value =
      (_logs.value + LogEntry(timestamp, level, message, details)).takeLast(MAX_LOG_ENTRIES)

    val formatted = if (details != null) "$message $details" else message
    when (level) {
      LogLevel.ERROR -> Timber.tag(TAG).e(formatted)
      LogLevel.WARNING -> Timber.tag(TAG).w(formatted)
      LogLevel.DEBUG -> Timber.tag(TAG).d(formatted)
      LogLevel.INFO -> Timber.tag(TAG).i(formatted)
    }
  }

  private fun startPingJob() {
    stopPingJob()
    pingJob = scope.launch {
      while (true) {
        delay(PING_INTERVAL_MS)
        pingSentTime = System.currentTimeMillis()
        sendMessageNoPayload(MessageTypes.PING)
      }
    }
  }

  private fun stopPingJob() {
    pingJob?.cancel()
    pingJob = null
  }

  @Suppress("DEPRECATION")
  private fun acquireWakeLock() {
    if (wakeLock == null) {
      wakeLock =
        context
          .getSystemService<PowerManager>()
          ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "sonance:ListenTogether")
    }
    if (wakeLock?.isHeld == false) {
      wakeLock?.acquire(WAKE_LOCK_TIMEOUT_MS)
      log(LogLevel.DEBUG, "Wake lock acquired")
    }
  }

  private fun releaseWakeLock() {
    if (wakeLock?.isHeld == true) {
      wakeLock?.release()
      log(LogLevel.DEBUG, "Wake lock released")
    }
  }

  private fun ensureNotificationChannel() {
    try {
      val nm = context.getSystemService(NotificationManager::class.java)
      if (nm?.getNotificationChannel(NOTIFICATION_CHANNEL_ID) != null) return
      val channel =
        NotificationChannel(
            NOTIFICATION_CHANNEL_ID,
            context.getString(R.string.listen_together_notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
          )
          .apply {
            description = context.getString(R.string.listen_together_notification_channel_desc)
          }
      nm?.createNotificationChannel(channel)
    } catch (e: Exception) {
      log(LogLevel.WARNING, "Failed to create notification channel", e.message)
    }
  }

  @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
  private fun showApprovalNotification(
    trackingMap: ConcurrentHashMap<String, Int>,
    key: String,
    approveAction: String,
    rejectAction: String,
    extraKey: String,
    contentText: String,
  ) {
    if (!hasNotificationPermission()) return

    val notifId = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
    trackingMap[key] = notifId

    val approvePI = buildActionPendingIntent(approveAction, extraKey, key, notifId, key.hashCode())
    val rejectPI =
      buildActionPendingIntent(rejectAction, extraKey, key, notifId, key.hashCode().inv())

    val notification =
      NotificationCompat.Builder(context, NOTIFICATION_CHANNEL_ID)
        .setSmallIcon(R.drawable.share)
        .setContentTitle(context.getString(R.string.listen_together))
        .setContentText(contentText)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .addAction(0, context.getString(R.string.approve), approvePI)
        .addAction(0, context.getString(R.string.reject), rejectPI)
        .build()

    NotificationManagerCompat.from(context).notify(notifId, notification)
  }

  private fun buildActionPendingIntent(
    action: String,
    extraKey: String,
    extraValue: String,
    notifId: Int,
    requestCode: Int,
  ): PendingIntent {
    val intent =
      Intent(context, ListenTogetherActionReceiver::class.java).apply {
        this.action = action
        putExtra(extraKey, extraValue)
        putExtra(EXTRA_NOTIFICATION_ID, notifId)
      }
    return PendingIntent.getBroadcast(
      context,
      requestCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private fun cancelTrackedNotification(trackingMap: ConcurrentHashMap<String, Int>, key: String) {
    trackingMap.remove(key)?.let { notifId ->
      NotificationManagerCompat.from(context).cancel(notifId)
    }
  }

  private fun hasNotificationPermission(): Boolean =
    ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
      PackageManager.PERMISSION_GRANTED

  private fun handleDisconnect() {
    stopPingJob()
    _connectionState.value = ConnectionState.DISCONNECTED
    _pendingJoinRequests.value = emptyList()
    _bufferingUsers.value = emptyList()

    if (sessionToken != null && _roomState.value != null) {
      log(LogLevel.INFO, "Connection lost, will attempt to reconnect")
      handleConnectionFailure(Exception("Connection lost"))
    } else {
      emitEvent(ListenTogetherEvent.Disconnected)
    }
  }

  private fun handleConnectionFailure(t: Throwable) {
    stopPingJob()

    val shouldReconnect = sessionToken != null || _roomState.value != null || pendingAction != null
    if (!isNetworkAvailable) {
      log(LogLevel.WARNING, "Connection failure, waiting for network", t.message)
      _connectionState.value = ConnectionState.DISCONNECTED
      return
    }

    if (reconnectAttempts < MAX_RECONNECT_ATTEMPTS && shouldReconnect) {
      scheduleReconnect(t)
      return
    }

    _connectionState.value = ConnectionState.ERROR
    if (sessionToken != null) {
      log(
        LogLevel.ERROR,
        "Reconnection failed",
        "Max attempts reached, but session preserved for manual reconnect",
      )
      emitEvent(
        ListenTogetherEvent.ConnectionError(
          "Connection failed after $MAX_RECONNECT_ATTEMPTS attempts. ${t.message ?: "Unknown error"}"
        )
      )
    } else {
      sessionToken = null
      storedRoomCode = null
      storedUsername = null
      _roomState.value = null
      _role.value = RoomRole.NONE
      clearPersistedSession()
      emitEvent(ListenTogetherEvent.ConnectionError(t.message ?: "Unknown error"))
    }
  }

  private fun scheduleReconnect(t: Throwable) {
    reconnectAttempts++
    _connectionState.value = ConnectionState.RECONNECTING

    val delayMs = calculateBackoffDelay(reconnectAttempts)
    val delaySeconds = delayMs / 1000
    log(
      LogLevel.INFO,
      "Attempting reconnect",
      "Attempt $reconnectAttempts/$MAX_RECONNECT_ATTEMPTS, waiting ${delaySeconds}s, reason: ${t.message}",
    )

    scope.launch {
      _events.emit(ListenTogetherEvent.Reconnecting(reconnectAttempts, MAX_RECONNECT_ATTEMPTS))
      delay(delayMs)

      val state = _connectionState.value
      if (state == ConnectionState.RECONNECTING || state == ConnectionState.DISCONNECTED) {
        log(LogLevel.INFO, "Reconnecting after backoff", "Delay was ${delaySeconds}s")
        connect()
      }
    }
  }

  private fun handleMessage(data: ByteArray) {
    log(LogLevel.DEBUG, "Received message", "${data.size} bytes")

    try {
      val detectedFormat = MessageCodec.detectMessageFormat(data)
      if (detectedFormat == MessageFormat.PROTOBUF && codec.format == MessageFormat.JSON) {
        codec.format = MessageFormat.PROTOBUF
        codec.compressionEnabled = true
        log(LogLevel.INFO, "Upgraded to Protobuf", "with compression")
      }

      val (msgType, payloadBytes) = codec.decode(data)
      dispatchDecodedMessage(msgType, payloadBytes, detectedFormat)
    } catch (e: Exception) {
      log(LogLevel.ERROR, "Error parsing message", e.message)
    }
  }

  private fun dispatchDecodedMessage(
    msgType: String,
    payloadBytes: ByteArray,
    format: MessageFormat,
  ) {
    when (msgType) {
      MessageTypes.ROOM_CREATED ->
        decodeAs<RoomCreatedPayload>(msgType, payloadBytes, format)?.let(::handleRoomCreated)
      MessageTypes.JOIN_REQUEST ->
        decodeAs<JoinRequestPayload>(msgType, payloadBytes, format)?.let(::handleJoinRequest)
      MessageTypes.JOIN_APPROVED ->
        decodeAs<JoinApprovedPayload>(msgType, payloadBytes, format)?.let(::handleJoinApproved)
      MessageTypes.JOIN_REJECTED ->
        decodeAs<JoinRejectedPayload>(msgType, payloadBytes, format)?.let {
          log(LogLevel.WARNING, "Join rejected", it.reason)
          emitEvent(ListenTogetherEvent.JoinRejected(it.reason))
        }
      MessageTypes.USER_JOINED ->
        decodeAs<UserJoinedPayload>(msgType, payloadBytes, format)?.let(::handleUserJoined)
      MessageTypes.USER_LEFT ->
        decodeAs<UserLeftPayload>(msgType, payloadBytes, format)?.let(::handleUserLeft)
      MessageTypes.HOST_CHANGED ->
        decodeAs<HostChangedPayload>(msgType, payloadBytes, format)?.let(::handleHostChanged)
      MessageTypes.KICKED ->
        decodeAs<KickedPayload>(msgType, payloadBytes, format)?.let(::handleKicked)
      MessageTypes.SYNC_PLAYBACK ->
        decodeAs<PlaybackActionPayload>(msgType, payloadBytes, format)?.let(::handleSyncPlayback)
      MessageTypes.BUFFER_WAIT ->
        decodeAs<BufferWaitPayload>(msgType, payloadBytes, format)?.let {
          _bufferingUsers.value = it.waitingFor
          log(LogLevel.DEBUG, "Waiting for buffering", "Users: ${it.waitingFor.size}")
          emitEvent(ListenTogetherEvent.BufferWait(it.trackId, it.waitingFor))
        }
      MessageTypes.BUFFER_COMPLETE ->
        decodeAs<BufferCompletePayload>(msgType, payloadBytes, format)?.let {
          _bufferingUsers.value = emptyList()
          log(LogLevel.INFO, "All users buffered", "Track: ${it.trackId}")
          emitEvent(ListenTogetherEvent.BufferComplete(it.trackId))
        }
      MessageTypes.SYNC_STATE ->
        decodeAs<SyncStatePayload>(msgType, payloadBytes, format)?.let {
          log(
            LogLevel.INFO,
            "Sync state received",
            "Playing: ${it.isPlaying}, Position: ${it.position}",
          )
          emitEvent(ListenTogetherEvent.SyncStateReceived(it))
        }
      MessageTypes.SUGGESTION_RECEIVED ->
        decodeAs<SuggestionReceivedPayload>(msgType, payloadBytes, format)
          ?.let(::handleSuggestionReceived)
      MessageTypes.SUGGESTION_APPROVED ->
        decodeAs<SuggestionApprovedPayload>(msgType, payloadBytes, format)?.let {
          log(LogLevel.INFO, "Suggestion approved", it.trackInfo.title)
          cancelTrackedNotification(suggestionNotifications, it.suggestionId)
        }
      MessageTypes.SUGGESTION_REJECTED ->
        decodeAs<SuggestionRejectedPayload>(msgType, payloadBytes, format)?.let {
          log(LogLevel.WARNING, "Suggestion rejected", it.reason.orEmpty())
          cancelTrackedNotification(suggestionNotifications, it.suggestionId)
        }
      MessageTypes.ERROR ->
        decodeAs<ErrorPayload>(msgType, payloadBytes, format)?.let(::handleServerError)
      MessageTypes.PONG -> handlePong()
      MessageTypes.RECONNECTED ->
        decodeAs<ReconnectedPayload>(msgType, payloadBytes, format)?.let(::handleReconnected)
      MessageTypes.USER_RECONNECTED ->
        decodeAs<UserReconnectedPayload>(msgType, payloadBytes, format)?.let {
          updateUserConnectionState(it.userId, isConnected = true)
          log(LogLevel.INFO, "User reconnected", it.username)
          emitEvent(ListenTogetherEvent.UserReconnected(it.userId, it.username))
        }
      MessageTypes.USER_DISCONNECTED ->
        decodeAs<UserDisconnectedPayload>(msgType, payloadBytes, format)?.let {
          updateUserConnectionState(it.userId, isConnected = false)
          log(LogLevel.INFO, "User temporarily disconnected", it.username)
          emitEvent(ListenTogetherEvent.UserDisconnected(it.userId, it.username))
        }
      MessageTypes.CHAT ->
        decodeAs<ChatMessagePayload>(msgType, payloadBytes, format)?.let(::handleChatMessage)
      MessageTypes.ROOM_SETTINGS_CHANGED ->
        decodeAs<UpdateRoomSettingsPayload>(msgType, payloadBytes, format)?.let {
          _roomState.value =
            _roomState.value?.copy(allowParticipantControl = it.allowParticipantControl)
          log(
            LogLevel.INFO,
            "Room settings changed",
            "allowParticipantControl=${it.allowParticipantControl}",
          )
          emitEvent(ListenTogetherEvent.RoomSettingsChanged(it.allowParticipantControl))
        }
      else -> log(LogLevel.WARNING, "Unknown message type", msgType)
    }
  }

  private inline fun <reified T> decodeAs(
    msgType: String,
    payloadBytes: ByteArray,
    format: MessageFormat,
  ): T? = codec.decodePayload(msgType, payloadBytes, format) as? T

  private fun handleRoomCreated(payload: RoomCreatedPayload) {
    _userId.value = payload.userId
    _role.value = RoomRole.HOST
    sessionToken = payload.sessionToken
    storedRoomCode = payload.roomCode
    wasHost = true
    sessionStartTime = System.currentTimeMillis()

    _roomState.value =
      RoomState(
        roomCode = payload.roomCode,
        hostId = payload.userId,
        users = listOf(UserInfo(payload.userId, storedUsername.orEmpty(), true)),
        isPlaying = false,
        position = 0,
        lastUpdate = System.currentTimeMillis(),
        volume = 1f,
      )

    savePersistedSession()
    acquireWakeLock()
    log(LogLevel.INFO, "Room created", "Code: ${payload.roomCode}")
    emitEvent(ListenTogetherEvent.RoomCreated(payload.roomCode, payload.userId))
    showToast(
      context.getString(R.string.listen_together_room_created, payload.roomCode),
      Toast.LENGTH_LONG,
    )
  }

  private fun handleJoinRequest(payload: JoinRequestPayload) {
    if (isUserBlocked(payload.username)) {
      log(LogLevel.INFO, "Join request from blocked user ignored", "User: ${payload.username}")
      rejectJoin(payload.userId, "You are blocked")
      return
    }

    _pendingJoinRequests.value += payload
    log(LogLevel.INFO, "Join request received", "User: ${payload.username}")

    if (_role.value == RoomRole.HOST) {
      val autoApprovalEnabled = context.dataStore.get(ListenTogetherAutoApprovalKey, false)
      if (autoApprovalEnabled) {
        log(LogLevel.INFO, "Auto-approving join request", "User: ${payload.username}")
        approveJoin(payload.userId)
      } else if (hasNotificationPermission()) {
        showApprovalNotification(
          trackingMap = joinRequestNotifications,
          key = payload.userId,
          approveAction = ACTION_APPROVE_JOIN,
          rejectAction = ACTION_REJECT_JOIN,
          extraKey = EXTRA_USER_ID,
          contentText =
            context.getString(R.string.listen_together_join_request_notification, payload.username),
        )
      }
    }
    emitEvent(ListenTogetherEvent.JoinRequestReceived(payload.userId, payload.username))
  }

  private fun handleJoinApproved(payload: JoinApprovedPayload) {
    _userId.value = payload.userId
    _role.value = RoomRole.GUEST
    sessionToken = payload.sessionToken
    storedRoomCode = payload.roomCode
    wasHost = false
    sessionStartTime = System.currentTimeMillis()
    _roomState.value = payload.state

    savePersistedSession()
    acquireWakeLock()
    log(LogLevel.INFO, "Joined room", "Code: ${payload.roomCode}")
    emitEvent(ListenTogetherEvent.JoinApproved(payload.roomCode, payload.userId, payload.state))
  }

  private fun handleUserJoined(payload: UserJoinedPayload) {
    _roomState.value =
      _roomState.value?.let { state ->
        state.copy(users = state.users + UserInfo(payload.userId, payload.username, false))
      }
    _pendingJoinRequests.value = _pendingJoinRequests.value.filter { it.userId != payload.userId }
    cancelTrackedNotification(joinRequestNotifications, payload.userId)

    log(LogLevel.INFO, "User joined", payload.username)
    emitEvent(ListenTogetherEvent.UserJoined(payload.userId, payload.username))
  }

  private fun handleUserLeft(payload: UserLeftPayload) {
    _roomState.value =
      _roomState.value?.let { state ->
        state.copy(users = state.users.filter { it.userId != payload.userId })
      }
    log(LogLevel.INFO, "User left", payload.username)
    emitEvent(ListenTogetherEvent.UserLeft(payload.userId, payload.username))
  }

  private fun handleHostChanged(payload: HostChangedPayload) {
    _roomState.value =
      _roomState.value?.let { state ->
        state.copy(
          hostId = payload.newHostId,
          users = state.users.map { it.copy(isHost = it.userId == payload.newHostId) },
        )
      }
    if (payload.newHostId == _userId.value) {
      _role.value = RoomRole.HOST
    } else if (_role.value == RoomRole.HOST) {
      _role.value = RoomRole.GUEST
    }
    log(LogLevel.INFO, "Host changed", "New host: ${payload.newHostName}")
    emitEvent(ListenTogetherEvent.HostChanged(payload.newHostId, payload.newHostName))
  }

  private fun handleKicked(payload: KickedPayload) {
    log(LogLevel.WARNING, "Kicked from room", payload.reason)
    releaseWakeLock()
    sessionToken = null
    _roomState.value = null
    _role.value = RoomRole.NONE
    emitEvent(ListenTogetherEvent.Kicked(payload.reason))
  }

  private fun handleSyncPlayback(payload: PlaybackActionPayload) {
    log(LogLevel.DEBUG, "Playback sync", "Action: ${payload.action}")
    _roomState.value =
      _roomState.value?.let { state -> applyPlaybackActionToRoomState(state, payload) }
    emitEvent(ListenTogetherEvent.PlaybackSync(payload))
  }

  private fun applyPlaybackActionToRoomState(
    state: RoomState,
    payload: PlaybackActionPayload,
  ): RoomState =
    when (payload.action) {
      PlaybackActions.PLAY ->
        state.copy(isPlaying = true, position = payload.position ?: state.position)
      PlaybackActions.PAUSE ->
        state.copy(isPlaying = false, position = payload.position ?: state.position)
      PlaybackActions.SEEK -> state.copy(position = payload.position ?: state.position)
      PlaybackActions.CHANGE_TRACK ->
        state.copy(currentTrack = payload.trackInfo, isPlaying = false, position = 0)
      PlaybackActions.QUEUE_ADD -> {
        val ti = payload.trackInfo ?: return state
        val updatedQueue =
          if (payload.insertNext == true) listOf(ti) + state.queue else state.queue + ti
        state.copy(queue = updatedQueue)
      }
      PlaybackActions.QUEUE_REMOVE -> {
        val id = payload.trackId?.takeIf(String::isNotEmpty) ?: return state
        state.copy(queue = state.queue.filter { it.id != id })
      }
      PlaybackActions.QUEUE_CLEAR -> state.copy(queue = emptyList())
      PlaybackActions.SET_VOLUME -> {
        val vol = payload.volume ?: return state
        state.copy(volume = vol.coerceIn(0f, 1f))
      }
      else -> state
    }

  private fun handleSuggestionReceived(payload: SuggestionReceivedPayload) {
    if (_role.value != RoomRole.HOST) return

    if (isUserBlocked(payload.fromUsername)) {
      log(LogLevel.INFO, "Suggestion from blocked user ignored", "User: ${payload.fromUsername}")
      return
    }

    _pendingSuggestions.value += payload
    log(LogLevel.INFO, "Suggestion received", "${payload.fromUsername}: ${payload.trackInfo.title}")
    showToast("${payload.fromUsername} suggested: ${payload.trackInfo.title}", Toast.LENGTH_LONG)

    if (hasNotificationPermission()) {
      showApprovalNotification(
        trackingMap = suggestionNotifications,
        key = payload.suggestionId,
        approveAction = ACTION_APPROVE_SUGGESTION,
        rejectAction = ACTION_REJECT_SUGGESTION,
        extraKey = EXTRA_SUGGESTION_ID,
        contentText =
          context.getString(
            R.string.listen_together_suggestion_received,
            payload.fromUsername,
            payload.trackInfo.title,
          ),
      )
    }
  }

  private fun handleServerError(payload: ErrorPayload) {
    log(LogLevel.ERROR, "Server error", "${payload.code}: ${payload.message}")

    if (payload.code == "session_not_found") {
      val roomCode = storedRoomCode
      val username = storedUsername
      if (roomCode != null && username != null && !wasHost) {
        log(
          LogLevel.WARNING,
          "Session expired on server",
          "Attempting automatic rejoin to room: $roomCode",
        )
        scope.launch {
          delay(500)
          joinRoom(roomCode, username)
        }
      } else {
        if (roomCode != null && username != null) {
          log(
            LogLevel.WARNING,
            "Host session expired",
            "Room: $roomCode - manual intervention may be needed",
          )
        }
        clearPersistedSession()
        sessionToken = null
      }
    }

    emitEvent(ListenTogetherEvent.ServerError(payload.code, payload.message))
  }

  private fun handlePong() {
    if (pingSentTime > 0) {
      val currentRtt = System.currentTimeMillis() - pingSentTime
      _rtt.value = currentRtt
      pingSentTime = 0
      log(LogLevel.DEBUG, "Pong received", "RTT: ${currentRtt}ms")
    } else {
      log(LogLevel.DEBUG, "Pong received")
    }
  }

  private fun handleReconnected(payload: ReconnectedPayload) {
    _userId.value = payload.userId
    _role.value = if (payload.isHost) RoomRole.HOST else RoomRole.GUEST
    _roomState.value = payload.state
    wasHost = payload.isHost
    sessionStartTime = System.currentTimeMillis()
    savePersistedSession()
    reconnectAttempts = 0
    acquireWakeLock()

    log(
      LogLevel.INFO,
      "Successfully reconnected to room",
      "Code: ${payload.roomCode}, isHost: ${payload.isHost}, attempt was $reconnectAttempts",
    )
    emitEvent(
      ListenTogetherEvent.Reconnected(
        payload.roomCode,
        payload.userId,
        payload.state,
        payload.isHost,
      )
    )
  }

  private fun updateUserConnectionState(userId: String, isConnected: Boolean) {
    _roomState.value =
      _roomState.value?.let { state ->
        state.copy(
          users =
            state.users.map { user ->
              if (user.userId == userId) user.copy(isConnected = isConnected) else user
            }
        )
      }
  }

  private fun handleChatMessage(payload: ChatMessagePayload) {
    val resolved = decodeEmbeddedReply(payload)
    log(LogLevel.INFO, "Chat message received", "From: ${resolved.username}")
    emitEvent(ListenTogetherEvent.ChatMessageReceived(resolved))
  }

  private fun decodeEmbeddedReply(payload: ChatMessagePayload): ChatMessagePayload {
    if (!payload.message.startsWith(REPLY_PREFIX)) return payload
    return try {
      val endIdx = payload.message.indexOf(REPLY_SUFFIX)
      if (endIdx == -1) return payload
      val encoded = payload.message.substring(REPLY_PREFIX.length, endIdx)
      val decoded = String(Base64.decode(encoded, Base64.NO_WRAP))
      val parts = decoded.split("|", limit = 2)
      if (parts.size != 2) return payload
      val actualMessage = payload.message.substring(endIdx + REPLY_SUFFIX.length)
      payload.copy(message = actualMessage, replyTo = RepliedMessage(parts[0], parts[1]))
    } catch (e: Exception) {
      log(LogLevel.WARNING, "Failed to decode embedded reply", e.message)
      payload
    }
  }

  private inline fun <reified T> sendMessage(type: String, payload: T?) {
    try {
      val data = codec.encode(type, payload)
      log(LogLevel.DEBUG, "Sending message", "$type (${codec.format.name})")
      val success = webSocket?.send(ByteString.of(*data)) ?: false
      if (!success) {
        log(LogLevel.ERROR, "Failed to send message", type)
      }
    } catch (e: Exception) {
      log(LogLevel.ERROR, "Error encoding message", "$type: ${e.message}")
    }
  }

  private fun sendMessageNoPayload(type: String) {
    sendMessage<Unit>(type, null)
  }

  private fun emitEvent(event: ListenTogetherEvent) {
    scope.launch { _events.emit(event) }
  }

  private fun showToast(text: String, duration: Int) {
    scope.launch(Dispatchers.Main) { Toast.makeText(context, text, duration).show() }
  }
}
