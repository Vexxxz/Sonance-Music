package vex.sonance.app.ui.component

import android.graphics.BlurMaskFilter
import android.graphics.Typeface
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlinx.coroutines.isActive
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.constants.LyricsRomanizeAsMainKey
import vex.sonance.app.lyrics.LyricsEntry
import vex.sonance.app.ui.screens.settings.LyricsPosition
import vex.sonance.app.utils.rememberPreference

data class HyphenGroupWord(
  val pos: Int,
  val groupSize: Int,
  val isLast: Boolean,
  val groupStartMs: Long,
  val groupEndMs: Long,
)

private data class MetroWordTimestamp(
  val text: String,
  val startTime: Double,
  val endTime: Double,
  val hasTrailingSpace: Boolean,
)

private data class CharToWordMapping(
  val wordIndices: IntArray,
  val charOffsetsInWord: IntArray,
  val wordLengths: IntArray,
)

private data class WordProgressState(
  val sungFactor: Float,
  val word: MetroWordTimestamp?,
  val isSung: Boolean,
)

private val ComplexUnicodeBlocks =
  setOf(
    Character.UnicodeBlock.DEVANAGARI,
    Character.UnicodeBlock.BENGALI,
    Character.UnicodeBlock.GURMUKHI,
    Character.UnicodeBlock.GUJARATI,
    Character.UnicodeBlock.ORIYA,
    Character.UnicodeBlock.TAMIL,
    Character.UnicodeBlock.TELUGU,
    Character.UnicodeBlock.KANNADA,
    Character.UnicodeBlock.MALAYALAM,
    Character.UnicodeBlock.SINHALA,
    Character.UnicodeBlock.THAI,
    Character.UnicodeBlock.LAO,
    Character.UnicodeBlock.TIBETAN,
    Character.UnicodeBlock.MYANMAR,
    Character.UnicodeBlock.KHMER,
  )

fun String.containsComplexScript(): Boolean = any { char ->
  val directionality = Character.getDirectionality(char)
  directionality == Character.DIRECTIONALITY_RIGHT_TO_LEFT ||
    directionality == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC ||
    Character.UnicodeBlock.of(char) in ComplexUnicodeBlocks
}

