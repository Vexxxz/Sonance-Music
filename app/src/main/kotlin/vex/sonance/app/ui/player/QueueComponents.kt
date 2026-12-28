package vex.sonance.app.ui.player

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.offline.Download
import androidx.navigation.NavController
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyListState
import vex.sonance.app.R
import vex.sonance.app.constants.ListItemHeight
import vex.sonance.app.extensions.metadata
import vex.sonance.app.extensions.toggleRepeatMode
import vex.sonance.app.playback.CastConnectionHandler
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.system.AudioDeviceBottomSheet
import vex.sonance.app.ui.component.ActionPromptDialog
import vex.sonance.app.ui.component.BottomSheetPageState
import vex.sonance.app.ui.component.BottomSheetState
import vex.sonance.app.ui.component.DefaultDialog
import vex.sonance.app.ui.component.MenuState
import vex.sonance.app.ui.component.reactiveTouchLoop
import vex.sonance.app.ui.menu.QueueMenu
import vex.sonance.app.ui.menu.SelectionMediaMetadataMenu
import vex.sonance.app.ui.theme.LocalSonancePalette
import vex.sonance.app.ui.utils.ShowMediaInfo
import vex.sonance.app.utils.makeTimeString

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun QueueCollapsedDock(
  useNewPlayerDesign: Boolean,
  state: BottomSheetState,
  playerBottomSheetState: BottomSheetState,
  navController: NavController,
  menuState: MenuState,
  bottomSheetPageState: BottomSheetPageState,
  playerConnection: PlayerConnection,
  mediaMetadata: vex.sonance.app.models.MediaMetadata?,
  isQueueLocked: Boolean,
  inSelectMode: Boolean,
  showInlineLyrics: Boolean,
  showCommentButton: Boolean,
  showCommentSheet: Boolean,
  showSeekButtons: Boolean,
  shuffleModeEnabled: Boolean,
  repeatMode: Int,
  sleepTimerEnabled: Boolean,
  sleepTimerTimeLeft: Long,
  sleepTimerValue: Float,
  showSleepTimerDialog: Boolean,
  showAudioDeviceBottomSheet: Boolean,
  isBluetoothConnected: Boolean,
  isListenTogetherGuest: Boolean,
  textBackgroundColor: Color,
  downloadState: Int? = null,
  onToggleDownload: (() -> Unit)? = null,
  onToggleLyrics: () -> Unit,
  onOpenCommentSheet: () -> Unit,
  onOpenClearQueueDialog: () -> Unit,
  onSleepTimerValueChange: (Float) -> Unit,
  onShowSleepTimerDialogChange: (Boolean) -> Unit,
  onShowAudioDeviceBottomSheetChange: (Boolean) -> Unit,
) {
  val palette = LocalSonancePalette.current

  if (useNewPlayerDesign) {
    val screenWidthDp = LocalConfiguration.current.screenWidthDp.dp
    val isCrowdedDock =
      (screenWidthDp < 360.dp && (showSeekButtons || showCommentButton)) ||
        (screenWidthDp < 390.dp && showSeekButtons && showCommentButton)
    val isTimerCrowded = screenWidthDp < 390.dp && showSeekButtons && sleepTimerEnabled
    val dockPadding =
      when {
        screenWidthDp < 360.dp -> 14.dp
        isCrowdedDock || isTimerCrowded -> 16.dp
        screenWidthDp < 390.dp -> 20.dp
        else -> 24.dp
      }
    val dockSpacing = if (isCrowdedDock || isTimerCrowded || screenWidthDp < 360.dp) 6.dp else 8.dp
    val dockButtonSize = if (isCrowdedDock) 38.dp else 42.dp
    val dockIconSize = if (isCrowdedDock) 18.dp else 20.dp
    val dockButtonShape = RoundedCornerShape(if (isCrowdedDock) 12.dp else 14.dp)

    Row(
      horizontalArrangement = Arrangement.spacedBy(dockSpacing),
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = dockPadding, vertical = 10.dp)
          .windowInsetsPadding(
            WindowInsets.systemBars.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
          ),
    ) {
      QueueDockTile(
        iconRes = R.drawable.apple_queue,
        contentDescription = stringResource(R.string.queue),
        isActive = false,
        buttonSize = dockButtonSize,
        iconSize = dockIconSize,
        shape = dockButtonShape,
        onClick = { state.expandSoft() },
      )

      // Sleep timer tile expands horizontally when active to display remaining time.
      val sleepTileStyle =
        rememberStageKeyVisualStyle(
          enabled = !isListenTogetherGuest,
          isActive = sleepTimerEnabled,
        )
      Box(
        modifier =
          Modifier.height(dockButtonSize)
            .then(
              if (sleepTimerEnabled) Modifier.padding(horizontal = 2.dp)
              else Modifier.width(dockButtonSize)
            )
            .clip(dockButtonShape)
            .background(sleepTileStyle.containerColor)
            .border(
              if (sleepTimerEnabled) 1.2.dp else 1.dp,
              sleepTileStyle.borderColor,
              dockButtonShape,
            )
            .reactiveTouchLoop(accentColor = sleepTileStyle.accentColor)
            .clickable(enabled = !isListenTogetherGuest) {
              if (sleepTimerEnabled) {
                playerConnection.service.sleepTimer.clear()
              } else {
                onShowSleepTimerDialogChange(true)
              }
            }
            .padding(horizontal = if (sleepTimerEnabled) 10.dp else 0.dp),
        contentAlignment = Alignment.Center,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            painter = painterResource(R.drawable.bedtime),
            contentDescription = stringResource(R.string.sleep_timer),
            tint = sleepTileStyle.iconTint,
            modifier = Modifier.size(dockIconSize),
          )
          if (sleepTimerEnabled) {
            Text(
              text = makeTimeString(sleepTimerTimeLeft),
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              color = sleepTileStyle.accentColor,
            )
          }
        }
      }

      if (showCommentButton) {
        QueueDockTile(
          iconRes = R.drawable.chat_msg,
          contentDescription = null,
          isActive = showCommentSheet,
          buttonSize = dockButtonSize,
          iconSize = dockIconSize,
          shape = dockButtonShape,
          onClick = onOpenCommentSheet,
        )
      }

      if (showSeekButtons) {
        QueueDockTile(
          iconRes = R.drawable.shuffle,
          contentDescription = stringResource(R.string.shuffle),
          isActive = shuffleModeEnabled,
          enabled = !isListenTogetherGuest,
          buttonSize = dockButtonSize,
          iconSize = dockIconSize,
          shape = dockButtonShape,
          onClick = { playerConnection.player.shuffleModeEnabled = !shuffleModeEnabled },
        )
        QueueDockTile(
          iconRes =
            if (repeatMode == Player.REPEAT_MODE_ONE) R.drawable.repeat_one else R.drawable.repeat,
          contentDescription = stringResource(R.string.repeat),
          isActive = repeatMode != Player.REPEAT_MODE_OFF,
          enabled = !isListenTogetherGuest,
          buttonSize = dockButtonSize,
          iconSize = dockIconSize,
          shape = dockButtonShape,
          onClick = { playerConnection.player.toggleRepeatMode() },
        )
      }

      Spacer(modifier = Modifier.weight(1f))

      if (mediaMetadata != null && onToggleDownload != null) {
        val isDownloading =
          downloadState == Download.STATE_QUEUED || downloadState == Download.STATE_DOWNLOADING
        val isDownloaded = downloadState == Download.STATE_COMPLETED
        QueueDockDownloadTile(
          isDownloaded = isDownloaded,
          isDownloading = isDownloading,
          buttonSize = dockButtonSize,
          iconSize = dockIconSize,
          shape = dockButtonShape,
          onClick = onToggleDownload,
        )
      }

      QueueDockTile(
        iconRes = if (isBluetoothConnected) R.drawable.bluetooth else R.drawable.speaker_apple,
        contentDescription = stringResource(R.string.audio_devices),
        isActive = isBluetoothConnected,
        buttonSize = dockButtonSize,
        iconSize = dockIconSize,
        shape = dockButtonShape,
        onClick = { onShowAudioDeviceBottomSheetChange(true) },
      )
    }
  } else {
    LegacyQueueCollapsedDock(
      state = state,
      playerConnection = playerConnection,
      isBluetoothConnected = isBluetoothConnected,
      sleepTimerEnabled = sleepTimerEnabled,
      sleepTimerTimeLeft = sleepTimerTimeLeft,
      isListenTogetherGuest = isListenTogetherGuest,
      textBackgroundColor = textBackgroundColor,
      onOpenAudioDevices = { onShowAudioDeviceBottomSheetChange(true) },
      onOpenSleepTimer = { onShowSleepTimerDialogChange(true) },
      onToggleLyrics = onToggleLyrics,
    )
  }

  if (showAudioDeviceBottomSheet) {
    AudioDeviceBottomSheet(onDismiss = { onShowAudioDeviceBottomSheetChange(false) })
  }

  if (showSleepTimerDialog) {
    QueueSleepTimerDialog(
      sleepTimerValue = sleepTimerValue,
      onSleepTimerValueChange = onSleepTimerValueChange,
      onStartMinutes = { mins ->
        onShowSleepTimerDialogChange(false)
        playerConnection.service.sleepTimer.start(mins)
      },
      onStartEndOfSong = {
        onShowSleepTimerDialogChange(false)
        playerConnection.service.sleepTimer.start(-1)
      },
      onDismiss = { onShowSleepTimerDialogChange(false) },
    )
  }
}

