@file:OptIn(ExperimentalSharedTransitionApi::class)

/*
 * Sonance Continuum Dock — Original 4-state morphing floating navigation system.
 * Derived from FloatingTabBar v1.0.1 (Apache 2.0) and re-architected for Sonance Continuum
 * with 4 morph states, magnetic detent condensed tab scrubbing, asymmetric contextual satellite
 * detach/micro-tray, continuous scroll-fraction + velocity-reactive physics, and IME/sheet arbitration.
 */

package vex.sonance.app.ui.component.floatingtabbar

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Indication
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import vex.sonance.app.ui.component.GlassComponent
import vex.sonance.app.ui.component.LocalGlassEffectConfig
import vex.sonance.app.ui.component.isGlassSupported
import vex.sonance.app.ui.component.liquidGlass
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.zIndex
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.rememberStageReducedMotion

/** Formal 4-state topology for the Sonance Continuum Dock. */
enum class ContinuumDockState {
  Rested_Expanded,
  Scroll_Condensed_Dock,
  Gesture_Quick_Switch_Peek,
  Contextual_Action_Tray,
}

sealed interface ContinuumDockEvent {
  data class ScrollConsumed(val consumedY: Float, val availableY: Float) : ContinuumDockEvent
  data class FlingVelocity(val velocityY: Float) : ContinuumDockEvent
  data object AnchorDragStart : ContinuumDockEvent
  data class AnchorDragUpdate(val deltaX: Float) : ContinuumDockEvent
  data object AnchorDragEnd : ContinuumDockEvent
  data object AnchorDragCancel : ContinuumDockEvent
  data object SatelliteLongPress : ContinuumDockEvent
  data object DismissTray : ContinuumDockEvent
  data object TapCondensedAnchor : ContinuumDockEvent
  data object TabSelected : ContinuumDockEvent
  data object ForceExpand : ContinuumDockEvent
  data object ForceCondense : ContinuumDockEvent
  data class ArbitrationChanged(val imeVisible: Boolean, val overlayBlocking: Boolean) :
    ContinuumDockEvent
}

enum class FloatingTabBarInlineBehavior {
  Never,
  OnScrollDown,
  OnScrollUp,
}

/**
 * State holder + [NestedScrollConnection] driving the 4-state Sonance Continuum Dock FSM.
 *
 * Implements asymmetric scroll hysteresis, velocity-flick override, short-list overflow guard
 * (via [onPostScroll] consumed delta verification), continuous [scrollFraction] & [velocityImpulse]
 * telemetry, mid-flight interrupt recovery, and IME/bottom-sheet conflict arbitration.
 */
@Stable
class FloatingTabBarScrollConnection(
  initialIsInline: Boolean = false,
  private val downThresholdPx: Float,
  private val upThresholdPx: Float = downThresholdPx * 0.64f,
  private val velocityFlickThresholdPxPerSec: Float = 720f,
  private val inlineBehavior: FloatingTabBarInlineBehavior =
    FloatingTabBarInlineBehavior.OnScrollDown,
) : NestedScrollConnection {

  var dockState by mutableStateOf(
    if (initialIsInline) ContinuumDockState.Scroll_Condensed_Dock
    else ContinuumDockState.Rested_Expanded
  )
    private set

  val isInline: Boolean
    get() =
      dockState == ContinuumDockState.Scroll_Condensed_Dock ||
        dockState == ContinuumDockState.Gesture_Quick_Switch_Peek ||
        dockState == ContinuumDockState.Contextual_Action_Tray

  /** Continuous normalized transition fraction [0f = Expanded, 1f = Condensed]. */
  var scrollFraction by mutableFloatStateOf(if (initialIsInline) 1f else 0f)
    private set

  /** Velocity-reactive normalized impulse [0f..1f] driving dynamic elevation and rim luminance. */
  var velocityImpulse by mutableFloatStateOf(0f)
    private set

  var isScrollingNow by mutableStateOf(false)
    private set

  var lastScrollImpulseTimestampMs by mutableLongStateOf(0L)
    private set

  /** Active horizontal scrub offset (in px) while in [ContinuumDockState.Gesture_Quick_Switch_Peek]. */
  var peekDragOffsetPx by mutableFloatStateOf(0f)
    private set

  var isImeBlocked by mutableStateOf(false)
    private set

  var isOverlayBlocking by mutableStateOf(false)
    private set

  private var accumulatedScrollPx = 0f
  private var lastConsumedScrollTimestampMs = 0L

  fun expand() {
    dispatch(ContinuumDockEvent.ForceExpand)
  }

  fun inline() {
    dispatch(ContinuumDockEvent.ForceCondense)
  }

  fun updateArbitration(imeVisible: Boolean, overlayBlocking: Boolean) {
    if (imeVisible != isImeBlocked || overlayBlocking != isOverlayBlocking) {
      dispatch(ContinuumDockEvent.ArbitrationChanged(imeVisible, overlayBlocking))
    }
  }

  fun onDecayTick() {
    if (velocityImpulse > 0.01f) {
      velocityImpulse *= 0.82f
    } else {
      velocityImpulse = 0f
    }
    if (isScrollingNow && System.currentTimeMillis() - lastScrollImpulseTimestampMs >= 850L) {
      isScrollingNow = false
    }
  }

  fun dispatch(event: ContinuumDockEvent) {
    when (event) {
      is ContinuumDockEvent.ArbitrationChanged -> {
        isImeBlocked = event.imeVisible
        isOverlayBlocking = event.overlayBlocking
        if (isImeBlocked || isOverlayBlocking) {
          peekDragOffsetPx = 0f
          if (
            dockState == ContinuumDockState.Gesture_Quick_Switch_Peek ||
              dockState == ContinuumDockState.Contextual_Action_Tray
          ) {
            dockState = ContinuumDockState.Scroll_Condensed_Dock
          }
        }
      }
      ContinuumDockEvent.ForceExpand -> {
        accumulatedScrollPx = 0f
        peekDragOffsetPx = 0f
        scrollFraction = 0f
        dockState = ContinuumDockState.Rested_Expanded
      }
      ContinuumDockEvent.ForceCondense -> {
        accumulatedScrollPx = 0f
        peekDragOffsetPx = 0f
        scrollFraction = 1f
        dockState = ContinuumDockState.Scroll_Condensed_Dock
      }
      ContinuumDockEvent.TabSelected -> {
        peekDragOffsetPx = 0f
        if (
          dockState == ContinuumDockState.Gesture_Quick_Switch_Peek ||
            dockState == ContinuumDockState.Contextual_Action_Tray
        ) {
          dockState = ContinuumDockState.Scroll_Condensed_Dock
        }
      }
      ContinuumDockEvent.TapCondensedAnchor -> {
        peekDragOffsetPx = 0f
        accumulatedScrollPx = 0f
        scrollFraction = 0f
        dockState = ContinuumDockState.Rested_Expanded
      }
      ContinuumDockEvent.AnchorDragStart -> {
        if (!isImeBlocked && !isOverlayBlocking) {
          peekDragOffsetPx = 0f
          scrollFraction = 1f
          dockState = ContinuumDockState.Gesture_Quick_Switch_Peek
        }
      }
      is ContinuumDockEvent.AnchorDragUpdate -> {
        if (dockState == ContinuumDockState.Gesture_Quick_Switch_Peek) {
          peekDragOffsetPx += event.deltaX
        }
      }
      ContinuumDockEvent.AnchorDragEnd,
      ContinuumDockEvent.AnchorDragCancel -> {
        peekDragOffsetPx = 0f
        if (dockState == ContinuumDockState.Gesture_Quick_Switch_Peek) {
          dockState = ContinuumDockState.Scroll_Condensed_Dock
        }
      }
      ContinuumDockEvent.SatelliteLongPress -> {
        if (!isImeBlocked && !isOverlayBlocking) {
          peekDragOffsetPx = 0f
          dockState =
            if (dockState == ContinuumDockState.Contextual_Action_Tray) {
              if (scrollFraction > 0.5f) ContinuumDockState.Scroll_Condensed_Dock
              else ContinuumDockState.Rested_Expanded
            } else {
              ContinuumDockState.Contextual_Action_Tray
            }
        }
      }
      ContinuumDockEvent.DismissTray -> {
        if (dockState == ContinuumDockState.Contextual_Action_Tray) {
          dockState =
            if (scrollFraction > 0.5f) ContinuumDockState.Scroll_Condensed_Dock
            else ContinuumDockState.Rested_Expanded
        }
      }
      is ContinuumDockEvent.ScrollConsumed -> handleScrollConsumed(event.consumedY)
      is ContinuumDockEvent.FlingVelocity -> handleFlingVelocity(event.velocityY)
    }
  }

  private fun handleScrollConsumed(consumedY: Float) {
    if (inlineBehavior == FloatingTabBarInlineBehavior.Never) return
    if (isImeBlocked || isOverlayBlocking) return
    if (dockState == ContinuumDockState.Gesture_Quick_Switch_Peek) return

    // Short-list overflow guard: ignore unconsumed scroll events when list cannot scroll.
    if (abs(consumedY) < 0.5f) return

    lastConsumedScrollTimestampMs = System.currentTimeMillis()
    lastScrollImpulseTimestampMs = lastConsumedScrollTimestampMs
    isScrollingNow = true
    velocityImpulse = (velocityImpulse * 0.55f + (abs(consumedY) / 48f).coerceIn(0f, 0.7f)).coerceIn(0f, 1f)

    if ((accumulatedScrollPx > 0f && consumedY < 0f) || (accumulatedScrollPx < 0f && consumedY > 0f)) {
      accumulatedScrollPx = 0f
    }
    accumulatedScrollPx += consumedY

    val inlineSign =
      when (inlineBehavior) {
        FloatingTabBarInlineBehavior.OnScrollDown -> -1f
        FloatingTabBarInlineBehavior.OnScrollUp -> 1f
        FloatingTabBarInlineBehavior.Never -> return
      }

    val signedScroll = accumulatedScrollPx * inlineSign
    if (dockState == ContinuumDockState.Contextual_Action_Tray && abs(consumedY) > 6f) {
      dockState =
        if (scrollFraction > 0.5f) ContinuumDockState.Scroll_Condensed_Dock
        else ContinuumDockState.Rested_Expanded
    }

    if (dockState == ContinuumDockState.Rested_Expanded) {
      val progress = (signedScroll / downThresholdPx).coerceIn(0f, 1f)
      scrollFraction = progress
      if (signedScroll >= downThresholdPx) {
        accumulatedScrollPx = 0f
        scrollFraction = 1f
        dockState = ContinuumDockState.Scroll_Condensed_Dock
      }
    } else if (dockState == ContinuumDockState.Scroll_Condensed_Dock) {
      val reverseProgress = ((-signedScroll) / upThresholdPx).coerceIn(0f, 1f)
      scrollFraction = 1f - reverseProgress
      if (-signedScroll >= upThresholdPx) {
        accumulatedScrollPx = 0f
        scrollFraction = 0f
        dockState = ContinuumDockState.Rested_Expanded
      }
    }
  }

  private fun handleFlingVelocity(velocityY: Float) {
    if (inlineBehavior == FloatingTabBarInlineBehavior.Never) return
    if (isImeBlocked || isOverlayBlocking) return
    if (dockState == ContinuumDockState.Gesture_Quick_Switch_Peek) return

    // Guard against flings on non-scrollable short lists.
    val recentlyScrolled = System.currentTimeMillis() - lastConsumedScrollTimestampMs < 240L
    if (!recentlyScrolled) return

    val inlineSign =
      when (inlineBehavior) {
        FloatingTabBarInlineBehavior.OnScrollDown -> -1f
        FloatingTabBarInlineBehavior.OnScrollUp -> 1f
        FloatingTabBarInlineBehavior.Never -> return
      }

    val signedVelocity = velocityY * inlineSign
    lastScrollImpulseTimestampMs = System.currentTimeMillis()
    isScrollingNow = true
    velocityImpulse = (abs(velocityY) / 2600f).coerceIn(0.25f, 1f)

    if (signedVelocity >= velocityFlickThresholdPxPerSec && dockState == ContinuumDockState.Rested_Expanded) {
      accumulatedScrollPx = 0f
      scrollFraction = 1f
      dockState = ContinuumDockState.Scroll_Condensed_Dock
    } else if (signedVelocity <= -velocityFlickThresholdPxPerSec && dockState == ContinuumDockState.Scroll_Condensed_Dock) {
      accumulatedScrollPx = 0f
      scrollFraction = 0f
      dockState = ContinuumDockState.Rested_Expanded
    }
  }

  override fun onPostScroll(
    consumed: Offset,
    available: Offset,
    source: NestedScrollSource,
  ): Offset {
    if (source == NestedScrollSource.UserInput) {
      dispatch(ContinuumDockEvent.ScrollConsumed(consumed.y, available.y))
    }
    return Offset.Zero
  }

  override suspend fun onPreFling(available: Velocity): Velocity {
    dispatch(ContinuumDockEvent.FlingVelocity(available.y))
    return Velocity.Zero
  }
}

