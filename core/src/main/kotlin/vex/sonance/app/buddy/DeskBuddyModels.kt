package vex.sonance.app.buddy

enum class CatFurPalette {
  ASH_TABBY,
  TUXEDO,
  OREN,
  PUTIH,
  CALICO,
}

enum class DeskBuddyRoamMode {
  APP_WIDE,
  PLAYER_AND_MINIPLAYER,
}

enum class CatModelStyle {
  CHIBI,
  RETRO,
}

enum class CatHouseCorner {
  LEFT,
  RIGHT,
}

enum class CatHouseTier {
  WOOD,
  LANTERN,
  BRICK,
  CRYSTAL,
  GOLD,
  CELESTIAL,
}

enum class HouseHealthState {
  INTACT,
  RUINED,
  DOWNGRADED,
  COLLAPSED,
}

enum class FlameEvoStage(
  val stageIndex: Int,
  val minStreakDays: Int,
) {
  STAGE_0(0, 1),
  STAGE_1(1, 5),
  STAGE_2(2, 14),
  STAGE_3(3, 30),
  STAGE_4(4, 60),
  STAGE_5(5, 180),
  STAGE_6(6, 480),
}

enum class CatHouseStyle(
  val unlockStreakDays: Int,
  val tier: CatHouseTier,
  val unlockLevel: Int,
) {
  COTTAGE(0, CatHouseTier.WOOD, 1),
  TEAHOUSE(5, CatHouseTier.LANTERN, 4),
  OBSERVATORY(10, CatHouseTier.BRICK, 7),
  GARDEN_LOFT(30, CatHouseTier.CRYSTAL, 11),
  CASTLE(60, CatHouseTier.GOLD, 14),
  PALACE(90, CatHouseTier.CELESTIAL, 18),
}

enum class CatSizePreset(
  val scale: Float,
) {
  MINI(0.5f),
  COMPACT(0.75f),
  NORMAL(1.0f),
  LARGE(1.25f),
}

enum class CatSurface {
  BROWSE,
  PLAYER,
  MINI_PLAYER,
}

enum class CatAnimationState {
  IDLE_SIT,
  WALK_1,
  WALK_2,
  DANCE_BOB,
  SLEEP_CURL,
  HAPPY_HOP,
  YAWN,
}

enum class CatMood {
  CONTENT,
  HAPPY,
  GROOVY,
  COZY,
  SLEEPY,
}

enum class AccessorySlot {
  HEAD,
  EYE,
  NECK,
  SIDE,
}

enum class ContextualHeadProp {
  NONE,
  HEADPHONES,
  NIGHTCAP_BLANKET,
}

enum class CatAccessory(
  val slot: AccessorySlot,
  val unlockHintKey: String,
) {
  NONE(AccessorySlot.HEAD, ""),
  BELL_COLLAR(AccessorySlot.NECK, "unlock_day_1"),
  SCARF(AccessorySlot.NECK, "unlock_listen_30m"),
  BEANIE(AccessorySlot.HEAD, "unlock_level_2"),
  RIBBON_CAP(AccessorySlot.HEAD, "unlock_listen_45m"),
  ROUND_SPECS(AccessorySlot.EYE, "unlock_level_4"),
  SUNGLASSES(AccessorySlot.EYE, "unlock_likes_15"),
  VINYL_TOY(AccessorySlot.SIDE, "unlock_level_3"),
  NIGHTCAP(AccessorySlot.HEAD, "unlock_streak_3"),
  BOWTIE(AccessorySlot.NECK, "unlock_streak_5"),
  YARN_BALL(AccessorySlot.SIDE, "unlock_streak_7"),
  HEADPHONES(AccessorySlot.HEAD, "unlock_level_5"),
  HEART_CHARM(AccessorySlot.NECK, "unlock_level_7"),
  WIZARD_HAT(AccessorySlot.HEAD, "unlock_streak_14"),
  CROWN(AccessorySlot.HEAD, "unlock_level_9"),
}

data class ResolvedCatProps(
  val equippedHead: CatAccessory = CatAccessory.NONE,
  val equippedEye: CatAccessory = CatAccessory.NONE,
  val equippedNeck: CatAccessory = CatAccessory.NONE,
  val equippedSide: CatAccessory = CatAccessory.NONE,
  val headProp: ContextualHeadProp = ContextualHeadProp.NONE,
  val showMorningCoffee: Boolean = false,
) {
  val hasSideProp: Boolean
    get() = showMorningCoffee || equippedSide != CatAccessory.NONE
}

