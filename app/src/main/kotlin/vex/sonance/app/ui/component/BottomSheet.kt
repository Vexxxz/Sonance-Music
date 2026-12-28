package vex.sonance.app.ui.component

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import vex.sonance.app.constants.NavigationBarAnimationSpec
import vex.sonance.app.ui.player.LocalPlayerMorphCoordinator

@Composable
fun BottomSheet(
  state: BottomSheetState,
  modifier: Modifier = Modifier,
  background: @Composable (BoxScope.() -> Unit) = {},
  onDismiss: (() -> Unit)? = null,
  collapsedContent: @Composable BoxScope.() -> Unit,
  isExpandable: Boolean = true,
  morphFromFloating: Boolean = false,
  content: @Composable BoxScope.() -> Unit,
) {
  val morphCoordinator = if (morphFromFloating) LocalPlayerMorphCoordinator.current else null
  val miniAnchorRect = morphCoordinator?.miniCardBoundsInRoot

  if (morphFromFloating && state.isCollapsed && state.collapsedBound <= 0.dp) {
    return
  }

  if (morphFromFloating) {
    Box(
      modifier =
        modifier
          .fillMaxSize()
          .graphicsLayer { alpha = (state.progress.coerceIn(0f, 1f) * 0.65f).coerceIn(0f, 0.65f) }
          .background(Color.Black)
    )
  } else {
    Box(
      modifier =
        modifier
          .graphicsLayer {
            alpha = (1.4f * (state.progress.coerceAtLeast(0.1f) - 0.1f).pow(0.5f)).coerceIn(0f, 1f)
          }
          .fillMaxSize(),
      content = background,
    )
  }

  val hasMorphBounds =
    morphFromFloating &&
      miniAnchorRect != null &&
      !state.isCollapsed &&
      state.value >= state.collapsedBound

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .graphicsLayer {
          if (hasMorphBounds) {
            translationY = 0f
          } else {
            val y = (state.expandedBound - state.value).toPx().coerceAtLeast(0f)
            translationY = y
          }
        }
        .pointerInput(state, isExpandable) {
          if (!isExpandable) return@pointerInput
          val velocityTracker = VelocityTracker()

          detectVerticalDragGestures(
            onVerticalDrag = { change, dragAmount ->
              velocityTracker.addPointerInputChange(change)
              state.dispatchRawDelta(dragAmount)
            },
            onDragCancel = {
              velocityTracker.resetTracking()
              state.snapTo(state.collapsedBound)
            },
            onDragEnd = {
              val velocity = -velocityTracker.calculateVelocity().y
              velocityTracker.resetTracking()
              state.performFling(velocity, onDismiss)
            },
          )
        }
        .graphicsLayer {
          val p = state.progress.coerceIn(0f, 1f)
          if (hasMorphBounds && miniAnchorRect != null) {
            val sideT = (p / 0.68f).coerceIn(0f, 1f)
            val sideEase = sideT * sideT * (3f - 2f * sideT)
            val topEase = 1f - (1f - p).pow(2.2f)
            val bottomT = (p / 0.85f).coerceIn(0f, 1f)
            val bottomEase = bottomT * bottomT * (3f - 2f * bottomT)
            val cornerT = ((p - 0.18f) / 0.82f).coerceIn(0f, 1f)
            val cornerEase = cornerT * cornerT * (3f - 2f * cornerT)
            val startCornerPx = morphCoordinator.miniCardCornerDp.dp.toPx()
            val domePeak = sin(p * PI).toFloat()
            val topCornerPx = lerp(startCornerPx, 0f, cornerEase) + domePeak * 34.dp.toPx()
            val bottomCornerPx = startCornerPx * (1f - sideEase)
            shape =
              object : Shape {
                override fun createOutline(
                  size: Size,
                  layoutDirection: LayoutDirection,
                  density: Density,
                ): Outline {
                  val curLeft = lerp(miniAnchorRect.left, 0f, sideEase)
                  val curTop = lerp(miniAnchorRect.top, 0f, topEase)
                  val curRight = lerp(miniAnchorRect.right, size.width, sideEase)
                  val curBottom = lerp(miniAnchorRect.bottom, size.height, bottomEase)
                  return Outline.Rounded(
                    RoundRect(
                      left = curLeft,
                      top = curTop,
                      right = curRight.coerceAtLeast(curLeft + 1f),
                      bottom = curBottom.coerceAtLeast(curTop + 1f),
                      topLeftCornerRadius = CornerRadius(topCornerPx, topCornerPx),
                      topRightCornerRadius = CornerRadius(topCornerPx, topCornerPx),
                      bottomLeftCornerRadius = CornerRadius(bottomCornerPx, bottomCornerPx),
                      bottomRightCornerRadius = CornerRadius(bottomCornerPx, bottomCornerPx),
                    )
                  )
                }
              }
          } else if (morphFromFloating) {
            val sideT = (p / 0.72f).coerceIn(0f, 1f)
            val sideEase = sideT * sideT * (3f - 2f * sideT)
            val cornerT = ((p - 0.35f) / 0.65f).coerceIn(0f, 1f)
            val cornerEase = cornerT * cornerT * (3f - 2f * cornerT)
            val domePeak = sin(p * PI).toFloat()
            val baseInsetPx = (if (state.collapsedBound <= 0.dp) 18.dp else 12.dp).toPx()
            val horizontalInsetPx = baseInsetPx * (1f - sideEase)
            val topCornerPx = 28.dp.toPx() * (1f - cornerEase) + domePeak * 22.dp.toPx()
            val bottomCornerPx =
              if (state.collapsedBound <= 0.dp) 28.dp.toPx() * (1f - cornerEase) else 0f
            shape =
              object : Shape {
                override fun createOutline(
                  size: Size,
                  layoutDirection: LayoutDirection,
                  density: Density,
                ): Outline =
                  Outline.Rounded(
                    RoundRect(
                      left = horizontalInsetPx,
                      top = 0f,
                      right = (size.width - horizontalInsetPx).coerceAtLeast(horizontalInsetPx + 1f),
                      bottom = size.height,
                      topLeftCornerRadius = CornerRadius(topCornerPx, topCornerPx),
                      topRightCornerRadius = CornerRadius(topCornerPx, topCornerPx),
                      bottomLeftCornerRadius = CornerRadius(bottomCornerPx, bottomCornerPx),
                      bottomRightCornerRadius = CornerRadius(bottomCornerPx, bottomCornerPx),
                    )
                  )
              }
          } else {
            val cornerFade = ((p - 0.55f) / 0.45f).coerceIn(0f, 1f)
            val cornerRadius = 24.dp.toPx() * (1f - cornerFade)
            shape = RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius)
          }
          clip = true
        }
  ) {
    if (morphFromFloating && !state.isCollapsed) {
      val hasDockBar = state.collapsedBound > 0.dp
      Box(
        modifier =
          Modifier.fillMaxSize().graphicsLayer {
            val p = state.progress.coerceIn(0f, 1f)
            alpha =
              if (hasDockBar) ((p - 0.02f) * 5f).coerceIn(0f, 1f)
              else (p * 10f).coerceIn(0f, 1f)
          },
        content = background,
      )
    }
    if (!state.isCollapsed && !state.isDismissed) {
      BackHandler(onBack = state::collapseSoft)
    }

    if (!state.isCollapsed) {
      BoxWithConstraints(
        modifier =
          Modifier.fillMaxSize().graphicsLayer {
            val p = state.progress.coerceIn(0f, 1f)
            val ease = p * p * (3f - 2f * p)
            if (hasMorphBounds && miniAnchorRect != null) {
              val curTop = lerp(miniAnchorRect.top, 0f, 1f - (1f - p).pow(2.2f))
              alpha = ((p - 0.44f) / 0.40f).coerceIn(0f, 1f)
              translationY = curTop
              val morphScale = lerp(0.88f, 1f, ease) + sin(p * PI).toFloat() * 0.018f
              scaleX = morphScale
              scaleY = morphScale
              transformOrigin = TransformOrigin(0.5f, 0f)
            } else {
              alpha = ((p - 0.14f) * 2.4f).coerceIn(0f, 1f)
              val morphScale = 0.94f + 0.06f * p
              scaleX = morphScale
              scaleY = morphScale
              transformOrigin = TransformOrigin(0.5f, 1f)
            }
          },
        content = content,
      )
    }

    if (!state.isExpanded && (onDismiss == null || !state.isDismissed) && state.collapsedBound > 0.dp) {
      Box(
        modifier =
          Modifier.graphicsLayer {
              val p = state.progress.coerceIn(0f, 1f)
              alpha = 1f - (p * 4f).coerceAtMost(1f)
              if (hasMorphBounds) {
                val ease = p * p * (3f - 2f * p)
                val collapsedTopPx = (state.expandedBound - state.collapsedBound).toPx().coerceAtLeast(0f)
                translationY = lerp(collapsedTopPx, 0f, ease)
              }
            }
            .fillMaxWidth()
            .height(state.collapsedBound),
        content = collapsedContent,
      )
    }
  }
}

