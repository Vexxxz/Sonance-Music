package vex.sonance.app.extensions

import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

data class InspectedAudioHeader(
  val format: String? = null,
  val codec: String? = null,
  val container: String? = null,
  val sampleRate: Int? = null,
  val bitDepth: Int? = null,
  val channels: Int? = null,
  val contentLength: Long? = null,
)

data class ProbeResult(
  val header: InspectedAudioHeader? = null,
  val failureReason: String? = null,
  val isTimeout: Boolean = false,
)

/**
 * Probes audio stream headers via bounded HTTP Range requests and parses FLAC `STREAMINFO`
 * metadata blocks plus MP4/MP3/OGG magic bytes without buffering full tracks.
 */
object FlacHeaderInspector {
  private const val CACHE_TTL_MS = 60L * 60L * 1000L
  private const val MAX_CACHE_ENTRIES = 500
  private const val PROBE_TIMEOUT_MS = 4_000L
  internal const val DEFAULT_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36"

  private data class CacheEntry(val header: InspectedAudioHeader, val expiresAtMs: Long)

  private val cache = ConcurrentHashMap<String, CacheEntry>()

  fun parseHeader(buf: ByteArray): InspectedAudioHeader {
    if (buf.size < 4) return InspectedAudioHeader()

    // FLAC magic: "fLaC"
    if (
      buf[0] == 0x66.toByte() &&
        buf[1] == 0x4C.toByte() &&
        buf[2] == 0x61.toByte() &&
        buf[3] == 0x43.toByte()
    ) {
      val base = InspectedAudioHeader(format = "flac", codec = "flac", container = "flac")
      if (buf.size < 42) return base

      val blockType = buf[4].toInt() and 0x7F
      val blockLength =
        ((buf[5].toInt() and 0xFF) shl 16) or
          ((buf[6].toInt() and 0xFF) shl 8) or
          (buf[7].toInt() and 0xFF)
      if (blockType != 0 || blockLength != 34) return base

      val b18 = buf[18].toInt() and 0xFF
      val b19 = buf[19].toInt() and 0xFF
      val b20 = buf[20].toInt() and 0xFF
      val b21 = buf[21].toInt() and 0xFF

      val sampleRate = (b18 shl 12) or (b19 shl 4) or (b20 ushr 4)
      val channels = ((b20 ushr 1) and 0x07) + 1
      val bitDepth = (((b20 and 0x01) shl 4) or (b21 ushr 4)) + 1

      if (sampleRate in 8_000..384_000 && channels in 1..8 && bitDepth in 8..32) {
        return InspectedAudioHeader(
          format = "flac",
          codec = "flac",
          container = "flac",
          sampleRate = sampleRate,
          bitDepth = bitDepth,
          channels = channels,
        )
      }
      return base
    }

    // ISO BMFF / MP4: 'ftyp' at offset 4..7
    if (
      buf.size >= 8 &&
        buf[4] == 0x66.toByte() &&
        buf[5] == 0x74.toByte() &&
        buf[6] == 0x79.toByte() &&
        buf[7] == 0x70.toByte()
    ) {
      return InspectedAudioHeader(format = "mp4", container = "mp4")
    }

    // MP3: ID3v2 or MPEG frame sync
    if (
      buf[0] == 0x49.toByte() &&
        buf[1] == 0x44.toByte() &&
        buf[2] == 0x33.toByte()
    ) {
      return InspectedAudioHeader(format = "mp3", codec = "mp3", container = "mp3")
    }
    if (buf[0] == 0xFF.toByte() && (buf[1].toInt() and 0xE0) == 0xE0) {
      return InspectedAudioHeader(format = "mp3", codec = "mp3", container = "mp3")
    }

    // OGG: "OggS"
    if (
      buf[0] == 0x4F.toByte() &&
        buf[1] == 0x67.toByte() &&
        buf[2] == 0x67.toByte() &&
        buf[3] == 0x53.toByte()
    ) {
      return InspectedAudioHeader(format = "ogg", container = "ogg")
    }

    return InspectedAudioHeader()
  }

  /**
   * Probes [url] with `Range: bytes=0-127`. Returns `null` when the remote host returns an HTTP
   * error or non-audio content (e.g. HTML error page), and an [InspectedAudioHeader] when
   * reachable.
   */
  fun inspectUrl(client: OkHttpClient, url: String): InspectedAudioHeader? =
    inspectUrlDetailed(client, url).header

