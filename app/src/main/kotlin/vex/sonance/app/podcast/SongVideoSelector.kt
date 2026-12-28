package vex.sonance.app.podcast

import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_ATV
import vex.sonance.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_OMV

enum class SongVideoKind(
  val priorityRank: Int,
  val label: String,
) {
  MUSIC_VIDEO(priorityRank = 1, label = "Music Video"),
  VISUALIZER(priorityRank = 2, label = "Visualizer"),
  LYRIC_VIDEO(priorityRank = 3, label = "Lyric Video"),
  AUDIO_FALLBACK(priorityRank = 4, label = "Audio"),
}

internal data class SongVideoCandidate(
  val videoId: String,
  val title: String,
  val artistNames: List<String>,
  val artistIds: List<String>,
  val durationSec: Int?,
  val musicVideoType: String?,
  val fromArtistPage: Boolean = false,
)

internal data class RankedSongVideoCandidate(
  val candidate: SongVideoCandidate,
  val kind: SongVideoKind,
  val score: Int,
)

/**
 * Ranks YouTube Music video candidates for Main Player playback in strict priority order:
 * 1) Official Music Video -> 2) Official Visualizer -> 3) Official Lyric Video -> 4) Official Audio,
 * rejecting third-party / fan / cover uploads that do not belong to the official singer channel.
 */
internal object SongVideoSelector {
  private val BRACKET_CONTENT_REGEX = Regex("""\s*[\(\[].*?[\)\]]\s*""")
  private val LEADING_FEAT_REGEX = Regex("""\b(feat\.?|ft\.?)\b.*$""", RegexOption.IGNORE_CASE)
  private val DIACRITIC_REGEX = Regex("\\p{Mn}+")
  private val NON_ALNUM_REGEX = Regex("[^a-z0-9\\s]")
  private val MULTI_SPACE_REGEX = Regex("\\s+")

  private val BANNED_VARIANT_CUES =
    listOf(
      "mashup",
      "mash up",
      "mash-up",
      "remix",
      "dj",
      "slowed",
      "reverb",
      "speed up",
      "sped up",
      "nightcore",
      "bass boosted",
      "8d audio",
      "8d",
      "karaoke",
      "instrumental",
      "cover",
      "reaction",
      "review",
      "live performance",
      "live at",
      "concert",
      "unplugged",
      "acoustic",
      "dance cover",
      "choreography",
      "fan edit",
      "fan made",
      "fanmade",
      "whatsapp status",
      "teaser",
      "trailer",
      "bts",
      "behind the scenes",
      "making of",
      "amv",
      "anime",
      "animatic",
      "gameplay",
      "parody",
      "tribute",
      "compilation",
      "1 hour",
      "10 hours",
      "loop",
      "shorts",
    )

  fun fromSongItem(item: SongItem, fromArtistPage: Boolean = false): SongVideoCandidate =
    SongVideoCandidate(
      videoId = item.id,
      title = item.title,
      artistNames = item.artists.map { it.name },
      artistIds = item.artists.mapNotNull { it.id },
      durationSec = item.duration,
      musicVideoType = item.musicVideoType,
      fromArtistPage = fromArtistPage,
    )

  fun cleanBaseTitle(rawTitle: String): String =
    rawTitle
      .replace(BRACKET_CONTENT_REGEX, " ")
      .replace(LEADING_FEAT_REGEX, " ")
      .replace(Regex("""\s+[-|/]\s+(?:official.*|music video.*|visualizer.*|lyric.*|audio.*)$""", RegexOption.IGNORE_CASE), "")
      .replace(MULTI_SPACE_REGEX, " ")
      .trim()

  fun normalizeText(raw: String): String {
    val decomposed = Normalizer.normalize(raw, Normalizer.Form.NFD)
    val stripped = DIACRITIC_REGEX.replace(decomposed, "")
    return stripped
      .lowercase(Locale.ROOT)
      .replace("&", " ")
      .replace(NON_ALNUM_REGEX, " ")
      .replace(MULTI_SPACE_REGEX, " ")
      .trim()
  }

  fun compactKey(raw: String): String = normalizeText(raw).replace(" ", "")

