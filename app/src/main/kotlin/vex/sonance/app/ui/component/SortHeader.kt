package vex.sonance.app.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vex.sonance.app.R
import vex.sonance.app.constants.PlaylistSongSortType
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.rememberStageReducedMotion

@OptIn(ExperimentalMaterial3Api::class)
@Composable
inline fun <reified T : Enum<T>> SortHeader(
  sortType: T,
  sortDescending: Boolean,
  crossinline onSortTypeChange: (T) -> Unit,
  crossinline onSortDescendingChange: (Boolean) -> Unit,
  crossinline sortTypeText: (T) -> Int,
  modifier: Modifier = Modifier,
  showDescending: Boolean? = true,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  var menuExpanded by remember { mutableStateOf(false) }

  val displayDescending = showDescending == true && sortType != PlaylistSongSortType.CUSTOM

  val chevronRotation: Float by
    animateFloatAsState(
      targetValue = if (menuExpanded) 180f else 0f,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
      label = "Sort Dropdown Chevron Rotation",
    )

  val triggerInteraction = remember { MutableInteractionSource() }
  val isPressed by triggerInteraction.collectIsPressedAsState()
  val isHovered by triggerInteraction.collectIsHoveredAsState()
  val isFocused by triggerInteraction.collectIsFocusedAsState()
  val scale by
    animateFloatAsState(
      targetValue = if (isPressed) 0.96f else 1f,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "sortTriggerScale",
    )
  val bg by
    animateColorAsState(
      targetValue =
        when {
          menuExpanded -> colors.accent.copy(alpha = 0.16f)
          isHovered -> colors.elevated
          else -> colors.sleeve
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "sortTriggerBg",
    )
  val borderColor =
    when {
      isFocused -> colors.accent
      menuExpanded -> colors.accent
      isHovered -> colors.borderStrong
      else -> colors.border
    }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = modifier.padding(vertical = 8.dp),
  ) {
    Box {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier =
          Modifier
            .widthIn(min = 120.dp)
            .graphicsLayer {
              scaleX = scale
              scaleY = scale
            }
            .then(
              if (isFocused) {
                Modifier.border(2.dp, colors.accent, SonanceStageTokens.shapes.control).padding(2.dp)
              } else {
                Modifier
              }
            )
            .clip(SonanceStageTokens.shapes.control)
            .background(bg, SonanceStageTokens.shapes.control)
            .border(1.dp, borderColor, SonanceStageTokens.shapes.control)
            .hoverable(interactionSource = triggerInteraction)
            .focusable(interactionSource = triggerInteraction)
            .onPreviewKeyEvent { event ->
              if (
                event.type == KeyEventType.KeyUp &&
                  (event.key == Key.Enter || event.key == Key.Spacebar)
              ) {
                menuExpanded = !menuExpanded
                true
              } else {
                false
              }
            }
            .clickable(
              interactionSource = triggerInteraction,
              indication = null,
              role = Role.Button,
              onClick = { menuExpanded = !menuExpanded },
            )
            .semantics {
              stateDescription = if (menuExpanded) "Expanded" else "Collapsed"
            }
            .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
      ) {
        Text(
          text = stringResource(sortTypeText(sortType)),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          style = SonanceStageTokens.type.caption.copy(fontWeight = FontWeight.Bold),
          color = if (menuExpanded) colors.accent else colors.inkPrimary,
        )
        Icon(
          imageVector = Icons.Filled.KeyboardArrowDown,
          contentDescription = null,
          tint = if (menuExpanded) colors.accent else colors.inkSecondary,
          modifier =
            Modifier.size(18.dp).graphicsLayer {
              this.rotationZ = chevronRotation
            },
        )
      }

      DropdownMenu(
        expanded = menuExpanded,
        onDismissRequest = { menuExpanded = false },
        containerColor = colors.tray,
        modifier = Modifier.widthIn(min = 180.dp),
      ) {
        enumValues<T>().forEach { type ->
          val active = sortType == type
          DropdownMenuItem(
            text = {
              Text(
                text = stringResource(sortTypeText(type)),
                style =
                  SonanceStageTokens.type.labelStrong.copy(
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                  ),
                color = if (active) colors.accent else colors.inkPrimary,
              )
            },
            trailingIcon = {
              Icon(
                painter =
                  painterResource(
                    if (active) R.drawable.radio_button_checked
                    else R.drawable.radio_button_unchecked
                  ),
                contentDescription = null,
                tint = if (active) colors.accent else colors.inkSecondary,
              )
            },
            onClick = {
              onSortTypeChange(type)
              menuExpanded = false
            },
          )
        }
      }
    }

    if (displayDescending) {
      val orderLabel =
        stringResource(if (sortDescending) R.string.sort_descending else R.string.sort_ascending)
      val orderRotation: Float by
        animateFloatAsState(
          targetValue = if (sortDescending) 180f else 0f,
          animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
          label = "Sort Order Direction Rotation",
        )
      TooltipBox(
        positionProvider =
          TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(orderLabel) } },
        state = rememberTooltipState(),
      ) {
        StageKeyButton(
          contentDescription = orderLabel,
          onClick = { onSortDescendingChange(!sortDescending) },
          size = 36.dp,
          shape = SonanceStageTokens.shapes.tag,
        ) {
          Icon(
            painter = painterResource(R.drawable.arrow_upward),
            contentDescription = orderLabel,
            tint = colors.inkPrimary,
            modifier =
              Modifier.size(17.dp).graphicsLayer {
                this.rotationZ = orderRotation
              },
          )
        }
      }
    }
  }
}
