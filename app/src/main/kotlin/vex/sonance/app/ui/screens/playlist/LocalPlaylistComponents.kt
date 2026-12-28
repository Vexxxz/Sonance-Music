package vex.sonance.app.ui.screens.playlist

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastSumBy
import androidx.media3.exoplayer.offline.Download
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.yalantis.ucrop.UCrop
import io.ktor.client.plugins.ClientRequestException
import java.io.File
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sh.calvin.reorderable.ReorderableCollectionItemScope
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalDownloadUtil
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.DarkModeKey
import vex.sonance.app.constants.ListThumbnailSize
import vex.sonance.app.constants.PlaylistSongSortType
import vex.sonance.app.constants.SwipeToRemoveSongKey
import vex.sonance.app.constants.ThumbnailCornerRadius
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.Playlist
import vex.sonance.app.db.entities.PlaylistSong
import vex.sonance.app.db.entities.PlaylistSongMap
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.DownloadUtil
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.playback.queues.ListQueue
import vex.sonance.app.ui.component.ActionPromptDialog
import vex.sonance.app.ui.component.DefaultDialog
import vex.sonance.app.ui.component.ListItem
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.MenuState
import vex.sonance.app.ui.component.OverlayEditButton
import vex.sonance.app.ui.component.PlaylistThumbnail
import vex.sonance.app.ui.component.SongListItem
import vex.sonance.app.ui.component.TextFieldDialog
import vex.sonance.app.ui.component.rememberPlaylistDisplayThumbnails
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.menu.CustomThumbnailMenu
import vex.sonance.app.ui.menu.LocalPlaylistMenu
import vex.sonance.app.ui.menu.SongMenu
import vex.sonance.app.ui.screens.settings.DarkMode
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.buildPlaylistCoverCropIntent
import vex.sonance.app.utils.createPlaylistTempCropTarget
import vex.sonance.app.utils.deleteLocalPlaylistCoverFile
import vex.sonance.app.utils.isLocalCustomPlaylistCover
import vex.sonance.app.utils.joinByBullet
import vex.sonance.app.utils.launchSafely
import vex.sonance.app.utils.listItemShape
import vex.sonance.app.utils.makeTimeString
import vex.sonance.app.utils.persistPlaylistCoverImage
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.utils.reportException
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.utils.completed