  fun isOfficialChannelNameMatch(
    channelName: String?,
    targetArtistNames: List<String>,
    allowTopicChannel: Boolean,
  ): Boolean {
    if (channelName.isNullOrBlank()) return false
    val normChannel = normalizeText(channelName)
    if (normChannel.isBlank()) return false
    val compactChannel = normChannel.replace(" ", "")

    if (allowTopicChannel && (normChannel == "release topic" || normChannel.endsWith(" topic"))) {
      val strippedTopic = normChannel.removeSuffix(" topic").trim()
      if (normChannel == "release topic") return true
      if (targetArtistNames.any { compactKey(it) == strippedTopic.replace(" ", "") && strippedTopic.isNotBlank() }) {
        return true
      }
    }

    val strippedVariants = buildSet {
      add(compactChannel)
      if (compactChannel.endsWith("vevo")) add(compactChannel.removeSuffix("vevo"))
      if (compactChannel.endsWith("official")) add(compactChannel.removeSuffix("official"))
      if (compactChannel.startsWith("official")) add(compactChannel.removePrefix("official"))
      if (compactChannel.endsWith("officialchannel")) add(compactChannel.removeSuffix("officialchannel"))
      if (compactChannel.endsWith("officialmusic")) add(compactChannel.removeSuffix("officialmusic"))
      if (compactChannel.endsWith("music")) add(compactChannel.removeSuffix("music"))
    }.filter { it.isNotBlank() }

    return targetArtistNames.any { artist ->
      val artistCompact = compactKey(artist)
      artistCompact.isNotBlank() && artistCompact in strippedVariants
    }
  }

  fun passesCandidatePreFilter(
    candidate: SongVideoCandidate,
    targetArtistNames: List<String>,
    officialChannelIds: Set<String>,
  ): Boolean {
    if (candidate.fromArtistPage) return true
    if (candidate.artistIds.any { it in officialChannelIds }) return true
    if (candidate.artistNames.any {
        isOfficialChannelNameMatch(it, targetArtistNames, allowTopicChannel = true)
      }
    ) {
      return true
    }
    return false
  }

  fun isVerifiedPlayerUploader(
    channelId: String?,
    author: String?,
    videoMusicType: String?,
    candidate: SongVideoCandidate,
    kind: SongVideoKind,
    targetArtistNames: List<String>,
    officialChannelIds: Set<String>,
  ): Boolean {
    if (!channelId.isNullOrBlank() && channelId in officialChannelIds) return true
    if (
      isOfficialChannelNameMatch(
        channelName = author,
        targetArtistNames = targetArtistNames,
        allowTopicChannel = (kind == SongVideoKind.AUDIO_FALLBACK),
      )
    ) {
      return true
    }

    // YouTube Music assigns OMV only to verified catalog music videos (e.g., an official label channel)
    // when the video metadata directly references the official artist browseId.
    val isOmv =
      videoMusicType == MUSIC_VIDEO_TYPE_OMV || candidate.musicVideoType == MUSIC_VIDEO_TYPE_OMV
    if (kind == SongVideoKind.MUSIC_VIDEO && isOmv) {
      if (candidate.fromArtistPage) return true
      if (candidate.artistIds.any { it in officialChannelIds }) return true
      if (candidate.artistNames.any {
          isOfficialChannelNameMatch(it, targetArtistNames, allowTopicChannel = false)
        }
      ) {
        return true
      }
    }
    return false
  }

  fun classifyKind(
    candidateTitle: String,
    requestedBaseTitle: String,
    musicVideoType: String?,
    uploaderAuthor: String? = null,
  ): SongVideoKind {
    val normReqBase = normalizeText(requestedBaseTitle)
    val rawLower = candidateTitle.lowercase(Locale.ROOT)
    // Inspect extra qualifiers outside the requested song's own base title so a track literally
    // named "Lyrics" doesn't classify "Lyrics (Official Music Video)" as a lyric video.
    val cueSurface =
      if (normReqBase.isNotBlank()) {
        rawLower.replace(normReqBase, " ")
      } else {
        rawLower
      }

    if (cueSurface.contains("visualizer") || cueSurface.contains("visualiser")) {
      return SongVideoKind.VISUALIZER
    }

    val hasLyricCue =
      cueSurface.contains("lyric video") ||
        cueSurface.contains("lyrics video") ||
        cueSurface.contains("official lyric") ||
        cueSurface.contains("official lyrics") ||
        Regex("""[\(\[\-|/]\s*lyrics?\b""").containsMatchIn(cueSurface) ||
        Regex("""\blyrics?\s*[\)\]]""").containsMatchIn(cueSurface) ||
        Regex("""\blyrics?\s+video\b""").containsMatchIn(cueSurface)
    if (hasLyricCue) {
      return SongVideoKind.LYRIC_VIDEO
    }

    val normAuthor = uploaderAuthor?.let(::normalizeText).orEmpty()
    val hasTopicAuthor = normAuthor.endsWith(" topic") || normAuthor == "release topic"
    val hasAudioCue =
      cueSurface.contains("official audio") ||
        cueSurface.contains("audio only") ||
        cueSurface.contains("full audio") ||
        Regex("""[\(\[\-|/]\s*audio\b""").containsMatchIn(cueSurface) ||
        Regex("""\baudio\s*[\)\]]""").containsMatchIn(cueSurface)
    if (hasAudioCue || musicVideoType == MUSIC_VIDEO_TYPE_ATV || hasTopicAuthor) {
      return SongVideoKind.AUDIO_FALLBACK
    }

    return SongVideoKind.MUSIC_VIDEO
  }

