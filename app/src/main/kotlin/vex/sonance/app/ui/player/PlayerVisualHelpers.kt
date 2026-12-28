package vex.sonance.app.ui.player

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp as lerpFloat
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vex.sonance.app.R
import vex.sonance.app.constants.PlayerBackgroundStyle
import vex.sonance.app.constants.PlayerButtonsStyle
import vex.sonance.app.extensions.togglePlayPause
import vex.sonance.app.playback.CastConnectionHandler
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.theme.PlayerColorExtractor
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.rememberStageReducedMotion

@Composable
internal fun rememberPlayerReducedMotion(context: Context = LocalContext.current): Boolean =
  rememberStageReducedMotion()

@Composable
internal fun stageDeckTrackBrush(accent: Color = SonanceStageTokens.colors.accent): Brush =
  remember(accent) {
    Brush.horizontalGradient(
      colors = listOf(accent.copy(alpha = 0.65f), accent, Color.White.copy(alpha = 0.85f).let { lerp(accent, it, 0.25f) })
    )
  }

internal fun contrastIconTintForButton(
  buttonBg: Color,
  backdropFallback: Color = Color(0xFF121217),
): Color {
  val resolvedBg =
    if (buttonBg.alpha < 0.99f) {
      val opaqueBackdrop =
        if (backdropFallback.alpha < 0.99f) backdropFallback.copy(alpha = 1f)
        else backdropFallback
      buttonBg.compositeOver(opaqueBackdrop)
    } else {
      buttonBg
    }
  return if (resolvedBg.luminance() > 0.35f) Color(0xFF0E1014) else Color(0xFFF8FAFC)
}

internal val LocalPlayerButtonsStyle = compositionLocalOf { PlayerButtonsStyle.DEFAULT }

internal data class StageKeyVisualStyle(
  val containerColor: Color,
  val borderColor: Color,
  val iconTint: Color,
  val accentColor: Color,
  val isClean: Boolean,
)

private fun contrastRatio(a: Color, b: Color): Float {
  val l1 = a.luminance()
  val l2 = b.luminance()
  return (maxOf(l1, l2) + 0.05f) / (minOf(l1, l2) + 0.05f)
}

@Composable
internal fun resolveStageButtonAccent(
  style: PlayerButtonsStyle = LocalPlayerButtonsStyle.current,
): Color {
  val colors = SonanceStageTokens.colors
  if (style != PlayerButtonsStyle.TERTIARY) return colors.accent
  val tertiary = MaterialTheme.colorScheme.tertiary
  return if (
    tertiary.isSpecified &&
      tertiary != colors.accent &&
      contrastRatio(tertiary, colors.tray) >= 2.4f
  ) {
    tertiary
  } else if (colors.secondary.isSpecified && colors.secondary != colors.accent) {
    colors.secondary
  } else {
    colors.accent
  }
}

@Composable
internal fun rememberStageKeyVisualStyle(
  enabled: Boolean,
  isActive: Boolean,
  isPrimaryActuator: Boolean = false,
  isHovered: Boolean = false,
  isPressed: Boolean = false,
  isFocused: Boolean = false,
): StageKeyVisualStyle {
  val colors = SonanceStageTokens.colors
  val buttonsStyle = LocalPlayerButtonsStyle.current
  val accent = resolveStageButtonAccent(buttonsStyle)
  val isClean = buttonsStyle == PlayerButtonsStyle.MINIMAL
  val isTinted =
    buttonsStyle == PlayerButtonsStyle.PRIMARY || buttonsStyle == PlayerButtonsStyle.TERTIARY

  val containerColor =
    when {
      !enabled -> if (isClean) Color.Transparent else colors.disabledSurface
      isPrimaryActuator && isActive -> if (isClean) accent.copy(alpha = 0.16f) else accent
      isClean ->
        when {
          isActive -> accent.copy(alpha = 0.16f)
          isHovered || isPressed -> colors.inkPrimary.copy(alpha = 0.12f)
          else -> Color.Transparent
        }
      isActive -> accent.copy(alpha = if (isTinted) 0.24f else 0.16f)
      isHovered || isPressed -> if (isTinted) accent.copy(alpha = 0.20f) else colors.elevated
      else -> if (isTinted) accent.copy(alpha = 0.13f) else colors.sleeve
    }

  val borderColor =
    when {
      isFocused -> accent
      isClean -> if (isActive && enabled) accent.copy(alpha = 0.42f) else Color.Transparent
      isActive && enabled -> accent
      !enabled -> colors.border.copy(alpha = 0.45f)
      isHovered -> if (isTinted) accent.copy(alpha = 0.72f) else colors.borderStrong
      else -> if (isTinted) accent.copy(alpha = 0.35f) else colors.border
    }

  val iconTint =
    when {
      !enabled -> colors.disabledInk
      isPrimaryActuator && isClean ->
        if (isActive) accent else contrastIconTintForButton(containerColor, colors.tray)
      isPrimaryActuator -> contrastIconTintForButton(containerColor, colors.tray)
      isActive -> accent
      isTinted -> accent
      else -> contrastIconTintForButton(containerColor, colors.tray)
    }

  return StageKeyVisualStyle(
    containerColor = containerColor,
    borderColor = borderColor,
    iconTint = iconTint,
    accentColor = accent,
    isClean = isClean,
  )
}

