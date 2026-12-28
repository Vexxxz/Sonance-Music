/*
 * EchoMusic (2026)
 * © Chartreux Westia — github.com/koiverse
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package vex.sonance.app.spotify

import java.text.Normalizer
import kotlin.math.abs
import vex.sonance.app.spotify.models.SpotifyImage
import vex.sonance.app.spotify.models.SpotifyPlaylist
import vex.sonance.app.spotify.models.SpotifyTrack

/**
 * Utility object for creating search queries and scoring YouTube Music candidates against Spotify
 * track metadata.
 */
object SpotifyMapper {
  private val FEAT_PATTERN = Regex("\\(feat\\..*?\\)")
  private val FT_PATTERN = Regex("\\(ft\\..*?\\)")
  private val BRACKET_PATTERN = Regex("\\[.*?]")
  private val REMASTER_PATTERN = Regex("\\(.*?remaster.*?\\)", RegexOption.IGNORE_CASE)
  private val REMIX_PATTERN = Regex("\\(.*?remix.*?\\)", RegexOption.IGNORE_CASE)
  private val DIACRITICS_PATTERN = Regex("\\p{InCombiningDiacriticalMarks}+")
  private val NON_ALNUM_PATTERN = Regex("[^a-z0-9\\s]")
  private val MULTI_SPACE_PATTERN = Regex("\\s+")
  private val ARTIST_SPLIT_PATTERN =
    Regex(
      """(?i)(?:\s*,\s*|\s*&\s*|\s+×\s+|\s+x\s+|\bfeat\.?\b|\bft\.?\b|\bfeaturing\b|\bwith\b|\s*/\s*)"""
    )
  private val TOPIC_SUFFIX_PATTERN = Regex("""(?i)\s*-\s*topic$""")
  private val SPEED_UP_PATTERN =
    Regex("\\b(speed\\s*up|sped\\s*up|nightcore|tiktok\\s*edit)\\b", RegexOption.IGNORE_CASE)
  private val SLOWED_PATTERN =
    Regex("\\b(slowed|daycore|slowcore|reverb|reverbed)\\b", RegexOption.IGNORE_CASE)
  private val INSTRUMENTAL_KARAOKE_PATTERN =
    Regex("\\b(instrumental|karaoke|minus\\s*one|backing\\s*track)\\b", RegexOption.IGNORE_CASE)
  private val COVER_PATTERN =
    Regex("\\b(cover|covered\\s+by)\\b", RegexOption.IGNORE_CASE)
  private val ALTERNATE_EDIT_PATTERN =
    Regex("\\b(remix|rmx|mashup|bootleg|8d\\s*audio|live\\s+at|acoustic)\\b", RegexOption.IGNORE_CASE)
  private val RENDITION_QUALIFIER_WORDS =
    setOf(
      "speed",
      "sped",
      "up",
      "slowed",
      "reverb",
      "reverbed",
      "nightcore",
      "daycore",
      "slowcore",
      "remix",
      "rmx",
      "edit",
      "tiktok",
      "version",
      "ver",
      "cover",
      "instrumental",
      "acoustic",
      "live",
      "remaster",
      "remastered",
      "explicit",
      "clean",
      "feat",
      "ft",
      "featuring",
      "audio",
      "video",
      "official",
      "lyric",
      "lyrics",
      "mashup",
      "x",
      "vs",
      "dj",
    )

  private const val NORM_CACHE_MAX_SIZE = 256
  private const val EARLY_EXIT_THRESHOLD = 0.95

  private val normalizeCache =
    object : LinkedHashMap<String, String>(NORM_CACHE_MAX_SIZE, 0.75f, true) {
      override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
        size > NORM_CACHE_MAX_SIZE
    }

  private val bigramCache =
    object : LinkedHashMap<String, Set<String>>(NORM_CACHE_MAX_SIZE, 0.75f, true) {
      override fun removeEldestEntry(
        eldest: MutableMap.MutableEntry<String, Set<String>>?
      ): Boolean = size > NORM_CACHE_MAX_SIZE
    }

  /** Pre-computed normalized data and bigrams reused across multiple candidate comparisons. */
  data class PrecomputedTrack(
    val normalizedTitle: String,
    val titleBigrams: Set<String>,
    val normalizedArtist: String,
    val artistBigrams: Set<String>,
    val durationMs: Int,
  )

