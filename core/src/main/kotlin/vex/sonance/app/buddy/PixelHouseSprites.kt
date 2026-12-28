package vex.sonance.app.buddy

/**
 * Shared 28x26 pixel-art Cat House sprite grid, 6 distinct streak-tier palettes,
 * an 11x12 pixel campfire pit, and a 9x11 pixel streak flame sprite.
 */
object PixelHouseSprites {
  const val HOUSE_COLS = 28
  const val HOUSE_ROWS = 26
  const val FLAME_COLS = 9
  const val FLAME_ROWS = 11
  const val CAMPFIRE_COLS = 11
  const val CAMPFIRE_ROWS = 12
  const val CAMPFIRE_FRAME_COUNT = 4
  const val SHIELD_COLS = 9
  const val SHIELD_ROWS = 10

  private const val RUINED_CRACK = 0xFF2A2C30.toInt()
  private const val RUINED_MOSS = 0xFF4F6D4A.toInt()

  data class ChimneyAnchor(
    val col: Int,
    val topRow: Int,
  )

  data class HouseColors(
    val outline: Int,
    val roof: Int,
    val roofShadow: Int,
    val wall: Int,
    val wallShadow: Int,
    val innerEar: Int,
    val glass: Int,
    val trim: Int,
    val chimneySmoke: Int,
    val highlight: Int,
  )

  private const val OUTLINE = 0xFF1C1A19.toInt()
  private const val SMOKE_SOFT = 0xFFD9DEE6.toInt()
  private const val SMOKE_WARM = 0xFFEDE4D8.toInt()
  private const val LEAF_GREEN = 0xFF2D936C.toInt()
  private const val LEAF_BRIGHT = 0xFF6EE7B7.toInt()
  private const val POT_TERRACOTTA = 0xFFC76B45.toInt()
  private const val LANTERN_GOLD = 0xFFFFD166.toInt()
  private const val LANTERN_CORE = 0xFFFFF3B0.toInt()
  private const val EMBER_ORANGE = 0xFFFF8A5B.toInt()
  private const val CRYSTAL_SPARK = 0xFF72EFDD.toInt()
  private const val CRYSTAL_GLOW = 0xFFC7F9CC.toInt()
  private const val GOLD_SPARK = 0xFFFFEA78.toInt()
  private const val GOLD_PURE = 0xFFFFFFFF.toInt()
  private const val RUBY = 0xFFE63946.toInt()
  private const val CELESTIAL_CYAN = 0xFF64DFDF.toInt()
  private const val CELESTIAL_LAVENDER = 0xFFE0AAFF.toInt()

  private val BASE_HOUSE_GRID = listOf(
    "............................",
    "............................",
    ".......O............O.......",
    "......OIO..........OIO......",
    "...OOORROOOOOOOOOOORRO......",
    "...OKORRRRRRRRRRRRRRRRO.....",
    "..OOKORRRRRRRRRRRRRRRRROO...",
    ".OORRRRRRRRRRRRRRRRRRRRROO..",
    "ORRRRRRRRRRRRRRRRRRRRRRRRRRO",
    "ODDDDDDDDDDDDDDDDDDDDDDDDDDO",
    "..OWWWWWWWWWWWWWWWWWWWWWWO..",
    "..OSSSSSSWWWKGGKWWWSSSSSSO..",
    "..OWWWWWWKKKKKKKKKKWWWWWWO..",
    "..OWWWWWWK........KWWWWWWO..",
    "..OWWWWWK..........KWWWWWO..",
    "..OSSSSSK..........KSSSSSO..",
    "..OWWWWWK..........KWWWWWO..",
    "..OWWWWWK..........KWWWWWO..",
    "..OSSSSSK..........KSSSSSO..",
    "..OWWWWWK..........KWWWWWO..",
    "..OWWWWWK..........KWWWWWO..",
    "..OSSSSSK..........KSSSSSO..",
    "..OWWWWWK..........KWWWWWO..",
    "..OWWWWWK..........KWWWWWO..",
    "..OSSSSSK..........KSSSSSO..",
    ".OOOOOOOOOOOOOOOOOOOOOOOOOO.",
  )

