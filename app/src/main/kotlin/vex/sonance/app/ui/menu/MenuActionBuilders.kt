package vex.sonance.app.ui.menu

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import coil3.compose.AsyncImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import vex.sonance.app.R
import vex.sonance.app.constants.EnableExportAsMp3Key
import vex.sonance.app.constants.ExportDirectoryUriKey
import vex.sonance.app.constants.ExportProgressKey
import vex.sonance.app.constants.ExportedSongIdsKey
import vex.sonance.app.constants.ExportingSongIdsKey
import vex.sonance.app.constants.ListItemHeight
import vex.sonance.app.constants.ListThumbnailSize
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.SpeedDialItem
import vex.sonance.app.playback.AudioExportService
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.playback.DownloadUtil
import vex.sonance.app.playback.ExoDownloadService
import vex.sonance.app.ui.component.DefaultDialog
import vex.sonance.app.ui.component.ListDialog
import vex.sonance.app.ui.component.ListItem
import vex.sonance.app.ui.component.Material3MenuItemData
import vex.sonance.app.ui.component.NewAction
import vex.sonance.app.ui.screens.settings.RingtoneViewModel
import vex.sonance.app.utils.rememberPreference

internal data class ExportTrackSpec(
  val songId: String,
  val title: String,
  val artist: String,
  val album: String,
  val artworkUrl: String,
  val durationSeconds: Int? = null,
)

internal data class SelectableArtistOption(
  val id: String,
  val name: String,
  val thumbnailUrl: String? = null,
)

internal data class AudioExportState(
  val enabled: Boolean,
  val directoryUri: String,
  val isExporting: Boolean,
  val isExported: Boolean,
  val singleTrackProgress: Int?,
)

@Composable
internal fun MenuActionGridIcon(@DrawableRes iconRes: Int, size: Dp = 28.dp) {
  Icon(
    painter = painterResource(iconRes),
    contentDescription = null,
    modifier = Modifier.size(size),
    tint = SonanceStageTokens.colors.inkSecondary,
  )
}

@Composable
internal fun shareTextAction(
  context: Context,
  shareText: String,
  onDismiss: () -> Unit,
  iconSize: Dp = 28.dp,
): NewAction =
  NewAction(
    icon = { MenuActionGridIcon(R.drawable.share, size = iconSize) },
    text = stringResource(R.string.share),
    onClick = {
      sharePlainText(context, shareText)
      onDismiss()
    },
  )

internal fun sharePlainText(context: Context, text: String) {
  val intent =
    Intent().apply {
      action = Intent.ACTION_SEND
      type = "text/plain"
      putExtra(Intent.EXTRA_TEXT, text)
    }
  context.startActivity(Intent.createChooser(intent, null))
}

@Composable
internal fun shareUrlMenuItem(
  context: Context,
  shareUrl: String,
  @StringRes descriptionRes: Int? = R.string.share_desc,
  onDismiss: () -> Unit,
): Material3MenuItemData =
  Material3MenuItemData(
    title = { Text(text = stringResource(R.string.share)) },
    description = descriptionRes?.let { res -> { Text(text = stringResource(res)) } },
    icon = { Icon(painter = painterResource(R.drawable.share), contentDescription = null) },
    onClick = {
      sharePlainText(context, shareUrl)
      onDismiss()
    },
  )

internal fun enqueueDownloadRequests(context: Context, tracks: List<Pair<String, String>>) {
  tracks.forEach { (id, title) ->
    val request =
      DownloadRequest.Builder(id, id.toUri())
        .setCustomCacheKey(id)
        .setData(title.toByteArray())
        .build()
    DownloadService.sendAddDownload(context, ExoDownloadService::class.java, request, false)
  }
}

internal fun removeDownloadRequests(context: Context, songIds: List<String>) {
  songIds.forEach { id ->
    DownloadService.sendRemoveDownload(context, ExoDownloadService::class.java, id, false)
  }
}

