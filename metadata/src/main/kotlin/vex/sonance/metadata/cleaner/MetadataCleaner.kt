package vex.sonance.metadata.cleaner

import vex.sonance.metadata.models.CleanedMetadata
import vex.sonance.metadata.models.VersionInfo

/**
 * Multi-stage cleaner that strips video/channel junk, extracts featured artists and version
 * suffixes, and normalizes track titles and artist names for lyrics/metadata matching.
 */
object MetadataCleaner {
  private val SMART_SINGLE_QUOTES_REGEX = Regex("[‘’´`]")
  private val SMART_DOUBLE_QUOTES_REGEX = Regex("[“”]")
  private val EMOJI_SYMBOLS_REGEX = Regex("[\\p{So}\\p{Cn}]")
  private val ARTIST_TITLE_SPLIT_REGEX = Regex("""\s+-\s+""")
  private val RIGHT_SIDE_JUNK_REGEX =
    Regex(
      """(?i)\b(official\s+video|official\s+music\s+video|official\s+audio|music\s+video|lyric\s+video|lyrics\s+video|official\s+visualizer|visualizer|video|audio|mv|pv|hd|hq|4k|1080p|720p|60fps|uhd)\b"""
    )
  private val PIPE_JUNK_REGEX = Regex("""\s*(?:\||//)\s*(.*)$""")
  private val PIPE_JUNK_KEYWORDS_REGEX =
    Regex(
      """\b(official|video|visualizer|audio|mv|pv|lyrics?|remaster|hd|4k)\b""",
      RegexOption.IGNORE_CASE,
    )
  private val HASHTAG_REGEX = Regex("""\s*#\w+""")
  private val BRACKET_REGEX = Regex("""(\(([^()]*)\)|\[([^\[\]]*)\]|【([^【】]*)】|「([^「」]*)」)""")
  private val BRACKET_FEAT_REGEX =
    Regex("""^(?:feat\.?|ft\.?|featuring)\s+(.+)$""", RegexOption.IGNORE_CASE)
  private val INLINE_FEAT_REGEX =
    Regex("""(?:\s+|^)(?:feat\.?|ft\.?|featuring)\s+([^()\[\]\-|]+)""", RegexOption.IGNORE_CASE)
  private val CAMEL_CASE_BOUNDARY_REGEX = Regex("(?<=[a-z])(?=[A-Z])")
  private val MULTI_SPACE_REGEX = Regex("""\s+""")
  private val BRACKET_PREFIXES = listOf("(", "[", "【", "「")

  fun clean(rawTitle: String, rawArtist: String = ""): CleanedMetadata {
    val sanitizedTitle = sanitizeUnicode(rawTitle)
    val sanitizedArtist = sanitizeUnicode(rawArtist)

    val titleArtistSplit = splitArtistTitle(sanitizedTitle, sanitizedArtist)
    val workingTitle = titleArtistSplit.title
    val rawWorkingArtist = titleArtistSplit.artist.takeIf { it.isNotBlank() } ?: sanitizedArtist

    val extraction = extractTagsAndVersions(workingTitle)
    val scrubbedArtist = scrubChannelJunk(rawWorkingArtist)
    val (primaryArtist, splitFeatured) = splitArtists(scrubbedArtist)
    val allFeatured =
      (extraction.featuredArtists + splitFeatured).distinct().filter {
        it.isNotBlank() && !it.equals(primaryArtist, ignoreCase = true)
      }

    return CleanedMetadata(
      rawTitle = rawTitle,
      rawArtist = rawArtist,
      cleanTitle = normalizeTitle(extraction.cleanedTitle),
      primaryArtist = primaryArtist,
      cleanArtist = scrubbedArtist.ifBlank { primaryArtist },
      featuredArtists = allFeatured,
      version = extraction.version,
      junkTags = extraction.junkTags,
    )
  }

