package vex.sonance.app.ui.lyricsvideo

import androidx.annotation.FontRes
import vex.sonance.app.R
import vex.sonance.app.lyrics.LyricsEntry
import vex.sonance.app.lyrics.WordTimestamp
import vex.sonance.app.ui.component.normalizeTimedWordsRelative
import kotlin.math.max
import kotlin.math.min

enum class LyricVideoCardStyle {
  FOCUS,
  LYRICS,
  PLAYER_CARD,
}

enum class LyricVideoExportPreset(
  val shortEdgePx: Int,
  val frameRate: Int,
  val videoBitrateBps: Int,
  val audioBitrateBps: Int = 128_000,
) {
  COMPACT_480P(shortEdgePx = 480, frameRate = 30, videoBitrateBps = 1_500_000),
  BALANCED_720P(shortEdgePx = 720, frameRate = 30, videoBitrateBps = 3_500_000),
  HD_1080P_30(shortEdgePx = 1080, frameRate = 30, videoBitrateBps = 6_000_000),
  ULTRA_1080P_60(shortEdgePx = 1080, frameRate = 60, videoBitrateBps = 10_000_000);

  fun fallbackPreset(): LyricVideoExportPreset? =
    when (this) {
      ULTRA_1080P_60,
      HD_1080P_30 -> BALANCED_720P
      BALANCED_720P -> COMPACT_480P
      COMPACT_480P -> null
    }
}

enum class LyricAspectRatio(
  val widthPx: Int,
  val heightPx: Int,
  val fallbackWidthPx: Int,
  val fallbackHeightPx: Int,
  val ratio: Float,
  val label: String,
) {
  SQUARE_1_1(1080, 1080, 720, 720, 1f, "1:1"),
  PORTRAIT_4_5(1080, 1350, 720, 900, 4f / 5f, "4:5"),
  PORTRAIT_9_16(1080, 1920, 720, 1280, 9f / 16f, "9:16"),
  LANDSCAPE_16_9(1920, 1080, 1280, 720, 16f / 9f, "16:9");

  fun dimensionsFor(preset: LyricVideoExportPreset): Pair<Int, Int> =
    when (preset) {
      LyricVideoExportPreset.COMPACT_480P ->
        when (this) {
          SQUARE_1_1 -> 480 to 480
          PORTRAIT_4_5 -> 480 to 600
          PORTRAIT_9_16 -> 480 to 854
          LANDSCAPE_16_9 -> 854 to 480
        }
      LyricVideoExportPreset.BALANCED_720P -> fallbackWidthPx to fallbackHeightPx
      LyricVideoExportPreset.HD_1080P_30,
      LyricVideoExportPreset.ULTRA_1080P_60 -> widthPx to heightPx
    }
}

fun estimateLyricVideoSizeMb(durationMs: Long, preset: LyricVideoExportPreset): Double {
  val totalBitsPerSec = (preset.videoBitrateBps + preset.audioBitrateBps).toDouble()
  val seconds = durationMs.coerceAtLeast(1_000L) / 1000.0
  return (totalBitsPerSec / 8.0) * seconds / (1024.0 * 1024.0)
}

enum class LyricVideoBackgroundStyle {
  GLASS,
  SOLID,
  BLUR,
  GRADIENT,
}

enum class LyricVideoAnimationStyle {
  KARAOKE_WORD,
  LINE_HIGHLIGHT,
  FADE_SLIDE,
  TYPEWRITER_POP,
}

enum class LyricVideoFont(@FontRes val fontResId: Int?, val label: String) {
  PLUS_JAKARTA_SANS(R.font.plus_jakarta_sans, "Plus Jakarta Sans"),
  OUTFIT(R.font.outfit, "Outfit"),
  SANS_FLEX(R.font.sans_flex, "Sans Flex"),
  BBH_BARTLE(R.font.bbh_bartle_regular, "Bartle"),
  SERIF(null, "Serif"),
  MONOSPACE(null, "Monospace"),
}

enum class LyricVideoFontWeight(val weight: Int) {
  REGULAR(400),
  MEDIUM(500),
  BOLD(700),
  EXTRA_BOLD(800),
}

enum class LyricVideoTextScale(val multiplier: Float) {
  COMPACT(0.86f),
  BALANCED(1.0f),
  LARGE(1.16f),
}

enum class LyricTextAlign {
  LEFT,
  CENTER,
  RIGHT,
}

enum class LyricScrubberStyle {
  LINE,
  WAVE,
}

