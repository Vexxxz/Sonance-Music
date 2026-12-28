package vex.sonance.app.canvas

import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import vex.sonance.innertube.NewPipeExtractor
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.models.YouTubeClient
import vex.sonance.innertube.models.response.PlayerResponse

/**
 * Resolves animated canvas video loops for tracks by locating the verified official music video on
 * YouTube and extracting a centered 5-second high-resolution clip.
 */
object YouTubeVideoCanvasProvider {
  private const val TAG = "YouTubeVideoCanvasProvider"
  private const val MIN_MATCH_SCORE = 85
  private const val MAX_DURATION_DIFF_SEC = 35L
  private const val CLIP_DURATION_MS = 5_000L
  private const val DEFAULT_VIDEO_DURATION_MS = 180_000L

  private val cache = ConcurrentHashMap<String, CanvasArtwork>()

  private val BRACKET_CONTENT_REGEX = Regex("""\s*[\(\[].*?[\)\]]\s*""")
  private val TRAILING_SUBTITLE_REGEX = Regex("""\s*[-|/].*""")
  private val NON_ALNUM_SPACE_REGEX = Regex("[^a-z0-9\\s]")

  private val NEGATIVE_KEYWORDS =
    listOf(
      "mashup",
      "mash up",
      "mash-up",
      "remix",
      "dj",
      "chillout",
      "slowed",
      "reverb",
      "speed up",
      "sped up",
      "nightcore",
      "bass boosted",
      "lofi",
      "lo-fi",
      "8d audio",
      "8d",
      "status",
      "short",
      "shorts",
      "tiktok",
      "reels",
      "cover",
      "reaction",
      "review",
      "bts",
      "behind the scenes",
      "making of",
      "teaser",
      "trailer",
      "promo",
      "karaoke",
      "instrumental",
      "lyrics",
      "lyric video",
      "lyrics video",
      "full audio",
      "audio only",
      "jukebox",
      "live performance",
      "concert",
      "unplugged",
      "acoustic",
      "dance cover",
      "choreography",
      "fan edit",
      "edit",
      "whatsapp status",
      "scene",
      "scenes",
      "dialogue",
      "movie scene",
      "episode",
      "audio",
      "visualizer",
      "visualiser",
      "visual",
      "official art track",
      "topic",
      "static",
      "testo",
      "letra",
      "paroles",
      "amv",
      "anime",
      "animatic",
      "animation",
      "ost",
      "soundtrack",
      "opening",
      "ending",
      "gameplay",
      "walkthrough",
      "parody",
      "tribute",
      "compilation",
    )

  private val DIRECT_CLIENTS =
    listOf(
      YouTubeClient.VISIONOS,
      YouTubeClient.TVHTML5,
      YouTubeClient.ANDROID_VR_1_65_10,
      YouTubeClient.ANDROID_VR_1_43_32,
    )

  private fun extractKeywords(text: String): List<String> {
    val tokens =
      text.lowercase(Locale.ROOT).split(' ').map { word ->
        word.trim().filter { it.isLetterOrDigit() }
      }
    return tokens.filter { it.length > 2 }.ifEmpty { tokens.filter { it.isNotEmpty() } }
  }

  private fun matchesCandidateArtist(
    itemTitle: String,
    itemArtists: List<String>,
    cleanArtist: String,
    artistKeywords: List<String>,
  ): Boolean {
    if (cleanArtist.isBlank()) return false
    if (itemArtists.isEmpty()) {
      return if (artistKeywords.size == 1) {
        Regex("""\b${Regex.escape(artistKeywords.first())}\b""").containsMatchIn(itemTitle)
      } else {
        artistKeywords.all { kw -> itemTitle.contains(kw) }
      }
    }

    val normTarget = cleanArtist.lowercase(Locale.ROOT).replace(NON_ALNUM_SPACE_REGEX, " ").trim()
    val targetWords = normTarget.split(' ').filter { it.isNotBlank() }

    return itemArtists.any { rawArtist ->
      val normA = rawArtist.replace(NON_ALNUM_SPACE_REGEX, " ").trim()
      if (normA == normTarget) return@any true
      if (targetWords.size == 1) return@any false
      val artistWords = normA.split(' ').filter { it.isNotBlank() }
      artistWords.containsAll(targetWords) || targetWords.containsAll(artistWords)
    }
  }

