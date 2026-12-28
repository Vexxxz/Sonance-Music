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
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import vex.sonance.app.LocalListenTogetherManager
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.MiniPlayerHeight
import vex.sonance.app.constants.PlayerButtonsStyle
import vex.sonance.app.constants.SwipeSensitivityKey
import vex.sonance.app.constants.SwipeThumbnailKey
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.makeTimeString
import vex.sonance.app.utils.rememberPreference

/**
 * Collapsed Listening Stage mini-player dock displaying vinyl-sleeve cover art, swipe-to-skip
 * gesture, hairline progress track, and circular transport actuator.
 */
@Composable
internal fun StageCollapsedDeckBar(
  positionState: MutableLongState,
  durationState: MutableLongState,
  pureBlack: Boolean,
  reducedMotion: Boolean,
  onClick: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val morphCoordinator = LocalPlayerMorphCoordinator.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val haptics = LocalHapticFeedback.current
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
  val isPlaying by playerConnection.isPlaying.collectAsState()
  val playbackState by playerConnection.playbackState.collectAsState()
  val canSkipPrevious by playerConnection.canSkipPrevious.collectAsState()
  val canSkipNext by playerConnection.canSkipNext.collectAsState()
  val shuffleModeEnabled by playerConnection.shuffleModeEnabled.collectAsState()
  val error by playerConnection.error.collectAsState()
  val isMuted by playerConnection.isMuted.collectAsState()
  val currentSong by playerConnection.currentSong.collectAsState(initial = null)
  val isCapsuleMode = false
  val isLiked = currentSong?.song?.liked == true

  val castHandler =
    remember(playerConnection) {
      runCatching { playerConnection.service.castConnectionHandler }.getOrNull()
    }
  val isCasting by castHandler?.isCasting?.collectAsState() ?: remember { mutableStateOf(false) }
  val castIsPlaying by
    castHandler?.castIsPlaying?.collectAsState() ?: remember { mutableStateOf(false) }
  val effectiveIsPlaying = if (isCasting) castIsPlaying else isPlaying
  val isBuffering = !isCasting && playbackState == Player.STATE_BUFFERING

  val swipeSensitivity by rememberPreference(SwipeSensitivityKey, 0.73f)
  val swipeThumbnailPref by rememberPreference(SwipeThumbnailKey, true)
  val listenTogetherManager = LocalListenTogetherManager.current
  val isListenTogetherGuest = listenTogetherManager?.isGuestPlaybackRestricted ?: false
  val swipeEnabled = swipeThumbnailPref && !isListenTogetherGuest && mediaMetadata != null

  val layoutDirection = LocalLayoutDirection.current
  val coroutineScope = rememberCoroutineScope()
  val offsetXAnimatable = remember { Animatable(0f) }
  val swipeSpec = remember(reducedMotion) {
    if (reducedMotion) snap()
    else spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
  }
  val autoSwipeThreshold =
    remember(swipeSensitivity) {
      (600 / (1f + exp(-(-11.44748 * swipeSensitivity + 9.04945)))).roundToInt()
    }

  val dur = durationState.longValue
  val pos = positionState.longValue
  val progress = if (dur > 0L) (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f
  val activeBrush = stageDeckTrackBrush(colors.accent)

  val rowInteraction = remember { MutableInteractionSource() }
  val isHovered by rowInteraction.collectIsHoveredAsState()
  val isPressed by rowInteraction.collectIsPressedAsState()
  val isFocused by rowInteraction.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue = if (isPressed && !reducedMotion) 0.985f else 1f,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "stageMiniScale",
    )

  val isCondensed = morphCoordinator?.isScrollCondensed == true
  val shapeSpec = SonanceStageTokens.motion.springSnappy<androidx.compose.ui.unit.Dp>(reducedMotion)
  val deckHorizontalPad by
    animateDpAsState(
      targetValue = if (isCondensed) 26.dp else 10.dp,
      animationSpec = shapeSpec,
      label = "stageMiniDeckPadH",
    )
  val deckTopCorner by
    animateDpAsState(
      targetValue = if (isCondensed) 30.dp else 20.dp,
      animationSpec = shapeSpec,
      label = "stageMiniTopCorner",
    )
  val deckBottomCorner by
    animateDpAsState(
      targetValue = if (isCondensed) 30.dp else 14.dp,
      animationSpec = shapeSpec,
      label = "stageMiniBottomCorner",
    )
  val artSize by
    animateDpAsState(
      targetValue = if (isCondensed) 38.dp else 44.dp,
      animationSpec = shapeSpec,
      label = "stageMiniArtSize",
    )
  val artCorner = artSize / 2f

  var isQuickControlsMode by remember { mutableStateOf(false) }
  LaunchedEffect(isQuickControlsMode) {
    if (isQuickControlsMode) {
      delay(4500L)
      isQuickControlsMode = false
    }
  }
  LaunchedEffect(mediaMetadata == null, morphCoordinator?.sheetProgress) {
    if (mediaMetadata == null || (morphCoordinator?.sheetProgress ?: 0f) > 0.04f) {
      isQuickControlsMode = false
    }
  }

  val dragX = offsetXAnimatable.value
  val dragFrac = (abs(dragX) / 220f).coerceIn(0f, 1f)
  val cardTiltDeg = if (reducedMotion) 0f else (dragX / 80f).coerceIn(-3.2f, 3.2f)
  val cardDragScaleX = if (reducedMotion) 1f else 1f + 0.025f * dragFrac
  val cardDragScaleY = if (reducedMotion) 1f else 1f - 0.04f * dragFrac

  val containerShape =
    RoundedCornerShape(
      topStart = deckTopCorner,
      topEnd = deckTopCorner,
      bottomStart = deckBottomCorner,
      bottomEnd = deckBottomCorner,
    )
  val bgColor =
    when {
      pureBlack && colors.isDark -> Color.Black
      isHovered || isCapsuleMode -> colors.elevated
      else -> colors.dock
    }
  val borderColor =
    when {
      isFocused || isQuickControlsMode -> colors.accent
      error != null -> colors.error
      isHovered -> colors.borderStrong
      else -> colors.border
    }

  BoxWithConstraints(
    modifier =
      Modifier.fillMaxWidth()
        .height(MiniPlayerHeight)
        .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
        .padding(
          horizontal = deckHorizontalPad,
          vertical = 4.dp,
        )
  ) {
    val isUltraCompact = maxWidth < 330.dp

    Box(
      modifier =
        Modifier.fillMaxSize()
          .onGloballyPositioned { coords ->
            morphCoordinator?.updateMiniCard(coords, deckTopCorner.value)
          }
          .graphicsLayer {
            scaleX = scale * cardDragScaleX
            scaleY = scale * cardDragScaleY
            rotationZ = cardTiltDeg
          }
          .then(
            if (isFocused) {
              Modifier.border(2.dp, colors.accent, containerShape).padding(2.dp)
            } else {
              Modifier
            }
          )
          .clip(containerShape)
          .background(bgColor)
          .border(1.dp, borderColor, containerShape)
          .drawBehind {
            if (isCondensed) return@drawBehind
            val railH = 2.5.dp.toPx()
            val y = size.height - railH
            drawRect(color = colors.border, topLeft = Offset(0f, y), size = Size(size.width, railH))
            when {
              error != null -> {
                drawRect(color = colors.error, topLeft = Offset(0f, y), size = Size(size.width, railH))
              }
              isBuffering -> {
                drawRect(
                  color = colors.accent.copy(alpha = 0.65f),
                  topLeft = Offset(size.width * 0.25f, y),
                  size = Size(size.width * 0.5f, railH),
                )
              }
              progress > 0f -> {
                drawRect(
                  brush = activeBrush,
                  topLeft = Offset(0f, y),
                  size = Size(size.width * progress, railH),
                )
              }
            }
          }
          .miniPlayerHorizontalSwipe(
            enabled = swipeEnabled,
            layoutDirection = layoutDirection,
            offsetXAnimatable = offsetXAnimatable,
            animationSpec = swipeSpec,
            swipeSensitivity = swipeSensitivity,
            autoSwipeThreshold = autoSwipeThreshold,
            coroutineScope = coroutineScope,
            playerConnection = playerConnection,
          ),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.fillMaxSize()
            .offset { IntOffset(offsetXAnimatable.value.roundToInt(), 0) }
            .hoverable(rowInteraction)
            .focusable(interactionSource = rowInteraction)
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
              interactionSource = rowInteraction,
              indication = null,
              role = Role.Button,
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (isQuickControlsMode) {
                  isQuickControlsMode = false
                } else {
                  onClick()
                }
              },
              onLongClick = {
                if (mediaMetadata != null) {
                  haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                  isQuickControlsMode = !isQuickControlsMode
                }
              },
            )
            .padding(horizontal = 10.dp),
      ) {
        val artShape = CircleShape
        val bridgeActive = morphCoordinator?.isArtworkBridgeActive(reducedMotion) == true
        val artVisibilityAlpha =
          if (bridgeActive) (1f - (morphCoordinator?.sheetProgress ?: 0f) * 14f).coerceIn(0f, 1f)
          else 1f
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(artSize)
              .onGloballyPositioned { coords ->
                morphCoordinator?.updateMiniArt(coords, artCorner.value)
              }
              .drawBehind {
                if (isCondensed && mediaMetadata != null && artVisibilityAlpha > 0.2f) {
                  val strokePx = 2.dp.toPx()
                  drawCircle(
                    color = colors.border.copy(alpha = 0.65f),
                    style = Stroke(width = strokePx),
                  )
                  if (progress > 0f) {
                    drawArc(
                      color = colors.accent,
                      startAngle = -90f,
                      sweepAngle = 360f * progress,
                      useCenter = false,
                      style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                  }
                }
              }
              .graphicsLayer {
                // Read vinylAngleDeg inside graphicsLayer so per-frame spin skips composition.
                val baseAngle = morphCoordinator?.vinylAngleDeg ?: 0f
                alpha = artVisibilityAlpha
                rotationZ = if (reducedMotion) 0f else baseAngle + dragX * 0.14f
              }
              .clip(artShape)
              .background(colors.sleeve)
              .border(
                1.dp,
                if (effectiveIsPlaying) colors.accent else colors.border,
                artShape,
              ),
        ) {
          AnimatedContent(
            targetState = mediaMetadata?.id ?: "",
            transitionSpec = {
              if (reducedMotion) EnterTransition.None togetherWith ExitTransition.None
              else fadeIn(SonanceStageTokens.motion.spec(180, false)) togetherWith
                fadeOut(SonanceStageTokens.motion.spec(140, false))
            },
            label = "miniDeckArt",
          ) { trackId ->
            if (trackId.isEmpty() && mediaMetadata == null) {
              Icon(
                painter = painterResource(R.drawable.music_note),
                contentDescription = null,
                tint = colors.inkMuted,
                modifier = Modifier.size(18.dp),
              )
            } else {
              AsyncImage(
                model = mediaMetadata?.thumbnailUrl,
                placeholder = painterResource(R.drawable.music_note),
                error = painterResource(R.drawable.music_note),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().alpha(if (error != null) 0.45f else 1f),
              )
            }
          }
        }

        Spacer(Modifier.width(10.dp))

        AnimatedContent(
          targetState = isQuickControlsMode && mediaMetadata != null,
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
          label = "stageMiniQuickControls",
        ) { showQuickControls ->
          if (showQuickControls) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth(),
            ) {
              StageTransportKey(
                iconRes = R.drawable.skip_previous,
                contentDescription = "Sebelumnya",
                width = 34.dp,
                height = 34.dp,
                enabled = canSkipPrevious && !isListenTogetherGuest,
                disabledReason = "Tidak ada lagu sebelumnya",
                isActive = false,
                isPrimaryActuator = false,
                reducedMotion = reducedMotion,
                shape = CircleShape,
                onClick = {
                  haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                  playerConnection.player.seekToPreviousMediaItem()
                },
              )
              StageTransportKey(
                iconRes = if (isLiked) R.drawable.favorite else R.drawable.favorite_border,
                contentDescription =
                  stringResource(
                    if (isLiked) R.string.action_remove_like else R.string.action_like
                  ),
                width = 34.dp,
                height = 34.dp,
                enabled = true,
                isActive = isLiked,
                isPrimaryActuator = false,
                reducedMotion = reducedMotion,
                shape = CircleShape,
                onClick = {
                  haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                  playerConnection.toggleLike()
                },
              )
              StageTransportKey(
                iconRes = R.drawable.shuffle,
                contentDescription = stringResource(R.string.shuffle),
                width = 34.dp,
                height = 34.dp,
                enabled = !isListenTogetherGuest,
                isActive = shuffleModeEnabled,
                isPrimaryActuator = false,
                reducedMotion = reducedMotion,
                shape = CircleShape,
                onClick = {
                  haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                  playerConnection.player.shuffleModeEnabled = !shuffleModeEnabled
                },
              )
              StageTransportKey(
                iconRes = R.drawable.fullscreen,
                contentDescription = stringResource(R.string.enter_fullscreen),
                width = 34.dp,
                height = 34.dp,
                enabled = true,
                isActive = false,
                isPrimaryActuator = false,
                reducedMotion = reducedMotion,
                shape = CircleShape,
                onClick = {
                  haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                  isQuickControlsMode = false
                  onClick()
                },
              )
            }
          } else {
            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .animateContentSize(SonanceStageTokens.motion.springSnappy(reducedMotion)),
              verticalArrangement = Arrangement.Center,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                val titleKey =
                  when {
                    error != null -> stringResource(R.string.error_playing)
                    mediaMetadata == null -> "Belum ada lagu"
                    else -> mediaMetadata!!.title
                  }
                AnimatedContent(
                  targetState = titleKey,
                  transitionSpec = {
                    if (reducedMotion) EnterTransition.None togetherWith ExitTransition.None
                    else (slideInVertically(SonanceStageTokens.motion.springSnappy(false)) { it / 3 } +
                      fadeIn(SonanceStageTokens.motion.spec(170, false))) togetherWith
                      (slideOutVertically(SonanceStageTokens.motion.spec(120, false)) { -it / 3 } +
                        fadeOut(SonanceStageTokens.motion.spec(120, false)))
                  },
                  modifier = Modifier.weight(1f, fill = false),
                  label = "miniDeckTitle",
                ) { displayTitle ->
                  Text(
                    text = displayTitle,
                    style = SonanceStageTokens.type.labelStrong,
                    color = if (error != null) colors.error else colors.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier =
                      Modifier.then(
                        if (!reducedMotion && mediaMetadata != null) {
                          Modifier.basicMarquee(
                            iterations = 1,
                            initialDelayMillis = 3000,
                            velocity = 28.dp,
                          )
                        } else {
                          Modifier
                        }
                      ),
                  )
                }
                val statusBadge =
                  when {
                    error != null -> "ERR"
                    isCasting -> "CAST"
                    else -> ""
                  }
                if (statusBadge.isNotEmpty()) {
                  Text(
                    text = statusBadge,
                    style = SonanceStageTokens.type.microTag,
                    color = if (error != null) colors.error else colors.accent,
                  )
                }
              }

              val subLine =
                when {
                  error != null -> "Ketuk muat ulang untuk menyambung"
                  mediaMetadata == null -> "Pilih lagu untuk mulai memutar"
                  abs(offsetXAnimatable.value) > 18f ->
                    if (offsetXAnimatable.value > 0f) "<< Lagu sebelumnya" else "Lagu berikutnya >>"
                  else -> {
                    val artistName =
                      mediaMetadata?.artists?.joinToString { it.name }?.takeIf { it.isNotBlank() }
                        ?: "Sonance"
                    if (!isCapsuleMode && dur > 0L) "$artistName  ${makeTimeString(pos)}" else artistName
                  }
                }
              Text(
                text = subLine,
                style = SonanceStageTokens.type.caption,
                color = colors.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }

        Spacer(Modifier.width(8.dp))

        if (error != null) {
          StageTransportKey(
            iconRes = R.drawable.refresh,
            contentDescription = stringResource(R.string.retry),
            width = 42.dp,
            height = 42.dp,
            enabled = !isListenTogetherGuest,
            disabledReason = if (isListenTogetherGuest) "Sinkronisasi tamu aktif" else null,
            isActive = true,
            isPrimaryActuator = true,
            reducedMotion = reducedMotion,
            shape = CircleShape,
            onClick = {
              playerConnection.player.prepare()
              playerConnection.player.play()
            },
          )
        } else {
          Row(
            horizontalArrangement = Arrangement.spacedBy(if (isCapsuleMode) 4.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (isCapsuleMode && mediaMetadata != null && !isUltraCompact) {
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
                customIconTint = if (isLiked) colors.accent else colors.inkSecondary,
                iconSize = 18.dp,
                shape = CircleShape,
                onClick = {
                  haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                  playerConnection.toggleLike()
                },
              )
            } else {
              AnimatedVisibility(
                visible = !isCapsuleMode && !isUltraCompact && !isCondensed && !isQuickControlsMode,
                enter =
                  if (reducedMotion) EnterTransition.None
                  else expandHorizontally(SonanceStageTokens.motion.springSnappy(false)) + fadeIn(),
                exit =
                  if (reducedMotion) ExitTransition.None
                  else shrinkHorizontally(SonanceStageTokens.motion.springSnappy(false)) + fadeOut(),
              ) {
                StageTransportKey(
                  iconRes = R.drawable.skip_previous,
                  contentDescription = "Previous track",
                  width = 36.dp,
                  height = 38.dp,
                  enabled = canSkipPrevious && !isListenTogetherGuest && mediaMetadata != null,
                  disabledReason = "Tidak ada lagu sebelumnya",
                  isActive = false,
                  isPrimaryActuator = false,
                  reducedMotion = reducedMotion,
                  onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                    playerConnection.player.seekToPreviousMediaItem()
                  },
                )
              }
            }

            val playCorner by
              animateDpAsState(
                targetValue = if (effectiveIsPlaying) 12.dp else if (isCapsuleMode) 19.dp else 22.dp,
                animationSpec = SonanceStageTokens.motion.springExpressive(reducedMotion),
                label = "miniPlayCorner",
              )
            val buttonsStyle = LocalPlayerButtonsStyle.current
            val miniAccent = resolveStageButtonAccent(buttonsStyle)
            val isTintedMiniPlay =
              (buttonsStyle == PlayerButtonsStyle.PRIMARY ||
                buttonsStyle == PlayerButtonsStyle.TERTIARY) && mediaMetadata != null
            StageTransportKey(
              iconRes =
                when {
                  isListenTogetherGuest ->
                    if (isMuted) R.drawable.volume_off else R.drawable.volume_up
                  playbackState == Player.STATE_ENDED -> R.drawable.replay
                  effectiveIsPlaying -> R.drawable.pause
                  else -> R.drawable.play
                },
              contentDescription =
                stringResource(if (effectiveIsPlaying) R.string.pause else R.string.play),
              width = if (isCapsuleMode) 38.dp else 44.dp,
              height = if (isCapsuleMode) 38.dp else 44.dp,
              enabled = mediaMetadata != null,
              disabledReason = if (mediaMetadata == null) "Antrean kosong" else null,
              isActive = effectiveIsPlaying,
              isPrimaryActuator = true,
              reducedMotion = reducedMotion,
              customContainerColor = if (isTintedMiniPlay) miniAccent else null,
              customBorderColor = if (isTintedMiniPlay) miniAccent else null,
              shape = RoundedCornerShape(playCorner),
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
              width = if (isCapsuleMode) 34.dp else 36.dp,
              height = if (isCapsuleMode) 34.dp else 38.dp,
              enabled = canSkipNext && !isListenTogetherGuest && mediaMetadata != null,
              disabledReason = "Tidak ada lagu berikutnya",
              isActive = false,
              isPrimaryActuator = false,
              reducedMotion = reducedMotion,
              customContainerColor = if (isCapsuleMode) Color.Transparent else null,
              customBorderColor = if (isCapsuleMode) Color.Transparent else null,
              shape = if (isCapsuleMode) CircleShape else SonanceStageTokens.shapes.control,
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
