/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.ui.screens.settings

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.media3.datasource.cache.Cache
import androidx.media3.exoplayer.offline.DownloadService
import androidx.navigation.NavController
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.annotation.ExperimentalCoilApi
import coil3.disk.DiskCache
import coil3.imageLoader
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.ByteString.Companion.encodeUtf8
import timber.log.Timber
import vex.sonance.app.App
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.EnableExportAsMp3Key
import vex.sonance.app.constants.ExportDirectoryUriKey
import vex.sonance.app.constants.ExportingSongIdsKey
import vex.sonance.app.constants.MaxImageCacheSizeKey
import vex.sonance.app.constants.MaxSongCacheSizeKey
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.extensions.tryOrNull
import vex.sonance.app.playback.AudioExportService
import vex.sonance.app.playback.ExoDownloadService
import vex.sonance.app.ui.component.ActionPromptDialog
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageSettingsGroup
import vex.sonance.app.ui.component.StageSettingsNavRow
import vex.sonance.app.ui.component.StageSettingsScaffold
import vex.sonance.app.ui.component.StageSettingsSliderRow
import vex.sonance.app.ui.component.StageSettingsToggleRow
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.utils.formatFileSize
import vex.sonance.app.utils.launchSafely
import vex.sonance.app.utils.rememberPreference

private val EXTRA_CACHE_DIRS =
  listOf(
    "images",
    "cipher",
    "ejs_solver",
    "http_cache",
    "sonance_http_cache",
    "shared_videos",
    "canvas_cache",
  )

private enum class StorageClearDialog {
  DOWNLOADS,
  SONG_CACHE,
  IMAGE_CACHE,
}

