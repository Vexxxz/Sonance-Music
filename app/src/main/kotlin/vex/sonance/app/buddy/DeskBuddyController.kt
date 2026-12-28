package vex.sonance.app.buddy

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber
import vex.sonance.app.constants.DeskBuddyActiveHouseCapKey
import vex.sonance.app.constants.DeskBuddyBrowseXKey
import vex.sonance.app.constants.DeskBuddyBrowseYKey
import vex.sonance.app.constants.DeskBuddyCatNameKey
import vex.sonance.app.constants.DeskBuddyDailyLikeXpKey
import vex.sonance.app.constants.DeskBuddyDailyListenXpKey
import vex.sonance.app.constants.DeskBuddyDailyPetXpKey
import vex.sonance.app.constants.DeskBuddyEquippedAccessoryKey
import vex.sonance.app.constants.DeskBuddyEyeAccessoryKey
import vex.sonance.app.constants.DeskBuddyFurKey
import vex.sonance.app.constants.DeskBuddyHeadAccessoryKey
import vex.sonance.app.constants.DeskBuddyHighestEarnedHouseKey
import vex.sonance.app.constants.DeskBuddyHouseCornerKey
import vex.sonance.app.constants.DeskBuddyHouseHealthKey
import vex.sonance.app.constants.DeskBuddyHouseStyleKey
import vex.sonance.app.constants.DeskBuddyLastActiveDayKey
import vex.sonance.app.constants.DeskBuddyLastLikeAtKey
import vex.sonance.app.constants.DeskBuddyLastMonthlyDayKey
import vex.sonance.app.constants.DeskBuddyLastPetAtKey
import vex.sonance.app.constants.DeskBuddyLastRebuildDayKey
import vex.sonance.app.constants.DeskBuddyLastRenovationDayKey
import vex.sonance.app.constants.DeskBuddyLikesCountKey
import vex.sonance.app.constants.DeskBuddyListenMinutesKey
import vex.sonance.app.constants.DeskBuddyMiniPlayerXKey
import vex.sonance.app.constants.DeskBuddyModelStyleKey
import vex.sonance.app.constants.DeskBuddyMonthlyConsecDaysKey
import vex.sonance.app.constants.DeskBuddyNeckAccessoryKey
import vex.sonance.app.constants.DeskBuddyParkedKey
import vex.sonance.app.constants.DeskBuddyPendingPlaySecondsKey
import vex.sonance.app.constants.DeskBuddyPlayerXKey
import vex.sonance.app.constants.DeskBuddyPlayerYKey
import vex.sonance.app.constants.DeskBuddyPreRuinStreakKey
import vex.sonance.app.constants.DeskBuddyPreRuinStyleKey
import vex.sonance.app.constants.DeskBuddyRebuildMinKey
import vex.sonance.app.constants.DeskBuddyRebuildStreakKey
import vex.sonance.app.constants.DeskBuddyRebuildTodayMinKey
import vex.sonance.app.constants.DeskBuddyRenovationDaysKey
import vex.sonance.app.constants.DeskBuddyRenovationMinKey
import vex.sonance.app.constants.DeskBuddyRenovationTodayMinKey
import vex.sonance.app.constants.DeskBuddyRestoreEarnedKey
import vex.sonance.app.constants.DeskBuddyRestoreMinPoolKey
import vex.sonance.app.constants.DeskBuddyRestoreMonthKey
import vex.sonance.app.constants.DeskBuddyRestoreRemainingKey
import vex.sonance.app.constants.DeskBuddyRoamModeKey
import vex.sonance.app.constants.DeskBuddyRuinedSinceDayKey
import vex.sonance.app.constants.DeskBuddySideAccessoryKey
import vex.sonance.app.constants.DeskBuddySizeKey
import vex.sonance.app.constants.DeskBuddyStreakDaysKey
import vex.sonance.app.constants.DeskBuddyVisibleKey
import vex.sonance.app.constants.DeskBuddyXpDayEpochKey
import vex.sonance.app.constants.DeskBuddyXpKey
import vex.sonance.app.utils.dataStore

/**
 * Coordinates Desk Buddy preferences, live playback/device context, and batched XP progression.
 */
