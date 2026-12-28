@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package vex.sonance.app.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.FloatingToolbarScrollBehavior
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import vex.sonance.app.R
import vex.sonance.app.ui.screens.Screens
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.rememberStageReducedMotion

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FloatingNavigationToolbar(
  items: List<Screens>,
  pureBlack: Boolean,
  modifier: Modifier = Modifier,
  onFabClick: (() -> Unit)? = null,
  fabIconRes: Int? = null,
  fabContentDescription: String = "",
  onShuffleClick: (() -> Unit)? = null,
  shuffleEnabled: Boolean = false,
  shuffleIconRes: Int? = null,
  shuffleContentDescription: String = "",
  onMusicRecognitionClick: (() -> Unit)? = null,
  musicRecognitionContentDescription: String = "",
  onAiHubClick: (() -> Unit)? = null,
  aiHubIconRes: Int? = null,
  aiHubContentDescription: String = "",
  onWrappedClick: (() -> Unit)? = null,
  scrollBehavior: FloatingToolbarScrollBehavior? = null,
  onSearchLongClick: (() -> Unit)? = null,
  isSelected: (Screens) -> Boolean,
  onItemClick: (Screens, Boolean) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val glassConfig = LocalGlassEffectConfig.current
  val useGlass = glassConfig.isEnabledFor(GlassComponent.NAV_BAR) && isGlassSupported()
  val dockShape =
    RoundedCornerShape(
      topStart = SonanceStageTokens.radii.sleeveTopStart,
      topEnd = SonanceStageTokens.radii.sleeveTopEnd,
      bottomEnd = SonanceStageTokens.radii.sleeveBottomEnd,
      bottomStart = SonanceStageTokens.radii.sleeveBottomStart,
    )

  val toolbarContainerColor =
    when {
      pureBlack -> Color.Black
      else -> colors.dock
    }
  val toolbarColors =
    FloatingToolbarDefaults.standardFloatingToolbarColors(toolbarContainerColor = Color.Transparent)

  val toolbarModifier =
    if (useGlass) {
      Modifier.clip(dockShape)
        .liquidGlass(config = glassConfig, shape = dockShape)
        .border(1.dp, colors.borderStrong.copy(alpha = 0.6f), dockShape)
    } else {
      Modifier.clip(dockShape)
        .background(toolbarContainerColor, dockShape)
        .border(1.dp, colors.borderStrong, dockShape)
    }

  Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    HorizontalFloatingToolbar(
      expanded = true,
      modifier = Modifier.widthIn(max = 500.dp).then(toolbarModifier),
      colors = toolbarColors,
      scrollBehavior = scrollBehavior,
    ) {
      ToolbarItemsContainer(
        items = items,
        showSelectedLabels = true,
        onMusicRecognitionClick = onMusicRecognitionClick,
        musicRecognitionContentDescription = musicRecognitionContentDescription,
        isSelected = isSelected,
        onItemClick = onItemClick,
        hasFabAction = onFabClick != null && fabIconRes != null,
        onFabClick = onFabClick,
        fabIconRes = fabIconRes,
        fabContentDescription = fabContentDescription,
        onSearchLongClick = onSearchLongClick,
      )
    }
  }
}

