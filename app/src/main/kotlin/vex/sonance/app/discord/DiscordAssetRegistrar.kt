package vex.sonance.app.discord

import java.net.URI
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import vex.sonance.app.BuildConfig

/**
 * Resolves and caches Discord Rich Presence asset identifiers, registering external URLs when
 * needed.
 */
object DiscordAssetRegistrar {
  private const val TAG = "DiscordAssetRegistrar"
  private const val API_BASE = "https://discord.com/api/v10"
  private const val MAX_CACHE_ENTRIES = 120
  private const val FAILED_URL_COOLDOWN_MS = 10 * 60_000L
  private const val DEFAULT_RATE_LIMIT_COOLDOWN_MS = 60_000L

  private val SNOWFLAKE_REGEX = Regex("^[0-9]{17,19}$")
  private val PASSTHROUGH_PREFIXES = listOf("mp:", "youtube:", "spotify:", "twitch:")
  private val DISCORD_CDN_PREFIXES =
    listOf(
      "https://cdn.discordapp.com/",
      "http://cdn.discordapp.com/",
      "https://media.discordapp.net/",
      "http://media.discordapp.net/",
    )

  private val client =
    OkHttpClient.Builder()
      .connectTimeout(3, TimeUnit.SECONDS)
      .readTimeout(3, TimeUnit.SECONDS)
      .writeTimeout(3, TimeUnit.SECONDS)
      .build()
  private val cache =
    object : LinkedHashMap<String, String>(MAX_CACHE_ENTRIES, 0.75f, true) {
      override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
        size > MAX_CACHE_ENTRIES
    }
  private val cacheLock = Any()
  private val failedUntilMs = HashMap<String, Long>()
  @Volatile private var globalCooldownUntilMs: Long = 0L
  private val mutex = Mutex()

  suspend fun resolveImage(accessToken: String, imageUrl: String?): String? =
    withContext(Dispatchers.IO) {
      if (imageUrl == null) return@withContext null

      mutex.withLock {
        when (val parsed = parseImageType(imageUrl)) {
          is ImageType.Snowflake,
          is ImageType.MpPrefix,
          is ImageType.DiscordCdn,
          is ImageType.Raw -> parsed.value
          is ImageType.ExternalUrl -> {
            val nowMs = System.currentTimeMillis()
            val cachedOrBlocked =
              synchronized(cacheLock) {
                cache[imageUrl]?.let { return@synchronized "mp:$it" }
                if (isUrlOnCooldownLocked(imageUrl, nowMs)) return@synchronized ""
                null
              }
            if (cachedOrBlocked != null) {
              return@withLock cachedOrBlocked.ifEmpty { null }
            }
            val registered =
              requestExternalAssetPaths(accessToken, listOf(imageUrl)).firstOrNull()
            synchronized(cacheLock) {
              if (!registered.isNullOrBlank()) {
                cache[imageUrl] = registered
                failedUntilMs.remove(imageUrl)
                "mp:$registered"
              } else {
                markUrlFailedLocked(imageUrl, System.currentTimeMillis())
                null
              }
            }
          }
        }
      }
    }

  suspend fun resolveImages(
    accessToken: String,
    largeImage: String?,
    smallImage: String?,
  ): Pair<String?, String?> =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        val nowMs = System.currentTimeMillis()
        val largeType = largeImage?.let(::parseImageType)
        val smallType = smallImage?.let(::parseImageType)

        val urlsToRegister =
          synchronized(cacheLock) {
            buildList {
              if (
                largeType is ImageType.ExternalUrl &&
                  !cache.containsKey(largeImage) &&
                  !isUrlOnCooldownLocked(largeImage, nowMs)
              ) {
                add(largeImage)
              }
              if (
                smallType is ImageType.ExternalUrl &&
                  !cache.containsKey(smallImage) &&
                  !isUrlOnCooldownLocked(smallImage, nowMs) &&
                  smallImage != largeImage
              ) {
                add(smallImage)
              }
            }
          }

        if (urlsToRegister.isNotEmpty()) {
          val results = requestExternalAssetPaths(accessToken, urlsToRegister)
          val recordedAt = System.currentTimeMillis()
          synchronized(cacheLock) {
            for (i in urlsToRegister.indices) {
              val url = urlsToRegister[i]
              val registeredPath = results.getOrNull(i)
              if (!registeredPath.isNullOrBlank()) {
                cache[url] = registeredPath
                failedUntilMs.remove(url)
              } else {
                markUrlFailedLocked(url, recordedAt)
              }
            }
          }
        }

