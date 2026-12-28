package vex.sonance.app.ui.buddy

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vex.sonance.app.buddy.CatSurface
import vex.sonance.app.buddy.DeskBuddyRoamMode

class DeskBuddyBoundsTest {

  private val defaultMiniPlayerBounds = Rect(left = 48f, top = 1800f, right = 1032f, bottom = 1960f)

  @Test
  fun modeBMiniPlayerRailPinsCatTopEdgeWithPawOverlapAndHorizontalOnly() {
    val placement =
      resolveDeskBuddyPlacement(
        isBuddyVisible = true,
        roamMode = DeskBuddyRoamMode.PLAYER_AND_MINIPLAYER,
        currentRoute = "home",
        imeVisible = false,
        menuVisible = false,
        pageSheetVisible = false,
        hasMedia = true,
        isMiniPlayerInline = false,
        playerProgress = 0f,
        miniPlayerBoundsPx = defaultMiniPlayerBounds,
        screenWidthPx = 1080f,
        screenHeightPx = 2400f,
        catSizePx = 140f,
        topSafePx = 120f,
        bottomSafePx = 240f,
        pawOverlapPx = 14f,
      )

    assertTrue(placement is DeskBuddyPlacement.RoamArea)
    val area = placement as DeskBuddyPlacement.RoamArea
    assertEquals(CatSurface.MINI_PLAYER, area.surface)
    assertTrue(area.isHorizontalRailOnly)
    assertEquals(48f, area.minX, 0.01f)
    assertEquals(1032f - 140f, area.maxX, 0.01f)
    val expectedY = 1800f - 140f + 14f
    assertEquals(expectedY, area.minY, 0.01f)
    assertEquals(expectedY, area.maxY, 0.01f)
  }

  @Test
  fun modeBFollowsShorterInlineCapsuleAndHidesWhenNoMediaOrZeroBounds() {
    val inlineCapsuleBounds = Rect(left = 220f, top = 1920f, right = 860f, bottom = 2050f)
    val inlinePlacement =
      resolveDeskBuddyPlacement(
        isBuddyVisible = true,
        roamMode = DeskBuddyRoamMode.PLAYER_AND_MINIPLAYER,
        currentRoute = "home",
        imeVisible = false,
        menuVisible = false,
        pageSheetVisible = false,
        hasMedia = true,
        isMiniPlayerInline = true,
        playerProgress = 0f,
        miniPlayerBoundsPx = inlineCapsuleBounds,
        screenWidthPx = 1080f,
        screenHeightPx = 2400f,
        catSizePx = 140f,
        topSafePx = 120f,
        bottomSafePx = 240f,
        pawOverlapPx = 14f,
      )
    assertTrue(inlinePlacement is DeskBuddyPlacement.RoamArea)
    val inlineArea = inlinePlacement as DeskBuddyPlacement.RoamArea
    assertEquals(CatSurface.MINI_PLAYER, inlineArea.surface)
    assertTrue(inlineArea.isHorizontalRailOnly)
    assertEquals(220f, inlineArea.minX, 0.01f)
    assertEquals(860f - 140f, inlineArea.maxX, 0.01f)
    assertEquals(1920f - 140f + 14f, inlineArea.minY, 0.01f)

    val noMediaPlacement =
      resolveDeskBuddyPlacement(
        isBuddyVisible = true,
        roamMode = DeskBuddyRoamMode.PLAYER_AND_MINIPLAYER,
        currentRoute = "home",
        imeVisible = false,
        menuVisible = false,
        pageSheetVisible = false,
        hasMedia = false,
        isMiniPlayerInline = false,
        playerProgress = 0f,
        miniPlayerBoundsPx = defaultMiniPlayerBounds,
        screenWidthPx = 1080f,
        screenHeightPx = 2400f,
        catSizePx = 140f,
        topSafePx = 120f,
        bottomSafePx = 240f,
        pawOverlapPx = 14f,
      )
    assertEquals(DeskBuddyPlacement.Hidden, noMediaPlacement)

    val narrowBoundsPlacement =
      resolveDeskBuddyPlacement(
        isBuddyVisible = true,
        roamMode = DeskBuddyRoamMode.PLAYER_AND_MINIPLAYER,
        currentRoute = "home",
        imeVisible = false,
        menuVisible = false,
        pageSheetVisible = false,
        hasMedia = true,
        isMiniPlayerInline = false,
        playerProgress = 0f,
        miniPlayerBoundsPx = Rect(left = 0f, top = 0f, right = 140f, bottom = 100f),
        screenWidthPx = 1080f,
        screenHeightPx = 2400f,
        catSizePx = 140f,
        topSafePx = 120f,
        bottomSafePx = 240f,
        pawOverlapPx = 14f,
      )
    assertEquals(DeskBuddyPlacement.Hidden, narrowBoundsPlacement)
  }

