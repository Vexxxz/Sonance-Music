package vex.sonance.app.ui.menu

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.offline.Download
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalDownloadUtil
import vex.sonance.app.LocalListenTogetherManager
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.LocalSyncUtils
import vex.sonance.app.R
import vex.sonance.app.db.entities.PlaylistSongMap
import vex.sonance.app.db.entities.Song
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.models.toSongEntity
import vex.sonance.app.playback.queues.ListQueue
import vex.sonance.app.ui.component.Material3MenuGroup
import vex.sonance.app.ui.component.Material3MenuItemData
import vex.sonance.app.ui.component.NewAction
import vex.sonance.app.ui.component.NewActionGrid
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.innertube.YouTube

/** Multi-select action menu for a list of library [Song] items. */
@SuppressLint("MutableCollectionMutableState")
@Composable
fun SelectionSongMenu(
  songSelection: List<Song>,
  onDismiss: () -> Unit,
  clearAction: () -> Unit,
  songPosition: List<PlaylistSongMap>? = emptyList(),
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val downloadUtil = LocalDownloadUtil.current
  val coroutineScope = rememberCoroutineScope()
  val playerConnection = LocalPlayerConnection.current ?: return
  val syncUtils = LocalSyncUtils.current
  val isGuest = LocalListenTogetherManager.current?.isGuestPlaybackRestricted == true

  val allLiked by
    remember(songSelection) {
      mutableStateOf(songSelection.isNotEmpty() && songSelection.all { it.song.liked })
    }
  val songIds = remember(songSelection) { songSelection.map { it.id } }
  val downloadState by rememberBatchDownloadState(songIds, downloadUtil)

  var showChoosePlaylistDialog by rememberSaveable { mutableStateOf(false) }
  AddToPlaylistDialog(
    isVisible = showChoosePlaylistDialog,
    songIdsHint = songIds,
    onGetSong = { playlist ->
      coroutineScope.launch(Dispatchers.IO) {
        songSelection.forEach { song ->
          playlist.playlist.browseId?.let { browseId -> YouTube.addToPlaylist(browseId, song.id) }
        }
      }
      songIds
    },
    onDismiss = { showChoosePlaylistDialog = false },
  )

  var showRemoveDownloadDialog by remember { mutableStateOf(false) }
  RemoveDownloadsConfirmDialog(
    visible = showRemoveDownloadDialog,
    targetName = "selection",
    onConfirm = {
      showRemoveDownloadDialog = false
      removeDownloadRequests(context, songSelection.map { it.song.id })
    },
    onDismiss = { showRemoveDownloadDialog = false },
  )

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
            if (!isGuest)
              NewAction(
                icon = { MenuActionGridIcon(R.drawable.play) },
                text = stringResource(R.string.play),
                onClick = {
                  onDismiss()
                  playerConnection.playQueue(
                    ListQueue(title = "Selection", items = songSelection.map { it.toMediaItem() })
                  )
                  clearAction()
                },
              )
            else null,
            if (!isGuest)
              NewAction(
                icon = { MenuActionGridIcon(R.drawable.shuffle) },
                text = stringResource(R.string.shuffle),
                onClick = {
                  onDismiss()
                  playerConnection.playQueue(
                    ListQueue(
                      title = "Selection",
                      items = songSelection.shuffled().map { it.toMediaItem() },
                    )
                  )
                  clearAction()
                },
              )
            else null,
            NewAction(
              icon = { MenuActionGridIcon(R.drawable.playlist_add) },
              text = stringResource(R.string.add_to_playlist),
              onClick = { showChoosePlaylistDialog = true },
            ),
          ),
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp),
      )
    }

    item {
      Material3MenuGroup(
        items =
          buildList {
            if (!isGuest) {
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
                    onDismiss()
                    playerConnection.playNext(songSelection.map { it.toMediaItem() })
                    clearAction()
                  },
                )
              )
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.shuffle)) },
                  description = { Text(text = stringResource(R.string.add_to_queue_desc)) },
                  icon = {
                    Icon(painter = painterResource(R.drawable.shuffle), contentDescription = null)
                  },
                  onClick = {
                    onDismiss()
                    playerConnection.playQueue(
                      ListQueue(
                        title = "Selection",
                        items = songSelection.shuffled().map { it.toMediaItem() },
                      )
                    )
                    clearAction()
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
                    playerConnection.addToQueue(songSelection.map { it.toMediaItem() })
                    clearAction()
                  },
                )
              )
            }
            add(
              Material3MenuItemData(
                title = { Text(text = stringResource(R.string.add_to_playlist)) },
                description = { Text(text = stringResource(R.string.add_to_playlist_desc)) },
                icon = {
                  Icon(
                    painter = painterResource(R.drawable.playlist_add),
                    contentDescription = null,
                  )
                },
                onClick = { showChoosePlaylistDialog = true },
              )
            )
          }
      )
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }

    item {
      Material3MenuGroup(
        items =
          buildList {
            add(
              batchDownloadMenuItem(
                downloadState = downloadState,
                showDescription = false,
                onRemoveClick = { showRemoveDownloadDialog = true },
                onStartDownload = {
                  enqueueDownloadRequests(context, songSelection.map { it.id to it.song.title })
                },
              )
            )
            add(
              Material3MenuItemData(
                title = {
                  Text(
                    text = stringResource(if (allLiked) R.string.dislike_all else R.string.like_all)
                  )
                },
                icon = {
                  Icon(
                    painter =
                      painterResource(
                        if (allLiked) R.drawable.favorite else R.drawable.favorite_border
                      ),
                    contentDescription = null,
                  )
                },
                onClick = {
                  val currentlyAllLiked = songSelection.all { it.song.liked }
                  onDismiss()
                  database.query {
                    songSelection.forEach { song ->
                      if ((!currentlyAllLiked && !song.song.liked) || currentlyAllLiked) {
                        val toggled = song.song.toggleLike()
                        update(toggled)
                        syncUtils.likeSong(toggled)
                      }
                    }
                  }
                },
              )
            )
            if (!songPosition.isNullOrEmpty()) {
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.delete)) },
                  icon = {
                    Icon(painter = painterResource(R.drawable.delete), contentDescription = null)
                  },
                  onClick = {
                    onDismiss()
                    var i = 0
                    database.query {
                      songPosition.forEach { cur ->
                        move(cur.playlistId, cur.position - i, Int.MAX_VALUE)
                        delete(cur.copy(position = Int.MAX_VALUE))
                        i++
                      }
                    }
                    clearAction()
                  },
                )
              )
            }
          }
      )
    }
  }
}

