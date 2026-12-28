package vex.sonance.app.ui.component

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlin.math.roundToInt
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.R
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.StageSurfaceRole
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.ui.theme.rememberStageReducedMotion
import vex.sonance.app.ui.theme.resolveStageCardSurface
import vex.sonance.app.ui.theme.stageCardSurface

@Composable
internal fun rememberSettingsReducedMotion(context: Context = LocalContext.current): Boolean =
  remember(context) {
    runCatching {
      val anim =
        Settings.Global.getFloat(
          context.contentResolver,
          Settings.Global.ANIMATOR_DURATION_SCALE,
          1f,
        )
      val trans =
        Settings.Global.getFloat(
          context.contentResolver,
          Settings.Global.TRANSITION_ANIMATION_SCALE,
          1f,
        )
      anim == 0f || trans == 0f
    }.getOrDefault(false)
  }

@Composable
private fun StageIconBadge(
  icon: Painter,
  tint: Color,
  isAccentActive: Boolean = false,
  isDestructive: Boolean = false,
) {
  val colors = SonanceStageTokens.colors
  val badgeShape = SonanceStageTokens.shapes.control
  val bgColor =
    when {
      isDestructive -> colors.error.copy(alpha = 0.14f)
      isAccentActive -> colors.accent.copy(alpha = 0.16f)
      else -> colors.elevated
    }
  val borderColor =
    when {
      isDestructive -> colors.error.copy(alpha = 0.45f)
      isAccentActive -> colors.accent.copy(alpha = 0.48f)
      else -> colors.border
    }

  Box(
    modifier =
      Modifier
        .size(30.dp)
        .clip(badgeShape)
        .background(bgColor, badgeShape)
        .border(1.dp, borderColor, badgeShape),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      painter = icon,
      contentDescription = null,
      tint = tint,
      modifier = Modifier.size(15.dp),
    )
  }
  Spacer(Modifier.width(10.dp))
}

@Composable
fun SonanceSectionHeader(
  title: String,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp),
  ) {
    Text(
      text = title.uppercase(),
      style = SonanceStageTokens.type.microTag,
      color = colors.accent,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    HorizontalDivider(
      thickness = 1.dp,
      color = colors.border,
      modifier = Modifier.weight(1f),
    )
  }
}

