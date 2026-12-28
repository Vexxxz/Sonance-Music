package vex.sonance.app.buddy

import java.time.LocalDate

data class HeavyRebuildTarget(
  val style: CatHouseStyle,
  val requiredDays: Int,
  val requiredMinutes: Int,
)

/** Pure progression, prop-resolution, and mood/animation engine for the Desk Buddy pixel cat. */
object DeskBuddyProgression {
  const val MAX_LEVEL = 18
  private val LEVEL_THRESHOLDS =
    intArrayOf(
      0, 200, 500, 900, 1450, 2150, 3000, 4000, 5200,
      6500, 8000, 9700, 11500, 13500, 15700, 18000, 20500, 23000,
    )
  const val PET_COOLDOWN_MS = 300_000L
  const val LIKE_COOLDOWN_MS = 120_000L
  const val MAX_DAILY_LISTEN_XP = 75
  const val MAX_DAILY_LIKE_XP = 25
  const val MAX_DAILY_PET_XP = 15
  const val MAX_MONTHLY_RESTORE_POINTS = 5
  const val BASELINE_MONTHLY_RESTORE_POINTS = 2
  const val RESTORE_EARN_MINUTES_THRESHOLD = 120
  const val RESTORE_EARN_STREAK_DAYS = 5
  const val RENOVATION_TARGET_MINUTES = 40
  const val RENOVATION_DAILY_MINUTE_CAP = 25
  const val RENOVATION_REQUIRED_DAYS = 2
  const val STEP_REBUILD_DAYS = 3
  const val STEP_REBUILD_MINUTES = 60
  const val STEP_REBUILD_QUALIFYING_DAY_MINUTES = 10
  const val HEAVY_REBUILD_QUALIFYING_DAY_MINUTES = 15
  const val COLLAPSE_UNEXCUSED_DAYS = 14
  private const val DOWNGRADE_UNEXCUSED_DAYS = 3L
  private const val COTTAGE_COLLAPSE_REBUILD_DAYS = 3
  private const val COTTAGE_COLLAPSE_REBUILD_MINUTES = 90
  private const val XP_PER_LISTEN_MINUTE = 1
  private const val XP_PER_LIKE = 5
  private const val XP_PER_PET = 3
  private const val DAILY_STREAK_BONUS_XP = 15
  private const val YAWN_PERIOD_MS = 5_000L
  private const val YAWN_CYCLE_SLOTS = 5L
  private const val DROWSY_YAWN_PERIOD_MS = 2_500L
  internal const val SLEEP_MUSIC_PREP_MS = 12_000L
  internal const val NIGHT_DROWSY_IDLE_MS = 8_000L
  internal const val NIGHT_SLEEP_IDLE_MS = 15_000L
  internal const val DAY_DROWSY_IDLE_MS = 35_000L
  internal const val DAY_SLEEP_IDLE_MS = 45_000L

  private val HEAVY_REBUILD_TARGETS =
    listOf(
      HeavyRebuildTarget(CatHouseStyle.TEAHOUSE, requiredDays = 5, requiredMinutes = 150),
      HeavyRebuildTarget(CatHouseStyle.OBSERVATORY, requiredDays = 8, requiredMinutes = 250),
      HeavyRebuildTarget(CatHouseStyle.GARDEN_LOFT, requiredDays = 10, requiredMinutes = 375),
      HeavyRebuildTarget(CatHouseStyle.CASTLE, requiredDays = 12, requiredMinutes = 500),
      HeavyRebuildTarget(CatHouseStyle.PALACE, requiredDays = 14, requiredMinutes = 650),
    )

  private val STREAK_GATED_ACCESSORIES =
    setOf(
      CatAccessory.NIGHTCAP,
      CatAccessory.BOWTIE,
      CatAccessory.YARN_BALL,
      CatAccessory.WIZARD_HAT,
    )

  fun levelForXp(xp: Int): Int {
    val safeXp = xp.coerceAtLeast(0)
    for (index in LEVEL_THRESHOLDS.lastIndex downTo 0) {
      if (safeXp >= LEVEL_THRESHOLDS[index]) {
        return index + 1
      }
    }
    return 1
  }

  fun xpTargetForLevel(level: Int): Int {
    val idx = level.coerceIn(1, LEVEL_THRESHOLDS.size)
    return if (idx >= LEVEL_THRESHOLDS.size) LEVEL_THRESHOLDS.last() else LEVEL_THRESHOLDS[idx]
  }

  fun effectiveDailyListenXp(state: DeskBuddyState, epochDay: Long): Int =
    if (state.xpDayEpoch <= 0L || epochDay > state.xpDayEpoch) 0
    else state.dailyListenXp.coerceAtLeast(0)

  fun xpProgressInLevel(xp: Int): Float {
    val safeXp = xp.coerceAtLeast(0)
    val level = levelForXp(safeXp)
    if (level >= LEVEL_THRESHOLDS.size) {
      return 1f
    }
    val start = LEVEL_THRESHOLDS[level - 1]
    val end = LEVEL_THRESHOLDS[level]
    val span = (end - start).coerceAtLeast(1)
    return ((safeXp - start).toFloat() / span.toFloat()).coerceIn(0f, 1f)
  }

  fun houseTierForStreak(streakDays: Int): CatHouseTier =
    when {
      streakDays >= 90 -> CatHouseTier.CELESTIAL
      streakDays >= 60 -> CatHouseTier.GOLD
      streakDays >= 30 -> CatHouseTier.CRYSTAL
      streakDays >= 10 -> CatHouseTier.BRICK
      streakDays >= 5 -> CatHouseTier.LANTERN
      else -> CatHouseTier.WOOD
    }

  fun unlockedHouseStylesFor(streakDays: Int): Set<CatHouseStyle> {
    val safeStreak = streakDays.coerceAtLeast(0)
    return CatHouseStyle.entries
      .takeWhile { safeStreak >= it.unlockStreakDays }
      .ifEmpty { listOf(CatHouseStyle.COTTAGE) }
      .toSet()
  }

  fun unlockedHouseStylesForXp(xp: Int): Set<CatHouseStyle> {
    val level = levelForXp(xp)
    return CatHouseStyle.entries
      .filter { level >= it.unlockLevel }
      .ifEmpty { listOf(CatHouseStyle.COTTAGE) }
      .toSet()
  }

