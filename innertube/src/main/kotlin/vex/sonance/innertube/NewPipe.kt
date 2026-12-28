package vex.sonance.innertube

import io.ktor.http.URLBuilder
import io.ktor.http.parseQueryString
import java.io.IOException
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ParsingException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.services.youtube.YoutubeJavaScriptPlayerManager
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.VideoStream
import vex.sonance.innertube.models.IpVersion
import vex.sonance.innertube.models.YouTubeClient
import vex.sonance.innertube.models.response.PlayerResponse

/**
 * OkHttp-backed [Downloader] implementation for NewPipe Extractor honoring [YouTube] network
 * settings.
 */
class NewPipeDownloaderImpl(
  proxy: Proxy?,
  proxyAuth: String? = null,
) : Downloader() {
  private val client =
    OkHttpClient.Builder()
      .dns(
        object : Dns {
          override fun lookup(hostname: String): List<InetAddress> {
            val addresses = Dns.SYSTEM.lookup(hostname)
            return when (YouTube.ipVersion) {
              IpVersion.IPV4 -> addresses.filterIsInstance<Inet4Address>().ifEmpty { addresses }
              IpVersion.IPV6 -> addresses.filterIsInstance<Inet6Address>().ifEmpty { addresses }
              IpVersion.AUTO -> addresses
            }
          }
        }
      )
      .proxySelector(
        object : ProxySelector() {
          override fun select(uri: URI?): List<Proxy> =
            listOfNotNull(YouTube.proxy ?: Proxy.NO_PROXY)

          override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) {}
        }
      )
      .proxyAuthenticator { _, response ->
        YouTube.proxyAuth?.let { auth ->
          response.request.newBuilder().header("Proxy-Authorization", auth).build()
        } ?: response.request
      }
      .build()

  @Throws(IOException::class, ReCaptchaException::class)
  override fun execute(request: Request): Response {
    val requestBuilder =
      okhttp3.Request.Builder()
        .method(request.httpMethod(), request.dataToSend()?.toRequestBody())
        .url(request.url())
        .addHeader("User-Agent", YouTubeClient.USER_AGENT_WEB)
        .also { builder -> YouTube.cookie?.let { builder.addHeader("Cookie", it) } }

    request.headers().forEach { (headerName, headerValueList) ->
      when {
        headerValueList.size > 1 -> {
          requestBuilder.removeHeader(headerName)
          headerValueList.forEach { headerValue ->
            requestBuilder.addHeader(headerName, headerValue)
          }
        }
        headerValueList.size == 1 -> requestBuilder.header(headerName, headerValueList[0])
      }
    }

    val response = client.newCall(requestBuilder.build()).execute()
    if (response.code == 429) {
      response.close()
      throw ReCaptchaException("reCaptcha Challenge requested", request.url())
    }

    val responseBodyToReturn = response.body.string()
    val latestUrl = response.request.url.toString()
    return Response(
      response.code,
      response.message,
      response.headers.toMultimap(),
      responseBodyToReturn,
      latestUrl,
    )
  }
}

/** Wraps NewPipe signature deobfuscation and throttling parameter resolution. */
class NewPipeUtils(downloader: Downloader) {
  init {
    NewPipe.init(downloader)
  }

  fun getSignatureTimestamp(videoId: String): Result<Int> = runCatching {
    YoutubeJavaScriptPlayerManager.getSignatureTimestamp(videoId)
  }

  fun getStreamUrl(
    format: PlayerResponse.StreamingData.Format,
    videoId: String,
  ): String? =
    try {
      val url =
        format.url
          ?: format.signatureCipher?.let { decipherUrl(it, videoId) }
          ?: throw ParsingException("Could not find format url")

      YoutubeJavaScriptPlayerManager.getUrlWithThrottlingParameterDeobfuscated(videoId, url)
    } catch (_: Exception) {
      null
    }

  private fun decipherUrl(signatureCipher: String, videoId: String): String {
    val params = parseQueryString(signatureCipher)
    val obfuscatedSignature =
      params["s"] ?: throw ParsingException("Could not parse cipher signature")
    val signatureParam =
      params["sp"] ?: throw ParsingException("Could not parse cipher signature parameter")
    val url =
      params["url"]?.let { URLBuilder(it) } ?: throw ParsingException("Could not parse cipher url")
    url.parameters[signatureParam] =
      YoutubeJavaScriptPlayerManager.deobfuscateSignature(videoId, obfuscatedSignature)
    return url.toString()
  }
}

/** Singleton bridge to NewPipe stream extraction and video track selection. */
object NewPipeExtractor {
  private var newPipeDownloader: NewPipeDownloaderImpl? = null
  private var newPipeUtils: NewPipeUtils? = null
  private var isInitialized = false

