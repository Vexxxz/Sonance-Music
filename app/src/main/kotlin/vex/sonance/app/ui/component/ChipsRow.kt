package vex.sonance.app.ui.component

import android.annotation.SuppressLint
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vex.sonance.app.R
import vex.sonance.app.ui.screens.OptionStats
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.rememberStageReducedMotion

@Composable
fun <E> ChipsRow(
  chips: List<Pair<E, String>>,
  currentValue: E,
  onValueUpdate: (E) -> Unit,
  modifier: Modifier = Modifier,
  containerColor: Color = Color.Unspecified,
) {
  val colors = SonanceStageTokens.colors
  val baseUnselected = if (containerColor == Color.Unspecified) colors.sleeve else containerColor

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(top = 8.dp, bottom = 6.dp)
        .horizontalScroll(rememberScrollState())
        .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal)),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Spacer(Modifier.width(8.dp))

    chips.forEach { (value, label) ->
      val isSelected = currentValue == value
      StageFilterKeyChip(
        label = label,
        selected = isSelected,
        unselectedContainer = baseUnselected,
        onClick = { onValueUpdate(value) },
      )
    }

    Spacer(Modifier.width(8.dp))
  }
}

@SuppressLint("UnusedContentLambdaTargetStateParameter")
@Composable
fun <Int> ChoiceChipsRow(
  chips: List<Pair<Int, String>>,
  options: List<Pair<OptionStats, String>>,
  selectedOption: OptionStats,
  onSelectionChange: (OptionStats) -> Unit,
  currentValue: Int,
  onValueUpdate: (Int) -> Unit,
  modifier: Modifier = Modifier,
  containerColor: Color = Color.Unspecified,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val baseUnselected = if (containerColor == Color.Unspecified) colors.sleeve else containerColor
  var menuExpanded by remember { mutableStateOf(false) }

  val rotationAnimation by
    animateFloatAsState(
      targetValue = if (menuExpanded) 180f else 0f,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
      label = "choiceChipChevron",
    )

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(vertical = 6.dp)
          .horizontalScroll(rememberScrollState())
          .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal)),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Spacer(Modifier.width(8.dp))

      Box(contentAlignment = Alignment.Center) {
        val optionLabel =
          when (selectedOption) {
            OptionStats.WEEKS -> stringResource(id = R.string.weeks)
            OptionStats.MONTHS -> stringResource(id = R.string.months)
            OptionStats.YEARS -> stringResource(id = R.string.years)
            OptionStats.CONTINUOUS -> stringResource(id = R.string.continuous)
          }

        StageFilterKeyChip(
          label = optionLabel,
          selected = menuExpanded,
          unselectedContainer = baseUnselected,
          leadingIcon = {
            Icon(
              imageVector = Icons.Filled.Tune,
              contentDescription = null,
              tint = if (menuExpanded) colors.onAccent else colors.accent,
              modifier = Modifier.size(15.dp),
            )
          },
          trailingIcon = {
            Icon(
              painter = painterResource(R.drawable.expand_more),
              contentDescription = null,
              tint = if (menuExpanded) colors.onAccent else colors.inkSecondary,
              modifier = Modifier.size(16.dp).graphicsLayer(rotationZ = rotationAnimation),
            )
          },
          onClick = { menuExpanded = !menuExpanded },
        )

        DropdownMenu(
          expanded = menuExpanded,
          onDismissRequest = { menuExpanded = false },
          containerColor = colors.tray,
        ) {
          options.forEach { option ->
            val isActiveOption = option.first == selectedOption
            DropdownMenuItem(
              text = {
                Text(
                  text = option.second,
                  style =
                    SonanceStageTokens.type.labelStrong.copy(
                      fontWeight = if (isActiveOption) FontWeight.Bold else FontWeight.Medium
                    ),
                  color = if (isActiveOption) colors.accent else colors.inkPrimary,
                )
              },
              leadingIcon =
                if (isActiveOption) {
                  {
                    Icon(
                      imageVector = Icons.Filled.Done,
                      contentDescription = null,
                      tint = colors.accent,
                      modifier = Modifier.size(16.dp),
                    )
                  }
                } else {
                  null
                },
              onClick = {
                onSelectionChange(option.first)
                menuExpanded = false
              },
            )
          }
        }
      }

      Box(
        modifier =
          Modifier
            .width(1.dp)
            .height(22.dp)
            .background(colors.border)
      )

      chips.forEach { (value, label) ->
        StageFilterKeyChip(
          label = label,
          selected = currentValue == value,
          unselectedContainer = baseUnselected,
          onClick = { onValueUpdate(value) },
        )
      }

      Spacer(Modifier.width(8.dp))
    }
  }
}

@Composable
fun StageFilterKeyChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  unselectedContainer: Color = SonanceStageTokens.colors.elevated,
  leadingIcon: (@Composable () -> Unit)? = null,
  trailingIcon: (@Composable () -> Unit)? = null,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val cornerDp by
    animateDpAsState(
      targetValue = if (selected) 14.dp else 9.dp,
      animationSpec = SonanceStageTokens.motion.springExpressive(reducedMotion),
      label = "stageChipCorner",
    )
  val scale by
    animateFloatAsState(
      targetValue =
        when {
          isPressed -> 0.93f
          isHovered -> 1.03f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.springExpressive(reducedMotion),
      label = "stageChipScale",
    )
  val bg by
    animateColorAsState(
      targetValue =
        when {
          selected -> colors.accent
          isHovered -> colors.elevated
          else -> unselectedContainer
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "stageChipBg",
    )

  val chipShape = RoundedCornerShape(cornerDp)
  val borderColor by
    animateColorAsState(
      targetValue =
        when {
          isFocused -> colors.accent
          selected -> colors.accent
          isHovered -> colors.borderStrong
          else -> colors.border
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "stageChipBorder",
    )

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    modifier =
      modifier
        .animateContentSize(SonanceStageTokens.motion.springSnappy(reducedMotion))
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .then(
          if (isFocused) {
            Modifier.border(2.dp, colors.accent, chipShape).padding(2.dp)
          } else {
            Modifier
          }
        )
        .clip(chipShape)
        .background(bg, chipShape)
        .border(1.dp, borderColor, chipShape)
        .hoverable(interactionSource = interactionSource)
        .focusable(interactionSource = interactionSource)
        .onPreviewKeyEvent { event ->
          if (
            event.type == KeyEventType.KeyUp &&
              (event.key == Key.Enter || event.key == Key.Spacebar)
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
          role = Role.Tab,
          onClick = onClick,
        )
        .semantics { this.selected = selected }
        .padding(horizontal = 13.dp, vertical = 8.dp),
  ) {
    when {
      leadingIcon != null -> leadingIcon()
      selected ->
        Icon(
          imageVector = Icons.Filled.Done,
          contentDescription = null,
          tint = colors.onAccent,
          modifier = Modifier.size(15.dp),
        )
    }

    Text(
      text = label,
      style = SonanceStageTokens.type.caption.copy(fontWeight = FontWeight.Bold),
      color = if (selected) colors.onAccent else colors.inkPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )

    if (trailingIcon != null) {
      trailingIcon()
    }
  }
}