/** Settings screen for viewing storage breakdown, export directory, and cache limits. */
@OptIn(ExperimentalCoilApi::class, ExperimentalMaterial3Api::class, DelicateCoilApi::class)
@Composable
fun StorageSettings(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
  autoOpenExportPicker: Boolean = false,
  highlightKey: String? = null,
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val imageDiskCache = context.imageLoader.diskCache
  val playerService = LocalPlayerConnection.current?.service
  val playerCache = playerService?.playerCache
  val downloadCache = playerService?.downloadCache
  val highlightMatch = highlightKey?.lowercase()

  val coroutineScope = rememberCoroutineScope()
  val (maxImageCacheSize, onMaxImageCacheSizeChange) = rememberPreference(MaxImageCacheSizeKey, 32)
  val (maxSongCacheSize, onMaxSongCacheSizeChange) = rememberPreference(MaxSongCacheSizeKey, 128)
  val (enableAudioExport, onEnableAudioExportChange) =
    rememberPreference(EnableExportAsMp3Key, defaultValue = true)
  val (exportDirectoryUri, onExportDirectoryUriChange) =
    rememberPreference(ExportDirectoryUriKey, "")
  val exportingSongIds by rememberPreference(ExportingSongIdsKey, "")

  val exportDirectoryLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
      if (uri == null) return@rememberLauncherForActivityResult
      val persisted = runCatching {
        context.contentResolver.takePersistableUriPermission(
          uri,
          Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
      }
      persisted
        .onSuccess { onExportDirectoryUriChange(uri.toString()) }
        .onFailure { error ->
          Timber.w(error, "Unable to persist export directory permission")
          Toast.makeText(context, R.string.system_picker_unavailable, Toast.LENGTH_LONG).show()
        }
    }

  val pickerNotAvailableMsg = stringResource(R.string.picker_not_available)
  val exportDirUnavailableMsg = stringResource(R.string.export_directory_unavailable)

  val launchExportPicker: () -> Unit = {
    exportDirectoryLauncher.launchSafely(null) {
      val fallbackDir = context.getExternalFilesDir(null)
      if (fallbackDir != null) {
        onExportDirectoryUriChange(fallbackDir.toUri().toString())
        Toast.makeText(context, pickerNotAvailableMsg, Toast.LENGTH_LONG).show()
      } else {
        Toast.makeText(context, exportDirUnavailableMsg, Toast.LENGTH_LONG).show()
      }
    }
  }

  var exportPickerAutoOpened by remember { mutableStateOf(false) }
  LaunchedEffect(autoOpenExportPicker) {
    if (autoOpenExportPicker && !exportPickerAutoOpened) {
      exportPickerAutoOpened = true
      launchExportPicker()
    }
  }

  var activeClearDialog by remember { mutableStateOf<StorageClearDialog?>(null) }
  var imageCacheSize by remember { mutableLongStateOf(imageDiskCache?.size ?: 0L) }
  var playerCacheSize by remember {
    mutableLongStateOf(tryOrNull { playerCache?.cacheSpace } ?: 0L)
  }
  var downloadCacheSize by remember {
    mutableLongStateOf(tryOrNull { downloadCache?.cacheSpace } ?: 0L)
  }

  LaunchedEffect(maxImageCacheSize) {
    App.imageCacheLimitMb = maxImageCacheSize
    SingletonImageLoader.reset()
    if (maxImageCacheSize == 0 && imageDiskCache != null) {
      withContext(Dispatchers.IO) { imageDiskCache.clear() }
    }
  }

  LaunchedEffect(maxSongCacheSize) {
    if (maxSongCacheSize == 0 && playerCache != null) {
      withContext(Dispatchers.IO) {
        playerService?.playerCacheEvictor?.maxBytes = 0L
        playerCache.keys.forEach { key -> playerCache.removeResource(key) }
      }
    }
  }

  LaunchedEffect(imageDiskCache, playerCache, downloadCache) {
    while (isActive) {
      delay(800)
      imageCacheSize = imageDiskCache?.size ?: 0L
      playerCacheSize = tryOrNull { playerCache?.cacheSpace } ?: 0L
      downloadCacheSize = tryOrNull { downloadCache?.cacheSpace } ?: 0L
    }
  }

  StorageClearConfirmDialog(
    dialog = activeClearDialog,
    playerCache = playerCache,
    imageDiskCache = imageDiskCache,
    onDismiss = { activeClearDialog = null },
    onConfirmClearDownloads = {
      DownloadService.sendRemoveAllDownloads(context, ExoDownloadService::class.java, false)
      activeClearDialog = null
    },
    onConfirmClearSongCache = {
      coroutineScope.launch(Dispatchers.IO) {
        playerCache?.keys?.forEach { key -> playerCache.removeResource(key) }
      }
      activeClearDialog = null
    },
    onConfirmClearImageCache = {
      val diskCache = imageDiskCache ?: return@StorageClearConfirmDialog
      coroutineScope.launch(Dispatchers.IO) {
        clearUnusedImageCache(context, database, diskCache)
      }
      activeClearDialog = null
    },
  )

  StageSettingsScaffold(
    kicker = stringResource(R.string.storage_total_used),
    title = stringResource(R.string.storage),
    navController = navController,
  ) {
    StorageBreakdownHeroCard(
      downloadCacheSize = downloadCacheSize,
      playerCacheSize = playerCacheSize,
      imageCacheSize = imageCacheSize,
    )

    DownloadsAndExportsSection(
      enableAudioExport = enableAudioExport,
      onEnableAudioExportChange = onEnableAudioExportChange,
      exportDirectoryUri = exportDirectoryUri,
      isExporting = exportingSongIds.isNotBlank(),
      downloadCacheSize = downloadCacheSize,
      highlightExport = highlightMatch?.contains("export") == true,
      onChangeExportDir = launchExportPicker,
      onCancelExports = { AudioExportService.cancelAll(context) },
      onClearDownloads = { activeClearDialog = StorageClearDialog.DOWNLOADS },
    )

    StreamingCacheSection(
      playerCacheAvailable = playerCache != null,
      playerCacheSize = playerCacheSize,
      maxSongCacheSize = maxSongCacheSize,
      onMaxSongCacheSizeChange = onMaxSongCacheSizeChange,
      onClearSongCache = { activeClearDialog = StorageClearDialog.SONG_CACHE },
      imageCacheAvailable = imageDiskCache != null,
      imageCacheSize = imageCacheSize,
      maxImageCacheSize = maxImageCacheSize,
      onMaxImageCacheSizeChange = onMaxImageCacheSizeChange,
      onClearImageCache = { activeClearDialog = StorageClearDialog.IMAGE_CACHE },
    )
  }
}

