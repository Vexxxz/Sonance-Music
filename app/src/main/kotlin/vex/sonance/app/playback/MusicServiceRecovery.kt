package vex.sonance.app.playback

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.decoder.DecoderInputBuffer
import androidx.media3.exoplayer.ExoPlayer
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import vex.sonance.app.constants.AudioQuality
import vex.sonance.app.constants.AutoSkipNextOnErrorKey
import vex.sonance.app.utils.InnerTubeXResolver
import vex.sonance.app.utils.YTPlayerUtils
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get
import vex.sonance.app.utils.isLocalMediaId
import vex.sonance.app.utils.reportException

/**
 * Classifies ExoPlayer playback failures (expired URLs, 416 range errors, page reloads, audio
 * renderer errors, network loss) and orchestrates bounded retry/cache-eviction recovery.
 */
@androidx.annotation.OptIn(UnstableApi::class)
internal class MusicServiceRecovery(
  private val context: Context,
  private val scope: CoroutineScope,
  private val playerProvider: () -> ExoPlayer,
  private val isPlayerInitialized: () -> Boolean,
  private val hasAudioFocus: () -> Boolean,
  private val isCasting: () -> Boolean,
  private val isNetworkConnected: () -> Boolean,
  private val isCarConnected: () -> Boolean,
  private val currentAudioQuality: () -> AudioQuality,
  private val playerCache: SimpleCache,
  private val songUrlCache: ConcurrentHashMap<String, ResolvedStream>,
  val waitingForNetworkConnection: MutableStateFlow<Boolean>,
  private val extensionResolvedMediaIds: MutableSet<String> = ConcurrentHashMap.newKeySet(),
  private val attemptingExtensionMediaIds: MutableSet<String> = ConcurrentHashMap.newKeySet(),
  private val bypassExtensionForFallback: MutableSet<String> = ConcurrentHashMap.newKeySet(),
  private val excludeFailingExtensionSource: (String) -> Boolean = { false },
) {
  private var consecutivePlaybackErr = 0
  private var retryJob: Job? = null
  private var retryCount = 0
  private val retryCountByMediaId = mutableMapOf<String, Int>()
  private val extensionRetryCountByMediaId = ConcurrentHashMap<String, Int>()
  private val cleanCacheRetriedMediaIds = ConcurrentHashMap.newKeySet<String>()
  private val recentlyFailedSongs = mutableSetOf<String>()
  private var failedSongsClearJob: Job? = null

  fun onPlaybackReady(mediaId: String?) {
    consecutivePlaybackErr = 0
    retryCount = 0
    waitingForNetworkConnection.value = false
    retryJob?.cancel()
    if (mediaId != null) {
      retryCountByMediaId.remove(mediaId)
      extensionRetryCountByMediaId.remove(mediaId)
      attemptingExtensionMediaIds.remove(mediaId)
      cleanCacheRetriedMediaIds.remove(mediaId)
      recentlyFailedSongs.remove(mediaId)
      Timber.tag(TAG).d("Playback successful for %s, reset retry count", mediaId)
    }
  }

  fun onNetworkRestored() {
    if (waitingForNetworkConnection.value) {
      triggerRetry()
    }
  }

  fun handlePlayerError(error: PlaybackException) {
    if (!isPlayerInitialized()) {
      Timber.tag(TAG).e(error, "Player error occurred but player not initialized")
      return
    }

    val player = playerProvider()
    val mediaId = player.currentMediaItem?.mediaId
    Timber.tag(TAG)
      .w(error, "Player error for %s: code=%d msg=%s", mediaId, error.errorCode, error.message)
    if (error.message?.contains("fallback", ignoreCase = true) != true) {
      reportException(error)
    }

    if (mediaId != null && (retryCountByMediaId[mediaId] ?: 0) >= MAX_RETRY_PER_SONG) {
      if (
        !mediaId.isLocalMediaId() &&
          isNetworkConnected() &&
          extensionResolvedMediaIds.contains(mediaId) &&
          !bypassExtensionForFallback.contains(mediaId)
      ) {
        Timber.tag(TAG)
          .w("Song %s exceeded lossless retries, falling back to YouTube stream", mediaId)
        runCatching {
          android.util.Log.w(
            TAG,
            "Song $mediaId exceeded lossless retries (code=${error.errorCode}, msg=${error.message}), falling back to YouTube",
          )
        }
        bypassExtensionForFallback.add(mediaId)
        extensionResolvedMediaIds.remove(mediaId)
        retryCountByMediaId[mediaId] = MAX_RETRY_PER_SONG - 1
        val resetToStart =
          isRangeNotSatisfiableError(error) ||
            hasInsufficientCapacityCause(error) ||
            player.currentPosition <= 1500L
        retryWithCacheClear(mediaId, resetToStart = resetToStart, stopPlayerFirst = true)
        return
      }
      Timber.tag(TAG).w("Song %s has exceeded retry limit, skipping", mediaId)
      markSongAsFailed(mediaId)
      handleFinalFailure()
      return
    }

    if (shouldFallbackFromExtension(mediaId, error)) {
      val nonNullId = mediaId!!
      val resetToStart =
        isRangeNotSatisfiableError(error) ||
          hasInsufficientCapacityCause(error) ||
          player.currentPosition <= 1500L
      val extRetries = extensionRetryCountByMediaId[nonNullId] ?: 0
      val timedOut = isTimeoutError(error)

      if (timedOut || extRetries >= 1 || !extensionResolvedMediaIds.contains(nonNullId)) {
        Timber.tag(TAG)
          .w(
            "Extension/FLAC failed for %s (code=%d, timedOut=%s, extRetries=%d), downgrading to YouTube/Opus",
            nonNullId,
            error.errorCode,
            timedOut,
            extRetries,
          )
        runCatching {
          android.util.Log.w(
            TAG,
            "Extension/FLAC failed for $nonNullId (code=${error.errorCode}, timedOut=$timedOut, extRetries=$extRetries, msg=${error.message}), downgrading to YouTube/Opus",
          )
        }
        bypassExtensionForFallback.add(nonNullId)
        extensionResolvedMediaIds.remove(nonNullId)
        attemptingExtensionMediaIds.remove(nonNullId)
        retryWithCacheClear(nonNullId, resetToStart = resetToStart, stopPlayerFirst = true)
        return
      }

      extensionRetryCountByMediaId[nonNullId] = extRetries + 1
      val isStreamOrCodecCorruption =
        isCodecOrDecodingError(error) || isCacheOrStreamCorruptionError(error)

      if (isStreamOrCodecCorruption && cleanCacheRetriedMediaIds.add(nonNullId)) {
        Timber.tag(TAG)
          .w(
            "FLAC/extension stream hit codec/cache error for %s (code=%d), retrying with clean cache first",
            nonNullId,
            error.errorCode,
          )
        retryWithCacheClear(nonNullId, resetToStart = resetToStart, stopPlayerFirst = true)
        return
      }

      if (excludeFailingExtensionSource(nonNullId)) {
        Timber.tag(TAG)
          .w(
            "FLAC/extension source errored for %s (code=%d), switching to next lossless provider",
            nonNullId,
            error.errorCode,
          )
        runCatching {
          android.util.Log.w(
            TAG,
            "FLAC/extension source errored for $nonNullId (code=${error.errorCode}, msg=${error.message}), switching provider",
          )
        }
        retryWithCacheClear(nonNullId, resetToStart = resetToStart, stopPlayerFirst = true)
        return
      }

      Timber.tag(TAG)
        .w(
          "No alternate lossless provider left for %s (code=%d), falling back to YouTube/Opus",
          nonNullId,
          error.errorCode,
        )
      runCatching {
        android.util.Log.w(
          TAG,
          "No alternate lossless provider left for $nonNullId (code=${error.errorCode}, msg=${error.message}), falling back to YouTube/Opus",
        )
      }
      bypassExtensionForFallback.add(nonNullId)
      extensionResolvedMediaIds.remove(nonNullId)
      attemptingExtensionMediaIds.remove(nonNullId)
      retryWithCacheClear(nonNullId, resetToStart = resetToStart, stopPlayerFirst = true)
      return
    }

    if (mediaId != null) {
      performAggressiveCacheClear(mediaId)
    }

    when {
      isAudioRendererError(error) -> handleAudioRendererError(mediaId)
      isCodecOrDecodingError(error) ->
        retryWithCacheClear(mediaId, resetToStart = true, stopPlayerFirst = true)
      isRangeNotSatisfiableError(error) -> retryWithCacheClear(mediaId, resetToStart = true)
      isCacheOrStreamCorruptionError(error) -> handleExpiredUrlError(mediaId)
      isPageReloadError(error) -> retryWithCacheClear(mediaId, resetToStart = false)
      isExpiredUrlError(error) -> {
        extractHttpErrorUrl(error)?.let { urlStr ->
          Timber.tag(TAG).d("Extracted 403 URL: %s", urlStr)
          InnerTubeXResolver.onRefused(urlStr)
        }
        handleExpiredUrlError(mediaId)
      }
      !isNetworkConnected() -> waitOnNetworkError()
      isNetworkRelatedError(error) ||
        error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED ||
        error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
        retryWithCacheClear(mediaId, resetToStart = false)
      else -> handleFinalFailure()
    }
  }

  private fun waitOnNetworkError() {
    if (waitingForNetworkConnection.value) return
    if (retryCount >= MusicService.MAX_RETRY_COUNT && !isCarConnected()) {
      Timber.tag(TAG)
        .w("Max retry count (%d) reached, stopping playback", MusicService.MAX_RETRY_COUNT)
      stopOnError()
      retryCount = 0
      return
    }

    waitingForNetworkConnection.value = true
    retryJob?.cancel()
    retryJob = scope.launch {
      val delayMs = minOf(3000L * (1 shl retryCount.coerceAtMost(4)), 30000L)
      delay(delayMs)
      if (isNetworkConnected() && waitingForNetworkConnection.value) {
        retryCount++
        triggerRetry()
      }
    }
  }

  private fun triggerRetry() {
    waitingForNetworkConnection.value = false
    retryJob?.cancel()
    val player = playerProvider()
    if (player.currentMediaItem == null) return

    if (retryCount > 3) {
      player.seekTo(player.currentMediaItemIndex, player.currentPosition)
    }
    player.prepare()
    if (player.playWhenReady) {
      player.play()
    }
  }

  private fun skipOnError() {
    val player = playerProvider()
    consecutivePlaybackErr += 2
    val nextWindowIndex = player.nextMediaItemIndex

    if (
      consecutivePlaybackErr <= MusicService.MAX_CONSECUTIVE_ERR && nextWindowIndex != C.INDEX_UNSET
    ) {
      player.seekTo(nextWindowIndex, C.TIME_UNSET)
      player.prepare()
      if (player.playWhenReady || !isCasting()) {
        player.play()
      }
      return
    }

    player.pause()
    consecutivePlaybackErr = 0
  }

  private fun stopOnError() {
    if (isCarConnected()) {
      skipOnError()
      return
    }
    playerProvider().pause()
  }

  private fun handleFinalFailure() {
    if (context.dataStore.get(AutoSkipNextOnErrorKey, false)) {
      skipOnError()
    } else {
      stopOnError()
    }
  }

  private fun performAggressiveCacheClear(mediaId: String) {
    songUrlCache.keys.removeIf { it.startsWith("${mediaId}_") }
    runCatching { playerCache.removeResource(mediaId) }
    runCatching { playerCache.removeResource("${mediaId}_diff") }
    runCatching { YTPlayerUtils.forceRefreshForVideo(mediaId) }
  }

  private fun shouldFallbackFromExtension(mediaId: String?, error: PlaybackException): Boolean {
    if (mediaId == null || mediaId.isLocalMediaId()) return false
    if (!isNetworkConnected()) return false
    val hadExtensionInvolvement =
      extensionResolvedMediaIds.contains(mediaId) || attemptingExtensionMediaIds.contains(mediaId)
    if (!hadExtensionInvolvement || bypassExtensionForFallback.contains(mediaId)) {
      return false
    }
    if (error.errorCode == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND) {
      return false
    }
    return isExpiredUrlError(error) ||
      isRangeNotSatisfiableError(error) ||
      isCacheOrStreamCorruptionError(error) ||
      isNetworkRelatedError(error) ||
      isAudioRendererError(error) ||
      isCodecOrDecodingError(error) ||
      error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ||
      error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED
  }

  private fun isTimeoutError(error: PlaybackException): Boolean {
    if (error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT) return true
    var cause: Throwable? = error.cause
    while (cause != null) {
      if (
        cause is java.net.SocketTimeoutException ||
          cause is kotlinx.coroutines.TimeoutCancellationException
      ) {
        return true
      }
      cause = cause.cause
    }
    return false
  }

  private fun incrementRetryCount(mediaId: String) {
    val currentRetries = retryCountByMediaId[mediaId] ?: 0
    retryCountByMediaId[mediaId] = currentRetries + 1
  }

  private fun markSongAsFailed(mediaId: String) {
    recentlyFailedSongs.add(mediaId)
    retryCountByMediaId.remove(mediaId)
    extensionRetryCountByMediaId.remove(mediaId)
    attemptingExtensionMediaIds.remove(mediaId)
    failedSongsClearJob?.cancel()
    failedSongsClearJob = scope.launch {
      delay(5 * 60 * 1000L)
      recentlyFailedSongs.clear()
    }
  }

  private fun handleAudioRendererError(mediaId: String?) {
    if (mediaId == null) {
      handleFinalFailure()
      return
    }
    incrementRetryCount(mediaId)
    retryJob?.cancel()
    retryJob = scope.launch {
      try {
        val player = playerProvider()
        val wasPlaying = player.playWhenReady
        player.pause()
        delay(RETRY_DELAY_MS * 3)

        if (!isPlayerInitialized()) return@launch
        val currentIndex = player.currentMediaItemIndex
        if (currentIndex == C.INDEX_UNSET) {
          handleFinalFailure()
          return@launch
        }
        player.seekTo(currentIndex, player.currentPosition)
        player.prepare()
        if (wasPlaying && !isCasting()) {
          player.play()
        }

        if (wasPlaying) {
          delay(500)
          if (hasAudioFocus() && isPlayerInitialized() && !isCasting() && !player.isPlaying) {
            player.play()
          }
        }
      } catch (e: Exception) {
        Timber.tag(TAG).e(e, "Error during AudioTrack recovery")
        handleFinalFailure()
      }
    }
  }

  private fun handleExpiredUrlError(mediaId: String?) {
    if (mediaId == null) {
      handleFinalFailure()
      return
    }
    incrementRetryCount(mediaId)
    songUrlCache.keys.removeIf { it.startsWith("${mediaId}_") }
    runCatching { YTPlayerUtils.forceRefreshForVideo(mediaId) }

    retryJob?.cancel()
    retryJob = scope.launch {
      val player = playerProvider()
      val pos = player.currentPosition
      runCatching { player.stop() }
      player.seekTo(player.currentMediaItemIndex, pos)
      player.prepare()
      if (player.playWhenReady) player.play()
    }
  }

  private fun retryWithCacheClear(
    mediaId: String?,
    resetToStart: Boolean,
    stopPlayerFirst: Boolean = false,
  ) {
    if (mediaId == null) {
      handleFinalFailure()
      return
    }
    incrementRetryCount(mediaId)
    retryJob?.cancel()
    retryJob = scope.launch {
      val player = playerProvider()
      val pos = if (resetToStart) 0L else player.currentPosition
      if (stopPlayerFirst) {
        // Release active SimpleCache spans before evicting so corrupted spans are removed cleanly.
        runCatching { player.stop() }
      }
      withContext(Dispatchers.IO) { performAggressiveCacheClear(mediaId) }
      player.seekTo(player.currentMediaItemIndex, pos)
      player.prepare()
      if (player.playWhenReady) player.play()
    }
  }

  private fun getHttpResponseCode(error: PlaybackException): Int? {
    var cause: Throwable? = error.cause
    while (cause != null) {
      if (cause is HttpDataSource.InvalidResponseCodeException) return cause.responseCode
      cause = cause.cause
    }
    return null
  }

  private fun extractHttpErrorUrl(error: PlaybackException): String? {
    var cause: Throwable? = error.cause
    while (cause != null) {
      if (cause is HttpDataSource.InvalidResponseCodeException) return cause.dataSpec.uri.toString()
      cause = cause.cause
    }
    return null
  }

  private fun isExpiredUrlError(error: PlaybackException): Boolean =
    getHttpResponseCode(error) == 403

  private fun isRangeNotSatisfiableError(error: PlaybackException): Boolean =
    getHttpResponseCode(error) == 416

  private fun isPageReloadError(error: PlaybackException): Boolean {
    val messages =
      listOfNotNull(error.message, error.cause?.message, error.cause?.cause?.message).map {
        it.lowercase()
      }
    val keywords =
      listOf(
        "page needs to be reloaded",
        "pagina deve essere ricaricata",
        "la pagina deve essere ricaricata",
        "page must be reloaded",
        "reload",
        "ricaricata",
      )
    return messages.any { msg -> keywords.any(msg::contains) }
  }

  private fun isNetworkRelatedError(error: PlaybackException): Boolean {
    if (isExpiredUrlError(error) || isRangeNotSatisfiableError(error) || isPageReloadError(error)) {
      return false
    }
    return error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
      error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
      error.errorCode == PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE ||
      error.cause is java.net.ConnectException ||
      error.cause is java.net.UnknownHostException ||
      (error.cause as? PlaybackException)?.errorCode ==
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
  }

  private fun isAudioRendererError(error: PlaybackException): Boolean =
    error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED ||
      error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED ||
      (error.cause as? PlaybackException)?.errorCode ==
        PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED ||
      (error.cause as? PlaybackException)?.errorCode ==
        PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED ||
      error.errorCode == PlaybackException.ERROR_CODE_FAILED_RUNTIME_CHECK

  private fun hasInsufficientCapacityCause(error: PlaybackException): Boolean {
    var cause: Throwable? = error.cause
    while (cause != null) {
      if (cause is DecoderInputBuffer.InsufficientCapacityException) return true
      cause = cause.cause
    }
    return false
  }

  private fun isCodecOrDecodingError(error: PlaybackException): Boolean {
    val causeCode = (error.cause as? PlaybackException)?.errorCode
    return error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
      error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
      error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ||
      error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ||
      causeCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
      causeCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
      hasInsufficientCapacityCause(error)
  }

  private fun isCacheOrStreamCorruptionError(error: PlaybackException): Boolean =
    error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
      error.errorCode == PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE ||
      error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED

  companion object {
    private const val TAG = "MusicService"
    private const val MAX_RETRY_PER_SONG = 4
    private const val RETRY_DELAY_MS = 1000L
  }
}
