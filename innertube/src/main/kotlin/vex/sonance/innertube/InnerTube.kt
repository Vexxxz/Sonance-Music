package vex.sonance.innertube

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.compression.ContentEncoding
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.onUpload
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.headers
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HeadersBuilder
import io.ktor.http.contentType
import io.ktor.http.userAgent
import io.ktor.serialization.kotlinx.json.json
import java.io.File
import java.io.IOException
import java.net.Proxy
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlinx.coroutines.delay
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.Protocol
import vex.sonance.innertube.models.Context
import vex.sonance.innertube.models.IpVersion
import vex.sonance.innertube.models.MediaInfo
import vex.sonance.innertube.models.ReturnYouTubeDislikeResponse
import vex.sonance.innertube.models.YouTubeClient
import vex.sonance.innertube.models.YouTubeLocale
import vex.sonance.innertube.models.body.AccountMenuBody
import vex.sonance.innertube.models.body.AccountsListBody
import vex.sonance.innertube.models.body.Action
import vex.sonance.innertube.models.body.BrowseBody
import vex.sonance.innertube.models.body.CreatePlaylistBody
import vex.sonance.innertube.models.body.EditPlaylistBody
import vex.sonance.innertube.models.body.FeedbackBody
import vex.sonance.innertube.models.body.GetQueueBody
import vex.sonance.innertube.models.body.GetSearchSuggestionsBody
import vex.sonance.innertube.models.body.GetTranscriptBody
import vex.sonance.innertube.models.body.LikeBody
import vex.sonance.innertube.models.body.NextBody
import vex.sonance.innertube.models.body.PlayerBody
import vex.sonance.innertube.models.body.PlaylistDeleteBody
import vex.sonance.innertube.models.body.SearchBody
import vex.sonance.innertube.models.body.SubscribeBody
import vex.sonance.innertube.models.response.NextResponse
import vex.sonance.innertube.utils.parseCookieString
import vex.sonance.innertube.utils.resolveSapisidValue
import vex.sonance.innertube.utils.sanitizeCookieString
import vex.sonance.innertube.utils.sha1
import vex.sonance.metadata.cleaner.ApiText

/** Provides low-level HTTP access to YouTube InnerTube endpoints without response parsing. */
@OptIn(ExperimentalEncodingApi::class)
class InnerTube {
  private var httpClient = createClient()

  var locale =
    YouTubeLocale(gl = Locale.getDefault().country, hl = Locale.getDefault().toLanguageTag())
  var visitorData: String? = null
  var dataSyncId: String? = null
  var authUser: String = "0"
    set(value) {
      field = value.filter { it.isDigit() }.ifBlank { "0" }
    }

  var cookie: String? = null
    set(value) {
      val sanitized = value?.let(::sanitizeCookieString)
      field = sanitized
      cookieMap = if (sanitized == null) emptyMap() else parseCookieString(sanitized)
    }

  private var cookieMap = emptyMap<String, String>()

  var proxy: Proxy? = null
    set(value) {
      field = value
      httpClient.close()
      httpClient = createClient()
    }

  var proxyAuth: String? = null

  var useLoginForBrowse: Boolean = false
  var ipVersion: IpVersion = IpVersion.AUTO

  @OptIn(ExperimentalSerializationApi::class)
  private fun createClient() =
    HttpClient(OkHttp) {
      expectSuccess = true

      install(ContentNegotiation) {
        json(
          Json {
            ignoreUnknownKeys = true
            explicitNulls = false
            encodeDefaults = true
          }
        )
      }

      install(ContentEncoding) {
        gzip(0.9F)
        deflate(0.8F)
      }

      engine {
        config {
          connectionPool(ConnectionPool(10, 5, TimeUnit.MINUTES))
          connectTimeout(30, TimeUnit.SECONDS)
          readTimeout(60, TimeUnit.SECONDS)
          writeTimeout(60, TimeUnit.SECONDS)
          protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
          retryOnConnectionFailure(true)
          cache(
            Cache(
              directory = File(System.getProperty("java.io.tmpdir"), "http_cache"),
              maxSize = 10L * 1024L * 1024L,
            )
          )

          this@InnerTube.proxy?.let(::proxy)
          this@InnerTube.proxyAuth?.let { auth ->
            proxyAuthenticator { _, response ->
              response.request.newBuilder().header("Proxy-Authorization", auth).build()
            }
          }
        }
      }

      install(HttpTimeout) {
        requestTimeoutMillis = 60000
        connectTimeoutMillis = 30000
        socketTimeoutMillis = 60000
      }

      defaultRequest {
        url(YouTubeClient.API_URL_YOUTUBE_MUSIC)
        header("Accept", "application/json")
        header("Accept-Language", "${locale.hl},${locale.gl};q=0.9,en;q=0.8")
        header("Cache-Control", "no-cache")
      }
    }

