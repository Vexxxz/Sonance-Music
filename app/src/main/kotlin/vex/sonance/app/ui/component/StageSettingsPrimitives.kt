package vex.sonance.app.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.R
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.StageSurfaceRole
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.ui.theme.rememberStageReducedMotion
import vex.sonance.app.ui.theme.resolveStageCardSurface
import vex.sonance.app.ui.theme.stageCardSurface

@Composable
fun StageSettingsScaffold(
  kicker: String,
  title: String,
  navController: NavController,
  subtitle: String? = null,
  onBack: (() -> Unit)? = null,
  actions: @Composable RowScope.() -> Unit = {},
  footerContent: @Composable () -> Unit = {},
  content: @Composable ColumnScope.() -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val density = LocalDensity.current
  val scrollState = rememberScrollState()
  val bottomInsets =
    LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom).asPaddingValues()

  var entered by remember { mutableStateOf(reducedMotion) }
  LaunchedEffect(Unit) { entered = true }

  val contentAlpha by
    animateFloatAsState(
      targetValue = if (entered) 1f else 0f,
      animationSpec = tween(if (reducedMotion) 0 else 220),
      label = "settingsContentAlpha",
    )
  val contentOffsetDp by
    animateFloatAsState(
      targetValue = if (entered || reducedMotion) 0f else 10f,
      animationSpec = SonanceStageTokens.motion.springSnappy(reducedMotion),
      label = "settingsContentOffset",
    )
  val headerDividerAlpha by
    animateFloatAsState(
      targetValue = if (scrollState.value > 8) 1f else 0f,
      animationSpec = tween(if (reducedMotion) 0 else 160),
      label = "settingsHeaderDivider",
    )

  Box(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
    ThematicFullPageBackground(modifier = Modifier.fillMaxSize())

    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal))
          .verticalScroll(scrollState)
          .padding(top = 8.dp, bottom = bottomInsets.calculateBottomPadding() + 24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Column(
        modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        StageTopHeader(
          kicker = kicker,
          title = title,
          subtitle = subtitle,
          onBack = onBack ?: {
            navController.navigateUp()
            Unit
          },
          actions = actions,
        )

        if (headerDividerAlpha > 0.01f) {
          HorizontalDivider(
            thickness = 1.dp,
            color = colors.border.copy(alpha = 0.7f * headerDividerAlpha),
          )
        }

        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .graphicsLayer {
                alpha = contentAlpha
                translationY = contentOffsetDp * density.density
              }
              .padding(horizontal = SonanceStageTokens.spacing.screenHorizontal),
          verticalArrangement = Arrangement.spacedBy(8.dp),
          content = content,
        )
      }
    }

    Box(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottomInsets)) {
      footerContent()
    }
  }
}

@Composable
fun StageSettingsGroup(
  title: String,
  modifier: Modifier = Modifier,
  badge: String? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = title.uppercase(),
        style = SonanceStageTokens.type.microTag,
        color = colors.accent,
      )
      if (!badge.isNullOrBlank()) {
        Text(
          text = badge,
          style = SonanceStageTokens.type.numericTabular,
          color = colors.inkSecondary,
        )
      }
    }

    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(6.dp),
      content = content,
    )
  }
}