  @Test
  fun expandedPlayerTransitionHidesMidDragAndRevealsSafePlayerSurfaceAt85Percent() {
    val midDrag =
      resolveDeskBuddyPlacement(
        isBuddyVisible = true,
        roamMode = DeskBuddyRoamMode.APP_WIDE,
        currentRoute = "home",
        imeVisible = false,
        menuVisible = false,
        pageSheetVisible = false,
        hasMedia = true,
        isMiniPlayerInline = false,
        playerProgress = 0.45f,
        miniPlayerBoundsPx = defaultMiniPlayerBounds,
        screenWidthPx = 1080f,
        screenHeightPx = 2400f,
        catSizePx = 140f,
        topSafePx = 120f,
        bottomSafePx = 240f,
        pawOverlapPx = 14f,
      )
    assertEquals(DeskBuddyPlacement.Hidden, midDrag)

    val expanded =
      resolveDeskBuddyPlacement(
        isBuddyVisible = true,
        roamMode = DeskBuddyRoamMode.PLAYER_AND_MINIPLAYER,
        currentRoute = "home",
        imeVisible = false,
        menuVisible = false,
        pageSheetVisible = false,
        hasMedia = true,
        isMiniPlayerInline = true,
        playerProgress = 0.85f,
        miniPlayerBoundsPx = Rect.Zero,
        screenWidthPx = 1080f,
        screenHeightPx = 2400f,
        catSizePx = 140f,
        topSafePx = 150f,
        bottomSafePx = 300f,
        pawOverlapPx = 14f,
      )
    assertTrue(expanded is DeskBuddyPlacement.RoamArea)
    val area = expanded as DeskBuddyPlacement.RoamArea
    assertEquals(CatSurface.PLAYER, area.surface)
    assertFalse(area.isHorizontalRailOnly)
    assertEquals(150f, area.minY, 0.01f)
    assertEquals(2400f - 300f - 140f, area.maxY, 0.01f)
    assertTrue(area.minX >= 0f && area.maxX <= 1080f - 140f)
  }