@Composable
private fun ToolbarItemsContainer(
  items: List<Screens>,
  showSelectedLabels: Boolean,
  onMusicRecognitionClick: (() -> Unit)?,
  musicRecognitionContentDescription: String,
  isSelected: (Screens) -> Boolean,
  onItemClick: (Screens, Boolean) -> Unit,
  hasFabAction: Boolean = false,
  onFabClick: (() -> Unit)? = null,
  fabIconRes: Int? = null,
  fabContentDescription: String = "",
  onSearchLongClick: (() -> Unit)? = null,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val density = LocalDensity.current
  val itemWidths = remember { mutableStateMapOf<Screens, Dp>() }
  val itemPositions = remember { mutableStateMapOf<Screens, Dp>() }

  val activeScreen = items.find(isSelected)
  val targetWidth = itemWidths[activeScreen] ?: 0.dp
  val targetPosition = itemPositions[activeScreen] ?: 0.dp

  val slidingPillWidth by
    animateDpAsState(
      targetValue = targetWidth,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
      label = "pillWidth",
    )
  val slidingPillOffset by
    animateDpAsState(
      targetValue = targetPosition,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
      label = "pillOffset",
    )

  Box(modifier = Modifier.height(IntrinsicSize.Min)) {
    Box(modifier = Modifier.matchParentSize()) {
      if (targetWidth > 0.dp) {
        Box(
          modifier =
            Modifier.offset(x = slidingPillOffset)
              .width(slidingPillWidth)
              .fillMaxHeight()
              .background(
                color = colors.accent.copy(alpha = 0.16f),
                shape = SonanceStageTokens.shapes.control,
              )
              .border(
                width = 1.dp,
                color = colors.accent.copy(alpha = 0.45f),
                shape = SonanceStageTokens.shapes.control,
              )
        )
      }
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      items.forEach { screen ->
        if (screen == Screens.Library && onMusicRecognitionClick != null) {
          FloatingNavigationToolbarActionItem(
            iconRes = R.drawable.mic,
            contentDescription = musicRecognitionContentDescription.ifBlank { "Identifikasi lagu" },
            onClick = onMusicRecognitionClick,
          )
        }

        val selected = isSelected(screen)
        FloatingNavigationToolbarItem(
          screen = screen,
          selected = selected,
          showSelectedLabel = showSelectedLabels,
          onClick = { onItemClick(screen, selected) },
          onLongClick = if (screen == Screens.Search) onSearchLongClick else null,
          modifier =
            Modifier.onGloballyPositioned { coordinates ->
              itemWidths[screen] = with(density) { coordinates.size.width.toDp() }
              itemPositions[screen] = with(density) { coordinates.positionInParent().x.toDp() }
            },
        )
      }

      if (hasFabAction && fabIconRes != null && onFabClick != null) {
        FloatingNavigationToolbarActionItem(
          iconRes = fabIconRes,
          contentDescription =
            fabContentDescription.ifEmpty { stringResource(R.string.create_playlist) },
          onClick = onFabClick,
          emphasize = true,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FloatingToolbarOverflowMenuButton(
  pureBlack: Boolean,
  onShuffleClick: (() -> Unit)?,
  shuffleEnabled: Boolean,
  shuffleIconRes: Int?,
  onAiHubClick: (() -> Unit)?,
  aiHubIconRes: Int?,
  aiHubContentDescription: String,
  onWrappedClick: (() -> Unit)? = null,
) {
  var showSheet by rememberSaveable { mutableStateOf(false) }

  Box {
    FloatingNavigationToolbarActionItem(
      iconRes = R.drawable.more_horiz,
      contentDescription = stringResource(R.string.more_label),
      onClick = { showSheet = true },
    )

    if (showSheet) {
      FloatingToolbarOverflowSheet(
        onDismiss = { showSheet = false },
        onShuffleClick = onShuffleClick,
        shuffleEnabled = shuffleEnabled,
        shuffleIconRes = shuffleIconRes,
        onAiHubClick = onAiHubClick,
        aiHubIconRes = aiHubIconRes,
        aiHubContentDescription = aiHubContentDescription,
        onWrappedClick = onWrappedClick,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FloatingToolbarOverflowSheet(
  onDismiss: () -> Unit,
  onShuffleClick: (() -> Unit)?,
  shuffleEnabled: Boolean,
  shuffleIconRes: Int?,
  onAiHubClick: (() -> Unit)?,
  aiHubIconRes: Int?,
  aiHubContentDescription: String,
  onWrappedClick: (() -> Unit)?,
) {
  val colors = SonanceStageTokens.colors
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()

  fun dismissAndRun(action: () -> Unit) {
    scope.launch {
      sheetState.hide()
      onDismiss()
      action()
    }
  }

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
              text = stringResource(R.string.shuffle),
              style = SonanceStageTokens.type.labelStrong,
              color = colors.inkPrimary,
            )
            Text(
              text = if (shuffleEnabled) "Mode acak aktif" else "Putar berurutan",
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
          onClick = { dismissAndRun(onAiHubClick) },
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

      if (onWrappedClick != null) {
        StageSurfaceRow(
          onClick = { dismissAndRun(onWrappedClick) },
        ) {
          Icon(
            painter = painterResource(R.drawable.ic_sonance_wrapped),
            contentDescription = null,
            tint = colors.secondary,
            modifier = Modifier.size(20.dp),
          )
          Spacer(Modifier.width(12.dp))
          Text(
            text = "Sonance Wrapped",
            style = SonanceStageTokens.type.labelStrong,
            color = colors.inkPrimary,
            modifier = Modifier.weight(1f),
          )
          Surface(
            shape = SonanceStageTokens.shapes.tag,
            color = colors.secondary.copy(alpha = 0.16f),
          ) {
            Text(
              text = "RECAP",
              style = SonanceStageTokens.type.microTag,
              color = colors.secondary,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun FloatingNavigationToolbarItem(
  screen: Screens,
  selected: Boolean,
  showSelectedLabel: Boolean,
  onClick: () -> Unit,
  onLongClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val shape = SonanceStageTokens.shapes.control
  val showLabel = selected && showSelectedLabel

  val interactionSource = remember(screen.route) { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val pressScale by
    animateFloatAsState(
      targetValue =
        when {
          isPressed -> 0.92f
          isHovered -> 1.04f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "toolbarItemScale",
    )

  val contentColor by
    animateColorAsState(
      targetValue = if (selected) colors.accent else colors.inkSecondary,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
      label = "toolbarItemColor",
    )

  val horizontalPadding by
    animateDpAsState(
      targetValue = if (showLabel) 14.dp else 11.dp,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
      label = "toolbarItemPadding",
    )

  Row(
    modifier =
      modifier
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
        .clip(shape)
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
        .combinedClickable(
          interactionSource = interactionSource,
          indication = null,
          role = Role.Tab,
          onClick = onClick,
          onLongClick = onLongClick,
        )
        .semantics {
          this.selected = selected
        }
        .widthIn(min = 46.dp)
        .padding(horizontal = horizontalPadding, vertical = 11.dp),
    horizontalArrangement = Arrangement.Center,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Crossfade(
      targetState = selected,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "iconCrossfade",
    ) { isSelected ->
      Icon(
        painter = painterResource(if (isSelected) screen.iconIdActive else screen.iconIdInactive),
        contentDescription = stringResource(screen.titleId),
        tint = contentColor,
        modifier = Modifier.size(20.dp),
      )
    }

    AnimatedVisibility(
      visible = showLabel,
      enter =
        if (reducedMotion) fadeIn()
        else
          fadeIn(SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs)) +
            expandHorizontally(
              animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs),
              expandFrom = Alignment.Start,
            ),
      exit =
        if (reducedMotion) fadeOut()
        else
          fadeOut(SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs)) +
            shrinkHorizontally(
              animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs),
              shrinkTowards = Alignment.Start,
            ),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Spacer(modifier = Modifier.size(7.dp))
        Text(
          text = stringResource(screen.titleId),
          color = colors.inkPrimary,
          style = SonanceStageTokens.type.caption.copy(fontWeight = FontWeight.Bold),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun FloatingNavigationToolbarActionItem(
  iconRes: Int,
  contentDescription: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  emphasize: Boolean = false,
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
          isPressed -> 0.90f
          isHovered -> 1.06f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "toolbarActionScale",
    )

  Row(
    modifier =
      modifier
        .graphicsLayer {
          scaleX = pressScale
          scaleY = pressScale
        }
        .then(
          if (isFocused) {
            Modifier.border(2.dp, colors.accent, CircleShape).padding(2.dp)
          } else {
            Modifier
          }
        )
        .clip(CircleShape)
        .background(if (emphasize) colors.accent else Color.Transparent, CircleShape)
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
          role = Role.Button,
          onClick = onClick,
        )
        .widthIn(min = 44.dp)
        .padding(horizontal = 11.dp, vertical = 11.dp),
    horizontalArrangement = Arrangement.Center,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      painter = painterResource(iconRes),
      contentDescription = contentDescription,
      tint = if (emphasize) colors.onAccent else colors.inkSecondary,
      modifier = Modifier.size(20.dp),
    )
  }
}