  private fun HeadersBuilder.appendSapisidAuth(origin: String, includeAuthUser: Boolean = true) {
    val activeCookie = cookie ?: return
    append("cookie", activeCookie)
    if (includeAuthUser) {
      append("X-Goog-AuthUser", authUser)
    }
    val sapisid = resolveSapisidValue(cookieMap) ?: return
    val currentTime = System.currentTimeMillis() / 1000
    val sapisidHash = sha1("$currentTime $sapisid $origin")
    append("Authorization", "SAPISIDHASH ${currentTime}_${sapisidHash}")
  }

  private fun HttpRequestBuilder.ytClient(client: YouTubeClient, setLogin: Boolean = false) {
    contentType(ContentType.Application.Json)
    headers {
      append("X-Goog-Api-Format-Version", "1")
      append("X-YouTube-Client-Name", client.clientId)
      append("X-YouTube-Client-Version", client.clientVersion)
      append("Origin", YouTubeClient.ORIGIN_YOUTUBE_MUSIC)
      append("X-Origin", YouTubeClient.ORIGIN_YOUTUBE_MUSIC)
      append("Referer", YouTubeClient.REFERER_YOUTUBE_MUSIC)
      // Sent to all clients (including unauthenticated ones like VISIONOS / ANDROID_VR 1.65.10)
      // because they require X-Goog-Visitor-Id to avoid UNPLAYABLE / LOGIN_REQUIRED responses.
      visitorData?.let { append("X-Goog-Visitor-Id", it) }
      if (setLogin && client.loginSupported) {
        appendSapisidAuth(YouTubeClient.ORIGIN_YOUTUBE_MUSIC)
      }
    }
    userAgent(client.userAgent)
    parameter("prettyPrint", false)
  }

  /**
   * Retries transient [IOException]s with exponential backoff up to [maxAttempts] times while
   * respecting coroutine cancellation.
   */
  private suspend fun <T> withRetry(
    maxAttempts: Int = 3,
    initialDelay: Long = 500L,
    factor: Double = 2.0,
    block: suspend () -> T,
  ): T {
    var currentDelay = initialDelay
    var attempt = 0
    while (true) {
      try {
        return block()
      } catch (e: IOException) {
        attempt++
        if (attempt >= maxAttempts) throw e
        delay(currentDelay)
        currentDelay = (currentDelay * factor).toLong()
      }
    }
  }

  private suspend fun editPlaylist(
    client: YouTubeClient,
    playlistId: String,
    action: Action,
  ) = withRetry {
    httpClient.post("browse/edit_playlist") {
      ytClient(client, setLogin = true)
      setBody(
        EditPlaylistBody(
          context = client.toContext(locale, visitorData, dataSyncId),
          playlistId = playlistId,
          actions = listOf(action),
        )
      )
    }
  }

  private suspend fun setLikeStatus(
    client: YouTubeClient,
    endpoint: String,
    target: LikeBody.Target,
  ) = withRetry {
    httpClient.post(endpoint) {
      ytClient(client, setLogin = true)
      setBody(
        LikeBody(
          context = client.toContext(locale, visitorData, dataSyncId),
          target = target,
        )
      )
    }
  }

  private suspend fun setSubscription(
    client: YouTubeClient,
    endpoint: String,
    channelId: String,
  ) = withRetry {
    httpClient.post(endpoint) {
      ytClient(client, setLogin = true)
      setBody(
        SubscribeBody(
          context = client.toContext(locale, visitorData, dataSyncId),
          channelIds = listOf(channelId),
        )
      )
    }
  }

