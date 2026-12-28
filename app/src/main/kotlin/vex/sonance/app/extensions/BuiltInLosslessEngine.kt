package vex.sonance.app.extensions

import timber.log.Timber
import java.io.IOException
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.roundToInt
import vex.sonance.app.constants.AudioQuality

data class BuiltInEngineEndpoints(
  val tidalMirrors: List<String> = emptyList(),
  val sourcesRegistryUrl: String =
    "https://raw.githubusercontent.com/kipavy/spotube-plugin-lossless-sources/main/sources.json",
  val monochromeBaseUrl: String = "https://apiv2.monochrome.st/default",
  val luoyueBaseUrl: String = "https://luoyue-api-cf.vincentzyu233.cn",
  val gdStudioBaseUrl: String = "https://music-api.gdstudio.xyz",
  val neteaseDetailUrl: String = "https://music.163.com/api/song/detail/",
  val qobuzDlBaseUrl: String = "https://qobuz-dll.foreyou.workers.dev",
  val instableBaseUrl: String = "https://instable.arcod.xyz",
  val lastBabeBaseUrl: String = "https://lastbabe.velixir.run",
  val deezerBaseUrl: String = "https://dzr.tabs-vs-spaces.wtf",
  val qijieyaMetingUrl: String = "https://api.qijieya.cn/meting/",
)

data class LosslessProviderStatus(
  val providerId: String,
  val ok: Boolean,
  val detail: String,
)

enum class LosslessFailureKind {
  NOT_AVAILABLE,
  LOAD_FAILED,
}

data class LosslessDiagnosticsReport(
  val trackLabel: String,
  val resolvedProvider: String?,
  val resolvedSummary: String,
  val providerStatuses: List<LosslessProviderStatus>,
  val failureKind: LosslessFailureKind? = null,
  val timestampMs: Long = System.currentTimeMillis(),
)

/**
 * Native in-process lossless audio engine that resolves and verifies FLAC streams directly from
 * multi-provider upstream APIs (Tidal HiFi mirrors, Monochrome, Qobuz-DL, Instable, LastBabe, and
 * Deezer fallback) without routing through an external extension proxy server.
 */