  /** Builds a YouTube search query from a Spotify track's top two artists and title. */
  fun buildSearchQuery(track: SpotifyTrack): String {
    val artists = track.artists.take(2).joinToString(" ") { it.name }.trim()
    return if (artists.isEmpty()) track.name else "$artists ${track.name}"
  }

  /**
   * Builds a cleaner fallback query using core title words (stripped of remix/edit parentheses) +
   * artist when the exact Spotify title yields noisy or zero YouTube matches.
   */
  fun buildCoreSearchQuery(track: SpotifyTrack): String {
    val core = coreTitleWords(track.name).joinToString(" ").trim()
    val artists = track.artists.take(2).joinToString(" ") { it.name }.trim()
    return listOf(artists, core.ifBlank { track.name }).filter { it.isNotBlank() }.joinToString(" ")
  }

  /** Returns the best thumbnail URL from a Spotify playlist, preferring medium resolution. */
  fun getPlaylistThumbnail(playlist: SpotifyPlaylist): String? = pickMediumImage(playlist.images)

  /** Returns the best thumbnail URL from a Spotify track's album art. */
  fun getTrackThumbnail(track: SpotifyTrack): String? = track.album?.images?.let(::pickMediumImage)

  private fun pickMediumImage(images: List<SpotifyImage>): String? =
    images.firstOrNull { it.width in 200..400 }?.url ?: images.firstOrNull()?.url

  /** Pre-computes normalized title/artist and bigrams once for scoring multiple candidates. */
  fun precompute(
    title: String,
    artist: String,
    durationMs: Int,
  ): PrecomputedTrack {
    val normTitle = cachedNormalize(title)
    val normArtist = cachedNormalize(artist)
    return PrecomputedTrack(
      normalizedTitle = normTitle,
      titleBigrams = cachedBigrams(normTitle),
      normalizedArtist = normArtist,
      artistBigrams = cachedBigrams(normArtist),
      durationMs = durationMs,
    )
  }

  /** Computes a match confidence score (0.0 - 1.0) using title, artist, and duration similarity. */
  fun matchScore(
    spotifyTitle: String,
    spotifyArtist: String,
    spotifyDurationMs: Int,
    candidateTitle: String,
    candidateArtist: String,
    candidateDurationSec: Int?,
  ): Double =
    matchScorePrecomputed(
      precomputed = precompute(spotifyTitle, spotifyArtist, spotifyDurationMs),
      candidateTitle = candidateTitle,
      candidateArtist = candidateArtist,
      candidateDurationSec = candidateDurationSec,
    )

  /** Scores a candidate against pre-computed Spotify track data. */
  fun matchScorePrecomputed(
    precomputed: PrecomputedTrack,
    candidateTitle: String,
    candidateArtist: String,
    candidateDurationSec: Int?,
  ): Double {
    val normCandidateTitle = cachedNormalize(candidateTitle)
    val normCandidateArtist = cachedNormalize(candidateArtist)

    val titleScore =
      bigramSimilarity(
        precomputed.normalizedTitle,
        precomputed.titleBigrams,
        normCandidateTitle,
        cachedBigrams(normCandidateTitle),
      )
    val artistScore =
      bigramSimilarity(
        precomputed.normalizedArtist,
        precomputed.artistBigrams,
        normCandidateArtist,
        cachedBigrams(normCandidateArtist),
      )
    val durationScore = durationScore(precomputed.durationMs, candidateDurationSec)
    return titleScore * 0.45 + artistScore * 0.35 + durationScore * 0.20
  }

  /** Threshold above which a match is strong enough to skip remaining candidates. */
  fun earlyExitThreshold(): Double = EARLY_EXIT_THRESHOLD