  private fun sanitizeUnicode(input: String): String =
    input
      .replace("&amp;", "&")
      .replace("&quot;", "\"")
      .replace("&apos;", "'")
      .replace("&#39;", "'")
      .replace("&lt;", "<")
      .replace("&gt;", ">")
      .replace(SMART_SINGLE_QUOTES_REGEX, "'")
      .replace(SMART_DOUBLE_QUOTES_REGEX, "\"")
      .replace(EMOJI_SYMBOLS_REGEX, "")
      .trim()

  private data class TitleArtistSplit(val title: String, val artist: String)

  private fun splitArtistTitle(title: String, artist: String): TitleArtistSplit {
    val parts = title.split(ARTIST_TITLE_SPLIT_REGEX)
    if (parts.size < 2) return TitleArtistSplit(title, artist)

    val potentialArtist = parts[0].trim()
    val potentialTitle = parts.drop(1).joinToString(" - ").trim()
    if (potentialTitle.isBlank()) return TitleArtistSplit(title, artist)

    val isRightSideVersionOrJunk =
      BRACKET_PREFIXES.any { potentialTitle.startsWith(it) } ||
        extractTagsAndVersions(potentialTitle).cleanedTitle.isBlank() ||
        CleanerRules.VERSION_PATTERNS.any { it.first.matches(potentialTitle) } ||
        CleanerRules.JUNK_PATTERNS.any { it.matches(potentialTitle) } ||
        RIGHT_SIDE_JUNK_REGEX.matches(potentialTitle)

    if (isRightSideVersionOrJunk) return TitleArtistSplit(title, artist)
    if (artist.isBlank()) return TitleArtistSplit(potentialTitle, potentialArtist)

    val matchesKnownArtist =
      potentialArtist.contains(artist, ignoreCase = true) ||
        artist.contains(potentialArtist, ignoreCase = true) ||
        artist.contains("Topic", ignoreCase = true) ||
        artist.contains("VEVO", ignoreCase = true)

    return if (matchesKnownArtist) {
      TitleArtistSplit(potentialTitle, potentialArtist)
    } else {
      TitleArtistSplit(title, artist)
    }
  }

  private data class TagExtractionResult(
    val cleanedTitle: String,
    val junkTags: List<String>,
    val featuredArtists: List<String>,
    val version: VersionInfo?,
  )

  private fun extractTagsAndVersions(title: String): TagExtractionResult {
    val junkTags = mutableListOf<String>()
    val featuredArtists = mutableListOf<String>()

    var workingTitle = stripTrailingPipeJunk(title, junkTags)
    workingTitle = stripHashtags(workingTitle, junkTags)

    val (afterBrackets, detectedVersion) =
      extractBracketTags(workingTitle, junkTags, featuredArtists)
    workingTitle = extractInlineFeaturing(afterBrackets, featuredArtists)

    return TagExtractionResult(
      cleanedTitle = workingTitle.trim(),
      junkTags = junkTags,
      featuredArtists = featuredArtists,
      version = detectedVersion,
    )
  }

  private fun stripTrailingPipeJunk(title: String, junkTags: MutableList<String>): String {
    val pipeMatch = PIPE_JUNK_REGEX.find(title) ?: return title
    val trailing = pipeMatch.groupValues[1].trim()
    val isJunk =
      CleanerRules.JUNK_PATTERNS.any { it.containsMatchIn(trailing) } ||
        PIPE_JUNK_KEYWORDS_REGEX.containsMatchIn(trailing)
    if (!isJunk) return title

    junkTags.add(trailing)
    return title.substring(0, pipeMatch.range.first).trim()
  }

  private fun stripHashtags(title: String, junkTags: MutableList<String>): String {
    HASHTAG_REGEX.findAll(title).forEach { junkTags.add(it.value.trim()) }
    return title.replace(HASHTAG_REGEX, "").trim()
  }