/** Header displaying cover art, metadata, and playback/management actions for a local playlist. */
@Composable
fun LocalPlaylistHeader(
  playlist: Playlist,
  songs: List<PlaylistSong>,
  onShowEditDialog: () -> Unit,
  onShowAddSongDialog: () -> Unit,
  onShowRemoveDownloadDialog: () -> Unit,
  onshowDeletePlaylistDialog: () -> Unit,
  onStartSearch: () -> Unit,
  onExport: () -> Unit,
  snackbarHostState: SnackbarHostState,
  modifier: Modifier,
) {
  val playerConnection = LocalPlayerConnection.current ?: return
  val context = LocalContext.current
  val database = LocalDatabase.current
  val menuState = LocalMenuState.current
  val downloadUtil = LocalDownloadUtil.current
  val scope = rememberCoroutineScope()
  val colors = SonanceStageTokens.colors

  var showAiModifyDialog by rememberSaveableIfNeeded()
  val playlistLength = remember(songs) { songs.fastSumBy { it.song.song.duration } }
  var downloadState by remember { mutableIntStateOf(Download.STATE_STOPPED) }
  val editable = playlist.playlist.isEditable

  val overrideThumbnail = remember(playlist.id) { mutableStateOf<String?>(null) }
  var isCustomThumbnail by
    remember(playlist.id, playlist.playlist.thumbnailUrl) {
      mutableStateOf(isLocalCustomPlaylistCover(playlist.playlist.thumbnailUrl))
    }

  val cropResult = remember { mutableStateOf<Uri?>(null) }
  var pendingTempCropFile by remember { mutableStateOf<File?>(null) }
  var pendingCropDestUri by remember { mutableStateOf<Uri?>(null) }
  var showEditNoteDialog by remember { mutableStateOf(false) }

  val cropLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
      if (res.resultCode == Activity.RESULT_OK) {
        (res.data?.let { UCrop.getOutput(it) } ?: pendingCropDestUri)?.let { cropResult.value = it }
      } else {
        pendingTempCropFile?.delete()
        pendingTempCropFile = null
        pendingCropDestUri = null
      }
    }

  val (darkMode, _) = rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.AUTO)
  val stage = SonanceStageTokens.colors
  val darkTheme = darkMode == DarkMode.ON || (darkMode == DarkMode.AUTO && isSystemInDarkTheme())
  val editCoverTitle = stringResource(R.string.edit_playlist_cover)
  val playlistSyncedMsg = stringResource(R.string.playlist_synced)

  val pickLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      val sourceUri = uri ?: return@rememberLauncherForActivityResult
      pendingTempCropFile?.delete()
      val (tempFile, destUri) = createPlaylistTempCropTarget(context)
      pendingTempCropFile = tempFile
      pendingCropDestUri = destUri
      cropLauncher.launch(
        buildPlaylistCoverCropIntent(
          context = context,
          sourceUri = sourceUri,
          destUri = destUri,
          toolbarTitle = editCoverTitle,
          darkTheme = darkTheme,
          surfaceColor = stage.canvas.toArgb(),
          onSurfaceColor = stage.inkPrimary.toArgb(),
        )
      )
    }

  LaunchedEffect(cropResult.value) {
    val uri = cropResult.value ?: return@LaunchedEffect
    cropResult.value = null
    withContext(Dispatchers.IO) {
      val finalUrl =
        applyPlaylistCoverUpdate(
          context = context,
          uri = uri,
          playlist = playlist,
          pendingTempCropFile = pendingTempCropFile,
          database = database,
          snackbarHostState = snackbarHostState,
        )
      pendingTempCropFile = null
      overrideThumbnail.value = finalUrl
      isCustomThumbnail = true
    }
  }

  LaunchedEffect(songs) {
    if (songs.isEmpty()) {
      downloadState = Download.STATE_STOPPED
      return@LaunchedEffect
    }
    downloadUtil.downloads.collect { downloads ->
      downloadState = DownloadUtil.computeDownloadState(songs.map { it.song.id }, downloads)
    }
  }

  if (showEditNoteDialog) {
    ActionPromptDialog(
      title = stringResource(R.string.edit_playlist_cover),
      onDismiss = { showEditNoteDialog = false },
      onConfirm = {
        showEditNoteDialog = false
        pickLauncher.launchSafely(
          PickVisualMediaRequest(mediaType = ActivityResultContracts.PickVisualMedia.ImageOnly),
          context,
        )
      },
      onCancel = { showEditNoteDialog = false },
    ) {
      if (playlist.playlist.browseId != null) {
        Text(
          text = stringResource(R.string.edit_playlist_cover_note),
          style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(8.dp))
      }
      Text(
        text = stringResource(R.string.edit_playlist_cover_note_wait),
        style = SonanceStageTokens.type.caption,
        color = SonanceStageTokens.colors.inkSecondary,
      )
    }
  }

  val openCoverAction = {
    if (isCustomThumbnail) {
      menuState.show {
        CustomThumbnailMenu(
          onEdit = {
            pickLauncher.launchSafely(
              PickVisualMediaRequest(mediaType = ActivityResultContracts.PickVisualMedia.ImageOnly),
              context,
            )
          },
          onRemove = {
            val oldUrl = overrideThumbnail.value ?: playlist.playlist.thumbnailUrl
            removePlaylistCover(
              playlist = playlist,
              oldUrl = oldUrl,
              scope = scope,
              database = database,
              onUpdated = { overrideThumbnail.value = it },
            )
            isCustomThumbnail = false
          },
          onDismiss = menuState::dismiss,
        )
      }
    } else {
      showEditNoteDialog = true
    }
  }

  val displayThumbnails =
    overrideThumbnail.value?.let { listOf(it) }
      ?: rememberPlaylistDisplayThumbnails(playlist, songs)
  val songCount =
    (if (playlist.songCount == 0 && playlist.playlist.remoteSongCount != null) {
      playlist.playlist.remoteSongCount
    } else {
      playlist.songCount
    }) ?: songs.size

  val onToggleDownload = {
    syncPlaylistDownloads(
      context = context,
      downloads = downloadUtil.downloads.value,
      songs = songs.map { it.song.id to it.song.song.title },
      downloadState = downloadState,
      onShowRemoveDialog = onShowRemoveDownloadDialog,
    )
  }

  PlaylistSplitSleeveHeader(
    badgeText = "PLAYLIST",
    title = playlist.playlist.name,
    subtitle =
      buildString {
        append(pluralStringResource(R.plurals.n_song, songCount, songCount))
        if (playlistLength > 0) {
          append(" • ")
          append(makeTimeString(playlistLength * 1000L))
        }
      },
    modifier = modifier,
    coverModifier = if (editable) Modifier.clickable(onClick = openCoverAction) else Modifier,
    coverContent = {
      PlaylistThumbnail(
        thumbnails = displayThumbnails,
        size = 126.dp,
        placeHolder = {
          Icon(
            painter = painterResource(R.drawable.queue_music),
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = colors.inkMuted,
          )
        },
        shape = RoundedCornerShape(12.dp),
      )
      if (editable) {
        OverlayEditButton(
          visible = true,
          alignment = Alignment.BottomEnd,
          onClick = openCoverAction,
        )
      }
    },
    commandDeck = {
      PlaylistCommandDeck(
        onPlay = {
          if (songs.isNotEmpty()) {
            playerConnection.playQueue(
              ListQueue(title = playlist.playlist.name, items = songs.map { it.song.toMediaItem() })
            )
          }
        },
        onShuffle = {
          if (songs.isNotEmpty()) {
            playerConnection.playQueue(
              ListQueue(
                title = playlist.playlist.name,
                items = songs.shuffled().map { it.song.toMediaItem() },
              )
            )
          }
        },
        enabled = songs.isNotEmpty(),
        boldLabels = true,
        withTouchAccent = true,
      ) {
        if (editable) {
          PlaylistCapsuleButton(onClick = onShowAddSongDialog, withTouchAccent = true) {
            Icon(
              painter = painterResource(R.drawable.add),
              contentDescription = stringResource(R.string.add_to_playlist),
              modifier = Modifier.size(18.dp),
              tint = colors.inkPrimary,
            )
          }
        }

        PlaylistDownloadCapsule(
          downloadState = downloadState,
          onClick = onToggleDownload,
          showDownloadingSpinner = true,
          withTouchAccent = true,
          idleTint = colors.inkMuted,
        )

        PlaylistCapsuleButton(onClick = onStartSearch, withTouchAccent = true) {
          Icon(
            painter = painterResource(R.drawable.search),
            contentDescription = stringResource(R.string.search),
            modifier = Modifier.size(18.dp),
            tint = colors.inkMuted,
          )
        }

        PlaylistCapsuleButton(
          withTouchAccent = true,
          onClick = {
            menuState.show {
              LocalPlaylistMenu(
                playlist = playlist,
                songs = songs,
                context = context,
                downloadState = downloadState,
                onEdit = onShowEditDialog,
                onSync = {
                  syncLocalPlaylistFromYouTube(
                    playlist = playlist,
                    database = database,
                    scope = scope,
                    snackbarHostState = snackbarHostState,
                    syncedMessage = playlistSyncedMsg,
                  )
                },
                onDelete = onshowDeletePlaylistDialog,
                onModifyWithAi = { showAiModifyDialog = true },
                onDownload = onToggleDownload,
                onExport = onExport,
                onQueue = {
                  playerConnection.addToQueue(items = songs.map { it.song.toMediaItem() })
                },
                onDismiss = { menuState.dismiss() },
              )
            }
          },
        ) {
          Icon(
            painter = painterResource(R.drawable.more_vert),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = colors.inkMuted,
          )
        }
      }
    },
  )

  if (showAiModifyDialog) {
    AiModifyPlaylistDialog(
      playlistId = playlist.id,
      currentSongs = songs,
      onDismiss = { showAiModifyDialog = false },
    )
  }
}

