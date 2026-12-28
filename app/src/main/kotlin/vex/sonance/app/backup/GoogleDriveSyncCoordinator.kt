package vex.sonance.app.backup

import android.content.Context
import android.net.Uri
import android.widget.Toast
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vex.sonance.app.R
import vex.sonance.app.db.MusicDatabase

sealed interface DriveSyncPrompt {
  data class Conflict(
    val local: LocalProgressSummary,
    val remote: GoogleDriveBackupSummary,
  ) : DriveSyncPrompt
}

data class DriveSyncUiState(
  val isBusy: Boolean = false,
  val busyLabel: String? = null,
  val statusMessage: String? = null,
  val isError: Boolean = false,
  val prompt: DriveSyncPrompt? = null,
)

/**
 * Orchestrates Google Drive sign-in completion, automatic restore when local storage is empty,
 * and conflict resolution when both local and cloud backups exist.
 */
@Singleton
class GoogleDriveSyncCoordinator
@Inject
constructor(
  @ApplicationContext private val appContext: Context,
  private val database: MusicDatabase,
  private val authStore: GoogleDriveAuthStore,
  private val driveClient: GoogleDriveSyncClient,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  val accountState: StateFlow<GoogleDriveAccountState> = authStore.state

  private val _uiState = MutableStateFlow(DriveSyncUiState())
  val uiState: StateFlow<DriveSyncUiState> = _uiState.asStateFlow()

  fun setCustomClientId(clientId: String) {
    authStore.setCustomClientId(clientId)
  }

  fun setDriveAutoBackupEnabled(enabled: Boolean) {
    authStore.setDriveAutoBackupEnabled(enabled)
    if (enabled) {
      AutoBackupManager.scheduleWorker(appContext)
    }
  }

  fun beginSignIn(activityContext: Context, clientIdOverride: String? = null) {
    val trimmedOverride = clientIdOverride?.trim()
    if (!trimmedOverride.isNullOrBlank()) {
      authStore.setCustomClientId(trimmedOverride)
    }
    scope.launch {
      _uiState.value =
        DriveSyncUiState(isBusy = true, busyLabel = "Membuka login Google di browser…")
      val launchResult =
        driveClient.launchSignIn(
          activityContext = activityContext,
          clientIdOverride = trimmedOverride,
          onLoopbackCallback = { callbackResult -> processAuthOutcome(callbackResult) },
        )
      when (launchResult) {
        is GoogleSignInLaunchResult.LaunchedExternalBrowser,
        is GoogleSignInLaunchResult.LoopbackWaiting -> Unit
        is GoogleSignInLaunchResult.Error -> {
          _uiState.value =
            DriveSyncUiState(
              isBusy = false,
              statusMessage = launchResult.message,
              isError = true,
            )
        }
      }
    }
  }

  fun isDriveRedirectUri(uri: Uri?): Boolean = driveClient.isDriveRedirectUri(uri)

  fun handleOAuthRedirect(uri: Uri) {
    scope.launch {
      _uiState.value = DriveSyncUiState(isBusy = true, busyLabel = "Menyambungkan Google Drive…")
      val result = driveClient.handleRedirectUri(uri)
      processAuthOutcome(result)
    }
  }

  fun cancelBusyWaitingIfUnfinished() {
    if (_uiState.value.isBusy && _uiState.value.prompt == null) {
      authStore.clearPendingAuth()
      _uiState.value = DriveSyncUiState()
    }
  }

  fun syncToDriveNow() {
    scope.launch {
      _uiState.value =
        DriveSyncUiState(isBusy = true, busyLabel = "Mengunggah cadangan ke Google Drive…")
      AutoBackupManager.scheduleWorker(appContext)
      val uploadResult =
        AutoBackupManager.syncToDriveNow(
          context = appContext,
          database = database,
          driveClient = driveClient,
          authStore = authStore,
        )
      _uiState.value =
        uploadResult.fold(
          onSuccess = {
            Toast.makeText(appContext, R.string.backup_create_success, Toast.LENGTH_SHORT).show()
            DriveSyncUiState(
              isBusy = false,
              statusMessage = "Cadangan Google Drive diperbarui",
              isError = false,
            )
          },
          onFailure = { error ->
            DriveSyncUiState(
              isBusy = false,
              statusMessage = error.message ?: "Gagal mengunggah ke Google Drive",
              isError = true,
            )
          },
        )
    }
  }

  fun restoreLatestFromDrive() {
    scope.launch {
      _uiState.value = DriveSyncUiState(isBusy = true, busyLabel = "Memeriksa Google Drive…")
      val remoteResult = driveClient.inspectRemoteBackup()
      val remote =
        remoteResult.getOrElse { err ->
          _uiState.value =
            DriveSyncUiState(
              isBusy = false,
              statusMessage = err.message ?: "Gagal memeriksa Google Drive",
              isError = true,
            )
          return@launch
        }
      if (remote == null) {
        _uiState.value =
          DriveSyncUiState(
            isBusy = false,
            statusMessage = "Belum ada file cadangan di Google Drive akun ini",
            isError = false,
          )
        return@launch
      }
      authStore.recordRemoteMetadata(
        fileId = remote.fileId,
        modifiedMs = remote.modifiedTimeMs,
        catName = remote.catName,
        catLevel = remote.catLevel,
        catXp = remote.catXp,
        syncedNow = false,
      )
      restoreFromDriveFile(remote.fileId)
    }
  }

  fun resolveConflictUseDrive() {
    val conflict = _uiState.value.prompt as? DriveSyncPrompt.Conflict ?: return
    scope.launch { restoreFromDriveFile(conflict.remote.fileId) }
  }

  fun resolveConflictUploadLocal() {
    _uiState.value = _uiState.value.copy(prompt = null)
    syncToDriveNow()
  }

  fun dismissPrompt() {
    _uiState.value = _uiState.value.copy(prompt = null)
  }

  fun clearStatusMessage() {
    _uiState.value = _uiState.value.copy(statusMessage = null, isError = false)
  }

  fun signOut() {
    authStore.signOut()
    _uiState.value = DriveSyncUiState(statusMessage = "Akun Google Drive diputuskan")
  }

  private suspend fun processAuthOutcome(result: Result<GoogleDriveBackupSummary?>) {
    result.onFailure { error ->
      _uiState.value =
        DriveSyncUiState(
          isBusy = false,
          statusMessage = error.message ?: "Login Google Drive gagal",
          isError = true,
        )
      return
    }

    AutoBackupManager.scheduleWorker(appContext)
    val remote = result.getOrNull()
    val local = AutoBackupManager.inspectLocalProgress(appContext, database)

    when {
      remote == null -> {
        _uiState.value =
          DriveSyncUiState(
            isBusy = true,
            busyLabel = "Membuat cadangan pertama ke Google Drive…",
          )
        val firstUpload =
          AutoBackupManager.syncToDriveNow(
            context = appContext,
            database = database,
            driveClient = driveClient,
            authStore = authStore,
          )
        _uiState.value =
          firstUpload.fold(
            onSuccess = {
              DriveSyncUiState(
                isBusy = false,
                statusMessage = "Login berhasil & cadangan awal tersimpan ke Google Drive",
              )
            },
            onFailure = { err ->
              DriveSyncUiState(
                isBusy = false,
                statusMessage = "Login berhasil, tapi gagal unggah awal: ${err.message}",
                isError = true,
              )
            },
          )
      }
      AutoBackupManager.shouldAutoRestoreOnSignIn(local, remote) -> {
        restoreFromDriveFile(remote.fileId)
      }
      AutoBackupManager.shouldPromptConflictOnSignIn(local, remote) -> {
        _uiState.value =
          DriveSyncUiState(
            isBusy = false,
            prompt = DriveSyncPrompt.Conflict(local = local, remote = remote),
          )
      }
      else -> {
        _uiState.value = DriveSyncUiState(isBusy = false)
      }
    }
  }

  private suspend fun restoreFromDriveFile(fileId: String) {
    _uiState.value =
      DriveSyncUiState(
        isBusy = true,
        busyLabel = "Mengunduh & memulihkan cadangan dari Google Drive…",
        prompt = null,
      )
    val tempZip =
      withContext(Dispatchers.IO) {
        File.createTempFile("drive_restore_", ".backup", appContext.cacheDir)
      }
    try {
      val downloadResult = driveClient.downloadBackupArchive(fileId, tempZip)
      val downloaded =
        downloadResult.getOrElse { error ->
          _uiState.value =
            DriveSyncUiState(
              isBusy = false,
              statusMessage = error.message ?: "Gagal mengunduh cadangan Drive",
              isError = true,
            )
          return
        }
      when (
        AutoBackupManager.restoreBackupArchive(
          context = appContext,
          database = database,
          uri = Uri.fromFile(downloaded),
        )
      ) {
        RestoreArchiveOutcome.SUCCESS_RESTARTING -> Unit
        RestoreArchiveOutcome.INCOMPATIBLE_VERSION -> {
          _uiState.value =
            DriveSyncUiState(
              isBusy = false,
              statusMessage = "Cadangan Drive berasal dari versi aplikasi yang lebih baru",
              isError = true,
            )
        }
        RestoreArchiveOutcome.FAILED -> {
          _uiState.value =
            DriveSyncUiState(
              isBusy = false,
              statusMessage = appContext.getString(R.string.restore_failed),
              isError = true,
            )
        }
      }
    } finally {
      tempZip.delete()
    }
  }
}