  suspend fun search(
    client: YouTubeClient,
    query: String? = null,
    params: String? = null,
    continuation: String? = null,
    setLogin: Boolean? = null,
  ) = withRetry {
    // Allow callers (e.g. background track matching) to pass `false` for anonymous search.
    val effectiveLogin = (setLogin ?: useLoginForBrowse) && !cookie.isNullOrEmpty()
    httpClient.post("search") {
      ytClient(client, setLogin = effectiveLogin)
      setBody(
        SearchBody(
          context = client.toContext(locale, visitorData, if (effectiveLogin) dataSyncId else null),
          query = query,
          params = params,
        )
      )
      parameter("continuation", continuation)
      parameter("ctoken", continuation)
    }
  }

  suspend fun player(
    client: YouTubeClient,
    videoId: String,
    playlistId: String?,
    signatureTimestamp: Int?,
    poToken: String? = null,
  ) = withRetry {
    httpClient.post("player") {
      ytClient(client, setLogin = true)
      setBody(
        PlayerBody(
          context =
            client.toContext(locale, visitorData, dataSyncId).let { baseContext ->
              if (client.isEmbedded) {
                baseContext.copy(
                  thirdParty =
                    Context.ThirdParty(embedUrl = "https://www.youtube.com/watch?v=$videoId")
                )
              } else baseContext
            },
          videoId = videoId,
          playlistId = playlistId,
          playbackContext =
            if (client.useSignatureTimestamp && signatureTimestamp != null) {
              PlayerBody.PlaybackContext(
                PlayerBody.PlaybackContext.ContentPlaybackContext(signatureTimestamp)
              )
            } else null,
          serviceIntegrityDimensions =
            if (client.useWebPoTokens && poToken != null) {
              PlayerBody.ServiceIntegrityDimensions(poToken)
            } else null,
        )
      )
    }
  }

  suspend fun registerPlayback(
    url: String,
    cpn: String,
    playlistId: String?,
    client: YouTubeClient = YouTubeClient.WEB_REMIX,
  ) = withRetry {
    httpClient.get(url) {
      ytClient(client, true)
      parameter("ver", "2")
      parameter("c", client.clientName)
      parameter("cpn", cpn)
      if (playlistId != null) {
        parameter("list", playlistId)
        parameter("referrer", "https://music.youtube.com/playlist?list=$playlistId")
      }
    }
  }

  suspend fun reportWatchtime(
    url: String,
    cpn: String,
    startSeconds: Double,
    positionSeconds: Double,
    lengthSeconds: Double,
    elapsedSeconds: Double,
    state: String,
    client: YouTubeClient = YouTubeClient.WEB_REMIX,
  ) = withRetry {
    httpClient.get(url) {
      ytClient(client, true)
      parameter("ver", "2")
      parameter("c", client.clientName)
      parameter("cver", client.clientVersion)
      parameter("cpn", cpn)
      parameter("cmt", positionSeconds)
      parameter("st", startSeconds)
      parameter("et", positionSeconds)
      parameter("rt", elapsedSeconds)
      parameter("rtn", elapsedSeconds)
      parameter("len", lengthSeconds)
      parameter("state", state)
    }
  }

  suspend fun browse(
    client: YouTubeClient,
    browseId: String? = null,
    params: String? = null,
    continuation: String? = null,
    setLogin: Boolean = false,
  ) = withRetry {
    val effectiveLogin = (setLogin || useLoginForBrowse) && !cookie.isNullOrEmpty()
    httpClient.post("browse") {
      ytClient(client, setLogin = effectiveLogin)
      setBody(
        BrowseBody(
          context = client.toContext(locale, visitorData, if (effectiveLogin) dataSyncId else null),
          browseId = browseId,
          params = params,
          continuation = continuation,
        )
      )
    }
  }

  suspend fun next(
    client: YouTubeClient,
    videoId: String?,
    playlistId: String?,
    playlistSetVideoId: String?,
    index: Int?,
    params: String?,
    continuation: String? = null,
  ) = withRetry {
    httpClient.post("next") {
      ytClient(client, setLogin = true)
      setBody(
        NextBody(
          context = client.toContext(locale, visitorData, dataSyncId),
          videoId = videoId,
          playlistId = playlistId,
          playlistSetVideoId = playlistSetVideoId,
          index = index,
          params = params,
          continuation = continuation,
        )
      )
    }
  }