@Composable
private fun rememberSaveableIfNeeded() =
  androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }

/** Reads all bytes from a content [uri], returning null if access is denied. */
fun uriToByteArray(context: Context, uri: Uri): ByteArray? =
  try {
    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
  } catch (_: SecurityException) {
    null
  }

private suspend fun applyPlaylistCoverUpdate(
  context: Context,
  uri: Uri,
  playlist: Playlist,
  pendingTempCropFile: File?,
  database: MusicDatabase,
  snackbarHostState: SnackbarHostState,
): String {
  val previousUrl = playlist.playlist.thumbnailUrl
  val persistedUrl = persistPlaylistCoverImage(context, uri)
  pendingTempCropFile?.delete()
  val localUrl = persistedUrl ?: uri.toString()
  val browseId = playlist.playlist.browseId

  if (browseId == null) {
    deleteLocalPlaylistCoverFile(previousUrl)
    database.query { update(playlist.playlist.copy(thumbnailUrl = localUrl)) }
    return localUrl
  }

  val bytes = uriToByteArray(context, uri)
  if (bytes == null) {
    deleteLocalPlaylistCoverFile(previousUrl)
    database.query { update(playlist.playlist.copy(thumbnailUrl = localUrl)) }
    return localUrl
  }

  val uploaded = YouTube.uploadCustomThumbnailLink(browseId, bytes)
  return uploaded.fold(
    onSuccess = { remoteUrl ->
      val resolvedUrl = remoteUrl ?: localUrl
      deleteLocalPlaylistCoverFile(localUrl)
      deleteLocalPlaylistCoverFile(previousUrl)
      database.query { update(playlist.playlist.copy(thumbnailUrl = resolvedUrl)) }
      resolvedUrl
    },
    onFailure = { throwable ->
      if (throwable is ClientRequestException) {
        snackbarHostState.showSnackbar(
          "Applied locally (${throwable.response.status.value} ${throwable.response.status.description})"
        )
      }
      reportException(throwable)
      deleteLocalPlaylistCoverFile(previousUrl)
      database.query { update(playlist.playlist.copy(thumbnailUrl = localUrl)) }
      localUrl
    },
  )
}