  @Test
  fun hidesOnFullscreenRoutesImeMenuPageSheetOrVisibilityOff() {
    for (route in listOf("wrapped", "ambient_mode", "podcast_video")) {
      assertEquals(
        DeskBuddyPlacement.Hidden,
        resolveDeskBuddyPlacement(
          isBuddyVisible = true,
          roamMode = DeskBuddyRoamMode.APP_WIDE,
          currentRoute = route,
          imeVisible = false,
          menuVisible = false,
          pageSheetVisible = false,
          hasMedia = true,
          isMiniPlayerInline = false,
          playerProgress = 0f,
          miniPlayerBoundsPx = defaultMiniPlayerBounds,
          screenWidthPx = 1080f,
          screenHeightPx = 2400f,
          catSizePx = 140f,
          topSafePx = 120f,
          bottomSafePx = 240f,
          pawOverlapPx = 14f,
        ),
      )
    }

    assertEquals(
      DeskBuddyPlacement.Hidden,
      resolveDeskBuddyPlacement(
        isBuddyVisible = true,
        roamMode = DeskBuddyRoamMode.APP_WIDE,
        currentRoute = "home",
        imeVisible = true,
        menuVisible = false,
        pageSheetVisible = false,
        hasMedia = true,
        isMiniPlayerInline = false,
        playerProgress = 0f,
        miniPlayerBoundsPx = defaultMiniPlayerBounds,
        screenWidthPx = 1080f,
        screenHeightPx = 2400f,
        catSizePx = 140f,
        topSafePx = 120f,
        bottomSafePx = 240f,
        pawOverlapPx = 14f,
      ),
    )

    assertEquals(
      DeskBuddyPlacement.Hidden,
      resolveDeskBuddyPlacement(
        isBuddyVisible = true,
        roamMode = DeskBuddyRoamMode.APP_WIDE,
        currentRoute = "home",
        imeVisible = false,
        menuVisible = true,
        pageSheetVisible = false,
        hasMedia = true,
        isMiniPlayerInline = false,
        playerProgress = 0f,
        miniPlayerBoundsPx = defaultMiniPlayerBounds,
        screenWidthPx = 1080f,
        screenHeightPx = 2400f,
        catSizePx = 140f,
        topSafePx = 120f,
        bottomSafePx = 240f,
        pawOverlapPx = 14f,
      ),
    )

    assertEquals(
      DeskBuddyPlacement.Hidden,
      resolveDeskBuddyPlacement(
        isBuddyVisible = true,
        roamMode = DeskBuddyRoamMode.APP_WIDE,
        currentRoute = "home",
        imeVisible = false,
        menuVisible = false,
        pageSheetVisible = true,
        hasMedia = true,
        isMiniPlayerInline = false,
        playerProgress = 0f,
        miniPlayerBoundsPx = defaultMiniPlayerBounds,
        screenWidthPx = 1080f,
        screenHeightPx = 2400f,
        catSizePx = 140f,
        topSafePx = 120f,
        bottomSafePx = 240f,
        pawOverlapPx = 14f,
      ),
    )

    assertEquals(
      DeskBuddyPlacement.Hidden,
      resolveDeskBuddyPlacement(
        isBuddyVisible = false,
        roamMode = DeskBuddyRoamMode.APP_WIDE,
        currentRoute = "home",
        imeVisible = false,
        menuVisible = false,
        pageSheetVisible = false,
        hasMedia = true,
        isMiniPlayerInline = false,
        playerProgress = 0f,
        miniPlayerBoundsPx = defaultMiniPlayerBounds,
        screenWidthPx = 1080f,
        screenHeightPx = 2400f,
        catSizePx = 140f,
        topSafePx = 120f,
        bottomSafePx = 240f,
        pawOverlapPx = 14f,
      ),
    )
  }

  @Test
  fun modeAAppWideUsesBrowseSurfaceWithinSafeBounds() {
    val placement =
      resolveDeskBuddyPlacement(
        isBuddyVisible = true,
        roamMode = DeskBuddyRoamMode.APP_WIDE,
        currentRoute = "library",
        imeVisible = false,
        menuVisible = false,
        pageSheetVisible = false,
        hasMedia = false,
        isMiniPlayerInline = false,
        playerProgress = 0f,
        miniPlayerBoundsPx = Rect.Zero,
        screenWidthPx = 1080f,
        screenHeightPx = 2400f,
        catSizePx = 140f,
        topSafePx = 120f,
        bottomSafePx = 280f,
        pawOverlapPx = 14f,
      )

    assertTrue(placement is DeskBuddyPlacement.RoamArea)
    val area = placement as DeskBuddyPlacement.RoamArea
    assertEquals(CatSurface.BROWSE, area.surface)
    assertFalse(area.isHorizontalRailOnly)
    assertEquals(120f, area.minY, 0.01f)
    assertEquals(2400f - 280f - 140f, area.maxY, 0.01f)
  }

