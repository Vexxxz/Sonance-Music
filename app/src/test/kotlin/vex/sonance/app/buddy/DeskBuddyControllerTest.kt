package vex.sonance.app.buddy

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import vex.sonance.app.constants.DeskBuddyActiveHouseCapKey
import vex.sonance.app.constants.DeskBuddyFurKey
import vex.sonance.app.constants.DeskBuddyHighestEarnedHouseKey
import vex.sonance.app.constants.DeskBuddyHouseHealthKey
import vex.sonance.app.constants.DeskBuddyHouseStyleKey
import vex.sonance.app.constants.DeskBuddyLastActiveDayKey
import vex.sonance.app.constants.DeskBuddyLikesCountKey
import vex.sonance.app.constants.DeskBuddyListenMinutesKey
import vex.sonance.app.constants.DeskBuddyNeckAccessoryKey
import vex.sonance.app.constants.DeskBuddyPreRuinStreakKey
import vex.sonance.app.constants.DeskBuddyPreRuinStyleKey
import vex.sonance.app.constants.DeskBuddyRestoreMonthKey
import vex.sonance.app.constants.DeskBuddyRestoreRemainingKey
import vex.sonance.app.constants.DeskBuddyRuinedSinceDayKey
import vex.sonance.app.constants.DeskBuddyStreakDaysKey
import vex.sonance.app.constants.DeskBuddyXpKey

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DeskBuddyControllerTest {
  @get:Rule val tempFolder = TemporaryFolder()

  @Test
  fun playbackTicksBatchSixtySecondsBeforeIncrementingListenMinutes() = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    val dataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { File(tempFolder.root, "buddy_ticks.preferences_pb") },
    )
    val controller = DeskBuddyController(
      dataStore = dataStore,
      ioDispatcher = dispatcher,
      clockMs = { 1_700_000_000_000L },
      epochDayProvider = { 20_000L },
      hourProvider = { 14 },
    )

    repeat(59) { controller.onActivePlaybackTick(1) }
    advanceUntilIdle()
    assertEquals(0, controller.currentSnapshot().state.totalListenMinutes)

    controller.onActivePlaybackTick(1)
    advanceUntilIdle()
    assertEquals(1, controller.currentSnapshot().state.totalListenMinutes)
  }

  @Test
  fun toggleParkedAndSurfaceDragUpdateStateIndependently() = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    val dataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { File(tempFolder.root, "buddy_drag.preferences_pb") },
    )
    val controller = DeskBuddyController(
      dataStore = dataStore,
      ioDispatcher = dispatcher,
    )

    controller.toggleParked()
    controller.parkAt(CatSurface.MINI_PLAYER, normalizedX = 0.25f, normalizedY = 0.50f)
    advanceUntilIdle()

    val snap = controller.currentSnapshot().state
    assertTrue(snap.isParked)
    assertEquals(0.25f, snap.miniPlayerX, 0.001f)
    assertEquals(DeskBuddyState().browseX, snap.browseX, 0.001f)
  }

  @Test
  fun flushPendingPlayTimePreservesPartialMinuteUntilNextThreshold() = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    val dataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { File(tempFolder.root, "buddy_flush.preferences_pb") },
    )
    val controller = DeskBuddyController(
      dataStore = dataStore,
      ioDispatcher = dispatcher,
      clockMs = { 1_700_000_005_000L },
      epochDayProvider = { 20_000L },
      hourProvider = { 14 },
    )

    repeat(45) { controller.onActivePlaybackTick(1) }
    controller.flushPendingPlayTime()
    advanceUntilIdle()
    assertEquals(0, controller.currentSnapshot().state.totalListenMinutes)

    repeat(15) { controller.onActivePlaybackTick(1) }
    controller.flushPendingPlayTime()
    advanceUntilIdle()
    assertEquals(1, controller.currentSnapshot().state.totalListenMinutes)
  }

  @Test
  fun flushedPartialPlaySecondsSurviveControllerRestartOnDisk() = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    val file = File(tempFolder.root, "buddy_partial_persist.preferences_pb")

    val scope1 = CoroutineScope(SupervisorJob() + dispatcher)
    val ds1 = PreferenceDataStoreFactory.create(scope = scope1, produceFile = { file })
    val controller1 = DeskBuddyController(
      dataStore = ds1,
      ioDispatcher = dispatcher,
      clockMs = { 1_700_000_005_000L },
      epochDayProvider = { 20_000L },
      hourProvider = { 14 },
    )
    repeat(40) { controller1.onActivePlaybackTick(1) }
    controller1.flushPendingPlayTime()
    advanceUntilIdle()
    assertEquals(0, controller1.currentSnapshot().state.totalListenMinutes)
    assertEquals(40, controller1.currentSnapshot().state.pendingPlaySeconds)
    scope1.cancel()
    advanceUntilIdle()

    val scope2 = CoroutineScope(SupervisorJob() + dispatcher)
    val ds2 = PreferenceDataStoreFactory.create(scope = scope2, produceFile = { file })
    val controller2 = DeskBuddyController(
      dataStore = ds2,
      ioDispatcher = dispatcher,
      clockMs = { 1_700_000_005_000L },
      epochDayProvider = { 20_000L },
      hourProvider = { 14 },
    )
    repeat(20) { controller2.onActivePlaybackTick(1) }
    controller2.flushPendingPlayTime()
    advanceUntilIdle()
    assertEquals(1, controller2.currentSnapshot().state.totalListenMinutes)
    assertEquals(0, controller2.currentSnapshot().state.pendingPlaySeconds)
    scope2.cancel()
    advanceUntilIdle()
  }

  @Test
  fun petCatIncrementsHeartTokenEveryTapAndThrottlesXp() = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    val dataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { File(tempFolder.root, "buddy_pet.preferences_pb") },
    )
    var nowMs = 1_700_000_005_000L
    val controller = DeskBuddyController(
      dataStore = dataStore,
      ioDispatcher = dispatcher,
      clockMs = { nowMs },
      epochDayProvider = { 20_000L },
      hourProvider = { 14 },
    )

    controller.petCat()
    advanceUntilIdle()
    assertEquals(1L, controller.currentSnapshot().heartBurstToken)
    assertEquals(3, controller.currentSnapshot().state.xp)

    nowMs += 5_000L
    controller.petCat()
    advanceUntilIdle()
    assertEquals(2L, controller.currentSnapshot().heartBurstToken)
    assertEquals(3, controller.currentSnapshot().state.xp)

    nowMs += 300_000L
    controller.petCat()
    advanceUntilIdle()
    assertEquals(3L, controller.currentSnapshot().heartBurstToken)
    assertEquals(6, controller.currentSnapshot().state.xp)
  }

  @Test
  fun songLikedPersistsRewardAndResetsRecentHopAfterDelay() = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    val dataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { File(tempFolder.root, "buddy_like.preferences_pb") },
    )
    var nowMs = 1_700_000_005_000L
    val controller = DeskBuddyController(
      dataStore = dataStore,
      ioDispatcher = dispatcher,
      clockMs = { nowMs },
      epochDayProvider = { 20_000L },
      hourProvider = { 14 },
    )

    controller.onSongLiked(false)
    advanceUntilIdle()
    assertEquals(0, controller.currentSnapshot().state.totalLikes)

    controller.onSongLiked(true)
    dispatcher.scheduler.runCurrent()
    assertEquals(1, controller.currentSnapshot().state.totalLikes)
    assertEquals(5, controller.currentSnapshot().state.xp)
    assertEquals(CatAnimationState.HAPPY_HOP, controller.currentSnapshot().animation)

    nowMs += 2_600L
    advanceTimeBy(2_600L)
    advanceUntilIdle()
    assertEquals(CatAnimationState.WALK_1, controller.currentSnapshot().animation)
  }

  @Test
  fun customizationSettersAndLiveSignalsUpdateUiState() = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    val dataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { File(tempFolder.root, "buddy_prefs.preferences_pb") },
    )
    val controller = DeskBuddyController(
      dataStore = dataStore,
      ioDispatcher = dispatcher,
      clockMs = { 1_700_000_005_000L },
      epochDayProvider = { 20_000L },
      hourProvider = { 14 },
    )

    controller.setFurPalette(CatFurPalette.OREN)
    controller.setRoamMode(DeskBuddyRoamMode.PLAYER_AND_MINIPLAYER)
    controller.equipAccessory(CatAccessory.BELL_COLLAR)
    controller.equipAccessory(CatAccessory.SUNGLASSES)
    controller.equipAccessory(CatAccessory.YARN_BALL)
    controller.setHouseCorner(CatHouseCorner.LEFT)
    controller.setVisible(false)
    controller.updatePlaybackSignals(
      isPlaying = true,
      hasExternalAudioOutput = true,
      isSleepTimerActive = false,
    )
    advanceUntilIdle()

    val ui = controller.currentSnapshot()
    assertFalse(ui.state.isVisible)
    assertEquals(CatFurPalette.OREN, ui.state.furPalette)
    assertEquals(DeskBuddyRoamMode.PLAYER_AND_MINIPLAYER, ui.state.roamMode)
    assertEquals(CatHouseCorner.LEFT, ui.state.houseCorner)
    assertEquals(CatAccessory.BELL_COLLAR, ui.state.equippedNeck)
    assertEquals(CatAccessory.SUNGLASSES, ui.state.equippedEye)
    assertEquals(CatAccessory.YARN_BALL, ui.state.equippedSide)
    assertEquals(ContextualHeadProp.HEADPHONES, ui.resolvedProps.headProp)
    assertEquals(CatAnimationState.DANCE_BOB, ui.animation)
    assertEquals(CatMood.GROOVY, ui.mood)

    controller.toggleAccessory(CatAccessory.SUNGLASSES)
    advanceUntilIdle()
    assertEquals(CatAccessory.NONE, controller.currentSnapshot().state.equippedEye)
    controller.clearAllAccessories()
    advanceUntilIdle()
    assertFalse(controller.currentSnapshot().state.hasAnyEquipped())

    controller.setCatName("  Oyen Kecil  ")
    advanceUntilIdle()
    assertEquals("Oyen Kecil", controller.currentSnapshot().state.resolvedCatName())
    assertEquals("Oyen Kecil's Room", controller.currentSnapshot().state.resolvedRoomName())

    controller.setCatName("   ")
    advanceUntilIdle()
    assertEquals(DeskBuddyState.DEFAULT_CAT_NAME, controller.currentSnapshot().state.resolvedCatName())
    assertEquals("Miaw's Room", controller.currentSnapshot().state.resolvedRoomName())
  }

  @Test
  fun diskRoundTripPersistsAcrossFreshControllers() = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    val file = File(tempFolder.root, "buddy_roundtrip.preferences_pb")

    val scope1 = CoroutineScope(SupervisorJob() + dispatcher)
    val ds1 = PreferenceDataStoreFactory.create(scope = scope1, produceFile = { file })
    val controller1 = DeskBuddyController(
      dataStore = ds1,
      ioDispatcher = dispatcher,
      clockMs = { 1_700_000_005_000L },
      epochDayProvider = { 20_000L },
      hourProvider = { 14 },
    )

    controller1.setFurPalette(CatFurPalette.TUXEDO)
    controller1.setHouseStyle(CatHouseStyle.COTTAGE)
    controller1.petCat()
    controller1.onActivePlaybackTick(60)
    dispatcher.scheduler.runCurrent()
    advanceUntilIdle()
    dispatcher.scheduler.runCurrent()
    scope1.cancel()
    dispatcher.scheduler.runCurrent()
    advanceUntilIdle()

    val scope2 = CoroutineScope(SupervisorJob() + dispatcher)
    val ds2 = PreferenceDataStoreFactory.create(scope = scope2, produceFile = { file })
    val controller2 = DeskBuddyController(
      dataStore = ds2,
      ioDispatcher = dispatcher,
      clockMs = { 1_700_000_005_000L },
      epochDayProvider = { 20_000L },
      hourProvider = { 14 },
    )
    dispatcher.scheduler.runCurrent()
    advanceUntilIdle()

    val restored = controller2.currentSnapshot().state
    assertEquals(CatFurPalette.TUXEDO, restored.furPalette)
    assertEquals(CatHouseStyle.COTTAGE, restored.selectedHouseStyle)
    assertEquals(4, restored.xp)
    assertEquals(1, restored.totalListenMinutes)
    assertEquals(1, restored.dailyListenXp)
    assertEquals(3, restored.dailyPetXp)
    assertEquals(20_000L, restored.xpDayEpoch)
    assertEquals(1, restored.streakDays)
    assertEquals(20_000L, restored.lastActiveEpochDay)

    scope2.cancel()
    dispatcher.scheduler.runCurrent()
  }

  @Test
  fun preLoadMutationsPreservePriorPersistedProgressionAndPreferences() = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    val file = File(tempFolder.root, "buddy_preload_race.preferences_pb")

    val scope1 = CoroutineScope(SupervisorJob() + dispatcher)
    val ds1 = PreferenceDataStoreFactory.create(scope = scope1, produceFile = { file })
    ds1.edit { prefs ->
      prefs[DeskBuddyXpKey] = 120
      prefs[DeskBuddyStreakDaysKey] = 4
      prefs[DeskBuddyLastActiveDayKey] = 20_000L
      prefs[DeskBuddyFurKey] = CatFurPalette.OREN.name
    }
    dispatcher.scheduler.runCurrent()
    advanceUntilIdle()
    scope1.cancel()
    dispatcher.scheduler.runCurrent()
    advanceUntilIdle()

    val scope2 = CoroutineScope(SupervisorJob() + dispatcher)
    val ds2 = PreferenceDataStoreFactory.create(scope = scope2, produceFile = { file })
    val controller2 = DeskBuddyController(
      dataStore = ds2,
      ioDispatcher = dispatcher,
      clockMs = { 1_700_000_005_000L },
      epochDayProvider = { 20_001L },
      hourProvider = { 14 },
    )

    // Mutate immediately before DataStore's initial flow emission completes
    controller2.petCat()
    controller2.toggleParked()
    advanceUntilIdle()

    val state = controller2.currentSnapshot().state
    // 120 base + 3 pet XP + 15 daily streak advance bonus
    assertEquals(138, state.xp)
    assertEquals(5, state.streakDays)
    assertEquals(CatFurPalette.OREN, state.furPalette)
    assertTrue(state.isParked)

    scope2.cancel()
    dispatcher.scheduler.runCurrent()
  }

  @Test
  fun ambientTickerRefreshesIdleYawnBackToWalkAfterFiveSeconds() = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    val dataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { File(tempFolder.root, "buddy_ambient_ticker.preferences_pb") },
    )
    var nowMs = 0L // slot == 0L -> YAWN
    val controller = DeskBuddyController(
      dataStore = dataStore,
      ioDispatcher = dispatcher,
      clockMs = { nowMs },
      epochDayProvider = { 20_000L },
      hourProvider = { 14 },
      enableAmbientTicker = true,
    )
    try {
      dispatcher.scheduler.runCurrent()
      assertEquals(CatAnimationState.YAWN, controller.currentSnapshot().animation)
      assertEquals(CatMood.COZY, controller.currentSnapshot().mood)

      nowMs = 5_000L // slot == 1L -> WALK_1
      advanceTimeBy(5_000L)
      dispatcher.scheduler.runCurrent()
      assertEquals(CatAnimationState.WALK_1, controller.currentSnapshot().animation)
      assertEquals(CatMood.CONTENT, controller.currentSnapshot().mood)
    } finally {
      controller.stopAmbientTickerForTesting()
      dispatcher.scheduler.runCurrent()
    }
  }

  @Test
  fun parkAtAndToggleParkedPreserveLiveCoordinatesWithoutTeleport() = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    val dataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { File(tempFolder.root, "buddy_park_preserve.preferences_pb") },
    )
    val controller = DeskBuddyController(
      dataStore = dataStore,
      ioDispatcher = dispatcher,
      clockMs = { 1_700_000_005_000L },
      epochDayProvider = { 20_000L },
      hourProvider = { 14 },
    )

    controller.parkAt(CatSurface.BROWSE, normalizedX = 0.42f, normalizedY = 0.30f)
    advanceUntilIdle()
    val parked = controller.currentSnapshot().state
    assertTrue(parked.isParked)
    assertEquals(0.42f, parked.browseX, 0.001f)
    assertEquals(0.30f, parked.browseY, 0.001f)

    controller.toggleParked()
    advanceUntilIdle()
    val unparked = controller.currentSnapshot().state
    assertFalse(unparked.isParked)
    assertEquals(0.42f, unparked.browseX, 0.001f)
    assertEquals(0.30f, unparked.browseY, 0.001f)
  }

  @Test
  fun externalAudioAndSleepTimerSignalsUpdatePropsAndMoodWhilePaused() = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    val dataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { File(tempFolder.root, "buddy_paused_signals.preferences_pb") },
    )
    val controller = DeskBuddyController(
      dataStore = dataStore,
      ioDispatcher = dispatcher,
      clockMs = { 1_700_000_005_000L },
      epochDayProvider = { 20_000L },
      hourProvider = { 14 },
    )

    controller.updatePlaybackSignals(
      isPlaying = false,
      hasExternalAudioOutput = true,
      isSleepTimerActive = false,
    )
    advanceUntilIdle()
    val withExternalAudio = controller.currentSnapshot()
    assertEquals(ContextualHeadProp.HEADPHONES, withExternalAudio.resolvedProps.headProp)
    assertEquals(CatAnimationState.WALK_1, withExternalAudio.animation)

    controller.updatePlaybackSignals(
      isPlaying = false,
      hasExternalAudioOutput = true,
      isSleepTimerActive = true,
    )
    advanceUntilIdle()
    val withSleepTimer = controller.currentSnapshot()
    assertEquals(ContextualHeadProp.NIGHTCAP_BLANKET, withSleepTimer.resolvedProps.headProp)
    assertEquals(CatAnimationState.SLEEP_CURL, withSleepTimer.animation)
    assertEquals(CatMood.SLEEPY, withSleepTimer.mood)
  }

  @Test
  fun afkActivityWakesCatAndSleepMusicTransitionsFromDrowsyToSleep() = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    val dataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { File(tempFolder.root, "buddy_afk_sleep_music.preferences_pb") },
    )
    var nowMs = 1_700_000_005_000L
    val controller = DeskBuddyController(
      dataStore = dataStore,
      ioDispatcher = dispatcher,
      clockMs = { nowMs },
      epochDayProvider = { 20_000L },
      hourProvider = { 23 },
    )

    controller.updatePlaybackSignals(
      isPlaying = false,
      hasExternalAudioOutput = false,
      isSleepTimerActive = false,
    )
    advanceUntilIdle()
    assertEquals(CatMood.CONTENT, controller.currentSnapshot().mood)

    nowMs += 15_000L
    controller.reportUserActivity()
    advanceUntilIdle()
    // Reporting user activity wakes the cat immediately instead of letting idle accumulate.
    assertEquals(CatMood.CONTENT, controller.currentSnapshot().mood)

    // Sleep music starts drowsy preparation, then settles into SLEEP_CURL after prep duration.
    controller.updatePlaybackSignals(
      isPlaying = true,
      hasExternalAudioOutput = false,
      isSleepTimerActive = false,
      isSleepMusic = true,
    )
    advanceUntilIdle()
    assertEquals(CatMood.COZY, controller.currentSnapshot().mood)

    nowMs += 12_500L
    controller.petCat()
    advanceUntilIdle()
    // Petting a sleeping cat resets its sleep-music drowsiness countdown temporarily.
    assertEquals(CatMood.COZY, controller.currentSnapshot().mood)

    nowMs += 12_500L
    controller.onActivePlaybackTick(1)
    controller.updatePlaybackSignals(
      isPlaying = true,
      hasExternalAudioOutput = false,
      isSleepTimerActive = false,
      isSleepMusic = true,
    )
    advanceUntilIdle()
    assertEquals(CatAnimationState.SLEEP_CURL, controller.currentSnapshot().animation)
    assertEquals(CatMood.SLEEPY, controller.currentSnapshot().mood)
  }

  @Test
  fun legacyStreakUserMigratesCeilingWithoutLosingEarnedHouseAndSeedsTwoRestoreTokens() = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    val file = File(tempFolder.root, "buddy_legacy_migration.preferences_pb")

    val scope1 = CoroutineScope(SupervisorJob() + dispatcher)
    val ds1 = PreferenceDataStoreFactory.create(scope = scope1, produceFile = { file })
    ds1.edit { prefs ->
      prefs[DeskBuddyXpKey] = 100
      prefs[DeskBuddyStreakDaysKey] = 35
      prefs[DeskBuddyLastActiveDayKey] = 20_000L
      prefs[DeskBuddyListenMinutesKey] = 42
      prefs[DeskBuddyLikesCountKey] = 7
      prefs[DeskBuddyHouseStyleKey] = CatHouseStyle.GARDEN_LOFT.name
      prefs[DeskBuddyNeckAccessoryKey] = CatAccessory.SCARF.name
      prefs[DeskBuddyFurKey] = CatFurPalette.CALICO.name
    }
    dispatcher.scheduler.runCurrent()
    advanceUntilIdle()
    scope1.cancel()
    dispatcher.scheduler.runCurrent()
    advanceUntilIdle()

    val scope2 = CoroutineScope(SupervisorJob() + dispatcher)
    val ds2 = PreferenceDataStoreFactory.create(scope = scope2, produceFile = { file })
    val controller = DeskBuddyController(
      dataStore = ds2,
      ioDispatcher = dispatcher,
      clockMs = { 1_700_000_005_000L },
      epochDayProvider = { 20_000L },
      hourProvider = { 14 },
    )
    dispatcher.scheduler.runCurrent()
    advanceUntilIdle()

    val ui = controller.currentSnapshot()
    assertEquals(100, ui.state.xp)
    assertEquals(42, ui.state.totalListenMinutes)
    assertEquals(7, ui.state.totalLikes)
    assertEquals(CatAccessory.SCARF, ui.state.equippedNeck)
    assertEquals(CatFurPalette.CALICO, ui.state.furPalette)
    assertEquals(CatHouseStyle.GARDEN_LOFT.ordinal, ui.state.highestEarnedHouseOrdinal)
    assertEquals(CatHouseStyle.GARDEN_LOFT.ordinal, ui.state.activeHouseCapOrdinal)
    assertEquals(CatHouseStyle.GARDEN_LOFT.ordinal, ui.state.preRuinStyleOrdinal)
    assertEquals(35, ui.state.preRuinStreakDays)
    assertEquals(CatHouseStyle.GARDEN_LOFT, ui.houseStyle)
    assertEquals(CatHouseTier.CRYSTAL, ui.houseTier)
    assertEquals(2, ui.monthlyRestoreRemaining)
    assertEquals(FlameEvoStage.STAGE_2, ui.flameEvoStage)
    assertTrue(ui.isStreakLit)

    controller.setHouseStyle(CatHouseStyle.PALACE)
    advanceUntilIdle()
    assertEquals(CatHouseStyle.GARDEN_LOFT, controller.currentSnapshot().houseStyle)

    controller.setHouseStyle(CatHouseStyle.OBSERVATORY)
    advanceUntilIdle()
    assertEquals(CatHouseStyle.OBSERVATORY, controller.currentSnapshot().houseStyle)

    scope2.cancel()
    dispatcher.scheduler.runCurrent()
  }

  @Test
  fun controllerUseRestorePointPersistsRecoveryAcrossMonthRollover() = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    val file = File(tempFolder.root, "buddy_restore_month_rollover.preferences_pb")
    val marchActiveDay = LocalDate.of(2026, 3, 28).toEpochDay()
    val aprilDay = LocalDate.of(2026, 4, 2).toEpochDay()

    val scope1 = CoroutineScope(SupervisorJob() + dispatcher)
    val ds1 = PreferenceDataStoreFactory.create(scope = scope1, produceFile = { file })
    ds1.edit { prefs ->
      prefs[DeskBuddyStreakDaysKey] = 12
      prefs[DeskBuddyLastActiveDayKey] = marchActiveDay
      prefs[DeskBuddyHighestEarnedHouseKey] = CatHouseStyle.OBSERVATORY.ordinal
      prefs[DeskBuddyActiveHouseCapKey] = CatHouseStyle.OBSERVATORY.ordinal
      prefs[DeskBuddyPreRuinStreakKey] = 12
      prefs[DeskBuddyPreRuinStyleKey] = CatHouseStyle.OBSERVATORY.ordinal
      prefs[DeskBuddyHouseHealthKey] = HouseHealthState.INTACT.name
      prefs[DeskBuddyRestoreRemainingKey] = 0
      prefs[DeskBuddyRestoreMonthKey] = DeskBuddyProgression.monthKeyForEpochDay(marchActiveDay)
      prefs[DeskBuddyHouseStyleKey] = CatHouseStyle.OBSERVATORY.name
    }
    dispatcher.scheduler.runCurrent()
    advanceUntilIdle()

    val controller1 = DeskBuddyController(
      dataStore = ds1,
      ioDispatcher = dispatcher,
      clockMs = { 1_700_000_005_000L },
      epochDayProvider = { aprilDay },
      hourProvider = { 14 },
    )
    dispatcher.scheduler.runCurrent()
    advanceUntilIdle()

    val beforeRestore = controller1.currentSnapshot()
    assertEquals(HouseHealthState.DOWNGRADED, beforeRestore.houseHealth)
    assertEquals(2, beforeRestore.monthlyRestoreRemaining)
    assertTrue(beforeRestore.canUseRestorePoint)
    assertEquals(CatHouseStyle.TEAHOUSE, beforeRestore.houseStyle)

    controller1.useRestorePoint()
    dispatcher.scheduler.runCurrent()
    advanceUntilIdle()
    dispatcher.scheduler.runCurrent()

    val afterRestore = controller1.currentSnapshot()
    assertEquals(HouseHealthState.INTACT, afterRestore.houseHealth)
    assertEquals(12, afterRestore.state.streakDays)
    assertEquals(CatHouseStyle.OBSERVATORY.ordinal, afterRestore.state.activeHouseCapOrdinal)
    assertEquals(CatHouseStyle.OBSERVATORY, afterRestore.houseStyle)
    assertEquals(1, afterRestore.monthlyRestoreRemaining)
    assertFalse(afterRestore.canUseRestorePoint)

    scope1.cancel()
    dispatcher.scheduler.runCurrent()
    advanceUntilIdle()

    val scope2 = CoroutineScope(SupervisorJob() + dispatcher)
    val ds2 = PreferenceDataStoreFactory.create(scope = scope2, produceFile = { file })
    val controller2 = DeskBuddyController(
      dataStore = ds2,
      ioDispatcher = dispatcher,
      clockMs = { 1_700_000_005_000L },
      epochDayProvider = { aprilDay },
      hourProvider = { 14 },
    )
    dispatcher.scheduler.runCurrent()
    advanceUntilIdle()

    val restored = controller2.currentSnapshot().state
    assertEquals(HouseHealthState.INTACT, restored.houseHealth)
    assertEquals(12, restored.streakDays)
    assertEquals(CatHouseStyle.OBSERVATORY.ordinal, restored.activeHouseCapOrdinal)
    assertEquals(1, restored.monthlyRestoreRemaining)
    assertEquals(DeskBuddyProgression.monthKeyForEpochDay(aprilDay), restored.restoreMonthKey)
    assertEquals(aprilDay, restored.lastActiveEpochDay)

    scope2.cancel()
    dispatcher.scheduler.runCurrent()
  }

  @Test
  fun playbackTicksAdvanceRenovationAndPopulateIsPlayingOnUiState() = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    val file = File(tempFolder.root, "buddy_renovation_playing.preferences_pb")
    val day1 = 20_003L
    var currentDay = day1

    val scope1 = CoroutineScope(SupervisorJob() + dispatcher)
    val ds1 = PreferenceDataStoreFactory.create(scope = scope1, produceFile = { file })
    ds1.edit { prefs ->
      prefs[DeskBuddyHouseHealthKey] = HouseHealthState.RUINED.name
      prefs[DeskBuddyHighestEarnedHouseKey] = CatHouseStyle.OBSERVATORY.ordinal
      prefs[DeskBuddyActiveHouseCapKey] = CatHouseStyle.OBSERVATORY.ordinal
      prefs[DeskBuddyPreRuinStreakKey] = 10
      prefs[DeskBuddyPreRuinStyleKey] = CatHouseStyle.OBSERVATORY.ordinal
      prefs[DeskBuddyStreakDaysKey] = 1
      prefs[DeskBuddyLastActiveDayKey] = 20_000L
      prefs[DeskBuddyRuinedSinceDayKey] = day1
      prefs[DeskBuddyRestoreMonthKey] = DeskBuddyProgression.monthKeyForEpochDay(day1)
    }
    dispatcher.scheduler.runCurrent()
    advanceUntilIdle()

    val controller = DeskBuddyController(
      dataStore = ds1,
      ioDispatcher = dispatcher,
      clockMs = { 1_700_000_005_000L },
      epochDayProvider = { currentDay },
      hourProvider = { 14 },
    )
    dispatcher.scheduler.runCurrent()
    advanceUntilIdle()

    val initial = controller.currentSnapshot()
    assertFalse(initial.isPlaying)
    assertEquals(HouseHealthState.RUINED, initial.houseHealth)
    assertEquals(0, initial.renovationMinutes)
    assertEquals(DeskBuddyProgression.RENOVATION_TARGET_MINUTES, initial.renovationTargetMinutes)
    assertEquals(FlameEvoStage.STAGE_0, initial.flameEvoStage)

    controller.updatePlaybackSignals(
      isPlaying = true,
      hasExternalAudioOutput = false,
      isSleepTimerActive = false,
    )
    assertTrue(controller.currentSnapshot().isPlaying)

    repeat(25) { controller.onActivePlaybackTick(60) }
    advanceUntilIdle()
    val afterDay1 = controller.currentSnapshot()
    assertEquals(25, afterDay1.renovationMinutes)
    assertEquals(1, afterDay1.renovationDayCount)
    assertEquals(HouseHealthState.RUINED, afterDay1.houseHealth)

    currentDay = 20_004L
    repeat(15) { controller.onActivePlaybackTick(60) }
    advanceUntilIdle()
    val recovered = controller.currentSnapshot()
    assertEquals(HouseHealthState.INTACT, recovered.houseHealth)
    assertEquals(0, recovered.renovationMinutes)
    assertEquals(0, recovered.renovationDayCount)
    assertEquals(2, recovered.state.streakDays)
    assertTrue(recovered.isStreakLit)
    assertTrue(recovered.isPlaying)

    scope1.cancel()
    dispatcher.scheduler.runCurrent()
  }
}
