package vex.sonance.app.ui.screens.settings

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import timber.log.Timber
import vex.sonance.app.constants.DiscordActivityButton1CustomUrlKey
import vex.sonance.app.constants.DiscordActivityButton1EnabledKey
import vex.sonance.app.constants.DiscordActivityButton1LabelKey
import vex.sonance.app.constants.DiscordActivityButton1UrlSourceKey
import vex.sonance.app.constants.DiscordActivityButton2CustomUrlKey
import vex.sonance.app.constants.DiscordActivityButton2EnabledKey
import vex.sonance.app.constants.DiscordActivityButton2LabelKey
import vex.sonance.app.constants.DiscordActivityButton2UrlSourceKey
import vex.sonance.app.constants.DiscordActivityTypeKey
import vex.sonance.app.constants.DiscordLargeImageCustomUrlKey
import vex.sonance.app.constants.DiscordLargeImageTypeKey
import vex.sonance.app.constants.DiscordShowWhenPausedKey
import vex.sonance.app.constants.DiscordSmallImageCustomUrlKey
import vex.sonance.app.constants.DiscordSmallImageTypeKey
import vex.sonance.app.constants.DiscordTokenKey
import vex.sonance.app.constants.EnableDiscordRPCKey
import vex.sonance.app.db.entities.Song
import vex.sonance.app.discord.DiscordOAuthRepository
import vex.sonance.app.discord.DiscordPresenceRateGuard
import vex.sonance.app.discord.DiscordSocialPresenceClient
import vex.sonance.app.discord.PresenceDispatchDecision
import vex.sonance.app.utils.DiscordImageResolver
import vex.sonance.app.utils.DiscordRPC
import vex.sonance.app.utils.dataStore

/**
 * Coordinates Discord Rich Presence updates, Gateway reconnect backoff, network recovery, and
 * preference-driven live refreshes across playback changes.
 */
object DiscordPresenceManager {
  private const val LOG_TAG = "DiscordPresenceManager"
  private const val IMAGE_RESOLUTION_TIMEOUT_MS = 8_000L
  private const val STOP_TIMEOUT_MS = 5_000L
  private const val WATCHDOG_INTERVAL_MS = 45_000L
  private const val DRIFT_RESYNC_THRESHOLD_MS = 15_000L
  private const val MAX_BACKOFF_MS = 120_000L
  private const val FAILED_REFRESH_LOCKOUT_MS = 60_000L

  private val WATCHED_PREF_KEYS: List<Preferences.Key<*>> =
    listOf(
      EnableDiscordRPCKey,
      DiscordTokenKey,
      DiscordActivityTypeKey,
      DiscordShowWhenPausedKey,
      DiscordLargeImageTypeKey,
      DiscordLargeImageCustomUrlKey,
      DiscordSmallImageTypeKey,
      DiscordSmallImageCustomUrlKey,
      DiscordActivityButton1LabelKey,
      DiscordActivityButton1EnabledKey,
      DiscordActivityButton1UrlSourceKey,
      DiscordActivityButton1CustomUrlKey,
      DiscordActivityButton2LabelKey,
      DiscordActivityButton2EnabledKey,
      DiscordActivityButton2UrlSourceKey,
      DiscordActivityButton2CustomUrlKey,
    )

  private val started = AtomicBoolean(false)
  private val updateGeneration = AtomicLong(0L)
  private val rpcMutex = Mutex()
  private val rateGuard = DiscordPresenceRateGuard()
  private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private var scope: CoroutineScope? = null
  private var refreshJob: Job? = null
  private var retryJob: Job? = null
  private var watchdogJob: Job? = null
  private var prefsObserverJob: Job? = null
  private var lifecycleObserver: LifecycleEventObserver? = null
  private var networkCallback: ConnectivityManager.NetworkCallback? = null
  private var rpcInstance: DiscordRPC? = null
  private var rpcToken: String? = null

  private var lastStartContext: Context? = null
  private var lastToken: String? = null
  private var lastSongProvider: (() -> Song?)? = null
  private var lastPositionProvider: (() -> Long)? = null
  private var lastIsPausedProvider: (() -> Boolean)? = null
  private var consecutiveFailures = 0
  private var nextAllowedRetryAtMs = 0L
  @Volatile private var fatalAuthFailure = false
  @Volatile private var pendingFollowUpRefresh = false
  private var lastFailedRefreshDueToParams = 0L

