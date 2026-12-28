package vex.sonance.app.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vex.sonance.app.ui.theme.LocalSonancePalette

private data class ScrollMetrics(
  val totalItems: Int,
  val effectiveHeaders: Int,
  val avgContentItemPx: Float,
  val spacingPx: Float,
  val totalContentPx: Float,
  val viewportPx: Float,
  val maxScrollPx: Float,
  val progress: Float,
)

private data class ThumbTrackGeometry(
  val trackPx: Float,
  val thumbPx: Float,
  val maxThumbY: Float,
)

private fun computeThumbTrackGeometry(
  rawTrackPx: Float,
  metrics: ScrollMetrics,
  minThumbPx: Float,
  maxThumbPx: Float,
): ThumbTrackGeometry {
  val trackPx = rawTrackPx.coerceAtLeast(1f)
  val ratio = (metrics.viewportPx / metrics.totalContentPx).coerceIn(0f, 1f)
  val thumbPx = (ratio * trackPx).coerceIn(minThumbPx, maxThumbPx.coerceAtLeast(minThumbPx))
  return ThumbTrackGeometry(
    trackPx = trackPx,
    thumbPx = thumbPx,
    maxThumbY = (trackPx - thumbPx).coerceAtLeast(0f),
  )
}

private fun itemHeightEstimate(
  index: Int,
  measuredHeights: Map<Int, Int>,
  fallbackPx: Float,
): Float = measuredHeights[index]?.takeIf { it > 0 }?.toFloat() ?: fallbackPx

private fun computeScrollMetrics(
  layoutInfo: LazyListLayoutInfo,
  firstVisibleItemIndex: Int,
  canScrollForward: Boolean,
  canScrollBackward: Boolean,
  headerItems: Int,
  measuredHeights: Map<Int, Int>,
  cachedContentItemPx: Float,
): ScrollMetrics {
  val totalItems = layoutInfo.totalItemsCount
  val visibleItems = layoutInfo.visibleItemsInfo
  val effectiveHeaders = headerItems.coerceIn(0, totalItems)
  val spacingPx = layoutInfo.mainAxisItemSpacing.toFloat().coerceAtLeast(0f)

  val usableViewportPx =
    (layoutInfo.viewportEndOffset -
        layoutInfo.viewportStartOffset -
        layoutInfo.beforeContentPadding -
        layoutInfo.afterContentPadding)
      .toFloat()
      .coerceAtLeast(1f)

  val visibleContentItems = visibleItems.filter { item ->
    item.index >= effectiveHeaders &&
      (totalItems <= effectiveHeaders + 1 || item.index < totalItems - 1) &&
      item.size > 0
  }
  val avgContentItemPx =
    when {
      visibleContentItems.isNotEmpty() ->
        visibleContentItems.sumOf { it.size }.toFloat() / visibleContentItems.size
      cachedContentItemPx > 0f -> cachedContentItemPx
      else -> visibleItems.lastOrNull { it.size > 0 }?.size?.toFloat() ?: 160f
    }.coerceAtLeast(1f)

  var totalItemsSpanPx = 0f
  for (i in 0 until totalItems) {
    totalItemsSpanPx += itemHeightEstimate(i, measuredHeights, avgContentItemPx)
    if (i < totalItems - 1) totalItemsSpanPx += spacingPx
  }
  val totalContentPx = totalItemsSpanPx.coerceAtLeast(usableViewportPx)

  val firstVisible =
    visibleItems.firstOrNull { it.index == firstVisibleItemIndex } ?: visibleItems.firstOrNull()

  val currentScrollPx =
    if (firstVisible == null || !canScrollBackward) {
      0f
    } else {
      var prefixPx = 0f
      val targetIdx = firstVisible.index.coerceIn(0, totalItems)
      for (i in 0 until targetIdx) {
        prefixPx += itemHeightEstimate(i, measuredHeights, avgContentItemPx) + spacingPx
      }
      (prefixPx - firstVisible.offset.toFloat()).coerceAtLeast(0f)
    }

  val lastVisible = visibleItems.lastOrNull()
  val estimatedMaxScrollPx = (totalContentPx - usableViewportPx).coerceAtLeast(1f)
  val maxScrollPx =
    if (totalItems > 0 && lastVisible != null && lastVisible.index == totalItems - 1) {
      val contentBottomEdge = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding
      val remainingBottomPx =
        ((lastVisible.offset + lastVisible.size) - contentBottomEdge).toFloat().coerceAtLeast(0f)
      (currentScrollPx + remainingBottomPx).coerceAtLeast(1f)
    } else {
      maxOf(estimatedMaxScrollPx, currentScrollPx)
    }

  val progress =
    when {
      !canScrollBackward -> 0f
      !canScrollForward -> 1f
      else -> (currentScrollPx / maxScrollPx).coerceIn(0f, 1f)
    }

  return ScrollMetrics(
    totalItems = totalItems,
    effectiveHeaders = effectiveHeaders,
    avgContentItemPx = avgContentItemPx,
    spacingPx = spacingPx,
    totalContentPx = totalContentPx,
    viewportPx = usableViewportPx,
    maxScrollPx = maxScrollPx,
    progress = progress,
  )
}

