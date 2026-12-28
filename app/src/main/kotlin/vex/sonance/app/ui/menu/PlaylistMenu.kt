package vex.sonance.app.ui.menu

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalDownloadUtil
import vex.sonance.app.LocalListenTogetherManager
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.InnerTubeCookieKey
import vex.sonance.app.db.entities.Playlist
import vex.sonance.app.db.entities.PlaylistSong
import vex.sonance.app.db.entities.Song
import vex.sonance.app.db.entities.SpeedDialItem
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.playback.queues.ListQueue
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.app.ui.component.DefaultDialog
import vex.sonance.app.ui.component.Material3MenuGroup
import vex.sonance.app.ui.component.Material3MenuItemData
import vex.sonance.app.ui.component.NewAction
import vex.sonance.app.ui.component.NewActionGrid
import vex.sonance.app.ui.component.PlaylistListItem
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.component.TextFieldDialog
import vex.sonance.app.utils.rememberPreference
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.utils.hasSupportedYouTubeAuthCookie

/**
 * Context menu sheet for a library or auto-generated [Playlist], supporting playback, radio,
 * editing, Speed Dial pinning, batch downloading, MP3 export, YouTube sync, and deletion.
 */
@Composable
fun PlaylistMenu(
  playlist: Playlist,
  coroutineScope: CoroutineScope,
  onDismiss: () -> Unit,
  autoPlaylist: Boolean? = false,
  downloadPlaylist: Boolean? = false,
  songList: List<Song>? = emptyList(),
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val downloadUtil = LocalDownloadUtil.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val isGuest = LocalListenTogetherManager.current?.isGuestPlaybackRestricted == true
  val dbPlaylist by database.playlist(playlist.id).collectAsState(initial = playlist)
  var songs by remember { mutableStateOf(emptyList<Song>()) }

  val (innerTubeCookie) = rememberPreference(InnerTubeCookieKey, "")
  val isSignedIn = remember(innerTubeCookie) { hasSupportedYouTubeAuthCookie(innerTubeCookie) }
  var isSyncing by remember { mutableStateOf(false) }
  var syncedCount by remember { mutableIntStateOf(0) }
  var isSyncComplete by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    if (autoPlaylist == false) {
      database.playlistSongs(playlist.id).collect { songs = it.map(PlaylistSong::song) }
    } else if (songList != null) {
      songs = songList
    }
  }

  val songIds = remember(songs) { songs.map { it.id } }
  val downloadState by rememberBatchDownloadState(songIds, downloadUtil)
  val editable: Boolean = playlist.playlist.isEditable == true
  val exportState = rememberAudioExportState(songIds)
  val exportTracks =
    remember(songs) {
      songs.map { song ->
        ExportTrackSpec(
          songId = song.id,
          title = song.song.title,
          artist = song.artists.joinToString { it.name },
          album = song.album?.title.orEmpty(),
          artworkUrl = song.song.thumbnailUrl.orEmpty(),
          durationSeconds = song.song.duration,
        )
      }
    }

  var showReExportDialog by remember { mutableStateOf(false) }
  ReExportConfirmDialog(
    visible = showReExportDialog,
    onConfirm = {
      showReExportDialog = false
      startAudioExport(
        context = context,
        directoryUri = exportState.directoryUri,
        tracks = exportTracks,
      )
    },
    onDismiss = { showReExportDialog = false },
  )

  val isPinned by database.speedDialDao.isPinned(playlist.id).collectAsState(initial = false)
  var showEditDialog by remember { mutableStateOf(false) }
  if (showEditDialog) {
    TextFieldDialog(
      icon = { Icon(painter = painterResource(R.drawable.edit), contentDescription = null) },
      title = { Text(text = stringResource(R.string.edit_playlist)) },
      onDismiss = { showEditDialog = false },
      initialTextFieldValue =
        TextFieldValue(playlist.playlist.name, TextRange(playlist.playlist.name.length)),
      onDone = { name ->
        onDismiss()
        database.query {
          update(playlist.playlist.copy(name = name, lastUpdateTime = LocalDateTime.now()))
        }
        coroutineScope.launch(Dispatchers.IO) {
          playlist.playlist.browseId?.let { YouTube.renamePlaylist(it, name) }
        }
      },
    )
  }

  var showRemoveDownloadDialog by remember { mutableStateOf(false) }
  RemoveDownloadsConfirmDialog(
    visible = showRemoveDownloadDialog,
    targetName = playlist.playlist.name,
    onConfirm = {
      showRemoveDownloadDialog = false
      removeDownloadRequests(context, songIds)
    },
    onDismiss = { showRemoveDownloadDialog = false },
  )

  var showDeletePlaylistDialog by remember { mutableStateOf(false) }
  if (showDeletePlaylistDialog) {
    DefaultDialog(
      onDismiss = { showDeletePlaylistDialog = false },
      content = {
        Text(
          text = stringResource(R.string.delete_playlist_confirm, playlist.playlist.name),
          style = MaterialTheme.typography.bodyLarge,
          modifier = Modifier.padding(horizontal = 18.dp),
        )
      },
      buttons = {
        TextButton(onClick = { showDeletePlaylistDialog = false }) {
          Text(text = stringResource(android.R.string.cancel))
        }
        TextButton(
          onClick = {
            showDeletePlaylistDialog = false
            onDismiss()
            database.transaction {
              if (playlist.playlist.bookmarkedAt != null) update(playlist.playlist.toggleLike())
              delete(playlist.playlist)
            }
            coroutineScope.launch(Dispatchers.IO) {
              playlist.playlist.browseId?.let { YouTube.deletePlaylist(it) }
            }
          }
        ) {
          Text(text = stringResource(android.R.string.ok))
        }
      },
    )
  }

  PlaylistListItem(
    playlist = playlist,
    shape = MaterialTheme.shapes.large,
    color = Color.Transparent,
    trailingContent = {
      if (playlist.playlist.isEditable != true) {
        IconButton(
          onClick = { database.query { dbPlaylist?.playlist?.toggleLike()?.let { update(it) } } }
        ) {
          val liked = dbPlaylist?.playlist?.bookmarkedAt != null
          Icon(
            painter =
              painterResource(if (liked) R.drawable.favorite else R.drawable.favorite_border),
            tint = if (liked) SonanceStageTokens.colors.error else SonanceStageTokens.colors.inkSecondary,
            contentDescription = null,
          )
        }
      }
    },
  )

  HorizontalDivider()
  Spacer(modifier = Modifier.height(12.dp))

  LazyColumn(
    contentPadding =
      PaddingValues(
        bottom = 8.dp + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()
      )
  ) {
    item {
      NewActionGrid(
        actions =
          listOfNotNull(
            if (!isGuest) {
              NewAction(
                icon = { MenuActionGridIcon(R.drawable.shuffle) },
                text = stringResource(R.string.shuffle),
                onClick = {
                  onDismiss()
                  if (songs.isNotEmpty()) {
                    playerConnection.playQueue(
                      ListQueue(
                        title = playlist.playlist.name,
                        items = songs.shuffled().map(Song::toMediaItem),
                      )
                    )
                  }
                },
              )
            } else null,
            shareTextAction(
              context = context,
              shareText =
                "https://music.youtube.com/playlist?list=${dbPlaylist?.playlist?.browseId}",
              onDismiss = onDismiss,
            ),
          ),
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp),
        columns = if (isGuest) 1 else 3,
      )
    }

    item {
      Material3MenuGroup(
        items =
          buildList {
            if (!isGuest) {
              playlist.playlist.browseId?.let { browseId ->
                add(
                  Material3MenuItemData(
                    title = { Text(text = stringResource(R.string.start_radio)) },
                    description = { Text(text = stringResource(R.string.start_radio_desc)) },
                    icon = {
                      Icon(painter = painterResource(R.drawable.radio), contentDescription = null)
                    },
                    onClick = {
                      coroutineScope.launch(Dispatchers.IO) {
                        YouTube.playlist(browseId).getOrNull()?.playlist?.radioEndpoint?.let {
                          endpoint ->
                          withContext(Dispatchers.Main) {
                            playerConnection.playQueue(YouTubeQueue(endpoint))
                          }
                        }
                      }
                      onDismiss()
                    },
                  )
                )
              }
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.play_next)) },
                  description = { Text(text = stringResource(R.string.play_next_desc)) },
                  icon = {
                    Icon(
                      painter = painterResource(R.drawable.playlist_play),
                      contentDescription = null,
                    )
                  },
                  onClick = {
                    coroutineScope.launch {
                      playerConnection.playNext(songs.map { it.toMediaItem() })
                    }
                    onDismiss()
                  },
                )
              )
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.add_to_queue)) },
                  description = { Text(text = stringResource(R.string.add_to_queue_desc)) },
                  icon = {
                    Icon(
                      painter = painterResource(R.drawable.queue_music),
                      contentDescription = null,
                    )
                  },
                  onClick = {
                    onDismiss()
                    playerConnection.addToQueue(songs.map { it.toMediaItem() })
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
            if (editable && autoPlaylist != true && !isGuest) {
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.edit)) },
                  description = { Text(text = stringResource(R.string.edit_desc)) },
                  icon = {
                    Icon(painter = painterResource(R.drawable.edit), contentDescription = null)
                  },
                  onClick = { showEditDialog = true },
                )
              )
            }
            add(
              Material3MenuItemData(
                title = {
                  Text(
                    text =
                      if (playlist.playlist.isPinned) stringResource(R.string.unpin_playlist)
                      else stringResource(R.string.pin_playlist)
                  )
                },
                icon = {
                  Icon(painter = painterResource(R.drawable.ic_push_pin), contentDescription = null)
                },
                onClick = {
                  database.query {
                    update(playlist.playlist.copy(isPinned = !playlist.playlist.isPinned))
                  }
                  onDismiss()
                },
              )
            )
            add(
              speedDialPinMenuItem(
                database = database,
                coroutineScope = coroutineScope,
                isPinned = isPinned,
                itemId = playlist.id,
                buildSpeedDialItem = {
                  SpeedDialItem(
                    id = playlist.id,
                    title = playlist.playlist.name,
                    subtitle = null,
                    thumbnailUrl = playlist.thumbnails.firstOrNull(),
                    type = "PLAYLIST",
                  )
                },
                onDismiss = onDismiss,
              )
            )
            if (downloadPlaylist != true) {
              add(
                batchDownloadMenuItem(
                  downloadState = downloadState,
                  onRemoveClick = { showRemoveDownloadDialog = true },
                  onStartDownload = {
                    enqueueDownloadRequests(context, songs.map { it.id to it.song.title })
                  },
                )
              )
            }
            if (exportState.enabled) {
              add(
                audioExportMenuItem(
                  exportState = exportState,
                  onReExportClick = { showReExportDialog = true },
                  onExportClick = {
                    startAudioExport(
                      context = context,
                      directoryUri = exportState.directoryUri,
                      tracks = exportTracks,
                    )
                  },
                )
              )
            }
            if (autoPlaylist != true && !isGuest) {
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.delete)) },
                  description = { Text(text = stringResource(R.string.delete_desc)) },
                  icon = {
                    Icon(painter = painterResource(R.drawable.delete), contentDescription = null)
                  },
                  onClick = { showDeletePlaylistDialog = true },
                )
              )
            }
            val currentBrowseId = dbPlaylist?.playlist?.browseId ?: playlist.playlist.browseId
            if (currentBrowseId == null && isSignedIn && !isGuest) {
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.sync_playlist)) },
                  description = { Text(text = stringResource(R.string.sync_playlist_desc)) },
                  icon = {
                    Icon(painter = painterResource(R.drawable.sync), contentDescription = null)
                  },
                  onClick = {
                    isSyncing = true
                    syncedCount = 0
                    isSyncComplete = false
                    coroutineScope.launch(Dispatchers.IO) {
                      syncLocalPlaylistToYouTube(
                        context = context,
                        database = database,
                        playlist = playlist,
                        songs = songs,
                        onProgress = { syncedCount = it },
                        onComplete = { isSyncComplete = true },
                        onError = { msg ->
                          Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                          isSyncing = false
                        },
                      )
                    }
                  },
                )
              )
            }
            playlist.playlist.shareLink?.let { shareLink ->
              add(shareUrlMenuItem(context = context, shareUrl = shareLink, onDismiss = onDismiss))
            }
          }
      )
    }
  }

  if (isSyncing) {
    PlaylistSyncProgressDialog(
      isSyncComplete = isSyncComplete,
      syncedCount = syncedCount,
      totalCount = songs.size,
      onDismiss = {
        if (isSyncComplete) {
          isSyncing = false
          isSyncComplete = false
          onDismiss()
        }
      },
    )
  }
}

