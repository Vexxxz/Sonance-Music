package vex.sonance.app.buddy

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PixelHouseSpritesTest {
  @Test
  fun houseAndFlameGridsHaveExactPixelDimensionsAndDoorwayVoid() {
    for (style in CatHouseStyle.entries) {
      val house = PixelHouseSprites.gridFor(style)
      assertEquals(PixelHouseSprites.HOUSE_ROWS, house.size)
      house.forEach { row -> assertEquals("Mismatch in $style", PixelHouseSprites.HOUSE_COLS, row.length) }

      // Center doorway opening (cols 9..18, rows 14..23) stays transparent for live cat rendering.
      for (y in 14..23) {
        for (x in 9..18) {
          assertEquals("Doorway not empty at $style ($x, $y)", '.', house[y][x])
        }
      }
    }

    val flame = PixelHouseSprites.flameGrid()
    assertEquals(PixelHouseSprites.FLAME_ROWS, flame.size)
    flame.forEach { row -> assertEquals(PixelHouseSprites.FLAME_COLS, row.length) }
  }

  @Test
  fun allHouseTiersAndStylesRenderDistinctSilhouettes() {
    val seenRoofs = mutableSetOf<Int>()
    val seenWalls = mutableSetOf<Int>()
    val seenFlameOuters = mutableSetOf<Int>()
    val seenStylePixels = mutableSetOf<List<Int>>()

    for (tier in CatHouseTier.entries) {
      val tierColors = PixelHouseSprites.colorsFor(tier)
      seenRoofs += tierColors.roof
      seenWalls += tierColors.wall
      seenFlameOuters += PixelHouseSprites.flameColorsFor(tier).first

      for (style in CatHouseStyle.entries) {
        val houseBmp = Bitmap.createBitmap(112, 104, Bitmap.Config.ARGB_8888)
        CanvasDrawScope().draw(
          density = Density(1f),
          layoutDirection = LayoutDirection.Ltr,
          canvas = ComposeCanvas(AndroidCanvas(houseBmp)),
          size = Size(112f, 104f),
        ) {
          PixelHouseRenderer.drawPixelHouse(this, tier, style)
        }
        val housePixels = IntArray(houseBmp.width * houseBmp.height)
        houseBmp.getPixels(housePixels, 0, houseBmp.width, 0, 0, houseBmp.width, houseBmp.height)
        assertTrue("Expected pixels for house $style $tier", housePixels.any { it != 0 })
        // Center doorway stays empty
        assertEquals(0, houseBmp.getPixel(56, 76))
        if (tier == CatHouseTier.WOOD) {
          seenStylePixels += housePixels.toList()
        }
      }

      val flameBmp = Bitmap.createBitmap(36, 44, Bitmap.Config.ARGB_8888)
      CanvasDrawScope().draw(
        density = Density(1f),
        layoutDirection = LayoutDirection.Ltr,
        canvas = ComposeCanvas(AndroidCanvas(flameBmp)),
        size = Size(36f, 44f),
      ) {
        PixelHouseRenderer.drawPixelFlame(this, tier)
      }
      val flamePixels = IntArray(flameBmp.width * flameBmp.height)
      flameBmp.getPixels(flamePixels, 0, flameBmp.width, 0, 0, flameBmp.width, flameBmp.height)
      assertTrue("Expected pixels for flame tier $tier", flamePixels.any { it != 0 })
    }

    assertEquals(CatHouseStyle.entries.size, seenStylePixels.size)
    assertEquals(CatHouseTier.entries.size, seenRoofs.size)
    assertEquals(CatHouseTier.entries.size, seenWalls.size)
    assertEquals(CatHouseTier.entries.size, seenFlameOuters.size)
    assertNotEquals(
      PixelHouseSprites.colorsFor(CatHouseTier.WOOD).wall,
      PixelHouseSprites.colorsFor(CatHouseTier.CELESTIAL).wall,
    )
  }

  @Test
  fun campfireAndChimneySmokeRenderLitAndUnlitStates() {
    val unlitBmp = Bitmap.createBitmap(44, 48, Bitmap.Config.ARGB_8888)
    CanvasDrawScope().draw(
      density = Density(1f),
      layoutDirection = LayoutDirection.Ltr,
      canvas = ComposeCanvas(AndroidCanvas(unlitBmp)),
      size = Size(44f, 48f),
    ) {
      PixelHouseRenderer.drawPixelCampfire(this, CatHouseTier.GOLD, isLit = false, animFrame = 0)
    }
    val unlitPixels = IntArray(unlitBmp.width * unlitBmp.height)
    unlitBmp.getPixels(unlitPixels, 0, unlitBmp.width, 0, 0, unlitBmp.width, unlitBmp.height)
    assertTrue(unlitPixels.any { it != 0 })

    val litFrame0Bmp = Bitmap.createBitmap(44, 48, Bitmap.Config.ARGB_8888)
    val litFrame1Bmp = Bitmap.createBitmap(44, 48, Bitmap.Config.ARGB_8888)
    CanvasDrawScope().draw(
      density = Density(1f),
      layoutDirection = LayoutDirection.Ltr,
      canvas = ComposeCanvas(AndroidCanvas(litFrame0Bmp)),
      size = Size(44f, 48f),
    ) {
      PixelHouseRenderer.drawPixelCampfire(this, CatHouseTier.GOLD, isLit = true, animFrame = 0)
    }
    CanvasDrawScope().draw(
      density = Density(1f),
      layoutDirection = LayoutDirection.Ltr,
      canvas = ComposeCanvas(AndroidCanvas(litFrame1Bmp)),
      size = Size(44f, 48f),
    ) {
      PixelHouseRenderer.drawPixelCampfire(this, CatHouseTier.GOLD, isLit = true, animFrame = 1)
    }
    val lit0 = IntArray(litFrame0Bmp.width * litFrame0Bmp.height).also {
      litFrame0Bmp.getPixels(it, 0, litFrame0Bmp.width, 0, 0, litFrame0Bmp.width, litFrame0Bmp.height)
    }
    val lit1 = IntArray(litFrame1Bmp.width * litFrame1Bmp.height).also {
      litFrame1Bmp.getPixels(it, 0, litFrame1Bmp.width, 0, 0, litFrame1Bmp.width, litFrame1Bmp.height)
    }
    assertNotEquals(unlitPixels.toList(), lit0.toList())
    assertNotEquals(lit0.toList(), lit1.toList())

    for (style in CatHouseStyle.entries) {
      val smokeBmp = Bitmap.createBitmap(112, 130, Bitmap.Config.ARGB_8888)
      CanvasDrawScope().draw(
        density = Density(1f),
        layoutDirection = LayoutDirection.Ltr,
        canvas = ComposeCanvas(AndroidCanvas(smokeBmp)),
        size = Size(112f, 130f),
      ) {
        PixelHouseRenderer.drawChimneySmoke(
          drawScope = this,
          tier = style.tier,
          style = style,
          animFrame = 2,
          houseHeightFraction = 104f / 130f,
        )
      }
      val smokePixels = IntArray(smokeBmp.width * smokeBmp.height)
      smokeBmp.getPixels(smokePixels, 0, smokeBmp.width, 0, 0, smokeBmp.width, smokeBmp.height)
      assertTrue("Expected smoke pixels for $style", smokePixels.any { it != 0 })
    }
  }

  @Test
  fun flameColorsForEvoReturnsDistinctPalettesForAllSevenStages() {
    assertEquals(7, FlameEvoStage.entries.size)
    val palettes = FlameEvoStage.entries.map { PixelHouseSprites.flameColorsForEvo(it) }
    assertEquals(7, palettes.toSet().size)
    assertEquals(7, palettes.map { it.first }.toSet().size)
    assertEquals(7, palettes.map { it.second }.toSet().size)

    val renderedFlames = mutableSetOf<List<Int>>()
    val renderedCampfires = mutableSetOf<List<Int>>()
    for (stage in FlameEvoStage.entries) {
      val flameBmp = Bitmap.createBitmap(36, 44, Bitmap.Config.ARGB_8888)
      CanvasDrawScope().draw(
        density = Density(1f),
        layoutDirection = LayoutDirection.Ltr,
        canvas = ComposeCanvas(AndroidCanvas(flameBmp)),
        size = Size(36f, 44f),
      ) {
        PixelHouseRenderer.drawPixelFlame(
          drawScope = this,
          tier = CatHouseTier.WOOD,
          isLit = true,
          evoStage = stage,
        )
      }
      val flamePixels = IntArray(flameBmp.width * flameBmp.height)
      flameBmp.getPixels(flamePixels, 0, flameBmp.width, 0, 0, flameBmp.width, flameBmp.height)
      assertTrue("Expected flame pixels for $stage", flamePixels.any { it != 0 })
      renderedFlames += flamePixels.toList()

      val campBmp = Bitmap.createBitmap(44, 48, Bitmap.Config.ARGB_8888)
      CanvasDrawScope().draw(
        density = Density(1f),
        layoutDirection = LayoutDirection.Ltr,
        canvas = ComposeCanvas(AndroidCanvas(campBmp)),
        size = Size(44f, 48f),
      ) {
        PixelHouseRenderer.drawPixelCampfire(
          drawScope = this,
          tier = CatHouseTier.WOOD,
          isLit = true,
          animFrame = 0,
          evoStage = stage,
        )
      }
      val campPixels = IntArray(campBmp.width * campBmp.height)
      campBmp.getPixels(campPixels, 0, campBmp.width, 0, 0, campBmp.width, campBmp.height)
      assertTrue("Expected campfire pixels for $stage", campPixels.any { it != 0 })
      renderedCampfires += campPixels.toList()
    }
    assertEquals(7, renderedFlames.size)
    assertEquals(7, renderedCampfires.size)
  }

  @Test
  fun ruinedHouseRendersDesaturatedCrackedPixelsWhilePreservingDoorwayVoid() {
    for (tier in CatHouseTier.entries) {
      val intactColors = PixelHouseSprites.colorsFor(tier)
      val ruinedColors = PixelHouseSprites.ruinedColorsFor(tier)
      assertEquals(intactColors.outline, ruinedColors.outline)
      assertNotEquals(intactColors.roof, ruinedColors.roof)
      assertNotEquals(intactColors.wall, ruinedColors.wall)
    }

    for (style in CatHouseStyle.entries) {
      val grid = PixelHouseSprites.gridFor(style)
      val cracks = PixelHouseSprites.ruinedCrackCellsFor(style)
      assertTrue("Expected crack cells for $style", cracks.isNotEmpty())
      for (cell in cracks) {
        assertTrue(cell.x in 0 until PixelHouseSprites.HOUSE_COLS)
        assertTrue(cell.y in 0 until PixelHouseSprites.HOUSE_ROWS)
        assertTrue(
          "Crack cell must not enter doorway void at (${cell.x}, ${cell.y}) for $style",
          !(cell.x in 9..18 && cell.y in 14..23),
        )
        assertNotEquals(
          "Crack cell must land on solid house pixel at (${cell.x}, ${cell.y}) for $style",
          '.',
          grid[cell.y][cell.x],
        )
      }

      val intactBmp = Bitmap.createBitmap(112, 104, Bitmap.Config.ARGB_8888)
      val ruinedBmp = Bitmap.createBitmap(112, 104, Bitmap.Config.ARGB_8888)
      CanvasDrawScope().draw(
        density = Density(1f),
        layoutDirection = LayoutDirection.Ltr,
        canvas = ComposeCanvas(AndroidCanvas(intactBmp)),
        size = Size(112f, 104f),
      ) {
        PixelHouseRenderer.drawPixelHouse(
          drawScope = this,
          tier = style.tier,
          style = style,
          isRuined = false,
          flameEvoStage = FlameEvoStage.STAGE_4,
        )
      }
      CanvasDrawScope().draw(
        density = Density(1f),
        layoutDirection = LayoutDirection.Ltr,
        canvas = ComposeCanvas(AndroidCanvas(ruinedBmp)),
        size = Size(112f, 104f),
      ) {
        PixelHouseRenderer.drawPixelHouse(
          drawScope = this,
          tier = style.tier,
          style = style,
          isRuined = true,
          flameEvoStage = FlameEvoStage.STAGE_4,
        )
      }

      val intactPixels = IntArray(intactBmp.width * intactBmp.height).also {
        intactBmp.getPixels(it, 0, intactBmp.width, 0, 0, intactBmp.width, intactBmp.height)
      }
      val ruinedPixels = IntArray(ruinedBmp.width * ruinedBmp.height).also {
        ruinedBmp.getPixels(it, 0, ruinedBmp.width, 0, 0, ruinedBmp.width, ruinedBmp.height)
      }
      assertNotEquals("Ruined house should differ from intact for $style", intactPixels.toList(), ruinedPixels.toList())

      // Verify entire doorway void (cols 9..18, rows 14..23 at 4x scale) remains transparent
      // (excluding 1px border seam if the software test canvas rasterizes edge-inclusive rects).
      for (py in (14 * 4) until (24 * 4)) {
        for (px in (9 * 4) until (19 * 4)) {
          val intactPx = intactBmp.getPixel(px, py)
          val ruinedPx = ruinedBmp.getPixel(px, py)
          if (intactPx == 0) {
            assertEquals("Ruined doorway void leak at ($px, $py) for $style", 0, ruinedPx)
          }
          if (px in (9 * 4 + 1) until (19 * 4 - 1) && py in (14 * 4 + 1) until (24 * 4 - 1)) {
            assertEquals("Intact doorway interior non-zero at ($px, $py) for $style", 0, intactPx)
            assertEquals("Ruined doorway interior non-zero at ($px, $py) for $style", 0, ruinedPx)
          }
        }
      }
    }
  }

  @Test
  fun exteriorYardLayersProgressFromEmptyStage0ThroughStage6AndWitherWhenRuined() {
    fun renderYard(
      stage: FlameEvoStage,
      health: HouseHealthState = HouseHealthState.INTACT,
      isPlaying: Boolean = false,
      corner: CatHouseCorner = CatHouseCorner.RIGHT,
      animFrame: Int = 0,
    ): IntArray {
      val bmp = Bitmap.createBitmap(224, 136, Bitmap.Config.ARGB_8888)
      CanvasDrawScope().draw(
        density = Density(1f),
        layoutDirection = LayoutDirection.Ltr,
        canvas = ComposeCanvas(AndroidCanvas(bmp)),
        size = Size(224f, 136f),
      ) {
        PixelHouseYardRenderer.drawExteriorYard(
          drawScope = this,
          evoStage = stage,
          healthState = health,
          isPlaying = isPlaying,
          corner = corner,
          animFrame = animFrame,
        )
      }
      return IntArray(bmp.width * bmp.height).also {
        bmp.getPixels(it, 0, bmp.width, 0, 0, bmp.width, bmp.height)
      }
    }

    val stage0Pixels = renderYard(FlameEvoStage.STAGE_0)
    assertTrue("Stage 0 yard should be completely empty", stage0Pixels.all { it == 0 })

    var previousCount = 0
    val seenStages = mutableSetOf<List<Int>>()
    for (stage in FlameEvoStage.entries) {
      val pixels = renderYard(stage, isPlaying = false)
      seenStages += pixels.toList()
      val nonZeroCount = pixels.count { it != 0 }
      if (stage == FlameEvoStage.STAGE_0) {
        assertEquals(0, nonZeroCount)
      } else {
        assertTrue(
          "Expected stage $stage pixel count ($nonZeroCount) > previous ($previousCount)",
          nonZeroCount > previousCount,
        )
      }
      previousCount = nonZeroCount
    }
    assertEquals(FlameEvoStage.entries.size, seenStages.size)

    // Stage 2 gramophone emits floating music notes when playing and spins platter with animFrame.
    val stage2Paused = renderYard(FlameEvoStage.STAGE_2, isPlaying = false, animFrame = 0)
    val stage2PlayingFrame0 = renderYard(FlameEvoStage.STAGE_2, isPlaying = true, animFrame = 0)
    val stage2PlayingFrame1 = renderYard(FlameEvoStage.STAGE_2, isPlaying = true, animFrame = 1)
    assertNotEquals(stage2Paused.toList(), stage2PlayingFrame0.toList())
    assertTrue(stage2PlayingFrame0.count { it != 0 } > stage2Paused.count { it != 0 })
    assertNotEquals(stage2PlayingFrame0.toList(), stage2PlayingFrame1.toList())

    // Mirroring for LEFT vs RIGHT corner places props on opposite side.
    val stage2Right = renderYard(FlameEvoStage.STAGE_2, corner = CatHouseCorner.RIGHT)
    val stage2Left = renderYard(FlameEvoStage.STAGE_2, corner = CatHouseCorner.LEFT)
    assertNotEquals(stage2Right.toList(), stage2Left.toList())

    // Non-intact states render only withered stubs/ash, without lush stage 6 props or notes.
    val intactStage6 = renderYard(FlameEvoStage.STAGE_6, health = HouseHealthState.INTACT, isPlaying = true)
    for (badHealth in listOf(HouseHealthState.RUINED, HouseHealthState.DOWNGRADED, HouseHealthState.COLLAPSED)) {
      val withered = renderYard(FlameEvoStage.STAGE_6, health = badHealth, isPlaying = true)
      val witheredCount = withered.count { it != 0 }
      assertTrue("Expected withered pixels for $badHealth", witheredCount > 0)
      assertTrue(
        "Expected withered yard ($witheredCount) sparser than intact stage 6 (${intactStage6.count { it != 0 }})",
        witheredCount < intactStage6.count { it != 0 },
      )
      assertNotEquals(intactStage6.toList(), withered.toList())
    }
  }

  @Test
  fun pixelShieldRendersDistinctAvailableAndDepletedStates() {
    fun renderShield(isAvailable: Boolean): IntArray {
      val bmp = Bitmap.createBitmap(36, 40, Bitmap.Config.ARGB_8888)
      CanvasDrawScope().draw(
        density = Density(1f),
        layoutDirection = LayoutDirection.Ltr,
        canvas = ComposeCanvas(AndroidCanvas(bmp)),
        size = Size(36f, 40f),
      ) {
        PixelHouseRenderer.drawPixelShield(this, isAvailable = isAvailable)
      }
      return IntArray(bmp.width * bmp.height).also {
        bmp.getPixels(it, 0, bmp.width, 0, 0, bmp.width, bmp.height)
      }
    }

    val available = renderShield(isAvailable = true)
    val depleted = renderShield(isAvailable = false)
    assertTrue("Expected available shield pixels", available.any { it != 0 })
    assertTrue("Expected depleted shield pixels", depleted.any { it != 0 })
    assertNotEquals(available.toList(), depleted.toList())
  }
}
