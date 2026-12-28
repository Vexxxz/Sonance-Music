package vex.sonance.app.ui.menu

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalDownloadUtil
import vex.sonance.app.LocalListenTogetherManager
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.ListThumbnailSize
import vex.sonance.app.constants.ThumbnailCornerRadius
import vex.sonance.app.db.entities.PlaylistEntity
import vex.sonance.app.db.entities.PlaylistSongMap
import vex.sonance.app.db.entities.SpeedDialItem
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.app.ui.component.ListDialog
import vex.sonance.app.ui.component.Material3MenuGroup
import vex.sonance.app.ui.component.Material3MenuItemData
import vex.sonance.app.ui.component.NewAction
import vex.sonance.app.ui.component.NewActionGrid
import vex.sonance.app.ui.component.YouTubeListItem
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.utils.resize
import vex.sonance.app.utils.joinByBullet
import vex.sonance.app.utils.makeTimeString
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.utils.completed

/** Context menu for a remote YouTube Music [PlaylistItem]. */
@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("MutableCollectionMutableState")
@Composable
fun YouTubePlaylistMenu(
  playlist: PlaylistItem,
  songs: List<SongItem> = emptyList(),
  coroutineScope: CoroutineScope,
  onDismiss: () -> Unit,
  selectAction: () -> Unit = {},
  canSelect: Boolean = false,
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val downloadUtil = LocalDownloadUtil.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val isGuest = LocalListenTogetherManager.current?.isGuestPlaybackRestricted == true
  val dbPlaylist by database.playlistByBrowseId(playlist.id).collectAsState(initial = null)
  val isPinned by database.speedDialDao.isPinned(playlist.id).collectAsState(initial = false)

  val songIds = remember(songs) { songs.map { it.id } }
  val downloadState by rememberBatchDownloadState(songIds, downloadUtil)
  val exportState = rememberAudioExportState(songIds)
  val exportTracks =
    remember(songs) {
      songs.map { song ->
        ExportTrackSpec(
          songId = song.id,
          title = song.title,
          artist = song.artists.joinToString { it.name },
          album = song.album?.name.orEmpty(),
          artworkUrl = song.thumbnail,
          durationSeconds = song.duration,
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

  var showChoosePlaylistDialog by rememberSaveable { mutableStateOf(false) }
  var showImportPlaylistDialog by rememberSaveable { mutableStateOf(false) }
  var showErrorPlaylistAddDialog by rememberSaveable { mutableStateOf(false) }
  val notAddedList by remember { mutableStateOf(mutableListOf<MediaMetadata>()) }

  AddToPlaylistDialog(
    isVisible = showChoosePlaylistDialog,
    songIdsHint = songs.map { it.id },
    onGetSong = { targetPlaylist ->
      val allSongs =
        songs
          .ifEmpty { YouTube.playlist(targetPlaylist.id).completed().getOrNull()?.songs.orEmpty() }
          .map { it.toMediaMetadata() }
      database.transaction { allSongs.forEach(::insert) }
      coroutineScope.launch(Dispatchers.IO) {
        targetPlaylist.playlist.browseId?.let { playlistId ->
          YouTube.addPlaylistToPlaylist(playlistId, targetPlaylist.id)
        }
      }
      allSongs.map { it.id }
    },
    onDismiss = { showChoosePlaylistDialog = false },
  )

  YouTubeListItem(
    item = playlist,
    shape = MaterialTheme.shapes.large,
    color = Color.Transparent,
    trailingContent = {
      if (playlist.id != "LM" && !playlist.isEditable) {
        IconButton(
          onClick = {
            if (dbPlaylist?.playlist == null) {
              database.transaction {
                val playlistEntity =
                  PlaylistEntity(
                      name = playlist.title,
                      browseId = playlist.id,
                      thumbnailUrl = playlist.thumbnail,
                      isEditable = playlist.isEditable,
                      remoteSongCount =
                        playlist.songCountText?.let {
                          Regex("""\d+""").find(it)?.value?.toIntOrNull()
                        },
                      playEndpointParams = playlist.playEndpoint?.params,
                      shuffleEndpointParams = playlist.shuffleEndpoint?.params,
                      radioEndpointParams = playlist.radioEndpoint?.params,
                    )
                    .toggleLike()
                insert(playlistEntity)
                coroutineScope.launch(Dispatchers.IO) {
                  songs
                    .ifEmpty {
                      YouTube.playlist(playlist.id).completed().getOrNull()?.songs.orEmpty()
                    }
                    .map { it.toMediaMetadata() }
                    .onEach(::insert)
                    .mapIndexed { index, song ->
                      PlaylistSongMap(
                        songId = song.id,
                        playlistId = playlistEntity.id,
                        position = index,
                        setVideoId = song.setVideoId,
                      )
                    }
                    .forEach(::insert)
                }
              }
            } else {
              database.transaction {
                val currentPlaylist = dbPlaylist!!.playlist
                update(currentPlaylist, playlist)
                update(currentPlaylist.toggleLike())
              }
            }
          }
        ) {
          val bookmarked = dbPlaylist?.playlist?.bookmarkedAt != null
          Icon(
            painter =
              painterResource(if (bookmarked) R.drawable.favorite else R.drawable.favorite_border),
            tint =
              if (bookmarked) SonanceStageTokens.colors.error
              else SonanceStageTokens.colors.inkSecondary,
            contentDescription = null,
          )
        }
      }
    },
  )
  HorizontalDivider()

  var showRemoveDownloadDialog by remember { mutableStateOf(false) }
  RemoveDownloadsConfirmDialog(
    visible = showRemoveDownloadDialog,
    targetName = playlist.title,
    onConfirm = {
      showRemoveDownloadDialog = false
      removeDownloadRequests(context, songIds)
    },
    onDismiss = { showRemoveDownloadDialog = false },
  )

  ImportPlaylistDialog(
    isVisible = showImportPlaylistDialog,
    onGetSong = {
      val allSongs =
        songs
          .ifEmpty { YouTube.playlist(playlist.id).completed().getOrNull()?.songs.orEmpty() }
          .map { it.toMediaMetadata() }
      database.transaction { allSongs.forEach(::insert) }
      allSongs.map { it.id }
    },
    playlistTitle = playlist.title,
    onDismiss = { showImportPlaylistDialog = false },
  )

  if (showErrorPlaylistAddDialog) {
    ListDialog(
      onDismiss = {
        showErrorPlaylistAddDialog = false
        onDismiss()
      }
    ) {
      item { AlreadyInPlaylistDialogHeader(onDismiss = { showErrorPlaylistAddDialog = false }) }
      items(notAddedList) { song ->
        ListItem(
          headlineContent = { Text(text = song.title) },
          leadingContent = {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(ListThumbnailSize)) {
              AsyncImage(
                model = song.thumbnailUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(ThumbnailCornerRadius)),
              )
            }
          },
          supportingContent = {
            Text(
              text =
                joinByBullet(
                  song.artists.joinToString { it.name },
                  makeTimeString(song.duration * 1000L),
                )
            )
          },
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
      NewActionGrid(
        actions =
          buildList {
            if (!isGuest) {
              playlist.playEndpoint?.let { playEndpoint ->
                add(
                  NewAction(
                    icon = { MenuActionGridIcon(R.drawable.play) },
                    text = stringResource(R.string.play),
                    onClick = {
                      playerConnection.playQueue(YouTubeQueue(playEndpoint))
                      onDismiss()
                    },
                  )
                )
              }
              playlist.shuffleEndpoint?.let { shuffleEndpoint ->
                add(
                  NewAction(
                    icon = { MenuActionGridIcon(R.drawable.shuffle) },
                    text = stringResource(R.string.shuffle),
                    onClick = {
                      playerConnection.playQueue(YouTubeQueue(shuffleEndpoint))
                      onDismiss()
                    },
                  )
                )
              }
              playlist.radioEndpoint?.let { radioEndpoint ->
                add(
                  NewAction(
                    icon = { MenuActionGridIcon(R.drawable.radio) },
                    text = stringResource(R.string.start_radio),
                    onClick = {
                      playerConnection.playQueue(YouTubeQueue(radioEndpoint))
                      onDismiss()
                    },
                  )
                )
              }
            }
          },
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp),
      )
    }

    item {
      val resolveSongs: suspend () -> List<SongItem> = {
        songs.ifEmpty {
          withContext(Dispatchers.IO) {
            YouTube.playlist(playlist.id).completed().getOrNull()?.songs.orEmpty()
          }
        }
      }

      Material3MenuGroup(
        items =
          listOfNotNull(
            if (!isGuest) {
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
                    val items =
                      resolveSongs().map {
                        it.copy(thumbnail = it.thumbnail.resize(1200, 1200)).toMediaItem()
                      }
                    playerConnection.playNext(items)
                  }
                  onDismiss()
                },
              )
            } else null,
            if (!isGuest) {
              Material3MenuItemData(
                title = { Text(text = stringResource(R.string.add_to_queue)) },
                description = { Text(text = stringResource(R.string.add_to_queue_desc)) },
                icon = {
                  Icon(painter = painterResource(R.drawable.queue_music), contentDescription = null)
                },
                onClick = {
                  coroutineScope.launch {
                    playerConnection.addToQueue(resolveSongs().map { it.toMediaItem() })
                  }
                  onDismiss()
                },
              )
            } else null,
            Material3MenuItemData(
              title = { Text(text = stringResource(R.string.add_to_playlist)) },
              description = { Text(text = stringResource(R.string.add_to_playlist_desc)) },
              icon = {
                Icon(painter = painterResource(R.drawable.playlist_add), contentDescription = null)
              },
              onClick = { showChoosePlaylistDialog = true },
            ),
            speedDialPinMenuItem(
              database = database,
              coroutineScope = coroutineScope,
              isPinned = isPinned,
              itemId = playlist.id,
              buildSpeedDialItem = { SpeedDialItem.fromYTItem(playlist) },
              onDismiss = onDismiss,
            ),
          )
      )
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }

    item {
      Material3MenuGroup(
        items =
          buildList {
            if (songs.isNotEmpty()) {
              add(
                batchDownloadMenuItem(
                  downloadState = downloadState,
                  onRemoveClick = { showRemoveDownloadDialog = true },
                  onStartDownload = {
                    enqueueDownloadRequests(context, songs.map { it.id to it.title })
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
            add(
              shareUrlMenuItem(
                context = context,
                shareUrl = playlist.shareLink,
                onDismiss = onDismiss,
              )
            )
            if (canSelect) {
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.select)) },
                  icon = {
                    Icon(
                      painter = painterResource(R.drawable.select_all),
                      contentDescription = null,
                    )
                  },
                  onClick = {
                    onDismiss()
                    selectAction()
                  },
                )
              )
            }
          }
      )
    }
  }
}
