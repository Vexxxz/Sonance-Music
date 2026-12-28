package vex.sonance.app.playback

import android.content.Context
import android.net.ConnectivityManager
import android.net.Uri
import android.widget.Toast
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import java.io.FileNotFoundException
import java.io.IOException
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.OkHttpClient
import timber.log.Timber
import vex.sonance.app.R
import vex.sonance.app.cloud.JellyfinRepository
import vex.sonance.app.cloud.NavidromeRepository
import vex.sonance.app.constants.AudioQuality
import vex.sonance.app.constants.PreferExtensionAudioKey
import vex.sonance.app.constants.ShowAudioFallbackToastKey
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.FormatEntity
import vex.sonance.app.db.entities.LyricsEntity
import vex.sonance.app.extensions.AddonStreamResponse
import vex.sonance.app.extensions.ExtensionManager
import vex.sonance.app.extensions.FlacHeaderInspector
import vex.sonance.app.extensions.LosslessFailureKind
import vex.sonance.app.extensions.findNextMediaItemById
import vex.sonance.app.extensions.mediaItems
import vex.sonance.app.extensions.metadata
import vex.sonance.app.lyrics.LyricsHelper
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.utils.YTPlayerUtils
import vex.sonance.app.utils.YTPlayerUtils.PlaybackData
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get
import vex.sonance.app.utils.isLocalMediaId
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.IpVersion
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.response.PlayerResponse

/**
 * Resolves playback stream URLs, manages tiered cache/OkHttp DataSource factories, validates cache
 * codec compatibility, and preloads upcoming audio segments and lyrics.
 */
