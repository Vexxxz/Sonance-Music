package vex.sonance.app.buddy

/**
 * Shared 24x24 pixel-art sprite matrices and layered prop overlays for the Desk Buddy cat.
 *
 * Grid tokens:
 * - `.`: transparent
 * - `O`: outline (`#1C1A19`)
 * - `P`: primary coat
 * - `S`: tabby stripe / shadow coat
 * - `W`: cream muzzle / chest / paw-sock highlight
 * - `E`: inner ear / mouth accent
 * - `N`: eye / nose ink (`#181615`)
 * - `B`: eye sparkle (`#FFFFFF`)
 */
object PixelCatSprites {
  const val GRID_SIZE = 24
  const val EXTENDED_COLS = 32

  data class PixelCell(
    val x: Int,
    val y: Int,
    val argb: Int,
  )

  data class PoseAnchor(
    val headYOffset: Int,
    val eyeYOffset: Int,
    val neckYOffset: Int,
    val isSleeping: Boolean = false,
    val headXOffset: Int = 0,
  )

  // Prop hex tokens
  private const val PROP_OUTLINE = 0xFF1C1A19.toInt()
  private const val GOLD_BASE = 0xFFF4C430.toInt()
  private const val GOLD_HIGHLIGHT = 0xFFFFE678.toInt()
  private const val RUBY_ACCENT = 0xFFE84A5F.toInt()
  private const val BEANIE_RED = 0xFFD94F4F.toInt()
  private const val BEANIE_HIGHLIGHT = 0xFFF4B4B4.toInt()
  private const val CREAM_WHITE = 0xFFF5F2EB.toInt()
  private const val HEADPHONE_SLATE = 0xFF2B2D42.toInt()
  private const val HEADPHONE_METAL = 0xFF8D99AE.toInt()
  private const val HEADPHONE_ACCENT = 0xFFE86A54.toInt()
  private const val NIGHTCAP_INDIGO = 0xFF3D5A80.toInt()
  private const val NIGHTCAP_TRIM = 0xFF98C1D9.toInt()
  private const val SHADES_LENS = 0xFF141519.toInt()
  private const val SHADES_GLINT = 0xFF4EA8DE.toInt()
  private const val COLLAR_RED = 0xFFD64550.toInt()
  private const val SCARF_TEAL = 0xFF2A9D8F.toInt()
  private const val SCARF_STRIPE = 0xFFE9C46A.toInt()
  private const val COFFEE_STEAM = 0xFFE5E7EB.toInt()
  private const val COFFEE_LIQUID = 0xFFC9A66B.toInt()
  private const val VINYL_BLACK = 0xFF1F2024.toInt()
  private const val VINYL_GROOVE = 0xFF3D4047.toInt()
  private const val CALICO_ORANGE = 0xFFDD8A16.toInt()
  private const val CALICO_CHARCOAL = 0xFF292B30.toInt()
  private const val CALICO_PINK = 0xFFFF8599.toInt()
  private const val CALICO_SHADOW = 0xFFC8BEB3.toInt()
  private const val RIBBON_PINK = 0xFFF2789F.toInt()
  private const val RIBBON_LIGHT = 0xFFFFB4CC.toInt()
  private const val WIZARD_PURPLE = 0xFF5E3A87.toInt()
  private const val WIZARD_TRIM = 0xFF8358B5.toInt()
  private const val SPECS_FRAME = 0xFFD9A441.toInt()
  private const val SPECS_GLASS = 0xFFB8E1FF.toInt()
  private const val BOWTIE_CRIMSON = 0xFFC93B4B.toInt()
  private const val HEART_GOLD_CHAIN = 0xFFE6B84C.toInt()
  private const val YARN_CORAL = 0xFFEB6B7F.toInt()
  private const val YARN_HIGHLIGHT = 0xFFFFAEBA.toInt()
  private const val HEART_PINK = 0xFFFF5D73.toInt()
  private const val HEART_GLINT = 0xFFFFC2CC.toInt()
  private const val COZY_BED_FILL = 0xFFD27642.toInt()
  private const val COZY_BED_HIGHLIGHT = 0xFFEFA568.toInt()
  private const val COZY_BED_SHADOW = 0xFF9C4E27.toInt()

  private val IDLE_SIT_FRAME = listOf(
    "........................",
    "........................",
    "...............OOO......",
    "......OOO.....OSSSO.....",
    ".....OEEEPO..OSPPPSO....",
    ".....OEEEEPOOSSPPPPO....",
    ".....OEEEEPPSPSPPPPPPO..",
    "....OPPPPPPPSPSPPPPPPO..",
    "....OPPPPPPPPPPPPPPPPO..",
    "....OPPPPNBPPPPPNBPPPO..",
    "....OPPPPNNPPPPPNNPPPOOO",
    "....OSSPPPWWWNNWWWWWWOO.",
    ".OOO.OPPPPWWWWWWWWWWOOO.",
    ".OSSPO.OPPPWWWWWWWWOO...",
    ".OPPPO.OPPPWWWWWWWWWPO..",
    ".OSSPO.OSSPPWWWWWWWWPO..",
    "..OPPO.OPPPPWWWWWWWWPO..",
    "..OSSOOPPPPPWWWWWWWWPO..",
    "...OPPPPPSSPPWWWWWWWPO..",
    "...OPPPPPPPPPWWWWWWWPO..",
    "....OPPPOPPPOPPPOPPPPO..",
    "....OWWOOWWOOWWWOOWWOO..",
    ".....OO..OO..OOO..OO....",
    "........................",
  )

  private val WALK_1_FRAME = listOf(
    "........................",
    "........................",
    "...............OOO......",
    "......OOO.....OSSSO.....",
    ".....OEEEPO..OSPPPSO....",
    ".....OEEEEPOOSSPPPPO....",
    ".....OEEEEPPSPSPPPPPPO..",
    "....OPPPPPPPSPSPPPPPPO..",
    "....OPPPPPPPPPPPPPPPPO..",
    "....OPPPPNBPPPPPNBPPPO..",
    "....OPPPPNNPPPPPNNPPPOOO",
    ".OOO.OSSPPPWWWNNWWWWWWOO",
    "OSSPOOPPPPWWWWWWWWWWOOO.",
    "OPPPO..OPPPWWWWWWWWOO...",
    "OSSPO..OPPPWWWWWWWWWPO..",
    ".OPPO..OSSPPWWWWWWWWPO..",
    ".OSSO..OPPPPWWWWWWWWPO..",
    "..OSSOOPPPPPWWWWWWWWPO..",
    "...OPPPPPSSPPWWWWWWWPO..",
    "...OPPPPPPPPPWWWWWWWPO..",
    "....OWWOPPPPOPPPOWWWPO..",
    ".....OO.OWWOOWWWO.OOO...",
    ".........OO..OOO........",
    "........................",
  )

