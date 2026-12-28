package vex.sonance.app.system

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.palette.graphics.Palette
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vex.sonance.app.R
import vex.sonance.app.constants.DynamicIslandVisualizerStyle
import vex.sonance.app.lyrics.LyricsUtils
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.system.DynamicIslandOverlayController.IslandMode

@Composable
internal fun DynamicIslandOverlayContent(
  state: DynamicIslandOverlayController.UiState,
  onOpenMini: () -> Unit,
  onExpandFull: () -> Unit,
  onCollapse: () -> Unit,
  onOpenApp: () -> Unit,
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
  val view = LocalView.current
  val configuration = LocalConfiguration.current
  val screenWidthDp = configuration.screenWidthDp.dp
  val screenHeightDp = configuration.screenHeightDp.dp
  val metadata = state.mediaMetadata
  if (metadata == null && state.activeDownloadCount <= 0 && !state.isPreviewing) return

  val animatedTint = rememberArtworkTint(metadata, state.accentFallback)
  val hasSyncedLyrics =
    remember(metadata?.id, state.lyricsText) {
      val raw = state.lyricsText?.trim()
      !raw.isNullOrBlank() &&
        raw != vex.sonance.app.db.entities.LyricsEntity.LYRICS_NOT_FOUND &&
        LyricsUtils.parseLyrics(raw).any { it.time > 0L && it.text.isNotBlank() }
    }
  val hasDownloads = state.activeDownloadCount > 0

  val morphSpring = spring<Dp>(dampingRatio = 0.80f, stiffness = 340f)
  val targetWidth by
    animateDpAsState(
      targetValue = resolveModeWidth(state.mode, state.scale, screenWidthDp),
      animationSpec = morphSpring,
      label = "islandWidth",
    )
  val targetHeight by
    animateDpAsState(
      targetValue =
        resolveModeHeight(
          mode = state.mode,
          scale = state.scale,
          screenHeightDp = screenHeightDp,
          hasSyncedLyrics = hasSyncedLyrics,
          hasDownloads = hasDownloads,
        ),
      animationSpec = morphSpring,
      label = "islandHeight",
    )
  val targetCorner by
    animateDpAsState(
      targetValue =
        when (state.mode) {
          IslandMode.COMPACT -> (40.dp * state.scale) / 2f
          IslandMode.PEEK -> 28.dp * state.scale
          IslandMode.MINI -> 30.dp
          IslandMode.EXPANDED -> 34.dp
        },
      animationSpec = morphSpring,
      label = "islandCorner",
    )
  val targetElevation by
    animateDpAsState(
      targetValue =
        when (state.mode) {
          IslandMode.EXPANDED -> 18.dp
          IslandMode.MINI -> 14.dp
          else -> 10.dp
        },
      animationSpec = morphSpring,
      label = "islandElevation",
    )
  val targetBottomShadowPad by
    animateDpAsState(
      targetValue = if (state.isInteractive) 14.dp else 6.dp,
      animationSpec = morphSpring,
      label = "islandBottomShadowPad",
    )

  val density = LocalDensity.current
  val horizontalSwipePx = remember(density) { with(density) { 52.dp.toPx() } }
  val verticalSwipePx = remember(density) { with(density) { 36.dp.toPx() } }

  val shape = RoundedCornerShape(targetCorner)
  val baseDark = if (state.liquidGlass) Color(0xD90A0A10) else Color(0xFA050507)
  val glassCore = if (state.liquidGlass) lerp(baseDark, animatedTint, 0.16f) else baseDark
  val borderBrush =
    if (state.liquidGlass) {
      Brush.linearGradient(
        listOf(
          Color.White.copy(alpha = 0.42f),
          animatedTint.copy(alpha = 0.40f),
          Color.White.copy(alpha = 0.12f),
        )
      )
    } else {
      Brush.linearGradient(listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.08f)))
    }

  Box(
    contentAlignment = Alignment.TopCenter,
    modifier =
      Modifier.padding(start = 12.dp, end = 12.dp, top = 3.dp, bottom = targetBottomShadowPad)
        .size(width = targetWidth, height = targetHeight)
        .shadow(
          elevation = targetElevation,
          shape = shape,
          ambientColor = if (state.liquidGlass) animatedTint else Color.Black,
          spotColor = Color.Black,
        )
        .clip(shape)
        .background(glassCore)
        .then(
          if (state.liquidGlass) {
            Modifier.background(
              Brush.verticalGradient(
                listOf(
                  Color.White.copy(alpha = 0.19f),
                  animatedTint.copy(alpha = 0.12f),
                  Color.Transparent,
                )
              )
            )
          } else {
            Modifier
          }
        )
        .border(
          width = if (state.liquidGlass) 1.dp else 0.75.dp,
          brush = borderBrush,
          shape = shape,
        )
        .islandSwipeGestures(
          mode = state.mode,
          hasMetadata = metadata != null,
          trackId = metadata?.id,
          horizontalSwipePx = horizontalSwipePx,
          verticalSwipePx = verticalSwipePx,
          view = view,
          onSkipPrevious = onSkipPrevious,
          onSkipNext = onSkipNext,
          onOpenMini = onOpenMini,
          onExpandFull = onExpandFull,
          onCollapse = onCollapse,
        ),
  ) {
    if (state.isInteractive) {
      OverlaySheenCanvas(
        mode = state.mode,
        isExpanded = state.isExpanded,
        liquidGlass = state.liquidGlass,
        cornerRadius = targetCorner,
        animatedTint = animatedTint,
      )
    }

    AnimatedContent(
      targetState = state.mode,
      contentAlignment = Alignment.TopCenter,
      transitionSpec = {
        val enter =
          fadeIn(tween(durationMillis = 220, delayMillis = 45, easing = FastOutSlowInEasing)) +
            scaleIn(
              initialScale = 0.92f,
              transformOrigin = TransformOrigin(0.5f, 0f),
              animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f),
            )
        val exit =
          fadeOut(tween(durationMillis = 110, easing = LinearEasing)) +
            scaleOut(
              targetScale = 0.94f,
              transformOrigin = TransformOrigin(0.5f, 0f),
              animationSpec = tween(durationMillis = 110, easing = LinearEasing),
            )
        (enter togetherWith exit).using(SizeTransform(clip = false))
      },
      label = "islandMode",
    ) { mode ->
      if (metadata == null) {
        if (state.activeDownloadCount > 0) {
          DownloadOnlyCompactPill(
            count = state.activeDownloadCount,
            percent = state.activeDownloadPercent,
            accentColor = animatedTint,
            scale = state.scale,
            onClick = {
              view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
              onOpenApp()
            },
          )
        } else {
          PreviewCompactPill(
            accentColor = animatedTint,
            visualizerStyle = state.visualizerStyle,
            scale = state.scale,
          )
        }
      } else {
        when (mode) {
          IslandMode.COMPACT ->
            CompactIslandPill(
              metadata = metadata,
              isPlaying = state.isPlaying,
              isLossless = state.isLossless,
              activeDownloadCount = state.activeDownloadCount,
              activeDownloadPercent = state.activeDownloadPercent,
              spectrumColor = animatedTint,
              visualizerStyle = state.visualizerStyle,
              scale = state.scale,
              onTap = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onOpenMini()
              },
              onLongPress = {
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                onOpenApp()
              },
            )
          IslandMode.PEEK ->
            PeekIslandBanner(
              metadata = metadata,
              state = state,
              spectrumColor = animatedTint,
              onTap = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onOpenMini()
              },
              onLongPress = {
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                onOpenApp()
              },
            )
          IslandMode.MINI ->
            MiniIslandCard(
              metadata = metadata,
              state = state,
              spectrumColor = animatedTint,
              onOpenApp = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onOpenApp()
              },
              onExpandFull = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onExpandFull()
              },
              onCollapse = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onCollapse()
              },
              onPlayPause = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onPlayPause()
              },
              onSkipNext = {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onSkipNext()
              },
              onSkipPrevious = {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onSkipPrevious()
              },
              onSeekTo = onSeekTo,
              onInteraction = onInteraction,
            )
          IslandMode.EXPANDED ->
            ExpandedIslandCard(
              metadata = metadata,
              state = state,
              spectrumColor = animatedTint,
              onOpenApp = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onOpenApp()
              },
              onMinimizeToMini = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onOpenMini()
              },
              onCollapse = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onCollapse()
              },
              onPlayPause = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onPlayPause()
              },
              onSkipNext = {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onSkipNext()
              },
              onSkipPrevious = {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onSkipPrevious()
              },
              onSeekTo = onSeekTo,
              onToggleLike = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onToggleLike()
              },
              onToggleShuffle = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onToggleShuffle()
              },
              onToggleRepeat = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onToggleRepeat()
              },
              onToggleMute = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onToggleMute()
              },
              onCycleSleepTimer = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onCycleSleepTimer()
              },
              onInteraction = onInteraction,
            )
        }
      }
    }
  }
}

