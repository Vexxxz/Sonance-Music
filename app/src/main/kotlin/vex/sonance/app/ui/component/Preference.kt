package vex.sonance.app.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import vex.sonance.app.R
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.StageSurfaceRole
import vex.sonance.app.ui.theme.rememberStageReducedMotion
import vex.sonance.app.ui.theme.resolveStageCardSurface
import vex.sonance.app.ui.theme.stageCardSurface

@Composable
fun PreferenceEntry(
  modifier: Modifier = Modifier,
  title: @Composable () -> Unit,
  description: String? = null,
  content: (@Composable () -> Unit)? = null,
  icon: (@Composable () -> Unit)? = null,
  trailingContent: (@Composable () -> Unit)? = null,
  onClick: (() -> Unit)? = null,
  isEnabled: Boolean = true,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val interactive = isEnabled && onClick != null
  val scale by
    animateFloatAsState(
      targetValue =
        when {
          !interactive -> 1f
          isPressed -> 0.985f
          isHovered -> 1.008f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "prefScale",
    )
  val shiftX by
    animateDpAsState(
      targetValue = if (interactive && isHovered) 3.dp else 0.dp,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "prefShift",
    )
  val surfaceSpec =
    resolveStageCardSurface(
      role = StageSurfaceRole.SETTINGS_ROW,
      colors = colors,
      isHovered = isHovered && interactive,
      isFocused = isFocused,
      enabled = isEnabled,
    )
  val bg by
    animateColorAsState(
      targetValue = surfaceSpec.containerColor,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "prefBg",
    )
  val density = LocalDensity.current
  val shiftPx = with(density) { shiftX.toPx() }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = SonanceStageTokens.spacing.screenHorizontal, vertical = 4.dp)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
          translationX = shiftPx
        }
        .then(
          if (isFocused) {
            Modifier.border(2.dp, colors.accent, SonanceStageTokens.shapes.row).padding(2.dp)
          } else {
            Modifier
          }
        )
        .stageCardSurface(
          spec = surfaceSpec,
          shape = SonanceStageTokens.shapes.row,
          animatedBg = bg,
        )
        .then(
          if (onClick != null) {
            Modifier
              .hoverable(interactionSource = interactionSource, enabled = isEnabled)
              .focusable(interactionSource = interactionSource)
              .onPreviewKeyEvent { keyEvent ->
                if (
                  interactive &&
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
                enabled = interactive,
                role = Role.Button,
                onClick = onClick,
              )
          } else {
            Modifier
          }
        )
        .semantics {
          if (!isEnabled) {
            disabled()
            stateDescription = "Pengaturan dinonaktifkan oleh opsi lain"
          }
        }
        .padding(horizontal = 14.dp, vertical = 14.dp),
  ) {
    if (icon != null) {
      Surface(
        shape = SonanceStageTokens.shapes.control,
        color = if (isEnabled) colors.elevated else colors.disabledSurface,
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.size(38.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          CompositionLocalProvider(
            LocalContentColor provides if (isEnabled) colors.accent else colors.disabledInk
          ) {
            icon()
          }
        }
      }
    }

    Column(
      verticalArrangement = Arrangement.spacedBy(3.dp),
      modifier = Modifier.weight(1f),
    ) {
      CompositionLocalProvider(
        LocalContentColor provides if (isEnabled) colors.inkPrimary else colors.disabledInk
      ) {
        ProvideTextStyle(SonanceStageTokens.type.labelStrong) { title() }
      }

      if (description != null) {
        Text(
          text = description,
          style = SonanceStageTokens.type.caption,
          color = if (isEnabled) colors.inkSecondary else colors.disabledInk,
        )
      }

      content?.invoke()
    }

    if (trailingContent != null) {
      trailingContent()
    }
  }
}