  private val WALK_2_FRAME = listOf(
    "........................",
    "........................",
    "...............OOO......",
    "......OOO.....OSSSO.....",
    ".....OEEEPO..OSPPPSO....",
    ".....OEEEEPOOSSPPPPO....",
    ".....OEEEEPPSPSPPPPPPO..",
    "....OPPPPPPPSPSPPPPPPO..",
    "....OPPPPPPPPPPPPPPPPO..",
    "....OPPPPNBPPPPPNBPPPO..",
    "....OPPPPNNPPPPPNNPPPOOO",
    "....OSSPPPWWWNNWWWWWWOO.",
    "..OOO.OPPPWWWWWWWWWWOOO.",
    ".OSSPO.OPPPWWWWWWWWOO...",
    ".OPPPO.OPPPWWWWWWWWWPO..",
    ".OSSPO.OSSPPWWWWWWWWPO..",
    "..OPPO.OPPPPWWWWWWWWPO..",
    "..OSSOOPPPPPWWWWWWWWPO..",
    "...OPPPPPSSPPWWWWWWWPO..",
    "...OPPPPPPPPPWWWWWWWPO..",
    "....OPPPOWWOOWWWOPPPPO..",
    "....OWWO.OO..OOO.OWWOO..",
    ".....OO...........OO....",
    "........................",
  )

  private val DANCE_BOB_FRAME = listOf(
    "........................",
    "...............OOO......",
    ".....OOO......OSSSO.....",
    "....OEEEPO...OSPPPSO....",
    "....OEEEEPOOOSSPPPPO....",
    ".....OEEEEPPSPSPPPPPPO..",
    "....OPPPPPPPSPSPPPPPPO..",
    "....OPPPPPPPPPPPPPPPPO..",
    "....OPPPPNBPPPPPNBPPPO..",
    "....OPPPPNNPPPPPNNPPPOOO",
    "....OSSPPPWWWNNWWWWWWOO.",
    ".OOO.OPPPPWWWWWWWWWWOOO.",
    ".OSSPO.OPPPWWWWWWWWOO...",
    ".OPPPO.OPPPWWWWWWWWWPO..",
    ".OSSPO.OSSPPWWWWWWWWPO..",
    "..OPPO.OPPPPWWWWWWWWPO..",
    "..OSSOOPPPPPWWWWWWWWPO..",
    "...OPPPPPSSPPWWWWWWWPO..",
    "...OPPPPPPPPPWWWWWWWPO..",
    "....OPPPOPPPOPPPOPPPPO..",
    "....OWWOOWWOOWWWOOWWOO..",
    ".....OO..OO..OOO..OO....",
    "........................",
    "........................",
  )

  private val HAPPY_HOP_FRAME = listOf(
    "...............OOO......",
    "......OOO.....OSSSO.....",
    ".....OEEEPO..OSPPPSO....",
    ".....OEEEEPOOSSPPPPO....",
    ".....OEEEEPPSPSPPPPPPO..",
    "....OPPPPPPPSPSPPPPPPO..",
    "....OPPPPPPPPPPPPPPPPO..",
    "....OPPPPPNPPPPPPNPPPO..",
    "....OPPPPNPNPPPPPNPNPOOO",
    "....OSSPPPWWWNNWWWWWWOO.",
    ".OOO.OPPPPWWWWWWWWWWOOO.",
    ".OSSPO.OPPPWWWWWWWWOO...",
    ".OPPPO.OPPPWWWWWWWWWPO..",
    ".OSSPO.OSSPPWWWWWWWWPO..",
    "..OPPO.OPPPPWWWWWWWWPO..",
    "..OSSOOPPPPPWWWWWWWWPO..",
    "...OPPPPPSSPPWWWWWWWPO..",
    "...OPPPPPPPPPWWWWWWWPO..",
    "....OWWOOWWOOWWWOOWWPO..",
    ".....OO..OO..OOO..OOO...",
    "........................",
    "........................",
    "........................",
    "........................",
  )

  private val YAWN_FRAME = listOf(
    "........................",
    "........................",
    "...............OOO......",
    "......OOO.....OSSSO.....",
    ".....OEEEPO..OSPPPSO....",
    ".....OEEEEPOOSSPPPPO....",
    ".....OEEEEPPSPSPPPPPPO..",
    "....OPPPPPPPSPSPPPPPPO..",
    "....OPPPPPPPPPPPPPPPPO..",
    "....OPPPPPPPPPPPPPPPPO..",
    "....OPPPPNNPPPPPNNPPPOOO",
    "....OSSPPPWWWNNWWWWWWOO.",
    ".OOO.OPPPPWWOOOOOWWWOOO.",
    ".OSSPO.OPPPWOEEEOOWOO...",
    ".OPPPO.OPPPWOEEEOOWWPO..",
    ".OSSPO.OSSPPWOOOWWWWPO..",
    "..OPPO.OPPPPWWWWWWWWPO..",
    "..OSSOOPPPPPWWWWWWWWPO..",
    "...OPPPPPSSPPWWWWWWWPO..",
    "...OPPPPPPPPPWWWWWWWPO..",
    "....OPPPOPPPOPPPOPPPPO..",
    "....OWWOOWWOOWWWOOWWOO..",
    ".....OO..OO..OOO..OO....",
    "........................",
  )

  private val SLEEP_CURL_FRAME = listOf(
    ".................OOOOO..",
    ".................OBBBO..",
    "...................OBO..",
    "..................OBO...",
    ".........OOOO....OBBBO..",
    ".........OBBO....OOOOO..",
    "..........OBO...........",
    ".........OBBO...........",
    ".........OOOO..OOO......",
    "......OOO.....OSSSO.....",
    ".....OEEEPO..OSPPPSO....",
    ".....OEEEEPOOSSPPPPO....",
    ".....OEEEEPPSPSPPPPPPO..",
    "....OPPPPPPPSPSPPPPPPO..",
    "....OPPPPNNPPPPPNNPPPO..",
    "..OOOOSPPWWWWNNWWWWWWOO.",
    ".OSSOOPPPWWWWWWWWWWWOO..",
    ".OPPPPPPPSSPPWWWWWWWO...",
    ".OSSPPPPPPPPPPWWWWWWOO..",
    "..OPPPPPPPPPWWWWWWWWPO..",
    "...OOOOOOOOOOOOOOOOOO...",
    "........................",
    "........................",
    "........................",
  )

  private val RETRO_IDLE_FRAME = listOf(
    "........................",
    "........................",
    "........................",
    "........................",
    "........................",
    "........................",
    "........................",
    ".............O.......O..",
    "..OOO........OO.....OO..",
    ".OSSOO.......OSOOOOOEO..",
    "...OSSO......OSSSPEEEO..",
    "...OPPO......OPPNWWNWO..",
    "...OSSO......OWWWWEWWO..",
    "...OPPO.......OOOOOOO...",
    "....OPOOOOOOOOOOPPPPO...",
    "......OPPPPSSPPWWPWPO...",
    "......OPPPPSSPPWWWWWO...",
    "......OPPPPWWWWWWWWWO...",
    "......OPWOOOOOOOWWO.....",
    "......OWWO.....OWWO.....",
    "......OWWO.....OWWO.....",
    ".......OO.......OO......",
    "........................",
    "........................",
  )