@Composable
private fun rememberArtworkTint(metadata: MediaMetadata?, fallback: Color): Color {
  val context = LocalContext.current
  var rawArtworkTint by remember(metadata?.id) { mutableStateOf(fallback) }
  LaunchedEffect(metadata?.thumbnailUrl, fallback) {
    val url = metadata?.thumbnailUrl
    if (url.isNullOrBlank()) {
      rawArtworkTint = fallback
      return@LaunchedEffect
    }
    val extracted =
      withContext(Dispatchers.IO) {
        runCatching {
          val loader = SingletonImageLoader.get(context)
          val req =
            ImageRequest.Builder(context).data(url).size(96, 96).allowHardware(false).build()
          val bmp = loader.execute(req).image?.toBitmap() ?: return@runCatching null
          val pal = Palette.from(bmp).generate()
          val argb =
            pal.vibrantSwatch?.rgb
              ?: pal.lightVibrantSwatch?.rgb
              ?: pal.mutedSwatch?.rgb
              ?: pal.dominantSwatch?.rgb
          argb?.let { Color(it) }
        }
          .getOrNull()
      }
    rawArtworkTint = extracted ?: fallback
  }

  val animatedTint by
    animateColorAsState(
      targetValue = rawArtworkTint,
      animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
      label = "islandTint",
    )
  return animatedTint
}