  private val TEAHOUSE_GRID = listOf(
    "............................",
    ".............OO.............",
    "..........OOOIIOOO..........",
    ".......OORRRRRRRRRROO.......",
    "..OO.OORRRRRRRRRRRRRROO.....",
    "..OKODDDDDDDDDDDDDDDDDDO....",
    "..OKOWWWWWKKKKKKKKWWWWWO....",
    "..OOKORRRRRRRRRRRRRRROO.OO..",
    ".OORRRRRRRRRRRRRRRRRRRRRROO.",
    "ODDDDDDDDDDDDDDDDDDDDDDDDDDO",
    "..OWWWWWWWWWWWWWWWWWWWWWWO..",
    "..OKKWWKWWKWWWWWWKWWKWWKKO..",
    "..OWWWWWWKKKKKKKKKKWWWWWWO..",
    "..OWWKWWKKKKKKKKKKKKWWKWWO..",
    "..OWWKWWK..........KWWKWWO..",
    "..OSSKSSK..........KSSKSSO..",
    "..OWWKWWK..........KWWKWWO..",
    "..OWWKWWK..........KWWKWWO..",
    "..OSSKSSK..........KSSKSSO..",
    "..OWWKWWK..........KWWKWWO..",
    "..OWWKWWK..........KWWKWWO..",
    "..OSSKSSK..........KSSKSSO..",
    "..OWWKWWK..........KWWKWWO..",
    "..OWWKWWK..........KWWKWWO..",
    "..OKKKKKKKWWWWWWWWKKKKKKKO..",
    ".OOOOOOOOOOOOOOOOOOOOOOOOOO.",
  )

  private val OBSERVATORY_GRID = listOf(
    "............................",
    ".......OO.........OO........",
    "......OIOOOOOOOOOIO..OKKO...",
    ".....OORRRRRRRRRRRROOKKO....",
    "....ORRRRRDRRRRDRRRRRKO.....",
    "...ORRRRRRDRRRRDRRRRRRRO....",
    "..ORRRRRRRDRRRRDRRRRRRRRO...",
    ".ORRRRRRRRDRRRRDRRRRRRRRRO..",
    "ODDDDDDDDDDDDDDDDDDDDDDDDDO.",
    ".OKKKKKKKKKKKKKKKKKKKKKKKKO.",
    "..OWWWWWWWWWWWWWWWWWWWWWWO..",
    "..OWWWWWWWKKKKKKKKWWWWWWWO..",
    "..OWWWOGOWKKKKKKKKWOGOWWWO..",
    "..OWWWWWWWKKKKKKKKWWWWWWWO..",
    "..OWWWWWK..........KWWWWWO..",
    "..OSSSSSK..........KSSSSSO..",
    "..OWWWWWK..........KWWWWWO..",
    "..OWWWWWK..........KWWWWWO..",
    "..OSSSSSK..........KSSSSSO..",
    "..OWWWWWK..........KWWWWWO..",
    "..OWWWWWK..........KWWWWWO..",
    "..OSSSSSK..........KSSSSSO..",
    "..OWWWWWK..........KWWWWWO..",
    "..OWWWWWK..........KWWWWWO..",
    "..OSSSSSKWWWWWWWWWWKSSSSSO..",
    ".OOOOOOOOOOOOOOOOOOOOOOOOOO.",
  )

  private val GARDEN_LOFT_GRID = listOf(
    "............................",
    ".......O............O.......",
    "......OIO..OOOOOO..OIOOKKO..",
    ".....ORKROORRRRRROORKROKKO..",
    "....ORGGKRRRRKKRRRRKGGROKO..",
    "...ORGGGKRRRRKKRRRRKGGGRO...",
    "..ORGGGGKRRRRKKRRRRKGGGGRO..",
    ".OKKKKKKKKKKKKKKKKKKKKKKKKO.",
    "..OKGGKGGKGGKKKKGGKGGKGGKO..",
    "..OKGGKGGKGGKKKKGGKGGKGGKO..",
    "..OKKKKKKKKKKKKKKKKKKKKKKO..",
    "..OWWGGKWWWWKKKKWWWWKGGWWO..",
    "..OWWGGKWWKKKKKKKKWWKGGWWO..",
    "..OWWKKKKKKKKKKKKKKKKKKWWO..",
    "..OWWGGWK..........KWGGWWO..",
    "..OWWGGWK..........KWGGWWO..",
    "..OWWGGWK..........KWGGWWO..",
    "..OWWGGWK..........KWGGWWO..",
    "..OSSSSSK..........KSSSSSO..",
    "..OWWWWWK..........KWWWWWO..",
    "..OWWWWWK..........KWWWWWO..",
    "..OSSSSSK..........KSSSSSO..",
    "..OWWWWWK..........KWWWWWO..",
    "..OWWWWWK..........KWWWWWO..",
    "..OSSSSSKWWKKKKKKWWKSSSSSO..",
    ".OOOOOOOOOOOOOOOOOOOOOOOOOO.",
  )

