package echo.music.iad1tya.ui.player

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import echo.music.iad1tya.LocalListenTogetherManager
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.ListItemHeight
import echo.music.iad1tya.constants.PlayerBackgroundStyle
import echo.music.iad1tya.constants.QueueEditLockKey
import echo.music.iad1tya.constants.ShowCommentButtonKey
import echo.music.iad1tya.constants.UseNewPlayerDesignKey
import echo.music.iad1tya.echomusic.AudioDeviceBottomSheet
import echo.music.iad1tya.echomusic.isBluetoothHeadphoneConnected
import echo.music.iad1tya.extensions.metadata
import echo.music.iad1tya.extensions.move
import echo.music.iad1tya.extensions.toggleRepeatMode
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.ui.component.ActionPromptDialog
import echo.music.iad1tya.ui.component.BottomSheet
import echo.music.iad1tya.ui.component.BottomSheetState
import echo.music.iad1tya.ui.component.DefaultDialog
import echo.music.iad1tya.ui.component.LocalBottomSheetPageState
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.MediaMetadataListItem
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.ui.component.reactiveTouchLoop
import com.music.echo.ui.player.SonancePlayerMenuSheet
import com.music.echo.ui.player.SonanceNowPlayingDeckCard
import com.music.echo.ui.player.SonanceQueueTrackItem
import com.music.echo.ui.player.SonanceAutomixTrackItem
import echo.music.iad1tya.ui.menu.PlayerMenu
import echo.music.iad1tya.ui.menu.QueueMenu
import echo.music.iad1tya.ui.menu.SelectionMediaMetadataMenu
import echo.music.iad1tya.ui.screens.CommentSheet
import echo.music.iad1tya.ui.utils.ShowMediaInfo
import echo.music.iad1tya.utils.listItemShape
import echo.music.iad1tya.utils.makeTimeString
import echo.music.iad1tya.utils.rememberPreference
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@SuppressLint("UnrememberedMutableState")
@OptIn(
  ExperimentalFoundationApi::class,
  ExperimentalMaterial3Api::class,
  ExperimentalMaterial3ExpressiveApi::class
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
  onToggleLyrics: () -> Unit = {},
) {
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val clipboardManager = LocalClipboard.current
  val menuState = LocalMenuState.current
  val bottomSheetPageState = LocalBottomSheetPageState.current
  var showAudioDeviceBottomSheet by remember { mutableStateOf(false) }

  val isBluetoothConnected by
    produceState(initialValue = isBluetoothHeadphoneConnected(context)) {
      val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

      val receiver =
        object : BroadcastReceiver() {
          override fun onReceive(context: Context, intent: Intent) {
            value = isBluetoothHeadphoneConnected(context)
          }
        }

      val callback =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
          object : android.media.AudioDeviceCallback() {
            override fun onAudioDevicesAdded(
              addedDevices: Array<out android.media.AudioDeviceInfo>?
            ) {
              value = isBluetoothHeadphoneConnected(context)
            }

            override fun onAudioDevicesRemoved(
              removedDevices: Array<out android.media.AudioDeviceInfo>?
            ) {
              value = isBluetoothHeadphoneConnected(context)
            }
          }
        } else null

      val filter =
        IntentFilter().apply {
          addAction(AudioManager.ACTION_HEADSET_PLUG)
          addAction("android.bluetooth.adapter.action.STATE_CHANGED")
          addAction("android.bluetooth.device.action.ACL_CONNECTED")
          addAction("android.bluetooth.device.action.ACL_DISCONNECTED")
          addAction("android.media.AUDIO_BECOMING_NOISY")
        }

      context.registerReceiver(receiver, filter)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && callback != null) {
        audioManager.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
      }

      awaitDispose {
        context.unregisterReceiver(receiver)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && callback != null) {
          audioManager.unregisterAudioDeviceCallback(callback)
        }
      }
    }

  val listenTogetherManager = LocalListenTogetherManager.current
  val isListenTogetherGuest by
    listenTogetherManager?.guestPlaybackRestricted?.collectAsState(initial = false)
      ?: remember { mutableStateOf(false) }

  val playerConnection = LocalPlayerConnection.current ?: return
  val palette = LocalSonancePalette.current
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val repeatMode by playerConnection.repeatMode.collectAsState()

  val currentWindowIndex by playerConnection.currentWindowIndex.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
  val currentSong by playerConnection.currentSong.collectAsState(initial = null)
  val shuffleModeEnabled by playerConnection.shuffleModeEnabled.collectAsState()

  val currentFormat by playerConnection.currentFormat.collectAsState(initial = null)

  val selectedSongs = remember { mutableStateListOf<MediaMetadata>() }
  val selectedItems = remember { mutableStateListOf<Timeline.Window>() }

  val castHandler =
    remember(playerConnection) {
      try {
        playerConnection.service.castConnectionHandler
      } catch (e: Exception) {
        null
      }
    }
  val isCasting by castHandler?.isCasting?.collectAsState() ?: remember { mutableStateOf(false) }
  val castIsPlaying by
    castHandler?.castIsPlaying?.collectAsState() ?: remember { mutableStateOf(false) }

  var inSelectMode by rememberSaveable { mutableStateOf(false) }
  val selection =
    rememberSaveable(
      saver =
        listSaver<MutableList<String>, String>(
          save = { it.toList() },
          restore = { it.toMutableStateList() }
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

  val coroutineScope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  var dismissJob: Job? by remember { mutableStateOf(null) }

  var showSleepTimerDialog by remember { mutableStateOf(false) }
  var sleepTimerValue by remember { mutableFloatStateOf(30f) }
  val sleepTimerEnabled =
    remember(
      playerConnection.service.sleepTimer.triggerTime,
      playerConnection.service.sleepTimer.pauseWhenSongEnd
    ) {
      playerConnection.service.sleepTimer.isActive
    }
  var sleepTimerTimeLeft by remember { mutableLongStateOf(0L) }
  var showCommentSheet by rememberSaveable { mutableStateOf(false) }
  var showClearQueueDialog by rememberSaveable { mutableStateOf(false) }

  LaunchedEffect(sleepTimerEnabled) {
    if (sleepTimerEnabled) {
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
  }

  BottomSheet(
    state = state,
    modifier = modifier,
    background = { Box(Modifier.fillMaxSize().background(Color.Unspecified)) },
    collapsedContent = {
      if (useNewPlayerDesign) {

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .padding(horizontal = 24.dp, vertical = 10.dp)
              .windowInsetsPadding(
                WindowInsets.systemBars.only(
                  WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
                ),
              ),
        ) {
          val dockButtonShape = RoundedCornerShape(14.dp)

          // 1. Queue Button
          Box(
            modifier =
              Modifier.size(42.dp)
                .clip(dockButtonShape)
                .background(palette.elevated)
                .border(1.dp, palette.border, dockButtonShape)
                .reactiveTouchLoop(accentColor = palette.accent)
                .clickable { state.expandSoft() },
            contentAlignment = Alignment.Center
          ) {
            Icon(
              painter = painterResource(R.drawable.queue_music),
              contentDescription = stringResource(R.string.queue),
              tint = palette.textHigh,
              modifier = Modifier.size(20.dp)
            )
          }

          // 2. Sleep Timer Button
          Box(
            modifier =
              Modifier.height(42.dp)
                .then(if (sleepTimerEnabled) Modifier.padding(horizontal = 4.dp) else Modifier.width(42.dp))
                .clip(dockButtonShape)
                .background(if (sleepTimerEnabled) palette.accent.copy(alpha = 0.18f) else palette.elevated)
                .border(1.dp, if (sleepTimerEnabled) palette.accent else palette.border, dockButtonShape)
                .reactiveTouchLoop(accentColor = palette.accent)
                .clickable(enabled = !isListenTogetherGuest) {
                  if (sleepTimerEnabled) {
                    playerConnection.service.sleepTimer.clear()
                  } else {
                    showSleepTimerDialog = true
                  }
                }
                .padding(horizontal = if (sleepTimerEnabled) 10.dp else 0.dp),
            contentAlignment = Alignment.Center
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              Icon(
                painter = painterResource(R.drawable.bedtime),
                contentDescription = stringResource(R.string.sleep_timer),
                tint = if (sleepTimerEnabled) palette.accent else palette.textHigh,
                modifier = Modifier.size(18.dp)
              )
              if (sleepTimerEnabled) {
                Text(
                  text = makeTimeString(sleepTimerTimeLeft),
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  color = palette.accent
                )
              }
            }
          }

          // 3. Lyrics Button
          Box(
            modifier =
              Modifier.size(42.dp)
                .clip(dockButtonShape)
                .background(if (showInlineLyrics) palette.accent.copy(alpha = 0.18f) else palette.elevated)
                .border(1.dp, if (showInlineLyrics) palette.accent else palette.border, dockButtonShape)
                .reactiveTouchLoop(accentColor = palette.accent)
                .clickable { onToggleLyrics() },
            contentAlignment = Alignment.Center
          ) {
            Icon(
              painter = painterResource(R.drawable.lyrics),
              contentDescription = stringResource(R.string.lyrics),
              tint = if (showInlineLyrics) palette.accent else palette.textHigh,
              modifier = Modifier.size(20.dp)
            )
          }

          if (showCommentButton) {
            Box(
              modifier =
                Modifier.size(42.dp)
                  .clip(dockButtonShape)
                  .background(if (showCommentSheet) palette.accent.copy(alpha = 0.18f) else palette.elevated)
                  .border(1.dp, if (showCommentSheet) palette.accent else palette.border, dockButtonShape)
                  .reactiveTouchLoop(accentColor = palette.accent)
                  .clickable { showCommentSheet = true },
              contentAlignment = Alignment.Center
            ) {
              Icon(
                painter = painterResource(R.drawable.chat_msg),
                contentDescription = null,
                tint = if (showCommentSheet) palette.accent else palette.textHigh,
                modifier = Modifier.size(20.dp)
              )
            }
          }

          Spacer(modifier = Modifier.weight(1f))

          // 4. Bespoke 3-Dots Action Button
          Box(
            modifier =
              Modifier.size(42.dp)
                .clip(CircleShape)
                .background(palette.elevated)
                .border(1.dp, palette.borderHighlight, CircleShape)
                .reactiveTouchLoop(accentColor = palette.accent)
                .clickable {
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
                      onClearQueue = { showClearQueueDialog = true },
                      onDismiss = menuState::dismiss
                    )
                  }
                },
            contentAlignment = Alignment.Center
          ) {
            Icon(
              painter = painterResource(id = R.drawable.more_vert),
              contentDescription = null,
              modifier = Modifier.size(20.dp),
              tint = palette.accent
            )
          }
        }
      } else {

        Row(
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .padding(horizontal = 30.dp, vertical = 12.dp)
              .windowInsetsPadding(
                WindowInsets.systemBars.only(
                  WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
                ),
              ),
        ) {
          TextButton(onClick = { state.expandSoft() }, modifier = Modifier.wrapContentWidth()) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
            ) {
              Icon(
                painter = painterResource(id = R.drawable.apple_queue),
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = TextBackgroundColor
              )
            }
          }

          Row(
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            modifier = Modifier.width(120.dp)
          ) {
            ToggleButton(
              checked = false,
              onCheckedChange = { showAudioDeviceBottomSheet = true },
              shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
              modifier = Modifier.height(56.dp).weight(1f),
              colors =
                ToggleButtonDefaults.toggleButtonColors(
                  containerColor = TextBackgroundColor.copy(alpha = 0.2f),
                  contentColor = TextBackgroundColor,
                  checkedContainerColor = TextBackgroundColor.copy(alpha = 0.4f),
                  checkedContentColor = TextBackgroundColor
                )
            ) {
              Icon(
                painter =
                  painterResource(
                    if (isBluetoothConnected) R.drawable.headset_applemusic
                    else R.drawable.speaker_apple
                  ),
                contentDescription = null,
                modifier = Modifier.size(30.dp)
              )
            }

            ToggleButton(
              checked = sleepTimerEnabled,
              onCheckedChange = {
                if (!isListenTogetherGuest) {
                  if (sleepTimerEnabled) {
                    playerConnection.service.sleepTimer.clear()
                  } else {
                    showSleepTimerDialog = true
                  }
                }
              },
              shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
              modifier = Modifier.height(56.dp).weight(1f),
              colors =
                ToggleButtonDefaults.toggleButtonColors(
                  containerColor = TextBackgroundColor.copy(alpha = 0.2f),
                  contentColor = TextBackgroundColor,
                  checkedContainerColor = TextBackgroundColor.copy(alpha = 0.4f),
                  checkedContentColor = TextBackgroundColor
                )
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
              ) {
                Icon(
                  painter = painterResource(id = R.drawable.sleep_timer),
                  contentDescription = null,
                  modifier = Modifier.size(30.dp)
                )
                if (sleepTimerEnabled) {
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = makeTimeString(sleepTimerTimeLeft),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextBackgroundColor,
                    maxLines = 1
                  )
                }
              }
            }
          }

          TextButton(onClick = { onToggleLyrics() }, modifier = Modifier.wrapContentWidth()) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
            ) {
              Icon(
                painter = painterResource(id = R.drawable.apple_music_me),
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = TextBackgroundColor
              )
            }
          }
        }
      }
      if (showAudioDeviceBottomSheet) {
        AudioDeviceBottomSheet(onDismiss = { showAudioDeviceBottomSheet = false })
      }

      if (showSleepTimerDialog) {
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
          onDismiss = { showSleepTimerDialog = false },
          onConfirm = {
            showSleepTimerDialog = false
            playerConnection.service.sleepTimer.start(sleepTimerValue.roundToInt())
          },
          onCancel = { showSleepTimerDialog = false },
          onReset = { sleepTimerValue = 30f },
          content = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                text =
                  pluralStringResource(
                    R.plurals.minute,
                    sleepTimerValue.roundToInt(),
                    sleepTimerValue.roundToInt()
                  ),
                style = MaterialTheme.typography.bodyLarge,
              )

              Spacer(Modifier.height(16.dp))

              Slider(
                value = sleepTimerValue,
                onValueChange = { sleepTimerValue = it },
                valueRange = 5f..120f,
                steps = (120 - 5) / 5 - 1,
                modifier = Modifier.fillMaxWidth()
              )

              Spacer(Modifier.height(8.dp))

              OutlinedButton(
                onClick = {
                  showSleepTimerDialog = false
                  playerConnection.service.sleepTimer.start(-1)
                }
              ) {
                Text(stringResource(R.string.end_of_song))
              }
            }
          }
        )
      }
    },
  ) {
    val queueTitle by playerConnection.queueTitle.collectAsState()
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
        if (currentWindowIndex in queueWindows.indices) {
          queueWindows[currentWindowIndex].uid
        } else null
      }

    val reorderableState =
      rememberReorderableLazyListState(
        lazyListState = lazyListState,
        scrollThresholdPadding =
          WindowInsets.systemBars
            .add(WindowInsets(top = ListItemHeight, bottom = ListItemHeight))
            .asPaddingValues()
      ) { from, to ->
        val currentDragInfo = dragInfo
        dragInfo =
          if (currentDragInfo == null) {
            from.index to to.index
          } else {
            currentDragInfo.first to to.index
          }

        val safeFrom = (from.index - headerItems).coerceIn(0, mutableQueueWindows.lastIndex)
        val safeTo = (to.index - headerItems).coerceIn(0, mutableQueueWindows.lastIndex)

        mutableQueueWindows.move(safeFrom, safeTo)
      }

    LaunchedEffect(reorderableState.isAnyItemDragging) {
      if (!reorderableState.isAnyItemDragging) {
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
                System.currentTimeMillis()
              )
            )
          }
          dragInfo = null
        }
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

    Column(
      modifier = Modifier.fillMaxSize().background(background),
    ) {
      Column(
        modifier =
          Modifier.clickable(
              indication = null,
              interactionSource = remember { MutableInteractionSource() }
            ) {}
            .windowInsetsPadding(
              WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            ),
      ) {
        // 1. Studio Now Playing Deck Card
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
                onClearQueue = { showClearQueueDialog = true },
                onDismiss = menuState::dismiss
              )
            }
          },
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
        )

        // 2. Queue Header & Utility Bar
        Row(
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Text(
              text = "UP NEXT",
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
              fontFamily = FontFamily.Monospace,
              color = palette.textHigh,
              letterSpacing = 1.sp
            )
            Box(
              modifier =
                Modifier.clip(RoundedCornerShape(6.dp))
                  .background(palette.elevated)
                  .border(1.dp, palette.border, RoundedCornerShape(6.dp))
                  .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
              Text(
                text = "${queueWindows.size} • ${makeTimeString(queueLength * 1000L)}",
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = palette.textMedium
              )
            }
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            // Radio button
            if (!isListenTogetherGuest) {
              Box(
                modifier =
                  Modifier.height(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.elevated)
                    .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                    .clickable {
                      Toast.makeText(
                        context,
                        context.getString(R.string.starting_radio),
                        Toast.LENGTH_SHORT
                      ).show()
                      playerConnection.startRadioSeamlessly()
                    }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  Icon(
                    painter = painterResource(R.drawable.radio),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(14.dp)
                  )
                  Text(
                    text = "Radio",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.textHigh
                  )
                }
              }
            }

            // Clear button
            val hasUpcomingSongs = currentWindowIndex != -1 && currentWindowIndex < queueWindows.lastIndex
            if (!locked && !isListenTogetherGuest && !inSelectMode && hasUpcomingSongs) {
              Box(
                modifier =
                  Modifier.height(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.elevated)
                    .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                    .clickable { showClearQueueDialog = true }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  Icon(
                    painter = painterResource(R.drawable.clear_all),
                    contentDescription = null,
                    tint = palette.textMedium,
                    modifier = Modifier.size(14.dp)
                  )
                  Text(
                    text = "Clear",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.textMedium
                  )
                }
              }
            }
          }
        }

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
          Row(
            modifier = Modifier.height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = onExitSelectionMode,
            ) {
              Icon(
                painter = painterResource(R.drawable.close),
                contentDescription = null,
              )
            }
            Text(
              text = pluralStringResource(R.plurals.n_selected, count, count),
              modifier = Modifier.weight(1f)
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
              }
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

      Box(modifier = Modifier.weight(1f)) {
        LazyColumn(
          state = lazyListState,
          contentPadding =
            WindowInsets.systemBars
              .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
              .add(
                WindowInsets(
                  top = 8.dp,
                  bottom = ListItemHeight + 8.dp,
                ),
              )
              .asPaddingValues(),
          modifier = Modifier.fillMaxSize().nestedScroll(state.preUpPostDownNestedScrollConnection)
        ) {
          item(key = "queue_top_spacer") {
            Spacer(
              modifier = Modifier.animateContentSize().height(if (inSelectMode) 48.dp else 0.dp),
            )
          }

          itemsIndexed(
            items = mutableQueueWindows,
            key = { _, item -> item.uid.toString() },
          ) { index, window ->
            ReorderableItem(
              state = reorderableState,
              key = window.uid.toString(),
            ) {
              val currentItem by rememberUpdatedState(window)
              val isActive = window.uid == currentPlayingUid
              val dismissBoxState =
                rememberSwipeToDismissBoxState(
                  positionalThreshold = { totalDistance -> totalDistance }
                )

              var processedDismiss by remember { mutableStateOf(false) }
              LaunchedEffect(dismissBoxState.currentValue) {
                val dv = dismissBoxState.currentValue
                if (
                  !processedDismiss &&
                    !isListenTogetherGuest &&
                    (dv == SwipeToDismissBoxValue.StartToEnd ||
                      dv == SwipeToDismissBoxValue.EndToStart)
                ) {
                  processedDismiss = true
                  playerConnection.player.removeMediaItem(currentItem.firstPeriodIndex)
                  dismissJob?.cancel()
                  dismissJob =
                    coroutineScope.launch {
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
                }
                if (dv == SwipeToDismissBoxValue.Settled) {
                  processedDismiss = false
                }
              }

              val onCheckedChange: (Boolean) -> Unit = {
                if (it) {
                  selection.add(window.mediaItem.mediaId)
                } else {
                  selection.remove(window.mediaItem.mediaId)
                }
              }

              val content: @Composable () -> Unit = {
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
                        if (index == currentWindowIndex) {
                          if (isCasting) {
                            if (castIsPlaying) castHandler?.pause() else castHandler?.play()
                          } else {
                            playerConnection.togglePlayPause()
                          }
                        } else {
                          if (isCasting) {
                            val mediaId = window.mediaItem.mediaId
                            val navigated = castHandler?.navigateToMediaIfInQueue(mediaId) ?: false
                            if (!navigated) {
                              playerConnection.player.seekToDefaultPosition(window.firstPeriodIndex)
                            }
                          } else {
                            playerConnection.player.seekToDefaultPosition(window.firstPeriodIndex)
                            playerConnection.player.playWhenReady = true
                          }
                        }
                      }
                    },
                    onLongClick = {
                      if (!inSelectMode) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        inSelectMode = true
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
                              window.mediaItem.mediaId.let { bottomSheetPageState.show { ShowMediaInfo(it) } }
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
                          onCheckedChange = onCheckedChange
                        )
                      } else if (!locked && !isListenTogetherGuest) {
                        Icon(
                          painter = painterResource(R.drawable.drag_handle),
                          contentDescription = null,
                          tint = palette.textMedium,
                          modifier = Modifier.draggableHandle().padding(horizontal = 6.dp, vertical = 6.dp)
                        )
                      }
                    }
                  )
                }
              }

              if (locked) {
                content()
              } else {
                SwipeToDismissBox(
                  state = dismissBoxState,
                  backgroundContent = {},
                ) {
                  content()
                }
              }
            }
          }

          if (automix.isNotEmpty()) {
            item(key = "automix_divider") {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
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
                    letterSpacing = 1.sp
                  )
                }
                Text(
                  text = stringResource(R.string.similar_content),
                  fontSize = 13.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = palette.textMedium
                )
              }
            }

            itemsIndexed(
              items = automix,
              key = { _, it -> it.mediaId },
            ) { index, item ->
              Row(
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp)
              ) {
                SonanceAutomixTrackItem(
                  mediaMetadata = item.metadata!!,
                  onPlayNext = {
                    if (!isListenTogetherGuest) {
                      playerConnection.service.playNextAutomix(item, index)
                    }
                  },
                  onAddToQueue = {
                    if (!isListenTogetherGuest) {
                      playerConnection.service.addToQueueAutomix(item, index)
                    }
                  },
                  onLongClick = {
                    menuState.show {
                      QueueMenu(
                        mediaMetadata = item.metadata!!,
                        navController = navController,
                        playerBottomSheetState = playerBottomSheetState,
                        onShowDetailsDialog = {
                          item.mediaId.let { bottomSheetPageState.show { ShowMediaInfo(it) } }
                        },
                        onDismiss = menuState::dismiss,
                      )
                    }
                  }
                )
              }
            }
          }
        }

        SnackbarHost(
          hostState = snackbarHostState,
          modifier =
            Modifier.padding(
                bottom =
                  ListItemHeight +
                    WindowInsets.systemBars.asPaddingValues().calculateBottomPadding(),
              )
              .align(Alignment.BottomCenter),
        )
      }
    }
  }

  if (showCommentSheet) {
    CommentSheet(videoId = mediaMetadata?.id ?: "", onDismiss = { showCommentSheet = false })
  }

  if (showClearQueueDialog) {
    DefaultDialog(
      onDismiss = { showClearQueueDialog = false },
      icon = {
        Icon(
          painter = painterResource(R.drawable.clear_all),
          contentDescription = null,
          modifier = Modifier.size(24.dp)
        )
      },
      title = { Text(stringResource(R.string.clear_queue)) },
      buttons = {
        TextButton(onClick = { showClearQueueDialog = false }) {
          Text(stringResource(R.string.cancel))
        }
        Spacer(Modifier.width(8.dp))
        Button(
          onClick = {
            showClearQueueDialog = false
            val clearedState = playerConnection.clearQueue()
            if (clearedState != null && clearedState.removedItems.isNotEmpty()) {
              dismissJob?.cancel()
              dismissJob =
                coroutineScope.launch {
                  val snackbarResult =
                    snackbarHostState.showSnackbar(
                      message = context.getString(R.string.queue_cleared),
                      actionLabel = context.getString(R.string.undo),
                      duration = SnackbarDuration.Short,
                    )
                  if (snackbarResult == SnackbarResult.ActionPerformed) {
                    playerConnection.restoreQueue(clearedState)
                  }
                }
            }
          }
        ) {
          Text(stringResource(R.string.clear))
        }
      }
    ) {
      Text(
        text = stringResource(R.string.clear_queue_confirm),
        style = MaterialTheme.typography.bodyMedium
      )
    }
  }
}

