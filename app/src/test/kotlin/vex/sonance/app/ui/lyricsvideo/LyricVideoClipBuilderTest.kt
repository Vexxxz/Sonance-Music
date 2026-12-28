package vex.sonance.app.ui.lyricsvideo

import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vex.sonance.app.lyrics.LyricsEntry
import vex.sonance.app.lyrics.WordTimestamp

class LyricVideoClipBuilderTest {

  private fun entry(
    timeMs: Long,
    text: String,
    words: List<WordTimestamp>? = null,
    romanized: String? = null,
    translated: String? = null,
    isBackground: Boolean = false,
  ): LyricsEntry =
    LyricsEntry(
      time = timeMs,
      text = text,
      words = words,
      romanizedTextFlow = MutableStateFlow(romanized),
      translatedTextFlow = MutableStateFlow(translated),
      isBackground = isBackground,
    )

  private fun payload(
    allLines: List<LyricsEntry>,
    selectedIndices: List<Int>,
    isSynced: Boolean = true,
    lyricsOffsetMs: Long = 0L,
    anchorPlaybackPositionMs: Long = 0L,
    songDurationMs: Long = 240_000L,
  ): LyricsSharePayload =
    LyricsSharePayload(
      mediaId = "track_1",
      songTitle = "Test Song",
      artistName = "Test Artist",
      coverUrl = null,
      allLines = allLines,
      selectedIndices = selectedIndices,
      isSynced = isSynced,
      lyricsOffsetMs = lyricsOffsetMs,
      anchorPlaybackPositionMs = anchorPlaybackPositionMs,
      songDurationMs = songDurationMs,
      hasTranslations = true,
      romanizationAvailable = true,
    )

  @Test
  fun syncedSelection_keepsAudioContiguousWhileOmittingSkippedLines() {
    val lines =
      listOf(
        entry(5_000L, "Line 0"),
        entry(10_000L, "Line 1"),
        entry(14_000L, "Line 2"),
        entry(18_000L, "Line 3"),
        entry(22_000L, "Line 4"),
      )

    val clip = LyricVideoClipBuilder.build(payload(lines, listOf(1, 3)))

    assertTrue(clip.wasBridged)
    assertFalse(clip.wasDurationCapped)
    assertEquals(2, clip.lines.size)
    assertEquals(listOf("Line 1", "Line 3"), clip.lines.map { it.text })
    assertEquals(9_650L, clip.startMs)
    assertEquals(23_200L, clip.endMs)
    assertEquals(350L, clip.lines[0].startMs)
    assertEquals(8_350L, clip.lines[0].endMs)
    assertEquals(8_350L, clip.lines[1].startMs)
    assertEquals(12_350L, clip.lines[1].endMs)
  }

  @Test
  fun syncedSelection_handlesSkippedAndOverlappingBackgroundVocals() {
    val lines =
      listOf(
        entry(10_000L, "my sweet thing", words = listOf(WordTimestamp("my", 10.0, 10.4), WordTimestamp("sweet", 10.4, 10.8), WordTimestamp("thing", 10.8, 11.4))),
        entry(12_000L, "place to my heart is where you at", words = listOf(WordTimestamp("place", 12.0, 12.4), WordTimestamp("at", 13.8, 14.3))),
        entry(
          12_000L,
          "whe-whe-where",
          words = listOf(WordTimestamp("whe-whe-where", 14.4, 15.1)),
          isBackground = true,
        ),
        entry(15_200L, "come back and back"),
      )

    // Skipping whe-whe-where keeps it out of clip.lines while keeping audio continuous
    val skippedClip = LyricVideoClipBuilder.build(payload(lines, listOf(0, 1, 3)))
    assertTrue(skippedClip.wasBridged)
    assertEquals(
      listOf("my sweet thing", "place to my heart is where you at", "come back and back"),
      skippedClip.lines.map { it.text },
    )
    assertEquals(9_650L, skippedClip.startMs)

    // Selecting all lines advances background start to its words and preserves lead duration
    val fullClip = LyricVideoClipBuilder.build(payload(lines, listOf(0, 1, 2, 3)))
    assertFalse(fullClip.wasBridged)
    assertEquals(4, fullClip.lines.size)
    assertEquals(2_350L, fullClip.lines[1].startMs)
    assertEquals(5_550L, fullClip.lines[1].endMs)
    assertEquals(4_750L, fullClip.lines[2].startMs)
    assertTrue(fullClip.lines[2].isBackground)
    assertTrue(fullClip.instrumentalGaps.isEmpty())
  }