  private fun scoreCandidate(
    item: YTItem,
    cleanTitle: String,
    cleanArtist: String,
    titleKeywords: List<String>,
    artistKeywords: List<String>,
    durationSec: Long?,
  ): Pair<YTItem, Int>? {
    if (item.id.isBlank()) return null

    val itemTitle = item.title.lowercase(Locale.ROOT)
    val lowerCleanTitle = cleanTitle.lowercase(Locale.ROOT)
    val hasNegative = NEGATIVE_KEYWORDS.any { neg ->
      itemTitle.contains(neg) && !lowerCleanTitle.contains(neg)
    }
    if (hasNegative) return null

    val songItem = item as? SongItem
    val itemDuration = songItem?.duration
    if (durationSec != null && durationSec > 0 && itemDuration != null && itemDuration > 0) {
      if (abs(itemDuration - durationSec) > MAX_DURATION_DIFF_SEC) return null
    }

    val hasExactTitle =
      Regex("\\b${Regex.escape(lowerCleanTitle)}\\b").containsMatchIn(itemTitle)
    val matchedTitleKeywordsCount =
      titleKeywords.count { kw ->
        if (kw.length <= 4) Regex("\\b${Regex.escape(kw)}\\b").containsMatchIn(itemTitle)
        else itemTitle.contains(kw)
      }
    val titleMatches =
      when {
        hasExactTitle -> true
        titleKeywords.isEmpty() -> false
        titleKeywords.size <= 2 -> matchedTitleKeywordsCount == titleKeywords.size
        else -> matchedTitleKeywordsCount.toFloat() / titleKeywords.size >= 0.8f
      }
    if (!titleMatches) return null

    val itemArtists = songItem?.artists.orEmpty().map { it.name.lowercase(Locale.ROOT) }
    if (!matchesCandidateArtist(itemTitle, itemArtists, cleanArtist, artistKeywords)) return null

    val hasExplicitMvCue =
      itemTitle.contains("official music video") ||
        itemTitle.contains("official video") ||
        itemTitle.contains("official mv")
    val isOfficialVideo = hasExplicitMvCue || (songItem?.isVideoSong == true && hasExactTitle)
    if (!isOfficialVideo) return null

    var score = if (hasExactTitle) 50 else matchedTitleKeywordsCount * 15
    score +=
      when {
        itemTitle.contains("official music video") -> 40
        itemTitle.contains("official video") || itemTitle.contains("official mv") -> 35
        else -> 0
      }
    if (songItem?.isVideoSong == true) score += 30

    return if (score >= MIN_MATCH_SCORE) item to score else null
  }

  private suspend fun findOfficialVideoId(
    title: String,
    artist: String,
    durationSec: Long? = null,
  ): String? {
    val cleanTitle =
      title.replace(BRACKET_CONTENT_REGEX, " ").replace(TRAILING_SUBTITLE_REGEX, " ").trim()
    val cleanArtist =
      artist
        .split(',', '&', 'x', 'X', '/', ';')
        .firstOrNull()
        ?.replace(BRACKET_CONTENT_REGEX, " ")
        ?.trim() ?: artist.trim()

    val titleKeywords = extractKeywords(cleanTitle)
    val artistKeywords = extractKeywords(cleanArtist)
    val queries =
      listOf(
        "\"$cleanTitle\" \"$cleanArtist\" official music video",
        "\"$cleanTitle\" $cleanArtist official music video",
        "\"$cleanTitle\" $cleanArtist official video",
        "$cleanTitle $cleanArtist official music video",
      )

    for (query in queries) {
      try {
        val items =
          YouTube.search(query, YouTube.SearchFilter.FILTER_VIDEO).getOrNull()?.items.orEmpty()
        val best =
          items
            .mapNotNull {
              scoreCandidate(
                it,
                cleanTitle,
                cleanArtist,
                titleKeywords,
                artistKeywords,
                durationSec,
              )
            }
            .maxByOrNull { it.second }
            ?.first
        if (best != null) {
          Timber.tag(TAG).d("Found verified official video: '${best.title}' with id=${best.id}")
          return best.id
        }
      } catch (e: Exception) {
        Timber.tag(TAG).w(e, "Error searching for official video query: $query")
      }
    }
    return null
  }

