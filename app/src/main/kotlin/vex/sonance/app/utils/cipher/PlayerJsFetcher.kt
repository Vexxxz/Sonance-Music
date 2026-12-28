package vex.sonance.app.utils.cipher

import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import vex.sonance.innertube.YouTube

/**
 * Fetches and caches YouTube's `player.js` for signature deobfuscation and `n`-transform execution.
 */
object PlayerJsFetcher {
  private const val TAG = "Sonance_CipherFetcher"
  private const val IFRAME_API_URL = "https://www.youtube.com/iframe_api"
  private const val PLAYER_JS_URL_TEMPLATE =
    "https://www.youtube.com/s/player/%s/player_ias.vflset/en_GB/base.js"
  private const val BROWSER_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
  private const val CACHE_TTL_MS = 6 * 60 * 60 * 1000L

  private val httpClient = OkHttpClient.Builder().proxy(YouTube.proxy).build()
  private val PLAYER_HASH_REGEX = Regex("""\\?/s\\?/player\\?/([a-zA-Z0-9_-]+)\\?/""")
  private val cacheWriteLock = Any()

  private fun getCacheDir(): File = File(CipherDeobfuscator.appContext.filesDir, "cipher_cache")

  private fun getCacheFile(hash: String): File = File(getCacheDir(), "player_$hash.js")

  private fun getHashFile(): File = File(getCacheDir(), "current_hash.txt")

  /** Returns cached `(playerJs, hash)` when fresh, or fetches and caches the live version. */
  suspend fun getPlayerJs(forceRefresh: Boolean = false): Pair<String, String>? =
    withContext(Dispatchers.IO) {
      Timber.tag(TAG).d("=== GET PLAYER.JS === forceRefresh=$forceRefresh")

      try {
        val cacheDir = getCacheDir()
        if (!cacheDir.exists()) {
          Timber.tag(TAG).d("Creating cache directory: ${cacheDir.absolutePath}")
          cacheDir.mkdirs()
        }

        if (!forceRefresh) {
          readFromCache()?.let { cached ->
            Timber.tag(TAG).d("Cache hit: hash=${cached.second}, length=${cached.first.length}")
            return@withContext cached
          }
          Timber.tag(TAG).d("Cache miss, will fetch fresh")
        }

        val hash =
          fetchPlayerHash()
            ?: run {
              Timber.tag(TAG).e("Failed to extract player hash from iframe_api")
              return@withContext null
            }

        val playerJs =
          downloadPlayerJs(hash)
            ?: run {
              Timber.tag(TAG).e("Failed to download player JS for hash=$hash")
              return@withContext null
            }

        Timber.tag(TAG)
          .d(
            "Downloaded player.js: hash=$hash, length=${playerJs.length}, preview=${playerJs.take(100)}..."
          )
        writeToCache(hash, playerJs)
        playerJs to hash
      } catch (e: Exception) {
        Timber.tag(TAG).e(e, "getPlayerJs exception: ${e.message}")
        null
      }
    }

  /** Clears only `player_*.js` and `current_hash.txt`, preserving [PlayerConfigStore] files. */
  fun invalidateCache() {
    Timber.tag(TAG).d("Invalidating cache...")
    synchronized(cacheWriteLock) {
      try {
        val cacheDir = getCacheDir()
        if (cacheDir.exists()) {
          val files =
            cacheDir.listFiles()?.filter {
              it.name.startsWith("player_") || it.name == "current_hash.txt"
            }
          Timber.tag(TAG).d("Deleting ${files?.size ?: 0} player-JS cache files")
          files?.forEach {
            Timber.tag(TAG).v("Deleting: ${it.name}")
            it.delete()
          }
        }
        Timber.tag(TAG).d("Cache invalidated successfully")
      } catch (e: Exception) {
        Timber.tag(TAG).e(e, "Failed to invalidate cache: ${e.message}")
      }
    }
  }