private fun removePlaylistCover(
  playlist: Playlist,
  oldUrl: String?,
  scope: CoroutineScope,
  database: MusicDatabase,
  onUpdated: (String?) -> Unit,
) {
  val browseId = playlist.playlist.browseId
  if (browseId == null) {
    deleteLocalPlaylistCoverFile(oldUrl)
    onUpdated(null)
    database.query { update(playlist.playlist.copy(thumbnailUrl = null)) }
    return
  }

  scope.launch(Dispatchers.IO) {
    YouTube.removeThumbnailPlaylist(browseId)
      .onSuccess { newUrl ->
        deleteLocalPlaylistCoverFile(oldUrl)
        onUpdated(newUrl)
        database.query { update(playlist.playlist.copy(thumbnailUrl = newUrl)) }
      }
      .onFailure {
        deleteLocalPlaylistCoverFile(oldUrl)
        onUpdated(null)
        database.query { update(playlist.playlist.copy(thumbnailUrl = null)) }
      }
  }
}

private fun syncLocalPlaylistFromYouTube(
  playlist: Playlist,
  database: MusicDatabase,
  scope: CoroutineScope,
  snackbarHostState: SnackbarHostState,
  syncedMessage: String,
) {
  val browseId = playlist.playlist.browseId ?: return
  scope.launch(Dispatchers.IO) {
    val page = YouTube.playlist(browseId).completed().getOrNull() ?: return@launch
    database.transaction {
      clearPlaylist(playlist.id)
      page.songs
        .map(SongItem::toMediaMetadata)
        .onEach(::insert)
        .mapIndexed { position, song ->
          PlaylistSongMap(
            songId = song.id,
            playlistId = playlist.id,
            position = position,
            setVideoId = song.setVideoId,
          )
        }
        .forEach(::insert)
    }
  }
  scope.launch(Dispatchers.Main) { snackbarHostState.showSnackbar(syncedMessage) }
}