@Composable
internal fun downloadSongMenuItem(
  context: Context,
  downloadState: Int?,
  songId: String,
  songTitle: String,
  showDescription: Boolean = true,
  iconSize: Dp? = null,
  onBeforeStartDownload: () -> Unit = {},
): Material3MenuItemData =
  when (downloadState) {
    Download.STATE_COMPLETED ->
      Material3MenuItemData(
        title = { Text(text = stringResource(R.string.remove_download)) },
        icon = {
          Icon(
            painter = painterResource(R.drawable.offline),
            contentDescription = null,
            modifier = iconSize?.let { Modifier.size(it) } ?: Modifier,
          )
        },
        onClick = { removeDownloadRequests(context, listOf(songId)) },
      )
    Download.STATE_QUEUED,
    Download.STATE_DOWNLOADING ->
      Material3MenuItemData(
        title = { Text(text = stringResource(R.string.downloading)) },
        icon = { CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp) },
        onClick = { removeDownloadRequests(context, listOf(songId)) },
      )
    else ->
      Material3MenuItemData(
        title = { Text(text = stringResource(R.string.action_download)) },
        description =
          if (showDescription) ({ Text(text = stringResource(R.string.download_desc)) }) else null,
        icon = {
          Icon(
            painter = painterResource(R.drawable.download),
            contentDescription = null,
            modifier = iconSize?.let { Modifier.size(it) } ?: Modifier,
          )
        },
        onClick = {
          onBeforeStartDownload()
          enqueueDownloadRequests(context, listOf(songId to songTitle))
        },
      )
  }

@Composable
internal fun rememberBatchDownloadState(
  songIds: List<String>,
  downloadUtil: DownloadUtil,
): State<Int> {
  val downloadState = remember { mutableIntStateOf(Download.STATE_STOPPED) }
  LaunchedEffect(songIds) {
    if (songIds.isEmpty()) return@LaunchedEffect
    downloadUtil.downloads.collect { downloads ->
      downloadState.intValue =
        when {
          songIds.all { downloads[it]?.state == Download.STATE_COMPLETED } ->
            Download.STATE_COMPLETED
          songIds.all {
            val state = downloads[it]?.state
            state == Download.STATE_QUEUED ||
              state == Download.STATE_DOWNLOADING ||
              state == Download.STATE_COMPLETED
          } -> Download.STATE_DOWNLOADING
          else -> Download.STATE_STOPPED
        }
    }
  }
  return downloadState
}

@Composable
internal fun batchDownloadMenuItem(
  downloadState: Int,
  showDescription: Boolean = true,
  onRemoveClick: () -> Unit,
  onStartDownload: () -> Unit,
): Material3MenuItemData =
  when (downloadState) {
    Download.STATE_COMPLETED ->
      Material3MenuItemData(
        title = { Text(text = stringResource(R.string.remove_download)) },
        icon = { Icon(painter = painterResource(R.drawable.offline), contentDescription = null) },
        onClick = onRemoveClick,
      )
    Download.STATE_QUEUED,
    Download.STATE_DOWNLOADING ->
      Material3MenuItemData(
        title = { Text(text = stringResource(R.string.downloading)) },
        icon = { CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp) },
        onClick = onRemoveClick,
      )
    else ->
      Material3MenuItemData(
        title = { Text(text = stringResource(R.string.action_download)) },
        description =
          if (showDescription) ({ Text(text = stringResource(R.string.download_desc)) }) else null,
        icon = { Icon(painter = painterResource(R.drawable.download), contentDescription = null) },
        onClick = onStartDownload,
      )
  }

@Composable
internal fun RemoveDownloadsConfirmDialog(
  visible: Boolean,
  targetName: String,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  if (!visible) return
  DefaultDialog(
    onDismiss = onDismiss,
    content = {
      Text(
        text = stringResource(R.string.remove_download_playlist_confirm, targetName),
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(horizontal = 18.dp),
      )
    },
    buttons = {
      TextButton(onClick = onDismiss) { Text(text = stringResource(android.R.string.cancel)) }
      TextButton(onClick = onConfirm) { Text(text = stringResource(android.R.string.ok)) }
    },
  )
}