private suspend fun syncLocalPlaylistToYouTube(
  context: android.content.Context,
  database: vex.sonance.app.db.MusicDatabase,
  playlist: Playlist,
  songs: List<Song>,
  onProgress: (Int) -> Unit,
  onComplete: () -> Unit,
  onError: (String) -> Unit,
) {
  try {
    var browseId: String? = null
    var attempt = 0
    while (attempt < 3) {
      try {
        browseId = YouTube.createPlaylist(playlist.playlist.name)
        if (browseId != null) break
      } catch (e: Exception) {
        attempt++
        if (attempt >= 3) throw e
        delay(1000)
      }
    }
    if (browseId != null) {
      database.query { update(playlist.playlist.copy(browseId = browseId)) }
      var successCount = 0
      songs.forEachIndexed { index, song ->
        val result = YouTube.addToPlaylist(browseId, song.id)
        if (result.isSuccess) successCount++ else result.exceptionOrNull()?.printStackTrace()
        withContext(Dispatchers.Main) { onProgress(index + 1) }
        delay(200)
      }
      withContext(Dispatchers.Main) {
        val toastText =
          if (successCount == songs.size) {
            context.getString(R.string.sync_completed_success, songs.size)
          } else {
            context.getString(R.string.sync_completed_partial, successCount, songs.size)
          }
        Toast.makeText(
            context,
            toastText,
            if (successCount == songs.size) Toast.LENGTH_SHORT else Toast.LENGTH_LONG,
          )
          .show()
        onComplete()
      }
    }
  } catch (e: Exception) {
    withContext(Dispatchers.Main) { onError(e.message ?: "Failed to sync") }
  }
}

