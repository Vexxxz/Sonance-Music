package vex.sonance.app.utils.cipher

import android.content.Context
import android.util.Base64
import java.io.File
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import vex.sonance.innertube.YouTube

/**
 * Owns the player-config table at runtime: bundled asset as the offline default, overlaid by the
 * validated remote registry so rotated players recover without an app update.
 *
 * Read path is lock-free: lookups hit an immutable map behind a `@Volatile` reference.
 */
object PlayerConfigStore {
  private const val TAG = "Sonance_CipherConfig"
  private const val ASSET_NAME = "player_configs.json"

  private val REMOTE_URL by lazy {
    val encoded =
      "aHR0cHM6Ly9yYXcuZ2l0aHVidXNlcmNvbnRlbnQuY29tL01ldHJvbGlzdEdyb3VwL2ZhcmFkYXkvbWFzdGVyL3JlZ2lzdHJ5L3BsYXllcl9jb25maWdzLmpzb24="
    String(Base64.decode(encoded, Base64.DEFAULT), StandardCharsets.UTF_8)
  }

  private const val REFRESH_TTL_MS = 6 * 60 * 60 * 1000L
  private const val FORCE_REFRESH_COOLDOWN_MS = 5 * 60 * 1000L

  // Prefixes must not start with "player_" so PlayerJsFetcher cache purges leave config caches
  // intact.
  private const val CACHE_FILE = "configs_faraday.json"
  private const val META_FILE = "configs_faraday.meta"

  @Volatile private var appContext: Context? = null

  @Volatile
  private var bundledConfigs: Map<String, FunctionNameExtractor.HardcodedPlayerConfig> = emptyMap()

  @Volatile
  private var mergedConfigs: Map<String, FunctionNameExtractor.HardcodedPlayerConfig> = emptyMap()

  @Volatile
  var configEpoch: Int = 0
    private set

  @Volatile private var lastForcedAttemptMs = 0L
  @Volatile private var lastRejectionAttemptMs = 0L
  @Volatile private var lastAttemptReachedServer = false

  internal fun withinWindow(now: Long, stampMs: Long, windowMs: Long) =
    (now - stampMs) in 0 until windowMs

  internal fun forcedCooldownActive(now: Long) =
    withinWindow(now, lastForcedAttemptMs, FORCE_REFRESH_COOLDOWN_MS)

  internal fun rejectionCooldownActive(now: Long) =
    withinWindow(now, lastRejectionAttemptMs, FORCE_REFRESH_COOLDOWN_MS)

  internal fun armForcedCooldownForTest(ms: Long) {
    lastForcedAttemptMs = ms
  }

  internal fun armRejectionCooldownForTest(ms: Long) {
    lastRejectionAttemptMs = ms
  }

  private val refreshMutex = Mutex()
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val httpClient: OkHttpClient by lazy {
    OkHttpClient.Builder().apply { YouTube.proxy?.let { proxy(it) } }.build()
  }

  /** Synchronously loads the bundled config asset and applies any cached remote overlay. */
  fun initialize(context: Context) {
    appContext = context.applicationContext

    bundledConfigs = parseSource("bundled asset") { loadBundledJson(context) } ?: emptyMap()
    if (bundledConfigs.isEmpty()) {
      Timber.tag(TAG).e("Bundled $ASSET_NAME missing or invalid — config table starts empty")
    } else {
      Timber.tag(TAG).d("Loaded bundled configs (${bundledConfigs.size} hashes)")
    }

    applyCachedOverlay()
  }

  /**
   * Overlays the last-good cached remote copy onto the bundled table. On any failure to load it,
   * both the cache body and metadata file are deleted together so a stale ETag cannot lock the app
   * onto bundled-only configs.
   */
  internal fun applyCachedOverlay() {
    val cached =
      parseSource("cached remote copy") { cacheFile()?.takeIf { it.exists() }?.readText() }
    mergedConfigs =
      if (cached != null) {
        Timber.tag(TAG).d("Overlaying cached remote configs (${cached.size} hashes)")
        PlayerConfigParser.merge(bundledConfigs, cached)
      } else {
        cacheFile()?.delete()
        metaFile()?.delete()
        bundledConfigs
      }
  }