@Composable
fun MetroLyricsLine(
  entry: LyricsEntry,
  nextEntryTime: Long?,
  effectivePlaybackPosition: Long,
  lyricsOffset: Long = 0L,
  isSynced: Boolean,
  isActive: Boolean,
  distanceFromCurrent: Int,
  lyricsTextPosition: LyricsPosition,
  textColor: Color,
  showRomanized: Boolean,
  showTranslated: Boolean,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  isSelected: Boolean,
  isSelectionModeActive: Boolean,
  isAutoScrollActive: Boolean,
  expressiveAccent: Color,
  lyricsTextSize: Float = 36f,
  lyricsLineSpacing: Float = 1.3f,
  modifier: Modifier = Modifier,
) {
  val (romanizeAsMain) = rememberPreference(LyricsRomanizeAsMainKey, false)
  val romanizedTextState by entry.romanizedTextFlow.collectAsState()
  val isRomanizedAvailable = romanizedTextState != null

  val mainTextRaw =
    if (showRomanized && romanizeAsMain && isRomanizedAvailable) romanizedTextState else entry.text
  val subTextRaw =
    when {
      showRomanized && romanizeAsMain && isRomanizedAvailable -> entry.text
      showRomanized -> romanizedTextState
      else -> null
    }

  val mainText =
    if (entry.isBackground) mainTextRaw?.removePrefix("(")?.removeSuffix(")").orEmpty()
    else mainTextRaw.orEmpty()
  val subText =
    if (entry.isBackground) subTextRaw?.removePrefix("(")?.removeSuffix(")") else subTextRaw

  val focusedAlpha = if (entry.isBackground) 0.5f else 0.3f
  val targetAlpha =
    when {
      !isSynced || (isSelectionModeActive && isSelected) -> 1f
      entry.isBackground || isActive -> 1f
      isAutoScrollActive && distanceFromCurrent >= 0 ->
        when (distanceFromCurrent) {
          0 -> focusedAlpha
          1,
          2 -> 0.2f
          3 -> 0.15f
          4 -> 0.1f
          else -> 0.08f
        }
      else -> 0.2f
    }

  val animatedAlpha by
    animateFloatAsState(
      targetValue = targetAlpha,
      animationSpec = tween(durationMillis = 300),
      label = "lineAlpha",
    )
  val scale by
    animateFloatAsState(
      targetValue = if (isActive) 1f else 0.85f,
      animationSpec = tween(durationMillis = 400),
      label = "lineScale",
    )

  val agentAlignment = resolveAgentAlignment(entry, lyricsTextPosition)
  val agentTextAlign = resolveAgentTextAlign(entry, lyricsTextPosition)

  val lyricStyle =
    TextStyle(
      fontSize = lyricsTextSize.sp,
      fontWeight = FontWeight.Bold,
      fontStyle = if (entry.isBackground) FontStyle.Italic else FontStyle.Normal,
      lineHeight = (lyricsTextSize * lyricsLineSpacing).sp,
      letterSpacing = (-0.5).sp,
      textAlign = agentTextAlign,
      platformStyle = PlatformTextStyle(includeFontPadding = false),
      lineHeightStyle =
        LineHeightStyle(
          alignment = LineHeightStyle.Alignment.Center,
          trim = LineHeightStyle.Trim.Both,
        ),
    )

  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .clip(RoundedCornerShape(16.dp))
        .combinedClickable(enabled = true, onClick = onClick, onLongClick = onLongClick)
        .background(
          if (isSelected && isSelectionModeActive)
            MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
          else Color.Transparent
        )
        .padding(horizontal = 24.dp, vertical = (8 * lyricsLineSpacing).dp),
    horizontalAlignment = agentAlignment,
  ) {
    val normalizedWords =
      remember(entry.time, mainText, entry.words, nextEntryTime, showRomanized, romanizeAsMain, isRomanizedAvailable, isSynced) {
        if (
          !entry.words.isNullOrEmpty() &&
            (!showRomanized || !romanizeAsMain || !isRomanizedAvailable || mainText == entry.text)
        ) {
          buildEffectiveWordTimestamps(
            item = entry,
            nextEntryTime = nextEntryTime,
            mainText = mainText,
            useRomanizedMain = false,
            isSynced = isSynced,
            allowSyntheticFallback = false,
          )
        } else {
          emptyList()
        }
      }
    val effectiveWords: List<MetroWordTimestamp> =
      normalizedWords.mapIndexed { idx, word ->
        MetroWordTimestamp(
          text = word.text,
          startTime = word.startTime,
          endTime = word.endTime,
          hasTrailingSpace = idx < normalizedWords.lastIndex,
        )
      }

    val baseLineColor =
      expressiveAccent.copy(alpha = if (entry.isBackground) focusedAlpha else animatedAlpha)

    if (
      isSynced &&
        effectiveWords.isNotEmpty() &&
        (isActive || distanceFromCurrent <= 3) &&
        mainText.isNotEmpty()
    ) {
      WordLevelCanvasLyrics(
        mainText = mainText,
        words = effectiveWords,
        isActiveLine = isActive,
        effectivePlaybackPosition = effectivePlaybackPosition,
        lyricsOffset = lyricsOffset,
        lyricStyle = lyricStyle,
        lineColor = if (isActive && !entry.isBackground) expressiveAccent else baseLineColor,
        expressiveAccent = expressiveAccent,
        isBackground = entry.isBackground,
        focusedAlpha = focusedAlpha,
        alignment = agentTextAlign,
      )
    } else {
      Text(
        text = mainText,
        style =
          lyricStyle.copy(
            color = if (isActive && !entry.isBackground) expressiveAccent else baseLineColor
          ),
        modifier = Modifier.fillMaxWidth(),
      )
    }

    if (subText != null) {
      Text(
        text = subText,
        fontSize = 18.sp,
        color = baseLineColor.copy(alpha = 0.6f),
        textAlign = agentTextAlign,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 2.dp).fillMaxWidth(),
        lineHeight = (18 * lyricsLineSpacing.coerceAtMost(1.3f)).sp,
      )
    }

    if (showTranslated) {
      LyricsTranslatedCaption(
        entry = entry,
        fontSizeSp = 16f,
        lineSpacing = lyricsLineSpacing,
        color = expressiveAccent.copy(alpha = 0.8f),
        textAlign = agentTextAlign,
      )
    }
  }
}