  private val RETRO_WALK_1_FRAME = listOf(
    "........................",
    "........................",
    "........................",
    "........................",
    "........................",
    "........................",
    "........................",
    ".............O.......O..",
    "...OOO.......OO.....OO..",
    "..OSSOO......OSOOOOOEO..",
    "...OSSO......OSSSPEEEO..",
    "...OPPO......OPPNWWNWO..",
    "...OSSO......OWWWWEWWO..",
    "...OPPO.......OOOOOOO...",
    "....OPOOOOOOOOOOPPPPO...",
    "......OPPPPSSPPWWPWPO...",
    "......OPPPPSSPPWWWWWO...",
    "......OPPPPWWWWWWWWWO...",
    ".....OWWOOOOOOOOOWWO....",
    ".....OWWO.......OWWO....",
    "....OWWO.........OWWO...",
    ".....OO...........OO....",
    "........................",
    "........................",
  )

  private val RETRO_WALK_2_FRAME = listOf(
    "........................",
    "........................",
    "........................",
    "........................",
    "........................",
    "........................",
    "........................",
    ".............O.......O..",
    ".OOO.........OO.....OO..",
    ".OSSOO.......OSOOOOOEO..",
    "..OSSO.......OSSSPEEEO..",
    "..OPPO.......OPPNWWNWO..",
    "...OSSO......OWWWWEWWO..",
    "...OPPO.......OOOOOOO...",
    "....OPOOOOOOOOOOPPPPO...",
    "......OPPPPSSPPWWPWPO...",
    "......OPPPPSSPPWWWWWO...",
    "......OPPPPWWWWWWWWWO...",
    "......OOOWWOOOWWOOO.....",
    "........OWWO.OWWO.......",
    "........OWWO.OWWO.......",
    ".........OO...OO........",
    "........................",
    "........................",
  )

  private val RETRO_SLEEP_FRAME = listOf(
    ".................OOOOO..",
    ".................OBBBO..",
    "...................OBO..",
    "..................OBO...",
    ".........OOOO....OBBBO..",
    ".........OBBO....OOOOO..",
    "..........OBO...........",
    ".........OBBO...........",
    ".........OOOO...........",
    "........................",
    ".............O.......O..",
    ".............OO.....OO..",
    ".............OSOOOOOEO..",
    ".............OSSSPEEEO..",
    ".........OOOOOPPNWWNWO..",
    ".......OOPPPPOPWWWEWWO..",
    "......OPPPPSSPOOOOOOO...",
    ".....OPPPPPSSPPWWWWWOO..",
    ".....OPPPPPWWWWWWWWWPO..",
    ".....OSSPPPWWWWWWWWWO...",
    "......OOOOOOOOOOOOOO....",
    "........................",
    "........................",
    "........................",
  )

  private val FRAMES: Map<CatAnimationState, List<String>> = mapOf(
    CatAnimationState.IDLE_SIT to IDLE_SIT_FRAME,
    CatAnimationState.WALK_1 to WALK_1_FRAME,
    CatAnimationState.WALK_2 to WALK_2_FRAME,
    CatAnimationState.DANCE_BOB to DANCE_BOB_FRAME,
    CatAnimationState.SLEEP_CURL to SLEEP_CURL_FRAME,
    CatAnimationState.HAPPY_HOP to HAPPY_HOP_FRAME,
    CatAnimationState.YAWN to YAWN_FRAME,
  )

  private val RETRO_FRAMES: Map<CatAnimationState, List<String>> = mapOf(
    CatAnimationState.IDLE_SIT to RETRO_IDLE_FRAME,
    CatAnimationState.WALK_1 to RETRO_WALK_1_FRAME,
    CatAnimationState.WALK_2 to RETRO_WALK_2_FRAME,
    CatAnimationState.DANCE_BOB to RETRO_IDLE_FRAME,
    CatAnimationState.SLEEP_CURL to RETRO_SLEEP_FRAME,
    CatAnimationState.HAPPY_HOP to RETRO_WALK_1_FRAME,
    CatAnimationState.YAWN to RETRO_IDLE_FRAME,
  )

  init {
    for ((state, rows) in FRAMES) {
      require(rows.size == GRID_SIZE) { "Frame $state has ${rows.size} rows, expected $GRID_SIZE" }
      rows.forEachIndexed { y, row ->
        require(row.length == GRID_SIZE) { "Frame $state row $y has ${row.length} cols, expected $GRID_SIZE" }
      }
    }
    for ((state, rows) in RETRO_FRAMES) {
      require(rows.size == GRID_SIZE) { "Retro frame $state has ${rows.size} rows, expected $GRID_SIZE" }
      rows.forEachIndexed { y, row ->
        require(row.length == GRID_SIZE) { "Retro frame $state row $y has ${row.length} cols, expected $GRID_SIZE" }
      }
    }
  }

  /** Returns the 24x24 ASCII pixel matrix for the requested [state] and [modelStyle]. */
  fun frameFor(
    state: CatAnimationState,
    modelStyle: CatModelStyle = CatModelStyle.CHIBI,
  ): List<String> =
    when (modelStyle) {
      CatModelStyle.CHIBI -> FRAMES.getValue(state)
      CatModelStyle.RETRO -> RETRO_FRAMES.getValue(state)
    }

  internal fun anchorFor(
    state: CatAnimationState,
    modelStyle: CatModelStyle = CatModelStyle.CHIBI,
  ): PoseAnchor =
    if (modelStyle == CatModelStyle.RETRO) {
      when (state) {
        CatAnimationState.SLEEP_CURL ->
          PoseAnchor(headYOffset = 8, eyeYOffset = 5, neckYOffset = 3, isSleeping = true, headXOffset = 4)
        else ->
          PoseAnchor(headYOffset = 4, eyeYOffset = 2, neckYOffset = 1, isSleeping = false, headXOffset = 4)
      }
    } else {
      when (state) {
        CatAnimationState.IDLE_SIT,
        CatAnimationState.WALK_1,
        CatAnimationState.WALK_2,
        CatAnimationState.YAWN -> PoseAnchor(headYOffset = 0, eyeYOffset = 0, neckYOffset = 0)
        CatAnimationState.DANCE_BOB -> PoseAnchor(headYOffset = -1, eyeYOffset = -1, neckYOffset = -1)
        CatAnimationState.HAPPY_HOP -> PoseAnchor(headYOffset = -1, eyeYOffset = -2, neckYOffset = -2)
        CatAnimationState.SLEEP_CURL -> PoseAnchor(headYOffset = 6, eyeYOffset = 5, neckYOffset = 3, isSleeping = true)
      }
    }