  fun unlockedHouseStylesForState(state: DeskBuddyState): Set<CatHouseStyle> {
    val lastOrdinal = CatHouseStyle.entries.lastIndex
    val highestByXpOrdinal = unlockedHouseStylesForXp(state.xp).maxOfOrNull { it.ordinal } ?: 0
    val baseMaxOrdinal = maxOf(highestByXpOrdinal, state.highestEarnedHouseOrdinal).coerceIn(0, lastOrdinal)
    val maxAccessibleOrdinal =
      when (state.houseHealth) {
        HouseHealthState.INTACT,
        HouseHealthState.RUINED -> baseMaxOrdinal
        HouseHealthState.DOWNGRADED -> minOf(baseMaxOrdinal, state.activeHouseCapOrdinal).coerceIn(0, lastOrdinal)
        HouseHealthState.COLLAPSED -> state.activeHouseCapOrdinal.coerceIn(0, lastOrdinal)
      }
    return CatHouseStyle.entries
      .filter { it.ordinal <= maxAccessibleOrdinal }
      .ifEmpty { listOf(CatHouseStyle.COTTAGE) }
      .toSet()
  }

  fun resolveHouseStyleForState(state: DeskBuddyState): CatHouseStyle {
    val unlocked = unlockedHouseStylesForState(state)
    val selected = state.selectedHouseStyle
    if (selected != null && selected in unlocked) {
      return selected
    }
    return unlocked.maxByOrNull { it.ordinal } ?: CatHouseStyle.COTTAGE
  }

  fun resolveHouseStyle(
    streakDays: Int,
    selectedOverride: CatHouseStyle?,
  ): CatHouseStyle {
    val unlocked = unlockedHouseStylesFor(streakDays)
    if (selectedOverride != null && selectedOverride in unlocked) {
      return selectedOverride
    }
    return unlocked.maxByOrNull { it.unlockStreakDays } ?: CatHouseStyle.COTTAGE
  }

  fun isStreakActive(
    state: DeskBuddyState,
    epochDay: Long,
  ): Boolean {
    if (state.houseHealth != HouseHealthState.INTACT) return false
    val lastDay = state.lastActiveEpochDay
    if (lastDay <= 0L) return false
    if (epochDay <= lastDay) return true
    val gapDays = epochDay - lastDay
    val maxGraceGap = if (state.streakDays >= 7) 2L else 1L
    return state.streakDays >= 2 && gapDays <= maxGraceGap
  }

  fun monthKeyForEpochDay(epochDay: Long): Int {
    if (epochDay <= 0L) return 0
    val date = LocalDate.ofEpochDay(epochDay)
    return date.year * 12 + date.monthValue
  }

  fun flameEvoStageFor(
    streakDays: Int,
    houseHealth: HouseHealthState,
    isStreakLit: Boolean,
  ): FlameEvoStage {
    if (houseHealth != HouseHealthState.INTACT || !isStreakLit) {
      return FlameEvoStage.STAGE_0
    }
    return FlameEvoStage.entries.lastOrNull { streakDays >= it.minStreakDays } ?: FlameEvoStage.STAGE_0
  }

  fun normalizeMonthAndEvaluateDecay(
    state: DeskBuddyState,
    epochDay: Long,
  ): DeskBuddyState {
    if (isClockRegressed(state, epochDay)) {
      return state
    }
    val monthNormalized = normalizeMonth(state, epochDay)
    val lastOrdinal = CatHouseStyle.entries.lastIndex
    val highestEarned = maxOf(
      monthNormalized.highestEarnedHouseOrdinal,
      unlockedMaxOrdinalFromXp(monthNormalized.xp),
    ).coerceIn(0, lastOrdinal)

    if (monthNormalized.houseHealth == HouseHealthState.COLLAPSED) {
      return evaluateCollapsedRebuildMiss(monthNormalized, epochDay, highestEarned)
    }

    if (monthNormalized.lastActiveEpochDay <= 0L) {
      return if (monthNormalized.houseHealth == HouseHealthState.INTACT) {
        syncIntactHouseCeiling(monthNormalized)
      } else {
        preserveDecayedState(monthNormalized, epochDay, highestEarned)
      }
    }

    val preDecayStreak =
      if (monthNormalized.houseHealth == HouseHealthState.INTACT) {
        monthNormalized.streakDays.coerceAtLeast(1)
      } else {
        monthNormalized.preRuinStreakDays.coerceAtLeast(1)
      }
    val anchorStyleOrdinal =
      if (monthNormalized.houseHealth == HouseHealthState.INTACT) {
        highestEarned
      } else {
        maxOf(monthNormalized.preRuinStyleOrdinal, highestEarned).coerceIn(0, lastOrdinal)
      }
    val unexcusedMissed = unexcusedMissedDays(
      lastActiveEpochDay = monthNormalized.lastActiveEpochDay,
      preDecayStreak = preDecayStreak,
      epochDay = epochDay,
    )

    return when {
      unexcusedMissed >= COLLAPSE_UNEXCUSED_DAYS.toLong() ->
        transitionToCollapsed(monthNormalized, epochDay, highestEarned)

      unexcusedMissed >= DOWNGRADE_UNEXCUSED_DAYS && highestEarned > 0 ->
        transitionToDowngraded(
          state = monthNormalized,
          epochDay = epochDay,
          highestEarned = highestEarned,
          preDecayStreak = preDecayStreak,
          anchorStyleOrdinal = anchorStyleOrdinal,
          unexcusedMissed = unexcusedMissed,
        )

      unexcusedMissed >= 1L && monthNormalized.houseHealth == HouseHealthState.INTACT ->
        monthNormalized.copy(
          houseHealth = HouseHealthState.RUINED,
          highestEarnedHouseOrdinal = highestEarned,
          activeHouseCapOrdinal = highestEarned,
          preRuinStreakDays = preDecayStreak,
          preRuinStyleOrdinal = anchorStyleOrdinal,
          ruinedSinceEpochDay = epochDay,
          streakDays = 1,
        )

      monthNormalized.houseHealth == HouseHealthState.INTACT ->
        syncIntactHouseCeiling(monthNormalized)

      else -> preserveDecayedState(monthNormalized, epochDay, highestEarned)
    }
  }