  @Test
  fun normalizedAndPixelConversionsRoundTripAndGuardZeroSpanAndNan() {
    val area =
      DeskBuddyPlacement.RoamArea(
        surface = CatSurface.BROWSE,
        minX = 24f,
        maxX = 916f,
        minY = 120f,
        maxY = 1980f,
        isHorizontalRailOnly = false,
      )

    val pixel = normalizedToPixelOffset(0.25f, 0.75f, area)
    assertEquals(24f + 0.25f * (916f - 24f), pixel.x, 0.01f)
    assertEquals(120f + 0.75f * (1980f - 120f), pixel.y, 0.01f)

    val (normX, normY) = pixelOffsetToNormalized(pixel.x, pixel.y, area)
    assertEquals(0.25f, normX, 0.001f)
    assertEquals(0.75f, normY, 0.001f)

    val zeroSpanArea =
      DeskBuddyPlacement.RoamArea(
        surface = CatSurface.MINI_PLAYER,
        minX = 100f,
        maxX = 100f,
        minY = 500f,
        maxY = 500f,
        isHorizontalRailOnly = true,
      )
    val (zeroX, zeroY) = pixelOffsetToNormalized(100f, 500f, zeroSpanArea)
    assertFalse(zeroX.isNaN())
    assertFalse(zeroY.isNaN())
    assertTrue(zeroX in 0f..1f)
    assertTrue(zeroY in 0f..1f)

    val nanPixel = normalizedToPixelOffset(Float.NaN, Float.NaN, area)
    assertFalse(nanPixel.x.isNaN())
    assertFalse(nanPixel.y.isNaN())
    assertTrue(nanPixel.x in area.minX..area.maxX)
    assertTrue(nanPixel.y in area.minY..area.maxY)

    val (nanNormX, nanNormY) = pixelOffsetToNormalized(Float.NaN, Float.NaN, area)
    assertFalse(nanNormX.isNaN())
    assertFalse(nanNormY.isNaN())
    assertTrue(nanNormX in 0f..1f)
    assertTrue(nanNormY in 0f..1f)
  }

  @Test
  fun hardSuppressedChecksImeMenuPageSheetAndFullscreenRoutes() {
    assertFalse(
      isDeskBuddyHardSuppressed(
        currentRoute = "home",
        imeVisible = false,
        menuVisible = false,
        pageSheetVisible = false,
      )
    )
    assertFalse(
      isDeskBuddyHardSuppressed(
        currentRoute = null,
        imeVisible = false,
        menuVisible = false,
        pageSheetVisible = false,
      )
    )
    assertTrue(
      isDeskBuddyHardSuppressed(
        currentRoute = "home",
        imeVisible = true,
        menuVisible = false,
        pageSheetVisible = false,
      )
    )
    assertTrue(
      isDeskBuddyHardSuppressed(
        currentRoute = "home",
        imeVisible = false,
        menuVisible = true,
        pageSheetVisible = false,
      )
    )
    assertTrue(
      isDeskBuddyHardSuppressed(
        currentRoute = "home",
        imeVisible = false,
        menuVisible = false,
        pageSheetVisible = true,
      )
    )
    for (route in listOf("wrapped", "ambient_mode", "podcast_video")) {
      assertTrue(
        isDeskBuddyHardSuppressed(
          currentRoute = route,
          imeVisible = false,
          menuVisible = false,
          pageSheetVisible = false,
        )
      )
    }
  }

  @Test
  fun extendedCatWidthPreventsSidePropOverhangAcrossSurfaces() {
    val extendedWidthPx = 222f // 74.dp at 3x density
    val catHeightPx = 168f // 56.dp at 3x density

    val browse =
      resolveDeskBuddyPlacement(
        isBuddyVisible = true,
        roamMode = DeskBuddyRoamMode.APP_WIDE,
        currentRoute = "home",
        imeVisible = false,
        menuVisible = false,
        pageSheetVisible = false,
        hasMedia = false,
        isMiniPlayerInline = false,
        playerProgress = 0f,
        miniPlayerBoundsPx = Rect.Zero,
        screenWidthPx = 1080f,
        screenHeightPx = 2400f,
        catSizePx = catHeightPx,
        topSafePx = 120f,
        bottomSafePx = 444f,
        pawOverlapPx = 15f,
        catWidthPx = extendedWidthPx,
      ) as DeskBuddyPlacement.RoamArea
    assertEquals(1080f - extendedWidthPx - 24f, browse.maxX, 0.01f)

    val rail =
      resolveDeskBuddyPlacement(
        isBuddyVisible = true,
        roamMode = DeskBuddyRoamMode.PLAYER_AND_MINIPLAYER,
        currentRoute = "home",
        imeVisible = false,
        menuVisible = false,
        pageSheetVisible = false,
        hasMedia = true,
        isMiniPlayerInline = false,
        playerProgress = 0f,
        miniPlayerBoundsPx = defaultMiniPlayerBounds,
        screenWidthPx = 1080f,
        screenHeightPx = 2400f,
        catSizePx = catHeightPx,
        topSafePx = 120f,
        bottomSafePx = 444f,
        pawOverlapPx = 15f,
        catWidthPx = extendedWidthPx,
      ) as DeskBuddyPlacement.RoamArea
    assertEquals(defaultMiniPlayerBounds.right - extendedWidthPx, rail.maxX, 0.01f)

    val tooNarrow =
      resolveDeskBuddyPlacement(
        isBuddyVisible = true,
        roamMode = DeskBuddyRoamMode.PLAYER_AND_MINIPLAYER,
        currentRoute = "home",
        imeVisible = false,
        menuVisible = false,
        pageSheetVisible = false,
        hasMedia = true,
        isMiniPlayerInline = false,
        playerProgress = 0f,
        miniPlayerBoundsPx = Rect(left = 0f, top = 1800f, right = 200f, bottom = 1960f),
        screenWidthPx = 1080f,
        screenHeightPx = 2400f,
        catSizePx = catHeightPx,
        topSafePx = 120f,
        bottomSafePx = 444f,
        pawOverlapPx = 15f,
        catWidthPx = extendedWidthPx,
      )
    assertEquals(DeskBuddyPlacement.Hidden, tooNarrow)
  }

