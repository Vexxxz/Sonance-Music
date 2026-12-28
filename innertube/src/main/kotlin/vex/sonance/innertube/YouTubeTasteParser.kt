package vex.sonance.innertube

import vex.sonance.innertube.models.TasteSignals
import vex.sonance.innertube.models.response.NextResponse

/** Extracts genre and mood taste signals from a YouTube Music `next` response. */
internal object YouTubeTasteParser {
  private val MOOD_KEYWORDS =
    setOf(
      "chill",
      "relax",
      "relaxing",
      "workout",
      "fitness",
      "focus",
      "study",
      "party",
      "dance",
      "club",
      "sleep",
      "sad",
      "heartbreak",
      "happy",
      "feel good",
      "energetic",
      "energy",
      "romance",
      "romantic",
      "commute",
      "drive",
      "driving",
      "dark",
      "deep cuts",
      "familiar",
      "discover",
      "upbeat",
      "peaceful",
      "calm",
      "hype",
      "intense",
      "late night",
    )

  private val GENRE_KEYWORDS =
    setOf(
      "pop",
      "rock",
      "hip hop",
      "hip-hop",
      "rap",
      "r&b",
      "rnb",
      "soul",
      "indie",
      "alternative",
      "electronic",
      "edm",
      "metal",
      "punk",
      "jazz",
      "blues",
      "country",
      "folk",
      "classical",
      "latin",
      "reggae",
      "ambient",
      "acoustic",
      "lo-fi",
      "lofi",
      "k-pop",
      "kpop",
      "j-pop",
      "jpop",
      "soundtrack",
      "trap",
      "house",
      "techno",
      "funk",
      "disco",
      "synthwave",
      "afrobeats",
      "reggaeton",
      "heavy metal",
      "hard rock",
      "classic rock",
      "folk rock",
    )

  private val GENRE_MATCHERS = GENRE_KEYWORDS.map { keyword ->
    keyword to Regex("\\b${Regex.escape(keyword)}\\b")
  }

  private val MOOD_MATCHERS = MOOD_KEYWORDS.map { keyword ->
    keyword to Regex("\\b${Regex.escape(keyword)}\\b")
  }

  fun parse(videoId: String, response: NextResponse): TasteSignals {
    val extractedStrings = extractStrings(response)
    val genres = mutableListOf<String>()
    val moodTags = mutableListOf<String>()

    for (raw in extractedStrings) {
      val lower = raw.lowercase()
      var matched = false

      for ((genre, regex) in GENRE_MATCHERS) {
        if (lower == genre || regex.containsMatchIn(lower)) {
          genres.add(genre)
          matched = true
        }
      }

      for ((mood, regex) in MOOD_MATCHERS) {
        if (lower == mood || regex.containsMatchIn(lower)) {
          moodTags.add(mood)
          matched = true
        }
      }

      if (!matched && lower.length in 3..25 && !lower.contains("http")) {
        if (lower.contains("mix") || lower.contains("radio") || lower.contains("station")) {
          val cleaned = lower.replace("mix", "").replace("radio", "").replace("station", "").trim()
          if (cleaned.isNotBlank()) genres.add(cleaned)
        }
      }
    }

    return TasteSignals(
      videoId = videoId,
      genres = genres.distinct(),
      moodTags = moodTags.distinct(),
    )
  }

  private fun extractStrings(response: NextResponse): List<String> = buildList {
    val tabs =
      response.contents.singleColumnMusicWatchNextResultsRenderer
        ?.tabbedRenderer
        ?.watchNextTabbedResultsRenderer
        ?.tabs
        .orEmpty()

    for (tab in tabs) {
      val content = tab.tabRenderer.content ?: continue

      content.sectionListRenderer?.header?.chipCloudRenderer?.chips?.forEach { chip ->
        chip.chipCloudChipRenderer.text?.runs?.forEach { run ->
          if (run.text.isNotBlank()) add(run.text.trim())
        }
      }

      content.sectionListRenderer?.contents?.forEach { sectionContent ->
        sectionContent.musicShelfRenderer?.title?.runs?.forEach { run ->
          if (run.text.isNotBlank()) add(run.text.trim())
        }
        sectionContent.musicShelfRenderer?.contents?.forEach { shelfContent ->
          shelfContent.musicResponsiveListItemRenderer?.flexColumns?.forEach { flexCol ->
            flexCol.musicResponsiveListItemFlexColumnRenderer.text?.runs?.forEach { run ->
              if (run.text.isNotBlank()) add(run.text.trim())
            }
          }
        }
        sectionContent.musicCarouselShelfRenderer
          ?.header
          ?.musicCarouselShelfBasicHeaderRenderer
          ?.title
          ?.runs
          ?.forEach { run -> if (run.text.isNotBlank()) add(run.text.trim()) }
      }

      content.musicQueueRenderer?.header?.musicQueueHeaderRenderer?.subtitle?.runs?.forEach { run ->
        if (run.text.isNotBlank()) add(run.text.trim())
      }
    }
  }
}