@Composable
fun <T> SonanceSegmentedControl(
  options: List<Pair<T, String>>,
  selected: T,
  onSelect: (T) -> Unit,
  modifier: Modifier = Modifier,
  activeColor: Color? = null,
  disabledOptions: Set<T> = emptySet(),
) {
  val colors = SonanceStageTokens.colors
  val haptics = LocalHapticFeedback.current
  val reducedMotion = rememberStageReducedMotion()
  val resolvedActive = activeColor ?: colors.accent

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(SonanceStageTokens.shapes.control)
        .background(colors.tray, SonanceStageTokens.shapes.control)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.control)
        .padding(4.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    options.forEach { (value, label) ->
      val isSelected = value == selected
      val isDisabled = value in disabledOptions
      val interactionSource = remember(value) { MutableInteractionSource() }
      val isHovered by interactionSource.collectIsHoveredAsState()
      val isPressed by interactionSource.collectIsPressedAsState()
      val isFocused by interactionSource.collectIsFocusedAsState()

      val scale by
        animateFloatAsState(
          targetValue = if (isPressed && !isDisabled) 0.95f else 1f,
          animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
          label = "segmentScale",
        )
      val bg by
        animateColorAsState(
          targetValue =
            when {
              isSelected -> resolvedActive
              isHovered && !isDisabled -> colors.sleeve
              else -> Color.Transparent
            },
          animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
          label = "segmentBg",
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
            .background(bg, SonanceStageTokens.shapes.tag)
            .hoverable(interactionSource, enabled = !isDisabled)
            .focusable(enabled = !isDisabled, interactionSource = interactionSource)
            .onPreviewKeyEvent { keyEvent ->
              if (
                !isDisabled &&
                  keyEvent.type == KeyEventType.KeyUp &&
                  (keyEvent.key == Key.Enter || keyEvent.key == Key.Spacebar)
              ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSelect(value)
                true
              } else {
                false
              }
            }
            .clickable(
              enabled = !isDisabled,
              interactionSource = interactionSource,
              indication = null,
              role = Role.Tab,
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSelect(value)
              },
            )
            .padding(horizontal = 8.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = label,
          style =
            SonanceStageTokens.type.caption.copy(
              fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            ),
          color =
            when {
              isSelected -> colors.onAccent
              isDisabled -> colors.disabledInk
              else -> colors.inkSecondary
            },
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
fun SonanceSliderTile(
  title: String,
  valueText: String,
  value: Float,
  valueRange: ClosedFloatingPointRange<Float>,
  steps: Int,
  onValueChange: (Float) -> Unit,
  modifier: Modifier = Modifier,
  icon: Painter? = null,
  enabled: Boolean = true,
) {
  val colors = SonanceStageTokens.colors
  val haptics = LocalHapticFeedback.current
  val reducedMotion = rememberStageReducedMotion()
  val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
  val currentFraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
  var isDragging by remember { mutableStateOf(false) }
  var dragFraction by remember { mutableFloatStateOf(currentFraction) }
  val activeFraction = if (isDragging) dragFraction else currentFraction

  fun snapFractionToValue(fraction: Float): Float {
    val raw = valueRange.start + fraction.coerceIn(0f, 1f) * span
    if (steps <= 0) return raw
    val stepSize = span / (steps + 1)
    val snapped = ((raw - valueRange.start) / stepSize).roundToInt() * stepSize + valueRange.start
    return snapped.coerceIn(valueRange.start, valueRange.endInclusive)
  }

  val thumbSize by
    animateDpAsState(
      targetValue = if (isDragging) 20.dp else 15.dp,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "stageSliderThumb",
    )

  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 14.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.weight(1f),
      ) {
        if (icon != null) {
          StageIconBadge(
            icon = icon,
            tint = if (enabled) colors.accent else colors.disabledInk,
            isAccentActive = enabled,
          )
        }
        Column {
          Text(
            text = title,
            style = SonanceStageTokens.type.labelStrong,
            color = if (enabled) colors.inkPrimary else colors.disabledInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (!enabled) {
            Text(
              text = "Dinonaktifkan oleh setelan terkait",
              style = SonanceStageTokens.type.caption,
              color = colors.inkMuted,
            )
          }
        }
      }

      Spacer(Modifier.width(8.dp))

      Surface(
        shape = SonanceStageTokens.shapes.tag,
        color = if (enabled) colors.accent.copy(alpha = 0.14f) else colors.disabledSurface,
        border = BorderStroke(1.dp, if (enabled) colors.accent.copy(alpha = 0.45f) else colors.border),
      ) {
        Text(
          text = valueText,
          style = SonanceStageTokens.type.numericTabular,
          color = if (enabled) colors.accent else colors.disabledInk,
          modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
      }
    }

    Spacer(Modifier.height(10.dp))

    BoxWithConstraints(
      contentAlignment = Alignment.CenterStart,
      modifier = Modifier.fillMaxWidth().height(34.dp),
    ) {
      val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
      val brush = Brush.horizontalGradient(listOf(colors.secondary, colors.accent))

      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(26.dp)
            .drawBehind {
              val barH = if (isDragging) 6.dp.toPx() else 4.dp.toPx()
              val barTop = size.height / 2f - barH / 2f
              drawRoundRect(
                color = colors.canvas,
                topLeft = Offset(0f, barTop),
                size = Size(size.width, barH),
                cornerRadius = CornerRadius(barH / 2f, barH / 2f),
              )
              if (activeFraction > 0f) {
                if (enabled) {
                  drawRoundRect(
                    brush = brush,
                    topLeft = Offset(0f, barTop),
                    size = Size(size.width * activeFraction, barH),
                    cornerRadius = CornerRadius(barH / 2f, barH / 2f),
                  )
                } else {
                  drawRoundRect(
                    color = colors.disabledInk,
                    topLeft = Offset(0f, barTop),
                    size = Size(size.width * activeFraction, barH),
                    cornerRadius = CornerRadius(barH / 2f, barH / 2f),
                  )
                }
              }
            }
      )

      Box(
        modifier =
          Modifier
            .offset {
              val thumbPx = thumbSize.toPx()
              val x = (activeFraction * widthPx - thumbPx / 2f).roundToInt()
              IntOffset(x.coerceIn(0, (widthPx - thumbPx).roundToInt().coerceAtLeast(0)), 0)
            }
            .size(thumbSize)
            .clip(CircleShape)
            .background(if (enabled) colors.accent else colors.disabledInk)
            .border(2.dp, colors.canvas, CircleShape)
      )

      if (enabled) {
        Box(
          modifier =
            Modifier
              .fillMaxSize()
              .pointerInput(valueRange, steps) {
                detectTapGestures { offset ->
                  val frac = (offset.x / widthPx).coerceIn(0f, 1f)
                  haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onValueChange(snapFractionToValue(frac))
                }
              }
              .pointerInput(valueRange, steps) {
                detectDragGestures(
                  onDragStart = { offset ->
                    isDragging = true
                    dragFraction = (offset.x / widthPx).coerceIn(0f, 1f)
                    onValueChange(snapFractionToValue(dragFraction))
                  },
                  onDragEnd = {
                    isDragging = false
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  },
                  onDragCancel = { isDragging = false },
                ) { change, dragAmount ->
                  change.consume()
                  dragFraction = (dragFraction + dragAmount.x / widthPx).coerceIn(0f, 1f)
                  onValueChange(snapFractionToValue(dragFraction))
                }
              }
        )
      }
    }
  }
}

@Composable
fun SonanceToggleRow(
  title: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  icon: Painter? = null,
  enabled: Boolean = true,
  isHighlighted: Boolean = false,
) {
  val colors = SonanceStageTokens.colors
  val haptics = LocalHapticFeedback.current
  val reducedMotion = rememberStageReducedMotion()
  val interactionSource = remember { MutableInteractionSource() }
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isPressed by interactionSource.collectIsPressedAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val thumbOffset by
    animateDpAsState(
      targetValue = if (checked) 20.dp else 2.dp,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "stageSwitchOffset",
    )

  val rowBg by
    animateColorAsState(
      targetValue =
        when {
          isHighlighted -> colors.accent.copy(alpha = 0.14f)
          isPressed && enabled -> colors.elevated
          isHovered && enabled -> colors.tray
          else -> Color.Transparent
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "toggleRowBg",
    )

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .background(rowBg)
        .then(
          if (isFocused) Modifier.border(2.dp, colors.accent, SonanceStageTokens.shapes.control)
          else Modifier
        )
        .hoverable(interactionSource, enabled = enabled)
        .focusable(enabled = enabled, interactionSource = interactionSource)
        .onPreviewKeyEvent { keyEvent ->
          if (
            enabled &&
              keyEvent.type == KeyEventType.KeyUp &&
              (keyEvent.key == Key.Enter || keyEvent.key == Key.Spacebar)
          ) {
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            onCheckedChange(!checked)
            true
          } else {
            false
          }
        }
        .clickable(
          enabled = enabled,
          interactionSource = interactionSource,
          indication = null,
          role = Role.Switch,
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            onCheckedChange(!checked)
          },
        )
        .semantics {
          role = Role.Switch
          stateDescription =
            when {
              !enabled -> "Terkunci"
              checked -> "Aktif"
              else -> "Nonaktif"
            }
        }
        .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (icon != null) {
      StageIconBadge(
        icon = icon,
        tint =
          when {
            !enabled -> colors.disabledInk
            checked -> colors.accent
            else -> colors.inkSecondary
          },
        isAccentActive = checked && enabled,
      )
    }

    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = SonanceStageTokens.type.labelStrong,
        color = if (enabled) colors.inkPrimary else colors.disabledInk,
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = SonanceStageTokens.type.caption,
          color = if (enabled) colors.inkSecondary else colors.disabledInk,
        )
      }
      if (!enabled) {
        Text(
          text = "Dikunci oleh mode lain",
          style = SonanceStageTokens.type.microTag,
          color = colors.inkMuted,
        )
      }
    }

    Spacer(Modifier.width(10.dp))

    Box(
      modifier =
        Modifier
          .width(42.dp)
          .height(24.dp)
          .clip(CircleShape)
          .background(
            when {
              !enabled -> colors.disabledSurface
              checked -> colors.accent
              else -> colors.canvas
            }
          )
          .border(
            1.dp,
            when {
              !enabled -> colors.border
              checked -> colors.accent
              else -> colors.borderStrong
            },
            CircleShape,
          ),
      contentAlignment = Alignment.CenterStart,
    ) {
      Box(
        modifier =
          Modifier
            .offset(x = thumbOffset)
            .size(18.dp)
            .clip(CircleShape)
            .background(
              when {
                !enabled -> colors.disabledInk
                checked -> colors.onAccent
                else -> colors.inkSecondary
              }
            )
      )
    }
  }
}