data class LyricsSharePayload(
  val mediaId: String,
  val songTitle: String,
  val artistName: String,
  val coverUrl: String?,
  val allLines: List<LyricsEntry>,
  val selectedIndices: List<Int>,
  val isSynced: Boolean,
  val lyricsOffsetMs: Long,
  val anchorPlaybackPositionMs: Long,
  val songDurationMs: Long,
  val hasTranslations: Boolean,
  val romanizationAvailable: Boolean,
)

data class LyricVideoLine(
  val text: String,
  val startMs: Long,
  val endMs: Long,
  val words: List<WordTimestamp>?,
  val romanizedText: String?,
  val translatedText: String?,
  val isBackground: Boolean = false,
)

data class LyricVideoGap(
  val startMs: Long,
  val endMs: Long,
)

data class LyricVideoClip(
  val mediaId: String,
  val songTitle: String,
  val artistName: String,
  val coverUrl: String?,
  val songDurationMs: Long,
  val startMs: Long,
  val endMs: Long,
  val lines: List<LyricVideoLine>,
  val instrumentalGaps: List<LyricVideoGap>,
  val isSynced: Boolean,
  val wasBridged: Boolean,
  val wasDurationCapped: Boolean,
) {
  val durationMs: Long
    get() = (endMs - startMs).coerceAtLeast(1L)
}

data class LyricVideoConfig(
  val cardStyle: LyricVideoCardStyle = LyricVideoCardStyle.FOCUS,
  val aspectRatio: LyricAspectRatio = LyricAspectRatio.PORTRAIT_9_16,
  val backgroundStyle: LyricVideoBackgroundStyle = LyricVideoBackgroundStyle.GLASS,
  val animationStyle: LyricVideoAnimationStyle = LyricVideoAnimationStyle.KARAOKE_WORD,
  val font: LyricVideoFont = LyricVideoFont.PLUS_JAKARTA_SANS,
  val fontWeight: LyricVideoFontWeight = LyricVideoFontWeight.BOLD,
  val textAlign: LyricTextAlign = LyricTextAlign.LEFT,
  val textScale: LyricVideoTextScale = LyricVideoTextScale.BALANCED,
  val backgroundColor: Int = 0xFF14181D.toInt(),
  /** Null keeps automatic contrast/palette text tinting; explicit ARGB overrides active lyric color. */
  val activeTextColorOverride: Int? = null,
  val customBackgroundUri: String? = null,
  val showTranslation: Boolean = false,
  val showRomanization: Boolean = false,
  val showWatermark: Boolean = true,
  val scrubberStyle: LyricScrubberStyle = LyricScrubberStyle.LINE,
  val exportPreset: LyricVideoExportPreset = LyricVideoExportPreset.ULTRA_1080P_60,
)

object LyricVideoClipBuilder {
  const val MAX_CLIP_DURATION_MS = 300_000L
  const val MIN_INSTRUMENTAL_GAP_MS = 2_500L
  const val LEAD_IN_MS = 350L
  const val TAIL_OUT_MS = 1_200L
  const val DEFAULT_LAST_LINE_MS = 5_000L
  const val UNSYNCED_LINE_DURATION_MS = 3_500L
  const val UNSYNCED_MIN_MS = 10_000L
  const val UNSYNCED_MAX_MS = 180_000L

  fun build(
    payload: LyricsSharePayload,
    startNudgeMs: Long = 0L,
    endNudgeMs: Long = 0L,
  ): LyricVideoClip {
    val validIndices =
      payload.selectedIndices.filter { it in payload.allLines.indices }.distinct().sorted()
    require(validIndices.isNotEmpty()) { "At least one valid lyric index is required" }

    return if (payload.isSynced) {
      buildSyncedClip(payload, validIndices, startNudgeMs, endNudgeMs)
    } else {
      buildUnsyncedClip(payload, validIndices, startNudgeMs, endNudgeMs)
    }
  }