  internal fun propColorsFor(props: ResolvedCatProps): Set<Int> = buildSet {
    when {
      props.headProp == ContextualHeadProp.HEADPHONES || props.equippedHead == CatAccessory.HEADPHONES -> {
        add(PROP_OUTLINE)
        add(HEADPHONE_SLATE)
        add(HEADPHONE_METAL)
        add(HEADPHONE_ACCENT)
      }
      props.headProp == ContextualHeadProp.NIGHTCAP_BLANKET || props.equippedHead == CatAccessory.NIGHTCAP -> {
        add(PROP_OUTLINE)
        add(NIGHTCAP_INDIGO)
        add(NIGHTCAP_TRIM)
        add(CREAM_WHITE)
      }
      props.equippedHead == CatAccessory.BEANIE -> {
        add(PROP_OUTLINE)
        add(BEANIE_RED)
        add(BEANIE_HIGHLIGHT)
        add(CREAM_WHITE)
      }
      props.equippedHead == CatAccessory.RIBBON_CAP -> {
        add(PROP_OUTLINE)
        add(RIBBON_PINK)
        add(RIBBON_LIGHT)
        add(CREAM_WHITE)
      }
      props.equippedHead == CatAccessory.WIZARD_HAT -> {
        add(PROP_OUTLINE)
        add(WIZARD_PURPLE)
        add(WIZARD_TRIM)
        add(GOLD_BASE)
        add(GOLD_HIGHLIGHT)
      }
      props.equippedHead == CatAccessory.CROWN -> {
        add(PROP_OUTLINE)
        add(GOLD_BASE)
        add(GOLD_HIGHLIGHT)
        add(RUBY_ACCENT)
      }
    }
    when (props.equippedEye) {
      CatAccessory.SUNGLASSES -> {
        add(PROP_OUTLINE)
        add(SHADES_LENS)
        add(SHADES_GLINT)
      }
      CatAccessory.ROUND_SPECS -> {
        add(PROP_OUTLINE)
        add(SPECS_FRAME)
        add(SPECS_GLASS)
      }
      else -> Unit
    }
    when (props.equippedNeck) {
      CatAccessory.BELL_COLLAR -> {
        add(PROP_OUTLINE)
        add(COLLAR_RED)
        add(GOLD_BASE)
        add(GOLD_HIGHLIGHT)
      }
      CatAccessory.SCARF -> {
        add(PROP_OUTLINE)
        add(SCARF_TEAL)
        add(SCARF_STRIPE)
      }
      CatAccessory.BOWTIE -> {
        add(PROP_OUTLINE)
        add(BOWTIE_CRIMSON)
        add(GOLD_HIGHLIGHT)
      }
      CatAccessory.HEART_CHARM -> {
        add(PROP_OUTLINE)
        add(HEART_GOLD_CHAIN)
        add(HEART_PINK)
        add(HEART_GLINT)
      }
      else -> Unit
    }
    when (props.equippedSide) {
      CatAccessory.VINYL_TOY -> {
        add(PROP_OUTLINE)
        add(VINYL_BLACK)
        add(VINYL_GROOVE)
        add(HEADPHONE_ACCENT)
        add(CREAM_WHITE)
      }
      CatAccessory.YARN_BALL -> {
        add(PROP_OUTLINE)
        add(YARN_CORAL)
        add(YARN_HIGHLIGHT)
        add(CREAM_WHITE)
      }
      else -> Unit
    }
    if (props.showMorningCoffee) {
      add(PROP_OUTLINE)
      add(CREAM_WHITE)
      add(COFFEE_STEAM)
      add(COFFEE_LIQUID)
      add(HEADPHONE_ACCENT)
    }
  }