/** Multi-select action menu for queue [MediaMetadata] items. */
@SuppressLint("MutableCollectionMutableState")
@Composable
fun SelectionMediaMetadataMenu(
  songSelection: List<MediaMetadata>,
  currentItems: List<Timeline.Window>,
  onDismiss: () -> Unit,
  clearAction: () -> Unit,
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val downloadUtil = LocalDownloadUtil.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val isGuest = LocalListenTogetherManager.current?.isGuestPlaybackRestricted == true

  val allLiked by
    remember(songSelection) {
      mutableStateOf(songSelection.isNotEmpty() && songSelection.all { it.liked })
    }
  val songIds = remember(songSelection) { songSelection.map { it.id } }
  val downloadState by rememberBatchDownloadState(songIds, downloadUtil)

  var showChoosePlaylistDialog by rememberSaveable { mutableStateOf(false) }
  AddToPlaylistDialog(
    isVisible = showChoosePlaylistDialog,
    songIdsHint = songSelection.map { it.id },
    onGetSong = {
      songSelection.map {
        runBlocking { withContext(Dispatchers.IO) { database.insert(it) } }
        it.id
      }
    },
    onDismiss = { showChoosePlaylistDialog = false },
  )

  var showRemoveDownloadDialog by remember { mutableStateOf(false) }
  RemoveDownloadsConfirmDialog(
    visible = showRemoveDownloadDialog,
    targetName = "selection",
    onConfirm = {
      showRemoveDownloadDialog = false
      removeDownloadRequests(context, songIds)
    },
    onDismiss = { showRemoveDownloadDialog = false },
  )

  LazyColumn(
    contentPadding =
      PaddingValues(
        bottom = 8.dp + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()
      )
  ) {
    item {
      Material3MenuGroup(
        items =
          buildList {
            if (currentItems.isNotEmpty() && !isGuest) {
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.delete)) },
                  icon = {
                    Icon(painter = painterResource(R.drawable.delete), contentDescription = null)
                  },
                  onClick = {
                    onDismiss()
                    var i = 0
                    currentItems.forEach { cur ->
                      if (
                        playerConnection.player.availableCommands.contains(
                          Player.COMMAND_CHANGE_MEDIA_ITEMS
                        )
                      ) {
                        playerConnection.player.removeMediaItem(cur.firstPeriodIndex - i++)
                      }
                    }
                    clearAction()
                  },
                )
              )
            }
            if (!isGuest) {
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.play)) },
                  icon = {
                    Icon(painter = painterResource(R.drawable.play), contentDescription = null)
                  },
                  onClick = {
                    onDismiss()
                    playerConnection.playQueue(
                      ListQueue(title = "Selection", items = songSelection.map { it.toMediaItem() })
                    )
                    clearAction()
                  },
                )
              )
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.shuffle)) },
                  icon = {
                    Icon(painter = painterResource(R.drawable.shuffle), contentDescription = null)
                  },
                  onClick = {
                    onDismiss()
                    playerConnection.playQueue(
                      ListQueue(
                        title = "Selection",
                        items = songSelection.shuffled().map { it.toMediaItem() },
                      )
                    )
                    clearAction()
                  },
                )
              )
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.play_next)) },
                  icon = {
                    Icon(
                      painter = painterResource(R.drawable.playlist_play),
                      contentDescription = null,
                    )
                  },
                  onClick = {
                    onDismiss()
                    playerConnection.playNext(songSelection.map { it.toMediaItem() })
                    clearAction()
                  },
                )
              )
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.add_to_queue)) },
                  icon = {
                    Icon(
                      painter = painterResource(R.drawable.queue_music),
                      contentDescription = null,
                    )
                  },
                  onClick = {
                    onDismiss()
                    playerConnection.addToQueue(songSelection.map { it.toMediaItem() })
                    clearAction()
                  },
                )
              )
            }
            add(
              Material3MenuItemData(
                title = { Text(text = stringResource(R.string.add_to_playlist)) },
                icon = {
                  Icon(
                    painter = painterResource(R.drawable.playlist_add),
                    contentDescription = null,
                  )
                },
                onClick = { showChoosePlaylistDialog = true },
              )
            )
          }
      )
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }

    item {
      Material3MenuGroup(
        items =
          buildList {
            add(
              Material3MenuItemData(
                title = { Text(text = stringResource(R.string.like_all)) },
                icon = {
                  Icon(
                    painter =
                      painterResource(
                        if (allLiked) R.drawable.favorite else R.drawable.favorite_border
                      ),
                    contentDescription = null,
                  )
                },
                onClick = {
                  database.query {
                    val targets =
                      if (allLiked) songSelection else songSelection.filter { !it.liked }
                    targets.forEach { song -> update(song.toSongEntity().toggleLike()) }
                  }
                },
              )
            )
            add(
              when (downloadState) {
                Download.STATE_COMPLETED ->
                  Material3MenuItemData(
                    title = {
                      Text(
                        text = stringResource(R.string.remove_download),
                        color = SonanceStageTokens.colors.onAccent,
                      )
                    },
                    icon = {
                      Icon(
                        painter = painterResource(R.drawable.offline),
                        contentDescription = null,
                        tint = SonanceStageTokens.colors.onAccent,
                      )
                    },
                    onClick = { showRemoveDownloadDialog = true },
                    cardColors =
                      CardDefaults.cardColors(containerColor = SonanceStageTokens.colors.accent),
                  )
                Download.STATE_QUEUED,
                Download.STATE_DOWNLOADING ->
                  Material3MenuItemData(
                    title = { Text(text = stringResource(R.string.downloading)) },
                    icon = {
                      CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    },
                    onClick = { showRemoveDownloadDialog = true },
                  )
                else ->
                  Material3MenuItemData(
                    title = { Text(text = stringResource(R.string.action_download)) },
                    icon = {
                      Icon(
                        painter = painterResource(R.drawable.download),
                        contentDescription = null,
                      )
                    },
                    onClick = {
                      enqueueDownloadRequests(context, songSelection.map { it.id to it.title })
                    },
                  )
              }
            )
          }
      )
    }
  }
}