  private val CASTLE_GRID = listOf(
    "..OO....................OO..",
    ".OIIO....OO......OO....OIIO.",
    ".ORRO....OIOOOOOOIO....ORRO.",
    "ORRRROOKKOORRRRRRRO...ORRRRO",
    "ODDDDOOKORRRRRRRRRRO..ODDDDO",
    ".OWWO.OORRRRRRRRRRRROO.OWWO.",
    ".OSSO.ODDDDDDDDDDDDDDO.OSSO.",
    ".OWWO.OWWKWWKGGKWWKWWO.OWWO.",
    ".OWWOKOWWWWWKKKKWWWWWOKOWWO.",
    ".OKKKKWWWWWWWWWWWWWWWWKKKKO.",
    ".OWWWWWWWWWWWWWWWWWWWWWWWWO.",
    ".OWOGOWWWWWWKGGKWWWWWWOGOWO.",
    ".OWWWWWWWKKKKKKKKKKWWWWWWWO.",
    ".OSSSSSSSKWWWWWWWWKSSSSSSSO.",
    ".OWWWWWWK..........KWWWWWWO.",
    ".OSSSSSSK..........KSSSSSSO.",
    ".OWWWWWWK..........KWWWWWWO.",
    ".OWWWWWWK..........KWWWWWWO.",
    ".OSSSSSSK..........KSSSSSSO.",
    ".OWWWWWWK..........KWWWWWWO.",
    ".OWWWWWWK..........KWWWWWWO.",
    ".OSSSSSSK..........KSSSSSSO.",
    ".OWWWWWWK..........KWWWWWWO.",
    ".OWWWWWWK..........KWWWWWWO.",
    ".OKKKKKKKWWWWWWWWWWKKKKKKKO.",
    "OOOOOOOOOOOOOOOOOOOOOOOOOOOO",
  )

  private val PALACE_GRID = listOf(
    ".OO..........OO..........OO.",
    ".OIIO.......OIIO.......OIIO.",
    ".ORRO......OORROO......ORRO.",
    "ORRRRO....ORRRRRRO...OKKRRRO",
    "ODDDDO...ORRRRRRRRO..OKDDDDO",
    "OWGGWO..ODDDDDDDDDDO..OWGGWO",
    ".OWWO.OORRRRRRRRRRRROO.OWWO.",
    ".OKKOORRRRRKKKKKKKKRRROOKKO.",
    ".OWOODDDDDDDDDDDDDDDDDDOOWO.",
    "OKKKWWOGOWWWKGGKWWWOGOWWKKKO",
    "OWWWWWWWWWKKKKKKKKWWWWWWWWWO",
    "OSOKGOKWWKKKKKKKKKKWWKOGOKSO",
    "OWWWWWWWKKKKKKKKKKKKWWWWWWWO",
    "OKKKKKKKKWWWWWWWWWWKKKKKKKKO",
    ".OWWWWKWK..........KWKWWWWO.",
    ".OSSSSKWK..........KWKSSSSO.",
    ".OWOGOKWK..........KWKOGOWO.",
    ".OWWWWKWK..........KWKWWWWO.",
    ".OSSSSKWK..........KWKSSSSO.",
    ".OWWWWKWK..........KWKWWWWO.",
    ".OWOGOKWK..........KWKOGOWO.",
    ".OSSSSKWK..........KWKSSSSO.",
    ".OWWWWKWK..........KWKWWWWO.",
    ".OKKKKKWK..........KWKKKKKO.",
    ".OKKKKKKKWWWWWWWWWWKKKKKKKO.",
    "OOOOOOOOOOOOOOOOOOOOOOOOOOOO",
  )

