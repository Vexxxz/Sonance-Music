package vex.sonance.app.discord

import java.util.concurrent.TimeUnit
import kotlin.random.Random
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import vex.sonance.app.utils.SuperProperties

private sealed class GatewayFrame {
  data class Text(val text: String) : GatewayFrame()

  data class Close(val code: Int, val reason: String) : GatewayFrame()
}

/** Lightweight Discord Gateway WebSocket client dedicated to Rich Presence updates. */
class GatewayClient {
  companion object {
    private const val TAG = "GatewayClient"
  }

  private var httpClient: OkHttpClient? = null
  @Volatile private var wsSession: WebSocket? = null
  private var processingJob: Job? = null
  private var heartbeatJob: Job? = null
  private var helloTimerJob: Job? = null
  private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
  private val incomingChannel = Channel<GatewayFrame>(Channel.UNLIMITED)

  private var lastAck = true
  private var lastHeartbeatAt = 0L
  private var ping = -1

  private var sessionState: GatewaySessionState? = null
  private var pendingResumeSession: GatewaySessionState? = null
  private var liveSeq = 0
  private var token = ""
  @Volatile private var closed = false

  var onReady: ((GatewayReadyEvent) -> Unit)? = null
  var onClose: ((GatewayCloseInfo) -> Unit)? = null
  var onError: ((Throwable) -> Unit)? = null
  var onDebug: ((String) -> Unit)? = null

  val latency: Int
    get() = ping

  val isConnected: Boolean
    get() = !closed && wsSession != null

  val currentSession: GatewaySessionState?
    get() = sessionState?.copy(seq = liveSeq)

  suspend fun connect(
    accessToken: String,
    resumeSession: GatewaySessionState? = null,
  ) {
    if (wsSession != null) throw IllegalStateException("GatewayClient already connected")

    token = accessToken.removePrefix("Bearer ").trim().removeSurrounding("\"")
    val validResume =
      resumeSession?.takeIf {
        it.sessionId.isNotBlank() && it.seq > 0 && it.resumeGatewayUrl.isNotBlank()
      }
    pendingResumeSession = validResume
    sessionState = validResume
    liveSeq = validResume?.seq ?: 0
    closed = false
    lastAck = true

    val gatewayHost =
      validResume?.resumeGatewayUrl?.trimEnd('/')?.takeIf {
        it.startsWith("wss://") || it.startsWith("ws://")
      } ?: GatewayDefaults.GATEWAY_URL
    val url = "$gatewayHost/?v=${GatewayDefaults.GATEWAY_VERSION}&encoding=json"
    val ready = CompletableDeferred<Unit>()

    debug("connecting $url (resume=${validResume != null})")
    val client =
      OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        .build()
        .also { httpClient = it }
    val request =
      Request.Builder().url(url).header("User-Agent", SuperProperties.userAgent).build()
    wsSession = client.newWebSocket(request, createSocketListener())
    helloTimerJob = launchHelloTimeout(ready)
    processingJob = launchFrameProcessor(ready)

    ready.await()
  }

  fun sendPresenceUpdate(presenceJson: JSONObject): Boolean =
    send(GatewayOp.PRESENCE_UPDATE, presenceJson)

  fun disconnect() {
    closed = true
    stopHeartbeat()
    helloTimerJob?.cancel()
    processingJob?.cancel()
    runCatching { wsSession?.close(1000, "Client disconnect") }
    wsSession = null
    runCatching { httpClient?.dispatcher?.executorService?.shutdown() }
    httpClient = null
  }

  private fun createSocketListener(): WebSocketListener =
    object : WebSocketListener() {
      override fun onOpen(webSocket: WebSocket, response: Response) {
        response.close()
      }

      override fun onMessage(webSocket: WebSocket, text: String) {
        scope.launch { incomingChannel.send(GatewayFrame.Text(text)) }
      }

      override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
        scope.launch { incomingChannel.send(GatewayFrame.Close(code, reason)) }
      }

