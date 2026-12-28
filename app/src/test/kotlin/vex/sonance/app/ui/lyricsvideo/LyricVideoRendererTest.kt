package vex.sonance.app.ui.lyricsvideo

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import vex.sonance.app.lyrics.WordTimestamp

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class LyricVideoRendererTest {

  private fun sampleClip(): LyricVideoClip =
    LyricVideoClip(
      mediaId = "song_1",
      songTitle = "Starlight Signal",
      artistName = "Sonance Artist",
      coverUrl = null,
      songDurationMs = 180_000L,
      startMs = 10_000L,
      endMs = 20_000L,
      lines =
        listOf(
          LyricVideoLine(
            text = "Hold onto the night sky",
            startMs = 350L,
            endMs = 4_000L,
            words =
              listOf(
                WordTimestamp("Hold", 0.35, 1.0),
                WordTimestamp("onto", 1.0, 1.7),
                WordTimestamp("the", 1.7, 2.2),
                WordTimestamp("night", 2.2, 3.0),
                WordTimestamp("sky", 3.0, 3.8),
              ),
            romanizedText = "romanized preview",
            translatedText = "translated preview",
          ),
          LyricVideoLine(
            text = "Until the dawn arrives",
            startMs = 7_500L,
            endMs = 9_500L,
            words = null,
            romanizedText = null,
            translatedText = null,
          ),
        ),
      instrumentalGaps = listOf(LyricVideoGap(4_000L, 7_500L)),
      isSynced = true,
      wasBridged = false,
      wasDurationCapped = false,
    )

  @Test
  fun drawFrame_succeedsAcrossAllStylesAndRatios() {
    val cover =
      createBitmap(64, 64).apply {
        eraseColor(Color.rgb(42, 95, 180))
      }
    val assets =
      LyricVideoRenderAssets(
        coverBitmap = cover,
        blurredBgBitmap = cover,
        customBgBitmap = null,
        paletteColors = listOf(Color.rgb(42, 95, 180), Color.rgb(180, 62, 120)),
        typeface = Typeface.SANS_SERIF,
      )
    val clip = sampleClip()

    for (cardStyle in LyricVideoCardStyle.entries) {
      for (ratio in LyricAspectRatio.entries) {
        val width = (360 * ratio.ratio).toInt().coerceAtLeast(240)
        val height = 360
        val bitmap = createBitmap(width, height)

        for (bg in LyricVideoBackgroundStyle.entries) {
          val canvas = Canvas(bitmap)
          LyricVideoRenderer.drawFrame(
            canvas = canvas,
            width = width,
            height = height,
            relativeTimeMs = 2_100L,
            config =
              LyricVideoConfig(
                cardStyle = cardStyle,
                aspectRatio = ratio,
                backgroundStyle = bg,
                showTranslation = true,
                showRomanization = true,
                showWatermark = true,
              ),
            clip = clip,
            assets = assets,
          )
          val shadowCanvas = Shadows.shadowOf(canvas)
          assertTrue(shadowCanvas.rectPaintHistoryCount > 0)
        }
      }
    }
  }

  @Test
  fun drawFrame_handlesNullCoverAndInstrumentalGapSafely() {
    val assets =
      LyricVideoRenderAssets(
        coverBitmap = null,
        blurredBgBitmap = null,
        customBgBitmap = null,
        paletteColors = emptyList(),
        typeface = Typeface.DEFAULT,
      )
    val bitmap = createBitmap(270, 480)
    val canvas = Canvas(bitmap)

    LyricVideoRenderer.drawFrame(
      canvas = canvas,
      width = 270,
      height = 480,
      relativeTimeMs = 5_500L,
      config =
        LyricVideoConfig(
          cardStyle = LyricVideoCardStyle.FOCUS,
          aspectRatio = LyricAspectRatio.PORTRAIT_9_16,
          backgroundStyle = LyricVideoBackgroundStyle.GLASS,
          showWatermark = false,
        ),
      clip = sampleClip(),
      assets = assets,
    )

    val shadowCanvas = Shadows.shadowOf(canvas)
    assertTrue(shadowCanvas.rectPaintHistoryCount > 0)
    assertTrue(shadowCanvas.roundRectPaintHistoryCount >= 4)
  }

  @Test
  fun solidMode_keepsLightForegroundWithBrightCoverPalette() {
    val brightCover = createBitmap(32, 32).apply { eraseColor(Color.rgb(215, 238, 248)) }
    val assets =
      LyricVideoRenderAssets(
        coverBitmap = brightCover,
        blurredBgBitmap = brightCover,
        customBgBitmap = null,
        paletteColors = listOf(Color.rgb(215, 238, 248), Color.rgb(190, 220, 235)),
        typeface = Typeface.SANS_SERIF,
      )
    val bitmap = createBitmap(360, 640)
    val canvas = Canvas(bitmap)

    LyricVideoRenderer.drawFrame(
      canvas = canvas,
      width = 360,
      height = 640,
      relativeTimeMs = 2_000L,
      config =
        LyricVideoConfig(
          cardStyle = LyricVideoCardStyle.PLAYER_CARD,
          aspectRatio = LyricAspectRatio.PORTRAIT_9_16,
          backgroundStyle = LyricVideoBackgroundStyle.SOLID,
          showWatermark = true,
        ),
      clip = sampleClip(),
      assets = assets,
    )

    val shadowCanvas = Shadows.shadowOf(canvas)
    val drawnEvents = (0 until shadowCanvas.textHistoryCount).map { shadowCanvas.getDrawnTextEvent(it) }
    val coloredEvents = drawnEvents.filter { Color.alpha(it.paint.color) > 0 }
    val textColors = coloredEvents.map { it.paint.color }
    val summary = coloredEvents.joinToString { "${it.text}=0x${Integer.toHexString(it.paint.color)}" }
    assertTrue(
      "Expected at least one bright white foreground text item, got: $summary",
      textColors.any {
        Color.red(it) == 255 && Color.green(it) == 255 && Color.blue(it) == 255 && Color.alpha(it) >= 200
      },
    )
    assertTrue(
      "Expected no near-black text on dark solid surface, got: $summary",
      textColors.none { Color.red(it) < 40 && Color.green(it) < 40 && Color.blue(it) < 40 },
    )
  }

  @Test
  fun karaokeWordProgress_isStrictlyMonotonicAcrossPausesAndOverlaps() {
    val line =
      LyricVideoLine(
        text = "Don't stop believing tonight",
        startMs = 0L,
        endMs = 4_000L,
        words =
          listOf(
            WordTimestamp("Dont", 0.20, 0.80),
            WordTimestamp("stop", 1.10, 1.70),
            WordTimestamp("believing", 1.55, 2.50),
            WordTimestamp("tonight", 2.90, 3.60),
          ),
        romanizedText = null,
        translatedText = null,
      )

    var prevProgress = 0f
    for (t in 0L..4_000L step 16L) {
      val progress = LyricVideoRenderer.computeKaraokeProgressChar(line, t)
      assertTrue(
        "Karaoke glow moved backwards at ${t}ms: prev=$prevProgress current=$progress",
        progress >= prevProgress,
      )
      prevProgress = progress
    }
    assertTrue(prevProgress > line.text.length)
  }

  @Test
  fun singleLineLyricLayout_neverWrapsAndPansSmoothlyWhenOverflowing() {
    val longSentence =
      "Every single quiet memory we kept underneath the summer stars stays alive tonight forevermore"
    fun makePaint() =
      android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 48f
        typeface = Typeface.SANS_SERIF
      }
    val startPaint = makePaint()
    val endPaint = makePaint()
    val testContentWidth = (startPaint.measureText(longSentence) * 0.45f).toInt().coerceIn(20, 420)
    val (startLayout, startPanX) =
      LyricVideoRenderer.buildSingleLineLyricLayout(
        source = longSentence,
        rawText = longSentence,
        paint = startPaint,
        contentWidth = testContentWidth,
        preferredAlign = android.text.Layout.Alignment.ALIGN_NORMAL,
        progressChar = 0f,
        minScaleRatio = 0.62f,
      )
    val (endLayout, endPanX) =
      LyricVideoRenderer.buildSingleLineLyricLayout(
        source = longSentence,
        rawText = longSentence,
        paint = endPaint,
        contentWidth = testContentWidth,
        preferredAlign = android.text.Layout.Alignment.ALIGN_NORMAL,
        progressChar = longSentence.length.toFloat(),
        minScaleRatio = 0.62f,
      )

    assertTrue("Expected strictly 1 line, was ${startLayout.lineCount}", startLayout.lineCount == 1)
    assertTrue("Expected strictly 1 line, was ${endLayout.lineCount}", endLayout.lineCount == 1)
    assertTrue(
      "Expected shrunk font size in [29.7, 48.0), was ${endPaint.textSize}",
      endPaint.textSize in 29.7f..48f && endPaint.textSize < 48f,
    )
    assertTrue("Expected panX at start to be 0, was $startPanX", startPanX == 0f)
    assertTrue("Expected panX at end to pan left (< 0), was $endPanX", endPanX < 0f)
  }

  @Test
  fun activeSelection_keepsLeadLinePrimaryWhenBackgroundOrSameStartOverlaps() {
    val lines =
      listOf(
        LyricVideoLine(
          text = "my sweet thing",
          startMs = 350L,
          endMs = 2_350L,
          words = null,
          romanizedText = null,
          translatedText = null,
        ),
        LyricVideoLine(
          text = "place to my heart is where you at",
          startMs = 2_350L,
          endMs = 5_550L,
          words = listOf(WordTimestamp("place", 2.35, 2.8), WordTimestamp("at", 4.1, 4.7)),
          romanizedText = null,
          translatedText = null,
        ),
        LyricVideoLine(
          text = "whe-whe-where",
          startMs = 2_400L,
          endMs = 4_900L,
          words = listOf(WordTimestamp("whe-whe-where", 2.40, 3.60)),
          romanizedText = null,
          translatedText = null,
          isBackground = true,
        ),
        LyricVideoLine(
          text = "come back and back",
          startMs = 5_550L,
          endMs = 8_550L,
          words = null,
          romanizedText = null,
          translatedText = null,
        ),
      )

    val duringOverlap = LyricVideoRenderer.resolveActiveLyricSelection(lines, 2_600L)
    assertEquals(1, duringOverlap?.primaryIdx)
    assertEquals(listOf(2), duringOverlap?.coActiveIndices)

    val nextLead = LyricVideoRenderer.resolveActiveLyricSelection(lines, 5_600L)
    assertEquals(3, nextLead?.primaryIdx)
    assertEquals(emptyList<Int>(), nextLead?.coActiveIndices)

    // Same-timestamp untagged lines must also keep the earlier line primary instead of skipping it
    val untaggedSameStart =
      listOf(
        lines[0],
        lines[1].copy(isBackground = false),
        lines[2].copy(startMs = 2_350L, isBackground = false),
        lines[3],
      )
    val sameStartSelection = LyricVideoRenderer.resolveActiveLyricSelection(untaggedSameStart, 2_350L)
    assertEquals(1, sameStartSelection?.primaryIdx)
    assertEquals(listOf(2), sameStartSelection?.coActiveIndices)
  }

  @Test
  fun drawFrame_rendersCoActiveLinesCleanlyAcrossCardStyles() {
    val assets =
      LyricVideoRenderAssets(
        coverBitmap = null,
        blurredBgBitmap = null,
        customBgBitmap = null,
        paletteColors = emptyList(),
        typeface = Typeface.SANS_SERIF,
      )
    val clip =
      sampleClip().copy(
        lines =
          listOf(
            LyricVideoLine(
              text = "place to my heart is where you at",
              startMs = 350L,
              endMs = 3_500L,
              words = listOf(WordTimestamp("place", 0.35, 1.0), WordTimestamp("at", 2.5, 3.2)),
              romanizedText = null,
              translatedText = null,
            ),
            LyricVideoLine(
              text = "whe-whe-where",
              startMs = 400L,
              endMs = 2_800L,
              words = listOf(WordTimestamp("whe-whe-where", 0.4, 2.0)),
              romanizedText = null,
              translatedText = null,
              isBackground = true,
            ),
          ),
        instrumentalGaps = emptyList(),
      )

    for (style in LyricVideoCardStyle.entries) {
      val bitmap = createBitmap(360, 640)
      val canvas = Canvas(bitmap)
      LyricVideoRenderer.drawFrame(
        canvas = canvas,
        width = 360,
        height = 640,
        relativeTimeMs = 1_200L,
        config = LyricVideoConfig(cardStyle = style),
        clip = clip,
        assets = assets,
      )
      assertTrue(Shadows.shadowOf(canvas).rectPaintHistoryCount > 0)
    }
  }

  @Test
  fun karaokeWordProgress_immediatelyHighlightsWordsCompletedBeforeClipStart() {
    val line =
      LyricVideoLine(
        text = "my sweet thing",
        startMs = 0L,
        endMs = 2_000L,
        words =
          listOf(
            WordTimestamp("my", 0.0, 0.0),
            WordTimestamp("sweet", 0.0, 0.4),
            WordTimestamp("thing", 0.4, 1.2),
          ),
        romanizedText = null,
        translatedText = null,
      )

    val atStart = LyricVideoRenderer.computeKaraokeProgressChar(line, 0L)
    assertTrue("Expected completed first word 'my' + gap already highlighted at t=0, got $atStart", atStart >= 3f)
  }
}