  internal fun propCellsFor(
    props: ResolvedCatProps,
    anchor: PoseAnchor,
    showHeartBurst: Boolean = false,
    modelStyle: CatModelStyle = CatModelStyle.CHIBI,
  ): List<PixelCell> {
    if (modelStyle == CatModelStyle.RETRO) {
      return retroPropCellsFor(props, anchor, showHeartBurst)
    }
    val cells = mutableListOf<PixelCell>()
    val hy = anchor.headYOffset
    val ey = anchor.eyeYOffset
    val ny = anchor.neckYOffset

    // Neck props first so hats/glasses remain layered cleanly in front
    when (props.equippedNeck) {
      CatAccessory.BELL_COLLAR -> {
        val collarY = if (anchor.isSleeping) 16 else 13 + ny
        cells += rowRun(collarY, 8..18, COLLAR_RED)
        cells += PixelCell(7, collarY, PROP_OUTLINE)
        cells += PixelCell(19, collarY, PROP_OUTLINE)
        cells += PixelCell(14, collarY + 1, GOLD_BASE)
        cells += PixelCell(15, collarY + 1, GOLD_HIGHLIGHT)
        cells += PixelCell(14, collarY + 2, PROP_OUTLINE)
        cells += PixelCell(15, collarY + 2, GOLD_BASE)
      }
      CatAccessory.SCARF -> {
        val scarfY = if (anchor.isSleeping) 16 else 13 + ny
        cells += rowRun(scarfY, 7..19, SCARF_TEAL)
        cells += rowRun(scarfY + 1, 7..19, SCARF_TEAL)
        cells += PixelCell(10, scarfY, SCARF_STRIPE)
        cells += PixelCell(14, scarfY + 1, SCARF_STRIPE)
        cells += PixelCell(17, scarfY, SCARF_STRIPE)
        if (!anchor.isSleeping) {
          cells += rowRun(scarfY + 2, 13..15, SCARF_TEAL)
          cells += rowRun(scarfY + 3, 13..15, SCARF_STRIPE)
          cells += rowRun(scarfY + 4, 13..15, SCARF_TEAL)
          cells += rowRun(scarfY + 5, 13..15, PROP_OUTLINE)
        }
      }
      CatAccessory.BOWTIE -> {
        val by = if (anchor.isSleeping) 16 else 13 + ny
        cells += rowRun(by, 11..12, BOWTIE_CRIMSON)
        cells += rowRun(by, 15..16, BOWTIE_CRIMSON)
        cells += rowRun(by + 1, 11..12, BOWTIE_CRIMSON)
        cells += rowRun(by + 1, 15..16, BOWTIE_CRIMSON)
        cells += PixelCell(13, by, PROP_OUTLINE)
        cells += PixelCell(14, by, PROP_OUTLINE)
        cells += PixelCell(13, by + 1, GOLD_HIGHLIGHT)
        cells += PixelCell(14, by + 1, GOLD_HIGHLIGHT)
      }
      CatAccessory.HEART_CHARM -> {
        val cy = if (anchor.isSleeping) 16 else 13 + ny
        cells += rowRun(cy, 8..18, HEART_GOLD_CHAIN)
        cells += PixelCell(7, cy, PROP_OUTLINE)
        cells += PixelCell(19, cy, PROP_OUTLINE)
        cells += PixelCell(13, cy + 1, HEART_PINK)
        cells += PixelCell(15, cy + 1, HEART_PINK)
        cells += rowRun(cy + 2, 13..15, HEART_PINK)
        cells += PixelCell(14, cy + 2, HEART_GLINT)
        cells += PixelCell(14, cy + 3, HEART_PINK)
      }
      else -> Unit
    }

    // Head props
    when {
      props.headProp == ContextualHeadProp.HEADPHONES || props.equippedHead == CatAccessory.HEADPHONES -> {
        // Headband across crown
        cells += rowRun(2 + hy, 9..16, HEADPHONE_SLATE)
        cells += PixelCell(8, 3 + hy, HEADPHONE_SLATE)
        cells += PixelCell(17, 3 + hy, HEADPHONE_SLATE)
        cells += rowRun(1 + hy, 10..15, PROP_OUTLINE)
        cells += PixelCell(11, 2 + hy, HEADPHONE_METAL)
        cells += PixelCell(14, 2 + hy, HEADPHONE_METAL)
        // Earcups flanking the head without covering eyes
        for (dy in 0..4) {
          val y = 6 + hy + dy
          cells += PixelCell(3, y, PROP_OUTLINE)
          cells += PixelCell(4, y, if (dy in 1..3) HEADPHONE_ACCENT else HEADPHONE_SLATE)
          cells += PixelCell(5, y, HEADPHONE_SLATE)
          cells += PixelCell(20, y, HEADPHONE_SLATE)
          cells += PixelCell(21, y, if (dy in 1..3) HEADPHONE_ACCENT else HEADPHONE_SLATE)
          cells += PixelCell(22, y, PROP_OUTLINE)
        }
      }
      props.headProp == ContextualHeadProp.NIGHTCAP_BLANKET || props.equippedHead == CatAccessory.NIGHTCAP -> {
        // Nightcap cone & pom-pom
        cells += rowRun(1 + hy, 10..13, PROP_OUTLINE)
        cells += rowRun(2 + hy, 8..15, NIGHTCAP_INDIGO)
        cells += rowRun(3 + hy, 7..16, NIGHTCAP_INDIGO)
        cells += PixelCell(11, 2 + hy, NIGHTCAP_TRIM)
        cells += PixelCell(12, 3 + hy, NIGHTCAP_TRIM)
        cells += rowRun(4 + hy, 7..16, CREAM_WHITE)
        // Drooping pom-pom on the left
        cells += PixelCell(5, 4 + hy, NIGHTCAP_INDIGO)
        cells += PixelCell(6, 4 + hy, NIGHTCAP_INDIGO)
        cells += PixelCell(4, 5 + hy, CREAM_WHITE)
        cells += PixelCell(5, 5 + hy, CREAM_WHITE)
        cells += PixelCell(4, 6 + hy, PROP_OUTLINE)
        // Cozy blanket drape when contextual NIGHTCAP_BLANKET is active
        if (props.headProp == ContextualHeadProp.NIGHTCAP_BLANKET) {
          val by = if (anchor.isSleeping) 16 else 16
          cells += rowRun(by, 7..13, PROP_OUTLINE)
          cells += rowRun(by + 1, 6..13, NIGHTCAP_INDIGO)
          cells += rowRun(by + 2, 6..13, NIGHTCAP_TRIM)
          cells += rowRun(by + 3, 6..13, NIGHTCAP_INDIGO)
        }
      }
      props.equippedHead == CatAccessory.BEANIE -> {
        cells += PixelCell(12, 1 + hy, CREAM_WHITE)
        cells += PixelCell(13, 1 + hy, CREAM_WHITE)
        cells += rowRun(2 + hy, 10..15, BEANIE_RED)
        cells += PixelCell(11, 2 + hy, BEANIE_HIGHLIGHT)
        cells += PixelCell(14, 2 + hy, BEANIE_HIGHLIGHT)
        cells += rowRun(3 + hy, 8..17, BEANIE_RED)
        cells += rowRun(4 + hy, 8..17, BEANIE_HIGHLIGHT)
        cells += PixelCell(7, 3 + hy, PROP_OUTLINE)
        cells += PixelCell(18, 3 + hy, PROP_OUTLINE)
        cells += PixelCell(7, 4 + hy, PROP_OUTLINE)
        cells += PixelCell(18, 4 + hy, PROP_OUTLINE)
      }
      props.equippedHead == CatAccessory.RIBBON_CAP -> {
        cells += rowRun(2 + hy, 9..16, RIBBON_PINK)
        cells += rowRun(3 + hy, 8..17, RIBBON_PINK)
        cells += rowRun(4 + hy, 8..17, CREAM_WHITE)
        cells += PixelCell(17, 2 + hy, RIBBON_LIGHT)
        cells += PixelCell(18, 1 + hy, RIBBON_LIGHT)
        cells += PixelCell(18, 3 + hy, RIBBON_LIGHT)
        cells += PixelCell(19, 2 + hy, PROP_OUTLINE)
      }
      props.equippedHead == CatAccessory.WIZARD_HAT -> {
        cells += PixelCell(12, 0 + hy, GOLD_HIGHLIGHT)
        cells += rowRun(1 + hy, 11..13, WIZARD_PURPLE)
        cells += rowRun(2 + hy, 10..15, WIZARD_PURPLE)
        cells += rowRun(3 + hy, 9..16, WIZARD_TRIM)
        cells += rowRun(4 + hy, 6..19, GOLD_BASE)
        cells += PixelCell(13, 4 + hy, GOLD_HIGHLIGHT)
        cells += rowRun(5 + hy, 5..20, PROP_OUTLINE)
      }
      props.equippedHead == CatAccessory.CROWN -> {
        cells += PixelCell(10, 1 + hy, GOLD_HIGHLIGHT)
        cells += PixelCell(13, 1 + hy, GOLD_HIGHLIGHT)
        cells += PixelCell(16, 1 + hy, GOLD_HIGHLIGHT)
        cells += rowRun(2 + hy, 10..16, GOLD_BASE)
        cells += PixelCell(11, 2 + hy, GOLD_HIGHLIGHT)
        cells += PixelCell(15, 2 + hy, GOLD_HIGHLIGHT)
        cells += rowRun(3 + hy, 10..16, GOLD_BASE)
        cells += PixelCell(13, 3 + hy, RUBY_ACCENT)
        cells += rowRun(4 + hy, 10..16, PROP_OUTLINE)
        cells += PixelCell(9, 2 + hy, PROP_OUTLINE)
        cells += PixelCell(9, 3 + hy, PROP_OUTLINE)
        cells += PixelCell(17, 2 + hy, PROP_OUTLINE)
        cells += PixelCell(17, 3 + hy, PROP_OUTLINE)
      }
    }

    // Eye props
    when (props.equippedEye) {
      CatAccessory.SUNGLASSES -> {
        cells += rowRun(9 + ey, 5..20, PROP_OUTLINE)
        cells += rowRun(9 + ey, 8..11, SHADES_LENS)
        cells += rowRun(10 + ey, 8..11, SHADES_LENS)
        cells += rowRun(9 + ey, 15..18, SHADES_LENS)
        cells += rowRun(10 + ey, 15..18, SHADES_LENS)
        cells += PixelCell(9, 9 + ey, SHADES_GLINT)
        cells += PixelCell(16, 9 + ey, SHADES_GLINT)
      }
      CatAccessory.ROUND_SPECS -> {
        cells += rowRun(8 + ey, 8..11, SPECS_FRAME)
        cells += rowRun(10 + ey, 8..11, SPECS_FRAME)
        cells += PixelCell(8, 9 + ey, SPECS_FRAME)
        cells += PixelCell(11, 9 + ey, SPECS_FRAME)
        cells += PixelCell(10, 9 + ey, SPECS_GLASS)
        cells += rowRun(8 + ey, 15..18, SPECS_FRAME)
        cells += rowRun(10 + ey, 15..18, SPECS_FRAME)
        cells += PixelCell(15, 9 + ey, SPECS_FRAME)
        cells += PixelCell(18, 9 + ey, SPECS_FRAME)
        cells += PixelCell(17, 9 + ey, SPECS_GLASS)
        cells += rowRun(9 + ey, 12..14, SPECS_FRAME)
      }
      else -> Unit
    }

    appendSideAndCoffeeProps(cells, props)

    // Floating heart burst above head (Compose overlay)
    if (showHeartBurst) {
      cells += PixelCell(20, 0, HEART_PINK)
      cells += PixelCell(22, 0, HEART_PINK)
      cells += rowRun(1, 19..23, HEART_PINK)
      cells += PixelCell(20, 1, HEART_GLINT)
      cells += rowRun(2, 19..23, HEART_PINK)
      cells += rowRun(3, 20..22, HEART_PINK)
      cells += PixelCell(21, 4, HEART_PINK)
    }

    return cells
  }