  private fun extractBracketTags(
    title: String,
    junkTags: MutableList<String>,
    featuredArtists: MutableList<String>,
  ): Pair<String, VersionInfo?> {
    var workingTitle = title
    var version: VersionInfo? = null

    for (match in BRACKET_REGEX.findAll(title).toList()) {
      val fullMatch = match.value
      val content =
        (match.groups[2]?.value
            ?: match.groups[3]?.value
            ?: match.groups[4]?.value
            ?: match.groups[5]?.value)
          .orEmpty()
          .trim()

      val featMatch = BRACKET_FEAT_REGEX.find(content)
      if (featMatch != null) {
        val splitFeat = splitArtists(featMatch.groupValues[1].trim())
        featuredArtists.add(splitFeat.first)
        featuredArtists.addAll(splitFeat.second)
        workingTitle = workingTitle.replaceFirst(fullMatch, " ")
        continue
      }

      val matchedVersion =
        CleanerRules.VERSION_PATTERNS.firstOrNull { (pattern, _) ->
            pattern.containsMatchIn(content)
          }
          ?.let { (_, versionType) -> VersionInfo(versionType, content) }
      if (matchedVersion != null) {
        if (version == null) version = matchedVersion
        workingTitle = workingTitle.replaceFirst(fullMatch, " ")
        continue
      }

      val isJunk =
        CleanerRules.JUNK_PATTERNS.any {
          it.containsMatchIn(fullMatch) || it.containsMatchIn(content)
        }
      if (isJunk) {
        junkTags.add(content.ifBlank { fullMatch })
        workingTitle = workingTitle.replaceFirst(fullMatch, " ")
      }
    }

    return workingTitle to version
  }

  private fun extractInlineFeaturing(
    title: String,
    featuredArtists: MutableList<String>,
  ): String {
    val inlineFeatMatch = INLINE_FEAT_REGEX.find(title) ?: return title
    val splitFeat = splitArtists(inlineFeatMatch.groupValues[1].trim())
    featuredArtists.add(splitFeat.first)
    featuredArtists.addAll(splitFeat.second)
    return title.removeRange(inlineFeatMatch.range).trim()
  }

  private fun scrubChannelJunk(artist: String): String {
    var cleaned = artist.trim()
    cleaned =
      when {
        cleaned.endsWith("- Topic", ignoreCase = true) ->
          cleaned.substring(0, cleaned.length - 7).trim()
        cleaned.endsWith(" - Topic", ignoreCase = true) ->
          cleaned.substring(0, cleaned.length - 8).trim()
        else -> cleaned
      }

    if (cleaned.endsWith("VEVO", ignoreCase = true)) {
      cleaned = splitCamelCase(cleaned.substring(0, cleaned.length - 4).trim())
    }

    cleaned =
      when {
        cleaned.endsWith(" Records", ignoreCase = true) ->
          cleaned.removeSuffix(" Records").removeSuffix(" records").trim()
        cleaned.endsWith(" Official", ignoreCase = true) ->
          cleaned.removeSuffix(" Official").removeSuffix(" official").trim()
        else -> cleaned
      }

    return cleaned.trim()
  }

  private fun splitCamelCase(text: String): String {
    if (text.contains(" ") || text.all { it.isUpperCase() } || text.all { it.isLowerCase() }) {
      return text
    }
    return text.replace(CAMEL_CASE_BOUNDARY_REGEX, " ")
  }

  private fun splitArtists(artistString: String): Pair<String, List<String>> {
    if (artistString.isBlank()) return "" to emptyList()

    val tokens =
      CleanerRules.ARTIST_SEPARATORS.fold(listOf(artistString)) { acc, sep ->
        acc.flatMap { it.split(sep) }
      }
    val cleanedArtists = tokens.map { it.trim() }.filter { it.isNotBlank() }
    return if (cleanedArtists.isEmpty()) {
      "" to emptyList()
    } else {
      cleanedArtists.first() to cleanedArtists.drop(1)
    }
  }

  private fun normalizeTitle(title: String): String =
    title.replace(MULTI_SPACE_REGEX, " ").trim().trimEnd('-', '–', '—', '|', '/').trim()
}