  private val FLAME_GRID = listOf(
    "....O....",
    "...OFO...",
    "...OFO...",
    "..OFFFO..",
    "..OFCCO..",
    ".OFFCCFO.",
    ".OFCCFFO.",
    ".OFCCCCO.",
    "..OCCCFO.",
    "..OFFFO..",
    "...OOO...",
  )

  private val CAMPFIRE_FRAMES = listOf(
    listOf(
      ".....S.....",
      "....OFO....",
      "...OFO.S...",
      "...OFFFO...",
      "..OFFCFO...",
      "..OFCCFFO..",
      ".OOFCCFFOO.",
      ".OFCCCCFFO.",
      ".OLLEEELLO.",
      "OLLOOWWOLLO",
      "OBBBBBBBBBO",
      "..OOOOOOO..",
    ),
    listOf(
      "..S........",
      "...OFO.....",
      "...OFFO..S.",
      "..OFFFOO...",
      "..OFCCFFO..",
      ".OFFCCCFO..",
      ".OOFCCFFOO.",
      ".OFFCCCCFO.",
      ".OLLEEELLO.",
      "OLLOOWWOLLO",
      "OBBBBBBBBBO",
      "..OOOOOOO..",
    ),
    listOf(
      ".......S...",
      ".....OFO...",
      ".S..OFO....",
      "...OFFFO...",
      "..OFCCFO...",
      "..OFFCCFO..",
      ".OOFCCFFOO.",
      ".OFCCCCFFO.",
      ".OLLEEELLO.",
      "OLLOOWWOLLO",
      "OBBBBBBBBBO",
      "..OOOOOOO..",
    ),
    listOf(
      "....S......",
      "....OFFO...",
      "...OFO..S..",
      "..OOFFFO...",
      "..OFFCCFO..",
      "..OFCCCFO..",
      ".OOFFCCFOO.",
      ".OFFCCCFFO.",
      ".OLLEEELLO.",
      "OLLOOWWOLLO",
      "OBBBBBBBBBO",
      "..OOOOOOO..",
    ),
  )

  private val CAMPFIRE_UNLIT_GRID = listOf(
    "...........",
    "...........",
    "...........",
    "...........",
    "...........",
    "...........",
    "...........",
    "....OOO....",
    ".OOLAAALOO.",
    "OLLOOWWOLLO",
    "OBBBBBBBBBO",
    "..OOOOOOO..",
  )

  private val SHIELD_GRID = listOf(
    "..OOOOO..",
    ".OPHHHPO.",
    "OPPHAHPPO",
    "OPPAHAPPO",
    "OPPAHAPPO",
    "OPPHAHPPO",
    ".OPAAAPO.",
    "..OPPPO..",
    "...OPO...",
    "....O....",
  )

  init {
    for ((style, grid) in listOf(
      CatHouseStyle.COTTAGE to BASE_HOUSE_GRID,
      CatHouseStyle.TEAHOUSE to TEAHOUSE_GRID,
      CatHouseStyle.OBSERVATORY to OBSERVATORY_GRID,
      CatHouseStyle.GARDEN_LOFT to GARDEN_LOFT_GRID,
      CatHouseStyle.CASTLE to CASTLE_GRID,
      CatHouseStyle.PALACE to PALACE_GRID,
    )) {
      require(grid.size == HOUSE_ROWS) { "Expected $HOUSE_ROWS rows for $style" }
      grid.forEachIndexed { y, row ->
        require(row.length == HOUSE_COLS) {
          "House $style row $y had length ${row.length}, expected $HOUSE_COLS"
        }
      }
    }
    require(FLAME_GRID.size == FLAME_ROWS) { "Expected $FLAME_ROWS flame rows" }
    FLAME_GRID.forEachIndexed { y, row ->
      require(row.length == FLAME_COLS) { "Flame row $y had length ${row.length}, expected $FLAME_COLS" }
    }
    for (frame in CAMPFIRE_FRAMES + listOf(CAMPFIRE_UNLIT_GRID)) {
      require(frame.size == CAMPFIRE_ROWS) { "Expected $CAMPFIRE_ROWS campfire rows" }
      frame.forEachIndexed { y, row ->
        require(row.length == CAMPFIRE_COLS) {
          "Campfire row $y had length ${row.length}, expected $CAMPFIRE_COLS"
        }
      }
    }
    require(SHIELD_GRID.size == SHIELD_ROWS) { "Expected $SHIELD_ROWS shield rows" }
    SHIELD_GRID.forEachIndexed { y, row ->
      require(row.length == SHIELD_COLS) {
        "Shield row $y had length ${row.length}, expected $SHIELD_COLS"
      }
    }
  }