@Composable
private fun QueueDockDownloadTile(
  isDownloaded: Boolean,
  isDownloading: Boolean,
  buttonSize: Dp,
  iconSize: Dp,
  shape: RoundedCornerShape,
  onClick: () -> Unit,
) {
  val keyStyle = rememberStageKeyVisualStyle(enabled = true, isActive = isDownloaded || isDownloading)
  Box(
    modifier =
      Modifier.size(buttonSize)
        .clip(shape)
        .background(keyStyle.containerColor)
        .border(if (isDownloaded || isDownloading) 1.2.dp else 1.dp, keyStyle.borderColor, shape)
        .reactiveTouchLoop(accentColor = keyStyle.accentColor)
        .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    if (isDownloading) {
      CircularProgressIndicator(
        color = keyStyle.accentColor,
        strokeWidth = 2.dp,
        modifier = Modifier.size(iconSize - 2.dp),
      )
    } else {
      Icon(
        painter = painterResource(if (isDownloaded) R.drawable.offline else R.drawable.download),
        contentDescription =
          if (isDownloaded) "Hapus unduhan" else "Unduh lagu",
        tint = keyStyle.iconTint,
        modifier = Modifier.size(iconSize),
      )
    }
  }
}

@Composable
private fun QueueDockTile(
  @DrawableRes iconRes: Int,
  contentDescription: String?,
  isActive: Boolean,
  buttonSize: Dp,
  iconSize: Dp,
  shape: RoundedCornerShape,
  enabled: Boolean = true,
  onClick: () -> Unit,
) {
  val keyStyle = rememberStageKeyVisualStyle(enabled = enabled, isActive = isActive)
  Box(
    modifier =
      Modifier.size(buttonSize)
        .clip(shape)
        .background(keyStyle.containerColor)
        .border(if (isActive && enabled) 1.2.dp else 1.dp, keyStyle.borderColor, shape)
        .reactiveTouchLoop(accentColor = keyStyle.accentColor)
        .clickable(enabled = enabled, onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      painter = painterResource(iconRes),
      contentDescription = contentDescription,
      tint = keyStyle.iconTint,
      modifier = Modifier.size(iconSize),
    )
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LegacyQueueCollapsedDock(
  state: BottomSheetState,
  playerConnection: PlayerConnection,
  isBluetoothConnected: Boolean,
  sleepTimerEnabled: Boolean,
  sleepTimerTimeLeft: Long,
  isListenTogetherGuest: Boolean,
  textBackgroundColor: Color,
  onOpenAudioDevices: () -> Unit,
  onOpenSleepTimer: () -> Unit,
  onToggleLyrics: () -> Unit,
) {
  Row(
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .padding(horizontal = 30.dp, vertical = 12.dp)
        .windowInsetsPadding(
          WindowInsets.systemBars.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
        ),
  ) {
    TextButton(onClick = { state.expandSoft() }, modifier = Modifier.wrapContentWidth()) {
      Icon(
        painter = painterResource(id = R.drawable.apple_queue),
        contentDescription = null,
        modifier = Modifier.size(40.dp),
        tint = textBackgroundColor,
      )
    }

    Row(
      horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
      modifier = Modifier.width(120.dp),
    ) {
      val toggleColors =
        ToggleButtonDefaults.toggleButtonColors(
          containerColor = textBackgroundColor.copy(alpha = 0.2f),
          contentColor = textBackgroundColor,
          checkedContainerColor = textBackgroundColor.copy(alpha = 0.4f),
          checkedContentColor = textBackgroundColor,
        )
      ToggleButton(
        checked = false,
        onCheckedChange = { onOpenAudioDevices() },
        shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
        modifier = Modifier.height(56.dp).weight(1f),
        colors = toggleColors,
      ) {
        Icon(
          painter =
            painterResource(
              if (isBluetoothConnected) R.drawable.headset_applemusic else R.drawable.speaker_apple
            ),
          contentDescription = null,
          modifier = Modifier.size(30.dp),
        )
      }

      ToggleButton(
        checked = sleepTimerEnabled,
        onCheckedChange = {
          if (!isListenTogetherGuest) {
            if (sleepTimerEnabled) playerConnection.service.sleepTimer.clear()
            else onOpenSleepTimer()
          }
        },
        shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
        modifier = Modifier.height(56.dp).weight(1f),
        colors = toggleColors,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(
            painter = painterResource(id = R.drawable.sleep_timer),
            contentDescription = null,
            modifier = Modifier.size(30.dp),
          )
          if (sleepTimerEnabled) {
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = makeTimeString(sleepTimerTimeLeft),
              style = MaterialTheme.typography.labelSmall,
              color = textBackgroundColor,
              maxLines = 1,
            )
          }
        }
      }
    }

    TextButton(onClick = onToggleLyrics, modifier = Modifier.wrapContentWidth()) {
      Icon(
        painter = painterResource(id = R.drawable.apple_music_me),
        contentDescription = null,
        modifier = Modifier.size(40.dp),
        tint = textBackgroundColor,
      )
    }
  }
}

