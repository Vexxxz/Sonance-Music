package vex.sonance.app.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.BreakIterator
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import vex.sonance.app.constants.LyricsAnimationStyle
import vex.sonance.app.lyrics.LyricsEntry
import vex.sonance.app.lyrics.WordTimestamp
import vex.sonance.app.ui.screens.settings.LyricsPosition
import vex.sonance.app.ui.theme.rememberStageReducedMotion

internal fun resolveAgentAlignment(
  entry: LyricsEntry,
  lyricsTextPosition: LyricsPosition,
): Alignment.Horizontal =
  when {
    entry.isBackground -> Alignment.CenterHorizontally
    entry.agent == "v1" -> Alignment.Start
    entry.agent == "v2" -> Alignment.End
    entry.agent == "v1000" -> Alignment.CenterHorizontally
    else ->
      when (lyricsTextPosition) {
        LyricsPosition.LEFT -> Alignment.Start
        LyricsPosition.CENTER -> Alignment.CenterHorizontally
        LyricsPosition.RIGHT -> Alignment.End
      }
  }

internal fun resolveAgentTextAlign(
  entry: LyricsEntry,
  lyricsTextPosition: LyricsPosition,
): TextAlign =
  when {
    entry.isBackground -> TextAlign.Center
    entry.agent == "v1" -> TextAlign.Left
    entry.agent == "v2" -> TextAlign.Right
    entry.agent == "v1000" -> TextAlign.Center
    else -> positionToTextAlign(lyricsTextPosition)
  }

internal fun positionToTextAlign(position: LyricsPosition): TextAlign =
  when (position) {
    LyricsPosition.LEFT -> TextAlign.Left
    LyricsPosition.CENTER -> TextAlign.Center
    LyricsPosition.RIGHT -> TextAlign.Right
  }

internal fun isLyricsLineActive(
  index: Int,
  item: LyricsEntry,
  lines: List<LyricsEntry>,
  displayedCurrentLineIndex: Int,
): Boolean {
  if (index == displayedCurrentLineIndex) return true
  if (displayedCurrentLineIndex !in lines.indices) return false
  return item.time == lines[displayedCurrentLineIndex].time
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun StandardLyricsLineItem(
  index: Int,
  item: LyricsEntry,
  lines: List<LyricsEntry>,
  displayedCurrentLineIndex: Int,
  currentLineIndex: Int,
  effectivePlaybackPosition: Long,
  currentPlaybackPosition: Long,
  isSynced: Boolean,
  isAutoScrollEnabled: Boolean,
  isPlaying: Boolean = true,
  isSelectionModeActive: Boolean,
  isSelected: Boolean,
  isPrevSelected: Boolean,
  isNextSelected: Boolean,
  hasActiveTranslations: Boolean,
  prefs: LyricsDisplayPrefs,
  expressiveAccent: Color,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
) {
  val reducedMotion = rememberStageReducedMotion()
  val cornerShape =
    if (isSelected && isSelectionModeActive) {
      RoundedCornerShape(
        topStart = if (isPrevSelected) 0.dp else 16.dp,
        topEnd = if (isPrevSelected) 0.dp else 16.dp,
        bottomStart = if (isNextSelected) 0.dp else 16.dp,
        bottomEnd = if (isNextSelected) 0.dp else 16.dp,
      )
    } else {
      RoundedCornerShape(16.dp)
    }

  val isCurrentLine = isLyricsLineActive(index, item, lines, displayedCurrentLineIndex)
  val isActiveLine = isCurrentLine && isSynced

  val alpha by
    animateFloatAsState(
      targetValue =
        when {
          !isSynced || (isSelectionModeActive && isSelected) -> 1f
          isCurrentLine -> 1f
          else -> 0.5f
        },
      animationSpec =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
      label = "line_alpha",
    )

  val scale by
    animateFloatAsState(
      targetValue = if (isCurrentLine && !reducedMotion) 1.05f else 1f,
      animationSpec =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
      label = "line_scale",
    )

  val activeLineGlowWeight by
    animateFloatAsState(
      targetValue = if (isActiveLine) 1f else 0f,
      animationSpec = tween(durationMillis = if (reducedMotion) 0 else 280),
      label = "line_glow_weight",
    )

  val targetBlur =
    if (
      reducedMotion ||
        !prefs.standardBlur ||
        !isAutoScrollEnabled ||
        (isSelectionModeActive && isSelected) ||
        isCurrentLine
    ) {
      0f
    } else {
      val anchorIndex =
        if (displayedCurrentLineIndex >= 0) displayedCurrentLineIndex else currentLineIndex
      when (abs(index - anchorIndex)) {
        1,
        2 -> 0f
        3 -> 2f
        4 -> 4f
        else -> 6f
      }
    }

  val blurRadius by
    animateFloatAsState(
      targetValue = targetBlur,
      animationSpec =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
      label = "standard_blur",
    )

  val agentAlignment = resolveAgentAlignment(item, prefs.textPosition)
  val agentTextAlign = resolveAgentTextAlign(item, prefs.textPosition)
  val bgScale = if (item.isBackground) 0.85f else 1f

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(cornerShape)
        .combinedClickable(enabled = true, onClick = onClick, onLongClick = onLongClick)
        .background(
          if (isSelected && isSelectionModeActive)
            MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
          else Color.Transparent
        )
        .padding(horizontal = 24.dp, vertical = (8 * prefs.lineSpacing).dp)
        .graphicsLayer {
          this.alpha = if (item.isBackground) alpha * 0.8f else alpha
          this.scaleX = scale * bgScale
          this.scaleY = scale * bgScale
        }
        .blur(blurRadius.dp),
    horizontalAlignment = agentAlignment,
  ) {
    val lineColor =
      if (isActiveLine) {
        if (item.isBackground) expressiveAccent.copy(alpha = 0.85f) else expressiveAccent
      } else {
        expressiveAccent.copy(alpha = if (item.isBackground) 0.5f else 0.7f)
      }

    val romanizedText by item.romanizedTextFlow.collectAsState()
    val useRomanizedMain = prefs.romanization.asMain && romanizedText != null
    val mainText = if (useRomanizedMain) romanizedText!! else item.text
    val subText = if (useRomanizedMain) item.text else romanizedText
    val nextEntryTime = remember(lines, index) { resolveNextLineTimeMs(lines, index) }
    val effectiveWords =
      remember(item.time, mainText, item.words, nextEntryTime, useRomanizedMain, isSynced) {
        buildEffectiveWordTimestamps(
          item = item,
          nextEntryTime = nextEntryTime,
          mainText = mainText,
          useRomanizedMain = useRomanizedMain,
          isSynced = isSynced,
          allowSyntheticFallback = false,
        )
      }
    val hasWordTimings = isSynced && effectiveWords.isNotEmpty()
    val currentLineTime = lines.getOrNull(displayedCurrentLineIndex)?.time ?: -1L

    LyricsLineBody(
      index = index,
      item = item,
      nextEntryTime = nextEntryTime,
      mainText = mainText,
      effectiveWords = effectiveWords,
      hasWordTimings = hasWordTimings,
      isSynced = isSynced,
      isActiveLine = isActiveLine,
      isPlaying = isPlaying,
      reducedMotion = reducedMotion,
      lineGlowWeight = activeLineGlowWeight,
      currentLineTime = currentLineTime,
      effectivePlaybackPosition = effectivePlaybackPosition,
      currentPlaybackPosition = currentPlaybackPosition,
      hasActiveTranslations = hasActiveTranslations,
      prefs = prefs,
      expressiveAccent = expressiveAccent,
      lineColor = lineColor,
      agentAlignment = agentAlignment,
      agentTextAlign = agentTextAlign,
    )

    subText?.let { text ->
      Text(
        text = text,
        fontSize = 18.sp,
        color = expressiveAccent.copy(alpha = 0.6f),
        textAlign = positionToTextAlign(prefs.textPosition),
        fontWeight = FontWeight.Normal,
        modifier = Modifier.padding(top = 2.dp),
      )
    }

    if (
      hasActiveTranslations &&
        prefs.animationStyle != LyricsAnimationStyle.LYRICS_V2 &&
        prefs.animationStyle != LyricsAnimationStyle.APPLE_V2
    ) {
      LyricsTranslatedCaption(
        entry = item,
        fontSizeSp = prefs.textSize * 0.7f,
        lineSpacing = prefs.lineSpacing,
        color = expressiveAccent.copy(alpha = 0.8f),
        textAlign = positionToTextAlign(prefs.textPosition),
      )
    }
  }
}

