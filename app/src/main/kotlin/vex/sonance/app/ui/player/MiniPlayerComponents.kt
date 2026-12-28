package vex.sonance.app.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import vex.sonance.app.playback.PlayerConnection

/**
 * Horizontal swipe-to-skip gesture shared between [FloatingMiniPlayer] and [BraunCollapsedDeckBar].
 */
internal fun Modifier.miniPlayerHorizontalSwipe(
  enabled: Boolean,
  layoutDirection: LayoutDirection,
  offsetXAnimatable: Animatable<Float, *>,
  animationSpec: AnimationSpec<Float>,
  swipeSensitivity: Float,
  autoSwipeThreshold: Int,
  coroutineScope: CoroutineScope,
  playerConnection: PlayerConnection,
): Modifier {
  if (!enabled) return this
  return pointerInput(Unit) {
    var dragStartTime = 0L
    var totalDragDistance = 0f

    detectHorizontalDragGestures(
      onDragStart = {
        dragStartTime = System.currentTimeMillis()
        totalDragDistance = 0f
      },
      onDragCancel = {
        coroutineScope.launch { offsetXAnimatable.animateTo(0f, animationSpec) }
      },
      onHorizontalDrag = { _, dragAmount ->
        val adjustedDrag = if (layoutDirection == LayoutDirection.Rtl) -dragAmount else dragAmount
        val canSkipPrevious = playerConnection.player.previousMediaItemIndex != -1
        val canSkipNext = playerConnection.canSkipNext.value
        val tryingRight = adjustedDrag > 0
        val tryingLeft = adjustedDrag < 0

        val allowLeft = tryingLeft && canSkipNext
        val allowRight = tryingRight && canSkipPrevious
        val canReturnToCenter =
          (tryingRight && !canSkipPrevious && offsetXAnimatable.value < 0) ||
            (tryingLeft && !canSkipNext && offsetXAnimatable.value > 0)

        if (allowLeft || allowRight || canReturnToCenter) {
          totalDragDistance += abs(adjustedDrag)
          coroutineScope.launch {
            offsetXAnimatable.snapTo(offsetXAnimatable.value + adjustedDrag)
          }
        }
      },
      onDragEnd = {
        val dragDuration = System.currentTimeMillis() - dragStartTime
        val velocity = if (dragDuration > 0) totalDragDistance / dragDuration else 0f
        val currentOffset = offsetXAnimatable.value
        val minDistanceThreshold = 50f
        val velocityThreshold = (swipeSensitivity * -8.25f) + 8.5f
        val canSkipPrevious = playerConnection.player.previousMediaItemIndex != -1
        val canSkipNext = playerConnection.canSkipNext.value

        val shouldChangeSong =
          (abs(currentOffset) > minDistanceThreshold && velocity > velocityThreshold) ||
            (abs(currentOffset) > autoSwipeThreshold)

        if (shouldChangeSong) {
          if (currentOffset > 0 && canSkipPrevious) {
            playerConnection.player.seekToPreviousMediaItem()
          } else if (currentOffset <= 0 && canSkipNext) {
            playerConnection.seekToNext()
          }
        }
        coroutineScope.launch { offsetXAnimatable.animateTo(0f, animationSpec) }
      },
    )
  }
}
