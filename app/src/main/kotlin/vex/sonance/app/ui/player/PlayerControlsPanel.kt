package vex.sonance.app.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.C
import androidx.media3.common.Player
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import vex.sonance.app.R
import vex.sonance.app.constants.PlayerBackgroundStyle
import vex.sonance.app.constants.PlayerButtonsStyle
import vex.sonance.app.constants.SliderStyle
import vex.sonance.app.extensions.SwipeGesture
import vex.sonance.app.extensions.toggleRepeatMode
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.playback.AudioQualityInfo
import vex.sonance.app.playback.CastConnectionHandler
import vex.sonance.app.playback.MusicService.AutomixDebugInfo
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.playback.audio.bluetooth.BluetoothTelemetry
import vex.sonance.app.ui.component.Icon as MIcon
import vex.sonance.app.ui.component.SquigglySlider
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.WavySlider
import vex.sonance.app.ui.theme.PlayerSliderColors
import vex.sonance.app.ui.theme.PlusJakartaSansFontFamily
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.makeTimeString
import vex.sonance.audio.usb.DacDeviceState

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun StageEditorialMetadata(
  mediaMetadata: MediaMetadata?,
  qualityText: String,
  isCompact: Boolean,
  swipeLyrics: Boolean,
  reducedMotion: Boolean,
  onTitleClick: () -> Unit,
  onTitleLongClick: (String) -> Unit,
  onArtistClick: (String) -> Unit,
  onArtistLongClick: (String) -> Unit,
  onSwipePrevious: () -> Unit,
  onSwipeNext: () -> Unit,
  onInspectSignal: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val titleStyle =
    if (isCompact) SonanceStageTokens.type.stageHeadline else SonanceStageTokens.type.stageDisplay

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .SwipeGesture(
          enabled = swipeLyrics,
          onSwipeRight = onSwipePrevious,
          onSwipeLeft = onSwipeNext,
        )
  ) {
    AnimatedContent(
      targetState = mediaMetadata?.title ?: "Belum ada lagu dimuat",
      transitionSpec = {
        if (reducedMotion) EnterTransition.None togetherWith ExitTransition.None
        else fadeIn(SonanceStageTokens.motion.spec(160, false)) togetherWith
          fadeOut(SonanceStageTokens.motion.spec(120, false))
      },
      label = "stageTrackTitle",
    ) { title ->
      Text(
        text = title,
        style = titleStyle,
        color = if (mediaMetadata == null) colors.inkSecondary else colors.inkPrimary,
        maxLines = if (isCompact) 1 else 2,
        overflow = TextOverflow.Ellipsis,
        modifier =
          Modifier.fillMaxWidth().combinedClickable(
            enabled = mediaMetadata != null,
            indication = null,
            interactionSource = remember { MutableInteractionSource() },
            onClick = onTitleClick,
            onLongClick = { onTitleLongClick(title) },
          ),
      )
    }

    Spacer(Modifier.height(6.dp))

    if (mediaMetadata != null && mediaMetadata.artists.any { it.name.isNotBlank() }) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        if (mediaMetadata.explicit) {
          MIcon.Explicit(tint = colors.accent)
          Spacer(Modifier.width(6.dp))
        }

        val annotatedArtists = buildAnnotatedString {
          mediaMetadata.artists.forEachIndexed { index, artist ->
            pushStringAnnotation(
              tag = "artist_${artist.id.orEmpty()}",
              annotation = artist.id.orEmpty(),
            )
            withStyle(
              SpanStyle(
                color = colors.inkSecondary,
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = if (isCompact) 12.5.sp else 13.5.sp,
              )
            ) {
              append(artist.name)
            }
            pop()
            if (index != mediaMetadata.artists.lastIndex) {
              withStyle(SpanStyle(color = colors.inkMuted)) { append(", ") }
            }
          }
        }

        val layoutResult = remember { mutableStateOf<TextLayoutResult?>(null) }
        val fullArtistString = mediaMetadata.artists.joinToString(", ") { it.name }

        Text(
          text = annotatedArtists,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          onTextLayout = { layoutResult.value = it },
          modifier =
            Modifier.weight(1f).pointerInput(mediaMetadata.id) {
              detectTapGestures(
                onTap = { pos ->
                  val offset = layoutResult.value?.getOffsetForPosition(pos) ?: return@detectTapGestures
                  val hit =
                    annotatedArtists
                      .getStringAnnotations(offset, offset)
                      .firstOrNull { it.item.isNotBlank() }
                  if (hit != null) {
                    onArtistClick(hit.item)
                  }
                },
                onLongPress = { onArtistLongClick(fullArtistString) },
              )
            },
        )
      }
    }

    if (qualityText.isNotBlank()) {
      Spacer(Modifier.height(6.dp))
      val chipInteraction = remember { MutableInteractionSource() }
      val isHovered by chipInteraction.collectIsHoveredAsState()
      val isFocused by chipInteraction.collectIsFocusedAsState()
      Box(
        modifier =
          Modifier
            .then(
              if (isFocused) {
                Modifier.border(2.dp, colors.accent, SonanceStageTokens.shapes.tag).padding(2.dp)
              } else {
                Modifier
              }
            )
            .clip(SonanceStageTokens.shapes.tag)
            .background(if (isHovered) colors.elevated else colors.sleeve)
            .border(1.dp, if (isHovered) colors.borderStrong else colors.border, SonanceStageTokens.shapes.tag)
            .hoverable(chipInteraction, enabled = mediaMetadata != null)
            .focusable(interactionSource = chipInteraction)
            .clickable(
              enabled = mediaMetadata != null,
              interactionSource = chipInteraction,
              indication = null,
              role = Role.Button,
              onClick = onInspectSignal,
            )
            .padding(horizontal = 8.dp, vertical = 3.dp),
      ) {
        Text(
          text = qualityText,
          style = SonanceStageTokens.type.microTag,
          color = colors.inkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

internal fun buildConsolidatedSignalLine(
  qualityInfo: AudioQualityInfo?,
  dacDeviceState: DacDeviceState?,
  bluetoothTelemetry: BluetoothTelemetry,
  bluetoothDeviceName: String?,
  isCasting: Boolean,
  castDeviceName: String?,
  sleepTimerEnabled: Boolean,
  sleepTimerTimeLeft: Long,
  isCrossfading: Boolean,
  isAutomixing: Boolean,
  automixDebug: AutomixDebugInfo?,
  sliderPosition: Long?,
  effectivePosition: Long,
): String {
  val parts = mutableListOf<String>()

  when {
    dacDeviceState is DacDeviceState.Connected -> {
      val rate = dacDeviceState.capabilities.supportedSampleRates.maxOrNull() ?: 96_000
      val rateStr = if (rate >= 1000) "${rate / 1000} KHZ" else "$rate HZ"
      parts += "USB DAC $rateStr"
    }
    qualityInfo != null && qualityInfo.formattedText.isNotBlank() -> {
      parts +=
        qualityInfo.formattedText
          .replace("—", " ")
          .replace("•", " ")
          .replace(Regex("\\s{2,}"), " ")
          .trim()
          .uppercase()
    }
  }

  if (isCasting && !castDeviceName.isNullOrBlank()) {
    parts += "CAST ${castDeviceName.uppercase()}"
  } else if (bluetoothTelemetry.isConnected && bluetoothTelemetry.hasNamedCodec) {
    parts += "BT ${bluetoothTelemetry.codecName.uppercase()}"
  } else if (!bluetoothDeviceName.isNullOrBlank()) {
    parts += bluetoothDeviceName.uppercase()
  }

  val mixBeatMs = automixDebug?.outBpm?.takeIf { it > 0f }?.let { 60_000f / it } ?: 500f
  val mixBeatsLeft =
    automixDebug?.triggerTimeMs?.let {
      ceil((it - (sliderPosition ?: effectivePosition)) / mixBeatMs).toInt()
    }

  when {
    isCrossfading -> parts += if (isAutomixing) "AUTOMIX" else "CROSSFADE"
    mixBeatsLeft != null && mixBeatsLeft in 1..16 -> parts += "MIX IN $mixBeatsLeft"
  }

  if (sleepTimerEnabled) {
    parts += "SLEEP ${makeTimeString(sleepTimerTimeLeft.coerceAtLeast(0L))}"
  }

  return parts.joinToString("  ")
}

@Composable
internal fun StageFeedbackStrip(
  message: String?,
  isError: Boolean,
  reducedMotion: Boolean,
) {
  val colors = SonanceStageTokens.colors
  AnimatedVisibility(
    visible = message != null,
    enter = if (reducedMotion) EnterTransition.None else fadeIn() + expandVertically(),
    exit = if (reducedMotion) ExitTransition.None else fadeOut() + shrinkVertically(),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier =
        Modifier.fillMaxWidth()
          .padding(top = 8.dp)
          .clip(SonanceStageTokens.shapes.control)
          .background(if (isError) colors.error.copy(alpha = 0.14f) else colors.sleeve)
          .border(
            1.dp,
            if (isError) colors.error else colors.borderStrong,
            SonanceStageTokens.shapes.control,
          )
          .padding(horizontal = 12.dp, vertical = 7.dp)
          .semantics {
            liveRegion = if (isError) LiveRegionMode.Assertive else LiveRegionMode.Polite
          },
    ) {
      Icon(
        painter = painterResource(if (isError) R.drawable.error else R.drawable.check),
        contentDescription = null,
        tint = if (isError) colors.error else colors.accent,
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = message.orEmpty(),
        style = SonanceStageTokens.type.caption,
        color = colors.inkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
internal fun StageAutomixDiagnosticStrip(
  debugInfo: AutomixDebugInfo,
  currentPositionMs: Long,
) {
  val colors = SonanceStageTokens.colors
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(SonanceStageTokens.shapes.control)
        .background(colors.sleeve)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.control)
        .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(
      text = "AUTOMIX ${debugInfo.status}",
      style = SonanceStageTokens.type.microTag,
      color = colors.accent,
    )
    debugInfo.triggerTimeMs?.let { triggerMs ->
      val remainingS = ((triggerMs - currentPositionMs) / 1000L).coerceAtLeast(0L)
      Text(
        text =
          "TRIGGER ${makeTimeString(triggerMs)} (-${remainingS}S)" +
            (debugInfo.tempoRatio?.let { "  x%.3f".format(it) } ?: ""),
        style = SonanceStageTokens.type.numericTabular,
        color = colors.inkSecondary,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StageTimelineSection(
  sliderStyle: SliderStyle,
  squigglySlider: Boolean,
  effectivePosition: Long,
  duration: Long,
  sliderPosition: Long?,
  effectiveIsPlaying: Boolean,
  isListenTogetherGuest: Boolean,
  playerBackground: PlayerBackgroundStyle,
  useDarkTheme: Boolean,
  reducedMotion: Boolean,
  onSliderPositionChange: (Long?) -> Unit,
  onCommitSeek: (Long) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val safeDuration = if (duration == C.TIME_UNSET || duration < 0L) 0L else duration

  if (sliderStyle == SliderStyle.WAVY) {
    val sliderColors =
      PlayerSliderColors.getSliderColors(
        activeColor = colors.accent,
        playerBackground = playerBackground,
        useDarkTheme = useDarkTheme,
      )
    val value = (sliderPosition ?: effectivePosition).toFloat()
    val range = 0f..safeDuration.toFloat()
    val pendingSeekRef = remember { arrayOfNulls<Long>(1) }
    val finishSeek = {
      val targetSeek = pendingSeekRef[0] ?: sliderPosition
      pendingSeekRef[0] = null
      targetSeek?.let(onCommitSeek)
      onSliderPositionChange(null)
    }
    Column(modifier = Modifier.fillMaxWidth()) {
      if (squigglySlider) {
        SquigglySlider(
          value = value,
          valueRange = range,
          enabled = !isListenTogetherGuest && safeDuration > 0L,
          onValueChange = {
            if (!isListenTogetherGuest) {
              val target = it.toLong().coerceIn(0L, safeDuration)
              pendingSeekRef[0] = target
              onSliderPositionChange(target)
            }
          },
          onValueChangeFinished = { if (!isListenTogetherGuest) finishSeek() },
          colors = sliderColors,
          isPlaying = effectiveIsPlaying && !reducedMotion,
        )
      } else {
        WavySlider(
          value = value,
          valueRange = range,
          enabled = !isListenTogetherGuest && safeDuration > 0L,
          onValueChange = {
            if (!isListenTogetherGuest) {
              val target = it.toLong().coerceIn(0L, safeDuration)
              pendingSeekRef[0] = target
              onSliderPositionChange(target)
            }
          },
          onValueChangeFinished = { if (!isListenTogetherGuest) finishSeek() },
          colors = sliderColors,
          isPlaying = effectiveIsPlaying && !reducedMotion,
        )
      }
      StageTimecodeRow(
        positionMs = sliderPosition ?: effectivePosition,
        durationMs = safeDuration,
        isDragging = sliderPosition != null,
      )
    }
    return
  }

  val haptics = LocalHapticFeedback.current
  val density = LocalDensity.current
  var isDragging by remember { mutableStateOf(false) }
  var dragProgress by remember { mutableFloatStateOf(0f) }
  var verticalPullPx by remember { mutableFloatStateOf(0f) }
  val activeBrush = stageDeckTrackBrush(colors.accent)

  val currentFraction =
    when {
      isDragging -> dragProgress
      safeDuration > 0L -> ((sliderPosition ?: effectivePosition).toFloat() / safeDuration).coerceIn(0f, 1f)
      else -> 0f
    }

  val scrubRate =
    when {
      verticalPullPx < -70f * density.density -> 0.25f
      verticalPullPx < -30f * density.density -> 0.5f
      else -> 1.0f
    }

  val trackHeight by
    animateDpAsState(
      targetValue = if (isDragging) 8.dp else 5.dp,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "stageTrackHeight",
    )
  val thumbSize by
    animateDpAsState(
      targetValue = if (isDragging) 18.dp else 13.dp,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "stageThumbSize",
    )

  Column(modifier = Modifier.fillMaxWidth()) {
    BoxWithConstraints(
      contentAlignment = Alignment.CenterStart,
      modifier = Modifier.fillMaxWidth().height(36.dp),
    ) {
      val widthPx = constraints.maxWidth.toFloat()

      if (isDragging && safeDuration > 0L) {
        val previewMs = (currentFraction * safeDuration).toLong()
        val remainingMs = (safeDuration - previewMs).coerceAtLeast(0L)
        val capsuleWidthPx = with(density) { 140.dp.toPx() }
        val clampedX =
          (currentFraction * widthPx - capsuleWidthPx / 2f).coerceIn(
            0f,
            (widthPx - capsuleWidthPx).coerceAtLeast(0f),
          )

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier =
            Modifier.offset { IntOffset(clampedX.roundToInt(), -36.dp.roundToPx()) }
              .clip(SonanceStageTokens.shapes.tag)
              .background(colors.elevated)
              .border(1.dp, colors.accent, SonanceStageTokens.shapes.tag)
              .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
          Text(
            text = makeTimeString(previewMs),
            style = SonanceStageTokens.type.numericTabular,
            color = colors.inkPrimary,
          )
          Text(
            text = "${scrubRate}x",
            style = SonanceStageTokens.type.microTag,
            color = colors.accent,
          )
          Text(
            text = "-${makeTimeString(remainingMs)}",
            style = SonanceStageTokens.type.numericTabular,
            color = colors.inkSecondary,
          )
        }
      }

      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(28.dp)
            .drawBehind {
              val centerY = size.height / 2f
              val barH = trackHeight.toPx()
              val barTop = centerY - barH / 2f

              drawRect(
                color = colors.border,
                topLeft = Offset(0f, barTop),
                size = Size(size.width, barH),
              )

              if (currentFraction > 0f) {
                drawRect(
                  brush = activeBrush,
                  topLeft = Offset(0f, barTop),
                  size = Size(size.width * currentFraction, barH),
                )
              }
            }
      )

      Box(
        modifier =
          Modifier.offset {
              val thumbPx = thumbSize.toPx()
              val x = (currentFraction * widthPx - thumbPx / 2f).roundToInt()
              IntOffset(x.coerceIn(0, (widthPx - thumbPx).roundToInt().coerceAtLeast(0)), 0)
            }
            .size(thumbSize)
            .clip(CircleShape)
            .background(colors.accent)
            .border(2.dp, colors.onAccent, CircleShape)
      )

      Box(
        modifier =
          Modifier.fillMaxSize()
            .then(
              if (!isListenTogetherGuest && safeDuration > 0L) {
                Modifier.pointerInput(safeDuration) {
                    detectTapGestures { offset ->
                      if (widthPx > 0f) {
                        val targetFraction = (offset.x / widthPx).coerceIn(0f, 1f)
                        onCommitSeek((targetFraction * safeDuration).toLong())
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      }
                    }
                  }
                  .pointerInput(safeDuration) {
                    detectDragGestures(
                      onDragStart = { offset ->
                        isDragging = true
                        dragProgress = (offset.x / widthPx).coerceIn(0f, 1f)
                        verticalPullPx = 0f
                        onSliderPositionChange((dragProgress * safeDuration).toLong())
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                      },
                      onDragEnd = {
                        isDragging = false
                        onCommitSeek((dragProgress * safeDuration).toLong())
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      },
                      onDragCancel = {
                        isDragging = false
                        onSliderPositionChange(null)
                      },
                    ) { change, dragAmount ->
                      change.consume()
                      verticalPullPx += dragAmount.y
                      val delta = (dragAmount.x / widthPx) * scrubRate
                      dragProgress = (dragProgress + delta).coerceIn(0f, 1f)
                      onSliderPositionChange((dragProgress * safeDuration).toLong())
                    }
                  }
              } else {
                Modifier
              }
            )
      )
    }

    Spacer(Modifier.height(4.dp))

    val displayPos =
      if (isDragging && safeDuration > 0L) (dragProgress * safeDuration).toLong()
      else (sliderPosition ?: effectivePosition)
    StageTimecodeRow(
      positionMs = displayPos,
      durationMs = safeDuration,
      isDragging = isDragging,
    )
  }
}

@Composable
private fun StageTimecodeRow(
  positionMs: Long,
  durationMs: Long,
  isDragging: Boolean,
) {
  val colors = SonanceStageTokens.colors
  val remainingMs = if (durationMs > 0L) (durationMs - positionMs).coerceAtLeast(0L) else 0L
  Row(
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Text(
      text = makeTimeString(positionMs),
      style = SonanceStageTokens.type.numericTabular,
      color = if (isDragging) colors.accent else colors.inkPrimary,
    )

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      if (durationMs > 0L) {
        Text(
          text = "-${makeTimeString(remainingMs)}",
          style = SonanceStageTokens.type.numericTabular,
          color = colors.inkSecondary,
        )
        Text(
          text = "/",
          style = SonanceStageTokens.type.caption,
          color = colors.inkMuted,
        )
        Text(
          text = makeTimeString(durationMs),
          style = SonanceStageTokens.type.numericTabular,
          color = colors.inkSecondary,
        )
      } else {
        Text(
          text = "00:00",
          style = SonanceStageTokens.type.numericTabular,
          color = colors.inkMuted,
        )
      }
    }
  }
}

@Composable
internal fun StageTransportConsole(
  playerConnection: PlayerConnection,
  castHandler: CastConnectionHandler?,
  playbackState: Int,
  effectiveIsPlaying: Boolean,
  isCasting: Boolean,
  castIsPlaying: Boolean,
  isListenTogetherGuest: Boolean,
  isMuted: Boolean,
  hasTrack: Boolean,
  canSkipPrevious: Boolean,
  canSkipNext: Boolean,
  shuffleModeEnabled: Boolean,
  repeatMode: Int,
  showSeekButtons: Boolean,
  seekButtonsEnabled: Boolean,
  sleepTimerEnabled: Boolean,
  sleepTimerTimeLeft: Long,
  reducedMotion: Boolean,
  onSeekBy: (Long) -> Unit,
  onShowSleepTimerDialog: () -> Unit,
  @Suppress("UNUSED_PARAMETER") onFeedback: (String) -> Unit = {},
) {
  val haptics = LocalHapticFeedback.current

  val prevInteraction = remember { MutableInteractionSource() }
  val isPrevPressed by prevInteraction.collectIsPressedAsState()
  var prevLongPressFired by remember { mutableStateOf(false) }

  LaunchedEffect(isPrevPressed) {
    if (isPrevPressed) {
      prevLongPressFired = false
      delay(1000L)
      prevLongPressFired = true
      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
      playerConnection.skipToPreviousItem()
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
    val isUltraCompact = maxWidth < 330.dp
    val isNarrow = maxWidth < 385.dp
    val keyHeight = if (isUltraCompact) 38.dp else if (isNarrow) 42.dp else 44.dp
    val primarySize = if (isUltraCompact) 46.dp else if (isNarrow) 52.dp else 56.dp
    val skipSize = if (isUltraCompact) 38.dp else if (isNarrow) 42.dp else 44.dp
    val utilitySize = if (isUltraCompact) 34.dp else if (isNarrow) 38.dp else 40.dp

    Row(
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth(),
    ) {
      if (showSeekButtons) {
        StageTransportKey(
          iconRes = R.drawable.ic_replay_10,
          contentDescription = stringResource(R.string.seek_back_ten_seconds),
          width = utilitySize,
          height = keyHeight,
          enabled = hasTrack && seekButtonsEnabled,
          disabledReason = "Seek tidak tersedia untuk siaran ini",
          isActive = false,
          isPrimaryActuator = false,
          reducedMotion = reducedMotion,
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            onSeekBy(-10_000L)
          },
        )
      } else {
        StageTransportKey(
          iconRes = R.drawable.shuffle,
          contentDescription = stringResource(R.string.shuffle),
          width = utilitySize,
          height = keyHeight,
          enabled = hasTrack && !isListenTogetherGuest,
          disabledReason = if (isListenTogetherGuest) "Sinkronisasi tamu aktif" else "Antrean kosong",
          isActive = shuffleModeEnabled,
          isPrimaryActuator = false,
          reducedMotion = reducedMotion,
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            val next = !shuffleModeEnabled
            playerConnection.player.shuffleModeEnabled = next
          },
        )
      }

      StageTransportKey(
        iconRes = R.drawable.skip_previous,
        contentDescription = "Previous track",
        width = skipSize,
        height = keyHeight,
        enabled = hasTrack && canSkipPrevious && !isListenTogetherGuest,
        disabledReason = if (isListenTogetherGuest) "Sinkronisasi tamu aktif" else "Tidak ada lagu sebelumnya",
        isActive = false,
        isPrimaryActuator = false,
        reducedMotion = reducedMotion,
        interactionSource = prevInteraction,
        shape = CircleShape,
        onClick = {
          haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
          if (prevLongPressFired) prevLongPressFired = false
          else playerConnection.seekToPrevious()
        },
      )

      StagePrimaryPlayOrb(
        size = primarySize,
        enabled = hasTrack,
        disabledReason = if (!hasTrack) "Tidak ada lagu dimuat" else null,
        isPlaying = effectiveIsPlaying,
        isListenTogetherGuest = isListenTogetherGuest,
        isMuted = isMuted,
        isEnded = playbackState == Player.STATE_ENDED,
        reducedMotion = reducedMotion,
        onClick = {
          haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
          handleTransportPlayPause(
            isListenTogetherGuest = isListenTogetherGuest,
            isCasting = isCasting,
            castIsPlaying = castIsPlaying,
            castHandler = castHandler,
            playbackState = playbackState,
            playerConnection = playerConnection,
          )
        },
      )

      StageTransportKey(
        iconRes = R.drawable.skip_next,
        contentDescription = "Next track",
        width = skipSize,
        height = keyHeight,
        enabled = hasTrack && canSkipNext && !isListenTogetherGuest,
        disabledReason = if (isListenTogetherGuest) "Sinkronisasi tamu aktif" else "Tidak ada lagu berikutnya",
        isActive = false,
        isPrimaryActuator = false,
        reducedMotion = reducedMotion,
        shape = CircleShape,
        onClick = {
          haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
          playerConnection.seekToNext()
        },
      )

      if (showSeekButtons) {
        StageTransportKey(
          iconRes = R.drawable.ic_forward_10,
          contentDescription = stringResource(R.string.seek_forward_ten_seconds),
          width = utilitySize,
          height = keyHeight,
          enabled = hasTrack && seekButtonsEnabled,
          disabledReason = "Seek tidak tersedia untuk siaran ini",
          isActive = false,
          isPrimaryActuator = false,
          reducedMotion = reducedMotion,
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            onSeekBy(10_000L)
          },
        )
      } else {
        StageTransportKey(
          iconRes =
            if (repeatMode == Player.REPEAT_MODE_ONE) R.drawable.repeat_one else R.drawable.repeat,
          contentDescription = stringResource(R.string.repeat),
          width = utilitySize,
          height = keyHeight,
          enabled = hasTrack && !isListenTogetherGuest,
          disabledReason = if (isListenTogetherGuest) "Sinkronisasi tamu aktif" else "Antrean kosong",
          isActive = repeatMode != Player.REPEAT_MODE_OFF,
          isPrimaryActuator = false,
          reducedMotion = reducedMotion,
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            playerConnection.player.toggleRepeatMode()
          },
        )
      }
    }
  }
}

@Composable
private fun StagePrimaryPlayOrb(
  size: Dp,
  enabled: Boolean,
  disabledReason: String?,
  isPlaying: Boolean,
  isListenTogetherGuest: Boolean,
  isMuted: Boolean,
  isEnded: Boolean,
  reducedMotion: Boolean,
  onClick: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val buttonsStyle = LocalPlayerButtonsStyle.current
  val orbAccent = resolveStageButtonAccent(buttonsStyle)
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue =
        when {
          !enabled -> 1f
          isPressed -> 0.88f
          isHovered -> 1.07f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.springExpressive(reducedMotion),
      label = "stagePlayOrbScale",
    )

  val cornerRadius by
    animateDpAsState(
      targetValue = if (isPlaying && enabled) 18.dp else size / 2,
      animationSpec = SonanceStageTokens.motion.springExpressive(reducedMotion),
      label = "stagePlayOrbCorner",
    )
  val orbShape = RoundedCornerShape(cornerRadius)

  val containerColor by
    animateColorAsState(
      targetValue =
        when {
          !enabled -> colors.disabledSurface
          buttonsStyle == PlayerButtonsStyle.DEFAULT ||
            buttonsStyle == PlayerButtonsStyle.MINIMAL ->
            when {
              isPlaying -> orbAccent
              isHovered -> orbAccent.copy(alpha = 0.88f)
              else -> colors.inkPrimary
            }
          isPlaying -> orbAccent
          isHovered -> orbAccent.copy(alpha = 0.84f)
          else -> orbAccent.copy(alpha = 0.94f)
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "stagePlayOrbBg",
    )

  val contentColor =
    if (!enabled) {
      colors.disabledInk
    } else {
      contrastIconTintForButton(containerColor, colors.canvas)
    }

  val label =
    when {
      isListenTogetherGuest -> stringResource(if (isMuted) R.string.unmute else R.string.mute)
      isPlaying -> stringResource(R.string.pause)
      else -> stringResource(R.string.play)
    }

  val iconRes =
    when {
      isListenTogetherGuest -> if (isMuted) R.drawable.volume_off else R.drawable.volume_up
      isEnded -> R.drawable.replay
      isPlaying -> R.drawable.pause
      else -> R.drawable.play
    }

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(size)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .then(
          if (isFocused) {
            Modifier.border(2.5.dp, colors.accent, orbShape).padding(3.dp)
          } else {
            Modifier
          }
        )
        .alpha(if (enabled) 1f else 0.56f)
        .clip(orbShape)
        .background(containerColor)
        .hoverable(interactionSource, enabled = enabled)
        .focusable(enabled = enabled, interactionSource = interactionSource)
        .onPreviewKeyEvent { keyEvent ->
          if (
            enabled &&
              keyEvent.type == KeyEventType.KeyUp &&
              (keyEvent.key == Key.Enter || keyEvent.key == Key.Spacebar)
          ) {
            onClick()
            true
          } else {
            false
          }
        }
        .semantics {
          contentDescription = label
          if (!enabled) {
            disabled()
            if (!disabledReason.isNullOrBlank()) {
              stateDescription = disabledReason
            }
          }
        }
        .clickable(
          enabled = enabled,
          interactionSource = interactionSource,
          indication = null,
          role = Role.Button,
          onClick = onClick,
        ),
  ) {
    if (!isListenTogetherGuest && !isEnded) {
      StageMorphPlayPauseGlyph(
        isPlaying = isPlaying,
        color = contentColor,
        reducedMotion = reducedMotion,
        modifier = Modifier.size(26.dp),
      )
    } else {
      AnimatedContent(
        targetState = iconRes,
        transitionSpec = {
          if (reducedMotion) EnterTransition.None togetherWith ExitTransition.None
          else (scaleIn(initialScale = 0.65f, animationSpec = SonanceStageTokens.motion.springExpressive(false)) +
            fadeIn(SonanceStageTokens.motion.spec(150, false))) togetherWith
            (scaleOut(targetScale = 0.65f, animationSpec = SonanceStageTokens.motion.spec(110, false)) +
              fadeOut(SonanceStageTokens.motion.spec(110, false)))
        },
        label = "stagePlayOrbIcon",
      ) { targetIcon ->
        Icon(
          painter = painterResource(targetIcon),
          contentDescription = null,
          tint = contentColor,
          modifier = Modifier.size(28.dp),
        )
      }
    }
  }
}

@Composable
internal fun PlayerSleepTimerDialog(
  sleepTimerMinutes: Float,
  onMinutesChange: (Float) -> Unit,
  onStartMinutes: (Int) -> Unit,
  onStartEndOfSong: () -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = SonanceStageTokens.shapes.stageHero,
      color = colors.elevated,
      border = BorderStroke(1.dp, colors.borderStrong),
      shadowElevation = 14.dp,
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 24.dp)
          .onPreviewKeyEvent { keyEvent ->
            if (keyEvent.type == KeyEventType.KeyUp && keyEvent.key == Key.Escape) {
              onDismiss()
              true
            } else {
              false
            }
          },
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Icon(
          painter = painterResource(R.drawable.bedtime),
          contentDescription = null,
          tint = colors.accent,
          modifier = Modifier.size(26.dp),
        )
        Text(
          text = stringResource(R.string.sleep_timer),
          style = SonanceStageTokens.type.stageHeadline,
          color = colors.inkPrimary,
        )
        Text(
          text =
            pluralStringResource(
              R.plurals.minute,
              sleepTimerMinutes.roundToInt(),
              sleepTimerMinutes.roundToInt(),
            ),
          style = SonanceStageTokens.type.numericTabular.copy(fontSize = 18.sp),
          color = colors.accent,
        )
        Slider(
          value = sleepTimerMinutes,
          onValueChange = onMinutesChange,
          valueRange = 5f..120f,
          steps = (120 - 5) / 5 - 1,
          colors =
            SliderDefaults.colors(
              thumbColor = colors.accent,
              activeTrackColor = colors.accent,
              inactiveTrackColor = colors.border,
            ),
        )
        StageActionButton(
          label = stringResource(R.string.end_of_song),
          onClick = onStartEndOfSong,
          tone = StageButtonTone.Secondary,
          fillWidth = true,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          StageActionButton(
            label = stringResource(android.R.string.cancel),
            onClick = onDismiss,
            tone = StageButtonTone.Ghost,
            modifier = Modifier.weight(1f),
          )
          StageActionButton(
            label = stringResource(android.R.string.ok),
            onClick = { onStartMinutes(sleepTimerMinutes.roundToInt()) },
            tone = StageButtonTone.Primary,
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }
}