  fun baseGrid(): List<String> = BASE_HOUSE_GRID

  fun gridFor(style: CatHouseStyle): List<String> =
    when (style) {
      CatHouseStyle.COTTAGE -> BASE_HOUSE_GRID
      CatHouseStyle.TEAHOUSE -> TEAHOUSE_GRID
      CatHouseStyle.OBSERVATORY -> OBSERVATORY_GRID
      CatHouseStyle.GARDEN_LOFT -> GARDEN_LOFT_GRID
      CatHouseStyle.CASTLE -> CASTLE_GRID
      CatHouseStyle.PALACE -> PALACE_GRID
    }

  fun chimneyAnchorFor(style: CatHouseStyle): ChimneyAnchor =
    when (style) {
      CatHouseStyle.COTTAGE -> ChimneyAnchor(col = 4, topRow = 4)
      CatHouseStyle.TEAHOUSE -> ChimneyAnchor(col = 3, topRow = 4)
      CatHouseStyle.OBSERVATORY -> ChimneyAnchor(col = 22, topRow = 2)
      CatHouseStyle.GARDEN_LOFT -> ChimneyAnchor(col = 23, topRow = 2)
      CatHouseStyle.CASTLE -> ChimneyAnchor(col = 7, topRow = 3)
      CatHouseStyle.PALACE -> ChimneyAnchor(col = 22, topRow = 3)
    }

  fun flameGrid(): List<String> = FLAME_GRID

  fun campfireGrid(isLit: Boolean, frame: Int): List<String> =
    if (!isLit) CAMPFIRE_UNLIT_GRID
    else CAMPFIRE_FRAMES[frame.mod(CAMPFIRE_FRAMES.size)]

  fun shieldGrid(): List<String> = SHIELD_GRID

  fun colorsFor(tier: CatHouseTier): HouseColors =
    when (tier) {
      CatHouseTier.WOOD ->
        HouseColors(
          outline = OUTLINE,
          roof = 0xFFB06D3B.toInt(),
          roofShadow = 0xFF824B24.toInt(),
          wall = 0xFFEED3B0.toInt(),
          wallShadow = 0xFFD4B084.toInt(),
          innerEar = 0xFFF2A08D.toInt(),
          glass = 0xFF9CD0E8.toInt(),
          trim = 0xFF6B4226.toInt(),
          chimneySmoke = SMOKE_WARM,
          highlight = 0xFFFFE6C2.toInt(),
        )
      CatHouseTier.LANTERN ->
        HouseColors(
          outline = OUTLINE,
          roof = 0xFF1F7A6E.toInt(),
          roofShadow = 0xFF14544C.toInt(),
          wall = 0xFFF7EBD2.toInt(),
          wallShadow = 0xFFE0CFA8.toInt(),
          innerEar = 0xFFFFB27D.toInt(),
          glass = LANTERN_GOLD,
          trim = 0xFF7A3428.toInt(),
          chimneySmoke = SMOKE_WARM,
          highlight = LANTERN_CORE,
        )
      CatHouseTier.BRICK ->
        HouseColors(
          outline = OUTLINE,
          roof = 0xFF2B4C8C.toInt(),
          roofShadow = 0xFF1B3363.toInt(),
          wall = 0xFFC95B49.toInt(),
          wallShadow = 0xFF9E3F31.toInt(),
          innerEar = 0xFFFFC168.toInt(),
          glass = LANTERN_GOLD,
          trim = 0xFFD4A03E.toInt(),
          chimneySmoke = SMOKE_SOFT,
          highlight = LANTERN_CORE,
        )
      CatHouseTier.CRYSTAL ->
        HouseColors(
          outline = OUTLINE,
          roof = 0xFF2EC4B6.toInt(),
          roofShadow = 0xFF1A948A.toInt(),
          wall = 0xFFEEF6FA.toInt(),
          wallShadow = 0xFFCBE0EC.toInt(),
          innerEar = CRYSTAL_SPARK,
          glass = 0xFF9BF6FF.toInt(),
          trim = 0xFF247A65.toInt(),
          chimneySmoke = CRYSTAL_GLOW,
          highlight = CRYSTAL_SPARK,
        )
      CatHouseTier.GOLD ->
        HouseColors(
          outline = OUTLINE,
          roof = 0xFFB81D3A.toInt(),
          roofShadow = 0xFF821127.toInt(),
          wall = 0xFFFFEBAD.toInt(),
          wallShadow = 0xFFE5C468.toInt(),
          innerEar = GOLD_SPARK,
          glass = 0xFF56CCF2.toInt(),
          trim = 0xFFFFC300.toInt(),
          chimneySmoke = GOLD_SPARK,
          highlight = GOLD_PURE,
        )
      CatHouseTier.CELESTIAL ->
        HouseColors(
          outline = OUTLINE,
          roof = 0xFF6930C3.toInt(),
          roofShadow = 0xFF481C8F.toInt(),
          wall = 0xFFF2EBFF.toInt(),
          wallShadow = 0xFFD4C2F7.toInt(),
          innerEar = CELESTIAL_CYAN,
          glass = CELESTIAL_CYAN,
          trim = 0xFFFFD60A.toInt(),
          chimneySmoke = CELESTIAL_LAVENDER,
          highlight = GOLD_PURE,
        )
    }

