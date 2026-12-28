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
class PixelCatSpritesTest {
  @Test
  fun allPoseFramesHaveExact24x24Dimensions() {
    assertEquals(24, PixelCatSprites.GRID_SIZE)
    for (state in CatAnimationState.entries) {
      val grid = PixelCatSprites.frameFor(state)
      assertEquals("Row count mismatch for $state", 24, grid.size)
      grid.forEachIndexed { y, row ->
        assertEquals("Column count mismatch for $state row $y", 24, row.length)
      }
    }
  }

  @Test
  fun ashTabbyPaletteMatchesReferencePhotoHexTokens() {
    val palette = PixelCatRenderer.argbPalette(CatFurPalette.ASH_TABBY)
    assertEquals(0xFF7D7B78.toInt(), palette.primary)
    assertEquals(0xFF484645.toInt(), palette.secondary)
    assertEquals(0xFF1C1A19.toInt(), palette.outline)
    assertEquals(0xFFF0EFE6.toInt(), palette.muzzleCream)
    assertEquals(0xFFE86A54.toInt(), palette.innerEar)
  }

  @Test
  fun allFurPalettesMapDistinctPrimaryCoatColorsToArgbAndCompose() {
    val expectedPrimaries = mapOf(
      CatFurPalette.ASH_TABBY to 0xFF7D7B78.toInt(),
      CatFurPalette.TUXEDO to 0xFF1F2024.toInt(),
      CatFurPalette.OREN to 0xFFE0863B.toInt(),
      CatFurPalette.PUTIH to 0xFFF5F4EE.toInt(),
      CatFurPalette.CALICO to 0xFFFCFBF7.toInt(),
    )
    for ((fur, expectedPrimary) in expectedPrimaries) {
      val argb = PixelCatRenderer.argbPalette(fur)
      val compose = PixelCatRenderer.composePalette(fur)
      assertEquals(expectedPrimary, argb.primary)
      assertEquals(expectedPrimary.toULong() shl 32, compose.primary.value)
    }
  }

  @Test
  fun allSevenPosesAreDistinctAndContainExpectedSilhouetteTokens() {
    val frames = CatAnimationState.entries.map { it to PixelCatSprites.frameFor(it) }
    val uniqueFrames = frames.map { it.second }.toSet()
    assertEquals("Expected all 7 animation states to have distinct frames", frames.size, uniqueFrames.size)

    val idle = PixelCatSprites.frameFor(CatAnimationState.IDLE_SIT)
    val joined = idle.joinToString("")
    assertTrue("Expected outline pixels", 'O' in joined)
    assertTrue("Expected primary fur pixels", 'P' in joined)
    assertTrue("Expected tabby stripe pixels", 'S' in joined)
    assertTrue("Expected cream muzzle/chest/paw pixels", 'W' in joined)
    assertTrue("Expected coral inner ear pixels", 'E' in joined)
    assertTrue("Expected eye/nose ink pixels", 'N' in joined)
    assertTrue("Expected eye sparkle pixels", 'B' in joined)
  }

  @Test
  fun renderedWidgetBitmapContainsZeroAntiAliasedBlendColors() {
    val props = ResolvedCatProps(
      equippedHead = CatAccessory.CROWN,
      headProp = ContextualHeadProp.NONE,
      showMorningCoffee = true,
    )
    val bitmap = PixelCatRenderer.renderToBitmap(
      animation = CatAnimationState.IDLE_SIT,
      palette = CatFurPalette.ASH_TABBY,
      props = props,
      pixelScale = 6,
      facingRight = true,
    )
    val allowed = PixelCatRenderer.allowedArgbColors(CatFurPalette.ASH_TABBY, props) + 0
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)

