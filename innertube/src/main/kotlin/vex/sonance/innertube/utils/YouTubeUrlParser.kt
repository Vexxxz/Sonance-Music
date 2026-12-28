package vex.sonance.innertube.utils

import vex.sonance.innertube.models.WatchEndpoint

/** Parses YouTube and YouTube Music URLs into video or artist identifiers and [WatchEndpoint]s. */
object YouTubeUrlParser {
  /** Represents the type of YouTube link parsed. */
  sealed class ParsedUrl {
    abstract val id: String

    data class Video(override val id: String) : ParsedUrl()

    data class Artist(override val id: String) : ParsedUrl()
  }

  private val VIDEO_URL_PATTERNS =
    listOf(
      Regex("""(?:https?://)?(?:www\.)?(?:music\.)?youtube\.com/watch\?.*v=([a-zA-Z0-9_-]{11})"""),
      Regex("""(?:https?://)?(?:www\.)?(?:music\.)?youtube\.com/watch\?v=([a-zA-Z0-9_-]{11})"""),
      Regex("""(?:https?://)?youtu\.be/([a-zA-Z0-9_-]{11})"""),
      Regex("""(?:https?://)?(?:www\.)?youtube\.com/shorts/([a-zA-Z0-9_-]{11})"""),
    )

  private val ARTIST_URL_PATTERNS =
    listOf(
      Regex("""(?:https?://)?(?:www\.)?music\.youtube\.com/channel/([a-zA-Z0-9_-]+)"""),
      Regex("""(?:https?://)?(?:www\.)?music\.youtube\.com/browse/(MPRE[a-zA-Z0-9_-]+)"""),
    )

  /** Checks whether [text] matches a supported YouTube URL. */
  fun isYouTubeUrl(text: String): Boolean = parse(text) != null

  /** Parses [url] into a [ParsedUrl], or returns `null` if it does not match a supported URL. */
  fun parse(url: String): ParsedUrl? {
    val trimmedUrl = url.trim()

    VIDEO_URL_PATTERNS.firstNotNullOfOrNull { pattern ->
        pattern.find(trimmedUrl)?.groupValues?.getOrNull(1)
      }
      ?.let { videoId ->
        return ParsedUrl.Video(videoId)
      }

    if (trimmedUrl.contains("music.youtube.com")) {
      ARTIST_URL_PATTERNS.firstNotNullOfOrNull { pattern ->
          pattern.find(trimmedUrl)?.groupValues?.getOrNull(1)
        }
        ?.let { artistId ->
          return ParsedUrl.Artist(artistId)
        }
    }

    return null
  }

  /** Extracts the video ID from [url], or `null` if it is not a video URL. */
  fun extractVideoId(url: String): String? = (parse(url) as? ParsedUrl.Video)?.id

  /** Creates a [WatchEndpoint] from a YouTube video [url], or `null` if invalid. */
  fun createWatchEndpoint(url: String): WatchEndpoint? =
    extractVideoId(url)?.let { videoId -> WatchEndpoint(videoId = videoId) }
}
