package vex.sonance.app.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.rememberStageReducedMotion

@Composable
fun NewActionButton(
  icon: @Composable () -> Unit,
  text: String,
  onClick: @Composable () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  backgroundColor: Color = Color.Unspecified,
  contentColor: Color = Color.Unspecified,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val resolvedBg = if (backgroundColor != Color.Unspecified) backgroundColor else colors.sleeve
  val resolvedInk = if (contentColor != Color.Unspecified) contentColor else colors.inkPrimary
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  val scale by
    animateFloatAsState(
      targetValue = if (enabled && isPressed) 0.96f else 1f,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "newActionScale",
    )
  val animatedBackground by
    animateColorAsState(
      targetValue = if (enabled) resolvedBg else colors.disabledSurface,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
      label = "background",
    )
  val animatedContent by
    animateColorAsState(
      targetValue = if (enabled) resolvedInk else colors.disabledInk,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
      label = "content",
    )

  var performAction by remember { mutableStateOf(false) }

  if (performAction) {
    onClick()
    LaunchedEffect(Unit) { performAction = false }
  }

  Column(
    modifier =
      modifier
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .clip(SonanceStageTokens.shapes.control)
        .background(animatedBackground)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.control)
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          enabled = enabled,
          onClick = { performAction = true },
        )
        .padding(12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Box(modifier = Modifier.size(26.dp), contentAlignment = Alignment.Center) {
      CompositionLocalProvider(LocalContentColor provides animatedContent) {
        icon()
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    Text(
      text = text,
      style = SonanceStageTokens.type.caption.copy(fontWeight = FontWeight.SemiBold),
      color = animatedContent,
      textAlign = TextAlign.Center,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.basicMarquee(),
    )
  }
}

@Composable
fun NewMenuItem(
  headlineContent: @Composable () -> Unit,
  leadingContent: @Composable (() -> Unit)? = null,
  trailingContent: @Composable (() -> Unit)? = null,
  supportingContent: @Composable (() -> Unit)? = null,
  onClick: (() -> Unit)? = null,
  enabled: Boolean = true,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(SonanceStageTokens.shapes.row)
        .background(if (enabled) colors.sleeve else colors.disabledSurface)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.row)
        .clickable(enabled = enabled && onClick != null) { onClick?.invoke() }
        .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (leadingContent != null) {
      CompositionLocalProvider(
        LocalContentColor provides if (enabled) colors.accent else colors.disabledInk
      ) {
        leadingContent()
      }
      Spacer(Modifier.width(12.dp))
    }
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      ProvideTextStyle(
        SonanceStageTokens.type.labelStrong.copy(
          color = if (enabled) colors.inkPrimary else colors.disabledInk,
        )
      ) {
        headlineContent()
      }
      if (supportingContent != null) {
        ProvideTextStyle(
          SonanceStageTokens.type.caption.copy(
            color = if (enabled) colors.inkSecondary else colors.disabledInk,
          )
        ) {
          supportingContent()
        }
      }
    }
    if (trailingContent != null) {
      Spacer(Modifier.width(8.dp))
      CompositionLocalProvider(LocalContentColor provides colors.inkSecondary) {
        trailingContent()
      }
    }
  }
}

@Composable
fun NewMenuSectionHeader(text: String, modifier: Modifier = Modifier) {
  val colors = SonanceStageTokens.colors
  Text(
    text = text.uppercase(),
    style = SonanceStageTokens.type.microTag.copy(fontWeight = FontWeight.Bold),
    color = colors.accent,
    modifier = modifier.padding(horizontal = 8.dp, vertical = 8.dp),
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewActionGrid(actions: List<NewAction>, modifier: Modifier = Modifier, columns: Int = 3) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    val chunks = actions.chunked(columns)
    chunks.forEach { rowActions ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        rowActions.forEach { action ->
          var performAction by remember { mutableStateOf(false) }

          if (performAction) {
            action.onClick()
            LaunchedEffect(Unit) { performAction = false }
          }

          val interactionSource = remember(action.text) { MutableInteractionSource() }
          val isPressed by interactionSource.collectIsPressedAsState()
          val scale by
            animateFloatAsState(
              targetValue = if (action.enabled && isPressed) 0.95f else 1f,
              animationSpec =
                SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
              label = "newActionGridScale",
            )

          val bgColor =
            when {
              !action.enabled -> colors.disabledSurface
              action.backgroundColor != Color.Unspecified -> action.backgroundColor
              else -> colors.sleeve
            }
          val contentCol =
            when {
              !action.enabled -> colors.disabledInk
              action.contentColor != Color.Unspecified -> action.contentColor
              else -> colors.inkPrimary
            }

          Row(
            modifier =
              Modifier.weight(1f)
                .graphicsLayer {
                  scaleX = scale
                  scaleY = scale
                }
                .clip(SonanceStageTokens.shapes.control)
                .background(bgColor)
                .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.control)
                .semantics { role = Role.Button }
                .clickable(
                  interactionSource = interactionSource,
                  indication = null,
                  enabled = action.enabled,
                  onClick = { performAction = true },
                )
                .padding(horizontal = 10.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            CompositionLocalProvider(LocalContentColor provides contentCol) {
              action.icon()
              Spacer(Modifier.width(6.dp))
              Text(
                text = action.text,
                style = SonanceStageTokens.type.caption.copy(fontWeight = FontWeight.SemiBold),
                color = contentCol,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }
}

data class NewAction(
  val icon: @Composable () -> Unit,
  val text: String,
  val onClick: @Composable () -> Unit,
  val enabled: Boolean = true,
  val backgroundColor: Color = Color.Unspecified,
  val contentColor: Color = Color.Unspecified,
)

@Composable
fun NewMenuContent(
  headerContent: @Composable (() -> Unit)? = null,
  actionGrid: @Composable (() -> Unit)? = null,
  menuItems: @Composable (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
    headerContent?.invoke()

    actionGrid?.invoke()

    if (headerContent != null && actionGrid != null) {
      HorizontalDivider(
        modifier = Modifier.padding(vertical = 10.dp),
        color = colors.border,
      )
    }

    menuItems?.invoke()
  }
}

@Composable
fun NewIconButton(
  icon: @Composable () -> Unit,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  backgroundColor: Color = Color.Unspecified,
  contentColor: Color = Color.Unspecified,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val resolvedBg = if (backgroundColor != Color.Unspecified) backgroundColor else colors.sleeve
  val resolvedInk = if (contentColor != Color.Unspecified) contentColor else colors.inkPrimary
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  val scale by
    animateFloatAsState(
      targetValue = if (enabled && isPressed) 0.92f else 1f,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "newIconScale",
    )
  val animatedBackground by
    animateColorAsState(
      targetValue = if (enabled) resolvedBg else colors.disabledSurface,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
      label = "background",
    )
  val animatedContent by
    animateColorAsState(
      targetValue = if (enabled) resolvedInk else colors.disabledInk,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
      label = "content",
    )

  Box(
    modifier =
      modifier
        .size(46.dp)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .clip(CircleShape)
        .background(animatedBackground)
        .border(1.dp, colors.border, CircleShape)
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          enabled = enabled,
          onClick = onClick,
        ),
    contentAlignment = Alignment.Center,
  ) {
    CompositionLocalProvider(LocalContentColor provides animatedContent) {
      icon()
    }
  }
}

@Composable
fun NewMenuContainer(content: @Composable () -> Unit, modifier: Modifier = Modifier) {
  Column(modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
    content()
  }
}
