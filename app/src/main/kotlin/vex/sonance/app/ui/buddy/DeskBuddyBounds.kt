package vex.sonance.app.ui.buddy

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import vex.sonance.app.buddy.CatSurface
import vex.sonance.app.buddy.DeskBuddyRoamMode

/** Routes where the Desk Buddy overlay must stay hidden to keep fullscreen visuals uncluttered. */
val DESK_BUDDY_HIDDEN_ROUTES = setOf("wrapped", "ambient_mode", "podcast_video")

private const val DEFAULT_HORIZONTAL_MARGIN_PX = 24f
private const val SHEET_EXPANDED_THRESHOLD = 0.85f
private const val SHEET_DRAG_HIDE_THRESHOLD = 0.02f

/** Resolved screen placement for the Desk Buddy pixel cat. */
sealed interface DeskBuddyPlacement {
  data object Hidden : DeskBuddyPlacement

  data class RoamArea(
    val surface: CatSurface,
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float,
    val isHorizontalRailOnly: Boolean,
  ) : DeskBuddyPlacement
}

/**
 * Returns true when active system or modal UI (IME, bottom menu/sheet, or fullscreen routes)
 * must suppress both the Desk Buddy overlay and any open Kamar Kucing popover.
 */
fun isDeskBuddyHardSuppressed(
  currentRoute: String?,
  imeVisible: Boolean,
  menuVisible: Boolean,
  pageSheetVisible: Boolean,
  queueExpanded: Boolean = false,
): Boolean =
  imeVisible ||
    menuVisible ||
    pageSheetVisible ||
    queueExpanded ||
    (currentRoute != null && currentRoute in DESK_BUDDY_HIDDEN_ROUTES)

/**
 * Resolves the safe, non-blocking placement bounds for Desk Buddy given current visibility,
 * navigation route, IME/sheet obstructions, playback state, and live miniplayer geometry.
 */
fun resolveDeskBuddyPlacement(
  isBuddyVisible: Boolean,
  roamMode: DeskBuddyRoamMode,
  currentRoute: String?,
  imeVisible: Boolean,
  menuVisible: Boolean,
  pageSheetVisible: Boolean,
  hasMedia: Boolean,
  isMiniPlayerInline: Boolean,
  playerProgress: Float,
  miniPlayerBoundsPx: Rect,
  screenWidthPx: Float,
  screenHeightPx: Float,
  catSizePx: Float,
  topSafePx: Float,
  bottomSafePx: Float,
  pawOverlapPx: Float,
  horizontalMarginPx: Float = DEFAULT_HORIZONTAL_MARGIN_PX,
  catWidthPx: Float = catSizePx,
  leftSafePx: Float = 0f,
  queueExpanded: Boolean = false,
  navBarBoundsPx: Rect = Rect.Zero,
): DeskBuddyPlacement {
  val effectiveCatWidthPx = catWidthPx.coerceAtLeast(catSizePx)
  if (
    !isBuddyVisible ||
      isDeskBuddyHardSuppressed(
        currentRoute = currentRoute,
        imeVisible = imeVisible,
        menuVisible = menuVisible,
        pageSheetVisible = pageSheetVisible,
        queueExpanded = queueExpanded,
      ) ||
      screenWidthPx <= effectiveCatWidthPx ||
      screenHeightPx <= catSizePx
  ) {
    return DeskBuddyPlacement.Hidden
  }

  if (playerProgress >= SHEET_EXPANDED_THRESHOLD && hasMedia) {
    return createBoxRoamArea(
      surface = CatSurface.PLAYER,
      screenWidthPx = screenWidthPx,
      screenHeightPx = screenHeightPx,
      catWidthPx = effectiveCatWidthPx,
      catHeightPx = catSizePx,
      topSafePx = topSafePx,
      bottomSafePx = bottomSafePx,
      horizontalMarginPx = horizontalMarginPx,
    )
  }

  if (playerProgress >= SHEET_DRAG_HIDE_THRESHOLD) {
    return DeskBuddyPlacement.Hidden
  }

  return when (roamMode) {
    DeskBuddyRoamMode.PLAYER_AND_MINIPLAYER -> {
      val dockBoundsPx =
        when {
          hasMedia &&
            miniPlayerBoundsPx.width > effectiveCatWidthPx &&
            miniPlayerBoundsPx.height > 0f -> miniPlayerBoundsPx
          navBarBoundsPx.width > effectiveCatWidthPx && navBarBoundsPx.height > 0f -> navBarBoundsPx
          else -> Rect.Zero
        }
      if (dockBoundsPx == Rect.Zero) {
        DeskBuddyPlacement.Hidden
      } else {
        val safeTop = topSafePx.coerceIn(0f, (screenHeightPx - catSizePx).coerceAtLeast(0f))
        val maxYBound = (screenHeightPx - catSizePx).coerceAtLeast(safeTop)
        val railY = (dockBoundsPx.top - catSizePx + pawOverlapPx).coerceIn(safeTop, maxYBound)
        val maxLeftBound = (screenWidthPx - effectiveCatWidthPx).coerceAtLeast(0f)
        val minX = maxOf(dockBoundsPx.left, leftSafePx.coerceAtLeast(0f)).coerceIn(0f, maxLeftBound)
        val maxX = (dockBoundsPx.right - effectiveCatWidthPx).coerceIn(minX, maxLeftBound)
        DeskBuddyPlacement.RoamArea(
          surface = CatSurface.MINI_PLAYER,
          minX = minX,
          maxX = maxX,
          minY = railY,
          maxY = railY,
          isHorizontalRailOnly = true,
        )
      }
    }

    DeskBuddyRoamMode.APP_WIDE -> {
      createBoxRoamArea(
        surface = CatSurface.BROWSE,
        screenWidthPx = screenWidthPx,
        screenHeightPx = screenHeightPx,
        catWidthPx = effectiveCatWidthPx,
        catHeightPx = catSizePx,
        topSafePx = topSafePx,
        bottomSafePx = bottomSafePx,
        horizontalMarginPx = horizontalMarginPx,
        leftSafePx = leftSafePx,
      )
    }
  }
}

