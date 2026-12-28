package vex.sonance.app.buddy

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeskBuddyProgressionTest {
  @Test
  fun parkedPositionsRemainIndependentPerSurface() {
    val initial = DeskBuddyState()
      .withParkedPosition(CatSurface.BROWSE, x = 0.85f, y = 0.15f)
      .withParkedPosition(CatSurface.PLAYER, x = 0.20f, y = 0.90f)
      .withParkedPosition(CatSurface.MINI_PLAYER, x = 0.65f, y = 0.50f)

    assertEquals(0.85f, initial.browseX, 0.001f)
    assertEquals(0.15f, initial.browseY, 0.001f)
    assertEquals(0.20f, initial.playerX, 0.001f)
    assertEquals(0.90f, initial.playerY, 0.001f)
    assertEquals(0.65f, initial.miniPlayerX, 0.001f)
  }

  @Test
  fun level1ContextualPropsWorkImmediatelyAndExplicitHeadAccessoryOverridesHeadProp() {
    val context = DeskBuddyVisualContext(
      isPlaying = false,
      hasExternalAudioOutput = true,
      isSleepTimerActive = false,
      hourOfDay = 8,
      recentlyLiked = false,
      hoursSinceLastSeen = 0L,
    )
    val level1Default = DeskBuddyProgression.resolveEffectiveProps(context = context)
    assertEquals(ContextualHeadProp.HEADPHONES, level1Default.headProp)
    assertTrue(level1Default.showMorningCoffee)

    val crownWithSpecs = DeskBuddyProgression.resolveEffectiveProps(
      equippedHead = CatAccessory.CROWN,
      equippedEye = CatAccessory.SUNGLASSES,
      equippedNeck = CatAccessory.BOWTIE,
      equippedSide = CatAccessory.YARN_BALL,
      context = context,
    )
    assertEquals(ContextualHeadProp.NONE, crownWithSpecs.headProp)
    assertEquals(CatAccessory.CROWN, crownWithSpecs.equippedHead)
    assertEquals(CatAccessory.SUNGLASSES, crownWithSpecs.equippedEye)
    assertEquals(CatAccessory.BOWTIE, crownWithSpecs.equippedNeck)
    assertEquals(CatAccessory.YARN_BALL, crownWithSpecs.equippedSide)
    assertTrue(crownWithSpecs.showMorningCoffee)
    assertTrue(crownWithSpecs.hasSideProp)

    val eyeOnlyKeepsHeadphones = DeskBuddyProgression.resolveEffectiveProps(
      equippedEye = CatAccessory.ROUND_SPECS,
      context = context,
    )
    assertEquals(ContextualHeadProp.HEADPHONES, eyeOnlyKeepsHeadphones.headProp)
    assertEquals(CatAccessory.ROUND_SPECS, eyeOnlyKeepsHeadphones.equippedEye)
  }

  @Test
  fun neglectsNeverTriggerNegativeStatsAndShowSleepyState() {
    val state = DeskBuddyState(xp = 120, isParked = false)
    val context = DeskBuddyVisualContext(
      isPlaying = false,
      hasExternalAudioOutput = false,
      isSleepTimerActive = false,
      hourOfDay = 15,
      recentlyLiked = false,
      hoursSinceLastSeen = 72L,
    )
    val (anim, mood) = DeskBuddyProgression.resolveAnimationAndMood(state, context, nowMs = 10_000L)
    assertEquals(CatAnimationState.SLEEP_CURL, anim)
    assertEquals(CatMood.SLEEPY, mood)
    assertTrue(state.xp >= 0)
  }

  @Test
  fun milestonesUnlockExpectedAccessoriesWithoutDuplicates() {
    val unlocked = DeskBuddyProgression.unlockedAccessoriesFor(
      totalListenMinutes = 60,
      totalLikes = 15,
      streakDays = 14,
      xp = 6_500,
    )
    for (accessory in CatAccessory.entries) {
      assertTrue("Expected $accessory to unlock", accessory in unlocked)
    }
    assertEquals(10, DeskBuddyProgression.levelForXp(6_500))

    val midTier = DeskBuddyProgression.unlockedAccessoriesFor(
      totalListenMinutes = 35,
      totalLikes = 10,
      streakDays = 5,
      xp = 510,
    )
    assertEquals(3, DeskBuddyProgression.levelForXp(510))
    assertTrue(CatAccessory.SCARF in midTier)
    assertTrue(CatAccessory.BEANIE in midTier)
    assertTrue(CatAccessory.VINYL_TOY in midTier)
    assertTrue(CatAccessory.NIGHTCAP in midTier)
    assertTrue(CatAccessory.BOWTIE in midTier)
    assertFalse(CatAccessory.RIBBON_CAP in midTier)
    assertFalse(CatAccessory.SUNGLASSES in midTier)
    assertFalse(CatAccessory.YARN_BALL in midTier)
    assertFalse(CatAccessory.WIZARD_HAT in midTier)
    assertFalse(CatAccessory.CROWN in midTier)

    val starter = DeskBuddyProgression.unlockedAccessoriesFor(0, 0, 1, 0)
    assertTrue(CatAccessory.NONE in starter)
    assertTrue(CatAccessory.BELL_COLLAR in starter)
    assertFalse(CatAccessory.CROWN in starter)
  }

  @Test
  fun houseTierEvolvesWithStreakAndEstablishedStreaksGetOneDayGrace() {
    assertEquals(CatHouseTier.WOOD, DeskBuddyProgression.houseTierForStreak(1))
    assertEquals(CatHouseTier.LANTERN, DeskBuddyProgression.houseTierForStreak(5))
    assertEquals(CatHouseTier.BRICK, DeskBuddyProgression.houseTierForStreak(10))
    assertEquals(CatHouseTier.CRYSTAL, DeskBuddyProgression.houseTierForStreak(30))
    assertEquals(CatHouseTier.GOLD, DeskBuddyProgression.houseTierForStreak(60))
    assertEquals(CatHouseTier.CELESTIAL, DeskBuddyProgression.houseTierForStreak(90))

    val established = DeskBuddyState(xp = 100, streakDays = 9, lastActiveEpochDay = 20_000L)
    val gracePreserved = DeskBuddyProgression.applyListeningMinute(established, epochDay = 20_002L)
    assertEquals(9, gracePreserved.streakDays)

    val missedTwoDays = DeskBuddyProgression.applyListeningMinute(established, epochDay = 20_003L)
    assertEquals(1, missedTwoDays.streakDays)

    assertFalse(DeskBuddyProgression.isStreakActive(DeskBuddyState(streakDays = 1, lastActiveEpochDay = 0L), 20_000L))
    assertTrue(DeskBuddyProgression.isStreakActive(DeskBuddyState(streakDays = 1, lastActiveEpochDay = 20_000L), 20_000L))
    assertTrue(DeskBuddyProgression.isStreakActive(established, 20_001L))
    assertTrue(DeskBuddyProgression.isStreakActive(established, 20_002L))
    assertFalse(DeskBuddyProgression.isStreakActive(established, 20_003L))
  }

  @Test
  fun petAndLikeRewardsEnforceCooldownsAndDailyCapsEvenOvernight() {
    val base = DeskBuddyState(xp = 10, lastPetAtMs = 1_000L, lastLikeAtMs = 1_000L, xpDayEpoch = 20_000L)
    val petIgnored = DeskBuddyProgression.applyPetReward(base, nowMs = 60_000L, epochDay = 20_000L)
    assertEquals(10, petIgnored.xp)

    val petGranted = DeskBuddyProgression.applyPetReward(base, nowMs = 305_000L, epochDay = 20_000L)
    assertEquals(13, petGranted.xp)
    assertEquals(305_000L, petGranted.lastPetAtMs)

    val likeIgnored = DeskBuddyProgression.applyLikeReward(petGranted, nowMs = 30_000L, epochDay = 20_000L)
    assertEquals(13, likeIgnored.xp)

    val likeGranted = DeskBuddyProgression.applyLikeReward(petGranted, nowMs = 125_000L, epochDay = 20_000L)
    assertEquals(18, likeGranted.xp)

    // Leaving playback on all night (480 mins) caps daily listen XP at MAX_DAILY_LISTEN_XP (75), staying Level 1.
    var overnight = DeskBuddyState()
    repeat(480) {
      overnight = DeskBuddyProgression.applyListeningMinute(overnight, epochDay = 20_000L)
    }
    assertEquals(DeskBuddyProgression.MAX_DAILY_LISTEN_XP, overnight.xp)
    assertEquals(480, overnight.totalListenMinutes)
    assertEquals(1, DeskBuddyProgression.levelForXp(overnight.xp))

    // Next day resets the daily listen quota cleanly and awards the daily streak bonus once.
    val nextDay = DeskBuddyProgression.applyListeningMinute(overnight, epochDay = 20_001L)
    assertEquals(DeskBuddyProgression.MAX_DAILY_LISTEN_XP + 16, nextDay.xp)
    assertEquals(1, DeskBuddyProgression.effectiveDailyListenXp(nextDay, epochDay = 20_001L))
  }

  @Test
  fun idleAnimationAlternatesBetweenPeriodicYawnAndWalkDeterministically() {
    val state = DeskBuddyState(isParked = false)
    val context = DeskBuddyVisualContext(
      isPlaying = false,
      hasExternalAudioOutput = false,
      isSleepTimerActive = false,
      hourOfDay = 14,
      recentlyLiked = false,
      hoursSinceLastSeen = 0L,
    )

    val (yawnAnim, yawnMood) = DeskBuddyProgression.resolveAnimationAndMood(state, context, nowMs = 0L)
    assertEquals(CatAnimationState.YAWN, yawnAnim)
    assertEquals(CatMood.COZY, yawnMood)

    for (walkMs in listOf(5_000L, 10_000L, 15_000L, 20_000L)) {
      val (walkAnim, walkMood) = DeskBuddyProgression.resolveAnimationAndMood(state, context, nowMs = walkMs)
      assertEquals(CatAnimationState.WALK_1, walkAnim)
      assertEquals(CatMood.CONTENT, walkMood)
    }
  }

  @Test
  fun afkIdleAndNighttimeProgressThroughDrowsyIntoSleep() {
    val state = DeskBuddyState(isParked = false)
    val daytimeDrowsy = DeskBuddyVisualContext(
      isPlaying = false,
      hasExternalAudioOutput = false,
      isSleepTimerActive = false,
      hourOfDay = 14,
      recentlyLiked = false,
      hoursSinceLastSeen = 0L,
      idleMs = DeskBuddyProgression.DAY_DROWSY_IDLE_MS,
    )
    val (dayDrowsyAnim, dayDrowsyMood) =
      DeskBuddyProgression.resolveAnimationAndMood(state, daytimeDrowsy, nowMs = 0L)
    assertEquals(CatAnimationState.YAWN, dayDrowsyAnim)
    assertEquals(CatMood.COZY, dayDrowsyMood)

    val daytimeSleep = daytimeDrowsy.copy(idleMs = DeskBuddyProgression.DAY_SLEEP_IDLE_MS)
    val (daySleepAnim, daySleepMood) =
      DeskBuddyProgression.resolveAnimationAndMood(state, daytimeSleep, nowMs = 0L)
    assertEquals(CatAnimationState.SLEEP_CURL, daySleepAnim)
    assertEquals(CatMood.SLEEPY, daySleepMood)

    val nightAwake = daytimeDrowsy.copy(hourOfDay = 23, idleMs = 2_000L)
    val (nightAwakeAnim, nightAwakeMood) =
      DeskBuddyProgression.resolveAnimationAndMood(state, nightAwake, nowMs = 5_000L)
    assertEquals(CatAnimationState.WALK_1, nightAwakeAnim)
    assertEquals(CatMood.CONTENT, nightAwakeMood)

    val nightSleep = nightAwake.copy(idleMs = DeskBuddyProgression.NIGHT_SLEEP_IDLE_MS)
    val (nightSleepAnim, nightSleepMood) =
      DeskBuddyProgression.resolveAnimationAndMood(state, nightSleep, nowMs = 5_000L)
    assertEquals(CatAnimationState.SLEEP_CURL, nightSleepAnim)
    assertEquals(CatMood.SLEEPY, nightSleepMood)
  }

  @Test
  fun sleepMusicPreparesDrowsyAnimationBeforeCurlingToSleepAndClassifierFiltersGenres() {
    val state = DeskBuddyState(isParked = false)
    val initialSleepSong = DeskBuddyVisualContext(
      isPlaying = true,
      hasExternalAudioOutput = false,
      isSleepTimerActive = false,
      hourOfDay = 14,
      recentlyLiked = false,
      hoursSinceLastSeen = 0L,
      isSleepMusic = true,
      sleepMusicElapsedMs = 3_000L,
    )
    val (drowsyYawn, drowsyMood) =
      DeskBuddyProgression.resolveAnimationAndMood(state, initialSleepSong, nowMs = 0L)
    assertEquals(CatAnimationState.YAWN, drowsyYawn)
    assertEquals(CatMood.COZY, drowsyMood)

    val props = DeskBuddyProgression.resolveEffectiveProps(context = initialSleepSong)
    assertEquals(ContextualHeadProp.NIGHTCAP_BLANKET, props.headProp)

    val deeplyAsleep = initialSleepSong.copy(sleepMusicElapsedMs = DeskBuddyProgression.SLEEP_MUSIC_PREP_MS)
    val (sleepAnim, sleepMood) =
      DeskBuddyProgression.resolveAnimationAndMood(state, deeplyAsleep, nowMs = 12_000L)
    assertEquals(CatAnimationState.SLEEP_CURL, sleepAnim)
    assertEquals(CatMood.SLEEPY, sleepMood)

    assertTrue(SleepMusicClassifier.isSleepTrack(title = "Soft Rain Lullaby"))
    assertTrue(SleepMusicClassifier.isSleepTrack(title = "Track X", genreTags = listOf("ambient", "chillout")))
    assertTrue(SleepMusicClassifier.isSleepTrack(title = "Musik Pengantar Tidur"))
    assertFalse(SleepMusicClassifier.isSleepTrack(title = "Nightcore Remix"))
    assertFalse(SleepMusicClassifier.isSleepTrack(title = "Heavy Metal Workout", genreTags = listOf("ambient")))
  }

  @Test
  fun houseStylesUnlockSequentiallyWithDailyStreakAndSupportUserOverride() {
    // Days 0..4 remain Free Cottage
    assertEquals(setOf(CatHouseStyle.COTTAGE), DeskBuddyProgression.unlockedHouseStylesFor(0))
    assertEquals(setOf(CatHouseStyle.COTTAGE), DeskBuddyProgression.unlockedHouseStylesFor(4))
    assertEquals(CatHouseStyle.COTTAGE, DeskBuddyProgression.resolveHouseStyle(4, null))

    // Day 5 unlocks Teahouse and auto-upgrades when override is null
    assertEquals(
      setOf(CatHouseStyle.COTTAGE, CatHouseStyle.TEAHOUSE),
      DeskBuddyProgression.unlockedHouseStylesFor(5),
    )
    assertEquals(CatHouseStyle.TEAHOUSE, DeskBuddyProgression.resolveHouseStyle(5, null))
    // User can pick Cottage again even after unlocking Teahouse
    assertEquals(
      CatHouseStyle.COTTAGE,
      DeskBuddyProgression.resolveHouseStyle(5, CatHouseStyle.COTTAGE),
    )
    // Locked overrides fall back sequentially to highest unlocked style
    assertEquals(
      CatHouseStyle.TEAHOUSE,
      DeskBuddyProgression.resolveHouseStyle(5, CatHouseStyle.PALACE),
    )

    // Sequential milestones: 10d -> Observatory, 30d -> Garden Loft, 60d -> Castle, 90d -> Palace
    assertEquals(CatHouseStyle.OBSERVATORY, DeskBuddyProgression.resolveHouseStyle(10, null))
    assertEquals(CatHouseStyle.GARDEN_LOFT, DeskBuddyProgression.resolveHouseStyle(30, null))
    assertEquals(CatHouseStyle.CASTLE, DeskBuddyProgression.resolveHouseStyle(60, null))
    assertEquals(CatHouseStyle.PALACE, DeskBuddyProgression.resolveHouseStyle(90, null))
    assertEquals(CatHouseStyle.entries.toSet(), DeskBuddyProgression.unlockedHouseStylesFor(90))
  }

  @Test
  fun houseStylesUnlockByHeavyLevelCurveAndClampToActiveCap() {
    assertEquals(1, DeskBuddyProgression.levelForXp(0))
    assertEquals(4, DeskBuddyProgression.levelForXp(900))
    assertEquals(7, DeskBuddyProgression.levelForXp(3_000))
    assertEquals(11, DeskBuddyProgression.levelForXp(8_000))
    assertEquals(14, DeskBuddyProgression.levelForXp(13_500))
    assertEquals(18, DeskBuddyProgression.levelForXp(23_000))

    assertTrue(CatHouseStyle.GARDEN_LOFT.unlockLevel > 9)

    assertEquals(setOf(CatHouseStyle.COTTAGE), DeskBuddyProgression.unlockedHouseStylesForXp(0))
    assertEquals(
      setOf(CatHouseStyle.COTTAGE, CatHouseStyle.TEAHOUSE),
      DeskBuddyProgression.unlockedHouseStylesForXp(900),
    )
    assertEquals(CatHouseStyle.entries.toSet(), DeskBuddyProgression.unlockedHouseStylesForXp(23_000))

    val downgradedState = DeskBuddyState(
      xp = 23_000,
      highestEarnedHouseOrdinal = 5,
      activeHouseCapOrdinal = 3,
      houseHealth = HouseHealthState.DOWNGRADED,
    )
    assertEquals(
      setOf(
        CatHouseStyle.COTTAGE,
        CatHouseStyle.TEAHOUSE,
        CatHouseStyle.OBSERVATORY,
        CatHouseStyle.GARDEN_LOFT,
      ),
      DeskBuddyProgression.unlockedHouseStylesForState(downgradedState),
    )

    assertEquals(listOf(1, 5, 14, 30, 60, 180, 480), FlameEvoStage.entries.map { it.minStreakDays })
    assertEquals(18, DeskBuddyProgression.MAX_LEVEL)

    val collapsedState = downgradedState.copy(
      houseHealth = HouseHealthState.COLLAPSED,
      activeHouseCapOrdinal = 0,
    )
    assertEquals(setOf(CatHouseStyle.COTTAGE), DeskBuddyProgression.unlockedHouseStylesForState(collapsedState))
    assertEquals(
      CatHouseStyle.GARDEN_LOFT,
      DeskBuddyProgression.resolveHouseStyleForState(
        downgradedState.copy(selectedHouseStyle = CatHouseStyle.PALACE),
      ),
    )
    assertEquals(
      CatHouseStyle.TEAHOUSE,
      DeskBuddyProgression.resolveHouseStyleForState(
        downgradedState.copy(selectedHouseStyle = CatHouseStyle.TEAHOUSE),
      ),
    )
  }

  @Test
  fun flameEvoLadderMatchesExactDayThresholdsAndRequiresIntactLitHouse() {
    assertEquals(
      FlameEvoStage.STAGE_0,
      DeskBuddyProgression.flameEvoStageFor(1, HouseHealthState.INTACT, isStreakLit = true),
    )
    assertEquals(
      FlameEvoStage.STAGE_0,
      DeskBuddyProgression.flameEvoStageFor(4, HouseHealthState.INTACT, isStreakLit = true),
    )
    assertEquals(
      FlameEvoStage.STAGE_1,
      DeskBuddyProgression.flameEvoStageFor(5, HouseHealthState.INTACT, isStreakLit = true),
    )
    assertEquals(
      FlameEvoStage.STAGE_2,
      DeskBuddyProgression.flameEvoStageFor(14, HouseHealthState.INTACT, isStreakLit = true),
    )
    assertEquals(
      FlameEvoStage.STAGE_3,
      DeskBuddyProgression.flameEvoStageFor(30, HouseHealthState.INTACT, isStreakLit = true),
    )
    assertEquals(
      FlameEvoStage.STAGE_4,
      DeskBuddyProgression.flameEvoStageFor(60, HouseHealthState.INTACT, isStreakLit = true),
    )
    assertEquals(
      FlameEvoStage.STAGE_5,
      DeskBuddyProgression.flameEvoStageFor(180, HouseHealthState.INTACT, isStreakLit = true),
    )
    assertEquals(
      FlameEvoStage.STAGE_6,
      DeskBuddyProgression.flameEvoStageFor(480, HouseHealthState.INTACT, isStreakLit = true),
    )
    assertEquals(
      FlameEvoStage.STAGE_6,
      DeskBuddyProgression.flameEvoStageFor(600, HouseHealthState.INTACT, isStreakLit = true),
    )

    assertEquals(
      FlameEvoStage.STAGE_0,
      DeskBuddyProgression.flameEvoStageFor(480, HouseHealthState.INTACT, isStreakLit = false),
    )
    assertEquals(
      FlameEvoStage.STAGE_0,
      DeskBuddyProgression.flameEvoStageFor(480, HouseHealthState.RUINED, isStreakLit = true),
    )
    assertEquals(
      FlameEvoStage.STAGE_0,
      DeskBuddyProgression.flameEvoStageFor(480, HouseHealthState.DOWNGRADED, isStreakLit = true),
    )
    assertEquals(
      FlameEvoStage.STAGE_0,
      DeskBuddyProgression.flameEvoStageFor(480, HouseHealthState.COLLAPSED, isStreakLit = true),
    )
  }

  @Test
  fun decayTransitionsThroughRuinedDowngradedAndCollapsedWithoutErasingXp() {
    val palace = DeskBuddyState(
      xp = 23_000,
      streakDays = 35,
      lastActiveEpochDay = 20_000L,
      houseHealth = HouseHealthState.INTACT,
      highestEarnedHouseOrdinal = CatHouseStyle.PALACE.ordinal,
      activeHouseCapOrdinal = CatHouseStyle.PALACE.ordinal,
      preRuinStreakDays = 35,
      preRuinStyleOrdinal = CatHouseStyle.PALACE.ordinal,
      restoreMonthKey = DeskBuddyProgression.monthKeyForEpochDay(20_000L),
    )

    // 1-day grace buffer holds INTACT on day 20_002 (rawGap = 1, grace = 1 -> unexcused = 0)
    val graceHeld = DeskBuddyProgression.normalizeMonthAndEvaluateDecay(palace, epochDay = 20_002L)
    assertEquals(HouseHealthState.INTACT, graceHeld.houseHealth)
    assertEquals(CatHouseStyle.PALACE.ordinal, graceHeld.activeHouseCapOrdinal)

    // Unexcused day 1..2 -> RUINED
    val ruinedDay1 = DeskBuddyProgression.normalizeMonthAndEvaluateDecay(palace, epochDay = 20_003L)
    assertEquals(HouseHealthState.RUINED, ruinedDay1.houseHealth)
    assertEquals(35, ruinedDay1.preRuinStreakDays)
    assertEquals(23_000, ruinedDay1.xp)

    val ruinedDay2 = DeskBuddyProgression.normalizeMonthAndEvaluateDecay(ruinedDay1, epochDay = 20_004L)
    assertEquals(HouseHealthState.RUINED, ruinedDay2.houseHealth)

    // Unexcused day 3 -> DOWNGRADED cap CASTLE (4)
    val downgrade1 = DeskBuddyProgression.normalizeMonthAndEvaluateDecay(ruinedDay2, epochDay = 20_005L)
    assertEquals(HouseHealthState.DOWNGRADED, downgrade1.houseHealth)
    assertEquals(CatHouseStyle.CASTLE.ordinal, downgrade1.activeHouseCapOrdinal)

    // Unexcused day 6 -> GARDEN_LOFT (3)
    val downgrade2 = DeskBuddyProgression.normalizeMonthAndEvaluateDecay(downgrade1, epochDay = 20_008L)
    assertEquals(HouseHealthState.DOWNGRADED, downgrade2.houseHealth)
    assertEquals(CatHouseStyle.GARDEN_LOFT.ordinal, downgrade2.activeHouseCapOrdinal)

    // Unexcused day 9 -> OBSERVATORY (2)
    val downgrade3 = DeskBuddyProgression.normalizeMonthAndEvaluateDecay(downgrade2, epochDay = 20_011L)
    assertEquals(HouseHealthState.DOWNGRADED, downgrade3.houseHealth)
    assertEquals(CatHouseStyle.OBSERVATORY.ordinal, downgrade3.activeHouseCapOrdinal)

    // Unexcused day 12 -> TEAHOUSE (1)
    val downgrade4 = DeskBuddyProgression.normalizeMonthAndEvaluateDecay(downgrade3, epochDay = 20_014L)
    assertEquals(HouseHealthState.DOWNGRADED, downgrade4.houseHealth)
    assertEquals(CatHouseStyle.TEAHOUSE.ordinal, downgrade4.activeHouseCapOrdinal)

    // Unexcused day 14 -> COLLAPSED to COTTAGE (0), streakDays == 0, xp preserved
    val collapsed = DeskBuddyProgression.normalizeMonthAndEvaluateDecay(downgrade4, epochDay = 20_016L)
    assertEquals(HouseHealthState.COLLAPSED, collapsed.houseHealth)
    assertEquals(CatHouseStyle.COTTAGE.ordinal, collapsed.activeHouseCapOrdinal)
    assertEquals(0, collapsed.streakDays)
    assertEquals(23_000, collapsed.xp)
    assertEquals(setOf(CatHouseStyle.COTTAGE), DeskBuddyProgression.unlockedHouseStylesForState(collapsed))
  }

  @Test
  fun ruinedRenovationEnforces25MinDailyCapAcrossTwoDaysAndRestorePointRestoresPreRuinStreak() {
    val startDay = 20_000L
    val ruined = DeskBuddyProgression.normalizeMonthAndEvaluateDecay(
      DeskBuddyState(
        xp = 3_000,
        streakDays = 10,
        lastActiveEpochDay = startDay,
        highestEarnedHouseOrdinal = CatHouseStyle.OBSERVATORY.ordinal,
        activeHouseCapOrdinal = CatHouseStyle.OBSERVATORY.ordinal,
        preRuinStreakDays = 10,
        preRuinStyleOrdinal = CatHouseStyle.OBSERVATORY.ordinal,
        restoreMonthKey = DeskBuddyProgression.monthKeyForEpochDay(startDay),
      ),
      epochDay = 20_003L,
    )
    assertEquals(HouseHealthState.RUINED, ruined.houseHealth)

    // Single-sitting bypass attempt: 60 minutes on day 1 only credits 25 toward Renovation
    var day1 = ruined
    repeat(60) {
      day1 = DeskBuddyProgression.applyListeningMinute(day1, epochDay = 20_003L)
    }
    assertEquals(25, day1.renovationMinutes)
    assertEquals(1, day1.renovationDayCount)
    assertEquals(HouseHealthState.RUINED, day1.houseHealth)
    assertEquals(60, day1.totalListenMinutes)

    // Day 2 logs 15 minutes -> reaches 40 across 2 distinct days -> restores INTACT with streakDays = 2
    var day2 = day1
    repeat(15) {
      day2 = DeskBuddyProgression.applyListeningMinute(day2, epochDay = 20_004L)
    }
    assertEquals(HouseHealthState.INTACT, day2.houseHealth)
    assertEquals(2, day2.streakDays)
    assertEquals(CatHouseStyle.OBSERVATORY.ordinal, day2.activeHouseCapOrdinal)
    assertEquals(0, day2.renovationMinutes)
    assertEquals(0, day2.renovationDayCount)

    // Restore Point on RUINED restores preRuinStreakDays and preRuinStyleOrdinal and consumes 1 token
    val restoredFromRuin = DeskBuddyProgression.useRestorePoint(ruined, epochDay = 20_003L)
    assertEquals(HouseHealthState.INTACT, restoredFromRuin.houseHealth)
    assertEquals(10, restoredFromRuin.streakDays)
    assertEquals(CatHouseStyle.OBSERVATORY.ordinal, restoredFromRuin.activeHouseCapOrdinal)
    assertEquals(1, restoredFromRuin.monthlyRestoreRemaining)

    // Restore Point on DOWNGRADED also restores preRuinStreakDays and preRuinStyleOrdinal
    val downgraded = DeskBuddyProgression.normalizeMonthAndEvaluateDecay(ruined, epochDay = 20_006L)
    assertEquals(HouseHealthState.DOWNGRADED, downgraded.houseHealth)
    val restoredFromDowngrade = DeskBuddyProgression.useRestorePoint(downgraded, epochDay = 20_006L)
    assertEquals(HouseHealthState.INTACT, restoredFromDowngrade.houseHealth)
    assertEquals(10, restoredFromDowngrade.streakDays)
    assertEquals(CatHouseStyle.OBSERVATORY.ordinal, restoredFromDowngrade.activeHouseCapOrdinal)
    assertEquals(1, restoredFromDowngrade.monthlyRestoreRemaining)
  }

  @Test
  fun collapsedBlocksRestorePointsAndRequiresHeavyRebuildPreservingMinutesOnDayMiss() {
    val collapsed = DeskBuddyState(
      xp = 23_000,
      streakDays = 0,
      lastActiveEpochDay = 20_000L,
      houseHealth = HouseHealthState.COLLAPSED,
      highestEarnedHouseOrdinal = CatHouseStyle.PALACE.ordinal,
      activeHouseCapOrdinal = CatHouseStyle.COTTAGE.ordinal,
      monthlyRestoreRemaining = 2,
      restoreMonthKey = DeskBuddyProgression.monthKeyForEpochDay(20_000L),
    )

    // Restore Point is blocked when COLLAPSED
    val restoreAttempt = DeskBuddyProgression.useRestorePoint(collapsed, epochDay = 20_020L)
    assertEquals(HouseHealthState.COLLAPSED, restoreAttempt.houseHealth)
    assertEquals(2, restoreAttempt.monthlyRestoreRemaining)
    assertEquals(
      HeavyRebuildTarget(CatHouseStyle.TEAHOUSE, requiredDays = 5, requiredMinutes = 150),
      DeskBuddyProgression.nextRebuildTargetFor(collapsed),
    )

    // Log 100 minutes over 3 qualifying days (35 + 35 + 30)
    var progress = collapsed
    repeat(35) { progress = DeskBuddyProgression.applyListeningMinute(progress, epochDay = 20_020L) }
    repeat(35) { progress = DeskBuddyProgression.applyListeningMinute(progress, epochDay = 20_021L) }
    repeat(30) { progress = DeskBuddyProgression.applyListeningMinute(progress, epochDay = 20_022L) }
    assertEquals(3, progress.rebuildStreakDays)
    assertEquals(100, progress.rebuildMinutes)

    // Miss day 20_023 -> evaluating on 20_024 resets rebuildStreakDays to 0 while keeping rebuildMinutes == 100
    val afterMiss = DeskBuddyProgression.normalizeMonthAndEvaluateDecay(progress, epochDay = 20_024L)
    assertEquals(0, afterMiss.rebuildStreakDays)
    assertEquals(100, afterMiss.rebuildMinutes)

    // Continue post-collapse consecutive 15+ min days and accumulate fresh minutes sequentially through PALACE
    var rebuild = afterMiss
    var currentDay = 20_024L
    // Days 1..5 -> hit 5 days + >= 150 min (100 + 5*50 = 350? Let's log 50/day -> 5d = 100+250 = 350? Wait: log exact increments to test each tier!)
    // Log 15 min/day on days 1..4 (total 160 min, 4 days), then 15 min on day 5 (total 175 min, 5 days) -> TEAHOUSE unlocks
    repeat(5) {
      repeat(15) { rebuild = DeskBuddyProgression.applyListeningMinute(rebuild, epochDay = currentDay) }
      currentDay += 1L
    }
    assertEquals(HouseHealthState.COLLAPSED, rebuild.houseHealth)
    assertEquals(CatHouseStyle.TEAHOUSE.ordinal, rebuild.activeHouseCapOrdinal)
    assertEquals(
      HeavyRebuildTarget(CatHouseStyle.OBSERVATORY, requiredDays = 8, requiredMinutes = 250),
      DeskBuddyProgression.nextRebuildTargetFor(rebuild),
    )

    // Days 6..8: log 25 min/day -> +75 min => 250 min total at 8 days -> OBSERVATORY unlocks
    repeat(3) {
      repeat(25) { rebuild = DeskBuddyProgression.applyListeningMinute(rebuild, epochDay = currentDay) }
      currentDay += 1L
    }
    assertEquals(CatHouseStyle.OBSERVATORY.ordinal, rebuild.activeHouseCapOrdinal)
    assertEquals(
      HeavyRebuildTarget(CatHouseStyle.GARDEN_LOFT, requiredDays = 10, requiredMinutes = 375),
      DeskBuddyProgression.nextRebuildTargetFor(rebuild),
    )

    // Days 9..10: log 65 min/day -> +130 min => 380 min total at 10 days -> GARDEN_LOFT unlocks
    repeat(2) {
      repeat(65) { rebuild = DeskBuddyProgression.applyListeningMinute(rebuild, epochDay = currentDay) }
      currentDay += 1L
    }
    assertEquals(CatHouseStyle.GARDEN_LOFT.ordinal, rebuild.activeHouseCapOrdinal)
    assertEquals(
      HeavyRebuildTarget(CatHouseStyle.CASTLE, requiredDays = 12, requiredMinutes = 500),
      DeskBuddyProgression.nextRebuildTargetFor(rebuild),
    )

    // Days 11..12: log 60 min/day -> +120 min => 500 min total at 12 days -> CASTLE unlocks
    repeat(2) {
      repeat(60) { rebuild = DeskBuddyProgression.applyListeningMinute(rebuild, epochDay = currentDay) }
      currentDay += 1L
    }
    assertEquals(CatHouseStyle.CASTLE.ordinal, rebuild.activeHouseCapOrdinal)
    assertEquals(
      HeavyRebuildTarget(CatHouseStyle.PALACE, requiredDays = 14, requiredMinutes = 650),
      DeskBuddyProgression.nextRebuildTargetFor(rebuild),
    )

    // Days 13..14: log 75 min/day -> +150 min => 650 min total at 14 days -> PALACE unlocks & house becomes INTACT
    repeat(2) {
      repeat(75) { rebuild = DeskBuddyProgression.applyListeningMinute(rebuild, epochDay = currentDay) }
      currentDay += 1L
    }
    assertEquals(HouseHealthState.INTACT, rebuild.houseHealth)
    assertEquals(CatHouseStyle.PALACE.ordinal, rebuild.activeHouseCapOrdinal)
    assertEquals(14, rebuild.streakDays)
    assertNull(DeskBuddyProgression.nextRebuildTargetFor(rebuild))
  }

  @Test
  fun monthlyRestoreRolloverAndEarningCapAtFivePerMonth() {
    val oct1 = LocalDate.of(2024, 10, 1).toEpochDay()
    var state = DeskBuddyProgression.normalizeMonthAndEvaluateDecay(DeskBuddyState(), epochDay = oct1)
    assertEquals(2, state.monthlyRestoreRemaining)
    assertEquals(DeskBuddyProgression.monthKeyForEpochDay(oct1), state.restoreMonthKey)

    // Listening 120 minutes grants +1 (total 3)
    repeat(120) {
      state = DeskBuddyProgression.applyListeningMinute(state, epochDay = oct1)
    }
    assertEquals(3, state.monthlyRestoreRemaining)
    assertEquals(1, state.monthlyRestoreEarned)

    // 5 consecutive active days in October grants +1 (total 4)
    for (offset in 1L..4L) {
      state = DeskBuddyProgression.applyListeningMinute(state, epochDay = oct1 + offset)
    }
    assertEquals(4, state.monthlyRestoreRemaining)
    assertEquals(2, state.monthlyRestoreEarned)

    // Another 120 minutes grants +1 (total 5 = MAX_MONTHLY_RESTORE_POINTS)
    repeat(120) {
      state = DeskBuddyProgression.applyListeningMinute(state, epochDay = oct1 + 4L)
    }
    assertEquals(5, state.monthlyRestoreRemaining)
    assertEquals(3, state.monthlyRestoreEarned)

    // Further minutes + reaching 10 consecutive monthly days never exceed 5 issued in the month
    for (offset in 5L..9L) {
      repeat(30) {
        state = DeskBuddyProgression.applyListeningMinute(state, epochDay = oct1 + offset)
      }
    }
    assertEquals(5, state.monthlyRestoreRemaining)
    assertEquals(3, state.monthlyRestoreEarned)

    // Crossing into Month B (November) with 0 remaining tokens while RUINED rolls over to 2 BEFORE restore check
    val oct31 = LocalDate.of(2024, 10, 31).toEpochDay()
    val nov1 = LocalDate.of(2024, 11, 1).toEpochDay()
    val ruinedEndOfMonth = DeskBuddyState(
      xp = 900,
      streakDays = 1,
      lastActiveEpochDay = oct31 - 2L,
      houseHealth = HouseHealthState.RUINED,
      highestEarnedHouseOrdinal = CatHouseStyle.TEAHOUSE.ordinal,
      activeHouseCapOrdinal = CatHouseStyle.TEAHOUSE.ordinal,
      preRuinStreakDays = 8,
      preRuinStyleOrdinal = CatHouseStyle.TEAHOUSE.ordinal,
      monthlyRestoreRemaining = 0,
      monthlyRestoreEarned = 3,
      restoreMonthKey = DeskBuddyProgression.monthKeyForEpochDay(oct31),
    )
    val restoredInNov = DeskBuddyProgression.useRestorePoint(ruinedEndOfMonth, epochDay = nov1)
    assertEquals(HouseHealthState.INTACT, restoredInNov.houseHealth)
    assertEquals(8, restoredInNov.streakDays)
    assertEquals(1, restoredInNov.monthlyRestoreRemaining)
    assertEquals(DeskBuddyProgression.monthKeyForEpochDay(nov1), restoredInNov.restoreMonthKey)

    // Crossing into Month B while COLLAPSED with 0 tokens still rolls over monthly tokens cleanly while staying COLLAPSED
    val collapsedEndOfMonth = DeskBuddyState(
      xp = 900,
      streakDays = 0,
      lastActiveEpochDay = oct31 - 15L,
      houseHealth = HouseHealthState.COLLAPSED,
      highestEarnedHouseOrdinal = CatHouseStyle.TEAHOUSE.ordinal,
      activeHouseCapOrdinal = CatHouseStyle.COTTAGE.ordinal,
      monthlyRestoreRemaining = 0,
      monthlyRestoreEarned = 3,
      restoreMonthKey = DeskBuddyProgression.monthKeyForEpochDay(oct31),
    )
    val collapsedInNov = DeskBuddyProgression.useRestorePoint(collapsedEndOfMonth, epochDay = nov1)
    assertEquals(HouseHealthState.COLLAPSED, collapsedInNov.houseHealth)
    assertEquals(DeskBuddyProgression.BASELINE_MONTHLY_RESTORE_POINTS, collapsedInNov.monthlyRestoreRemaining)
    assertEquals(0, collapsedInNov.monthlyRestoreEarned)
    assertEquals(DeskBuddyProgression.monthKeyForEpochDay(nov1), collapsedInNov.restoreMonthKey)
  }

  @Test
  fun downgradedStepUpRebuildRestoresFallenTiersAndResetsStreakOnDayMiss() {
    val startDay = 20_000L
    val gardenLoft = DeskBuddyState(
      xp = 8_000,
      streakDays = 10,
      lastActiveEpochDay = startDay,
      houseHealth = HouseHealthState.INTACT,
      highestEarnedHouseOrdinal = CatHouseStyle.GARDEN_LOFT.ordinal,
      activeHouseCapOrdinal = CatHouseStyle.GARDEN_LOFT.ordinal,
      preRuinStreakDays = 10,
      preRuinStyleOrdinal = CatHouseStyle.GARDEN_LOFT.ordinal,
      restoreMonthKey = DeskBuddyProgression.monthKeyForEpochDay(startDay),
    )

    // 10-day streak gets 1 grace day; +8 days -> rawGap 7 -> unexcusedMissed == 6 -> DOWNGRADED to TEAHOUSE (1)
    val downgraded = DeskBuddyProgression.normalizeMonthAndEvaluateDecay(gardenLoft, epochDay = 20_008L)
    assertEquals(HouseHealthState.DOWNGRADED, downgraded.houseHealth)
    assertEquals(CatHouseStyle.TEAHOUSE.ordinal, downgraded.activeHouseCapOrdinal)
    assertEquals(
      HeavyRebuildTarget(
        style = CatHouseStyle.OBSERVATORY,
        requiredDays = DeskBuddyProgression.STEP_REBUILD_DAYS,
        requiredMinutes = DeskBuddyProgression.STEP_REBUILD_MINUTES,
      ),
      DeskBuddyProgression.nextRebuildTargetFor(downgraded),
    )

    // Log >= 10 min/day over 3 consecutive days + 60 total min -> steps up to OBSERVATORY (2) and resets step counters
    var step1 = downgraded
    repeat(20) { step1 = DeskBuddyProgression.applyListeningMinute(step1, epochDay = 20_008L) }
    repeat(20) { step1 = DeskBuddyProgression.applyListeningMinute(step1, epochDay = 20_009L) }
    repeat(20) { step1 = DeskBuddyProgression.applyListeningMinute(step1, epochDay = 20_010L) }
    assertEquals(HouseHealthState.DOWNGRADED, step1.houseHealth)
    assertEquals(CatHouseStyle.OBSERVATORY.ordinal, step1.activeHouseCapOrdinal)
    assertEquals(0, step1.rebuildStreakDays)
    assertEquals(0, step1.rebuildMinutes)
    assertEquals(
      HeavyRebuildTarget(
        style = CatHouseStyle.GARDEN_LOFT,
        requiredDays = DeskBuddyProgression.STEP_REBUILD_DAYS,
        requiredMinutes = DeskBuddyProgression.STEP_REBUILD_MINUTES,
      ),
      DeskBuddyProgression.nextRebuildTargetFor(step1),
    )

    // Accumulate 2 qualifying days (>= 10m) and 35 min, then miss a day -> rebuildStreakDays resets to 0
    var midStep = step1
    repeat(20) { midStep = DeskBuddyProgression.applyListeningMinute(midStep, epochDay = 20_011L) }
    repeat(15) { midStep = DeskBuddyProgression.applyListeningMinute(midStep, epochDay = 20_012L) }
    assertEquals(2, midStep.rebuildStreakDays)
    assertEquals(35, midStep.rebuildMinutes)

    val afterMiss = DeskBuddyProgression.normalizeMonthAndEvaluateDecay(midStep, epochDay = 20_014L)
    assertEquals(HouseHealthState.DOWNGRADED, afterMiss.houseHealth)
    assertEquals(CatHouseStyle.OBSERVATORY.ordinal, afterMiss.activeHouseCapOrdinal)
    assertEquals(0, afterMiss.rebuildStreakDays)
    assertEquals(35, afterMiss.rebuildMinutes)

    // Complete 3 more qualifying days + >= 60 fresh min -> restores GARDEN_LOFT (3) and INTACT
    var restored = afterMiss
    repeat(20) { restored = DeskBuddyProgression.applyListeningMinute(restored, epochDay = 20_014L) }
    repeat(20) { restored = DeskBuddyProgression.applyListeningMinute(restored, epochDay = 20_015L) }
    repeat(20) { restored = DeskBuddyProgression.applyListeningMinute(restored, epochDay = 20_016L) }
    assertEquals(HouseHealthState.INTACT, restored.houseHealth)
    assertEquals(CatHouseStyle.GARDEN_LOFT.ordinal, restored.activeHouseCapOrdinal)
    assertEquals(0, restored.rebuildStreakDays)
    assertEquals(0, restored.rebuildMinutes)
    assertNull(DeskBuddyProgression.nextRebuildTargetFor(restored))
  }

  @Test
  fun cottageOnlyUsersStayRuinedUntilDay13AndRequireFoundationRebuildOnCollapse() {
    val startDay = 20_000L
    val cottage = DeskBuddyState(
      xp = 100,
      streakDays = 1,
      lastActiveEpochDay = startDay,
      houseHealth = HouseHealthState.INTACT,
      highestEarnedHouseOrdinal = CatHouseStyle.COTTAGE.ordinal,
      activeHouseCapOrdinal = CatHouseStyle.COTTAGE.ordinal,
      preRuinStreakDays = 1,
      preRuinStyleOrdinal = CatHouseStyle.COTTAGE.ordinal,
      restoreMonthKey = DeskBuddyProgression.monthKeyForEpochDay(startDay),
    )

    // 5 unexcused missed days -> stays RUINED (never DOWNGRADED) with 9 days until collapse
    val day5 = DeskBuddyProgression.normalizeMonthAndEvaluateDecay(cottage, epochDay = 20_006L)
    assertEquals(HouseHealthState.RUINED, day5.houseHealth)
    assertEquals(0, day5.activeHouseCapOrdinal)
    assertNull(DeskBuddyProgression.nextRebuildTargetFor(day5))
    assertEquals(9, DeskBuddyProgression.daysUntilNextDecayStep(day5, epochDay = 20_006L))

    // 13 unexcused missed days -> still RUINED with 1 day until collapse
    val day13 = DeskBuddyProgression.normalizeMonthAndEvaluateDecay(day5, epochDay = 20_014L)
    assertEquals(HouseHealthState.RUINED, day13.houseHealth)
    assertEquals(1, DeskBuddyProgression.daysUntilNextDecayStep(day13, epochDay = 20_014L))

    // 14 unexcused missed days -> enters COLLAPSED with COTTAGE (3 days, 90 min) foundation target
    val collapsed = DeskBuddyProgression.normalizeMonthAndEvaluateDecay(day13, epochDay = 20_015L)
    assertEquals(HouseHealthState.COLLAPSED, collapsed.houseHealth)
    assertEquals(0, collapsed.streakDays)
    assertEquals(0, DeskBuddyProgression.daysUntilNextDecayStep(collapsed, epochDay = 20_015L))
    assertEquals(
      HeavyRebuildTarget(CatHouseStyle.COTTAGE, requiredDays = 3, requiredMinutes = 90),
      DeskBuddyProgression.nextRebuildTargetFor(collapsed),
    )

    // 1 minute does NOT clear COLLAPSED
    var rebuild = DeskBuddyProgression.applyListeningMinute(collapsed, epochDay = 20_015L)
    assertEquals(HouseHealthState.COLLAPSED, rebuild.houseHealth)
    assertEquals(1, rebuild.rebuildMinutes)

    // Even 2 qualifying days / 89-90 minutes stays COLLAPSED (needs 3 qualifying days)
    repeat(44) { rebuild = DeskBuddyProgression.applyListeningMinute(rebuild, epochDay = 20_015L) }
    repeat(44) { rebuild = DeskBuddyProgression.applyListeningMinute(rebuild, epochDay = 20_016L) }
    assertEquals(HouseHealthState.COLLAPSED, rebuild.houseHealth)
    assertEquals(2, rebuild.rebuildStreakDays)
    assertEquals(89, rebuild.rebuildMinutes)

    rebuild = DeskBuddyProgression.applyListeningMinute(rebuild, epochDay = 20_016L)
    assertEquals(HouseHealthState.COLLAPSED, rebuild.houseHealth)
    assertEquals(2, rebuild.rebuildStreakDays)
    assertEquals(90, rebuild.rebuildMinutes)

    // 3rd qualifying day (>= 15m/day) with >= 90 min transitions to INTACT
    repeat(14) { rebuild = DeskBuddyProgression.applyListeningMinute(rebuild, epochDay = 20_017L) }
    assertEquals(HouseHealthState.COLLAPSED, rebuild.houseHealth)
    rebuild = DeskBuddyProgression.applyListeningMinute(rebuild, epochDay = 20_017L)
    assertEquals(HouseHealthState.INTACT, rebuild.houseHealth)
    assertEquals(CatHouseStyle.COTTAGE.ordinal, rebuild.activeHouseCapOrdinal)
    assertEquals(3, rebuild.streakDays)
    assertEquals(0, rebuild.rebuildStreakDays)
    assertEquals(0, rebuild.rebuildMinutes)
    assertNull(DeskBuddyProgression.nextRebuildTargetFor(rebuild))
    assertEquals(0, DeskBuddyProgression.daysUntilNextDecayStep(rebuild, epochDay = 20_017L))
  }

  @Test
  fun clockRegressionNeverTriggersFalseDecayAndPetLikeNeverBypassDecay() {
    val activeDay = LocalDate.of(2024, 10, 15).toEpochDay()
    val pastDay = LocalDate.of(2024, 9, 25).toEpochDay()
    val intact = DeskBuddyState(
      xp = 3_000,
      streakDays = 20,
      lastActiveEpochDay = activeDay,
      houseHealth = HouseHealthState.INTACT,
      highestEarnedHouseOrdinal = CatHouseStyle.OBSERVATORY.ordinal,
      activeHouseCapOrdinal = CatHouseStyle.OBSERVATORY.ordinal,
      preRuinStreakDays = 20,
      preRuinStyleOrdinal = CatHouseStyle.OBSERVATORY.ordinal,
      monthlyRestoreRemaining = 3,
      restoreMonthKey = DeskBuddyProgression.monthKeyForEpochDay(activeDay),
    )

    val regressed = DeskBuddyProgression.normalizeMonthAndEvaluateDecay(intact, epochDay = pastDay)
    assertEquals(intact, regressed)
    assertEquals(intact, DeskBuddyProgression.applyListeningMinute(intact, epochDay = pastDay))

    // Pet & Like while RUINED grant daily XP without resetting lastActiveEpochDay or advancing renovationDayCount
    val ruinedBase = DeskBuddyState(
      xp = 100,
      streakDays = 3,
      lastActiveEpochDay = 20_000L,
      houseHealth = HouseHealthState.INTACT,
      restoreMonthKey = DeskBuddyProgression.monthKeyForEpochDay(20_000L),
    )
    val afterPet = DeskBuddyProgression.applyPetReward(ruinedBase, nowMs = 500_000L, epochDay = 20_002L)
    assertEquals(HouseHealthState.RUINED, afterPet.houseHealth)
    assertEquals(103, afterPet.xp)
    assertEquals(20_000L, afterPet.lastActiveEpochDay)
    assertEquals(0, afterPet.renovationDayCount)

    val afterLike = DeskBuddyProgression.applyLikeReward(afterPet, nowMs = 500_000L, epochDay = 20_002L)
    assertEquals(HouseHealthState.RUINED, afterLike.houseHealth)
    assertEquals(108, afterLike.xp)
    assertEquals(1, afterLike.totalLikes)
    assertEquals(20_000L, afterLike.lastActiveEpochDay)
    assertEquals(0, afterLike.renovationDayCount)
  }

  @Test
  fun lockedStreakAccessoryHiddenVisuallyOnDecayAndRestoredWithoutReequip() {
    val context = DeskBuddyVisualContext(
      isPlaying = false,
      hasExternalAudioOutput = false,
      isSleepTimerActive = false,
      hourOfDay = 14,
      recentlyLiked = false,
      hoursSinceLastSeen = 0L,
    )
    val intact = DeskBuddyState(
      xp = 5_200,
      streakDays = 14,
      lastActiveEpochDay = 20_000L,
      houseHealth = HouseHealthState.INTACT,
      highestEarnedHouseOrdinal = CatHouseStyle.OBSERVATORY.ordinal,
      activeHouseCapOrdinal = CatHouseStyle.OBSERVATORY.ordinal,
      preRuinStreakDays = 14,
      preRuinStyleOrdinal = CatHouseStyle.OBSERVATORY.ordinal,
      equippedHead = CatAccessory.WIZARD_HAT,
      equippedEye = CatAccessory.ROUND_SPECS,
      equippedNeck = CatAccessory.BOWTIE,
      restoreMonthKey = DeskBuddyProgression.monthKeyForEpochDay(20_000L),
    )

    val intactProps = DeskBuddyProgression.resolveEffectiveProps(
      equippedHead = intact.equippedHead,
      equippedEye = intact.equippedEye,
      equippedNeck = intact.equippedNeck,
      equippedSide = intact.equippedSide,
      context = context,
      unlockedAccessories = DeskBuddyProgression.unlockedAccessoriesFor(intact),
    )
    assertEquals(CatAccessory.WIZARD_HAT, intactProps.equippedHead)
    assertEquals(CatAccessory.ROUND_SPECS, intactProps.equippedEye)
    assertEquals(CatAccessory.BOWTIE, intactProps.equippedNeck)

    // Decay to RUINED suppresses streak-gated WIZARD_HAT & BOWTIE visually while keeping persisted equipped* fields
    val ruined = DeskBuddyProgression.normalizeMonthAndEvaluateDecay(intact, epochDay = 20_003L)
    assertEquals(HouseHealthState.RUINED, ruined.houseHealth)
    assertEquals(CatAccessory.WIZARD_HAT, ruined.equippedHead)
    assertEquals(CatAccessory.BOWTIE, ruined.equippedNeck)

    val ruinedUnlocked = DeskBuddyProgression.unlockedAccessoriesFor(ruined)
    assertFalse(CatAccessory.WIZARD_HAT in ruinedUnlocked)
    assertFalse(CatAccessory.BOWTIE in ruinedUnlocked)
    assertTrue(CatAccessory.ROUND_SPECS in ruinedUnlocked)

    val ruinedProps = DeskBuddyProgression.resolveEffectiveProps(
      equippedHead = ruined.equippedHead,
      equippedEye = ruined.equippedEye,
      equippedNeck = ruined.equippedNeck,
      equippedSide = ruined.equippedSide,
      context = context,
      unlockedAccessories = ruinedUnlocked,
    )
    assertEquals(CatAccessory.NONE, ruinedProps.equippedHead)
    assertEquals(CatAccessory.ROUND_SPECS, ruinedProps.equippedEye)
    assertEquals(CatAccessory.NONE, ruinedProps.equippedNeck)

    // Restore Point brings them right back without re-equipping
    val restored = DeskBuddyProgression.useRestorePoint(ruined, epochDay = 20_003L)
    val restoredProps = DeskBuddyProgression.resolveEffectiveProps(
      equippedHead = restored.equippedHead,
      equippedEye = restored.equippedEye,
      equippedNeck = restored.equippedNeck,
      equippedSide = restored.equippedSide,
      context = context,
      unlockedAccessories = DeskBuddyProgression.unlockedAccessoriesFor(restored),
    )
    assertEquals(CatAccessory.WIZARD_HAT, restoredProps.equippedHead)
    assertEquals(CatAccessory.ROUND_SPECS, restoredProps.equippedEye)
    assertEquals(CatAccessory.BOWTIE, restoredProps.equippedNeck)
  }
}