  /**
   * Returns true when [candidateTitle] shares enough of the core title with [spotifyTitle],
   * preventing same-artist mismatches (e.g. "NO (TikTok Edit) - Remix" vs "Esta No Esta").
   */
  fun hasAcceptableTitleMatch(
    spotifyTitle: String,
    candidateTitle: String,
    candidateArtist: String = "",
    spotifyArtist: String = "",
  ): Boolean {
    val normSpotify = cachedNormalize(spotifyTitle)
    val normCandidate = cachedNormalize(candidateTitle)
    if (normSpotify == normCandidate) return true

    val titleBigramScore =
      bigramSimilarity(
        normSpotify,
        cachedBigrams(normSpotify),
        normCandidate,
        cachedBigrams(normCandidate),
      )

    val wantCore = coreTitleWords(spotifyTitle)
    val gotCore = coreTitleWords(candidateTitle).toSet()
    if (wantCore.isEmpty() || gotCore.isEmpty()) return titleBigramScore >= 0.45

    val matchedCount = wantCore.count { it in gotCore }
    if (wantCore.size == 1) {
      val artistWords = (coreTitleWords(candidateArtist) + coreTitleWords(spotifyArtist)).toSet()
      val extraMeaningfulWords =
        gotCore.filterNot { word ->
          word in wantCore || word in artistWords || word.all(Char::isDigit)
        }
      return matchedCount == 1 && (extraMeaningfulWords.isEmpty() || titleBigramScore >= 0.72)
    }

    if (titleBigramScore >= 0.60) return true
    val coreCoverage = matchedCount.toDouble() / wantCore.size.toDouble()
    return coreCoverage >= 0.60 || (coreCoverage >= 0.50 && titleBigramScore >= 0.55)
  }

  /**
   * Strictly checks artist identity between [wantedArtist] and [candidateArtist]. Single-word,
   * single-syllable, and single-letter artist names (e.g. "V", "IU", "Jo", "Sia") require exact
   * normalized equality with zero substring or fuzzy matching.
   */
  fun hasAcceptableArtistMatch(
    wantedArtist: String,
    candidateArtist: String,
    candidateTitle: String = "",
  ): Boolean {
    if (wantedArtist.isBlank()) return true
    val wantedList = (listOf(wantedArtist) + splitArtistNames(wantedArtist)).distinct()
    val candidateList =
      if (candidateArtist.isBlank()) emptyList()
      else (listOf(candidateArtist) + splitArtistNames(candidateArtist)).distinct()
    return hasAcceptableArtistsMatch(wantedList, candidateList, candidateTitle)
  }

  /**
   * Structured overload comparing individual artist entries directly (preserving multi-token names
   * like "Tyler, The Creator" while splitting combined strings cleanly).
   */
  fun hasAcceptableArtistsMatch(
    wantedArtists: List<String>,
    candidateArtists: List<String>,
    candidateTitle: String = "",
  ): Boolean {
    val wantedEntries = expandArtistEntries(wantedArtists)
    if (wantedEntries.isEmpty()) return true

    val candidateEntries = expandArtistEntries(candidateArtists)
    if (candidateEntries.any { cand -> wantedEntries.any { want -> isSingleArtistMatch(want, cand) } }) {
      return true
    }

    // For video uploads formatted as "Artist - Song Title", inspect only the explicit artist prefix.
    if (" - " in candidateTitle) {
      val prefixEntries = expandArtistEntries(listOf(candidateTitle.substringBefore(" - ")))
      if (prefixEntries.any { cand -> wantedEntries.any { want -> isSingleArtistMatch(want, cand) } }) {
        return true
      }
    }

    return false
  }

  fun splitArtistNames(raw: String): List<String> =
    raw
      .split(ARTIST_SPLIT_PATTERN)
      .map { it.trim() }
      .filter { it.isNotEmpty() }

  private fun expandArtistEntries(rawArtists: List<String>): List<String> =
    rawArtists
      .flatMap { raw -> listOf(raw) + splitArtistNames(raw) }
      .map(::normalizeArtistName)
      .filter { it.isNotEmpty() }
      .distinct()

  private fun normalizeArtistName(raw: String): String =
    Normalizer.normalize(raw.replace(TOPIC_SUFFIX_PATTERN, ""), Normalizer.Form.NFD)
      .replace(DIACRITICS_PATTERN, "")
      .lowercase()
      .replace("'", "")
      .replace("\u2019", "")
      .replace(NON_ALNUM_PATTERN, " ")
      .replace(MULTI_SPACE_PATTERN, " ")
      .trim()

  private fun isSingleArtistMatch(normWanted: String, normCandidate: String): Boolean {
    if (normWanted.isEmpty() || normCandidate.isEmpty()) return false
    if (normWanted == normCandidate) return true

    val wantedWords = normWanted.split(' ').filter { it.isNotEmpty() }
    val candidateWords = normCandidate.split(' ').filter { it.isNotEmpty() }
    if (wantedWords.isEmpty() || candidateWords.isEmpty()) return false

    // Single-word, single-syllable, or 1-letter artist names MUST match identically.
    if (wantedWords.size == 1 || normWanted.length <= 4) {
      return wantedWords == candidateWords
    }

    if (wantedWords == candidateWords) return true
    val (shorter, longer) =
      if (wantedWords.size <= candidateWords.size) wantedWords to candidateWords
      else candidateWords to wantedWords
    if (shorter.size == 1) return false

    val overlapRatio = shorter.size.toDouble() / longer.size.toDouble()
    return longer.containsAll(shorter) && overlapRatio >= 0.75
  }