@Composable
private fun LyricsLineBody(
  index: Int,
  item: LyricsEntry,
  nextEntryTime: Long?,
  mainText: String,
  effectiveWords: List<WordTimestamp>,
  hasWordTimings: Boolean,
  isSynced: Boolean,
  isActiveLine: Boolean,
  isPlaying: Boolean,
  reducedMotion: Boolean,
  lineGlowWeight: Float,
  currentLineTime: Long,
  effectivePlaybackPosition: Long,
  currentPlaybackPosition: Long,
  hasActiveTranslations: Boolean,
  prefs: LyricsDisplayPrefs,
  expressiveAccent: Color,
  lineColor: Color,
  agentAlignment: Alignment.Horizontal,
  agentTextAlign: TextAlign,
) {
  val cappedLineHeight = (prefs.textSize * prefs.lineSpacing.coerceAtMost(1.3f)).sp
  val fullLineHeight = (prefs.textSize * prefs.lineSpacing).sp

  when {
    hasWordTimings && prefs.animationStyle == LyricsAnimationStyle.NONE -> {
      Text(
        text =
          buildSteppedWordText(
            words = effectiveWords,
            isActiveLine = isActiveLine,
            effectivePlaybackPosition = effectivePlaybackPosition,
            accent = expressiveAccent,
            style = WordStylePreset.NONE,
          ),
        fontSize = prefs.textSize.sp,
        textAlign = agentTextAlign,
        lineHeight = cappedLineHeight,
      )
    }
    hasWordTimings && prefs.animationStyle == LyricsAnimationStyle.FADE -> {
      Text(
        text =
          buildSteppedWordText(
            words = effectiveWords,
            isActiveLine = isActiveLine,
            effectivePlaybackPosition = effectivePlaybackPosition,
            accent = expressiveAccent,
            style = WordStylePreset.FADE,
          ),
        fontSize = prefs.textSize.sp,
        textAlign = agentTextAlign,
        lineHeight = cappedLineHeight,
      )
    }
    hasWordTimings && prefs.animationStyle == LyricsAnimationStyle.GLOW -> {
      Text(
        text =
          buildSteppedWordText(
            words = effectiveWords,
            isActiveLine = isActiveLine,
            effectivePlaybackPosition = effectivePlaybackPosition,
            accent = expressiveAccent,
            style = WordStylePreset.GLOW,
            lineGlowWeight = lineGlowWeight,
          ),
        fontSize = prefs.textSize.sp,
        textAlign = agentTextAlign,
        lineHeight = cappedLineHeight,
      )
    }
    hasWordTimings && prefs.animationStyle == LyricsAnimationStyle.APPLE -> {
      Text(
        text =
          buildSteppedWordText(
            words = effectiveWords,
            isActiveLine = isActiveLine,
            effectivePlaybackPosition = effectivePlaybackPosition,
            lineTime = item.time,
            currentLineTime = currentLineTime,
            accent = expressiveAccent,
            style = WordStylePreset.APPLE,
          ),
        fontSize = prefs.textSize.sp,
        textAlign = agentTextAlign,
        lineHeight = cappedLineHeight,
      )
    }
    hasWordTimings && prefs.animationStyle == LyricsAnimationStyle.SLIDE -> {
      Text(
        text =
          buildSweepWordText(
            words = effectiveWords,
            isActiveLine = isActiveLine,
            lineTime = item.time,
            currentLineTime = currentLineTime,
            effectivePlaybackPosition = effectivePlaybackPosition,
            accent = expressiveAccent,
            lineColor = lineColor,
            isKaraoke = false,
          ),
        fontSize = prefs.textSize.sp,
        textAlign = agentTextAlign,
        lineHeight = fullLineHeight,
      )
    }
    hasWordTimings && prefs.animationStyle == LyricsAnimationStyle.KARAOKE -> {
      Text(
        text =
          buildSweepWordText(
            words = effectiveWords,
            isActiveLine = isActiveLine,
            lineTime = item.time,
            currentLineTime = currentLineTime,
            effectivePlaybackPosition = effectivePlaybackPosition,
            accent = expressiveAccent,
            lineColor = lineColor,
            isKaraoke = true,
          ),
        fontSize = prefs.textSize.sp,
        textAlign = agentTextAlign,
        lineHeight = cappedLineHeight,
      )
    }
    hasWordTimings && prefs.animationStyle == LyricsAnimationStyle.APPLE_V2 -> {
      AppleV2WordFlow(
        item = item,
        nextEntryTime = nextEntryTime,
        isActiveLine = isActiveLine,
        effectivePlaybackPosition = effectivePlaybackPosition,
        hasActiveTranslations = hasActiveTranslations,
        textSize = prefs.textSize,
        lineSpacing = prefs.lineSpacing,
        accent = expressiveAccent,
        agentAlignment = agentAlignment,
        agentTextAlign = agentTextAlign,
      )
    }
    prefs.animationStyle == LyricsAnimationStyle.LYRICS_V2 -> {
      LyricsLineV2(
        entry = item,
        nextEntryTime = nextEntryTime,
        isSynced = isSynced,
        isActive = isActiveLine,
        isPast = !isActiveLine && item.time < effectivePlaybackPosition,
        effectivePlaybackPosition = effectivePlaybackPosition + 150L,
        expressiveAccent = expressiveAccent,
        inactiveAlpha = 0.35f,
        baseFontSize = prefs.textSize,
        lineHeight = prefs.textSize * prefs.lineSpacing.coerceAtMost(1.3f),
        showTranslated = hasActiveTranslations,
        agentAlignment = agentAlignment,
        agentTextAlign = agentTextAlign,
      )
    }
    isActiveLine && prefs.glowEffect -> {
      GlowLyricsLineText(
        lineIndex = index,
        text = mainText,
        textSize = prefs.textSize,
        lineSpacing = prefs.lineSpacing,
        alignment = agentTextAlign,
        accent = expressiveAccent,
        isPlaying = isPlaying,
        reducedMotion = reducedMotion,
      )
    }
    else -> {
      Text(
        text = mainText,
        fontSize = prefs.textSize.sp,
        color = if (isActiveLine) expressiveAccent else lineColor,
        textAlign = agentTextAlign,
        fontWeight = if (isActiveLine) FontWeight.ExtraBold else FontWeight.Bold,
        lineHeight = cappedLineHeight,
      )
    }
  }
}

