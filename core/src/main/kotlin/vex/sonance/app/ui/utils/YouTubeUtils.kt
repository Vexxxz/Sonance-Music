package vex.sonance.app.ui.utils

private val ytimgVariantRegex =
  Regex("(default|mqdefault|hqdefault|sddefault|maxresdefault)\\.jpg$")
private val ytimgResizeRegex = Regex("(default|mqdefault|hqdefault|sddefault|maxresdefault)\\.jpg")
private val googleusercontentLhRegex = Regex("https://lh\\d\\.googleusercontent\\.com/.*")

/** Rewrites YouTube / Googleusercontent image URLs to request a target size when supported. */
fun String.resize(
  width: Int? = null,
  height: Int? = null,
): String {
  if (width == null && height == null) return this

  return when {
    contains("i.ytimg.com") -> {
      // maxresdefault does not exist for every video; YouTubeThumbnailFallbackInterceptor
      // retries those with hqdefault, so the large variant is safe to request here.
      val targetQuality =
        if (width != null && width >= 1200) "maxresdefault.jpg" else "hqdefault.jpg"
      replace(ytimgResizeRegex, targetQuality)
    }
    contains("googleusercontent.com") && contains("=w") -> {
      val baseUrl = substringBefore("=w")
      "$baseUrl=w${targetGoogleImageSize(width, height)}-h${targetGoogleImageSize(width, height)}"
    }
    contains("yt3.ggpht.com") -> {
      // Only the "=s…" suffix carries the size; image ids can contain "-s" themselves.
      "${substringBefore('=')}=s${width ?: height}"
    }
    googleusercontentLhRegex.matches(this) -> {
      val size = targetGoogleImageSize(width, height)
      "${substringBefore('=')}=w$size-h$size"
    }
    else -> this
  }
}

private fun targetGoogleImageSize(width: Int?, height: Int?): Int =
  if ((width ?: 0) >= 1000 || (height ?: 0) >= 1000) 1200 else 500

/**
 * The always-available variant of a YouTube video thumbnail whose resolution may not exist
 * (maxresdefault / sddefault), or null when [url] is not one. Older builds stored maxresdefault
 * URLs in the database, so image loaders retry with it.
 */
fun ytimgFallbackUrl(url: String): String? {
  if (!url.contains("ytimg.com")) return null
  val path = url.substringBefore('?')
  if (!path.endsWith("/maxresdefault.jpg") && !path.endsWith("/sddefault.jpg")) return null
  return ytimgVariantRegex.replace(path, "hqdefault.jpg")
}