  /**
   * Probes [url] with `Range: bytes=0-127`, returning either a parsed [InspectedAudioHeader] or a
   * concise [ProbeResult.failureReason] when the remote host fails or serves non-audio content.
   */
  fun inspectUrlDetailed(
    client: OkHttpClient,
    url: String,
    timeoutMs: Long = PROBE_TIMEOUT_MS,
  ): ProbeResult {
    cache[url]?.let { entry ->
      if (entry.expiresAtMs > System.currentTimeMillis()) return ProbeResult(header = entry.header)
      cache.remove(url)
    }

    val call = buildProbeCall(client, url, timeoutMs)
    return try {
      call.execute().use { response -> parseAndCacheResponse(url, response) }
    } catch (e: InterruptedIOException) {
      ProbeResult(failureReason = e.message ?: "timeout", isTimeout = true)
    } catch (e: Exception) {
      ProbeResult(failureReason = e.javaClass.simpleName + (e.message?.let { ": $it" } ?: ""))
    }
  }

  /**
   * Cancellation-aware variant of [inspectUrlDetailed] that aborts the underlying OkHttp [Call]
   * immediately when the caller coroutine is cancelled or timed out.
   */
  suspend fun inspectUrlDetailedSuspend(
    client: OkHttpClient,
    url: String,
    timeoutMs: Long = PROBE_TIMEOUT_MS,
  ): ProbeResult {
    cache[url]?.let { entry ->
      if (entry.expiresAtMs > System.currentTimeMillis()) return ProbeResult(header = entry.header)
      cache.remove(url)
    }

    val call = buildProbeCall(client, url, timeoutMs)
    return suspendCancellableCoroutine { cont ->
      val resumed = AtomicBoolean(false)
      cont.invokeOnCancellation { call.cancel() }
      call.enqueue(
        object : Callback {
          override fun onFailure(call: Call, e: IOException) {
            val result =
              if (e is InterruptedIOException) {
                ProbeResult(failureReason = e.message ?: "timeout", isTimeout = true)
              } else {
                ProbeResult(
                  failureReason = e.javaClass.simpleName + (e.message?.let { ": $it" } ?: "")
                )
              }
            if (resumed.compareAndSet(false, true) && cont.isActive) {
              cont.resume(result)
            }
          }

          override fun onResponse(call: Call, response: Response) {
            val result =
              try {
                response.use { res -> parseAndCacheResponse(url, res) }
              } catch (e: InterruptedIOException) {
                ProbeResult(failureReason = e.message ?: "timeout", isTimeout = true)
              } catch (e: Exception) {
                ProbeResult(
                  failureReason = e.javaClass.simpleName + (e.message?.let { ": $it" } ?: "")
                )
              }
            if (resumed.compareAndSet(false, true) && cont.isActive) {
              cont.resume(result)
            }
          }
        }
      )
    }
  }

  private fun buildProbeCall(client: OkHttpClient, url: String, timeoutMs: Long): Call {
    val boundedTimeoutMs = timeoutMs.coerceIn(1_000L, PROBE_TIMEOUT_MS)
    val probeClient =
      client.newBuilder().callTimeout(boundedTimeoutMs, TimeUnit.MILLISECONDS).build()
    val request =
      Request.Builder()
        .url(url)
        .header("User-Agent", DEFAULT_USER_AGENT)
        .header("Range", "bytes=0-127")
        .header("Accept", "*/*")
        .build()
    return probeClient.newCall(request)
  }

  private fun parseAndCacheResponse(url: String, response: Response): ProbeResult {
    if (!response.isSuccessful && response.code != 206) {
      return ProbeResult(failureReason = "HTTP ${response.code}")
    }
    val contentType = response.header("Content-Type")?.lowercase().orEmpty()
    if (contentType.startsWith("text/html")) {
      return ProbeResult(failureReason = "non-audio ($contentType)")
    }

    val totalLength =
      parseTotalContentLength(
        code = response.code,
        contentRange = response.header("Content-Range"),
        contentLengthHeader = response.header("Content-Length"),
      )

    val stream = response.body.byteStream()
    val buf = ByteArray(128)
    var offset = 0
    while (offset < buf.size) {
      val read = stream.read(buf, offset, buf.size - offset)
      if (read <= 0) break
      offset += read
    }
    val parsed = parseHeader(buf.copyOf(offset)).copy(contentLength = totalLength)
    if (parsed.format != null || parsed.sampleRate != null || parsed.contentLength != null) {
      if (cache.size >= MAX_CACHE_ENTRIES) {
        cache.clear()
      }
      cache[url] = CacheEntry(parsed, System.currentTimeMillis() + CACHE_TTL_MS)
    }
    return ProbeResult(header = parsed)
  }

  private fun parseTotalContentLength(
    code: Int,
    contentRange: String?,
    contentLengthHeader: String?,
  ): Long? {
    if (!contentRange.isNullOrBlank()) {
      val total = contentRange.substringAfterLast('/', "").trim().toLongOrNull()
      if (total != null && total > 0L) return total
    }
    if (code == 200 && !contentLengthHeader.isNullOrBlank()) {
      return contentLengthHeader.trim().toLongOrNull()?.takeIf { it > 0L }
    }
    return null
  }
}