@Composable
internal fun LocalPlaylistDialogs(
  playlist: Playlist?,
  songs: List<PlaylistSong>,
  editable: Boolean,
  showEditDialog: Boolean,
  showRemoveDownloadDialog: Boolean,
  showDeletePlaylistDialog: Boolean,
  onDismissEdit: () -> Unit,
  onDismissRemoveDownload: () -> Unit,
  onDismissDeletePlaylist: () -> Unit,
  onRenameRemote: (browseId: String, newName: String) -> Unit,
  onDeleteRemote: (browseId: String) -> Unit,
  onDeleted: () -> Unit,
) {
  val context = LocalContext.current
  val database = LocalDatabase.current

  if (showEditDialog) {
    playlist?.playlist?.let { entity ->
      TextFieldDialog(
        icon = { Icon(painter = painterResource(R.drawable.edit), contentDescription = null) },
        title = { Text(text = stringResource(R.string.edit_playlist)) },
        onDismiss = onDismissEdit,
        initialTextFieldValue = TextFieldValue(entity.name, TextRange(entity.name.length)),
        onDone = { newName ->
          database.query {
            update(entity.copy(name = newName, lastUpdateTime = LocalDateTime.now()))
          }
          entity.browseId?.let { onRenameRemote(it, newName) }
        },
      )
    }
  }

  if (showRemoveDownloadDialog) {
    RemoveDownloadPlaylistDialog(
      playlistName = playlist?.playlist!!.name,
      onDismiss = onDismissRemoveDownload,
      onConfirm = {
        onDismissRemoveDownload()
        if (!editable) {
          database.transaction { playlist?.id?.let { clearPlaylist(it) } }
        }
        removePlaylistDownloads(context, songs.map { it.song.id })
      },
    )
  }

  if (showDeletePlaylistDialog) {
    DefaultDialog(
      onDismiss = onDismissDeletePlaylist,
      content = {
        Text(
          text = stringResource(R.string.delete_playlist_confirm, playlist?.playlist!!.name),
          style = MaterialTheme.typography.bodyLarge,
          modifier = Modifier.padding(horizontal = 18.dp),
        )
      },
      buttons = {
        StageActionButton(
          label = stringResource(android.R.string.cancel),
          onClick = onDismissDeletePlaylist,
          tone = StageButtonTone.Ghost,
        )
        StageActionButton(
          label = stringResource(android.R.string.ok),
          onClick = {
            onDismissDeletePlaylist()
            deleteLocalPlaylistCoverFile(playlist?.playlist?.thumbnailUrl)
            database.query { playlist?.let { delete(it.playlist) } }
            playlist?.playlist?.browseId?.let(onDeleteRemote)
            onDeleted()
          },
          tone = StageButtonTone.Danger,
        )
      },
    )
  }
}

@Composable
internal fun ReorderableCollectionItemScope.LocalPlaylistSongRow(
  song: PlaylistSong,
  index: Int,
  totalCount: Int,
  playlist: Playlist?,
  allSongs: List<PlaylistSong>,
  mediaMetadataId: String?,
  isPlaying: Boolean,
  isRankedChart: Boolean,
  inSelectMode: Boolean,
  isSearching: Boolean,
  locked: Boolean,
  editable: Boolean,
  sortType: PlaylistSongSortType,
  isSelected: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  onEnterSelectMode: () -> Unit,
  playerConnection: PlayerConnection,
  database: MusicDatabase,
  menuState: MenuState,
  navController: NavController,
  haptic: HapticFeedback,
  coroutineScope: CoroutineScope,
  modifier: Modifier = Modifier,
) {
  val currentItem by rememberUpdatedState(song)
  val swipeRemoveEnabled by rememberPreference(SwipeToRemoveSongKey, defaultValue = false)
  val dismissBoxState =
    rememberSwipeToDismissBoxState(positionalThreshold = { totalDistance -> totalDistance })
  var processedDismiss by remember { mutableStateOf(false) }

  LaunchedEffect(dismissBoxState.currentValue) {
    val dv = dismissBoxState.currentValue
    if (
      swipeRemoveEnabled &&
        !processedDismiss &&
        (dv == SwipeToDismissBoxValue.StartToEnd || dv == SwipeToDismissBoxValue.EndToStart)
    ) {
      processedDismiss = true
      database.transaction {
        coroutineScope.launch {
          playlist?.playlist?.browseId?.let { browseId ->
            getSetVideoId(currentItem.map.songId)?.setVideoId?.let { setVideoIdValue ->
              YouTube.removeFromPlaylist(browseId, currentItem.map.songId, setVideoIdValue)
            }
          }
        }
        move(currentItem.map.playlistId, currentItem.map.position, Int.MAX_VALUE)
        delete(currentItem.map.copy(position = Int.MAX_VALUE))
      }
    } else if (dv == SwipeToDismissBoxValue.Settled) {
      processedDismiss = false
    }
  }

  val rowContent: @Composable () -> Unit = {
    SongListItem(
      song = song.song,
      rank = if (isRankedChart) song.map.position + 1 else null,
      isActive = song.song.id == mediaMetadataId,
      isPlaying = isPlaying,
      showInLibraryIcon = true,
      shape = listItemShape(index = index, count = totalCount),
      trailingContent = {
        if (inSelectMode) {
          Checkbox(checked = isSelected, onCheckedChange = onCheckedChange)
        } else {
          IconButton(
            onClick = {
              menuState.show {
                SongMenu(
                  originalSong = song.song,
                  playlistSong = song,
                  playlistBrowseId = playlist?.playlist?.browseId,
                  navController = navController,
                  onDismiss = menuState::dismiss,
                )
              }
            }
          ) {
            Icon(painter = painterResource(R.drawable.more_vert), contentDescription = null)
          }

          if (sortType == PlaylistSongSortType.CUSTOM && !locked && !isSearching && editable) {
            Icon(
              painter = painterResource(R.drawable.drag_handle),
              contentDescription = null,
              modifier = Modifier.draggableHandle().padding(12.dp),
            )
          }
        }
      },
      modifier =
        Modifier.fillMaxWidth()
          .combinedClickable(
            onClick = {
              when {
                inSelectMode -> onCheckedChange(!isSelected)
                song.song.id == mediaMetadataId -> playerConnection.togglePlayPause()
                else -> {
                  playerConnection.playQueue(
                    ListQueue(
                      title = playlist!!.playlist.name,
                      items = allSongs.map { it.song.toMediaItem() },
                      startIndex = allSongs.indexOfFirst { it.map.id == song.map.id },
                    )
                  )
                }
              }
            },
            onLongClick = {
              if (!inSelectMode) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onEnterSelectMode()
                onCheckedChange(true)
              }
            },
          ),
    )
  }

  if (locked || inSelectMode || !swipeRemoveEnabled) {
    Box(modifier = modifier) { rowContent() }
  } else {
    SwipeToDismissBox(state = dismissBoxState, backgroundContent = {}, modifier = modifier) {
      rowContent()
    }
  }
}

