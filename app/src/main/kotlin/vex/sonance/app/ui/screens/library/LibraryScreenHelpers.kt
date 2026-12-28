package vex.sonance.app.ui.screens.library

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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import vex.sonance.app.R
import vex.sonance.app.constants.GridItemSize
import vex.sonance.app.constants.GridThumbnailHeight
import vex.sonance.app.constants.LibraryViewType
import vex.sonance.app.constants.PlaylistSongSortType
import vex.sonance.app.ui.component.LibraryEmptyCard
import vex.sonance.app.ui.component.LibrarySubFilterCapsules
import vex.sonance.app.ui.component.LibraryViewToggleButton
import vex.sonance.app.ui.component.StageLibraryKeycap
import vex.sonance.app.ui.component.rememberLibraryReducedMotion
import vex.sonance.app.ui.theme.SonanceStageTokens

@Composable
internal fun LibraryScrollToTopEffect(
  navController: NavController,
  viewType: LibraryViewType,
  listState: LazyListState,
  gridState: LazyGridState,
) {
  val backStackEntry by navController.currentBackStackEntryAsState()
  val scrollToTop =
    backStackEntry?.savedStateHandle?.getStateFlow("scrollToTop", false)?.collectAsState()

  LaunchedEffect(scrollToTop?.value) {
    if (scrollToTop?.value != true) return@LaunchedEffect
    when (viewType) {
      LibraryViewType.LIST -> listState.animateScrollToItem(0)
      LibraryViewType.GRID -> gridState.animateScrollToItem(0)
    }
    backStackEntry?.savedStateHandle?.set("scrollToTop", false)
  }
}

@Composable
internal fun LibraryListScrollToTopEffect(
  navController: NavController,
  listState: LazyListState,
) {
  val backStackEntry by navController.currentBackStackEntryAsState()
  val scrollToTop =
    backStackEntry?.savedStateHandle?.getStateFlow("scrollToTop", false)?.collectAsState()

  LaunchedEffect(scrollToTop?.value) {
    if (scrollToTop?.value != true) return@LaunchedEffect
    listState.animateScrollToItem(0)
    backStackEntry?.savedStateHandle?.set("scrollToTop", false)
  }
}

internal fun libraryGridMinSize(gridItemSize: GridItemSize): Dp =
  GridThumbnailHeight + if (gridItemSize == GridItemSize.BIG) 24.dp else (-24).dp

/** Stacks the root Library header above a tab's secondary filter strip so Lazy item slots never overlap them. */
@Composable
internal fun <T> LibraryCombinedFilterHeader(
  filterContent: (@Composable () -> Unit)?,
  options: List<Pair<T, String>>,
  selected: T,
  onSelect: (T) -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    filterContent?.invoke()
    LibrarySubFilterCapsules(
      options = options,
      selected = selected,
      onSelect = onSelect,
    )
  }
}

