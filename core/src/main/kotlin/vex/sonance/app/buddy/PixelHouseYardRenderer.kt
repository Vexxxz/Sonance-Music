package vex.sonance.app.buddy

import androidx.compose.ui.graphics.drawscope.DrawScope

/**
 * Modular pixel-art exterior yard & sky renderer framing the Cat House on a 56x34 logical grid.
 * Mirrors exterior props horizontally based on [CatHouseCorner] and progresses cumulatively
 * across [FlameEvoStage] levels when [HouseHealthState.INTACT].
 */
object PixelHouseYardRenderer {
  const val YARD_COLS = 56
  const val YARD_ROWS = 34

  private const val OUTLINE = 0xFF1C1A19.toInt()

  // Withered / ruined yard palette
  private const val WITHERED_STEM = 0xFF6E6559.toInt()
  private const val WITHERED_STUB = 0xFF4E4A45.toInt()
  private const val ASH_FLECK = 0xFF5C626B.toInt()

  // Stage 1: grass, flowers, path lantern, fireflies
  private const val GRASS_DARK = 0xFF2D936C.toInt()
  private const val GRASS_LIGHT = 0xFF52B788.toInt()
  private const val FLOWER_YELLOW = 0xFFFFD166.toInt()
  private const val FLOWER_PINK = 0xFFFF758F.toInt()
  private const val POST_WOOD = 0xFF5C4033.toInt()
  private const val LANTERN_GLOW = 0xFFFFD166.toInt()
  private const val LANTERN_CORE = 0xFFFFF3B0.toInt()
  private const val FIREFLY_GOLD = 0xFFFFE66D.toInt()

  // Stage 2: blooming tree, gramophone, music notes
  private const val TRUNK_BROWN = 0xFF6B4226.toInt()
  private const val BLOSSOM_SOFT = 0xFFFFB5A7.toInt()
  private const val BLOSSOM_BRIGHT = 0xFFFFCAD4.toInt()
  private const val GRAMO_WOOD = 0xFF8B5A2B.toInt()
  private const val GRAMO_BRASS = 0xFFE9C46A.toInt()
  private const val GRAMO_HORN = 0xFFF4A261.toInt()
  private const val PLATTER_DARK = 0xFF2A2C30.toInt()
  private const val PLATTER_GLINT = 0xFFE5E7EB.toInt()
  private const val NOTE_CYAN = 0xFF72EFDD.toInt()
  private const val NOTE_GOLD = 0xFFFFEA78.toInt()

  // Stage 3: companion wisp/bird & twinkling stars
  private const val WISP_OUTER = 0xFF00B4D8.toInt()
  private const val WISP_CORE = 0xFF90F1EF.toInt()
  private const val WISP_ACCENT = 0xFFFFD166.toInt()
  private const val STAR_BRIGHT = 0xFFFFF8D6.toInt()
  private const val STAR_DIM = 0xFF9FB4C7.toInt()

  // Stage 4: soft pixel aurora & rooftop crystal beacon
  private const val AURORA_TEAL = 0xA656CFE1.toInt()
  private const val AURORA_MINT = 0xA680FFDB.toInt()
  private const val AURORA_LAVENDER = 0x99B8C0FF.toInt()
  private const val BEACON_GOLD = 0xFFF5B700.toInt()
  private const val BEACON_CORE = 0xFFFFF59D.toInt()

  // Stage 5: rising sky lanterns & falling stars
  private const val SKY_LANTERN_BODY = 0xFFFF9F1C.toInt()
  private const val SKY_LANTERN_VIOLET = 0xFFE0AAFF.toInt()
  private const val FALLING_STAR_TAIL = 0xFF90F1EF.toInt()

  // Stage 6: radiant sanctuary halo sparkles
  private const val HALO_CYAN = 0xFF38BDF8.toInt()
  private const val HALO_CREAM = 0xFFFFF8D6.toInt()
  private const val HALO_PURE = 0xFFFFFFFF.toInt()