private fun resolveModeWidth(mode: IslandMode, scale: Float, screenWidthDp: Dp): Dp =
  when (mode) {
    IslandMode.COMPACT -> (216.dp * scale).coerceAtMost(screenWidthDp - 32.dp)
    IslandMode.PEEK -> (296.dp * scale).coerceAtMost(screenWidthDp - 24.dp)
    IslandMode.MINI -> (316.dp * scale).coerceAtMost(screenWidthDp - 22.dp)
    IslandMode.EXPANDED -> (348.dp * scale).coerceAtMost(screenWidthDp - 16.dp)
  }

private fun resolveModeHeight(
  mode: IslandMode,
  scale: Float,
  screenHeightDp: Dp,
  hasSyncedLyrics: Boolean,
  hasDownloads: Boolean,
): Dp =
  when (mode) {
    IslandMode.COMPACT -> 40.dp * scale
    IslandMode.PEEK -> 60.dp * scale
    IslandMode.MINI ->
      (114.dp * scale)
        .coerceAtLeast(106.dp)
        .coerceAtMost((screenHeightDp - 72.dp).coerceAtLeast(106.dp))
    IslandMode.EXPANDED -> {
      val base = 216f + (if (hasSyncedLyrics) 36f else 0f) + (if (hasDownloads) 32f else 0f)
      val min = 188f + (if (hasSyncedLyrics) 30f else 0f) + (if (hasDownloads) 28f else 0f)
      (base.dp * scale)
        .coerceAtLeast(min.dp)
        .coerceAtMost((screenHeightDp - 72.dp).coerceAtLeast(min.dp))
    }
  }