@Composable
private fun PlaylistSyncProgressDialog(
  isSyncComplete: Boolean,
  syncedCount: Int,
  totalCount: Int,
  onDismiss: () -> Unit,
) {
  DefaultDialog(
    onDismiss = onDismiss,
    buttons = {
      if (isSyncComplete) {
        TextButton(onClick = onDismiss) { Text(text = stringResource(android.R.string.ok)) }
      }
    },
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
      modifier = Modifier.padding(24.dp),
    ) {
      if (isSyncComplete) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(100.dp)) {
          CircularProgressIndicator(
            progress = { 1f },
            modifier = Modifier.size(80.dp),
            color = SonanceStageTokens.colors.accent,
            trackColor = SonanceStageTokens.colors.borderStrong,
          )
          Icon(
            painter = painterResource(R.drawable.check),
            contentDescription = null,
            modifier = Modifier.size(36.dp),
            tint = SonanceStageTokens.colors.accent,
          )
        }
        Text(
          text = stringResource(R.string.playlist_uploaded),
          style = SonanceStageTokens.type.sectionTitle,
          color = SonanceStageTokens.colors.inkPrimary,
        )
      } else {
        val progressValue = if (totalCount == 0) 0f else syncedCount.toFloat() / totalCount
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(100.dp)) {
          CircularProgressIndicator(
            progress = { progressValue },
            modifier = Modifier.size(80.dp),
            color = SonanceStageTokens.colors.accent,
            trackColor = SonanceStageTokens.colors.borderStrong,
          )
          Text(
            text = "${(progressValue * 100).toInt()}%",
            style = SonanceStageTokens.type.sectionTitle.copy(fontFeatureSettings = "tnum"),
            color = SonanceStageTokens.colors.inkPrimary,
          )
        }
        Text(
          text =
            if (totalCount == 0) stringResource(R.string.please_wait)
            else stringResource(R.string.syncing_progress, syncedCount, totalCount),
          style = MaterialTheme.typography.bodyLarge,
        )
      }
    }
  }
}