  @Test
  fun syncedSelection_appliesLyricsOffsetAndClampsZero() {
    val words = listOf(WordTimestamp("Hello", startTime = 1.0, endTime = 2.0))
    val lines =
      listOf(
        entry(1_000L, "Hello", words = words),
        entry(4_000L, "World"),
      )

    val clip =
      LyricVideoClipBuilder.build(
        payload(allLines = lines, selectedIndices = listOf(0), lyricsOffsetMs = 5_000L)
      )

    assertEquals(0L, clip.startMs)
    assertTrue(clip.lines[0].startMs >= 0L)
    assertTrue((clip.lines[0].words?.first()?.startTime ?: -1.0) >= 0.0)
  }

  @Test
  fun syncedSelection_allowsMultiMinuteClipsAndCapsAtMaxDuration() {
    val lines =
      listOf(
        entry(10_000L, "Line A"),
        entry(90_000L, "Line B"),
        entry(220_000L, "Line C"),
        entry(320_000L, "Line D"),
      )

    val clip =
      LyricVideoClipBuilder.build(
        payload(lines, listOf(0, 1, 2, 3), songDurationMs = 400_000L)
      )

    assertTrue(clip.wasDurationCapped)
    assertTrue(clip.durationMs <= LyricVideoClipBuilder.MAX_CLIP_DURATION_MS)
    assertEquals(listOf("Line A", "Line B"), clip.lines.map { it.text })
    assertEquals(9_650L, clip.startMs)
    assertEquals(221_200L, clip.endMs)
  }

  @Test
  fun syncedSelection_capsEvenWhenFirstLineSpanExceedsMaxDuration() {
    val lines =
      listOf(
        entry(5_000L, "Very long solo hold"),
        entry(350_000L, "Next verse"),
      )

    val clip =
      LyricVideoClipBuilder.build(
        payload(lines, listOf(0), songDurationMs = 400_000L)
      )

    assertTrue(clip.wasDurationCapped)
    assertEquals(LyricVideoClipBuilder.MAX_CLIP_DURATION_MS, clip.durationMs)
    assertEquals(1, clip.lines.size)
    assertEquals(LyricVideoClipBuilder.MAX_CLIP_DURATION_MS, clip.lines[0].endMs)
  }

  @Test
  fun exportPresets_produceEvenDimensionsAndOrderedSizes() {
    for (ratio in LyricAspectRatio.entries) {
      for (preset in LyricVideoExportPreset.entries) {
        val (w, h) = ratio.dimensionsFor(preset)
        assertEquals("Width must be even for $ratio $preset", 0, w % 2)
        assertEquals("Height must be even for $ratio $preset", 0, h % 2)
      }
    }
    val compactMb = estimateLyricVideoSizeMb(30_000L, LyricVideoExportPreset.COMPACT_480P)
    val balancedMb = estimateLyricVideoSizeMb(30_000L, LyricVideoExportPreset.BALANCED_720P)
    val hdMb = estimateLyricVideoSizeMb(30_000L, LyricVideoExportPreset.HD_1080P_30)
    val ultraMb = estimateLyricVideoSizeMb(30_000L, LyricVideoExportPreset.ULTRA_1080P_60)
    assertTrue(compactMb < balancedMb && balancedMb < hdMb && hdMb < ultraMb)
  }

  @Test
  fun syncedSelection_respectsWordTailPastNextLineAndSupportsEndNudge() {
    val lines =
      listOf(
        entry(
          10_000L,
          "Hold that long final note",
          words = listOf(WordTimestamp("Hold", 10.0, 11.0), WordTimestamp("note", 11.5, 16.0)),
        ),
        entry(13_000L, "Unselected next line"),
      )

    val baseClip = LyricVideoClipBuilder.build(payload(lines, listOf(0)))
    assertTrue("Expected clip end >= word tail (16s + 1.2s)", baseClip.endMs >= 17_200L)

    val extendedClip = LyricVideoClipBuilder.build(payload(lines, listOf(0)), endNudgeMs = 5_000L)
    assertEquals(baseClip.endMs + 5_000L, extendedClip.endMs)

    val trimmedClip = LyricVideoClipBuilder.build(payload(lines, listOf(0)), endNudgeMs = -2_000L)
    assertEquals(baseClip.endMs - 2_000L, trimmedClip.endMs)
  }

