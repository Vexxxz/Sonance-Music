package vex.sonance.app.ui.menu

import android.content.Context
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import vex.sonance.app.LocalListenTogetherManager
import vex.sonance.app.R
import vex.sonance.app.db.entities.Playlist
import vex.sonance.app.db.entities.PlaylistSong
import vex.sonance.app.ui.component.Material3MenuGroup
import vex.sonance.app.ui.component.Material3MenuItemData

@Composable
private fun playlistDownloadMenuItem(
  downloadState: Int,
  onDownload: () -> Unit,
  onDismiss: () -> Unit,
): Material3MenuItemData =
  batchDownloadMenuItem(
    downloadState = downloadState,
    showDescription = true,
    onRemoveClick = {
      onDownload()
      onDismiss()
    },
    onStartDownload = {
      onDownload()
      onDismiss()
    },
  )

@Composable
fun LocalPlaylistMenu(
  playlist: Playlist,
  songs: List<PlaylistSong>,
  context: Context,
  downloadState: Int,
  onEdit: () -> Unit,
  onSync: () -> Unit,
  onDelete: () -> Unit,
  onDownload: () -> Unit,
  onExport: () -> Unit,
  onModifyWithAi: () -> Unit,
  onQueue: () -> Unit,
  onDismiss: () -> Unit,
) {
  val listenTogetherManager = LocalListenTogetherManager.current
  val isGuest = listenTogetherManager?.isGuestPlaybackRestricted == true
  val isYouTubePlaylist = playlist.playlist.browseId != null

  val menuItems = buildList {
    add(
      Material3MenuItemData(
        title = { Text(stringResource(R.string.edit)) },
        description = { Text(stringResource(R.string.edit_playlist)) },
        icon = { Icon(painter = painterResource(R.drawable.edit), contentDescription = null) },
        onClick = {
          onEdit()
          onDismiss()
        },
      )
    )

    if (playlist.playlist.isEditable) {
      add(
        Material3MenuItemData(
          title = { Text(stringResource(R.string.modify_with_ai)) },
          description = { Text(stringResource(R.string.modify_with_ai_desc)) },
          icon = { Icon(painter = painterResource(R.drawable.edit), contentDescription = null) },
          onClick = {
            onModifyWithAi()
            onDismiss()
          },
        )
      )
    }

    add(
      Material3MenuItemData(
        title = { Text(stringResource(R.string.export_as_csv)) },
        description = { Text(stringResource(R.string.export_playlist_desc)) },
        icon = {
          Icon(painter = painterResource(R.drawable.file_export), contentDescription = null)
        },
        onClick = {
          onExport()
          onDismiss()
        },
      )
    )

    if (isYouTubePlaylist) {
      add(
        Material3MenuItemData(
          title = { Text(stringResource(R.string.action_sync)) },
          description = { Text(stringResource(R.string.sync_playlist_desc)) },
          icon = { Icon(painter = painterResource(R.drawable.sync), contentDescription = null) },
          onClick = {
            onSync()
            onDismiss()
          },
        )
      )
    }

    if (!isGuest) {
      add(
        Material3MenuItemData(
          title = { Text(stringResource(R.string.add_to_queue)) },
          description = { Text(stringResource(R.string.add_to_queue_desc)) },
          icon = {
            Icon(painter = painterResource(R.drawable.queue_music), contentDescription = null)
          },
          onClick = {
            onQueue()
            onDismiss()
          },
        )
      )
    }

    add(
      playlistDownloadMenuItem(
        downloadState = downloadState,
        onDownload = onDownload,
        onDismiss = onDismiss,
      )
    )

    add(
      shareUrlMenuItem(
        context = context,
        shareUrl =
          if (isYouTubePlaylist)
            "https://music.youtube.com/playlist?list=${playlist.playlist.browseId}"
          else songs.joinToString("\n") { it.song.song.title },
        descriptionRes = R.string.share_playlist_desc,
        onDismiss = onDismiss,
      )
    )

    add(
      Material3MenuItemData(
        title = { Text(stringResource(R.string.delete)) },
        description = { Text(stringResource(R.string.delete_playlist_desc)) },
        icon = { Icon(painter = painterResource(R.drawable.delete), contentDescription = null) },
        onClick = {
          onDelete()
          onDismiss()
        },
      )
    )
  }

  Material3MenuGroup(items = menuItems)
}

@Composable
private fun SimpleQueueAndDownloadPlaylistMenu(
  downloadState: Int,
  onQueue: () -> Unit,
  onDownload: () -> Unit,
  onDismiss: () -> Unit,
  showDownloadOption: Boolean = true,
) {
  val isGuest = LocalListenTogetherManager.current?.isGuestPlaybackRestricted == true

  Material3MenuGroup(
    items =
      listOfNotNull(
        if (!isGuest) {
          Material3MenuItemData(
            title = { Text(stringResource(R.string.add_to_queue)) },
            description = { Text(stringResource(R.string.add_to_queue_desc)) },
            icon = {
              Icon(painter = painterResource(R.drawable.queue_music), contentDescription = null)
            },
            onClick = {
              onQueue()
              onDismiss()
            },
          )
        } else null,
        if (showDownloadOption) {
          playlistDownloadMenuItem(
            downloadState = downloadState,
            onDownload = onDownload,
            onDismiss = onDismiss,
          )
        } else null,
      )
  )
}

@Composable
fun AutoPlaylistMenu(
  downloadState: Int,
  onQueue: () -> Unit,
  onDownload: () -> Unit,
  onDismiss: () -> Unit,
  showDownloadOption: Boolean = true,
) =
  SimpleQueueAndDownloadPlaylistMenu(
    downloadState = downloadState,
    onQueue = onQueue,
    onDownload = onDownload,
    onDismiss = onDismiss,
    showDownloadOption = showDownloadOption,
  )

@Composable
fun TopPlaylistMenu(
  downloadState: Int,
  onQueue: () -> Unit,
  onDownload: () -> Unit,
  onDismiss: () -> Unit,
) = SimpleQueueAndDownloadPlaylistMenu(downloadState, onQueue, onDownload, onDismiss)

@Composable
fun CachePlaylistMenu(
  downloadState: Int,
  onQueue: () -> Unit,
  onDownload: () -> Unit,
  onDismiss: () -> Unit,
) = SimpleQueueAndDownloadPlaylistMenu(downloadState, onQueue, onDownload, onDismiss)
