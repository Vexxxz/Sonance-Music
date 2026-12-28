@file:OptIn(ExperimentalSharedTransitionApi::class)

package vex.sonance.app.ui.component

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vex.sonance.app.R
import vex.sonance.app.ui.component.floatingtabbar.ContinuumDockEvent
import vex.sonance.app.ui.component.floatingtabbar.FloatingTabBar
import vex.sonance.app.ui.component.floatingtabbar.FloatingTabBarDefaults
import vex.sonance.app.ui.component.floatingtabbar.FloatingTabBarScrollConnection
import vex.sonance.app.ui.player.FloatingMiniPlayer
import vex.sonance.app.ui.screens.Screens
import vex.sonance.app.ui.theme.SonanceStageTokens

@Composable
fun AppFloatingNavBar(
  navigationItems: List<Screens>,
  currentRoute: String?,
  onItemClick: (Screens, Boolean) -> Unit,
  scrollConnection: FloatingTabBarScrollConnection,
  modifier: Modifier = Modifier,
  pureBlack: Boolean = false,
  enableLiquidGlass: Boolean = true,
  showPlayerAccessory: Boolean = false,
  onAccessoryClick: () -> Unit = {},
  onAccessoryVerticalDragDelta: ((Float) -> Unit)? = null,
  onAccessoryVerticalDragEnd: ((Float) -> Unit)? = null,
  onAccessoryDismiss: (() -> Unit)? = null,
  onMusicRecognitionClick: (() -> Unit)? = null,
  musicRecognitionContentDescription: String = "",
  onSearchLongClick: (() -> Unit)? = null,
  onShuffleClick: (() -> Unit)? = null,
  shuffleEnabled: Boolean = false,
  onAiHubClick: (() -> Unit)? = null,
  onSettingsClick: (() -> Unit)? = null,
  onExpandedMiniPlayerBoundsChanged: (Rect) -> Unit = {},
  onNavBarBoundsChanged: (Rect) -> Unit = {},
) {
  val colors = SonanceStageTokens.colors
  val glassConfig = LocalGlassEffectConfig.current
  val useGlass =
    enableLiquidGlass && glassConfig.isEnabledFor(GlassComponent.NAV_BAR) && isGlassSupported()
  val adaptiveTextColor = glassResolvedContentColor(glassConfig)

  val backgroundColor =
    when {
      useGlass -> Color.Transparent
      pureBlack -> Color.Black
      else -> colors.dock
    }
  val selectedContentColor = if (useGlass) adaptiveTextColor else colors.accent
  val unselectedContentColor =
    when {
      useGlass -> adaptiveTextColor.copy(alpha = 0.72f)
      else -> colors.inkSecondary
    }
  val accessoryContentColor =
    when {
      useGlass -> adaptiveTextColor
      else -> colors.inkPrimary
    }

  val pillShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
  val tabBarContentModifier =
    if (useGlass) {
      Modifier.liquidGlass(config = glassConfig, shape = pillShape)
    } else {
      Modifier
    }

  val selectedTabKey =
    navigationItems
      .firstOrNull { screen -> isRouteSelected(currentRoute, screen.route, navigationItems) }
      ?.route
  val searchScreen = navigationItems.firstOrNull { it == Screens.Search }
  val tabScreens = remember(navigationItems) { navigationItems.filter { it != Screens.Search } }

  fun buildAccessory(
    isInline: Boolean
  ): (@Composable SharedTransitionScope.(Modifier, AnimatedVisibilityScope) -> Unit)? {
    if (!showPlayerAccessory) return null
    val accessoryShape = RoundedCornerShape(if (isInline) 28.dp else 24.dp)
    return { accessoryModifier, _ ->
      val accessoryGlassMod =
        if (useGlass) Modifier.liquidGlass(config = glassConfig, shape = accessoryShape) else Modifier
      val baseModifier =
        if (isInline) {
          accessoryModifier.onGloballyPositioned {
            if (scrollConnection.isInline) {
              onExpandedMiniPlayerBoundsChanged(it.boundsInRoot())
            }
          }
        } else {
          accessoryModifier.fillMaxWidth().onGloballyPositioned {
            if (!scrollConnection.isInline) {
              onExpandedMiniPlayerBoundsChanged(it.boundsInRoot())
            }
          }
        }
      FloatingMiniPlayer(
        isInline = isInline,
        contentColor = accessoryContentColor,
        onClick = onAccessoryClick,
        onVerticalExpandDelta = onAccessoryVerticalDragDelta,
        onVerticalExpandEnd = onAccessoryVerticalDragEnd,
        onDismiss = onAccessoryDismiss,
        modifier = baseModifier.then(accessoryGlassMod),
      )
    }
  }

  val shuffleLabel = stringResource(R.string.shuffle)
  val recognitionLabel = musicRecognitionContentDescription.ifBlank { "Sonance Find" }
  val aiHubLabel = stringResource(R.string.ai_lyrics_translation)
  val settingsLabel = stringResource(R.string.settings)

  FloatingTabBar(
    selectedTabKey = selectedTabKey,
    scrollConnection = scrollConnection,
    modifier = modifier,
    tabBarContentModifier = tabBarContentModifier,
    inlineAccessory = buildAccessory(isInline = true),
    expandedAccessory = buildAccessory(isInline = false),
    colors =
      FloatingTabBarDefaults.colors(
        backgroundColor = backgroundColor,
        accessoryBackgroundColor = backgroundColor,
      ),
    onNavBarBoundsChanged = onNavBarBoundsChanged,
    contentKey =
      listOf(
        selectedTabKey,
        navigationItems,
        selectedContentColor,
        unselectedContentColor,
        onMusicRecognitionClick,
        musicRecognitionContentDescription,
        shuffleEnabled,
        onShuffleClick != null,
        onAiHubClick != null,
        onSettingsClick != null,
      ),
  ) {
    tabScreens.forEach { screen ->
      if (screen == Screens.Library && onMusicRecognitionClick != null) {
        tab(
          key = "music_recognition",
          title = {
            Text(
              text = recognitionLabel,
              style = SonanceStageTokens.type.caption,
              color = unselectedContentColor,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          icon = {
            Icon(
              painter = painterResource(R.drawable.mic),
              contentDescription = recognitionLabel,
              tint = unselectedContentColor,
            )
          },
          onClick = {
            scrollConnection.dispatch(ContinuumDockEvent.TabSelected)
            onMusicRecognitionClick()
          },
        )
      }

      val isSelected = screen.route == selectedTabKey
      val itemTint = if (isSelected) selectedContentColor else unselectedContentColor
      tab(
        key = screen.route,
        title = {
          Text(
            text = stringResource(screen.titleId),
            style =
              SonanceStageTokens.type.caption.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
              ),
            color = itemTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        icon = {
          Icon(
            painter =
              painterResource(if (isSelected) screen.iconIdActive else screen.iconIdInactive),
            contentDescription = stringResource(screen.titleId),
            tint = itemTint,
          )
        },
        onClick = {
          scrollConnection.dispatch(ContinuumDockEvent.TabSelected)
          onItemClick(screen, isSelected)
        },
      )
    }

    searchScreen?.let { screen ->
      val isSelected = screen.route == selectedTabKey
      standaloneTab(
        key = screen.route,
        icon = {
          Icon(
            painter =
              painterResource(if (isSelected) screen.iconIdActive else screen.iconIdInactive),
            contentDescription = stringResource(screen.titleId),
            tint = if (isSelected) selectedContentColor else unselectedContentColor,
            modifier = Modifier.size(22.dp),
          )
        },
        condensedIcon = null,
        onClick = { onItemClick(screen, isSelected) },
        onLongClick = onSearchLongClick,
      )
    }

    if (onMusicRecognitionClick != null) {
      satelliteAction(
        key = "satellite_find",
        label = recognitionLabel,
        icon = {
          Icon(
            painter = painterResource(R.drawable.mic),
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(18.dp),
          )
        },
        onClick = onMusicRecognitionClick,
      )
    }
    if (onShuffleClick != null) {
      satelliteAction(
        key = "satellite_shuffle",
        label = shuffleLabel,
        isActive = shuffleEnabled,
        icon = {
          Icon(
            painter = painterResource(R.drawable.shuffle),
            contentDescription = null,
            tint = if (shuffleEnabled) colors.accent else colors.inkPrimary,
            modifier = Modifier.size(18.dp),
          )
        },
        onClick = onShuffleClick,
      )
    }
    if (onAiHubClick != null) {
      satelliteAction(
        key = "satellite_ai",
        label = aiHubLabel,
        icon = {
          Icon(
            painter = painterResource(R.drawable.sparks),
            contentDescription = null,
            tint = colors.inkPrimary,
            modifier = Modifier.size(18.dp),
          )
        },
        onClick = onAiHubClick,
      )
    }
    if (onSettingsClick != null) {
      satelliteAction(
        key = "satellite_settings",
        label = settingsLabel,
        icon = {
          Icon(
            painter = painterResource(R.drawable.settings),
            contentDescription = null,
            tint = colors.inkPrimary,
            modifier = Modifier.size(18.dp),
          )
        },
        onClick = onSettingsClick,
      )
    }
  }
}