  /** Non-blocking TTL-gated refresh, kicked once from [CipherDeobfuscator.initialize]. */
  fun scheduleStartupRefresh() {
    scope.launch {
      try {
        refreshIfStale()
      } catch (e: Exception) {
        Timber.tag(TAG).w(e, "Startup config refresh failed: ${e.message}")
      }
    }
  }

  fun get(hash: String): FunctionNameExtractor.HardcodedPlayerConfig? {
    val configs = mergedConfigs
    if (configs.isEmpty()) {
      Timber.tag(TAG).w("Config table is empty (initialize not called or bundled asset broken)")
    }
    return configs[hash]
  }

  fun knownHashes(): Set<String> = mergedConfigs.keys

  internal fun setTableForTest(configs: Map<String, FunctionNameExtractor.HardcodedPlayerConfig>) {
    mergedConfigs = configs
  }

  /** Single-flight refresh triggered when a player hash misses the current config table. */
  suspend fun forceRefresh(missingHash: String): Boolean =
    withContext(Dispatchers.IO) {
      refreshMutex.withLock {
        if (mergedConfigs.containsKey(missingHash)) {
          Timber.tag(TAG).d("forceRefresh: $missingHash arrived via concurrent refresh")
          return@withLock true
        }

        val now = System.currentTimeMillis()
        if (forcedCooldownActive(now)) {
          Timber.tag(TAG).d("forceRefresh skipped (cooldown)")
          return@withLock false
        }
        lastForcedAttemptMs = now
        fetchAndApplyResetting { lastForcedAttemptMs = 0L }
        mergedConfigs.containsKey(missingHash)
      }
    }

  /** Single-flight refresh triggered when a deciphered URL is rejected by the CDN. */
  suspend fun refreshAfterStreamRejection(): Boolean =
    withContext(Dispatchers.IO) {
      refreshMutex.withLock {
        val now = System.currentTimeMillis()
        if (rejectionCooldownActive(now)) {
          Timber.tag(TAG).d("refreshAfterStreamRejection skipped (cooldown)")
          return@withLock false
        }
        lastRejectionAttemptMs = now
        fetchAndApplyResetting { lastRejectionAttemptMs = 0L }
      }
    }

  private fun fetchAndApplyResetting(resetCooldown: () -> Unit): Boolean {
    val changed = fetchAndApply()
    if (!lastAttemptReachedServer) resetCooldown()
    return changed
  }

  private suspend fun refreshIfStale() {
    val lastFetchMs = readMeta()?.second ?: 0L
    if (withinWindow(System.currentTimeMillis(), lastFetchMs, REFRESH_TTL_MS)) {
      Timber.tag(TAG)
        .d("Remote configs fresh (fetched ${System.currentTimeMillis() - lastFetchMs} ms ago)")
      return
    }
    withContext(Dispatchers.IO) { refreshMutex.withLock { fetchAndApply() } }
  }

  private fun fetchAndApply(): Boolean {
    lastAttemptReachedServer = false
    try {
      val etag = readMeta()?.first
      val request =
        Request.Builder()
          .url(REMOTE_URL)
          .header("User-Agent", "Mozilla/5.0")
          .apply { if (!etag.isNullOrEmpty()) header("If-None-Match", etag) }
          .build()

      httpClient.newCall(request).execute().use { response ->
        lastAttemptReachedServer = true
        if (response.code == 304) {
          Timber.tag(TAG).d("Remote configs unchanged (304)")
          writeMeta(etag.orEmpty(), System.currentTimeMillis())
          return false
        }
        if (!response.isSuccessful) {
          Timber.tag(TAG).w("Remote config fetch HTTP ${response.code} — keeping previous configs")
          return false
        }

        val body = response.body?.string()
        if (body.isNullOrEmpty()) {
          Timber.tag(TAG).w("Remote config fetch returned empty body — keeping previous configs")
          return false
        }

        val remote = extractValidConfigs("Remote configs", body) ?: return false
        return applyRemote(remote, body, response.header("ETag").orEmpty())
      }
    } catch (e: Exception) {
      Timber.tag(TAG).w(e, "Remote config fetch failed: ${e.message} — keeping previous configs")
      return false
    }
  }