@Composable
internal fun StageTransportKey(
  @DrawableRes iconRes: Int,
  contentDescription: String,
  width: Dp,
  height: Dp,
  enabled: Boolean,
  isActive: Boolean,
  isPrimaryActuator: Boolean,
  reducedMotion: Boolean,
  interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
  badgeText: String? = null,
  disabledReason: String? = null,
  customContainerColor: Color? = null,
  customBorderColor: Color? = null,
  customIconTint: Color? = null,
  iconSize: Dp = 20.dp,
  shape: Shape = SonanceStageTokens.shapes.control,
  onClick: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val isLikeIcon = iconRes == R.drawable.favorite || iconRes == R.drawable.favorite_border
  var previousActive by remember { mutableStateOf(isActive) }
  val likePopAnim = remember { Animatable(1f) }
  val likeRingAnim = remember { Animatable(0f) }
  LaunchedEffect(isActive, isLikeIcon, reducedMotion) {
    if (isLikeIcon && isActive && !previousActive && !reducedMotion) {
      likeRingAnim.snapTo(0f)
      likePopAnim.snapTo(0.76f)
      likePopAnim.animateTo(1.26f, spring(dampingRatio = 0.45f, stiffness = 700f))
      likePopAnim.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 460f))
    }
    previousActive = isActive
  }
  LaunchedEffect(isActive, isLikeIcon, reducedMotion) {
    if (isLikeIcon && isActive && !reducedMotion) {
      likeRingAnim.snapTo(0.05f)
      likeRingAnim.animateTo(1f, tween(340))
      likeRingAnim.snapTo(0f)
    } else {
      likeRingAnim.snapTo(0f)
    }
  }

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
      label = "stageTransportScale",
    )

  val keyStyle =
    rememberStageKeyVisualStyle(
      enabled = enabled,
      isActive = isActive,
      isPrimaryActuator = isPrimaryActuator,
      isHovered = isHovered,
      isPressed = isPressed,
      isFocused = isFocused,
    )

  val targetBg = customContainerColor ?: keyStyle.containerColor
  val bgAnimated by
    animateColorAsState(
      targetValue = targetBg,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "stageTransportBg",
    )

  val borderColor by
    animateColorAsState(
      targetValue =
        when {
          isFocused -> keyStyle.accentColor
          customBorderColor != null -> customBorderColor
          else -> keyStyle.borderColor
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "stageTransportBorder",
    )

  val resolvedTint =
    customIconTint
      ?: when {
        customContainerColor != null && enabled && !isActive ->
          contrastIconTintForButton(customContainerColor, colors.tray)
        else -> keyStyle.iconTint
      }
  val tint by
    animateColorAsState(
      targetValue = resolvedTint,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "stageTransportTint",
    )

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.width(width)
        .height(height)
        .drawBehind {
          val ringP = likeRingAnim.value
          if (isLikeIcon && ringP > 0f && ringP < 1f) {
            val radius = (size.minDimension * 0.42f) + (size.minDimension * 0.34f * ringP)
            drawCircle(
              color = colors.accent.copy(alpha = (1f - ringP) * 0.55f),
              radius = radius,
              style = Stroke(width = 2.dp.toPx() * (1f - ringP * 0.5f)),
            )
          }
        }
        .graphicsLayer {
          scaleX = scale * (if (isLikeIcon) likePopAnim.value else 1f)
          scaleY = scale * (if (isLikeIcon) likePopAnim.value else 1f)
        }
        .then(
          if (isFocused) {
            Modifier.border(2.dp, colors.accent, shape).padding(2.dp)
          } else {
            Modifier
          }
        )
        .alpha(if (enabled) 1f else 0.62f)
        .clip(shape)
        .background(bgAnimated)
        .border(if (isActive && enabled) 1.4.dp else 1.dp, borderColor, shape)
        .hoverable(interactionSource, enabled = enabled)
        .focusable(interactionSource = interactionSource)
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
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          enabled = enabled,
          role = Role.Button,
          onClick = onClick,
        )
        .semantics {
          this.contentDescription = contentDescription
          if (!enabled) {
            disabled()
            if (!disabledReason.isNullOrBlank()) {
              stateDescription = disabledReason
            }
          }
        },
  ) {
    if (badgeText != null) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedContent(
          targetState = iconRes,
          transitionSpec = {
            if (reducedMotion) EnterTransition.None togetherWith ExitTransition.None
            else (scaleIn(initialScale = 0.72f, animationSpec = SonanceStageTokens.motion.springExpressive(false)) +
              fadeIn(SonanceStageTokens.motion.spec(140, false))) togetherWith
              (scaleOut(targetScale = 0.72f, animationSpec = SonanceStageTokens.motion.spec(110, false)) +
                fadeOut(SonanceStageTokens.motion.spec(110, false)))
          },
          label = "stageTransportBadgeIcon",
        ) { targetIcon ->
          Icon(
            painter = painterResource(targetIcon),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size((iconSize.value - 3f).dp),
          )
        }
        Text(
          text = badgeText,
          style = SonanceStageTokens.type.microTag.copy(fontSize = 8.sp, lineHeight = 10.sp),
          color = keyStyle.accentColor,
        )
      }
    } else if (iconRes == R.drawable.play || iconRes == R.drawable.pause) {
      StageMorphPlayPauseGlyph(
        isPlaying = iconRes == R.drawable.pause,
        color = tint,
        reducedMotion = reducedMotion,
        modifier = Modifier.size(iconSize),
      )
    } else {
      AnimatedContent(
        targetState = iconRes,
        transitionSpec = {
          if (reducedMotion) EnterTransition.None togetherWith ExitTransition.None
          else (scaleIn(initialScale = 0.72f, animationSpec = SonanceStageTokens.motion.springExpressive(false)) +
            fadeIn(SonanceStageTokens.motion.spec(140, false))) togetherWith
            (scaleOut(targetScale = 0.72f, animationSpec = SonanceStageTokens.motion.spec(110, false)) +
              fadeOut(SonanceStageTokens.motion.spec(110, false)))
        },
        label = "stageTransportIcon",
      ) { targetIcon ->
        Icon(
          painter = painterResource(targetIcon),
          contentDescription = null,
          tint = tint,
          modifier = Modifier.size(iconSize),
        )
      }
    }
  }
}