  private fun buildSyncedClip(
    payload: LyricsSharePayload,
    validIndices: List<Int>,
    startNudgeMs: Long,
    endNudgeMs: Long,
  ): LyricVideoClip {
    val firstIdx = validIndices.first()
    val lastIdx = validIndices.last()
    val contiguousCount = (lastIdx - firstIdx) + 1
    val wasBridged = validIndices.size < contiguousCount
    val selectedContentIndices =
      validIndices.filter { payload.allLines[it].text.isNotBlank() }.ifEmpty { validIndices }

    val firstEntry = payload.allLines[selectedContentIndices.first()]
    val rawStartMs = firstEntry.time - payload.lyricsOffsetMs - LEAD_IN_MS + startNudgeMs
    val minClipDurationMs = if (payload.songDurationMs in 1L..1_999L) 1_000L else 2_000L
    val maxPossibleStart =
      if (payload.songDurationMs > 0L) (payload.songDurationMs - minClipDurationMs).coerceAtLeast(0L)
      else Long.MAX_VALUE
    var clipStartMs =
      clampToSongDuration(max(0L, rawStartMs), payload.songDurationMs).coerceAtMost(maxPossibleStart)

    data class DraftLine(
      val entry: LyricsEntry,
      val rawAbsStartMs: Long,
      val wordsMaxMs: Long?,
    )

    var prevRawTimeMs = Long.MIN_VALUE
    val drafts =
      selectedContentIndices
        .map { index ->
          val entry = payload.allLines[index]
          val rawEntryTimeMs = entry.time - payload.lyricsOffsetMs
          val wordsMinMs =
            entry.words
              ?.takeIf { it.isNotEmpty() }
              ?.minOf { (it.startTime * 1000.0).toLong() }
              ?.minus(payload.lyricsOffsetMs)
          val wordsMaxMs =
            entry.words
              ?.takeIf { it.isNotEmpty() }
              ?.maxOf { (it.endTime * 1000.0).toLong() }
              ?.minus(payload.lyricsOffsetMs)
          // Background/overlapping entries sometimes inherit the parent line's timestamp while
          // their word spans start later; advance start time to the first word when that happens.
          val effectiveRawStartMs =
            if (
              (entry.isBackground || rawEntryTimeMs <= prevRawTimeMs) &&
                wordsMinMs != null &&
                wordsMinMs > rawEntryTimeMs
            ) {
              wordsMinMs
            } else {
              rawEntryTimeMs
            }
          prevRawTimeMs = rawEntryTimeMs
          DraftLine(
            entry = entry,
            rawAbsStartMs = max(0L, effectiveRawStartMs),
            wordsMaxMs = wordsMaxMs,
          )
        }
        .sortedBy { it.rawAbsStartMs }

    data class AbsLine(
      val entry: LyricsEntry,
      val rawAbsStartMs: Long,
      val absLineEndMs: Long,
      val contentEndMs: Long,
      val wordsMaxMs: Long?,
    )

    val absLines =
      drafts.mapIndexed { idx, draft ->
        val nextSelectedTimeMs =
          resolveNextSelectedStartMs(drafts.map { it.rawAbsStartMs to it.entry.isBackground }, idx)
        val resolvedNextTimeMs =
          nextSelectedTimeMs
            ?: resolveNextUnselectedStartMs(
              allLines = payload.allLines,
              startSearchIdx = lastIdx + 1,
              currentAbsStartMs = draft.rawAbsStartMs,
              currentIsBackground = draft.entry.isBackground,
              lyricsOffsetMs = payload.lyricsOffsetMs,
            )
        val baseLineEnd =
          if (resolvedNextTimeMs != null) {
            max(draft.rawAbsStartMs + 250L, resolvedNextTimeMs)
          } else {
            draft.rawAbsStartMs + DEFAULT_LAST_LINE_MS
          }
        val rawLineEnd =
          if (draft.wordsMaxMs != null && draft.wordsMaxMs > baseLineEnd) {
            draft.wordsMaxMs
          } else {
            baseLineEnd
          }
        val contentEndMs =
          if (
            draft.wordsMaxMs != null &&
              draft.wordsMaxMs > draft.rawAbsStartMs &&
              draft.wordsMaxMs <= rawLineEnd
          ) {
            draft.wordsMaxMs
          } else {
            rawLineEnd
          }
        AbsLine(
          entry = draft.entry,
          rawAbsStartMs = draft.rawAbsStartMs,
          absLineEndMs = rawLineEnd,
          contentEndMs = contentEndMs,
          wordsMaxMs = draft.wordsMaxMs,
        )
      }

    val maxAllowedAbsEnd = clipStartMs + MAX_CLIP_DURATION_MS
    val chosen = mutableListOf<AbsLine>()
    var wasDurationCapped = false

    for ((idx, item) in absLines.withIndex()) {
      val candidateClipEnd =
        clampToSongDuration(item.absLineEndMs + TAIL_OUT_MS, payload.songDurationMs)
      if (candidateClipEnd <= maxAllowedAbsEnd) {
        chosen.add(item)
      } else if (idx == 0) {
        chosen.add(
          item.copy(
            absLineEndMs = maxAllowedAbsEnd,
            contentEndMs = min(item.contentEndMs, maxAllowedAbsEnd),
          )
        )
        wasDurationCapped = true
        break
      } else {
        wasDurationCapped = true
        break
      }
    }

    val maxChosenEnd = chosen.maxOf { it.absLineEndMs }
    val naturalFinalClipEnd =
      if (wasDurationCapped && chosen.size == 1 && chosen.last().absLineEndMs >= maxAllowedAbsEnd) {
        maxAllowedAbsEnd
      } else {
        min(maxAllowedAbsEnd, maxChosenEnd + TAIL_OUT_MS)
      }
    val nudgedClipEnd = (naturalFinalClipEnd + endNudgeMs).coerceAtMost(maxAllowedAbsEnd)
    val clampedTargetEnd =
      clampToSongDuration(nudgedClipEnd, payload.songDurationMs).coerceAtLeast(minClipDurationMs)
    if (clipStartMs > clampedTargetEnd - minClipDurationMs) {
      clipStartMs = (clampedTargetEnd - minClipDurationMs).coerceAtLeast(0L)
    }
    val clipEndMs = max(clipStartMs + minClipDurationMs, clampedTargetEnd)

    // Keep lines that are still active or upcoming in [clipStartMs, clipEndMs), falling back to the
    // last chosen line if startNudgeMs pushed past every line's natural end.
    val visibleChosen =
      chosen.filter { it.absLineEndMs > clipStartMs }.ifEmpty { listOf(chosen.last()) }

    val clipLines =
      visibleChosen.map { item ->
        val relStart = (item.rawAbsStartMs - clipStartMs).coerceAtLeast(0L)
        val rawRelEnd = item.absLineEndMs - clipStartMs
        val relEnd = max(relStart + 100L, min(rawRelEnd, clipEndMs - clipStartMs))
        val rawWords = item.entry.words?.takeIf { it.isNotEmpty() }
        val shiftedWords =
          rawWords?.let { words ->
            val anchorAbsMs = item.rawAbsStartMs + payload.lyricsOffsetMs
            val effectiveSpanMs =
              max(
                item.absLineEndMs - item.rawAbsStartMs,
                ((item.wordsMaxMs ?: item.rawAbsStartMs) - item.rawAbsStartMs) + 15L,
              ).coerceAtLeast(240L)
            normalizeTimedWordsRelative(words, anchorAbsMs, effectiveSpanMs).map { (text, sMs, eMs) ->
              val absWordStart = item.rawAbsStartMs + sMs
              val absWordEnd = item.rawAbsStartMs + eMs
              val shiftedStartSec = (absWordStart - clipStartMs).coerceAtLeast(0L) / 1000.0
              val shiftedEndSec =
                (absWordEnd - clipStartMs)
                  .coerceAtLeast(0L)
                  .coerceAtLeast((shiftedStartSec * 1000.0).toLong()) / 1000.0
              WordTimestamp(
                text = text,
                startTime = shiftedStartSec,
                endTime = shiftedEndSec,
              )
            }
          }
        LyricVideoLine(
          text = item.entry.text,
          startMs = relStart,
          endMs = relEnd,
          words = shiftedWords,
          romanizedText = item.entry.romanizedTextFlow.value,
          translatedText = item.entry.translatedTextFlow.value,
          isBackground = item.entry.isBackground,
        )
      }

    val gaps = mutableListOf<LyricVideoGap>()
    val clipDurMs = clipEndMs - clipStartMs
    var activeMaxContentEndMs = visibleChosen.first().contentEndMs
    for (i in 0 until visibleChosen.size - 1) {
      val current = visibleChosen[i]
      val next = visibleChosen[i + 1]
      activeMaxContentEndMs = max(activeMaxContentEndMs, current.contentEndMs)
      if (current.entry.text.isBlank()) {
        val gapStart = (current.rawAbsStartMs - clipStartMs).coerceIn(0L, clipDurMs)
        val gapEnd = (next.rawAbsStartMs - clipStartMs).coerceIn(gapStart, clipDurMs)
        if (gapEnd - gapStart >= MIN_INSTRUMENTAL_GAP_MS) {
          gaps.add(LyricVideoGap(gapStart, gapEnd))
        }
      } else {
        val silenceMs = min(next.rawAbsStartMs, clipEndMs) - max(activeMaxContentEndMs, clipStartMs)
        if (silenceMs >= MIN_INSTRUMENTAL_GAP_MS) {
          gaps.add(
            LyricVideoGap(
              startMs = (activeMaxContentEndMs - clipStartMs).coerceIn(0L, clipDurMs),
              endMs = (next.rawAbsStartMs - clipStartMs).coerceIn(0L, clipDurMs),
            )
          )
        }
      }
    }

    return LyricVideoClip(
      mediaId = payload.mediaId,
      songTitle = payload.songTitle,
      artistName = payload.artistName,
      coverUrl = payload.coverUrl,
      songDurationMs = payload.songDurationMs,
      startMs = clipStartMs,
      endMs = clipEndMs,
      lines = clipLines,
      instrumentalGaps = gaps,
      isSynced = true,
      wasBridged = wasBridged,
      wasDurationCapped = wasDurationCapped,
    )
  }

