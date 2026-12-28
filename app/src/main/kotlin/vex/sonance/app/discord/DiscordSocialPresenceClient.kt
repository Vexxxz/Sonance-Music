package vex.sonance.app.discord

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

/** Manages the singleton Gateway connection used to publish and clear Discord Rich Presence. */
object DiscordSocialPresenceClient {
  private val FATAL_AUTH_CLOSE_CODES = setOf(4004, 4010, 4011, 4012, 4013, 4014)
  private const val RATE_LIMITED_CLOSE_CODE = 4008

  private val mutex = Mutex()
  private val callbackScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var gateway: GatewayClient? = null
  private var scope: CoroutineScope? = null
  private var activeToken: String? = null
  private var savedResumeSession: GatewaySessionState? = null
  private var savedResumeToken: String? = null
  @Volatile private var onUnexpectedDisconnect: ((fatalAuth: Boolean, rateLimited: Boolean) -> Unit)? =
    null

  val isStarted: Boolean
    get() = activeToken != null

  val isConnected: Boolean
    get() = gateway?.isConnected == true

  fun setOnUnexpectedDisconnectListener(
    listener: ((fatalAuth: Boolean, rateLimited: Boolean) -> Unit)?
  ) {
    onUnexpectedDisconnect = listener
  }

  suspend fun warmUp(accessToken: String): Result<Unit> =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        val token = accessToken.trim()
        if (token.isBlank()) {
          return@withLock Result.failure(
            IllegalArgumentException("Discord access token is missing")
          )
        }
        ensureConnected(token)
      }
    }

  suspend fun updatePresence(
    accessToken: String,
    activity: DiscordPresenceActivity,
  ): Result<Unit> =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        val token = accessToken.trim()
        if (token.isBlank()) {
          return@withLock Result.failure(
            IllegalArgumentException("Discord access token is missing")
          )
        }

        val (connectResult, presenceJson) =
          coroutineScope {
            val connectJob = async { ensureConnected(token) }
            val payloadJob = async { buildPresencePayload(token, activity) }
            val conn = connectJob.await()
            if (conn.isFailure) {
              payloadJob.cancel()
              conn to null
            } else {
              conn to payloadJob.await()
            }
          }
        if (connectResult.isFailure || presenceJson == null) return@withLock connectResult

        var sent = gateway?.sendPresenceUpdate(presenceJson) ?: false
        if (!sent) {
          resetGatewayState(clearAssetCache = false)
          val reconnectResult = ensureConnected(token)
          if (reconnectResult.isFailure) return@withLock reconnectResult
          sent = gateway?.sendPresenceUpdate(presenceJson) ?: false
        }
        if (!sent) {
          return@withLock Result.failure(Exception("Failed to send presence update"))
        }
        Result.success(Unit)
      }
    }

  suspend fun clearPresence(accessToken: String? = null): Result<Unit> =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        var currentGateway = gateway
        if (currentGateway == null && !accessToken.isNullOrBlank()) {
          ensureConnected(accessToken)
          currentGateway = gateway
        }
        currentGateway ?: return@withLock Result.failure(Exception("Not connected"))

        val emptyPayload =
          JSONObject().apply {
            put("activities", JSONArray())
            put("afk", false)
            put("since", JSONObject.NULL)
            put("status", "online")
          }
        currentGateway.sendPresenceUpdate(emptyPayload)
        Result.success(Unit)
      }
    }

  suspend fun close(): Result<Unit> =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        resetGatewayState(clearAssetCache = true)
        Result.success(Unit)
      }
    }

  private suspend fun ensureConnected(token: String): Result<Unit> {
    if (activeToken == token && gateway?.isConnected == true) return Result.success(Unit)

    val existingSession = if (savedResumeToken == token) gateway?.currentSession else null
    resetGatewayState(clearAssetCache = false)
    val resumeCandidate = existingSession ?: savedResumeSession.takeIf { savedResumeToken == token }

    val newScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val newGateway = GatewayClient()
    newGateway.onClose = { info ->
      val fatalAuth = info.code in FATAL_AUTH_CLOSE_CODES
      val rateLimited = info.code == RATE_LIMITED_CLOSE_CODE
      callbackScope.launch {
        val wasActive = mutex.withLock {
          if (gateway === newGateway) {
            gateway = null
            activeToken = null
            if (info.resumable && !fatalAuth && !rateLimited && info.session != null) {
              savedResumeSession = info.session
              savedResumeToken = token
            } else {
              savedResumeSession = null
              savedResumeToken = null
            }
            true
          } else {
            false
          }
        }
        if (wasActive) {
          onUnexpectedDisconnect?.invoke(fatalAuth, rateLimited)
        }
      }
    }

    val connectResult =
      runCatching {
        newGateway.connect(token, resumeSession = resumeCandidate)
        scope = newScope
        gateway = newGateway
        activeToken = token
        savedResumeSession = null
        savedResumeToken = token
      }
        .onFailure {
          if (resumeCandidate != null) {
            savedResumeSession = null
            savedResumeToken = null
          }
          newGateway.onClose = null
          newGateway.disconnect()
        }

    // If session RESUME failed (expired session or stale resumeGatewayUrl), retry once cleanly with fresh IDENTIFY.
    if (connectResult.isFailure && resumeCandidate != null) {
      return ensureConnected(token)
    }
    return connectResult
  }

  private fun resetGatewayState(clearAssetCache: Boolean) {
    gateway?.onClose = null
    gateway?.disconnect()
    gateway = null
    scope?.cancel()
    scope = null
    activeToken = null
    if (clearAssetCache) {
      savedResumeSession = null
      savedResumeToken = null
      DiscordAssetRegistrar.clearCache()
    }
  }

  private suspend fun buildPresencePayload(
    token: String,
    activity: DiscordPresenceActivity,
  ): JSONObject {
    val (resolvedLarge, resolvedSmall) =
      withTimeoutOrNull(3_200L) {
        DiscordAssetRegistrar.resolveImages(
          accessToken = token,
          largeImage = activity.assets.largeImage,
          smallImage = activity.assets.smallImage,
        )
      } ?: (null to null)

    val activityJson = buildActivityJson(activity, resolvedLarge, resolvedSmall)
    val activities = JSONArray().apply { put(activityJson) }

    return JSONObject().apply {
      put("activities", activities)
      put("afk", false)
      put("since", JSONObject.NULL)
      put("status", activity.onlineStatus.toGatewayStatus())
    }
  }

  private fun buildActivityJson(
    activity: DiscordPresenceActivity,
    resolvedLarge: String?,
    resolvedSmall: String?,
  ): JSONObject =
    JSONObject().apply {
      put("name", activity.name ?: "Sonance")
      put("type", activity.type.nativeValue)
      put("status_display_type", activity.statusDisplayType.nativeValue)
      activity.details?.let { put("details", it) }
      activity.state?.let { put("state", it) }
      put("application_id", activity.applicationId.toString())

      buildTimestampsJson(activity.timestamps)?.let { put("timestamps", it) }
      buildAssetsJson(activity.assets, resolvedLarge, resolvedSmall)?.let { put("assets", it) }
      applyButtons(this, activity.buttons)

      put("platform", "android")
    }

  private fun buildTimestampsJson(timestamps: DiscordPresenceTimestamps): JSONObject? =
    JSONObject()
      .apply {
        timestamps.startMs?.let { put("start", it) }
        timestamps.endMs?.let { put("end", it) }
      }
      .takeIf { it.length() > 0 }

  private fun buildAssetsJson(
    assets: DiscordPresenceAssets,
    resolvedLarge: String?,
    resolvedSmall: String?,
  ): JSONObject? =
    JSONObject()
      .apply {
        resolvedLarge?.let { put("large_image", it) }
        assets.largeText?.let { put("large_text", it) }
        resolvedSmall?.let { put("small_image", it) }
        assets.smallText?.let { put("small_text", it) }
      }
      .takeIf { it.length() > 0 }

  private fun applyButtons(target: JSONObject, buttons: List<DiscordPresenceButton>) {
    if (buttons.isEmpty()) return
    val labels = JSONArray()
    val urls = JSONArray()
    for (button in buttons.take(2)) {
      labels.put(button.label)
      urls.put(button.url)
    }
    target.put("buttons", labels)
    target.put("metadata", JSONObject().apply { put("button_urls", urls) })
  }

  private fun DiscordOnlineStatus.toGatewayStatus(): String =
    when (this) {
      DiscordOnlineStatus.Idle -> "idle"
      DiscordOnlineStatus.Dnd -> "dnd"
      else -> "online"
    }
}