  suspend fun feedback(client: YouTubeClient, tokens: List<String>) = withRetry {
    httpClient.post("feedback") {
      ytClient(client, setLogin = true)
      setBody(
        FeedbackBody(
          context = client.toContext(locale, visitorData, dataSyncId),
          feedbackTokens = tokens,
        )
      )
    }
  }

  suspend fun getSearchSuggestions(
    client: YouTubeClient,
    input: String,
  ) = withRetry {
    httpClient.post("music/get_search_suggestions") {
      ytClient(client)
      setBody(
        GetSearchSuggestionsBody(
          context = client.toContext(locale, visitorData, null),
          input = input,
        )
      )
    }
  }

  suspend fun getQueue(
    client: YouTubeClient,
    videoIds: List<String>?,
    playlistId: String?,
  ) = withRetry {
    httpClient.post("music/get_queue") {
      ytClient(client)
      setBody(
        GetQueueBody(
          context = client.toContext(locale, visitorData, null),
          videoIds = videoIds,
          playlistId = playlistId,
        )
      )
    }
  }

  suspend fun getTranscript(
    client: YouTubeClient,
    videoId: String,
  ) = withRetry {
    httpClient.post("https://music.youtube.com/youtubei/v1/get_transcript") {
      parameter("key", "AIzaSyC9XL3ZjWddXya6X74dJoCTL-WEYFDNX3")
      headers { append("Content-Type", "application/json") }
      setBody(
        GetTranscriptBody(
          context = client.toContext(locale, null, null),
          params = Base64.Default.encode("\n${11.toChar()}$videoId".encodeToByteArray()),
        )
      )
    }
  }

  suspend fun getSwJsData() = withRetry { httpClient.get("https://music.youtube.com/sw.js_data") }

  suspend fun accountMenu(client: YouTubeClient) = withRetry {
    httpClient.post("account/account_menu") {
      ytClient(client, setLogin = true)
      setBody(AccountMenuBody(client.toContext(locale, visitorData, dataSyncId)))
    }
  }

  suspend fun accountsList() = withRetry {
    httpClient.post("https://www.youtube.com/youtubei/v1/account/accounts_list") {
      contentType(ContentType.Application.Json)
      headers {
        append("X-Goog-Api-Format-Version", "1")
        append("X-YouTube-Client-Name", YouTubeClient.WEB.clientId)
        append("X-YouTube-Client-Version", YouTubeClient.WEB.clientVersion)
        append("Origin", "https://www.youtube.com")
        append("X-Origin", "https://www.youtube.com")
        append("Referer", "https://www.youtube.com/")
        visitorData?.let { append("X-Goog-Visitor-Id", it) }
        appendSapisidAuth("https://www.youtube.com")
      }
      userAgent(YouTubeClient.WEB.userAgent)
      parameter("prettyPrint", false)
      setBody(AccountsListBody(context = YouTubeClient.WEB.toContext(locale, visitorData, null)))
    }
  }

  suspend fun likeVideo(client: YouTubeClient, videoId: String) =
    setLikeStatus(client, "like/like", LikeBody.Target.VideoTarget(videoId))

  suspend fun unlikeVideo(client: YouTubeClient, videoId: String) =
    setLikeStatus(client, "like/removelike", LikeBody.Target.VideoTarget(videoId))

  suspend fun subscribeChannel(
    client: YouTubeClient,
    channelId: String,
    params: String? = null,
  ) = setSubscription(client, "subscription/subscribe", channelId)

  suspend fun unsubscribeChannel(
    client: YouTubeClient,
    channelId: String,
    params: String? = null,
  ) = setSubscription(client, "subscription/unsubscribe", channelId)

  suspend fun likePlaylist(client: YouTubeClient, playlistId: String) =
    setLikeStatus(client, "like/like", LikeBody.Target.PlaylistTarget(playlistId))

  suspend fun unlikePlaylist(client: YouTubeClient, playlistId: String) =
    setLikeStatus(client, "like/removelike", LikeBody.Target.PlaylistTarget(playlistId))