@Composable
fun SonanceNavRow(
  title: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  value: String? = null,
  icon: Painter? = null,
  iconTint: Color? = null,
  isHighlighted: Boolean = false,
) {
  val colors = SonanceStageTokens.colors
  val haptics = LocalHapticFeedback.current
  val reducedMotion = rememberStageReducedMotion()
  val interactionSource = remember { MutableInteractionSource() }
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isPressed by interactionSource.collectIsPressedAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue = if (isPressed) 0.985f else 1f,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "navRowScale",
    )

  val rowBg by
    animateColorAsState(
      targetValue =
        when {
          isHighlighted -> colors.accent.copy(alpha = 0.14f)
          isPressed -> colors.elevated
          isHovered -> colors.tray
          else -> Color.Transparent
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "navRowBg",
    )

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .background(rowBg)
        .then(
          if (isFocused) Modifier.border(2.dp, colors.accent, SonanceStageTokens.shapes.control)
          else Modifier
        )
        .hoverable(interactionSource)
        .focusable(interactionSource = interactionSource)
        .onPreviewKeyEvent { keyEvent ->
          if (
            keyEvent.type == KeyEventType.KeyUp &&
              (keyEvent.key == Key.Enter || keyEvent.key == Key.Spacebar)
          ) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
            true
          } else {
            false
          }
        }
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          role = Role.Button,
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
          },
        )
        .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (icon != null) {
      StageIconBadge(
        icon = icon,
        tint = iconTint ?: if (isHighlighted) colors.accent else colors.inkPrimary,
        isAccentActive = isHighlighted,
      )
    }

    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = SonanceStageTokens.type.labelStrong,
        color = colors.inkPrimary,
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = SonanceStageTokens.type.caption,
          color = colors.inkSecondary,
        )
      }
    }

    if (!value.isNullOrBlank()) {
      Spacer(Modifier.width(8.dp))
      Surface(
        shape = SonanceStageTokens.shapes.tag,
        color = colors.elevated,
        border = BorderStroke(1.dp, colors.border),
      ) {
        Text(
          text = value,
          style = SonanceStageTokens.type.numericTabular,
          color = colors.accent,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
      }
    }

    Spacer(Modifier.width(8.dp))
    Icon(
      painter = painterResource(R.drawable.navigate_next),
      contentDescription = null,
      tint = if (isHighlighted || isHovered) colors.accent else colors.inkMuted,
      modifier = Modifier.size(18.dp),
    )
  }
}

