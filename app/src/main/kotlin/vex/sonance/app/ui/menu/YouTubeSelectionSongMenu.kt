package vex.sonance.app.ui.menu

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalDownloadUtil
import vex.sonance.app.LocalListenTogetherManager
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.LocalSyncUtils
import vex.sonance.app.R
import vex.sonance.app.db.entities.AlbumEntity
import vex.sonance.app.db.entities.ArtistEntity
import vex.sonance.app.db.entities.Song
import vex.sonance.app.db.entities.SongEntity
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.queues.ListQueue
import vex.sonance.app.ui.component.Material3MenuGroup
import vex.sonance.app.ui.component.Material3MenuItemData
import vex.sonance.innertube.models.SongItem

/** Multi-select action menu for remote YouTube Music [SongItem] selections. */
@Composable
fun YouTubeSelectionSongMenu(
  songSelection: List<SongItem>,
  onDismiss: () -> Unit,
  clearAction: () -> Unit,
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val downloadUtil = LocalDownloadUtil.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val syncUtils = LocalSyncUtils.current
  val isGuest = LocalListenTogetherManager.current?.isGuestPlaybackRestricted == true

  var showChoosePlaylistDialog by rememberSaveable { mutableStateOf(false) }
  var showRemoveDownloadDialog by remember { mutableStateOf(false) }

  val allLiked by
    remember(songSelection) {
      mutableStateOf(songSelection.isNotEmpty() && songSelection.all { it.toMediaMetadata().liked })
    }
  val songIds = remember(songSelection) { songSelection.map { it.id } }
  val downloadState by rememberBatchDownloadState(songIds, downloadUtil)

  AddToPlaylistDialogOnline(
    isVisible = showChoosePlaylistDialog,
    songs =
      remember {
        songSelection
          .map { song ->
            val metadata = song.toMediaMetadata()
            Song(
              song =
                SongEntity(
                  id = metadata.id,
                  title = metadata.title,
                  duration = metadata.duration,
                  thumbnailUrl = metadata.thumbnailUrl,
                  albumId = metadata.album?.id,
                  albumName = metadata.album?.title,
                  liked = metadata.liked,
                  totalPlayTime = 0,
                  inLibrary = metadata.inLibrary,
                  isLocal = false,
                  libraryAddToken = metadata.libraryAddToken,
                  libraryRemoveToken = metadata.libraryRemoveToken,
                ),
              artists =
                metadata.artists.map { artist ->
                  ArtistEntity(id = artist.id.orEmpty(), name = artist.name)
                },
              album =
                metadata.album?.let { album ->
                  AlbumEntity(
                    id = album.id,
                    title = album.title,
                    thumbnailUrl = metadata.thumbnailUrl,
                    songCount = 0,
                    duration = 0,
                  )
                },
            )
          }
          .toMutableStateList()
      },
    onProgressStart = {},
    onPercentageChange = {},
    onDismiss = { showChoosePlaylistDialog = false },
  )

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
        start = 8.dp,
        top = 8.dp,
        end = 8.dp,
        bottom = 8.dp + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding(),
      )
  ) {
    item {
      Material3MenuGroup(
        listOfNotNull(
          if (!isGuest)
            Material3MenuItemData(
              icon = { Icon(painterResource(R.drawable.play), null) },
              title = { Text(stringResource(R.string.play)) },
              onClick = {
                playerConnection.playQueue(
                  ListQueue(
                    title = context.getString(R.string.queue_all_songs),
                    items = songSelection.map { it.toMediaItem() },
                  )
                )
                clearAction()
                onDismiss()
              },
            )
          else null,
          if (!isGuest)
            Material3MenuItemData(
              icon = { Icon(painterResource(R.drawable.shuffle), null) },
              title = { Text(stringResource(R.string.shuffle)) },
              onClick = {
                playerConnection.playQueue(
                  ListQueue(
                    title = context.getString(R.string.queue_all_songs),
                    items = songSelection.shuffled().map { it.toMediaItem() },
                  )
                )
                clearAction()
                onDismiss()
              },
            )
          else null,
          if (!isGuest)
            Material3MenuItemData(
              icon = { Icon(painterResource(R.drawable.playlist_play), null) },
              title = { Text(stringResource(R.string.play_next)) },
              onClick = {
                playerConnection.playNext(songSelection.map { it.toMediaItem() })
                clearAction()
                onDismiss()
              },
            )
          else null,
          if (!isGuest)
            Material3MenuItemData(
              icon = { Icon(painterResource(R.drawable.queue_music), null) },
              title = { Text(stringResource(R.string.add_to_queue)) },
              onClick = {
                playerConnection.addToQueue(songSelection.map { it.toMediaItem() })
                clearAction()
                onDismiss()
              },
            )
          else null,
          Material3MenuItemData(
            icon = { Icon(painterResource(R.drawable.playlist_add), null) },
            title = { Text(stringResource(R.string.add_to_playlist)) },
            onClick = { showChoosePlaylistDialog = true },
          ),
          batchDownloadMenuItem(
            downloadState = downloadState,
            showDescription = false,
            onRemoveClick = { showRemoveDownloadDialog = true },
            onStartDownload = {
              enqueueDownloadRequests(context, songSelection.map { it.id to it.title })
              clearAction()
              onDismiss()
            },
          ),
          Material3MenuItemData(
            title = {
              Text(text = stringResource(if (allLiked) R.string.dislike_all else R.string.like_all))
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
              database.transaction {
                songSelection.forEach { song ->
                  val metadata = song.toMediaMetadata()
                  if ((!allLiked && !metadata.liked) || allLiked) {
                    insert(metadata)
                    val songEntity =
                      SongEntity(
                        id = metadata.id,
                        title = metadata.title,
                        duration = metadata.duration,
                        thumbnailUrl = metadata.thumbnailUrl,
                        albumId = metadata.album?.id,
                        albumName = metadata.album?.title,
                        liked = !metadata.liked,
                        totalPlayTime = 0,
                        inLibrary = metadata.inLibrary,
                        isLocal = false,
                        libraryAddToken = metadata.libraryAddToken,
                        libraryRemoveToken = metadata.libraryRemoveToken,
                      )
                    update(songEntity)
                    syncUtils.likeSong(songEntity)
                  }
                }
              }
              clearAction()
              onDismiss()
            },
          ),
        )
      )
    }
  }
}