  @Test
  fun expandedPlayerAndDockClearancePreventControlOverlap() {
    val catHeightPx = 168f
    val expandedTopSafe = 96f + 228f // status bar + 76.dp
    val expandedBottomSafe = 120f + 708f // bottomInset + 236.dp
    val playerArea =
      resolveDeskBuddyPlacement(
        isBuddyVisible = true,
        roamMode = DeskBuddyRoamMode.PLAYER_AND_MINIPLAYER,
        currentRoute = "home",
        imeVisible = false,
        menuVisible = false,
        pageSheetVisible = false,
        hasMedia = true,
        isMiniPlayerInline = false,
        playerProgress = 1f,
        miniPlayerBoundsPx = Rect.Zero,
        screenWidthPx = 1080f,
        screenHeightPx = 2400f,
        catSizePx = catHeightPx,
        topSafePx = expandedTopSafe,
        bottomSafePx = expandedBottomSafe,
        pawOverlapPx = 15f,
      ) as DeskBuddyPlacement.RoamArea
    assertEquals(CatSurface.PLAYER, playerArea.surface)
    assertTrue(playerArea.minY >= expandedTopSafe)
    assertTrue(playerArea.maxY + catHeightPx <= 2400f - expandedBottomSafe)

    val dockClearance = maxOf(120f + 444f, 2400f - defaultMiniPlayerBounds.top - 15f)
    val browseArea =
      resolveDeskBuddyPlacement(
        isBuddyVisible = true,
        roamMode = DeskBuddyRoamMode.APP_WIDE,
        currentRoute = "home",
        imeVisible = false,
        menuVisible = false,
        pageSheetVisible = false,
        hasMedia = true,
        isMiniPlayerInline = false,
        playerProgress = 0f,
        miniPlayerBoundsPx = defaultMiniPlayerBounds,
        screenWidthPx = 1080f,
        screenHeightPx = 2400f,
        catSizePx = catHeightPx,
        topSafePx = 144f,
        bottomSafePx = dockClearance,
        pawOverlapPx = 15f,
      ) as DeskBuddyPlacement.RoamArea
    assertEquals(CatSurface.BROWSE, browseArea.surface)
    assertTrue(browseArea.maxY + catHeightPx <= defaultMiniPlayerBounds.top + 15f)
  }