  fun flameColorsFor(tier: CatHouseTier): Pair<Int, Int> =
    when (tier) {
      CatHouseTier.WOOD -> 0xFFFB8C4C.toInt() to 0xFFFFD180.toInt()
      CatHouseTier.LANTERN -> 0xFFFF7A2F.toInt() to 0xFFFFDF73.toInt()
      CatHouseTier.BRICK -> 0xFFFF5722.toInt() to 0xFFFFC107.toInt()
      CatHouseTier.CRYSTAL -> 0xFF00B4D8.toInt() to 0xFF90F1EF.toInt()
      CatHouseTier.GOLD -> 0xFFF5B700.toInt() to 0xFFFFF59D.toInt()
      CatHouseTier.CELESTIAL -> 0xFF9D4EDD.toInt() to 0xFF64DFDF.toInt()
    }

  fun flameColorsForEvo(stage: FlameEvoStage): Pair<Int, Int> =
    when (stage) {
      FlameEvoStage.STAGE_0 -> 0xFFFB8C4C.toInt() to 0xFFFFD180.toInt()
      FlameEvoStage.STAGE_1 -> 0xFFFF7A2F.toInt() to 0xFFFFDF73.toInt()
      FlameEvoStage.STAGE_2 -> 0xFFFF5722.toInt() to 0xFFFFC107.toInt()
      FlameEvoStage.STAGE_3 -> 0xFF00B4D8.toInt() to 0xFF90F1EF.toInt()
      FlameEvoStage.STAGE_4 -> 0xFFF5B700.toInt() to 0xFFFFF59D.toInt()
      FlameEvoStage.STAGE_5 -> 0xFF9D4EDD.toInt() to 0xFF64DFDF.toInt()
      FlameEvoStage.STAGE_6 -> 0xFF38BDF8.toInt() to 0xFFFFF8D6.toInt()
    }

  fun ruinedColorsFor(tier: CatHouseTier): HouseColors {
    val base = colorsFor(tier)
    return HouseColors(
      outline = base.outline,
      roof = desaturateToColdSlate(base.roof, darkenFactor = 0.72f),
      roofShadow = desaturateToColdSlate(base.roofShadow, darkenFactor = 0.68f),
      wall = desaturateToColdSlate(base.wall, darkenFactor = 0.74f),
      wallShadow = desaturateToColdSlate(base.wallShadow, darkenFactor = 0.68f),
      innerEar = desaturateToColdSlate(base.innerEar, darkenFactor = 0.70f),
      glass = desaturateToColdSlate(base.glass, darkenFactor = 0.56f),
      trim = desaturateToColdSlate(base.trim, darkenFactor = 0.68f),
      chimneySmoke = 0xFF6E7580.toInt(),
      highlight = desaturateToColdSlate(base.highlight, darkenFactor = 0.64f),
    )
  }