@Composable
internal fun StageMorphPlayPauseGlyph(
  isPlaying: Boolean,
  color: Color,
  reducedMotion: Boolean,
  modifier: Modifier = Modifier,
) {
  val morph by
    animateFloatAsState(
      targetValue = if (isPlaying) 1f else 0f,
      animationSpec =
        if (reducedMotion) snap()
        else spring(dampingRatio = 0.62f, stiffness = 480f),
      label = "stageMorphPlayPause",
    )
  val path = remember { Path() }

  Canvas(modifier = modifier) {
    val t = morph.coerceIn(0f, 1.15f)
    val w = size.width
    val h = size.height

    // Left bar / left half of play triangle
    path.reset()
    path.moveTo(w * lerpFloat(0.24f, 0.21f, t), h * lerpFloat(0.16f, 0.19f, t))
    path.lineTo(w * lerpFloat(0.52f, 0.41f, t), h * lerpFloat(0.32f, 0.19f, t))
    path.lineTo(w * lerpFloat(0.52f, 0.41f, t), h * lerpFloat(0.68f, 0.81f, t))
    path.lineTo(w * lerpFloat(0.24f, 0.21f, t), h * lerpFloat(0.84f, 0.81f, t))
    path.close()
    drawPath(path = path, color = color)

    // Right bar / tip half of play triangle
    path.reset()
    path.moveTo(w * lerpFloat(0.50f, 0.59f, t), h * lerpFloat(0.31f, 0.19f, t))
    path.lineTo(w * lerpFloat(0.84f, 0.79f, t), h * lerpFloat(0.50f, 0.19f, t))
    path.lineTo(w * lerpFloat(0.84f, 0.79f, t), h * lerpFloat(0.50f, 0.81f, t))
    path.lineTo(w * lerpFloat(0.50f, 0.59f, t), h * lerpFloat(0.69f, 0.81f, t))
    path.close()
    drawPath(path = path, color = color)
  }
}