  private fun resolveNextSelectedStartMs(
    entries: List<Pair<Long, Boolean>>,
    index: Int,
  ): Long? {
    val (currentStart, currentIsBackground) = entries.getOrNull(index) ?: return null
    var firstStrictlyLater: Long? = null
    for (i in (index + 1) until entries.size) {
      val (candidateStart, candidateIsBackground) = entries[i]
      if (candidateStart <= currentStart) continue
      if (firstStrictlyLater == null) firstStrictlyLater = candidateStart
      if (currentIsBackground || !candidateIsBackground) {
        return candidateStart
      }
    }
    return firstStrictlyLater
  }

  private fun resolveNextUnselectedStartMs(
    allLines: List<LyricsEntry>,
    startSearchIdx: Int,
    currentAbsStartMs: Long,
    currentIsBackground: Boolean,
    lyricsOffsetMs: Long,
  ): Long? {
    var firstStrictlyLater: Long? = null
    for (i in startSearchIdx until allLines.size) {
      val candidate = allLines[i]
      val candidateStart = candidate.time - lyricsOffsetMs
      if (candidateStart <= currentAbsStartMs) continue
      if (firstStrictlyLater == null) firstStrictlyLater = candidateStart
      if (currentIsBackground || !candidate.isBackground) {
        return candidateStart
      }
    }
    return firstStrictlyLater
  }