  suspend fun addToPlaylist(client: YouTubeClient, playlistId: String, videoId: String) =
    editPlaylist(
      client,
      playlistId.removePrefix("VL"),
      Action.AddVideoAction(addedVideoId = videoId),
    )

  suspend fun addPlaylistToPlaylist(
    client: YouTubeClient,
    playlistId: String,
    addPlaylistId: String,
  ) =
    editPlaylist(
      client,
      playlistId.removePrefix("VL"),
      Action.AddPlaylistAction(addedFullListId = addPlaylistId),
    )

  suspend fun removeFromPlaylist(
    client: YouTubeClient,
    playlistId: String,
    videoId: String,
    setVideoId: String,
  ) =
    editPlaylist(
      client,
      playlistId.removePrefix("VL"),
      Action.RemoveVideoAction(removedVideoId = videoId, setVideoId = setVideoId),
    )

  suspend fun moveSongPlaylist(
    client: YouTubeClient,
    playlistId: String,
    setVideoId: String,
    successorSetVideoId: String?,
  ) =
    editPlaylist(
      client,
      playlistId,
      Action.MoveVideoAction(
        movedSetVideoIdSuccessor = successorSetVideoId,
        setVideoId = setVideoId,
      ),
    )

  suspend fun createPlaylist(client: YouTubeClient, title: String) = withRetry {
    httpClient.post("playlist/create") {
      ytClient(client, true)
      setBody(
        CreatePlaylistBody(
          context = client.toContext(locale, visitorData, dataSyncId),
          title = title,
        )
      )
    }
  }

  suspend fun renamePlaylist(client: YouTubeClient, playlistId: String, name: String) =
    editPlaylist(client, playlistId, Action.RenamePlaylistAction(playlistName = name))

  suspend fun getUploadCustomThumbnailLink(client: YouTubeClient, contentLength: Int) = withRetry {
    httpClient.post("https://music.youtube.com/playlist_image_upload/playlist_custom_thumbnail") {
      ytClient(client, setLogin = true)
      headers {
        append("X-Goog-Upload-Command", "start")
        append("X-Goog-Upload-Protocol", "resumable")
        append("X-Goog-Upload-Header-Content-Length", contentLength.toString())
      }
    }
  }

  suspend fun uploadCustomThumbnail(
    client: YouTubeClient,
    uploadId: String,
    image: ByteArray,
  ) = withRetry {
    httpClient.post("https://music.youtube.com/playlist_image_upload/playlist_custom_thumbnail") {
      ytClient(client, setLogin = true)
      parameter("upload_id", uploadId)
      parameter("upload_protocol", "resumable")
      headers {
        append("X-Goog-Upload-Command", "upload, finalize")
        append("X-Goog-Upload-Offset", "0")
      }
      setBody(image)
    }
  }

  suspend fun setThumbnailPlaylist(
    client: YouTubeClient,
    playlistId: String,
    blobId: String,
  ) =
    editPlaylist(
      client,
      playlistId,
      Action.SetCustomThumbnailAction(
        addedCustomThumbnail =
          Action.SetCustomThumbnailAction.AddedCustomThumbnail(
            playlistScottyEncryptedBlobId = blobId
          )
      ),
    )

  suspend fun removeThumbnailPlaylist(client: YouTubeClient, playlistId: String) =
    editPlaylist(client, playlistId, Action.RemoveCustomThumbnailAction())

  suspend fun deletePlaylist(client: YouTubeClient, playlistId: String) = withRetry {
    httpClient.post("playlist/delete") {
      ytClient(client, setLogin = true)
      setBody(
        PlaylistDeleteBody(
          context = client.toContext(locale, visitorData, dataSyncId),
          playlistId = playlistId,
        )
      )
    }
  }

  private suspend fun returnYouTubeDislike(videoId: String) = withRetry {
    httpClient.get("https://returnyoutubedislikeapi.com/Votes?videoId=$videoId") {
      contentType(ContentType.Application.Json)
    }
  }