@Composable
private fun StorageBreakdownHeroCard(
  downloadCacheSize: Long,
  playerCacheSize: Long,
  imageCacheSize: Long,
) {
  val colors = SonanceStageTokens.colors
  val totalUsedBytes = downloadCacheSize + playerCacheSize + imageCacheSize

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(SonanceStageTokens.shapes.sleeve)
        .background(colors.tray)
        .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.sleeve)
        .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.Bottom,
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = stringResource(R.string.storage_total_used).uppercase(),
          style = SonanceStageTokens.type.microTag,
          color = colors.accent,
        )
        Text(
          text = formatFileSize(totalUsedBytes),
          style = SonanceStageTokens.type.stageDisplay,
          color = colors.inkPrimary,
        )
      }
      Text(
        text = stringResource(R.string.storage_offline_plus_cache),
        style = SonanceStageTokens.type.microTag,
        color = colors.inkMuted,
      )
    }

    Row(
      modifier =
        Modifier.fillMaxWidth()
          .height(10.dp)
          .clip(SonanceStageTokens.shapes.tag)
          .background(colors.sleeve)
          .border(1.dp, colors.border, SonanceStageTokens.shapes.tag),
      horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      if (totalUsedBytes > 0L) {
        UsageBarSegment(downloadCacheSize, totalUsedBytes, colors.accent)
        UsageBarSegment(playerCacheSize, totalUsedBytes, colors.secondary)
        UsageBarSegment(imageCacheSize, totalUsedBytes, colors.borderStrong)
      }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      StorageLegendDot(
        stringResource(R.string.storage_legend_downloads),
        formatFileSize(downloadCacheSize),
        colors.accent,
      )
      StorageLegendDot(
        stringResource(R.string.storage_legend_song_cache),
        formatFileSize(playerCacheSize),
        colors.secondary,
      )
      StorageLegendDot(
        stringResource(R.string.storage_legend_image_cache),
        formatFileSize(imageCacheSize),
        colors.borderStrong,
      )
    }
  }
}

@Composable
private fun RowScope.UsageBarSegment(
  bytes: Long,
  totalBytes: Long,
  color: Color,
) {
  if (bytes <= 0L || totalBytes <= 0L) return
  val weight = (bytes.toFloat() / totalBytes).coerceAtLeast(0.02f)
  Box(Modifier.weight(weight).fillMaxHeight().background(color))
}