  @Test
  fun syncedSelection_detectsInstrumentalGapsAtOrAbove2500ms() {
    val lines =
      listOf(
        entry(5_000L, "Verse", words = listOf(WordTimestamp("Verse", startTime = 5.0, endTime = 6.2))),
        entry(10_000L, "Chorus", words = listOf(WordTimestamp("Chorus", startTime = 10.0, endTime = 11.5))),
        entry(12_700L, "Tag"),
      )

    val clip = LyricVideoClipBuilder.build(payload(lines, listOf(0, 1, 2)))

    assertEquals(1, clip.instrumentalGaps.size)
    // Gap sits after line 0's word end (6200ms) until line 1 starts (10000ms) -> 3800ms >= 2500ms
    assertEquals(1_550L, clip.instrumentalGaps[0].startMs)
    assertEquals(5_350L, clip.instrumentalGaps[0].endMs)
  }

  @Test
  fun unsyncedSelection_anchorsToPlaybackPositionAndClampsNearEnd() {
    val lines =
      listOf(
        entry(0L, "Plain 1"),
        entry(0L, "Plain 2"),
        entry(0L, "Plain 3"),
      )

    val clip =
      LyricVideoClipBuilder.build(
        payload(
          allLines = lines,
          selectedIndices = listOf(0, 2),
          isSynced = false,
          anchorPlaybackPositionMs = 195_000L,
          songDurationMs = 200_000L,
        )
      )

    assertFalse(clip.isSynced)
    assertFalse(clip.wasBridged)
    assertEquals(listOf("Plain 1", "Plain 3"), clip.lines.map { it.text })
    assertEquals(10_000L, clip.durationMs)
    assertEquals(190_000L, clip.startMs)
    assertEquals(200_000L, clip.endMs)
    assertEquals(0L, clip.lines[0].startMs)
    assertEquals(5_000L, clip.lines[0].endMs)
    assertEquals(5_000L, clip.lines[1].startMs)
    assertEquals(10_000L, clip.lines[1].endMs)
  }

  @Test
  fun syncedSelection_startNudgeBackwardAndForwardPreservesWordAndLineAudioSync() {
    val lines =
      listOf(
        entry(5_000L, "Unselected intro"),
        entry(
          10_000L,
          "my sweet thing",
          words =
            listOf(
              WordTimestamp("my", 10.0, 10.6),
              WordTimestamp("sweet", 10.6, 11.4),
              WordTimestamp("thing", 11.4, 12.2),
            ),
        ),
        entry(13_000L, "come back and back"),
      )

    // Move start backward 2.0s before the first selected line (into unselected intro audio)
    val pulledBack = LyricVideoClipBuilder.build(payload(lines, listOf(1, 2)), startNudgeMs = -2_000L)
    assertEquals(7_650L, pulledBack.startMs)
    assertEquals(listOf("my sweet thing", "come back and back"), pulledBack.lines.map { it.text })
    // Lyric and word timestamps stay locked to 10.0s in audio (2_350ms into the clip)
    assertEquals(2_350L, pulledBack.lines[0].startMs)
    assertEquals(2.35, pulledBack.lines[0].words!![0].startTime, 0.01)
    assertEquals(5_350L, pulledBack.lines[1].startMs)

    // Move start forward 1.35s (into the middle of "my sweet thing" at 11.0s audio time)
    val pushedIn = LyricVideoClipBuilder.build(payload(lines, listOf(1, 2)), startNudgeMs = 1_350L)
    assertEquals(11_000L, pushedIn.startMs)
    assertEquals(0L, pushedIn.lines[0].startMs)
    // "my" (10.0..10.6) already finished -> 0.0; "sweet" ends at 11.4 (0.4s in); "thing" at 0.4..1.2s
    assertEquals(0.0, pushedIn.lines[0].words!![0].endTime, 0.01)
    assertEquals(0.4, pushedIn.lines[0].words!![1].endTime, 0.02)
    assertEquals(0.4, pushedIn.lines[0].words!![2].startTime, 0.02)
    assertEquals(2_000L, pushedIn.lines[1].startMs)

    // Fine 100ms end nudge trims cleanly without crashing even if trimmed before trailing lines
    val trimmed = LyricVideoClipBuilder.build(payload(lines, listOf(1, 2)), endNudgeMs = -10_300L)
    assertTrue(trimmed.durationMs >= 2_000L)
    assertEquals(pulledBack.endMs - 10_300L, trimmed.endMs)
  }
}