private fun Modifier.islandSwipeGestures(
  mode: IslandMode,
  hasMetadata: Boolean,
  trackId: String?,
  horizontalSwipePx: Float,
  verticalSwipePx: Float,
  view: View,
  onSkipPrevious: () -> Unit,
  onSkipNext: () -> Unit,
  onOpenMini: () -> Unit,
  onExpandFull: () -> Unit,
  onCollapse: () -> Unit,
): Modifier {
  if (!hasMetadata) return this
  return pointerInput(mode, trackId, horizontalSwipePx) {
      var swipeAccum = 0f
      detectHorizontalDragGestures(
        onDragStart = { swipeAccum = 0f },
        onHorizontalDrag = { _, dragAmount -> swipeAccum += dragAmount },
        onDragEnd = {
          if (swipeAccum > horizontalSwipePx) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            onSkipPrevious()
          } else if (swipeAccum < -horizontalSwipePx) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            onSkipNext()
          }
          swipeAccum = 0f
        },
        onDragCancel = { swipeAccum = 0f },
      )
    }
    .pointerInput(mode, trackId, verticalSwipePx) {
      var verticalAccum = 0f
      detectVerticalDragGestures(
        onDragStart = { verticalAccum = 0f },
        onVerticalDrag = { _, dragAmount -> verticalAccum += dragAmount },
        onDragEnd = {
          if (verticalAccum > verticalSwipePx) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            when (mode) {
              IslandMode.COMPACT,
              IslandMode.PEEK -> onOpenMini()
              IslandMode.MINI -> onExpandFull()
              IslandMode.EXPANDED -> Unit
            }
          } else if (verticalAccum < -verticalSwipePx) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            when (mode) {
              IslandMode.EXPANDED -> onOpenMini()
              IslandMode.MINI,
              IslandMode.PEEK -> onCollapse()
              IslandMode.COMPACT -> Unit
            }
          }
          verticalAccum = 0f
        },
        onDragCancel = { verticalAccum = 0f },
      )
    }
}

@Composable
private fun OverlaySheenCanvas(
  mode: IslandMode,
  isExpanded: Boolean,
  liquidGlass: Boolean,
  cornerRadius: Dp,
  animatedTint: Color,
) {
  val openingSweepProgress = remember { Animatable(-0.4f) }
  val openingGlowAlpha = remember { Animatable(0f) }
  var previousMode by remember { mutableStateOf(mode) }

  LaunchedEffect(mode) {
    val grew =
      when (mode) {
        IslandMode.MINI -> previousMode == IslandMode.COMPACT || previousMode == IslandMode.PEEK
        IslandMode.EXPANDED -> previousMode != IslandMode.EXPANDED
        else -> false
      }
    previousMode = mode
    if (grew) {
      openingSweepProgress.snapTo(-0.35f)
      openingGlowAlpha.snapTo(1f)
      launch {
        openingSweepProgress.animateTo(
          targetValue = 1.45f,
          animationSpec = tween(durationMillis = 760, easing = FastOutSlowInEasing),
        )
      }
      launch {
        delay(220L)
        openingGlowAlpha.animateTo(
          targetValue = 0f,
          animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing),
        )
      }
    } else if (openingGlowAlpha.value > 0f) {
      openingGlowAlpha.animateTo(0f, animationSpec = tween(durationMillis = 160))
    }
  }

  val ambientSweepProgress = remember { Animatable(-0.4f) }
  val ambientGlowAlpha = remember { Animatable(0f) }
  val ambientBorderPhase = remember { Animatable(0f) }
  LaunchedEffect(mode) {
    if (mode == IslandMode.EXPANDED) {
      launch {
        ambientBorderPhase.snapTo(0f)
        while (isActive) {
          ambientBorderPhase.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 4800, easing = LinearEasing),
          )
          ambientBorderPhase.snapTo(0f)
        }
      }
      launch {
        delay(1200L)
        while (isActive) {
          ambientSweepProgress.snapTo(-0.35f)
          ambientGlowAlpha.snapTo(1f)
          ambientSweepProgress.animateTo(
            targetValue = 1.45f,
            animationSpec = tween(durationMillis = 1350, easing = FastOutSlowInEasing),
          )
          ambientGlowAlpha.snapTo(0f)
          delay(2400L)
        }
      }
    } else {
      ambientGlowAlpha.snapTo(0f)
    }
  }

  Canvas(modifier = Modifier.fillMaxSize()) {
    val cornerPx = cornerRadius.toPx()
    val openAlpha = openingGlowAlpha.value
    val ambAlpha = ambientGlowAlpha.value

    if (isExpanded && liquidGlass) {
      val ambientAngle = ambientBorderPhase.value * (2f * PI.toFloat())
      val pulse = 0.5f + 0.5f * cos(ambientAngle)
      drawRoundRect(
        brush =
          Brush.radialGradient(
            colors = listOf(animatedTint.copy(alpha = 0.14f + 0.06f * pulse), Color.Transparent),
            center = Offset(size.width * (0.18f + 0.08f * pulse), size.height * 0.12f),
            radius = size.width * (0.58f + 0.08f * pulse),
          ),
        cornerRadius = CornerRadius(cornerPx, cornerPx),
      )
    }

    if (openAlpha > 0.01f) {
      drawDiagonalSweep(
        progress = openingSweepProgress.value,
        alpha = openAlpha,
        tint = animatedTint,
        cornerPx = cornerPx,
        primaryAlpha = 0.24f,
        tintAlpha = 0.16f,
        strokeDp = 1.5f,
      )
    }

    if (ambAlpha > 0.01f) {
      drawDiagonalSweep(
        progress = ambientSweepProgress.value,
        alpha = ambAlpha,
        tint = animatedTint,
        cornerPx = cornerPx,
        primaryAlpha = 0.13f,
        tintAlpha = 0.08f,
        strokeDp = 1.25f,
      )
    }
  }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDiagonalSweep(
  progress: Float,
  alpha: Float,
  tint: Color,
  cornerPx: Float,
  primaryAlpha: Float,
  tintAlpha: Float,
  strokeDp: Float,
) {
  val cx = progress * size.width
  val cy = size.height * 0.5f
  val span = size.width * 0.24f
  val brush =
    Brush.linearGradient(
      colors =
        listOf(
          Color.Transparent,
          tint.copy(alpha = tintAlpha * alpha),
          Color.White.copy(alpha = primaryAlpha * alpha),
          tint.copy(alpha = (tintAlpha - 0.02f).coerceAtLeast(0f) * alpha),
          Color.Transparent,
        ),
      start = Offset(cx - span, cy - span * 0.45f),
      end = Offset(cx + span, cy + span * 0.45f),
    )
  drawRect(brush = brush)
  drawRoundRect(
    brush = brush,
    cornerRadius = CornerRadius(cornerPx, cornerPx),
    style = Stroke(width = strokeDp.dp.toPx()),
  )
}