@Composable
private fun PlayerQueueButton(
  icon: Int,
  onClick: () -> Unit,
  isActive: Boolean,
  enabled: Boolean = true,
  shape: RoundedCornerShape,
  modifier: Modifier = Modifier,
  text: String? = null,
  textButtonColor: Color,
  iconButtonColor: Color,
  iconSize: androidx.compose.ui.unit.Dp,
  textBackgroundColor: Color,
  playerBackground: PlayerBackgroundStyle
) {
  val buttonModifier = Modifier.clip(shape).clickable(enabled = enabled, onClick = onClick)

  val alphaFactor = if (enabled) 1f else 0.35f

  val appliedModifier =
    if (isActive) {
      modifier.then(buttonModifier.background(textButtonColor)).alpha(alphaFactor)
    } else {
      modifier
        .then(
          buttonModifier.border(
            width = 1.dp,
            color = textButtonColor.copy(alpha = 0.3f),
            shape = shape
          )
        )
        .alpha(alphaFactor)
    }

  Box(modifier = appliedModifier, contentAlignment = Alignment.Center) {
    if (text != null) {
      Text(
        text = text,
        color = iconButtonColor.copy(alpha = if (enabled) 1f else 0.6f),
        fontSize = 10.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().basicMarquee()
      )
    } else {
      val baseTint =
        if (isActive) {
          iconButtonColor
        } else {
          when (playerBackground) {
            PlayerBackgroundStyle.BLUR,
            PlayerBackgroundStyle.GRADIENT,
            PlayerBackgroundStyle.GLOW_ANIMATED,
            PlayerBackgroundStyle.APPLE_MUSIC,
            PlayerBackgroundStyle.LIVE_MESH,
            PlayerBackgroundStyle.LIQUID_GLASS -> Color.White
            PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
          }
        }
      val finalTint = if (enabled) baseTint else baseTint.copy(alpha = 0.5f)
      Icon(
        painter = painterResource(id = icon),
        contentDescription = null,
        modifier = Modifier.size(iconSize),
        tint = finalTint
      )
    }
  }
}
