package vex.sonance.app.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin
import vex.sonance.app.constants.LyricsRomanizeAsMainKey
import vex.sonance.app.lyrics.LyricsEntry
import vex.sonance.app.lyrics.LyricsUtils
import vex.sonance.app.ui.screens.settings.LyricsPosition
import vex.sonance.app.ui.theme.rememberStageReducedMotion
import vex.sonance.app.utils.rememberPreference

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SonanceLyricsLine(
  entry: LyricsEntry,
  nextEntryTime: Long?,
  effectivePlaybackPosition: Long,
  isSynced: Boolean,
  isActive: Boolean,
  isPlaying: Boolean = true,
  distanceFromCurrent: Int,
  lyricsTextPosition: LyricsPosition,
  textColor: Color,
  showRomanized: Boolean,
  showTranslated: Boolean,
  textSize: Float,
  lineSpacing: Float,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  isSelected: Boolean,
  isSelectionModeActive: Boolean,
  isAutoScrollActive: Boolean,
  expressiveAccent: Color,
  modifier: Modifier = Modifier,
) {
  val reducedMotion = rememberStageReducedMotion()
  val (romanizeAsMain) = rememberPreference(LyricsRomanizeAsMainKey, false)
  val romanizedText by entry.romanizedTextFlow.collectAsState()

  val duration =
    remember(entry.time, nextEntryTime) {
      (nextEntryTime?.minus(entry.time) ?: 4000L).coerceAtLeast(220L)
    }
  val isPast =
    !isActive && isSynced && nextEntryTime != null && effectivePlaybackPosition >= nextEntryTime
  val hasRealWordTimings =
    remember(entry.text, entry.words) {
      !LyricsUtils.isHindi(entry.text) && !entry.words.isNullOrEmpty()
    }
  val wordData =
    remember(entry.text, entry.words, duration, nextEntryTime, hasRealWordTimings) {
      if (hasRealWordTimings) {
        buildSonanceWordTimings(entry, duration, hasNextLine = nextEntryTime != null)
      } else {
        emptyList()
      }
    }

  val targetAlpha =
    when {
      !isSynced || (isSelectionModeActive && isSelected) -> 1f
      isActive -> 1f
      distanceFromCurrent == 1 -> 0.65f
      distanceFromCurrent == 2 -> 0.45f
      else -> 0.35f
    }

  val animatedAlpha by
    animateFloatAsState(
      targetValue = targetAlpha,
      animationSpec = tween(durationMillis = if (reducedMotion) 80 else 280),
      label = "lineAlpha",
    )
  val scale by
    animateFloatAsState(
      targetValue = if (isActive || reducedMotion) 1f else 0.88f,
      animationSpec = tween(durationMillis = if (reducedMotion) 80 else 360),
      label = "lineScale",
    )

  val agentAlignment = resolveAgentAlignment(entry, lyricsTextPosition)
  val agentTextAlign = resolveAgentTextAlign(entry, lyricsTextPosition)
  val showRomanizedPrimary = showRomanized && romanizeAsMain && romanizedText != null
  val cappedLineHeight = (textSize * lineSpacing.coerceAtMost(1.3f)).sp

  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .graphicsLayer {
          alpha = animatedAlpha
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
        .padding(horizontal = 24.dp, vertical = (8 * lineSpacing).dp),
    horizontalAlignment = agentAlignment,
  ) {
    if (showRomanizedPrimary) {
      Text(
        text = romanizedText!!,
        fontSize = textSize.sp,
        color = textColor,
        textAlign = agentTextAlign,
        fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Bold,
        modifier = Modifier.fillMaxWidth(),
        lineHeight = cappedLineHeight,
      )
      SonanceSubCaption(
        text = entry.text,
        textSize = textSize,
        lineSpacing = lineSpacing,
        color = textColor.copy(alpha = 0.6f),
        textAlign = agentTextAlign,
      )
    } else if (hasRealWordTimings && isSynced && wordData.isNotEmpty()) {
      SonanceWordFlow(
        wordData = wordData,
        entryTime = entry.time,
        effectivePlaybackPosition = effectivePlaybackPosition,
        isActive = isActive,
        isPast = isPast,
        isPlaying = isPlaying,
        reducedMotion = reducedMotion,
        textSize = textSize,
        lineSpacing = lineSpacing,
        textColor = textColor,
        agentTextAlign = agentTextAlign,
      )
    } else {
      Text(
        text = entry.text,
        fontSize = textSize.sp,
        color = if (isActive || !isSynced) textColor else textColor.copy(alpha = 0.85f),
        textAlign = agentTextAlign,
        fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Bold,
        lineHeight = cappedLineHeight,
        style =
          if (isActive && isSynced) {
            TextStyle(
              shadow =
                Shadow(
                  color = textColor.copy(alpha = 0.42f),
                  offset = Offset.Zero,
                  blurRadius = 14f,
                )
            )
          } else {
            TextStyle.Default
          },
        modifier = Modifier.fillMaxWidth(),
      )
    }

    if (showRomanized && !showRomanizedPrimary) {
      romanizedText?.let { romanized ->
        SonanceSubCaption(
          text = romanized,
          textSize = textSize,
          lineSpacing = lineSpacing,
          color = textColor.copy(alpha = 0.6f),
          textAlign = agentTextAlign,
        )
      }
    }

    if (showTranslated) {
      LyricsTranslatedCaption(
        entry = entry,
        fontSizeSp = textSize * 0.7f,
        lineSpacing = lineSpacing,
        color = textColor.copy(alpha = 0.8f),
        textAlign = agentTextAlign,
      )
    }
  }
}

