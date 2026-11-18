package com.music.echo.extensions

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.music.innertube.models.Artist
import com.music.innertube.models.SongItem
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.constants.AudioQuality
import echo.music.iad1tya.utils.dataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URLEncoder

@Serializable
data class AddonEndpoint(
    val id: String,
    val name: String,
    val url: String,
    val enabled: Boolean = true
)

@Serializable
data class AddonSearchResponse(
    val tracks: List<AddonTrack> = emptyList()
)

@Serializable
data class AddonTrack(
    val id: String = "",
    val title: String = "",
    val artist: String = "",
    val duration: Int? = null,
    val artworkURL: String? = null,
    val albumArtworkURL: String? = null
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
    val bitrate: Int? = null
)

@Serializable
data class AddonManifest(
    val id: String = "",
    val name: String = "",
    val version: String = ""
)

@Singleton
class ExtensionManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    /**
     * Addon requests run inside the player's blocking resolve path, so a
     * configured-but-unreachable host must fail fast instead of stacking several
     * default 10s timeouts per base and delaying the YouTube fallback.
     */
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
        .callTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
        .fastFallback(true)
        .dns(object : okhttp3.Dns {
            override fun lookup(hostname: String): List<java.net.InetAddress> {
                val system = try {
                    okhttp3.Dns.SYSTEM.lookup(hostname)
                } catch (e: Exception) {
                    emptyList()
                }
                if (hostname.endsWith(".vercel.app", ignoreCase = true)) {
                    val vercelIps = listOfNotNull(
                        runCatching { java.net.InetAddress.getByName("76.76.21.21") }.getOrNull(),
                        runCatching { java.net.InetAddress.getByName("76.76.21.22") }.getOrNull()
                    )
                    return (vercelIps + system).distinct()
                }
                return system.ifEmpty { okhttp3.Dns.SYSTEM.lookup(hostname) }
            }
        })
        .build()

    private val ADDONS_KEY = stringPreferencesKey("extensions_addons_list")
    private val ADDONS_SEEDED_KEY = androidx.datastore.preferences.core.booleanPreferencesKey("extensions_addons_seeded_v1")
    private val json = Json { ignoreUnknownKeys = true }

    fun sanitizeUrl(url: String): String {
        var u = url.trim()
        if (!u.startsWith("http://") && !u.startsWith("https://")) {
            u = "https://$u"
        }
        u = u.removeSuffix("/")
        if (u.endsWith("/manifest.json", ignoreCase = true)) {
            u = u.substringBeforeLast("/manifest.json")
        }
        return u.removeSuffix("/")
    }

    suspend fun getAddons(): List<AddonEndpoint> {
        val storedAddons = try {
            val jsonStr = context.dataStore.data.map { it[ADDONS_KEY] }.first()
            if (jsonStr != null) json.decodeFromString<List<AddonEndpoint>>(jsonStr) else emptyList()
        } catch (e: Exception) {
            emptyList()
        }

        val losslessStored = storedAddons.find {
            it.id == LOSSLESS_BUILTIN_ID || sanitizeUrl(it.url) == sanitizeUrl(LOSSLESS_BUILTIN_URL)
        }
        val saavnStored = storedAddons.find {
            it.id == SAAVN_BUILTIN_ID || sanitizeUrl(it.url) == sanitizeUrl(SAAVN_BUILTIN_URL)
        }

        val lossless = BUILTIN_LOSSLESS.copy(enabled = losslessStored?.enabled ?: true)
        val saavn = BUILTIN_SAAVN.copy(enabled = saavnStored?.enabled ?: true)

        val customAddons = storedAddons.filter {
            it.id != LOSSLESS_BUILTIN_ID && it.id != SAAVN_BUILTIN_ID &&
            sanitizeUrl(it.url) != sanitizeUrl(LOSSLESS_BUILTIN_URL) &&
            sanitizeUrl(it.url) != sanitizeUrl(SAAVN_BUILTIN_URL)
        }.map { it.copy(url = sanitizeUrl(it.url)) }

        val merged = listOf(lossless, saavn) + customAddons
        return merged
    }

    suspend fun hasEnabledAddons(): Boolean = getAddons().any { it.enabled }

    suspend fun fetchAddonName(baseUrl: String): String? = withContext(Dispatchers.IO) {
        try {
            val manifestUrl = "${baseUrl.removeSuffix("/")}/manifest.json"
            val request = Request.Builder().url(manifestUrl).build()
            val response = httpClient.newCall(request).execute()
            response.use { res ->
                val body = res.body?.string()
                if (res.isSuccessful && !body.isNullOrEmpty()) {
                    val manifest = json.decodeFromString<AddonManifest>(body)
                    if (manifest.name.isNotBlank()) return@withContext manifest.name
                }
            }
        } catch (e: Exception) {
            android.util.Log.w("ExtensionManager", "Could not fetch manifest for $baseUrl: ${e.message}")
        }
        null
    }

    suspend fun addAddon(endpoint: AddonEndpoint) {
        val sanitizedUrl = sanitizeUrl(endpoint.url)
        val current = getAddons().toMutableList()
        if (current.any { sanitizeUrl(it.url).equals(sanitizedUrl, ignoreCase = true) }) {
            return
        }
        val resolvedName = if (endpoint.name.isBlank()) {
            fetchAddonName(sanitizedUrl) ?: "Custom Addon"
        } else {
            endpoint.name
        }
        current.add(endpoint.copy(name = resolvedName, url = sanitizedUrl))
        context.dataStore.edit {
            it[ADDONS_KEY] = json.encodeToString(current)
        }
    }
    
    suspend fun toggleAddon(id: String, enabled: Boolean) {
        val current = getAddons().map { if (it.id == id) it.copy(enabled = enabled) else it }
        context.dataStore.edit {
            it[ADDONS_KEY] = json.encodeToString(current)
        }
    }

    suspend fun removeAddon(id: String) {
        if (isBuiltIn(id)) return // Built-in providers cannot be removed
        val current = getAddons().filter { it.id != id }
        context.dataStore.edit {
            it[ADDONS_KEY] = json.encodeToString(current)
        }
    }

    private fun baseUrlFor(addon: AddonEndpoint): String = sanitizeUrl(addon.url)

    private fun encodeQuery(value: String): String =
        URLEncoder.encode(value, "UTF-8")

    /**
     * Robust addon-track parsing. The public track id itself is base64url and
     * contains `_`/`-`, so a naive split("_") breaks. Match by addon id prefix.
     */
    private fun findAddonForFullId(
        fullId: String,
        addons: List<AddonEndpoint>
    ): Pair<AddonEndpoint, String>? {
        if (!fullId.startsWith("addon_")) return null
        val rest = fullId.removePrefix("addon_")
        // Longest addon-id match first so similar prefixes don't collide.
        for (addon in addons.sortedByDescending { it.id.length }) {
            if (rest == addon.id) return addon to ""
            if (rest.startsWith(addon.id + "_")) {
                return addon to rest.removePrefix(addon.id + "_")
            }
        }
        return null
    }

    private fun normalizeForMatch(value: String): String =
        value.lowercase()
            .replace(Regex("[\\p{Punct}]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    /**
     * Strict replacement match. The old code returned the first addon result
     * when nothing matched, so track N+1 played track N audio. Now null means
     * "no usable replacement" and the caller falls back to YouTube.
     *
     * Three gates must pass before a catalogue track can replace the requested
     * one:
     *  - the base titles (title without version qualifiers/credits) must cover
     *    each other, so catalogue variants such as "Portami" vs "Portami via /
     *    Fabrizio Moro" still match;
     *  - any version qualifier the request carries ("remix", "live",
     *    "instrumental", ...) must also appear in the candidate, so the plain
     *    original is never substituted for a requested remix (and vice versa is
     *    still allowed, just scored lower);
     *  - when both sides name an artist, they must share an artist token. Artist
     *    agreement is a gate, not a bonus: this is what stops a same-titled song
     *    by a different artist from being matched.
     *
     * Plain substring containment is deliberately not used: "Yes" is a substring
     * of "Yesterday". A token pair matches only when one is a prefix of the other
     * and the shorter is at least [MIN_TOKEN_MATCH_LEN] characters. Duration only
     * breaks ties among otherwise equivalent candidates.
     */
    private fun selectBestMatch(
        tracks: List<AddonTrack>,
        title: String,
        artist: String,
        durationMs: Long?
    ): AddonTrack? {
        if (tracks.isEmpty()) return null
        val wantTokens = tokenize(title)
        if (wantTokens.isEmpty()) return null
        val wantQualifiers = wantTokens.filter { it in QUALIFIER_TOKENS }.toSet()
        val wantBase = wantTokens.filterNot { it in QUALIFIER_TOKENS || it in CREDIT_TOKENS }
        if (wantBase.isEmpty()) return null
        val artistTokens = tokenize(artist)

        var best: AddonTrack? = null
        var bestScore = Int.MIN_VALUE
        for (track in tracks) {
            if (track.id.isBlank() || track.title.isBlank()) continue
            val gotTokens = tokenize(track.title)
            if (gotTokens.isEmpty()) continue
            val gotQualifiers = gotTokens.filter { it in QUALIFIER_TOKENS }.toSet()
            val gotBase = gotTokens.filterNot { it in QUALIFIER_TOKENS || it in CREDIT_TOKENS }
            if (gotBase.isEmpty()) continue
            if (!coversAllTokens(gotBase, wantBase)) continue
            // A qualifier the user asked for must exist in the candidate: a remix
            // request must not be silently served the plain original.
            if (!wantQualifiers.all { wanted -> gotQualifiers.any { tokensMatch(it, wanted) } }) {
                continue
            }
            val artistMatched = artistMatches(artistTokens, tokenize(track.artist))
            // Never substitute a different artist when both sides name one.
            if (artistTokens.isNotEmpty() && !artistMatched) continue

            // Exact base agreement is the strongest signal; partial coverage is
            // tolerated for catalogue variants but ranks below it.
            var score =
                if (gotBase == wantBase) 100
                else (gotBase.count { got -> wantBase.any { tokensMatch(got, it) } }
                    .toFloat() / maxOf(gotBase.size, wantBase.size) * 60).toInt()
            if (artistMatched) score += 60
            if (gotQualifiers == wantQualifiers) score += 20
            else if (wantQualifiers.isEmpty()) score -= gotQualifiers.size * 5
            if (durationMs != null && durationMs > 0 && track.duration != null && track.duration > 0) {
                val diffMs = kotlin.math.abs(track.duration * 1000L - durationMs)
                if (diffMs <= 8_000L) score += 10 else if (diffMs <= 20_000L) score += 3
            }
            if (score > bestScore) {
                bestScore = score
                best = track
            }
        }
        return best
    }

    /** Normalizes then splits a value into matchable word tokens. */
    private fun tokenize(value: String): List<String> =
        normalizeForMatch(value).split(" ").filter { it.isNotBlank() }

    /**
     * True when the requested artist and the catalogue artist share at least one
     * significant token exactly. Generic function/credit markers ("the", "and",
     * "feat", ...) are ignored, otherwise "The Fray" and "The Band" would both
     * match on "the" and a same-titled song by another artist would pass. The
     * remaining tokens keep a 2-character minimum so meaningful short names such
     * as "dj", "mc", "lil" and "los" still match.
     */
    private fun artistMatches(want: List<String>, got: List<String>): Boolean {
        val wantSig = want.filter { it.length >= 2 && it !in ARTIST_STOP_TOKENS }
        val gotSig = got.filter { it.length >= 2 && it !in ARTIST_STOP_TOKENS }
        if (wantSig.isEmpty() || gotSig.isEmpty()) return false
        return wantSig.any { it in gotSig }
    }

    /**
     * True when every token of the shorter list is matched by a token of the
     * longer one. Extra words on the longer side are tolerated so catalogue
     * decorations ("Portami via /") do not prevent a match, but a token of the
     * shorter side with no counterpart does.
     */
    private fun coversAllTokens(shorter: List<String>, longer: List<String>): Boolean {
        if (shorter.isEmpty() || longer.isEmpty()) return false
        val (fewer, more) = if (shorter.size <= longer.size) shorter to longer else longer to shorter
        return fewer.all { token -> more.any { tokensMatch(token, it) } }
    }

    /**
     * Token match: equality, or a short inflection-style prefix ("love" vs
     * "lover", "run" vs "running"). A prefix must be at least
     * [MIN_TOKEN_MATCH_LEN] characters *and* the longer token may exceed it by at
     * most [MAX_PREFIX_SUFFIX_LEN] characters. The length minimum alone was not
     * enough: a three-character prefix like "yes" still matched "yesterday", so
     * the suffix bound is what actually rejects unrelated words.
     */
    private fun tokensMatch(a: String, b: String): Boolean {
        if (a == b) return true
        val shorter = if (a.length <= b.length) a else b
        val longer = if (a.length <= b.length) b else a
        if (shorter.length < MIN_TOKEN_MATCH_LEN) return false
        return longer.startsWith(shorter) &&
          longer.length - shorter.length <= MAX_PREFIX_SUFFIX_LEN
    }

    fun isResultRelevant(track: AddonTrack, queryTokens: List<String>): Boolean {
        if (track.title.isBlank() || queryTokens.isEmpty()) return false
        val titleTokens = tokenize(track.title)
        val artistTokens = tokenize(track.artist)
        val allTrackTokens = titleTokens + artistTokens

        val matchingTokens = queryTokens.count { q ->
            allTrackTokens.any { t -> tokensMatch(q, t) }
        }

        return if (queryTokens.size <= 2) {
            matchingTokens >= 1
        } else {
            matchingTokens >= 2
        }
    }

    suspend fun search(query: String): List<SongItem> = withContext(Dispatchers.IO) {
        val queryTokens = tokenize(query)
        if (queryTokens.isEmpty()) return@withContext emptyList()
        val allAddons = getAddons().filter { it.enabled }
        val results = mutableListOf<SongItem>()

        // 1. Lossless built-in searched first (absolute priority)
        val lossless = allAddons.find {
            it.id == LOSSLESS_BUILTIN_ID || sanitizeUrl(it.url) == sanitizeUrl(LOSSLESS_BUILTIN_URL)
        }
        if (lossless != null) {
            runCatching {
                val baseUrl = baseUrlFor(lossless)
                val searchUrl = "${baseUrl.removeSuffix("/")}/search?q=${encodeQuery(query)}"
                val request = Request.Builder()
                    .url(searchUrl)
                    .header("User-Agent", "Echo/1.4.6 (Android)")
                    .build()
                val response = httpClient.newCall(request).execute()
                val body = response.body?.string()
                if (response.isSuccessful && !body.isNullOrEmpty()) {
                    val addonResponse: AddonSearchResponse = json.decodeFromString(body)
                    val relevantTracks = addonResponse.tracks.filter { isResultRelevant(it, queryTokens) }
                    results.addAll(relevantTracks.map {
                        SongItem(
                            id = "addon_${lossless.id}_${it.id}",
                            title = it.title,
                            artists = listOf(Artist(name = it.artist, id = null)),
                            thumbnail = it.artworkURL ?: it.albumArtworkURL ?: "",
                            duration = it.duration
                        )
                    })
                }
            }
        }

        // 2. Secondary fallback addons searched next
        val fallbackAddons = allAddons.filter {
            it.id != LOSSLESS_BUILTIN_ID && sanitizeUrl(it.url) != sanitizeUrl(LOSSLESS_BUILTIN_URL)
        }
        for (addon in fallbackAddons) {
            runCatching {
                val baseUrl = baseUrlFor(addon)
                val searchUrl = "${baseUrl.removeSuffix("/")}/search?q=${encodeQuery(query)}"
                val request = Request.Builder()
                    .url(searchUrl)
                    .header("User-Agent", "Echo/1.4.6 (Android)")
                    .build()
                val response = httpClient.newCall(request).execute()
                val body = response.body?.string()
                if (response.isSuccessful && !body.isNullOrEmpty()) {
                    val addonResponse: AddonSearchResponse = json.decodeFromString(body)
                    val relevantTracks = addonResponse.tracks.filter { isResultRelevant(it, queryTokens) }
                    results.addAll(relevantTracks.map {
                        SongItem(
                            id = "addon_${addon.id}_${it.id}",
                            title = it.title,
                            artists = listOf(Artist(name = it.artist, id = null)),
                            thumbnail = it.artworkURL ?: it.albumArtworkURL ?: "",
                            duration = it.duration
                        )
                    })
                }
            }
        }

        results.distinctBy { it.id }
    }

    suspend fun getStreamUrl(fullId: String): String? = withContext(Dispatchers.IO) {
        // fullId format: addon_{addonId}_{trackId}; trackId itself may contain "_".
        val addons = getAddons().filter { it.enabled }
        val (addon, trackId) = findAddonForFullId(fullId, addons) ?: return@withContext null
        if (trackId.isBlank()) return@withContext null
        
        try {
            val baseUrl = baseUrlFor(addon)
            val streamUrlReq = "${baseUrl.removeSuffix("/")}/stream/${Uri.encode(trackId)}?quality=LOSSLESS"
            val request = Request.Builder()
                .url(streamUrlReq)
                .header("User-Agent", "Echo/1.4.6 (Android)")
                .build()
            val response = httpClient.newCall(request).execute()
            val body = response.body?.string()
            
            if (response.isSuccessful && !body.isNullOrEmpty()) {
                val streamRes: AddonStreamResponse = json.decodeFromString(body)
                return@withContext streamRes.url
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        null
    }

    private fun cleanTitleForSearch(title: String): String {
        return title
            .replace(Regex("(?i)\\s*\\((feat\\.|ft\\.|featuring)\\s+[^)]+\\)"), "")
            .replace(Regex("(?i)\\s*\\[(feat\\.|ft\\.|featuring)\\s+[^]]+\\]"), "")
            .replace(Regex("(?i)\\s*-\\s*(official\\s+video|official\\s+audio|audio|video|lyric\\s+video)", RegexOption.IGNORE_CASE), "")
            .replace(Regex("(?i)\\s*\\((official\\s+video|official\\s+audio|audio|video|lyrics?)\\)", RegexOption.IGNORE_CASE), "")
            .replace(Regex("(?i)\\s*\\[(official\\s+video|official\\s+audio|audio|video|lyrics?)\\]", RegexOption.IGNORE_CASE), "")
            .trim()
    }

    private fun buildStreamUrl(
        addon: AddonEndpoint,
        baseUrl: String,
        trackId: String,
        quality: AudioQuality
    ): String {
        val cleanBase = baseUrl.removeSuffix("/")
        val encodedId = Uri.encode(trackId)
        // Saavn does not accept query parameters on /stream/{id}
        if (addon.id == SAAVN_BUILTIN_ID || cleanBase.contains("workers.dev")) {
            return "$cleanBase/stream/$encodedId"
        }
        val qualityParam = when (quality) {
            AudioQuality.LOSSLESS, AudioQuality.AUTO -> "LOSSLESS"
            AudioQuality.HIGH -> "HIGH"
            AudioQuality.LOW -> "LOW"
            AudioQuality.MEDIUM, AudioQuality.OPUS -> "HIGH"
        }
        return "$cleanBase/stream/$encodedId?quality=$qualityParam"
    }

    private fun fetchStreamForTrack(
        addon: AddonEndpoint,
        trackId: String,
        quality: AudioQuality = AudioQuality.LOSSLESS
    ): AddonStreamResponse? {
        val baseUrl = baseUrlFor(addon)
        val streamUrlReq = buildStreamUrl(addon, baseUrl, trackId, quality)
        val streamReq = Request.Builder()
            .url(streamUrlReq)
            .header("User-Agent", "Echo/1.4.6 (Android)")
            .build()
        val streamRes = httpClient.newCall(streamReq).execute()
        val streamBody = streamRes.body?.string()
        if (streamRes.isSuccessful && !streamBody.isNullOrEmpty()) {
            return json.decodeFromString<AddonStreamResponse>(streamBody)
        }
        return null
    }

    private fun searchAndFetchStream(
        addon: AddonEndpoint,
        candidateQueries: List<String>,
        title: String,
        artist: String,
        duration: Long?,
        quality: AudioQuality = AudioQuality.LOSSLESS
    ): AddonStreamResponse? {
        val baseUrl = baseUrlFor(addon)
        val searchBases = buildList {
            add(baseUrl)
            val hostRoot = stripSourcePrefix(baseUrl)
            if (hostRoot != null) {
                BASE_ALTERNATIVES.forEach { alternative ->
                    val candidate = hostRoot + alternative
                    if (candidate != baseUrl && candidate !in this) add(candidate)
                }
            }
        }
        for (searchBase in searchBases) {
            var match: AddonTrack? = null
            for (query in candidateQueries) {
                val searchUrl = "${searchBase.removeSuffix("/")}/search?q=${encodeQuery(query)}"
                val searchReq = Request.Builder()
                    .url(searchUrl)
                    .header("User-Agent", "Echo/1.4.6 (Android)")
                    .build()
                val searchResponse = try {
                    httpClient.newCall(searchReq).execute()
                } catch (e: Exception) {
                    if (isHostUnreachable(e)) break
                    continue
                }

                val currentMatch = try {
                    searchResponse.use { response ->
                        val body = response.body?.string()
                        if (!response.isSuccessful || body.isNullOrEmpty()) {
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
                } catch (e: Exception) {
                    null
                }

                if (currentMatch != null) {
                    match = currentMatch
                    break
                }
            }

            if (match == null) continue

            val streamUrlReq = buildStreamUrl(addon, searchBase, match.id, quality)
            val streamReq = Request.Builder()
                .url(streamUrlReq)
                .header("User-Agent", "Echo/1.4.6 (Android)")
                .build()
            val streamResponse = try {
                httpClient.newCall(streamReq).execute()
            } catch (e: Exception) {
                if (isHostUnreachable(e)) break
                continue
            }

            val streamData = try {
                streamResponse.use { streamRes ->
                    val streamBody = streamRes.body?.string()
                    if (streamRes.isSuccessful && !streamBody.isNullOrEmpty()) {
                        json.decodeFromString<AddonStreamResponse>(streamBody)
                    } else null
                }
            } catch (e: Exception) {
                null
            }

            if (streamData != null && streamData.url.isNotBlank()) {
                return streamData
            }
        }
        return null
    }

    /**
     * Resolves a playable addon stream for the track identified by [videoId] when
     * it is an addon id, otherwise searches Lossless as absolute priority, followed
     * sequentially by fallback providers. Respects the requested [quality] to ensure
     * Low, Medium, High, and Lossless exhibit appropriate behavior without fake conversions.
     */
    suspend fun resolveStream(
        title: String?,
        artist: String?,
        duration: Long?,
        videoId: String,
        quality: AudioQuality = AudioQuality.LOSSLESS
    ): AddonStreamResponse? = withContext(Dispatchers.IO) {
        if (videoId.startsWith("addon_")) {
            val addons = getAddons().filter { it.enabled }
            val (targetAddon, trackId) = findAddonForFullId(videoId, addons)
                ?: return@withContext null
            if (trackId.isBlank()) return@withContext null
            val directStream = runCatching { fetchStreamForTrack(targetAddon, trackId, quality) }.getOrNull()
            return@withContext if (directStream != null && isStreamMatchingQuality(directStream, quality)) {
                directStream
            } else if (quality == AudioQuality.LOSSLESS) {
                directStream
            } else null
        }
        if (title == null || artist == null) return@withContext null
        val allAddons = getAddons().filter { it.enabled }
        if (allAddons.isEmpty()) return@withContext null

        // For LOW and MEDIUM, standard extensions (Lossless FLAC and Saavn 320k) do not offer ~64k or ~160k renditions.
        // If no custom addon offers genuine low/medium lossy audio, return null to fall back to YouTube Music.
        if (quality == AudioQuality.LOW || quality == AudioQuality.MEDIUM || quality == AudioQuality.OPUS) {
            for (addon in allAddons) {
                if (addon.id == LOSSLESS_BUILTIN_ID || addon.id == SAAVN_BUILTIN_ID) continue
                val stream = runCatching {
                    searchAndFetchStream(addon, listOf("$title $artist"), title, artist, duration, quality)
                }.getOrNull()
                if (stream != null && isStreamMatchingQuality(stream, quality)) {
                    return@withContext stream
                }
            }
            return@withContext null
        }

        val cleanTitle = cleanTitleForSearch(title)
        val primaryArtist = artist.split(",", "&", "•", ";", "/").firstOrNull()?.trim() ?: artist
        val candidateQueries = buildList {
            val q1 = "$cleanTitle $primaryArtist".trim()
            add(q1)
            val q2 = "$title $artist".trim()
            if (q2 != q1) add(q2)
        }

        // ========================================================
        // 1. QUALITY = LOSSLESS: ABSOLUTE PRIORITY BUILT-IN LOSSLESS (FLAC)
        // ========================================================
        if (quality == AudioQuality.LOSSLESS || quality == AudioQuality.AUTO) {
            val lossless = allAddons.find {
                it.id == LOSSLESS_BUILTIN_ID || sanitizeUrl(it.url) == sanitizeUrl(LOSSLESS_BUILTIN_URL)
            }
            if (lossless != null) {
                val losslessStream = runCatching {
                    searchAndFetchStream(lossless, candidateQueries, title, artist, duration, quality)
                }.getOrNull()

                if (losslessStream != null && losslessStream.url.isNotBlank()) {
                    android.util.Log.i("ExtensionManager", "Resolved FLAC stream via Built-in Lossless: ${losslessStream.format}")
                    return@withContext losslessStream
                }
                android.util.Log.w("ExtensionManager", "Built-in Lossless yielded no stream, falling back to secondary providers...")
            }

            // Fallback to secondary providers (e.g. Saavn 320k)
            val fallbackAddons = allAddons.filter {
                it.id != LOSSLESS_BUILTIN_ID && sanitizeUrl(it.url) != sanitizeUrl(LOSSLESS_BUILTIN_URL)
            }
            for (addon in fallbackAddons) {
                val fallbackStream = runCatching {
                    searchAndFetchStream(addon, candidateQueries, title, artist, duration, quality)
                }.getOrNull()

                if (fallbackStream != null && fallbackStream.url.isNotBlank()) {
                    android.util.Log.i("ExtensionManager", "Resolved stream via fallback provider: ${addon.name}")
                    return@withContext fallbackStream
                }
            }
            return@withContext null
        }

        // ========================================================
        // 2. QUALITY = HIGH: PRIORITIZE 320 KBPS (MP3 320 / AAC 320)
        // ========================================================
        if (quality == AudioQuality.HIGH) {
            // First check Saavn (genuine 320 kbps AAC)
            val saavn = allAddons.find {
                it.id == SAAVN_BUILTIN_ID || sanitizeUrl(it.url) == sanitizeUrl(SAAVN_BUILTIN_URL)
            }
            if (saavn != null) {
                val saavnStream = runCatching {
                    searchAndFetchStream(saavn, candidateQueries, title, artist, duration, quality)
                }.getOrNull()
                if (saavnStream != null && saavnStream.url.isNotBlank() && isStreamMatchingQuality(saavnStream, AudioQuality.HIGH)) {
                    android.util.Log.i("ExtensionManager", "Resolved High 320kbps stream via Saavn: ${saavnStream.quality}")
                    return@withContext saavnStream
                }
            }

            // Next check Lossless provider with HIGH quality request
            val lossless = allAddons.find {
                it.id == LOSSLESS_BUILTIN_ID || sanitizeUrl(it.url) == sanitizeUrl(LOSSLESS_BUILTIN_URL)
            }
            if (lossless != null) {
                val losslessStream = runCatching {
                    searchAndFetchStream(lossless, candidateQueries, title, artist, duration, quality)
                }.getOrNull()
                if (losslessStream != null && losslessStream.url.isNotBlank() && isStreamMatchingQuality(losslessStream, AudioQuality.HIGH)) {
                    android.util.Log.i("ExtensionManager", "Resolved High stream via Lossless provider: ${losslessStream.format}")
                    return@withContext losslessStream
                }
            }

            // Check remaining fallback providers for High (non-FLAC) stream
            val otherAddons = allAddons.filter {
                it.id != LOSSLESS_BUILTIN_ID && it.id != SAAVN_BUILTIN_ID &&
                sanitizeUrl(it.url) != sanitizeUrl(LOSSLESS_BUILTIN_URL) &&
                sanitizeUrl(it.url) != sanitizeUrl(SAAVN_BUILTIN_URL)
            }
            for (addon in otherAddons) {
                val stream = runCatching {
                    searchAndFetchStream(addon, candidateQueries, title, artist, duration, quality)
                }.getOrNull()
                if (stream != null && stream.url.isNotBlank() && isStreamMatchingQuality(stream, AudioQuality.HIGH)) {
                    return@withContext stream
                }
            }

            // If no 320kbps stream exists, return null so YouTube Music provides high bitrate audio (160-256k)
            return@withContext null
        }

        null
    }

    /**
     * True when [e], thrown by `Call.execute()`, means the host itself could not be
     * reached (DNS, refused, no route, connect timeout). Only these apply to every
     * base on the same host; read timeouts, TLS and protocol errors come from a
     * reachable server and may not affect the other prefixes.
     */
    private fun isHostUnreachable(e: Exception): Boolean = when (e) {
        is java.net.UnknownHostException,
        is java.net.ConnectException,
        is java.net.NoRouteToHostException -> true
        // OkHttp reports a connect timeout as SocketTimeoutException("connect timed out"),
        // the same type as a read timeout, so tell them apart by message.
        is java.net.SocketTimeoutException -> e.message?.contains("connect", ignoreCase = true) == true
        else -> false
    }

    /**
     * Removes a trailing BitChord source prefix ("/a", "/b", "/c") from a base URL.
     *
     * Only the last path segment is considered: a plain substring search would
     * also match inside the scheme ("https://host" contains "/a" in "//a…"), which
     * truncated the URL to "https:/" and produced unusable candidates.
     */
    private fun stripSourcePrefix(baseUrl: String): String? {
        val trimmed = baseUrl.removeSuffix("/")
        val lastSlash = trimmed.lastIndexOf('/')
        if (lastSlash < 0) return null
        val schemeEnd = trimmed.indexOf("://")
        // Do not treat the scheme separator as a path segment boundary.
        if (schemeEnd >= 0 && lastSlash <= schemeEnd + 2) return null
        val lastSegment = trimmed.substring(lastSlash + 1)
        return if (SOURCE_PREFIXES.contains(lastSegment)) {
            trimmed.substring(0, lastSlash)
        } else {
            null
        }
    }

    companion object {
        const val LOSSLESS_BUILTIN_ID = "builtin-lossless"
        const val LOSSLESS_BUILTIN_NAME = "Lossless"
        const val LOSSLESS_BUILTIN_URL = "https://lossless-extension-one-sigma.vercel.app"

        const val SAAVN_BUILTIN_ID = "builtin-saavn"
        const val SAAVN_BUILTIN_NAME = "Aura"
        const val SAAVN_BUILTIN_URL = "https://saavn-extension.yahya-daputra.workers.dev"

        val BUILTIN_LOSSLESS = AddonEndpoint(
            id = LOSSLESS_BUILTIN_ID,
            name = LOSSLESS_BUILTIN_NAME,
            url = LOSSLESS_BUILTIN_URL,
            enabled = true
        )

        val BUILTIN_SAAVN = AddonEndpoint(
            id = SAAVN_BUILTIN_ID,
            name = SAAVN_BUILTIN_NAME,
            url = SAAVN_BUILTIN_URL,
            enabled = true
        )

        // Lossless is index 0 (absolute priority)
        val DEFAULT_ADDONS = listOf(BUILTIN_LOSSLESS, BUILTIN_SAAVN)

        fun isBuiltIn(id: String): Boolean =
            id == LOSSLESS_BUILTIN_ID || id == SAAVN_BUILTIN_ID || id == "builtin-lossless" || id == "builtin-saavn"

        fun isStreamMatchingQuality(stream: AddonStreamResponse, quality: AudioQuality): Boolean {
            val isFlac = stream.format.contains("flac", ignoreCase = true) ||
                         (stream.codec?.contains("flac", ignoreCase = true) == true) ||
                         stream.url.contains(".flac", ignoreCase = true) ||
                         stream.quality.equals("LOSSLESS", ignoreCase = true) ||
                         (stream.audioQuality?.equals("AUDIO_QUALITY_LOSSLESS", ignoreCase = true) == true)

            val is320k = stream.quality.contains("320") ||
                         (stream.streamQuality?.contains("320") == true) ||
                         stream.format.contains("m4a", ignoreCase = true) ||
                         stream.format.contains("mp3", ignoreCase = true) ||
                         (stream.codec?.contains("aac", ignoreCase = true) == true)

            return when (quality) {
                AudioQuality.LOSSLESS, AudioQuality.AUTO -> true
                AudioQuality.HIGH -> !isFlac // High prioritizes 320k/high lossy, NOT FLAC
                AudioQuality.MEDIUM, AudioQuality.OPUS -> !isFlac && !is320k
                AudioQuality.LOW -> !isFlac && !is320k
            }
        }

        /** Isolated BitChord source prefixes tried when the configured one fails. */
        val BASE_ALTERNATIVES = listOf("", "/c", "/a")
        val SOURCE_PREFIXES = setOf("a", "b", "c")
        /** Shortest token pair accepted as a title match, so "yes" != "yesterday". */
        const val MIN_TOKEN_MATCH_LEN = 3

        /**
         * Longest suffix a longer token may have over a shorter prefix token for
         * the pair to still count as the same word ("love"/"lover" = 1,
         * "run"/"running" = 4). Bounds "yes" vs "yesterday" (6) out.
         */
        const val MAX_PREFIX_SUFFIX_LEN = 4

        /**
         * Tokens that describe a specific rendition of a song. Unless the user
         * requested the same qualifier, a candidate carrying it is not the same
         * audio, so the request must not be satisfied by a different version.
         */
        val QUALIFIER_TOKENS = setOf(
            "remix", "rmx", "remaster", "remastered", "live", "instrumental",
            "acoustic", "extended", "radio", "edit", "demo", "deluxe", "version",
            "sped", "slowed", "reverb", "cover", "karaoke", "mix", "unplugged",
        )

        /** Credit markers that decorate a title without changing the song. */
        val CREDIT_TOKENS = setOf("feat", "ft", "featuring", "prod")

        /**
         * Tokens that are too generic to prove two artists are the same. Excluded
         * from the artist gate so "The Fray" cannot match "The Band" on "the".
         */
        val ARTIST_STOP_TOKENS =
            setOf("the", "and", "of", "with", "feat", "ft", "featuring", "prod", "vs")
    }
}