    assertTrue(pixels.any { it != 0 })
    assertTrue(pixels.all { it in allowed })
  }

  @Test
  fun allAccessoriesContextualPropsAndMirroredFacingHaveZeroAntiAliasedPixels() {
    for (fur in CatFurPalette.entries) {
      for (accessory in CatAccessory.entries) {
        for (headProp in ContextualHeadProp.entries) {
          for (showCoffee in listOf(false, true)) {
            for (facingRight in listOf(true, false)) {
              val props = when (accessory.slot) {
                AccessorySlot.HEAD -> ResolvedCatProps(equippedHead = accessory, headProp = headProp, showMorningCoffee = showCoffee)
                AccessorySlot.EYE -> ResolvedCatProps(equippedEye = accessory, headProp = headProp, showMorningCoffee = showCoffee)
                AccessorySlot.NECK -> ResolvedCatProps(equippedNeck = accessory, headProp = headProp, showMorningCoffee = showCoffee)
                AccessorySlot.SIDE -> ResolvedCatProps(equippedSide = accessory, headProp = headProp, showMorningCoffee = showCoffee)
              }
              val bitmap = PixelCatRenderer.renderToBitmap(
                animation = CatAnimationState.WALK_1,
                palette = fur,
                props = props,
                pixelScale = 4,
                facingRight = facingRight,
              )
              val hasSideProp = props.hasSideProp
              val expectedCols = if (hasSideProp) 32 else 24
              assertEquals(expectedCols * 4, bitmap.width)
              assertEquals(24 * 4, bitmap.height)

              val allowed = PixelCatRenderer.allowedArgbColors(fur, props) + 0
              val pixels = IntArray(bitmap.width * bitmap.height)
              bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
              assertTrue(pixels.any { it != 0 })
              assertTrue(
                "Unexpected blended color for $fur $accessory $headProp coffee=$showCoffee facingRight=$facingRight",
                pixels.all { it in allowed },
              )
            }
          }
        }
      }
    }
  }

  @Test
  fun mirroredRenderFlipsHorizontalOrientationCrisply() {
    val props = ResolvedCatProps(
      equippedSide = CatAccessory.VINYL_TOY,
      headProp = ContextualHeadProp.NONE,
      showMorningCoffee = false,
    )
    val rightBmp = PixelCatRenderer.renderToBitmap(
      animation = CatAnimationState.IDLE_SIT,
      palette = CatFurPalette.ASH_TABBY,
      props = props,
      pixelScale = 2,
      facingRight = true,
    )
    val leftBmp = PixelCatRenderer.renderToBitmap(
      animation = CatAnimationState.IDLE_SIT,
      palette = CatFurPalette.ASH_TABBY,
      props = props,
      pixelScale = 2,
      facingRight = false,
    )
    assertEquals(rightBmp.width, leftBmp.width)
    assertEquals(rightBmp.height, leftBmp.height)
    // Column 27, row 17 is inside the vinyl label when facing right, and inside cat/empty when mirrored
    val probeX = 27 * 2
    val probeY = 17 * 2
    assertNotEquals(0, rightBmp.getPixel(probeX, probeY))
    assertNotEquals(
      rightBmp.getPixel(probeX, probeY),
      leftBmp.getPixel(probeX, probeY),
    )
    // Exact horizontal mirror pixel check
    for (y in 0 until rightBmp.height) {
      for (x in 0 until rightBmp.width) {
        assertEquals(
          "Mismatch at ($x, $y)",
          rightBmp.getPixel(x, y),
          leftBmp.getPixel(rightBmp.width - 1 - x, y),
        )
      }
    }
  }

  @Test
  fun drawPixelCatRendersOntoComposeDrawScopeWithAndWithoutHeartBurst() {
    val props = ResolvedCatProps(
      equippedHead = CatAccessory.WIZARD_HAT,
      equippedEye = CatAccessory.ROUND_SPECS,
      equippedNeck = CatAccessory.BOWTIE,
      equippedSide = CatAccessory.YARN_BALL,
      headProp = ContextualHeadProp.NONE,
      showMorningCoffee = true,
    )
    val bitmap = Bitmap.createBitmap(128, 96, Bitmap.Config.ARGB_8888)
    val drawScope = CanvasDrawScope()
    drawScope.draw(
      density = Density(1f),
      layoutDirection = LayoutDirection.Ltr,
      canvas = ComposeCanvas(AndroidCanvas(bitmap)),
      size = Size(128f, 96f),
    ) {
      PixelCatRenderer.drawPixelCat(
        drawScope = this,
        animation = CatAnimationState.HAPPY_HOP,
        palette = CatFurPalette.OREN,
        props = props,
        facingRight = false,
        showHeartBurst = true,
      )
    }
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    assertTrue("Expected Compose DrawScope render to draw cat pixels", pixels.any { it != 0 })
  }

  @Test
  fun sleepCurlSpritesIncludeCrispWhiteZzzCushionAndZeroAntiAliasingInBothStyles() {
    for (style in CatModelStyle.entries) {
      val grid = PixelCatSprites.frameFor(CatAnimationState.SLEEP_CURL, style)
      assertEquals(24, grid.size)
      grid.forEach { row -> assertEquals(24, row.length) }
      for (palette in CatFurPalette.entries) {
        val props = ResolvedCatProps()
        val bmp = PixelCatRenderer.renderToBitmap(
          animation = CatAnimationState.SLEEP_CURL,
          palette = palette,
          props = props,
          pixelScale = 2,
          modelStyle = style,
        )
        val allowed = PixelCatRenderer.allowedArgbColors(palette, props) + 0
        val pixels = IntArray(bmp.width * bmp.height)
        bmp.getPixels(pixels, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        assertTrue("Expected white Zzz pixels for $style $palette", pixels.any { it == 0xFFFFFFFF.toInt() })
        assertTrue("Unexpected anti-aliased pixel for $style $palette", pixels.all { it in allowed })
      }
    }
  }
}
