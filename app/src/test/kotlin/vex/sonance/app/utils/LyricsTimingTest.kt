package vex.sonance.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vex.sonance.app.lyrics.LyricsEntry
import vex.sonance.app.lyrics.LyricsUtils
import vex.sonance.app.lyrics.WordTimestamp
import vex.sonance.app.ui.component.buildEffectiveWordTimestamps
import vex.sonance.app.ui.component.computeActiveLineSpanMs
import vex.sonance.app.ui.component.computeSyntheticWordSpanMs
import vex.sonance.app.ui.component.resolveNextLineTimeMs

class LyricsTimingTest {
  @Test
  fun zeroTimestampLyricsRemainReadableWithoutFollowingPlayback() {
    val lyrics = "[00:00.00]First line\n[00:00.00]Second line"

    assertFalse(LyricsUtils.hasSyncedLyrics(lyrics))
    assertEquals(
      listOf("First line", "Second line"),
      LyricsUtils.parseLyrics(lyrics).map { it.text },
    )
  }

  @Test
  fun metadataTagsDoNotTurnPlainLyricsIntoSyncedLyrics() {
    assertFalse(LyricsUtils.hasSyncedLyrics("[ar:Artist]\nFirst line\nSecond line"))
  }

  @Test
  fun realTimingIsRecognizedAfterWhitespaceAndMetadata() {
    assertTrue(
      LyricsUtils.hasSyncedLyrics("\n[ar:Artist]\n[00:00.00]First line\n[00:12.50]Second line")
    )
  }

  @Test
  fun slowGappedLineDoesNotStretchWordsAcrossEntirePause() {
    val words = listOf("Oh", "my", "sweetie")
    val longGapMs = 9_000L

    val spanMs = computeSyntheticWordSpanMs(words, longGapMs)
    assertTrue("Expected natural span < 3000ms for 3-word slow line, was $spanMs", spanMs in 1500L..2900L)

    val timestamps =
      buildEffectiveWordTimestamps(
        item = LyricsEntry(time = 10_000L, text = "Oh my sweetie"),
        nextEntryTime = 19_000L,
      )
    val lastWordEndMs = (timestamps.last().endTime * 1000.0).toLong()
    assertTrue("Expected last word to finish before silent tail, ended at $lastWordEndMs", lastWordEndMs <= 12_900L)
  }

  @Test
  fun fastLinePreservesFullActiveCadence() {
    val words = listOf("I", "want", "you", "to", "stay", "with", "me", "tonight")
    val fastGapMs = 1_700L

    val spanMs = computeSyntheticWordSpanMs(words, fastGapMs)
    assertEquals(computeActiveLineSpanMs(fastGapMs), spanMs)
  }

  @Test
  fun wordSyncedDetectionDistinguishesLineOnlyFromRichSync() {
    val lineOnlyLrc = "[00:10.00]Oh my sweetie\n[00:15.00]Next line"
    val wordSyncedLrc = "[00:10.00]<00:10.00>Oh <00:10.40>my <00:10.80>sweetie\n[00:15.00]<00:15.00>Next <00:15.40>line"

    assertTrue(LyricsUtils.hasSyncedLyrics(lineOnlyLrc))
    assertFalse(LyricsUtils.hasWordSyncedLyrics(lineOnlyLrc))
    assertTrue(LyricsUtils.hasWordSyncedLyrics(wordSyncedLrc))
  }

  @Test
  fun hybridModeSkipsSyntheticWordsWhenDisallowed() {
    val lineOnlyEntry = LyricsEntry(time = 10_000L, text = "Oh my sweetie")
    assertTrue(
      buildEffectiveWordTimestamps(
        item = lineOnlyEntry,
        nextEntryTime = 15_000L,
        allowSyntheticFallback = false,
      ).isEmpty()
    )
  }

  @Test
  fun nextLineTimeSkipsOverlappingBackgroundOrDuplicateLine() {
    val lines =
      listOf(
        LyricsEntry(time = 10_000L, text = "Come back and back"),
        LyricsEntry(time = 10_050L, text = "(ooh)", isBackground = true),
        LyricsEntry(time = 12_400L, text = "Next lead vocal"),
      )

    assertEquals(12_400L, resolveNextLineTimeMs(lines, 0))
    assertEquals(12_400L, resolveNextLineTimeMs(lines, 1))
  }

  @Test
  fun collapsedUpstreamWordTimingsExpandInsteadOfFlashing() {
    val collapsedWords =
      listOf(
        WordTimestamp("come", 10.00, 10.04),
        WordTimestamp("back", 10.04, 10.08),
        WordTimestamp("and", 10.08, 10.12),
        WordTimestamp("back", 10.12, 10.16),
      )
    val entry = LyricsEntry(time = 10_000L, text = "come back and back", words = collapsedWords)

    val resolved =
      buildEffectiveWordTimestamps(
        item = entry,
        nextEntryTime = 12_500L,
        allowSyntheticFallback = false,
      )

    val phraseSpanMs = ((resolved.last().endTime - resolved.first().startTime) * 1000.0).toLong()
    assertTrue("Expected >= 1500ms natural phrase span, got $phraseSpanMs", phraseSpanMs >= 1500L)
  }

  @Test
  fun prefixBunchedToLongTailIsRedistributedSmoothly() {
    val tailSwallowedWords =
      listOf(
        WordTimestamp("come", 10.00, 10.05),
        WordTimestamp("back", 10.05, 10.10),
        WordTimestamp("and", 10.10, 10.15),
        WordTimestamp("back", 10.15, 12.40),
      )
    val entry = LyricsEntry(time = 10_000L, text = "come back and back", words = tailSwallowedWords)

    val resolved =
      buildEffectiveWordTimestamps(
        item = entry,
        nextEntryTime = 12_500L,
        allowSyntheticFallback = false,
      )

    val thirdWordEndMs = ((resolved[2].endTime - resolved.first().startTime) * 1000.0).toLong()
    assertTrue("Expected first 3 words to span > 900ms instead of flashing, got $thirdWordEndMs", thirdWordEndMs >= 900L)
  }

  @Test
  fun shortFinalWordLikeAtPreservesSweepFloor() {
    val words =
      listOf(
        WordTimestamp("look", 10.00, 10.45),
        WordTimestamp("where", 10.45, 10.95),
        WordTimestamp("we're", 10.95, 11.45),
        WordTimestamp("at", 11.45, 11.47),
      )
    val entry = LyricsEntry(time = 10_000L, text = "look where we're at", words = words)

    val resolved =
      buildEffectiveWordTimestamps(
        item = entry,
        nextEntryTime = 12_200L,
        allowSyntheticFallback = false,
      )

    val atDurMs = ((resolved.last().endTime - resolved.last().startTime) * 1000.0).toLong()
    assertTrue("Expected final short word 'at' >= 115ms, got $atDurMs", atDurMs >= 115L)
  }
}
