package vex.sonance.app.ui.player

import android.annotation.SuppressLint
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder
import androidx.navigation.NavController
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import sh.calvin.reorderable.rememberReorderableLazyListState
import vex.sonance.app.LocalListenTogetherManager
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.ListItemHeight
import vex.sonance.app.constants.PlayerBackgroundStyle
import vex.sonance.app.constants.QueueEditLockKey
import vex.sonance.app.constants.ShowCommentButtonKey
import vex.sonance.app.constants.ShowSeekButtonsKey
import vex.sonance.app.extensions.metadata
import vex.sonance.app.extensions.move
import vex.sonance.app.playback.MusicService.ClearedQueueState
import vex.sonance.app.system.isBluetoothHeadphoneConnected
import vex.sonance.app.ui.component.BottomSheet
import vex.sonance.app.ui.component.BottomSheetState
import vex.sonance.app.ui.component.LocalBottomSheetPageState
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.StageUndoBar
import vex.sonance.app.ui.screens.CommentSheet
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.ui.utils.ShowMediaInfo
import vex.sonance.app.utils.rememberPreference

/**
 * Expandable queue sheet anchored at the bottom of [BottomSheetPlayer], displaying the player
 * utility dock when collapsed and the reorderable playback queue, automix suggestions, and
 * instant Undo support when clearing the queue.
 */
