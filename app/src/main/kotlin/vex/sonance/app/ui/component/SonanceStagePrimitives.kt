package vex.sonance.app.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import vex.sonance.app.R
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.StageSurfaceRole
import vex.sonance.app.ui.theme.rememberStageReducedMotion
import vex.sonance.app.ui.theme.resolveStageCardSurface
import vex.sonance.app.ui.theme.stageCardSurface

enum class StageTone {
  Neutral,
  Accent,
  Success,
  Warning,
  Danger,
}

@Composable
fun StagePill(
  text: String,
  modifier: Modifier = Modifier,
  tone: StageTone = StageTone.Neutral,
  leadingIcon: Painter? = null,
) {
  val colors = SonanceStageTokens.colors
  val (bg, fg, stroke) =
    when (tone) {
      StageTone.Neutral -> Triple(colors.elevated, colors.inkSecondary, colors.border)
      StageTone.Accent ->
        Triple(colors.accent.copy(alpha = 0.14f), colors.accent, colors.accent.copy(alpha = 0.45f))
      StageTone.Success ->
        Triple(colors.success.copy(alpha = 0.14f), colors.success, colors.success.copy(alpha = 0.45f))
      StageTone.Warning ->
        Triple(colors.warning.copy(alpha = 0.14f), colors.warning, colors.warning.copy(alpha = 0.45f))
      StageTone.Danger ->
        Triple(colors.error.copy(alpha = 0.14f), colors.error, colors.error.copy(alpha = 0.45f))
    }
  Surface(
    modifier = modifier,
    shape = SonanceStageTokens.shapes.tag,
    color = bg,
    border = BorderStroke(1.dp, stroke),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      if (leadingIcon != null) {
        Icon(
          painter = leadingIcon,
          contentDescription = null,
          tint = fg,
          modifier = Modifier.size(13.dp),
        )
      }
      Text(
        text = text,
        style = SonanceStageTokens.type.microTag,
        color = fg,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

enum class StageButtonTone {
  Primary,
  Secondary,
  Ghost,
  Danger,
}

@Composable
fun StageActionButton(
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  tone: StageButtonTone = StageButtonTone.Primary,
  enabled: Boolean = true,
  disabledReason: String? = null,
  isLoading: Boolean = false,
  errorText: String? = null,
  successText: String? = null,
  leading: (@Composable () -> Unit)? = null,
  leadingIcon: ImageVector? = null,
  leadingIconRes: Int? = null,
  shape: Shape = SonanceStageTokens.shapes.control,
  minHeight: Dp = 38.dp,
  fillWidth: Boolean = false,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val canTrigger = enabled && !isLoading
  val pressScale by
    animateFloatAsState(
      targetValue =
        when {
          !canTrigger -> 1f
          isPressed -> 0.96f
          isHovered -> 1.015f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "stageActionScale",
    )
  val liftOffsetY by
    animateDpAsState(
      targetValue =
        when {
          !canTrigger -> 0.dp
          isPressed -> 1.5.dp
          isHovered -> (-1.5).dp
          else -> 0.dp
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "stageActionLift",
    )

  val baseContainer =
    when {
      !enabled -> colors.disabledSurface
      errorText != null -> colors.error.copy(alpha = 0.16f)
      successText != null -> colors.success.copy(alpha = 0.18f)
      tone == StageButtonTone.Primary -> colors.accent
      tone == StageButtonTone.Secondary -> colors.elevated
      tone == StageButtonTone.Danger -> colors.error
      else -> Color.Transparent
    }
  val activeContainer =
    when {
      !canTrigger -> baseContainer
      isPressed && tone == StageButtonTone.Primary -> colors.accent.copy(alpha = 0.88f)
      isHovered && tone == StageButtonTone.Ghost -> colors.sleeve
      isHovered && tone == StageButtonTone.Secondary -> colors.sleeve
      else -> baseContainer
    }
  val containerColor by
    animateColorAsState(
      targetValue = activeContainer,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "stageActionContainer",
    )

  val contentColor =
    when {
      !enabled -> colors.disabledInk
      errorText != null -> colors.error
      successText != null -> colors.success
      tone == StageButtonTone.Primary -> colors.onAccent
      tone == StageButtonTone.Danger -> colors.onError
      tone == StageButtonTone.Secondary -> colors.inkPrimary
      else -> colors.inkPrimary
    }

  val borderColor =
    when {
      isFocused -> colors.accent
      errorText != null -> colors.error
      successText != null -> colors.success
      !enabled -> colors.border.copy(alpha = 0.55f)
      tone == StageButtonTone.Ghost -> colors.border
      tone == StageButtonTone.Secondary -> colors.borderStrong
      else -> Color.Transparent
    }

  val density = LocalDensity.current
  val liftPx = with(density) { liftOffsetY.toPx() }
  val glassConfig = LocalGlassEffectConfig.current
  val requestedLiquidGlass =
    enabled &&
      tone != StageButtonTone.Primary &&
      glassConfig.isEnabledFor(GlassComponent.CONTROLS) &&
      isGlassSupported()
  val staticBackdrop = if (requestedLiquidGlass) LocalStaticGlassBackdrop.current else null
  val screenBackdrop = LocalScreenBackdrop.current
  val glassBackdrop =
    if (requestedLiquidGlass && staticBackdrop == null) {
      screenBackdrop ?: LocalAppBackdrop.current
    } else {
      null
    }
  val useStaticGlass = staticBackdrop != null
  val useLiquidGlass = useStaticGlass || glassBackdrop != null
  val glassShape = (shape as? CornerBasedShape) ?: RoundedCornerShape(14.dp)
  val glassTint =
    if (useStaticGlass) {
      glassResolvedSurfaceTint(glassConfig, MaterialTheme.colorScheme.surface.luminance() > 0.5f)
    } else {
      Color.Transparent
    }

  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Box(
      modifier =
        Modifier
          .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
          .defaultMinSize(minHeight = minHeight)
          .graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
            translationY = liftPx
          }
          .then(
            if (isFocused) {
              Modifier
                .border(2.dp, colors.accent, shape)
                .padding(3.dp)
            } else {
              Modifier
            }
          )
          .then(
            if (staticBackdrop != null) {
              Modifier.clip(shape).staticBlurredGlass(staticBackdrop, glassTint)
            } else if (glassBackdrop != null) {
              Modifier.liquidGlass(
                config = glassConfig,
                shape = glassShape,
                applyEdgeEffects = true,
                backdrop = glassBackdrop,
              ).clip(shape)
            } else {
              Modifier.clip(shape)
            }
          )
          .then(if (!useLiquidGlass) Modifier.background(containerColor, shape) else Modifier)
          .then(
            if (borderColor != Color.Transparent && (!useLiquidGlass || useStaticGlass || isFocused)) {
              Modifier.border(
                if (isFocused) 1.5.dp else 1.dp,
                if (useStaticGlass && !isFocused && borderColor == Color.Transparent) colors.border else borderColor,
                shape,
              )
            } else if (useStaticGlass) {
              Modifier.border(1.dp, Color.White.copy(alpha = if (colors.isDark) 0.24f else 0.55f), shape)
            } else {
              Modifier
            }
          )
          .hoverable(interactionSource = interactionSource, enabled = canTrigger)
          .focusable(interactionSource = interactionSource)
          .onPreviewKeyEvent { keyEvent ->
            if (
              canTrigger &&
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
            enabled = canTrigger,
            role = Role.Button,
            onClick = onClick,
          )
          .semantics {
            role = Role.Button
            if (!enabled) {
              disabled()
              if (!disabledReason.isNullOrBlank()) {
                stateDescription = disabledReason
              }
            } else if (isLoading) {
              stateDescription = "Memproses"
            }
          }
          .padding(horizontal = 14.dp, vertical = 8.dp),
      contentAlignment = Alignment.Center,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        when {
          isLoading ->
            CircularProgressIndicator(
              modifier = Modifier.size(15.dp),
              strokeWidth = 2.dp,
              color = contentColor,
            )
          leading != null -> leading()
          leadingIcon != null ->
            Icon(
              imageVector = leadingIcon,
              contentDescription = null,
              tint = contentColor,
              modifier = Modifier.size(16.dp),
            )
          leadingIconRes != null ->
            Icon(
              painter = painterResource(leadingIconRes),
              contentDescription = null,
              tint = contentColor,
              modifier = Modifier.size(16.dp),
            )
        }
        Text(
          text = label,
          style = SonanceStageTokens.type.labelStrong,
          color = contentColor,
          softWrap = !fillWidth && leading == null && leadingIcon == null && leadingIconRes == null,
          maxLines = if (fillWidth) 2 else 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    if (!enabled && !disabledReason.isNullOrBlank()) {
      Text(
        text = disabledReason,
        style = SonanceStageTokens.type.caption,
        color = colors.inkSecondary,
        modifier = Modifier.padding(horizontal = 4.dp),
      )
    }
    if (!errorText.isNullOrBlank()) {
      Text(
        text = errorText,
        style = SonanceStageTokens.type.caption,
        color = colors.error,
        modifier =
          Modifier.padding(horizontal = 4.dp).semantics {
            liveRegion = LiveRegionMode.Assertive
          },
      )
    } else if (!successText.isNullOrBlank()) {
      Text(
        text = successText,
        style = SonanceStageTokens.type.caption,
        color = colors.success,
        modifier =
          Modifier.padding(horizontal = 4.dp).semantics {
            liveRegion = LiveRegionMode.Polite
          },
      )
    }
  }
}

@Composable
fun StageKeyButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  contentDescription: String = "",
  size: Dp = 38.dp,
  selected: Boolean = false,
  enabled: Boolean = true,
  disabledReason: String? = null,
  shape: Shape = SonanceStageTokens.shapes.control,
  containerColor: Color? = null,
  contentColor: Color? = null,
  content: @Composable () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val pressScale by
    animateFloatAsState(
      targetValue =
        when {
          !enabled -> 1f
          isPressed -> 0.91f
          isHovered -> 1.05f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "stageKeyScale",
    )

  val resolvedBg =
    when {
      !enabled -> colors.disabledSurface
      selected -> colors.accent
      containerColor != null -> containerColor
      isHovered -> colors.elevated
      else -> colors.sleeve
    }
  val bgAnimated by
    animateColorAsState(
      targetValue = resolvedBg,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "stageKeyBg",
    )
  val borderColor =
    when {
      isFocused -> colors.accent
      selected -> colors.accent
      !enabled -> colors.border.copy(alpha = 0.5f)
      isHovered -> colors.borderStrong
      else -> colors.border
    }
  val resolvedTint =
    when {
      !enabled -> colors.disabledInk
      selected -> colors.onAccent
      contentColor != null -> contentColor
      else -> colors.inkPrimary
    }

  val glassConfig = LocalGlassEffectConfig.current
  val requestedLiquidGlass =
    enabled &&
      !selected &&
      containerColor == null &&
      glassConfig.isEnabledFor(GlassComponent.CONTROLS) &&
      isGlassSupported()
  val staticBackdrop = if (requestedLiquidGlass) LocalStaticGlassBackdrop.current else null
  val glassBackdrop =
    if (requestedLiquidGlass && staticBackdrop == null) {
      LocalScreenBackdrop.current ?: LocalAppBackdrop.current
    } else {
      null
    }
  val useStaticGlass = staticBackdrop != null
  val useLiquidGlass = useStaticGlass || glassBackdrop != null
  val glassShape = (shape as? CornerBasedShape) ?: CircleShape
  val glassTint =
    if (useStaticGlass) {
      glassResolvedSurfaceTint(glassConfig, MaterialTheme.colorScheme.surface.luminance() > 0.5f)
    } else {
      Color.Transparent
    }

  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Box(
      modifier =
        modifier
          .size(size)
          .graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
          }
          .then(
            if (isFocused) {
              Modifier.border(2.dp, colors.accent, shape).padding(2.dp)
            } else {
              Modifier
            }
          )
          .then(
            if (staticBackdrop != null) {
              Modifier.clip(shape).staticBlurredGlass(staticBackdrop, glassTint)
            } else if (glassBackdrop != null) {
              Modifier.liquidGlass(
                config = glassConfig,
                shape = glassShape,
                applyEdgeEffects = true,
                backdrop = glassBackdrop,
              ).clip(shape)
            } else {
              Modifier.clip(shape)
            }
          )
          .then(if (!useLiquidGlass) Modifier.background(bgAnimated, shape) else Modifier)
          .then(
            if (!useLiquidGlass || isFocused) {
              Modifier.border(1.dp, borderColor, shape)
            } else if (useStaticGlass) {
              Modifier.border(1.dp, Color.White.copy(alpha = if (colors.isDark) 0.24f else 0.55f), shape)
            } else {
              Modifier
            }
          )
          .hoverable(interactionSource = interactionSource, enabled = enabled)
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
            role = Role.Button
            if (!enabled) {
              disabled()
              if (!disabledReason.isNullOrBlank()) {
                stateDescription = disabledReason
              }
            }
          },
      contentAlignment = Alignment.Center,
    ) {
      CompositionLocalProviderContentColor(resolvedTint, content)
    }
    if (!enabled && !disabledReason.isNullOrBlank()) {
      Text(
        text = disabledReason,
        style = SonanceStageTokens.type.microTag,
        color = colors.inkSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 3.dp).widthIn(max = 96.dp),
      )
    }
  }
}

@Composable
private fun CompositionLocalProviderContentColor(
  color: Color,
  content: @Composable () -> Unit,
) {
  androidx.compose.runtime.CompositionLocalProvider(
    androidx.compose.material3.LocalContentColor provides color,
    content = content,
  )
}

@Composable
fun StageSurfaceRow(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  selected: Boolean = false,
  enabled: Boolean = true,
  shape: Shape = SonanceStageTokens.shapes.row,
  surfaceRole: StageSurfaceRole = StageSurfaceRole.SETTINGS_ROW,
  containerColor: Color = Color.Unspecified,
  elevationTiltDeg: Float = 0f,
  content: @Composable RowScope.() -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue =
        when {
          !enabled -> 1f
          isPressed -> 0.985f
          isHovered -> 1.008f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "stageRowScale",
    )
  val shiftX by
    animateDpAsState(
      targetValue = if (enabled && isHovered) 3.dp else 0.dp,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "stageRowShift",
    )
  val surfaceSpec =
    resolveStageCardSurface(
      role = surfaceRole,
      colors = colors,
      baseColor = if (containerColor != Color.Unspecified) containerColor else colors.sleeve,
      isActive = selected,
      isHovered = isHovered,
      isFocused = isFocused,
      enabled = enabled,
    )
  val bg by
    animateColorAsState(
      targetValue = surfaceSpec.containerColor,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "stageRowBg",
    )

  val density = LocalDensity.current
  val shiftPx = with(density) { shiftX.toPx() }

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
          translationX = shiftPx
          if (!reducedMotion && elevationTiltDeg != 0f) {
            rotationZ = elevationTiltDeg
          }
        }
        .then(
          if (isFocused) {
            Modifier.border(2.dp, colors.accent, shape).padding(2.dp)
          } else {
            Modifier
          }
        )
        .stageCardSurface(
          spec = surfaceSpec,
          shape = shape,
          animatedBg = bg,
        )
        .hoverable(interactionSource = interactionSource, enabled = enabled)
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
        .padding(horizontal = 12.dp, vertical = 9.dp),
    verticalAlignment = Alignment.CenterVertically,
    content = content,
  )
}