@Composable
fun StageSettingsNavRow(
  @DrawableRes iconRes: Int,
  title: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  valueBadge: String? = null,
  selected: Boolean = false,
  enabled: Boolean = true,
  shape: Shape = SonanceStageTokens.shapes.row,
) {
  val colors = SonanceStageTokens.colors
  StageSurfaceRow(
    onClick = onClick,
    selected = selected,
    enabled = enabled,
    shape = shape,
    surfaceRole = StageSurfaceRole.SETTINGS_ROW,
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Surface(
        shape = SonanceStageTokens.shapes.control,
        color = if (selected) colors.accent.copy(alpha = 0.16f) else colors.elevated,
        border = BorderStroke(1.dp, if (selected) colors.accent else colors.border),
        modifier = Modifier.size(34.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = if (enabled) colors.accent else colors.disabledInk,
            modifier = Modifier.size(17.dp),
          )
        }
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          style = SonanceStageTokens.type.labelStrong,
          color = if (enabled) colors.inkPrimary else colors.disabledInk,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
          Text(
            text = subtitle,
            style = SonanceStageTokens.type.caption,
            color = if (enabled) colors.inkSecondary else colors.disabledInk,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      if (!valueBadge.isNullOrBlank()) {
        Surface(
          shape = SonanceStageTokens.shapes.tag,
          color = colors.elevated,
          border = BorderStroke(1.dp, colors.border),
        ) {
          Text(
            text = valueBadge,
            style = SonanceStageTokens.type.microTag,
            color = colors.accent,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      Icon(
        painter = painterResource(R.drawable.arrow_forward),
        contentDescription = null,
        tint = colors.inkSecondary,
        modifier = Modifier.size(16.dp),
      )
    }
  }
}

@Composable
fun StageSettingsToggleRow(
  @DrawableRes iconRes: Int,
  title: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  selected: Boolean = false,
  enabled: Boolean = true,
  shape: Shape = SonanceStageTokens.shapes.row,
) {
  val colors = SonanceStageTokens.colors
  StageSurfaceRow(
    onClick = { if (enabled) onCheckedChange(!checked) },
    selected = selected,
    enabled = enabled,
    shape = shape,
    surfaceRole = StageSurfaceRole.SETTINGS_ROW,
    modifier =
      modifier.semantics {
        toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
      },
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Surface(
        shape = SonanceStageTokens.shapes.control,
        color = if (checked && enabled) colors.accent.copy(alpha = 0.16f) else colors.elevated,
        border = BorderStroke(1.dp, if (checked && enabled) colors.accent else colors.border),
        modifier = Modifier.size(34.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = if (enabled) colors.accent else colors.disabledInk,
            modifier = Modifier.size(17.dp),
          )
        }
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
      }

      StageMechanicalSwitch(checked = checked, enabled = enabled)
    }
  }
}

@Composable
fun StageSettingsSliderRow(
  title: String,
  valueText: String,
  value: Float,
  valueRange: ClosedFloatingPointRange<Float>,
  onValueChange: (Float) -> Unit,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  steps: Int = 0,
  enabled: Boolean = true,
  shape: Shape = SonanceStageTokens.shapes.row,
) {
  val colors = SonanceStageTokens.colors
  val surfaceSpec =
    resolveStageCardSurface(
      role = StageSurfaceRole.SETTINGS_ROW,
      colors = colors,
      enabled = enabled,
    )
  Box(
    modifier = modifier.fillMaxWidth().stageCardSurface(surfaceSpec, shape),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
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
        }
        Surface(
          shape = SonanceStageTokens.shapes.tag,
          color = colors.accent.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.42f)),
        ) {
          Text(
            text = valueText,
            style = SonanceStageTokens.type.numericTabular,
            color = colors.accent,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
          )
        }
      }

      androidx.compose.material3.Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        steps = steps,
        enabled = enabled,
        colors =
          androidx.compose.material3.SliderDefaults.colors(
            thumbColor = colors.accent,
            activeTrackColor = colors.accent,
            inactiveTrackColor = colors.borderStrong,
          ),
        modifier = Modifier.fillMaxWidth(),
      )
    }
  }
}

@Composable
fun <T> StageSettingsChoiceDialog(
  title: String,
  values: List<T>,
  current: T,
  valueText: @Composable (T) -> String,
  onSelect: (T) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  DefaultDialog(
    onDismiss = onDismiss,
    title = { Text(text = title) },
    buttons = {
      StageActionButton(
        label = "Tutup",
        onClick = onDismiss,
        tone = StageButtonTone.Ghost,
        minHeight = 38.dp,
        shape = SonanceStageTokens.shapes.tag,
      )
    },
  ) {
    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      values.forEach { item ->
        val selected = item == current
        StageSurfaceRow(
          selected = selected,
          onClick = { onSelect(item) },
          shape = SonanceStageTokens.shapes.row,
        ) {
          Box(
            modifier =
              Modifier
                .size(16.dp)
                .clip(SonanceStageTokens.shapes.orb)
                .border(
                  width = if (selected) 5.dp else 1.5.dp,
                  color = if (selected) colors.accent else colors.borderStrong,
                  shape = SonanceStageTokens.shapes.orb,
                )
          )
          Spacer(Modifier.size(10.dp))
          Text(
            text = valueText(item),
            style = SonanceStageTokens.type.labelStrong,
            color = if (selected) colors.accent else colors.inkPrimary,
          )
        }
      }
    }
  }
}