  internal fun sleepVisualColors(): Set<Int> =
    setOf(PROP_OUTLINE, COZY_BED_FILL, COZY_BED_HIGHLIGHT, COZY_BED_SHADOW)

  /** Cozy rounded pixel cushion rendered behind the cat during [CatAnimationState.SLEEP_CURL]. */
  internal fun sleepCushionCellsFor(
    animation: CatAnimationState,
    modelStyle: CatModelStyle = CatModelStyle.CHIBI,
  ): List<PixelCell> {
    if (animation != CatAnimationState.SLEEP_CURL) return emptyList()
    val cells = mutableListOf<PixelCell>()
    val outerRange = if (modelStyle == CatModelStyle.RETRO) 3..21 else 0..22
    val innerStart = outerRange.first + 1
    val innerEnd = outerRange.last - 1
    // Row 18-19 top cushion rim peeking out on the sides behind torso
    cells += rowRun(18, (innerStart)..(innerEnd), PROP_OUTLINE)
    cells += PixelCell(outerRange.first, 19, PROP_OUTLINE)
    cells += PixelCell(outerRange.last, 19, PROP_OUTLINE)
    cells += rowRun(19, innerStart..innerEnd, COZY_BED_HIGHLIGHT)
    // Row 20-21 warm main cushion body
    for (row in 20..21) {
      cells += PixelCell(outerRange.first, row, PROP_OUTLINE)
      cells += PixelCell(outerRange.last, row, PROP_OUTLINE)
      cells += rowRun(row, innerStart..innerEnd, if (row == 20) COZY_BED_FILL else COZY_BED_SHADOW)
      cells += PixelCell(innerStart, row, COZY_BED_HIGHLIGHT)
      cells += PixelCell(innerEnd, row, COZY_BED_HIGHLIGHT)
    }
    cells += rowRun(22, innerStart..innerEnd, PROP_OUTLINE)
    return cells
  }

  internal fun extraFurColorsFor(palette: CatFurPalette): Set<Int> =
    if (palette == CatFurPalette.CALICO) {
      setOf(CALICO_ORANGE, CALICO_CHARCOAL, CALICO_PINK, CALICO_SHADOW)
    } else {
      emptySet()
    }

  internal fun furPatternCellsFor(
    palette: CatFurPalette,
    animation: CatAnimationState,
    anchor: PoseAnchor,
    modelStyle: CatModelStyle = CatModelStyle.CHIBI,
  ): List<PixelCell> {
    if (palette != CatFurPalette.CALICO) return emptyList()
    val cells = mutableListOf<PixelCell>()
    val ey = anchor.eyeYOffset
    val hy = anchor.headYOffset

    if (modelStyle == CatModelStyle.RETRO) {
      if (anchor.isSleeping) {
        cells += PixelCell(18, 15, CALICO_PINK)
        cells += rowRun(13, 18..20, CALICO_ORANGE)
        cells += rowRun(12, 14..14, CALICO_CHARCOAL)
        cells += rowRun(13, 14..16, CALICO_CHARCOAL)
        cells += rowRun(16, 10..12, CALICO_CHARCOAL)
        cells += rowRun(18, 6..7, CALICO_ORANGE)
        return cells
      }
      // Calico retro side-profile matching the uploaded pixel cat photo:
      // charcoal back-ear/forehead crown, orange front-ear/forehead & chest collar,
      // pink nose, charcoal saddle spot, orange hip, striped orange/charcoal tail.
      cells += PixelCell(18, 12, CALICO_PINK)
      cells += rowRun(9, 14..14, CALICO_CHARCOAL)
      cells += rowRun(10, 14..16, CALICO_CHARCOAL)
      cells += rowRun(9, 20..20, CALICO_ORANGE)
      cells += rowRun(10, 18..20, CALICO_ORANGE)
      cells += rowRun(14, 14..17, CALICO_ORANGE)
      cells += rowRun(15, 14..15, CALICO_ORANGE)
      cells += rowRun(15, 11..12, CALICO_CHARCOAL)
      cells += rowRun(16, 11..12, CALICO_CHARCOAL)
      cells += rowRun(15, 7..8, CALICO_ORANGE)
      cells += rowRun(16, 7..8, CALICO_ORANGE)
      cells += rowRun(17, 7..7, CALICO_ORANGE)
      // Tail stripes (row 9..13)
      val tailX = when (animation) {
        CatAnimationState.WALK_1 -> 4
        CatAnimationState.WALK_2 -> 3
        else -> 3
      }
      cells += rowRun(9, (tailX - 1)..tailX, CALICO_CHARCOAL)
      cells += rowRun(10, tailX..(tailX + 1), CALICO_ORANGE)
      cells += rowRun(11, 4..5, CALICO_CHARCOAL)
      cells += rowRun(12, 4..5, CALICO_ORANGE)
      cells += rowRun(13, 4..5, CALICO_ORANGE)
      // Subtle warm gray shadow on standing legs
      when (animation) {
        CatAnimationState.WALK_1 -> {
          cells += rowRun(19, 6..7, CALICO_SHADOW)
          cells += rowRun(20, 17..18, CALICO_SHADOW)
        }
        CatAnimationState.WALK_2 -> {
          cells += rowRun(19, 9..10, CALICO_SHADOW)
          cells += rowRun(20, 14..15, CALICO_SHADOW)
        }
        else -> {
          cells += rowRun(19, 7..8, CALICO_SHADOW)
          cells += rowRun(20, 16..17, CALICO_SHADOW)
        }
      }
      return cells
    }

    if (anchor.isSleeping) {
      // Sleeping curl: keep orange left ear, charcoal back/tail stripe, and pink nose.
      cells += rowRun(10, 6..8, CALICO_ORANGE)
      cells += rowRun(11, 5..9, CALICO_ORANGE)
      cells += PixelCell(13, 15, CALICO_PINK)
      cells += PixelCell(14, 15, CALICO_PINK)
      cells += rowRun(17, 8..10, CALICO_ORANGE)
      cells += rowRun(18, 7..9, CALICO_ORANGE)
      cells += rowRun(19, 9..13, CALICO_CHARCOAL)
      return cells
    }

    // Tri-color Calico patches inspired by reference: orange chest/shoulder & tail bands,
    // charcoal back patch & tail tip, subtle warm gray paw shading, and pink nose.
    cells += PixelCell(13, 10 + ey, CALICO_PINK)
    cells += PixelCell(14, 10 + ey, CALICO_PINK)

    // Left ear orange patch & right ear charcoal crown
    cells += rowRun(4 + hy, 5..8, CALICO_ORANGE)
    cells += rowRun(5 + hy, 5..9, CALICO_ORANGE)
    cells += rowRun(3 + hy, 15..18, CALICO_CHARCOAL)
    cells += rowRun(4 + hy, 15..19, CALICO_CHARCOAL)

    // Tail striped amber-orange & charcoal tip
    cells += rowRun(12 + ey.coerceAtLeast(-1), 2..4, CALICO_CHARCOAL)
    cells += rowRun(13 + ey.coerceAtLeast(-1), 2..4, CALICO_ORANGE)
    cells += rowRun(14 + ey.coerceAtLeast(-1), 2..4, CALICO_CHARCOAL)
    cells += rowRun(15 + ey.coerceAtLeast(-1), 3..4, CALICO_ORANGE)

    // Torso orange shoulder/hip patches and charcoal saddle
    val bodyY = 16 + ey.coerceAtLeast(-1)
    if (bodyY in 0 until GRID_SIZE) {
      cells += rowRun(bodyY, 10..12, CALICO_ORANGE)
      cells += rowRun((bodyY + 1).coerceAtMost(21), 9..11, CALICO_CHARCOAL)
      cells += rowRun((bodyY + 2).coerceAtMost(21), 17..18, CALICO_ORANGE)
    }

    // Soft warm gray shading above front/hind paws (like reference pixel cat legs)
    if (animation == CatAnimationState.WALK_1 || animation == CatAnimationState.WALK_2) {
      cells += PixelCell(16, 19, CALICO_SHADOW)
      cells += PixelCell(17, 19, CALICO_SHADOW)
    }

    return cells
  }