  /**
   * Initializes a song upload to YouTube Music. Returns the upload URL in the `X-Goog-Upload-URL`
   * header.
   */
  suspend fun initSongUpload(filename: String, contentLength: Long) = withRetry {
    val activeAuthUser = authUser
    httpClient.post("https://upload.youtube.com/upload/usermusic/http?authuser=$activeAuthUser") {
      headers {
        append("X-Goog-Upload-Command", "start")
        append("X-Goog-Upload-Protocol", "resumable")
        append("X-Goog-Upload-Header-Content-Length", contentLength.toString())
        append("X-Goog-AuthUser", activeAuthUser)
        append("Origin", YouTubeClient.ORIGIN_YOUTUBE_MUSIC)
        appendSapisidAuth(YouTubeClient.ORIGIN_YOUTUBE_MUSIC, includeAuthUser = false)
      }
      contentType(ContentType.Application.FormUrlEncoded)
      setBody("filename=$filename")
    }
  }

  /** Uploads song bytes to the provided resumable upload URL. */
  suspend fun uploadSongData(
    uploadUrl: String,
    data: ByteArray,
    onProgress: ((Float) -> Unit)? = null,
  ) = withRetry {
    httpClient.post(uploadUrl) {
      headers {
        append("X-Goog-Upload-Command", "upload, finalize")
        append("X-Goog-Upload-Offset", "0")
        append("Origin", YouTubeClient.ORIGIN_YOUTUBE_MUSIC)
        appendSapisidAuth(YouTubeClient.ORIGIN_YOUTUBE_MUSIC)
      }
      contentType(ContentType.Application.FormUrlEncoded)
      setBody(data)
      onUpload { bytesSentTotal, contentLength ->
        contentLength?.let { onProgress?.invoke(bytesSentTotal.toFloat() / it.toFloat()) }
      }
    }
  }

  /** Deletes a privately owned (uploaded) song from YouTube Music. */
  suspend fun deletePrivatelyOwnedEntity(entityId: String) = withRetry {
    val context = YouTubeClient.WEB_REMIX.toContext(locale, visitorData, null)
    val requestBody = """{"context":${Json.encodeToString(context)},"entityId":"$entityId"}"""
    httpClient.post("https://music.youtube.com/youtubei/v1/music/delete_privately_owned_entity") {
      contentType(ContentType.Application.Json)
      headers {
        append("Referer", YouTubeClient.REFERER_YOUTUBE_MUSIC)
        append("Origin", YouTubeClient.ORIGIN_YOUTUBE_MUSIC)
        appendSapisidAuth(YouTubeClient.ORIGIN_YOUTUBE_MUSIC)
      }
      parameter("key", "AIzaSyC9XL3ZjWddXya6X74dJoCTL-WEYFDNX3")
      parameter("prettyPrint", false)
      setBody(requestBody)
    }
  }

  suspend fun getMediaInfo(videoId: String): Result<MediaInfo> = runCatching {
    val response =
      next(client = YouTubeClient.WEB, videoId, null, null, null, null, null).body<NextResponse>()
    val resultContents = response.contents.twoColumnWatchNextResults?.results?.results?.content
    val secondaryInfo =
      resultContents?.find { it?.videoSecondaryInfoRenderer != null }?.videoSecondaryInfoRenderer
    val primaryInfo =
      resultContents?.find { it?.videoPrimaryInfoRenderer != null }?.videoPrimaryInfoRenderer
    val ownerRenderer = secondaryInfo?.owner?.videoOwnerRenderer
    val dislikeResponse = returnYouTubeDislike(videoId).body<ReturnYouTubeDislikeResponse>()

    MediaInfo(
      videoId = videoId,
      title = primaryInfo?.title?.runs?.firstOrNull()?.text?.let(ApiText::clean),
      author = ownerRenderer?.title?.runs?.firstOrNull()?.text?.let(ApiText::clean),
      authorId = ownerRenderer?.navigationEndpoint?.browseEndpoint?.browseId,
      authorThumbnail =
        ownerRenderer?.thumbnail?.thumbnails?.find { it.height == 48 }?.url?.replace("s48", "s960"),
      description = secondaryInfo?.attributedDescription?.content,
      subscribers = ownerRenderer?.subscriberCountText?.simpleText?.split(" ")?.firstOrNull(),
      uploadDate = primaryInfo?.dateText?.simpleText,
      viewCount = dislikeResponse.viewCount,
      like = dislikeResponse.likes,
      dislike = dislikeResponse.dislikes,
    )
  }
}