  /** Rejects severe duration mismatches (e.g. 10s Shorts/teasers or 1h loops) when durations are known. */
  fun isAcceptableDuration(spotifyDurationMs: Int, candidateDurationSec: Int?): Boolean {
    if (spotifyDurationMs <= 0 || candidateDurationSec == null || candidateDurationSec <= 0) {
      return true
    }
    val targetSec = spotifyDurationMs / 1000
    val maxDiff = maxOf(45, (targetSec * 0.35).toInt())
    return abs(targetSec - candidateDurationSec) <= maxDiff
  }

  /** Adjusts match score based on rendition cues (sped-up, slowed, karaoke/cover, remix) symmetrically. */
  fun renditionScoreAdjustment(
    spotifyTitle: String,
    candidateTitle: String,
    spotifyDurationMs: Int,
    candidateDurationSec: Int?,
  ): Double {
    val wantsSpeedUp = SPEED_UP_PATTERN.containsMatchIn(spotifyTitle)
    val wantsSlowed = SLOWED_PATTERN.containsMatchIn(spotifyTitle)
    val wantsInstrumental = INSTRUMENTAL_KARAOKE_PATTERN.containsMatchIn(spotifyTitle)
    val wantsCover = COVER_PATTERN.containsMatchIn(spotifyTitle)
    val wantsAlt = ALTERNATE_EDIT_PATTERN.containsMatchIn(spotifyTitle)

    val gotSpeedUp = SPEED_UP_PATTERN.containsMatchIn(candidateTitle)
    val gotSlowed = SLOWED_PATTERN.containsMatchIn(candidateTitle)
    val gotInstrumental = INSTRUMENTAL_KARAOKE_PATTERN.containsMatchIn(candidateTitle)
    val gotCover = COVER_PATTERN.containsMatchIn(candidateTitle)
    val gotAlt = ALTERNATE_EDIT_PATTERN.containsMatchIn(candidateTitle)

    if (!wantsSpeedUp && !wantsSlowed && !wantsInstrumental && !wantsCover && !wantsAlt) {
      return when {
        gotSpeedUp || gotSlowed || gotInstrumental || gotCover -> -0.45
        gotAlt -> -0.25
        else -> 0.0
      }
    }

    val durationClose =
      candidateDurationSec != null &&
        spotifyDurationMs > 0 &&
        abs(spotifyDurationMs / 1000 - candidateDurationSec) <= 8

    return when {
      (wantsSpeedUp && gotSpeedUp) ||
        (wantsSlowed && gotSlowed) ||
        (wantsInstrumental && gotInstrumental) ||
        (wantsCover && gotCover) ||
        (wantsAlt && gotAlt) -> 0.12
      (wantsSpeedUp && gotSlowed) ||
        (wantsSlowed && gotSpeedUp) ||
        (!wantsInstrumental && gotInstrumental) ||
        (!wantsCover && gotCover) -> -0.40
      durationClose -> 0.0
      else -> -0.25
    }
  }

  fun hasVariantCueMismatch(spotifyTitle: String, candidateTitle: String): Boolean =
    hasHardVariantCueMismatch(spotifyTitle, candidateTitle) ||
      (!ALTERNATE_EDIT_PATTERN.containsMatchIn(spotifyTitle) &&
        ALTERNATE_EDIT_PATTERN.containsMatchIn(candidateTitle))

  /** Hard rendition mismatches (sped-up, slowed, karaoke/instrumental, cover) never allowed as silent fallback. */
  fun hasHardVariantCueMismatch(spotifyTitle: String, candidateTitle: String): Boolean {
    val wantsSpeedUp = SPEED_UP_PATTERN.containsMatchIn(spotifyTitle)
    val wantsSlowed = SLOWED_PATTERN.containsMatchIn(spotifyTitle)
    val wantsInstrumental = INSTRUMENTAL_KARAOKE_PATTERN.containsMatchIn(spotifyTitle)
    val wantsCover = COVER_PATTERN.containsMatchIn(spotifyTitle)

    val gotSpeedUp = SPEED_UP_PATTERN.containsMatchIn(candidateTitle)
    val gotSlowed = SLOWED_PATTERN.containsMatchIn(candidateTitle)
    val gotInstrumental = INSTRUMENTAL_KARAOKE_PATTERN.containsMatchIn(candidateTitle)
    val gotCover = COVER_PATTERN.containsMatchIn(candidateTitle)

    return (wantsSpeedUp != gotSpeedUp) ||
      (wantsSlowed != gotSlowed) ||
      (wantsInstrumental != gotInstrumental) ||
      (!wantsCover && gotCover)
  }