@Composable
private fun QueueSleepTimerDialog(
  sleepTimerValue: Float,
  onSleepTimerValueChange: (Float) -> Unit,
  onStartMinutes: (Int) -> Unit,
  onStartEndOfSong: () -> Unit,
  onDismiss: () -> Unit,
) {
  ActionPromptDialog(
    titleBar = {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        Text(
          text = stringResource(R.string.sleep_timer),
          overflow = TextOverflow.Ellipsis,
          maxLines = 1,
          style = MaterialTheme.typography.headlineSmall,
        )
      }
    },
    onDismiss = onDismiss,
    onConfirm = { onStartMinutes(sleepTimerValue.roundToInt()) },
    onCancel = onDismiss,
    onReset = { onSleepTimerValueChange(30f) },
    content = {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text =
            pluralStringResource(
              R.plurals.minute,
              sleepTimerValue.roundToInt(),
              sleepTimerValue.roundToInt(),
            ),
          style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(16.dp))
        Slider(
          value = sleepTimerValue,
          onValueChange = onSleepTimerValueChange,
          valueRange = 5f..120f,
          steps = (120 - 5) / 5 - 1,
          modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onStartEndOfSong) {
          Text(stringResource(R.string.end_of_song))
        }
      }
    },
  )
}

@Composable
internal fun QueueHeaderUtilityBar(
  queueSize: Int,
  queueLengthSec: Int,
  isListenTogetherGuest: Boolean,
  locked: Boolean,
  inSelectMode: Boolean,
  hasUpcomingSongs: Boolean,
  onStartRadio: () -> Unit,
  onClearQueue: () -> Unit,
) {
  val palette = LocalSonancePalette.current

  Row(
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = "UP NEXT",
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Monospace,
        color = palette.textHigh,
        letterSpacing = 1.sp,
      )
      Box(
        modifier =
          Modifier.clip(RoundedCornerShape(6.dp))
            .background(palette.elevated)
            .border(1.dp, palette.border, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
      ) {
        Text(
          text = "$queueSize | ${makeTimeString(queueLengthSec * 1000L)}",
          fontSize = 10.sp,
          fontFamily = FontFamily.Monospace,
          color = palette.textMedium,
        )
      }
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      if (!isListenTogetherGuest) {
        QueueHeaderActionChip(
          iconRes = R.drawable.radio,
          label = "Radio",
          iconTint = palette.accent,
          textColor = palette.textHigh,
          onClick = onStartRadio,
        )
      }
      if (!locked && !isListenTogetherGuest && !inSelectMode && hasUpcomingSongs) {
        QueueHeaderActionChip(
          iconRes = R.drawable.clear_all,
          label = "Clear",
          iconTint = palette.textMedium,
          textColor = palette.textMedium,
          onClick = onClearQueue,
        )
      }
    }
  }
}