  fun useRestorePoint(
    state: DeskBuddyState,
    epochDay: Long,
  ): DeskBuddyState {
    if (isClockRegressed(state, epochDay)) {
      return state
    }
    val evaluated = normalizeMonthAndEvaluateDecay(state, epochDay)
    if (
      evaluated.houseHealth == HouseHealthState.INTACT ||
      evaluated.houseHealth == HouseHealthState.COLLAPSED ||
      evaluated.monthlyRestoreRemaining <= 0
    ) {
      return evaluated
    }
    val lastOrdinal = CatHouseStyle.entries.lastIndex
    val highestEarned = maxOf(
      evaluated.highestEarnedHouseOrdinal,
      unlockedMaxOrdinalFromXp(evaluated.xp),
    ).coerceIn(0, lastOrdinal)
    val restoredStyleOrdinal = maxOf(evaluated.preRuinStyleOrdinal, highestEarned).coerceIn(0, lastOrdinal)
    val restoredStreak = evaluated.preRuinStreakDays.coerceAtLeast(1)
    return evaluated.copy(
      houseHealth = HouseHealthState.INTACT,
      streakDays = restoredStreak,
      highestEarnedHouseOrdinal = highestEarned,
      activeHouseCapOrdinal = restoredStyleOrdinal,
      preRuinStreakDays = restoredStreak,
      preRuinStyleOrdinal = restoredStyleOrdinal,
      lastActiveEpochDay = epochDay,
      ruinedSinceEpochDay = 0L,
      renovationMinutes = 0,
      renovationDayCount = 0,
      lastRenovationEpochDay = 0L,
      renovationTodayMinutes = 0,
      rebuildStreakDays = 0,
      rebuildMinutes = 0,
      lastRebuildEpochDay = 0L,
      rebuildTodayMinutes = 0,
      monthlyRestoreRemaining = evaluated.monthlyRestoreRemaining - 1,
    )
  }

  fun nextRebuildTargetFor(state: DeskBuddyState): HeavyRebuildTarget? {
    if (state.houseHealth == HouseHealthState.INTACT || state.houseHealth == HouseHealthState.RUINED) {
      return null
    }
    val lastOrdinal = CatHouseStyle.entries.lastIndex
    val highestEarned = maxOf(
      state.highestEarnedHouseOrdinal,
      unlockedMaxOrdinalFromXp(state.xp),
    ).coerceIn(0, lastOrdinal)
    return when (state.houseHealth) {
      HouseHealthState.COLLAPSED ->
        when {
          highestEarned == 0 ->
            HeavyRebuildTarget(
              style = CatHouseStyle.COTTAGE,
              requiredDays = COTTAGE_COLLAPSE_REBUILD_DAYS,
              requiredMinutes = COTTAGE_COLLAPSE_REBUILD_MINUTES,
            )
          state.activeHouseCapOrdinal < highestEarned -> {
            val nextOrdinal = (state.activeHouseCapOrdinal + 1).coerceIn(0, lastOrdinal)
            val nextStyle = CatHouseStyle.entries[nextOrdinal]
            HEAVY_REBUILD_TARGETS.firstOrNull { it.style == nextStyle }
          }
          else -> {
            val targetStyle = CatHouseStyle.entries[highestEarned]
            HEAVY_REBUILD_TARGETS.firstOrNull { it.style == targetStyle }
          }
        }
      HouseHealthState.DOWNGRADED -> {
        if (state.activeHouseCapOrdinal >= highestEarned) {
          null
        } else {
          val nextOrdinal = (state.activeHouseCapOrdinal + 1).coerceIn(0, lastOrdinal)
          val nextStyle = CatHouseStyle.entries[nextOrdinal]
          HeavyRebuildTarget(
            style = nextStyle,
            requiredDays = STEP_REBUILD_DAYS,
            requiredMinutes = STEP_REBUILD_MINUTES,
          )
        }
      }
      HouseHealthState.INTACT,
      HouseHealthState.RUINED -> null
    }
  }

  /** Returns remaining unexcused days before a ruined or downgraded house decays further, or 0 if intact/collapsed. */
  fun daysUntilNextDecayStep(
    state: DeskBuddyState,
    epochDay: Long,
  ): Int {
    if (
      state.houseHealth == HouseHealthState.INTACT ||
      state.houseHealth == HouseHealthState.COLLAPSED ||
      state.lastActiveEpochDay <= 0L
    ) {
      return 0
    }
    val highestEarned = maxOf(
      state.highestEarnedHouseOrdinal,
      unlockedMaxOrdinalFromXp(state.xp),
    ).coerceIn(0, CatHouseStyle.entries.lastIndex)
    val unexcusedMissed = unexcusedMissedDays(
      lastActiveEpochDay = state.lastActiveEpochDay,
      preDecayStreak = state.preRuinStreakDays.coerceAtLeast(1),
      epochDay = epochDay,
    )
    return when (state.houseHealth) {
      HouseHealthState.RUINED -> {
        val threshold = if (highestEarned == 0) COLLAPSE_UNEXCUSED_DAYS.toLong() else DOWNGRADE_UNEXCUSED_DAYS
        (threshold - unexcusedMissed).coerceAtLeast(1L).toInt()
      }
      HouseHealthState.DOWNGRADED ->
        (COLLAPSE_UNEXCUSED_DAYS.toLong() - unexcusedMissed).coerceAtLeast(1L).toInt()
      HouseHealthState.INTACT,
      HouseHealthState.COLLAPSED -> 0
    }
  }

  fun unlockedAccessoriesFor(state: DeskBuddyState): Set<CatAccessory> {
    val base = unlockedAccessoriesFor(
      totalListenMinutes = state.totalListenMinutes,
      totalLikes = state.totalLikes,
      streakDays = state.streakDays,
      xp = state.xp,
    )
    return if (state.houseHealth == HouseHealthState.INTACT) {
      base
    } else {
      base - STREAK_GATED_ACCESSORIES
    }
  }

