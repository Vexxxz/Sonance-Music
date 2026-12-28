package vex.sonance.app.system

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.isActive
import vex.sonance.app.R
import vex.sonance.app.lyrics.LyricsEntry
import vex.sonance.app.lyrics.LyricsUtils
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.ui.component.buildEffectiveWordTimestamps
import vex.sonance.app.ui.component.resolveNextLineTimeMs
import vex.sonance.app.utils.makeTimeString

@Composable
internal fun MiniIslandCard(
  metadata: MediaMetadata,
  state: DynamicIslandOverlayController.UiState,
  spectrumColor: Color,
  onOpenApp: () -> Unit,
  onExpandFull: () -> Unit,
  onCollapse: () -> Unit,
  onPlayPause: () -> Unit,
  onSkipNext: () -> Unit,
  onSkipPrevious: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onInteraction: () -> Unit,
) {
  val seekState = rememberIslandSeekState(metadata.id, state.positionMs, state.durationMs)
  val tintAccent = lerp(spectrumColor, Color.White, 0.35f)
  val artScale by
    animateFloatAsState(
      targetValue = if (state.isPlaying) 1f else 0.92f,
      animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
      label = "miniArtScale",
    )

  Column(
    verticalArrangement = Arrangement.SpaceBetween,
    modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      AsyncImage(
        model = metadata.thumbnailUrl,
        contentDescription = metadata.title,
        contentScale = ContentScale.Crop,
        modifier =
          Modifier.size(38.dp)
            .graphicsLayer {
              scaleX = artScale
              scaleY = artScale
            }
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onOpenApp),
      )

      Column(
        modifier =
          Modifier.weight(1f)
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = onOpenApp,
            )
      ) {
        Text(
          text = metadata.title,
          style =
            MaterialTheme.typography.labelLarge.copy(
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
            ),
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.basicMarquee(iterations = 1, initialDelayMillis = 1500),
        )
        val artistLine = metadata.artists.joinToString(", ") { it.name }.ifBlank { "Sonance" }
        val subtitle =
          if (seekState.safeDuration > 0L) "$artistLine · ${makeTimeString(seekState.displayPos)}"
          else artistLine
        Text(
          text = subtitle,
          style =
            MaterialTheme.typography.bodySmall.copy(
              fontSize = 11.sp,
              fontFeatureSettings = "tnum",
            ),
          color = Color.White.copy(alpha = 0.72f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      IslandLiquidSpectrum(
        isPlaying = state.isPlaying,
        color = spectrumColor,
        style = state.visualizerStyle,
        barWidthDp = 2.4f,
        maxHeightDp = 15f,
      )

      IslandCircleHeaderButton(
        iconRes = R.drawable.fullscreen,
        contentDescription = "Perbesar",
        onClick = onExpandFull,
      )
    }

    IslandSeekGestureBox(
      mediaId = metadata.id,
      seekState = seekState,
      height = 14.dp,
      onInteraction = onInteraction,
      onSeekTo = onSeekTo,
    ) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(if (seekState.isDragging) 4.5.dp else 3.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color.White.copy(alpha = 0.16f))
      ) {
        if (seekState.progress > 0f) {
          Box(
            modifier =
              Modifier.fillMaxWidth(seekState.progress)
                .fillMaxHeight()
                .background(if (seekState.isDragging) Color.White else tintAccent)
          )
        }
      }
    }

    Row(
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
    ) {
      IslandTransportIcon(
        R.drawable.skip_previous,
        40.dp,
        24.dp,
        Color.White,
        onClick = onSkipPrevious,
      )
      IslandPlayPauseButton(
        size = 40.dp,
        iconSize = 22.dp,
        isPlaying = state.isPlaying,
        isBuffering = state.isBuffering,
        liquidGlass = state.liquidGlass,
        tintAccent = tintAccent,
        label = "miniPlayPauseIcon",
        onClick = onPlayPause,
      )
      IslandTransportIcon(R.drawable.skip_next, 40.dp, 24.dp, Color.White, onClick = onSkipNext)
      IslandTransportIcon(
        R.drawable.expand_less,
        40.dp,
        20.dp,
        Color.White.copy(alpha = 0.76f),
        contentDescription = stringResource(R.string.cd_back),
        onClick = onCollapse,
      )
    }
  }
}

