package vex.sonance.app.playback

import androidx.core.net.toUri
import androidx.media3.datasource.DataSpec
import vex.sonance.app.utils.InnerTubeXResolver
import vex.sonance.app.utils.PlayerClient
import vex.sonance.app.utils.YTPlayerUtils.PlaybackData

internal data class ResolvedStream(
  val url: String,
  val expiresAtMs: Long,
  val headers: Map<String, String>,
  val isFromExtension: Boolean = false,
  val mimeType: String = "",
  val contentLength: Long? = null,
  val sampleRate: Int? = null,
  val bitDepth: Int? = null,
) {
  fun resolve(dataSpec: DataSpec): DataSpec =
    dataSpec
      .buildUpon()
      .setUri(url.toUri())
      .setHttpRequestHeaders(dataSpec.httpRequestHeaders + headers)
      .build()

  companion object {
    fun from(
      playbackData: PlaybackData,
      nowMs: Long = System.currentTimeMillis(),
      isFromExtension: Boolean = false,
    ): ResolvedStream =
      ResolvedStream(
        url = playbackData.streamUrl,
        expiresAtMs = nowMs + playbackData.streamExpiresInSeconds * 1000L,
        headers =
          playbackData.headers
            ?: InnerTubeXResolver.headersFor(playbackData.streamUrl)
            ?: PlayerClient.forStreamUrl(playbackData.streamUrl).mediaHeaders(),
        isFromExtension = isFromExtension,
        mimeType = playbackData.format.mimeType.substringBefore(";").trim(),
        contentLength = playbackData.format.contentLength?.takeIf { it > 0L },
        sampleRate = playbackData.format.audioSampleRate?.takeIf { it > 0 },
        bitDepth = playbackData.format.bitDepth?.takeIf { it > 0 },
      )
  }
}