@Composable
private fun PreviewCompactPill(
  accentColor: Color,
  visualizerStyle: DynamicIslandVisualizerStyle,
  scale: Float,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(9.dp * scale),
    modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp * scale),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(24.dp * scale)
          .clip(RoundedCornerShape(10.dp))
          .background(accentColor.copy(alpha = 0.28f)),
    ) {
      Icon(
        painter = painterResource(R.drawable.play),
        contentDescription = null,
        tint = lerp(accentColor, Color.White, 0.35f),
        modifier = Modifier.size(14.dp * scale),
      )
    }
    Text(
      text = "Preview Dynamic Island",
      style =
        MaterialTheme.typography.labelMedium.copy(
          fontSize = (12f * scale).sp,
          fontWeight = FontWeight.SemiBold,
        ),
      color = Color.White,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    DynamicIslandVisualizerGraphic(
      style = visualizerStyle,
      isPlaying = true,
      color = accentColor,
      barWidthDp = 2.6f * scale,
      maxHeightDp = 15f * scale,
      modifier = Modifier.padding(end = 2.dp * scale),
    )
  }
}

@Composable
private fun DownloadOnlyCompactPill(
  count: Int,
  percent: Float,
  accentColor: Color,
  scale: Float,
  onClick: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp * scale),
    modifier =
      Modifier.fillMaxSize().clickable(onClick = onClick).padding(horizontal = 10.dp * scale),
  ) {
    Icon(
      painter = painterResource(R.drawable.download),
      contentDescription = null,
      tint = lerp(accentColor, Color.White, 0.3f),
      modifier = Modifier.size(16.dp * scale),
    )
    Text(
      text = "Mengunduh $count lagu",
      style =
        MaterialTheme.typography.labelMedium.copy(
          fontSize = (11.5f * scale).sp,
          fontWeight = FontWeight.SemiBold,
        ),
      color = Color.White,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    Text(
      text = if (percent > 0f) "${percent.roundToInt().coerceIn(0, 100)}%" else "...",
      style =
        MaterialTheme.typography.labelSmall.copy(
          fontSize = (11f * scale).sp,
          fontWeight = FontWeight.Bold,
          fontFeatureSettings = "tnum",
        ),
      color = lerp(accentColor, Color.White, 0.35f),
    )
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompactIslandPill(
  metadata: MediaMetadata,
  isPlaying: Boolean,
  isLossless: Boolean,
  activeDownloadCount: Int,
  activeDownloadPercent: Float,
  spectrumColor: Color,
  visualizerStyle: DynamicIslandVisualizerStyle,
  scale: Float,
  onTap: () -> Unit,
  onLongPress: () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val artScale by
    animateFloatAsState(
      targetValue = if (isPlaying) 1f else 0.88f,
      animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
      label = "compactArtScale",
    )
  Box(
    modifier =
      Modifier.fillMaxSize()
        .combinedClickable(
          interactionSource = interactionSource,
          indication = null,
          onClick = onTap,
          onLongClick = onLongPress,
        )
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(9.dp * scale),
      modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp * scale),
    ) {
      Box(
        contentAlignment = Alignment.BottomEnd,
        modifier =
          Modifier.graphicsLayer {
            scaleX = artScale
            scaleY = artScale
          },
      ) {
        AsyncImage(
          model = metadata.thumbnailUrl,
          contentDescription = metadata.title,
          contentScale = ContentScale.Crop,
          modifier = Modifier.size(24.dp * scale).clip(RoundedCornerShape(10.dp)),
        )
        if (isLossless) {
          Box(
            modifier =
              Modifier.size(6.dp * scale)
                .clip(CircleShape)
                .background(Color(0xFF22C55E))
                .border(1.dp, Color.Black, CircleShape)
          )
        }
      }

      Text(
        text = metadata.title,
        style =
          MaterialTheme.typography.labelMedium.copy(
            fontSize = (12f * scale).sp,
            fontWeight = FontWeight.SemiBold,
          ),
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f).basicMarquee(iterations = 1, initialDelayMillis = 2000),
      )

      IslandLiquidSpectrum(
        isPlaying = isPlaying,
        color = spectrumColor,
        style = visualizerStyle,
        barWidthDp = 2.6f * scale,
        maxHeightDp = 15f * scale,
        modifier = Modifier.padding(end = 2.dp * scale),
      )
    }

    if (activeDownloadCount > 0) {
      val frac = (activeDownloadPercent / 100f).coerceIn(0.05f, 1f)
      Box(
        modifier =
          Modifier.align(Alignment.BottomStart)
            .fillMaxWidth(frac)
            .height(2.dp)
            .background(lerp(spectrumColor, Color.White, 0.3f))
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PeekIslandBanner(
  metadata: MediaMetadata,
  state: DynamicIslandOverlayController.UiState,
  spectrumColor: Color,
  onTap: () -> Unit,
  onLongPress: () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val scale = state.scale
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp * scale),
    modifier =
      Modifier.fillMaxSize()
        .combinedClickable(
          interactionSource = interactionSource,
          indication = null,
          onClick = onTap,
          onLongClick = onLongPress,
        )
        .padding(horizontal = 12.dp * scale),
  ) {
    AsyncImage(
      model = metadata.thumbnailUrl,
      contentDescription = metadata.title,
      contentScale = ContentScale.Crop,
      modifier = Modifier.size(36.dp * scale).clip(RoundedCornerShape(14.dp)),
    )

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = metadata.title,
        style =
          MaterialTheme.typography.labelLarge.copy(
            fontSize = (12.5f * scale).sp,
            fontWeight = FontWeight.Bold,
          ),
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      val artistLine = metadata.artists.joinToString(", ") { it.name }.ifBlank { "Sonance" }
      val metaTag =
        listOfNotNull(artistLine, state.qualityLabel, state.outputLabel).joinToString(" · ")
      Text(
        text = metaTag,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = (10.5f * scale).sp),
        color = Color.White.copy(alpha = 0.74f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    IslandLiquidSpectrum(
      isPlaying = state.isPlaying,
      color = spectrumColor,
      style = state.visualizerStyle,
      barWidthDp = 2.6f * scale,
      maxHeightDp = 16f * scale,
    )
  }
}