@Composable
fun rememberFloatingTabBarScrollConnection(
  initialIsInline: Boolean = false,
  scrollThreshold: Dp = 44.dp,
  inlineBehavior: FloatingTabBarInlineBehavior = FloatingTabBarInlineBehavior.OnScrollDown,
): FloatingTabBarScrollConnection {
  val connection =
    with(LocalDensity.current) {
      val downThresholdPx = scrollThreshold.toPx()
      val upThresholdPx = (scrollThreshold * 0.64f).toPx()
      remember(downThresholdPx, upThresholdPx, inlineBehavior, initialIsInline) {
        FloatingTabBarScrollConnection(
          initialIsInline = initialIsInline,
          downThresholdPx = downThresholdPx,
          upThresholdPx = upThresholdPx,
          inlineBehavior = inlineBehavior,
        )
      }
    }

  LaunchedEffect(connection.velocityImpulse, connection.isScrollingNow) {
    while (connection.velocityImpulse > 0f || connection.isScrollingNow) {
      delay(48L)
      connection.onDecayTick()
    }
  }

  return connection
}

interface FloatingTabBarScope {
  fun tab(
    key: Any,
    title: @Composable () -> Unit,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    indication: (@Composable () -> Indication)? = { LocalIndication.current },
  )

  fun standaloneTab(
    key: Any,
    icon: @Composable () -> Unit,
    condensedIcon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    indication: (@Composable () -> Indication)? = { LocalIndication.current },
  )

  fun satelliteAction(
    key: Any,
    label: String,
    icon: @Composable () -> Unit,
    isActive: Boolean = false,
    onClick: () -> Unit,
  )
}

/** Overload with fixed [isInline] state. */
@Composable
fun FloatingTabBar(
  isInline: Boolean,
  selectedTabKey: Any?,
  modifier: Modifier = Modifier,
  tabBarContentModifier: Modifier = Modifier,
  inlineAccessory:
    (@Composable
    SharedTransitionScope.(Modifier, AnimatedVisibilityScope) -> Unit)? =
    null,
  expandedAccessory:
    (@Composable
    SharedTransitionScope.(Modifier, AnimatedVisibilityScope) -> Unit)? =
    null,
  colors: FloatingTabBarColors = FloatingTabBarDefaults.colors(),
  shapes: FloatingTabBarShapes = FloatingTabBarDefaults.shapes(),
  sizes: FloatingTabBarSizes = FloatingTabBarDefaults.sizes(),
  elevations: FloatingTabBarElevations = FloatingTabBarDefaults.elevations(),
  contentKey: Any? = null,
  onNavBarBoundsChanged: (Rect) -> Unit = {},
  content: FloatingTabBarScope.() -> Unit,
) {
  val scrollConnection =
    rememberFloatingTabBarScrollConnection(
      initialIsInline = isInline,
      inlineBehavior = FloatingTabBarInlineBehavior.Never,
    )

  LaunchedEffect(isInline) {
    if (isInline) scrollConnection.inline() else scrollConnection.expand()
  }

  FloatingTabBar(
    selectedTabKey = selectedTabKey,
    scrollConnection = scrollConnection,
    modifier = modifier,
    tabBarContentModifier = tabBarContentModifier,
    inlineAccessory = inlineAccessory,
    expandedAccessory = expandedAccessory,
    colors = colors,
    shapes = shapes,
    sizes = sizes,
    elevations = elevations,
    contentKey = contentKey,
    onNavBarBoundsChanged = onNavBarBoundsChanged,
    content = content,
  )
}

/**
 * Sonance Continuum Dock host: orchestrates [Rested_Expanded], [Scroll_Condensed_Dock],
 * [Gesture_Quick_Switch_Peek], and [Contextual_Action_Tray].
 */