private fun buildFallbackMetroWords(
  mainText: String,
  entryTimeMs: Long,
  nextEntryTimeMs: Long?,
): List<MetroWordTimestamp> {
  val words = mainText.split(Regex("\\s+")).filter { it.isNotBlank() }
  if (words.isEmpty()) return emptyList()
  val rawSpanMs = ((nextEntryTimeMs ?: (entryTimeMs + 4000L)) - entryTimeMs).coerceAtLeast(220L)
  val activeSpanSec = computeSyntheticWordSpanMs(words, rawSpanMs) / 1000.0
  val totalChars = words.sumOf { it.length + 1 }.coerceAtLeast(1)
  var cursorSec = entryTimeMs / 1000.0

  return words.mapIndexed { idx, wordText ->
    val weight = wordText.length + if (idx < words.lastIndex) 1 else 0
    val wordDurSec = ((activeSpanSec * weight) / totalChars).coerceAtLeast(0.08)
    val start = cursorSec
    cursorSec += wordDurSec
    MetroWordTimestamp(
      text = wordText,
      startTime = start,
      endTime = start + wordDurSec,
      hasTrailingSpace = idx < words.lastIndex,
    )
  }
}

@Composable
private fun WordLevelCanvasLyrics(
  mainText: String,
  words: List<MetroWordTimestamp>,
  isActiveLine: Boolean,
  effectivePlaybackPosition: Long,
  lyricsOffset: Long = 0L,
  lyricStyle: TextStyle,
  lineColor: Color,
  expressiveAccent: Color,
  isBackground: Boolean,
  focusedAlpha: Float,
  alignment: TextAlign,
) {
  val density = LocalDensity.current
  val textMeasurer = rememberTextMeasurer()
  val glowPaint = remember { android.graphics.Paint().apply { isAntiAlias = true } }
  val playerConnection = LocalPlayerConnection.current
  val isPlaying by
    playerConnection?.isEffectivelyPlaying?.collectAsState() ?: remember { mutableStateOf(false) }

  val latestEffectivePosition by rememberUpdatedState(effectivePlaybackPosition)
  var smoothPosition by remember { mutableLongStateOf(effectivePlaybackPosition) }

  LaunchedEffect(isActiveLine, isPlaying) {
    if (!isActiveLine || playerConnection == null || !isPlaying) {
      smoothPosition = latestEffectivePosition
      return@LaunchedEffect
    }
    var lastPos = latestEffectivePosition
    var lastUpdateTime = System.currentTimeMillis()
    while (isActive) {
      withFrameMillis {
        val now = System.currentTimeMillis()
        val currentEffectivePos = latestEffectivePosition
        if (currentEffectivePos != lastPos) {
          lastPos = currentEffectivePos
          lastUpdateTime = now
        }
        val elapsed = (now - lastUpdateTime).coerceAtMost(250L)
        smoothPosition = lastPos + elapsed
      }
    }
  }

  LaunchedEffect(effectivePlaybackPosition, isActiveLine) {
    if (!isActiveLine) {
      smoothPosition = effectivePlaybackPosition
    }
  }

  val (effectiveWords, effectiveToOriginalIdx) =
    remember(words, isBackground) { splitHyphenatedWords(words) }

  val charToWordData =
    remember(mainText, effectiveWords, isBackground) {
      mapCharactersToWords(mainText, effectiveWords, isBackground)
    }

  val hyphenGroupData = remember(effectiveWords) { buildHyphenGroups(effectiveWords) }

  BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
    val maxWidthPx = constraints.maxWidth
    val layoutResult =
      remember(mainText, maxWidthPx, lyricStyle) {
        textMeasurer.measure(
          text = mainText,
          style = lyricStyle,
          constraints = Constraints(minWidth = maxWidthPx, maxWidth = maxWidthPx),
          softWrap = true,
        )
      }
    val letterLayouts =
      remember(mainText, lyricStyle) {
        mainText.map { textMeasurer.measure(it.toString(), lyricStyle) }
      }
    val useSafeRendering = remember(mainText) { mainText.containsComplexScript() }

    Canvas(
      modifier =
        Modifier.fillMaxWidth()
          .height(with(density) { layoutResult.size.height.toDp() })
          .graphicsLayer(clip = false)
    ) {
      if (mainText.isEmpty()) return@Canvas
      if (!isActiveLine) {
        drawText(layoutResult, color = lineColor)
        return@Canvas
      }

      val wordFactors = effectiveWords.map { word ->
        val wStartMs = (word.startTime * 1000).toLong()
        val wEndMs = (word.endTime * 1000).toLong()
        val isWordSung = smoothPosition > wEndMs
        val isWordActive = smoothPosition in wStartMs..wEndMs
        val sungFactor =
          when {
            isWordSung -> 1f
            isWordActive ->
              ((smoothPosition - wStartMs).toFloat() / (wEndMs - wStartMs).coerceAtLeast(1))
                .coerceIn(0f, 1f)
            else -> 0f
          }
        WordProgressState(sungFactor, word, isWordSung)
      }

      val wordWobbles = computeWordWobbles(words, smoothPosition)
      val lineTotalPushes =
        computeLineTotalPushes(
          mainText = mainText,
          layoutResult = layoutResult,
          charToWordData = charToWordData,
          effectiveToOriginalIdx = effectiveToOriginalIdx,
          wordFactors = wordFactors,
          wordWobbles = wordWobbles,
          hyphenGroupData = hyphenGroupData,
          smoothPosition = smoothPosition,
        )
      val lineCurrentPushes = FloatArray(layoutResult.lineCount)

      for (i in mainText.indices) {
        val lineIdx = layoutResult.getLineForOffset(i)
        val charBounds = layoutResult.getBoundingBox(i)
        val wordIdx = charToWordData.wordIndices[i]
        val originalWordIdx = if (wordIdx != -1) effectiveToOriginalIdx[wordIdx] else -1
        val state = if (wordIdx != -1) wordFactors[wordIdx] else WordProgressState(0f, null, false)
        val wobble = if (originalWordIdx != -1) wordWobbles[originalWordIdx] else 0f
        val groupWord = if (wordIdx != -1) hyphenGroupData[wordIdx] else null

        val alignShift =
          when (alignment) {
            TextAlign.Center -> -lineTotalPushes[lineIdx] / 2f
            TextAlign.Right -> -lineTotalPushes[lineIdx]
            else -> 0f
          }

        val charLp = computeCharProgress(state.word, charToWordData, i, smoothPosition)
        val crescendoDelta =
          computeCrescendoDelta(
            groupWord = groupWord,
            sungFactor = state.sungFactor,
            smoothPosition = smoothPosition,
            decay = 3.5f,
            freq = 5.0f,
          )
        val nudgeScale =
          if (state.word != null && !state.isSung && state.sungFactor > 0f) {
            0.038f * sin(charLp * PI.toFloat()) * exp(-3f * charLp)
          } else 0f

        val charScaleX = 1f + (wobble * 0.025f) + crescendoDelta + nudgeScale * 0.3f
        val charScaleY = 1f + (wobble * 0.015f) + crescendoDelta + nudgeScale

        val waveOffset = computeGroupWaveOffset(groupWord, smoothPosition, i)

        withTransform({
          translate(
            left = alignShift + lineCurrentPushes[lineIdx] + charBounds.left,
            top = charBounds.top + waveOffset,
          )
          if (wordIdx != -1) {
            scale(
              charScaleX,
              charScaleY,
              pivot = Offset(charBounds.width / 2f, charBounds.height),
            )
          }
        }) {
          if (
            !useSafeRendering && state.word != null && !state.isSung && state.sungFactor > 0.001f
          ) {
            drawCharacterGlow(
              word = state.word,
              sungFactor = state.sungFactor,
              letterLayout = letterLayouts[i],
              lyricStyle = lyricStyle,
              accent = expressiveAccent,
              glowPaint = glowPaint,
            )
          }

          val baseAlpha =
            if (state.isSung || charLp > 0.99f) 1f
            else focusedAlpha + (1f - focusedAlpha) * state.sungFactor
          val charColor =
            expressiveAccent.copy(alpha = if (wordIdx == -1) focusedAlpha else baseAlpha)

          if (useSafeRendering) {
            val layoutOffset = Offset(-charBounds.left, -charBounds.top)
            clipRect(left = 0f, top = 0f, right = charBounds.width, bottom = charBounds.height) {
              drawText(layoutResult, topLeft = layoutOffset, color = charColor)
            }
            if (!state.isSung && charLp > 0f && charLp < 1f) {
              drawSweepingFill(charBounds.width, charBounds.height, charLp, expressiveAccent) { c ->
                drawText(layoutResult, topLeft = layoutOffset, color = c)
              }
            }
          } else {
            drawText(letterLayouts[i], color = charColor)
            if (!state.isSung && charLp > 0f && charLp < 1f) {
              drawSweepingFill(charBounds.width, charBounds.height, charLp, expressiveAccent) { c ->
                drawText(letterLayouts[i], color = c)
              }
            }
          }
        }
        lineCurrentPushes[lineIdx] += charBounds.width * (charScaleX - 1f)
      }
    }
  }
}