  fun unlockedAccessoriesFor(
    totalListenMinutes: Int,
    totalLikes: Int,
    streakDays: Int,
    xp: Int,
  ): Set<CatAccessory> {
    val level = levelForXp(xp)
    return buildSet {
      add(CatAccessory.NONE)
      add(CatAccessory.BELL_COLLAR)
      if (totalListenMinutes >= 30) add(CatAccessory.SCARF)
      if (level >= 2) add(CatAccessory.BEANIE)
      if (totalListenMinutes >= 45) add(CatAccessory.RIBBON_CAP)
      if (level >= 3) add(CatAccessory.VINYL_TOY)
      if (streakDays >= 3) add(CatAccessory.NIGHTCAP)
      if (level >= 4) add(CatAccessory.ROUND_SPECS)
      if (totalLikes >= 15) add(CatAccessory.SUNGLASSES)
      if (streakDays >= 5) add(CatAccessory.BOWTIE)
      if (level >= 5) add(CatAccessory.HEADPHONES)
      if (streakDays >= 7) add(CatAccessory.YARN_BALL)
      if (level >= 7) add(CatAccessory.HEART_CHARM)
      if (streakDays >= 14) add(CatAccessory.WIZARD_HAT)
      if (level >= 9) add(CatAccessory.CROWN)
    }
  }

  fun resolveEffectiveProps(
    equippedHead: CatAccessory = CatAccessory.NONE,
    equippedEye: CatAccessory = CatAccessory.NONE,
    equippedNeck: CatAccessory = CatAccessory.NONE,
    equippedSide: CatAccessory = CatAccessory.NONE,
    context: DeskBuddyVisualContext,
    unlockedAccessories: Set<CatAccessory> = CatAccessory.entries.toSet(),
  ): ResolvedCatProps {
    val normalizedHead =
      equippedHead.takeIf { it.slot == AccessorySlot.HEAD && it in unlockedAccessories } ?: CatAccessory.NONE
    val normalizedEye =
      equippedEye.takeIf { it.slot == AccessorySlot.EYE && it in unlockedAccessories } ?: CatAccessory.NONE
    val normalizedNeck =
      equippedNeck.takeIf { it.slot == AccessorySlot.NECK && it in unlockedAccessories } ?: CatAccessory.NONE
    val normalizedSide =
      equippedSide.takeIf { it.slot == AccessorySlot.SIDE && it in unlockedAccessories } ?: CatAccessory.NONE
    val headProp = when {
      normalizedHead != CatAccessory.NONE -> ContextualHeadProp.NONE
      context.isSleepTimerActive || context.isSleepMusic || context.hourOfDay >= 22 || context.hourOfDay < 5 ->
        ContextualHeadProp.NIGHTCAP_BLANKET
      context.hasExternalAudioOutput -> ContextualHeadProp.HEADPHONES
      else -> ContextualHeadProp.NONE
    }
    val showMorningCoffee = !context.isPlaying && context.hourOfDay in 5..9
    return ResolvedCatProps(
      equippedHead = normalizedHead,
      equippedEye = normalizedEye,
      equippedNeck = normalizedNeck,
      equippedSide = normalizedSide,
      headProp = headProp,
      showMorningCoffee = showMorningCoffee,
    )
  }

  fun resolveAnimationAndMood(
    state: DeskBuddyState,
    context: DeskBuddyVisualContext,
    nowMs: Long,
  ): Pair<CatAnimationState, CatMood> {
    if (context.recentlyLiked) {
      return CatAnimationState.HAPPY_HOP to CatMood.HAPPY
    }
    if (context.isPlaying) {
      if (context.isSleepMusic) {
        return if (context.sleepMusicElapsedMs >= SLEEP_MUSIC_PREP_MS) {
          CatAnimationState.SLEEP_CURL to CatMood.SLEEPY
        } else {
          drowsyPreparationPose(nowMs)
        }
      }
      return CatAnimationState.DANCE_BOB to CatMood.GROOVY
    }
    val isNight = context.hourOfDay >= 23 || context.hourOfDay < 5
    val drowsyAtMs = if (isNight) NIGHT_DROWSY_IDLE_MS else DAY_DROWSY_IDLE_MS
    val sleepAtMs = if (isNight) NIGHT_SLEEP_IDLE_MS else DAY_SLEEP_IDLE_MS
    if (context.isSleepTimerActive || context.hoursSinceLastSeen >= 48L || context.idleMs >= sleepAtMs) {
      return CatAnimationState.SLEEP_CURL to CatMood.SLEEPY
    }
    if (context.idleMs >= drowsyAtMs) {
      return drowsyPreparationPose(nowMs)
    }
    if (state.isParked) {
      return CatAnimationState.IDLE_SIT to CatMood.CONTENT
    }
    val slot = (nowMs.coerceAtLeast(0L) / YAWN_PERIOD_MS) % YAWN_CYCLE_SLOTS
    return if (slot == 0L) {
      CatAnimationState.YAWN to CatMood.COZY
    } else {
      CatAnimationState.WALK_1 to CatMood.CONTENT
    }
  }

  private fun drowsyPreparationPose(nowMs: Long): Pair<CatAnimationState, CatMood> {
    val drowsyYawn = ((nowMs.coerceAtLeast(0L) / DROWSY_YAWN_PERIOD_MS) % 2L) == 0L
    return (if (drowsyYawn) CatAnimationState.YAWN else CatAnimationState.IDLE_SIT) to CatMood.COZY
  }

  fun applyPlaybackSeconds(
    state: DeskBuddyState,
    additionalSeconds: Int,
    epochDay: Long,
  ): DeskBuddyState {
    if (additionalSeconds <= 0) return state
    val combinedSeconds = state.pendingPlaySeconds.coerceIn(0, 59) + additionalSeconds
    val fullMinutes = combinedSeconds / 60
    val remainderSeconds = combinedSeconds % 60
    var updated = state
    repeat(fullMinutes) {
      updated = applyListeningMinute(updated, epochDay)
    }
    return updated.copy(pendingPlaySeconds = remainderSeconds)
  }