  private fun buildUnsyncedClip(
    payload: LyricsSharePayload,
    validIndices: List<Int>,
    startNudgeMs: Long,
    endNudgeMs: Long,
  ): LyricVideoClip {
    val picked = validIndices.map { payload.allLines[it] }
    val baseDurationMs =
      (picked.size * UNSYNCED_LINE_DURATION_MS).coerceIn(UNSYNCED_MIN_MS, UNSYNCED_MAX_MS)
    val rawDurationMs = (baseDurationMs + endNudgeMs).coerceIn(2_000L, UNSYNCED_MAX_MS)
    val effectiveDuration =
      if (payload.songDurationMs > 0L) min(rawDurationMs, payload.songDurationMs) else rawDurationMs
    val maxStart =
      if (payload.songDurationMs > 0L) max(0L, payload.songDurationMs - effectiveDuration)
      else Long.MAX_VALUE
    val clipStartMs = (payload.anchorPlaybackPositionMs + startNudgeMs).coerceIn(0L, maxStart)
    val clipEndMs = clipStartMs + max(1_000L, effectiveDuration)
    val totalClipMs = clipEndMs - clipStartMs
    val sliceMs = totalClipMs / picked.size.toDouble()

    val clipLines =
      picked.mapIndexed { idx, entry ->
        val relStart = (idx * sliceMs).toLong()
        val relEnd = if (idx == picked.lastIndex) totalClipMs else ((idx + 1) * sliceMs).toLong()
        LyricVideoLine(
          text = entry.text,
          startMs = relStart,
          endMs = max(relStart + 200L, relEnd),
          words = null,
          romanizedText = entry.romanizedTextFlow.value,
          translatedText = entry.translatedTextFlow.value,
        )
      }

    return LyricVideoClip(
      mediaId = payload.mediaId,
      songTitle = payload.songTitle,
      artistName = payload.artistName,
      coverUrl = payload.coverUrl,
      songDurationMs = payload.songDurationMs,
      startMs = clipStartMs,
      endMs = clipEndMs,
      lines = clipLines,
      instrumentalGaps = emptyList(),
      isSynced = false,
      wasBridged = false,
      wasDurationCapped = false,
    )
  }

  private fun clampToSongDuration(valueMs: Long, songDurationMs: Long): Long =
    if (songDurationMs > 0L) valueMs.coerceIn(0L, songDurationMs) else valueMs.coerceAtLeast(0L)
}
