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
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import vex.sonance.app.R
import vex.sonance.app.ui.screens.Screens
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.rememberStageReducedMotion

@Stable
fun isScreenActive(screen: Screens, currentRoute: String?): Boolean {
  if (currentRoute == null) return false
  if (currentRoute == screen.route || currentRoute.startsWith("${screen.route}/")) return true
  return when (screen) {
    Screens.Search -> currentRoute == "search" || currentRoute.startsWith("search/")
    Screens.Home -> currentRoute == "home" || currentRoute.startsWith("home/")
    Screens.Library -> currentRoute == "library" || currentRoute.startsWith("library_")
    Screens.ListenTogether ->
      currentRoute == "listen_together" || currentRoute.startsWith("listen_together/")
    Screens.Generate -> currentRoute == "generate" || currentRoute.startsWith("generate/")
    Screens.Settings -> currentRoute == "settings" || currentRoute.startsWith("settings/")
  }
}

@Stable
fun isRouteSelected(
  currentRoute: String?,
  screenRoute: String,
  navigationItems: List<Screens>,
): Boolean {
  val targetScreen = navigationItems.firstOrNull { it.route == screenRoute }
  if (targetScreen != null) return isScreenActive(targetScreen, currentRoute)
  if (currentRoute == null) return false
  return currentRoute == screenRoute || currentRoute.startsWith("$screenRoute/")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavigationRail(
  navigationItems: List<Screens>,
  currentRoute: String?,
  onItemClick: (Screens, Boolean) -> Unit,
  modifier: Modifier = Modifier,
  pureBlack: Boolean = false,
  onSearchLongClick: (() -> Unit)? = null,
  onMusicRecognitionClick: (() -> Unit)? = null,
  musicRecognitionContentDescription: String = "",
  onShuffleClick: (() -> Unit)? = null,
  shuffleEnabled: Boolean = false,
  shuffleIconRes: Int? = null,
  shuffleContentDescription: String = "",
  onAiHubClick: (() -> Unit)? = null,
  aiHubIconRes: Int? = null,
  aiHubContentDescription: String = "",
) {
  val colors = SonanceStageTokens.colors
  val railBg = if (pureBlack) Color.Black else colors.tray
  var showMoreOptionsSheet by rememberSaveable { mutableStateOf(false) }
  val hasMoreOptions = (onShuffleClick != null && shuffleIconRes != null) || onAiHubClick != null

  Row(
    modifier = modifier.fillMaxHeight().width(86.dp).background(railBg),
  ) {
    Column(
      modifier = Modifier.weight(1f).fillMaxHeight().padding(vertical = 16.dp, horizontal = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Spacer(modifier = Modifier.weight(1f))

      navigationItems.forEach { screen ->
        val isSelected =
          remember(currentRoute, screen.route) {
            isRouteSelected(currentRoute, screen.route, navigationItems)
          }
        val iconRes =
          remember(isSelected, screen) {
            if (isSelected) screen.iconIdActive else screen.iconIdInactive
          }
        val isSearchItem = screen == Screens.Search && onSearchLongClick != null
        val interactionSource = remember(screen.route) { MutableInteractionSource() }

        if (isSearchItem) {
          ObserveSearchLongPress(
            interactionSource = interactionSource,
            onTap = { onItemClick(screen, isSelected) },
            onLongPress = onSearchLongClick!!,
          )
        }

        StageNavItem(
          label = stringResource(screen.titleId),
          iconRes = iconRes,
          isSelected = isSelected,
          compact = false,
          vertical = true,
          interactionSource = interactionSource,
          onClick = { if (!isSearchItem) onItemClick(screen, isSelected) },
          modifier = Modifier.fillMaxWidth(),
        )

        if (screen == Screens.Library && onMusicRecognitionClick != null) {
          StageNavItem(
            label = musicRecognitionContentDescription.ifBlank { "Identifikasi" },
            iconRes = R.drawable.mic,
            isSelected = false,
            compact = true,
            vertical = true,
            onClick = onMusicRecognitionClick,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }

      if (hasMoreOptions) {
        StageNavItem(
          label = stringResource(R.string.more_label),
          iconRes = R.drawable.more_horiz,
          isSelected = showMoreOptionsSheet,
          compact = true,
          vertical = true,
          onClick = { showMoreOptionsSheet = true },
          modifier = Modifier.fillMaxWidth(),
        )
      }

      Spacer(modifier = Modifier.weight(1f))
    }

    Box(modifier = Modifier.fillMaxHeight().width(1.dp).background(colors.border))
  }

  if (hasMoreOptions && showMoreOptionsSheet) {
    RailMoreOptionsSheet(
      onDismiss = { showMoreOptionsSheet = false },
      onShuffleClick = onShuffleClick,
      shuffleEnabled = shuffleEnabled,
      shuffleIconRes = shuffleIconRes,
      shuffleContentDescription = shuffleContentDescription,
      onAiHubClick = onAiHubClick,
      aiHubIconRes = aiHubIconRes,
      aiHubContentDescription = aiHubContentDescription,
    )
  }
}

@Composable
fun AppNavigationBar(
  navigationItems: List<Screens>,
  currentRoute: String?,
  onItemClick: (Screens, Boolean) -> Unit,
  modifier: Modifier = Modifier,
  pureBlack: Boolean = false,
  slimNav: Boolean = false,
  glassEnabled: Boolean = false,
  onSearchLongClick: (() -> Unit)? = null,
) {
  val colors = SonanceStageTokens.colors
  val dockColor =
    when {
      pureBlack -> Color.Black
      glassEnabled -> colors.dock.copy(alpha = 0.86f)
      else -> colors.dock
    }

  Surface(
    modifier = modifier.fillMaxWidth(),
    color = dockColor,
    border = BorderStroke(1.dp, colors.border),
  ) {
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 10.dp, vertical = if (slimNav) 6.dp else 8.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      navigationItems.forEach { screen ->
        val isSelected =
          remember(currentRoute, screen.route) {
            isRouteSelected(currentRoute, screen.route, navigationItems)
          }
        val iconRes =
          remember(isSelected, screen) {
            if (isSelected) screen.iconIdActive else screen.iconIdInactive
          }
        val isSearchItem = screen == Screens.Search && onSearchLongClick != null
        val interactionSource = remember(screen.route) { MutableInteractionSource() }

        if (isSearchItem) {
          ObserveSearchLongPress(
            interactionSource = interactionSource,
            onTap = { onItemClick(screen, isSelected) },
            onLongPress = onSearchLongClick!!,
          )
        }

        StageNavItem(
          label = stringResource(screen.titleId),
          iconRes = iconRes,
          isSelected = isSelected,
          compact = slimNav,
          vertical = true,
          interactionSource = interactionSource,
          onClick = { if (!isSearchItem) onItemClick(screen, isSelected) },
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@Composable
private fun StageNavItem(
  label: String,
  iconRes: Int,
  isSelected: Boolean,
  compact: Boolean,
  vertical: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue =
        when {
          isPressed -> 0.92f
          isHovered -> 1.04f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "stageNavScale",
    )
  val liftY by
    animateDpAsState(
      targetValue = if (isSelected && !isPressed) (-1).dp else 0.dp,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
      label = "stageNavLift",
    )
  val containerBg by
    animateColorAsState(
      targetValue =
        when {
          isSelected -> colors.accent.copy(alpha = 0.16f)
          isHovered -> colors.sleeve
          else -> Color.Transparent
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
      label = "stageNavBg",
    )
  val tint by
    animateColorAsState(
      targetValue = if (isSelected) colors.accent else colors.inkSecondary,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
      label = "stageNavTint",
    )

  val density = LocalDensity.current
  val liftPx = with(density) { liftY.toPx() }
  val shape = SonanceStageTokens.shapes.sleeve

  Box(
    modifier =
      modifier
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
          translationY = liftPx
        }
        .then(
          if (isFocused) {
            Modifier.border(2.dp, colors.accent, shape).padding(2.dp)
          } else {
            Modifier
          }
        )
        .clip(shape)
        .background(containerBg, shape)
        .then(
          if (isSelected) {
            Modifier.border(1.dp, colors.accent.copy(alpha = 0.45f), shape)
          } else {
            Modifier
          }
        )
        .hoverable(interactionSource = interactionSource)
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
          role = Role.Tab,
          onClick = onClick,
        )
        .semantics {
          role = Role.Tab
          selected = isSelected
          contentDescription = label
        }
        .padding(horizontal = 8.dp, vertical = if (compact) 8.dp else 7.dp),
    contentAlignment = Alignment.Center,
  ) {
    if (vertical) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Icon(
          painter = painterResource(id = iconRes),
          contentDescription = null,
          tint = tint,
          modifier = Modifier.size(if (isSelected) 22.dp else 20.dp),
        )
        if (!compact) {
          Text(
            text = label,
            style =
              SonanceStageTokens.type.microTag.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
              ),
            color = if (isSelected) colors.inkPrimary else colors.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Box(
          modifier =
            Modifier
              .width(if (isSelected) 16.dp else 0.dp)
              .height(2.5.dp)
              .clip(SonanceStageTokens.shapes.orb)
              .background(if (isSelected) colors.accent else Color.Transparent)
        )
      }
    } else {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          painter = painterResource(id = iconRes),
          contentDescription = null,
          tint = tint,
          modifier = Modifier.size(20.dp),
        )
        if (!compact) {
          Text(
            text = label,
            style = SonanceStageTokens.type.caption,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
private fun ObserveSearchLongPress(
  interactionSource: MutableInteractionSource,
  onTap: () -> Unit,
  onLongPress: () -> Unit,
) {
  val haptics = LocalHapticFeedback.current
  val viewConfiguration = LocalViewConfiguration.current

  LaunchedEffect(interactionSource) {
    var isLongClick = false
    interactionSource.interactions.collectLatest { interaction ->
      when (interaction) {
        is PressInteraction.Press -> {
          isLongClick = false
          delay(viewConfiguration.longPressTimeoutMillis)
          isLongClick = true
          haptics.performHapticFeedback(HapticFeedbackType.LongPress)
          onLongPress()
        }
        is PressInteraction.Release -> {
          if (!isLongClick) onTap()
        }
        is PressInteraction.Cancel -> isLongClick = false
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RailMoreOptionsSheet(
  onDismiss: () -> Unit,
  onShuffleClick: (() -> Unit)?,
  shuffleEnabled: Boolean,
  shuffleIconRes: Int?,
  shuffleContentDescription: String,
  onAiHubClick: (() -> Unit)?,
  aiHubIconRes: Int?,
  aiHubContentDescription: String,
) {
  val colors = SonanceStageTokens.colors
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    dragHandle = { BottomSheetDefaults.DragHandle(color = colors.borderStrong) },
    containerColor = colors.tray,
    shape = SonanceStageTokens.shapes.sheet,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 32.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = stringResource(R.string.more_options).uppercase(),
        style = SonanceStageTokens.type.microTag,
        color = colors.accent,
      )
      Text(
        text = stringResource(R.string.more_options),
        style = SonanceStageTokens.type.stageHeadline,
        color = colors.inkPrimary,
      )

      if (onShuffleClick != null && shuffleIconRes != null) {
        StageSurfaceRow(
          onClick = onShuffleClick,
          selected = shuffleEnabled,
          modifier =
            Modifier.semantics {
              stateDescription = if (shuffleEnabled) "Acak aktif" else "Acak nonaktif"
            },
        ) {
          Icon(
            painter = painterResource(shuffleIconRes),
            contentDescription = null,
            tint = if (shuffleEnabled) colors.accent else colors.inkPrimary,
            modifier = Modifier.size(20.dp),
          )
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = shuffleContentDescription.ifBlank { stringResource(R.string.shuffle) },
              style = SonanceStageTokens.type.labelStrong,
              color = colors.inkPrimary,
            )
            Text(
              text = if (shuffleEnabled) "Sedang aktif" else "Putar berurutan",
              style = SonanceStageTokens.type.caption,
              color = colors.inkSecondary,
            )
          }
          Surface(
            shape = SonanceStageTokens.shapes.tag,
            color = if (shuffleEnabled) colors.accent else colors.elevated,
          ) {
            Text(
              text = if (shuffleEnabled) "ON" else "OFF",
              style = SonanceStageTokens.type.microTag,
              color = if (shuffleEnabled) colors.onAccent else colors.inkMuted,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
      }

      if (onAiHubClick != null && aiHubIconRes != null) {
        StageSurfaceRow(
          onClick = {
            onDismiss()
            onAiHubClick()
          },
        ) {
          Icon(
            painter = painterResource(aiHubIconRes),
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(20.dp),
          )
          Spacer(Modifier.width(12.dp))
          Text(
            text = aiHubContentDescription,
            style = SonanceStageTokens.type.labelStrong,
            color = colors.inkPrimary,
            modifier = Modifier.weight(1f),
          )
          Icon(
            painter = painterResource(R.drawable.arrow_forward),
            contentDescription = null,
            tint = colors.inkMuted,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }
  }
}