@Singleton
class DeskBuddyController
internal constructor(
  private val dataStore: DataStore<Preferences>,
  ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
  private val clockMs: () -> Long = { System.currentTimeMillis() },
  private val epochDayProvider: () -> Long = { LocalDate.now().toEpochDay() },
  private val hourProvider: () -> Int = { LocalTime.now().hour },
  private val enableAmbientTicker: Boolean = false,
) {
  @Inject
  constructor(@ApplicationContext context: Context) : this(
    dataStore = context.dataStore,
    enableAmbientTicker = true,
  )

  private data class LiveSignals(
    val isPlaying: Boolean = false,
    val hasExternalAudioOutput: Boolean = false,
    val isSleepTimerActive: Boolean = false,
    val isSleepMusic: Boolean = false,
    val recentlyLikedAtMs: Long = 0L,
    val heartBurstToken: Long = 0L,
    val lastUserActivityAtMs: Long = 0L,
    val sleepMusicStartedAtMs: Long = 0L,
  )

  private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
  private val stateLock = Any()
  private val tickLock = Any()
  private val writeMutex = Mutex()

  private var persistedState = DeskBuddyState()
  private var liveSignals = LiveSignals(lastUserActivityAtMs = clockMs())
  private var hasLoadedFromDisk = false
  private var inFlightWriteCount = 0
  private val pendingDiskTransforms = mutableListOf<(DeskBuddyState) -> DeskBuddyState>()
  private var pendingPlaySeconds = 0
  private var recentlyLikedClearJob: Job? = null
  private var ambientTickerJob: Job? = null

  private val _uiState =
    MutableStateFlow(
      buildUiState(
        state = persistedState,
        signals = liveSignals,
        nowMs = clockMs(),
        epochDay = epochDayProvider(),
        hourOfDay = hourProvider(),
      )
    )
  val uiState: StateFlow<DeskBuddyUiState> = _uiState.asStateFlow()

  init {
    scope.launch {
      dataStore.data
        .catch { e ->
          if (e is IOException || e is CorruptionException) {
            Timber.e(e, "Failed to read Desk Buddy preferences")
            emit(emptyPreferences())
          } else {
            throw e
          }
        }
        .map(::mapPrefsToState)
        .distinctUntilChanged()
        .collect { loadedState ->
          synchronized(stateLock) {
            val wasLoaded = hasLoadedFromDisk
            hasLoadedFromDisk = true
            if (inFlightWriteCount == 0 && pendingDiskTransforms.isEmpty()) {
              if (loadedState != persistedState || !wasLoaded) {
                persistedState = loadedState
                refreshUiStateLocked()
              }
            }
          }
        }
    }
    if (enableAmbientTicker) {
      ambientTickerJob =
        scope.launch {
          while (isActive) {
            delay(nextAmbientDelayMs())
            synchronized(stateLock) {
              refreshUiStateLocked()
            }
          }
        }
    }
  }

  internal fun stopAmbientTickerForTesting() {
    ambientTickerJob?.cancel()
    ambientTickerJob = null
  }

  fun currentSnapshot(): DeskBuddyUiState = uiState.value

  fun toggleParked() {
    reportUserActivity()
    mutatePersistedState { current -> current.copy(isParked = !current.isParked) }
  }

  fun parkAt(surface: CatSurface, normalizedX: Float, normalizedY: Float) {
    reportUserActivity()
    mutatePersistedState { current ->
      current.withParkedPosition(surface, normalizedX, normalizedY).copy(isParked = true)
    }
  }

  fun petCat() {
    val nowMs = clockMs()
    val epochDay = epochDayProvider()
    updateLiveSignals { signals ->
      val nextSleepStartedAt =
        if (signals.isPlaying && signals.isSleepMusic) nowMs else signals.sleepMusicStartedAtMs
      signals.copy(
        heartBurstToken = signals.heartBurstToken + 1L,
        lastUserActivityAtMs = nowMs,
        sleepMusicStartedAtMs = nextSleepStartedAt,
      )
    }
    mutatePersistedState { current ->
      DeskBuddyProgression.applyPetReward(current, nowMs, epochDay)
    }
  }

  fun reportUserActivity() {
    val nowMs = clockMs()
    synchronized(stateLock) {
      val currentMood = _uiState.value.mood
      val elapsed = (nowMs - liveSignals.lastUserActivityAtMs).coerceAtLeast(0L)
      if (elapsed >= ACTIVITY_DEBOUNCE_MS || currentMood == CatMood.SLEEPY || currentMood == CatMood.COZY) {
        liveSignals = liveSignals.copy(lastUserActivityAtMs = nowMs)
        refreshUiStateLocked()
      }
    }
  }

  fun setFurPalette(palette: CatFurPalette) {
    mutatePersistedState { current -> current.copy(furPalette = palette) }
  }

  fun setModelStyle(style: CatModelStyle) {
    mutatePersistedState { current -> current.copy(modelStyle = style) }
  }

  fun setRoamMode(mode: DeskBuddyRoamMode) {
    mutatePersistedState { current -> current.copy(roamMode = mode) }
  }

  fun setSizePreset(preset: CatSizePreset) {
    mutatePersistedState { current -> current.copy(sizePreset = preset) }
  }

  fun setHouseCorner(corner: CatHouseCorner) {
    mutatePersistedState { current -> current.copy(houseCorner = corner) }
  }

  fun setHouseStyle(style: CatHouseStyle?) {
    val epochDay = epochDayProvider()
    mutatePersistedState { current ->
      if (style == null) {
        current.copy(selectedHouseStyle = null)
      } else {
        val evaluated = DeskBuddyProgression.normalizeMonthAndEvaluateDecay(current, epochDay)
        if (style in DeskBuddyProgression.unlockedHouseStylesForState(evaluated)) {
          current.copy(selectedHouseStyle = style)
        } else {
          current
        }
      }
    }
  }

  fun useRestorePoint() {
    mutatePersistedState { current ->
      DeskBuddyProgression.useRestorePoint(current, epochDayProvider())
    }
  }

  fun setCatName(catName: String) {
    val cleanCat = DeskBuddyState.sanitizeName(catName)
    mutatePersistedState { current -> current.copy(catName = cleanCat) }
  }

  fun equipAccessory(accessory: CatAccessory) {
    mutatePersistedState { current -> current.withEquippedAccessory(accessory) }
  }

  fun toggleAccessory(accessory: CatAccessory) {
    if (accessory == CatAccessory.NONE) return
    mutatePersistedState { current ->
      if (current.equippedForSlot(accessory.slot) == accessory) {
        current.withClearedSlot(accessory.slot)
      } else {
        current.withEquippedAccessory(accessory)
      }
    }
  }

  fun clearSlot(slot: AccessorySlot) {
    mutatePersistedState { current -> current.withClearedSlot(slot) }
  }

  fun clearAllAccessories() {
    mutatePersistedState { current -> current.withClearedAccessories() }
  }

  fun setVisible(visible: Boolean) {
    if (visible) reportUserActivity()
    mutatePersistedState { current -> current.copy(isVisible = visible) }
  }

  fun updatePlaybackSignals(
    isPlaying: Boolean,
    hasExternalAudioOutput: Boolean,
    isSleepTimerActive: Boolean,
    isSleepMusic: Boolean = false,
  ) {
    val nowMs = clockMs()
    synchronized(stateLock) {
      val signals = liveSignals
      val nextSleepStartedAt =
        when {
          !isPlaying || !isSleepMusic -> 0L
          signals.sleepMusicStartedAtMs > 0L -> signals.sleepMusicStartedAtMs
          else -> nowMs
        }
      val playStateChanged = isPlaying != signals.isPlaying
      val nextActivityAt =
        if (playStateChanged && (isPlaying || signals.isPlaying)) nowMs
        else signals.lastUserActivityAtMs
      val updatedSignals =
        signals.copy(
          isPlaying = isPlaying,
          hasExternalAudioOutput = hasExternalAudioOutput,
          isSleepTimerActive = isSleepTimerActive,
          isSleepMusic = isSleepMusic,
          lastUserActivityAtMs = nextActivityAt,
          sleepMusicStartedAtMs = nextSleepStartedAt,
        )
      if (updatedSignals != signals) {
        liveSignals = updatedSignals
        refreshUiStateLocked()
      }
    }
  }

  fun onActivePlaybackTick(elapsedSeconds: Int) {
    if (elapsedSeconds <= 0) return
    consumeAndFlushSeconds(additionalSeconds = elapsedSeconds, flushRemainder = false)
  }

  fun flushPendingPlayTime() {
    consumeAndFlushSeconds(additionalSeconds = 0, flushRemainder = true)
  }

  private fun consumeAndFlushSeconds(
    additionalSeconds: Int,
    flushRemainder: Boolean,
  ) {
    val secondsToPersist =
      synchronized(tickLock) {
        pendingPlaySeconds += additionalSeconds
        when {
          flushRemainder && pendingPlaySeconds > 0 -> {
            val drained = pendingPlaySeconds
            pendingPlaySeconds = 0
            drained
          }
          pendingPlaySeconds >= SECONDS_PER_MINUTE -> {
            val fullMinutesSeconds = (pendingPlaySeconds / SECONDS_PER_MINUTE) * SECONDS_PER_MINUTE
            pendingPlaySeconds %= SECONDS_PER_MINUTE
            fullMinutesSeconds
          }
          else -> 0
        }
      }
    if (secondsToPersist > 0) {
      persistPlaybackSeconds(secondsToPersist)
    }
  }

  fun onSongLiked(isLiked: Boolean) {
    if (!isLiked) return
    val nowMs = clockMs()
    val epochDay = epochDayProvider()

    synchronized(stateLock) {
      recentlyLikedClearJob?.cancel()
      liveSignals = liveSignals.copy(recentlyLikedAtMs = nowMs)
      refreshUiStateLocked()
      recentlyLikedClearJob =
        scope.launch {
          delay(RECENTLY_LIKED_WINDOW_MS)
          updateLiveSignals { signals ->
            if (signals.recentlyLikedAtMs == nowMs) {
              signals.copy(recentlyLikedAtMs = 0L)
            } else {
              signals
            }
          }
        }
    }

    mutatePersistedState { current ->
      DeskBuddyProgression.applyLikeReward(current, nowMs, epochDay)
    }
  }

  private fun persistPlaybackSeconds(seconds: Int) {
    if (seconds <= 0) return
    val epochDay = epochDayProvider()
    mutatePersistedState { current ->
      DeskBuddyProgression.applyPlaybackSeconds(current, seconds, epochDay)
    }
  }

  private fun mutatePersistedState(transform: (DeskBuddyState) -> DeskBuddyState) {
    scope.launch {
      val shouldPersist =
        synchronized(stateLock) {
          val next = transform(persistedState)
          if (hasLoadedFromDisk && next == persistedState) {
            false
          } else {
            pendingDiskTransforms.add(transform)
            inFlightWriteCount += 1
            if (next != persistedState) {
              persistedState = next
              refreshUiStateLocked()
            }
            true
          }
        }
      if (shouldPersist) {
        enqueuePersistence()
      }
    }
  }

  private fun enqueuePersistence() {
    scope.launch {
      writeMutex.withLock {
        try {
          var appliedCount = 0
          var persistedSnapshot: DeskBuddyState? = null
          dataStore.edit { prefs ->
            val snapshot = synchronized(stateLock) { pendingDiskTransforms.toList() }
            appliedCount = snapshot.size
            if (snapshot.isEmpty()) return@edit
            val base = mapPrefsToState(prefs)
            val updated = snapshot.fold(base) { acc, transform -> transform(acc) }
            persistedSnapshot = updated
            if (updated != base) {
              writeStateToPrefs(prefs, updated)
            }
          }
          synchronized(stateLock) {
            val wasLoaded = hasLoadedFromDisk
            repeat(appliedCount.coerceAtMost(pendingDiskTransforms.size)) {
              pendingDiskTransforms.removeAt(0)
            }
            hasLoadedFromDisk = true
            val reconciled = persistedSnapshot
            if (
              reconciled != null &&
                pendingDiskTransforms.isEmpty() &&
                (reconciled != persistedState || !wasLoaded)
            ) {
              persistedState = reconciled
              refreshUiStateLocked()
            }
          }
        } catch (e: CancellationException) {
          throw e
        } catch (e: IOException) {
          Timber.e(e, "Failed to persist Desk Buddy preferences")
        } catch (e: CorruptionException) {
          Timber.e(e, "Desk Buddy preferences corrupted during write")
        } finally {
          synchronized(stateLock) {
            inFlightWriteCount = (inFlightWriteCount - 1).coerceAtLeast(0)
          }
        }
      }
    }
  }

  private fun updateLiveSignals(transform: (LiveSignals) -> LiveSignals) {
    synchronized(stateLock) {
      liveSignals = transform(liveSignals)
      refreshUiStateLocked()
    }
  }

  private fun nextAmbientDelayMs(): Long =
    synchronized(stateLock) {
      when {
        liveSignals.isPlaying && !liveSignals.isSleepMusic -> AMBIENT_PLAYING_INTERVAL_MS
        !persistedState.isVisible || _uiState.value.mood == CatMood.SLEEPY -> AMBIENT_SLEEP_INTERVAL_MS
        else -> AMBIENT_REFRESH_INTERVAL_MS
      }
    }

  private fun refreshUiStateLocked() {
    val nextUi =
      buildUiState(
        state = persistedState,
        signals = liveSignals,
        nowMs = clockMs(),
        epochDay = epochDayProvider(),
        hourOfDay = hourProvider(),
      )
    if (nextUi != _uiState.value) {
      _uiState.value = nextUi
    }
  }

  private fun writeStateToPrefs(prefs: MutablePreferences, state: DeskBuddyState) {
    prefs[DeskBuddyVisibleKey] = state.isVisible
    prefs[DeskBuddyCatNameKey] = state.catName
    prefs[DeskBuddyFurKey] = state.furPalette.name
    prefs[DeskBuddyModelStyleKey] = state.modelStyle.name
    prefs[DeskBuddyRoamModeKey] = state.roamMode.name
    prefs[DeskBuddySizeKey] = state.sizePreset.name
    prefs[DeskBuddyHouseCornerKey] = state.houseCorner.name
    prefs[DeskBuddyHouseStyleKey] = state.selectedHouseStyle?.name ?: AUTO_HOUSE_STYLE
    prefs[DeskBuddyParkedKey] = state.isParked
    prefs[DeskBuddyHeadAccessoryKey] = state.equippedHead.name
    prefs[DeskBuddyEyeAccessoryKey] = state.equippedEye.name
    prefs[DeskBuddyNeckAccessoryKey] = state.equippedNeck.name
    prefs[DeskBuddySideAccessoryKey] = state.equippedSide.name
    prefs[DeskBuddyBrowseXKey] = state.browseX
    prefs[DeskBuddyBrowseYKey] = state.browseY
    prefs[DeskBuddyPlayerXKey] = state.playerX
    prefs[DeskBuddyPlayerYKey] = state.playerY
    prefs[DeskBuddyMiniPlayerXKey] = state.miniPlayerX
    prefs[DeskBuddyXpKey] = state.xp
    prefs[DeskBuddyListenMinutesKey] = state.totalListenMinutes
    prefs[DeskBuddyLikesCountKey] = state.totalLikes
    prefs[DeskBuddyStreakDaysKey] = state.streakDays
    prefs[DeskBuddyLastActiveDayKey] = state.lastActiveEpochDay
    prefs[DeskBuddyLastPetAtKey] = state.lastPetAtMs
    prefs[DeskBuddyLastLikeAtKey] = state.lastLikeAtMs
    prefs[DeskBuddyXpDayEpochKey] = state.xpDayEpoch
    prefs[DeskBuddyDailyListenXpKey] = state.dailyListenXp
    prefs[DeskBuddyDailyLikeXpKey] = state.dailyLikeXp
    prefs[DeskBuddyDailyPetXpKey] = state.dailyPetXp
    prefs[DeskBuddyHouseHealthKey] = state.houseHealth.name
    prefs[DeskBuddyHighestEarnedHouseKey] = state.highestEarnedHouseOrdinal
    prefs[DeskBuddyActiveHouseCapKey] = state.activeHouseCapOrdinal
    prefs[DeskBuddyPreRuinStreakKey] = state.preRuinStreakDays
    prefs[DeskBuddyPreRuinStyleKey] = state.preRuinStyleOrdinal
    prefs[DeskBuddyRuinedSinceDayKey] = state.ruinedSinceEpochDay
    prefs[DeskBuddyRenovationMinKey] = state.renovationMinutes
    prefs[DeskBuddyRenovationDaysKey] = state.renovationDayCount
    prefs[DeskBuddyLastRenovationDayKey] = state.lastRenovationEpochDay
    prefs[DeskBuddyRenovationTodayMinKey] = state.renovationTodayMinutes
    prefs[DeskBuddyRebuildStreakKey] = state.rebuildStreakDays
    prefs[DeskBuddyRebuildMinKey] = state.rebuildMinutes
    prefs[DeskBuddyLastRebuildDayKey] = state.lastRebuildEpochDay
    prefs[DeskBuddyRebuildTodayMinKey] = state.rebuildTodayMinutes
    prefs[DeskBuddyRestoreRemainingKey] = state.monthlyRestoreRemaining
    prefs[DeskBuddyRestoreEarnedKey] = state.monthlyRestoreEarned
    prefs[DeskBuddyRestoreMinPoolKey] = state.monthlyEarnedMinutesPool
    prefs[DeskBuddyMonthlyConsecDaysKey] = state.monthlyConsecutiveDays
    prefs[DeskBuddyLastMonthlyDayKey] = state.lastMonthlyActiveEpochDay
    prefs[DeskBuddyRestoreMonthKey] = state.restoreMonthKey
    prefs[DeskBuddyPendingPlaySecondsKey] = state.pendingPlaySeconds.coerceIn(0, 59)
  }

  private fun mapPrefsToState(prefs: Preferences): DeskBuddyState {
    val defaults = DeskBuddyState()
    val hasPerSlotKeys =
      prefs.contains(DeskBuddyHeadAccessoryKey) ||
        prefs.contains(DeskBuddyEyeAccessoryKey) ||
        prefs.contains(DeskBuddyNeckAccessoryKey) ||
        prefs.contains(DeskBuddySideAccessoryKey)
    val legacyEquipped = enumOrDefault(prefs[DeskBuddyEquippedAccessoryKey], CatAccessory.NONE)
    val xp = (prefs[DeskBuddyXpKey] ?: defaults.xp).coerceAtLeast(0)
    val houseHealth = enumOrDefault(prefs[DeskBuddyHouseHealthKey], defaults.houseHealth)
    val rawStreakDays = prefs[DeskBuddyStreakDaysKey] ?: defaults.streakDays
    val streakDays =
      if (houseHealth == HouseHealthState.COLLAPSED) rawStreakDays.coerceAtLeast(0)
      else rawStreakDays.coerceAtLeast(1)
    val lastHouseOrdinal = CatHouseStyle.entries.lastIndex
    val highestEarnedHouseOrdinal: Int
    val activeHouseCapOrdinal: Int
    val preRuinStreakDays: Int
    val preRuinStyleOrdinal: Int
    if (!prefs.contains(DeskBuddyHighestEarnedHouseKey)) {
      // Legacy installs tracked only XP and streak; seed the highest-earned ceiling from both.
      val maxByXp = DeskBuddyProgression.unlockedHouseStylesForXp(xp).maxOf { it.ordinal }
      val maxByLegacyStreak = DeskBuddyProgression.unlockedHouseStylesFor(streakDays).maxOf { it.ordinal }
      val migratedMax = maxOf(maxByXp, maxByLegacyStreak).coerceIn(0, lastHouseOrdinal)
      highestEarnedHouseOrdinal = migratedMax
      activeHouseCapOrdinal = migratedMax
      preRuinStyleOrdinal = migratedMax
      preRuinStreakDays = streakDays
    } else {
      highestEarnedHouseOrdinal =
        (prefs[DeskBuddyHighestEarnedHouseKey] ?: defaults.highestEarnedHouseOrdinal)
          .coerceIn(0, lastHouseOrdinal)
      activeHouseCapOrdinal =
        (prefs[DeskBuddyActiveHouseCapKey] ?: highestEarnedHouseOrdinal)
          .coerceIn(0, lastHouseOrdinal)
      preRuinStreakDays =
        (prefs[DeskBuddyPreRuinStreakKey] ?: defaults.preRuinStreakDays).coerceAtLeast(0)
      preRuinStyleOrdinal =
        (prefs[DeskBuddyPreRuinStyleKey] ?: highestEarnedHouseOrdinal)
          .coerceIn(0, lastHouseOrdinal)
    }

    val baseState =
      DeskBuddyState(
        isVisible = prefs[DeskBuddyVisibleKey] ?: defaults.isVisible,
        catName = DeskBuddyState.sanitizeName(prefs[DeskBuddyCatNameKey] ?: defaults.catName),
        furPalette = enumOrDefault(prefs[DeskBuddyFurKey], defaults.furPalette),
        modelStyle = enumOrDefault(prefs[DeskBuddyModelStyleKey], defaults.modelStyle),
        roamMode = enumOrDefault(prefs[DeskBuddyRoamModeKey], defaults.roamMode),
        sizePreset = enumOrDefault(prefs[DeskBuddySizeKey], defaults.sizePreset),
        houseCorner = enumOrDefault(prefs[DeskBuddyHouseCornerKey], defaults.houseCorner),
        selectedHouseStyle =
          prefs[DeskBuddyHouseStyleKey]
            ?.takeIf { it.isNotBlank() && it != AUTO_HOUSE_STYLE }
            ?.let { raw -> runCatching { CatHouseStyle.valueOf(raw) }.getOrNull() },
        isParked = prefs[DeskBuddyParkedKey] ?: defaults.isParked,
        equippedHead = enumOrDefault(prefs[DeskBuddyHeadAccessoryKey], defaults.equippedHead),
        equippedEye = enumOrDefault(prefs[DeskBuddyEyeAccessoryKey], defaults.equippedEye),
        equippedNeck = enumOrDefault(prefs[DeskBuddyNeckAccessoryKey], defaults.equippedNeck),
        equippedSide = enumOrDefault(prefs[DeskBuddySideAccessoryKey], defaults.equippedSide),
        browseX = (prefs[DeskBuddyBrowseXKey] ?: defaults.browseX).coerceIn(0f, 1f),
        browseY = (prefs[DeskBuddyBrowseYKey] ?: defaults.browseY).coerceIn(0f, 1f),
        playerX = (prefs[DeskBuddyPlayerXKey] ?: defaults.playerX).coerceIn(0f, 1f),
        playerY = (prefs[DeskBuddyPlayerYKey] ?: defaults.playerY).coerceIn(0f, 1f),
        miniPlayerX = (prefs[DeskBuddyMiniPlayerXKey] ?: defaults.miniPlayerX).coerceIn(0f, 1f),
        xp = xp,
        totalListenMinutes = (prefs[DeskBuddyListenMinutesKey] ?: defaults.totalListenMinutes).coerceAtLeast(0),
        totalLikes = (prefs[DeskBuddyLikesCountKey] ?: defaults.totalLikes).coerceAtLeast(0),
        streakDays = streakDays,
        lastActiveEpochDay = prefs[DeskBuddyLastActiveDayKey] ?: defaults.lastActiveEpochDay,
        lastPetAtMs = prefs[DeskBuddyLastPetAtKey] ?: defaults.lastPetAtMs,
        lastLikeAtMs = prefs[DeskBuddyLastLikeAtKey] ?: defaults.lastLikeAtMs,
        xpDayEpoch = prefs[DeskBuddyXpDayEpochKey] ?: defaults.xpDayEpoch,
        dailyListenXp = (prefs[DeskBuddyDailyListenXpKey] ?: defaults.dailyListenXp).coerceAtLeast(0),
        dailyLikeXp = (prefs[DeskBuddyDailyLikeXpKey] ?: defaults.dailyLikeXp).coerceAtLeast(0),
        dailyPetXp = (prefs[DeskBuddyDailyPetXpKey] ?: defaults.dailyPetXp).coerceAtLeast(0),
        houseHealth = houseHealth,
        highestEarnedHouseOrdinal = highestEarnedHouseOrdinal,
        activeHouseCapOrdinal = activeHouseCapOrdinal,
        preRuinStreakDays = preRuinStreakDays,
        preRuinStyleOrdinal = preRuinStyleOrdinal,
        ruinedSinceEpochDay = (prefs[DeskBuddyRuinedSinceDayKey] ?: defaults.ruinedSinceEpochDay).coerceAtLeast(0L),
        renovationMinutes = (prefs[DeskBuddyRenovationMinKey] ?: defaults.renovationMinutes).coerceAtLeast(0),
        renovationDayCount = (prefs[DeskBuddyRenovationDaysKey] ?: defaults.renovationDayCount).coerceAtLeast(0),
        lastRenovationEpochDay = (prefs[DeskBuddyLastRenovationDayKey] ?: defaults.lastRenovationEpochDay).coerceAtLeast(0L),
        renovationTodayMinutes = (prefs[DeskBuddyRenovationTodayMinKey] ?: defaults.renovationTodayMinutes).coerceAtLeast(0),
        rebuildStreakDays = (prefs[DeskBuddyRebuildStreakKey] ?: defaults.rebuildStreakDays).coerceAtLeast(0),
        rebuildMinutes = (prefs[DeskBuddyRebuildMinKey] ?: defaults.rebuildMinutes).coerceAtLeast(0),
        lastRebuildEpochDay = (prefs[DeskBuddyLastRebuildDayKey] ?: defaults.lastRebuildEpochDay).coerceAtLeast(0L),
        rebuildTodayMinutes = (prefs[DeskBuddyRebuildTodayMinKey] ?: defaults.rebuildTodayMinutes).coerceAtLeast(0),
        monthlyRestoreRemaining = (prefs[DeskBuddyRestoreRemainingKey] ?: defaults.monthlyRestoreRemaining).coerceIn(0, DeskBuddyProgression.MAX_MONTHLY_RESTORE_POINTS),
        monthlyRestoreEarned = (prefs[DeskBuddyRestoreEarnedKey] ?: defaults.monthlyRestoreEarned).coerceAtLeast(0),
        monthlyEarnedMinutesPool = (prefs[DeskBuddyRestoreMinPoolKey] ?: defaults.monthlyEarnedMinutesPool).coerceAtLeast(0),
        monthlyConsecutiveDays = (prefs[DeskBuddyMonthlyConsecDaysKey] ?: defaults.monthlyConsecutiveDays).coerceAtLeast(0),
        lastMonthlyActiveEpochDay = (prefs[DeskBuddyLastMonthlyDayKey] ?: defaults.lastMonthlyActiveEpochDay).coerceAtLeast(0L),
        restoreMonthKey = (prefs[DeskBuddyRestoreMonthKey] ?: defaults.restoreMonthKey).coerceAtLeast(0),
        pendingPlaySeconds = (prefs[DeskBuddyPendingPlaySecondsKey] ?: defaults.pendingPlaySeconds).coerceIn(0, 59),
      )
    return if (!hasPerSlotKeys && legacyEquipped != CatAccessory.NONE) {
      baseState.withEquippedAccessory(legacyEquipped)
    } else {
      baseState
    }
  }

  private fun buildUiState(
    state: DeskBuddyState,
    signals: LiveSignals,
    nowMs: Long,
    epochDay: Long,
    hourOfDay: Int,
  ): DeskBuddyUiState {
    val evaluated = DeskBuddyProgression.normalizeMonthAndEvaluateDecay(state, epochDay)
    val recentlyLiked =
      signals.recentlyLikedAtMs > 0L &&
        (nowMs - signals.recentlyLikedAtMs) in 0L until RECENTLY_LIKED_WINDOW_MS
    val hoursSinceLastSeen =
      if (evaluated.lastActiveEpochDay > 0L) {
        (epochDay - evaluated.lastActiveEpochDay).coerceAtLeast(0L) * HOURS_PER_DAY
      } else {
        0L
      }
    val idleMs =
      if (signals.isPlaying) 0L
      else (nowMs - signals.lastUserActivityAtMs).coerceAtLeast(0L)
    val sleepMusicElapsedMs =
      if (signals.isPlaying && signals.isSleepMusic && signals.sleepMusicStartedAtMs > 0L) {
        (nowMs - signals.sleepMusicStartedAtMs).coerceAtLeast(0L)
      } else {
        0L
      }
    val visualContext =
      DeskBuddyVisualContext(
        isPlaying = signals.isPlaying,
        hasExternalAudioOutput = signals.hasExternalAudioOutput,
        isSleepTimerActive = signals.isSleepTimerActive,
        hourOfDay = hourOfDay,
        recentlyLiked = recentlyLiked,
        hoursSinceLastSeen = hoursSinceLastSeen,
        idleMs = idleMs,
        isSleepMusic = signals.isSleepMusic,
        sleepMusicElapsedMs = sleepMusicElapsedMs,
      )
    val (animation, mood) =
      DeskBuddyProgression.resolveAnimationAndMood(
        state = evaluated,
        context = visualContext,
        nowMs = nowMs,
      )
    val resolvedLevel = DeskBuddyProgression.levelForXp(evaluated.xp)
    val isStreakLit =
      DeskBuddyProgression.isStreakActive(evaluated, epochDay) &&
        evaluated.houseHealth == HouseHealthState.INTACT
    val flameEvoStage =
      DeskBuddyProgression.flameEvoStageFor(
        streakDays = evaluated.streakDays,
        houseHealth = evaluated.houseHealth,
        isStreakLit = isStreakLit,
      )
    val unlockedHouseStyles = DeskBuddyProgression.unlockedHouseStylesForState(evaluated)
    val houseStyle = DeskBuddyProgression.resolveHouseStyleForState(evaluated)
    val unlockedAccessories = DeskBuddyProgression.unlockedAccessoriesFor(evaluated)
    val rebuildTarget = DeskBuddyProgression.nextRebuildTargetFor(evaluated)
    val canUseRestorePoint =
      (evaluated.houseHealth == HouseHealthState.RUINED ||
        evaluated.houseHealth == HouseHealthState.DOWNGRADED) &&
        evaluated.monthlyRestoreRemaining > 0
    return DeskBuddyUiState(
      state = evaluated,
      level = resolvedLevel,
      xpProgress = DeskBuddyProgression.xpProgressInLevel(evaluated.xp),
      currentLevelXpTarget = DeskBuddyProgression.xpTargetForLevel(resolvedLevel),
      effectiveDailyListenXp = DeskBuddyProgression.effectiveDailyListenXp(evaluated, epochDay),
      dailyListenXpCap = DeskBuddyProgression.MAX_DAILY_LISTEN_XP,
      houseTier = houseStyle.tier,
      houseStyle = houseStyle,
      unlockedHouseStyles = unlockedHouseStyles,
      isStreakLit = isStreakLit,
      unlockedAccessories = unlockedAccessories,
      resolvedProps =
        DeskBuddyProgression.resolveEffectiveProps(
          equippedHead = evaluated.equippedHead,
          equippedEye = evaluated.equippedEye,
          equippedNeck = evaluated.equippedNeck,
          equippedSide = evaluated.equippedSide,
          context = visualContext,
          unlockedAccessories = unlockedAccessories,
        ),
      animation = animation,
      mood = mood,
      heartBurstToken = signals.heartBurstToken,
      flameEvoStage = flameEvoStage,
      houseHealth = evaluated.houseHealth,
      isPlaying = signals.isPlaying,
      monthlyRestoreRemaining = evaluated.monthlyRestoreRemaining,
      monthlyRestoreMax = DeskBuddyProgression.MAX_MONTHLY_RESTORE_POINTS,
      canUseRestorePoint = canUseRestorePoint,
      daysUntilDowngradeOrCollapse = DeskBuddyProgression.daysUntilNextDecayStep(evaluated, epochDay),
      renovationMinutes = evaluated.renovationMinutes,
      renovationTargetMinutes = DeskBuddyProgression.RENOVATION_TARGET_MINUTES,
      renovationDayCount = evaluated.renovationDayCount,
      rebuildStreakDays = if (rebuildTarget != null) evaluated.rebuildStreakDays else 0,
      rebuildTargetDays = rebuildTarget?.requiredDays ?: 0,
      rebuildMinutes = if (rebuildTarget != null) evaluated.rebuildMinutes else 0,
      rebuildTargetMinutes = rebuildTarget?.requiredMinutes ?: 0,
      nextRebuildTargetStyle = rebuildTarget?.style,
      hasPendingRebuildTiers = rebuildTarget != null,
      hasLoadedFromDisk = hasLoadedFromDisk,
    )
  }

  private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, fallback: T): T =
    if (raw.isNullOrBlank()) fallback
    else runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)

  private companion object {
    private const val SECONDS_PER_MINUTE = 60
    private const val RECENTLY_LIKED_WINDOW_MS = 2_500L
    private const val AMBIENT_REFRESH_INTERVAL_MS = 2_000L
    private const val AMBIENT_PLAYING_INTERVAL_MS = 15_000L
    private const val AMBIENT_SLEEP_INTERVAL_MS = 30_000L
    private const val ACTIVITY_DEBOUNCE_MS = 1_000L
    private const val HOURS_PER_DAY = 24L
    private const val AUTO_HOUSE_STYLE = "AUTO"
  }
}