  fun rankCandidates(
    candidates: List<SongVideoCandidate>,
    requestedTitle: String,
    targetArtistNames: List<String>,
    officialChannelIds: Set<String>,
    requestedDurationSec: Long?,
  ): List<RankedSongVideoCandidate> {
    if (targetArtistNames.isEmpty() && officialChannelIds.isEmpty()) return emptyList()

    val cleanReqTitle = cleanBaseTitle(requestedTitle).ifBlank { requestedTitle.trim() }
    val normReqTitle = normalizeText(cleanReqTitle)
    if (normReqTitle.isBlank()) return emptyList()

    val reqWords =
      normReqTitle.split(' ').filter { it.length > 2 }.ifEmpty { normReqTitle.split(' ').filter { it.isNotBlank() } }
    val rawReqLower = requestedTitle.lowercase(Locale.ROOT)

    return candidates
      .distinctBy { it.videoId }
      .mapNotNull { candidate ->
        if (candidate.videoId.isBlank()) return@mapNotNull null

        val rawTitleLower = candidate.title.lowercase(Locale.ROOT)
        val hasBanned =
          BANNED_VARIANT_CUES.any { cue ->
            rawTitleLower.contains(cue) && !rawReqLower.contains(cue)
          }
        if (hasBanned) return@mapNotNull null

        if (!passesCandidatePreFilter(candidate, targetArtistNames, officialChannelIds)) {
          return@mapNotNull null
        }

        val kind =
          classifyKind(
            candidateTitle = candidate.title,
            requestedBaseTitle = cleanReqTitle,
            musicVideoType = candidate.musicVideoType,
          )

        val candDur = candidate.durationSec?.toLong()
        if (requestedDurationSec != null && requestedDurationSec > 0L && candDur != null && candDur > 0L) {
          val maxDiff = if (kind == SongVideoKind.MUSIC_VIDEO) 60L else 25L
          if (abs(candDur - requestedDurationSec) > maxDiff) return@mapNotNull null
        }

        val candCleanNorm = normalizeText(cleanBaseTitle(candidate.title))
        val candFullNorm = normalizeText(candidate.title)
        val hasExactTitle =
          candCleanNorm == normReqTitle ||
            Regex("""\b${Regex.escape(normReqTitle)}\b""").containsMatchIn(candFullNorm)

        val matchedWords =
          reqWords.count { word ->
            if (word.length <= 4) Regex("""\b${Regex.escape(word)}\b""").containsMatchIn(candFullNorm)
            else candFullNorm.contains(word)
          }
        val titleMatches =
          when {
            hasExactTitle -> true
            reqWords.isEmpty() -> false
            reqWords.size <= 2 -> matchedWords == reqWords.size
            else -> matchedWords.toFloat() / reqWords.size >= 0.8f
          }
        if (!titleMatches) return@mapNotNull null

        var score = if (hasExactTitle) 60 else matchedWords * 15
        if (candidate.fromArtistPage) score += 45
        if (candidate.artistIds.any { it in officialChannelIds }) score += 50
        if (
          candidate.artistNames.any {
            isOfficialChannelNameMatch(it, targetArtistNames, allowTopicChannel = (kind == SongVideoKind.AUDIO_FALLBACK))
          }
        ) {
          score += 40
        }

        score +=
          when (kind) {
            SongVideoKind.MUSIC_VIDEO -> {
              var bonus = 0
              if (rawTitleLower.contains("official music video")) bonus += 40
              else if (rawTitleLower.contains("official mv") || rawTitleLower.contains("official video")) bonus += 32
              else if (rawTitleLower.contains("music video")) bonus += 24
              if (candidate.musicVideoType == MUSIC_VIDEO_TYPE_OMV) bonus += 35
              bonus
            }
            SongVideoKind.VISUALIZER -> if (rawTitleLower.contains("official")) 30 else 18
            SongVideoKind.LYRIC_VIDEO -> if (rawTitleLower.contains("official")) 30 else 18
            SongVideoKind.AUDIO_FALLBACK -> if (rawTitleLower.contains("official audio")) 25 else 15
          }

        if (requestedDurationSec != null && requestedDurationSec > 0L && candDur != null && candDur > 0L) {
          val diff = abs(candDur - requestedDurationSec)
          if (diff <= 10L) score += 20
          else if (diff <= 20L) score += 10
        }

        RankedSongVideoCandidate(candidate = candidate, kind = kind, score = score)
      }
      .sortedWith(compareBy<RankedSongVideoCandidate> { it.kind.priorityRank }.thenByDescending { it.score })
  }
}
