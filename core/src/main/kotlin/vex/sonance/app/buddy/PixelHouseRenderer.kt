package vex.sonance.app.buddy

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.roundToInt

/** Nearest-neighbor integer-snapped Compose renderer for the pixelated Cat House and streak flame. */
object PixelHouseRenderer {

  fun drawPixelHouse(
    drawScope: DrawScope,
    tier: CatHouseTier,
    style: CatHouseStyle = CatHouseStyle.COTTAGE,
    isRuined: Boolean = false,
    flameEvoStage: FlameEvoStage = FlameEvoStage.STAGE_0,
  ) {
    val cols = PixelHouseSprites.HOUSE_COLS
    val rows = PixelHouseSprites.HOUSE_ROWS
    val grid = PixelHouseSprites.gridFor(style)
    val colors =
      if (isRuined) PixelHouseSprites.ruinedColorsFor(tier)
      else PixelHouseSprites.colorsFor(tier)
    val merged = HashMap<Int, Int>(512)

    for (y in 0 until rows) {
      val row = grid[y]
      for (x in 0 until cols) {
        val argb = tokenToHouseArgb(row[x], colors) ?: continue
        merged[y * cols + x] = argb
      }
    }

    if (isRuined) {
      for (cell in PixelHouseSprites.ruinedCrackCellsFor(style)) {
        if (cell.y in 0 until rows &&
          cell.x in 0 until cols &&
          !PixelHouseSprites.isInDoorwayVoid(cell.x, cell.y)
        ) {
          merged[cell.y * cols + cell.x] = cell.argb
        }
      }
    } else {
      for (cell in PixelHouseSprites.decorativeCellsFor(tier, style)) {
        if (cell.y in 0 until rows &&
          cell.x in 0 until cols &&
          !PixelHouseSprites.isInDoorwayVoid(cell.x, cell.y)
        ) {
          merged[cell.y * cols + cell.x] = cell.argb
        }
      }
      if (flameEvoStage.stageIndex >= 4) {
        val (_, evoCore) = PixelHouseSprites.flameColorsForEvo(flameEvoStage)
        val crestSparkles = listOf(
          PixelCatSprites.PixelCell(13, 3, evoCore),
          PixelCatSprites.PixelCell(14, 3, colors.highlight),
          PixelCatSprites.PixelCell(8, 13, evoCore),
          PixelCatSprites.PixelCell(19, 13, evoCore),
          PixelCatSprites.PixelCell(7, 24, colors.highlight),
          PixelCatSprites.PixelCell(20, 24, colors.highlight),
        )
        for (cell in crestSparkles) {
          if (!PixelHouseSprites.isInDoorwayVoid(cell.x, cell.y)) {
            merged[cell.y * cols + cell.x] = cell.argb
          }
        }
      }
    }

    drawIntegerSnappedGrid(drawScope, cols, rows, merged)
  }

  fun drawPixelFlame(
    drawScope: DrawScope,
    tier: CatHouseTier,
    isLit: Boolean = true,
    evoStage: FlameEvoStage? = null,
  ) {
    val cols = PixelHouseSprites.FLAME_COLS
    val rows = PixelHouseSprites.FLAME_ROWS
    val grid = PixelHouseSprites.flameGrid()
    val (outerColor, coreColor) =
      when {
        !isLit -> PixelHouseSprites.unlitFlameColors()
        evoStage != null -> PixelHouseSprites.flameColorsForEvo(evoStage)
        else -> PixelHouseSprites.flameColorsFor(tier)
      }
    val merged = HashMap<Int, Int>(64)

    for (y in 0 until rows) {
      val row = grid[y]
      for (x in 0 until cols) {
        val argb = when (row[x]) {
          'O' -> 0xFF1C1A19.toInt()
          'F' -> outerColor
          'C' -> coreColor
          else -> null
        } ?: continue
        merged[y * cols + x] = argb
      }
    }

    drawIntegerSnappedGrid(drawScope, cols, rows, merged)
  }

  fun drawPixelCampfire(
    drawScope: DrawScope,
    tier: CatHouseTier,
    isLit: Boolean,
    animFrame: Int = 0,
    evoStage: FlameEvoStage? = null,
  ) {
    val cols = PixelHouseSprites.CAMPFIRE_COLS
    val rows = PixelHouseSprites.CAMPFIRE_ROWS
    val grid = PixelHouseSprites.campfireGrid(isLit = isLit, frame = animFrame)
    val (outerFlame, coreFlame) =
      if (isLit && evoStage != null) PixelHouseSprites.flameColorsForEvo(evoStage)
      else PixelHouseSprites.flameColorsFor(tier)
    val emberColor = if (isLit) 0xFFE84828.toInt() else 0xFF4B515C.toInt()
    val sparkColor = if (isLit) coreFlame else 0xFF6B7280.toInt()
    val merged = HashMap<Int, Int>(96)

    for (y in 0 until rows) {
      val row = grid[y]
      for (x in 0 until cols) {
        val argb = when (row[x]) {
          'O' -> 0xFF1C1A19.toInt()
          'B' -> 0xFF838C98.toInt()
          'L' -> 0xFF6B3E21.toInt()
          'W' -> 0xFFA4663A.toInt()
          'E' -> emberColor
          'A' -> 0xFF454B54.toInt()
          'F' -> outerFlame
          'C' -> coreFlame
          'S' -> sparkColor
          else -> null
        } ?: continue
        merged[y * cols + x] = argb
      }
    }

    drawIntegerSnappedGrid(drawScope, cols, rows, merged)
  }