  @Volatile
  var lastErrorMessage: String? = null
    private set

  private val lastRpcStartTimeState = MutableStateFlow<Long?>(null)
  val lastRpcStartTimeFlow = lastRpcStartTimeState.asStateFlow()
  val lastRpcStartTime: Long?
    get() = lastRpcStartTimeState.value

  private val lastRpcEndTimeState = MutableStateFlow<Long?>(null)
  val lastRpcEndTimeFlow = lastRpcEndTimeState.asStateFlow()
  val lastRpcEndTime: Long?
    get() = lastRpcEndTimeState.value

  fun setLastRpcTimestamps(start: Long?, end: Long?) {
    lastRpcStartTimeState.value = start
    lastRpcEndTimeState.value = end
  }

  fun start(
    context: Context,
    token: String,
    songProvider: () -> Song?,
    positionProvider: () -> Long,
    isPausedProvider: () -> Boolean,
  ) {
    val appContext = context.applicationContext
    val tokenChanged = lastToken != null && lastToken != token
    lastStartContext = appContext
    lastToken = token
    lastSongProvider = songProvider
    lastPositionProvider = positionProvider
    lastIsPausedProvider = isPausedProvider
    if (tokenChanged) resetRetryState()

    if (!started.getAndSet(true)) {
      resetRetryState()
      scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
      attachLifecycleObserver()
      attachDisconnectListener()
      registerNetworkRecoveryCallback(appContext)
      startPreferenceAutoRefresh(appContext)
      startKeepAliveWatchdog()
    }

    requestProviderUpdate()
  }

  fun restart(): Boolean {
    if (fatalAuthFailure) {
      Timber.tag(LOG_TAG).w("presence refresh skipped until Discord token is refreshed")
      return false
    }
    val nowMs = System.currentTimeMillis()
    val rateLimitCooldown = rateGuard.remainingRateLimitCooldownMs(nowMs)
    if (rateLimitCooldown > 0L) {
      scheduleAutoRetry(rateLimitCooldown)
      return true
    }
    // New playback events should not wait on a stale transient error backoff.
    nextAllowedRetryAtMs = 0L
    return requestProviderUpdate()
  }

  fun resetFailureCount() {
    resetRetryState()
  }

  suspend fun updatePresence(
    context: Context,
    token: String,
    song: Song?,
    positionMs: Long,
    isPaused: Boolean,
  ): Boolean {
    fatalAuthFailure = false
    nextAllowedRetryAtMs = 0L
    pendingFollowUpRefresh = false
    refreshJob?.cancel()
    refreshJob = null
    return executePresenceUpdate(
      context = context,
      token = token,
      song = song,
      positionMs = positionMs,
      isPaused = isPaused,
      generation = updateGeneration.incrementAndGet(),
      requestedDebounceMs = 0L,
      bypassLocalThrottle = true,
    )
  }

  suspend fun updateNow(
    context: Context,
    token: String,
    song: Song?,
    positionMs: Long,
    isPaused: Boolean,
  ): Boolean =
    updatePresence(
      context = context,
      token = token,
      song = song,
      positionMs = positionMs,
      isPaused = isPaused,
    )

  /**
   * Clears active Discord status without tearing down the WebSocket so resuming playback sends a
   * tiny PRESENCE_UPDATE frame instead of re-downloading READY.
   */
  fun clearActivity() {
    if (!started.get()) return
    updateGeneration.incrementAndGet()
    refreshJob?.cancel()
    refreshJob = null
    setLastRpcTimestamps(null, null)

    val activeRpc = rpcInstance ?: return
    scope?.launch {
      rpcMutex.withLock {
        runCatching { withTimeout(STOP_TIMEOUT_MS) { activeRpc.stopActivity() } }
          .onSuccess { rateGuard.recordCleared(System.currentTimeMillis()) }
          .onFailure { Timber.tag(LOG_TAG).v(it, "clearActivity failed") }
      }
    }
  }

