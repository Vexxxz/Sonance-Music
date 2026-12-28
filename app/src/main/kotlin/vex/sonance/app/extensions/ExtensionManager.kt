package vex.sonance.app.extensions

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import java.net.InetAddress
import java.net.URLEncoder
import java.text.Normalizer
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import vex.sonance.app.constants.AudioQuality
import vex.sonance.app.utils.dataStore
import vex.sonance.innertube.models.Artist
import vex.sonance.innertube.models.SongItem

@Serializable
data class AddonEndpoint(
  val id: String,
  val name: String,
  val url: String,
  val enabled: Boolean = true,
)

@Serializable data class AddonSearchResponse(val tracks: List<AddonTrack> = emptyList())

@Serializable
data class AddonTrack(
  val id: String = "",
  val title: String = "",
  val artist: String = "",
  val duration: Int? = null,
  val artworkURL: String? = null,
  val albumArtworkURL: String? = null,
)

@Serializable
data class AddonStreamResponse(
  val url: String = "",
  val format: String = "",
  val quality: String = "",
  val streamQuality: String = "",
  val audioQuality: String = "",
  val codec: String? = null,
  val sampleRate: Int? = null,
  val bitDepth: Int? = null,
  val bitrate: Int? = null,
  val contentLength: Long? = null,
  val providerId: String? = null,
)

@Serializable
data class AddonManifest(
  val id: String = "",
  val name: String = "",
  val version: String = "",
)

/**
 * Manages built-in and user-configured stream addons, handles track matching gates, and resolves
 * quality-appropriate playback URLs with fast-fail timeouts.
 */