  fun applyListeningMinute(
    state: DeskBuddyState,
    epochDay: Long,
  ): DeskBuddyState {
    if (isClockRegressed(state, epochDay)) return state
    val evaluated = normalizeMonthAndEvaluateDecay(state, epochDay)
    val dayState = normalizeXpDay(evaluated, epochDay)
    val remaining = (MAX_DAILY_LISTEN_XP - dayState.dailyListenXp.coerceAtLeast(0)).coerceAtLeast(0)
    val granted = XP_PER_LISTEN_MINUTE.coerceAtMost(remaining)
    val withMonthlyRestore = applyMonthlyRestoreMinute(
      state = dayState.copy(dailyListenXp = dayState.dailyListenXp.coerceAtLeast(0) + granted),
      epochDay = epochDay,
    )

    return when (withMonthlyRestore.houseHealth) {
      HouseHealthState.INTACT -> {
        val updated = applyActivity(
          state = withMonthlyRestore,
          epochDay = epochDay,
          xpDelta = granted,
          minutesDelta = 1,
        )
        syncIntactHouseCeiling(updated)
      }

      HouseHealthState.RUINED ->
        advanceRuinedRenovation(
          state = withMonthlyRestore.copy(
            xp = (withMonthlyRestore.xp.coerceAtLeast(0) + granted).coerceAtLeast(0),
            totalListenMinutes = withMonthlyRestore.totalListenMinutes.coerceAtLeast(0) + 1,
            lastActiveEpochDay = safeForwardEpochDay(withMonthlyRestore.lastActiveEpochDay, epochDay),
          ),
          epochDay = epochDay,
        )

      HouseHealthState.DOWNGRADED ->
        advanceDowngradedStepRebuild(
          state = withMonthlyRestore.copy(
            xp = (withMonthlyRestore.xp.coerceAtLeast(0) + granted).coerceAtLeast(0),
            totalListenMinutes = withMonthlyRestore.totalListenMinutes.coerceAtLeast(0) + 1,
            lastActiveEpochDay = safeForwardEpochDay(withMonthlyRestore.lastActiveEpochDay, epochDay),
          ),
          epochDay = epochDay,
        )

      HouseHealthState.COLLAPSED ->
        advanceCollapsedHeavyRebuild(
          state = withMonthlyRestore.copy(
            xp = (withMonthlyRestore.xp.coerceAtLeast(0) + granted).coerceAtLeast(0),
            totalListenMinutes = withMonthlyRestore.totalListenMinutes.coerceAtLeast(0) + 1,
            lastActiveEpochDay = safeForwardEpochDay(withMonthlyRestore.lastActiveEpochDay, epochDay),
          ),
          epochDay = epochDay,
        )
    }
  }

  fun applyLikeReward(
    state: DeskBuddyState,
    nowMs: Long,
    epochDay: Long,
  ): DeskBuddyState {
    if (isClockRegressed(state, epochDay)) return state
    if (state.lastLikeAtMs > 0L && (nowMs - state.lastLikeAtMs) in 0L until LIKE_COOLDOWN_MS) {
      return state
    }
    val evaluated = normalizeMonthAndEvaluateDecay(state, epochDay)
    val dayState = normalizeXpDay(evaluated, epochDay)
    val remaining = (MAX_DAILY_LIKE_XP - dayState.dailyLikeXp.coerceAtLeast(0)).coerceAtLeast(0)
    val granted = XP_PER_LIKE.coerceAtMost(remaining)
    val withDailyLike = dayState.copy(dailyLikeXp = dayState.dailyLikeXp.coerceAtLeast(0) + granted)
    return if (withDailyLike.houseHealth == HouseHealthState.INTACT) {
      syncIntactHouseCeiling(
        applyActivity(
          state = withDailyLike,
          epochDay = epochDay,
          xpDelta = granted,
          likesDelta = 1,
          newLikeAtMs = nowMs,
        ),
      )
    } else {
      withDailyLike.copy(
        xp = (withDailyLike.xp.coerceAtLeast(0) + granted).coerceAtLeast(0),
        totalLikes = withDailyLike.totalLikes.coerceAtLeast(0) + 1,
        lastLikeAtMs = nowMs,
      )
    }
  }

  fun applyPetReward(
    state: DeskBuddyState,
    nowMs: Long,
    epochDay: Long,
  ): DeskBuddyState {
    if (isClockRegressed(state, epochDay)) return state
    if (state.lastPetAtMs > 0L && (nowMs - state.lastPetAtMs) in 0L until PET_COOLDOWN_MS) {
      return state
    }
    val evaluated = normalizeMonthAndEvaluateDecay(state, epochDay)
    val dayState = normalizeXpDay(evaluated, epochDay)
    val remaining = (MAX_DAILY_PET_XP - dayState.dailyPetXp.coerceAtLeast(0)).coerceAtLeast(0)
    val granted = XP_PER_PET.coerceAtMost(remaining)
    val withDailyPet = dayState.copy(dailyPetXp = dayState.dailyPetXp.coerceAtLeast(0) + granted)
    return if (withDailyPet.houseHealth == HouseHealthState.INTACT) {
      syncIntactHouseCeiling(
        applyActivity(
          state = withDailyPet,
          epochDay = epochDay,
          xpDelta = granted,
          newPetAtMs = nowMs,
        ),
      )
    } else {
      withDailyPet.copy(
        xp = (withDailyPet.xp.coerceAtLeast(0) + granted).coerceAtLeast(0),
        lastPetAtMs = nowMs,
      )
    }
  }

  private fun unlockedMaxOrdinalFromXp(xp: Int): Int =
    unlockedHouseStylesForXp(xp).maxOfOrNull { it.ordinal } ?: 0

  private fun isClockRegressed(
    state: DeskBuddyState,
    epochDay: Long,
  ): Boolean {
    if (epochDay <= 0L) return true
    val latestKnownDay = maxOf(
      state.lastActiveEpochDay,
      state.lastRenovationEpochDay,
      state.lastRebuildEpochDay,
      state.lastMonthlyActiveEpochDay,
    )
    if (latestKnownDay > 0L && epochDay < latestKnownDay) return true
    val currentMonthKey = monthKeyForEpochDay(epochDay)
    return state.restoreMonthKey > 0 && currentMonthKey < state.restoreMonthKey
  }

  private fun normalizeMonth(
    state: DeskBuddyState,
    epochDay: Long,
  ): DeskBuddyState {
    val currentMonthKey = monthKeyForEpochDay(epochDay)
    if (currentMonthKey <= 0) return state
    if (state.restoreMonthKey <= 0) {
      return state.copy(restoreMonthKey = currentMonthKey)
    }
    if (currentMonthKey > state.restoreMonthKey) {
      return state.copy(
        restoreMonthKey = currentMonthKey,
        monthlyRestoreRemaining = BASELINE_MONTHLY_RESTORE_POINTS,
        monthlyRestoreEarned = 0,
        monthlyEarnedMinutesPool = 0,
        monthlyConsecutiveDays = 0,
        lastMonthlyActiveEpochDay = 0L,
      )
    }
    return state
  }