  fun stop() {
    if (!started.getAndSet(false)) return

    updateGeneration.incrementAndGet()
    pendingFollowUpRefresh = false
    rateGuard.reset()
    DiscordSocialPresenceClient.setOnUnexpectedDisconnectListener(null)
    unregisterNetworkRecoveryCallback(lastStartContext)
    cancelBackgroundJobs()
    detachLifecycleObserver()

    val rpcToClose = rpcInstance
    rpcInstance = null
    rpcToken = null
    setLastRpcTimestamps(null, null)

    if (rpcToClose != null) {
      cleanupScope.launch {
        rpcMutex.withLock {
          // Do not tear down a newer session if start() ran before cleanup acquired the mutex.
          if (started.get()) return@withLock
          runCatching {
            withTimeout(STOP_TIMEOUT_MS) {
              rpcToClose.stopActivity()
              rpcToClose.closeRPC()
            }
          }
            .onFailure { Timber.tag(LOG_TAG).v(it, "stop cleanup failed or timed out") }
        }
      }
    }

    Timber.tag(LOG_TAG).d("stopped")
  }

  fun isRunning(): Boolean = started.get()

  private suspend fun executePresenceUpdate(
    context: Context,
    token: String,
    song: Song?,
    positionMs: Long,
    isPaused: Boolean,
    generation: Long,
    requestedDebounceMs: Long = 0L,
    bypassLocalThrottle: Boolean = false,
  ): Boolean =
    withContext(Dispatchers.IO) {
      val appContext = context.applicationContext
      val songId = song?.song?.id

      val preDecision =
        rateGuard.evaluate(
          nowMs = System.currentTimeMillis(),
          songId = songId,
          isPaused = isPaused,
          positionMs = positionMs,
          isConnected = DiscordSocialPresenceClient.isConnected,
          requestedDebounceMs = requestedDebounceMs,
          bypassLocalThrottle = bypassLocalThrottle,
        )
      when (preDecision) {
        PresenceDispatchDecision.SkipDuplicate -> {
          Timber.tag(LOG_TAG).d("skipped duplicate presence update for song=%s", song?.song?.title)
          return@withContext true
        }
        is PresenceDispatchDecision.Delay -> {
          Timber.tag(LOG_TAG)
            .d("throttling presence update by %dms to respect Gateway rate limits", preDecision.waitMs)
          delay(preDecision.waitMs)
        }
        PresenceDispatchDecision.SendNow -> Unit
      }

      var effectiveSong = song
      var effectivePositionMs = positionMs
      var effectivePaused = isPaused

      rpcMutex.withLock {
        if (generation != updateGeneration.get()) {
          Timber.tag(LOG_TAG).d("skipped stale presence update")
          return@withLock true
        }
        pendingFollowUpRefresh = false

        if (!bypassLocalThrottle) {
          readPlaybackSnapshot()?.let { (liveSong, livePosMs, livePaused) ->
            effectiveSong = liveSong
            effectivePositionMs = livePosMs
            effectivePaused = livePaused
          }
        }

        val lockDecision =
          rateGuard.evaluate(
            nowMs = System.currentTimeMillis(),
            songId = effectiveSong?.song?.id,
            isPaused = effectivePaused,
            positionMs = effectivePositionMs,
            isConnected = DiscordSocialPresenceClient.isConnected,
            requestedDebounceMs = 0L,
            bypassLocalThrottle = bypassLocalThrottle,
          )
        if (lockDecision is PresenceDispatchDecision.SkipDuplicate) {
          Timber.tag(LOG_TAG)
            .d("skipped duplicate presence update inside lock for song=%s", effectiveSong?.song?.title)
          return@withLock true
        }

        try {
          val activeToken = DiscordOAuthRepository.getValidAccessToken(appContext) ?: token
          if (activeToken.isBlank()) {
            lastErrorMessage = "Token Discord kosong"
            Timber.tag(LOG_TAG).w("updatePresence skipped because token is missing")
            return@withLock false
          }

          if (effectiveSong == null) {
            if (DiscordSocialPresenceClient.isConnected || lastRpcStartTime != null) {
              getOrCreateRpc(appContext, activeToken).stopActivity()
              rateGuard.recordCleared(System.currentTimeMillis())
            } else {
              // Pre-warm the Gateway session once on app launch so first track plays immediately.
              DiscordSocialPresenceClient.warmUp(activeToken)
            }
            setLastRpcTimestamps(null, null)
            consecutiveFailures = 0
            lastErrorMessage = null
            Timber.tag(LOG_TAG).d("cleared presence because no song is active")
            return@withLock true
          }

          resolveSongImagesWithTimeout(appContext, effectiveSong)
          if (generation != updateGeneration.get()) {
            Timber.tag(LOG_TAG).d("skipped stale presence update after image resolution")
            return@withLock true
          }

          val rpc = getOrCreateRpc(appContext, activeToken)
          val result =
            rpc.updateSong(
              song = effectiveSong,
              currentPlaybackTimeMillis = effectivePositionMs,
              isPaused = effectivePaused,
            )
          if (result.isSuccess) {
            rateGuard.recordSent(
              nowMs = System.currentTimeMillis(),
              songId = effectiveSong.song.id,
              isPaused = effectivePaused,
              positionMs = effectivePositionMs,
            )
            resetRetryState()
            retryJob?.cancel()
            lastErrorMessage = null
            updateLastTimestamps(
              song = effectiveSong,
              positionMs = effectivePositionMs,
              isPaused = effectivePaused,
            )
            Timber.tag(LOG_TAG)
              .d("updated presence song=%s paused=%s", effectiveSong.song.title, effectivePaused)
            true
          } else {
            val failure = result.exceptionOrNull()
            recordFailureAndScheduleRetry(failure?.message ?: "Gagal mengirim status ke Gateway")
            Timber.tag(LOG_TAG)
              .w(failure, "updatePresence returned failure consecutive=%d", consecutiveFailures)
            false
          }
        } catch (error: CancellationException) {
          throw error
        } catch (error: Exception) {
          recordFailureAndScheduleRetry(error.message ?: error.javaClass.simpleName)
          Timber.tag(LOG_TAG).e(error, "updatePresence failed consecutive=%d", consecutiveFailures)
          false
        }
      }
    }