private fun splitHyphenatedWords(
  words: List<MetroWordTimestamp>
): Pair<List<MetroWordTimestamp>, List<Int>> {
  val result = mutableListOf<MetroWordTimestamp>()
  val originalIndices = mutableListOf<Int>()
  words.forEachIndexed { originalIdx, word ->
    val shouldSplit =
      word.text.contains('-') && word.text.length > 1 && (!word.hasTrailingSpace || words.size == 1)
    if (!shouldSplit) {
      result.add(word)
      originalIndices.add(originalIdx)
      return@forEachIndexed
    }

    val segments = buildList {
      var start = 0
      for (i in word.text.indices) {
        if (word.text[i] == '-') {
          add(word.text.substring(start, i + 1))
          start = i + 1
        }
      }
      if (start < word.text.length) add(word.text.substring(start))
    }

    if (segments.size <= 1) {
      result.add(word)
      originalIndices.add(originalIdx)
    } else {
      val segmentDuration = (word.endTime - word.startTime) / segments.size
      segments.forEachIndexed { index, segmentText ->
        result.add(
          MetroWordTimestamp(
            text = segmentText,
            startTime = word.startTime + index * segmentDuration,
            endTime = word.startTime + (index + 1) * segmentDuration,
            hasTrailingSpace = index == segments.lastIndex && word.hasTrailingSpace,
          )
        )
        originalIndices.add(originalIdx)
      }
    }
  }
  return result to originalIndices
}

