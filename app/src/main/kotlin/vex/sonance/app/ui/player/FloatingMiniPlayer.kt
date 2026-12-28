package vex.sonance.app.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import vex.sonance.app.LocalListenTogetherManager
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.PlayerButtonsStyle
import vex.sonance.app.constants.PlayerButtonsStyleKey
import vex.sonance.app.constants.SwipeSensitivityKey
import vex.sonance.app.constants.SwipeThumbnailKey
import vex.sonance.app.extensions.togglePlayPause
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.utils.rememberPreference

/**
 * Compact Listening Stage mini-player dock hosted inside the floating navigation bar or pill
 * container.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FloatingMiniPlayer(
  isInline: Boolean,
  contentColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  onVerticalExpandDelta: ((Float) -> Unit)? = null,
  onVerticalExpandEnd: ((Float) -> Unit)? = null,
  onDismiss: (() -> Unit)? = null,
) {
  val colors = SonanceStageTokens.colors
  val context = LocalContext.current
  val haptics = LocalHapticFeedback.current
  val reducedMotion = rememberPlayerReducedMotion(context)
  val playerConnection = LocalPlayerConnection.current ?: return
  val morphCoordinator = LocalPlayerMorphCoordinator.current

  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
  val isPlaying by playerConnection.isPlaying.collectAsStateWithLifecycle()
  val playbackState by playerConnection.playbackState.collectAsStateWithLifecycle()
  val canSkipPrevious by playerConnection.canSkipPrevious.collectAsStateWithLifecycle()
  val canSkipNext by playerConnection.canSkipNext.collectAsStateWithLifecycle()
  val shuffleModeEnabled by playerConnection.shuffleModeEnabled.collectAsStateWithLifecycle()
  val error by playerConnection.error.collectAsStateWithLifecycle()
  val isMuted by playerConnection.isMuted.collectAsStateWithLifecycle()
  val currentSong by playerConnection.currentSong.collectAsStateWithLifecycle(initialValue = null)
  val playerButtonsStyle by rememberEnumPreference(PlayerButtonsStyleKey, PlayerButtonsStyle.DEFAULT)
  val buttonAccent = resolveStageButtonAccent(playerButtonsStyle)
  val isMinimalStyle = playerButtonsStyle == PlayerButtonsStyle.MINIMAL
  val isTintedStyle =
    playerButtonsStyle == PlayerButtonsStyle.PRIMARY ||
      playerButtonsStyle == PlayerButtonsStyle.TERTIARY
  val isCapsuleMode = false
  val isLiked = currentSong?.song?.liked == true

  val castHandler =
    remember(playerConnection) {
      runCatching { playerConnection.service.castConnectionHandler }.getOrNull()
    }
  val isCasting by
    castHandler?.isCasting?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }
  val castIsPlaying by
    castHandler?.castIsPlaying?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }
  val castPosition by
    castHandler?.castPosition?.collectAsStateWithLifecycle() ?: remember { mutableLongStateOf(0L) }
  val castDuration by
    castHandler?.castDuration?.collectAsStateWithLifecycle() ?: remember { mutableLongStateOf(0L) }

  val effectiveIsPlaying = if (isCasting) castIsPlaying else isPlaying
  val isBuffering = !isCasting && playbackState == Player.STATE_BUFFERING

  val swipeSensitivity by rememberPreference(SwipeSensitivityKey, 0.73f)
  val swipeThumbnailPref by rememberPreference(SwipeThumbnailKey, true)
  val listenTogetherManager = LocalListenTogetherManager.current
  val isListenTogetherGuest =
    listenTogetherManager?.let { it.isInRoom && !it.isHost } ?: false
  val swipeEnabled = swipeThumbnailPref && !isListenTogetherGuest && mediaMetadata != null

  val layoutDirection = LocalLayoutDirection.current
  val density = LocalDensity.current
  val coroutineScope = rememberCoroutineScope()
  val offsetXAnimatable = remember { Animatable(0f) }
  val offsetYAnimatable = remember { Animatable(0f) }
  val dismissThresholdPx = remember(density) { with(density) { 42.dp.toPx() } }
  val maxDownDragPx = remember(density) { with(density) { 88.dp.toPx() } }
  LaunchedEffect(mediaMetadata?.id) {
    offsetYAnimatable.snapTo(0f)
  }
  val swipeResetSpec = remember(reducedMotion) {
    if (reducedMotion) snap()
    else spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
  }
  val autoSwipeThreshold =
    remember(swipeSensitivity) {
      (600 / (1f + exp(-(-11.44748 * swipeSensitivity + 9.04945)))).roundToInt()
    }

  var liveProgress by remember { mutableFloatStateOf(0f) }
  LaunchedEffect(effectiveIsPlaying, isCasting, castPosition, castDuration, mediaMetadata?.id) {
    if (isCasting) {
      liveProgress =
        if (castDuration > 0L) (castPosition.toFloat() / castDuration.toFloat()).coerceIn(0f, 1f)
        else 0f
      return@LaunchedEffect
    }
    while (isActive) {
      val dur =
        playerConnection.player.duration.takeIf { it > 0L }
          ?: ((mediaMetadata?.duration ?: 0) * 1000L)
      val pos = playerConnection.player.currentPosition.coerceAtLeast(0L)
      liveProgress = if (dur > 0L) (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f
      if (!effectiveIsPlaying) break
      delay(400L)
    }
  }

  val currentItem = playerConnection.player.currentMediaItem
  val resolvedTitle =
    mediaMetadata?.title?.takeIf { it.isNotBlank() }
      ?: currentItem?.mediaMetadata?.title?.toString()?.takeIf { it.isNotBlank() }
      ?: currentItem?.mediaMetadata?.displayTitle?.toString()?.takeIf { it.isNotBlank() }
      ?: ""
  val resolvedArtist =
    mediaMetadata?.artists?.joinToString { it.name }?.takeIf { it.isNotBlank() }
      ?: currentItem?.mediaMetadata?.artist?.toString()?.takeIf { it.isNotBlank() }
      ?: currentItem?.mediaMetadata?.albumArtist?.toString()?.takeIf { it.isNotBlank() }
      ?: ""
  val resolvedArtwork =
    mediaMetadata?.thumbnailUrl?.takeIf { it.isNotBlank() }
      ?: currentItem?.mediaMetadata?.artworkUri?.toString()
      ?: currentItem?.mediaMetadata?.extras?.getString("artwork_uri")

  val isEmptyDeck = resolvedTitle.isBlank() && currentItem == null

  val effectiveInk =
    if (contentColor.isSpecified && contentColor != Color.Transparent) {
      contentColor
    } else {
      colors.inkPrimary
    }
  val isLightHost = effectiveInk.luminance() < 0.45f
  val secondaryInk =
    if (isLightHost) effectiveInk.copy(alpha = 0.68f) else colors.inkSecondary
  val hairlineColor =
    if (isLightHost) effectiveInk.copy(alpha = 0.22f) else colors.border
  val keycapBg =
    if (isLightHost) {
      if (!colors.isDark) colors.sleeve else Color(0xFF0E1014).copy(alpha = 0.12f)
    } else {
      if (colors.isDark) colors.sleeve else Color(0xFF18181F)
    }
  val playButtonBackdrop = if (isLightHost) Color(0xFFF6F6FA) else colors.dock

  val rowInteractionSource = remember { MutableInteractionSource() }
  val isRowPressed by rowInteractionSource.collectIsPressedAsState()
  val isRowHovered by rowInteractionSource.collectIsHoveredAsState()
  val isRowFocused by rowInteractionSource.collectIsFocusedAsState()

  val pressScale by
    animateFloatAsState(
      targetValue = if (isRowPressed && !reducedMotion) 0.98f else 1f,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "stageFloatingMiniScale",
    )

  var actionFeedback by remember { mutableStateOf<String?>(null) }
  LaunchedEffect(actionFeedback) {
    if (actionFeedback != null) {
      delay(1400L)
      actionFeedback = null
    }
  }

  val shapeSpec = SonanceStageTokens.motion.springSnappy<androidx.compose.ui.unit.Dp>(reducedMotion)
  val artSize by
    animateDpAsState(
      targetValue = if (isInline) 34.dp else 40.dp,
      animationSpec = shapeSpec,
      label = "floatingMiniArtSize",
    )
  val artCornerDp = artSize / 2f
  val artShape = CircleShape
  val keySize by
    animateDpAsState(
      targetValue = if (isInline) 34.dp else 38.dp,
      animationSpec = shapeSpec,
      label = "floatingMiniKeySize",
    )
  val horizontalPad by
    animateDpAsState(
      targetValue = if (isInline) 8.dp else 10.dp,
      animationSpec = shapeSpec,
      label = "floatingMiniPadH",
    )
  val verticalPad by
    animateDpAsState(
      targetValue = if (isInline) 4.dp else 6.dp,
      animationSpec = shapeSpec,
      label = "floatingMiniPadV",
    )
  val artTextGap by
    animateDpAsState(
      targetValue = if (isInline) 8.dp else 10.dp,
      animationSpec = shapeSpec,
      label = "floatingMiniArtGap",
    )
  val isActivelyScrolling = morphCoordinator?.isActivelyScrolling ?: false
  val activeBrush = stageDeckTrackBrush(colors.accent)

  var isQuickControlsMode by remember { mutableStateOf(false) }
  LaunchedEffect(isQuickControlsMode) {
    if (isQuickControlsMode) {
      delay(4500L)
      isQuickControlsMode = false
    }
  }
  LaunchedEffect(isEmptyDeck, morphCoordinator?.sheetProgress) {
    if (isEmptyDeck || (morphCoordinator?.sheetProgress ?: 0f) > 0.04f) {
      isQuickControlsMode = false
    }
  }

  val dragX = offsetXAnimatable.value
  val dragFrac = (abs(dragX) / 220f).coerceIn(0f, 1f)
  val cardTiltDeg = if (reducedMotion) 0f else (dragX / 80f).coerceIn(-3.2f, 3.2f)
  val cardDragScaleX = if (reducedMotion) 1f else 1f + 0.025f * dragFrac
  val cardDragScaleY = if (reducedMotion) 1f else 1f - 0.04f * dragFrac
  val bridgeActive = morphCoordinator?.isArtworkBridgeActive(reducedMotion) == true
  val miniArtVisibilityAlpha =
    if (bridgeActive) (1f - (morphCoordinator?.sheetProgress ?: 0f) * 14f).coerceIn(0f, 1f)
    else 1f

  val deckLabel =
    when {
      error != null -> "ERR"
      isEmptyDeck -> "IDLE"
      isCasting -> "CAST"
      effectiveIsPlaying -> "PLAY"
      else -> "PAUSED"
    }

  val rowBorderColor =
    when {
      isRowFocused || isQuickControlsMode -> colors.accent.copy(alpha = 0.78f)
      error != null -> colors.error.copy(alpha = 0.78f)
      isRowHovered -> colors.borderStrong
      else -> Color.Transparent
    }

  val miniShape = RoundedCornerShape(if (isInline) 28.dp else 24.dp)

  Box(
    contentAlignment = Alignment.CenterStart,
    modifier =
      Modifier.onGloballyPositioned { coords ->
          morphCoordinator?.updateMiniCard(coords, if (isInline) 28f else 24f)
        }
        .graphicsLayer {
          val dragY = offsetYAnimatable.value.coerceAtLeast(0f)
          val dismissAlpha =
            if (dragY <= 0f) 1f
            else (1f - (dragY / maxDownDragPx) * 0.72f).coerceIn(0.25f, 1f)
          scaleX = pressScale * cardDragScaleX
          scaleY = pressScale * cardDragScaleY
          rotationZ = cardTiltDeg
          translationY = dragY
          alpha = dismissAlpha
        }
        .then(modifier)
        .clip(miniShape)
        .then(
          if (rowBorderColor != Color.Transparent) {
            Modifier.border(
              1.5.dp,
              rowBorderColor,
              miniShape,
            )
          } else {
            Modifier
          }
        )
        .drawBehind {
          if (isInline) return@drawBehind
          val railHeight = 2.5.dp.toPx()
          val horizontalInset = 20.dp.toPx()
          val trackWidth = (size.width - horizontalInset * 2f).coerceAtLeast(0f)
          if (trackWidth <= 0f) return@drawBehind
          val y = size.height - railHeight - 2.dp.toPx()
          val cap = CornerRadius(railHeight / 2f, railHeight / 2f)
          drawRoundRect(
            color = hairlineColor.copy(alpha = 0.45f),
            topLeft = Offset(horizontalInset, y),
            size = Size(trackWidth, railHeight),
            cornerRadius = cap,
          )
          when {
            error != null -> {
              drawRoundRect(
                color = colors.error,
                topLeft = Offset(horizontalInset, y),
                size = Size(trackWidth, railHeight),
                cornerRadius = cap,
              )
            }
            isBuffering -> {
              drawRoundRect(
                color = colors.accent.copy(alpha = 0.65f),
                topLeft = Offset(horizontalInset + trackWidth * 0.25f, y),
                size = Size(trackWidth * 0.5f, railHeight),
                cornerRadius = cap,
              )
            }
            liveProgress > 0f -> {
              drawRoundRect(
                brush = activeBrush,
                topLeft = Offset(horizontalInset, y),
                size = Size(trackWidth * liveProgress, railHeight),
                cornerRadius = cap,
              )
            }
          }
        }
        .then(
          if ((onVerticalExpandDelta != null && onVerticalExpandEnd != null) || onDismiss != null) {
            Modifier.pointerInput(onVerticalExpandDelta, onVerticalExpandEnd, onDismiss) {
              val velocityTracker = VelocityTracker()
              var totalPullUp = 0f
              var dragYAccum = 0f
              var activeMode = 0
              detectVerticalDragGestures(
                onDragStart = {
                  velocityTracker.resetTracking()
                  totalPullUp = 0f
                  dragYAccum = offsetYAnimatable.value.coerceAtLeast(0f)
                  activeMode = 0
                },
                onVerticalDrag = { change, dragAmount ->
                  velocityTracker.addPointerInputChange(change)
                  if (activeMode == 0) {
                    activeMode =
                      when {
                        dragAmount < 0f && onVerticalExpandDelta != null -> 1
                        dragAmount > 0f && onDismiss != null -> -1
                        else -> 0
                      }
                  }
                  when (activeMode) {
                    1 -> {
                      totalPullUp -= dragAmount
                      if (totalPullUp > 0f || dragAmount < 0f) {
                        onVerticalExpandDelta?.invoke(dragAmount)
                      } else if (onDismiss != null) {
                        activeMode = -1
                        onVerticalExpandEnd?.invoke(0f)
                      }
                    }
                    -1 -> {
                      change.consume()
                      dragYAccum = (dragYAccum + dragAmount).coerceIn(0f, maxDownDragPx)
                      val targetY = dragYAccum
                      coroutineScope.launch { offsetYAnimatable.snapTo(targetY) }
                      if (targetY == 0f && dragAmount < 0f && onVerticalExpandDelta != null) {
                        activeMode = 1
                      }
                    }
                  }
                },
                onDragEnd = {
                  val velocityY = velocityTracker.calculateVelocity().y
                  when (activeMode) {
                    1 -> onVerticalExpandEnd?.invoke(-velocityY)
                    -1 -> {
                      val currentOffsetY = dragYAccum
                      val dismissCallback = onDismiss
                      val shouldDismiss =
                        dismissCallback != null && (currentOffsetY >= dismissThresholdPx || velocityY >= 320f)
                      coroutineScope.launch {
                        if (shouldDismiss && dismissCallback != null) {
                          haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                          offsetYAnimatable.animateTo(
                            targetValue = maxDownDragPx,
                            animationSpec = if (reducedMotion) snap() else tween(durationMillis = 120),
                          )
                          dismissCallback()
                          offsetYAnimatable.snapTo(0f)
                        } else {
                          offsetYAnimatable.animateTo(0f, swipeResetSpec)
                        }
                      }
                    }
                  }
                  activeMode = 0
                },
                onDragCancel = {
                  when (activeMode) {
                    1 -> onVerticalExpandEnd?.invoke(0f)
                    -1 -> coroutineScope.launch { offsetYAnimatable.animateTo(0f, swipeResetSpec) }
                  }
                  activeMode = 0
                },
              )
            }
          } else {
            Modifier
          }
        )
        .miniPlayerHorizontalSwipe(
          enabled = swipeEnabled,
          layoutDirection = layoutDirection,
          offsetXAnimatable = offsetXAnimatable,
          animationSpec = swipeResetSpec,
          swipeSensitivity = swipeSensitivity,
          autoSwipeThreshold = autoSwipeThreshold,
          coroutineScope = coroutineScope,
          playerConnection = playerConnection,
        ),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.fillMaxWidth()
          .animateContentSize(SonanceStageTokens.motion.springSnappy(reducedMotion))
          .offset { IntOffset(offsetXAnimatable.value.roundToInt(), 0) }
          .hoverable(rowInteractionSource)
          .focusable(interactionSource = rowInteractionSource)
          .onPreviewKeyEvent { keyEvent ->
            if (
              keyEvent.type == KeyEventType.KeyUp &&
                (keyEvent.key == Key.Enter || keyEvent.key == Key.Spacebar)
            ) {
              onClick()
              true
            } else {
              false
            }
          }
          .combinedClickable(
            interactionSource = rowInteractionSource,
            indication = null,
            role = Role.Button,
            onClickLabel = stringResource(R.string.play),
            onClick = {
              haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              if (isQuickControlsMode) {
                isQuickControlsMode = false
              } else {
                onClick()
              }
            },
            onLongClick = {
              if (!isEmptyDeck) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                isQuickControlsMode = !isQuickControlsMode
              }
            },
          )
          .padding(horizontal = horizontalPad, vertical = verticalPad),
    ) {
      val showInlineRing = isInline && !isEmptyDeck && miniArtVisibilityAlpha > 0.2f
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(artSize)
            .onGloballyPositioned { coords -> morphCoordinator?.updateMiniArt(coords, artCornerDp.value) }
            .drawBehind {
              if (showInlineRing) {
                val strokePx = 2.dp.toPx()
                val ringRadius = (size.minDimension - strokePx) / 2f
                val arcSize = Size(ringRadius * 2f, ringRadius * 2f)
                val arcTopLeft = Offset(center.x - ringRadius, center.y - ringRadius)
                drawCircle(
                  color = hairlineColor.copy(alpha = 0.45f),
                  radius = ringRadius,
                  style = Stroke(width = strokePx),
                )
                if (liveProgress > 0f) {
                  drawArc(
                    color = colors.accent,
                    startAngle = -90f,
                    sweepAngle = 360f * liveProgress,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                  )
                }
              }
            }
            .padding(if (showInlineRing) 3.dp else 0.dp)
            .graphicsLayer {
              // Read vinylAngleDeg inside graphicsLayer so per-frame spin skips composition.
              val baseAngle = morphCoordinator?.vinylAngleDeg ?: 0f
              rotationZ = if (reducedMotion) 0f else baseAngle + dragX * 0.14f
              alpha = miniArtVisibilityAlpha
            }
            .clip(artShape)
            .background(colors.tray)
            .border(
              width = if (showInlineRing) 0.75.dp else 1.dp,
              color =
                if (!showInlineRing && effectiveIsPlaying) colors.accent
                else hairlineColor.copy(alpha = if (showInlineRing) 0.5f else 1f),
              shape = artShape,
            ),
      ) {
        if (isEmptyDeck) {
          Icon(
            painter = painterResource(R.drawable.music_note),
            contentDescription = null,
            tint = secondaryInk,
            modifier = Modifier.size(16.dp),
          )
        } else {
          AnimatedContent(
            targetState = mediaMetadata?.id ?: resolvedArtwork.orEmpty(),
            transitionSpec = {
              if (reducedMotion) EnterTransition.None togetherWith ExitTransition.None
              else fadeIn(SonanceStageTokens.motion.spec(180, false)) togetherWith
                fadeOut(SonanceStageTokens.motion.spec(140, false))
            },
            label = "floatingMiniArt",
          ) { _ ->
            AsyncImage(
              model = resolvedArtwork,
              placeholder = painterResource(R.drawable.music_note),
              error = painterResource(R.drawable.music_note),
              fallback = painterResource(R.drawable.music_note),
              contentDescription = null,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize().alpha(if (error != null) 0.45f else 1f),
            )
          }
        }
      }

      Spacer(Modifier.width(artTextGap))

      AnimatedContent(
        targetState = isQuickControlsMode && !isEmptyDeck,
        transitionSpec = {
          if (reducedMotion) EnterTransition.None togetherWith ExitTransition.None
          else
            (fadeIn(SonanceStageTokens.motion.spec(180, false)) +
              scaleIn(
                initialScale = 0.94f,
                animationSpec = SonanceStageTokens.motion.springSnappy(false),
              )) togetherWith
              (fadeOut(SonanceStageTokens.motion.spec(120, false)) +
                scaleOut(
                  targetScale = 0.95f,
                  animationSpec = SonanceStageTokens.motion.spec(120, false),
                ))
        },
        modifier = Modifier.weight(1f),
        label = "floatingMiniQuickControls",
      ) { showQuickControls ->
        if (showQuickControls) {
          val quickKeySize = if (isInline) 30.dp else 32.dp
          Row(
            horizontalArrangement =
              Arrangement.spacedBy(if (isInline) 4.dp else 6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            StageTransportKey(
              iconRes = R.drawable.skip_previous,
              contentDescription = "Sebelumnya",
              width = quickKeySize,
              height = quickKeySize,
              enabled = canSkipPrevious && !isListenTogetherGuest,
              disabledReason = "Tidak ada lagu sebelumnya",
              isActive = false,
              isPrimaryActuator = false,
              reducedMotion = reducedMotion,
              customContainerColor = keycapBg.copy(alpha = 0.72f),
              customBorderColor = hairlineColor,
              customIconTint = effectiveInk,
              iconSize = 15.dp,
              shape = CircleShape,
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                playerConnection.player.seekToPreviousMediaItem()
              },
            )
            StageTransportKey(
              iconRes = if (isLiked) R.drawable.favorite else R.drawable.favorite_border,
              contentDescription =
                stringResource(if (isLiked) R.string.action_remove_like else R.string.action_like),
              width = quickKeySize,
              height = quickKeySize,
              enabled = true,
              isActive = isLiked,
              isPrimaryActuator = false,
              reducedMotion = reducedMotion,
              customContainerColor =
                if (isLiked) colors.accent.copy(alpha = 0.16f) else keycapBg.copy(alpha = 0.72f),
              customBorderColor =
                if (isLiked) colors.accent.copy(alpha = 0.55f) else hairlineColor,
              customIconTint = if (isLiked) colors.accent else effectiveInk,
              iconSize = 15.dp,
              shape = CircleShape,
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                playerConnection.toggleLike()
              },
            )
            if (!isInline) {
              StageTransportKey(
                iconRes = R.drawable.shuffle,
                contentDescription = stringResource(R.string.shuffle),
                width = quickKeySize,
                height = quickKeySize,
                enabled = !isListenTogetherGuest,
                disabledReason = null,
                isActive = shuffleModeEnabled,
                isPrimaryActuator = false,
                reducedMotion = reducedMotion,
                customContainerColor =
                  if (shuffleModeEnabled) colors.accent.copy(alpha = 0.16f)
                  else keycapBg.copy(alpha = 0.72f),
                customBorderColor =
                  if (shuffleModeEnabled) colors.accent.copy(alpha = 0.55f) else hairlineColor,
                customIconTint = if (shuffleModeEnabled) colors.accent else effectiveInk,
                iconSize = 15.dp,
                shape = CircleShape,
                onClick = {
                  haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                  playerConnection.player.shuffleModeEnabled = !shuffleModeEnabled
                },
              )
              StageTransportKey(
                iconRes = R.drawable.fullscreen,
                contentDescription = stringResource(R.string.enter_fullscreen),
                width = quickKeySize,
                height = quickKeySize,
                enabled = true,
                isActive = false,
                isPrimaryActuator = false,
                reducedMotion = reducedMotion,
                customContainerColor = keycapBg.copy(alpha = 0.72f),
                customBorderColor = hairlineColor,
                customIconTint = effectiveInk,
                iconSize = 15.dp,
                shape = CircleShape,
                onClick = {
                  haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                  isQuickControlsMode = false
                  onClick()
                },
              )
            } else {
              StageTransportKey(
                iconRes = R.drawable.skip_next,
                contentDescription = "Berikutnya",
                width = quickKeySize,
                height = quickKeySize,
                enabled = canSkipNext && !isListenTogetherGuest,
                disabledReason = "Tidak ada lagu berikutnya",
                isActive = false,
                isPrimaryActuator = false,
                reducedMotion = reducedMotion,
                customContainerColor = keycapBg.copy(alpha = 0.72f),
                customBorderColor = hairlineColor,
                customIconTint = effectiveInk,
                iconSize = 15.dp,
                shape = CircleShape,
                onClick = {
                  haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                  playerConnection.seekToNext()
                },
              )
            }
          }
        } else if (isInline) {
          Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.Center) {
            AnimatedContent(
              targetState =
                when {
                  error != null -> stringResource(R.string.error_playing)
                  isEmptyDeck -> "Belum ada lagu"
                  else -> resolvedTitle
                },
              transitionSpec = {
                if (reducedMotion) EnterTransition.None togetherWith ExitTransition.None
                else (slideInVertically(SonanceStageTokens.motion.springSnappy(false)) { it / 3 } +
                  fadeIn(SonanceStageTokens.motion.spec(170, false))) togetherWith
                  (slideOutVertically(SonanceStageTokens.motion.spec(120, false)) { -it / 3 } +
                    fadeOut(SonanceStageTokens.motion.spec(120, false)))
              },
              label = "floatingMiniInlineTitle",
            ) { displayTitle ->
              Text(
                text = displayTitle,
                style = SonanceStageTokens.type.labelStrong,
                color = if (error != null) colors.error else effectiveInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier =
                  Modifier.then(
                    if (!reducedMotion && !isEmptyDeck) {
                      Modifier.basicMarquee(
                        iterations = Int.MAX_VALUE,
                        repeatDelayMillis = 3000,
                        initialDelayMillis = 2000,
                        velocity = 28.dp,
                      )
                    } else {
                      Modifier
                    }
                  ),
              )
            }
            val inlineSubtitle =
              when {
                actionFeedback != null -> actionFeedback!!
                error != null || isEmptyDeck || isCasting -> deckLabel
                resolvedArtist.isNotBlank() -> resolvedArtist
                else -> "Sonance"
              }
            AnimatedVisibility(
              visible = !isActivelyScrolling || actionFeedback != null || error != null || isCasting,
              enter =
                if (reducedMotion) fadeIn(tween(80))
                else expandVertically(spring(dampingRatio = 0.68f, stiffness = 420f)) +
                  fadeIn(tween(150)),
              exit =
                if (reducedMotion) fadeOut(tween(70))
                else shrinkVertically(tween(130)) + fadeOut(tween(100)),
            ) {
              Text(
                text = inlineSubtitle,
                style =
                  if (actionFeedback != null || error != null || isCasting) {
                    SonanceStageTokens.type.microTag
                  } else {
                    SonanceStageTokens.type.caption
                  },
                color =
                  when {
                    error != null -> colors.error
                    actionFeedback != null || isCasting -> colors.accent
                    else -> secondaryInk
                  },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        } else {
          Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.Center) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              AnimatedContent(
                targetState =
                  when {
                    error != null -> stringResource(R.string.error_playing)
                    isEmptyDeck -> "Antrean kosong"
                    else -> resolvedTitle
                  },
                transitionSpec = {
                  if (reducedMotion) EnterTransition.None togetherWith ExitTransition.None
                  else (slideInVertically(SonanceStageTokens.motion.springSnappy(false)) { it / 3 } +
                    fadeIn(SonanceStageTokens.motion.spec(170, false))) togetherWith
                    (slideOutVertically(SonanceStageTokens.motion.spec(120, false)) { -it / 3 } +
                      fadeOut(SonanceStageTokens.motion.spec(120, false)))
                },
                modifier = Modifier.weight(1f, fill = false),
                label = "floatingMiniExpandedTitle",
              ) { displayTitle ->
                Text(
                  text = displayTitle,
                  style = SonanceStageTokens.type.labelStrong,
                  color = if (error != null) colors.error else effectiveInk,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier =
                    Modifier.then(
                      if (!reducedMotion && !isEmptyDeck) {
                        Modifier.basicMarquee(
                          iterations = Int.MAX_VALUE,
                          repeatDelayMillis = 3000,
                          initialDelayMillis = 2000,
                          velocity = 28.dp,
                        )
                      } else {
                        Modifier
                      }
                    ),
                )
              }

              val compactStatus =
                actionFeedback
                  ?: if (error != null || isCasting) {
                    deckLabel
                  } else {
                    ""
                  }
              if (compactStatus.isNotEmpty()) {
                Text(
                  text = compactStatus,
                  style = SonanceStageTokens.type.microTag,
                  color =
                    when {
                      error != null -> colors.error
                      effectiveIsPlaying || isBuffering -> colors.accent
                      else -> secondaryInk
                    },
                  maxLines = 1,
                )
              }
            }

            val subtitle =
              when {
                error != null -> "Ketuk muat ulang untuk menyambung"
                isEmptyDeck -> "Pilih lagu untuk mulai memutar"
                isListenTogetherGuest -> "Tersinkronisasi dengan host"
                abs(offsetXAnimatable.value) > 18f ->
                  if (offsetXAnimatable.value > 0f) "<< Lagu sebelumnya" else "Lagu berikutnya >>"
                resolvedArtist.isNotBlank() -> resolvedArtist
                else -> "Sonance"
              }

            Text(
              text = subtitle,
              style = SonanceStageTokens.type.caption,
              color = secondaryInk,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      Spacer(Modifier.width(if (isInline) 6.dp else 8.dp))

      if (error != null) {
        StageTransportKey(
          iconRes = R.drawable.refresh,
          contentDescription = stringResource(R.string.retry),
          width = keySize,
          height = keySize,
          enabled = !isListenTogetherGuest,
          disabledReason = if (isListenTogetherGuest) "Sinkronisasi tamu aktif" else null,
          isActive = true,
          isPrimaryActuator = true,
          reducedMotion = reducedMotion,
          customContainerColor = colors.error,
          customBorderColor = colors.error,
          customIconTint = colors.onError,
          iconSize = 18.dp,
          shape = CircleShape,
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            playerConnection.player.prepare()
            playerConnection.player.play()
            actionFeedback = "RETRY"
          },
        )
      } else {
        if (isCapsuleMode && !isInline && !isEmptyDeck) {
          StageTransportKey(
            iconRes = if (isLiked) R.drawable.favorite else R.drawable.favorite_border,
            contentDescription = stringResource(if (isLiked) R.string.action_remove_like else R.string.action_like),
            width = 34.dp,
            height = 34.dp,
            enabled = true,
            isActive = isLiked,
            isPrimaryActuator = false,
            reducedMotion = reducedMotion,
            customContainerColor = Color.Transparent,
            customBorderColor = Color.Transparent,
            customIconTint = if (isLiked) colors.accent else secondaryInk,
            iconSize = 17.dp,
            shape = CircleShape,
            onClick = {
              haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
              playerConnection.toggleLike()
            },
          )
          Spacer(Modifier.width(4.dp))
        }

        val playCorner by
          animateDpAsState(
            targetValue = if (effectiveIsPlaying && !isEmptyDeck) 11.dp else keySize / 2,
            animationSpec = SonanceStageTokens.motion.springExpressive(reducedMotion),
            label = "floatingMiniPlayCorner",
          )
        val playButtonBg =
          when {
            isMinimalStyle ->
              if (effectiveIsPlaying && !isEmptyDeck) buttonAccent.copy(alpha = 0.16f)
              else Color.Transparent
            isTintedStyle || effectiveIsPlaying -> buttonAccent
            else -> keycapBg
          }
        val playButtonBorder =
          when {
            isMinimalStyle ->
              if (effectiveIsPlaying && !isEmptyDeck) buttonAccent.copy(alpha = 0.40f)
              else Color.Transparent
            isTintedStyle || effectiveIsPlaying -> buttonAccent
            else -> hairlineColor
          }
        val playButtonTint =
          when {
            isEmptyDeck -> secondaryInk.copy(alpha = 0.55f)
            isMinimalStyle -> if (effectiveIsPlaying) buttonAccent else effectiveInk
            else -> contrastIconTintForButton(playButtonBg, playButtonBackdrop)
          }
        StageTransportKey(
          iconRes =
            when {
              isListenTogetherGuest -> if (isMuted) R.drawable.volume_off else R.drawable.volume_up
              playbackState == Player.STATE_ENDED -> R.drawable.replay
              effectiveIsPlaying -> R.drawable.pause
              else -> R.drawable.play
            },
          contentDescription =
            when {
              isListenTogetherGuest ->
                stringResource(if (isMuted) R.string.unmute else R.string.mute)
              effectiveIsPlaying -> stringResource(R.string.pause)
              else -> stringResource(R.string.play)
            },
          width = keySize,
          height = keySize,
          enabled = !isEmptyDeck,
          disabledReason = if (isEmptyDeck) "Antrean kosong" else null,
          isActive = effectiveIsPlaying || isBuffering,
          isPrimaryActuator = true,
          reducedMotion = reducedMotion,
          customContainerColor = playButtonBg,
          customBorderColor = playButtonBorder,
          customIconTint = playButtonTint,
          iconSize = 18.dp,
          shape = RoundedCornerShape(playCorner),
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            when {
              isListenTogetherGuest -> playerConnection.toggleMute()
              isCasting -> if (castIsPlaying) castHandler?.pause() else castHandler?.play()
              playbackState == Player.STATE_ENDED -> {
                playerConnection.player.seekTo(0, 0)
                playerConnection.player.playWhenReady = true
              }
              else -> playerConnection.player.togglePlayPause()
            }
          },
        )

        AnimatedVisibility(
          visible = !isInline,
          enter =
            if (reducedMotion) EnterTransition.None
            else expandHorizontally(SonanceStageTokens.motion.springSnappy(false)) + fadeIn(),
          exit =
            if (reducedMotion) ExitTransition.None
            else shrinkHorizontally(SonanceStageTokens.motion.springSnappy(false)) + fadeOut(),
        ) {
          Row {
            Spacer(Modifier.width(6.dp))
            val nextEnabled = canSkipNext && !isListenTogetherGuest && !isEmptyDeck
            val nextButtonBg =
              when {
                isMinimalStyle -> Color.Transparent
                isTintedStyle -> buttonAccent.copy(alpha = 0.14f)
                else -> keycapBg
              }
            val nextButtonBorder =
              when {
                isMinimalStyle -> Color.Transparent
                isTintedStyle -> buttonAccent.copy(alpha = 0.35f)
                else -> hairlineColor
              }
            val nextButtonTint =
              when {
                !nextEnabled -> colors.disabledInk
                isMinimalStyle -> effectiveInk
                isTintedStyle -> buttonAccent
                else -> contrastIconTintForButton(keycapBg, playButtonBackdrop)
              }
            StageTransportKey(
              iconRes = R.drawable.skip_next,
              contentDescription = "Next track",
              width = keySize,
              height = keySize,
              enabled = nextEnabled,
              disabledReason = "Tidak ada lagu berikutnya",
              isActive = false,
              isPrimaryActuator = false,
              reducedMotion = reducedMotion,
              customContainerColor = nextButtonBg,
              customBorderColor = nextButtonBorder,
              customIconTint = nextButtonTint,
              iconSize = 17.dp,
              shape = CircleShape,
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                playerConnection.seekToNext()
              },
            )
          }
        }
      }
    }
  }
}
