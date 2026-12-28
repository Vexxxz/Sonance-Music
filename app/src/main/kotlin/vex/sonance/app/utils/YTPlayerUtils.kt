/** Metrolist Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.utils

import android.net.ConnectivityManager
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import vex.sonance.app.constants.AudioQuality
import vex.sonance.app.constants.PlaybackEngine
import vex.sonance.app.utils.cipher.CipherDeobfuscator
import vex.sonance.innertube.NewPipeExtractor
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.YouTubeClient
import vex.sonance.innertube.models.YouTubeClient.Companion.ANDROID_VR_1_43_32
import vex.sonance.innertube.models.YouTubeClient.Companion.ANDROID_VR_1_65_10
import vex.sonance.innertube.models.YouTubeClient.Companion.IOS
import vex.sonance.innertube.models.YouTubeClient.Companion.IPADOS
import vex.sonance.innertube.models.YouTubeClient.Companion.TVHTML5
import vex.sonance.innertube.models.YouTubeClient.Companion.VISIONOS
import vex.sonance.innertube.models.YouTubeClient.Companion.WEB_CREATOR
import vex.sonance.innertube.models.YouTubeClient.Companion.WEB_REMIX
import vex.sonance.innertube.models.response.PlayerResponse

/**
 * Coordinates YouTube playback stream extraction and metadata queries for the audio player,
 * download pipeline, and ringtone/export helpers.
 */
object YTPlayerUtils {
  private const val TAG = "YTPlayerUtils"
  private const val DEFAULT_EXPIRES_IN_SECONDS = 21_600
  private const val LOGGED_IN_MAX_KBPS = 320
  private const val ANONYMOUS_MAX_KBPS = 160
  private const val HIGH_QUALITY_THRESHOLD_KBPS = 240
  private const val INNERTUBEX_TIMEOUT_MS = 9_500L
  private const val VALIDATION_CHUNK_LENGTH = 512L * 1024L

  private val MAIN_CLIENT: YouTubeClient = WEB_REMIX
  private val FALLBACK_CLIENTS: List<YouTubeClient> =
    listOf(
      ANDROID_VR_1_65_10,
      VISIONOS,
      TVHTML5,
      ANDROID_VR_1_43_32,
      IPADOS,
      IOS,
      WEB_CREATOR,
    )

  private val httpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .proxy(YouTube.proxy)
      .connectTimeout(12, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .retryOnConnectionFailure(true)
      .build()
  }

  @Volatile var forceOpusEnabled: Boolean = false

  /** Active stream resolution engine preference configured from playback settings. */
  @Volatile var playbackEngine: PlaybackEngine = PlaybackEngine.AUTO

  fun initialize() = Unit

  data class PlaybackData(
    val audioConfig: PlayerResponse.PlayerConfig.AudioConfig?,
    val videoDetails: PlayerResponse.VideoDetails?,
    val playbackTracking: PlayerResponse.PlaybackTracking?,
    val format: PlayerResponse.StreamingData.Format,
    val streamUrl: String,
    val streamExpiresInSeconds: Int,
    val headers: Map<String, String>? = null,
  )

  data class SignatureTimestampResult(val timestamp: Int?, val isAgeRestricted: Boolean)

  /**
   * Resolves a playable audio stream for [videoId] respecting [audioQuality] and the active session
   * state.
   */
  suspend fun playerResponseForPlayback(
    videoId: String,
    playlistId: String? = null,
    audioQuality: AudioQuality,
    connectivityManager: ConnectivityManager,
  ): Result<PlaybackData> = runCatching {
    val maxKbps = resolveMaxKbps(audioQuality)
    if (playbackEngine != PlaybackEngine.BRAVEPIPE) {
      val extracted =
        withTimeoutOrNull(INNERTUBEX_TIMEOUT_MS) {
          runCatching {
            InnerTubeXResolver.extract(
              videoId = videoId,
              maxKbps = maxKbps,
              requireM4a = false,
            )
          }
            .onFailure { Timber.tag(TAG).w(it, "InnerTubeX extraction failed for %s", videoId) }
            .getOrNull()
        }
      if (extracted != null) {
        return@runCatching PlaybackData(
          audioConfig =
            PlayerResponse.PlayerConfig.AudioConfig(
              loudnessDb = extracted.loudnessDb,
              perceptualLoudnessDb = extracted.perceptualLoudnessDb,
            ),
          videoDetails = null,
          playbackTracking = null,
          format = buildPlaybackFormat(extracted),
          streamUrl = extracted.url,
          streamExpiresInSeconds = DEFAULT_EXPIRES_IN_SECONDS,
          headers = extracted.headers,
        )
      }
      Timber.tag(TAG)
        .w("InnerTubeX unavailable or timed out for %s, falling back to legacy YouTube clients", videoId)
    }

    resolveLegacyFallbackPlaybackData(
      videoId = videoId,
      playlistId = playlistId,
      audioQuality = audioQuality,
      connectivityManager = connectivityManager,
    ) ?: throw Exception("No playable stream found for $videoId")
  }

