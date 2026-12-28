package vex.sonance.app.buddy

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.roundToInt

/** Dual Compose-Canvas and Android-Bitmap renderer for the pixel-art Desk Buddy cat. */
object PixelCatRenderer {
  data class CatArgbPalette(
    val outline: Int,
    val primary: Int,
    val secondary: Int,
    val muzzleCream: Int,
    val innerEar: Int,
    val ink: Int,
    val sparkle: Int,
  )

  data class CatComposePalette(
    val outline: Color,
    val primary: Color,
    val secondary: Color,
    val muzzleCream: Color,
    val innerEar: Color,
    val ink: Color,
    val sparkle: Color,
  )

  private data class RenderPlan(
    val cols: Int,
    val rows: Int,
    val cells: List<PixelCatSprites.PixelCell>,
  )

  private const val OUTLINE_ARGB = 0xFF1C1A19.toInt()
  private const val INK_ARGB = 0xFF181615.toInt()
  private const val SPARKLE_ARGB = 0xFFFFFFFF.toInt()

  private val ASH_TABBY_PALETTE = CatArgbPalette(
    outline = OUTLINE_ARGB,
    primary = 0xFF7D7B78.toInt(),
    secondary = 0xFF484645.toInt(),
    muzzleCream = 0xFFF0EFE6.toInt(),
    innerEar = 0xFFE86A54.toInt(),
    ink = INK_ARGB,
    sparkle = SPARKLE_ARGB,
  )

  private val TUXEDO_PALETTE = CatArgbPalette(
    outline = OUTLINE_ARGB,
    primary = 0xFF1F2024.toInt(),
    secondary = 0xFF2D2F36.toInt(),
    muzzleCream = 0xFFF4F4F0.toInt(),
    innerEar = 0xFFF09BA8.toInt(),
    ink = INK_ARGB,
    sparkle = SPARKLE_ARGB,
  )

  private val OREN_PALETTE = CatArgbPalette(
    outline = OUTLINE_ARGB,
    primary = 0xFFE0863B.toInt(),
    secondary = 0xFFB5581E.toInt(),
    muzzleCream = 0xFFFBF4E4.toInt(),
    innerEar = 0xFFF28D77.toInt(),
    ink = INK_ARGB,
    sparkle = SPARKLE_ARGB,
  )

  private val PUTIH_PALETTE = CatArgbPalette(
    outline = OUTLINE_ARGB,
    primary = 0xFFF5F4EE.toInt(),
    secondary = 0xFFC8CBD2.toInt(),
    muzzleCream = 0xFFFFFFFF.toInt(),
    innerEar = 0xFFF4A7B2.toInt(),
    ink = INK_ARGB,
    sparkle = SPARKLE_ARGB,
  )

  private val CALICO_PALETTE = CatArgbPalette(
    outline = OUTLINE_ARGB,
    primary = 0xFFFCFBF7.toInt(),
    secondary = 0xFF292B30.toInt(),
    muzzleCream = 0xFFFFFFFF.toInt(),
    innerEar = 0xFFDD8A16.toInt(),
    ink = INK_ARGB,
    sparkle = SPARKLE_ARGB,
  )

  fun argbPalette(palette: CatFurPalette): CatArgbPalette =
    when (palette) {
      CatFurPalette.ASH_TABBY -> ASH_TABBY_PALETTE
      CatFurPalette.TUXEDO -> TUXEDO_PALETTE
      CatFurPalette.OREN -> OREN_PALETTE
      CatFurPalette.PUTIH -> PUTIH_PALETTE
      CatFurPalette.CALICO -> CALICO_PALETTE
    }

  fun composePalette(palette: CatFurPalette): CatComposePalette {
    val argb = argbPalette(palette)
    return CatComposePalette(
      outline = Color(argb.outline),
      primary = Color(argb.primary),
      secondary = Color(argb.secondary),
      muzzleCream = Color(argb.muzzleCream),
      innerEar = Color(argb.innerEar),
      ink = Color(argb.ink),
      sparkle = Color(argb.sparkle),
    )
  }

  /** Returns the exact set of ARGB colors that can appear for [palette] + [props] (excluding transparent 0). */
  fun allowedArgbColors(
    palette: CatFurPalette,
    props: ResolvedCatProps,
  ): Set<Int> {
    val argb = argbPalette(palette)
    return buildSet {
      add(argb.outline)
      add(argb.primary)
      add(argb.secondary)
      add(argb.muzzleCream)
      add(argb.innerEar)
      add(argb.ink)
      add(argb.sparkle)
      addAll(PixelCatSprites.extraFurColorsFor(palette))
      addAll(PixelCatSprites.sleepVisualColors())
      addAll(PixelCatSprites.propColorsFor(props))
    }
  }

  /** Draws the pixel cat and active props onto a Compose [DrawScope] using integer-snapped cell boundaries. */
  fun drawPixelCat(
    drawScope: DrawScope,
    animation: CatAnimationState,
    palette: CatFurPalette,
    props: ResolvedCatProps,
    facingRight: Boolean = true,
    showHeartBurst: Boolean = false,
    happyEyesSmile: Boolean = false,
    modelStyle: CatModelStyle = CatModelStyle.CHIBI,
  ) {
    val plan = buildRenderPlan(
      animation = animation,
      palette = palette,
      props = props,
      facingRight = facingRight,
      showHeartBurst = showHeartBurst,
      happyEyesSmile = happyEyesSmile,
      modelStyle = modelStyle,
    )
    val cellSize = minOf(drawScope.size.width / plan.cols, drawScope.size.height / plan.rows)
    if (cellSize <= 0f) return

    val offsetX = (drawScope.size.width - plan.cols * cellSize) / 2f
    val offsetY = (drawScope.size.height - plan.rows * cellSize) / 2f
    // Pre-snap grid line boundaries so adjacent pixels never leave sub-pixel hairline seams.
    val xEdges = FloatArray(plan.cols + 1) { col -> (offsetX + col * cellSize).roundToInt().toFloat() }
    val yEdges = FloatArray(plan.rows + 1) { row -> (offsetY + row * cellSize).roundToInt().toFloat() }

    for (cell in plan.cells) {
      val left = xEdges[cell.x]
      val top = yEdges[cell.y]
      val width = (xEdges[cell.x + 1] - left).coerceAtLeast(1f)
      val height = (yEdges[cell.y + 1] - top).coerceAtLeast(1f)
      drawScope.drawRect(
        color = Color(cell.argb),
        topLeft = Offset(left, top),
        size = Size(width, height),
      )
    }
  }