@SuppressLint("UnrememberedMutableState")
@OptIn(
  ExperimentalFoundationApi::class,
  ExperimentalMaterial3Api::class,
  ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun Queue(
  state: BottomSheetState,
  playerBottomSheetState: BottomSheetState,
  navController: NavController,
  modifier: Modifier = Modifier,
  background: Color,
  onBackgroundColor: Color,
  TextBackgroundColor: Color,
  textButtonColor: Color,
  iconButtonColor: Color,
  pureBlack: Boolean,
  showInlineLyrics: Boolean,
  playerBackground: PlayerBackgroundStyle = PlayerBackgroundStyle.DEFAULT,
  downloadState: Int? = null,
  onToggleDownload: (() -> Unit)? = null,
  onToggleLyrics: () -> Unit = {},
) {
  val colors = SonanceStageTokens.colors
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val menuState = LocalMenuState.current
  val bottomSheetPageState = LocalBottomSheetPageState.current
  var showAudioDeviceBottomSheet by remember { mutableStateOf(false) }

  val isBluetoothConnected by
    rememberAudioRouteState(context) { isBluetoothHeadphoneConnected(context) }

  val listenTogetherManager = LocalListenTogetherManager.current
  val isListenTogetherGuest by
    listenTogetherManager?.guestPlaybackRestricted?.collectAsState(initial = false)
      ?: remember { mutableStateOf(false) }

  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val repeatMode by playerConnection.repeatMode.collectAsState()
  val currentWindowIndex by playerConnection.currentWindowIndex.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
  val currentSong by playerConnection.currentSong.collectAsState(initial = null)
  val shuffleModeEnabled by playerConnection.shuffleModeEnabled.collectAsState()

  val castHandler =
    remember(playerConnection) {
      runCatching { playerConnection.service.castConnectionHandler }.getOrNull()
    }
  val isCasting by castHandler?.isCasting?.collectAsState() ?: remember { mutableStateOf(false) }
  val castIsPlaying by
    castHandler?.castIsPlaying?.collectAsState() ?: remember { mutableStateOf(false) }

  var inSelectMode by rememberSaveable { mutableStateOf(false) }
  val selection =
    rememberSaveable(
      saver =
        listSaver<androidx.compose.runtime.snapshots.SnapshotStateList<String>, String>(
          save = { it.toList() },
          restore = { it.toMutableStateList() },
        )
    ) {
      mutableStateListOf()
    }
  val onExitSelectionMode = {
    inSelectMode = false
    selection.clear()
  }
  if (inSelectMode) {
    BackHandler(onBack = onExitSelectionMode)
  }

  var locked by rememberPreference(QueueEditLockKey, defaultValue = false)
  val useNewPlayerDesign = true
  val (showCommentButton) = rememberPreference(ShowCommentButtonKey, defaultValue = false)
  val showSeekButtons by rememberPreference(ShowSeekButtonsKey, defaultValue = false)

  val coroutineScope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  var dismissJob: Job? by remember { mutableStateOf(null) }

  var showSleepTimerDialog by remember { mutableStateOf(false) }
  var sleepTimerValue by remember { mutableFloatStateOf(30f) }
  val sleepTimerEnabled =
    remember(
      playerConnection.service.sleepTimer.triggerTime,
      playerConnection.service.sleepTimer.pauseWhenSongEnd,
    ) {
      playerConnection.service.sleepTimer.isActive
    }
  var sleepTimerTimeLeft by remember { mutableLongStateOf(0L) }
  var showCommentSheet by rememberSaveable { mutableStateOf(false) }
  var pendingClearedQueue by remember { mutableStateOf<ClearedQueueState?>(null) }

  val clearQueueWithUndo: () -> Unit = {
    val cleared = playerConnection.clearQueue()
    if (cleared != null && cleared.removedItems.isNotEmpty()) {
      pendingClearedQueue = cleared
    }
  }

  LaunchedEffect(sleepTimerEnabled) {
    if (!sleepTimerEnabled) return@LaunchedEffect
    while (isActive) {
      sleepTimerTimeLeft =
        if (playerConnection.service.sleepTimer.pauseWhenSongEnd) {
          playerConnection.player.duration - playerConnection.player.currentPosition
        } else {
          playerConnection.service.sleepTimer.triggerTime - System.currentTimeMillis()
        }
      delay(1000L)
    }
  }

  BottomSheet(
    state = state,
    modifier = modifier,
    background = { Box(Modifier.fillMaxSize().background(Color.Unspecified)) },
    collapsedContent = {
      QueueCollapsedDock(
        useNewPlayerDesign = useNewPlayerDesign,
        state = state,
        playerBottomSheetState = playerBottomSheetState,
        navController = navController,
        menuState = menuState,
        bottomSheetPageState = bottomSheetPageState,
        playerConnection = playerConnection,
        mediaMetadata = mediaMetadata,
        isQueueLocked = locked,
        inSelectMode = inSelectMode,
        showInlineLyrics = showInlineLyrics,
        showCommentButton = showCommentButton,
        showCommentSheet = showCommentSheet,
        showSeekButtons = showSeekButtons,
        shuffleModeEnabled = shuffleModeEnabled,
        repeatMode = repeatMode,
        sleepTimerEnabled = sleepTimerEnabled,
        sleepTimerTimeLeft = sleepTimerTimeLeft,
        sleepTimerValue = sleepTimerValue,
        showSleepTimerDialog = showSleepTimerDialog,
        showAudioDeviceBottomSheet = showAudioDeviceBottomSheet,
        isBluetoothConnected = isBluetoothConnected,
        isListenTogetherGuest = isListenTogetherGuest,
        textBackgroundColor = TextBackgroundColor,
        downloadState = downloadState,
        onToggleDownload = onToggleDownload,
        onToggleLyrics = onToggleLyrics,
        onOpenCommentSheet = { showCommentSheet = true },
        onOpenClearQueueDialog = clearQueueWithUndo,
        onSleepTimerValueChange = { sleepTimerValue = it },
        onShowSleepTimerDialogChange = { showSleepTimerDialog = it },
        onShowAudioDeviceBottomSheetChange = { showAudioDeviceBottomSheet = it },
      )
    },
  ) {
    val queueWindows by playerConnection.queueWindows.collectAsState()
    val automix by playerConnection.service.automixItems.collectAsState()
    val mutableQueueWindows = remember { mutableStateListOf<Timeline.Window>() }
    val queueLength =
      remember(queueWindows) { queueWindows.sumOf { it.mediaItem.metadata!!.duration } }

    val headerItems = 1
    val lazyListState = rememberLazyListState()
    var dragInfo by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    val currentPlayingUid =
      remember(currentWindowIndex, queueWindows) {
        queueWindows.getOrNull(currentWindowIndex)?.uid
      }

    val reorderableState =
      rememberReorderableLazyListState(
        lazyListState = lazyListState,
        scrollThresholdPadding =
          WindowInsets.systemBars
            .add(WindowInsets(top = ListItemHeight, bottom = ListItemHeight))
            .asPaddingValues(),
      ) { from, to ->
        val currentDragInfo = dragInfo
        dragInfo =
          if (currentDragInfo == null) from.index to to.index else currentDragInfo.first to to.index

        val safeFrom = (from.index - headerItems).coerceIn(0, mutableQueueWindows.lastIndex)
        val safeTo = (to.index - headerItems).coerceIn(0, mutableQueueWindows.lastIndex)
        mutableQueueWindows.move(safeFrom, safeTo)
      }

    LaunchedEffect(reorderableState.isAnyItemDragging) {
      if (reorderableState.isAnyItemDragging) return@LaunchedEffect
      dragInfo?.let { (from, to) ->
        val safeFrom = (from - headerItems).coerceIn(0, queueWindows.lastIndex)
        val safeTo = (to - headerItems).coerceIn(0, queueWindows.lastIndex)

        if (!playerConnection.player.shuffleModeEnabled) {
          playerConnection.player.moveMediaItem(safeFrom, safeTo)
        } else {
          playerConnection.player.setShuffleOrder(
            DefaultShuffleOrder(
              queueWindows
                .map { it.firstPeriodIndex }
                .toMutableList()
                .move(safeFrom, safeTo)
                .toIntArray(),
              System.currentTimeMillis(),
            )
          )
        }
        dragInfo = null
      }
    }

    LaunchedEffect(queueWindows) {
      mutableQueueWindows.apply {
        clear()
        addAll(queueWindows)
      }
    }

    LaunchedEffect(mutableQueueWindows) {
      if (currentWindowIndex != -1) {
        lazyListState.scrollToItem(currentWindowIndex)
      }
    }

    val sheetBg = if (pureBlack && colors.isDark) Color.Black else background
    Box(modifier = Modifier.fillMaxSize().background(sheetBg)) {
      if (!pureBlack) {
        ThematicFullPageBackground(
          modifier = Modifier.fillMaxSize(),
          captureBackdrop = false,
        )
      }

      Column(modifier = Modifier.fillMaxSize()) {
        Column(
          modifier =
            Modifier.clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
              ) {}
              .windowInsetsPadding(
                WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
              )
        ) {
          SonanceNowPlayingDeckCard(
            mediaMetadata = mediaMetadata,
            isPlaying = isPlaying,
            isLiked = currentSong?.song?.liked == true,
            isLocked = locked,
            onToggleLike = playerConnection::toggleLike,
            onToggleLock = { locked = !locked },
            onMoreOptions = {
              menuState.show {
                SonancePlayerMenuSheet(
                  mediaMetadata = mediaMetadata,
                  navController = navController,
                  playerBottomSheetState = playerBottomSheetState,
                  isQueueLocked = locked,
                  inSelectMode = inSelectMode,
                  onShowDetailsDialog = {
                    mediaMetadata?.id?.let { bottomSheetPageState.show { ShowMediaInfo(it) } }
                  },
                  onClearQueue = clearQueueWithUndo,
                  onDismiss = menuState::dismiss,
                )
              }
            },
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
          )

          val hasUpcomingSongs =
            currentWindowIndex != -1 && currentWindowIndex < queueWindows.lastIndex
          QueueHeaderUtilityBar(
            queueSize = queueWindows.size,
            queueLengthSec = queueLength,
            isListenTogetherGuest = isListenTogetherGuest,
            locked = locked,
            inSelectMode = inSelectMode,
            hasUpcomingSongs = hasUpcomingSongs,
            onStartRadio = {
              Toast.makeText(context, context.getString(R.string.starting_radio), Toast.LENGTH_SHORT)
                .show()
              playerConnection.startRadioSeamlessly()
            },
            onClearQueue = clearQueueWithUndo,
          )

          QueueSelectionToolbar(
            inSelectMode = inSelectMode,
            selection = selection,
            mutableQueueWindows = mutableQueueWindows,
            menuState = menuState,
            onExitSelectionMode = onExitSelectionMode,
          )
        }

        Box(modifier = Modifier.weight(1f)) {
          QueueTrackListContent(
            context = context,
            state = state,
            playerBottomSheetState = playerBottomSheetState,
            navController = navController,
            lazyListState = lazyListState,
            reorderableState = reorderableState,
            mutableQueueWindows = mutableQueueWindows,
            automix = automix,
            currentWindowIndex = currentWindowIndex,
            currentPlayingUid = currentPlayingUid,
            isPlaying = isPlaying,
            isCasting = isCasting,
            castIsPlaying = castIsPlaying,
            castHandler = castHandler,
            playerConnection = playerConnection,
            locked = locked,
            inSelectMode = inSelectMode,
            selection = selection,
            isListenTogetherGuest = isListenTogetherGuest,
            haptic = haptic,
            coroutineScope = coroutineScope,
            snackbarHostState = snackbarHostState,
            menuState = menuState,
            bottomSheetPageState = bottomSheetPageState,
            onEnterSelectMode = { inSelectMode = true },
            onDismissJobChange = { dismissJob = it },
            currentDismissJob = { dismissJob },
          )

          SnackbarHost(
            hostState = snackbarHostState,
            modifier =
              Modifier.padding(
                  bottom =
                    ListItemHeight +
                      WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()
                )
                .align(Alignment.BottomCenter),
          )

          StageUndoBar(
            visible = pendingClearedQueue != null,
            message = "Antrean berikutnya dikosongkan",
            undoLabel = "Pulihkan",
            durationMs = 5500L,
            onUndo = {
              pendingClearedQueue?.let { restored -> playerConnection.restoreQueue(restored) }
              pendingClearedQueue = null
            },
            onDismiss = { pendingClearedQueue = null },
            modifier =
              Modifier.align(Alignment.BottomCenter)
                .padding(
                  start = 16.dp,
                  end = 16.dp,
                  bottom =
                    ListItemHeight +
                      WindowInsets.systemBars.asPaddingValues().calculateBottomPadding() +
                      12.dp,
                ),
          )
        }
      }
    }
  }

  if (showCommentSheet) {
    CommentSheet(videoId = mediaMetadata?.id.orEmpty(), onDismiss = { showCommentSheet = false })
  }
}