  private suspend fun resolveLegacyFallbackPlaybackData(
    videoId: String,
    playlistId: String?,
    audioQuality: AudioQuality,
    connectivityManager: ConnectivityManager,
  ): PlaybackData? {
    val isLoggedIn = !YouTube.cookie.isNullOrBlank()
    val signatureTimestamp = NewPipeExtractor.getSignatureTimestamp(videoId).getOrNull()

    for (client in FALLBACK_CLIENTS) {
      if (client.loginRequired && !isLoggedIn) continue
      val clientResponse =
        YouTube.player(
            videoId = videoId,
            playlistId = playlistId,
            client = client,
            signatureTimestamp = signatureTimestamp,
          )
          .onFailure { Timber.tag(TAG).w(it, "Legacy client %s failed for %s", client.clientName, videoId) }
          .getOrNull() ?: continue

      if (clientResponse.playabilityStatus.status != "OK") continue

      val status = clientResponse.playabilityStatus.status
      val skipNewPipe =
        status in
          listOf(
            "AGE_CHECK_REQUIRED",
            "AGE_VERIFICATION_REQUIRED",
            "LOGIN_REQUIRED",
            "CONTENT_CHECK_REQUIRED",
          )
      val responseToUse =
        if (skipNewPipe) clientResponse
        else YouTube.newPipePlayer(videoId, clientResponse) ?: clientResponse

      val format = findLegacyAudioFormat(responseToUse, audioQuality, connectivityManager) ?: continue
      var resolvedUrl = resolveLegacyStreamUrl(format, videoId, responseToUse, skipNewPipe) ?: continue
      if (client.useWebPoTokens || client.clientName in listOf("WEB", "WEB_REMIX", "WEB_CREATOR", "TVHTML5")) {
        resolvedUrl =
          runCatching { CipherDeobfuscator.transformNParamInUrl(resolvedUrl) }
            .getOrDefault(resolvedUrl)
      }
      val expiresIn = responseToUse.streamingData?.expiresInSeconds ?: DEFAULT_EXPIRES_IN_SECONDS
      val isLastClient = client == FALLBACK_CLIENTS.last()
      if (!isLastClient && !validateStatus(resolvedUrl, format.contentLength)) {
        continue
      }
      Timber.tag(TAG).i("Legacy fallback resolved %s via %s (%s)", videoId, client.clientName, format.mimeType)
      return PlaybackData(
        audioConfig = responseToUse.playerConfig?.audioConfig,
        videoDetails = responseToUse.videoDetails,
        playbackTracking = responseToUse.playbackTracking,
        format = format,
        streamUrl = resolvedUrl,
        streamExpiresInSeconds = expiresIn,
        headers = null,
      )
    }

    val newPipeUrls = runCatching { YouTube.getNewPipeStreamUrls(videoId) }.getOrDefault(emptyList())
    val fallbackMeta = YouTube.player(videoId, playlistId, MAIN_CLIENT).getOrNull()
    val urlByItag = newPipeUrls.toMap()
    val matchedFormat =
      fallbackMeta?.streamingData?.adaptiveFormats
        ?.filter { it.isAudio && it.isOriginal && urlByItag.containsKey(it.itag) }
        ?.let { formats -> selectPreferredAudioFormat(formats, audioQuality, connectivityManager) }
    if (matchedFormat != null) {
      val directUrl = urlByItag[matchedFormat.itag]
      if (!directUrl.isNullOrBlank()) {
        return PlaybackData(
          audioConfig = fallbackMeta.playerConfig?.audioConfig,
          videoDetails = fallbackMeta.videoDetails,
          playbackTracking = fallbackMeta.playbackTracking,
          format = matchedFormat.copy(url = directUrl),
          streamUrl = directUrl,
          streamExpiresInSeconds = fallbackMeta.streamingData?.expiresInSeconds ?: DEFAULT_EXPIRES_IN_SECONDS,
          headers = null,
        )
      }
    }
    return null
  }

  private fun findLegacyAudioFormat(
    playerResponse: PlayerResponse,
    audioQuality: AudioQuality,
    connectivityManager: ConnectivityManager,
  ): PlayerResponse.StreamingData.Format? {
    val formats =
      playerResponse.streamingData?.adaptiveFormats?.filter { it.isAudio && it.isOriginal }.orEmpty()
    if (formats.isEmpty()) return null
    return selectPreferredAudioFormat(formats, audioQuality, connectivityManager)
  }