private fun resolveTargetIndexAndOffset(
  fraction: Float,
  metrics: ScrollMetrics,
  measuredHeights: Map<Int, Int>,
): Pair<Int, Int> {
  if (metrics.totalItems <= 0) return 0 to 0
  val targetPx = fraction.coerceIn(0f, 1f) * metrics.maxScrollPx

  var accumulated = 0f
  for (i in 0 until metrics.totalItems) {
    val itemH = itemHeightEstimate(i, measuredHeights, metrics.avgContentItemPx)
    val step = itemH + if (i < metrics.totalItems - 1) metrics.spacingPx else 0f
    if (accumulated + itemH > targetPx || i == metrics.totalItems - 1) {
      return i to (targetPx - accumulated).roundToInt().coerceAtLeast(0)
    }
    accumulated += step
  }
  return (metrics.totalItems - 1) to 0
}

private fun pointerYToFraction(pointerY: Float, geometry: ThumbTrackGeometry): Float {
  val usablePx = (geometry.trackPx - geometry.thumbPx).coerceAtLeast(1f)
  return ((pointerY - geometry.thumbPx / 2f) / usablePx).coerceIn(0f, 1f)
}

@Composable
fun DraggableScrollbar(
  scrollState: LazyListState,
  modifier: Modifier = Modifier,
  thumbColor: Color = LocalContentColor.current.copy(alpha = 0.72f),
  thumbColorActive: Color = LocalSonancePalette.current.accent,
  thumbHeight: Dp = 64.dp,
  thumbWidth: Dp = 4.5.dp,
  thumbCornerRadius: Dp = 4.dp,
  trackWidth: Dp = 28.dp,
  minItemCountForScroll: Int = 8,
  @Suppress("UNUSED_PARAMETER") minScrollRangeForDrag: Int = 5,
  headerItems: Int = 0,
) {
  val density = LocalDensity.current
  val haptics = LocalHapticFeedback.current
  val coroutineScope = rememberCoroutineScope()

  var isDragging by remember { mutableStateOf(false) }
  var isRecentlyActive by remember { mutableStateOf(false) }
  var dragFraction by remember { mutableFloatStateOf(0f) }
  var grabOffsetPx by remember { mutableFloatStateOf(0f) }
  var cachedContentItemPx by remember(scrollState) { mutableFloatStateOf(0f) }
  val measuredHeights = remember(scrollState) { mutableStateMapOf<Int, Int>() }
  val scrollRequests = remember(scrollState) { Channel<Float>(Channel.CONFLATED) }
  val settleOffsetPx = remember { Animatable(0f) }

  LaunchedEffect(scrollState, headerItems) {
    snapshotFlow { scrollState.layoutInfo }
      .collect { info ->
        val total = info.totalItemsCount
        val effectiveHeaders = headerItems.coerceIn(0, total)
        if (measuredHeights.size > total) {
          measuredHeights.keys.filter { it >= total }.forEach(measuredHeights::remove)
        }
        val visible = info.visibleItemsInfo
        visible.forEach { item ->
          if (item.size > 0) measuredHeights[item.index] = item.size
        }
        val contentVisible = visible.filter { item ->
          item.index >= effectiveHeaders &&
            (total <= effectiveHeaders + 1 || item.index < total - 1) &&
            item.size > 0
        }
        if (contentVisible.isNotEmpty()) {
          cachedContentItemPx = contentVisible.sumOf { it.size }.toFloat() / contentVisible.size
        }
      }
  }

  val isUserScrolling by remember(scrollState) { derivedStateOf { scrollState.isScrollInProgress } }

  LaunchedEffect(isUserScrolling, isDragging) {
    if (isUserScrolling || isDragging) {
      isRecentlyActive = true
    } else {
      delay(1100L)
      isRecentlyActive = false
    }
  }

  LaunchedEffect(scrollState, headerItems) {
    for (fraction in scrollRequests) {
      val metrics =
        computeScrollMetrics(
          layoutInfo = scrollState.layoutInfo,
          firstVisibleItemIndex = scrollState.firstVisibleItemIndex,
          canScrollForward = scrollState.canScrollForward,
          canScrollBackward = scrollState.canScrollBackward,
          headerItems = headerItems,
          measuredHeights = measuredHeights,
          cachedContentItemPx = cachedContentItemPx,
        )
      val (targetIndex, targetOffset) =
        resolveTargetIndexAndOffset(fraction, metrics, measuredHeights)
      try {
        scrollState.scrollToItem(index = targetIndex, scrollOffset = targetOffset)
      } catch (_: Exception) {}
    }
  }

  val scrollMetrics by
    remember(scrollState, headerItems) {
      derivedStateOf {
        computeScrollMetrics(
          layoutInfo = scrollState.layoutInfo,
          firstVisibleItemIndex = scrollState.firstVisibleItemIndex,
          canScrollForward = scrollState.canScrollForward,
          canScrollBackward = scrollState.canScrollBackward,
          headerItems = headerItems,
          measuredHeights = measuredHeights,
          cachedContentItemPx = cachedContentItemPx,
        )
      }
    }

  val isScrollable by
    remember(scrollState, headerItems, minItemCountForScroll) {
      derivedStateOf {
        val m = scrollMetrics
        val contentCount = (m.totalItems - m.effectiveHeaders).coerceAtLeast(0)
        val canScroll = scrollState.canScrollForward || scrollState.canScrollBackward
        m.totalItems > 0 &&
          canScroll &&
          (contentCount >= minItemCountForScroll || m.totalContentPx > m.viewportPx * 1.25f)
      }
    }

  if (!isScrollable) return

  val latestMetrics by rememberUpdatedState(scrollMetrics)
  val minThumbPx = with(density) { 44.dp.toPx() }
  val maxThumbPx = with(density) { thumbHeight.coerceAtLeast(56.dp).toPx() }
  val hitSlopPx = with(density) { 20.dp.toPx() }

  val activeWidth by
    animateDpAsState(
      targetValue = if (isDragging) (thumbWidth + 2.5.dp) else thumbWidth,
      animationSpec =
        spring(stiffness = Spring.StiffnessMedium, dampingRatio = Spring.DampingRatioNoBouncy),
      label = "scrollbarThumbWidth",
    )

  val activeAlpha by
    animateFloatAsState(
      targetValue =
        when {
          isDragging -> 1f
          isRecentlyActive -> 0.85f
          else -> 0.34f
        },
      animationSpec = tween(durationMillis = if (isDragging || isRecentlyActive) 150 else 450),
      label = "scrollbarAlpha",
    )

  fun animateThumbSettle(fromY: Float, toY: Float) {
    coroutineScope.launch {
      settleOffsetPx.snapTo(fromY - toY)
      settleOffsetPx.animateTo(
        targetValue = 0f,
        animationSpec =
          spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
      )
    }
  }

  BoxWithConstraints(
    modifier =
      modifier
        .width(trackWidth)
        .fillMaxHeight()
        .pointerInput(scrollState, headerItems) {
          detectTapGestures { offset ->
            val metrics = latestMetrics
            val geometry =
              computeThumbTrackGeometry(size.height.toFloat(), metrics, minThumbPx, maxThumbPx)
            val fromY = metrics.progress * geometry.maxThumbY
            val fraction = pointerYToFraction(offset.y, geometry)
            val toY = fraction * geometry.maxThumbY
            val (idx, scrollOffset) =
              resolveTargetIndexAndOffset(fraction, metrics, measuredHeights)
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            animateThumbSettle(fromY, toY)
            coroutineScope.launch {
              try {
                scrollState.animateScrollToItem(index = idx, scrollOffset = scrollOffset)
              } catch (_: Exception) {}
            }
          }
        }
        .pointerInput(scrollState, headerItems) {
          detectVerticalDragGestures(
            onDragStart = { offset ->
              val metrics = latestMetrics
              val geometry =
                computeThumbTrackGeometry(size.height.toFloat(), metrics, minThumbPx, maxThumbPx)
              val currentThumbY = metrics.progress * geometry.maxThumbY

              isDragging = true
              coroutineScope.launch { settleOffsetPx.snapTo(0f) }
              haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)

              if (
                offset.y in
                  (currentThumbY - hitSlopPx)..(currentThumbY + geometry.thumbPx + hitSlopPx)
              ) {
                grabOffsetPx = offset.y - (currentThumbY + geometry.thumbPx / 2f)
                dragFraction = metrics.progress
              } else {
                grabOffsetPx = 0f
                val fraction = pointerYToFraction(offset.y, geometry)
                dragFraction = fraction
                scrollRequests.trySend(fraction)
              }
            },
            onDragEnd = {
              val metrics = latestMetrics
              val geometry =
                computeThumbTrackGeometry(size.height.toFloat(), metrics, minThumbPx, maxThumbPx)
              val fromY = dragFraction * geometry.maxThumbY
              val toY = metrics.progress * geometry.maxThumbY
              isDragging = false
              grabOffsetPx = 0f
              animateThumbSettle(fromY, toY)
            },
            onDragCancel = {
              isDragging = false
              grabOffsetPx = 0f
            },
            onVerticalDrag = { change, _ ->
              change.consume()
              val geometry =
                computeThumbTrackGeometry(
                  size.height.toFloat(),
                  latestMetrics,
                  minThumbPx,
                  maxThumbPx,
                )
              val fraction = pointerYToFraction(change.position.y - grabOffsetPx, geometry)
              dragFraction = fraction
              scrollRequests.trySend(fraction)
            },
          )
        }
  ) {
    val geometry =
      computeThumbTrackGeometry(
        with(density) { maxHeight.toPx() },
        scrollMetrics,
        minThumbPx,
        maxThumbPx,
      )

    Canvas(modifier = Modifier.width(activeWidth).fillMaxHeight().align(Alignment.CenterEnd)) {
      val baseColor = if (isDragging) thumbColorActive else thumbColor
      val color = baseColor.copy(alpha = (baseColor.alpha * activeAlpha).coerceIn(0f, 1f))
      val cornerRadiusPx = thumbCornerRadius.toPx()
      val rawThumbY =
        if (isDragging) dragFraction * geometry.maxThumbY
        else scrollMetrics.progress * geometry.maxThumbY + settleOffsetPx.value

      drawRoundRect(
        color = color,
        topLeft = Offset(0f, rawThumbY.coerceIn(0f, geometry.maxThumbY)),
        size = Size(size.width, geometry.thumbPx),
        cornerRadius = CornerRadius(cornerRadiusPx),
      )
    }
  }
}
