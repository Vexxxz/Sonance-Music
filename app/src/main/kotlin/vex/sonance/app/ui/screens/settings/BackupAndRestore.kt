/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import timber.log.Timber
import vex.sonance.app.R
import vex.sonance.app.backup.AutoBackupManager
import vex.sonance.app.constants.AutoBackupDirectoryUriKey
import vex.sonance.app.constants.AutoBackupEnabledKey
import vex.sonance.app.constants.AutoBackupLastTimestampKey
import vex.sonance.app.db.entities.Song
import vex.sonance.app.ui.component.StageSettingsGroup
import vex.sonance.app.ui.component.StageSettingsNavRow
import vex.sonance.app.ui.component.StageSettingsScaffold
import vex.sonance.app.ui.menu.AddToPlaylistDialogOnline
import vex.sonance.app.ui.menu.CsvColumnMappingDialog
import vex.sonance.app.ui.menu.CsvImportProgressDialog
import vex.sonance.app.ui.menu.LoadingScreen
import vex.sonance.app.utils.launchSafely
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.viewmodels.BackupRestoreViewModel
import vex.sonance.app.viewmodels.ConvertedSongLog
import vex.sonance.app.viewmodels.CsvImportState

private val CSV_MIME_TYPES =
  arrayOf("text/csv", "text/comma-separated-values", "application/csv", "text/plain")
private val BACKUP_TIMESTAMP_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss")