  private fun evaluateCollapsedRebuildMiss(
    state: DeskBuddyState,
    epochDay: Long,
    highestEarned: Int,
  ): DeskBuddyState {
    val brokeRebuild = state.lastRebuildEpochDay > 0L && epochDay - state.lastRebuildEpochDay > 1L
    val nextToday =
      if (brokeRebuild || (state.lastRebuildEpochDay > 0L && epochDay > state.lastRebuildEpochDay)) {
        0
      } else {
        state.rebuildTodayMinutes
      }
    return state.copy(
      highestEarnedHouseOrdinal = highestEarned,
      activeHouseCapOrdinal = state.activeHouseCapOrdinal.coerceIn(0, highestEarned),
      streakDays = 0,
      rebuildStreakDays = if (brokeRebuild) 0 else state.rebuildStreakDays,
      rebuildTodayMinutes = nextToday,
    )
  }

  private fun preserveDecayedState(
    state: DeskBuddyState,
    epochDay: Long,
    highestEarned: Int,
  ): DeskBuddyState {
    val nextRenovationToday =
      if (state.lastRenovationEpochDay > 0L && epochDay > state.lastRenovationEpochDay) 0
      else state.renovationTodayMinutes
    val brokeRebuild = state.lastRebuildEpochDay > 0L && epochDay - state.lastRebuildEpochDay > 1L
    val nextRebuildToday =
      if (brokeRebuild || (state.lastRebuildEpochDay > 0L && epochDay > state.lastRebuildEpochDay)) 0
      else state.rebuildTodayMinutes
    return when (state.houseHealth) {
      HouseHealthState.RUINED ->
        state.copy(
          highestEarnedHouseOrdinal = highestEarned,
          renovationTodayMinutes = nextRenovationToday,
        )
      HouseHealthState.DOWNGRADED ->
        state.copy(
          highestEarnedHouseOrdinal = highestEarned,
          rebuildStreakDays = if (brokeRebuild) 0 else state.rebuildStreakDays,
          rebuildTodayMinutes = nextRebuildToday,
        )
      HouseHealthState.INTACT,
      HouseHealthState.COLLAPSED -> state
    }
  }

  private fun transitionToDowngraded(
    state: DeskBuddyState,
    epochDay: Long,
    highestEarned: Int,
    preDecayStreak: Int,
    anchorStyleOrdinal: Int,
    unexcusedMissed: Long,
  ): DeskBuddyState {
    val dropCount = (1L + (unexcusedMissed - 3L) / 3L).toInt()
    val targetCap = (anchorStyleOrdinal - dropCount).coerceAtLeast(0)
    val wasDowngraded = state.houseHealth == HouseHealthState.DOWNGRADED
    val nextCap =
      if (wasDowngraded) {
        minOf(state.activeHouseCapOrdinal.coerceIn(0, anchorStyleOrdinal), targetCap)
      } else {
        targetCap
      }
    val brokeRebuild =
      wasDowngraded && state.lastRebuildEpochDay > 0L && epochDay - state.lastRebuildEpochDay > 1L
    val nextRebuildToday =
      if (!wasDowngraded || brokeRebuild || (state.lastRebuildEpochDay > 0L && epochDay > state.lastRebuildEpochDay)) {
        0
      } else {
        state.rebuildTodayMinutes
      }
    return state.copy(
      houseHealth = HouseHealthState.DOWNGRADED,
      highestEarnedHouseOrdinal = highestEarned,
      activeHouseCapOrdinal = nextCap,
      preRuinStreakDays = preDecayStreak,
      preRuinStyleOrdinal = anchorStyleOrdinal,
      ruinedSinceEpochDay = if (state.ruinedSinceEpochDay > 0L) state.ruinedSinceEpochDay else epochDay,
      streakDays = 1,
      renovationMinutes = 0,
      renovationDayCount = 0,
      lastRenovationEpochDay = 0L,
      renovationTodayMinutes = 0,
      rebuildStreakDays = if (wasDowngraded && !brokeRebuild) state.rebuildStreakDays else 0,
      rebuildTodayMinutes = nextRebuildToday,
    )
  }

  private fun transitionToCollapsed(
    state: DeskBuddyState,
    epochDay: Long,
    highestEarned: Int,
  ): DeskBuddyState =
    state.copy(
      houseHealth = HouseHealthState.COLLAPSED,
      highestEarnedHouseOrdinal = highestEarned,
      activeHouseCapOrdinal = 0,
      streakDays = 0,
      preRuinStreakDays = 0,
      preRuinStyleOrdinal = 0,
      ruinedSinceEpochDay = if (state.ruinedSinceEpochDay > 0L) state.ruinedSinceEpochDay else epochDay,
      renovationMinutes = 0,
      renovationDayCount = 0,
      lastRenovationEpochDay = 0L,
      renovationTodayMinutes = 0,
      rebuildStreakDays = 0,
      rebuildMinutes = 0,
      lastRebuildEpochDay = 0L,
      rebuildTodayMinutes = 0,
    )

  private fun canEarnMonthlyRestore(
    earnedTokens: Int,
    remainingTokens: Int,
  ): Boolean =
    (BASELINE_MONTHLY_RESTORE_POINTS + earnedTokens) < MAX_MONTHLY_RESTORE_POINTS &&
      remainingTokens < MAX_MONTHLY_RESTORE_POINTS