@Composable
internal fun rememberAudioExportState(
  songIds: List<String>,
  singleSongId: String? = null,
): AudioExportState {
  val (enabled) = rememberPreference(key = EnableExportAsMp3Key, defaultValue = true)
  val (directoryUri) = rememberPreference(key = ExportDirectoryUriKey, defaultValue = "")
  val (exportingSongIds) = rememberPreference(key = ExportingSongIdsKey, defaultValue = "")
  val (exportedSongIds) = rememberPreference(key = ExportedSongIdsKey, defaultValue = "")
  val (exportProgressRaw) = rememberPreference(key = ExportProgressKey, defaultValue = "")

  val isExporting =
    remember(exportingSongIds, songIds) {
      val set = exportingSongIds.split(",").toSet()
      songIds.any { it in set }
    }
  val isExported =
    remember(exportedSongIds, songIds) {
      val set = exportedSongIds.split(",").toSet()
      songIds.isNotEmpty() && songIds.all { it in set }
    }
  val progress =
    remember(exportProgressRaw, singleSongId) {
      singleSongId?.let { id ->
        exportProgressRaw
          .split(",")
          .find { it.startsWith("$id:") }
          ?.substringAfter(":")
          ?.toIntOrNull()
      }
    }

  return AudioExportState(
    enabled = enabled,
    directoryUri = directoryUri,
    isExporting = isExporting,
    isExported = isExported,
    singleTrackProgress = progress,
  )
}

internal fun startAudioExport(
  context: Context,
  directoryUri: String,
  tracks: List<ExportTrackSpec>,
  dismissOnMissingDir: Boolean = false,
  dismissOnStart: Boolean = false,
  onDismiss: () -> Unit = {},
) {
  if (directoryUri.isBlank()) {
    Toast.makeText(
        context,
        context.getString(R.string.export_directory_not_set),
        Toast.LENGTH_SHORT,
      )
      .show()
    if (dismissOnMissingDir) onDismiss()
    return
  }
  if (dismissOnStart) onDismiss()
  tracks.forEach { track ->
    AudioExportService.start(
      context = context,
      songId = track.songId,
      songTitle = track.title,
      songArtist = track.artist,
      songAlbum = track.album,
      artworkUrl = track.artworkUrl,
      targetDirectoryUri = directoryUri,
      durationSeconds = track.durationSeconds,
    )
  }
}

@Composable
internal fun ReExportConfirmDialog(
  visible: Boolean,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  if (!visible) return
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Re-export") },
    text = { Text("Wanna re-export it again?") },
    confirmButton = { Button(onClick = onConfirm) { Text("Yes") } },
    dismissButton = { OutlinedButton(onClick = onDismiss) { Text("No") } },
  )
}

@Composable
internal fun audioExportMenuItem(
  exportState: AudioExportState,
  showProgressLabel: Boolean = false,
  progressSeparator: String = " • ",
  onReExportClick: () -> Unit,
  onExportClick: () -> Unit,
): Material3MenuItemData =
  when {
    exportState.isExporting ->
      Material3MenuItemData(
        title = {
          val baseText = stringResource(R.string.exporting)
          val pct = exportState.singleTrackProgress
          val label =
            if (showProgressLabel && pct != null) "$baseText$progressSeparator$pct%" else baseText
          Text(text = label)
        },
        icon = {
          if (showProgressLabel && exportState.singleTrackProgress != null) {
            CircularProgressIndicator(
              progress = { exportState.singleTrackProgress / 100f },
              modifier = Modifier.size(24.dp),
              strokeWidth = 2.dp,
              color = SonanceStageTokens.colors.accent,
              trackColor = SonanceStageTokens.colors.borderStrong,
            )
          } else {
            CircularProgressIndicator(
              modifier = Modifier.size(24.dp),
              strokeWidth = 2.dp,
              color = SonanceStageTokens.colors.accent,
            )
          }
        },
        onClick = {},
      )
    exportState.isExported ->
      Material3MenuItemData(
        title = { Text(text = stringResource(R.string.action_exported)) },
        icon = {
          Icon(painter = painterResource(R.drawable.folder_managed), contentDescription = null)
        },
        onClick = onReExportClick,
      )
    else ->
      Material3MenuItemData(
        title = { Text(text = stringResource(R.string.action_export)) },
        description = { Text(text = stringResource(R.string.export_desc)) },
        icon = {
          Icon(painter = painterResource(R.drawable.file_export), contentDescription = null)
        },
        onClick = onExportClick,
      )
  }