  fun ruinedCrackCellsFor(style: CatHouseStyle): List<PixelCatSprites.PixelCell> {
    val grid = gridFor(style)
    val candidates = listOf(
      // Roof diagonal cracks
      PixelCatSprites.PixelCell(7, 6, RUINED_CRACK),
      PixelCatSprites.PixelCell(8, 7, RUINED_CRACK),
      PixelCatSprites.PixelCell(8, 8, RUINED_CRACK),
      PixelCatSprites.PixelCell(9, 9, RUINED_CRACK),
      PixelCatSprites.PixelCell(19, 5, RUINED_CRACK),
      PixelCatSprites.PixelCell(18, 6, RUINED_CRACK),
      PixelCatSprites.PixelCell(18, 7, RUINED_CRACK),
      PixelCatSprites.PixelCell(17, 8, RUINED_CRACK),
      // Upper wall crack above doorway
      PixelCatSprites.PixelCell(12, 11, RUINED_CRACK),
      PixelCatSprites.PixelCell(13, 12, RUINED_CRACK),
      PixelCatSprites.PixelCell(14, 12, RUINED_CRACK),
      // Left and right wall cracks
      PixelCatSprites.PixelCell(4, 14, RUINED_CRACK),
      PixelCatSprites.PixelCell(5, 15, RUINED_CRACK),
      PixelCatSprites.PixelCell(5, 16, RUINED_CRACK),
      PixelCatSprites.PixelCell(6, 17, RUINED_CRACK),
      PixelCatSprites.PixelCell(23, 15, RUINED_CRACK),
      PixelCatSprites.PixelCell(22, 16, RUINED_CRACK),
      PixelCatSprites.PixelCell(22, 17, RUINED_CRACK),
      PixelCatSprites.PixelCell(21, 18, RUINED_CRACK),
      // Moss patches along eaves and damp foundation
      PixelCatSprites.PixelCell(6, 8, RUINED_MOSS),
      PixelCatSprites.PixelCell(7, 8, RUINED_MOSS),
      PixelCatSprites.PixelCell(20, 8, RUINED_MOSS),
      PixelCatSprites.PixelCell(21, 9, RUINED_MOSS),
      PixelCatSprites.PixelCell(3, 22, RUINED_MOSS),
      PixelCatSprites.PixelCell(4, 23, RUINED_MOSS),
      PixelCatSprites.PixelCell(23, 21, RUINED_MOSS),
      PixelCatSprites.PixelCell(24, 22, RUINED_MOSS),
      PixelCatSprites.PixelCell(23, 23, RUINED_MOSS),
    )
    return candidates.filter { cell ->
      cell.x in 0 until HOUSE_COLS &&
        cell.y in 0 until HOUSE_ROWS &&
        !isInDoorwayVoid(cell.x, cell.y) &&
        grid[cell.y][cell.x] != '.'
    }
  }

  fun isInDoorwayVoid(x: Int, y: Int): Boolean =
    x in 9..18 && y in 14..23

  private fun desaturateToColdSlate(argb: Int, darkenFactor: Float): Int {
    val alpha = (argb ushr 24) and 0xFF
    val r = (argb ushr 16) and 0xFF
    val g = (argb ushr 8) and 0xFF
    val b = argb and 0xFF
    val luma = 0.299f * r + 0.587f * g + 0.114f * b
    val slateR = luma * 0.86f
    val slateG = luma * 0.90f
    val slateB = luma * 1.00f
    val mix = 0.88f
    val outR = ((r * (1f - mix) + slateR * mix) * darkenFactor).toInt().coerceIn(28, 172)
    val outG = ((g * (1f - mix) + slateG * mix) * darkenFactor).toInt().coerceIn(30, 178)
    val outB = ((b * (1f - mix) + slateB * mix) * darkenFactor).toInt().coerceIn(34, 190)
    return (alpha shl 24) or (outR shl 16) or (outG shl 8) or outB
  }

  fun unlitFlameColors(): Pair<Int, Int> = 0xFF6E7580.toInt() to 0xFF9EA5B0.toInt()