@Composable
fun StageInputField(
  value: String,
  onValueChange: (String) -> Unit,
  placeholder: String,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  singleLine: Boolean = true,
  errorText: String? = null,
  helperText: String? = null,
  leadingIcon: @Composable (() -> Unit)? = null,
  trailingIcon: @Composable (() -> Unit)? = null,
  placeholderContent: @Composable (() -> Unit)? = null,
  keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
  keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val interactionSource = remember { MutableInteractionSource() }
  val isFocused by interactionSource.collectIsFocusedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()

  val borderColor by
    animateColorAsState(
      targetValue =
        when {
          !enabled -> colors.border.copy(alpha = 0.5f)
          errorText != null -> colors.error
          isFocused -> colors.accent
          isHovered -> colors.borderStrong
          else -> colors.border
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "stageInputBorder",
    )

  val glassConfig = LocalGlassEffectConfig.current
  val requestedLiquidGlass =
    enabled && glassConfig.isEnabledFor(GlassComponent.CONTROLS) && isGlassSupported()
  val staticBackdrop = if (requestedLiquidGlass) LocalStaticGlassBackdrop.current else null
  val glassBackdrop =
    if (requestedLiquidGlass && staticBackdrop == null) {
      LocalScreenBackdrop.current ?: LocalAppBackdrop.current
    } else {
      null
    }
  val useStaticGlass = staticBackdrop != null
  val useLiquidGlass = useStaticGlass || glassBackdrop != null
  val controlShape = (SonanceStageTokens.shapes.control as? CornerBasedShape) ?: RoundedCornerShape(14.dp)
  val glassTint =
    if (useStaticGlass) {
      glassResolvedSurfaceTint(glassConfig, MaterialTheme.colorScheme.surface.luminance() > 0.5f)
    } else {
      Color.Transparent
    }

  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .then(
            if (staticBackdrop != null) {
              Modifier.clip(SonanceStageTokens.shapes.control).staticBlurredGlass(staticBackdrop, glassTint)
            } else if (glassBackdrop != null) {
              Modifier.liquidGlass(
                config = glassConfig,
                shape = controlShape,
                applyEdgeEffects = false,
                backdrop = glassBackdrop,
              ).clip(SonanceStageTokens.shapes.control)
            } else {
              Modifier.clip(SonanceStageTokens.shapes.control)
            }
          )
          .then(
            if (!useLiquidGlass) {
              Modifier.background(if (enabled) colors.elevated else colors.disabledSurface)
            } else {
              Modifier
            }
          )
          .border(if (isFocused) 1.8.dp else 1.dp, borderColor, SonanceStageTokens.shapes.control)
          .hoverable(interactionSource = interactionSource, enabled = enabled)
          .padding(horizontal = 12.dp, vertical = 9.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (leadingIcon != null) {
        leadingIcon()
      }
      Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
        if (value.isEmpty()) {
          if (placeholderContent != null) {
            androidx.compose.runtime.CompositionLocalProvider(
              androidx.compose.material3.LocalContentColor provides colors.inkMuted
            ) {
              androidx.compose.material3.ProvideTextStyle(SonanceStageTokens.type.body) {
                placeholderContent()
              }
            }
          } else {
            Text(
              text = placeholder,
              style = SonanceStageTokens.type.body,
              color = colors.inkMuted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        BasicTextField(
          value = value,
          onValueChange = onValueChange,
          enabled = enabled,
          singleLine = singleLine,
          interactionSource = interactionSource,
          textStyle = SonanceStageTokens.type.body.copy(color = colors.inkPrimary),
          cursorBrush = SolidColor(colors.accent),
          keyboardOptions = keyboardOptions,
          keyboardActions = keyboardActions,
          modifier = Modifier.fillMaxWidth(),
        )
      }
      if (trailingIcon != null) {
        trailingIcon()
      }
    }
    if (!errorText.isNullOrBlank()) {
      Text(
        text = errorText,
        style = SonanceStageTokens.type.caption,
        color = colors.error,
        modifier =
          Modifier.padding(horizontal = 4.dp).semantics {
            liveRegion = LiveRegionMode.Assertive
          },
      )
    } else if (!helperText.isNullOrBlank()) {
      Text(
        text = helperText,
        style = SonanceStageTokens.type.caption,
        color = colors.inkSecondary,
        modifier = Modifier.padding(horizontal = 4.dp),
      )
    }
  }
}

@Composable
fun StageTopHeader(
  kicker: String,
  title: String,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  onBack: (() -> Unit)? = null,
  actions: @Composable RowScope.() -> Unit = {},
) {
  val colors = SonanceStageTokens.colors
  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = SonanceStageTokens.spacing.screenHorizontal),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.weight(1f),
      ) {
        if (onBack != null) {
          StageKeyButton(
            contentDescription = "Kembali",
            onClick = onBack,
            size = 34.dp,
            shape = SonanceStageTokens.shapes.orb,
          ) {
            Icon(
              painter = painterResource(R.drawable.arrow_back),
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
          }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = kicker.uppercase(),
            style = SonanceStageTokens.type.microTag,
            color = colors.accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = title,
            style = SonanceStageTokens.type.stageDisplay,
            color = colors.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = actions,
      )
    }
    if (!subtitle.isNullOrBlank()) {
      Text(
        text = subtitle,
        style = SonanceStageTokens.type.body,
        color = colors.inkSecondary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun <T> StageSegmentedTabs(
  items: List<T>,
  selectedItem: T,
  onSelect: (T) -> Unit,
  labelProvider: (T) -> String,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  Row(
    modifier =
      modifier
        .clip(SonanceStageTokens.shapes.control)
        .background(colors.tray)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.control)
        .padding(4.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    items.forEach { item ->
      val isSelected = item == selectedItem
      val interactionSource = remember(item) { MutableInteractionSource() }
      val isFocused by interactionSource.collectIsFocusedAsState()
      val isPressed by interactionSource.collectIsPressedAsState()
      val scale by
        animateFloatAsState(
          targetValue = if (isPressed) 0.95f else 1f,
          animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
          label = "stageTabScale",
        )
      val bg by
        animateColorAsState(
          targetValue = if (isSelected) colors.accent else Color.Transparent,
          animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
          label = "stageTabBg",
        )
      Box(
        modifier =
          Modifier
            .weight(1f)
            .graphicsLayer {
              scaleX = scale
              scaleY = scale
            }
            .then(
              if (isFocused) {
                Modifier.border(2.dp, colors.accent, SonanceStageTokens.shapes.tag).padding(2.dp)
              } else {
                Modifier
              }
            )
            .clip(SonanceStageTokens.shapes.tag)
            .background(bg)
            .focusable(interactionSource = interactionSource)
            .onPreviewKeyEvent { keyEvent ->
              if (
                keyEvent.type == KeyEventType.KeyUp &&
                  (keyEvent.key == Key.Enter || keyEvent.key == Key.Spacebar)
              ) {
                onSelect(item)
                true
              } else {
                false
              }
            }
            .clickable(
              interactionSource = interactionSource,
              indication = null,
              role = Role.Tab,
              onClick = { onSelect(item) },
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = labelProvider(item),
          style = SonanceStageTokens.type.caption.copy(fontWeight = FontWeight.Bold),
          color = if (isSelected) colors.onAccent else colors.inkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
fun StageStatusStrip(
  message: String,
  modifier: Modifier = Modifier,
  isError: Boolean = false,
  isSuccess: Boolean = false,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
  onDismiss: (() -> Unit)? = null,
) {
  val colors = SonanceStageTokens.colors
  val tint =
    when {
      isError -> colors.error
      isSuccess -> colors.success
      else -> colors.accent
    }
  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .semantics {
          liveRegion = if (isError) LiveRegionMode.Assertive else LiveRegionMode.Polite
        },
    shape = SonanceStageTokens.shapes.control,
    color = tint.copy(alpha = 0.12f),
    border = BorderStroke(1.dp, tint.copy(alpha = 0.48f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = message,
        style = SonanceStageTokens.type.caption,
        color = colors.inkPrimary,
        modifier = Modifier.weight(1f),
      )
      if (!actionLabel.isNullOrBlank() && onAction != null) {
        Spacer(Modifier.width(10.dp))
        Text(
          text = actionLabel,
          style = SonanceStageTokens.type.labelStrong,
          color = tint,
          modifier =
            Modifier
              .clip(SonanceStageTokens.shapes.tag)
              .clickable(role = Role.Button, onClick = onAction)
              .padding(horizontal = 8.dp, vertical = 4.dp),
        )
      } else if (onDismiss != null) {
        Spacer(Modifier.width(8.dp))
        StageKeyButton(
          onClick = onDismiss,
          contentDescription = "Tutup",
          size = 28.dp,
          shape = SonanceStageTokens.shapes.tag,
          contentColor = tint,
        ) {
          Icon(
            painter = painterResource(R.drawable.close),
            contentDescription = null,
            modifier = Modifier.size(14.dp),
          )
        }
      }
    }
  }
}

@Composable
fun StageUndoBar(
  visible: Boolean,
  message: String,
  undoLabel: String = "Urungkan",
  durationMs: Long = 5000L,
  onUndo: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()

  LaunchedEffect(visible, message) {
    if (visible) {
      delay(durationMs)
      onDismiss()
    }
  }

  AnimatedVisibility(
    visible = visible,
    enter =
      if (reducedMotion) fadeIn()
      else fadeIn(tween(150)) + slideInVertically(tween(180)) { it / 2 },
    exit =
      if (reducedMotion) fadeOut()
      else fadeOut(tween(120)) + slideOutVertically(tween(150)) { it / 2 },
    modifier = modifier,
  ) {
    Surface(
      shape = SonanceStageTokens.shapes.sleeve,
      color = colors.elevated,
      border = BorderStroke(1.2.dp, colors.accent.copy(alpha = 0.72f)),
      shadowElevation = 10.dp,
      modifier =
        Modifier
          .fillMaxWidth()
          .semantics {
            liveRegion = LiveRegionMode.Polite
          },
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          painter = painterResource(R.drawable.history),
          contentDescription = null,
          tint = colors.accent,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = message,
          style = SonanceStageTokens.type.body,
          color = colors.inkPrimary,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Surface(
          onClick = onUndo,
          shape = SonanceStageTokens.shapes.tag,
          color = colors.accent,
          modifier = Modifier.wrapContentWidth().defaultMinSize(minHeight = 34.dp),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
          ) {
            Text(
              text = undoLabel,
              style = SonanceStageTokens.type.labelStrong,
              color = colors.onAccent,
              softWrap = false,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}