  /** Renders the pixel cat and active props into a crisp ARGB_8888 [Bitmap] with zero anti-aliasing. */
  fun renderToBitmap(
    animation: CatAnimationState,
    palette: CatFurPalette,
    props: ResolvedCatProps,
    pixelScale: Int = 8,
    facingRight: Boolean = true,
    happyEyesSmile: Boolean = false,
    modelStyle: CatModelStyle = CatModelStyle.CHIBI,
  ): Bitmap {
    val scale = pixelScale.coerceAtLeast(1)
    val plan = buildRenderPlan(
      animation = animation,
      palette = palette,
      props = props,
      facingRight = facingRight,
      showHeartBurst = false,
      happyEyesSmile = happyEyesSmile,
      modelStyle = modelStyle,
    )
    val width = plan.cols * scale
    val height = plan.rows * scale
    val pixels = IntArray(width * height)
    for (cell in plan.cells) {
      val startX = cell.x * scale
      val startY = cell.y * scale
      for (dy in 0 until scale) {
        val rowOffset = (startY + dy) * width + startX
        for (dx in 0 until scale) {
          pixels[rowOffset + dx] = cell.argb
        }
      }
    }
    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
      setPixels(pixels, 0, width, 0, 0, width, height)
    }
  }

  private fun buildRenderPlan(
    animation: CatAnimationState,
    palette: CatFurPalette,
    props: ResolvedCatProps,
    facingRight: Boolean,
    showHeartBurst: Boolean,
    happyEyesSmile: Boolean = false,
    modelStyle: CatModelStyle = CatModelStyle.CHIBI,
  ): RenderPlan {
    val hasSideProp = props.hasSideProp
    val cols = if (hasSideProp) PixelCatSprites.EXTENDED_COLS else PixelCatSprites.GRID_SIZE
    val rows = PixelCatSprites.GRID_SIZE
    val argb = argbPalette(palette)
    val frame = PixelCatSprites.frameFor(animation, modelStyle)

    val merged = HashMap<Int, PixelCatSprites.PixelCell>(256)
    for (cell in PixelCatSprites.sleepCushionCellsFor(animation, modelStyle)) {
      if (cell.y !in 0 until rows || cell.x !in 0 until PixelCatSprites.GRID_SIZE) continue
      val drawX = if (facingRight) cell.x else (cols - 1 - cell.x)
      merged[cell.y * cols + drawX] = PixelCatSprites.PixelCell(drawX, cell.y, cell.argb)
    }
    for (y in 0 until rows) {
      val row = frame[y]
      for (x in 0 until PixelCatSprites.GRID_SIZE) {
        val color = tokenToArgb(row[x], argb) ?: continue
        val drawX = if (facingRight) x else (cols - 1 - x)
        merged[y * cols + drawX] = PixelCatSprites.PixelCell(drawX, y, color)
      }
    }

    val anchor = PixelCatSprites.anchorFor(animation, modelStyle)
    for (cell in PixelCatSprites.furPatternCellsFor(palette, animation, anchor, modelStyle)) {
      if (cell.y !in 0 until rows || cell.x !in 0 until PixelCatSprites.GRID_SIZE) continue
      val drawX = if (facingRight) cell.x else (cols - 1 - cell.x)
      merged[cell.y * cols + drawX] = PixelCatSprites.PixelCell(drawX, cell.y, cell.argb)
    }
    if (happyEyesSmile && modelStyle == CatModelStyle.CHIBI) {
      for (cell in PixelCatSprites.happyFaceCellsFor(animation, anchor, argb, palette)) {
        if (cell.y !in 0 until rows || cell.x !in 0 until PixelCatSprites.GRID_SIZE) continue
        val drawX = if (facingRight) cell.x else (cols - 1 - cell.x)
        merged[cell.y * cols + drawX] = PixelCatSprites.PixelCell(drawX, cell.y, cell.argb)
      }
    }
    for (cell in PixelCatSprites.propCellsFor(props, anchor, showHeartBurst, modelStyle)) {
      if (cell.y !in 0 until rows || cell.x !in 0 until cols) continue
      val drawX = if (facingRight) cell.x else (cols - 1 - cell.x)
      merged[cell.y * cols + drawX] = PixelCatSprites.PixelCell(drawX, cell.y, cell.argb)
    }

    return RenderPlan(
      cols = cols,
      rows = rows,
      cells = merged.values.toList(),
    )
  }

  private fun tokenToArgb(
    token: Char,
    palette: CatArgbPalette,
  ): Int? =
    when (token) {
      '.' -> null
      'O' -> palette.outline
      'P' -> palette.primary
      'S' -> palette.secondary
      'W' -> palette.muzzleCream
      'E' -> palette.innerEar
      'N' -> palette.ink
      'B' -> palette.sparkle
      else -> null
    }
}