@Composable
internal fun StageLabeledActionKey(
  label: String,
  @DrawableRes iconRes: Int,
  isAccent: Boolean,
  @Suppress("UNUSED_PARAMETER") reducedMotion: Boolean,
  onClick: () -> Unit,
) {
  StageActionButton(
    label = label,
    onClick = onClick,
    tone = if (isAccent) StageButtonTone.Primary else StageButtonTone.Secondary,
    leadingIconRes = iconRes,
    shape = SonanceStageTokens.shapes.control,
    minHeight = 42.dp,
  )
}

internal suspend fun extractArtworkGradientColors(
  context: Context,
  thumbnailUrl: String,
  style: PlayerBackgroundStyle,
  fallbackColor: Int,
  memoryCacheKey: String,
): List<Color>? =
  withContext(Dispatchers.IO) {
    runCatching {
      val result =
        context.imageLoader.execute(
          ImageRequest.Builder(context)
            .data(thumbnailUrl)
            .memoryCacheKey(memoryCacheKey)
            .allowHardware(false)
            .size(128, 128)
            .build()
        )
      val bitmap = result.image?.toBitmap() ?: return@runCatching null
      val palette = Palette.from(bitmap).maximumColorCount(24).generate()
      when (style) {
        PlayerBackgroundStyle.GRADIENT ->
          PlayerColorExtractor.extractGradientColors(palette = palette, fallbackColor = fallbackColor)
        PlayerBackgroundStyle.GLOW_ANIMATED ->
          PlayerColorExtractor.extractGlowAnimatedColors(palette = palette, fallbackColor = fallbackColor)
        else -> null
      }
    }.getOrNull()
  }

internal fun handleTransportPlayPause(
  isListenTogetherGuest: Boolean,
  isCasting: Boolean,
  castIsPlaying: Boolean,
  castHandler: CastConnectionHandler?,
  playbackState: Int,
  playerConnection: PlayerConnection,
) {
  when {
    isListenTogetherGuest -> playerConnection.toggleMute()
    isCasting -> if (castIsPlaying) castHandler?.pause() else castHandler?.play()
    playbackState == Player.STATE_ENDED -> {
      playerConnection.player.seekTo(0, 0)
      playerConnection.player.playWhenReady = true
    }
    else -> playerConnection.player.togglePlayPause()
  }
}

@Composable
internal fun <T> rememberAudioRouteState(
  context: Context,
  queryConnected: () -> T,
): State<T> {
  val state = remember { mutableStateOf(queryConnected()) }
  DisposableEffect(context) {
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    val deviceCallback =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && audioManager != null) {
        object : AudioDeviceCallback() {
          override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            state.value = queryConnected()
          }

          override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            state.value = queryConnected()
          }
        }
      } else {
        null
      }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && deviceCallback != null) {
      audioManager?.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
    }

    val receiver =
      object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
          state.value = queryConnected()
        }
      }
    val filter =
      IntentFilter().apply {
        addAction(Intent.ACTION_HEADSET_PLUG)
        addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
      }
    runCatching { context.registerReceiver(receiver, filter) }

    onDispose {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && deviceCallback != null) {
        runCatching { audioManager?.unregisterAudioDeviceCallback(deviceCallback) }
      }
      runCatching { context.unregisterReceiver(receiver) }
    }
  }
  return state
}

internal fun computePhaseOscillation(timeMs: Long, periodMs: Long = 2000L): Float {
  if (periodMs <= 0L) return 0f
  val phase = (timeMs % periodMs).toDouble() / periodMs.toDouble()
  return ((sin(phase * 2.0 * PI) + 1.0) * 0.5).toFloat()
}

internal fun quantizeStepFraction(fraction: Float, steps: Int = 10): Float {
  val safeSteps = steps.coerceAtLeast(1)
  return floor((fraction.coerceIn(0f, 1f) * safeSteps).toDouble()).toFloat() / safeSteps
}