  private fun selectPreferredAudioFormat(
    formats: List<PlayerResponse.StreamingData.Format>,
    audioQuality: AudioQuality,
    connectivityManager: ConnectivityManager,
  ): PlayerResponse.StreamingData.Format? {
    val effectiveQuality =
      if (audioQuality == AudioQuality.AUTO) {
        if (connectivityManager.isActiveNetworkMetered) AudioQuality.MEDIUM else AudioQuality.HIGH
      } else {
        audioQuality
      }
    var candidates =
      when (effectiveQuality) {
        AudioQuality.LOW -> formats.filter { it.bitrate <= 75_000 }.ifEmpty { formats }
        AudioQuality.MEDIUM,
        AudioQuality.OPUS -> formats.filter { it.bitrate <= 170_000 }.ifEmpty { formats }
        AudioQuality.HIGH,
        AudioQuality.LOSSLESS,
        AudioQuality.AUTO -> formats
      }
    if (forceOpusEnabled || effectiveQuality == AudioQuality.OPUS) {
      val opus = candidates.filter { it.mimeType.contains("audio/webm", ignoreCase = true) }
      if (opus.isNotEmpty()) candidates = opus
    }
    return candidates.maxByOrNull {
      it.bitrate + if (it.mimeType.startsWith("audio/webm", ignoreCase = true)) 10_240 else 0
    }
  }

  private suspend fun resolveLegacyStreamUrl(
    format: PlayerResponse.StreamingData.Format,
    videoId: String,
    playerResponse: PlayerResponse,
    skipNewPipe: Boolean,
  ): String? {
    if (!format.url.isNullOrEmpty()) return format.url
    val cipher = format.signatureCipher ?: format.cipher
    if (!cipher.isNullOrEmpty() && playbackEngine != PlaybackEngine.BRAVEPIPE) {
      runCatching { CipherDeobfuscator.deobfuscateStreamUrl(cipher, videoId) }
        .getOrNull()
        ?.let { return it }
    }
    if (!skipNewPipe) {
      runCatching { NewPipeExtractor.getStreamUrl(format, videoId) }
        .getOrNull()
        ?.let { return it }
      val streamUrls = runCatching { YouTube.getNewPipeStreamUrls(videoId) }.getOrDefault(emptyList())
      streamUrls.find { it.first == format.itag }?.second?.let { return it }
      val audioItags =
        playerResponse.streamingData?.adaptiveFormats?.filter { it.isAudio }?.map { it.itag }.orEmpty()
      streamUrls.find { it.first in audioItags }?.second?.let { return it }
    }
    return null
  }

  private fun validateStatus(url: String, contentLength: Long?): Boolean {
    return try {
      val range =
        if (contentLength != null && contentLength > 0) {
          "bytes=${contentLength - 1}-${contentLength - 1}"
        } else {
          "bytes=0-${VALIDATION_CHUNK_LENGTH - 1}"
        }
      val builder = Request.Builder().head().url(url).addHeader("Range", range)
      YouTube.cookie?.let { builder.addHeader("Cookie", it) }
      httpClient.newCall(builder.build()).execute().use { res ->
        res.isSuccessful || res.code == 405
      }
    } catch (_: java.io.IOException) {
      true
    } catch (_: Exception) {
      false
    }
  }

  /** Fetches metadata-only player response using [MAIN_CLIENT] so watch history is preserved. */
  suspend fun playerResponseForMetadata(
    videoId: String,
    playlistId: String? = null,
  ): Result<PlayerResponse> {
    Timber.tag(TAG)
      .d(
        "Fetching metadata-only player response for videoId: $videoId using MAIN_CLIENT: ${MAIN_CLIENT.clientName}"
      )
    return YouTube.player(videoId, playlistId, client = WEB_REMIX)
      .onSuccess { Timber.tag(TAG).d("Successfully fetched metadata") }
      .onFailure { Timber.tag(TAG).e(it, "Failed to fetch metadata") }
  }

  fun forceRefreshForVideo(videoId: String) {
    Timber.tag(TAG).d("Force refreshing for videoId: $videoId")
  }

  private fun resolveMaxKbps(audioQuality: AudioQuality): Int {
    val isLoggedIn = !YouTube.cookie.isNullOrBlank()
    val ceiling =
      if (isLoggedIn || audioQuality.permitsHigh()) LOGGED_IN_MAX_KBPS else ANONYMOUS_MAX_KBPS
    return audioQuality.maxKbps.coerceAtMost(ceiling)
  }

  private fun buildPlaybackFormat(
    extracted: InnerTubeXResolver.Extracted
  ): PlayerResponse.StreamingData.Format {
    val realBitrate = extracted.bitrate ?: (extracted.kbps * 1000)
    val isHigh = extracted.kbps >= HIGH_QUALITY_THRESHOLD_KBPS
    return PlayerResponse.StreamingData.Format(
      itag = if (extracted.itag > 0) extracted.itag else 251,
      url = extracted.url,
      mimeType = extracted.mimeType,
      bitrate = realBitrate,
      width = null,
      height = null,
      contentLength = extracted.contentLength,
      quality = if (isHigh) "high" else "medium",
      fps = null,
      qualityLabel = null,
      averageBitrate = realBitrate,
      audioQuality = if (isHigh) "AUDIO_QUALITY_HIGH" else "AUDIO_QUALITY_MEDIUM",
      approxDurationMs = null,
      audioSampleRate = extracted.sampleRate ?: 48000,
      audioChannels = 2,
      loudnessDb = extracted.loudnessDb,
      lastModified = null,
      signatureCipher = null,
      cipher = null,
      audioTrack = null,
    )
  }
}