data class DeskBuddyVisualContext(
  val isPlaying: Boolean,
  val hasExternalAudioOutput: Boolean,
  val isSleepTimerActive: Boolean,
  val hourOfDay: Int,
  val recentlyLiked: Boolean,
  val hoursSinceLastSeen: Long,
  val idleMs: Long = 0L,
  val isSleepMusic: Boolean = false,
  val sleepMusicElapsedMs: Long = 0L,
)

data class DeskBuddyState(
  val isVisible: Boolean = true,
  val catName: String = "",
  val furPalette: CatFurPalette = CatFurPalette.ASH_TABBY,
  val modelStyle: CatModelStyle = CatModelStyle.CHIBI,
  val roamMode: DeskBuddyRoamMode = DeskBuddyRoamMode.APP_WIDE,
  val sizePreset: CatSizePreset = CatSizePreset.NORMAL,
  val houseCorner: CatHouseCorner = CatHouseCorner.RIGHT,
  val selectedHouseStyle: CatHouseStyle? = null,
  val isParked: Boolean = false,
  val equippedHead: CatAccessory = CatAccessory.NONE,
  val equippedEye: CatAccessory = CatAccessory.NONE,
  val equippedNeck: CatAccessory = CatAccessory.NONE,
  val equippedSide: CatAccessory = CatAccessory.NONE,
  val browseX: Float = 0.78f,
  val browseY: Float = 0.88f,
  val playerX: Float = 0.82f,
  val playerY: Float = 0.88f,
  val miniPlayerX: Float = 0.78f,
  val xp: Int = 0,
  val totalListenMinutes: Int = 0,
  val totalLikes: Int = 0,
  val streakDays: Int = 1,
  val lastActiveEpochDay: Long = 0L,
  val lastPetAtMs: Long = 0L,
  val lastLikeAtMs: Long = 0L,
  val xpDayEpoch: Long = 0L,
  val dailyListenXp: Int = 0,
  val dailyLikeXp: Int = 0,
  val dailyPetXp: Int = 0,
  val houseHealth: HouseHealthState = HouseHealthState.INTACT,
  val highestEarnedHouseOrdinal: Int = 0,
  val activeHouseCapOrdinal: Int = 0,
  val preRuinStreakDays: Int = 1,
  val preRuinStyleOrdinal: Int = 0,
  val ruinedSinceEpochDay: Long = 0L,
  val renovationMinutes: Int = 0,
  val renovationDayCount: Int = 0,
  val lastRenovationEpochDay: Long = 0L,
  val renovationTodayMinutes: Int = 0,
  val rebuildStreakDays: Int = 0,
  val rebuildMinutes: Int = 0,
  val lastRebuildEpochDay: Long = 0L,
  val rebuildTodayMinutes: Int = 0,
  val monthlyRestoreRemaining: Int = 2,
  val monthlyRestoreEarned: Int = 0,
  val monthlyEarnedMinutesPool: Int = 0,
  val monthlyConsecutiveDays: Int = 0,
  val lastMonthlyActiveEpochDay: Long = 0L,
  val restoreMonthKey: Int = 0,
  val pendingPlaySeconds: Int = 0,
) {
  fun equippedForSlot(slot: AccessorySlot): CatAccessory =
    when (slot) {
      AccessorySlot.HEAD -> equippedHead
      AccessorySlot.EYE -> equippedEye
      AccessorySlot.NECK -> equippedNeck
      AccessorySlot.SIDE -> equippedSide
    }

  fun withEquippedAccessory(accessory: CatAccessory): DeskBuddyState =
    if (accessory == CatAccessory.NONE) {
      copy(equippedHead = CatAccessory.NONE)
    } else {
      when (accessory.slot) {
        AccessorySlot.HEAD -> copy(equippedHead = accessory)
        AccessorySlot.EYE -> copy(equippedEye = accessory)
        AccessorySlot.NECK -> copy(equippedNeck = accessory)
        AccessorySlot.SIDE -> copy(equippedSide = accessory)
      }
    }

  fun withClearedSlot(slot: AccessorySlot): DeskBuddyState =
    when (slot) {
      AccessorySlot.HEAD -> copy(equippedHead = CatAccessory.NONE)
      AccessorySlot.EYE -> copy(equippedEye = CatAccessory.NONE)
      AccessorySlot.NECK -> copy(equippedNeck = CatAccessory.NONE)
      AccessorySlot.SIDE -> copy(equippedSide = CatAccessory.NONE)
    }

  fun withClearedAccessories(): DeskBuddyState =
    copy(
      equippedHead = CatAccessory.NONE,
      equippedEye = CatAccessory.NONE,
      equippedNeck = CatAccessory.NONE,
      equippedSide = CatAccessory.NONE,
    )

  fun hasAnyEquipped(): Boolean =
    equippedHead != CatAccessory.NONE ||
      equippedEye != CatAccessory.NONE ||
      equippedNeck != CatAccessory.NONE ||
      equippedSide != CatAccessory.NONE

  fun resolvedCatName(defaultName: String = DEFAULT_CAT_NAME): String =
    sanitizeName(catName).ifEmpty { defaultName }

  fun resolvedRoomName(defaultCatName: String = DEFAULT_CAT_NAME): String =
    "${resolvedCatName(defaultCatName)}'s Room"

  companion object {
    const val DEFAULT_CAT_NAME = "Miaw"
    const val MAX_BUDDY_NAME_LENGTH = 18

    fun sanitizeName(raw: String): String =
      raw.trim().take(MAX_BUDDY_NAME_LENGTH)
  }

  /** Updates and clamps the normalized [0f..1f] parked coordinates for the given [surface] independently. */
  fun withParkedPosition(surface: CatSurface, x: Float, y: Float): DeskBuddyState {
    val clampedX = x.coerceIn(0f, 1f)
    val clampedY = y.coerceIn(0f, 1f)
    return when (surface) {
      CatSurface.BROWSE -> copy(browseX = clampedX, browseY = clampedY)
      CatSurface.PLAYER -> copy(playerX = clampedX, playerY = clampedY)
      CatSurface.MINI_PLAYER -> copy(miniPlayerX = clampedX)
    }
  }
}