  private suspend fun resolveSongImagesWithTimeout(appContext: Context, song: Song) {
    runCatching {
      withTimeout(IMAGE_RESOLUTION_TIMEOUT_MS) {
        DiscordImageResolver.resolveImagesForSong(appContext, song)
      }
    }
      .onFailure { Timber.tag(LOG_TAG).v(it, "image resolution for presence failed or timed out") }
  }

  private suspend fun getOrCreateRpc(context: Context, token: String): DiscordRPC {
    val activeToken = DiscordOAuthRepository.getValidAccessToken(context) ?: token
    if (rpcInstance == null || rpcToken != activeToken) {
      runCatching { rpcInstance?.stopActivity() }
        .onFailure { Timber.tag(LOG_TAG).v(it, "failed to stop previous activity") }
      runCatching { rpcInstance?.closeRPC() }
        .onFailure { Timber.tag(LOG_TAG).v(it, "failed to close previous RPC instance") }

      rpcInstance = DiscordRPC(context.applicationContext, activeToken)
      rpcToken = activeToken
    }
    return rpcInstance ?: error("Discord RPC instance was not created")
  }

  private fun attachLifecycleObserver() {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_DESTROY) stop()
    }
    lifecycleObserver = observer
    CoroutineScope(Dispatchers.Main).launch {
      ProcessLifecycleOwner.get().lifecycle.addObserver(observer)
    }
  }

  private fun detachLifecycleObserver() {
    val observer = lifecycleObserver ?: return
    lifecycleObserver = null
    CoroutineScope(Dispatchers.Main).launch {
      ProcessLifecycleOwner.get().lifecycle.removeObserver(observer)
    }
  }

  private fun attachDisconnectListener() {
    DiscordSocialPresenceClient.setOnUnexpectedDisconnectListener { fatalAuth, rateLimited ->
      if (!started.get()) return@setOnUnexpectedDisconnectListener
      rateGuard.clearSnapshot()
      if (fatalAuth) {
        fatalAuthFailure = true
        lastErrorMessage = "Sesi Discord ditolak (perlu login ulang)"
      } else if (rateLimited) {
        val nowMs = System.currentTimeMillis()
        rateGuard.recordRateLimitPenalty(nowMs)
        nextAllowedRetryAtMs =
          maxOf(nextAllowedRetryAtMs, nowMs + DiscordPresenceRateGuard.RATE_LIMIT_PENALTY_MS)
        lastErrorMessage = "Discord membatasi laju status sementara (jeda otomatis 60 detik)"
        Timber.tag(LOG_TAG).w("Gateway closed due to rate limit (4008); pausing 60s")
        scheduleAutoRetry(DiscordPresenceRateGuard.RATE_LIMIT_PENALTY_MS)
      } else {
        Timber.tag(LOG_TAG).d("Gateway disconnected unexpectedly; scheduling auto-reconnect")
        scheduleAutoRetry(1_800L)
      }
    }
  }

  private fun registerNetworkRecoveryCallback(appContext: Context) {
    val cm =
      appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
    val callback =
      object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
          if (!started.get() || fatalAuthFailure) return
          val needsRecovery =
            !DiscordSocialPresenceClient.isConnected ||
              lastErrorMessage != null ||
              consecutiveFailures > 0
          if (!needsRecovery) return

          Timber.tag(LOG_TAG).d("Network available; scheduling Discord RPC auto-recovery")
          consecutiveFailures = 0
          nextAllowedRetryAtMs = 0L
          scheduleAutoRetry(600L)
        }
      }
    val request =
      NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build()
    runCatching {
      cm.registerNetworkCallback(request, callback)
      networkCallback = callback
    }
      .onFailure {
        Timber.tag(LOG_TAG).v(it, "Failed to register network callback for Discord RPC")
      }
  }

  private fun unregisterNetworkRecoveryCallback(appContext: Context?) {
    val callback = networkCallback ?: return
    networkCallback = null
    val cm =
      appContext?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
    runCatching { cm.unregisterNetworkCallback(callback) }
  }

  private fun startKeepAliveWatchdog() {
    watchdogJob?.cancel()
    val activeScope = scope ?: return
    watchdogJob = activeScope.launch {
      while (isActive && started.get()) {
        delay(WATCHDOG_INTERVAL_MS)
        if (!started.get() || fatalAuthFailure) continue
        if (System.currentTimeMillis() < nextAllowedRetryAtMs) continue
        val (song, posMs, isPaused) = readPlaybackSnapshot() ?: continue
        if (song == null || isPaused) continue

        val disconnected = !DiscordSocialPresenceClient.isConnected
        val expectedStartMs = System.currentTimeMillis() - posMs.coerceAtLeast(0L)
        val recordedStartMs = lastRpcStartTime
        val timestampDrifted =
          recordedStartMs == null ||
            abs(recordedStartMs - expectedStartMs) > DRIFT_RESYNC_THRESHOLD_MS

        if (disconnected || timestampDrifted || lastErrorMessage != null) {
          Timber.tag(LOG_TAG)
            .d(
              "Watchdog resync (disconnected=%s drifted=%s err=%s)",
              disconnected,
              timestampDrifted,
              lastErrorMessage != null,
            )
          requestProviderUpdate()
        }
      }
    }
  }

  private fun startPreferenceAutoRefresh(appContext: Context) {
    prefsObserverJob?.cancel()
    val activeScope = scope ?: return
    prefsObserverJob = activeScope.launch {
      appContext.dataStore.data
        .map { prefs -> WATCHED_PREF_KEYS.map { key -> prefs[key] } }
        .distinctUntilChanged()
        .drop(1)
        .collect { values ->
          delay(350)
          val rpcEnabled = values.getOrNull(0) as? Boolean ?: true
          val newToken = (values.getOrNull(1) as? String).orEmpty().trim()
          if (!rpcEnabled || newToken.isBlank()) {
            stop()
            return@collect
          }
          if (lastToken != newToken) {
            lastToken = newToken
          }
          if (started.get()) {
            resetRetryState()
            requestProviderUpdate()
          }
        }
    }
  }

  private fun cancelBackgroundJobs() {
    watchdogJob?.cancel()
    watchdogJob = null
    retryJob?.cancel()
    retryJob = null
    prefsObserverJob?.cancel()
    prefsObserverJob = null
    refreshJob?.cancel()
    refreshJob = null
    scope?.cancel()
    scope = null
  }

  private fun resetRetryState() {
    consecutiveFailures = 0
    nextAllowedRetryAtMs = 0L
    fatalAuthFailure = false
  }

  private fun recordFailureAndScheduleRetry(message: String) {
    consecutiveFailures++
    lastErrorMessage = message
    if (fatalAuthFailure) return
    val backoffMs = minOf(MAX_BACKOFF_MS, 2_000L shl (consecutiveFailures - 1).coerceIn(0, 6))
    nextAllowedRetryAtMs = System.currentTimeMillis() + backoffMs
    scheduleAutoRetry(backoffMs)
  }

  private fun scheduleAutoRetry(delayMs: Long) {
    if (!started.get() || fatalAuthFailure) return
    val activeScope = scope ?: return
    retryJob?.cancel()
    retryJob = activeScope.launch {
      delay(delayMs.coerceAtLeast(300L))
      if (started.get() && !fatalAuthFailure) {
        requestProviderUpdate()
      }
    }
  }

  private suspend fun readPlaybackSnapshot(): Triple<Song?, Long, Boolean>? {
    val songProv = lastSongProvider ?: return null
    val posProv = lastPositionProvider ?: return null
    val pausedProv = lastIsPausedProvider ?: return null
    return withContext(Dispatchers.Main.immediate) {
      Triple(songProv(), posProv(), pausedProv())
    }
  }

  private fun requestProviderUpdate(): Boolean {
    val now = System.currentTimeMillis()
    val context = lastStartContext
    val token = lastToken
    val songProvider = lastSongProvider
    val positionProvider = lastPositionProvider
    val isPausedProvider = lastIsPausedProvider

    if (
      context == null ||
        token == null ||
        songProvider == null ||
        positionProvider == null ||
        isPausedProvider == null
    ) {
      if (now - lastFailedRefreshDueToParams < FAILED_REFRESH_LOCKOUT_MS) {
        Timber.tag(LOG_TAG).w("presence refresh skipped during missing-params lockout")
      } else {
        lastFailedRefreshDueToParams = now
        Timber.tag(LOG_TAG).w("presence refresh skipped because start parameters are missing")
      }
      return false
    }

    val activeScope = scope ?: return false
    if (refreshJob?.isActive == true) {
      // Coalesce rapid ExoPlayer events instead of canceling and resetting the debounce wait.
      pendingFollowUpRefresh = true
      return true
    }

    val generation = updateGeneration.incrementAndGet()
    pendingFollowUpRefresh = false
    val debounceMs =
      if (DiscordSocialPresenceClient.isConnected && lastRpcStartTime != null) {
        DiscordPresenceRateGuard.TRACK_CHANGE_DEBOUNCE_MS
      } else {
        0L
      }
    refreshJob = activeScope.launch {
      try {
        val (song, positionMs, isPaused) =
          withContext(Dispatchers.Main.immediate) {
            Triple(songProvider(), positionProvider(), isPausedProvider())
          }
        executePresenceUpdate(
          context = context,
          token = token,
          song = song,
          positionMs = positionMs,
          isPaused = isPaused,
          generation = generation,
          requestedDebounceMs = debounceMs,
        )
      } catch (error: CancellationException) {
        throw error
      } catch (error: Exception) {
        Timber.tag(LOG_TAG).e(error, "provider presence refresh failed")
        recordFailureAndScheduleRetry(error.message ?: error.javaClass.simpleName)
      } finally {
        refreshJob = null
        if (pendingFollowUpRefresh && started.get() && !fatalAuthFailure) {
          pendingFollowUpRefresh = false
          requestProviderUpdate()
        }
      }
    }
    return true
  }

  private fun updateLastTimestamps(song: Song, positionMs: Long, isPaused: Boolean) {
    val durationMs = song.song.duration.takeIf { it > 0 }?.toLong()?.times(1000L)
    if (isPaused || durationMs == null) {
      setLastRpcTimestamps(null, null)
      return
    }
    val startMs = System.currentTimeMillis() - positionMs.coerceAtLeast(0L)
    setLastRpcTimestamps(startMs, startMs + durationMs)
  }
}