@Stable
class BottomSheetState(
  draggableState: DraggableState,
  private val coroutineScope: CoroutineScope,
  private val animatable: Animatable<Dp, AnimationVector1D>,
  private val onAnchorChanged: (Int) -> Unit,
  val collapsedBound: Dp,
) : DraggableState by draggableState {
  val dismissedBound: Dp
    get() = animatable.lowerBound!!

  val expandedBound: Dp
    get() = animatable.upperBound!!

  val value by animatable.asState()

  val isDismissed by derivedStateOf { value == animatable.lowerBound!! }

  val isCollapsed by derivedStateOf { value == collapsedBound }

  val isExpanded by derivedStateOf { value == animatable.upperBound }

  val progress by derivedStateOf {
    1f - (animatable.upperBound!! - animatable.value) / (animatable.upperBound!! - collapsedBound)
  }

  fun collapse(animationSpec: AnimationSpec<Dp>) {
    onAnchorChanged(collapsedAnchor)
    coroutineScope.launch { animatable.animateTo(collapsedBound, animationSpec) }
  }

  fun expand(animationSpec: AnimationSpec<Dp>) {
    onAnchorChanged(expandedAnchor)
    coroutineScope.launch { animatable.animateTo(animatable.upperBound!!, animationSpec) }
  }

  private fun collapse() {
    collapse(SpringSpec())
  }

  private fun expand() {
    expand(SpringSpec())
  }

  fun collapseSoft() {
    collapse(spring(dampingRatio = 0.78f, stiffness = 360f))
  }

  fun expandSoft() {
    expand(spring(dampingRatio = 0.76f, stiffness = 340f))
  }

  fun dismiss() {
    onAnchorChanged(dismissedAnchor)
    coroutineScope.launch { animatable.animateTo(animatable.lowerBound!!) }
  }

  suspend fun dismissAndWait() {
    onAnchorChanged(dismissedAnchor)
    animatable.animateTo(animatable.lowerBound!!)
  }

  fun snapTo(value: Dp) {
    coroutineScope.launch { animatable.snapTo(value) }
  }

  fun performFling(velocity: Float, onDismiss: (() -> Unit)?) {
    if (velocity > 250) {
      expand()
    } else if (velocity < -250) {
      if (value < collapsedBound && onDismiss != null) {
        dismiss()
        onDismiss.invoke()
      } else {
        collapse()
      }
    } else {
      val l0 = dismissedBound
      val l1 = (collapsedBound - dismissedBound) / 2
      val l2 = (expandedBound - collapsedBound) / 2
      val l3 = expandedBound

      when (value) {
        in l0..l1 -> {
          if (onDismiss != null) {
            dismiss()
            onDismiss.invoke()
          } else {
            collapse()
          }
        }
        in l1..l2 -> collapse()
        in l2..l3 -> expand()
        else -> Unit
      }
    }
  }

  val preUpPostDownNestedScrollConnection
    get() =
      object : NestedScrollConnection {
        var isTopReached = false

        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
          if (isExpanded && available.y < 0) {
            isTopReached = false
          }

          return if (isTopReached && available.y < 0 && source == NestedScrollSource.UserInput) {
            dispatchRawDelta(available.y)
            available
          } else {
            Offset.Zero
          }
        }

        override fun onPostScroll(
          consumed: Offset,
          available: Offset,
          source: NestedScrollSource,
        ): Offset {
          if (!isTopReached) {
            isTopReached = consumed.y == 0f && available.y > 0
          }

          return if (isTopReached && source == NestedScrollSource.UserInput) {
            dispatchRawDelta(available.y)
            available
          } else {
            Offset.Zero
          }
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
          return if (isTopReached) {
            val velocity = -available.y
            performFling(velocity, null)

            available
          } else {
            Velocity.Zero
          }
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
          isTopReached = false
          return Velocity.Zero
        }
      }
}