  private fun applyMonthlyRestoreMinute(
    state: DeskBuddyState,
    epochDay: Long,
  ): DeskBuddyState {
    if (isClockRegressed(state, epochDay)) return state
    var remainingTokens = state.monthlyRestoreRemaining
    var earnedTokens = state.monthlyRestoreEarned
    var minutesPool = state.monthlyEarnedMinutesPool + 1
    var consecutiveDays = state.monthlyConsecutiveDays
    var lastMonthlyDay = state.lastMonthlyActiveEpochDay

    if (epochDay > lastMonthlyDay) {
      consecutiveDays =
        if (lastMonthlyDay > 0L && epochDay == lastMonthlyDay + 1L) {
          consecutiveDays + 1
        } else {
          1
        }
      lastMonthlyDay = epochDay
      if (
        consecutiveDays % RESTORE_EARN_STREAK_DAYS == 0 &&
        canEarnMonthlyRestore(earnedTokens, remainingTokens)
      ) {
        earnedTokens += 1
        remainingTokens += 1
      }
    }

    if (minutesPool >= RESTORE_EARN_MINUTES_THRESHOLD) {
      minutesPool -= RESTORE_EARN_MINUTES_THRESHOLD
      if (canEarnMonthlyRestore(earnedTokens, remainingTokens)) {
        earnedTokens += 1
        remainingTokens += 1
      }
    }

    return state.copy(
      monthlyRestoreRemaining = remainingTokens.coerceAtMost(MAX_MONTHLY_RESTORE_POINTS),
      monthlyRestoreEarned = earnedTokens,
      monthlyEarnedMinutesPool = minutesPool,
      monthlyConsecutiveDays = consecutiveDays,
      lastMonthlyActiveEpochDay = lastMonthlyDay,
    )
  }

  private fun safeForwardEpochDay(
    previousDay: Long,
    epochDay: Long,
  ): Long =
    when {
      epochDay <= 0L -> previousDay
      previousDay <= 0L -> epochDay
      else -> maxOf(previousDay, epochDay)
    }

  private fun syncIntactHouseCeiling(state: DeskBuddyState): DeskBuddyState {
    val lastOrdinal = CatHouseStyle.entries.lastIndex
    val highestEarned = maxOf(
      state.highestEarnedHouseOrdinal,
      unlockedMaxOrdinalFromXp(state.xp),
    ).coerceIn(0, lastOrdinal)
    return state.copy(
      highestEarnedHouseOrdinal = highestEarned,
      activeHouseCapOrdinal = highestEarned,
      preRuinStreakDays = state.streakDays.coerceAtLeast(1),
      preRuinStyleOrdinal = highestEarned,
    )
  }

  private fun advanceRuinedRenovation(
    state: DeskBuddyState,
    epochDay: Long,
  ): DeskBuddyState {
    if (epochDay <= 0L || (state.lastRenovationEpochDay > 0L && epochDay < state.lastRenovationEpochDay)) {
      return state
    }
    val isNewDay = state.lastRenovationEpochDay != epochDay
    val currentToday = if (isNewDay) 0 else state.renovationTodayMinutes
    if (currentToday >= RENOVATION_DAILY_MINUTE_CAP) {
      return state
    }
    val nextToday = currentToday + 1
    val nextTotal = state.renovationMinutes + 1
    val nextDayCount = if (isNewDay) state.renovationDayCount + 1 else state.renovationDayCount
    val updated = state.copy(
      renovationMinutes = nextTotal,
      renovationDayCount = nextDayCount,
      lastRenovationEpochDay = epochDay,
      renovationTodayMinutes = nextToday,
    )
    if (nextTotal >= RENOVATION_TARGET_MINUTES && nextDayCount >= RENOVATION_REQUIRED_DAYS) {
      val highestEarned = maxOf(
        updated.highestEarnedHouseOrdinal,
        unlockedMaxOrdinalFromXp(updated.xp),
      ).coerceIn(0, CatHouseStyle.entries.lastIndex)
      return updated.copy(
        houseHealth = HouseHealthState.INTACT,
        streakDays = 2,
        highestEarnedHouseOrdinal = highestEarned,
        activeHouseCapOrdinal = highestEarned,
        preRuinStreakDays = 2,
        preRuinStyleOrdinal = highestEarned,
        ruinedSinceEpochDay = 0L,
        renovationMinutes = 0,
        renovationDayCount = 0,
        lastRenovationEpochDay = 0L,
        renovationTodayMinutes = 0,
      )
    }
    return updated
  }

  private fun advanceDowngradedStepRebuild(
    state: DeskBuddyState,
    epochDay: Long,
  ): DeskBuddyState {
    if (epochDay <= 0L || (state.lastRebuildEpochDay > 0L && epochDay < state.lastRebuildEpochDay)) {
      return state
    }
    val isNewDay = state.lastRebuildEpochDay != epochDay
    val baseStreakDays =
      if (isNewDay && state.lastRebuildEpochDay > 0L && epochDay - state.lastRebuildEpochDay > 1L) {
        0
      } else {
        state.rebuildStreakDays
      }
    val nextToday = (if (isNewDay) 0 else state.rebuildTodayMinutes) + 1
    val nextMinutes = state.rebuildMinutes + 1
    val nextStreakDays =
      if (nextToday == STEP_REBUILD_QUALIFYING_DAY_MINUTES) baseStreakDays + 1 else baseStreakDays

    val highestEarned = maxOf(
      state.highestEarnedHouseOrdinal,
      unlockedMaxOrdinalFromXp(state.xp),
    ).coerceIn(0, CatHouseStyle.entries.lastIndex)

    if (nextStreakDays >= STEP_REBUILD_DAYS && nextMinutes >= STEP_REBUILD_MINUTES) {
      val nextCap = (state.activeHouseCapOrdinal + 1).coerceAtMost(highestEarned)
      return if (nextCap >= highestEarned) {
        val restoredStreak = STEP_REBUILD_DAYS.coerceAtLeast(1)
        state.copy(
          houseHealth = HouseHealthState.INTACT,
          highestEarnedHouseOrdinal = highestEarned,
          activeHouseCapOrdinal = highestEarned,
          streakDays = restoredStreak,
          preRuinStreakDays = restoredStreak,
          preRuinStyleOrdinal = highestEarned,
          ruinedSinceEpochDay = 0L,
          rebuildStreakDays = 0,
          rebuildMinutes = 0,
          lastRebuildEpochDay = 0L,
          rebuildTodayMinutes = 0,
        )
      } else {
        state.copy(
          highestEarnedHouseOrdinal = highestEarned,
          activeHouseCapOrdinal = nextCap,
          rebuildStreakDays = 0,
          rebuildMinutes = 0,
          lastRebuildEpochDay = epochDay,
          rebuildTodayMinutes = nextToday,
        )
      }
    }

    return state.copy(
      highestEarnedHouseOrdinal = highestEarned,
      rebuildStreakDays = nextStreakDays,
      rebuildMinutes = nextMinutes,
      lastRebuildEpochDay = epochDay,
      rebuildTodayMinutes = nextToday,
    )
  }