@Composable
internal fun AddSongToLocalPlaylistDialog(
  isVisible: Boolean,
  playlistTitle: String,
  onDismiss: () -> Unit,
  onSearch: suspend (String) -> List<SongItem>,
  onAddSong: suspend (SongItem) -> Result<Unit>,
) {
  if (!isVisible) return

  var addingSongId by remember { mutableStateOf<String?>(null) }
  val coroutineScope = rememberCoroutineScope()
  val context = LocalContext.current

  SongSearchAddDialog(
    playlistTitle = playlistTitle,
    placeholderText = "Cari judul lagu atau artis...",
    emptyQueryHint = "Ketik judul lagu atau artis untuk ditambahkan ke playlist.",
    onDismiss = onDismiss,
    onSearch = onSearch,
  ) { songs, onRemoveResult ->
    itemsIndexed(songs) { index, song ->
      val isAdding = addingSongId == song.id
      val artistsText = song.artists.joinToString(", ") { it.name }
      val durationText = song.duration?.let { if (it > 0) makeTimeString(it * 1000L) else null }
      val addSongAction = {
        if (!isAdding) {
          addingSongId = song.id
          coroutineScope.launch {
            val result = onAddSong(song)
            addingSongId = null
            if (result.isSuccess) {
              onRemoveResult(song)
              Toast.makeText(context, "Ditambahkan: ${song.title}", Toast.LENGTH_SHORT).show()
            } else {
              Toast.makeText(context, "Gagal menambahkan lagu", Toast.LENGTH_SHORT).show()
            }
          }
        }
      }

      ListItem(
        title = song.title,
        subtitle = joinByBullet(artistsText, durationText),
        thumbnailContent = {
          AsyncImage(
            model = song.thumbnail,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
              Modifier.size(ListThumbnailSize)
                .clip(RoundedCornerShape(ThumbnailCornerRadius))
                .background(SonanceStageTokens.colors.tray),
          )
        },
        trailingContent = {
          if (isAdding) {
            CircularProgressIndicator(
              modifier = Modifier.size(24.dp),
              strokeWidth = 2.dp,
              color = SonanceStageTokens.colors.accent,
            )
          } else {
            IconButton(onClick = addSongAction) {
              Icon(
                painter = painterResource(R.drawable.add),
                contentDescription = stringResource(R.string.add_to_playlist),
                tint = SonanceStageTokens.colors.accent,
              )
            }
          }
        },
        shape = listItemShape(index = index, count = songs.size),
        modifier = Modifier.fillMaxWidth().clickable(onClick = addSongAction),
      )
    }
  }
}