private fun createBoxRoamArea(
  surface: CatSurface,
  screenWidthPx: Float,
  screenHeightPx: Float,
  catWidthPx: Float,
  catHeightPx: Float,
  topSafePx: Float,
  bottomSafePx: Float,
  horizontalMarginPx: Float,
  leftSafePx: Float = 0f,
): DeskBuddyPlacement.RoamArea {
  val marginX = horizontalMarginPx.coerceAtLeast(0f)
  val maxLeftBound = (screenWidthPx - catWidthPx).coerceAtLeast(0f)
  val safeTop = topSafePx.coerceIn(0f, (screenHeightPx - catHeightPx).coerceAtLeast(0f))
  val minX = maxOf(marginX, leftSafePx.coerceAtLeast(0f)).coerceAtMost(maxLeftBound)
  val maxX = (screenWidthPx - catWidthPx - marginX).coerceAtLeast(minX)
  val maxY = (screenHeightPx - bottomSafePx - catHeightPx).coerceAtLeast(safeTop)
  return DeskBuddyPlacement.RoamArea(
    surface = surface,
    minX = minX,
    maxX = maxX,
    minY = safeTop,
    maxY = maxY,
    isHorizontalRailOnly = false,
  )
}

/** Converts normalized `[0f..1f]` coordinates into clamped pixel offsets within [area]. */
fun normalizedToPixelOffset(
  normX: Float,
  normY: Float,
  area: DeskBuddyPlacement.RoamArea,
): Offset {
  val safeNormX = if (normX.isFinite()) normX.coerceIn(0f, 1f) else 0.5f
  val safeNormY = if (normY.isFinite()) normY.coerceIn(0f, 1f) else 0.5f
  val spanX = (area.maxX - area.minX).coerceAtLeast(0f)
  val spanY = (area.maxY - area.minY).coerceAtLeast(0f)
  val x = area.minX + safeNormX * spanX
  val y = if (area.isHorizontalRailOnly) area.minY else area.minY + safeNormY * spanY
  return Offset(x, y)
}

/** Converts pixel coordinates inside [area] into normalized `[0f..1f]` coordinates, guarding zero spans and NaN. */
fun pixelOffsetToNormalized(
  x: Float,
  y: Float,
  area: DeskBuddyPlacement.RoamArea,
): Pair<Float, Float> {
  val spanX = area.maxX - area.minX
  val spanY = area.maxY - area.minY
  val normX =
    if (!x.isFinite() || spanX <= 0f) 0.5f
    else ((x - area.minX) / spanX).coerceIn(0f, 1f)
  val normY =
    if (area.isHorizontalRailOnly || !y.isFinite() || spanY <= 0f) 0.5f
    else ((y - area.minY) / spanY).coerceIn(0f, 1f)
  return normX to normY
}