@Composable
fun <T> ListPreference(
  modifier: Modifier = Modifier,
  title: @Composable () -> Unit,
  icon: (@Composable () -> Unit)? = null,
  selectedValue: T,
  values: List<T>,
  valueText: @Composable (T) -> String,
  onValueSelected: (T) -> Unit,
  isEnabled: Boolean = true,
) {
  val colors = SonanceStageTokens.colors
  var showDialog by remember { mutableStateOf(false) }

  if (showDialog) {
    ListDialog(onDismiss = { showDialog = false }) {
      items(values) { value ->
        val isChosen = value == selectedValue
        StageSurfaceRow(
          selected = isChosen,
          onClick = {
            showDialog = false
            onValueSelected(value)
          },
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
          Box(
            modifier =
              Modifier
                .size(18.dp)
                .clip(SonanceStageTokens.shapes.orb)
                .border(
                  width = if (isChosen) 5.dp else 1.5.dp,
                  color = if (isChosen) colors.accent else colors.borderStrong,
                  shape = SonanceStageTokens.shapes.orb,
                )
          )
          Spacer(Modifier.width(12.dp))
          Text(
            text = valueText(value),
            style = SonanceStageTokens.type.labelStrong,
            color = if (isChosen) colors.accent else colors.inkPrimary,
          )
        }
      }
    }
  }

  PreferenceEntry(
    modifier = modifier,
    title = title,
    description = valueText(selectedValue),
    icon = icon,
    trailingContent = {
      Icon(
        painter = painterResource(R.drawable.arrow_forward),
        contentDescription = null,
        tint = colors.inkSecondary,
        modifier = Modifier.size(16.dp),
      )
    },
    onClick = { showDialog = true },
    isEnabled = isEnabled,
  )
}

@Composable
inline fun <reified T : Enum<T>> EnumListPreference(
  modifier: Modifier = Modifier,
  noinline title: @Composable () -> Unit,
  noinline icon: (@Composable () -> Unit)?,
  selectedValue: T,
  noinline valueText: @Composable (T) -> String,
  noinline onValueSelected: (T) -> Unit,
  isEnabled: Boolean = true,
) {
  ListPreference(
    modifier = modifier,
    title = title,
    icon = icon,
    selectedValue = selectedValue,
    values = enumValues<T>().toList(),
    valueText = valueText,
    onValueSelected = onValueSelected,
    isEnabled = isEnabled,
  )
}

@Composable
fun SwitchPreference(
  modifier: Modifier = Modifier,
  title: @Composable () -> Unit,
  description: String? = null,
  icon: (@Composable () -> Unit)? = null,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  isEnabled: Boolean = true,
) {
  val haptics = LocalHapticFeedback.current
  PreferenceEntry(
    modifier =
      modifier.semantics {
        toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
      },
    title = title,
    description = description,
    icon = icon,
    trailingContent = {
      StageMechanicalSwitch(
        checked = checked,
        enabled = isEnabled,
      )
    },
    onClick = {
      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      onCheckedChange(!checked)
    },
    isEnabled = isEnabled,
  )
}

@Composable
fun StageMechanicalSwitch(
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
) {
  Box(
    modifier =
      modifier.clickable(enabled = enabled) { onCheckedChange(!checked) }
  ) {
    StageMechanicalSwitch(checked = checked, enabled = enabled)
  }
}

@Composable
fun StageMechanicalSwitch(
  checked: Boolean,
  enabled: Boolean = true,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val thumbOffset by
    animateDpAsState(
      targetValue = if (checked) 20.dp else 2.dp,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "stageSwitchOffset",
    )
  val trackBg by
    animateColorAsState(
      targetValue =
        when {
          !enabled -> colors.disabledSurface
          checked -> colors.accent
          else -> colors.elevated
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "stageSwitchTrack",
    )

  Box(
    modifier =
      Modifier
        .width(42.dp)
        .height(24.dp)
        .clip(SonanceStageTokens.shapes.orb)
        .background(trackBg)
        .border(
          1.dp,
          if (checked && enabled) colors.accent else colors.borderStrong,
          SonanceStageTokens.shapes.orb,
        ),
    contentAlignment = Alignment.CenterStart,
  ) {
    Box(
      modifier =
        Modifier
          .offset(x = thumbOffset)
          .size(18.dp)
          .clip(SonanceStageTokens.shapes.orb)
          .background(if (checked && enabled) colors.onAccent else colors.inkPrimary),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        painter = painterResource(id = if (checked) R.drawable.check else R.drawable.close),
        contentDescription = null,
        tint = if (checked && enabled) colors.accent else colors.canvas,
        modifier = Modifier.size(11.dp),
      )
    }
  }
}