@Composable
private fun QueueHeaderActionChip(
  @DrawableRes iconRes: Int,
  label: String,
  iconTint: Color,
  textColor: Color,
  onClick: () -> Unit,
) {
  val palette = LocalSonancePalette.current
  Box(
    modifier =
      Modifier.height(30.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(palette.elevated)
        .border(1.dp, palette.border, RoundedCornerShape(8.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 8.dp),
    contentAlignment = Alignment.Center,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        tint = iconTint,
        modifier = Modifier.size(14.dp),
      )
      Text(text = label, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = textColor)
    }
  }
}

@Composable
internal fun QueueSelectionToolbar(
  inSelectMode: Boolean,
  selection: SnapshotStateList<String>,
  mutableQueueWindows: List<Timeline.Window>,
  menuState: MenuState,
  onExitSelectionMode: () -> Unit,
) {
  AnimatedVisibility(
    visible = inSelectMode,
    enter = fadeIn() + expandVertically(),
    exit = fadeOut() + shrinkVertically(),
  ) {
    val selectedSongs =
      remember(selection.toList(), mutableQueueWindows) {
        mutableQueueWindows
          .filter { it.mediaItem.mediaId in selection }
          .mapNotNull { it.mediaItem.metadata }
      }
    val selectedItems =
      remember(selection.toList(), mutableQueueWindows) {
        mutableQueueWindows.filter { it.mediaItem.mediaId in selection }
      }
    val count = selection.size

    Row(modifier = Modifier.height(48.dp), verticalAlignment = Alignment.CenterVertically) {
      IconButton(onClick = onExitSelectionMode) {
        Icon(painter = painterResource(R.drawable.close), contentDescription = null)
      }
      Text(
        text = pluralStringResource(R.plurals.n_selected, count, count),
        modifier = Modifier.weight(1f),
      )
      Checkbox(
        checked = count == mutableQueueWindows.size && count > 0,
        onCheckedChange = {
          if (count == mutableQueueWindows.size) {
            selection.clear()
          } else {
            selection.clear()
            mutableQueueWindows.forEach { selection.add(it.mediaItem.mediaId) }
          }
        },
      )
      IconButton(
        enabled = count > 0,
        onClick = {
          menuState.show {
            SelectionMediaMetadataMenu(
              songSelection = selectedSongs,
              onDismiss = menuState::dismiss,
              clearAction = onExitSelectionMode,
              currentItems = selectedItems,
            )
          }
        },
      ) {
        Icon(
          painter = painterResource(R.drawable.more_vert),
          contentDescription = null,
          tint = LocalContentColor.current,
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun QueueTrackListContent(
  context: Context,
  state: BottomSheetState,
  playerBottomSheetState: BottomSheetState,
  navController: NavController,
  lazyListState: LazyListState,
  reorderableState: ReorderableLazyListState,
  mutableQueueWindows: SnapshotStateList<Timeline.Window>,
  automix: List<MediaItem>,
  currentWindowIndex: Int,
  currentPlayingUid: Any?,
  isPlaying: Boolean,
  isCasting: Boolean,
  castIsPlaying: Boolean,
  castHandler: CastConnectionHandler?,
  playerConnection: PlayerConnection,
  locked: Boolean,
  inSelectMode: Boolean,
  selection: SnapshotStateList<String>,
  isListenTogetherGuest: Boolean,
  haptic: HapticFeedback,
  coroutineScope: CoroutineScope,
  snackbarHostState: SnackbarHostState,
  menuState: MenuState,
  bottomSheetPageState: BottomSheetPageState,
  onEnterSelectMode: () -> Unit,
  onDismissJobChange: (Job?) -> Unit,
  currentDismissJob: () -> Job?,
  modifier: Modifier = Modifier,
) {
  val palette = LocalSonancePalette.current

  LazyColumn(
    state = lazyListState,
    contentPadding =
      WindowInsets.systemBars
        .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
        .add(WindowInsets(top = 8.dp, bottom = ListItemHeight + 8.dp))
        .asPaddingValues(),
    modifier = modifier.fillMaxSize().nestedScroll(state.preUpPostDownNestedScrollConnection),
  ) {
    item(key = "queue_top_spacer") {
      Spacer(modifier = Modifier.animateContentSize().height(if (inSelectMode) 48.dp else 0.dp))
    }

    itemsIndexed(
      items = mutableQueueWindows,
      key = { _, item -> item.uid.toString() },
    ) { index, window ->
      ReorderableItem(state = reorderableState, key = window.uid.toString()) {
        val currentItem by rememberUpdatedState(window)
        val isActive = window.uid == currentPlayingUid
        val dismissBoxState =
          rememberSwipeToDismissBoxState(positionalThreshold = { totalDistance -> totalDistance })

        var processedDismiss by remember { mutableStateOf(false) }
        LaunchedEffect(dismissBoxState.currentValue) {
          val dv = dismissBoxState.currentValue
          if (
            !processedDismiss &&
              !isListenTogetherGuest &&
              (dv == SwipeToDismissBoxValue.StartToEnd || dv == SwipeToDismissBoxValue.EndToStart)
          ) {
            processedDismiss = true
            playerConnection.player.removeMediaItem(currentItem.firstPeriodIndex)
            currentDismissJob()?.cancel()
            val job = coroutineScope.launch {
              val snackbarResult =
                snackbarHostState.showSnackbar(
                  message =
                    context.getString(
                      R.string.removed_song_from_playlist,
                      currentItem.mediaItem.metadata?.title,
                    ),
                  actionLabel = context.getString(R.string.undo),
                  duration = SnackbarDuration.Short,
                )
              if (snackbarResult == SnackbarResult.ActionPerformed) {
                playerConnection.player.addMediaItem(currentItem.mediaItem)
                playerConnection.player.moveMediaItem(
                  mutableQueueWindows.size,
                  currentItem.firstPeriodIndex,
                )
              }
            }
            onDismissJobChange(job)
          }
          if (dv == SwipeToDismissBoxValue.Settled) {
            processedDismiss = false
          }
        }

        val onCheckedChange: (Boolean) -> Unit = { checked ->
          if (checked) selection.add(window.mediaItem.mediaId)
          else selection.remove(window.mediaItem.mediaId)
        }

        val rowContent: @Composable () -> Unit = {
          Row(
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.animateItem().padding(horizontal = 14.dp, vertical = 3.dp),
          ) {
            SonanceQueueTrackItem(
              index = index,
              mediaMetadata = window.mediaItem.metadata!!,
              isActive = isActive,
              isPlaying = isPlaying && isActive,
              isLocked = locked,
              onClick = {
                if (inSelectMode) {
                  onCheckedChange(window.mediaItem.mediaId !in selection)
                } else if (!isListenTogetherGuest) {
                  handleQueueItemClick(
                    index = index,
                    window = window,
                    currentWindowIndex = currentWindowIndex,
                    isCasting = isCasting,
                    castIsPlaying = castIsPlaying,
                    castHandler = castHandler,
                    playerConnection = playerConnection,
                  )
                }
              },
              onLongClick = {
                if (!inSelectMode) {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  onEnterSelectMode()
                  onCheckedChange(true)
                }
              },
              onMoreClick = {
                if (inSelectMode) {
                  onCheckedChange(window.mediaItem.mediaId !in selection)
                } else if (!isListenTogetherGuest) {
                  menuState.show {
                    QueueMenu(
                      mediaMetadata = window.mediaItem.metadata!!,
                      navController = navController,
                      playerBottomSheetState = playerBottomSheetState,
                      onShowDetailsDialog = {
                        bottomSheetPageState.show { ShowMediaInfo(window.mediaItem.mediaId) }
                      },
                      onDismiss = menuState::dismiss,
                    )
                  }
                }
              },
              trailingHandle = {
                if (inSelectMode) {
                  Checkbox(
                    checked = window.mediaItem.mediaId in selection,
                    onCheckedChange = onCheckedChange,
                  )
                } else if (!locked && !isListenTogetherGuest) {
                  Icon(
                    painter = painterResource(R.drawable.drag_handle),
                    contentDescription = null,
                    tint = palette.textMedium,
                    modifier =
                      Modifier.draggableHandle().padding(horizontal = 6.dp, vertical = 6.dp),
                  )
                }
              },
            )
          }
        }

        if (locked) {
          rowContent()
        } else {
          SwipeToDismissBox(state = dismissBoxState, backgroundContent = {}) { rowContent() }
        }
      }
    }

    if (automix.isNotEmpty()) {
      item(key = "automix_divider") {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
          Box(
            modifier =
              Modifier.clip(RoundedCornerShape(4.dp))
                .background(palette.accent.copy(alpha = 0.18f))
                .padding(horizontal = 6.dp, vertical = 2.dp)
          ) {
            Text(
              text = "AUTOMIX",
              fontSize = 9.sp,
              fontWeight = FontWeight.Bold,
              fontFamily = FontFamily.Monospace,
              color = palette.accent,
              letterSpacing = 1.sp,
            )
          }
          Text(
            text = stringResource(R.string.similar_content),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textMedium,
          )
        }
      }

      itemsIndexed(items = automix, key = { index, it -> "automix_${index}_${it.mediaId}" }) { index, item ->
        Row(
          horizontalArrangement = Arrangement.Center,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp),
        ) {
          SonanceAutomixTrackItem(
            mediaMetadata = item.metadata!!,
            onPlayNext = {
              if (!isListenTogetherGuest) playerConnection.service.playNextAutomix(item, index)
            },
            onAddToQueue = {
              if (!isListenTogetherGuest) playerConnection.service.addToQueueAutomix(item, index)
            },
            onLongClick = {
              menuState.show {
                QueueMenu(
                  mediaMetadata = item.metadata!!,
                  navController = navController,
                  playerBottomSheetState = playerBottomSheetState,
                  onShowDetailsDialog = {
                    bottomSheetPageState.show { ShowMediaInfo(item.mediaId) }
                  },
                  onDismiss = menuState::dismiss,
                )
              }
            },
          )
        }
      }
    }
  }
}

private fun handleQueueItemClick(
  index: Int,
  window: Timeline.Window,
  currentWindowIndex: Int,
  isCasting: Boolean,
  castIsPlaying: Boolean,
  castHandler: CastConnectionHandler?,
  playerConnection: PlayerConnection,
) {
  if (index == currentWindowIndex) {
    if (isCasting) {
      if (castIsPlaying) castHandler?.pause() else castHandler?.play()
    } else {
      playerConnection.togglePlayPause()
    }
    return
  }

  if (isCasting) {
    val navigated = castHandler?.navigateToMediaIfInQueue(window.mediaItem.mediaId) ?: false
    if (!navigated) {
      playerConnection.player.seekToDefaultPosition(window.firstPeriodIndex)
    }
  } else {
    playerConnection.player.seekToDefaultPosition(window.firstPeriodIndex)
    playerConnection.player.playWhenReady = true
  }
}

@Composable
internal fun ClearQueueConfirmDialog(
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  DefaultDialog(
    onDismiss = onDismiss,
    icon = {
      Icon(
        painter = painterResource(R.drawable.clear_all),
        contentDescription = null,
        modifier = Modifier.size(24.dp),
      )
    },
    title = { Text(stringResource(R.string.clear_queue)) },
    buttons = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
      Spacer(Modifier.width(8.dp))
      Button(onClick = onConfirm) { Text(stringResource(R.string.clear)) }
    },
  ) {
    Text(
      text = stringResource(R.string.clear_queue_confirm),
      style = MaterialTheme.typography.bodyMedium,
    )
  }
}