@Composable
internal fun ExpandedIslandCard(
  metadata: MediaMetadata,
  state: DynamicIslandOverlayController.UiState,
  spectrumColor: Color,
  onOpenApp: () -> Unit,
  onMinimizeToMini: () -> Unit,
  onCollapse: () -> Unit,
  onPlayPause: () -> Unit,
  onSkipNext: () -> Unit,
  onSkipPrevious: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onToggleLike: () -> Unit,
  onToggleShuffle: () -> Unit,
  onToggleRepeat: () -> Unit,
  onToggleMute: () -> Unit,
  onCycleSleepTimer: () -> Unit,
  onInteraction: () -> Unit,
) {
  val seekState = rememberIslandSeekState(metadata.id, state.positionMs, state.durationMs)
  val lyricEntries =
    remember(metadata.id, state.lyricsText) {
      val raw = state.lyricsText?.trim()
      if (
        raw.isNullOrBlank() ||
          raw == vex.sonance.app.db.entities.LyricsEntity.LYRICS_NOT_FOUND
      ) {
        emptyList()
      } else {
        val parsed = LyricsUtils.parseLyrics(raw).filter { it.text.isNotBlank() }
        if (parsed.any { it.time > 0L }) parsed else emptyList()
      }
    }
  val smoothLyricsPosMs =
    rememberIslandSmoothPosition(
      trackId = metadata.id,
      positionMs = seekState.displayPos,
      isDragging = seekState.isDragging,
      isPlaying = state.isPlaying && !state.isBuffering,
      enabled = lyricEntries.isNotEmpty(),
    )
  val lyricsPosMs = (smoothLyricsPosMs + state.lyricsOffsetMs).coerceAtLeast(0L)
  val activeLyricIndex =
    remember(lyricEntries, lyricsPosMs) {
      if (lyricEntries.isEmpty()) -1
      else lyricEntries.indexOfLast { it.time <= lyricsPosMs }
    }
  val activeEntry = lyricEntries.getOrNull(activeLyricIndex)
  val nextEntryTime = resolveNextLineTimeMs(lyricEntries, activeLyricIndex)

  val tintAccent = lerp(spectrumColor, Color.White, 0.35f)
  val artScale by
    animateFloatAsState(
      targetValue = if (state.isPlaying) 1f else 0.92f,
      animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
      label = "expandedArtScale",
    )

  Column(
    verticalArrangement = Arrangement.SpaceBetween,
    modifier =
      Modifier.fillMaxSize().padding(start = 15.dp, end = 15.dp, top = 14.dp, bottom = 10.dp),
  ) {
    ExpandedHeaderRow(
      metadata = metadata,
      state = state,
      spectrumColor = spectrumColor,
      tintAccent = tintAccent,
      artScale = artScale,
      onOpenApp = onOpenApp,
      onMinimizeToMini = onMinimizeToMini,
    )

    if (lyricEntries.isNotEmpty()) {
      ExpandedLyricsStrip(
        activeEntryIndex = activeLyricIndex,
        activeEntry = activeEntry,
        nextEntryTime = nextEntryTime,
        positionMs = lyricsPosMs,
        tintAccent = tintAccent,
        isPlaying = state.isPlaying && !state.isBuffering,
      )
    }

    if (state.activeDownloadCount > 0) {
      ExpandedDownloadProgressStrip(
        count = state.activeDownloadCount,
        percent = state.activeDownloadPercent,
        tintAccent = tintAccent,
      )
    }

    ExpandedScrubberSection(
      mediaId = metadata.id,
      seekState = seekState,
      tintAccent = tintAccent,
      onInteraction = onInteraction,
      onSeekTo = onSeekTo,
    )

    ExpandedTransportRow(
      state = state,
      tintAccent = tintAccent,
      onToggleLike = onToggleLike,
      onSkipPrevious = onSkipPrevious,
      onPlayPause = onPlayPause,
      onSkipNext = onSkipNext,
      onCollapse = onCollapse,
    )

    ExpandedUtilityRow(
      state = state,
      tintAccent = tintAccent,
      onToggleShuffle = onToggleShuffle,
      onToggleRepeat = onToggleRepeat,
      onToggleMute = onToggleMute,
      onCycleSleepTimer = onCycleSleepTimer,
    )
  }
}