  @Test
  fun leftSafeClearanceProtectsLandscapeNavigationRailWhenCollapsedOnly() {
    val catHeightPx = 168f
    val railSafePx = 264f // 88.dp at 3x density

    val landscapeBrowse =
      resolveDeskBuddyPlacement(
        isBuddyVisible = true,
        roamMode = DeskBuddyRoamMode.APP_WIDE,
        currentRoute = "home",
        imeVisible = false,
        menuVisible = false,
        pageSheetVisible = false,
        hasMedia = true,
        isMiniPlayerInline = false,
        playerProgress = 0f,
        miniPlayerBoundsPx = Rect(left = 264f, top = 800f, right = 2300f, bottom = 960f),
        screenWidthPx = 2400f,
        screenHeightPx = 1080f,
        catSizePx = catHeightPx,
        topSafePx = 48f,
        bottomSafePx = 295f,
        pawOverlapPx = 15f,
        leftSafePx = railSafePx,
      ) as DeskBuddyPlacement.RoamArea
    assertEquals(CatSurface.BROWSE, landscapeBrowse.surface)
    assertEquals(railSafePx, landscapeBrowse.minX, 0.01f)
    assertTrue(landscapeBrowse.maxY + catHeightPx <= 1080f - 295f)

    val landscapeExpandedPlayer =
      resolveDeskBuddyPlacement(
        isBuddyVisible = true,
        roamMode = DeskBuddyRoamMode.APP_WIDE,
        currentRoute = "home",
        imeVisible = false,
        menuVisible = false,
        pageSheetVisible = false,
        hasMedia = true,
        isMiniPlayerInline = false,
        playerProgress = 1f,
        miniPlayerBoundsPx = Rect.Zero,
        screenWidthPx = 2400f,
        screenHeightPx = 1080f,
        catSizePx = catHeightPx,
        topSafePx = 228f,
        bottomSafePx = 708f,
        pawOverlapPx = 15f,
        leftSafePx = railSafePx,
      ) as DeskBuddyPlacement.RoamArea
    assertEquals(CatSurface.PLAYER, landscapeExpandedPlayer.surface)
    assertEquals(24f, landscapeExpandedPlayer.minX, 0.01f)
  }

  @Test
  fun queueExpandedHardSuppressesCatOverlay() {
    assertTrue(
      isDeskBuddyHardSuppressed(
        currentRoute = "home",
        imeVisible = false,
        menuVisible = false,
        pageSheetVisible = false,
        queueExpanded = true,
      )
    )
    assertEquals(
      DeskBuddyPlacement.Hidden,
      resolveDeskBuddyPlacement(
        isBuddyVisible = true,
        roamMode = DeskBuddyRoamMode.APP_WIDE,
        currentRoute = "home",
        imeVisible = false,
        menuVisible = false,
        pageSheetVisible = false,
        queueExpanded = true,
        hasMedia = true,
        isMiniPlayerInline = false,
        playerProgress = 1f,
        miniPlayerBoundsPx = Rect.Zero,
        screenWidthPx = 1080f,
        screenHeightPx = 2400f,
        catSizePx = 140f,
        topSafePx = 120f,
        bottomSafePx = 240f,
        pawOverlapPx = 14f,
      ),
    )
  }

  @Test
  fun modeBFallsBackOntoFloatingNavBarRailWhenMiniPlayerDismissed() {
    val navBarBounds = Rect(left = 96f, top = 2040f, right = 880f, bottom = 2196f)
    val placement =
      resolveDeskBuddyPlacement(
        isBuddyVisible = true,
        roamMode = DeskBuddyRoamMode.PLAYER_AND_MINIPLAYER,
        currentRoute = "home",
        imeVisible = false,
        menuVisible = false,
        pageSheetVisible = false,
        hasMedia = false,
        isMiniPlayerInline = false,
        playerProgress = 0f,
        miniPlayerBoundsPx = Rect.Zero,
        screenWidthPx = 1080f,
        screenHeightPx = 2400f,
        catSizePx = 140f,
        topSafePx = 120f,
        bottomSafePx = 240f,
        pawOverlapPx = 14f,
        navBarBoundsPx = navBarBounds,
      )

    assertTrue(placement is DeskBuddyPlacement.RoamArea)
    val area = placement as DeskBuddyPlacement.RoamArea
    assertEquals(CatSurface.MINI_PLAYER, area.surface)
    assertTrue(area.isHorizontalRailOnly)
    assertEquals(96f, area.minX, 0.01f)
    assertEquals(880f - 140f, area.maxX, 0.01f)
    val expectedY = 2040f - 140f + 14f
    assertEquals(expectedY, area.minY, 0.01f)
    assertEquals(expectedY, area.maxY, 0.01f)
  }
}