private fun buildSonanceWordTimings(
  entry: LyricsEntry,
  lineSpanMs: Long,
  hasNextLine: Boolean,
): List<Triple<String, Long, Long>> {
  val isHindiText = LyricsUtils.isHindi(entry.text)
  val timedWords = entry.words
  if (!isHindiText && !timedWords.isNullOrEmpty()) {
    val effectiveSpan =
      resolveEffectiveTimedLineSpanMs(timedWords, entry.time, lineSpanMs, hasNextLine)
    return normalizeTimedWordsRelative(timedWords, entry.time, effectiveSpan)
  }

  val words = entry.text.split(Regex("\\s+")).filter { it.isNotEmpty() }
  val activeDuration = computeSyntheticWordSpanMs(words, lineSpanMs)
  if (words.isEmpty()) return listOf(Triple(entry.text, 0L, activeDuration))
  return allocateWeightedWordSpansMs(words, activeDuration)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SonanceWordFlow(
  wordData: List<Triple<String, Long, Long>>,
  entryTime: Long,
  effectivePlaybackPosition: Long,
  isActive: Boolean,
  isPast: Boolean,
  isPlaying: Boolean,
  reducedMotion: Boolean,
  textSize: Float,
  lineSpacing: Float,
  textColor: Color,
  agentTextAlign: TextAlign,
) {
  val density = LocalDensity.current
  val cappedLineHeight = (textSize * lineSpacing.coerceAtMost(1.3f)).sp
  val fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Bold
  val lineRelTime = (effectivePlaybackPosition - entryTime).coerceAtLeast(0L)

  FlowRow(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement =
      when (agentTextAlign) {
        TextAlign.Center -> Arrangement.Center
        TextAlign.Right -> Arrangement.End
        else -> Arrangement.Start
      },
    verticalArrangement =
      Arrangement.spacedBy(
        with(density) { (textSize * (lineSpacing.coerceAtMost(1.3f) - 1f)).sp.toDp() }
      ),
  ) {
    wordData.forEachIndexed { index, (wordText, startRelative, endRelative) ->
      val wordDuration = (endRelative - startRelative).coerceAtLeast(1L)
      val progress =
        when {
          isPast -> 1f
          !isActive -> 0f
          lineRelTime >= endRelative -> 1f
          lineRelTime < startRelative -> 0f
          else -> ((lineRelTime - startRelative).toFloat() / wordDuration).coerceIn(0f, 1f)
        }
      val isGlowingWord = isActive && progress in 0.005f..0.995f
      val glowStrength =
        when {
          !isActive -> 0f
          isGlowingWord -> 0.6f + 0.4f * progress
          progress >= 1f -> 0.45f
          else -> 0f
        }
      val wordLiftPx =
        if (!reducedMotion && isPlaying && isGlowingWord) {
          -2.4f * density.density * sin(progress * PI.toFloat())
        } else {
          0f
        }

      val wordStyle =
        when {
          progress <= 0.005f -> {
            TextStyle(
              color = textColor.copy(alpha = 0.42f),
              fontWeight = fontWeight,
              lineHeight = cappedLineHeight,
              textAlign = agentTextAlign,
            )
          }
          progress >= 0.995f -> {
            TextStyle(
              color = textColor,
              fontWeight = fontWeight,
              lineHeight = cappedLineHeight,
              textAlign = agentTextAlign,
              shadow =
                Shadow(
                  color = textColor.copy(alpha = 0.48f),
                  offset = Offset.Zero,
                  blurRadius = 14f,
                ),
            )
          }
          else -> {
            val lead = (progress * 1.14f).coerceIn(0f, 1.14f)
            val s1 = (lead - 0.14f).coerceIn(0.001f, 0.985f)
            val s2 = lead.coerceIn(s1 + 0.001f, 0.993f)
            val s3 = (lead + 0.10f).coerceIn(s2 + 0.001f, 0.999f)
            val tailFinish = ((progress - 0.72f) / 0.24f).coerceIn(0f, 1f)
            val unlitColor = textColor.copy(alpha = 0.42f + 0.58f * tailFinish)
            val crest = lerp(textColor, Color.White, 0.42f)
            TextStyle(
              brush =
                Brush.horizontalGradient(
                  0.0f to textColor,
                  s1 to textColor,
                  s2 to crest,
                  s3 to unlitColor,
                  1.0f to unlitColor,
                ),
              fontWeight = fontWeight,
              lineHeight = cappedLineHeight,
              textAlign = agentTextAlign,
              shadow =
                Shadow(
                  color = crest.copy(alpha = 0.78f * glowStrength),
                  offset = Offset.Zero,
                  blurRadius = (22f * glowStrength).coerceAtLeast(0.1f),
                ),
            )
          }
        }

      Text(
        text = wordText,
        fontSize = textSize.sp,
        style = wordStyle,
        modifier =
          if (wordLiftPx != 0f) {
            Modifier.graphicsLayer { translationY = wordLiftPx }
          } else {
            Modifier
          },
      )

      if (index != wordData.lastIndex) {
        val passedSpace = lineRelTime >= endRelative
        Text(
          text = " ",
          fontSize = textSize.sp,
          color = textColor.copy(alpha = if (passedSpace) 1f else 0.45f),
          lineHeight = cappedLineHeight,
          style =
            TextStyle(
              shadow =
                if (passedSpace) Shadow(textColor.copy(alpha = 0.3f), Offset.Zero, 6f) else null
            ),
        )
      }
    }
  }
}

@Composable
private fun SonanceSubCaption(
  text: String,
  textSize: Float,
  lineSpacing: Float,
  color: Color,
  textAlign: TextAlign,
) {
  Text(
    text = text,
    fontSize = (textSize * 0.65f).sp,
    color = color,
    textAlign = textAlign,
    fontWeight = FontWeight.SemiBold,
    modifier = Modifier.padding(top = 2.dp).fillMaxWidth(),
    lineHeight = (textSize * 0.65f * lineSpacing.coerceAtMost(1.3f)).sp,
  )
}
