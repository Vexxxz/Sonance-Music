package vex.sonance.app.utils

import coil3.intercept.Interceptor
import coil3.network.HttpException
import coil3.request.ErrorResult
import coil3.request.ImageResult
import vex.sonance.app.ui.utils.ytimgFallbackUrl

/**
 * Retries a missing YouTube video thumbnail with the always-available variant.
 *
 * maxresdefault / sddefault do not exist for many videos. Older builds stored those URLs in the
 * database and in queued media items, so without this the affected songs never showed a cover (in
 * the app, the notification or on Android Auto). Every request goes through the singleton loader,
 * so this covers all of them.
 */
class YouTubeThumbnailFallbackInterceptor(
  private val dataSaverProvider: () -> Boolean = { false },
) : Interceptor {
  override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
    val initialRequest = chain.request
    val original = initialRequest.data.toString()
    val downscaled =
      if (dataSaverProvider() && initialRequest.data is String) {
        downscaleThumbnailUrlForDataSaver(original)
      } else {
        null
      }

    val activeChain =
      if (downscaled != null) {
        chain.withRequest(initialRequest.newBuilder().data(downscaled).build())
      } else {
        chain
      }

    val result = activeChain.proceed()
    if (result !is ErrorResult) return result
    // Only a missing variant (404) is fixed by another URL; a network error or
    // timeout would just fail a second time.
    if ((result.throwable as? HttpException)?.response?.code != HTTP_NOT_FOUND) return result
    val activeUrl = downscaled ?: original
    val fallback = ytimgFallbackUrl(activeUrl) ?: return result
    val request =
      activeChain.request
        .newBuilder()
        .data(fallback)
        // Store the fallback under the original URL too, so later requests for
        // the missing variant hit the disk cache instead of repeating the 404.
        .diskCacheKey(original)
        .build()
    return activeChain.withRequest(request).proceed()
  }

  private fun downscaleThumbnailUrlForDataSaver(url: String): String? {
    if (!url.startsWith("http://") && !url.startsWith("https://")) return null

    if (url.contains("googleusercontent.com") || url.contains("ggpht.com")) {
      var updated = url
      updated =
        GOOGLE_WH_REGEX.replace(updated) { match ->
          val w = match.groupValues[1].toIntOrNull() ?: return@replace match.value
          val h = match.groupValues[2].toIntOrNull() ?: return@replace match.value
          if (w > DATA_SAVER_IMAGE_PX || h > DATA_SAVER_IMAGE_PX) {
            "=w$DATA_SAVER_IMAGE_PX-h$DATA_SAVER_IMAGE_PX"
          } else {
            match.value
          }
        }
      updated =
        GOOGLE_S_REGEX.replace(updated) { match ->
          val s = match.groupValues[1].toIntOrNull() ?: return@replace match.value
          if (s > DATA_SAVER_IMAGE_PX) "=s$DATA_SAVER_IMAGE_PX" else match.value
        }
      return updated.takeIf { it != url }
    }

    if (url.contains("i.ytimg.com/") || url.contains("img.youtube.com/")) {
      val lighter =
        YTIMG_HIGH_RES_REGEX.replace(url, "/mqdefault.jpg")
      return lighter.takeIf { it != url }
    }

    return null
  }

  private companion object {
    const val HTTP_NOT_FOUND = 404
    const val DATA_SAVER_IMAGE_PX = 320
    val GOOGLE_WH_REGEX = Regex("=w(\\d+)-h(\\d+)")
    val GOOGLE_S_REGEX = Regex("=s(\\d+)(?=-|$)")
    val YTIMG_HIGH_RES_REGEX = Regex("/(maxresdefault|sddefault|hqdefault)\\.jpg(?=\\?|$)")
  }
}