  private fun readFromCache(): Pair<String, String>? {
    Timber.tag(TAG).d("Checking cache...")
    try {
      val hashFile = getHashFile()
      if (!hashFile.exists()) return null

      val hashData = hashFile.readText().split("\n")
      if (hashData.size < 2) {
        Timber.tag(TAG).d("Hash file malformed (expected 2 lines, got ${hashData.size})")
        return null
      }

      val hash = hashData[0]
      val timestamp = hashData[1].toLongOrNull() ?: return null
      val ageHours = (System.currentTimeMillis() - timestamp) / (1000 * 60 * 60)

      if (!PlayerConfigStore.withinWindow(System.currentTimeMillis(), timestamp, CACHE_TTL_MS)) {
        Timber.tag(TAG).d("Cache expired (hash=$hash, age=${ageHours}h)")
        return null
      }

      val cacheFile = getCacheFile(hash)
      if (!cacheFile.exists()) return null

      val playerJs = cacheFile.readText()
      if (playerJs.isEmpty()) return null

      Timber.tag(TAG).d("Cache valid: hash=$hash, length=${playerJs.length}, age=${ageHours}h")
      return playerJs to hash
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "Error reading cache: ${e.message}")
      return null
    }
  }

  private fun writeToCache(hash: String, playerJs: String) {
    Timber.tag(TAG).d("Writing to cache: hash=$hash, length=${playerJs.length}")
    synchronized(cacheWriteLock) {
      try {
        val oldFiles = getCacheDir().listFiles()?.filter { it.name.startsWith("player_") }
        Timber.tag(TAG).d("Cleaning ${oldFiles?.size ?: 0} old cache files")
        oldFiles?.forEach { it.delete() }

        PlayerConfigStore.writeAtomic(getCacheFile(hash), playerJs)
        PlayerConfigStore.writeAtomic(getHashFile(), "$hash\n${System.currentTimeMillis()}")
        Timber.tag(TAG).d("Cache written successfully")
      } catch (e: Exception) {
        Timber.tag(TAG).e(e, "Error writing cache: ${e.message}")
      }
    }
  }

  private fun fetchText(url: String, label: String): String? {
    val request = Request.Builder().url(url).header("User-Agent", BROWSER_USER_AGENT).build()
    val body =
      httpClient.newCall(request).execute().use { response ->
        Timber.tag(TAG).d("$label response: HTTP ${response.code}")
        if (!response.isSuccessful) {
          Timber.tag(TAG).e("$label HTTP ${response.code}")
          return null
        }
        response.body?.string()
      }
    if (body == null) {
      Timber.tag(TAG).e("$label response body is null")
    }
    return body
  }

  private fun fetchPlayerHash(): String? {
    Timber.tag(TAG).d("Fetching iframe_api from: $IFRAME_API_URL")
    val body = fetchText(IFRAME_API_URL, "iframe_api") ?: return null
    Timber.tag(TAG).d("iframe_api body length: ${body.length}")

    val match = PLAYER_HASH_REGEX.find(body)
    if (match == null) {
      Timber.tag(TAG).e("Could not find player hash in iframe_api response")
      return null
    }

    val hash = match.groupValues[1]
    Timber.tag(TAG).d("Found player hash: $hash")
    return hash
  }

  private fun downloadPlayerJs(hash: String): String? {
    val url = PLAYER_JS_URL_TEMPLATE.format(hash)
    Timber.tag(TAG).d("Downloading player.js from: $url")
    return fetchText(url, "player.js")?.also {
      Timber.tag(TAG).d("player.js downloaded: ${it.length} chars")
    }
  }

  /** Debug method: Get cache information. */
  fun getCacheInfo(): Map<String, Any?> =
    try {
      val hashFile = getHashFile()
      if (!hashFile.exists()) {
        mapOf("exists" to false)
      } else {
        val hashData = hashFile.readText().split("\n")
        val hash = hashData.getOrNull(0)
        val timestamp = hashData.getOrNull(1)?.toLongOrNull()
        val cacheFile = hash?.let(::getCacheFile)

        mapOf(
          "exists" to true,
          "hash" to hash,
          "timestamp" to timestamp,
          "ageMs" to timestamp?.let { System.currentTimeMillis() - it },
          "fileExists" to (cacheFile?.exists() == true),
          "fileSize" to cacheFile?.length(),
        )
      }
    } catch (e: Exception) {
      mapOf("error" to e.message)
    }
}