const val expandedAnchor = 2
const val collapsedAnchor = 1
const val dismissedAnchor = 0

@Composable
fun rememberBottomSheetState(
  dismissedBound: Dp,
  expandedBound: Dp,
  collapsedBound: Dp = dismissedBound,
  initialAnchor: Int = dismissedAnchor,
): BottomSheetState {
  val density = LocalDensity.current
  val coroutineScope = rememberCoroutineScope()

  var previousAnchor by rememberSaveable { mutableIntStateOf(initialAnchor) }
  val animatable = remember { Animatable(0.dp, Dp.VectorConverter) }

  return remember(dismissedBound, expandedBound, collapsedBound, coroutineScope) {
    val initialValue =
      when (previousAnchor) {
        expandedAnchor -> expandedBound
        collapsedAnchor -> collapsedBound
        dismissedAnchor -> dismissedBound
        else -> error("Unknown BottomSheet anchor")
      }

    animatable.updateBounds(dismissedBound.coerceAtMost(expandedBound), expandedBound)
    coroutineScope.launch { animatable.animateTo(initialValue, NavigationBarAnimationSpec) }

    BottomSheetState(
      draggableState =
        DraggableState { delta ->
          coroutineScope.launch {
            animatable.snapTo(animatable.value - with(density) { delta.toDp() })
          }
        },
      onAnchorChanged = { previousAnchor = it },
      coroutineScope = coroutineScope,
      animatable = animatable,
      collapsedBound = collapsedBound,
    )
  }
}