@Composable
internal fun setAsRingtoneMenuItem(
  context: Context,
  ringtoneViewModel: RingtoneViewModel,
  songId: String,
  title: String,
  artist: String,
  duration: Int,
  onDismiss: () -> Unit,
): Material3MenuItemData =
  Material3MenuItemData(
    title = { Text(text = "Set as Ringtone") },
    icon = {
      Icon(
        painter = painterResource(R.drawable.notification),
        contentDescription = null,
        modifier = Modifier.size(24.dp),
      )
    },
    onClick = {
      if (ringtoneViewModel.hasSettingsPermission(context)) {
        ringtoneViewModel.showTrimmer(songId, title, artist, duration)
      } else {
        ringtoneViewModel.requestSettingsPermission(context)
      }
      onDismiss()
    },
  )

@Composable
internal fun speedDialPinMenuItem(
  database: MusicDatabase,
  coroutineScope: CoroutineScope,
  isPinned: Boolean,
  itemId: String,
  useStringResources: Boolean = false,
  buildSpeedDialItem: () -> SpeedDialItem,
  onDismiss: () -> Unit,
): Material3MenuItemData =
  Material3MenuItemData(
    title = {
      val label =
        if (useStringResources) {
          if (isPinned) stringResource(R.string.unpin_from_speed_dial)
          else stringResource(R.string.pin_to_speed_dial)
        } else {
          if (isPinned) "Unpin from Speed dial" else "Pin to Speed dial"
        }
      Text(text = label)
    },
    icon = {
      Icon(
        painter = painterResource(if (isPinned) R.drawable.remove else R.drawable.add),
        contentDescription = null,
      )
    },
    onClick = {
      coroutineScope.launch(Dispatchers.IO) {
        if (isPinned) database.speedDialDao.delete(itemId)
        else database.speedDialDao.insert(buildSpeedDialItem())
      }
      onDismiss()
    },
  )

@Composable
internal fun detailsMenuItem(
  iconSize: Dp? = null,
  onClick: () -> Unit,
): Material3MenuItemData =
  Material3MenuItemData(
    title = { Text(text = stringResource(R.string.details)) },
    description = { Text(text = stringResource(R.string.details_desc)) },
    icon = {
      Icon(
        painter = painterResource(R.drawable.info),
        contentDescription = null,
        modifier = iconSize?.let { Modifier.size(it) } ?: Modifier,
      )
    },
    onClick = onClick,
  )

@Composable
internal fun SelectArtistDialog(
  visible: Boolean,
  artists: List<SelectableArtistOption>,
  showAvatar: Boolean = false,
  onSelectArtist: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  if (!visible) return
  ListDialog(onDismiss = onDismiss) {
    items(items = artists, key = { it.id }) { artist ->
      if (showAvatar) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.height(ListItemHeight)
              .clickable { onSelectArtist(artist.id) }
              .padding(horizontal = 12.dp),
        ) {
          Box(modifier = Modifier.padding(8.dp), contentAlignment = Alignment.Center) {
            AsyncImage(
              model = artist.thumbnailUrl,
              contentDescription = null,
              modifier = Modifier.size(ListThumbnailSize).clip(CircleShape),
            )
          }
          Text(
            text = artist.name,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
          )
        }
      } else {
        Box(
          contentAlignment = Alignment.CenterStart,
          modifier =
            Modifier.fillParentMaxWidth()
              .height(ListItemHeight)
              .clickable { onSelectArtist(artist.id) }
              .padding(horizontal = 24.dp),
        ) {
          Text(
            text = artist.name,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
internal fun AlreadyInPlaylistDialogHeader(onDismiss: () -> Unit) {
  ListItem(
    title = stringResource(R.string.already_in_playlist),
    thumbnailContent = {
      Image(
        painter = painterResource(R.drawable.close),
        contentDescription = null,
        colorFilter = ColorFilter.tint(SonanceStageTokens.colors.inkPrimary),
        modifier = Modifier.size(ListThumbnailSize),
      )
    },
    modifier = Modifier.clickable(onClick = onDismiss),
  )
}