@androidx.annotation.OptIn(UnstableApi::class)
internal class MusicServiceStreamResolver(
  private val context: Context,
  private val scope: CoroutineScope,
  private val database: MusicDatabase,
  private val extensionManager: ExtensionManager,
  private val lyricsHelper: LyricsHelper,
  private val navidromeRepository: NavidromeRepository,
  private val jellyfinRepository: JellyfinRepository,
  private val playerCache: SimpleCache,
  private val downloadCache: SimpleCache,
  private val playerCacheEvictor: DynamicLruCacheEvictor,
  private val connectivityManagerProvider: () -> ConnectivityManager,
  private val playerProvider: () -> ExoPlayer,
  private val currentPlayingMediaIdProvider: () -> String?,
  private val trackedItemProvider: () -> Pair<MediaItem?, Long>,
  private val effectiveAudioQuality: () -> AudioQuality,
  private val currentAudioQuality: () -> AudioQuality,
  private val ipVersionProvider: () -> IpVersion,
  private val isNetworkConnected: () -> Boolean,
  private val currentStreamIsFromExtension: MutableStateFlow<Boolean>,
  private val recoverSongCallback: suspend (String, PlaybackData?, Boolean) -> Unit,
) {
  val songUrlCache = ConcurrentHashMap<String, ResolvedStream>()
  val bypassCacheForQualityChange: MutableSet<String> = ConcurrentHashMap.newKeySet()
  val bypassExtensionForFallback: MutableSet<String> = ConcurrentHashMap.newKeySet()
  val extensionResolvedMediaIds: MutableSet<String> = ConcurrentHashMap.newKeySet()
  val attemptingExtensionMediaIds: MutableSet<String> = ConcurrentHashMap.newKeySet()
  val activeExtensionProviderByMediaId = ConcurrentHashMap<String, String>()
  val activeExtensionUrlByMediaId = ConcurrentHashMap<String, String>()
  val excludedExtensionProvidersByMediaId = ConcurrentHashMap<String, MutableSet<String>>()
  val excludedExtensionUrlsByMediaId = ConcurrentHashMap<String, MutableSet<String>>()
  private var preloadJob: Job? = null
  @Volatile private var activePreloadWriter: CacheWriter? = null
  @Volatile private var lastFallbackToastAtMs: Long = 0L

  private val sharedOkHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectionPool(ConnectionPool(15, 10, TimeUnit.MINUTES))
      .connectTimeout(30, TimeUnit.SECONDS)
      .readTimeout(30, TimeUnit.SECONDS)
      .retryOnConnectionFailure(true)
      .dns(
        object : Dns {
          override fun lookup(hostname: String): List<InetAddress> {
            val addresses = Dns.SYSTEM.lookup(hostname)
            return when (ipVersionProvider()) {
              IpVersion.IPV4 -> addresses.filter { it is Inet4Address }.ifEmpty { addresses }
              IpVersion.IPV6 -> addresses.filter { it is Inet6Address }.ifEmpty { addresses }
              IpVersion.AUTO -> addresses
            }
          }
        }
      )
      .proxySelector(
        object : ProxySelector() {
          override fun select(uri: URI?): List<Proxy> =
            listOf(YouTube.proxy ?: Proxy.NO_PROXY)

          override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) = Unit
        }
      )
      .proxyAuthenticator { _, response ->
        YouTube.proxyAuth?.let { auth ->
          response.request.newBuilder().header("Proxy-Authorization", auth).build()
        } ?: response.request
      }
      .build()
  }

  private val sharedOkHttpFactory: DataSource.Factory by lazy {
    OkHttpDataSource.Factory(sharedOkHttpClient)
  }

  private val sharedCacheDataSourceFactory: CacheDataSource.Factory by lazy {
    val upstreamFactory = ChunkedDataSource.Factory(sharedOkHttpFactory, 1024 * 1024L)
    CacheDataSource.Factory()
      .setCache(downloadCache)
      .setUpstreamDataSourceFactory(
        CacheDataSource.Factory()
          .setCache(playerCache)
          .setUpstreamDataSourceFactory(upstreamFactory)
      )
      .setCacheWriteDataSinkFactory(null)
      .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
  }

  fun cancelPreload() {
    activePreloadWriter?.cancel()
    activePreloadWriter = null
    preloadJob?.cancel()
    preloadJob = null
  }

  fun excludeCurrentExtensionSource(mediaId: String): Boolean {
    var excludedAny = false
    activeExtensionProviderByMediaId.remove(mediaId)?.let { providerId ->
      excludedExtensionProvidersByMediaId.getOrPut(mediaId) { ConcurrentHashMap.newKeySet() }
        .add(providerId)
      excludedAny = true
    }
    activeExtensionUrlByMediaId.remove(mediaId)?.let { url ->
      excludedExtensionUrlsByMediaId.getOrPut(mediaId) { ConcurrentHashMap.newKeySet() }.add(url)
      excludedAny = true
    }
    return excludedAny
  }

  fun createMediaSourceFactory(): DefaultMediaSourceFactory =
    DefaultMediaSourceFactory(createDataSourceFactory(), DefaultExtractorsFactory())

  fun createCacheDataSource(): CacheDataSource.Factory = sharedCacheDataSourceFactory

  private fun createOkHttpFactory(): DataSource.Factory = sharedOkHttpFactory

  fun createDataSourceFactory(): DataSource.Factory =
    ResolvingDataSource.Factory(DefaultDataSource.Factory(context, createCacheDataSource())) {
      dataSpec ->
      val mediaId = dataSpec.key ?: error("No media id")
      if (mediaId.isLocalMediaId()) {
        val localUri = Uri.parse(mediaId)
        try {
          context.contentResolver.openFileDescriptor(localUri, "r")?.close()
        } catch (e: FileNotFoundException) {
          throw PlaybackException(
            "Local file deleted",
            e,
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
          )
        }
        return@Factory dataSpec
      }

      val shouldBypassCache = bypassCacheForQualityChange.contains(mediaId)
      val dbFormat = runBlocking(Dispatchers.IO) { database.format(mediaId).firstOrNull() }
      val dbSong = runBlocking(Dispatchers.IO) { database.song(mediaId).firstOrNull() }

      val cachedLength =
        ContentMetadata.getContentLength(downloadCache.getContentMetadata(mediaId)).takeIf {
          it != C.LENGTH_UNSET.toLong()
        } ?: dbFormat?.contentLength ?: -1L
      val isFullyDownloaded =
        (cachedLength > 0 && downloadCache.isCached(mediaId, 0, cachedLength)) ||
          (dbSong?.song?.isDownloaded == true &&
            downloadCache.getCachedSpans(mediaId).isNotEmpty()) ||
          (downloadCache.getCachedSpans(mediaId).isNotEmpty() &&
            (!isNetworkConnected() || cachedLength <= 0))

      val activeQualityInCache =
        songUrlCache.keys
          .find { it.startsWith("${mediaId}_") }
          ?.substringAfterLast("_")
          ?.let { runCatching { AudioQuality.valueOf(it) }.getOrNull() }
      val currentEffectiveQuality = effectiveAudioQuality()
      val isCurrentlyPlaying = currentPlayingMediaIdProvider() == mediaId
      val lockedQuality =
        if (isCurrentlyPlaying) (activeQualityInCache ?: currentEffectiveQuality)
        else currentEffectiveQuality
      val bypassExtension = bypassExtensionForFallback.contains(mediaId)
      val resolvedQuality =
        if (bypassExtension && lockedQuality.permitsAddons()) AudioQuality.OPUS
        else lockedQuality

      val preferExtensionAudio = runCatching {
        context.dataStore.get(PreferExtensionAudioKey, true)
      }
        .getOrDefault(true)
      val canUseAddon =
        !bypassExtension && preferExtensionAudio && resolvedQuality.permitsAddons()
      val hasEnabledAddons =
        if (canUseAddon) runBlocking(Dispatchers.IO) { extensionManager.hasEnabledAddons() }
        else false
      val canBypassForAddon = canUseAddon && hasEnabledAddons

      val cachedStream =
        songUrlCache["${mediaId}_${resolvedQuality.name}"]?.takeIf {
          it.expiresAtMs > System.currentTimeMillis() && (!bypassExtension || !it.isFromExtension)
        }

      if (!shouldBypassCache) {
        if (isFullyDownloaded) {
          runCatching {
            android.util.Log.i(
              TAG,
              "Stream cache hit for $mediaId: downloaded=true, dbMime=${dbFormat?.mimeType}, quality=${resolvedQuality.name}",
            )
          }
          extensionResolvedMediaIds.remove(mediaId)
          currentStreamIsFromExtension.value = false
          scope.launch(Dispatchers.IO) { recoverSongCallback(mediaId, null, true) }
          return@Factory dataSpec
        }
        if (cachedStream != null && (cachedStream.isFromExtension || !canBypassForAddon)) {
          runCatching {
            android.util.Log.i(
              TAG,
              "Stream cache hit for $mediaId: fromExt=${cachedStream.isFromExtension}, mime=${cachedStream.mimeType}, quality=${resolvedQuality.name}, canBypassForAddon=$canBypassForAddon",
            )
          }
          val resolvedSpec =
            if (
              cachedStream.mimeType.isNotBlank() &&
                ensureCompatiblePlayerCache(
                  mediaId = mediaId,
                  expectedMimeType = cachedStream.mimeType,
                  previousDbFormat = dbFormat,
                  expectedContentLength = cachedStream.contentLength,
                  expectedSampleRate = cachedStream.sampleRate,
                  expectedBitDepth = cachedStream.bitDepth,
                )
            ) {
              dataSpec.buildUpon().setKey("${mediaId}_diff").build()
            } else {
              dataSpec
            }
          if (cachedStream.isFromExtension) {
            extensionResolvedMediaIds.add(mediaId)
          } else {
            extensionResolvedMediaIds.remove(mediaId)
          }
          currentStreamIsFromExtension.value = cachedStream.isFromExtension
          scope.launch(Dispatchers.IO) { recoverSongCallback(mediaId, null, true) }
          return@Factory cachedStream.resolve(resolvedSpec)
        }
      }

      var isAddonStream = false
      val playbackData =
        runBlocking(Dispatchers.IO) {
            withTimeout(RESOLVE_TIMEOUT_MS) {
              resolveFreshPlaybackData(
                mediaId = mediaId,
                lockedQuality = resolvedQuality,
                canUseAddon = canUseAddon,
                hasEnabledAddons = hasEnabledAddons,
                bypassExtension = bypassExtension,
                preferExtensionAudio = preferExtensionAudio,
                cachedStream = cachedStream,
                onAddonResolved = { isAddonStream = true },
              )
            }
          }
          .getOrElse { throw mapResolveFailure(it, dataSpec) }

      val nonNullPlayback =
        requireNotNull(playbackData) { context.getString(R.string.error_unknown) }
      val format = nonNullPlayback.format
      val mustUseDiffKey =
        ensureCompatiblePlayerCache(
          mediaId = mediaId,
          expectedMimeType = format.mimeType,
          previousDbFormat = dbFormat,
          expectedItag = format.itag,
          expectedContentLength = format.contentLength,
          expectedSampleRate = format.audioSampleRate,
          expectedBitDepth = format.bitDepth,
          forceBypass = shouldBypassCache || bypassExtension,
        )
      val targetCacheKey = if (mustUseDiffKey) "${mediaId}_diff" else mediaId

      if (!isFullyDownloaded || targetCacheKey == mediaId) {
        persistResolvedFormat(mediaId, nonNullPlayback, format)
      }
      scope.launch(Dispatchers.IO) { recoverSongCallback(mediaId, nonNullPlayback, false) }
      bypassCacheForQualityChange.remove(mediaId)

      if (isAddonStream) {
        extensionResolvedMediaIds.add(mediaId)
      } else {
        extensionResolvedMediaIds.remove(mediaId)
      }
      currentStreamIsFromExtension.value = isAddonStream
      val stream = ResolvedStream.from(nonNullPlayback, isFromExtension = isAddonStream)
      songUrlCache["${mediaId}_${resolvedQuality.name}"] = stream
      stream.resolve(dataSpec.buildUpon().setKey(targetCacheKey).build())
    }

  private suspend fun resolveFreshPlaybackData(
    mediaId: String,
    lockedQuality: AudioQuality,
    canUseAddon: Boolean,
    hasEnabledAddons: Boolean,
    bypassExtension: Boolean,
    preferExtensionAudio: Boolean,
    cachedStream: ResolvedStream?,
    onAddonResolved: () -> Unit,
  ): Result<PlaybackData> {
    if (mediaId.startsWith("navidrome_")) {
      val streamUrl = navidromeRepository.getStreamUrl(mediaId.removePrefix("navidrome_"))
      if (streamUrl != null) {
        onAddonResolved()
        return Result.success(buildCustomServerPlaybackData(streamUrl, "Subsonic"))
      }
    } else if (mediaId.startsWith("jellyfin_")) {
      val streamUrl = jellyfinRepository.getStreamUrl(mediaId.removePrefix("jellyfin_"))
      if (streamUrl != null) {
        onAddonResolved()
        return Result.success(buildCustomServerPlaybackData(streamUrl, "Jellyfin"))
      }
    }

    val (knownTitle, knownArtist, knownDuration) = resolveKnownTrackInfo(mediaId)
    val attemptedAddon = canUseAddon && hasEnabledAddons
    var addonTimedOut = false
    val extStream =
      if (attemptedAddon) {
        attemptingExtensionMediaIds.add(mediaId)
        var completed = false
        val timedResult =
          withTimeoutOrNull(ADDON_RESOLVE_TIMEOUT_MS) {
            val resolved =
              runCatching {
                extensionManager.resolveStream(
                  title = knownTitle,
                  artist = knownArtist,
                  duration = knownDuration,
                  videoId = mediaId,
                  quality = lockedQuality,
                  excludedProviders = excludedExtensionProvidersByMediaId[mediaId].orEmpty(),
                  excludedStreamUrls = excludedExtensionUrlsByMediaId[mediaId].orEmpty(),
                )
              }
                .onFailure { Timber.tag(TAG).w(it, "Addon stream resolution failed for %s", mediaId) }
                .getOrNull()
            completed = true
            resolved
          }
        if (!completed) {
          addonTimedOut = true
          Timber.tag(TAG).w("Addon stream resolution timed out after %dms for %s, falling back to YouTube", ADDON_RESOLVE_TIMEOUT_MS, mediaId)
        }
        if (timedResult == null) {
          val diag = extensionManager.builtInDiagnostics.value?.resolvedSummary ?: "no diagnostics"
          runCatching {
            android.util.Log.w(
              TAG,
              "Lossless addon returned null for $mediaId (title='${knownTitle.orEmpty()}', artist='${knownArtist.orEmpty()}', durationMs=$knownDuration, quality=${lockedQuality.name}, timedOut=$addonTimedOut): $diag",
            )
          }
        }
        timedResult
      } else {
        runCatching {
          android.util.Log.w(
            TAG,
            "Lossless addon skipped for $mediaId (title='${knownTitle.orEmpty()}', artist='${knownArtist.orEmpty()}', durationMs=$knownDuration, quality=${lockedQuality.name}, bypass=$bypassExtension, preferExt=$preferExtensionAudio, hasAddons=$hasEnabledAddons)",
          )
        }
        null
      }

    if (extStream != null) {
      extStream.providerId?.let { activeExtensionProviderByMediaId[mediaId] = it }
      activeExtensionUrlByMediaId[mediaId] = extStream.url
      onAddonResolved()
      return Result.success(buildAddonPlaybackData(extStream, knownDuration))
    }

    if (cachedStream != null) {
      return Result.success(
        PlaybackData(
          audioConfig = null,
          videoDetails = null,
          playbackTracking = null,
          format =
            PlayerResponse.StreamingData.Format(
              itag = 0,
              url = cachedStream.url,
              mimeType = "audio/webm",
              bitrate = 130000,
              width = null,
              height = null,
              contentLength = null,
              quality = lockedQuality.name,
              fps = null,
              qualityLabel = null,
              averageBitrate = 130000,
              audioQuality = "AUDIO_QUALITY_MEDIUM",
              approxDurationMs = null,
              audioSampleRate = 48000,
              audioChannels = 2,
              loudnessDb = null,
              lastModified = null,
              signatureCipher = null,
              cipher = null,
              audioTrack = null,
            ),
          streamUrl = cachedStream.url,
          streamExpiresInSeconds =
            ((cachedStream.expiresAtMs - System.currentTimeMillis()) / 1000L)
              .coerceAtLeast(60L)
              .toInt(),
          headers = cachedStream.headers,
        )
      )
    }

    val isPlaybackLoadFailure = bypassExtensionForFallback.contains(mediaId) || addonTimedOut
    val shouldNotifyYtFallback =
      (canUseAddon && hasEnabledAddons && lockedQuality == AudioQuality.LOSSLESS) ||
        (isPlaybackLoadFailure && effectiveAudioQuality() == AudioQuality.LOSSLESS)

    if (mediaId.startsWith("addon_")) {
      val ytVideoId = runCatching {
        val query = "$knownTitle $knownArtist".trim()
        if (query.isNotBlank()) {
          withTimeoutOrNull(YOUTUBE_SEARCH_TIMEOUT_MS) {
            YouTube.search(query, YouTube.SearchFilter.FILTER_SONG)
              .getOrNull()
              ?.items
              ?.filterIsInstance<SongItem>()
              ?.firstOrNull()
              ?.id
          }
        } else {
          null
        }
      }
        .getOrNull()

      return if (ytVideoId != null) {
        resolveYouTubeWithOpusFallback(
            mediaId = mediaId,
            videoId = ytVideoId,
            targetQuality = lockedQuality,
          )
          .onSuccess {
            if (shouldNotifyYtFallback) {
              notifyLosslessFallback(knownTitle, isPlaybackLoadFailure = true)
            }
          }
      } else {
        Result.failure(
          PlaybackException(
            "Sumber audio ekstensi FLAC tidak tersedia atau dibatasi hak cipta.",
            null,
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
          )
        )
      }
    }

    return resolveYouTubeWithOpusFallback(
        mediaId = mediaId,
        videoId = mediaId,
        targetQuality = lockedQuality,
      )
      .onSuccess {
        if (shouldNotifyYtFallback) {
          notifyLosslessFallback(knownTitle, isPlaybackLoadFailure = isPlaybackLoadFailure)
        }
      }
  }

  private suspend fun resolveYouTubeWithOpusFallback(
    mediaId: String,
    videoId: String,
    targetQuality: AudioQuality,
  ): Result<PlaybackData> {
    val primary =
      withTimeoutOrNull(YOUTUBE_STAGE_TIMEOUT_MS) {
        YTPlayerUtils.playerResponseForPlayback(
          videoId = videoId,
          audioQuality = targetQuality,
          connectivityManager = connectivityManagerProvider(),
        )
      }
    if (primary != null && primary.isSuccess) {
      attemptingExtensionMediaIds.remove(mediaId)
      return primary
    }

    if (targetQuality != AudioQuality.OPUS && targetQuality != AudioQuality.LOW) {
      Timber.tag(TAG)
        .w(
          "YouTube resolve at %s %s for %s, downgrading to OPUS",
          targetQuality.name,
          if (primary == null) "timed out" else "failed",
          videoId,
        )
      val opusResult =
        withTimeoutOrNull(YOUTUBE_FALLBACK_TIMEOUT_MS) {
          YTPlayerUtils.playerResponseForPlayback(
            videoId = videoId,
            audioQuality = AudioQuality.OPUS,
            connectivityManager = connectivityManagerProvider(),
          )
        }
      if (opusResult != null && opusResult.isSuccess) {
        attemptingExtensionMediaIds.remove(mediaId)
        return opusResult
      }
      if (opusResult != null) return opusResult
    }

    return primary ?: Result.failure(java.net.SocketTimeoutException("YouTube stream resolve timed out"))
  }

  private suspend fun resolveKnownTrackInfo(mediaId: String): Triple<String?, String?, Long?> {
    val dbSong = database.song(mediaId).firstOrNull()
    val queueItem = runCatching {
      withTimeoutOrNull(MAIN_LOOKUP_TIMEOUT_MS) {
        withContext(Dispatchers.Main) {
          val player = playerProvider()
          player.findNextMediaItemById(mediaId) ?: player.mediaItems.find { it.mediaId == mediaId }
        }
      }
    }
      .getOrNull()
    val queueMeta = queueItem?.metadata
    val queueMediaMetadata = queueItem?.mediaMetadata
    val (trackedItem, trackedDurationMs) = trackedItemProvider()
    val trackedMeta = trackedItem?.takeIf { it.mediaId == mediaId }?.mediaMetadata

    val knownTitle =
      dbSong?.song?.title?.takeIf { it.isNotBlank() }
        ?: queueMeta?.title?.takeIf { it.isNotBlank() }
        ?: queueMediaMetadata?.title?.toString()?.takeIf { it.isNotBlank() }
        ?: trackedMeta?.title?.toString()?.takeIf { it.isNotBlank() }
    val knownArtist =
      dbSong?.artists?.joinToString { it.name }?.replace(" - Topic", "")?.takeIf { it.isNotBlank() }
        ?: queueMeta?.artists?.joinToString(", ") { it.name }?.takeIf { it.isNotBlank() }
        ?: queueMediaMetadata?.artist?.toString()?.takeIf { it.isNotBlank() }
        ?: trackedMeta?.artist?.toString()?.takeIf { it.isNotBlank() }
    val knownDuration =
      dbSong?.song?.duration?.let { if (it > 0) it * 1000L else null }
        ?: queueMeta?.duration?.takeIf { it > 0 }?.times(1000L)
        ?: trackedDurationMs.takeIf { trackedItem?.mediaId == mediaId && it > 0 }

    return Triple(knownTitle, knownArtist, knownDuration)
  }

  private fun notifyLosslessFallback(
    trackTitle: String?,
    isPlaybackLoadFailure: Boolean = false,
  ) {
    val showToast =
      runCatching { context.dataStore.get(ShowAudioFallbackToastKey, true) }.getOrDefault(true)
    if (!showToast) return

    val now = System.currentTimeMillis()
    if (now - lastFallbackToastAtMs < FALLBACK_TOAST_COOLDOWN_MS) return
    lastFallbackToastAtMs = now

    val report = extensionManager.builtInDiagnostics.value
    val loadFailed =
      isPlaybackLoadFailure ||
        (report?.resolvedProvider == null &&
          report?.failureKind == LosslessFailureKind.LOAD_FAILED)
    val reason =
      report?.resolvedSummary?.takeIf { report.resolvedProvider == null }
        ?: "Lossless unavailable"
    Timber.tag(TAG).w("Lossless fallback for '%s' (loadFailed=%s): %s", trackTitle.orEmpty(), loadFailed, reason)

    val message = formatLosslessFallbackMessage(trackTitle, loadFailed)
    scope.launch(Dispatchers.Main) {
      Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
  }

  private fun buildCustomServerPlaybackData(
    streamUrl: String,
    providerLabel: String,
  ): PlaybackData {
    val ext = streamUrl.substringBefore("?").substringAfterLast(".", "").lowercase()
    val isFlac = ext == "flac" || ext.isEmpty()
    val mime =
      when {
        isFlac -> "audio/flac; codecs=\"flac\""
        ext == "mp3" -> "audio/mpeg; codecs=\"mp3\""
        ext == "m4a" -> "audio/mp4; codecs=\"mp4a.40.2\""
        else -> "audio/flac; codecs=\"flac\""
      }
    return PlaybackData(
      audioConfig = null,
      videoDetails = null,
      playbackTracking = null,
      format =
        PlayerResponse.StreamingData.Format(
          itag = 0,
          url = streamUrl,
          mimeType = mime,
          bitrate = if (isFlac) 0 else 320000,
          width = null,
          height = null,
          contentLength = null,
          quality = if (isFlac) "Lossless ($providerLabel)" else "High ($providerLabel)",
          fps = null,
          qualityLabel = null,
          averageBitrate = if (isFlac) 0 else 320000,
          audioQuality = if (isFlac) "AUDIO_QUALITY_LOSSLESS" else "AUDIO_QUALITY_HIGH",
          approxDurationMs = null,
          audioSampleRate = null,
          audioChannels = 2,
          loudnessDb = null,
          lastModified = null,
          signatureCipher = null,
          cipher = null,
          audioTrack = null,
        ),
      streamUrl = streamUrl,
      streamExpiresInSeconds = 86400,
      headers = emptyMap(),
    )
  }

  private fun buildAddonPlaybackData(
    extStream: AddonStreamResponse,
    durationMs: Long? = null,
  ): PlaybackData {
    val flac =
      extStream.format.contains("flac", ignoreCase = true) ||
        (extStream.codec?.contains("flac", ignoreCase = true) == true)
    val is320 = extStream.quality.contains("320") || extStream.streamQuality.contains("320")
    val isAac =
      extStream.format.contains("m4a", ignoreCase = true) ||
        (extStream.codec?.contains("aac", ignoreCase = true) == true)
    val resolvedBitrate =
      extStream.bitrate?.takeIf { it > 0 }
        ?: AudioQualityClassifier.estimateBitrateBps(extStream.contentLength, durationMs)
        ?: if (flac) 0 else if (is320) 320000 else 160000
    val resolvedMime =
      when {
        flac -> "audio/flac; codecs=\"flac\""
        isAac -> "audio/mp4; codecs=\"mp4a.40.2\""
        else -> "audio/mpeg; codecs=\"mp3\""
      }
    return PlaybackData(
      audioConfig = null,
      videoDetails = null,
      playbackTracking = null,
      format =
        PlayerResponse.StreamingData.Format(
          itag = 0,
          url = extStream.url,
          mimeType = resolvedMime,
          bitrate = resolvedBitrate,
          width = null,
          height = null,
          contentLength = extStream.contentLength,
          quality =
            extStream.quality.ifBlank {
              if (flac) "lossless" else if (is320) "320kbps" else "medium"
            },
          fps = null,
          qualityLabel = null,
          averageBitrate = resolvedBitrate,
          audioQuality =
            when {
              flac -> "AUDIO_QUALITY_LOSSLESS"
              is320 -> "AUDIO_QUALITY_HIGH"
              else -> "AUDIO_QUALITY_MEDIUM"
            },
          approxDurationMs = null,
          audioSampleRate = extStream.sampleRate,
          audioChannels = 2,
          loudnessDb = null,
          lastModified = null,
          signatureCipher = null,
          cipher = null,
          audioTrack = null,
          bitDepth = extStream.bitDepth,
        ),
      streamUrl = extStream.url,
      streamExpiresInSeconds = 3600,
      headers = mapOf("User-Agent" to FlacHeaderInspector.DEFAULT_USER_AGENT),
    )
  }

  private fun persistResolvedFormat(
    mediaId: String,
    playbackData: PlaybackData,
    format: PlayerResponse.StreamingData.Format,
  ) {
    val codecs =
      when {
        format.mimeType.contains("flac", ignoreCase = true) -> "flac"
        format.mimeType.contains("alac", ignoreCase = true) -> "alac"
        else ->
          format.mimeType
            .substringAfter("codecs=", "\"\"")
            .substringBefore(";")
            .removeSurrounding("\"")
            .takeIf { it.isNotEmpty() && it != "\"\"" }
            ?: when {
              format.mimeType.contains("mp4", ignoreCase = true) ||
                format.mimeType.contains("m4a", ignoreCase = true) -> "mp4a"
              format.mimeType.contains("webm", ignoreCase = true) ||
                format.mimeType.contains("opus", ignoreCase = true) -> "opus"
              format.mimeType.contains("mpeg", ignoreCase = true) ||
                format.mimeType.contains("mp3", ignoreCase = true) -> "mp3"
              else -> "unknown"
            }
      }
    database.query {
      upsert(
        FormatEntity(
          id = mediaId,
          itag = format.itag,
          mimeType = format.mimeType.split(";")[0],
          codecs = codecs,
          bitrate = format.bitrate,
          sampleRate = format.audioSampleRate,
          contentLength = format.contentLength ?: 0L,
          loudnessDb = playbackData.audioConfig?.loudnessDb,
          perceptualLoudnessDb = playbackData.audioConfig?.perceptualLoudnessDb,
          playbackUrl = playbackData.playbackTracking?.videostatsPlaybackUrl?.baseUrl,
          bitDepth = format.bitDepth,
        )
      )
    }
  }

  private fun mapResolveFailure(throwable: Throwable, dataSpec: DataSpec): IOException {
    val (message, errorCode) =
      when (throwable) {
        is PlaybackException ->
          (throwable.message ?: context.getString(R.string.error_unknown)) to throwable.errorCode
        is java.net.ConnectException,
        is java.net.UnknownHostException ->
          context.getString(R.string.error_no_internet) to
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
        is kotlinx.coroutines.TimeoutCancellationException,
        is java.net.SocketTimeoutException ->
          context.getString(R.string.error_timeout) to
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
        else ->
          context.getString(R.string.error_unknown) to PlaybackException.ERROR_CODE_REMOTE_ERROR
      }
    val ioCause = (throwable as? IOException) ?: IOException(message, throwable)
    return HttpDataSource.HttpDataSourceException(
      message,
      ioCause,
      dataSpec,
      errorCode,
      HttpDataSource.HttpDataSourceException.TYPE_OPEN,
    )
  }

  private fun ensureCompatiblePlayerCache(
    mediaId: String,
    expectedMimeType: String,
    previousDbFormat: FormatEntity? = null,
    expectedItag: Int? = null,
    expectedContentLength: Long? = null,
    expectedSampleRate: Int? = null,
    expectedBitDepth: Int? = null,
    forceBypass: Boolean = false,
  ): Boolean {
    val expectedMimeBase = expectedMimeType.substringBefore(";").trim()
    val expectFlac = expectedMimeBase.contains("flac", ignoreCase = true)
    val dbFormatChanged =
      previousDbFormat != null &&
        (!previousDbFormat.mimeType
          .substringBefore(";")
          .trim()
          .equals(expectedMimeBase, ignoreCase = true) ||
          (expectedItag != null && previousDbFormat.itag != expectedItag))

    val cachedPlayerLength = runCatching {
      ContentMetadata.getContentLength(playerCache.getContentMetadata(mediaId)).takeIf {
        it != C.LENGTH_UNSET.toLong() && it > 0L
      }
    }
      .getOrNull()

    val validExpectedLength = expectedContentLength?.takeIf { it > 0L }
    val validExpectedSampleRate = expectedSampleRate?.takeIf { it > 0 }
    val validExpectedBitDepth = expectedBitDepth?.takeIf { it > 0 }
    val cachedSampleRate = previousDbFormat?.sampleRate
    val cachedBitDepth = previousDbFormat?.bitDepth
    val metadataMismatch =
      (validExpectedLength != null &&
        cachedPlayerLength != null &&
        cachedPlayerLength != validExpectedLength) ||
        (validExpectedLength != null &&
          previousDbFormat != null &&
          previousDbFormat.contentLength > 0L &&
          previousDbFormat.contentLength != validExpectedLength) ||
        (validExpectedSampleRate != null &&
          cachedSampleRate != null &&
          cachedSampleRate > 0 &&
          cachedSampleRate != validExpectedSampleRate) ||
        (validExpectedBitDepth != null &&
          cachedBitDepth != null &&
          cachedBitDepth > 0 &&
          cachedBitDepth != validExpectedBitDepth)

    val headerMismatch = runCatching {
      val firstSpan =
        playerCache.getCachedSpans(mediaId).firstOrNull {
          it.isCached && it.position == 0L && it.length >= 4L
        } ?: return@runCatching false
      val file = firstSpan.file ?: return@runCatching false
      val readLen = minOf(42L, firstSpan.length).toInt()
      val header =
        file.inputStream().use { input ->
          val buf = ByteArray(readLen)
          var offset = 0
          while (offset < readLen) {
            val count = input.read(buf, offset, readLen - offset)
            if (count == -1) break
            offset += count
          }
          if (offset >= 4) buf.copyOf(offset) else null
        } ?: return@runCatching false

      val isFlacHeader =
        (header[0] == 0x66.toByte() &&
          header[1] == 0x4C.toByte() &&
          header[2] == 0x61.toByte() &&
          header[3] == 0x43.toByte()) ||
          (header[0] == 0x49.toByte() && header[1] == 0x44.toByte() && header[2] == 0x33.toByte())
      if (expectFlac != isFlacHeader) return@runCatching true

      if (expectFlac && header.size >= 22) {
        val parsed = FlacHeaderInspector.parseHeader(header)
        if (
          validExpectedSampleRate != null &&
            parsed.sampleRate != null &&
            parsed.sampleRate != validExpectedSampleRate
        ) {
          return@runCatching true
        }
        if (
          validExpectedBitDepth != null &&
            parsed.bitDepth != null &&
            parsed.bitDepth != validExpectedBitDepth
        ) {
          return@runCatching true
        }
      }
      false
    }
      .getOrDefault(false)

    if (forceBypass || dbFormatChanged || metadataMismatch || headerMismatch) {
      runCatching { playerCache.removeResource(mediaId) }
      runCatching { playerCache.removeResource("${mediaId}_diff") }
      return runCatching { playerCache.getCachedSpans(mediaId).isNotEmpty() }.getOrDefault(false)
    }
    return false
  }

  suspend fun getStreamUrl(mediaId: String): String? =
    withContext(Dispatchers.IO) {
      runCatching {
        YTPlayerUtils.playerResponseForPlayback(
            videoId = mediaId,
            audioQuality = currentAudioQuality(),
            connectivityManager = connectivityManagerProvider(),
          )
          .getOrNull()
          ?.streamUrl
      }
        .onFailure { Timber.e(it, "Failed to get stream URL for Cast") }
        .getOrNull()
    }

  fun preloadUpcomingItems(preloadEnabled: Boolean, preloadLimit: Int, preloadLyrics: Boolean) {
    if (!preloadEnabled) return
    val player = playerProvider()
    val currentIndex = player.currentMediaItemIndex
    if (currentIndex == C.INDEX_UNSET) return

    val limit = minOf(preloadLimit, player.mediaItemCount - currentIndex - 1)
    if (limit <= 0) return

    val upcomingMediaIds = (1..limit).map { player.getMediaItemAt(currentIndex + it).mediaId }
    cancelPreload()
    preloadJob =
      scope.launch(Dispatchers.IO) {
        delay(8000L)
        for (mediaId in upcomingMediaIds) {
          if (currentPlayingMediaIdProvider() == mediaId) continue
          preloadSingleItem(mediaId, preloadLyrics)
        }
      }
  }

  private suspend fun preloadSingleItem(mediaId: String, preloadLyrics: Boolean) {
    val isDownloaded = downloadCache.getCachedSpans(mediaId).isNotEmpty()
    val effectiveQuality = effectiveAudioQuality()
    val bypassExtension = bypassExtensionForFallback.contains(mediaId)
    val preloadQuality =
      if (bypassExtension && effectiveQuality.permitsAddons()) AudioQuality.OPUS
      else effectiveQuality
    val cached = songUrlCache["${mediaId}_${preloadQuality.name}"]

    if (!mediaId.isLocalMediaId() && (cached == null || !cached.isFromExtension) && !isDownloaded) {
      runCatching {
        val preferExtension = runCatching {
          context.dataStore.get(PreferExtensionAudioKey, true)
        }
          .getOrDefault(true)
        val canUseAddon =
          !bypassExtension && preferExtension && preloadQuality.permitsAddons()

        val extStream =
          if (canUseAddon && extensionManager.hasEnabledAddons()) {
            val (title, artist, duration) = resolveKnownTrackInfo(mediaId)
            extensionManager.resolveStream(
              title = title,
              artist = artist,
              duration = duration,
              videoId = mediaId,
              quality = preloadQuality,
              excludedProviders = excludedExtensionProvidersByMediaId[mediaId].orEmpty(),
              excludedStreamUrls = excludedExtensionUrlsByMediaId[mediaId].orEmpty(),
            )
          } else {
            null
          }

        if (extStream != null) {
          extStream.providerId?.let { activeExtensionProviderByMediaId[mediaId] = it }
          activeExtensionUrlByMediaId[mediaId] = extStream.url
          val stream =
            ResolvedStream.from(
              buildAddonPlaybackData(extStream, knownDurationForPreload(mediaId)),
              isFromExtension = true,
            )
          songUrlCache["${mediaId}_${preloadQuality.name}"] = stream
          aotPreloadStream(mediaId, stream)
          return@runCatching
        }

        if (mediaId.startsWith("addon_") && !bypassExtension) return@runCatching

        YTPlayerUtils.playerResponseForPlayback(
            videoId = mediaId,
            audioQuality = preloadQuality,
            connectivityManager = connectivityManagerProvider(),
          )
          .getOrNull()
          ?.let { playback ->
            val stream = ResolvedStream.from(playback, isFromExtension = false)
            songUrlCache["${mediaId}_${preloadQuality.name}"] = stream
            aotPreloadStream(mediaId, stream)
          }
      }
    }

    if (preloadLyrics && database.lyrics(mediaId).firstOrNull() == null) {
      val dbSong = database.song(mediaId).firstOrNull() ?: return
      runCatching {
        val metadata =
          MediaMetadata(
            id = dbSong.song.id,
            title = dbSong.song.title,
            artists = dbSong.artists.map { MediaMetadata.Artist(it.id, it.name) },
            duration = dbSong.song.duration,
            thumbnailUrl = dbSong.thumbnailUrl,
          )
        val lyricsResult = lyricsHelper.getLyrics(metadata)
        val fetched = lyricsResult.lyrics?.trim().orEmpty()
        if (fetched.isNotBlank() && fetched != LyricsEntity.LYRICS_NOT_FOUND) {
          database.query {
            upsert(
              LyricsEntity(
                id = mediaId,
                lyrics = fetched,
                provider = lyricsResult.providerName,
              )
            )
          }
        }
      }
    }
  }

  private suspend fun knownDurationForPreload(mediaId: String): Long? =
    database.song(mediaId).firstOrNull()?.song?.duration?.let { if (it > 0) it * 1000L else null }

  private suspend fun aotPreloadStream(mediaId: String, stream: ResolvedStream) {
    if (playerCacheEvictor.maxBytes <= 0L) return
    if (currentPlayingMediaIdProvider() == mediaId) return
    val job = currentCoroutineContext().job
    var writer: CacheWriter? = null
    val cancellationHandle = job.invokeOnCompletion {
      if (it != null) {
        writer?.cancel()
      }
    }
    runCatching {
      val cacheKey =
        if (
          ensureCompatiblePlayerCache(
            mediaId = mediaId,
            expectedMimeType = stream.mimeType,
            expectedContentLength = stream.contentLength,
            expectedSampleRate = stream.sampleRate,
            expectedBitDepth = stream.bitDepth,
          )
        ) {
          "${mediaId}_diff"
        } else {
          mediaId
        }
      val dataSpec =
        DataSpec.Builder()
          .setUri(stream.url.toUri())
          .setHttpRequestHeaders(stream.headers)
          .setKey(cacheKey)
          .setPosition(0L)
          .setLength(PRELOAD_AOT_MAX_BYTES)
          .build()
      val cacheWriter =
        CacheWriter(createCacheDataSource().createDataSource(), dataSpec, null, null)
      writer = cacheWriter
      activePreloadWriter = cacheWriter
      if (!job.isCancelled && currentPlayingMediaIdProvider() != mediaId) {
        cacheWriter.cache()
      }
    }
      .onFailure { e ->
        if (e !is kotlinx.coroutines.CancellationException && !job.isCancelled) {
          Timber.tag(TAG).e(e, "AOT Preloading bytes failed for %s", mediaId)
        }
      }
    activePreloadWriter = null
    cancellationHandle.dispose()
  }

  companion object {
    private const val TAG = "MusicService"
    private const val PRELOAD_AOT_MAX_BYTES = 2L * 1024L * 1024L
    private const val FALLBACK_TOAST_COOLDOWN_MS = 6_000L
    private const val ADDON_RESOLVE_TIMEOUT_MS = 12_000L
    private const val YOUTUBE_SEARCH_TIMEOUT_MS = 6_000L
    private const val YOUTUBE_STAGE_TIMEOUT_MS = 12_000L
    private const val YOUTUBE_FALLBACK_TIMEOUT_MS = 10_000L
    private const val RESOLVE_TIMEOUT_MS = 38_000L
    private const val MAIN_LOOKUP_TIMEOUT_MS = 1_500L

    internal fun formatLosslessFallbackMessage(trackTitle: String?, loadFailed: Boolean): String {
      val label = trackTitle?.takeIf { it.isNotBlank() } ?: "Track"
      return if (loadFailed) {
        "$label: Gagal memuat FLAC"
      } else {
        "$label: FLAC tidak tersedia"
      }
    }
  }
}