  private fun selectBestVideoFormat(
    formats: List<PlayerResponse.StreamingData.Format>
  ): PlayerResponse.StreamingData.Format? =
    formats
      .filter { it.mimeType.contains("mp4", ignoreCase = true) && (it.height ?: 0) in 1080..1440 }
      .maxByOrNull { it.height ?: 0 }
      ?: formats.filter { (it.height ?: 0) in 1080..1440 }.maxByOrNull { it.height ?: 0 }
      ?: formats
        .filter { it.mimeType.contains("mp4", ignoreCase = true) && (it.height ?: 0) in 720..1079 }
        .maxByOrNull { it.height ?: 0 }
      ?: formats.filter { (it.height ?: 0) in 720..1079 }.maxByOrNull { it.height ?: 0 }
      ?: formats
        .filter { it.mimeType.contains("mp4", ignoreCase = true) }
        .maxByOrNull {
          it.height ?: 0
        }
      ?: formats.maxByOrNull { it.height ?: 0 }

  private suspend fun resolveDirectClientVideo(targetVideoId: String): Pair<String?, Long> {
    var totalDurationSec = 0L
    for (client in DIRECT_CLIENTS) {
      try {
        val response = YouTube.player(videoId = targetVideoId, client = client).getOrNull()
        val streamingData = response?.streamingData ?: continue

        if (totalDurationSec <= 0L) {
          totalDurationSec = response.videoDetails?.lengthSeconds?.toLongOrNull() ?: 0L
        }

        val formats =
          (streamingData.formats.orEmpty() + streamingData.adaptiveFormats).filter { format ->
            val isVideo = format.width != null || format.mimeType.startsWith("video/")
            isVideo && !format.url.isNullOrBlank()
          }

        val candidate = selectBestVideoFormat(formats)
        val url = candidate?.url
        if (!url.isNullOrBlank()) {
          Timber.tag(TAG)
            .d(
              "Found high quality (${candidate.height}p) stream via InnerTube (${client.clientName}) for $targetVideoId: $url"
            )
          return url to totalDurationSec
        }
      } catch (e: Exception) {
        Timber.tag(TAG)
          .w(e, "InnerTube client ${client.clientName} failed for targetVideoId: $targetVideoId")
      }
    }
    return null to totalDurationSec
  }

  private fun buildCanvasArtwork(
    title: String?,
    artist: String?,
    videoUrl: String,
    totalDurationSec: Long,
  ): CanvasArtwork {
    val totalDurationMs =
      if (totalDurationSec > 0) totalDurationSec * 1000L else DEFAULT_VIDEO_DURATION_MS
    val centerMs = totalDurationMs / 2
    val startMs = (centerMs - CLIP_DURATION_MS / 2).coerceAtLeast(0L)
    val endMs = (startMs + CLIP_DURATION_MS).coerceAtMost(totalDurationMs)

    return CanvasArtwork(
      name = title,
      artist = artist,
      videoUrl = videoUrl,
      animated = videoUrl,
      clipStartMs = startMs,
      clipEndMs = endMs,
    )
  }

  suspend fun getCanvasForVideo(
    videoId: String,
    title: String? = null,
    artist: String? = null,
    durationSec: Long? = null,
  ): CanvasArtwork? {
    if (videoId.isBlank() || videoId.length < 5) return null
    cache[videoId]?.let {
      return it
    }

    return withContext(Dispatchers.IO) {
      val targetVideoId =
        if (!title.isNullOrBlank()) {
          findOfficialVideoId(title, artist.orEmpty(), durationSec)
        } else {
          null
        } ?: return@withContext null

      Timber.tag(TAG)
        .d(
          "Resolving canvas stream for verified official targetVideoId: $targetVideoId (original: $videoId)"
        )

      var (videoUrl, totalDurationSec) = resolveDirectClientVideo(targetVideoId)

      if (videoUrl.isNullOrBlank()) {
        try {
          NewPipeExtractor.getVideoUrlAndDuration(targetVideoId)?.let { (url, dur) ->
            videoUrl = url
            if (totalDurationSec <= 0L) totalDurationSec = dur
            Timber.tag(TAG).d("Found video stream via NewPipe for $targetVideoId: $url")
          }
        } catch (e: Exception) {
          Timber.tag(TAG).w(e, "NewPipeExtractor failed for targetVideoId: $targetVideoId")
        }
      }

      val resolvedUrl = videoUrl
      if (resolvedUrl.isNullOrBlank()) {
        Timber.tag(TAG).w("No video stream found for canvas targetVideoId: $targetVideoId")
        return@withContext null
      }

      val artwork = buildCanvasArtwork(title, artist, resolvedUrl, totalDurationSec)
      cache[videoId] = artwork
      if (targetVideoId != videoId) {
        cache[targetVideoId] = artwork
      }
      artwork
    }
  }
}