private fun mapCharactersToWords(
  mainText: String,
  effectiveWords: List<MetroWordTimestamp>,
  isBackground: Boolean,
): CharToWordMapping {
  val wordIdxMap = IntArray(mainText.length) { -1 }
  val charInWordMap = IntArray(mainText.length) { 0 }
  val wordLenMap = IntArray(mainText.length) { 1 }
  var currentPos = 0

  effectiveWords.forEachIndexed { wordIdx, word ->
    val rawWordText =
      if (isBackground) {
        word.text
          .let { if (wordIdx == 0) it.removePrefix("(") else it }
          .let { if (wordIdx == effectiveWords.lastIndex) it.removeSuffix(")") else it }
      } else {
        word.text
      }
    val indexInMain = mainText.indexOf(rawWordText, currentPos)
    if (indexInMain != -1) {
      for (i in rawWordText.indices) {
        val pos = indexInMain + i
        wordIdxMap[pos] = wordIdx
        charInWordMap[pos] = i
        wordLenMap[pos] = rawWordText.length
      }
      val spacePos = indexInMain + rawWordText.length
      if (spacePos < mainText.length && mainText[spacePos] == ' ') {
        wordIdxMap[spacePos] = wordIdx
        charInWordMap[spacePos] = rawWordText.length
        wordLenMap[spacePos] = rawWordText.length + 1
      }
      currentPos = indexInMain + rawWordText.length
    }
  }
  return CharToWordMapping(wordIdxMap, charInWordMap, wordLenMap)
}