  fun init() {
    if (isInitialized) return
    newPipeDownloader = NewPipeDownloaderImpl(proxy = YouTube.proxy, proxyAuth = YouTube.proxyAuth)
    newPipeUtils = NewPipeUtils(newPipeDownloader!!)
    isInitialized = true
  }

  fun getSignatureTimestamp(videoId: String): Result<Int> {
    init()
    return newPipeUtils?.getSignatureTimestamp(videoId)
      ?: Result.failure(Exception("NewPipeUtils not initialized"))
  }

  fun getStreamUrl(format: PlayerResponse.StreamingData.Format, videoId: String): String? {
    init()
    return newPipeUtils?.getStreamUrl(format, videoId)
  }

  fun newPipePlayer(videoId: String): List<Pair<Int, String>> {
    init()
    val streamsList =
      try {
        val streamInfo =
          StreamInfo.getInfo(NewPipe.getService(0), "https://www.youtube.com/watch?v=$videoId")
        streamInfo.audioStreams + streamInfo.videoStreams + streamInfo.videoOnlyStreams
      } catch (e: Exception) {
        e.printStackTrace()
        emptyList()
      }

    return try {
      streamsList.mapNotNull { (it.itagItem?.id ?: return@mapNotNull null) to it.content }
    } catch (_: Exception) {
      emptyList()
    }
  }

  fun getVideoUrlAndDuration(videoId: String): Pair<String, Long>? {
    init()
    return try {
      val streamInfo =
        StreamInfo.getInfo(NewPipe.getService(0), "https://www.youtube.com/watch?v=$videoId")
      val videoStreams =
        (streamInfo.videoStreams + streamInfo.videoOnlyStreams).distinctBy { it.content }
      val url = selectBestVideoStream(videoStreams)?.content ?: return null
      if (url.isBlank()) null else Pair(url, streamInfo.duration)
    } catch (_: Exception) {
      null
    }
  }

  fun getVideoTracks(videoId: String): List<NewPipeVideoTrack> {
    init()
    return try {
      val streamInfo =
        StreamInfo.getInfo(NewPipe.getService(0), "https://www.youtube.com/watch?v=$videoId")
      val bestAudio = streamInfo.audioStreams.maxByOrNull { it.averageBitrate }?.content

      buildList {
        for (vs in streamInfo.videoStreams) {
          val url = vs.content ?: continue
          val height = if (vs.height > 0) vs.height else 360
          add(
            NewPipeVideoTrack(
              label = "${height}p",
              height = height,
              videoUrl = url,
              audioUrl = null,
              isMuxed = true,
            )
          )
        }
        for (vs in streamInfo.videoOnlyStreams) {
          val url = vs.content ?: continue
          val height = if (vs.height > 0) vs.height else 720
          add(
            NewPipeVideoTrack(
              label = "${height}p",
              height = height,
              videoUrl = url,
              audioUrl = bestAudio,
              isMuxed = false,
            )
          )
        }
      }
    } catch (_: Exception) {
      emptyList()
    }
  }

  private fun selectBestVideoStream(videoStreams: List<VideoStream>): VideoStream? =
    videoStreams.filter { isMp4Stream(it) && it.height in 1080..1440 }.maxByOrNull { it.height }
      ?: videoStreams.filter { it.height in 1080..1440 }.maxByOrNull { it.height }
      ?: videoStreams.filter { isMp4Stream(it) && it.height in 720..1079 }.maxByOrNull { it.height }
      ?: videoStreams.filter { it.height in 720..1079 }.maxByOrNull { it.height }
      ?: videoStreams.filter(::isMp4Stream).maxByOrNull { it.height }
      ?: videoStreams.maxByOrNull { it.height }

  private fun isMp4Stream(stream: VideoStream): Boolean {
    val name = stream.format?.name.orEmpty()
    val mime = stream.format?.mimeType.orEmpty()
    val suffix = stream.format?.suffix.orEmpty()
    val content = stream.content.orEmpty()
    return name.contains("mp4", ignoreCase = true) ||
      name.contains("mpeg_4", ignoreCase = true) ||
      mime.contains("mp4", ignoreCase = true) ||
      suffix.equals("mp4", ignoreCase = true) ||
      content.contains("mime=video%2Fmp4", ignoreCase = true) ||
      content.contains(".mp4", ignoreCase = true)
  }
}

data class NewPipeVideoTrack(
  val label: String,
  val height: Int,
  val videoUrl: String,
  val audioUrl: String? = null,
  val isMuxed: Boolean = true,
)