@Composable
private fun ExpandedHeaderRow(
  metadata: MediaMetadata,
  state: DynamicIslandOverlayController.UiState,
  spectrumColor: Color,
  tintAccent: Color,
  artScale: Float,
  onOpenApp: () -> Unit,
  onMinimizeToMini: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    AsyncImage(
      model = metadata.thumbnailUrl,
      contentDescription = metadata.title,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.size(44.dp)
          .graphicsLayer {
            scaleX = artScale
            scaleY = artScale
          }
          .shadow(
            elevation = if (state.isPlaying) 8.dp else 2.dp,
            shape = RoundedCornerShape(15.dp),
            ambientColor = spectrumColor,
            spotColor = spectrumColor,
          )
          .clip(RoundedCornerShape(15.dp))
          .clickable(onClick = onOpenApp),
    )

    Column(
      modifier =
        Modifier.weight(1f)
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onOpenApp,
          )
    ) {
      Text(
        text = metadata.title,
        style =
          MaterialTheme.typography.titleSmall.copy(
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
          ),
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.basicMarquee(iterations = 1, initialDelayMillis = 1500),
      )
      Spacer(Modifier.height(1.dp))
      Text(
        text = metadata.artists.joinToString(", ") { it.name }.ifBlank { "Sonance" },
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
        color = Color.White.copy(alpha = 0.74f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      val telemetryParts =
        listOfNotNull(
          state.qualityLabel,
          state.outputLabel,
          state.sleepTimerLabel?.let { "Timer $it" },
        )
      if (telemetryParts.isNotEmpty()) {
        Spacer(Modifier.height(2.dp))
        Text(
          text = telemetryParts.joinToString(" · "),
          style =
            MaterialTheme.typography.labelSmall.copy(
              fontSize = 10.sp,
              fontWeight = FontWeight.SemiBold,
            ),
          color = tintAccent,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      IslandLiquidSpectrum(
        isPlaying = state.isPlaying,
        color = spectrumColor,
        style = state.visualizerStyle,
        barWidthDp = 3f,
        maxHeightDp = 18f,
      )
      IslandCircleHeaderButton(
        iconRes = R.drawable.fullscreen_exit,
        contentDescription = "Mode mini",
        onClick = onMinimizeToMini,
      )
    }
  }
}

@Composable
private fun rememberIslandSmoothPosition(
  trackId: String,
  positionMs: Long,
  isDragging: Boolean,
  isPlaying: Boolean,
  enabled: Boolean,
): Long {
  if (!enabled) return positionMs

  var smoothPosMs by remember(trackId) { mutableLongStateOf(positionMs) }
  var anchorPosMs by remember(trackId) { mutableLongStateOf(positionMs) }
  var anchorFrameMs by remember(trackId) { mutableLongStateOf(0L) }
  val latestPositionMs by rememberUpdatedState(positionMs)
  val latestIsDragging by rememberUpdatedState(isDragging)

  LaunchedEffect(trackId, positionMs, isDragging, isPlaying) {
    if (isDragging || !isPlaying || abs(positionMs - smoothPosMs) > 240L) {
      smoothPosMs = positionMs
      anchorPosMs = positionMs
      anchorFrameMs = 0L
    } else {
      val drift = positionMs - smoothPosMs
      anchorPosMs = smoothPosMs + (drift * 0.5f).toLong()
      anchorFrameMs = 0L
    }
  }

  LaunchedEffect(trackId, isPlaying) {
    if (!isPlaying) return@LaunchedEffect
    while (isActive) {
      withFrameMillis { frameTimeMs ->
        if (latestIsDragging) {
          smoothPosMs = latestPositionMs
          anchorPosMs = latestPositionMs
          anchorFrameMs = frameTimeMs
        } else {
          if (anchorFrameMs == 0L) {
            anchorFrameMs = frameTimeMs
          }
          val elapsed = (frameTimeMs - anchorFrameMs).coerceAtLeast(0L)
          val candidate = anchorPosMs + elapsed
          if (candidate >= smoothPosMs) {
            smoothPosMs = candidate
          }
        }
      }
    }
  }

  return smoothPosMs
}

@Composable
private fun ExpandedLyricsStrip(
  activeEntryIndex: Int,
  activeEntry: LyricsEntry?,
  nextEntryTime: Long?,
  positionMs: Long,
  tintAccent: Color,
  isPlaying: Boolean,
) {
  var viewportWidthPx by remember { mutableFloatStateOf(0f) }
  val density = LocalDensity.current
  val highlightWhite = lerp(tintAccent, Color.White, 0.78f)
  val baseWordColor = Color.White.copy(alpha = 0.42f)
  val passedWordColor = lerp(Color.White, tintAccent, 0.14f).copy(alpha = 0.96f)

  val wordTimings =
    remember(activeEntry?.time, activeEntry?.text, activeEntry?.words, nextEntryTime) {
      activeEntry?.let { entry ->
        buildEffectiveWordTimestamps(
          item = entry,
          nextEntryTime = nextEntryTime,
          isSynced = true,
        )
      } ?: emptyList()
    }

  val lineProgress =
    remember(activeEntry, nextEntryTime, positionMs, wordTimings) {
      when {
        activeEntry == null -> 0f
        wordTimings.isNotEmpty() -> {
          val firstStartMs = (wordTimings.first().startTime * 1000.0).toLong()
          val lastEndMs = (wordTimings.last().endTime * 1000.0).toLong().coerceAtLeast(firstStartMs + 120L)
          ((positionMs - firstStartMs).toFloat() / (lastEndMs - firstStartMs).toFloat()).coerceIn(0f, 1f)
        }
        else -> {
          val lineDur = ((nextEntryTime ?: (activeEntry.time + 3200L)) - activeEntry.time).coerceAtLeast(400L)
          ((positionMs - activeEntry.time).toFloat() / lineDur.toFloat()).coerceIn(0f, 1f)
        }
      }
    }

  Box(
    contentAlignment = Alignment.CenterStart,
    modifier =
      Modifier.fillMaxWidth()
        .height(28.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(Color.White.copy(alpha = 0.08f))
        .drawBehind {
          if (activeEntry != null && size.width > 0f && lineProgress > 0f) {
            val fillWidth = (size.width * lineProgress).coerceIn(0f, size.width)
            drawRect(
              brush =
                Brush.horizontalGradient(
                  colors =
                    listOf(
                      tintAccent.copy(alpha = 0.14f),
                      tintAccent.copy(alpha = 0.24f),
                      Color.White.copy(alpha = 0.08f),
                      Color.Transparent,
                    ),
                  startX = 0f,
                  endX = (fillWidth + 24f).coerceAtMost(size.width),
                )
            )
          }
        }
        .padding(horizontal = 10.dp),
  ) {
    AnimatedContent(
      targetState = Triple(activeEntryIndex, activeEntry, nextEntryTime),
      contentKey = { (idx, entry, _) -> idx to (entry?.text ?: "") },
      transitionSpec = {
        (fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 2 }) togetherWith
          (fadeOut(tween(130)) + slideOutVertically(tween(150)) { -it / 2 })
      },
      label = "islandLyricLine",
      modifier =
        Modifier.fillMaxWidth().onSizeChanged { viewportWidthPx = it.width.toFloat() },
    ) { (entryIdx, slotEntry, slotNextTime) ->
      val lineText = slotEntry?.text ?: ""
      if (entryIdx < 0 || slotEntry == null || lineText.isBlank()) {
        Text(
          text = "♪",
          fontSize = 11.5.sp,
          fontWeight = FontWeight.Medium,
          color = Color.White.copy(alpha = 0.72f),
          maxLines = 1,
        )
      } else {
        val entryWordTimings =
          remember(slotEntry.time, slotEntry.text, slotEntry.words, slotNextTime) {
            buildEffectiveWordTimestamps(
              item = slotEntry,
              nextEntryTime = slotNextTime,
              isSynced = true,
            )
          }
        val scrollState = rememberScrollState()
        val wordBounds = remember(entryIdx, lineText) { mutableStateMapOf<Int, Pair<Float, Float>>() }
        val activeWordIdx =
          remember(entryWordTimings, positionMs) {
            if (entryWordTimings.isEmpty()) -1
            else entryWordTimings.indexOfLast { positionMs >= (it.startTime * 1000.0).toLong() }
          }

        LaunchedEffect(activeWordIdx, viewportWidthPx, scrollState.maxValue) {
          if (activeWordIdx < 0 || viewportWidthPx <= 0f || scrollState.maxValue <= 0) return@LaunchedEffect
          val (wordX, wordW) = wordBounds[activeWordIdx] ?: return@LaunchedEffect
          val target =
            (wordX + wordW * 0.5f - viewportWidthPx * 0.45f)
              .roundToInt()
              .coerceIn(0, scrollState.maxValue)
          if (abs(scrollState.value - target) > 4) {
            scrollState.animateScrollTo(
              value = target,
              animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing),
            )
          }
        }

        val lineStyle =
          MaterialTheme.typography.bodySmall.copy(
            fontSize = 12.sp,
            lineHeight = 16.sp,
          )

        if (entryWordTimings.isEmpty()) {
          Text(
            text = lineText,
            style = lineStyle.copy(color = Color.White.copy(alpha = 0.92f), fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        } else {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().horizontalScroll(scrollState),
          ) {
            entryWordTimings.forEachIndexed { wordIndex, word ->
              val wordStartMs = (word.startTime * 1000.0).toLong()
              val wordEndMs = (word.endTime * 1000.0).toLong().coerceAtLeast(wordStartMs + 80L)
              val rawProgress =
                when {
                  positionMs >= wordEndMs -> 1f
                  positionMs <= wordStartMs -> 0f
                  else -> (positionMs - wordStartMs).toFloat() / (wordEndMs - wordStartMs).toFloat()
                }
              val isActiveWord = rawProgress in 0.01f..0.99f
              val isPassedWord = rawProgress > 0.99f
              val liftPx =
                if (isPlaying && isActiveWord) {
                  -1.2f * density.density * sin(rawProgress * PI.toFloat())
                } else {
                  0f
                }
              val wordScale =
                if (isPlaying && isActiveWord) {
                  1f + 0.045f * sin(rawProgress * PI.toFloat())
                } else {
                  1f
                }

              val wordStyle =
                when {
                  rawProgress < 0.01f ->
                    lineStyle.copy(
                      color = baseWordColor,
                      fontWeight = FontWeight.Medium,
                    )
                  isPassedWord ->
                    lineStyle.copy(
                      color = passedWordColor,
                      fontWeight = FontWeight.SemiBold,
                    )
                  else -> {
                    val s1 = (rawProgress * 0.78f).coerceIn(0.001f, 0.96f)
                    val s2 = rawProgress.coerceIn(s1 + 0.001f, 0.98f)
                    val s3 = (rawProgress + 0.12f).coerceIn(s2 + 0.001f, 0.995f)
                    lineStyle.copy(
                      brush =
                        Brush.horizontalGradient(
                          0.0f to passedWordColor,
                          s1 to highlightWhite,
                          s2 to Color.White,
                          s3 to baseWordColor,
                          1.0f to baseWordColor,
                        ),
                      fontWeight = FontWeight.Bold,
                      shadow =
                        Shadow(
                          color = tintAccent.copy(alpha = 0.65f * rawProgress),
                          offset = Offset.Zero,
                          blurRadius = (10f * rawProgress).coerceAtLeast(0.1f),
                        ),
                    )
                  }
                }

              Text(
                text = word.text,
                style = wordStyle,
                maxLines = 1,
                softWrap = false,
                modifier =
                  Modifier.onGloballyPositioned { coords ->
                      wordBounds[wordIndex] = coords.positionInParent().x to coords.size.width.toFloat()
                    }
                    .graphicsLayer {
                      translationY = liftPx
                      scaleX = wordScale
                      scaleY = wordScale
                    },
              )

              if (wordIndex < entryWordTimings.lastIndex) {
                Text(
                  text = " ",
                  style = lineStyle,
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ExpandedDownloadProgressStrip(count: Int, percent: Float, tintAccent: Color) {
  Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Mengunduh $count lagu",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
        color = Color.White.copy(alpha = 0.78f),
      )
      Text(
        text = if (percent > 0f) "${percent.roundToInt().coerceIn(0, 100)}%" else "Memulai",
        style =
          MaterialTheme.typography.labelSmall.copy(
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFeatureSettings = "tnum",
          ),
        color = tintAccent,
      )
    }
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(3.dp)
          .clip(RoundedCornerShape(1.5.dp))
          .background(Color.White.copy(alpha = 0.16f))
    ) {
      val frac = (percent / 100f).coerceIn(0.04f, 1f)
      Box(modifier = Modifier.fillMaxWidth(frac).fillMaxHeight().background(tintAccent))
    }
  }
}

@Composable
private fun ExpandedScrubberSection(
  mediaId: String,
  seekState: IslandSeekState,
  tintAccent: Color,
  onInteraction: () -> Unit,
  onSeekTo: (Long) -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    IslandSeekGestureBox(
      mediaId = mediaId,
      seekState = seekState,
      height = 24.dp,
      onInteraction = onInteraction,
      onSeekTo = onSeekTo,
    ) {
      Canvas(modifier = Modifier.fillMaxWidth().height(12.dp)) {
        val trackH = if (seekState.isDragging) 5.5.dp.toPx() else 4.dp.toPx()
        val trackY = (size.height - trackH) / 2f
        val radius = trackH / 2f
        drawRoundRect(
          color = Color.White.copy(alpha = 0.22f),
          topLeft = Offset(0f, trackY),
          size = Size(size.width, trackH),
          cornerRadius = CornerRadius(radius, radius),
        )
        val activeW =
          (size.width * seekState.progress).coerceAtLeast(
            if (seekState.progress > 0f) trackH else 0f
          )
        if (activeW > 0f) {
          drawRoundRect(
            color = Color.White,
            topLeft = Offset(0f, trackY),
            size = Size(activeW, trackH),
            cornerRadius = CornerRadius(radius, radius),
          )
        }
        if (seekState.isDragging || seekState.safeDuration > 0L) {
          val thumbR = if (seekState.isDragging) 6.dp.toPx() else 4.dp.toPx()
          val thumbX =
            (size.width * seekState.progress).coerceIn(
              thumbR,
              (size.width - thumbR).coerceAtLeast(thumbR),
            )
          if (seekState.isDragging) {
            drawCircle(
              color = tintAccent.copy(alpha = 0.45f),
              radius = 9.dp.toPx(),
              center = Offset(thumbX, size.height / 2f),
            )
          }
          drawCircle(
            color = Color.White,
            radius = thumbR,
            center = Offset(thumbX, size.height / 2f),
          )
        }
      }
    }

    Row(
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
    ) {
      Text(
        text = makeTimeString(seekState.displayPos),
        style =
          MaterialTheme.typography.labelSmall.copy(
            fontSize = 10.sp,
            fontFeatureSettings = "tnum",
          ),
        color = Color.White.copy(alpha = 0.68f),
      )
      Text(
        text = if (seekState.safeDuration > 0L) makeTimeString(seekState.safeDuration) else "00:00",
        style =
          MaterialTheme.typography.labelSmall.copy(
            fontSize = 10.sp,
            fontFeatureSettings = "tnum",
          ),
        color = Color.White.copy(alpha = 0.68f),
      )
    }
  }
}

@Composable
private fun ExpandedTransportRow(
  state: DynamicIslandOverlayController.UiState,
  tintAccent: Color,
  onToggleLike: () -> Unit,
  onSkipPrevious: () -> Unit,
  onPlayPause: () -> Unit,
  onSkipNext: () -> Unit,
  onCollapse: () -> Unit,
) {
  Row(
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth(),
  ) {
    IslandTransportIcon(
      iconRes = if (state.isLiked) R.drawable.favorite else R.drawable.favorite_border,
      targetSize = 44.dp,
      iconSize = 20.dp,
      tint = if (state.isLiked) tintAccent else Color.White.copy(alpha = 0.72f),
      contentDescription = stringResource(R.string.liked),
      onClick = onToggleLike,
    )
    IslandTransportIcon(
      R.drawable.skip_previous,
      44.dp,
      26.dp,
      Color.White,
      onClick = onSkipPrevious,
    )
    IslandPlayPauseButton(
      size = 44.dp,
      iconSize = 24.dp,
      isPlaying = state.isPlaying,
      isBuffering = state.isBuffering,
      liquidGlass = state.liquidGlass,
      tintAccent = tintAccent,
      label = "expandedPlayPauseIcon",
      onClick = onPlayPause,
    )
    IslandTransportIcon(R.drawable.skip_next, 44.dp, 26.dp, Color.White, onClick = onSkipNext)
    IslandTransportIcon(
      iconRes = R.drawable.expand_less,
      targetSize = 44.dp,
      iconSize = 22.dp,
      tint = Color.White.copy(alpha = 0.72f),
      contentDescription = stringResource(R.string.cd_back),
      onClick = onCollapse,
    )
  }
}

@Composable
private fun ExpandedUtilityRow(
  state: DynamicIslandOverlayController.UiState,
  tintAccent: Color,
  onToggleShuffle: () -> Unit,
  onToggleRepeat: () -> Unit,
  onToggleMute: () -> Unit,
  onCycleSleepTimer: () -> Unit,
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth(),
  ) {
    IslandUtilityChip(
      iconRes = R.drawable.shuffle,
      label = "Acak",
      active = state.shuffleEnabled,
      accentColor = tintAccent,
      onClick = onToggleShuffle,
      modifier = Modifier.weight(1f),
    )
    IslandUtilityChip(
      iconRes =
        if (state.repeatMode == Player.REPEAT_MODE_ONE) R.drawable.repeat_one
        else R.drawable.repeat,
      label = if (state.repeatMode == Player.REPEAT_MODE_ONE) "Ulang 1" else "Ulang",
      active = state.repeatMode != Player.REPEAT_MODE_OFF,
      accentColor = tintAccent,
      onClick = onToggleRepeat,
      modifier = Modifier.weight(1f),
    )
    IslandUtilityChip(
      iconRes = if (state.isMuted) R.drawable.volume_off else R.drawable.volume_up,
      label = if (state.isMuted) "Bisu" else "Suara",
      active = state.isMuted,
      accentColor = tintAccent,
      onClick = onToggleMute,
      modifier = Modifier.weight(1f),
    )
    IslandUtilityChip(
      iconRes = R.drawable.bedtime,
      label = state.sleepTimerLabel ?: "Timer",
      active = state.sleepTimerLabel != null,
      accentColor = tintAccent,
      onClick = onCycleSleepTimer,
      modifier = Modifier.weight(1f),
    )
  }
}

@Composable
private fun IslandCircleHeaderButton(
  iconRes: Int,
  contentDescription: String,
  onClick: () -> Unit,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(32.dp)
        .clip(CircleShape)
        .background(Color.White.copy(alpha = 0.12f))
        .border(width = 0.5.dp, color = Color.White.copy(alpha = 0.22f), shape = CircleShape)
        .clickable(onClick = onClick),
  ) {
    Icon(
      painter = painterResource(iconRes),
      contentDescription = contentDescription,
      tint = Color.White.copy(alpha = 0.90f),
      modifier = Modifier.size(16.dp),
    )
  }
}

@Composable
private fun IslandTransportIcon(
  iconRes: Int,
  targetSize: Dp,
  iconSize: Dp,
  tint: Color,
  contentDescription: String? = null,
  onClick: () -> Unit,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier.size(targetSize).clip(CircleShape).clickable(onClick = onClick),
  ) {
    Icon(
      painter = painterResource(iconRes),
      contentDescription = contentDescription,
      tint = tint,
      modifier = Modifier.size(iconSize),
    )
  }
}

@Composable
private fun IslandPlayPauseButton(
  size: Dp,
  iconSize: Dp,
  isPlaying: Boolean,
  isBuffering: Boolean,
  liquidGlass: Boolean,
  tintAccent: Color,
  label: String,
  onClick: () -> Unit,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(size)
        .clip(CircleShape)
        .background(
          if (liquidGlass) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.14f)
        )
        .border(
          width = 0.75.dp,
          color = Color.White.copy(alpha = if (liquidGlass) 0.35f else 0.18f),
          shape = CircleShape,
        )
        .clickable(onClick = onClick),
  ) {
    if (isBuffering) {
      CircularProgressIndicator(
        color = tintAccent,
        strokeWidth = 2.dp,
        modifier = Modifier.fillMaxSize(),
      )
    }
    AnimatedContent(
      targetState = isPlaying,
      transitionSpec = {
        (fadeIn(tween(150)) + scaleIn(initialScale = 0.75f)) togetherWith
          (fadeOut(tween(110)) + scaleOut(targetScale = 0.75f))
      },
      label = label,
    ) { playing ->
      Icon(
        painter = painterResource(if (playing) R.drawable.pause else R.drawable.play),
        contentDescription =
          if (playing) stringResource(R.string.pause) else stringResource(R.string.play),
        tint = Color.White,
        modifier = Modifier.size(iconSize),
      )
    }
  }
}

@Composable
private fun IslandUtilityChip(
  iconRes: Int,
  label: String,
  active: Boolean,
  accentColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val bg = if (active) accentColor.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.08f)
  val fg = if (active) accentColor else Color.White.copy(alpha = 0.78f)
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
    modifier =
      modifier
        .height(34.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(bg)
        .border(
          width = 0.5.dp,
          color = if (active) accentColor.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.10f),
          shape = RoundedCornerShape(14.dp),
        )
        .clickable(onClick = onClick)
        .padding(horizontal = 6.dp),
  ) {
    Icon(
      painter = painterResource(iconRes),
      contentDescription = label,
      tint = fg,
      modifier = Modifier.size(14.dp),
    )
    Spacer(Modifier.width(4.dp))
    Text(
      text = label,
      style =
        MaterialTheme.typography.labelSmall.copy(
          fontSize = 10.sp,
          fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
        ),
      color = fg,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

private class IslandSeekState(
  val safeDuration: Long,
  initialPos: Long,
) {
  var draggingPos by mutableStateOf<Long?>(null)
  var lastSyncedPos by mutableLongStateOf(initialPos)
  val displayPos: Long
    get() = draggingPos ?: lastSyncedPos

  val isDragging: Boolean
    get() = draggingPos != null

  val progress: Float
    get() =
      if (safeDuration > 0L) (displayPos.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
      else 0f
}

@Composable
private fun rememberIslandSeekState(
  mediaId: String,
  positionMs: Long,
  durationMs: Long,
): IslandSeekState {
  val safeDuration = durationMs.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
  val state = remember(mediaId, safeDuration) { IslandSeekState(safeDuration, positionMs) }
  LaunchedEffect(positionMs) {
    if (!state.isDragging) state.lastSyncedPos = positionMs
  }
  return state
}

@Composable
private fun IslandSeekGestureBox(
  mediaId: String,
  seekState: IslandSeekState,
  height: Dp,
  onInteraction: () -> Unit,
  onSeekTo: (Long) -> Unit,
  content: @Composable BoxScope.() -> Unit,
) {
  val safeDuration = seekState.safeDuration
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.fillMaxWidth()
        .height(height)
        .pointerInput(mediaId, safeDuration) {
          if (safeDuration <= 0L) return@pointerInput
          detectTapGestures { offset ->
            onInteraction()
            val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
            val target = (frac * safeDuration).toLong()
            seekState.lastSyncedPos = target
            onSeekTo(target)
          }
        }
        .pointerInput(mediaId, safeDuration) {
          if (safeDuration <= 0L) return@pointerInput
          detectHorizontalDragGestures(
            onDragStart = { offset ->
              onInteraction()
              val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
              seekState.draggingPos = (frac * safeDuration).toLong()
            },
            onHorizontalDrag = { change, _ ->
              onInteraction()
              val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
              seekState.draggingPos = (frac * safeDuration).toLong()
            },
            onDragEnd = {
              seekState.draggingPos?.let { target ->
                seekState.lastSyncedPos = target
                onSeekTo(target)
              }
              seekState.draggingPos = null
            },
            onDragCancel = { seekState.draggingPos = null },
          )
        },
    content = content,
  )
}