  internal fun happyFaceCellsFor(
    animation: CatAnimationState,
    anchor: PoseAnchor,
    palette: PixelCatRenderer.CatArgbPalette,
    furPalette: CatFurPalette = CatFurPalette.ASH_TABBY,
  ): List<PixelCell> {
    if (anchor.isSleeping) return emptyList()
    val cells = mutableListOf<PixelCell>()
    val ey = anchor.eyeYOffset
    if (animation != CatAnimationState.HAPPY_HOP && animation != CatAnimationState.YAWN) {
      val topEyeY = 8 + ey
      val lowEyeY = 9 + ey
      // Clear open eye pixels back to primary coat, then draw cheerful curved ^ ^ squint eyes.
      for (x in listOf(9, 10, 16, 17)) {
        cells += PixelCell(x, topEyeY, palette.primary)
        cells += PixelCell(x, lowEyeY, palette.primary)
      }
      cells += PixelCell(10, topEyeY, palette.ink)
      cells += PixelCell(17, topEyeY, palette.ink)
      cells += PixelCell(9, lowEyeY, palette.ink)
      cells += PixelCell(11, lowEyeY, palette.ink)
      cells += PixelCell(16, lowEyeY, palette.ink)
      cells += PixelCell(18, lowEyeY, palette.ink)
    }
    if (animation != CatAnimationState.YAWN) {
      val mouthY = if (animation == CatAnimationState.HAPPY_HOP) 10 else 11 + ey
      val tongueColor = if (furPalette == CatFurPalette.CALICO) CALICO_PINK else palette.innerEar
      cells += PixelCell(12, mouthY, palette.ink)
      cells += PixelCell(13, mouthY, tongueColor)
      cells += PixelCell(14, mouthY, tongueColor)
      cells += PixelCell(15, mouthY, palette.ink)
    }
    return cells
  }

  private fun retroPropCellsFor(
    props: ResolvedCatProps,
    anchor: PoseAnchor,
    showHeartBurst: Boolean,
  ): List<PixelCell> {
    val cells = mutableListOf<PixelCell>()
    val headShiftY = if (anchor.isSleeping) 3 else 0

    when (props.equippedNeck) {
      CatAccessory.BELL_COLLAR -> {
        val cy = if (anchor.isSleeping) 17 else 14
        cells += rowRun(cy, 14..18, COLLAR_RED)
        cells += PixelCell(17, cy + 1, GOLD_BASE)
        cells += PixelCell(18, cy + 1, GOLD_HIGHLIGHT)
      }
      CatAccessory.SCARF -> {
        val cy = if (anchor.isSleeping) 17 else 14
        cells += rowRun(cy, 14..18, SCARF_TEAL)
        cells += PixelCell(16, cy, SCARF_STRIPE)
        if (!anchor.isSleeping) {
          cells += rowRun(cy + 1, 16..17, SCARF_TEAL)
          cells += rowRun(cy + 2, 16..17, SCARF_STRIPE)
        }
      }
      CatAccessory.BOWTIE -> {
        val cy = if (anchor.isSleeping) 17 else 14
        cells += PixelCell(15, cy, BOWTIE_CRIMSON)
        cells += PixelCell(16, cy, GOLD_HIGHLIGHT)
        cells += PixelCell(17, cy, BOWTIE_CRIMSON)
      }
      CatAccessory.HEART_CHARM -> {
        val cy = if (anchor.isSleeping) 17 else 14
        cells += rowRun(cy, 14..18, HEART_GOLD_CHAIN)
        cells += PixelCell(17, cy + 1, HEART_PINK)
        cells += PixelCell(18, cy + 1, HEART_GLINT)
        cells += PixelCell(17, cy + 2, HEART_PINK)
      }
      else -> Unit
    }

    when {
      props.headProp == ContextualHeadProp.HEADPHONES || props.equippedHead == CatAccessory.HEADPHONES -> {
        cells += rowRun(7 + headShiftY, 14..20, HEADPHONE_SLATE)
        cells += PixelCell(13, 8 + headShiftY, HEADPHONE_SLATE)
        cells += PixelCell(21, 8 + headShiftY, HEADPHONE_SLATE)
        cells += PixelCell(12, 10 + headShiftY, PROP_OUTLINE)
        cells += PixelCell(12, 11 + headShiftY, HEADPHONE_ACCENT)
        cells += PixelCell(12, 12 + headShiftY, PROP_OUTLINE)
        cells += PixelCell(22, 10 + headShiftY, PROP_OUTLINE)
        cells += PixelCell(22, 11 + headShiftY, HEADPHONE_ACCENT)
        cells += PixelCell(22, 12 + headShiftY, PROP_OUTLINE)
      }
      props.headProp == ContextualHeadProp.NIGHTCAP_BLANKET || props.equippedHead == CatAccessory.NIGHTCAP -> {
        cells += rowRun(6 + headShiftY, 15..18, PROP_OUTLINE)
        cells += rowRun(7 + headShiftY, 14..19, NIGHTCAP_INDIGO)
        cells += rowRun(8 + headShiftY, 13..20, NIGHTCAP_INDIGO)
        cells += rowRun(9 + headShiftY, 14..20, CREAM_WHITE)
        cells += PixelCell(12, 8 + headShiftY, NIGHTCAP_INDIGO)
        cells += PixelCell(11, 9 + headShiftY, CREAM_WHITE)
        if (props.headProp == ContextualHeadProp.NIGHTCAP_BLANKET) {
          val by = if (anchor.isSleeping) 16 else 15
          cells += rowRun(by, 7..13, PROP_OUTLINE)
          cells += rowRun(by + 1, 7..13, NIGHTCAP_INDIGO)
          cells += rowRun(by + 2, 7..13, NIGHTCAP_TRIM)
        }
      }
      props.equippedHead == CatAccessory.BEANIE -> {
        cells += rowRun(7 + headShiftY, 15..19, BEANIE_RED)
        cells += rowRun(8 + headShiftY, 14..20, BEANIE_RED)
        cells += rowRun(9 + headShiftY, 14..20, BEANIE_HIGHLIGHT)
      }
      props.equippedHead == CatAccessory.RIBBON_CAP -> {
        cells += rowRun(7 + headShiftY, 14..20, RIBBON_PINK)
        cells += rowRun(8 + headShiftY, 14..20, CREAM_WHITE)
        cells += PixelCell(20, 6 + headShiftY, RIBBON_LIGHT)
        cells += PixelCell(21, 7 + headShiftY, RIBBON_LIGHT)
      }
      props.equippedHead == CatAccessory.WIZARD_HAT -> {
        cells += PixelCell(17, 4 + headShiftY, GOLD_HIGHLIGHT)
        cells += rowRun(5 + headShiftY, 16..18, WIZARD_PURPLE)
        cells += rowRun(6 + headShiftY, 15..19, WIZARD_PURPLE)
        cells += rowRun(7 + headShiftY, 14..20, WIZARD_TRIM)
        cells += rowRun(8 + headShiftY, 13..21, GOLD_BASE)
      }
      props.equippedHead == CatAccessory.CROWN -> {
        cells += PixelCell(15, 7 + headShiftY, GOLD_HIGHLIGHT)
        cells += PixelCell(17, 7 + headShiftY, GOLD_HIGHLIGHT)
        cells += PixelCell(19, 7 + headShiftY, GOLD_HIGHLIGHT)
        cells += rowRun(8 + headShiftY, 15..19, GOLD_BASE)
        cells += PixelCell(17, 8 + headShiftY, RUBY_ACCENT)
        cells += rowRun(9 + headShiftY, 15..19, PROP_OUTLINE)
      }
    }

    when (props.equippedEye) {
      CatAccessory.SUNGLASSES -> {
        val sy = 11 + headShiftY
        cells += rowRun(sy, 14..20, PROP_OUTLINE)
        cells += rowRun(sy, 15..17, SHADES_LENS)
        cells += rowRun(sy, 18..20, SHADES_LENS)
        cells += PixelCell(16, sy, SHADES_GLINT)
        cells += PixelCell(19, sy, SHADES_GLINT)
      }
      CatAccessory.ROUND_SPECS -> {
        val sy = 11 + headShiftY
        cells += rowRun(sy - 1, 15..20, SPECS_FRAME)
        cells += PixelCell(15, sy, SPECS_GLASS)
        cells += PixelCell(17, sy, SPECS_FRAME)
        cells += PixelCell(18, sy, SPECS_FRAME)
        cells += PixelCell(20, sy, SPECS_GLASS)
        cells += rowRun(sy + 1, 15..20, SPECS_FRAME)
      }
      else -> Unit
    }

    appendSideAndCoffeeProps(cells, props)

    if (showHeartBurst) {
      cells += PixelCell(18, 2, HEART_PINK)
      cells += PixelCell(20, 2, HEART_PINK)
      cells += rowRun(3, 17..21, HEART_PINK)
      cells += PixelCell(18, 3, HEART_GLINT)
      cells += rowRun(4, 18..20, HEART_PINK)
      cells += PixelCell(19, 5, HEART_PINK)
    }

    return cells
  }

