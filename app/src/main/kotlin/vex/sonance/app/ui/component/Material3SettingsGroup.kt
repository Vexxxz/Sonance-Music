package vex.sonance.app.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import vex.sonance.app.R
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.rememberStageReducedMotion
import vex.sonance.app.ui.utils.scrollToOnHighlight

@Composable
fun Material3SettingsGroup(
  title: String? = null,
  compact: Boolean = false,
  scrollState: ScrollState? = null,
  items: List<Material3SettingsItem>,
) {
  if (items.isEmpty()) return
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()

  Column(modifier = Modifier.fillMaxWidth().padding(vertical = if (compact) 4.dp else 6.dp)) {
    title?.let {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier =
          Modifier.fillMaxWidth().padding(bottom = if (compact) 6.dp else 8.dp, top = 6.dp),
      ) {
        Text(
          text = it.uppercase(),
          style = SonanceStageTokens.type.microTag,
          color = colors.accent,
        )
        HorizontalDivider(
          thickness = 1.dp,
          color = colors.border,
          modifier = Modifier.weight(1f),
        )
      }
    }

    Surface(
      shape = SonanceStageTokens.shapes.sleeve,
      color = colors.sleeve,
      border = BorderStroke(1.dp, colors.border),
      modifier =
        Modifier
          .fillMaxWidth()
          .then(if (reducedMotion) Modifier else Modifier.animateContentSize()),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        items.forEachIndexed { index, item ->
          StageSettingsItemRow(
            item = item,
            compact = compact,
            scrollState = scrollState,
            reducedMotion = reducedMotion,
          )
          if (index < items.size - 1) {
            HorizontalDivider(
              thickness = 1.dp,
              color = colors.border.copy(alpha = 0.7f),
              modifier = Modifier.padding(horizontal = 16.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun StageSettingsItemRow(
  item: Material3SettingsItem,
  compact: Boolean,
  scrollState: ScrollState?,
  reducedMotion: Boolean,
) {
  val colors = SonanceStageTokens.colors
  val haptics = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isPressed by interactionSource.collectIsPressedAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue = if (isPressed && item.enabled && item.onClick != null) 0.985f else 1f,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "m3GroupScale",
    )

  val rowBg by
    animateColorAsState(
      targetValue =
        when {
          item.isHighlighted -> colors.accent.copy(alpha = 0.14f)
          isPressed && item.enabled && item.onClick != null -> colors.elevated
          isHovered && item.enabled && item.onClick != null -> colors.tray
          else -> androidx.compose.ui.graphics.Color.Transparent
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "m3GroupBg",
    )

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier
        .fillMaxWidth()
        .then(
          if (scrollState != null) Modifier.scrollToOnHighlight(scrollState, item.isHighlighted)
          else Modifier
        )
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .background(rowBg)
        .then(
          if (isFocused) Modifier.border(2.dp, colors.accent, SonanceStageTokens.shapes.control)
          else Modifier
        )
        .then(
          if (item.onClick != null) {
            Modifier
              .hoverable(interactionSource, enabled = item.enabled)
              .focusable(enabled = item.enabled, interactionSource = interactionSource)
              .clickable(
                enabled = item.enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                  haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  item.onClick.invoke()
                },
              )
          } else {
            Modifier
          }
        )
        .padding(
          horizontal = if (compact) 14.dp else 16.dp,
          vertical = if (compact) 12.dp else 14.dp,
        ),
  ) {
    if (item.customIcon != null) {
      val customShape = item.iconShape ?: SonanceStageTokens.shapes.control
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier
            .size(if (compact) 34.dp else 38.dp)
            .clip(customShape)
            .background(colors.elevated, customShape)
            .border(1.dp, colors.border, customShape),
      ) {
        item.customIcon.invoke()
      }
      Spacer(modifier = Modifier.width(if (compact) 10.dp else 12.dp))
    } else if (item.icon != null) {
      val bayShape = item.iconShape ?: SonanceStageTokens.shapes.control
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier
            .size(if (compact) 34.dp else 38.dp)
            .clip(bayShape)
            .background(
              if (item.isHighlighted) colors.accent.copy(alpha = 0.16f) else colors.elevated,
              bayShape,
            )
            .border(
              1.dp,
              if (item.isHighlighted) colors.accent else colors.border,
              bayShape,
            ),
      ) {
        if (item.tintIcon) {
          Icon(
            painter = item.icon,
            contentDescription = null,
            tint =
              when {
                !item.enabled -> colors.disabledInk
                item.isHighlighted -> colors.accent
                else -> colors.inkPrimary
              },
            modifier = Modifier.size(if (compact) 17.dp else 19.dp),
          )
        } else {
          Image(
            painter = item.icon,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(if (compact) 24.dp else 28.dp).clip(bayShape),
          )
        }

        if (item.showBadge) {
          Box(
            modifier =
              Modifier
                .align(Alignment.TopEnd)
                .padding(3.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(colors.accent)
          )
        }
      }
      Spacer(modifier = Modifier.width(if (compact) 10.dp else 12.dp))
    }

    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      ProvideTextStyle(
        SonanceStageTokens.type.labelStrong.copy(
          color = if (item.enabled) colors.inkPrimary else colors.disabledInk
        )
      ) {
        item.title()
      }

      item.description?.let { desc ->
        ProvideTextStyle(
          SonanceStageTokens.type.caption.copy(
            color = if (item.enabled) colors.inkSecondary else colors.disabledInk
          )
        ) {
          desc()
        }
      }
    }

    if (item.trailingContent != null) {
      Spacer(modifier = Modifier.width(8.dp))
      item.trailingContent.invoke()
    } else if (item.onClick != null) {
      Spacer(modifier = Modifier.width(8.dp))
      Icon(
        painter = painterResource(R.drawable.navigate_next),
        contentDescription = null,
        tint = if (item.isHighlighted || isHovered) colors.accent else colors.inkMuted,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

data class Material3SettingsItem(
  val icon: Painter? = null,
  val customIcon: (@Composable () -> Unit)? = null,
  val title: @Composable () -> Unit,
  val description: (@Composable () -> Unit)? = null,
  val trailingContent: (@Composable () -> Unit)? = null,
  val showBadge: Boolean = false,
  val isHighlighted: Boolean = false,
  val tintIcon: Boolean = true,
  val iconShape: Shape? = null,
  val enabled: Boolean = true,
  val onClick: (() -> Unit)? = null,
)