@Composable
fun EditTextPreference(
  modifier: Modifier = Modifier,
  title: @Composable () -> Unit,
  icon: (@Composable () -> Unit)? = null,
  value: String,
  onValueChange: (String) -> Unit,
  singleLine: Boolean = true,
  isInputValid: (String) -> Boolean = { it.isNotEmpty() },
  isEnabled: Boolean = true,
) {
  var showDialog by remember { mutableStateOf(false) }

  if (showDialog) {
    TextFieldDialog(
      initialTextFieldValue =
        TextFieldValue(
          text = value,
          selection = TextRange(value.length),
        ),
      singleLine = singleLine,
      isInputValid = isInputValid,
      onDone = onValueChange,
      onDismiss = { showDialog = false },
    )
  }

  PreferenceEntry(
    modifier = modifier,
    title = title,
    description = value,
    icon = icon,
    onClick = { showDialog = true },
    isEnabled = isEnabled,
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SliderPreference(
  modifier: Modifier = Modifier,
  title: @Composable () -> Unit,
  icon: (@Composable () -> Unit)? = null,
  value: Float,
  onValueChange: (Float) -> Unit,
  isEnabled: Boolean = true,
) {
  val colors = SonanceStageTokens.colors
  var showDialog by remember { mutableStateOf(false) }
  var sliderValue by remember(value) { mutableFloatStateOf(value) }

  if (showDialog) {
    ActionPromptDialog(
      titleBar = {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
          Text(
            text = stringResource(R.string.history_duration),
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
            style = SonanceStageTokens.type.stageTitle,
            color = colors.inkPrimary,
          )
        }
      },
      onDismiss = { showDialog = false },
      onConfirm = {
        showDialog = false
        onValueChange.invoke(sliderValue)
      },
      onCancel = {
        sliderValue = value
        showDialog = false
      },
      onReset = { sliderValue = 30f },
      content = {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(
            shape = SonanceStageTokens.shapes.tag,
            color = colors.accent.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
          ) {
            Text(
              text =
                pluralStringResource(
                  R.plurals.seconds,
                  sliderValue.roundToInt(),
                  sliderValue.roundToInt(),
                ),
              style = SonanceStageTokens.type.numericTabular,
              color = colors.accent,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
          }

          Slider(
            value = sliderValue,
            onValueChange = { sliderValue = it },
            valueRange = 15f..60f,
            colors =
              SliderDefaults.colors(
                thumbColor = colors.accent,
                activeTrackColor = colors.accent,
                inactiveTrackColor = colors.borderStrong,
              ),
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
    )
  }

  PreferenceEntry(
    modifier = modifier,
    title = title,
    description = "${value.roundToInt()} dtk",
    icon = icon,
    onClick = { showDialog = true },
    isEnabled = isEnabled,
  )
}

@Composable
fun PreferenceGroupTitle(
  title: String,
  modifier: Modifier = Modifier,
) {
  Text(
    text = title.uppercase(),
    style = SonanceStageTokens.type.microTag,
    color = SonanceStageTokens.colors.accent,
    modifier =
      modifier.padding(
        start = SonanceStageTokens.spacing.screenHorizontal + 4.dp,
        end = SonanceStageTokens.spacing.screenHorizontal,
        top = 14.dp,
        bottom = 6.dp,
      ),
  )
}