  fun decorativeCellsFor(
    tier: CatHouseTier,
    style: CatHouseStyle = CatHouseStyle.COTTAGE,
  ): List<PixelCatSprites.PixelCell> {
    val c = colorsFor(tier)
    val cells = mutableListOf<PixelCatSprites.PixelCell>()

    if (tier >= CatHouseTier.LANTERN) {
      if (style == CatHouseStyle.TEAHOUSE) {
        cells += PixelCatSprites.PixelCell(13, 1, LANTERN_GOLD)
        cells += PixelCatSprites.PixelCell(14, 1, LANTERN_CORE)
      }
      // Glowing porch lantern + doorstep welcome mat
      cells += PixelCatSprites.PixelCell(21, 15, OUTLINE)
      cells += PixelCatSprites.PixelCell(22, 15, OUTLINE)
      cells += PixelCatSprites.PixelCell(21, 16, LANTERN_GOLD)
      cells += PixelCatSprites.PixelCell(22, 16, LANTERN_CORE)
      cells += PixelCatSprites.PixelCell(21, 17, LANTERN_GOLD)
      cells += PixelCatSprites.PixelCell(22, 17, LANTERN_GOLD)
      cells += PixelCatSprites.PixelCell(21, 18, OUTLINE)
      cells += PixelCatSprites.PixelCell(22, 18, OUTLINE)
      for (x in 10..17) {
        cells += PixelCatSprites.PixelCell(x, 25, c.roof)
      }
    }

    if (tier >= CatHouseTier.BRICK) {
      // Lush potted green plant on the left porch wall
      cells += PixelCatSprites.PixelCell(4, 20, LEAF_BRIGHT)
      cells += PixelCatSprites.PixelCell(6, 20, LEAF_GREEN)
      cells += PixelCatSprites.PixelCell(5, 21, LEAF_GREEN)
      cells += PixelCatSprites.PixelCell(4, 22, POT_TERRACOTTA)
      cells += PixelCatSprites.PixelCell(5, 22, POT_TERRACOTTA)
      cells += PixelCatSprites.PixelCell(6, 22, POT_TERRACOTTA)
      cells += PixelCatSprites.PixelCell(4, 23, POT_TERRACOTTA)
      cells += PixelCatSprites.PixelCell(5, 23, OUTLINE)
      cells += PixelCatSprites.PixelCell(6, 23, POT_TERRACOTTA)
    }

    if (tier >= CatHouseTier.CRYSTAL) {
      // Floating crystal sparkles + rooftop botanical blossoms
      cells += PixelCatSprites.PixelCell(1, 3, c.highlight)
      cells += PixelCatSprites.PixelCell(14, 1, c.highlight)
      cells += PixelCatSprites.PixelCell(25, 2, CRYSTAL_GLOW)
      cells += PixelCatSprites.PixelCell(26, 6, c.highlight)
    }

    if (tier >= CatHouseTier.GOLD) {
      // Shimmering royal gold highlights & ruby gem crest glints
      cells += PixelCatSprites.PixelCell(7, 1, GOLD_SPARK)
      cells += PixelCatSprites.PixelCell(20, 1, GOLD_SPARK)
      cells += PixelCatSprites.PixelCell(2, 1, GOLD_PURE)
      cells += PixelCatSprites.PixelCell(26, 3, GOLD_PURE)
      cells += PixelCatSprites.PixelCell(13, 12, RUBY)
      cells += PixelCatSprites.PixelCell(14, 12, RUBY)
    }

    if (tier == CatHouseTier.CELESTIAL) {
      // Celestial crown starlight aura & radiant arch gems
      cells += PixelCatSprites.PixelCell(13, 0, GOLD_PURE)
      cells += PixelCatSprites.PixelCell(14, 0, GOLD_SPARK)
      cells += PixelCatSprites.PixelCell(0, 2, CELESTIAL_CYAN)
      cells += PixelCatSprites.PixelCell(27, 2, CELESTIAL_CYAN)
      cells += PixelCatSprites.PixelCell(12, 11, CELESTIAL_CYAN)
      cells += PixelCatSprites.PixelCell(15, 11, CELESTIAL_CYAN)
      cells += PixelCatSprites.PixelCell(13, 12, GOLD_SPARK)
      cells += PixelCatSprites.PixelCell(14, 12, GOLD_SPARK)
    }

    return cells
  }
}