@Composable
fun FloatingTabBar(
  selectedTabKey: Any?,
  scrollConnection: FloatingTabBarScrollConnection,
  modifier: Modifier = Modifier,
  tabBarContentModifier: Modifier = Modifier,
  inlineAccessory:
    (@Composable
    SharedTransitionScope.(Modifier, AnimatedVisibilityScope) -> Unit)? =
    null,
  expandedAccessory:
    (@Composable
    SharedTransitionScope.(Modifier, AnimatedVisibilityScope) -> Unit)? =
    null,
  colors: FloatingTabBarColors = FloatingTabBarDefaults.colors(),
  shapes: FloatingTabBarShapes = FloatingTabBarDefaults.shapes(),
  sizes: FloatingTabBarSizes = FloatingTabBarDefaults.sizes(),
  elevations: FloatingTabBarElevations = FloatingTabBarDefaults.elevations(),
  contentKey: Any? = null,
  onNavBarBoundsChanged: (Rect) -> Unit = {},
  content: FloatingTabBarScope.() -> Unit,
) {
  val scope = remember(contentKey) { FloatingTabBarScopeImpl().apply(content) }
  val isAccessoryShared = inlineAccessory != null && expandedAccessory != null
  val reducedMotion = rememberStageReducedMotion()
  val haptics = LocalHapticFeedback.current
  val density = LocalDensity.current
  val layoutDirection = LocalLayoutDirection.current

  val isPeeking = scrollConnection.dockState == ContinuumDockState.Gesture_Quick_Switch_Peek
  val isTrayOpen = scrollConnection.dockState == ContinuumDockState.Contextual_Action_Tray

  if (isTrayOpen) {
    BackHandler { scrollConnection.dispatch(ContinuumDockEvent.DismissTray) }
  }

  // Dynamic velocity-reactive elevation & squircle<->pill corner morphing.
  val targetDynamicElevation =
    lerp(
      elevations.expandedElevation,
      elevations.inlineElevation + (6.dp * scrollConnection.velocityImpulse),
      scrollConnection.scrollFraction.coerceIn(0f, 1f),
    )
  val dynamicElevation by
    animateDpAsState(
      targetValue = targetDynamicElevation,
      animationSpec = SonanceStageTokens.motion.dockCornerMorphSpec(reducedMotion),
      label = "continuumElevation",
    )

  val dynamicCornerDp by
    animateDpAsState(
      targetValue =
        lerp(
          28.dp,
          18.dp,
          (scrollConnection.scrollFraction * 0.7f + scrollConnection.velocityImpulse * 0.3f)
            .coerceIn(0f, 1f),
        ),
      animationSpec = SonanceStageTokens.motion.dockCornerMorphSpec(reducedMotion),
      label = "continuumCornerMorph",
    )
  val dynamicDockShape = RoundedCornerShape(dynamicCornerDp)
  val targetAccessoryTopCorner =
    when {
      scrollConnection.isInline && scrollConnection.isScrollingNow -> 15.dp
      scrollConnection.isInline -> 25.dp
      else -> 24.dp
    }
  val targetAccessoryBottomCorner =
    when {
      scrollConnection.isInline -> 28.dp
      else -> 24.dp
    }
  val accessoryTopCornerDp by
    animateDpAsState(
      targetValue = targetAccessoryTopCorner,
      animationSpec = spring(dampingRatio = if (reducedMotion) 1f else 0.64f, stiffness = 420f),
      label = "continuumAccessoryTopCornerMorph",
    )
  val accessoryBottomCornerDp by
    animateDpAsState(
      targetValue = targetAccessoryBottomCorner,
      animationSpec = SonanceStageTokens.motion.dockCornerMorphSpec(reducedMotion),
      label = "continuumAccessoryBottomCornerMorph",
    )
  val dynamicAccessoryShape =
    RoundedCornerShape(
      topStart = accessoryTopCornerDp,
      topEnd = accessoryTopCornerDp,
      bottomStart = accessoryBottomCornerDp,
      bottomEnd = accessoryBottomCornerDp,
    )

  val detentStepPx = with(density) { 48.dp.toPx() }
  val navTabs = scope.tabs
  val currentTabIndex =
    navTabs.indexOfFirst { it.key == selectedTabKey }.coerceAtLeast(0)
  val peekStepDelta =
    if (navTabs.isEmpty()) 0
    else (scrollConnection.peekDragOffsetPx / detentStepPx).roundToInt()
  val peekTargetIndex =
    if (navTabs.isEmpty()) 0
    else (currentTabIndex + peekStepDelta).coerceIn(0, navTabs.lastIndex)

  LaunchedEffect(isPeeking, peekTargetIndex) {
    if (isPeeking && navTabs.isNotEmpty()) {
      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
  }

  Box(modifier = modifier, contentAlignment = Alignment.BottomCenter) {
    if (isTrayOpen) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(280.dp)
            .zIndex(10f)
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = { scrollConnection.dispatch(ContinuumDockEvent.DismissTray) },
            )
      )
    }

    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Phase 3 overlay: Magnetic Detent Tab Peek Strip (Gesture_Quick_Switch_Peek)
      AnimatedVisibility(
        visible = isPeeking && navTabs.isNotEmpty(),
        enter =
          if (reducedMotion) fadeIn(tween(100))
          else slideInVertically(SonanceStageTokens.motion.springSnappy(false)) { it / 3 } +
            scaleIn(initialScale = 0.92f, animationSpec = SonanceStageTokens.motion.springSnappy(false)) +
            fadeIn(tween(140)),
        exit =
          if (reducedMotion) fadeOut(tween(80))
          else slideOutVertically(tween(130)) { it / 3 } +
            scaleOut(targetScale = 0.94f, animationSpec = tween(130)) +
            fadeOut(tween(110)),
        modifier = Modifier.zIndex(20f),
      ) {
        MagneticDetentPeekStrip(
          tabs = navTabs,
          highlightedIndex = peekTargetIndex,
          colors = colors,
          tabBarContentModifier = tabBarContentModifier,
          reducedMotion = reducedMotion,
        )
      }

      // Phase 4 overlay: Contextual Satellite Micro-Tray (Contextual_Action_Tray)
      AnimatedVisibility(
        visible = isTrayOpen && scope.satelliteActions.isNotEmpty(),
        enter =
          if (reducedMotion) fadeIn(tween(100))
          else slideInVertically(SonanceStageTokens.motion.springExpressive(false)) { it / 3 } +
            scaleIn(initialScale = 0.88f, animationSpec = SonanceStageTokens.motion.springExpressive(false)) +
            fadeIn(tween(160)),
        exit =
          if (reducedMotion) fadeOut(tween(80))
          else slideOutVertically(tween(140)) { it / 4 } +
            scaleOut(targetScale = 0.92f, animationSpec = tween(140)) +
            fadeOut(tween(120)),
        modifier = Modifier.fillMaxWidth().zIndex(25f),
      ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomEnd) {
          SatelliteContextualMicroTray(
            actions = scope.satelliteActions,
            colors = colors,
            reducedMotion = reducedMotion,
            onActionExecute = { action ->
              haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
              scrollConnection.dispatch(ContinuumDockEvent.DismissTray)
              action.onClick()
            },
          )
        }
      }

      SharedTransitionLayout {
        AnimatedContent(
          targetState = scrollConnection.isInline,
          transitionSpec = {
            if (reducedMotion) {
              fadeIn(tween(100)) togetherWith fadeOut(tween(90))
            } else {
              fadeIn(tween(180)) togetherWith fadeOut(tween(140))
            }
          },
          contentAlignment = Alignment.BottomCenter,
          label = "ContinuumDockMorph",
        ) { isInline ->
          if (isInline) {
            InlineBar(
              scope = scope,
              selectedTabKey = selectedTabKey,
              accessory = inlineAccessory,
              isAccessoryShared = isAccessoryShared,
              isPeeking = isPeeking,
              isTrayOpen = isTrayOpen,
              isScrollingNow = scrollConnection.isScrollingNow,
              velocityImpulse = scrollConnection.velocityImpulse,
              scrollFraction = scrollConnection.scrollFraction,
              onInlineTabClick = {
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                scrollConnection.dispatch(ContinuumDockEvent.TapCondensedAnchor)
              },
              onAnchorDragStart = {
                scrollConnection.dispatch(ContinuumDockEvent.AnchorDragStart)
              },
              onAnchorDragDelta = { dragX ->
                val adjusted =
                  if (layoutDirection == LayoutDirection.Rtl) -dragX else dragX
                scrollConnection.dispatch(ContinuumDockEvent.AnchorDragUpdate(adjusted))
              },
              onAnchorDragEnd = {
                val targetTab = navTabs.getOrNull(peekTargetIndex)
                if (targetTab != null && peekTargetIndex != currentTabIndex) {
                  haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                  targetTab.onClick()
                }
                scrollConnection.dispatch(ContinuumDockEvent.AnchorDragEnd)
              },
              onAnchorDragCancel = {
                scrollConnection.dispatch(ContinuumDockEvent.AnchorDragCancel)
              },
              onSatelliteLongPress = {
                if (scope.satelliteActions.isNotEmpty()) {
                  haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                  scrollConnection.dispatch(ContinuumDockEvent.SatelliteLongPress)
                } else {
                  scope.standaloneTab?.onLongClick?.invoke()
                }
              },
              colors = colors,
              shapes = shapes.copy(tabBarShape = dynamicDockShape, accessoryShape = dynamicAccessoryShape),
              sizes = sizes,
              elevation = dynamicElevation,
              tabBarContentModifier = tabBarContentModifier,
              animatedVisibilityScope = this@AnimatedContent,
              reducedMotion = reducedMotion,
              onNavBarBoundsChanged = onNavBarBoundsChanged,
            )
          } else {
            ExpandedBar(
              scope = scope,
              selectedTabKey = selectedTabKey,
              accessory = expandedAccessory,
              isAccessoryShared = isAccessoryShared,
              isTrayOpen = isTrayOpen,
              onSatelliteLongPress = {
                if (scope.satelliteActions.isNotEmpty()) {
                  haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                  scrollConnection.dispatch(ContinuumDockEvent.SatelliteLongPress)
                } else {
                  scope.standaloneTab?.onLongClick?.invoke()
                }
              },
              colors = colors,
              shapes = shapes.copy(tabBarShape = dynamicDockShape, accessoryShape = dynamicAccessoryShape),
              sizes = sizes,
              elevation = dynamicElevation,
              tabBarContentModifier = tabBarContentModifier,
              animatedVisibilityScope = this@AnimatedContent,
              reducedMotion = reducedMotion,
              onNavBarBoundsChanged = onNavBarBoundsChanged,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MagneticDetentPeekStrip(
  tabs: List<FloatingTabBarTab>,
  highlightedIndex: Int,
  colors: FloatingTabBarColors,
  tabBarContentModifier: Modifier,
  reducedMotion: Boolean,
) {
  val stageColors = SonanceStageTokens.colors
  val stripShape = RoundedCornerShape(22.dp)
  val itemWidths = remember { mutableStateMapOf<Int, Dp>() }
  val itemPositions = remember { mutableStateMapOf<Int, Dp>() }
  val density = LocalDensity.current

  val pillWidth by
    animateDpAsState(
      targetValue = itemWidths[highlightedIndex] ?: 0.dp,
      animationSpec = SonanceStageTokens.motion.dockSatelliteDetachSpec(reducedMotion),
      label = "peekPillWidth",
    )
  val pillOffset by
    animateDpAsState(
      targetValue = itemPositions[highlightedIndex] ?: 0.dp,
      animationSpec = SonanceStageTokens.motion.dockSatelliteDetachSpec(reducedMotion),
      label = "peekPillOffset",
    )

  Box(
    modifier =
      Modifier.shadow(14.dp, stripShape)
        .background(
          color =
            if (colors.backgroundColor == Color.Transparent) stageColors.dock
            else colors.backgroundColor,
          shape = stripShape,
        )
        .clip(stripShape)
        .then(tabBarContentModifier)
        .border(1.dp, stageColors.borderStrong.copy(alpha = 0.72f), stripShape)
        .padding(horizontal = 6.dp, vertical = 5.dp)
  ) {
    Box(modifier = Modifier.height(IntrinsicSize.Min)) {
      if (pillWidth > 0.dp) {
        Box(
          modifier =
            Modifier.offset(x = pillOffset)
              .width(pillWidth)
              .fillMaxHeight()
              .clip(RoundedCornerShape(16.dp))
              .background(stageColors.accent.copy(alpha = 0.18f))
              .border(1.dp, stageColors.accent.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
        )
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        tabs.forEachIndexed { index, tab ->
          val isHighlighted = index == highlightedIndex
          val itemScale by
            animateFloatAsState(
              targetValue = if (isHighlighted) 1.06f else 0.96f,
              animationSpec = SonanceStageTokens.motion.dockPressFeedbackSpec(reducedMotion),
              label = "peekItemScale",
            )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier =
              Modifier.onGloballyPositioned { coords ->
                  itemWidths[index] = with(density) { coords.size.width.toDp() }
                  itemPositions[index] = with(density) { coords.positionInParent().x.toDp() }
                }
                .graphicsLayer {
                  scaleX = itemScale
                  scaleY = itemScale
                }
                .padding(horizontal = 12.dp, vertical = 8.dp),
          ) {
            tab.icon()
            if (isHighlighted) {
              tab.title()
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SatelliteContextualMicroTray(
  actions: List<ContinuumSatelliteAction>,
  colors: FloatingTabBarColors,
  reducedMotion: Boolean,
  onActionExecute: (ContinuumSatelliteAction) -> Unit,
) {
  val stageColors = SonanceStageTokens.colors
  val trayShape = RoundedCornerShape(20.dp)
  val hostBg =
    if (colors.backgroundColor == Color.Transparent) stageColors.elevated.copy(alpha = 0.96f)
    else colors.backgroundColor

  Surface(
    shape = trayShape,
    color = hostBg,
    border = BorderStroke(1.dp, stageColors.borderStrong),
    shadowElevation = 14.dp,
    modifier = Modifier.widthIn(min = 188.dp, max = 236.dp),
  ) {
    Column(
      modifier = Modifier.padding(6.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      actions.forEachIndexed { index, action ->
        var appeared by remember { mutableStateOf(reducedMotion) }
        LaunchedEffect(Unit) {
          if (!reducedMotion) {
            delay(index * 32L)
            appeared = true
          }
        }
        val itemAlpha by
          animateFloatAsState(
            targetValue = if (appeared) 1f else 0f,
            animationSpec = tween(if (reducedMotion) 0 else 150),
            label = "trayItemAlpha",
          )
        val itemScale by
          animateFloatAsState(
            targetValue = if (appeared) 1f else 0.62f,
            animationSpec =
              if (reducedMotion) snap()
              else spring(dampingRatio = 0.56f, stiffness = 480f),
            label = "trayItemPopScale",
          )
        val itemOffsetY by
          animateDpAsState(
            targetValue = if (appeared) 0.dp else 18.dp,
            animationSpec =
              if (reducedMotion) snap()
              else spring(dampingRatio = 0.58f, stiffness = 460f),
            label = "trayItemOffset",
          )

        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val pressScale by
          animateFloatAsState(
            targetValue = if (pressed && !reducedMotion) 0.93f else 1f,
            animationSpec = SonanceStageTokens.motion.dockPressFeedbackSpec(reducedMotion),
            label = "trayActionPress",
          )

        Surface(
          shape = CircleShape,
          color =
            if (action.isActive) stageColors.accent.copy(alpha = 0.16f)
            else Color.Transparent,
          border =
            if (action.isActive) BorderStroke(1.dp, stageColors.accent.copy(alpha = 0.45f))
            else null,
          onClick = { onActionExecute(action) },
          interactionSource = interaction,
          modifier =
            Modifier.fillMaxWidth()
              .sizeIn(minHeight = 46.dp)
              .graphicsLayer {
                alpha = itemAlpha
                translationY = with(density) { itemOffsetY.toPx() }
                scaleX = pressScale * itemScale
                scaleY = pressScale * itemScale
              },
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          ) {
            Box(modifier = Modifier.size(20.dp), contentAlignment = Alignment.Center) {
              action.icon()
            }
            Text(
              text = action.label,
              style = SonanceStageTokens.type.labelStrong,
              color = if (action.isActive) stageColors.accent else stageColors.inkPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SharedTransitionScope.InlineBar(
  scope: FloatingTabBarScopeImpl,
  selectedTabKey: Any?,
  accessory: (@Composable SharedTransitionScope.(Modifier, AnimatedVisibilityScope) -> Unit)?,
  isAccessoryShared: Boolean,
  isPeeking: Boolean,
  isTrayOpen: Boolean,
  isScrollingNow: Boolean,
  velocityImpulse: Float,
  scrollFraction: Float,
  onInlineTabClick: () -> Unit,
  onAnchorDragStart: () -> Unit,
  onAnchorDragDelta: (Float) -> Unit,
  onAnchorDragEnd: () -> Unit,
  onAnchorDragCancel: () -> Unit,
  onSatelliteLongPress: () -> Unit,
  colors: FloatingTabBarColors,
  shapes: FloatingTabBarShapes,
  sizes: FloatingTabBarSizes,
  elevation: Dp,
  tabBarContentModifier: Modifier,
  animatedVisibilityScope: AnimatedVisibilityScope,
  reducedMotion: Boolean,
  onNavBarBoundsChanged: (Rect) -> Unit,
) {
  val inlineTab = scope.getInlineTab(selectedTabKey)
  val standaloneTab = scope.standaloneTab

  if (accessory == null) {
    UnifiedCompactNoSongPill(
      scope = scope,
      selectedTabKey = selectedTabKey,
      inlineTab = inlineTab,
      standaloneTab = standaloneTab,
      isTrayOpen = isTrayOpen,
      isScrollingNow = isScrollingNow,
      onSatelliteLongPress = onSatelliteLongPress,
      colors = colors,
      shapes = shapes,
      sizes = sizes,
      elevation = elevation,
      tabBarContentModifier = tabBarContentModifier,
      animatedVisibilityScope = animatedVisibilityScope,
      reducedMotion = reducedMotion,
      onNavBarBoundsChanged = onNavBarBoundsChanged,
    )
    return
  }

  val dynamicSpacing by
    animateDpAsState(
      targetValue = if (isScrollingNow && !reducedMotion) 4.dp else sizes.componentSpacing,
      animationSpec = SonanceStageTokens.motion.springSnappy(reducedMotion),
      label = "inlineComponentSpacing",
    )
  val standaloneSize by
    animateDpAsState(
      targetValue = if (isScrollingNow && !isTrayOpen && !reducedMotion) 44.dp else 54.dp,
      animationSpec =
        if (reducedMotion) snap()
        else spring(dampingRatio = 0.60f, stiffness = 460f),
      label = "inlineStandaloneSize",
    )
  val dockSquashX by
    animateFloatAsState(
      targetValue =
        if (reducedMotion || !isScrollingNow) 1f else 1f + 0.025f * velocityImpulse.coerceIn(0f, 1f),
      animationSpec =
        if (reducedMotion) snap()
        else spring(dampingRatio = 0.56f, stiffness = 460f),
      label = "inlineDockSquashX",
    )
  val dockSquashY by
    animateFloatAsState(
      targetValue =
        if (reducedMotion || !isScrollingNow) 1f else 1f - 0.045f * velocityImpulse.coerceIn(0f, 1f),
      animationSpec =
        if (reducedMotion) snap()
        else spring(dampingRatio = 0.56f, stiffness = 460f),
      label = "inlineDockSquashY",
    )

  Row(
    horizontalArrangement = Arrangement.spacedBy(dynamicSpacing),
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth().height(56.dp),
  ) {
    if (inlineTab != null) {
      InlineTab(
        inlineTab = inlineTab,
        isPeeking = isPeeking,
        onInlineTabClick = onInlineTabClick,
        onAnchorDragStart = onAnchorDragStart,
        onAnchorDragDelta = onAnchorDragDelta,
        onAnchorDragEnd = onAnchorDragEnd,
        onAnchorDragCancel = onAnchorDragCancel,
        shapes = shapes,
        sizes = sizes,
        colors = colors,
        elevation = elevation,
        animatedVisibilityScope = animatedVisibilityScope,
        tabBarContentModifier = tabBarContentModifier,
        reducedMotion = reducedMotion,
        modifier = Modifier.size(56.dp),
      )
    }

    AccessorySlot(
      accessory = accessory,
      isAccessoryShared = isAccessoryShared,
      colors = colors,
      shapes = shapes,
      elevation = elevation,
      fillAccessoryContainer = true,
      animatedVisibilityScope = animatedVisibilityScope,
      reducedMotion = reducedMotion,
      modifier =
        Modifier.weight(1f).fillMaxHeight().graphicsLayer {
          scaleX = dockSquashX
          scaleY = dockSquashY
        },
    )

    if (standaloneTab != null) {
      StandaloneTabSlot(
        standaloneTab = standaloneTab,
        isInline = true,
        isTrayOpen = isTrayOpen,
        onLongPressOverride = onSatelliteLongPress,
        shapes = shapes,
        colors = colors,
        elevation = elevation + 2.dp,
        animatedVisibilityScope = animatedVisibilityScope,
        tabBarContentModifier = tabBarContentModifier,
        reducedMotion = reducedMotion,
        modifier = Modifier.size(standaloneSize),
      )
    }
  }
}

@Composable
private fun SharedTransitionScope.UnifiedCompactNoSongPill(
  scope: FloatingTabBarScopeImpl,
  selectedTabKey: Any?,
  inlineTab: FloatingTabBarTab?,
  standaloneTab: FloatingTabBarTab?,
  isTrayOpen: Boolean,
  isScrollingNow: Boolean,
  onSatelliteLongPress: () -> Unit,
  colors: FloatingTabBarColors,
  shapes: FloatingTabBarShapes,
  sizes: FloatingTabBarSizes,
  elevation: Dp,
  tabBarContentModifier: Modifier,
  animatedVisibilityScope: AnimatedVisibilityScope,
  reducedMotion: Boolean,
  onNavBarBoundsChanged: (Rect) -> Unit,
) {
  val stageColors = SonanceStageTokens.colors
  val pillHeight by
    animateDpAsState(
      targetValue = if (isScrollingNow && !reducedMotion) 46.dp else 50.dp,
      animationSpec =
        if (reducedMotion) snap()
        else spring(dampingRatio = 0.62f, stiffness = 440f),
      label = "noSongPillHeight",
    )
  val boundsTransform =
    remember(reducedMotion) {
      BoundsTransform { _, _ -> SonanceStageTokens.motion.dockContainerBoundsSpec(reducedMotion) }
    }
  val pillShape = CircleShape

  val tabWidths = remember { mutableStateMapOf<Int, Dp>() }
  val tabOffsets = remember { mutableStateMapOf<Int, Dp>() }
  val density = LocalDensity.current
  val selectedIndex = scope.tabs.indexOfFirst { it.key == selectedTabKey }.coerceAtLeast(0)
  var prevIndex by remember { mutableIntStateOf(selectedIndex) }
  var movingForward by remember { mutableStateOf(true) }
  if (selectedIndex != prevIndex) {
    movingForward = selectedIndex > prevIndex
    prevIndex = selectedIndex
  }
  val targetStart = tabOffsets[selectedIndex] ?: 0.dp
  val targetWidth = tabWidths[selectedIndex] ?: 0.dp
  val targetEnd = targetStart + targetWidth

  val startSpring =
    if (reducedMotion) snap<Dp>()
    else spring<Dp>(dampingRatio = 0.70f, stiffness = if (movingForward) 270f else 620f)
  val endSpring =
    if (reducedMotion) snap<Dp>()
    else spring<Dp>(dampingRatio = 0.70f, stiffness = if (movingForward) 620f else 270f)
  val animStart by animateDpAsState(targetStart, animationSpec = startSpring, label = "noSongStart")
  val animEnd by animateDpAsState(targetEnd, animationSpec = endSpring, label = "noSongEnd")
  val pillIndicatorLeft = kotlin.math.min(animStart.value, animEnd.value).dp
  val pillIndicatorWidth = kotlin.math.abs((animEnd - animStart).value).dp

  Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.height(pillHeight)
          .onGloballyPositioned { coords -> onNavBarBoundsChanged(coords.boundsInRoot()) }
          .sharedElement(
            sharedContentState = rememberSharedContentState("tabGroup"),
            animatedVisibilityScope = animatedVisibilityScope,
            boundsTransform = boundsTransform,
            zIndexInOverlay = 1f,
          )
          .shadow(shape = pillShape, elevation = elevation)
          .background(color = colors.backgroundColor, shape = pillShape)
          .clip(pillShape)
          .then(tabBarContentModifier)
          .border(1.dp, stageColors.borderStrong.copy(alpha = 0.45f), pillShape)
          .padding(horizontal = 6.dp, vertical = 4.dp)
          .animateContentSize(
            if (reducedMotion) snap() else spring(dampingRatio = 0.68f, stiffness = 440f)
          ),
    ) {
      Box(contentAlignment = Alignment.CenterStart) {
        if (targetWidth > 0.dp && pillIndicatorWidth > 0.dp) {
          Box(
            Modifier.offset(x = pillIndicatorLeft)
              .width(pillIndicatorWidth)
              .fillMaxHeight()
              .clip(CircleShape)
              .background(stageColors.accent.copy(alpha = 0.18f))
              .border(1.dp, stageColors.accent.copy(alpha = 0.36f), CircleShape)
          )
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(2.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          scope.tabs.forEachIndexed { index, tab ->
            val isSelected = tab.key == selectedTabKey
            val interactionSource = remember { MutableInteractionSource() }
            val isPressed by interactionSource.collectIsPressedAsState()
            val pressScale by
              animateFloatAsState(
                targetValue = if (isPressed && !reducedMotion) 0.90f else 1f,
                animationSpec = SonanceStageTokens.motion.dockPressFeedbackSpec(reducedMotion),
                label = "noSongTabPress",
              )
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
              modifier =
                Modifier.onGloballyPositioned { coords ->
                    tabWidths[index] = with(density) { coords.size.width.toDp() }
                    tabOffsets[index] = with(density) { coords.positionInParent().x.toDp() }
                  }
                  .fillMaxHeight()
                  .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                  }
                  .clip(CircleShape)
                  .combinedClickable(
                    onClick = tab.onClick,
                    onLongClick = tab.onLongClick,
                    indication = tab.indication?.invoke(),
                    interactionSource = interactionSource,
                  )
                  .padding(horizontal = 11.dp),
            ) {
              Box(
                modifier =
                  if (tab.key == inlineTab?.key) {
                    Modifier.sharedElement(
                      sharedContentState = rememberSharedContentState("tab#${tab.key}-icon"),
                      animatedVisibilityScope = animatedVisibilityScope,
                      boundsTransform = boundsTransform,
                      zIndexInOverlay = 1f,
                    )
                  } else {
                    Modifier
                  }
              ) {
                tab.icon()
              }
              AnimatedVisibility(
                visible = isSelected && !isScrollingNow,
                enter =
                  if (reducedMotion) fadeIn(tween(80))
                  else expandHorizontally(spring(dampingRatio = 0.65f, stiffness = 460f)) +
                    fadeIn(tween(150)),
                exit =
                  if (reducedMotion) fadeOut(tween(70))
                  else shrinkHorizontally(tween(130)) + fadeOut(tween(100)),
              ) {
                Box(Modifier.padding(start = 5.dp).widthIn(max = 78.dp)) { tab.title() }
              }
            }
          }
        }
      }

      if (standaloneTab != null) {
        Box(
          Modifier.padding(horizontal = 5.dp)
            .width(1.dp)
            .height(20.dp)
            .background(stageColors.borderStrong.copy(alpha = 0.36f))
        )
        val searchInteraction = remember { MutableInteractionSource() }
        val isSearchPressed by searchInteraction.collectIsPressedAsState()
        val searchScale by
          animateFloatAsState(
            targetValue =
              when {
                reducedMotion -> 1f
                isTrayOpen -> 1.10f
                isSearchPressed -> 0.88f
                else -> 1f
              },
            animationSpec = SonanceStageTokens.motion.dockPressFeedbackSpec(reducedMotion),
            label = "noSongSearchScale",
          )
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(pillHeight - 8.dp)
              .graphicsLayer {
                scaleX = searchScale
                scaleY = searchScale
              }
              .sharedElement(
                sharedContentState = rememberSharedContentState("standaloneTab"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = boundsTransform,
                zIndexInOverlay = 1f,
              )
              .clip(CircleShape)
              .background(
                if (isTrayOpen) stageColors.accent.copy(alpha = 0.22f)
                else stageColors.sleeve.copy(alpha = 0.65f)
              )
              .combinedClickable(
                onClick = standaloneTab.onClick,
                onLongClick = onSatelliteLongPress,
                indication = standaloneTab.indication?.invoke(),
                interactionSource = searchInteraction,
              ),
        ) {
          if (standaloneTab.condensedIcon != null) {
            standaloneTab.condensedIcon.invoke()
          } else {
            standaloneTab.icon()
          }
        }
      }
    }
  }
}

@Composable
private fun SharedTransitionScope.ExpandedBar(
  scope: FloatingTabBarScopeImpl,
  selectedTabKey: Any?,
  accessory: (@Composable SharedTransitionScope.(Modifier, AnimatedVisibilityScope) -> Unit)?,
  isAccessoryShared: Boolean,
  isTrayOpen: Boolean,
  onSatelliteLongPress: () -> Unit,
  colors: FloatingTabBarColors,
  shapes: FloatingTabBarShapes,
  sizes: FloatingTabBarSizes,
  elevation: Dp,
  tabBarContentModifier: Modifier,
  animatedVisibilityScope: AnimatedVisibilityScope,
  reducedMotion: Boolean,
  onNavBarBoundsChanged: (Rect) -> Unit,
) {
  val standaloneTab = scope.standaloneTab

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(sizes.componentSpacing),
    modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
  ) {
    if (accessory != null) {
      AccessorySlot(
        accessory = accessory,
        isAccessoryShared = isAccessoryShared,
        colors = colors,
        shapes = shapes,
        elevation = elevation,
        fillAccessoryContainer = false,
        animatedVisibilityScope = animatedVisibilityScope,
        reducedMotion = reducedMotion,
        modifier = Modifier.fillMaxWidth().height(56.dp),
      )
    }

    Row(
      horizontalArrangement =
        Arrangement.spacedBy(sizes.componentSpacing, Alignment.CenterHorizontally),
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth().height(56.dp),
    ) {
      if (scope.tabs.isNotEmpty()) {
        ExpandedTabs(
          scope = scope,
          selectedTabKey = selectedTabKey,
          shapes = shapes,
          sizes = sizes,
          colors = colors,
          elevation = elevation,
          animatedVisibilityScope = animatedVisibilityScope,
          tabBarContentModifier = tabBarContentModifier,
          reducedMotion = reducedMotion,
          modifier =
            Modifier.weight(1f, fill = false).fillMaxHeight().onGloballyPositioned { coords ->
              onNavBarBoundsChanged(coords.boundsInRoot())
            },
        )
      }

      if (standaloneTab != null) {
        StandaloneTabSlot(
          standaloneTab = standaloneTab,
          isInline = false,
          isTrayOpen = isTrayOpen,
          onLongPressOverride = onSatelliteLongPress,
          shapes = shapes,
          colors = colors,
          elevation = elevation,
          animatedVisibilityScope = animatedVisibilityScope,
          tabBarContentModifier = tabBarContentModifier,
          reducedMotion = reducedMotion,
          modifier = Modifier.size(56.dp),
        )
      }
    }
  }
}

@Composable
private fun SharedTransitionScope.InlineTab(
  inlineTab: FloatingTabBarTab,
  isPeeking: Boolean,
  onInlineTabClick: () -> Unit,
  onAnchorDragStart: () -> Unit,
  onAnchorDragDelta: (Float) -> Unit,
  onAnchorDragEnd: () -> Unit,
  onAnchorDragCancel: () -> Unit,
  shapes: FloatingTabBarShapes,
  sizes: FloatingTabBarSizes,
  colors: FloatingTabBarColors,
  elevation: Dp,
  animatedVisibilityScope: AnimatedVisibilityScope,
  modifier: Modifier,
  tabBarContentModifier: Modifier,
  reducedMotion: Boolean,
) {
  val stageColors = SonanceStageTokens.colors
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val pressScale by
    animateFloatAsState(
      targetValue =
        when {
          reducedMotion -> 1f
          isPeeking -> 1.07f
          isPressed -> 0.93f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.dockPressFeedbackSpec(reducedMotion),
      label = "inlineAnchorScale",
    )
  val borderColor by
    animateColorAsState(
      targetValue = if (isPeeking) stageColors.accent else stageColors.borderStrong.copy(alpha = 0.5f),
      animationSpec = tween(if (reducedMotion) 0 else 150),
      label = "inlineAnchorBorder",
    )
  val boundsTransform =
    remember(reducedMotion) {
      BoundsTransform { _, _ -> SonanceStageTokens.motion.dockSharedElementSpec(reducedMotion) }
    }
  val glassConfig = LocalGlassEffectConfig.current
  val useGlassForSlot =
    colors.backgroundColor == Color.Transparent &&
      glassConfig.isEnabledFor(GlassComponent.NAV_BAR) &&
      isGlassSupported()
  val inlineModifier =
    if (useGlassForSlot) {
      Modifier.liquidGlass(
        config = glassConfig,
        shape = (shapes.tabBarShape as? CornerBasedShape) ?: CircleShape,
      )
    } else {
      tabBarContentModifier
    }

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .graphicsLayer {
          scaleX = pressScale
          scaleY = pressScale
        }
        .sharedElement(
          sharedContentState = rememberSharedContentState("tabGroup"),
          animatedVisibilityScope = animatedVisibilityScope,
          boundsTransform = boundsTransform,
          zIndexInOverlay = 1f,
        )
        .shadow(shape = shapes.tabBarShape, elevation = elevation)
        .background(color = colors.backgroundColor, shape = shapes.tabBarShape)
        .clip(shapes.tabBarShape)
        .then(inlineModifier)
        .border(if (isPeeking) 1.5.dp else 1.dp, borderColor, shapes.tabBarShape)
        .pointerInput(inlineTab.key) {
          detectHorizontalDragGestures(
            onDragStart = { onAnchorDragStart() },
            onHorizontalDrag = { change, dragAmount ->
              change.consume()
              onAnchorDragDelta(dragAmount)
            },
            onDragEnd = { onAnchorDragEnd() },
            onDragCancel = { onAnchorDragCancel() },
          )
        }
        .combinedClickable(
          onClick = onInlineTabClick,
          onLongClick = inlineTab.onLongClick,
          indication = inlineTab.indication?.invoke(),
          interactionSource = interactionSource,
        )
        .padding(sizes.tabInlineContentPadding),
  ) {
    Tab(
      icon = {
        Box(
          Modifier.sharedElement(
            sharedContentState = rememberSharedContentState("tab#${inlineTab.key}-icon"),
            animatedVisibilityScope = animatedVisibilityScope,
            boundsTransform = boundsTransform,
            zIndexInOverlay = 1f,
          )
        ) {
          inlineTab.icon()
        }
      },
      title = inlineTab.title,
      isInline = true,
      reducedMotion = reducedMotion,
    )
  }
}

@Composable
private fun SharedTransitionScope.StandaloneTabSlot(
  standaloneTab: FloatingTabBarTab,
  isInline: Boolean,
  isTrayOpen: Boolean,
  onLongPressOverride: () -> Unit,
  shapes: FloatingTabBarShapes,
  colors: FloatingTabBarColors,
  elevation: Dp,
  animatedVisibilityScope: AnimatedVisibilityScope,
  tabBarContentModifier: Modifier,
  reducedMotion: Boolean,
  modifier: Modifier,
) {
  val stageColors = SonanceStageTokens.colors
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by
    animateFloatAsState(
      targetValue =
        when {
          reducedMotion -> 1f
          isTrayOpen -> 1.08f
          isPressed -> 0.92f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.dockPressFeedbackSpec(reducedMotion),
      label = "satelliteScale",
    )
  val boundsTransform =
    remember(reducedMotion) {
      BoundsTransform { _, _ -> SonanceStageTokens.motion.dockSharedElementSpec(reducedMotion) }
    }
  val satelliteShape = if (isInline || isTrayOpen) CircleShape else shapes.standaloneTabShape
  val glassConfig = LocalGlassEffectConfig.current
  val useGlassForSlot =
    colors.backgroundColor == Color.Transparent &&
      glassConfig.isEnabledFor(GlassComponent.NAV_BAR) &&
      isGlassSupported()
  val satelliteModifier =
    if (useGlassForSlot) {
      Modifier.liquidGlass(
        config = glassConfig,
        shape = (satelliteShape as? CornerBasedShape) ?: CircleShape,
      )
    } else {
      tabBarContentModifier
    }

  Tab(
    icon = {
      AnimatedContent(
        targetState = isInline && standaloneTab.condensedIcon != null,
        transitionSpec = {
          if (reducedMotion) EnterTransition.None togetherWith ExitTransition.None
          else (scaleIn(initialScale = 0.78f, animationSpec = tween(180)) + fadeIn(tween(160))) togetherWith
            (scaleOut(targetScale = 0.78f, animationSpec = tween(140)) + fadeOut(tween(120)))
        },
        label = "satelliteIconMorph",
      ) { useCondensed ->
        if (useCondensed && standaloneTab.condensedIcon != null) {
          standaloneTab.condensedIcon.invoke()
        } else {
          standaloneTab.icon()
        }
      }
    },
    title = standaloneTab.title,
    isInline = isInline,
    isStandalone = true,
    reducedMotion = reducedMotion,
    modifier =
      modifier
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .sharedElement(
          sharedContentState = rememberSharedContentState("standaloneTab"),
          animatedVisibilityScope = animatedVisibilityScope,
          boundsTransform = boundsTransform,
          zIndexInOverlay = 1f,
        )
        .shadow(shape = satelliteShape, elevation = elevation)
        .background(color = colors.backgroundColor, shape = satelliteShape)
        .clip(satelliteShape)
        .then(satelliteModifier)
        .border(
          width = if (isTrayOpen) 1.5.dp else 1.dp,
          color = if (isTrayOpen) stageColors.accent else stageColors.borderStrong.copy(alpha = 0.45f),
          shape = satelliteShape,
        )
        .combinedClickable(
          onClick = standaloneTab.onClick,
          onLongClick = onLongPressOverride,
          indication = standaloneTab.indication?.invoke(),
          interactionSource = interactionSource,
        ),
  )
}

@Composable
private fun SharedTransitionScope.AccessorySlot(
  accessory: @Composable SharedTransitionScope.(Modifier, AnimatedVisibilityScope) -> Unit,
  isAccessoryShared: Boolean,
  colors: FloatingTabBarColors,
  shapes: FloatingTabBarShapes,
  elevation: Dp,
  fillAccessoryContainer: Boolean,
  animatedVisibilityScope: AnimatedVisibilityScope,
  reducedMotion: Boolean,
  modifier: Modifier,
) {
  val boundsTransform =
    remember(reducedMotion) {
      BoundsTransform { _, _ -> SonanceStageTokens.motion.dockContainerBoundsSpec(reducedMotion) }
    }
  Box(
    modifier =
      modifier.then(
        if (isAccessoryShared) {
          Modifier.sharedElement(
            sharedContentState = rememberSharedContentState("accessory"),
            animatedVisibilityScope = animatedVisibilityScope,
            boundsTransform = boundsTransform,
          )
        } else {
          Modifier.animateEnterExitAccessory(
            sharedTransitionScope = this,
            animatedVisibilityScope = animatedVisibilityScope,
          )
        }
      )
  ) {
    val contentMod =
      (if (fillAccessoryContainer) Modifier.fillMaxSize() else Modifier)
        .shadow(shape = shapes.accessoryShape, elevation = elevation)
        .background(color = colors.accessoryBackgroundColor, shapes.accessoryShape)
        .clip(shapes.accessoryShape)
    accessory(contentMod, animatedVisibilityScope)
  }
}

@Composable
private fun SharedTransitionScope.ExpandedTabs(
  scope: FloatingTabBarScopeImpl,
  selectedTabKey: Any?,
  shapes: FloatingTabBarShapes,
  sizes: FloatingTabBarSizes,
  colors: FloatingTabBarColors,
  elevation: Dp,
  animatedVisibilityScope: AnimatedVisibilityScope,
  modifier: Modifier,
  tabBarContentModifier: Modifier,
  reducedMotion: Boolean,
) {
  val stageColors = SonanceStageTokens.colors
  val inlineTab = scope.getInlineTab(selectedTabKey)
  val tabWidths = remember { mutableStateMapOf<Int, Dp>() }
  val tabOffsets = remember { mutableStateMapOf<Int, Dp>() }
  val density = LocalDensity.current

  val selectedIndex = scope.tabs.indexOfFirst { it.key == selectedTabKey }.coerceAtLeast(0)
  var prevSelectedIndex by remember { mutableIntStateOf(selectedIndex) }
  var movingForward by remember { mutableStateOf(true) }
  if (selectedIndex != prevSelectedIndex) {
    movingForward = selectedIndex > prevSelectedIndex
    prevSelectedIndex = selectedIndex
  }
  val targetWidth = tabWidths[selectedIndex] ?: 0.dp
  val targetOffset = tabOffsets[selectedIndex] ?: 0.dp
  val targetEnd = targetOffset + targetWidth

  val startSpring =
    if (reducedMotion) snap<Dp>()
    else spring<Dp>(stiffness = if (movingForward) 270f else 620f, dampingRatio = 0.70f)
  val endSpring =
    if (reducedMotion) snap<Dp>()
    else spring<Dp>(stiffness = if (movingForward) 620f else 270f, dampingRatio = 0.70f)
  val animatedStart by
    animateDpAsState(targetOffset, label = "indicatorStart", animationSpec = startSpring)
  val animatedEnd by
    animateDpAsState(targetEnd, label = "indicatorEnd", animationSpec = endSpring)
  val animatedOffset = kotlin.math.min(animatedStart.value, animatedEnd.value).dp
  val animatedWidth = kotlin.math.abs((animatedEnd - animatedStart).value).dp
  val boundsTransform =
    remember(reducedMotion) {
      BoundsTransform { _, _ -> SonanceStageTokens.motion.dockContainerBoundsSpec(reducedMotion) }
    }

  Box(
    contentAlignment = Alignment.CenterStart,
    modifier =
      modifier
        .sharedElement(
          sharedContentState = rememberSharedContentState("tabGroup"),
          animatedVisibilityScope = animatedVisibilityScope,
          boundsTransform = boundsTransform,
          zIndexInOverlay = 1f,
        )
        .shadow(shape = shapes.tabBarShape, elevation = elevation)
        .background(color = colors.backgroundColor, shape = shapes.tabBarShape)
        .clip(shapes.tabBarShape)
        .then(tabBarContentModifier)
        .border(1.dp, stageColors.borderStrong.copy(alpha = 0.45f), shapes.tabBarShape)
        .padding(sizes.tabBarContentPadding)
        .animateContentSize(SonanceStageTokens.motion.springSnappy(reducedMotion)),
  ) {
    if (targetWidth > 0.dp && animatedWidth > 0.dp) {
      Box(
        Modifier.offset(x = animatedOffset)
          .width(animatedWidth)
          .height(50.dp)
          .clip(shapes.tabShape)
          .background(stageColors.accent.copy(alpha = 0.16f))
          .border(1.dp, stageColors.accent.copy(alpha = 0.35f), shapes.tabShape)
      )
    }

    Row(
      horizontalArrangement = Arrangement.spacedBy(sizes.tabSpacing),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      scope.tabs.forEachIndexed { index, tab ->
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val pressScale by
          animateFloatAsState(
            targetValue = if (isPressed && !reducedMotion) 0.94f else 1f,
            animationSpec = SonanceStageTokens.motion.dockPressFeedbackSpec(reducedMotion),
            label = "expandedTabPressScale",
          )

        Tab(
          isSelected = tab.key == selectedTabKey,
          icon = {
            Box(
              modifier =
                if (tab.key == inlineTab?.key) {
                  Modifier.sharedElement(
                    sharedContentState = rememberSharedContentState("tab#${tab.key}-icon"),
                    animatedVisibilityScope = animatedVisibilityScope,
                    boundsTransform = boundsTransform,
                    zIndexInOverlay = 1f,
                  )
                } else {
                  Modifier.animateEnterExitTab(
                    sharedTransitionScope = this@ExpandedTabs,
                    animatedVisibilityScope = animatedVisibilityScope,
                    reducedMotion = reducedMotion,
                  )
                }
            ) {
              tab.icon()
            }
          },
          title = {
            Box(
              Modifier.animateEnterExitTab(
                sharedTransitionScope = this@ExpandedTabs,
                animatedVisibilityScope = animatedVisibilityScope,
                reducedMotion = reducedMotion,
              )
            ) {
              tab.title()
            }
          },
          isInline = false,
          reducedMotion = reducedMotion,
          modifier =
            Modifier.onGloballyPositioned { coords ->
                tabWidths[index] = with(density) { coords.size.width.toDp() }
                tabOffsets[index] = with(density) { coords.positionInParent().x.toDp() }
              }
              .sizeIn(minWidth = 42.dp, minHeight = 48.dp)
              .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
              }
              .skipToLookaheadSize()
              .clip(shapes.tabShape)
              .combinedClickable(
                onClick = tab.onClick,
                onLongClick = tab.onLongClick,
                indication = tab.indication?.invoke(),
                interactionSource = interactionSource,
              )
              .padding(sizes.tabExpandedContentPadding),
        )
      }
    }
  }
}

@Composable
private fun Tab(
  icon: @Composable () -> Unit,
  title: @Composable () -> Unit,
  isInline: Boolean,
  modifier: Modifier = Modifier,
  isStandalone: Boolean = false,
  isSelected: Boolean = false,
  reducedMotion: Boolean = false,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
    modifier = modifier,
  ) {
    icon()
    if (!isStandalone && !isInline) {
      AnimatedVisibility(
        visible = isSelected,
        enter =
          if (reducedMotion) fadeIn(tween(80))
          else expandHorizontally(expandFrom = Alignment.Start) + fadeIn(tween(160)),
        exit =
          if (reducedMotion) fadeOut(tween(70))
          else shrinkHorizontally(shrinkTowards = Alignment.Start) + fadeOut(tween(130)),
      ) {
        Box(Modifier.padding(start = 5.dp).widthIn(max = 86.dp)) { title() }
      }
    }
  }
}

@Composable
private fun Modifier.animateEnterExitAccessory(
  sharedTransitionScope: SharedTransitionScope,
  animatedVisibilityScope: AnimatedVisibilityScope,
): Modifier =
  with(sharedTransitionScope) {
    with(animatedVisibilityScope) {
      val animatedAlpha by transition.animateFloat { targetState ->
        if (targetState == EnterExitState.Visible) 1f else 0f
      }
      renderInSharedTransitionScopeOverlay()
        .graphicsLayer(
          compositingStrategy = CompositingStrategy.ModulateAlpha,
          alpha = animatedAlpha,
        )
    }
  }

@Composable
private fun Modifier.animateEnterExitTab(
  sharedTransitionScope: SharedTransitionScope,
  animatedVisibilityScope: AnimatedVisibilityScope,
  reducedMotion: Boolean,
): Modifier =
  with(sharedTransitionScope) {
    with(animatedVisibilityScope) {
      val enterStartFraction = 0.45f
      val enterEndFraction = 0.85f
      val durationMs = if (reducedMotion) 90 else 160

      val animatedAlpha by
        transition.animateFloat(
          transitionSpec = {
            keyframes {
              durationMillis = durationMs
              if (targetState == EnterExitState.Visible && !reducedMotion) {
                0f atFraction enterStartFraction using FastOutSlowInEasing
                1f atFraction enterEndFraction
              }
            }
          },
          label = "tabFade",
        ) { targetState ->
          if (targetState == EnterExitState.Visible) 1f else 0f
        }

      if (reducedMotion || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        graphicsLayer { alpha = animatedAlpha }
      } else {
        val blurRadius = with(LocalDensity.current) { 18.dp.toPx() }
        val animatedBlur by
          transition.animateFloat(
            transitionSpec = {
              keyframes {
                durationMillis = durationMs
                if (targetState == EnterExitState.Visible) {
                  blurRadius atFraction enterStartFraction using FastOutSlowInEasing
                  0f atFraction enterEndFraction
                }
              }
            },
            label = "tabBlur",
          ) { targetState ->
            if (targetState == EnterExitState.Visible) 0f else blurRadius
          }

        graphicsLayer {
          alpha = animatedAlpha
          if (animatedBlur > 0.5f) {
            renderEffect = BlurEffect(radiusX = animatedBlur, radiusY = animatedBlur)
          }
        }
      }
    }
  }

private class FloatingTabBarScopeImpl : FloatingTabBarScope {
  val tabs = mutableStateListOf<FloatingTabBarTab>()
  val satelliteActions = mutableStateListOf<ContinuumSatelliteAction>()
  var standaloneTab: FloatingTabBarTab? by mutableStateOf(null)
    private set

  private var inlineTab: FloatingTabBarTab? = null

  fun getInlineTab(selectedTabKey: Any?): FloatingTabBarTab? {
    if (selectedTabKey != standaloneTab?.key) {
      val selectedTab = tabs.find { it.key == selectedTabKey }
      if (selectedTab != null) {
        inlineTab = selectedTab
        return selectedTab
      }
    }
    return inlineTab ?: tabs.firstOrNull()
  }

  override fun tab(
    key: Any,
    title: @Composable () -> Unit,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    indication: (@Composable () -> Indication)?,
  ) {
    tabs.add(FloatingTabBarTab(key, title, icon, null, onClick, onLongClick, indication))
  }

  override fun standaloneTab(
    key: Any,
    icon: @Composable () -> Unit,
    condensedIcon: (@Composable () -> Unit)?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    indication: (@Composable () -> Indication)?,
  ) {
    standaloneTab =
      FloatingTabBarTab(key, {}, icon, condensedIcon, onClick, onLongClick, indication)
  }

  override fun satelliteAction(
    key: Any,
    label: String,
    icon: @Composable () -> Unit,
    isActive: Boolean,
    onClick: () -> Unit,
  ) {
    satelliteActions.add(ContinuumSatelliteAction(key, label, icon, isActive, onClick))
  }
}

private data class FloatingTabBarTab(
  val key: Any,
  val title: @Composable () -> Unit,
  val icon: @Composable () -> Unit,
  val condensedIcon: (@Composable () -> Unit)? = null,
  val onClick: () -> Unit,
  val onLongClick: (() -> Unit)? = null,
  val indication: (@Composable () -> Indication)?,
)

private data class ContinuumSatelliteAction(
  val key: Any,
  val label: String,
  val icon: @Composable () -> Unit,
  val isActive: Boolean,
  val onClick: () -> Unit,
)

@Immutable
data class FloatingTabBarColors(
  val backgroundColor: Color,
  val accessoryBackgroundColor: Color,
)

@Immutable
data class FloatingTabBarShapes(
  val tabBarShape: Shape,
  val tabShape: Shape,
  val standaloneTabShape: Shape,
  val accessoryShape: Shape,
)

@Immutable
data class FloatingTabBarElevations(
  val inlineElevation: Dp,
  val expandedElevation: Dp,
)

@Immutable
data class FloatingTabBarSizes(
  val tabBarContentPadding: PaddingValues,
  val tabInlineContentPadding: PaddingValues,
  val tabExpandedContentPadding: PaddingValues,
  val componentSpacing: Dp,
  val tabSpacing: Dp,
)

object FloatingTabBarDefaults {
  @Composable
  fun colors(
    backgroundColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    accessoryBackgroundColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
  ): FloatingTabBarColors = FloatingTabBarColors(backgroundColor, accessoryBackgroundColor)

  @Composable
  fun shapes(
    tabBarShape: Shape = RoundedCornerShape(28.dp),
    tabShape: Shape = RoundedCornerShape(22.dp),
    standaloneTabShape: Shape = CircleShape,
    accessoryShape: Shape = RoundedCornerShape(24.dp),
  ): FloatingTabBarShapes =
    FloatingTabBarShapes(tabBarShape, tabShape, standaloneTabShape, accessoryShape)

  @Composable
  fun sizes(
    tabBarContentPadding: PaddingValues = PaddingValues(vertical = 3.dp, horizontal = 4.dp),
    tabInlineContentPadding: PaddingValues = PaddingValues(10.dp),
    tabExpandedContentPadding: PaddingValues = PaddingValues(vertical = 4.dp, horizontal = 11.dp),
    componentSpacing: Dp = 8.dp,
    tabSpacing: Dp = 2.dp,
  ): FloatingTabBarSizes =
    FloatingTabBarSizes(
      tabBarContentPadding,
      tabInlineContentPadding,
      tabExpandedContentPadding,
      componentSpacing,
      tabSpacing,
    )

  @Composable
  fun elevations(
    inlineElevation: Dp = 8.dp,
    expandedElevation: Dp = 12.dp,
  ): FloatingTabBarElevations = FloatingTabBarElevations(inlineElevation, expandedElevation)
}