@Composable
internal fun LibrarySectionHeader(
  title: String,
  modifier: Modifier = Modifier,
  topPadding: Dp = 14.dp,
  color: Color = SonanceStageTokens.colors.inkPrimary,
) {
  val colors = SonanceStageTokens.colors
  Column(
    modifier =
      modifier.fillMaxWidth().padding(
        start = SonanceStageTokens.spacing.screenHorizontal,
        end = SonanceStageTokens.spacing.screenHorizontal,
        top = topPadding,
        bottom = 6.dp,
      )
  ) {
    Text(
      text = title,
      style = SonanceStageTokens.type.stageHeadline,
      color = color,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Spacer(Modifier.height(6.dp))
    HorizontalDivider(thickness = 1.dp, color = colors.border.copy(alpha = 0.6f))
  }
}

@Composable
internal fun LibrarySearchOrEmptyPlaceholder(
  searchQuery: String,
  emptyIcon: Int,
  emptyTitle: String,
  emptySubtitle: String,
  searchModifier: Modifier = Modifier,
) {
  if (searchQuery.isNotBlank()) {
    LibraryEmptyCard(
      icon = R.drawable.search,
      title = stringResource(R.string.no_results_found),
      subtitle = searchQuery,
      modifier = searchModifier,
    )
  } else {
    LibraryEmptyCard(
      icon = emptyIcon,
      title = emptyTitle,
      subtitle = emptySubtitle,
    )
  }
}

@Composable
internal inline fun <reified T : Enum<T>> LibrarySortHeaderBar(
  sortType: T,
  sortDescending: Boolean,
  noinline onSortTypeChange: (T) -> Unit,
  noinline onSortDescendingChange: (Boolean) -> Unit,
  noinline sortTypeText: (T) -> Int,
  countText: String? = null,
  viewType: LibraryViewType? = null,
  noinline onToggleViewType: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberLibraryReducedMotion()
  var menuExpanded by remember { mutableStateOf(false) }
  val displayDescending = sortType != PlaylistSongSortType.CUSTOM

  val chevronRotation by
    animateFloatAsState(
      targetValue = if (menuExpanded) 180f else 0f,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
      label = "stageSortChevron",
    )

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box {
        val triggerInteraction = remember { MutableInteractionSource() }
        val isHovered by triggerInteraction.collectIsHoveredAsState()
        val isPressed by triggerInteraction.collectIsPressedAsState()
        val isFocused by triggerInteraction.collectIsFocusedAsState()
        val scale by
          animateFloatAsState(
            targetValue = if (isPressed) 0.95f else 1f,
            animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
            label = "sortTriggerScale",
          )

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier =
            Modifier.height(36.dp)
              .widthIn(min = 112.dp)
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
              .background(if (isHovered || menuExpanded) colors.elevated else colors.sleeve)
              .border(
                1.dp,
                if (menuExpanded) colors.accent else if (isHovered) colors.borderStrong else colors.border,
                SonanceStageTokens.shapes.control,
              )
              .hoverable(triggerInteraction)
              .focusable(interactionSource = triggerInteraction)
              .onPreviewKeyEvent { keyEvent ->
                if (
                  keyEvent.type == KeyEventType.KeyUp &&
                    (keyEvent.key == Key.Enter || keyEvent.key == Key.Spacebar)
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
                role = Role.DropdownList,
              ) { menuExpanded = !menuExpanded }
              .semantics { stateDescription = if (menuExpanded) "Terbuka" else "Tertutup" }
              .padding(horizontal = 12.dp),
        ) {
          Text(
            text = stringResource(sortTypeText(sortType)),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = SonanceStageTokens.type.caption.copy(fontWeight = FontWeight.SemiBold),
            color = colors.inkPrimary,
          )
          Icon(
            imageVector = Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = colors.inkSecondary,
            modifier =
              Modifier.size(17.dp).graphicsLayer { rotationZ = chevronRotation },
          )
        }

        DropdownMenu(
          expanded = menuExpanded,
          onDismissRequest = { menuExpanded = false },
          containerColor = colors.elevated,
          modifier =
            Modifier.widthIn(min = 180.dp)
              .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.row),
        ) {
          enumValues<T>().forEach { type ->
            val selected = sortType == type
            DropdownMenuItem(
              text = {
                Text(
                  text = stringResource(sortTypeText(type)),
                  style =
                    SonanceStageTokens.type.body.copy(
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    ),
                  color = if (selected) colors.accent else colors.inkPrimary,
                )
              },
              trailingIcon = {
                Icon(
                  painter =
                    painterResource(
                      if (selected) R.drawable.radio_button_checked
                      else R.drawable.radio_button_unchecked
                    ),
                  contentDescription = null,
                  tint = if (selected) colors.accent else colors.inkMuted,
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
        val orderRotation by
          animateFloatAsState(
            targetValue = if (sortDescending) 180f else 0f,
            animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
            label = "stageSortOrderRotation",
          )
        val dirInteraction = remember { MutableInteractionSource() }
        val isHovered by dirInteraction.collectIsHoveredAsState()
        val isFocused by dirInteraction.collectIsFocusedAsState()
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(36.dp)
              .then(
                if (isFocused) {
                  Modifier.border(2.dp, colors.accent, CircleShape).padding(2.dp)
                } else {
                  Modifier
                }
              )
              .clip(CircleShape)
              .background(if (isHovered) colors.elevated else colors.sleeve)
              .border(1.dp, if (isHovered) colors.borderStrong else colors.border, CircleShape)
              .hoverable(dirInteraction)
              .focusable(interactionSource = dirInteraction)
              .onPreviewKeyEvent { keyEvent ->
                if (
                  keyEvent.type == KeyEventType.KeyUp &&
                    (keyEvent.key == Key.Enter || keyEvent.key == Key.Spacebar)
                ) {
                  onSortDescendingChange(!sortDescending)
                  true
                } else {
                  false
                }
              }
              .clickable(
                interactionSource = dirInteraction,
                indication = null,
                role = Role.Button,
              ) { onSortDescendingChange(!sortDescending) }
              .semantics {
                stateDescription = orderLabel
                contentDescription = orderLabel
              },
        ) {
          Icon(
            painter = painterResource(R.drawable.arrow_upward),
            contentDescription = null,
            tint = colors.inkPrimary,
            modifier =
              Modifier.size(17.dp).graphicsLayer { rotationZ = orderRotation },
          )
        }
      }
    }

    Spacer(Modifier.weight(1f))

    if (countText != null) {
      Text(
        text = countText,
        style = SonanceStageTokens.type.numericTabular,
        color = colors.accent,
        maxLines = 1,
      )
    }

    if (viewType != null && onToggleViewType != null) {
      if (countText != null) {
        Spacer(Modifier.width(10.dp))
      }
      LibraryViewToggleButton(viewType = viewType, onToggle = onToggleViewType)
    }
  }
}

@Composable
internal fun LibrarySelectionTopBar(
  selectedCount: Int,
  allSelected: Boolean,
  hasSelection: Boolean,
  windowInsets: WindowInsets,
  onExitSelectionMode: () -> Unit,
  onToggleSelectAll: () -> Unit,
  onOpenSelectionMenu: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .background(colors.dock)
        .windowInsetsPadding(windowInsets)
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = SonanceStageTokens.spacing.screenHorizontal, vertical = 10.dp),
    ) {
      StageLibraryKeycap(
        iconRes = R.drawable.close,
        contentDescription = stringResource(R.string.close),
        size = 38.dp,
        iconSize = 18.dp,
        onClick = onExitSelectionMode,
      )

      Text(
        text = pluralStringResource(R.plurals.n_selected, selectedCount, selectedCount),
        style = SonanceStageTokens.type.numericTabular.copy(fontWeight = FontWeight.Bold),
        color = colors.inkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )

      Checkbox(
        checked = allSelected,
        onCheckedChange = { onToggleSelectAll() },
        colors =
          CheckboxDefaults.colors(
            checkedColor = colors.accent,
            checkmarkColor = colors.onAccent,
            uncheckedColor = colors.inkSecondary,
          ),
      )

      StageLibraryKeycap(
        iconRes = R.drawable.more_vert,
        contentDescription = stringResource(R.string.more_options),
        size = 38.dp,
        iconSize = 18.dp,
        enabled = hasSelection,
        isPrimaryAccent = hasSelection,
        onClick = onOpenSelectionMenu,
      )
    }
    HorizontalDivider(thickness = 1.dp, color = colors.accent)
  }
}