data class DeskBuddyUiState(
  val state: DeskBuddyState = DeskBuddyState(),
  val level: Int = 1,
  val xpProgress: Float = 0f,
  val currentLevelXpTarget: Int = 200,
  val effectiveDailyListenXp: Int = 0,
  val dailyListenXpCap: Int = DeskBuddyProgression.MAX_DAILY_LISTEN_XP,
  val houseTier: CatHouseTier = CatHouseTier.WOOD,
  val houseStyle: CatHouseStyle = CatHouseStyle.COTTAGE,
  val unlockedHouseStyles: Set<CatHouseStyle> = setOf(CatHouseStyle.COTTAGE),
  val isStreakLit: Boolean = false,
  val unlockedAccessories: Set<CatAccessory> = setOf(CatAccessory.NONE, CatAccessory.BELL_COLLAR),
  val resolvedProps: ResolvedCatProps = ResolvedCatProps(),
  val animation: CatAnimationState = CatAnimationState.IDLE_SIT,
  val mood: CatMood = CatMood.CONTENT,
  val heartBurstToken: Long = 0L,
  val flameEvoStage: FlameEvoStage = FlameEvoStage.STAGE_0,
  val houseHealth: HouseHealthState = HouseHealthState.INTACT,
  val isPlaying: Boolean = false,
  val monthlyRestoreRemaining: Int = 2,
  val monthlyRestoreMax: Int = 5,
  val canUseRestorePoint: Boolean = false,
  val daysUntilDowngradeOrCollapse: Int = 0,
  val renovationMinutes: Int = 0,
  val renovationTargetMinutes: Int = 40,
  val renovationDayCount: Int = 0,
  val rebuildStreakDays: Int = 0,
  val rebuildTargetDays: Int = 0,
  val rebuildMinutes: Int = 0,
  val rebuildTargetMinutes: Int = 0,
  val nextRebuildTargetStyle: CatHouseStyle? = null,
  val hasPendingRebuildTiers: Boolean = false,
  val hasLoadedFromDisk: Boolean = false,
)