  private fun durationScore(spotifyDurationMs: Int, candidateDurationSec: Int?): Double {
    if (candidateDurationSec == null || spotifyDurationMs <= 0) return 0.5
    val diff = abs(spotifyDurationMs / 1000 - candidateDurationSec)
    return when {
      diff <= 2 -> 1.0
      diff <= 5 -> 0.8
      diff <= 10 -> 0.5
      diff <= 30 -> 0.2
      else -> 0.0
    }
  }

  private fun cachedNormalize(title: String): String =
    synchronized(normalizeCache) {
      normalizeCache.getOrPut(title) { normalizeTitle(title) }
    }

  private fun cachedBigrams(normalized: String): Set<String> =
    synchronized(bigramCache) {
      bigramCache.getOrPut(normalized) {
        if (normalized.length < 2) emptySet() else normalized.windowed(2).toSet()
      }
    }

  private fun coreTitleWords(title: String): List<String> {
    val cleaned =
      Normalizer.normalize(title, Normalizer.Form.NFD)
        .replace(DIACRITICS_PATTERN, "")
        .lowercase()
        .replace("'", "")
        .replace("\u2019", "")
        .replace(NON_ALNUM_PATTERN, " ")
        .replace(MULTI_SPACE_PATTERN, " ")
        .trim()
    val tokens = cleaned.split(" ").filter { it.isNotBlank() }
    if (tokens.size <= 1) return tokens
    val withoutQualifiers = tokens.filterNot { it in RENDITION_QUALIFIER_WORDS }
    val multiCharCore = withoutQualifiers.filter { it.length >= 2 }
    return multiCharCore.ifEmpty { withoutQualifiers.ifEmpty { tokens } }
  }

  private fun normalizeTitle(title: String): String =
    Normalizer.normalize(title, Normalizer.Form.NFD)
      .replace(DIACRITICS_PATTERN, "")
      .lowercase()
      .replace(FEAT_PATTERN, " ")
      .replace(FT_PATTERN, " ")
      .replace(BRACKET_PATTERN, " ")
      .replace(REMASTER_PATTERN, " ")
      .replace(REMIX_PATTERN, " ")
      .replace(NON_ALNUM_PATTERN, " ")
      .replace(MULTI_SPACE_PATTERN, " ")
      .trim()

  private fun bigramSimilarity(
    a: String,
    bigramsA: Set<String>,
    b: String,
    bigramsB: Set<String>,
  ): Double {
    if (a == b) return 1.0
    if (bigramsA.isEmpty() || bigramsB.isEmpty()) return 0.0
    val intersection = bigramsA.count { it in bigramsB }
    return (2.0 * intersection) / (bigramsA.size + bigramsB.size)
  }

  fun coreTitleKey(title: String): String = coreTitleWords(title).joinToString(" ")

  /**
   * Returns true when [titleA] and [titleB] share the same core track title (used to filter out
   * re-uploads, lyric videos, covers, or alternate uploads of a seed song in "Mirip dengan").
   */
  fun isSameCoreSongTitle(titleA: String, titleB: String): Boolean {
    val normA = normalizeTitle(titleA)
    val normB = normalizeTitle(titleB)
    if (normA.isBlank() || normB.isBlank()) return false
    if (normA == normB) return true
    val wordsA = coreTitleWords(titleA)
    val wordsB = coreTitleWords(titleB)
    if (wordsA.isEmpty() || wordsB.isEmpty()) return false
    if (wordsA == wordsB) return true
    if (wordsA.size >= 2 && wordsB.size >= 2) {
      val setA = wordsA.toSet()
      val setB = wordsB.toSet()
      val shorter = minOf(setA.size, setB.size)
      val overlap = setA.count { it in setB }
      if (overlap == shorter && shorter >= 2) return true
    }
    return false
  }
}