@Composable
private fun DownloadsAndExportsSection(
  enableAudioExport: Boolean,
  onEnableAudioExportChange: (Boolean) -> Unit,
  exportDirectoryUri: String,
  isExporting: Boolean,
  downloadCacheSize: Long,
  highlightExport: Boolean,
  onChangeExportDir: () -> Unit,
  onCancelExports: () -> Unit,
  onClearDownloads: () -> Unit,
) {
  StageSettingsGroup(title = stringResource(R.string.storage_downloads_exports)) {
    StageSettingsToggleRow(
      iconRes = R.drawable.file_export,
      title = stringResource(R.string.enable_audio_export),
      subtitle = stringResource(R.string.enable_audio_export_desc),
      checked = enableAudioExport,
      onCheckedChange = onEnableAudioExportChange,
    )
    StageSettingsNavRow(
      iconRes = R.drawable.folder_managed,
      title = stringResource(R.string.export_directory),
      subtitle = exportDirectoryUri.ifBlank { stringResource(R.string.not_set) },
      valueBadge = stringResource(R.string.action_change),
      selected = highlightExport,
      onClick = onChangeExportDir,
    )
    if (isExporting) {
      StageActionSettingRow(
        iconRes = R.drawable.close,
        title = stringResource(R.string.cancel_exports),
        subtitle = stringResource(R.string.exporting),
        actionLabel = stringResource(R.string.action_cancel_short),
        tone = StageButtonTone.Danger,
        enabled = true,
        onClick = onCancelExports,
      )
    }
    StageActionSettingRow(
      iconRes = R.drawable.clear_all,
      title = stringResource(R.string.clear_all_downloads),
      subtitle = stringResource(R.string.storage_used_size, formatFileSize(downloadCacheSize)),
      actionLabel = stringResource(R.string.delete),
      tone = StageButtonTone.Danger,
      enabled = downloadCacheSize > 0L,
      onClick = onClearDownloads,
    )
  }
}

@Composable
private fun StreamingCacheSection(
  playerCacheAvailable: Boolean,
  playerCacheSize: Long,
  maxSongCacheSize: Int,
  onMaxSongCacheSizeChange: (Int) -> Unit,
  onClearSongCache: () -> Unit,
  imageCacheAvailable: Boolean,
  imageCacheSize: Long,
  maxImageCacheSize: Int,
  onMaxImageCacheSizeChange: (Int) -> Unit,
  onClearImageCache: () -> Unit,
) {
  StageSettingsGroup(title = stringResource(R.string.storage_cache_streaming)) {
    StageActionSettingRow(
      iconRes = R.drawable.cached,
      title = stringResource(R.string.song_cache),
      subtitle = stringResource(R.string.storage_used_size, formatFileSize(playerCacheSize)),
      actionLabel = stringResource(R.string.action_clean),
      tone = StageButtonTone.Secondary,
      enabled = playerCacheAvailable && playerCacheSize > 0L,
      onClick = onClearSongCache,
    )
    StageSettingsSliderRow(
      title = stringResource(R.string.storage_max_song_cache),
      valueText =
        if (maxSongCacheSize == 0) stringResource(R.string.storage_disabled_zero_mb)
        else "$maxSongCacheSize MB",
      value = maxSongCacheSize.coerceIn(0, 2048).toFloat(),
      valueRange = 0f..2048f,
      steps = 31,
      onValueChange = { onMaxSongCacheSizeChange((it / 64f).toInt() * 64) },
    )
    StageActionSettingRow(
      iconRes = R.drawable.image,
      title = stringResource(R.string.image_cache),
      subtitle = stringResource(R.string.storage_used_size, formatFileSize(imageCacheSize)),
      actionLabel = stringResource(R.string.action_clean),
      tone = StageButtonTone.Secondary,
      enabled = imageCacheAvailable && imageCacheSize > 0L,
      onClick = onClearImageCache,
    )
    StageSettingsSliderRow(
      title = stringResource(R.string.storage_max_image_cache),
      valueText =
        if (maxImageCacheSize == 0) stringResource(R.string.storage_disabled_zero_mb)
        else "$maxImageCacheSize MB",
      value = maxImageCacheSize.coerceIn(0, 512).toFloat(),
      valueRange = 0f..512f,
      steps = 15,
      onValueChange = { onMaxImageCacheSizeChange((it / 32f).toInt() * 32) },
    )
  }
}