private enum class WordStylePreset {
  NONE,
  FADE,
  GLOW,
  APPLE,
}

private fun smoothStep(elapsed: Long, duration: Long): Float {
  if (duration <= 0L) return 0f
  val t = (elapsed.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
  return t * t * (3f - 2f * t)
}

private fun buildSteppedWordText(
  words: List<WordTimestamp>,
  isActiveLine: Boolean,
  effectivePlaybackPosition: Long,
  accent: Color,
  style: WordStylePreset,
  lineTime: Long = 0L,
  currentLineTime: Long = -1L,
  lineGlowWeight: Float = if (isActiveLine) 1f else 0f,
): AnnotatedString = buildAnnotatedString {
  words.forEachIndexed { wordIndex, word ->
    val wordStartMs = (word.startTime * 1000).toLong()
    val wordEndMs = (word.endTime * 1000).toLong()
    val wordDuration = wordEndMs - wordStartMs
    val isWordActive =
      isActiveLine &&
        if (style == WordStylePreset.APPLE) {
          effectivePlaybackPosition in wordStartMs until wordEndMs
        } else {
          effectivePlaybackPosition in wordStartMs..wordEndMs
        }
    val hasWordPassed =
      if (style == WordStylePreset.APPLE) {
        (isActiveLine && effectivePlaybackPosition >= wordEndMs) ||
          (!isActiveLine && lineTime < currentLineTime)
      } else {
        isActiveLine && effectivePlaybackPosition > wordEndMs
      }

    val progress =
      when {
        style != WordStylePreset.APPLE && !isActiveLine -> 0f
        hasWordPassed -> 1f
        isWordActive && wordDuration > 0 ->
          smoothStep(effectivePlaybackPosition - wordStartMs, wordDuration)
        else -> 0f
      }

    val alpha =
      when (style) {
        WordStylePreset.NONE ->
          when {
            !isActiveLine -> 0.7f
            hasWordPassed -> 1f
            isWordActive -> 0.5f + 0.5f * progress
            else -> 0.35f
          }
        WordStylePreset.FADE ->
          when {
            !isActiveLine -> 0.55f
            hasWordPassed -> 1f
            isWordActive -> 0.4f + 0.6f * progress
            else -> 0.4f
          }
        WordStylePreset.GLOW ->
          when {
            !isActiveLine -> 0.46f + 0.14f * lineGlowWeight
            hasWordPassed -> 1f
            isWordActive -> 0.45f + 0.55f * progress
            else -> 0.38f
          }
        WordStylePreset.APPLE ->
          when {
            !isActiveLine -> 0.55f
            hasWordPassed -> 1f
            isWordActive -> 0.55f + 0.45f * progress
            else -> 0.4f
          }
      }

    val weight =
      when (style) {
        WordStylePreset.APPLE ->
          when {
            !isActiveLine -> FontWeight.SemiBold
            hasWordPassed -> FontWeight.Bold
            isWordActive -> FontWeight.ExtraBold
            else -> FontWeight.Normal
          }
        else ->
          when {
            !isActiveLine || hasWordPassed -> FontWeight.Bold
            isWordActive -> FontWeight.ExtraBold
            else -> FontWeight.Medium
          }
      }

    val glow = progress * progress
    val wordColor =
      if (style == WordStylePreset.GLOW && isWordActive) {
        lerp(accent, Color.White, 0.28f * glow).copy(alpha = alpha)
      } else {
        accent.copy(alpha = alpha)
      }
    val shadow =
      when (style) {
        WordStylePreset.NONE -> null
        WordStylePreset.FADE ->
          when {
            isWordActive && progress > 0.2f ->
              Shadow(accent.copy(alpha = 0.35f * progress), Offset.Zero, 10f * progress)
            hasWordPassed -> Shadow(accent.copy(alpha = 0.15f), Offset.Zero, 6f)
            else -> null
          }
        WordStylePreset.GLOW ->
          when {
            isWordActive && glow > 0.04f ->
              Shadow(
                color = lerp(accent, Color.White, 0.22f * glow).copy(alpha = 0.55f + 0.35f * glow),
                offset = Offset.Zero,
                blurRadius = 16f + 16f * glow,
              )
            hasWordPassed ->
              Shadow(
                color = accent.copy(alpha = 0.28f * lineGlowWeight.coerceAtLeast(0.25f)),
                offset = Offset.Zero,
                blurRadius = 10f,
              )
            !isActiveLine && lineGlowWeight > 0.05f ->
              Shadow(accent.copy(alpha = 0.22f * lineGlowWeight), Offset.Zero, 8f * lineGlowWeight)
            else -> null
          }
        WordStylePreset.APPLE ->
          when {
            isWordActive ->
              Shadow(accent.copy(alpha = 0.2f + 0.4f * glow), Offset.Zero, 10f + 12f * glow)
            hasWordPassed && isActiveLine -> Shadow(accent.copy(alpha = 0.2f), Offset.Zero, 8f)
            else -> null
          }
      }

    withStyle(SpanStyle(color = wordColor, fontWeight = weight, shadow = shadow)) {
      append(word.text)
    }
    if (wordIndex < words.lastIndex) append(" ")
  }
}

private fun buildSweepWordText(
  words: List<WordTimestamp>,
  isActiveLine: Boolean,
  lineTime: Long,
  currentLineTime: Long,
  effectivePlaybackPosition: Long,
  accent: Color,
  lineColor: Color,
  isKaraoke: Boolean,
): AnnotatedString = buildAnnotatedString {
  words.forEachIndexed { wordIndex, word ->
    val wordStartMs = (word.startTime * 1000).toLong()
    val wordEndMs = (word.endTime * 1000).toLong()
    val wordDuration = wordEndMs - wordStartMs

    val isWordActive = isActiveLine && effectivePlaybackPosition in wordStartMs until wordEndMs
    val hasWordPassed =
      (isActiveLine && effectivePlaybackPosition >= wordEndMs) ||
        (!isActiveLine && lineTime < currentLineTime)

    when {
      isWordActive && wordDuration > 0 -> {
        val elapsed = effectivePlaybackPosition - wordStartMs
        val linear = (elapsed.toFloat() / wordDuration.toFloat()).coerceIn(0f, 1f)
        if (isKaraoke) {
          val fill = linear * linear * (3f - 2f * linear)
          val lead = (fill * 1.12f).coerceIn(0f, 1.12f)
          val tailFinish = ((fill - 0.72f) / 0.24f).coerceIn(0f, 1f)
          val tailAlpha = 0.4f + 0.6f * tailFinish
          val glow = fill * fill
          val brush =
            Brush.horizontalGradient(
              0.0f to accent.copy(alpha = 0.45f + 0.55f * fill),
              (lead * 0.6f).coerceIn(0f, 0.97f) to accent.copy(alpha = 0.8f + 0.2f * fill),
              (lead * 0.85f).coerceIn(0f, 0.985f) to accent.copy(alpha = 0.96f),
              lead.coerceIn(0f, 0.992f) to accent,
              (lead + 0.03f).coerceIn(0f, 0.996f) to accent.copy(alpha = 0.85f + 0.15f * tailFinish),
              (lead + 0.1f).coerceIn(0f, 0.998f) to accent.copy(alpha = 0.5f + 0.5f * tailFinish),
              1.0f to accent.copy(alpha = tailAlpha),
            )
          withStyle(
            SpanStyle(
              brush = brush,
              fontWeight = FontWeight.ExtraBold,
              shadow =
                Shadow(accent.copy(alpha = 0.5f + 0.3f * glow), Offset.Zero, 16f + 12f * glow),
            )
          ) {
            append(word.text)
          }
        } else {
          val breathe =
            (sin(((elapsed % 3000) / 3000f) * PI.toFloat() * 2f) * 0.03f).coerceIn(0f, 0.03f)
          val glow = (0.3f + linear * 0.7f + breathe).coerceIn(0f, 1.1f)
          val lead = (linear * 1.14f).coerceIn(0f, 1.14f)
          val tailFinish = ((linear - 0.74f) / 0.22f).coerceIn(0f, 1f)
          val tailAlpha = 0.35f + 0.65f * tailFinish
          val brush =
            Brush.horizontalGradient(
              0.0f to accent,
              (lead * 0.92f).coerceIn(0f, 0.985f) to accent,
              lead.coerceIn(0f, 0.992f) to accent.copy(alpha = 0.92f + 0.08f * tailFinish),
              (lead + 0.02f).coerceIn(0f, 0.996f) to accent.copy(alpha = 0.5f + 0.5f * tailFinish),
              (lead + 0.08f).coerceIn(0f, 0.999f) to accent.copy(alpha = tailAlpha),
              1.0f to accent.copy(alpha = tailAlpha),
            )
          withStyle(
            SpanStyle(
              brush = brush,
              fontWeight = FontWeight.ExtraBold,
              shadow = Shadow(accent.copy(alpha = 0.4f * glow), Offset.Zero, 14f + 4f * linear),
            )
          ) {
            append(word.text)
          }
        }
      }
      hasWordPassed && isActiveLine -> {
        withStyle(
          SpanStyle(
            color = accent,
            fontWeight = FontWeight.Bold,
            shadow =
              if (isKaraoke) Shadow(accent.copy(alpha = 0.25f), Offset.Zero, 8f)
              else Shadow(accent.copy(alpha = 0.4f), Offset.Zero, 12f),
          )
        ) {
          append(word.text)
        }
      }
      else -> {
        val fallbackColor =
          if (!isActiveLine) lineColor else accent.copy(alpha = if (isKaraoke) 0.4f else 0.35f)
        withStyle(SpanStyle(color = fallbackColor, fontWeight = FontWeight.Medium)) {
          append(word.text)
        }
      }
    }
    if (wordIndex < words.lastIndex) append(" ")
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppleV2WordFlow(
  item: LyricsEntry,
  nextEntryTime: Long?,
  isActiveLine: Boolean,
  effectivePlaybackPosition: Long,
  hasActiveTranslations: Boolean,
  textSize: Float,
  lineSpacing: Float,
  accent: Color,
  agentAlignment: Alignment.Horizontal,
  agentTextAlign: TextAlign,
) {
  val duration =
    remember(item.time, nextEntryTime) {
      (nextEntryTime?.minus(item.time) ?: 4000L).coerceAtLeast(220L)
    }

  val wordData =
    remember(item.text, item.words, duration, nextEntryTime) {
      buildRelativeWordTimings(
        item = item,
        lineSpanMs = duration,
        hasNextLine = nextEntryTime != null,
      )
    }

  FlowRow(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement =
      when (agentAlignment) {
        Alignment.CenterHorizontally -> Arrangement.Center
        Alignment.End -> Arrangement.End
        else -> Arrangement.Start
      },
    verticalArrangement =
      Arrangement.spacedBy(
        with(LocalDensity.current) { (textSize * (lineSpacing.coerceAtMost(1.3f) - 1f)).sp.toDp() }
      ),
  ) {
    val lineRelTime = (effectivePlaybackPosition - item.time).coerceAtLeast(0L)
    wordData.forEachIndexed { wordIndex, (wordText, startRelative, endRelative) ->
      val wordDuration = endRelative - startRelative
      val graphemes = remember(wordText) { splitGraphemes(wordText) }
      val charDuration = if (graphemes.isNotEmpty()) wordDuration / graphemes.size else 0L

      Row {
        graphemes.forEachIndexed { charIndex, grapheme ->
          val charStart = startRelative + (charIndex * charDuration)
          val charEnd = charStart + charDuration
          val charProgress =
            when {
              !isActiveLine -> 0f
              lineRelTime >= charEnd -> 1f
              lineRelTime < charStart -> 0f
              charDuration <= 0L -> 1f
              else -> (lineRelTime - charStart).toFloat() / charDuration
            }

          Text(
            text = grapheme,
            fontSize = textSize.sp,
            color =
              accent.copy(
                alpha =
                  if (!isActiveLine || charProgress >= 1f) 1f else 0.3f + (0.7f * charProgress)
              ),
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
          )
        }
        if (wordIndex < wordData.lastIndex) {
          Text(text = " ", fontSize = textSize.sp, letterSpacing = (-0.5).sp)
        }
      }
    }

    if (hasActiveTranslations) {
      LyricsTranslatedCaption(
        entry = item,
        fontSizeSp = textSize * 0.7f,
        lineSpacing = lineSpacing,
        color = accent.copy(alpha = if (isActiveLine) 0.8f else 0.3f),
        textAlign = agentTextAlign,
      )
    }
  }
}

internal fun resolveNextLineTimeMs(
  lines: List<LyricsEntry>,
  index: Int,
): Long? {
  val current = lines.getOrNull(index) ?: return null
  var firstStrictlyLaterTime: Long? = null
  for (i in (index + 1) until lines.size) {
    val candidate = lines[i]
    if (candidate.time <= current.time) continue
    if (firstStrictlyLaterTime == null) firstStrictlyLaterTime = candidate.time
    if (current.isBackground || !candidate.isBackground) {
      return candidate.time
    }
  }
  return firstStrictlyLaterTime
}

internal fun computeActiveLineSpanMs(lineSpanMs: Long): Long =
  minOf((lineSpanMs * 0.96).toLong(), (lineSpanMs - 40L).coerceAtLeast(220L)).coerceAtLeast(220L)

internal fun computeSyntheticWordSpanMs(
  words: List<String>,
  lineSpanMs: Long,
): Long {
  val safeLineSpanMs = lineSpanMs.coerceAtLeast(220L)
  val activeCapMs = computeActiveLineSpanMs(safeLineSpanMs)
  if (words.isEmpty()) return activeCapMs

  val wordCount = words.size
  val charCount = words.sumOf { it.length }
  // Cap synthetic word-by-word spans to a natural singing cadence so slow lines with long
  // gaps or rests don't stretch a few words across the entire silence before the next line.
  val naturalPhraseMaxMs =
    (650L + wordCount * 280L + charCount * 58L).coerceIn(950L, 5800L)
  return minOf(activeCapMs, naturalPhraseMaxMs).coerceAtLeast(220L)
}

internal fun resolveEffectiveTimedLineSpanMs(
  timedWords: List<WordTimestamp>,
  entryTimeMs: Long,
  lineSpanMs: Long,
  hasNextLine: Boolean,
): Long {
  val safeLineSpanMs = lineSpanMs.coerceAtLeast(220L)
  if (hasNextLine || timedWords.isEmpty()) return safeLineSpanMs
  val lastWordEndRel =
    timedWords.maxOf { ((it.endTime * 1000.0).toLong() - entryTimeMs).coerceAtLeast(60L) }
  return maxOf(safeLineSpanMs, lastWordEndRel + 40L)
}

internal fun normalizeTimedWordsRelative(
  timedWords: List<WordTimestamp>,
  entryTimeMs: Long,
  lineSpanMs: Long,
): List<Triple<String, Long, Long>> {
  val maxEndMs = (lineSpanMs - 15L).coerceAtLeast(220L)
  val rawMaxEnd = timedWords.maxOf { ((it.endTime * 1000.0).toLong() - entryTimeMs).coerceAtLeast(60L) }
  val scale = if (rawMaxEnd > maxEndMs) maxEndMs.toDouble() / rawMaxEnd.toDouble() else 1.0
  val result =
    timedWords.map { word ->
      val rawStartMs = ((word.startTime * 1000.0).toLong() - entryTimeMs).coerceAtLeast(0L)
      val rawEndMs = ((word.endTime * 1000.0).toLong() - entryTimeMs).coerceAtLeast(rawStartMs + 50L)
      val start = (rawStartMs * scale).toLong()
      val end = (rawEndMs * scale).toLong().coerceAtLeast(start + 45L).coerceAtMost(maxEndMs)
      Triple(word.text, start, end)
    }.toMutableList()

  if (result.size >= 2 && maxEndMs >= 850L) {
    val firstStart = result.first().second.coerceAtLeast(0L)
    val lastEnd = result.last().third
    val phraseSpan = (lastEnd - firstStart).coerceAtLeast(1L)
    val minPlausibleSpanMs =
      minOf((result.size * 125L).coerceAtLeast(300L), (maxEndMs * 0.45).toLong())
    val isCollapsedPhrase = phraseSpan < minPlausibleSpanMs

    val isPrefixBunchedToTail =
      if (result.size >= 3 && maxEndMs >= 1000L) {
        val prevEnd = result[result.lastIndex - 1].third
        val prefixSpan = (prevEnd - firstStart).coerceAtLeast(1L)
        val lastDur = (result.last().third - result.last().second).coerceAtLeast(0L)
        val prefixTooFast =
          prefixSpan < (result.size - 1) * 115L && prefixSpan < (maxEndMs * 0.25).toLong()
        prefixTooFast && lastDur > maxOf(750L, prefixSpan * 3L)
      } else {
        false
      }

    if (isCollapsedPhrase || isPrefixBunchedToTail) {
      val anchorStart = firstStart.coerceAtMost((maxEndMs - minPlausibleSpanMs).coerceAtLeast(0L))
      val availableMs = (maxEndMs - anchorStart).coerceAtLeast(220L)
      val wordTexts = result.map { it.first }
      val naturalSpanMs = computeSyntheticWordSpanMs(wordTexts, availableMs)
      val redistributed = allocateWeightedWordSpansMs(wordTexts, naturalSpanMs)
      for (i in result.indices) {
        val (text, s, e) = redistributed[i]
        result[i] =
          Triple(
            text,
            (anchorStart + s).coerceAtMost(maxEndMs - 45L),
            (anchorStart + e).coerceAtMost(maxEndMs),
          )
      }
    }
  }

  // Guarantee the final word (e.g. short words like "at") remains visible long enough to sweep.
  if (result.isNotEmpty()) {
    val lastIdx = result.lastIndex
    val (lastText, lastStart, lastEnd) = result[lastIdx]
    val minFinalMs = minOf(120L, maxEndMs)
    var adjustedEnd = lastEnd.coerceAtLeast((lastStart + minFinalMs).coerceAtMost(maxEndMs))
    var adjustedStart = lastStart
    if (adjustedEnd - adjustedStart < minFinalMs) {
      val prevEnd = if (lastIdx > 0) result[lastIdx - 1].third else 0L
      adjustedStart = (adjustedEnd - minFinalMs).coerceAtLeast(prevEnd).coerceAtLeast(0L)
    }
    if (adjustedEnd <= adjustedStart) adjustedEnd = (adjustedStart + 45L).coerceAtMost(maxEndMs)
    result[lastIdx] = Triple(lastText, adjustedStart, adjustedEnd)
  }
  return result
}

internal fun allocateWeightedWordSpansMs(
  words: List<String>,
  activeDurationMs: Long,
): List<Triple<String, Long, Long>> {
  if (words.isEmpty()) return emptyList()
  if (words.size == 1) return listOf(Triple(words[0], 0L, activeDurationMs.coerceAtLeast(80L)))

  // Perceptual weights give short words (e.g. final "at") an audible syllable floor instead of
  // collapsing proportionally below a single frame.
  val weights =
    words.mapIndexed { index, word ->
      1.6 + word.length * 0.72 + if (index == words.lastIndex) 0.85 else 0.35
    }
  val totalWeight = weights.sum().coerceAtLeast(1.0)
  val minWordMs = minOf(115L, (activeDurationMs / words.size).coerceAtLeast(45L))
  val rawDurations =
    weights.map { w -> (activeDurationMs * (w / totalWeight)).toLong().coerceAtLeast(minWordMs) }
  val rawTotal = rawDurations.sum().coerceAtLeast(1L)
  val fitScale = if (rawTotal > activeDurationMs) activeDurationMs.toDouble() / rawTotal else 1.0

  var cursorMs = 0.0
  return words.mapIndexed { index, word ->
    val startMs = cursorMs.toLong()
    val durMs =
      if (index == words.lastIndex) {
        (activeDurationMs - startMs).coerceAtLeast(45L)
      } else {
        (rawDurations[index] * fitScale).coerceAtLeast(35.0)
      }
    val endMs =
      if (index == words.lastIndex) {
        activeDurationMs.coerceAtLeast(startMs + 45L)
      } else {
        (cursorMs + durMs.toDouble()).toLong().coerceAtLeast(startMs + 35L)
      }
    cursorMs = endMs.toDouble()
    Triple(word, startMs, endMs)
  }
}

internal fun buildEffectiveWordTimestamps(
  item: LyricsEntry,
  nextEntryTime: Long?,
  mainText: String = item.text,
  useRomanizedMain: Boolean = false,
  isSynced: Boolean = true,
  allowSyntheticFallback: Boolean = true,
): List<WordTimestamp> {
  if (!useRomanizedMain && !item.words.isNullOrEmpty()) {
    val words = item.words!!
    if (nextEntryTime == null) return words
    val lineSpanMs = (nextEntryTime - item.time).coerceAtLeast(240L)
    return normalizeTimedWordsRelative(words, item.time, lineSpanMs).map { (text, startMs, endMs) ->
      WordTimestamp(
        text = text,
        startTime = (item.time + startMs) / 1000.0,
        endTime = (item.time + endMs) / 1000.0,
      )
    }
  }
  if (!allowSyntheticFallback || !isSynced || mainText.isBlank()) return emptyList()

  val tokens = mainText.split(Regex("\\s+")).filter { it.isNotEmpty() }
  if (tokens.isEmpty()) return emptyList()

  val rawSpanMs = ((nextEntryTime ?: (item.time + 4000L)) - item.time).coerceAtLeast(220L)
  val activeDurationMs = computeSyntheticWordSpanMs(tokens, rawSpanMs)
  return allocateWeightedWordSpansMs(tokens, activeDurationMs).map { (wordText, startMs, endMs) ->
    WordTimestamp(
      text = wordText,
      startTime = (item.time + startMs) / 1000.0,
      endTime = (item.time + endMs) / 1000.0,
    )
  }
}

private fun buildRelativeWordTimings(
  item: LyricsEntry,
  lineSpanMs: Long,
  hasNextLine: Boolean,
): List<Triple<String, Long, Long>> {
  val timedWords = item.words
  if (!timedWords.isNullOrEmpty()) {
    val effectiveSpan =
      resolveEffectiveTimedLineSpanMs(timedWords, item.time, lineSpanMs, hasNextLine)
    return normalizeTimedWordsRelative(timedWords, item.time, effectiveSpan)
  }

  val words = item.text.split(Regex("\\s+")).filter { it.isNotEmpty() }
  val activeDuration = computeSyntheticWordSpanMs(words, lineSpanMs)
  if (words.isEmpty()) return listOf(Triple(item.text, 0L, activeDuration))
  return allocateWeightedWordSpansMs(words, activeDuration)
}

private fun splitGraphemes(wordText: String): List<String> = buildList {
  val iterator = BreakIterator.getCharacterInstance()
  iterator.setText(wordText)
  var start = iterator.first()
  var end = iterator.next()
  while (end != BreakIterator.DONE) {
    add(wordText.substring(start, end))
    start = end
    end = iterator.next()
  }
}

@Composable
private fun GlowLyricsLineText(
  lineIndex: Int,
  text: String,
  textSize: Float,
  lineSpacing: Float,
  alignment: TextAlign,
  accent: Color,
  isPlaying: Boolean,
  reducedMotion: Boolean,
) {
  val fillProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }
  val pulseProgress = remember { Animatable(0f) }

  LaunchedEffect(lineIndex, reducedMotion) {
    if (reducedMotion) {
      fillProgress.snapTo(1f)
    } else {
      fillProgress.snapTo(0f)
      fillProgress.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 950, easing = FastOutSlowInEasing),
      )
    }
  }

  LaunchedEffect(isPlaying, reducedMotion) {
    if (reducedMotion || !isPlaying) {
      pulseProgress.snapTo(0f)
      return@LaunchedEffect
    }
    while (true) {
      pulseProgress.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 2800, easing = LinearEasing),
      )
      pulseProgress.snapTo(0f)
    }
  }

  val fill = fillProgress.value
  val pulse = pulseProgress.value
  val pulseEffect =
    if (reducedMotion || !isPlaying) 0f
    else (sin(pulse * PI.toFloat()) * 0.16f).coerceIn(0f, 0.16f)
  val glowIntensity = (0.45f + fill * 0.55f + pulseEffect).coerceIn(0f, 1.2f)

  val settledStartAlpha = 0.5f + 0.5f * ((fill - 0.12f) / 0.88f).coerceIn(0f, 1f)
  val crestColor = lerp(accent, Color.White, (0.35f * (1f - fill * 0.5f)).coerceIn(0f, 0.4f))
  val glowBrush =
    if (fill >= 0.99f) {
      Brush.horizontalGradient(listOf(accent, lerp(accent, Color.White, 0.12f + pulseEffect * 0.5f), accent))
    } else {
      val s1 = (fill * 0.72f).coerceIn(0.001f, 0.97f)
      val s2 = fill.coerceIn(s1 + 0.001f, 0.98f)
      val s3 = (fill + 0.10f).coerceIn(s2 + 0.001f, 0.995f)
      Brush.horizontalGradient(
        0.0f to accent.copy(alpha = settledStartAlpha),
        s1 to accent.copy(alpha = 0.94f),
        s2 to crestColor,
        s3 to accent.copy(alpha = 0.58f),
        1.0f to accent.copy(alpha = 0.36f),
      )
    }

  val styledText = buildAnnotatedString {
    withStyle(
      SpanStyle(
        shadow =
          Shadow(
            color = accent.copy(alpha = (0.78f * glowIntensity).coerceIn(0f, 0.95f)),
            offset = Offset.Zero,
            blurRadius = 26f * (0.9f + pulseEffect),
          ),
        brush = glowBrush,
      )
    ) {
      append(text)
    }
  }

  val bounceScale =
    if (!reducedMotion && fill < 0.35f) 1f + (sin((fill / 0.35f) * PI.toFloat()) * 0.025f)
    else 1f

  Text(
    text = styledText,
    fontSize = textSize.sp,
    textAlign = alignment,
    fontWeight = FontWeight.ExtraBold,
    lineHeight = (textSize * lineSpacing.coerceAtMost(1.3f)).sp,
    modifier =
      Modifier.graphicsLayer {
        scaleX = bounceScale
        scaleY = bounceScale
      },
  )
}

@Composable
internal fun LyricsTranslatedCaption(
  entry: LyricsEntry,
  fontSizeSp: Float,
  lineSpacing: Float,
  color: Color,
  textAlign: TextAlign,
) {
  val translatedText by entry.translatedTextFlow.collectAsState()
  translatedText?.let { translated ->
    Text(
      text = translated,
      fontSize = fontSizeSp.sp,
      color = color,
      textAlign = textAlign,
      fontWeight = FontWeight.Medium,
      modifier = Modifier.padding(top = 4.dp).fillMaxWidth(),
      lineHeight = (fontSizeSp * lineSpacing.coerceAtMost(1.3f)).sp,
    )
  }
}