private fun buildHyphenGroups(effectiveWords: List<MetroWordTimestamp>): Map<Int, HyphenGroupWord> {
  val map = mutableMapOf<Int, HyphenGroupWord>()
  var currentGroup = mutableListOf<Int>()
  effectiveWords.forEachIndexed { wordIdx, word ->
    currentGroup.add(wordIdx)
    if (!word.text.endsWith("-")) {
      if (currentGroup.size > 1) {
        val groupSize = currentGroup.size
        val groupStartMs = (effectiveWords[currentGroup.first()].startTime * 1000).toLong()
        val groupEndMs = (word.endTime * 1000).toLong()
        currentGroup.forEachIndexed { pos, idx ->
          map[idx] = HyphenGroupWord(pos, groupSize, pos == groupSize - 1, groupStartMs, groupEndMs)
        }
      }
      currentGroup = mutableListOf()
    }
  }
  return map
}

private fun computeWordWobbles(words: List<MetroWordTimestamp>, smoothPosition: Long): FloatArray =
  FloatArray(words.size) { idx ->
    val startMs = (words[idx].startTime * 1000).toLong()
    val timeSinceStart = (smoothPosition - startMs).toFloat()
    when {
      timeSinceStart !in 0f..750f -> 0f
      timeSinceStart < 125f -> timeSinceStart / 125f
      else -> (1f - (timeSinceStart - 125f) / 625f).coerceAtLeast(0f)
    }
  }

private fun computeCrescendoDelta(
  groupWord: HyphenGroupWord?,
  sungFactor: Float,
  smoothPosition: Long,
  decay: Float,
  freq: Float,
): Float {
  if (groupWord == null) return 0f
  val pOut = ((smoothPosition - groupWord.groupEndMs).toFloat() / 600f).coerceIn(0f, 1f)
  val peakScale = 0.06f
  val baseScalePerSegment = 0.012f
  return when {
    pOut > 0f ->
      (groupWord.pos * baseScalePerSegment + peakScale) *
        exp(-decay * pOut) *
        cos(freq * pOut * PI.toFloat()) *
        (1f - pOut)
    groupWord.isLast ->
      groupWord.pos * baseScalePerSegment +
        peakScale *
          (1f -
            exp(-decay * sungFactor) * cos(freq * sungFactor * PI.toFloat()) * (1f - sungFactor))
    else ->
      groupWord.pos * baseScalePerSegment + (if (sungFactor > 0f) 0.02f * (1f - sungFactor) else 0f)
  }
}

private fun computeCharProgress(
  word: MetroWordTimestamp?,
  mapping: CharToWordMapping,
  charIndex: Int,
  smoothPosition: Long,
): Float {
  if (word == null) return 0f
  val sMs = word.startTime * 1000
  val dur = (word.endTime * 1000 - sMs).coerceAtLeast(100.0)
  val wProg = (smoothPosition.toDouble() - sMs) / dur
  val cInW = mapping.charOffsetsInWord[charIndex].toDouble()
  val wLen = mapping.wordLengths[charIndex].toDouble()
  return ((wProg - cInW / wLen) * wLen).coerceIn(0.0, 1.0).toFloat()
}