  private fun advanceCollapsedHeavyRebuild(
    state: DeskBuddyState,
    epochDay: Long,
  ): DeskBuddyState {
    if (epochDay <= 0L || (state.lastRebuildEpochDay > 0L && epochDay < state.lastRebuildEpochDay)) {
      return state
    }
    val isNewDay = state.lastRebuildEpochDay != epochDay
    val baseStreakDays =
      if (isNewDay && state.lastRebuildEpochDay > 0L && epochDay - state.lastRebuildEpochDay > 1L) {
        0
      } else {
        state.rebuildStreakDays
      }
    val nextToday = (if (isNewDay) 0 else state.rebuildTodayMinutes) + 1
    val nextMinutes = state.rebuildMinutes + 1
    val nextStreakDays =
      if (nextToday == HEAVY_REBUILD_QUALIFYING_DAY_MINUTES) baseStreakDays + 1 else baseStreakDays

    val highestEarned = maxOf(
      state.highestEarnedHouseOrdinal,
      unlockedMaxOrdinalFromXp(state.xp),
    ).coerceIn(0, CatHouseStyle.entries.lastIndex)

    var current = state.copy(
      highestEarnedHouseOrdinal = highestEarned,
      rebuildStreakDays = nextStreakDays,
      rebuildMinutes = nextMinutes,
      lastRebuildEpochDay = epochDay,
      rebuildTodayMinutes = nextToday,
    )

    if (highestEarned == 0) {
      return if (nextStreakDays >= COTTAGE_COLLAPSE_REBUILD_DAYS && nextMinutes >= COTTAGE_COLLAPSE_REBUILD_MINUTES) {
        completeCollapsedRebuild(current, highestEarned = 0)
      } else {
        current
      }
    }

    if (current.activeHouseCapOrdinal >= highestEarned) {
      return completeCollapsedRebuild(current, highestEarned)
    }

    while (current.houseHealth == HouseHealthState.COLLAPSED) {
      val target = nextRebuildTargetFor(current) ?: break
      if (current.rebuildStreakDays < target.requiredDays || current.rebuildMinutes < target.requiredMinutes) {
        break
      }
      val nextCap = (current.activeHouseCapOrdinal + 1).coerceAtMost(highestEarned)
      if (nextCap >= highestEarned) {
        current = completeCollapsedRebuild(current, highestEarned)
        break
      } else {
        current = current.copy(activeHouseCapOrdinal = nextCap)
      }
    }

    return current
  }

  private fun completeCollapsedRebuild(
    state: DeskBuddyState,
    highestEarned: Int,
  ): DeskBuddyState {
    val restoredStreak = state.rebuildStreakDays.coerceAtLeast(1)
    return state.copy(
      houseHealth = HouseHealthState.INTACT,
      activeHouseCapOrdinal = highestEarned,
      streakDays = restoredStreak,
      preRuinStreakDays = restoredStreak,
      preRuinStyleOrdinal = highestEarned,
      ruinedSinceEpochDay = 0L,
      rebuildStreakDays = 0,
      rebuildMinutes = 0,
      lastRebuildEpochDay = 0L,
      rebuildTodayMinutes = 0,
    )
  }

  private fun unexcusedMissedDays(
    lastActiveEpochDay: Long,
    preDecayStreak: Int,
    epochDay: Long,
  ): Long {
    if (lastActiveEpochDay <= 0L || epochDay <= lastActiveEpochDay) return 0L
    val graceDays = if (preDecayStreak >= 7) 1L else 0L
    val rawGap = (epochDay - lastActiveEpochDay - 1L).coerceAtLeast(0L)
    return (rawGap - graceDays).coerceAtLeast(0L)
  }

  private fun normalizeXpDay(
    state: DeskBuddyState,
    epochDay: Long,
  ): DeskBuddyState =
    if (state.xpDayEpoch <= 0L || epochDay > state.xpDayEpoch) {
      state.copy(
        xpDayEpoch = epochDay,
        dailyListenXp = 0,
        dailyLikeXp = 0,
        dailyPetXp = 0,
      )
    } else {
      state
    }

  private fun applyActivity(
    state: DeskBuddyState,
    epochDay: Long,
    xpDelta: Int,
    minutesDelta: Int = 0,
    likesDelta: Int = 0,
    newPetAtMs: Long? = null,
    newLikeAtMs: Long? = null,
  ): DeskBuddyState {
    val previousDay = state.lastActiveEpochDay
    val (nextStreak, nextActiveDay) = resolveStreak(state.streakDays, previousDay, epochDay)
    val dailyBonus =
      if (previousDay > 0L && nextActiveDay == previousDay + 1L) DAILY_STREAK_BONUS_XP else 0
    return state.copy(
      xp = (state.xp.coerceAtLeast(0) + xpDelta + dailyBonus).coerceAtLeast(0),
      totalListenMinutes = (state.totalListenMinutes.coerceAtLeast(0) + minutesDelta).coerceAtLeast(0),
      totalLikes = (state.totalLikes.coerceAtLeast(0) + likesDelta).coerceAtLeast(0),
      streakDays = nextStreak,
      lastActiveEpochDay = nextActiveDay,
      lastPetAtMs = newPetAtMs ?: state.lastPetAtMs,
      lastLikeAtMs = newLikeAtMs ?: state.lastLikeAtMs,
    )
  }

  private fun resolveStreak(
    currentStreak: Int,
    lastActiveEpochDay: Long,
    epochDay: Long,
  ): Pair<Int, Long> {
    val baseStreak = currentStreak.coerceAtLeast(1)
    return when {
      lastActiveEpochDay <= 0L -> baseStreak to epochDay
      epochDay == lastActiveEpochDay -> baseStreak to lastActiveEpochDay
      epochDay == lastActiveEpochDay + 1L -> (baseStreak + 1) to epochDay
      // Established streaks (7+ days) get a 1-day grace buffer so a single missed day preserves the flame.
      epochDay == lastActiveEpochDay + 2L && baseStreak >= 7 -> baseStreak to epochDay
      epochDay > lastActiveEpochDay + 1L -> 1 to epochDay
      else -> baseStreak to lastActiveEpochDay
    }
  }
}