@Composable
fun SonanceDivider(modifier: Modifier = Modifier) {
  val colors = SonanceStageTokens.colors
  HorizontalDivider(
    thickness = 1.dp,
    color = colors.border.copy(alpha = 0.72f),
    modifier = modifier.padding(horizontal = 16.dp),
  )
}

@Composable
fun SonanceCard(
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val surfaceSpec =
    resolveStageCardSurface(
      role = StageSurfaceRole.SETTINGS_ROW,
      colors = colors,
    )
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .stageCardSurface(surfaceSpec, SonanceStageTokens.shapes.sleeve),
  ) {
    CompositionLocalProvider(LocalContentColor provides colors.inkPrimary) {
      Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
  }
}

@Composable
fun SonanceActionRow(
  title: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  trailingText: String? = null,
  icon: Painter? = null,
  destructive: Boolean = false,
  enabled: Boolean = true,
) {
  val colors = SonanceStageTokens.colors
  val haptics = LocalHapticFeedback.current
  val reducedMotion = rememberStageReducedMotion()
  val interactionSource = remember { MutableInteractionSource() }
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isPressed by interactionSource.collectIsPressedAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue = if (isPressed && enabled) 0.985f else 1f,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "actionRowScale",
    )

  val titleColor =
    when {
      !enabled -> colors.disabledInk
      destructive -> colors.error
      else -> colors.inkPrimary
    }
  val iconTint =
    when {
      !enabled -> colors.disabledInk
      destructive -> colors.error
      else -> colors.accent
    }

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .background(
          when {
            isPressed && enabled -> colors.elevated
            isHovered && enabled -> colors.tray
            else -> Color.Transparent
          }
        )
        .then(
          if (isFocused) Modifier.border(2.dp, colors.accent, SonanceStageTokens.shapes.control)
          else Modifier
        )
        .hoverable(interactionSource, enabled = enabled)
        .focusable(enabled = enabled, interactionSource = interactionSource)
        .clickable(
          enabled = enabled,
          interactionSource = interactionSource,
          indication = null,
          role = Role.Button,
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            onClick()
          },
        )
        .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (icon != null) {
      StageIconBadge(
        icon = icon,
        tint = iconTint,
        isDestructive = destructive && enabled,
      )
    }

    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = SonanceStageTokens.type.labelStrong,
        color = titleColor,
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = SonanceStageTokens.type.caption,
          color = if (enabled) colors.inkSecondary else colors.disabledInk,
        )
      }
      if (!enabled) {
        Text(
          text = "Aksi tidak tersedia saat ini",
          style = SonanceStageTokens.type.microTag,
          color = colors.inkMuted,
        )
      }
    }

    if (!trailingText.isNullOrBlank()) {
      Spacer(Modifier.width(8.dp))
      Surface(
        shape = SonanceStageTokens.shapes.tag,
        color =
          if (destructive && enabled) colors.error.copy(alpha = 0.14f) else colors.elevated,
        border =
          BorderStroke(
            1.dp,
            if (destructive && enabled) colors.error.copy(alpha = 0.5f) else colors.border,
          ),
      ) {
        Text(
          text = trailingText,
          style = SonanceStageTokens.type.microTag,
          color =
            when {
              !enabled -> colors.disabledInk
              destructive -> colors.error
              else -> colors.accent
            },
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SonanceSettingsScaffold(
  title: String,
  navController: NavController?,
  modifier: Modifier = Modifier,
  scrollBehavior: TopAppBarScrollBehavior? = null,
  scrollable: Boolean = true,
  actions: @Composable RowScope.() -> Unit = {},
  content: @Composable ColumnScope.() -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val scrollState = rememberScrollState()

  Box(modifier = modifier.fillMaxSize().background(colors.canvas)) {
    ThematicFullPageBackground(modifier = Modifier.fillMaxSize())

    Column(modifier = Modifier.fillMaxSize()) {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .windowInsetsPadding(
              LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal)
            )
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
        ) {
          if (navController != null) {
            StageKeyButton(
              contentDescription = stringResource(R.string.cd_back),
              onClick = { navController.navigateUp() },
              size = 42.dp,
              shape = CircleShape,
            ) {
              Icon(
                painter = painterResource(R.drawable.arrow_back),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
            }
            Spacer(Modifier.width(12.dp))
          }

          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "KONFIGURASI",
              style = SonanceStageTokens.type.microTag,
              color = colors.accent,
            )
            Text(
              text = title,
              style = SonanceStageTokens.type.stageHeadline,
              color = colors.inkPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = actions,
          )
        }
        HorizontalDivider(thickness = 1.dp, color = colors.border)
      }

      val columnModifier =
        Modifier
          .weight(1f)
          .fillMaxWidth()
          .windowInsetsPadding(
            LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal)
          )
          .let { if (scrollable) it.verticalScroll(scrollState) else it }
          .padding(
            start = SonanceStageTokens.spacing.screenHorizontal,
            top = 12.dp,
            end = SonanceStageTokens.spacing.screenHorizontal,
            bottom =
              LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding() + 48.dp,
          )

      Column(
        modifier = columnModifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
      )
    }
  }
}