  fun drawPixelShield(
    drawScope: DrawScope,
    isAvailable: Boolean,
  ) {
    val cols = PixelHouseSprites.SHIELD_COLS
    val rows = PixelHouseSprites.SHIELD_ROWS
    val grid = PixelHouseSprites.shieldGrid()
    val outline = if (isAvailable) 0xFF1C1A19.toInt() else 0xFF3A3F47.toInt()
    val plate = if (isAvailable) 0xFFD4DCE6.toInt() else 0xFF5D6470.toInt()
    val amber = if (isAvailable) 0xFFFFB703.toInt() else 0xFF454B54.toInt()
    val highlight = if (isAvailable) 0xFFFFF3B0.toInt() else 0xFF7B8390.toInt()
    val merged = HashMap<Int, Int>(72)

    for (y in 0 until rows) {
      val row = grid[y]
      for (x in 0 until cols) {
        val argb = when (row[x]) {
          'O' -> outline
          'P' -> plate
          'A' -> amber
          'H' -> highlight
          else -> null
        } ?: continue
        merged[y * cols + x] = argb
      }
    }

    drawIntegerSnappedGrid(drawScope, cols, rows, merged)
  }

  fun drawChimneySmoke(
    drawScope: DrawScope,
    tier: CatHouseTier,
    style: CatHouseStyle,
    animFrame: Int,
    houseHeightFraction: Float,
  ) {
    val houseHeight = drawScope.size.height * houseHeightFraction.coerceIn(0.1f, 1f)
    val cellSize =
      minOf(
        drawScope.size.width / PixelHouseSprites.HOUSE_COLS,
        houseHeight / PixelHouseSprites.HOUSE_ROWS,
      )
    if (cellSize <= 0f) return

    val offsetX = (drawScope.size.width - PixelHouseSprites.HOUSE_COLS * cellSize) / 2f
    val houseOffsetY =
      (drawScope.size.height - houseHeight) +
        (houseHeight - PixelHouseSprites.HOUSE_ROWS * cellSize) / 2f
    val anchor = PixelHouseSprites.chimneyAnchorFor(style)
    val baseColor = Color(PixelHouseSprites.colorsFor(tier).chimneySmoke)

    for (puffIndex in 0 until 3) {
      val phase = (animFrame + puffIndex * 3).mod(8)
      val (dxCells, dyCells, puffW, puffH, alpha) =
        when (phase) {
          0 -> SmokePuffSpec(0, -1, 1, 1, 0.85f)
          1 -> SmokePuffSpec(0, -2, 2, 1, 0.78f)
          2 -> SmokePuffSpec(1, -3, 2, 2, 0.68f)
          3 -> SmokePuffSpec(1, -4, 2, 2, 0.56f)
          4 -> SmokePuffSpec(2, -5, 2, 1, 0.44f)
          5 -> SmokePuffSpec(1, -6, 1, 1, 0.30f)
          6 -> SmokePuffSpec(2, -7, 1, 1, 0.16f)
          else -> continue
        }
      val colStart = anchor.col + dxCells
      val rowStart = anchor.topRow + dyCells
      val left = (offsetX + colStart * cellSize).roundToInt().toFloat()
      val top = (houseOffsetY + rowStart * cellSize).roundToInt().toFloat()
      val right = (offsetX + (colStart + puffW) * cellSize).roundToInt().toFloat()
      val bottom = (houseOffsetY + (rowStart + puffH) * cellSize).roundToInt().toFloat()
      if (bottom <= 0f) continue
      drawScope.drawRect(
        color = baseColor.copy(alpha = alpha),
        topLeft = Offset(left, top),
        size = Size((right - left).coerceAtLeast(1f), (bottom - top).coerceAtLeast(1f)),
      )
    }
  }

  private data class SmokePuffSpec(
    val dxCells: Int,
    val dyCells: Int,
    val widthCells: Int,
    val heightCells: Int,
    val alpha: Float,
  )

  internal fun drawIntegerSnappedGrid(
    drawScope: DrawScope,
    cols: Int,
    rows: Int,
    cells: Map<Int, Int>,
  ) {
    val cellSize = minOf(drawScope.size.width / cols, drawScope.size.height / rows)
    if (cellSize <= 0f) return

    val offsetX = (drawScope.size.width - cols * cellSize) / 2f
    val offsetY = (drawScope.size.height - rows * cellSize) / 2f
    val xEdges = FloatArray(cols + 1) { col -> (offsetX + col * cellSize).roundToInt().toFloat() }
    val yEdges = FloatArray(rows + 1) { row -> (offsetY + row * cellSize).roundToInt().toFloat() }

    for ((key, argb) in cells) {
      val y = key / cols
      val x = key % cols
      val left = xEdges[x]
      val top = yEdges[y]
      val width = (xEdges[x + 1] - left).coerceAtLeast(1f)
      val height = (yEdges[y + 1] - top).coerceAtLeast(1f)
      drawScope.drawRect(
        color = Color(argb),
        topLeft = Offset(left, top),
        size = Size(width, height),
      )
    }
  }

  private fun tokenToHouseArgb(
    token: Char,
    colors: PixelHouseSprites.HouseColors,
  ): Int? =
    when (token) {
      '.' -> null
      'O' -> colors.outline
      'R' -> colors.roof
      'D' -> colors.roofShadow
      'W' -> colors.wall
      'S' -> colors.wallShadow
      'I' -> colors.innerEar
      'G' -> colors.glass
      'K' -> colors.trim
      else -> null
    }
}
