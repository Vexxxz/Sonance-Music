package vex.sonance.app.ui.menu

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.widget.Toast
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.navigation.NavController
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalDownloadUtil
import vex.sonance.app.LocalListenTogetherManager
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.LocalRingtoneViewModel
import vex.sonance.app.R
import vex.sonance.app.constants.QueueEditLockKey
import vex.sonance.app.constants.ShowLyricsOnPlayerKey
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.constants.VarispeedKey
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.ui.component.BottomSheetState
import vex.sonance.app.ui.component.CastButton
import vex.sonance.app.ui.component.DefaultDialog
import vex.sonance.app.ui.component.Material3MenuGroup
import vex.sonance.app.ui.component.Material3MenuItemData
import vex.sonance.app.ui.component.NewAction
import vex.sonance.app.ui.component.NewActionGrid
import vex.sonance.app.utils.rememberPreference

/**
 * Legacy/contextual player overflow menu sheet providing radio, playlist, sharing, Song DNA,
 * offline download, MP3 export, ringtone trimming, Listen Together, equalizer, and speed/pitch
 * controls.
 */
@Composable
fun PlayerMenu(
  mediaMetadata: MediaMetadata?,
  navController: NavController,
  playerBottomSheetState: BottomSheetState,
  isQueueTrigger: Boolean? = false,
  isQueueLocked: Boolean? = null,
  inSelectMode: Boolean = false,
  onShowDetailsDialog: () -> Unit,
  onClearQueue: (() -> Unit)? = null,
  onDismiss: () -> Unit,
) {
  mediaMetadata ?: return
  val context = LocalContext.current
  val database = LocalDatabase.current
  val playerConnection = LocalPlayerConnection.current ?: return

  val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
  var systemVolume by remember {
    mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat())
  }
  var maxSystemVolume by remember {
    mutableFloatStateOf(audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).toFloat())
  }

  DisposableEffect(context) {
    val volumeChangeReceiver =
      object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
          if (intent.action == "android.media.VOLUME_CHANGED_ACTION") {
            val streamType = intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1)
            if (streamType == AudioManager.STREAM_MUSIC) {
              systemVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
              maxSystemVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).toFloat()
            }
          }
        }
      }
    context.registerReceiver(
      volumeChangeReceiver,
      IntentFilter("android.media.VOLUME_CHANGED_ACTION"),
    )
    onDispose { context.unregisterReceiver(volumeChangeReceiver) }
  }

  val castHandler =
    remember(playerConnection) {
      runCatching { playerConnection.service.castConnectionHandler }.getOrNull()
    }
  val varispeedMode by rememberPreference(VarispeedKey, defaultValue = false)
  var showSpeedDialog by rememberSaveable { mutableStateOf(false) }

  val isCasting by castHandler?.isCasting?.collectAsState() ?: remember { mutableStateOf(false) }
  val castDeviceName by
    castHandler?.castDeviceName?.collectAsState() ?: remember { mutableStateOf<String?>(null) }

  val download by
    LocalDownloadUtil.current.getDownload(mediaMetadata.id).collectAsState(initial = null)
  val artists = remember(mediaMetadata.artists) { mediaMetadata.artists.filter { it.id != null } }

  var showChoosePlaylistDialog by rememberSaveable { mutableStateOf(false) }
  val (showLyricsOnPlayer, onShowLyricsOnPlayerChange) =
    rememberPreference(key = ShowLyricsOnPlayerKey, defaultValue = false)

  val exportState =
    rememberAudioExportState(listOf(mediaMetadata.id), singleSongId = mediaMetadata.id)
  val exportTrackSpec =
    remember(mediaMetadata, artists) {
      ExportTrackSpec(
        songId = mediaMetadata.id,
        title = mediaMetadata.title,
        artist = artists.joinToString(", ") { it.name },
        album = mediaMetadata.album?.title.orEmpty(),
        artworkUrl = mediaMetadata.thumbnailUrl.orEmpty(),
        durationSeconds = mediaMetadata.duration,
      )
    }

  var showReExportDialog by remember { mutableStateOf(false) }
  ReExportConfirmDialog(
    visible = showReExportDialog,
    onConfirm = {
      showReExportDialog = false
      startAudioExport(
        context = context,
        directoryUri = exportState.directoryUri,
        tracks = listOf(exportTrackSpec),
        dismissOnMissingDir = true,
        dismissOnStart = true,
        onDismiss = onDismiss,
      )
    },
    onDismiss = { showReExportDialog = false },
  )

  var showClearQueueDialog by rememberSaveable { mutableStateOf(false) }
  if (showClearQueueDialog) {
    DefaultDialog(
      onDismiss = { showClearQueueDialog = false },
      icon = {
        Icon(
          painter = painterResource(R.drawable.clear_all),
          contentDescription = null,
          modifier = Modifier.size(24.dp),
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
            onDismiss()
            playerConnection.clearQueue()
          }
        ) {
          Text(stringResource(R.string.clear))
        }
      },
    ) {
      Text(
        text = stringResource(R.string.clear_queue_confirm),
        style = MaterialTheme.typography.bodyMedium,
      )
    }
  }

  var showListenTogetherDialog by rememberSaveable { mutableStateOf(false) }
  val listenTogetherManager = LocalListenTogetherManager.current
  val ringtoneViewModel = LocalRingtoneViewModel.current
  val isListenTogetherGuest by
    listenTogetherManager?.guestPlaybackRestricted?.collectAsState(initial = false)
      ?: remember { mutableStateOf(false) }
  val pendingSuggestions by
    listenTogetherManager?.pendingSuggestions?.collectAsState(initial = emptyList())
      ?: remember { mutableStateOf(emptyList()) }

  AddToPlaylistDialog(
    isVisible = showChoosePlaylistDialog,
    songIdsHint = listOf(mediaMetadata.id),
    onGetSong = {
      database.transaction { insert(mediaMetadata) }
      listOf(mediaMetadata.id)
    },
    onDismiss = { showChoosePlaylistDialog = false },
  )

  ListenTogetherDialog(
    visible = showListenTogetherDialog,
    mediaMetadata = mediaMetadata,
    onDismiss = { showListenTogetherDialog = false },
  )

  var showSelectArtistDialog by rememberSaveable { mutableStateOf(false) }
  SelectArtistDialog(
    visible = showSelectArtistDialog,
    artists = artists.map { SelectableArtistOption(id = it.id.orEmpty(), name = it.name) },
    showAvatar = false,
    onSelectArtist = { artistId ->
      navController.navigate("artist/$artistId")
      showSelectArtistDialog = false
      playerBottomSheetState.collapseSoft()
      onDismiss()
    },
    onDismiss = { showSelectArtistDialog = false },
  )

  var showSongDnaDialog by rememberSaveable { mutableStateOf(false) }
  SongDnaDialog(
    visible = showSongDnaDialog,
    mediaMetadata = mediaMetadata,
    onDismiss = { showSongDnaDialog = false },
  )

  var showPitchTempoDialog by rememberSaveable { mutableStateOf(false) }
  if (showSpeedDialog) SpeedDialog(onDismiss = { showSpeedDialog = false })
  if (showPitchTempoDialog) TempoPitchDialog(onDismiss = { showPitchTempoDialog = false })

  if (isQueueTrigger != true && isCasting && castDeviceName != null) {
    Column(
      modifier =
        Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 24.dp, bottom = 6.dp)
    ) {
      Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
      ) {
        Icon(
          painter = painterResource(R.drawable.cast),
          contentDescription = null,
          modifier = Modifier.size(24.dp),
          tint = SonanceStageTokens.colors.accent,
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = stringResource(R.string.casting_to, castDeviceName.orEmpty()),
          style = SonanceStageTokens.type.body,
          color = SonanceStageTokens.colors.accent,
        )
      }
    }
  }

  LazyColumn(
    contentPadding =
      PaddingValues(
        bottom = 8.dp + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()
      )
  ) {
    item {
      val startingRadioText = stringResource(R.string.starting_radio)
      NewActionGrid(
        actions =
          listOfNotNull(
            if (!isListenTogetherGuest) {
              NewAction(
                icon = { MenuActionGridIcon(R.drawable.radio, size = 32.dp) },
                text = stringResource(R.string.start_an_radio),
                onClick = {
                  Toast.makeText(context, startingRadioText, Toast.LENGTH_SHORT).show()
                  playerConnection.startRadioSeamlessly()
                  onDismiss()
                },
              )
            } else null,
            NewAction(
              icon = { MenuActionGridIcon(R.drawable.playlist_add, size = 32.dp) },
              text = stringResource(R.string.add_to_playlist),
              onClick = { showChoosePlaylistDialog = true },
            ),
            shareTextAction(
              context = context,
              shareText = "https://music.youtube.com/watch?v=${mediaMetadata.id}",
              onDismiss = onDismiss,
              iconSize = 32.dp,
            ),
          ),
        columns = if (isListenTogetherGuest) 2 else 3,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp),
      )
    }

    item {
      val infiniteTransition = rememberInfiniteTransition()
      val dnaAnimatedColor by
        infiniteTransition.animateColor(
          initialValue = SonanceStageTokens.colors.accent,
          targetValue = SonanceStageTokens.colors.secondary,
          animationSpec =
            infiniteRepeatable(
              animation = tween(400, easing = LinearEasing),
              repeatMode = RepeatMode.Reverse,
            ),
          label = "dnaColor",
        )
      val (queueLockedPref) = rememberPreference(QueueEditLockKey, defaultValue = false)
      val effectiveQueueLocked = isQueueLocked ?: queueLockedPref
      val timeline = playerConnection.player.currentTimeline
      val currentIdx = playerConnection.player.currentMediaItemIndex
      val hasUpcomingSongs =
        !timeline.isEmpty &&
          currentIdx != C.INDEX_UNSET &&
          timeline.getNextWindowIndex(
            currentIdx,
            Player.REPEAT_MODE_OFF,
            playerConnection.player.shuffleModeEnabled,
          ) != C.INDEX_UNSET

      Material3MenuGroup(
        items =
          buildList {
            if (artists.isNotEmpty()) {
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.view_artist)) },
                  description = {
                    Text(
                      text = mediaMetadata.artists.joinToString { it.name },
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  },
                  icon = {
                    Icon(
                      painter = painterResource(R.drawable.artist),
                      contentDescription = null,
                      modifier = Modifier.size(24.dp),
                    )
                  },
                  onClick = {
                    if (mediaMetadata.artists.size == 1) {
                      navController.navigate("artist/${mediaMetadata.artists[0].id}")
                      playerBottomSheetState.collapseSoft()
                      onDismiss()
                    } else {
                      showSelectArtistDialog = true
                    }
                  },
                )
              )
            }
            mediaMetadata.album?.let { album ->
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.view_album)) },
                  description = {
                    Text(text = album.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  },
                  icon = {
                    Icon(
                      painter = painterResource(R.drawable.album),
                      contentDescription = null,
                      modifier = Modifier.size(24.dp),
                    )
                  },
                  onClick = {
                    navController.navigate("album/${album.id}")
                    playerBottomSheetState.collapseSoft()
                    onDismiss()
                  },
                )
              )
            }
            add(
              Material3MenuItemData(
                title = {
                  Text(text = "Song DNA", color = dnaAnimatedColor, fontWeight = FontWeight.Bold)
                },
                icon = {
                  Icon(
                    painter = painterResource(R.drawable.ic_sonance_brain),
                    contentDescription = null,
                    tint = dnaAnimatedColor,
                    modifier = Modifier.size(24.dp),
                  )
                },
                onClick = { showSongDnaDialog = true },
              )
            )
            add(Material3MenuItemData(customComposable = { CastButton(asMenuItem = true) }))
            add(
              Material3MenuItemData(
                title = { Text(text = "Ambient Mode") },
                icon = {
                  Icon(
                    painter = painterResource(R.drawable.fullscreen),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                  )
                },
                onClick = {
                  navController.navigate("ambient_mode")
                  playerBottomSheetState.collapseSoft()
                  onDismiss()
                },
              )
            )
            add(
              Material3MenuItemData(
                title = { Text(text = if (showLyricsOnPlayer) "Hide Lyrics" else "Show Lyrics") },
                icon = {
                  Icon(
                    painter = painterResource(R.drawable.lyrics),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                  )
                },
                onClick = {
                  onShowLyricsOnPlayerChange(!showLyricsOnPlayer)
                  onDismiss()
                },
              )
            )
            if (
              !isListenTogetherGuest && !effectiveQueueLocked && !inSelectMode && hasUpcomingSongs
            ) {
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.clear_queue)) },
                  icon = {
                    Icon(
                      painter = painterResource(R.drawable.clear_all),
                      contentDescription = null,
                      modifier = Modifier.size(24.dp),
                    )
                  },
                  onClick = {
                    if (onClearQueue != null) {
                      onClearQueue()
                      onDismiss()
                    } else {
                      showClearQueueDialog = true
                    }
                  },
                )
              )
            }
          }
      )
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }

    item {
      Material3MenuGroup(
        items =
          listOf(
            downloadSongMenuItem(
              context = context,
              downloadState = download?.state,
              songId = mediaMetadata.id,
              songTitle = mediaMetadata.title,
              showDescription = false,
              iconSize = 24.dp,
              onBeforeStartDownload = { database.transaction { insert(mediaMetadata) } },
            )
          )
      )
    }

    if (exportState.enabled) {
      item { Spacer(modifier = Modifier.height(12.dp)) }
      item {
        Material3MenuGroup(
          items =
            listOf(
              audioExportMenuItem(
                exportState = exportState,
                showProgressLabel = true,
                progressSeparator = " ",
                onReExportClick = { showReExportDialog = true },
                onExportClick = {
                  startAudioExport(
                    context = context,
                    directoryUri = exportState.directoryUri,
                    tracks = listOf(exportTrackSpec),
                    dismissOnMissingDir = true,
                    dismissOnStart = true,
                    onDismiss = onDismiss,
                  )
                },
              )
            )
        )
      }
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }

    item {
      Material3MenuGroup(
        items =
          listOf(
            setAsRingtoneMenuItem(
              context = context,
              ringtoneViewModel = ringtoneViewModel,
              songId = mediaMetadata.id,
              title = mediaMetadata.title,
              artist = mediaMetadata.artists.joinToString { it.name },
              duration = mediaMetadata.duration,
              onDismiss = onDismiss,
            )
          )
      )
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }

    item {
      Material3MenuGroup(
        items =
          buildList {
            add(
              Material3MenuItemData(
                title = { Text(text = stringResource(R.string.listen_together)) },
                icon = {
                  Box {
                    Icon(
                      painter = painterResource(R.drawable.group),
                      contentDescription = null,
                      modifier = Modifier.size(24.dp),
                    )
                    if (pendingSuggestions.isNotEmpty()) {
                      Surface(
                        shape = SonanceStageTokens.shapes.tag,
                        color = SonanceStageTokens.colors.accent,
                        modifier = Modifier.offset(x = 8.dp, y = (-6).dp).align(Alignment.TopEnd),
                      ) {
                        Text(
                          text = pendingSuggestions.size.toString(),
                          color = SonanceStageTokens.colors.onAccent,
                          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                          style = SonanceStageTokens.type.microTag.copy(fontFeatureSettings = "tnum"),
                        )
                      }
                    }
                  }
                },
                onClick = { showListenTogetherDialog = true },
              )
            )
            if (isListenTogetherGuest) {
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.resync)) },
                  icon = {
                    Icon(
                      painter = painterResource(R.drawable.replay),
                      contentDescription = null,
                      modifier = Modifier.size(24.dp),
                    )
                  },
                  onClick = {
                    listenTogetherManager?.requestSync()
                    onDismiss()
                  },
                )
              )
            }
          }
      )
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }

    item {
      Material3MenuGroup(
        items =
          buildList {
            add(
              detailsMenuItem(iconSize = 24.dp) {
                onShowDetailsDialog()
                onDismiss()
              }
            )
            if (isQueueTrigger != true) {
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.equalizer)) },
                  description = { Text(text = stringResource(R.string.equalizer_desc)) },
                  icon = {
                    Icon(
                      painter = painterResource(R.drawable.equalizer),
                      contentDescription = null,
                      modifier = Modifier.size(24.dp),
                    )
                  },
                  onClick = {
                    navController.navigate("equalizer")
                    onDismiss()
                  },
                )
              )
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.advanced)) },
                  description = { Text(text = stringResource(R.string.advanced_desc)) },
                  icon = {
                    Icon(
                      painter = painterResource(R.drawable.tune),
                      contentDescription = null,
                      modifier = Modifier.size(24.dp),
                    )
                  },
                  onClick = {
                    if (!varispeedMode) showPitchTempoDialog = true else showSpeedDialog = true
                  },
                )
              )
            }
          }
      )
    }
  }
}