  private fun extractValidConfigs(
    label: String,
    jsonText: String,
  ): Map<String, FunctionNameExtractor.HardcodedPlayerConfig>? =
    when (val result = PlayerConfigParser.parse(jsonText)) {
      is PlayerConfigParser.ParseResult.Failure -> {
        Timber.tag(TAG).w("Rejected $label: ${result.reason}")
        null
      }
      is PlayerConfigParser.ParseResult.Success -> {
        if (result.skippedEntries.isNotEmpty()) {
          Timber.tag(TAG).w("$label: skipped invalid entries ${result.skippedEntries}")
        }
        result.configs
      }
    }

  internal fun applyRemote(
    remote: Map<String, FunctionNameExtractor.HardcodedPlayerConfig>,
    body: String,
    etag: String,
  ): Boolean {
    val merged = PlayerConfigParser.merge(bundledConfigs, remote)
    val changed = merged != mergedConfigs
    mergedConfigs = merged
    if (changed) configEpoch++
    Timber.tag(TAG)
      .d(
        "Remote configs applied (${remote.size} hashes, merged=${merged.size}, changed=$changed, epoch=$configEpoch)"
      )

    try {
      cacheFile()?.let { writeAtomic(it, body) }
      writeMeta(etag, System.currentTimeMillis())
    } catch (e: Exception) {
      Timber.tag(TAG).w(e, "Could not persist remote configs (kept in memory): ${e.message}")
    }
    return changed
  }

  private fun parseSource(
    label: String,
    read: () -> String?,
  ): Map<String, FunctionNameExtractor.HardcodedPlayerConfig>? {
    val text =
      try {
        read() ?: return null
      } catch (e: Exception) {
        Timber.tag(TAG).w(e, "Could not read $label: ${e.message}")
        return null
      }
    return extractValidConfigs(label, text)
  }

  private fun loadBundledJson(context: Context): String? =
    context.assets.open(ASSET_NAME).bufferedReader().use { it.readText() }

  internal var cacheDirForTest: File? = null

  private fun cacheDir(): File? {
    cacheDirForTest?.let {
      return it.apply { if (!exists()) mkdirs() }
    }
    val context = appContext ?: return null
    return File(context.filesDir, "cipher_cache").apply { if (!exists()) mkdirs() }
  }

  private fun cacheFile(): File? = cacheDir()?.let { File(it, CACHE_FILE) }

  private fun metaFile(): File? = cacheDir()?.let { File(it, META_FILE) }

  private fun readMeta(): Pair<String, Long>? =
    try {
      val file = metaFile()?.takeIf { it.exists() } ?: return null
      val lines = file.readText().split("\n")
      if (lines.size < 2) return null
      val lastFetchMs = lines[1].toLongOrNull() ?: return null
      lines[0] to lastFetchMs
    } catch (_: Exception) {
      null
    }

  private fun writeMeta(etag: String, lastFetchMs: Long) {
    try {
      metaFile()?.let { writeAtomic(it, "$etag\n$lastFetchMs") }
    } catch (e: Exception) {
      Timber.tag(TAG).w(e, "Could not write config meta: ${e.message}")
    }
  }

  internal fun writeAtomic(file: File, content: String) {
    val tmp = File(file.parentFile, "${file.name}.tmp")
    tmp.writeText(content)
    if (!tmp.renameTo(file)) {
      file.delete()
      if (!tmp.renameTo(file)) {
        file.writeText(content)
        tmp.delete()
      }
    }
  }
}