  fun drawExteriorYard(
    drawScope: DrawScope,
    evoStage: FlameEvoStage,
    healthState: HouseHealthState,
    isPlaying: Boolean,
    corner: CatHouseCorner,
    animFrame: Int = 0,
  ) {
    if (healthState != HouseHealthState.INTACT) {
      val witheredCells = HashMap<Int, Int>(48)
      drawWitheredYard(witheredCells, corner)
      PixelHouseRenderer.drawIntegerSnappedGrid(drawScope, YARD_COLS, YARD_ROWS, witheredCells)
      return
    }

    if (evoStage == FlameEvoStage.STAGE_0) {
      return
    }

    val cells = HashMap<Int, Int>(256)
    val stage = evoStage.stageIndex

    if (stage >= 1) {
      drawStage1GardenAndFireflies(cells, corner, animFrame)
    }
    if (stage >= 2) {
      drawStage2TreeAndGramophone(cells, corner, isPlaying, animFrame)
    }
    if (stage >= 3) {
      drawStage3CompanionAndStars(cells, corner, animFrame)
    }
    if (stage >= 4) {
      drawStage4AuroraAndBeacon(cells, corner, animFrame)
    }
    if (stage >= 5) {
      drawStage5SkyLanternsAndFallingStars(cells, corner, animFrame)
    }
    if (stage >= 6) {
      drawStage6SanctuaryHalo(cells, corner, animFrame)
    }

    PixelHouseRenderer.drawIntegerSnappedGrid(drawScope, YARD_COLS, YARD_ROWS, cells)
  }

  private fun mirrorX(x: Int, corner: CatHouseCorner): Int =
    if (corner == CatHouseCorner.RIGHT) x else (YARD_COLS - 1 - x)

  private fun putCell(
    cells: MutableMap<Int, Int>,
    x: Int,
    y: Int,
    argb: Int,
    corner: CatHouseCorner,
  ) {
    if (x !in 0 until YARD_COLS || y !in 0 until YARD_ROWS) return
    val mx = mirrorX(x, corner)
    cells[y * YARD_COLS + mx] = argb
  }

  private fun drawWitheredYard(
    cells: MutableMap<Int, Int>,
    corner: CatHouseCorner,
  ) {
    val stubGroups = listOf(3, 9, 15, 22)
    for (baseX in stubGroups) {
      putCell(cells, baseX, 32, WITHERED_STUB, corner)
      putCell(cells, baseX + 1, 31, WITHERED_STEM, corner)
      putCell(cells, baseX + 1, 32, WITHERED_STUB, corner)
      putCell(cells, baseX + 2, 32, WITHERED_STUB, corner)
    }
    val ashCoords = listOf(
      5 to 29,
      12 to 27,
      19 to 30,
      25 to 28,
      30 to 32,
      44 to 32,
    )
    for ((x, y) in ashCoords) {
      putCell(cells, x, y, ASH_FLECK, corner)
    }
  }

  private fun drawStage1GardenAndFireflies(
    cells: MutableMap<Int, Int>,
    corner: CatHouseCorner,
    animFrame: Int,
  ) {
    val tuftBases = listOf(2, 8, 14, 22)
    for (bx in tuftBases) {
      putCell(cells, bx, 33, GRASS_DARK, corner)
      putCell(cells, bx + 1, 32, GRASS_LIGHT, corner)
      putCell(cells, bx + 1, 33, GRASS_DARK, corner)
      putCell(cells, bx + 2, 33, GRASS_DARK, corner)
    }

    // Small pixel flowers
    putCell(cells, 7, 31, FLOWER_YELLOW, corner)
    putCell(cells, 16, 31, FLOWER_PINK, corner)
    putCell(cells, 23, 31, FLOWER_YELLOW, corner)

    // Small path lantern (x = 18..20, y = 26..31)
    putCell(cells, 19, 26, OUTLINE, corner)
    putCell(cells, 18, 27, OUTLINE, corner)
    putCell(cells, 19, 27, LANTERN_CORE, corner)
    putCell(cells, 20, 27, OUTLINE, corner)
    putCell(cells, 19, 28, LANTERN_GLOW, corner)
    putCell(cells, 19, 29, POST_WOOD, corner)
    putCell(cells, 19, 30, POST_WOOD, corner)
    putCell(cells, 18, 31, POST_WOOD, corner)
    putCell(cells, 19, 31, POST_WOOD, corner)
    putCell(cells, 20, 31, POST_WOOD, corner)

    // Drifting fireflies (deterministic offset per animFrame)
    val phase = animFrame.mod(4)
    val dx = when (phase) {
      1 -> 1
      3 -> -1
      else -> 0
    }
    val dy = when (phase) {
      1, 2 -> -1
      else -> 0
    }
    val fireflies = listOf(8 to 19, 17 to 20, 26 to 20)
    fireflies.forEachIndexed { idx, (fx, fy) ->
      val color = if ((animFrame + idx) % 2 == 0) FIREFLY_GOLD else LANTERN_CORE
      putCell(cells, fx + dx, fy + dy, color, corner)
    }
  }