private fun computeLineTotalPushes(
  mainText: String,
  layoutResult: TextLayoutResult,
  charToWordData: CharToWordMapping,
  effectiveToOriginalIdx: List<Int>,
  wordFactors: List<WordProgressState>,
  wordWobbles: FloatArray,
  hyphenGroupData: Map<Int, HyphenGroupWord>,
  smoothPosition: Long,
): FloatArray {
  val lineTotalPushes = FloatArray(layoutResult.lineCount)
  for (i in mainText.indices) {
    val lineIdx = layoutResult.getLineForOffset(i)
    val wordIdx = charToWordData.wordIndices[i]
    val originalWordIdx = if (wordIdx != -1) effectiveToOriginalIdx[wordIdx] else -1
    val state = if (wordIdx != -1) wordFactors[wordIdx] else WordProgressState(0f, null, false)
    val wobble = if (originalWordIdx != -1) wordWobbles[originalWordIdx] else 0f
    val crescendoDeltaX =
      computeCrescendoDelta(
        groupWord = if (wordIdx != -1) hyphenGroupData[wordIdx] else null,
        sungFactor = state.sungFactor,
        smoothPosition = smoothPosition,
        decay = 2.5f,
        freq = 10.0f,
      )
    val charLp = computeCharProgress(state.word, charToWordData, i, smoothPosition)
    val nudgeScale =
      if (state.word != null && !state.isSung && state.sungFactor > 0f) {
        0.038f * sin(charLp * PI.toFloat()) * exp(-3f * charLp)
      } else 0f
    val charScaleX = 1f + (wobble * 0.025f) + crescendoDeltaX + (nudgeScale * 0.3f)
    lineTotalPushes[lineIdx] += layoutResult.getBoundingBox(i).width * (charScaleX - 1f)
  }
  return lineTotalPushes
}

private fun computeGroupWaveOffset(
  groupWord: HyphenGroupWord?,
  smoothPosition: Long,
  charIndex: Int,
): Float {
  if (groupWord == null) return 0f
  val timeInGroup = (smoothPosition - groupWord.groupStartMs).toFloat()
  val timeToGroupEnd = (groupWord.groupEndMs - smoothPosition).toFloat()
  val waveFade = (timeInGroup / 200f).coerceIn(0f, 1f) * (timeToGroupEnd / 200f).coerceIn(0f, 1f)
  if (waveFade <= 0.01f) return 0f
  return sin(System.currentTimeMillis() * 0.006f + charIndex * 0.4f) * 3.24f * waveFade
}

private fun DrawScope.drawCharacterGlow(
  word: MetroWordTimestamp,
  sungFactor: Float,
  letterLayout: TextLayoutResult,
  lyricStyle: TextStyle,
  accent: Color,
  glowPaint: android.graphics.Paint,
) {
  val dur = (word.endTime - word.startTime) * 1000
  val impactRatio = dur.toFloat() / word.text.length.coerceAtLeast(1)
  val fadeFactor = (sungFactor * 5f).coerceIn(0f, 1f) * ((1f - sungFactor) * 8f).coerceIn(0f, 1f)
  val impactFactor =
    (((impactRatio - 100f) / 250f).coerceIn(0f, 1f) * 0.6f +
        ((dur.toFloat() - 300f) / 1500f).coerceIn(0f, 1f) * 0.4f)
      .coerceIn(0f, 1f) * fadeFactor
  if (impactFactor <= 0.01f) return

  val glowAlpha = (0.35f * impactFactor).coerceIn(0f, 0.4f)
  val glowRadius = 12.dp.toPx() * impactFactor
  drawIntoCanvas { canvas ->
    glowPaint.maskFilter = BlurMaskFilter(glowRadius, BlurMaskFilter.Blur.NORMAL)
    glowPaint.color = accent.copy(alpha = glowAlpha).toArgb()
    glowPaint.textSize = lyricStyle.fontSize.toPx()
    glowPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    canvas.nativeCanvas.drawText(
      letterLayout.layoutInput.text.text,
      0f,
      letterLayout.firstBaseline,
      glowPaint,
    )
  }
}

private inline fun DrawScope.drawSweepingFill(
  charWidth: Float,
  charHeight: Float,
  charLp: Float,
  accent: Color,
  drawWithColor: (Color) -> Unit,
) {
  val fXL = charWidth * charLp
  val eW = (charWidth * 0.45f).coerceAtLeast(1f)
  val sWL = (fXL - eW).coerceAtLeast(0f)
  if (sWL > 0f) {
    clipRect(left = 0f, top = 0f, right = sWL, bottom = charHeight) { drawWithColor(accent) }
  }
  for (j in 0 until 12) {
    val start = sWL + (j * eW / 12f)
    val end = (sWL + ((j + 1) * eW / 12f) + 0.5f).coerceAtMost(fXL)
    if (end > start) {
      clipRect(left = start, top = 0f, right = end, bottom = charHeight) {
        drawWithColor(accent.copy(alpha = 1f - (j + 0.5f) / 12f))
      }
    }
  }
}