@Composable
private fun StageActionSettingRow(
  iconRes: Int,
  title: String,
  subtitle: String,
  actionLabel: String,
  tone: StageButtonTone,
  enabled: Boolean,
  onClick: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  StageSurfaceRow(
    onClick = onClick,
    enabled = enabled,
  ) {
    Icon(
      painter = painterResource(iconRes),
      contentDescription = null,
      tint =
        when {
          !enabled -> colors.disabledInk
          tone == StageButtonTone.Danger -> colors.error
          else -> colors.accent
        },
      modifier = Modifier.size(20.dp),
    )
    Spacer(Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = SonanceStageTokens.type.labelStrong,
        color = if (enabled) colors.inkPrimary else colors.disabledInk,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = subtitle,
        style = SonanceStageTokens.type.caption,
        color = if (enabled) colors.inkSecondary else colors.disabledInk,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Spacer(Modifier.width(8.dp))
    StageActionButton(
      label = actionLabel,
      onClick = onClick,
      enabled = enabled,
      tone = tone,
    )
  }
}

@OptIn(ExperimentalCoilApi::class)
@Composable
private fun StorageClearConfirmDialog(
  dialog: StorageClearDialog?,
  playerCache: Cache?,
  imageDiskCache: DiskCache?,
  onDismiss: () -> Unit,
  onConfirmClearDownloads: () -> Unit,
  onConfirmClearSongCache: () -> Unit,
  onConfirmClearImageCache: () -> Unit,
) {
  when (dialog) {
    StorageClearDialog.DOWNLOADS ->
      ActionPromptDialog(
        title = stringResource(R.string.clear_all_downloads),
        onDismiss = onDismiss,
        onConfirm = onConfirmClearDownloads,
        onCancel = onDismiss,
        content = { Text(text = stringResource(R.string.clear_downloads_dialog)) },
      )
    StorageClearDialog.SONG_CACHE ->
      if (playerCache != null) {
        ActionPromptDialog(
          title = stringResource(R.string.clear_song_cache),
          onDismiss = onDismiss,
          onConfirm = onConfirmClearSongCache,
          onCancel = onDismiss,
          content = { Text(text = stringResource(R.string.clear_song_cache_dialog)) },
        )
      }
    StorageClearDialog.IMAGE_CACHE ->
      if (imageDiskCache != null) {
        ActionPromptDialog(
          title = stringResource(R.string.clear_image_cache),
          onDismiss = onDismiss,
          onConfirm = onConfirmClearImageCache,
          onCancel = onDismiss,
          content = { Text(text = stringResource(R.string.clear_image_cache_dialog)) },
        )
      }
    null -> Unit
  }
}

@Composable
private fun StorageLegendDot(label: String, sizeText: String, color: Color) {
  val colors = SonanceStageTokens.colors
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
    Column {
      Text(
        text = label,
        style = SonanceStageTokens.type.microTag,
        color = colors.inkMuted,
      )
      Text(
        text = sizeText,
        style = SonanceStageTokens.type.numericTabular.copy(fontWeight = FontWeight.SemiBold),
        color = colors.inkPrimary,
      )
    }
  }
}

@OptIn(ExperimentalCoilApi::class)
private suspend fun clearUnusedImageCache(
  context: Context,
  database: MusicDatabase,
  imageDiskCache: DiskCache,
) {
  val downloadedSongs = runCatching {
      database.downloadedSongsByNameAsc().first()
    }
    .getOrDefault(emptyList())
  val preservedHashes = buildSet {
    downloadedSongs.forEach { song ->
      song.thumbnailUrl?.let { add(it.encodeUtf8().sha256().hex()) }
      song.album?.thumbnailUrl?.let { add(it.encodeUtf8().sha256().hex()) }
    }
  }

  val cacheDir = imageDiskCache.directory.toFile()
  if (cacheDir.exists() && cacheDir.isDirectory) {
    cacheDir.listFiles()?.forEach { file ->
      if (file.isFile && !file.name.startsWith("journal")) {
        val isPreserved = preservedHashes.any { hash -> file.name.startsWith(hash) }
        if (!isPreserved) file.delete()
      }
    }
  }

  EXTRA_CACHE_DIRS.forEach { dirName ->
    val extraDir = File(context.cacheDir, dirName)
    if (extraDir.exists()) extraDir.deleteRecursively()
  }
}