  private fun drawStage2TreeAndGramophone(
    cells: MutableMap<Int, Int>,
    corner: CatHouseCorner,
    isPlaying: Boolean,
    animFrame: Int,
  ) {
    // Blooming yard tree (x = 1..6, y = 14..30)
    for (y in 23..30) {
      putCell(cells, 3, y, TRUNK_BROWN, corner)
      putCell(cells, 4, y, TRUNK_BROWN, corner)
    }
    for (y in 16..22) {
      for (x in 1..6) {
        val isCornerCut = (y == 16 && (x == 1 || x == 6)) || (y == 22 && (x == 1 || x == 6))
        if (!isCornerCut) {
          val leafColor = if ((x + y) % 2 == 0) GRASS_DARK else GRASS_LIGHT
          putCell(cells, x, y, leafColor, corner)
        }
      }
    }
    putCell(cells, 3, 15, GRASS_LIGHT, corner)
    putCell(cells, 4, 15, GRASS_LIGHT, corner)
    putCell(cells, 2, 17, BLOSSOM_SOFT, corner)
    putCell(cells, 5, 18, BLOSSOM_BRIGHT, corner)
    putCell(cells, 3, 20, BLOSSOM_BRIGHT, corner)
    putCell(cells, 5, 21, BLOSSOM_SOFT, corner)

    // Terrace / yard gramophone (x = 10..15, y = 24..29)
    // Brass horn
    putCell(cells, 13, 24, GRAMO_BRASS, corner)
    putCell(cells, 14, 24, GRAMO_HORN, corner)
    putCell(cells, 12, 25, GRAMO_BRASS, corner)
    putCell(cells, 13, 25, GRAMO_HORN, corner)
    putCell(cells, 14, 25, GRAMO_BRASS, corner)
    putCell(cells, 13, 26, GRAMO_BRASS, corner)
    // Spinning platter
    for (x in 11..14) {
      putCell(cells, x, 27, PLATTER_DARK, corner)
    }
    val platterGlintX = if (isPlaying && animFrame.mod(2) == 1) 13 else 11
    putCell(cells, platterGlintX, 27, PLATTER_GLINT, corner)
    // Wooden cabinet base
    for (x in 10..15) {
      putCell(cells, x, 28, GRAMO_WOOD, corner)
      putCell(cells, x, 29, OUTLINE, corner)
    }
    putCell(cells, 12, 28, GRAMO_BRASS, corner)

    // Animated floating pixel music notes when playing
    if (isPlaying) {
      val step = animFrame.mod(3)
      val note1Y = 21 - step
      val note2Y = 18 - ((animFrame + 1).mod(3))
      // Note 1 (eighth-note cluster)
      putCell(cells, 11, note1Y, NOTE_CYAN, corner)
      putCell(cells, 12, note1Y, NOTE_CYAN, corner)
      putCell(cells, 12, note1Y + 1, NOTE_CYAN, corner)
      putCell(cells, 11, note1Y + 2, NOTE_CYAN, corner)
      // Note 2 (beamed high note)
      putCell(cells, 14, note2Y, NOTE_GOLD, corner)
      putCell(cells, 15, note2Y, NOTE_GOLD, corner)
      putCell(cells, 14, note2Y + 1, NOTE_GOLD, corner)
      putCell(cells, 15, note2Y + 1, NOTE_GOLD, corner)
      putCell(cells, 15, note2Y + 2, NOTE_GOLD, corner)
    }
  }