@Singleton
class BuiltInLosslessEngine
internal constructor(
  private val httpClient: OkHttpClient,
  private val endpoints: BuiltInEngineEndpoints,
  private val inspectStreams: Boolean = true,
) {
  @Inject
  constructor() :
    this(
      httpClient =
        OkHttpClient.Builder()
          .connectTimeout(6, TimeUnit.SECONDS)
          .readTimeout(8, TimeUnit.SECONDS)
          .callTimeout(12, TimeUnit.SECONDS)
          .fastFallback(true)
          .build(),
      endpoints = BuiltInEngineEndpoints(),
      inspectStreams = true,
    )

  private val json = Json { ignoreUnknownKeys = true }

  private data class CachedSearch(val tracks: List<AddonTrack>, val expiresAtMs: Long)

  private data class ProviderSearchResult(
    val tracks: List<AddonTrack>,
    val errorReason: String? = null,
  )

  private data class JsonFetchResult(
    val element: JsonElement? = null,
    val errorReason: String? = null,
  )

  private data class ProviderAttempt(
    val provider: SourceProvider,
    val status: LosslessProviderStatus,
    val stream: AddonStreamResponse? = null,
    val isLossyOnlyFallback: Boolean = false,
    val searchCompletedCleanly: Boolean = false,
    val loadFailed: Boolean = false,
  )

  private val searchCache = ConcurrentHashMap<String, CachedSearch>()
  private val neteaseMetaCache = ConcurrentHashMap<String, Pair<Int?, String?>>()
  private val providerCooldownUntilMs = ConcurrentHashMap<String, Long>()
  private val providerFailStreak = ConcurrentHashMap<String, Int>()
  private val tidalMirrorCooldownUntilMs = ConcurrentHashMap<String, Long>()
  private val discoveryMutex = Mutex()
  @Volatile private var discoveredTidalMirrors: List<String> = emptyList()
  @Volatile private var discoveredAtMs: Long = 0L
  private val lastBabeMintMutex = Mutex()
  @Volatile private var lastBabeMintedBase: String? = null
  @Volatile private var lastBabeExpiresAtMs: Long = 0L

  private val _lastDiagnostics = MutableStateFlow<LosslessDiagnosticsReport?>(null)
  val lastDiagnostics: StateFlow<LosslessDiagnosticsReport?> = _lastDiagnostics.asStateFlow()

  fun clearDiagnostics() {
    _lastDiagnostics.value = null
  }

  private interface SourceProvider {
    val id: String
    val priority: Int
    val isLosslessCapable: Boolean

    suspend fun searchWithStatus(query: String, quality: AudioQuality): ProviderSearchResult

    suspend fun getStream(upstreamId: String, quality: AudioQuality): AddonStreamResponse?
  }

  private val providers: List<SourceProvider> =
    listOf(
      LuoyueNetEaseProvider(),
      QijieyaMetingProvider(),
      GdStudioProvider(source = "netease", id = "netease", priority = 3),
      GdStudioProvider(source = "joox", id = "joox", priority = 4),
      TidalHiFiProvider(),
      MonochromeProvider(),
      QobuzDlProvider(),
      InstableProvider(),
      LastBabeProvider(),
      DeezerProvider(),
    )

  suspend fun search(query: String, quality: AudioQuality = AudioQuality.LOSSLESS): List<AddonTrack> =
    withContext(Dispatchers.IO) {
      val trimmed = query.trim()
      if (trimmed.isEmpty()) return@withContext emptyList()

      coroutineScope {
        providers
          .map { provider ->
            async {
              val tracks =
                withTimeoutOrNull(SEARCH_PROVIDER_TIMEOUT_MS) {
                  runCatching { searchCached(provider, trimmed, quality).tracks }
                    .getOrDefault(emptyList())
                } ?: emptyList()
              tracks.map { track ->
                track.copy(id = encodeSourceTrackId(provider.id, track.id))
              }
            }
          }
          .awaitAll()
          .flatten()
      }
    }

  suspend fun resolveDirect(
    rawTrackId: String,
    quality: AudioQuality = AudioQuality.LOSSLESS,
  ): AddonStreamResponse? =
    withContext(Dispatchers.IO) {
      val (providerId, upstreamId) = decodeSourceTrackId(rawTrackId) ?: return@withContext null
      val provider = providers.firstOrNull { it.id == providerId } ?: return@withContext null
      val stream =
        withTimeoutOrNull(STREAM_PROVIDER_TIMEOUT_MS) {
          runCatching { provider.getStream(upstreamId, quality) }.getOrNull()
        }
      if (stream == null) {
        val status = LosslessProviderStatus(providerId, ok = false, detail = "stream unavailable")
        _lastDiagnostics.value =
          LosslessDiagnosticsReport(
            trackLabel = rawTrackId,
            resolvedProvider = null,
            resolvedSummary = "Direct stream failed ($providerId)",
            providerStatuses = listOf(status),
            failureKind = LosslessFailureKind.LOAD_FAILED,
          )
        Timber.tag(TAG).w("Built-in direct stream unavailable for %s via %s", rawTrackId, providerId)
        return@withContext null
      }
      val (verified, failureReason) = verifyAndEnrichStreamDetailed(stream)
      if (verified == null) {
        val reason = failureReason ?: "invalid stream"
        _lastDiagnostics.value =
          LosslessDiagnosticsReport(
            trackLabel = rawTrackId,
            resolvedProvider = null,
            resolvedSummary = "Probe failed ($reason)",
            providerStatuses = listOf(LosslessProviderStatus(providerId, ok = false, detail = reason)),
            failureKind = LosslessFailureKind.LOAD_FAILED,
          )
        Timber.tag(TAG).w("Built-in direct probe failed for %s (%s): %s", rawTrackId, providerId, reason)
        return@withContext null
      }
      _lastDiagnostics.value =
        LosslessDiagnosticsReport(
          trackLabel = rawTrackId,
          resolvedProvider = providerId,
          resolvedSummary = formatStreamSummary(verified),
          providerStatuses =
            listOf(LosslessProviderStatus(providerId, ok = true, detail = formatStreamSummary(verified))),
        )
      verified
    }

  suspend fun resolveStream(
    candidateQueries: List<String>,
    title: String,
    artist: String,
    durationMs: Long?,
    quality: AudioQuality,
    requireQualityMatch: Boolean,
    excludedProviders: Set<String> = emptySet(),
    excludedStreamUrls: Set<String> = emptySet(),
  ): AddonStreamResponse? =
    withContext(Dispatchers.IO) {
      val trackLabel = listOf(title, artist).filter { it.isNotBlank() }.joinToString(" - ")
      if (candidateQueries.isEmpty()) {
        _lastDiagnostics.value =
          LosslessDiagnosticsReport(
            trackLabel = trackLabel,
            resolvedProvider = null,
            resolvedSummary = "No query",
            providerStatuses = emptyList(),
            failureKind = LosslessFailureKind.NOT_AVAILABLE,
          )
        return@withContext null
      }
      val nowMs = System.currentTimeMillis()
      val nonExcludedProviders = providers.filterNot { it.id in excludedProviders }
      if (nonExcludedProviders.isEmpty()) {
        _lastDiagnostics.value =
          LosslessDiagnosticsReport(
            trackLabel = trackLabel,
            resolvedProvider = null,
            resolvedSummary = "All providers excluded",
            providerStatuses = emptyList(),
            failureKind =
              if (excludedProviders.isNotEmpty()) LosslessFailureKind.LOAD_FAILED
              else LosslessFailureKind.NOT_AVAILABLE,
          )
        return@withContext null
      }
      val healthyProviders =
        nonExcludedProviders.filter { (providerCooldownUntilMs[it.id] ?: 0L) <= nowMs }
      val activeProviders = healthyProviders.ifEmpty { nonExcludedProviders }

      val statusMap = ConcurrentHashMap<String, LosslessProviderStatus>()
      for (provider in nonExcludedProviders) {
        if (provider !in activeProviders) {
          statusMap[provider.id] =
            LosslessProviderStatus(provider.id, ok = false, detail = "cooldown")
        }
      }
      val deadlineMs = System.currentTimeMillis() + OVERALL_RESOLVE_TIMEOUT_MS
      var lossyFallback: AddonStreamResponse? = null
      var lossyFallbackProviderId: String? = null
      var anyStreamLoadFailed = false
      var anySearchCompleted = false

      for (query in candidateQueries.take(MAX_CANDIDATE_QUERIES)) {
        val queryRemainingMs = deadlineMs - System.currentTimeMillis()
        if (queryRemainingMs < 800L) {
          anyStreamLoadFailed = true
          break
        }

        val resultsChannel = Channel<ProviderAttempt>(Channel.UNLIMITED)
        val pendingPriorities = activeProviders.map { it.priority }.toMutableSet()
        var bestLossless: Pair<SourceProvider, AddonStreamResponse>? = null
        var bestLossy: Pair<SourceProvider, AddonStreamResponse>? = null
        var graceDeadlineMs = Long.MAX_VALUE

        val parentJob = currentCoroutineContext()[Job]
        // Detach from parentJob so withContext returns the winning stream immediately without
        // waiting on slower/stalled upstream HTTP calls in sibling provider coroutines.
        val attemptScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val parentCancelHandle = parentJob?.invokeOnCompletion { attemptScope.cancel() }
        try {
          activeProviders.forEach { provider ->
            attemptScope.launch {
              val attempt =
                evaluateProviderForQuery(
                  provider = provider,
                  query = query,
                  title = title,
                  artist = artist,
                  durationMs = durationMs,
                  quality = quality,
                  requireQualityMatch = requireQualityMatch,
                  excludedStreamUrls = excludedStreamUrls,
                  deadlineMs = deadlineMs,
                )
              resultsChannel.trySend(attempt)
            }
          }

          var receivedCount = 0
          while (receivedCount < activeProviders.size) {
            val now = System.currentTimeMillis()
            val overallLeft = deadlineMs - now
            if (overallLeft <= 0L) break

            if (bestLossless != null && pendingPriorities.none { it < bestLossless!!.first.priority }) {
              break
            }

            val waitMs =
              if (bestLossless != null) {
                minOf(overallLeft, (graceDeadlineMs - now).coerceAtLeast(0L))
              } else {
                overallLeft
              }
            if (waitMs <= 0L) break

            val attempt = withTimeoutOrNull(waitMs) { resultsChannel.receive() } ?: break
            receivedCount++
            pendingPriorities.remove(attempt.provider.priority)
            statusMap[attempt.provider.id] = attempt.status
            if (attempt.searchCompletedCleanly) anySearchCompleted = true
            if (attempt.loadFailed) anyStreamLoadFailed = true

            val resolvedStream = attempt.stream
            if (resolvedStream != null) {
              if (attempt.isLossyOnlyFallback) {
                val currentLossy = bestLossy
                if (currentLossy == null || attempt.provider.priority < currentLossy.first.priority) {
                  bestLossy = attempt.provider to resolvedStream
                }
              } else {
                val currentWinner = bestLossless
                if (currentWinner == null || attempt.provider.priority < currentWinner.first.priority) {
                  bestLossless = attempt.provider to resolvedStream
                  if (graceDeadlineMs == Long.MAX_VALUE) {
                    graceDeadlineMs =
                      minOf(deadlineMs, System.currentTimeMillis() + PRIORITY_GRACE_MS)
                  }
                }
              }
            }
          }
        } finally {
          parentCancelHandle?.dispose()
          attemptScope.cancel()
          resultsChannel.close()
        }

        val winner = bestLossless
        if (winner != null) {
          val (provider, enriched) = winner
          val summary = formatStreamSummary(enriched)
          statusMap[provider.id] = LosslessProviderStatus(provider.id, ok = true, detail = summary)
          _lastDiagnostics.value =
            LosslessDiagnosticsReport(
              trackLabel = trackLabel,
              resolvedProvider = provider.id,
              resolvedSummary = "$summary via ${provider.id}",
              providerStatuses = providers.mapNotNull { statusMap[it.id] },
            )
          Timber.tag(TAG).i(
            "Built-in engine resolved %s via %s: %s (%sHz/%sbit)",
            quality.name,
            provider.id,
            enriched.format,
            enriched.sampleRate,
            enriched.bitDepth,
          )
          runCatching {
            android.util.Log.i(
              TAG,
              "Resolved ${quality.name} via ${provider.id} for '$trackLabel': ${enriched.format} (${enriched.sampleRate}Hz/${enriched.bitDepth}bit)",
            )
          }
          return@withContext enriched.copy(providerId = provider.id)
        }

        if (lossyFallback == null && bestLossy != null) {
          lossyFallbackProviderId = bestLossy!!.first.id
          lossyFallback = bestLossy!!.second
        }
      }

      if (lossyFallback != null) {
        val summary = "${formatStreamSummary(lossyFallback)} (lossy fallback)"
        _lastDiagnostics.value =
          LosslessDiagnosticsReport(
            trackLabel = trackLabel,
            resolvedProvider = lossyFallbackProviderId,
            resolvedSummary = summary,
            providerStatuses = providers.mapNotNull { statusMap[it.id] },
          )
        return@withContext lossyFallback.copy(providerId = lossyFallbackProviderId)
      }

      val orderedStatuses = providers.mapNotNull { statusMap[it.id] }
      val compactReasons = orderedStatuses.joinToString(", ") { "${it.providerId}:${it.detail}" }
      val failureKind =
        if (anyStreamLoadFailed || !anySearchCompleted) {
          LosslessFailureKind.LOAD_FAILED
        } else {
          LosslessFailureKind.NOT_AVAILABLE
        }
      _lastDiagnostics.value =
        LosslessDiagnosticsReport(
          trackLabel = trackLabel,
          resolvedProvider = null,
          resolvedSummary = "Fallback to YouTube ($compactReasons)",
          providerStatuses = orderedStatuses,
          failureKind = failureKind,
        )
      Timber.tag(TAG).w("Built-in lossless failed for '%s' (%s): %s", trackLabel, failureKind, compactReasons)
      runCatching {
        android.util.Log.w(TAG, "Built-in lossless failed for '$trackLabel' ($failureKind): $compactReasons")
      }
      null
    }

  private suspend fun evaluateProviderForQuery(
    provider: SourceProvider,
    query: String,
    title: String,
    artist: String,
    durationMs: Long?,
    quality: AudioQuality,
    requireQualityMatch: Boolean,
    excludedStreamUrls: Set<String>,
    deadlineMs: Long,
  ): ProviderAttempt {
    val searchBudgetMs = (deadlineMs - System.currentTimeMillis()).coerceAtLeast(1L)
    val searchTimeoutMs = minOf(SEARCH_PROVIDER_TIMEOUT_MS, searchBudgetMs)
    var searchTimedOut = false
    val searchResult =
      withTimeoutOrNull(searchTimeoutMs) {
        try {
          searchCached(provider, query, quality)
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          Timber.tag(TAG).w(e, "Provider %s search error for '%s'", provider.id, query)
          ProviderSearchResult(tracks = emptyList(), errorReason = e.javaClass.simpleName)
        }
      } ?: run {
        searchTimedOut = true
        ProviderSearchResult(emptyList(), "search timeout")
      }

    if (searchTimedOut) {
      recordProviderFailure(provider.id, "search timeout")
      return ProviderAttempt(
        provider = provider,
        status = LosslessProviderStatus(provider.id, ok = false, detail = "search timeout"),
        loadFailed = true,
      )
    }

    if (searchResult.tracks.isEmpty()) {
      val reason = searchResult.errorReason
      if (reason != null) {
        recordProviderFailure(provider.id, reason)
      } else {
        recordProviderHealthySearch(provider.id)
      }
      return ProviderAttempt(
        provider = provider,
        status = LosslessProviderStatus(provider.id, ok = false, detail = reason ?: "no results"),
        searchCompletedCleanly = (reason == null),
      )
    }

    recordProviderHealthySearch(provider.id)
    val matchedTrack = ExtensionManager.selectBestMatch(searchResult.tracks, title, artist, durationMs)
    if (matchedTrack == null) {
      return ProviderAttempt(
        provider = provider,
        status =
          LosslessProviderStatus(
            provider.id,
            ok = false,
            detail = "no match (${searchResult.tracks.size} candidates)",
          ),
        searchCompletedCleanly = true,
      )
    }

    val remainingBeforeStreamMs = deadlineMs - System.currentTimeMillis()
    if (remainingBeforeStreamMs <= 600L) {
      return ProviderAttempt(
        provider = provider,
        status = LosslessProviderStatus(provider.id, ok = false, detail = "resolve budget exceeded"),
        searchCompletedCleanly = true,
        loadFailed = true,
      )
    }

    var streamTimedOut = false
    val rawStream =
      withTimeoutOrNull(minOf(STREAM_PROVIDER_TIMEOUT_MS, remainingBeforeStreamMs)) {
        try {
          provider.getStream(matchedTrack.id, quality)
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          Timber.tag(TAG).w(e, "Provider %s stream error for id=%s", provider.id, matchedTrack.id)
          null
        }
      } ?: run {
        streamTimedOut = true
        null
      }

    if (rawStream == null) {
      val reason = if (streamTimedOut) "stream timeout" else "stream unavailable"
      recordProviderFailure(provider.id, reason)
      return ProviderAttempt(
        provider = provider,
        status = LosslessProviderStatus(provider.id, ok = false, detail = reason),
        searchCompletedCleanly = true,
        loadFailed = true,
      )
    }

    if (rawStream.url in excludedStreamUrls) {
      return ProviderAttempt(
        provider = provider,
        status = LosslessProviderStatus(provider.id, ok = false, detail = "excluded stream"),
        searchCompletedCleanly = true,
        loadFailed = true,
      )
    }

    val remainingBeforeProbeMs = (deadlineMs - System.currentTimeMillis()).coerceAtLeast(1_000L)
    val (verified, failureReason) =
      verifyAndEnrichStreamDetailed(rawStream, maxProbeTimeoutMs = remainingBeforeProbeMs)
    if (verified == null) {
      val reason = failureReason ?: "invalid stream"
      recordProviderFailure(provider.id, reason)
      return ProviderAttempt(
        provider = provider,
        status = LosslessProviderStatus(provider.id, ok = false, detail = reason),
        searchCompletedCleanly = true,
        loadFailed = true,
      )
    }

    recordProviderSuccess(provider.id)
    val enriched = enrichCalculatedBitrate(verified, durationMs, matchedTrack.duration)

    if (requireQualityMatch && !ExtensionManager.isStreamMatchingQuality(enriched, quality)) {
      return ProviderAttempt(
        provider = provider,
        status =
          LosslessProviderStatus(
            provider.id,
            ok = false,
            detail = "quality mismatch (${enriched.format})",
          ),
        searchCompletedCleanly = true,
      )
    }

    if (
      quality == AudioQuality.LOSSLESS &&
        !ExtensionManager.isFlacStream(enriched) &&
        ExtensionManager.isExplicitLossyStream(enriched)
    ) {
      return ProviderAttempt(
        provider = provider,
        status =
          LosslessProviderStatus(
            provider.id,
            ok = false,
            detail = "lossy only (${enriched.format})",
          ),
        stream = enriched,
        isLossyOnlyFallback = true,
        searchCompletedCleanly = true,
      )
    }

    val summary = formatStreamSummary(enriched)
    return ProviderAttempt(
      provider = provider,
      status = LosslessProviderStatus(provider.id, ok = true, detail = summary),
      stream = enriched,
      searchCompletedCleanly = true,
    )
  }

  private fun recordProviderSuccess(providerId: String) {
    providerFailStreak.remove(providerId)
    providerCooldownUntilMs.remove(providerId)
  }

  private fun recordProviderHealthySearch(providerId: String) {
    providerFailStreak.remove(providerId)
  }

  private fun recordProviderFailure(providerId: String, reason: String) {
    val isHardFail =
      reason.startsWith("HTTP 400") ||
        reason.startsWith("HTTP 401") ||
        reason.startsWith("HTTP 403") ||
        reason.startsWith("HTTP 404") ||
        reason.contains("non-JSON", ignoreCase = true) ||
        reason.contains("non-audio", ignoreCase = true) ||
        reason.contains("challenge unavailable", ignoreCase = true) ||
        reason.contains("blocked upstream", ignoreCase = true)

    val now = System.currentTimeMillis()
    if (isHardFail) {
      providerCooldownUntilMs[providerId] = now + PROVIDER_HARD_FAIL_COOLDOWN_MS
      return
    }
    val streak = (providerFailStreak[providerId] ?: 0) + 1
    providerFailStreak[providerId] = streak
    if (streak >= 2) {
      providerCooldownUntilMs[providerId] = now + PROVIDER_TRANSIENT_COOLDOWN_MS
    }
  }

  private suspend fun searchCached(
    provider: SourceProvider,
    query: String,
    quality: AudioQuality,
  ): ProviderSearchResult {
    val key = "${provider.id}\u0000${quality.name}\u0000${query.lowercase()}"
    val now = System.currentTimeMillis()
    searchCache[key]?.let { cached ->
      if (cached.expiresAtMs > now) return ProviderSearchResult(cached.tracks)
      searchCache.remove(key)
    }
    val fresh = provider.searchWithStatus(query, quality)
    if (fresh.tracks.isNotEmpty()) {
      if (searchCache.size >= MAX_SEARCH_CACHE_ENTRIES) {
        val expiredKeys = searchCache.entries.filter { it.value.expiresAtMs <= now }.map { it.key }
        expiredKeys.forEach { searchCache.remove(it) }
        if (searchCache.size >= MAX_SEARCH_CACHE_ENTRIES) {
          searchCache.keys.take(MAX_SEARCH_CACHE_ENTRIES / 4).forEach { searchCache.remove(it) }
        }
      }
      searchCache[key] = CachedSearch(fresh.tracks, now + SEARCH_CACHE_TTL_MS)
    }
    return fresh
  }

  private fun enrichCalculatedBitrate(
    stream: AddonStreamResponse,
    requestedDuration: Long?,
    matchedDurationSec: Int?,
  ): AddonStreamResponse {
    if (stream.bitrate != null && stream.bitrate > 0) return stream
    val sizeBytes = stream.contentLength ?: return stream
    if (sizeBytes <= 0L) return stream
    val durationMs =
      when {
        matchedDurationSec != null && matchedDurationSec > 0 -> matchedDurationSec * 1000L
        requestedDuration != null && requestedDuration > 10_000L -> requestedDuration
        requestedDuration != null && requestedDuration > 0L -> requestedDuration * 1000L
        else -> return stream
      }
    val bps = ((sizeBytes * 8L * 1000L) / durationMs).toInt()
    return if (bps > 0) stream.copy(bitrate = bps) else stream
  }

  private fun formatStreamSummary(stream: AddonStreamResponse): String {
    val codec = stream.format.ifBlank { stream.codec.orEmpty() }.uppercase().ifBlank { "AUDIO" }
    val rate = stream.sampleRate?.let { "${it / 1000.0}kHz".replace(".0kHz", "kHz") }
    val depth = stream.bitDepth?.let { "${it}-bit" }
    val meta = listOfNotNull(depth, rate).joinToString("/")
    return if (meta.isNotBlank()) "$codec $meta" else codec
  }

  private suspend fun verifyAndEnrichStreamDetailed(
    stream: AddonStreamResponse,
    maxProbeTimeoutMs: Long = 4_000L,
  ): Pair<AddonStreamResponse?, String?> {
    if (stream.url.isBlank() || !stream.url.startsWith("http", ignoreCase = true)) {
      return null to "invalid URL"
    }
    val host = runCatching { java.net.URI(stream.url).host?.lowercase().orEmpty() }.getOrDefault("")
    if (host.endsWith("arcod.xyz") || host.endsWith("deplexo.com")) {
      return null to "blocked upstream host"
    }

    if (!inspectStreams) return stream to null

    val needsProbe =
      stream.sampleRate == null ||
        stream.bitDepth == null ||
        stream.format.isBlank() ||
        stream.format.equals("flac", ignoreCase = true)
    if (!needsProbe) return stream to null

    val probe =
      FlacHeaderInspector.inspectUrlDetailedSuspend(
        client = httpClient,
        url = stream.url,
        timeoutMs = maxProbeTimeoutMs,
      )
    if (probe.isTimeout) {
      Timber.tag(TAG).d(
        "Probe timed out for %s, proceeding with declared format %s",
        stream.url,
        stream.format,
      )
      return stream to null
    }
    val header = probe.header ?: return null to (probe.failureReason ?: "probe failed")
    val resolvedFormat = header.format ?: stream.format
    val resolvedCodec = header.codec ?: stream.codec
    val isFlac = resolvedFormat.equals("flac", ignoreCase = true)
    return stream.copy(
      format = resolvedFormat,
      codec = resolvedCodec,
      quality =
        if (resolvedFormat == "mp4" && stream.quality.equals("LOSSLESS", ignoreCase = true)) {
          "HIGH"
        } else {
          stream.quality
        },
      sampleRate = stream.sampleRate ?: header.sampleRate,
      bitDepth = stream.bitDepth ?: header.bitDepth,
      bitrate = stream.bitrate?.takeIf { it > 0 } ?: if (isFlac) 0 else stream.bitrate,
      contentLength = header.contentLength ?: stream.contentLength,
    ) to null
  }

  /** Resolves NetEase lossless/Hi-Res tracks via Luoyue API v2, prioritizing `quality=6`. */
  private inner class LuoyueNetEaseProvider : SourceProvider {
    override val id = "luoyue"
    override val priority = 1
    override val isLosslessCapable = true

    override suspend fun searchWithStatus(
      query: String,
      quality: AudioQuality,
    ): ProviderSearchResult {
      val base = endpoints.luoyueBaseUrl.trimEnd('/')
      if (base.isBlank()) return ProviderSearchResult(emptyList())
      val res = getJsonResult("$base/v2/music/netease?word=${encodeQuery(query)}&num=12")
      val rootObj = res.element?.asObjOrNull() ?: return ProviderSearchResult(emptyList(), res.errorReason)
      val apiCode = rootObj.intOrNull("code")
      if (apiCode != null && apiCode != 200) {
        return ProviderSearchResult(emptyList(), "API $apiCode")
      }
      val arr = rootObj.arrayOrNull("data") ?: return ProviderSearchResult(emptyList())

      val rawTracks =
        arr.mapNotNull { el ->
          val obj = el.asObjOrNull() ?: return@mapNotNull null
          val trackId = obj.stringOrNull("id")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
          val title =
            (obj.stringOrNull("song") ?: obj.stringOrNull("name"))?.trim()?.takeIf { it.isNotEmpty() }
              ?: return@mapNotNull null
          val artist = (obj.stringOrNull("singer") ?: obj.stringOrNull("artist"))?.trim().orEmpty()
          val durationSec = parseIntervalSeconds(obj.stringOrNull("interval"))
          val coverUrl =
            obj.stringOrNull("cover")?.trim()?.takeIf { it.startsWith("http", ignoreCase = true) }
              ?.let(::upgradeNetEaseCdnHttps)
          AddonTrack(
            id = trackId,
            title = title,
            artist = artist,
            duration = durationSec,
            artworkURL = coverUrl,
          )
        }

      if (rawTracks.isEmpty()) return ProviderSearchResult(emptyList())
      val missingMetaIds =
        rawTracks.filter { it.duration == null || it.artworkURL.isNullOrBlank() }.map { it.id }
      if (missingMetaIds.isEmpty()) return ProviderSearchResult(rawTracks)

      val metaMap = hydrateNetEaseMetadata(missingMetaIds)
      val enriched =
        rawTracks.map { track ->
          val meta = metaMap[track.id] ?: return@map track
          track.copy(
            duration = track.duration ?: meta.first,
            artworkURL = track.artworkURL ?: meta.second,
          )
        }
      return ProviderSearchResult(enriched)
    }

    override suspend fun getStream(upstreamId: String, quality: AudioQuality): AddonStreamResponse? {
      if (!SAFE_ID_REGEX.matches(upstreamId)) return null
      val base = endpoints.luoyueBaseUrl.trimEnd('/')
      if (base.isBlank()) return null

      val qualityLadder =
        when (quality) {
          AudioQuality.LOSSLESS,
          AudioQuality.AUTO -> listOf("6", "5", "4")
          AudioQuality.HIGH -> listOf("4", "3")
          AudioQuality.LOW -> listOf("2", "1")
          else -> listOf("3", "2")
        }

      var lossyFallback: AddonStreamResponse? = null
      for (qParam in qualityLadder) {
        val rootObj =
          getJson("$base/v2/music/netease?id=${encodeQuery(upstreamId)}&quality=$qParam")?.asObjOrNull()
            ?: continue
        val apiCode = rootObj.intOrNull("code")
        if (apiCode != null && apiCode != 200) continue
        val data = rootObj.objOrNull("data") ?: continue
        val rawUrl = data.stringOrNull("url")?.trim().orEmpty()
        if (!rawUrl.startsWith("http", ignoreCase = true)) continue

        val qualityLabel = data.stringOrNull("quality")?.trim().orEmpty()
        if (qualityLabel.contains("试听") && quality != AudioQuality.LOW) continue

        val sizeBytes = parseSizeBytes(data.stringOrNull("size")) ?: -1L
        val kbpsNum = parseKbps(data.stringOrNull("kbps"))
        val isFlac =
          rawUrl.substringBefore('?').endsWith(".flac", ignoreCase = true) ||
            qualityLabel.contains("无损") ||
            qualityLabel.contains("Hi-Res", ignoreCase = true) ||
            qualityLabel.contains("母带") ||
            kbpsNum >= 500
        if (isFlac && sizeBytes in 1L until 500_000L) continue

        val candidate =
          AddonStreamResponse(
            url = upgradeNetEaseCdnHttps(rawUrl),
            format = if (isFlac) "flac" else "mp3",
            quality = if (isFlac) "LOSSLESS" else "${kbpsNum.coerceAtLeast(128)}kbps",
            audioQuality = if (isFlac) "AUDIO_QUALITY_LOSSLESS" else "AUDIO_QUALITY_HIGH",
            codec = if (isFlac) "flac" else "mp3",
            bitrate = if (kbpsNum > 0) kbpsNum * 1000 else null,
            contentLength = sizeBytes.takeIf { it > 0L },
          )
        if (isFlac || (quality != AudioQuality.LOSSLESS && quality != AudioQuality.AUTO)) {
          return candidate
        }
        if (lossyFallback == null) {
          lossyFallback = candidate
        }
      }
      return lossyFallback
    }
  }

  private suspend fun hydrateNetEaseMetadata(ids: List<String>): Map<String, Pair<Int?, String?>> {
    val detailBase = endpoints.neteaseDetailUrl.trim()
    if (detailBase.isBlank()) return emptyMap()
    val numericIds = ids.filter { it.all(Char::isDigit) }.distinct().take(12)
    if (numericIds.isEmpty()) return emptyMap()

    val result = mutableMapOf<String, Pair<Int?, String?>>()
    val missing = mutableListOf<String>()
    for (id in numericIds) {
      val cached = neteaseMetaCache[id]
      if (cached != null) result[id] = cached else missing.add(id)
    }
    if (missing.isEmpty()) return result

    val idsParam = encodeQuery("[${missing.joinToString(",")}]")
    val separator = if (detailBase.contains('?')) "&" else "?"
    val payload =
      getJson(
        "${detailBase}${separator}ids=$idsParam",
        mapOf("Referer" to "https://music.163.com/"),
      )
        ?.asObjOrNull() ?: return result

    val songs = payload.arrayOrNull("songs") ?: return result
    for (el in songs) {
      val song = el.asObjOrNull() ?: continue
      val id = song.stringOrNull("id") ?: continue
      val durMs = song.longOrNull("duration") ?: song.longOrNull("dt") ?: 0L
      val durSec = if (durMs > 0L) (durMs / 1000.0).roundToInt() else null
      val albumObj = song.objOrNull("album") ?: song.objOrNull("al")
      val picUrl =
        albumObj?.stringOrNull("picUrl")?.trim()?.takeIf { it.startsWith("http", ignoreCase = true) }
          ?.let { if (it.contains('?')) it else "$it?param=500y500" }
      val meta = durSec to picUrl
      if (neteaseMetaCache.size >= MAX_NETEASE_META_CACHE_ENTRIES) {
        neteaseMetaCache.keys.take(MAX_NETEASE_META_CACHE_ENTRIES / 4).forEach {
          neteaseMetaCache.remove(it)
        }
      }
      neteaseMetaCache[id] = meta
      result[id] = meta
    }
    return result
  }

  /** Resolves NetEase Hi-Res/FLAC tracks via Qijieya Meting (`br=2000`) with CDN redirect check. */
  private inner class QijieyaMetingProvider : SourceProvider {
    override val id = "qijieya"
    override val priority = 2
    override val isLosslessCapable = true

    override suspend fun searchWithStatus(
      query: String,
      quality: AudioQuality,
    ): ProviderSearchResult {
      val base = endpoints.qijieyaMetingUrl.trim().let { if (it.endsWith("/")) it else "$it/" }
      if (base.isBlank() || base == "/") return ProviderSearchResult(emptyList())
      val res = getJsonResult("${base}?server=netease&type=search&id=${encodeQuery(query)}")
      val arr = res.element as? JsonArray ?: return ProviderSearchResult(emptyList(), res.errorReason)

      val rawTracks =
        arr.take(12).mapNotNull { el ->
          val obj = el.asObjOrNull() ?: return@mapNotNull null
          val title = obj.stringOrNull("name")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
          val artist = obj.stringOrNull("artist")?.trim().orEmpty()
          val rawUrl = obj.stringOrNull("url").orEmpty()
          val trackId =
            Regex("""[?&]id=(\d+)""").find(rawUrl)?.groupValues?.getOrNull(1)
              ?: return@mapNotNull null
          val picUrl = obj.stringOrNull("pic")?.trim()?.takeIf { it.startsWith("http", ignoreCase = true) }
          AddonTrack(
            id = trackId,
            title = title,
            artist = artist,
            artworkURL = picUrl,
          )
        }
      if (rawTracks.isEmpty()) return ProviderSearchResult(emptyList())

      val metaMap = hydrateNetEaseMetadata(rawTracks.map { it.id })
      val enriched =
        rawTracks.map { track ->
          val meta = metaMap[track.id] ?: return@map track
          track.copy(
            duration = meta.first ?: track.duration,
            artworkURL = meta.second ?: track.artworkURL,
          )
        }
      return ProviderSearchResult(enriched)
    }

    override suspend fun getStream(upstreamId: String, quality: AudioQuality): AddonStreamResponse? {
      if (!SAFE_ID_REGEX.matches(upstreamId) || !upstreamId.all(Char::isDigit)) return null
      val base = endpoints.qijieyaMetingUrl.trim().let { if (it.endsWith("/")) it else "$it/" }
      if (base.isBlank() || base == "/") return null

      val brLadder =
        when (quality) {
          AudioQuality.LOSSLESS,
          AudioQuality.AUTO -> listOf("2000", "320")
          AudioQuality.HIGH -> listOf("320", "192")
          AudioQuality.LOW -> listOf("128", "192")
          else -> listOf("192", "320")
        }

      for (br in brLadder) {
        val reqUrl = "${base}?server=netease&type=url&id=${encodeQuery(upstreamId)}&br=$br"
        val resolved = resolveRedirectStreamUrl(reqUrl) ?: continue
        val upgradedUrl = upgradeNetEaseCdnHttps(resolved.first)
        val contentType = resolved.second.lowercase()
        val isFlac =
          upgradedUrl.substringBefore('?').endsWith(".flac", ignoreCase = true) ||
            contentType.contains("flac")
        if (quality == AudioQuality.LOSSLESS && br == "2000" && !isFlac) {
          // Wait for explicit 320 fallback only if FLAC URL was not returned
          continue
        }
        return AddonStreamResponse(
          url = upgradedUrl,
          format = if (isFlac) "flac" else "mp3",
          quality = if (isFlac) "LOSSLESS" else "${br}kbps",
          audioQuality = if (isFlac) "AUDIO_QUALITY_LOSSLESS" else "AUDIO_QUALITY_HIGH",
          codec = if (isFlac) "flac" else "mp3",
          bitrate = if (isFlac) null else (br.toIntOrNull()?.times(1000)),
        )
      }
      return null
    }

    private suspend fun resolveRedirectStreamUrl(requestUrl: String): Pair<String, String>? {
      val request =
        Request.Builder()
          .url(requestUrl)
          .header("User-Agent", FlacHeaderInspector.DEFAULT_USER_AGENT)
          .header("Range", "bytes=0-15")
          .header("Accept", "*/*")
          .build()
      return suspendCancellableCoroutine { cont ->
        val resumed = AtomicBoolean(false)
        val call = httpClient.newCall(request)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(
          object : Callback {
            override fun onFailure(call: Call, e: IOException) {
              if (resumed.compareAndSet(false, true) && cont.isActive) {
                cont.resume(null)
              }
            }

            override fun onResponse(call: Call, response: Response) {
              val value =
                runCatching {
                  response.use { res ->
                    if (!res.isSuccessful && res.code != 206) return@use null
                    val finalUrl = res.request.url.toString()
                    if (finalUrl == requestUrl || !finalUrl.startsWith("http", ignoreCase = true)) {
                      return@use null
                    }
                    val contentType = res.header("Content-Type").orEmpty()
                    if (contentType.startsWith("text/html", ignoreCase = true)) {
                      return@use null
                    }
                    finalUrl to contentType
                  }
                }
                  .getOrNull()
              if (resumed.compareAndSet(false, true) && cont.isActive) {
                cont.resume(value)
              }
            }
          }
        )
      }
    }
  }

  private inner class GdStudioProvider(
    private val source: String,
    override val id: String,
    override val priority: Int,
  ) : SourceProvider {
    override val isLosslessCapable = true

    override suspend fun searchWithStatus(
      query: String,
      quality: AudioQuality,
    ): ProviderSearchResult {
      val base = endpoints.gdStudioBaseUrl.trimEnd('/')
      if (base.isBlank()) return ProviderSearchResult(emptyList())
      val res =
        getJsonResult(
          "$base/api.php?types=search&source=${encodeQuery(source)}&name=${encodeQuery(query)}&count=12&pages=1"
        )
      val arr = res.element as? JsonArray ?: return ProviderSearchResult(emptyList(), res.errorReason)

      val rawTracks =
        arr.mapNotNull { el ->
          val obj = el.asObjOrNull() ?: return@mapNotNull null
          val trackId =
            (obj.stringOrNull("url_id") ?: obj.stringOrNull("id"))?.trim()?.takeIf {
              it.isNotEmpty()
            } ?: return@mapNotNull null
          val title =
            (obj.stringOrNull("name") ?: obj.stringOrNull("title"))?.trim()?.takeIf {
              it.isNotEmpty()
            } ?: return@mapNotNull null
          val artist =
            obj.arrayOrNull("artist")
              ?.mapNotNull { it.jsonPrimitive.contentOrNull?.trim() }
              ?.filter { it.isNotEmpty() }
              ?.joinToString(", ")
              ?.ifBlank { null }
              ?: obj.stringOrNull("artist")?.trim().orEmpty()
          AddonTrack(id = trackId, title = title, artist = artist)
        }

      if (rawTracks.isEmpty() || source != "netease") {
        return ProviderSearchResult(rawTracks)
      }

      val metaMap = hydrateNetEaseMetadata(rawTracks.map { it.id })
      val enriched =
        rawTracks.map { track ->
          val meta = metaMap[track.id] ?: return@map track
          track.copy(duration = meta.first ?: track.duration, artworkURL = meta.second ?: track.artworkURL)
        }
      return ProviderSearchResult(enriched)
    }

    override suspend fun getStream(upstreamId: String, quality: AudioQuality): AddonStreamResponse? {
      val base = endpoints.gdStudioBaseUrl.trimEnd('/')
      if (base.isBlank() || upstreamId.isBlank()) return null

      val brLadder =
        when (quality) {
          AudioQuality.LOSSLESS,
          AudioQuality.AUTO -> listOf("999", "740", "320")
          AudioQuality.HIGH -> listOf("320", "192")
          else -> listOf("128", "192")
        }

      for (br in brLadder) {
        val obj =
          getJson(
            "$base/api.php?types=url&source=${encodeQuery(source)}&id=${encodeQuery(upstreamId)}&br=$br"
          )
            ?.asObjOrNull() ?: continue
        val rawUrl = obj.stringOrNull("url")?.trim().orEmpty()
        if (!rawUrl.startsWith("http", ignoreCase = true)) continue
        val sizeBytes = obj.longOrNull("size") ?: -1L
        if (sizeBytes == 0L) continue
        val reportedBr = obj.intOrNull("br") ?: br.toIntOrNull() ?: 0
        val isFlac = rawUrl.substringBefore('?').endsWith(".flac", ignoreCase = true) || reportedBr >= 500
        // Reject obvious 30s snippet/broken FLAC files (< 500 KB) on lossless requests.
        if (isFlac && sizeBytes in 1L until 500_000L) continue

        return AddonStreamResponse(
          url = upgradeNetEaseCdnHttps(rawUrl),
          format = if (isFlac) "flac" else "mp3",
          quality = if (isFlac) "LOSSLESS" else "${reportedBr.coerceAtLeast(128)}kbps",
          audioQuality = if (isFlac) "AUDIO_QUALITY_LOSSLESS" else "AUDIO_QUALITY_HIGH",
          codec = if (isFlac) "flac" else "mp3",
          bitrate = if (reportedBr > 0) reportedBr * 1000 else null,
          contentLength = sizeBytes.takeIf { it > 0L },
        )
      }
      return null
    }
  }

  private inner class TidalHiFiProvider : SourceProvider {
    override val id = "tidal"
    override val priority = 5
    override val isLosslessCapable = true

    override suspend fun searchWithStatus(
      query: String,
      quality: AudioQuality,
    ): ProviderSearchResult {
      val mirrors = activeTidalMirrors()
      if (mirrors.isEmpty()) {
        return ProviderSearchResult(emptyList(), "no live mirrors")
      }
      val encoded = encodeQuery(query)
      var lastError: String? = null
      for (root in mirrors.take(MAX_TIDAL_MIRRORS_PER_QUERY)) {
        val res = getJsonResult("$root/search/?s=$encoded")
        val rootJson = res.element
        if (rootJson == null) {
          lastError = res.errorReason
          markTidalMirrorFailed(root)
          continue
        }
        val dataObj = rootJson.objOrNull("data") ?: rootJson.asObjOrNull()
        if (dataObj == null) {
          markTidalMirrorFailed(root)
          continue
        }
        val items = dataObj.arrayOrNull("items") ?: dataObj.arrayOrNull("tracks")
        if (items == null) {
          markTidalMirrorFailed(root)
          continue
        }
        val parsed =
          items.mapNotNull { item ->
            val obj = item.asObjOrNull() ?: return@mapNotNull null
            val trackId = obj.stringOrNull("id") ?: return@mapNotNull null
            val title = obj.stringOrNull("title")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val artist = extractTidalArtist(obj)
            val duration = obj.intOrNull("duration")
            val coverUuid = obj.objOrNull("album")?.stringOrNull("cover")
            val artworkUrl =
              coverUuid?.takeIf { it.isNotBlank() }?.let {
                "https://resources.tidal.com/images/${it.replace('-', '/')}/640x640.jpg"
              }
            AddonTrack(
              id = trackId,
              title = title,
              artist = artist,
              duration = duration,
              artworkURL = artworkUrl,
            )
          }
        if (parsed.isNotEmpty()) {
          tidalMirrorCooldownUntilMs.remove(root)
          return ProviderSearchResult(parsed)
        }
      }
      return ProviderSearchResult(emptyList(), lastError)
    }

    override suspend fun getStream(upstreamId: String, quality: AudioQuality): AddonStreamResponse? {
      if (!upstreamId.all { it.isDigit() }) return null
      val mirrors = activeTidalMirrors()
      if (mirrors.isEmpty()) return null
      val tiers =
        when (quality) {
          AudioQuality.LOSSLESS,
          AudioQuality.AUTO -> listOf("HI_RES_LOSSLESS", "LOSSLESS")
          AudioQuality.HIGH -> listOf("HIGH")
          else -> listOf("LOW")
        }
      for (root in mirrors.take(MAX_TIDAL_MIRRORS_PER_QUERY)) {
        for (tier in tiers) {
          val rootJson =
            getJson("$root/track/?id=${encodeQuery(upstreamId)}&quality=$tier") ?: continue
          val dataObj = rootJson.objOrNull("data") ?: rootJson.asObjOrNull() ?: continue
          val mimeType = dataObj.stringOrNull("manifestMimeType").orEmpty()
          val manifestB64 = dataObj.stringOrNull("manifest") ?: continue
          if (!mimeType.contains("tidal.bts", ignoreCase = true)) continue

          val decodedJson =
            runCatching {
              val decodedBytes = Base64.getDecoder().decode(manifestB64)
              json.parseToJsonElement(String(decodedBytes, Charsets.UTF_8)).jsonObject
            }
              .getOrNull() ?: continue

          val encryptionType = decodedJson.stringOrNull("encryptionType").orEmpty()
          if (encryptionType.isNotBlank() && !encryptionType.equals("NONE", ignoreCase = true)) {
            continue
          }
          val streamUrl =
            decodedJson.arrayOrNull("urls")?.firstOrNull()?.jsonPrimitive?.contentOrNull
              ?: continue
          if (!streamUrl.startsWith("http", ignoreCase = true)) continue

          val manifestMime = decodedJson.stringOrNull("mimeType").orEmpty()
          val codecs = decodedJson.stringOrNull("codecs")
          val isFlac =
            manifestMime.contains("flac", ignoreCase = true) ||
              codecs?.contains("flac", ignoreCase = true) == true
          return AddonStreamResponse(
            url = streamUrl,
            format = if (isFlac) "flac" else "m4a",
            quality = if (isFlac) "LOSSLESS" else "320kbps",
            audioQuality = if (isFlac) "AUDIO_QUALITY_LOSSLESS" else "AUDIO_QUALITY_HIGH",
            codec = codecs ?: if (isFlac) "flac" else "aac",
            sampleRate = dataObj.intOrNull("sampleRate"),
            bitDepth = dataObj.intOrNull("bitDepth"),
            bitrate = if (isFlac) 0 else 320000,
          )
        }
      }
      return null
    }

    private suspend fun activeTidalMirrors(): List<String> {
      val configured = endpoints.tidalMirrors.map { it.trimEnd('/') }.filter { it.isNotBlank() }
      val registryUrl = endpoints.sourcesRegistryUrl.trim()
      if (registryUrl.isBlank()) return configured

      val now = System.currentTimeMillis()
      if (now - discoveredAtMs > SOURCES_DISCOVERY_TTL_MS) {
        discoveryMutex.withLock {
          val currentNow = System.currentTimeMillis()
          if (currentNow - discoveredAtMs > SOURCES_DISCOVERY_TTL_MS) {
            val discovered =
              try {
                val obj = getJson(registryUrl)?.asObjOrNull()
                if (obj == null) {
                  emptyList()
                } else {
                  val rawSources =
                    obj.arrayOrNull("sources")?.takeIf { it.isNotEmpty() }
                      ?: obj.arrayOrNull("candidates")
                  rawSources
                    ?.mapNotNull { entry ->
                      val e = entry.asObjOrNull() ?: return@mapNotNull null
                      if (!e.stringOrNull("type").equals("hifi-api", ignoreCase = true)) {
                        return@mapNotNull null
                      }
                      e.stringOrNull("base")?.trimEnd('/')?.takeIf {
                        it.startsWith("http", ignoreCase = true)
                      }
                    }
                    .orEmpty()
                }
              } catch (e: CancellationException) {
                throw e
              } catch (_: Exception) {
                emptyList()
              }
            discoveredTidalMirrors = discovered
            discoveredAtMs = currentNow
          }
        }
      }

      val allMirrors = (configured + discoveredTidalMirrors).distinct()
      val nowMs = System.currentTimeMillis()
      val healthy = allMirrors.filter { (tidalMirrorCooldownUntilMs[it] ?: 0L) <= nowMs }
      return healthy.ifEmpty { allMirrors }
    }

    private fun markTidalMirrorFailed(root: String) {
      tidalMirrorCooldownUntilMs[root] = System.currentTimeMillis() + PROVIDER_TRANSIENT_COOLDOWN_MS
    }

    private fun extractTidalArtist(obj: JsonObject): String {
      val artists =
        obj.arrayOrNull("artists")?.mapNotNull { it.asObjOrNull()?.stringOrNull("name")?.trim() }
          ?.filter { it.isNotEmpty() }
          .orEmpty()
      if (artists.isNotEmpty()) return artists.joinToString(", ")
      return obj.objOrNull("artist")?.stringOrNull("name")?.trim().orEmpty()
    }
  }

  private inner class MonochromeProvider : SourceProvider {
    override val id = "monochrome"
    override val priority = 6
    override val isLosslessCapable = true

    override suspend fun searchWithStatus(
      query: String,
      quality: AudioQuality,
    ): ProviderSearchResult {
      val base = endpoints.monochromeBaseUrl.trimEnd('/')
      if (base.isBlank()) return ProviderSearchResult(emptyList())
      val res = getJsonResult("$base/search/tracks?q=${encodeQuery(query)}&limit=10")
      val rootJson = res.element ?: return ProviderSearchResult(emptyList(), res.errorReason)
      val items =
        rootJson.asObjOrNull()?.arrayOrNull("tracks") ?: return ProviderSearchResult(emptyList())
      val parsed = items.mapNotNull { el ->
        val obj = el.asObjOrNull() ?: return@mapNotNull null
        val trackId = obj.stringOrNull("id") ?: obj.stringOrNull("trackId") ?: return@mapNotNull null
        val title = obj.stringOrNull("title")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val artists =
          obj.arrayOrNull("artistNames")
            ?.mapNotNull { it.jsonPrimitive.contentOrNull?.trim() }
            ?.filter { it.isNotEmpty() }
            ?.joinToString(", ")
            .orEmpty()
        val durationSec = obj.intOrNull("duration")?.let { ms -> kotlin.math.round(ms / 1000.0).toInt() }
        AddonTrack(
          id = trackId,
          title = title,
          artist = artists,
          duration = durationSec,
          artworkURL = obj.stringOrNull("artwork"),
        )
      }
      return ProviderSearchResult(parsed)
    }

    override suspend fun getStream(upstreamId: String, quality: AudioQuality): AddonStreamResponse? {
      if (!SAFE_ID_REGEX.matches(upstreamId)) return null
      val base = endpoints.monochromeBaseUrl.trimEnd('/')
      if (base.isBlank()) return null
      val url = "$base/track/${encodeQuery(upstreamId)}"
      return AddonStreamResponse(
        url = url,
        format = "flac",
        quality = "LOSSLESS",
        audioQuality = "AUDIO_QUALITY_LOSSLESS",
        codec = "flac",
        bitrate = 0,
      )
    }
  }

  private inner class QobuzDlProvider : SourceProvider {
    override val id = "qobuzdl"
    override val priority = 7
    override val isLosslessCapable = true

    override suspend fun searchWithStatus(
      query: String,
      quality: AudioQuality,
    ): ProviderSearchResult {
      val base = endpoints.qobuzDlBaseUrl.trimEnd('/')
      if (base.isBlank()) return ProviderSearchResult(emptyList())
      val res = getJsonResult("$base/api/get-music?q=${encodeQuery(query)}&offset=0")
      val rootJson = res.element ?: return ProviderSearchResult(emptyList(), res.errorReason)
      val items =
        rootJson.objOrNull("data")?.objOrNull("tracks")?.arrayOrNull("items")
          ?: return ProviderSearchResult(emptyList())
      val parsed = items.mapNotNull { el ->
        val obj = el.asObjOrNull() ?: return@mapNotNull null
        val trackId = obj.stringOrNull("id") ?: return@mapNotNull null
        val title = obj.stringOrNull("title")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val artist = obj.objOrNull("performer")?.stringOrNull("name")?.trim().orEmpty()
        val artwork = obj.objOrNull("album")?.objOrNull("image")?.stringOrNull("large")
        AddonTrack(
          id = trackId,
          title = title,
          artist = artist,
          duration = obj.intOrNull("duration"),
          artworkURL = artwork,
        )
      }
      return ProviderSearchResult(parsed)
    }

    override suspend fun getStream(upstreamId: String, quality: AudioQuality): AddonStreamResponse? {
      val base = endpoints.qobuzDlBaseUrl.trimEnd('/')
      if (base.isBlank()) return null
      val qParam = if (quality == AudioQuality.LOSSLESS || quality == AudioQuality.AUTO) "27" else "5"
      val rootJson =
        getJson("$base/api/download-music?track_id=${encodeQuery(upstreamId)}&quality=$qParam")
          ?: return null
      val url = rootJson.objOrNull("data")?.stringOrNull("url") ?: return null
      if (!url.startsWith("https://", ignoreCase = true)) return null
      val isLossless = qParam == "27"
      return AddonStreamResponse(
        url = url,
        format = if (isLossless) "flac" else "mp3",
        quality = if (isLossless) "LOSSLESS" else "320kbps",
        audioQuality = if (isLossless) "AUDIO_QUALITY_LOSSLESS" else "AUDIO_QUALITY_HIGH",
        codec = if (isLossless) "flac" else "mp3",
        bitrate = if (isLossless) 0 else 320000,
      )
    }
  }

  private inner class InstableProvider : SourceProvider {
    override val id = "instable"
    override val priority = 8
    override val isLosslessCapable = true

    override suspend fun searchWithStatus(
      query: String,
      quality: AudioQuality,
    ): ProviderSearchResult {
      val base = endpoints.instableBaseUrl.trimEnd('/')
      if (base.isBlank()) return ProviderSearchResult(emptyList())
      val res = getJsonResult("$base/api/search?q=${encodeQuery(query)}", browserHeaders(base))
      val rootJson = res.element ?: return ProviderSearchResult(emptyList(), res.errorReason)
      val items =
        rootJson.objOrNull("data")?.objOrNull("tracks")?.arrayOrNull("items")
          ?: return ProviderSearchResult(emptyList())
      val parsed = items.mapNotNull { el ->
        val obj = el.asObjOrNull() ?: return@mapNotNull null
        val trackId = obj.stringOrNull("id") ?: return@mapNotNull null
        val title = obj.stringOrNull("title")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val artist = obj.objOrNull("performer")?.stringOrNull("name")?.trim().orEmpty()
        val artwork = obj.objOrNull("album")?.objOrNull("image")?.stringOrNull("large")
        AddonTrack(
          id = trackId,
          title = title,
          artist = artist,
          duration = obj.intOrNull("duration"),
          artworkURL = artwork,
        )
      }
      return ProviderSearchResult(parsed)
    }

    override suspend fun getStream(upstreamId: String, quality: AudioQuality): AddonStreamResponse? {
      val base = endpoints.instableBaseUrl.trimEnd('/')
      if (base.isBlank()) return null
      val qParam = if (quality == AudioQuality.LOSSLESS || quality == AudioQuality.AUTO) "27" else "5"
      val obj =
        getJson(
          "$base/api/player/stream/${encodeQuery(upstreamId)}?quality=$qParam",
          browserHeaders(base),
        )?.asObjOrNull() ?: return null
      val url = obj.stringOrNull("url") ?: return null
      if (!url.startsWith("https://", ignoreCase = true)) return null
      val mimeType = obj.stringOrNull("mimeType").orEmpty()
      val format = mimeType.substringAfterLast('/', "").ifBlank { if (qParam == "27") "flac" else "mp3" }
      val isFlac = format.contains("flac", ignoreCase = true)
      return AddonStreamResponse(
        url = url,
        format = format,
        quality = if (isFlac) "LOSSLESS" else "HIGH",
        audioQuality = if (isFlac) "AUDIO_QUALITY_LOSSLESS" else "AUDIO_QUALITY_HIGH",
        codec = format,
        bitrate = if (isFlac) 0 else 320000,
      )
    }

    private fun browserHeaders(base: String): Map<String, String> =
      mapOf(
        "User-Agent" to FlacHeaderInspector.DEFAULT_USER_AGENT,
        "Referer" to "$base/",
        "Origin" to base,
      )
  }

  private inner class LastBabeProvider : SourceProvider {
    override val id = "lastbabe"
    override val priority = 9
    override val isLosslessCapable = true

    override suspend fun searchWithStatus(
      query: String,
      quality: AudioQuality,
    ): ProviderSearchResult {
      val base =
        resolveLastBabeBaseUrl()
          ?: return ProviderSearchResult(emptyList(), "challenge unavailable")
      val res = getJsonResult("$base/search?q=${encodeQuery(query)}")
      val rootJson = res.element ?: return ProviderSearchResult(emptyList(), res.errorReason)
      val items =
        rootJson.asObjOrNull()?.arrayOrNull("tracks") ?: return ProviderSearchResult(emptyList())
      val parsed = items.mapNotNull { el ->
        val obj = el.asObjOrNull() ?: return@mapNotNull null
        val trackId = obj.stringOrNull("trackId") ?: obj.stringOrNull("id") ?: return@mapNotNull null
        val title = obj.stringOrNull("title")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val artist =
          obj.stringOrNull("artist")
            ?: obj.arrayOrNull("artists")
              ?.mapNotNull { it.jsonPrimitive.contentOrNull?.trim() }
              ?.filter { it.isNotEmpty() }
              ?.joinToString(", ")
              .orEmpty()
        AddonTrack(
          id = trackId,
          title = title,
          artist = artist,
          duration = obj.intOrNull("duration"),
          artworkURL = obj.stringOrNull("artwork") ?: obj.stringOrNull("artworkURL"),
        )
      }
      return ProviderSearchResult(parsed)
    }

    override suspend fun getStream(upstreamId: String, quality: AudioQuality): AddonStreamResponse? {
      val base = resolveLastBabeBaseUrl() ?: return null
      val qParam =
        when (quality) {
          AudioQuality.LOSSLESS,
          AudioQuality.AUTO -> "LOSSLESS"
          AudioQuality.LOW -> "LOW"
          else -> "HIGH"
        }
      val obj =
        getJson("$base/stream/${encodeQuery(upstreamId)}?quality=$qParam")?.asObjOrNull()
          ?: return null
      if (obj.booleanOrNull("encrypted") == true) return null
      val url = obj.stringOrNull("url") ?: return null
      if (!url.startsWith("https://", ignoreCase = true)) return null
      return AddonStreamResponse(
        url = url,
        format = obj.stringOrNull("format").orEmpty(),
        quality = obj.stringOrNull("quality") ?: qParam,
        codec = obj.stringOrNull("codec"),
      )
    }

    private suspend fun resolveLastBabeBaseUrl(): String? {
      val configured = endpoints.lastBabeBaseUrl.trimEnd('/')
      if (configured.isBlank()) return null
      if (!configured.contains("lastbabe.velixir.run") || configured.contains("/e/")) {
        return configured
      }
      val now = System.currentTimeMillis()
      lastBabeMintedBase?.let { cached ->
        if (now < lastBabeExpiresAtMs - 60_000L) return cached
      }

      return lastBabeMintMutex.withLock {
        val currentNow = System.currentTimeMillis()
        lastBabeMintedBase?.let { cached ->
          if (currentNow < lastBabeExpiresAtMs - 60_000L) return@withLock cached
        }
        val challengeObj = getJson("$configured/challenge")?.asObjOrNull() ?: return@withLock null
        val challenge = challengeObj.stringOrNull("challenge") ?: return@withLock null
        val difficulty = (challengeObj.intOrNull("difficulty") ?: 4).coerceIn(1, 6)
        val nonce = solveSha256Pow(challenge, difficulty) ?: return@withLock null
        val mintPayload = """{"challenge":${JsonPrimitive(challenge)},"nonce":${JsonPrimitive(nonce)}}"""
        val mintObj = postJson("$configured/mint", mintPayload)?.asObjOrNull() ?: return@withLock null
        val manifestUrl =
          mintObj.stringOrNull("manifestUrl") ?: mintObj.stringOrNull("addonUrl")
            ?: return@withLock null
        if (!manifestUrl.startsWith("https://", ignoreCase = true)) return@withLock null
        val mintedBase = manifestUrl.removeSuffix("/manifest.json").trimEnd('/')
        val expSec = mintObj.stringOrNull("expiresAt")?.toLongOrNull()
        lastBabeMintedBase = mintedBase
        lastBabeExpiresAtMs =
          if (expSec != null) expSec * 1000L else currentNow + 48L * 60L * 60L * 1000L
        mintedBase
      }
    }
  }

  private inner class DeezerProvider : SourceProvider {
    override val id = "deezer"
    override val priority = 10
    override val isLosslessCapable = false

    override suspend fun searchWithStatus(
      query: String,
      quality: AudioQuality,
    ): ProviderSearchResult {
      val base = endpoints.deezerBaseUrl.trimEnd('/')
      if (base.isBlank()) return ProviderSearchResult(emptyList())
      val qParam =
        when (quality) {
          AudioQuality.LOSSLESS,
          AudioQuality.AUTO -> "LOSSLESS"
          AudioQuality.LOW -> "LOW"
          else -> "HIGH"
        }
      val res = getJsonResult("$base/search?q=${encodeQuery(query)}&quality=$qParam&atmos=auto")
      val rootJson = res.element ?: return ProviderSearchResult(emptyList(), res.errorReason)
      val items =
        when (rootJson) {
          is JsonObject -> rootJson.arrayOrNull("tracks") ?: return ProviderSearchResult(emptyList())
          is JsonArray -> rootJson
          else -> return ProviderSearchResult(emptyList())
        }
      val parsed = items.mapNotNull { el ->
        val obj = el.asObjOrNull() ?: return@mapNotNull null
        val trackId = obj.stringOrNull("id") ?: return@mapNotNull null
        val title = obj.stringOrNull("title")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val artist =
          obj.stringOrNull("artist") ?: obj.objOrNull("artist")?.stringOrNull("name").orEmpty()
        AddonTrack(
          id = trackId,
          title = title,
          artist = artist,
          duration = obj.intOrNull("duration"),
          artworkURL = obj.stringOrNull("artworkURL") ?: obj.stringOrNull("artwork"),
        )
      }
      return ProviderSearchResult(parsed)
    }

    override suspend fun getStream(upstreamId: String, quality: AudioQuality): AddonStreamResponse? {
      if (!SAFE_ID_REGEX.matches(upstreamId)) return null
      val base = endpoints.deezerBaseUrl.trimEnd('/')
      if (base.isBlank()) return null
      val qParam =
        when (quality) {
          AudioQuality.LOSSLESS,
          AudioQuality.AUTO -> "LOSSLESS"
          AudioQuality.LOW -> "LOW"
          else -> "HIGH"
        }
      val obj =
        getJson("$base/stream/${encodeQuery(upstreamId)}?quality=$qParam&atmos=auto")?.asObjOrNull()
          ?: return null
      if (obj.booleanOrNull("encrypted") == true) return null
      val url = obj.stringOrNull("url") ?: return null
      if (!url.startsWith("https://", ignoreCase = true)) return null
      return AddonStreamResponse(
        url = url,
        format = obj.stringOrNull("format").orEmpty(),
        quality = obj.stringOrNull("quality") ?: qParam,
      )
    }
  }

  private suspend fun getJsonResult(url: String, extraHeaders: Map<String, String> = emptyMap()): JsonFetchResult {
    val builder = Request.Builder().url(url).header("Accept", "application/json")
    if (extraHeaders.keys.none { it.equals("User-Agent", ignoreCase = true) }) {
      builder.header("User-Agent", FlacHeaderInspector.DEFAULT_USER_AGENT)
    }
    extraHeaders.forEach { (k, v) -> builder.header(k, v) }
    return executeJsonDetailed(builder.build())
  }

  private suspend fun getJson(url: String, extraHeaders: Map<String, String> = emptyMap()): JsonElement? =
    getJsonResult(url, extraHeaders).element

  private suspend fun postJson(url: String, jsonBody: String): JsonElement? {
    val request =
      Request.Builder()
        .url(url)
        .header("Accept", "application/json")
        .post(jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
        .build()
    return executeJsonDetailed(request).element
  }

  private suspend fun executeJsonDetailed(request: Request): JsonFetchResult =
    suspendCancellableCoroutine { cont ->
      val resumed = AtomicBoolean(false)
      val call = httpClient.newCall(request)
      cont.invokeOnCancellation { call.cancel() }
      call.enqueue(
        object : Callback {
          override fun onFailure(call: Call, e: IOException) {
            if (resumed.compareAndSet(false, true) && cont.isActive) {
              cont.resume(JsonFetchResult(errorReason = e.javaClass.simpleName))
            }
          }

          override fun onResponse(call: Call, response: Response) {
            val result =
              try {
                response.use { res ->
                  val body = res.body.string()
                  when {
                    !res.isSuccessful -> JsonFetchResult(errorReason = "HTTP ${res.code}")
                    body.isBlank() -> JsonFetchResult(errorReason = "empty body")
                    body.trimStart().startsWith("<") ->
                      JsonFetchResult(errorReason = "non-JSON (HTML)")
                    else -> JsonFetchResult(element = json.parseToJsonElement(body))
                  }
                }
              } catch (e: Exception) {
                JsonFetchResult(errorReason = e.javaClass.simpleName)
              }
            if (resumed.compareAndSet(false, true) && cont.isActive) {
              cont.resume(result)
            }
          }
        }
      )
    }

  companion object {
    private const val TAG = "BuiltInLosslessEngine"
    private const val SOURCE_ID_PREFIX = "src_"
    private const val SEARCH_PROVIDER_TIMEOUT_MS = 4_500L
    private const val STREAM_PROVIDER_TIMEOUT_MS = 4_500L
    private const val OVERALL_RESOLVE_TIMEOUT_MS = 8_500L
    private const val PRIORITY_GRACE_MS = 700L
    private const val PROVIDER_HARD_FAIL_COOLDOWN_MS = 5L * 60L * 1000L
    private const val PROVIDER_TRANSIENT_COOLDOWN_MS = 2L * 60L * 1000L
    private const val MAX_CANDIDATE_QUERIES = 2
    private const val MAX_TIDAL_MIRRORS_PER_QUERY = 3
    private const val SEARCH_CACHE_TTL_MS = 5L * 60L * 1000L
    private const val SOURCES_DISCOVERY_TTL_MS = 60L * 60L * 1000L
    private const val MAX_SEARCH_CACHE_ENTRIES = 250
    private const val MAX_NETEASE_META_CACHE_ENTRIES = 500
    private val SAFE_ID_REGEX = Regex("^[A-Za-z0-9_.-]+$")

    internal fun encodeSourceTrackId(providerId: String, upstreamId: String): String =
      "$SOURCE_ID_PREFIX${providerId}_$upstreamId"

    internal fun decodeSourceTrackId(rawTrackId: String): Pair<String, String>? {
      if (!rawTrackId.startsWith(SOURCE_ID_PREFIX)) return null
      val rest = rawTrackId.removePrefix(SOURCE_ID_PREFIX)
      val sep = rest.indexOf('_')
      if (sep <= 0 || sep == rest.lastIndex) return null
      return rest.substring(0, sep) to rest.substring(sep + 1)
    }

    internal fun solveSha256Pow(
      challenge: String,
      difficulty: Int,
      maxIterations: Int = 2_000_000,
    ): String? {
      val fullZeroBytes = difficulty / 2
      val hasHalfByte = (difficulty % 2) == 1
      val digest = MessageDigest.getInstance("SHA-256")
      for (nonce in 1..maxIterations) {
        val candidate = nonce.toString()
        digest.reset()
        val hash = digest.digest((challenge + candidate).toByteArray(Charsets.UTF_8))
        var matched = true
        for (i in 0 until fullZeroBytes) {
          if (hash[i].toInt() != 0) {
            matched = false
            break
          }
        }
        if (matched && hasHalfByte && (hash[fullZeroBytes].toInt() and 0xF0) != 0) {
          matched = false
        }
        if (matched) return candidate
      }
      return null
    }

    private fun encodeQuery(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun upgradeNetEaseCdnHttps(url: String): String {
      if (!url.startsWith("http://", ignoreCase = true)) return url
      val host = runCatching { java.net.URI(url).host?.lowercase().orEmpty() }.getOrDefault("")
      return if (host.endsWith("music.126.net")) {
        "https://" + url.substring("http://".length)
      } else {
        url
      }
    }

    internal fun parseIntervalSeconds(raw: String?): Int? {
      val trimmed = raw?.trim().orEmpty()
      if (trimmed.isEmpty()) return null
      val cnMatch = Regex("""(?:(\d+)\s*分)?\s*(\d+)\s*秒""").find(trimmed)
      if (cnMatch != null) {
        val mins = cnMatch.groupValues[1].toIntOrNull() ?: 0
        val secs = cnMatch.groupValues[2].toIntOrNull() ?: return null
        return (mins * 60 + secs).takeIf { it > 0 }
      }
      val parts = trimmed.split(':')
      if (parts.size == 2) {
        val mins = parts[0].trim().toIntOrNull() ?: return null
        val secs = parts[1].trim().toIntOrNull() ?: return null
        return (mins * 60 + secs).takeIf { it > 0 }
      }
      return trimmed.toIntOrNull()?.takeIf { it > 0 }
    }

    internal fun parseSizeBytes(raw: String?): Long? {
      val trimmed = raw?.trim()?.uppercase().orEmpty()
      if (trimmed.isEmpty()) return null
      val match = Regex("""^([\d.]+)\s*(GB|MB|KB|B)?$""").find(trimmed) ?: return null
      val value = match.groupValues[1].toDoubleOrNull() ?: return null
      val multiplier =
        when (match.groupValues[2]) {
          "GB" -> 1024.0 * 1024.0 * 1024.0
          "MB" -> 1024.0 * 1024.0
          "KB" -> 1024.0
          else -> 1.0
        }
      return (value * multiplier).toLong().takeIf { it > 0L }
    }

    internal fun parseKbps(raw: String?): Int {
      val match = Regex("""(\d+)""").find(raw.orEmpty()) ?: return 0
      return match.groupValues[1].toIntOrNull() ?: 0
    }

    private fun JsonElement.asObjOrNull(): JsonObject? = this as? JsonObject

    private fun JsonElement.objOrNull(key: String): JsonObject? =
      (this as? JsonObject)?.get(key) as? JsonObject

    private fun JsonObject.arrayOrNull(key: String): JsonArray? = this[key] as? JsonArray

    private fun JsonObject.stringOrNull(key: String): String? =
      (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.intOrNull(key: String): Int? =
      (this[key] as? JsonPrimitive)?.let { it.intOrNull ?: it.doubleOrNull?.roundToInt() }

    private fun JsonObject.longOrNull(key: String): Long? =
      (this[key] as? JsonPrimitive)?.let { it.contentOrNull?.toLongOrNull() ?: it.doubleOrNull?.toLong() }

    private fun JsonObject.booleanOrNull(key: String): Boolean? =
      (this[key] as? JsonPrimitive)?.booleanOrNull
  }
}