      override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
        scope.launch { incomingChannel.send(GatewayFrame.Close(code, reason)) }
      }

      override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
        response?.close()
        scope.launch {
          incomingChannel.send(GatewayFrame.Close(1006, t.message ?: "websocket failure"))
        }
        onError?.invoke(t)
      }
    }

  private fun launchHelloTimeout(ready: CompletableDeferred<Unit>): Job = scope.launch {
    delay(GatewayDefaults.HELLO_TIMEOUT_MS)
    debug("HELLO timeout")
    wsSession?.close(4009, "HELLO timeout")
    ready.completeExceptionally(Exception("HELLO timeout"))
  }

  private fun launchFrameProcessor(ready: CompletableDeferred<Unit>): Job = scope.launch {
    try {
      for (frame in incomingChannel) {
        when (frame) {
          is GatewayFrame.Text -> handleMessage(frame.text, ready)
          is GatewayFrame.Close -> {
            handleClose(frame.reason, frame.code)
            if (!ready.isCompleted) {
              val detail =
                if (frame.reason.isNotBlank()) {
                  "Gateway closed before ready (${frame.code}: ${frame.reason})"
                } else {
                  "Gateway closed before ready (${frame.code})"
                }
              ready.completeExceptionally(Exception(detail))
            }
            break
          }
        }
      }
    } catch (e: Exception) {
      if (!ready.isCompleted) ready.completeExceptionally(e)
      onError?.invoke(e)
    }
  }

  private fun send(op: Int, d: Any?): Boolean {
    val session = wsSession ?: return false
    return try {
      val enqueued = session.send(buildJsonString(op, d))
      if (!enqueued) {
        debug("WebSocket send returned false for op=$op")
      }
      enqueued
    } catch (e: Exception) {
      onError?.invoke(e)
      false
    }
  }

  private fun buildJsonString(op: Int, d: Any?): String =
    JSONObject()
      .apply {
        put("op", op)
        val encoded =
          when (d) {
            is JSONObject,
            is JSONArray,
            is Int,
            is String,
            is Boolean -> d
            is Map<*, *> -> JSONObject(d)
            null -> JSONObject.NULL
            else -> d.toString()
          }
        put("d", encoded)
      }
      .toString()

  private fun handleMessage(raw: String, ready: CompletableDeferred<Unit>) {
    try {
      val json = JSONObject(raw)
      val op = json.getInt("op")
      val d = json.opt("d")
      val s = if (json.has("s") && !json.isNull("s")) json.getInt("s") else null
      val t = json.optString("t", null)

      if (s != null && s > liveSeq) {
        liveSeq = s
      }

      when (op) {
        GatewayOp.HELLO -> {
          helloTimerJob?.cancel()
          val interval = (d as JSONObject).getInt("heartbeat_interval")
          startHeartbeat(interval.toLong())
          debug("HELLO received, heartbeat_interval=${interval}ms")
          val resumeTarget = pendingResumeSession
          if (resumeTarget != null) {
            sendResume(resumeTarget)
          } else {
            sendIdentify()
          }
        }
        GatewayOp.HEARTBEAT_ACK -> {
          lastAck = true
          ping = (System.currentTimeMillis() - lastHeartbeatAt).toInt()
          debug("heartbeat ack (${ping}ms)")
        }
        GatewayOp.HEARTBEAT -> {
          debug("received server heartbeat")
          sendHeartbeat(force = true)
        }
        GatewayOp.RECONNECT -> {
          debug("server requested RECONNECT")
          forceClose(4000, "server reconnect")
        }
        GatewayOp.INVALID_SESSION -> {
          val resumable = d as? Boolean ?: false
          debug("INVALID_SESSION resumable=$resumable")
          pendingResumeSession = null
          if (!resumable) sessionState = null
          forceClose(if (resumable) 4000 else 1000, "invalid session")
        }
        GatewayOp.DISPATCH -> handleDispatch(t.orEmpty(), d, ready)
      }
    } catch (e: Exception) {
      onError?.invoke(e)
    }
  }

  private fun handleDispatch(t: String, d: Any?, ready: CompletableDeferred<Unit>) {
    when (t) {
      "READY" -> {
        val re = GatewayReadyEvent.fromJson(d as JSONObject)
        debug("READY: user=${re.user.username} (${re.user.id}) session=${re.sessionId}")
        pendingResumeSession = null
        sessionState = GatewaySessionState(re.sessionId, liveSeq, re.resumeGatewayUrl)
        ready.complete(Unit)
        onReady?.invoke(re)
      }
      "RESUMED" -> {
        debug("RESUMED: session restored, seq=$liveSeq")
        pendingResumeSession = null
        sessionState = sessionState?.copy(seq = liveSeq)
        ready.complete(Unit)
      }
      else -> debug("dispatch $t")
    }
  }

  private fun sendIdentify() {
    val dedupeCap = GatewayCapabilitiesFlags.FLAGS["DEDUPE_USER_OBJECTS"] ?: (1 shl 4)
    val properties = JSONObject(SuperProperties.superProperties.toString())
    val payload =
      JSONObject().apply {
        // Keep capabilities & intents minimal: this connection only sends PRESENCE_UPDATE,
        // avoiding heavy friend-presence/DM traffic and reducing READY burst bandwidth.
        put("capabilities", dedupeCap)
        put("intents", 0)
        put("token", token)
        put("properties", properties)
      }

    debug("sending IDENTIFY")
    send(GatewayOp.IDENTIFY, payload)
  }

  private fun sendResume(session: GatewaySessionState) {
    val payload =
      JSONObject().apply {
        put("token", token)
        put("session_id", session.sessionId)
        put("seq", liveSeq.coerceAtLeast(session.seq))
      }
    debug("sending RESUME session=${session.sessionId} seq=${liveSeq.coerceAtLeast(session.seq)}")
    send(GatewayOp.RESUME, payload)
  }

  private fun startHeartbeat(intervalMs: Long) {
    stopHeartbeat()
    debug("heartbeat every ${intervalMs}ms")
    val firstDelay = (intervalMs * Random.nextDouble()).toLong()
    heartbeatJob = scope.launch {
      delay(firstDelay)
      if (wsSession != null) {
        sendHeartbeat()
        while (isActive) {
          delay(intervalMs)
          sendHeartbeat()
        }
      }
    }
  }

  private fun sendHeartbeat(force: Boolean = false) {
    if (!force && !lastAck) {
      debug("zombie connection; closing 4009")
      forceClose(4009, "heartbeat ack missed")
      return
    }
    lastAck = false
    lastHeartbeatAt = System.currentTimeMillis()
    val seq = if (liveSeq > 0) liveSeq else null
    send(GatewayOp.HEARTBEAT, seq)
    debug("heartbeat dispatched seq=$seq")
  }

  private fun stopHeartbeat() {
    heartbeatJob?.cancel()
    heartbeatJob = null
  }

  private fun forceClose(code: Int, reason: String) {
    scope.launch { wsSession?.close(code, reason) }
  }

  private fun handleClose(reason: String, code: Int) {
    if (closed) return
    closed = true
    stopHeartbeat()
    helloTimerJob?.cancel()

    val fatal = code in NON_RESUMABLE_CLOSE_CODES
    val snapshot = sessionState?.copy(seq = liveSeq)
    if (fatal) sessionState = null
    wsSession = null

    val resumable = !fatal && snapshot != null
    onClose?.invoke(
      GatewayCloseInfo(code = code, reason = reason, resumable = resumable, session = snapshot)
    )
    debug("close code=$code reason=$reason resumable=$resumable")
  }

  private fun debug(msg: String) {
    Timber.tag(TAG).v(msg)
    onDebug?.invoke(msg)
  }
}