@Singleton
class ExtensionManager
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val builtInLosslessEngine: BuiltInLosslessEngine,
) {
  constructor(context: Context) : this(context, BuiltInLosslessEngine())

  /**
   * Addon requests run inside the player's blocking resolve path, so a configured-but-unreachable
   * host must fail fast instead of stacking several default 10s timeouts per base and delaying the
   * YouTube fallback.
   */
  private val httpClient =
    OkHttpClient.Builder()
      .connectTimeout(8, TimeUnit.SECONDS)
      .readTimeout(10, TimeUnit.SECONDS)
      .callTimeout(15, TimeUnit.SECONDS)
      .fastFallback(true)
      .dns(
        object : Dns {
          override fun lookup(hostname: String): List<InetAddress> {
            val system = runCatching { Dns.SYSTEM.lookup(hostname) }.getOrDefault(emptyList())
            if (hostname.endsWith(".vercel.app", ignoreCase = true)) {
              val vercelIps =
                listOfNotNull(
                  runCatching { InetAddress.getByName("76.76.21.21") }.getOrNull(),
                  runCatching { InetAddress.getByName("76.76.21.22") }.getOrNull(),
                )
              return (vercelIps + system).distinct()
            }
            return system.ifEmpty { Dns.SYSTEM.lookup(hostname) }
          }
        }
      )
      .build()

  private val addonsKey = stringPreferencesKey("extensions_addons_list")
  private val json = Json { ignoreUnknownKeys = true }
  @Volatile private var legacyCooldownUntilMs: Long = 0L
  private var legacyFailStreak: Int = 0

  /** Normalizes an addon base URL by ensuring a scheme and stripping trailing `/manifest.json`. */
  fun sanitizeUrl(url: String): String {
    var normalized = url.trim()
    if (normalized.startsWith("builtin://", ignoreCase = true)) {
      return normalized.lowercase()
    }
    if (!normalized.startsWith("http://") && !normalized.startsWith("https://")) {
      normalized = "https://$normalized"
    }
    normalized = normalized.removeSuffix("/")
    if (normalized.endsWith("/manifest.json", ignoreCase = true)) {
      normalized = normalized.substringBeforeLast("/manifest.json")
    }
    return normalized.removeSuffix("/")
  }

  /**
   * Returns sanitized custom addons first, followed by the hidden built-in Lossless engine and
   * the legacy Vercel lossless extension as the last lossless fallback before YouTube.
   */
  suspend fun getAddons(): List<AddonEndpoint> {
    val storedAddons =
      try {
        val jsonStr = context.dataStore.data.map { it[addonsKey] }.first()
        if (jsonStr != null) json.decodeFromString<List<AddonEndpoint>>(jsonStr) else emptyList()
      } catch (_: Exception) {
        emptyList()
      }

    // Built-in Lossless stays enabled internally and is kept hidden from user extension lists.
    val lossless = BUILTIN_LOSSLESS.copy(enabled = true)
    val legacyLossless = BUILTIN_LEGACY_LOSSLESS.copy(enabled = true)

    // Filter out built-in Lossless, legacy Vercel Lossless, and legacy Saavn entries so upgraded
    // installs retain clean ordering without duplicate custom entries.
    val customAddons =
      storedAddons
        .filter { !isLosslessAddon(it) && !isLegacyLosslessAddon(it) && !isLegacySaavnAddon(it) }
        .map { it.copy(url = sanitizeUrl(it.url)) }

    return customAddons + lossless + legacyLossless
  }

  suspend fun hasEnabledAddons(): Boolean = getAddons().any { it.enabled }

  val builtInDiagnostics: StateFlow<LosslessDiagnosticsReport?>
    get() = builtInLosslessEngine.lastDiagnostics

  fun clearBuiltInDiagnostics() = builtInLosslessEngine.clearDiagnostics()

  suspend fun fetchAddonName(baseUrl: String): String? =
    withContext(Dispatchers.IO) {
      try {
        val manifestUrl = "${baseUrl.removeSuffix("/")}/manifest.json"
        val request = Request.Builder().url(manifestUrl).build()
        httpClient.newCall(request).execute().use { res ->
          val body = res.body?.string()
          if (res.isSuccessful && !body.isNullOrEmpty()) {
            val manifest = json.decodeFromString<AddonManifest>(body)
            if (manifest.name.isNotBlank()) return@withContext manifest.name
          }
        }
      } catch (e: Exception) {
        Log.w(TAG, "Could not fetch manifest for $baseUrl: ${e.message}")
      }
      null
    }

  suspend fun addAddon(endpoint: AddonEndpoint) {
    val sanitizedUrl = sanitizeUrl(endpoint.url)
    val current = getAddons().toMutableList()
    if (current.any { sanitizeUrl(it.url).equals(sanitizedUrl, ignoreCase = true) }) {
      return
    }
    val resolvedName = endpoint.name.ifBlank { fetchAddonName(sanitizedUrl) ?: "Custom Addon" }
    current.add(endpoint.copy(name = resolvedName, url = sanitizedUrl))
    saveAddons(current)
  }

  suspend fun toggleAddon(id: String, enabled: Boolean) {
    val updated = getAddons().map { if (it.id == id) it.copy(enabled = enabled) else it }
    saveAddons(updated)
  }

  suspend fun removeAddon(id: String) {
    if (isBuiltIn(id)) return
    val updated = getAddons().filter { it.id != id }
    saveAddons(updated)
  }

  /** Searches enabled addons (custom addons first, then built-in Lossless) and returns distinct [SongItem]s. */
  suspend fun search(query: String): List<SongItem> =
    withContext(Dispatchers.IO) {
      val queryTokens = tokenize(query)
      if (queryTokens.isEmpty()) return@withContext emptyList()

      val enabledAddons = getAddons().filter { it.enabled }
      val (builtinLosslessAddons, nonBuiltinLossless) = enabledAddons.partition(::isLosslessAddon)
      val (legacyLosslessAddons, customAddons) = nonBuiltinLossless.partition(::isLegacyLosslessAddon)
      val orderedAddons = customAddons + builtinLosslessAddons + legacyLosslessAddons

      buildList {
        for (addon in orderedAddons) {
          runCatching { addAll(searchAddon(addon, query, queryTokens)) }
        }
      }
        .distinctBy { it.id }
    }

  /** Fetches the lossless stream URL for an `addon_{addonId}_{trackId}` identifier. */
  suspend fun getStreamUrl(fullId: String): String? =
    withContext(Dispatchers.IO) {
      val addons = getAddons().filter { it.enabled }
      val (addon, trackId) = findAddonForFullId(fullId, addons) ?: return@withContext null
      if (trackId.isBlank()) return@withContext null

      if (isLosslessAddon(addon)) {
        return@withContext runCatching {
          builtInLosslessEngine.resolveDirect(trackId, AudioQuality.LOSSLESS)?.url
        }
          .getOrNull()
      }

      try {
        val streamUrlReq = buildStreamUrl(baseUrlFor(addon), trackId, AudioQuality.LOSSLESS)
        val body = executeAddonGet(streamUrlReq) ?: return@withContext null
        json.decodeFromString<AddonStreamResponse>(body).url
      } catch (e: Exception) {
        Log.w(TAG, "Failed to get stream URL for $fullId: ${e.message}")
        null
      }
    }

  /**
   * Resolves a playable addon stream for the track identified by [videoId] when it is an addon id,
   * otherwise searches Lossless as absolute priority, followed sequentially by fallback providers.
   * Respects the requested [quality] to ensure Low, Medium, High, and Lossless exhibit appropriate
   * behavior without fake conversions.
   */
  suspend fun resolveStream(
    title: String?,
    artist: String?,
    duration: Long?,
    videoId: String,
    quality: AudioQuality = AudioQuality.LOSSLESS,
    excludedProviders: Set<String> = emptySet(),
    excludedStreamUrls: Set<String> = emptySet(),
  ): AddonStreamResponse? =
    withContext(Dispatchers.IO) {
      builtInLosslessEngine.clearDiagnostics()
      if (videoId.startsWith("addon_")) {
        return@withContext resolveDirectAddonStream(videoId, quality)
      }
      if (title == null || artist == null) return@withContext null

      val allAddons = getAddons().filter { it.enabled }
      if (allAddons.isEmpty()) return@withContext null

      // For LOW, MEDIUM, and OPUS, standard Lossless extensions do not offer ~64k or ~160k
      // renditions. Return null unless a custom addon offers genuine low/medium lossy audio.
      if (
        quality == AudioQuality.LOW ||
          quality == AudioQuality.MEDIUM ||
          quality == AudioQuality.OPUS
      ) {
        return@withContext resolveLowQualityStream(allAddons, title, artist, duration, quality)
      }

      val candidateQueries = buildCandidateQueries(title, artist)
      return@withContext when (quality) {
        AudioQuality.LOSSLESS,
        AudioQuality.AUTO ->
          resolvePrioritizedStream(
            allAddons = allAddons,
            candidateQueries = candidateQueries,
            title = title,
            artist = artist,
            duration = duration,
            quality = quality,
            requireQualityMatch = false,
            excludedProviders = excludedProviders,
            excludedStreamUrls = excludedStreamUrls,
          )
        AudioQuality.HIGH ->
          resolvePrioritizedStream(
            allAddons = allAddons,
            candidateQueries = candidateQueries,
            title = title,
            artist = artist,
            duration = duration,
            quality = quality,
            requireQualityMatch = true,
            excludedProviders = excludedProviders,
            excludedStreamUrls = excludedStreamUrls,
          )
        else -> null
      }
    }

  private suspend fun saveAddons(addons: List<AddonEndpoint>) {
    context.dataStore.edit { it[addonsKey] = json.encodeToString(addons) }
  }

  private fun isLosslessAddon(addon: AddonEndpoint): Boolean =
    addon.id == LOSSLESS_BUILTIN_ID ||
      addon.url.equals(LOSSLESS_BUILTIN_URL, ignoreCase = true)

  private fun isLegacyLosslessAddon(addon: AddonEndpoint): Boolean =
    addon.id == LEGACY_LOSSLESS_BUILTIN_ID ||
      sanitizeUrl(addon.url) == sanitizeUrl(LEGACY_LOSSLESS_VERCEL_URL)

  private fun isLegacySaavnAddon(addon: AddonEndpoint): Boolean =
    addon.id == LEGACY_SAAVN_BUILTIN_ID ||
      sanitizeUrl(addon.url) == sanitizeUrl(LEGACY_SAAVN_BUILTIN_URL)

  private fun baseUrlFor(addon: AddonEndpoint): String = sanitizeUrl(addon.url)

  private fun encodeQuery(value: String): String = URLEncoder.encode(value, "UTF-8")

  private fun buildAddonRequest(url: String): Request =
    Request.Builder().url(url).header("User-Agent", ADDON_USER_AGENT).build()

  private fun executeAddonGet(url: String): String? {
    httpClient.newCall(buildAddonRequest(url)).execute().use { response ->
      val body = response.body?.string()
      return if (response.isSuccessful && !body.isNullOrEmpty()) body else null
    }
  }

  private suspend fun searchAddon(
    addon: AddonEndpoint,
    query: String,
    queryTokens: List<String>,
  ): List<SongItem> {
    val tracks =
      if (isLosslessAddon(addon)) {
        builtInLosslessEngine.search(query)
      } else {
        val searchUrl = "${baseUrlFor(addon).removeSuffix("/")}/search?q=${encodeQuery(query)}"
        val body = executeAddonGet(searchUrl) ?: return emptyList()
        json.decodeFromString<AddonSearchResponse>(body).tracks
      }
    return tracks
      .filter { isResultRelevant(it, queryTokens) }
      .map { track ->
        SongItem(
          id = "addon_${addon.id}_${track.id}",
          title = track.title,
          artists = listOf(Artist(name = track.artist, id = null)),
          thumbnail = track.artworkURL ?: track.albumArtworkURL ?: "",
          duration = track.duration,
        )
      }
  }

  /**
   * Robust addon-track parsing. The public track id itself is base64url and contains `_`/`-`, so a
   * naive split("_") breaks. Match by addon id prefix.
   */
  private fun findAddonForFullId(
    fullId: String,
    addons: List<AddonEndpoint>,
  ): Pair<AddonEndpoint, String>? {
    if (!fullId.startsWith("addon_")) return null
    val rest = fullId.removePrefix("addon_")
    // Longest addon-id match first so similar prefixes don't collide.
    for (addon in addons.sortedByDescending { it.id.length }) {
      if (rest == addon.id) return addon to ""
      if (rest.startsWith("${addon.id}_")) {
        return addon to rest.removePrefix("${addon.id}_")
      }
    }
    return null
  }

  private fun buildStreamUrl(
    baseUrl: String,
    trackId: String,
    quality: AudioQuality,
  ): String {
    val cleanBase = baseUrl.removeSuffix("/")
    val encodedId = Uri.encode(trackId)
    val qualityParam =
      when (quality) {
        AudioQuality.LOSSLESS,
        AudioQuality.AUTO -> "LOSSLESS"
        AudioQuality.HIGH,
        AudioQuality.MEDIUM,
        AudioQuality.OPUS -> "HIGH"
        AudioQuality.LOW -> "LOW"
      }
    return "$cleanBase/stream/$encodedId?quality=$qualityParam"
  }

  private suspend fun fetchStreamForTrack(
    addon: AddonEndpoint,
    trackId: String,
    quality: AudioQuality = AudioQuality.LOSSLESS,
  ): AddonStreamResponse? {
    if (isLosslessAddon(addon)) {
      return builtInLosslessEngine.resolveDirect(trackId, quality)
    }
    val body = executeAddonGet(buildStreamUrl(baseUrlFor(addon), trackId, quality)) ?: return null
    return json.decodeFromString<AddonStreamResponse>(body)
  }

  private fun buildSearchBases(baseUrl: String): List<String> = buildList {
    add(baseUrl)
    val hostRoot = stripSourcePrefix(baseUrl) ?: return@buildList
    BASE_ALTERNATIVES.forEach { alternative ->
      val candidate = hostRoot + alternative
      if (candidate != baseUrl && candidate !in this) add(candidate)
    }
  }

  private fun searchAndFetchStream(
    addon: AddonEndpoint,
    candidateQueries: List<String>,
    title: String,
    artist: String,
    duration: Long?,
    quality: AudioQuality = AudioQuality.LOSSLESS,
  ): AddonStreamResponse? {
    for (searchBase in buildSearchBases(baseUrlFor(addon))) {
      val match =
        findMatchingTrackInBase(searchBase, candidateQueries, title, artist, duration) ?: continue
      val streamData = fetchStreamFromBase(searchBase, match.id, quality) ?: continue
      if (streamData.url.isNotBlank()) return streamData
    }
    return null
  }

  private fun findMatchingTrackInBase(
    searchBase: String,
    candidateQueries: List<String>,
    title: String,
    artist: String,
    duration: Long?,
  ): AddonTrack? {
    for (query in candidateQueries) {
      val searchUrl = "${searchBase.removeSuffix("/")}/search?q=${encodeQuery(query)}"
      val response =
        try {
          httpClient.newCall(buildAddonRequest(searchUrl)).execute()
        } catch (e: Exception) {
          if (isHostUnreachable(e)) return null
          continue
        }

      val match =
        try {
          response.use { res ->
            val body = res.body?.string()
            if (!res.isSuccessful || body.isNullOrEmpty()) {
              null
            } else {
              selectBestMatch(
                json.decodeFromString<AddonSearchResponse>(body).tracks,
                title,
                artist,
                duration,
              )
            }
          }
        } catch (_: Exception) {
          null
        }

      if (match != null) return match
    }
    return null
  }

  private fun fetchStreamFromBase(
    searchBase: String,
    trackId: String,
    quality: AudioQuality,
  ): AddonStreamResponse? {
    val streamUrlReq = buildStreamUrl(searchBase, trackId, quality)
    val response =
      try {
        httpClient.newCall(buildAddonRequest(streamUrlReq)).execute()
      } catch (_: Exception) {
        return null
      }

    return try {
      response.use { streamRes ->
        val streamBody = streamRes.body?.string()
        if (streamRes.isSuccessful && !streamBody.isNullOrEmpty()) {
          json.decodeFromString<AddonStreamResponse>(streamBody)
        } else {
          null
        }
      }
    } catch (_: Exception) {
      null
    }
  }

  private suspend fun resolveDirectAddonStream(
    videoId: String,
    quality: AudioQuality,
  ): AddonStreamResponse? {
    val addons = getAddons().filter { it.enabled }
    val (targetAddon, trackId) = findAddonForFullId(videoId, addons) ?: return null
    if (trackId.isBlank()) return null

    val directStream = runCatching {
      fetchStreamForTrack(targetAddon, trackId, quality)
    }
      .getOrNull()
    return when {
      directStream != null && isStreamMatchingQuality(directStream, quality) -> directStream
      quality == AudioQuality.LOSSLESS -> directStream
      else -> null
    }
  }

  private fun resolveLowQualityStream(
    allAddons: List<AddonEndpoint>,
    title: String,
    artist: String,
    duration: Long?,
    quality: AudioQuality,
  ): AddonStreamResponse? {
    for (addon in allAddons) {
      if (isLosslessAddon(addon) || isLegacyLosslessAddon(addon)) continue
      val stream = runCatching {
        searchAndFetchStream(addon, listOf("$title $artist"), title, artist, duration, quality)
      }
        .getOrNull()
      if (stream != null && isStreamMatchingQuality(stream, quality)) {
        return stream
      }
    }
    return null
  }

  private fun buildCandidateQueries(title: String, artist: String): List<String> {
    val cleanTitle = cleanTitleForSearch(title)
    val primaryArtist = artist.split(",", "&", "•", ";", "/").firstOrNull()?.trim() ?: artist
    val hasDash = cleanTitle.contains(" - ")
    val splitArtist = if (hasDash) cleanTitle.substringBefore(" - ").trim() else null
    val splitTitle =
      if (hasDash) cleanTitleForSearch(cleanTitle.substringAfter(" - ").trim()) else null

    return buildList {
      fun addUnique(candidate: String) {
        val trimmed = candidate.trim()
        if (trimmed !in this) add(trimmed)
      }

      if (!splitTitle.isNullOrBlank() && !splitArtist.isNullOrBlank()) {
        addUnique("$splitTitle $splitArtist")
        addUnique("$splitTitle $primaryArtist")
      }
      addUnique("$cleanTitle $primaryArtist")
      addUnique("$title $artist")
      if (primaryArtist.isNotBlank() && !cleanTitle.contains(primaryArtist, ignoreCase = true)) {
        addUnique("$cleanTitle $primaryArtist")
      }
      // Strict gate: never search bare title when artist is known, because naked title queries
      // on external addons return unrelated tracks with identical generic titles.
      if (primaryArtist.isBlank() && splitArtist.isNullOrBlank()) {
        addUnique(cleanTitle)
      }
    }
  }

  private suspend fun resolvePrioritizedStream(
    allAddons: List<AddonEndpoint>,
    candidateQueries: List<String>,
    title: String,
    artist: String,
    duration: Long?,
    quality: AudioQuality,
    requireQualityMatch: Boolean,
    excludedProviders: Set<String> = emptySet(),
    excludedStreamUrls: Set<String> = emptySet(),
  ): AddonStreamResponse? {
    val (builtinLosslessAddons, nonBuiltinLossless) = allAddons.partition(::isLosslessAddon)
    val (legacyLosslessAddons, customAddons) = nonBuiltinLossless.partition(::isLegacyLosslessAddon)
    var lossyFallback: AddonStreamResponse? = null
    val deadlineMs = System.currentTimeMillis() + ADDON_RESOLVE_BUDGET_MS

    fun acceptOrDeferLossy(stream: AddonStreamResponse?, sourceLabel: String): AddonStreamResponse? {
      if (stream == null || stream.url.isBlank() || stream.url in excludedStreamUrls) return null
      if (requireQualityMatch && !isStreamMatchingQuality(stream, quality)) return null

      // During LOSSLESS mode, defer lossy-only results so later lossless providers (including the
      // legacy Vercel lossless extension) still get a chance before falling back to lossy/YouTube.
      if (quality == AudioQuality.LOSSLESS && !isFlacStream(stream) && isExplicitLossyStream(stream)) {
        if (lossyFallback == null) lossyFallback = stream
        return null
      }
      Log.i(TAG, "Resolved ${quality.name} stream via $sourceLabel: ${stream.format}")
      return stream
    }

    for (addon in customAddons) {
      if (addon.id in excludedProviders) continue
      val remainingMs = deadlineMs - System.currentTimeMillis()
      if (remainingMs < 1_000L) break
      val stream =
        withTimeoutOrNull(minOf(CUSTOM_ADDON_TIMEOUT_MS, remainingMs)) {
          runCatching {
            searchAndFetchStream(addon, candidateQueries, title, artist, duration, quality)
          }
            .getOrNull()
        }
          ?.let { if (it.providerId == null) it.copy(providerId = addon.id) else it }
      acceptOrDeferLossy(stream, "custom provider ${addon.name}")?.let { return it }
    }

    if (builtinLosslessAddons.isNotEmpty()) {
      val remainingMs = deadlineMs - System.currentTimeMillis()
      if (remainingMs >= 1_000L) {
        val losslessStream =
          withTimeoutOrNull(minOf(BUILTIN_ENGINE_TIMEOUT_MS, remainingMs)) {
            runCatching {
              builtInLosslessEngine.resolveStream(
                candidateQueries = candidateQueries,
                title = title,
                artist = artist,
                durationMs = duration,
                quality = quality,
                requireQualityMatch = requireQualityMatch,
                excludedProviders = excludedProviders,
                excludedStreamUrls = excludedStreamUrls,
              )
            }
              .getOrNull()
          }
        acceptOrDeferLossy(losslessStream, "native Built-in Lossless Engine")?.let { return it }
      }
    }

    for (legacyAddon in legacyLosslessAddons) {
      if (legacyAddon.id in excludedProviders) continue
      val nowMs = System.currentTimeMillis()
      if (nowMs < legacyCooldownUntilMs) continue
      val remainingMs = deadlineMs - nowMs
      if (remainingMs < 1_500L) break
      val legacyStream =
        withTimeoutOrNull(minOf(LEGACY_LOSSLESS_TIMEOUT_MS, remainingMs)) {
          runCatching {
            searchAndFetchStream(legacyAddon, candidateQueries, title, artist, duration, quality)
          }
            .getOrNull()
        }
          ?.let { if (it.providerId == null) it.copy(providerId = legacyAddon.id) else it }
      if (legacyStream == null) {
        legacyFailStreak++
        if (legacyFailStreak >= 2) {
          legacyCooldownUntilMs = System.currentTimeMillis() + LEGACY_LOSSLESS_COOLDOWN_MS
        }
      } else {
        legacyFailStreak = 0
        legacyCooldownUntilMs = 0L
      }
      acceptOrDeferLossy(legacyStream, "legacy lossless extension")?.let { return it }
    }

    return lossyFallback
  }

  /**
   * True when [e], thrown by `Call.execute()`, means the host itself could not be reached (DNS,
   * refused, no route, connect timeout). Only these apply to every base on the same host; read
   * timeouts, TLS and protocol errors come from a reachable server and may not affect the other
   * prefixes.
   */
  private fun isHostUnreachable(e: Exception): Boolean =
    when (e) {
      is java.net.UnknownHostException,
      is java.net.ConnectException,
      is java.net.NoRouteToHostException -> true
      // OkHttp reports a connect timeout as SocketTimeoutException("connect timed out"),
      // the same type as a read timeout, so tell them apart by message.
      is java.net.SocketTimeoutException ->
        e.message?.contains("connect", ignoreCase = true) == true
      else -> false
    }

  /**
   * Removes a trailing BitChord source prefix ("/a", "/b", "/c") from a base URL.
   *
   * Only the last path segment is considered so schemes like `https://a...` are never truncated.
   */
  private fun stripSourcePrefix(baseUrl: String): String? {
    val trimmed = baseUrl.removeSuffix("/")
    val lastSlash = trimmed.lastIndexOf('/')
    if (lastSlash < 0) return null
    val schemeEnd = trimmed.indexOf("://")
    if (schemeEnd >= 0 && lastSlash <= schemeEnd + 2) return null
    val lastSegment = trimmed.substring(lastSlash + 1)
    return if (SOURCE_PREFIXES.contains(lastSegment)) trimmed.substring(0, lastSlash) else null
  }

  companion object {
    private const val TAG = "ExtensionManager"
    private const val ADDON_USER_AGENT = "Sonance/1.5 (Android)"

    const val LOSSLESS_BUILTIN_ID = "builtin-lossless"
    const val LOSSLESS_BUILTIN_NAME = "Lossless"
    const val LOSSLESS_BUILTIN_URL = "builtin://sonance-lossless"
    const val LEGACY_LOSSLESS_BUILTIN_ID = "builtin-lossless-legacy"
    private const val LEGACY_LOSSLESS_VERCEL_URL = "https://lossless-extension-one-sigma.vercel.app"

    private const val LEGACY_SAAVN_BUILTIN_ID = "builtin-saavn"
    private const val LEGACY_SAAVN_BUILTIN_URL = "https://saavn-extension.yahya-daputra.workers.dev"

    val BUILTIN_LOSSLESS =
      AddonEndpoint(
        id = LOSSLESS_BUILTIN_ID,
        name = LOSSLESS_BUILTIN_NAME,
        url = LOSSLESS_BUILTIN_URL,
        enabled = true,
      )

    val BUILTIN_LEGACY_LOSSLESS =
      AddonEndpoint(
        id = LEGACY_LOSSLESS_BUILTIN_ID,
        name = LOSSLESS_BUILTIN_NAME,
        url = LEGACY_LOSSLESS_VERCEL_URL,
        enabled = true,
      )

    // Primary built-in provider; legacy Vercel lossless extension is appended automatically as last resort
    val DEFAULT_ADDONS = listOf(BUILTIN_LOSSLESS)

    fun isBuiltIn(id: String): Boolean =
      id == LOSSLESS_BUILTIN_ID || id == LEGACY_LOSSLESS_BUILTIN_ID || id == "builtin-lossless"

    fun isFlacStream(stream: AddonStreamResponse): Boolean =
      stream.format.contains("flac", ignoreCase = true) ||
        stream.codec?.contains("flac", ignoreCase = true) == true ||
        stream.url.contains(".flac", ignoreCase = true) ||
        stream.quality.equals("LOSSLESS", ignoreCase = true) ||
        stream.audioQuality.equals("AUDIO_QUALITY_LOSSLESS", ignoreCase = true)

    fun isExplicitLossyStream(stream: AddonStreamResponse): Boolean =
      stream.quality.contains("320") ||
        stream.streamQuality.contains("320") ||
        stream.format.contains("m4a", ignoreCase = true) ||
        stream.format.contains("mp3", ignoreCase = true) ||
        stream.codec?.contains("aac", ignoreCase = true) == true

    fun isStreamMatchingQuality(stream: AddonStreamResponse, quality: AudioQuality): Boolean {
      val isFlac = isFlacStream(stream)
      val is320k = isExplicitLossyStream(stream)

      return when (quality) {
        AudioQuality.LOSSLESS,
        AudioQuality.AUTO -> true
        AudioQuality.HIGH -> !isFlac // High prioritizes 320k/high lossy, NOT FLAC
        AudioQuality.MEDIUM,
        AudioQuality.OPUS,
        AudioQuality.LOW -> !isFlac && !is320k
      }
    }

    /** Isolated source prefixes tried when the configured one fails. */
    val BASE_ALTERNATIVES = listOf("", "/c", "/a")
    val SOURCE_PREFIXES = setOf("a", "b", "c")
    private const val ADDON_RESOLVE_BUDGET_MS = 11_500L
    private const val CUSTOM_ADDON_TIMEOUT_MS = 4_500L
    private const val BUILTIN_ENGINE_TIMEOUT_MS = 9_000L
    private const val LEGACY_LOSSLESS_TIMEOUT_MS = 3_500L
    private const val LEGACY_LOSSLESS_COOLDOWN_MS = 3L * 60L * 1000L

    /** Shortest token pair accepted as a title match, so "yes" != "yesterday". */
    const val MIN_TOKEN_MATCH_LEN = 3

    /**
     * Longest suffix a longer token may have over a shorter prefix token for the pair to still
     * count as the same word ("love"/"lover" = 1, "run"/"running" = 4). Bounds "yes" vs "yesterday"
     * (6) out.
     */
    const val MAX_PREFIX_SUFFIX_LEN = 4

    /** Maximum duration difference (12 seconds) permitted between candidate and requested song. */
    const val MAX_DURATION_DIFF_MS = 12_000L

    /**
     * Tokens that describe a specific rendition of a song. Unless the user requested the same
     * qualifier, a candidate carrying it is not the same audio, so the request must not be
     * satisfied by a different version.
     */
    val QUALIFIER_TOKENS =
      setOf(
        "remix",
        "rmx",
        "remaster",
        "remastered",
        "live",
        "instrumental",
        "acoustic",
        "extended",
        "radio",
        "edit",
        "demo",
        "deluxe",
        "version",
        "sped",
        "slowed",
        "reverb",
        "reverbed",
        "cover",
        "karaoke",
        "mix",
        "unplugged",
        "intro",
        "outro",
        "interlude",
        "skit",
        "snippet",
        "preview",
        "teaser",
        "trailer",
        "nightcore",
        "daycore",
        "slowcore",
        "boosted",
        "8d",
        "16d",
        "acapella",
        "cappella",
        "parody",
        "tribute",
        "orchestral",
        "orchestra",
        "chiptune",
        "8bit",
        "soundtrack",
        "ost",
      )

    /** Qualifiers that alter the song fundamentally. Never served unless explicitly requested. */
    val DISQUALIFYING_QUALIFIERS =
      setOf(
        "remix",
        "rmx",
        "live",
        "instrumental",
        "acoustic",
        "demo",
        "cover",
        "karaoke",
        "sped",
        "slowed",
        "reverb",
        "reverbed",
        "unplugged",
        "intro",
        "outro",
        "interlude",
        "skit",
        "snippet",
        "preview",
        "teaser",
        "trailer",
        "nightcore",
        "daycore",
        "slowcore",
        "boosted",
        "8d",
        "16d",
        "acapella",
        "cappella",
        "parody",
        "tribute",
        "orchestral",
        "chiptune",
        "8bit",
        "ringtone",
        "stem",
        "stems",
      )

    /**
     * Tokens identifying karaoke bots, cover channels, tribute projects, or soundalikes. If
     * candidate artist contains any of these, disqualify immediately.
     */
    val FAKE_OR_COVER_ARTIST_TOKENS =
      setOf(
        "karaoke",
        "cover",
        "tribute",
        "instrumental",
        "orchestra",
        "orchestral",
        "choir",
        "quartet",
        "ensemble",
        "parody",
        "chiptune",
        "8bit",
        "arcade",
        "soundalike",
        "soundalikes",
        "karaokeysph",
        "zzang",
        "ameritz",
        "singking",
        "remaker",
        "remakers",
        "synthesizer",
        "midifine",
      )

    /** Credit markers that decorate a title without changing the song. */
    val CREDIT_TOKENS = setOf("feat", "ft", "featuring", "prod", "produced")

    /**
     * Tokens that are too generic to prove two artists are the same. Excluded from the artist gate
     * so "The Fray" cannot match "The Band" on "the".
     */
    val ARTIST_STOP_TOKENS =
      setOf(
        "the",
        "and",
        "of",
        "with",
        "feat",
        "ft",
        "featuring",
        "prod",
        "vs",
        "a",
        "an",
        "by",
        "to",
        "in",
        "on",
        "for",
        "from",
        "at",
        "official",
        "channel",
        "music",
        "records",
        "entertainment",
        "vevo",
        "topic",
        "various",
        "artists",
        "artist",
        "unknown",
      )

    private val COLLAB_ARTIST_SPLIT_REGEX =
      Regex("""[,/&;•+]|\s+(?:feat\.?|ft\.?|featuring|with|and|x)\s+""", RegexOption.IGNORE_CASE)

    private val FEAT_PARENS_REGEX = Regex("(?i)\\s*\\((feat\\.|ft\\.|featuring)\\s+[^)]+\\)")
    private val FEAT_BRACKETS_REGEX = Regex("(?i)\\s*\\[(feat\\.|ft\\.|featuring)\\s+[^]]+\\]")
    private val DASH_TAG_REGEX =
      Regex(
        "(?i)\\s*-\\s*(official\\s+video|official\\s+audio|audio|video|lyric\\s+video|visualizer|official\\s+music\\s+video)",
        RegexOption.IGNORE_CASE,
      )
    private val PARENS_TAG_REGEX =
      Regex(
        "(?i)\\s*\\((official\\s+video|official\\s+audio|audio|video|lyrics?|visualizer|official\\s+music\\s+video|hd|hq|4k)\\)",
        RegexOption.IGNORE_CASE,
      )
    private val BRACKETS_TAG_REGEX =
      Regex(
        "(?i)\\s*\\[(official\\s+video|official\\s+audio|audio|video|lyrics?|visualizer|official\\s+music\\s+video|hd|hq|4k)\\]",
        RegexOption.IGNORE_CASE,
      )
    private val PUNCT_REGEX = Regex("[\\p{Punct}]")
    private val DIACRITICS_REGEX = Regex("\\p{Mn}+")
    private val WHITESPACE_REGEX = Regex("\\s+")

    fun cleanTitleForSearch(title: String): String =
      title
        .replace(FEAT_PARENS_REGEX, "")
        .replace(FEAT_BRACKETS_REGEX, "")
        .replace(DASH_TAG_REGEX, "")
        .replace(PARENS_TAG_REGEX, "")
        .replace(BRACKETS_TAG_REGEX, "")
        .trim()

    fun normalizeForMatch(value: String): String {
      val folded =
        Normalizer.normalize(
          Normalizer.normalize(value, Normalizer.Form.NFD).replace(DIACRITICS_REGEX, ""),
          Normalizer.Form.NFC,
        )
      return folded.lowercase().replace(PUNCT_REGEX, " ").replace(WHITESPACE_REGEX, " ").trim()
    }

    /** Normalizes then splits a value into matchable word tokens. */
    fun tokenize(value: String): List<String> =
      normalizeForMatch(value).split(" ").filter { it.isNotBlank() }

    /**
     * True when the requested artist and the catalogue artist share significant tokens and do not
     * collide with conflicting distinct artists.
     */
    fun artistMatches(want: List<String>, got: List<String>): Boolean {
      val wantSig = want.filter { it.length >= 2 && it !in ARTIST_STOP_TOKENS }
      val gotSig = got.filter { it.length >= 2 && it !in ARTIST_STOP_TOKENS }

      // Check acronyms if all tokens are single letters (e.g. "NHB", "TI")
      if (wantSig.isEmpty()) {
        val wantJoined = want.joinToString("").trim()
        val gotJoined = got.joinToString("").trim()
        return wantJoined.isNotBlank() && (wantJoined == gotJoined || got.contains(wantJoined))
      }
      if (gotSig.isEmpty()) return false

      val matchedCount = wantSig.count { w -> gotSig.any { g -> tokensMatch(w, g) } }

      return when {
        wantSig.size >= 2 -> {
          when {
            matchedCount >= 2 -> true
            // Tolerate 1 token only if got artist has no other conflicting surname
            matchedCount == 1 && wantSig.size == 2 -> gotSig.size == 1
            else -> matchedCount >= (wantSig.size * 0.6).toInt().coerceAtLeast(2)
          }
        }
        wantSig.size == 1 -> {
          if (matchedCount != 1) return false
          // Prevent "Drake" from matching "Drake Bell" or "Future" matching "Future Islands"
          if (gotSig.size == 1) return true
          val rawGot = got.joinToString(" ")
          val isCollab =
            rawGot.contains(" feat ") ||
              rawGot.contains(" ft ") ||
              rawGot.contains(" with ") ||
              rawGot.contains(" & ") ||
              rawGot.contains(" and ") ||
              rawGot.contains(" x ")
          isCollab ||
            (gotSig.first() == wantSig.first() &&
              gotSig.all { it in ARTIST_STOP_TOKENS || it == wantSig.first() })
        }
        else -> false
      }
    }

    fun coversAllTokens(shorter: List<String>, longer: List<String>): Boolean {
      if (shorter.isEmpty() || longer.isEmpty()) return false
      val (fewer, more) = if (shorter.size <= longer.size) shorter to longer else longer to shorter
      return fewer.all { token -> more.any { tokensMatch(token, it) } }
    }

    fun tokensMatch(a: String, b: String): Boolean {
      if (a == b) return true
      val shorter = if (a.length <= b.length) a else b
      val longer = if (a.length <= b.length) b else a
      if (shorter.length < MIN_TOKEN_MATCH_LEN) return false
      return longer.startsWith(shorter) && longer.length - shorter.length <= MAX_PREFIX_SUFFIX_LEN
    }

    fun isResultRelevant(track: AddonTrack, queryTokens: List<String>): Boolean {
      if (track.title.isBlank() || queryTokens.isEmpty()) return false
      val allTrackTokens = tokenize(track.title) + tokenize(track.artist)
      val matchingTokens = queryTokens.count { q -> allTrackTokens.any { t -> tokensMatch(q, t) } }
      return if (queryTokens.size <= 2) matchingTokens >= 1 else matchingTokens >= 2
    }

    internal data class TitleMatchResult(val passed: Boolean, val score: Int)

    internal fun evaluateTitleMatch(
      gotBase: List<String>,
      wantBase: List<String>,
      artistTokens: List<String>,
    ): TitleMatchResult {
      if (gotBase.isEmpty() || wantBase.isEmpty()) return TitleMatchResult(false, 0)
      if (gotBase == wantBase) return TitleMatchResult(true, 100)

      val matchedWantCount = wantBase.count { want -> gotBase.any { tokensMatch(want, it) } }
      val wantRatio = matchedWantCount.toFloat() / wantBase.size
      if (wantRatio < 1.0f && (wantBase.size < 5 || matchedWantCount < wantBase.size - 1)) {
        return TitleMatchResult(false, 0)
      }

      val extraGotTokens = gotBase.filterNot { got ->
        wantBase.any { tokensMatch(got, it) } ||
          artistTokens.any { tokensMatch(got, it) } ||
          got in ARTIST_STOP_TOKENS ||
          got in CREDIT_TOKENS
      }

      // Single-word titles must never match titles with extra unrelated words;
      // multi-word titles can tolerate at most 1 extra token (e.g. edition/part).
      if (wantBase.size == 1 && extraGotTokens.isNotEmpty()) return TitleMatchResult(false, 0)
      if (extraGotTokens.size > 1) return TitleMatchResult(false, 0)

      val baseScore = (wantRatio * 70).toInt() - (extraGotTokens.size * 20)
      return TitleMatchResult(true, baseScore.coerceAtLeast(10))
    }

    /**
     * Strict replacement match.
     *
     * Gates that must pass before a catalogue track can replace the requested one:
     * - DURATION GATE: If both durations are known, difference must not exceed
     *   [MAX_DURATION_DIFF_MS] (12s). This rejects live versions, extended mixes, and completely
     *   different songs.
     * - QUALIFIER GATE: If request lacks disqualifying qualifiers (remix, live, karaoke, cover,
     *   acoustic, instrumental, sped up, etc.), candidates with these qualifiers are disqualified.
     * - ARTIST GATE: When both sides specify an artist, they must share a significant artist token.
     * - TITLE GATE: Core title tokens must be matched, and single-word titles must never match
     *   titles with extra unrelated words.
     */
    fun selectBestMatch(
      tracks: List<AddonTrack>,
      title: String,
      artist: String,
      durationMs: Long?,
    ): AddonTrack? {
      if (tracks.isEmpty()) return null

      val cleanFullTitle = cleanTitleForSearch(title)
      val hasDash = cleanFullTitle.contains(" - ")
      val rawPartArtist = if (hasDash) cleanFullTitle.substringBefore(" - ").trim() else ""
      val rawPartTitle =
        if (hasDash) cleanTitleForSearch(cleanFullTitle.substringAfter(" - ").trim()) else ""

      val wantTokens1 = tokenize(cleanFullTitle)
      val wantTokens2 = if (rawPartTitle.isNotBlank()) tokenize(rawPartTitle) else emptyList()
      if (wantTokens1.isEmpty() && wantTokens2.isEmpty()) return null

      val wantQualifiers = (wantTokens1 + wantTokens2).filter { it in QUALIFIER_TOKENS }.toSet()
      val wantBase1 = wantTokens1.filterNot { it in QUALIFIER_TOKENS || it in CREDIT_TOKENS }
      val wantBase2 = wantTokens2.filterNot { it in QUALIFIER_TOKENS || it in CREDIT_TOKENS }

      val artistTokens = tokenize(artist)
      val splitArtistTokens =
        if (rawPartArtist.isNotBlank()) tokenize(rawPartArtist) else emptyList()
      val hasVerifiableArtist =
        (artistTokens + splitArtistTokens).any { it.isNotBlank() && it !in ARTIST_STOP_TOKENS }
      if (!hasVerifiableArtist) return null

      val allArtistTokens =
        (artistTokens + splitArtistTokens).filter { it.length >= 2 && it !in ARTIST_STOP_TOKENS }
      val targetDurationMs = normalizeDurationToMs(durationMs)

      var best: AddonTrack? = null
      var bestScore = Int.MIN_VALUE

      for (track in tracks) {
        if (track.id.isBlank() || track.title.isBlank()) continue

        val trackDurationMs = normalizeDurationToMs(track.duration?.toLong())
        if (!passesDurationGate(targetDurationMs, trackDurationMs)) continue

        val rawGotTokens = tokenize(track.title)
        if (rawGotTokens.isEmpty()) continue
        val gotQualifiers = rawGotTokens.filter { it in QUALIFIER_TOKENS }.toSet()
        val gotTokens = tokenize(cleanTitleForSearch(track.title)).ifEmpty { rawGotTokens }
        val gotBase = gotTokens.filterNot { it in QUALIFIER_TOKENS || it in CREDIT_TOKENS }
        if (gotBase.isEmpty()) continue

        val gotArtistTokens = tokenize(track.artist)
        if (!passesQualifierGate(wantQualifiers, gotQualifiers, gotArtistTokens)) continue
        if (
          !passesArtistGate(
            artistTokens = artistTokens,
            splitArtistTokens = splitArtistTokens,
            gotTokens = gotTokens,
            gotArtistTokens = gotArtistTokens,
            gotArtistRaw = track.artist,
          )
        ) {
          continue
        }

        val match1 = evaluateTitleMatch(gotBase, wantBase1, allArtistTokens)
        val match2 =
          if (wantBase2.isNotEmpty()) evaluateTitleMatch(gotBase, wantBase2, allArtistTokens)
          else null
        val bestTitleMatch = listOfNotNull(match1, match2).maxByOrNull { it.score } ?: continue
        if (!bestTitleMatch.passed) continue

        val score =
          computeCandidateScore(
            titleScore = bestTitleMatch.score,
            wantQualifiers = wantQualifiers,
            gotQualifiers = gotQualifiers,
            targetDurationMs = targetDurationMs,
            trackDurationMs = trackDurationMs,
          )
        if (score > bestScore) {
          bestScore = score
          best = track
        }
      }
      return best
    }

    /** Normalizes a duration value (detecting seconds `< 10_000` vs milliseconds) to ms. */
    private fun normalizeDurationToMs(duration: Long?): Long? =
      when {
        duration == null || duration <= 0L -> null
        duration > 10_000L -> duration
        else -> duration * 1000L
      }

    private fun passesDurationGate(targetDurationMs: Long?, trackDurationMs: Long?): Boolean {
      if (targetDurationMs == null || trackDurationMs == null) return true
      return abs(trackDurationMs - targetDurationMs) <= MAX_DURATION_DIFF_MS
    }

    private fun passesQualifierGate(
      wantQualifiers: Set<String>,
      gotQualifiers: Set<String>,
      gotArtistTokens: List<String>,
    ): Boolean {
      if (wantQualifiers.none { it in DISQUALIFYING_QUALIFIERS }) {
        if (gotQualifiers.any { it in DISQUALIFYING_QUALIFIERS }) return false
        if (
          gotArtistTokens.any {
            it in DISQUALIFYING_QUALIFIERS || it in FAKE_OR_COVER_ARTIST_TOKENS
          }
        ) {
          return false
        }
      }
      if (
        wantQualifiers.isNotEmpty() &&
          !wantQualifiers.all { wanted -> gotQualifiers.any { tokensMatch(it, wanted) } }
      ) {
        return false
      }
      return true
    }

    private fun passesArtistGate(
      artistTokens: List<String>,
      splitArtistTokens: List<String>,
      gotTokens: List<String>,
      gotArtistTokens: List<String>,
      gotArtistRaw: String = "",
    ): Boolean {
      val matchesFull =
        artistMatches(artistTokens, gotArtistTokens) ||
          (splitArtistTokens.isNotEmpty() && artistMatches(splitArtistTokens, gotArtistTokens))
      if (matchesFull) return true

      if (gotArtistRaw.isNotBlank()) {
        val segments =
          gotArtistRaw
            .split(COLLAB_ARTIST_SPLIT_REGEX)
            .map { tokenize(it) }
            .filter { it.isNotEmpty() }
        if (
          segments.size > 1 &&
            segments.any { seg ->
              artistMatches(artistTokens, seg) ||
                (splitArtistTokens.isNotEmpty() && artistMatches(splitArtistTokens, seg))
            }
        ) {
          return true
        }
      }

      val matchesInTitle =
        gotArtistTokens.isEmpty() &&
          (artistMatches(artistTokens, gotTokens) ||
            (splitArtistTokens.isNotEmpty() && artistMatches(splitArtistTokens, gotTokens)))
      return matchesInTitle
    }

    private fun computeCandidateScore(
      titleScore: Int,
      wantQualifiers: Set<String>,
      gotQualifiers: Set<String>,
      targetDurationMs: Long?,
      trackDurationMs: Long?,
    ): Int {
      var score = titleScore + 60 // Artist gate already passed
      if (gotQualifiers == wantQualifiers) score += 20

      if (targetDurationMs != null && trackDurationMs != null) {
        val diffMs = abs(trackDurationMs - targetDurationMs)
        score +=
          when {
            diffMs <= 4_000L -> 20
            diffMs <= 8_000L -> 10
            diffMs <= 12_000L -> 5
            else -> 0
          }
      }
      return score
    }
  }
}