/** Settings screen for local database backup, restoration, and M3U/CSV/Spotify playlist imports. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupAndRestore(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
  viewModel: BackupRestoreViewModel = hiltViewModel(),
  highlightKey: String? = null,
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val highlightMatch = highlightKey?.lowercase()

  var importedTitle by remember { mutableStateOf("") }
  val importedSongs = remember { mutableStateListOf<Song>() }
  var showChoosePlaylistDialogOnline by rememberSaveable { mutableStateOf(false) }
  var isProgressStarted by rememberSaveable { mutableStateOf(false) }
  var progressPercentage by rememberSaveable { mutableIntStateOf(0) }

  var csvImportState by remember { mutableStateOf<CsvImportState?>(null) }
  var showCsvColumnMapping by rememberSaveable { mutableStateOf(false) }
  var showCsvImportProgress by rememberSaveable { mutableStateOf(false) }
  var csvImportProgress by rememberSaveable { mutableIntStateOf(0) }
  val csvRecentLogs = remember { mutableStateListOf<ConvertedSongLog>() }
  var pendingCsvUri by remember { mutableStateOf<Uri?>(null) }

  val driveCoordinator = viewModel.driveSyncCoordinator
  val driveAccountState by driveCoordinator.accountState.collectAsState()
  val driveUiState by driveCoordinator.uiState.collectAsState()
  val (autoBackupEnabled, onAutoBackupEnabledChange) =
    rememberPreference(AutoBackupEnabledKey, defaultValue = true)
  val (autoBackupDirUri, onAutoBackupDirUriChange) =
    rememberPreference(AutoBackupDirectoryUriKey, defaultValue = "")
  val (autoBackupLastMs) = rememberPreference(AutoBackupLastTimestampKey, defaultValue = 0L)
  var pendingEnableAutoBackupAfterFolder by rememberSaveable { mutableStateOf(false) }

  val autoBackupFolderLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
      if (uri == null) {
        pendingEnableAutoBackupAfterFolder = false
        return@rememberLauncherForActivityResult
      }
      runCatching {
        context.contentResolver.takePersistableUriPermission(
          uri,
          Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
      }
        .onSuccess {
          val uriString = uri.toString()
          onAutoBackupDirUriChange(uriString)
          if (pendingEnableAutoBackupAfterFolder) {
            pendingEnableAutoBackupAfterFolder = false
            onAutoBackupEnabledChange(true)
            AutoBackupManager.scheduleWorker(context)
            coroutineScope.launch { viewModel.runAutoBackupNow(context, uriString) }
          }
        }
        .onFailure { error ->
          pendingEnableAutoBackupAfterFolder = false
          Timber.w(error, "Unable to persist auto backup folder permission")
          Toast.makeText(context, R.string.system_picker_unavailable, Toast.LENGTH_LONG).show()
        }
    }

  val autoFileUri =
    remember(autoBackupDirUri, autoBackupLastMs) {
      AutoBackupManager.findAutoBackupFileUri(context, autoBackupDirUri)
    }

  val backupLauncher =
    rememberLauncherForActivityResult(
      ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
      uri?.let { coroutineScope.launch { viewModel.backup(context, it) } }
    }

  val restoreLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      uri?.let { coroutineScope.launch { viewModel.restore(context, it) } }
    }

  val csvImportLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri == null) return@rememberLauncherForActivityResult
      pendingCsvUri = uri
      coroutineScope.launch {
        csvImportState = viewModel.previewCsvFile(context, uri)
        showCsvColumnMapping = true
      }
    }

  val m3uImportLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri == null) return@rememberLauncherForActivityResult
      coroutineScope.launch {
        val result = viewModel.loadM3UOnline(context, uri)
        importedSongs.clear()
        importedSongs.addAll(result)
        if (importedSongs.isNotEmpty()) {
          showChoosePlaylistDialogOnline = true
        }
      }
    }

  LaunchedEffect(progressPercentage, isProgressStarted) {
    if (!isProgressStarted || progressPercentage != 99) return@LaunchedEffect
    delay(10_000)
    if (progressPercentage == 99) {
      isProgressStarted = false
      progressPercentage = 0
    }
  }

  StageSettingsScaffold(
    kicker = stringResource(R.string.backup_section),
    title = stringResource(R.string.backup_restore),
    navController = navController,
  ) {
    GoogleDriveAutoBackupSection(
      accountState = driveAccountState,
      uiState = driveUiState,
      onSaveClientId = { driveCoordinator.setCustomClientId(it) },
      onSignInClick = { clientId -> driveCoordinator.beginSignIn(context, clientId) },
      onToggleAutoBackup = { enabled -> driveCoordinator.setDriveAutoBackupEnabled(enabled) },
      onSyncNowClick = { driveCoordinator.syncToDriveNow() },
      onRestoreClick = { driveCoordinator.restoreLatestFromDrive() },
      onSignOutClick = { driveCoordinator.signOut() },
      onDismissStatus = { driveCoordinator.clearStatusMessage() },
    )

    LocalAutoBackupSection(
      enabled = autoBackupEnabled,
      directoryUri = autoBackupDirUri,
      lastBackupMs = autoBackupLastMs,
      hasAutoFileReady = autoFileUri != null,
      onToggleEnabled = { enabled ->
        if (enabled) {
          if (AutoBackupManager.hasDirectoryAccess(context, autoBackupDirUri)) {
            onAutoBackupEnabledChange(true)
            AutoBackupManager.scheduleWorker(context)
            coroutineScope.launch { viewModel.runAutoBackupNow(context, autoBackupDirUri) }
          } else {
            pendingEnableAutoBackupAfterFolder = true
            autoBackupFolderLauncher.launchSafely(null, context)
          }
        } else {
          pendingEnableAutoBackupAfterFolder = false
          onAutoBackupEnabledChange(false)
          if (!driveAccountState.driveAutoBackupEnabled) {
            AutoBackupManager.cancelWorker(context)
          }
        }
      },
      onPickFolderClick = {
        pendingEnableAutoBackupAfterFolder = autoBackupEnabled
        autoBackupFolderLauncher.launchSafely(null, context)
      },
      onBackupNowClick = {
        coroutineScope.launch { viewModel.runAutoBackupNow(context, autoBackupDirUri) }
      },
      onRestoreAutoFileClick = {
        autoFileUri?.let { target -> coroutineScope.launch { viewModel.restore(context, target) } }
      },
    )

    BackupExportSection(
      highlightBackup = highlightMatch?.contains("backup") == true,
      onExportClick = {
        val fileName =
          "${context.getString(R.string.app_name)}_${LocalDateTime.now().format(BACKUP_TIMESTAMP_FORMAT)}.backup"
        backupLauncher.launchSafely(fileName, context)
      },
    )

    RestoreAndImportSection(
      highlightRestore = highlightMatch?.contains("restore") == true,
      onRestoreClick = {
        restoreLauncher.launchSafely(arrayOf("application/octet-stream"), context)
      },
      onImportM3uClick = { m3uImportLauncher.launchSafely(arrayOf("audio/*"), context) },
      onImportCsvClick = { csvImportLauncher.launchSafely(CSV_MIME_TYPES, context) },
    )
  }

  AddToPlaylistDialogOnline(
    isVisible = showChoosePlaylistDialogOnline,
    allowSyncing = false,
    initialTextFieldValue = importedTitle,
    songs = importedSongs,
    onDismiss = { showChoosePlaylistDialogOnline = false },
    onProgressStart = { isProgressStarted = it },
    onPercentageChange = { progressPercentage = it },
  )

  LoadingScreen(isVisible = isProgressStarted, value = progressPercentage)

  csvImportState?.let { state ->
    CsvColumnMappingDialog(
      isVisible = showCsvColumnMapping,
      csvState = state,
      onDismiss = {
        showCsvColumnMapping = false
        csvImportState = null
      },
      onConfirm = { mappingState ->
        showCsvColumnMapping = false
        csvImportState = mappingState
        val uri = pendingCsvUri ?: return@CsvColumnMappingDialog
        showCsvImportProgress = true
        coroutineScope.launch(Dispatchers.Default) {
          val result =
            viewModel.importPlaylistFromCsv(
              context,
              uri,
              mappingState,
              onProgress = { csvImportProgress = it },
              onLogUpdate = { logs ->
                csvRecentLogs.clear()
                csvRecentLogs.addAll(logs)
              },
            )
          importedSongs.clear()
          importedSongs.addAll(result)
          if (result.isNotEmpty()) {
            showCsvImportProgress = false
            csvImportProgress = 0
            csvRecentLogs.clear()
            showChoosePlaylistDialogOnline = true
          }
        }
      },
    )
  }

  CsvImportProgressDialog(
    isVisible = showCsvImportProgress,
    progress = csvImportProgress,
    recentLogs = csvRecentLogs.toList(),
    onDismiss = {},
  )
}

@Composable
private fun BackupExportSection(
  highlightBackup: Boolean,
  onExportClick: () -> Unit,
) {
  StageSettingsGroup(title = stringResource(R.string.backup_section)) {
    StageSettingsNavRow(
      iconRes = R.drawable.backup,
      title = stringResource(R.string.backup_save_local),
      subtitle = stringResource(R.string.backup_save_local_desc),
      valueBadge = stringResource(R.string.action_export),
      selected = highlightBackup,
      onClick = onExportClick,
    )
  }
}

@Composable
private fun RestoreAndImportSection(
  highlightRestore: Boolean,
  onRestoreClick: () -> Unit,
  onImportM3uClick: () -> Unit,
  onImportCsvClick: () -> Unit,
) {
  StageSettingsGroup(title = stringResource(R.string.restore_and_import)) {
    StageSettingsNavRow(
      iconRes = R.drawable.restore,
      title = stringResource(R.string.restore_from_backup),
      subtitle = stringResource(R.string.restore_from_backup_desc),
      valueBadge = stringResource(R.string.action_choose_file),
      selected = highlightRestore,
      onClick = onRestoreClick,
    )
    StageSettingsNavRow(
      iconRes = R.drawable.playlist_add,
      title = stringResource(R.string.import_m3u_playlist),
      subtitle = stringResource(R.string.import_m3u_playlist_desc),
      valueBadge = stringResource(R.string.action_choose_file),
      onClick = onImportM3uClick,
    )
    StageSettingsNavRow(
      iconRes = R.drawable.playlist_add,
      title = stringResource(R.string.import_csv_playlist),
      subtitle = stringResource(R.string.import_csv_playlist_desc),
      valueBadge = stringResource(R.string.action_choose_file),
      onClick = onImportCsvClick,
    )
  }
}