        synchronized(cacheLock) {
          resolveCachedValueLocked(largeImage, largeType) to
            resolveCachedValueLocked(smallImage, smallType)
        }
      }
    }

  fun clearCache() {
    synchronized(cacheLock) {
      cache.clear()
      failedUntilMs.clear()
      globalCooldownUntilMs = 0L
    }
  }

  private fun isUrlOnCooldownLocked(url: String, nowMs: Long): Boolean {
    if (nowMs < globalCooldownUntilMs) return true
    val until = failedUntilMs[url] ?: return false
    if (nowMs >= until) {
      failedUntilMs.remove(url)
      return false
    }
    return true
  }

  private fun markUrlFailedLocked(url: String, nowMs: Long) {
    failedUntilMs[url] = nowMs + FAILED_URL_COOLDOWN_MS
    if (failedUntilMs.size > MAX_CACHE_ENTRIES) {
      val iterator = failedUntilMs.entries.iterator()
      while (iterator.hasNext() && failedUntilMs.size > MAX_CACHE_ENTRIES) {
        iterator.next()
        iterator.remove()
      }
    }
  }

  private fun resolveCachedValueLocked(rawUrl: String?, type: ImageType?): String? =
    when (type) {
      is ImageType.ExternalUrl -> cache[rawUrl]?.let { "mp:$it" }
      else -> type?.value
    }

  private sealed class ImageType {
    abstract val value: String

    data class Snowflake(override val value: String) : ImageType()

    data class MpPrefix(override val value: String) : ImageType()

    data class DiscordCdn(override val value: String) : ImageType()

    data class ExternalUrl(override val value: String) : ImageType()

    data class Raw(override val value: String) : ImageType()
  }

  private fun parseImageType(image: String): ImageType {
    if (SNOWFLAKE_REGEX.matches(image)) return ImageType.Snowflake(image)
    if (PASSTHROUGH_PREFIXES.any { image.startsWith(it) }) return ImageType.MpPrefix(image)
    if (image.startsWith("external/")) return ImageType.MpPrefix("mp:$image")

    val isHttpUrl =
      try {
        val scheme = URI(image).scheme
        scheme == "http" || scheme == "https"
      } catch (_: Exception) {
        false
      }
    if (!isHttpUrl) return ImageType.Raw(image)

    val matchingCdnPrefix = DISCORD_CDN_PREFIXES.firstOrNull { image.startsWith(it) }
    if (matchingCdnPrefix != null) {
      return ImageType.DiscordCdn("mp:${image.removePrefix(matchingCdnPrefix)}")
    }
    return ImageType.ExternalUrl(image)
  }

  private fun requestExternalAssetPaths(accessToken: String, urls: List<String>): List<String?> {
    if (urls.isEmpty()) return emptyList()

    val bodyJson = JSONObject().apply { put("urls", JSONArray(urls)) }
    val request =
      Request.Builder()
        .url("$API_BASE/applications/${BuildConfig.DISCORD_APPLICATION_ID}/external-assets")
        .addHeader("Authorization", formatDiscordAuthHeader(accessToken))
        .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
        .build()

    return try {
      client.newCall(request).execute().use { response ->
        val responseBody = response.body?.string() ?: return urls.map { null }
        if (response.code == 429) {
          val retryAfterMs =
            parseRetryAfterMs(response.header("Retry-After"), responseBody)
          globalCooldownUntilMs = System.currentTimeMillis() + retryAfterMs
          Timber.tag(TAG).w("external-assets rate limited (429), pausing %dms", retryAfterMs)
          return urls.map { null }
        }
        if (!response.isSuccessful) {
          Timber.tag(TAG).w("external-assets API error %d: %s", response.code, responseBody)
          return urls.map { null }
        }

        val arr = JSONArray(responseBody)
        (0 until arr.length()).map { i ->
          arr.getJSONObject(i).optString("external_asset_path", null)
        }
      }
    } catch (e: Exception) {
      Timber.tag(TAG).w(e, "external-assets API call failed")
      urls.map { null }
    }
  }

  private fun parseRetryAfterMs(headerValue: String?, body: String): Long {
    headerValue?.toDoubleOrNull()?.let { seconds ->
      if (seconds > 0.0) return maxOf(DEFAULT_RATE_LIMIT_COOLDOWN_MS, (seconds * 1000.0).toLong())
    }
    runCatching {
      val seconds = JSONObject(body).optDouble("retry_after", 0.0)
      if (seconds > 0.0) return maxOf(DEFAULT_RATE_LIMIT_COOLDOWN_MS, (seconds * 1000.0).toLong())
    }
    return DEFAULT_RATE_LIMIT_COOLDOWN_MS
  }
}
