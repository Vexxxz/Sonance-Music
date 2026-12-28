package vex.sonance.app.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import vex.sonance.app.R
import vex.sonance.app.ui.theme.SonanceStageTokens

/**
 * Responsive Listening Stage smart-collection hub providing tactile access to Liked, Offline,
 * My Top, and Exported collections across compact and wide screens.
 */
@Composable
fun LibraryHeroHub(
  navController: NavController,
  showLiked: Boolean = true,
  showDownloaded: Boolean = true,
  showTop: Boolean = true,
  topSize: Any? = 50,
  showExported: Boolean = false,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    if (showLiked || showDownloaded) {
      BoxWithConstraints(
        modifier =
          Modifier.fillMaxWidth().padding(horizontal = SonanceStageTokens.spacing.screenHorizontal)
      ) {
        val isUltraCompact = maxWidth < 330.dp
        if (isUltraCompact) {
          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (showLiked) {
              StageHeroCollectionTile(
                title = stringResource(R.string.liked),
                icon = R.drawable.favorite,
                isPrimary = true,
                onClick = { navController.navigate("auto_playlist/liked") },
                modifier = Modifier.fillMaxWidth(),
              )
            }
            if (showDownloaded) {
              StageHeroCollectionTile(
                title = stringResource(R.string.offline),
                icon = R.drawable.download,
                isPrimary = false,
                onClick = { navController.navigate("auto_playlist/downloaded") },
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
        } else {
          Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (showLiked) {
              StageHeroCollectionTile(
                title = stringResource(R.string.liked),
                icon = R.drawable.favorite,
                isPrimary = true,
                onClick = { navController.navigate("auto_playlist/liked") },
                modifier = Modifier.weight(1.26f).fillMaxHeight(),
              )
            }
            if (showDownloaded) {
              StageHeroCollectionTile(
                title = stringResource(R.string.offline),
                icon = R.drawable.download,
                isPrimary = false,
                onClick = { navController.navigate("auto_playlist/downloaded") },
                modifier = Modifier.weight(1f).fillMaxHeight(),
              )
            }
          }
        }
      }
    }

    if (showTop || showExported) {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(
              horizontal = SonanceStageTokens.spacing.screenHorizontal,
              vertical = 2.dp,
            ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (showTop) {
          StageSecondaryCollectionChip(
            title = stringResource(R.string.my_top) + " $topSize",
            icon = R.drawable.trending_up,
            onClick = { navController.navigate("top_playlist/$topSize") },
          )
        }
        if (showExported) {
          StageSecondaryCollectionChip(
            title = stringResource(R.string.action_exported),
            icon = R.drawable.folder_managed,
            onClick = { navController.navigate("auto_playlist/exported") },
          )
        }
      }
    }
  }
}

@Composable
private fun StageHeroCollectionTile(
  title: String,
  @DrawableRes icon: Int,
  isPrimary: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberLibraryReducedMotion()
  val haptics = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue =
        when {
          isPressed -> 0.965f
          isHovered -> 1.015f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "heroCollectionScale",
    )

  val bgColor by
    animateColorAsState(
      targetValue =
        when {
          isPressed || isHovered -> colors.elevated
          else -> colors.sleeve
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "heroCollectionBg",
    )

  val shape = if (isPrimary) SonanceStageTokens.shapes.sleeve else SonanceStageTokens.shapes.sleeveMirror
  val borderColor =
    when {
      isFocused -> colors.accent
      isPrimary -> colors.accent.copy(alpha = 0.45f)
      isHovered -> colors.borderStrong
      else -> colors.border
    }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      modifier
        .height(46.dp)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .then(
          if (isFocused) {
            Modifier.border(2.dp, colors.accent, shape).padding(2.dp)
          } else {
            Modifier
          }
        )
        .clip(shape)
        .background(bgColor)
        .border(1.dp, borderColor, shape)
        .hoverable(interactionSource)
        .focusable(interactionSource = interactionSource)
        .onPreviewKeyEvent { keyEvent ->
          if (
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
          role = Role.Button,
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
          },
        ),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(28.dp)
            .clip(CircleShape)
            .background(if (isPrimary) colors.accent.copy(alpha = 0.16f) else colors.tray)
            .border(1.dp, if (isPrimary) colors.accent else colors.border, CircleShape),
      ) {
        Icon(
          painter = painterResource(id = icon),
          contentDescription = null,
          tint = if (isPrimary) colors.accent else colors.inkPrimary,
          modifier = Modifier.size(14.dp),
        )
      }

      Text(
        text = title,
        style = SonanceStageTokens.type.labelStrong,
        color = colors.inkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun StageSecondaryCollectionChip(
  title: String,
  @DrawableRes icon: Int,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberLibraryReducedMotion()
  val haptics = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue =
        when {
          isPressed -> 0.95f
          isHovered -> 1.03f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "secondaryCollectionScale",
    )

  val borderColor =
    when {
      isFocused -> colors.accent
      isHovered -> colors.borderStrong
      else -> colors.border
    }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    modifier =
      modifier
        .height(30.dp)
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
        .background(if (isPressed || isHovered) colors.elevated else colors.sleeve)
        .border(1.dp, borderColor, SonanceStageTokens.shapes.control)
        .hoverable(interactionSource)
        .focusable(interactionSource = interactionSource)
        .onPreviewKeyEvent { keyEvent ->
          if (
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
          role = Role.Button,
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
          },
        )
        .padding(horizontal = 12.dp),
  ) {
    Icon(
      painter = painterResource(id = icon),
      contentDescription = null,
      tint = colors.accent,
      modifier = Modifier.size(16.dp),
    )
    Text(
      text = title,
      style = SonanceStageTokens.type.caption,
      color = colors.inkPrimary,
      maxLines = 1,
    )
  }
}