  private fun drawStage3CompanionAndStars(
    cells: MutableMap<Int, Int>,
    corner: CatHouseCorner,
    animFrame: Int,
  ) {
    // Small Flame Wisp / mini bird companion near campfire/path (x = 21..24, y = 22..25)
    val bobY = if (animFrame.mod(2) == 1) -1 else 0
    putCell(cells, 22, 23 + bobY, WISP_OUTER, corner)
    putCell(cells, 23, 23 + bobY, WISP_OUTER, corner)
    putCell(cells, 21, 24 + bobY, WISP_OUTER, corner)
    putCell(cells, 22, 24 + bobY, WISP_CORE, corner)
    putCell(cells, 23, 24 + bobY, WISP_ACCENT, corner)
    putCell(cells, 24, 24 + bobY, WISP_OUTER, corner)
    putCell(cells, 22, 25 + bobY, WISP_OUTER, corner)
    putCell(cells, 23, 25 + bobY, WISP_CORE, corner)

    // Twinkling stars in upper sky (y = 3)
    val starXs = listOf(2, 12, 22, 35, 50)
    starXs.forEachIndexed { idx, sx ->
      val color = if ((animFrame + idx) % 2 == 0) STAR_BRIGHT else STAR_DIM
      putCell(cells, sx, 3, color, corner)
    }
  }

  private fun drawStage4AuroraAndBeacon(
    cells: MutableMap<Int, Int>,
    corner: CatHouseCorner,
    animFrame: Int,
  ) {
    // Soft pixel aurora band across upper sky (y = 0..2)
    val bands = listOf(4..10, 14..20, 24..30, 34..40)
    for (range in bands) {
      for (x in range) {
        val colorTop = if ((x + animFrame) % 2 == 0) AURORA_TEAL else AURORA_LAVENDER
        val colorMid = if ((x + animFrame) % 2 == 0) AURORA_MINT else AURORA_TEAL
        putCell(cells, x, 0, colorTop, corner)
        putCell(cells, x, 1, colorMid, corner)
        if (x % 2 == 0) {
          putCell(cells, x, 2, AURORA_LAVENDER, corner)
        }
      }
    }

    // Floating rooftop crystal beacon glint above roof center (x = 40..42, y = 4..6)
    val coreColor = if (animFrame.mod(2) == 0) BEACON_CORE else HALO_PURE
    putCell(cells, 41, 4, BEACON_GOLD, corner)
    putCell(cells, 40, 5, BEACON_GOLD, corner)
    putCell(cells, 41, 5, coreColor, corner)
    putCell(cells, 42, 5, BEACON_GOLD, corner)
    putCell(cells, 41, 6, BEACON_GOLD, corner)
  }

  private fun drawStage5SkyLanternsAndFallingStars(
    cells: MutableMap<Int, Int>,
    corner: CatHouseCorner,
    animFrame: Int,
  ) {
    // Two rising sky lanterns drifting upward (disjoint from aurora y<=2 and tree y>=14)
    val drift = animFrame.mod(2)
    val lanterns = listOf(
      Triple(6, 7 - drift, SKY_LANTERN_BODY),
      Triple(25, 6 - drift, SKY_LANTERN_VIOLET),
    )
    for ((lx, ly, bodyColor) in lanterns) {
      putCell(cells, lx + 1, ly, OUTLINE, corner)
      putCell(cells, lx, ly + 1, bodyColor, corner)
      putCell(cells, lx + 1, ly + 1, LANTERN_CORE, corner)
      putCell(cells, lx + 2, ly + 1, bodyColor, corner)
      putCell(cells, lx, ly + 2, bodyColor, corner)
      putCell(cells, lx + 1, ly + 2, LANTERN_GLOW, corner)
      putCell(cells, lx + 2, ly + 2, bodyColor, corner)
      putCell(cells, lx + 1, ly + 3, OUTLINE, corner)
    }

    // Falling star pixels
    putCell(cells, 31, 4, FALLING_STAR_TAIL, corner)
    putCell(cells, 32, 4, STAR_BRIGHT, corner)
    putCell(cells, 33, 5, HALO_PURE, corner)
    putCell(cells, 45, 3, FALLING_STAR_TAIL, corner)
    putCell(cells, 46, 4, STAR_BRIGHT, corner)
    putCell(cells, 47, 4, HALO_PURE, corner)
  }

  private fun drawStage6SanctuaryHalo(
    cells: MutableMap<Int, Int>,
    corner: CatHouseCorner,
    animFrame: Int,
  ) {
    val sparkles = listOf(
      1 to 5,
      15 to 5,
      29 to 9,
      38 to 7,
      44 to 7,
      53 to 5,
      53 to 10,
      30 to 12,
      52 to 12,
    )
    sparkles.forEachIndexed { idx, (sx, sy) ->
      val color =
        when ((animFrame + idx) % 3) {
          0 -> HALO_PURE
          1 -> HALO_CYAN
          else -> HALO_CREAM
        }
      putCell(cells, sx, sy, color, corner)
    }
  }
}