  private fun appendSideAndCoffeeProps(
    cells: MutableList<PixelCell>,
    props: ResolvedCatProps,
  ) {
    val hasCoffee = props.showMorningCoffee
    when (props.equippedSide) {
      CatAccessory.VINYL_TOY -> {
        val vinylTop = if (hasCoffee) 6 else 14
        cells += rowRun(vinylTop, 26..29, PROP_OUTLINE)
        cells += rowRun(vinylTop + 1, 25..30, VINYL_BLACK)
        cells += rowRun(vinylTop + 2, 24..31, VINYL_BLACK)
        cells += rowRun(vinylTop + 3, 24..31, VINYL_BLACK)
        cells += rowRun(vinylTop + 4, 24..31, VINYL_BLACK)
        cells += rowRun(vinylTop + 5, 25..30, VINYL_BLACK)
        cells += rowRun(vinylTop + 6, 26..29, PROP_OUTLINE)
        cells += PixelCell(25, vinylTop + 2, VINYL_GROOVE)
        cells += PixelCell(30, vinylTop + 4, VINYL_GROOVE)
        cells += rowRun(vinylTop + 2, 27..28, HEADPHONE_ACCENT)
        cells += rowRun(vinylTop + 3, 27..28, HEADPHONE_ACCENT)
        cells += rowRun(vinylTop + 4, 27..28, HEADPHONE_ACCENT)
        cells += PixelCell(27, vinylTop + 3, CREAM_WHITE)
      }
      CatAccessory.YARN_BALL -> {
        val yarnTop = if (hasCoffee) 7 else 15
        cells += rowRun(yarnTop, 26..29, PROP_OUTLINE)
        cells += rowRun(yarnTop + 1, 25..30, YARN_CORAL)
        cells += rowRun(yarnTop + 2, 25..30, YARN_HIGHLIGHT)
        cells += rowRun(yarnTop + 3, 25..30, YARN_CORAL)
        cells += PixelCell(27, yarnTop + 2, CREAM_WHITE)
        cells += PixelCell(28, yarnTop + 3, CREAM_WHITE)
        cells += rowRun(yarnTop + 4, 26..29, PROP_OUTLINE)
        cells += rowRun(yarnTop + 5, 24..25, YARN_CORAL)
      }
      else -> Unit
    }

    if (hasCoffee) {
      cells += PixelCell(26, 13, COFFEE_STEAM)
      cells += PixelCell(28, 12, COFFEE_STEAM)
      cells += rowRun(15, 25..29, PROP_OUTLINE)
      cells += rowRun(16, 25..29, COFFEE_LIQUID)
      cells += PixelCell(24, 16, PROP_OUTLINE)
      cells += PixelCell(30, 16, PROP_OUTLINE)
      for (y in 17..21) {
        cells += PixelCell(24, y, PROP_OUTLINE)
        cells += rowRun(y, 25..29, if (y == 19) HEADPHONE_ACCENT else CREAM_WHITE)
        cells += PixelCell(30, y, PROP_OUTLINE)
      }
      cells += PixelCell(31, 17, PROP_OUTLINE)
      cells += PixelCell(31, 18, CREAM_WHITE)
      cells += PixelCell(31, 19, CREAM_WHITE)
      cells += PixelCell(31, 20, PROP_OUTLINE)
      cells += rowRun(22, 25..29, PROP_OUTLINE)
    }
  }

  private fun rowRun(
    y: Int,
    xs: IntRange,
    argb: Int,
  ): List<PixelCell> = xs.map { x -> PixelCell(x = x, y = y, argb = argb) }
}
