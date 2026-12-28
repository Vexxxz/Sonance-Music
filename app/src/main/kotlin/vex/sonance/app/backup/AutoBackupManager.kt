package vex.sonance.app.backup

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.datastore.preferences.core.edit
import androidx.documentfile.provider.DocumentFile
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.io.File
import java.io.FileInputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import kotlin.system.exitProcess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import vex.sonance.app.MainActivity
import vex.sonance.app.R
import vex.sonance.app.buddy.DeskBuddyProgression
import vex.sonance.app.buddy.DeskBuddyState
import vex.sonance.app.constants.AutoBackupDirectoryUriKey
import vex.sonance.app.constants.AutoBackupEnabledKey
import vex.sonance.app.constants.AutoBackupLastTimestampKey
import vex.sonance.app.constants.DeskBuddyCatNameKey
import vex.sonance.app.constants.DeskBuddyListenMinutesKey
import vex.sonance.app.constants.DeskBuddyXpKey
import vex.sonance.app.db.InternalDatabase
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.extensions.div
import vex.sonance.app.extensions.tryOrNull
import vex.sonance.app.extensions.zipInputStream
import vex.sonance.app.extensions.zipOutputStream
import vex.sonance.app.playback.MusicService
import vex.sonance.app.playback.MusicService.Companion.PERSISTENT_QUEUE_FILE
import vex.sonance.app.utils.dataStore

data class LocalProgressSummary(
  val isEmpty: Boolean,
  val catName: String,
  val catLevel: Int,
  val catXp: Int,
  val songCount: Int,
  val playlistCount: Int,
)

enum class RestoreArchiveOutcome {
  SUCCESS_RESTARTING,
  INCOMPATIBLE_VERSION,
  FAILED,
}

/**
 * Coordinates automatic backups (local external folder and Google Drive `appDataFolder`) and
 * shared archive creation/restoration for preferences and Room database state.
 */
object AutoBackupManager {
  const val AUTO_BACKUP_FILENAME = "sonance_auto_backup.backup"
  const val AUTO_BACKUP_FILENAME_PREFIX = "sonance_auto_backup"
  const val DEFAULT_PUBLIC_SUBDIR = "Documents/Sonance"
  const val DEFAULT_PUBLIC_FOLDER_LABEL = "Internal/Documents/Sonance"
  const val DEFAULT_APP_FOLDER_LABEL = "App Data/Backups"
  const val SETTINGS_FILENAME = "settings.preferences_pb"
  const val MIN_BACKGROUND_INTERVAL_MS = 2 * 60 * 1000L
  private const val WORKER_NAME = "sonance_auto_backup_periodic"

  private val writeMutex = Mutex()

  suspend fun inspectLocalProgress(
    context: Context,
    database: MusicDatabase,
  ): LocalProgressSummary =
    withContext(Dispatchers.IO) {
      val prefs = runCatching { context.dataStore.data.first() }.getOrNull()
      val xp = (prefs?.get(DeskBuddyXpKey) ?: 0).coerceAtLeast(0)
      val listenMinutes = (prefs?.get(DeskBuddyListenMinutesKey) ?: 0).coerceAtLeast(0)
      val catName =
        prefs?.get(DeskBuddyCatNameKey)?.trim()?.takeIf { it.isNotEmpty() }
          ?: DeskBuddyState.DEFAULT_CAT_NAME
      val catLevel = DeskBuddyProgression.levelForXp(xp)
      val songCount = runCatching { database.songsByCreateDateAsc().first().size }.getOrDefault(0)
      val playlistCount =
        runCatching { database.playlistsByCreateDateAsc().first().size }.getOrDefault(0)

      val isEmpty = xp == 0 && listenMinutes == 0 && songCount == 0 && playlistCount == 0
      LocalProgressSummary(
        isEmpty = isEmpty,
        catName = catName,
        catLevel = catLevel,
        catXp = xp,
        songCount = songCount,
        playlistCount = playlistCount,
      )
    }

  suspend fun collectDriveMetadata(context: Context): DriveBackupMetadata {
    val prefs = runCatching { context.dataStore.data.first() }.getOrNull()
    val xp = (prefs?.get(DeskBuddyXpKey) ?: 0).coerceAtLeast(0)
    val catName =
      prefs?.get(DeskBuddyCatNameKey)?.trim()?.takeIf { it.isNotEmpty() }
        ?: DeskBuddyState.DEFAULT_CAT_NAME
    return DriveBackupMetadata(
      catName = catName,
      catLevel = DeskBuddyProgression.levelForXp(xp),
      catXp = xp,
      deviceTimeMs = System.currentTimeMillis(),
    )
  }

  suspend fun writeBackupArchive(
    context: Context,
    database: MusicDatabase,
    outputStream: OutputStream,
  ) {
    outputStream.buffered().zipOutputStream().use { zipOut ->
      val settingsFile = context.filesDir / "datastore" / SETTINGS_FILENAME
      if (settingsFile.isFile) {
        settingsFile.inputStream().buffered().use { inputStream ->
          zipOut.putNextEntry(ZipEntry(SETTINGS_FILENAME))
          inputStream.copyTo(zipOut)
        }
      }
      database.checkpoint()
      FileInputStream(database.openHelper.writableDatabase.path).use { inputStream ->
        zipOut.putNextEntry(ZipEntry(InternalDatabase.DB_NAME))
        inputStream.copyTo(zipOut)
      }
    }
  }

  suspend fun restoreBackupArchive(
    context: Context,
    database: MusicDatabase,
    uri: Uri,
  ): RestoreArchiveOutcome =
    withContext(Dispatchers.IO) {
      val result =
        runCatching {
          Timber.tag("RESTORE").i("Starting restore from URI: $uri")
          var foundAny = false
          context.applicationContext.contentResolver.openInputStream(uri)?.use { raw ->
            raw.zipInputStream().use { inputStream ->
              var entry = tryOrNull { inputStream.nextEntry }
              while (entry != null) {
                when (entry.name) {
                  SETTINGS_FILENAME -> {
                    foundAny = true
                    val settingsTarget = context.filesDir / "datastore" / SETTINGS_FILENAME
                    settingsTarget.parentFile?.mkdirs()
                    settingsTarget.outputStream().use { outputStream ->
                      inputStream.copyTo(outputStream)
                    }
                    File(context.filesDir, "clear_export_state").createNewFile()
                  }
                  InternalDatabase.DB_NAME -> {
                    foundAny = true
                    val tempFile = File(context.cacheDir, "temp_restore.db")
                    tempFile.outputStream().use { outputStream -> inputStream.copyTo(outputStream) }

                    var backupVersion = 0
                    runCatching {
                      RandomAccessFile(tempFile, "r").use { raf ->
                        raf.seek(60)
                        backupVersion = raf.readInt()
                      }
                    }

                    val currentVersion = database.openHelper.writableDatabase.version
                    if (backupVersion > currentVersion) {
                      tempFile.delete()
                      return@withContext RestoreArchiveOutcome.INCOMPATIBLE_VERSION
                    }

                    try {
                      val dbPath = database.openHelper.writableDatabase.path
                      database.checkpoint()
                      database.close()

                      val dbFile = File(dbPath)
                      File(dbPath + "-wal").takeIf { it.exists() }?.delete()
                      File(dbPath + "-shm").takeIf { it.exists() }?.delete()
                      tempFile.copyTo(dbFile, overwrite = true)
                      tempFile.delete()
                    } catch (e: Exception) {
                      tempFile.delete()
                      throw e
                    }
                  }
                }
                entry = tryOrNull { inputStream.nextEntry }
              }
            }
          } ?: error("Could not open backup input stream")

          if (!foundAny) error("Archive contained no expected Sonance backup entries")

          withContext(Dispatchers.Main) {
            context.stopService(Intent(context, MusicService::class.java))
            context.filesDir.resolve(PERSISTENT_QUEUE_FILE).delete()
            val restartIntent =
              Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
              }
            context.startActivity(restartIntent)
            exitProcess(0)
          }
          RestoreArchiveOutcome.SUCCESS_RESTARTING
        }

      result.getOrElse { e ->
        Timber.e(e, "Restore backup failed")
        RestoreArchiveOutcome.FAILED
      }
    }

  fun isUsingDefaultLocation(directoryUriString: String): Boolean = directoryUriString.isBlank()

  fun hasDirectoryAccess(context: Context, directoryUriString: String): Boolean {
    if (isUsingDefaultLocation(directoryUriString)) return true
    val uri = runCatching { Uri.parse(directoryUriString) }.getOrNull() ?: return false
    return if (uri.scheme.equals("file", ignoreCase = true)) {
      val path = uri.path ?: return false
      val dir = File(path)
      dir.exists() && dir.isDirectory && dir.canWrite()
    } else {
      val hasPersistedGrant = hasPersistedTreeWriteGrant(context, uri)
      val treeDir = DocumentFile.fromTreeUri(context, uri)
      hasPersistedGrant && treeDir != null && treeDir.exists() && treeDir.canWrite()
    }
  }

  fun findAutoBackupFileUri(context: Context, directoryUriString: String): Uri? {
    if (isUsingDefaultLocation(directoryUriString)) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        findDefaultMediaStoreBackupUri(context)?.let { return it }
      }
      val appBackupFile = File(defaultAppBackupDir(context), AUTO_BACKUP_FILENAME)
      return appBackupFile.takeIf { it.isFile && it.length() > 0L }?.let { Uri.fromFile(it) }
    }
    val uri = runCatching { Uri.parse(directoryUriString) }.getOrNull() ?: return null
    return if (uri.scheme.equals("file", ignoreCase = true)) {
      val file = File(uri.path ?: return null, AUTO_BACKUP_FILENAME)
      file.takeIf { it.isFile && it.length() > 0L }?.let { Uri.fromFile(it) }
    } else {
      val treeDir = DocumentFile.fromTreeUri(context, uri) ?: return null
      treeDir.findFile(AUTO_BACKUP_FILENAME)?.takeIf { it.isFile && it.length() > 0L }?.uri
    }
  }

  suspend fun performAutoBackup(
    context: Context,
    database: MusicDatabase,
    directoryUriString: String,
  ): Boolean =
    writeMutex.withLock {
      withContext(Dispatchers.IO) {
        if (!hasDirectoryAccess(context, directoryUriString)) return@withContext false

        val stagedFile = File.createTempFile("auto_backup_", ".tmp", context.cacheDir)
        try {
          stagedFile.outputStream().use { out ->
            writeBackupArchive(context = context, database = database, outputStream = out)
          }
          if (stagedFile.length() <= 0L) return@withContext false

          val copied =
            if (isUsingDefaultLocation(directoryUriString)) {
              writeToDefaultLocation(context, stagedFile)
            } else {
              val targetUri = Uri.parse(directoryUriString)
              if (targetUri.scheme.equals("file", ignoreCase = true)) {
                writeToFileDirectory(File(targetUri.path ?: return@withContext false), stagedFile)
              } else {
                writeToSafDirectory(context, targetUri, stagedFile)
              }
            }
          if (copied) {
            context.dataStore.edit { prefs ->
              prefs[AutoBackupLastTimestampKey] = System.currentTimeMillis()
            }
          }
          copied
        } catch (e: Exception) {
          Timber.w(e, "Local auto backup failed")
          false
        } finally {
          stagedFile.delete()
        }
      }
    }

  suspend fun syncToDriveNow(
    context: Context,
    database: MusicDatabase,
    driveClient: GoogleDriveSyncClient,
    authStore: GoogleDriveAuthStore,
  ): Result<GoogleDriveBackupSummary> =
    writeMutex.withLock {
      withContext(Dispatchers.IO) {
        if (!authStore.state.value.isSignedIn) {
          return@withContext Result.failure(IllegalStateException("Belum login Google"))
        }
        val stagedFile = File.createTempFile("drive_backup_", ".tmp", context.cacheDir)
        try {
          stagedFile.outputStream().use { out ->
            writeBackupArchive(context = context, database = database, outputStream = out)
          }
          if (stagedFile.length() <= 0L) {
            return@withContext Result.failure(IllegalStateException("Arsip cadangan kosong"))
          }
          val metadata = collectDriveMetadata(context)
          driveClient.uploadBackupArchive(stagedFile, metadata)
        } finally {
          stagedFile.delete()
        }
      }
    }

  suspend fun backupIfDue(
    context: Context,
    database: MusicDatabase,
    driveClient: GoogleDriveSyncClient? = null,
    authStore: GoogleDriveAuthStore? = null,
  ): Boolean {
    val nowMs = System.currentTimeMillis()
    var anySuccess = false

    val prefs = runCatching { context.dataStore.data.first() }.getOrNull()
    val localEnabled = prefs?.get(AutoBackupEnabledKey) ?: true
    val localDir = prefs?.get(AutoBackupDirectoryUriKey).orEmpty()
    val lastLocalMs = prefs?.get(AutoBackupLastTimestampKey) ?: 0L
    val driveState = authStore?.state?.value
    val driveDue =
      driveClient != null &&
        driveState != null &&
        driveState.isSignedIn &&
        driveState.driveAutoBackupEnabled &&
        !driveState.needsReauth &&
        shouldRunAutoBackup(driveState.lastDriveSyncMs, nowMs)
    val localDue = localEnabled && shouldRunAutoBackup(lastLocalMs, nowMs)

    if (!localDue && !driveDue) return false

    // Skip background overwrite if local app data is completely empty.
    val localProgress = inspectLocalProgress(context, database)
    if (localProgress.isEmpty) return false

    if (localDue) {
      if (performAutoBackup(context = context, database = database, directoryUriString = localDir)) {
        anySuccess = true
      }
    }

    if (driveDue && driveClient != null && authStore != null) {
      if (syncToDriveNow(context, database, driveClient, authStore).isSuccess) {
        anySuccess = true
      }
    }

    return anySuccess
  }

  fun scheduleWorker(context: Context) {
    val constraints = Constraints.Builder().setRequiresBatteryNotLow(true).build()
    val request =
      PeriodicWorkRequestBuilder<AutoBackupWorker>(12, TimeUnit.HOURS)
        .setConstraints(constraints)
        .build()
    WorkManager.getInstance(context)
      .enqueueUniquePeriodicWork(WORKER_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
  }

  fun cancelWorker(context: Context) {
    WorkManager.getInstance(context).cancelUniqueWork(WORKER_NAME)
  }

  fun shouldRunAutoBackup(
    lastTimestampMs: Long,
    nowMs: Long,
    minIntervalMs: Long = MIN_BACKGROUND_INTERVAL_MS,
  ): Boolean {
    if (lastTimestampMs <= 0L) return true
    return (nowMs - lastTimestampMs) >= minIntervalMs
  }

  fun shouldPromptConflictOnSignIn(
    local: LocalProgressSummary,
    remote: GoogleDriveBackupSummary?,
  ): Boolean = !local.isEmpty && remote != null

  fun shouldAutoRestoreOnSignIn(
    local: LocalProgressSummary,
    remote: GoogleDriveBackupSummary?,
  ): Boolean = local.isEmpty && remote != null

  fun formatEffectiveFolderLabel(
    directoryUri: String,
    sdkInt: Int = Build.VERSION.SDK_INT,
  ): String {
    if (directoryUri.isNotBlank()) return formatReadableFolderLabel(directoryUri)
    return if (sdkInt >= Build.VERSION_CODES.Q) {
      DEFAULT_PUBLIC_FOLDER_LABEL
    } else {
      DEFAULT_APP_FOLDER_LABEL
    }
  }

  fun formatReadableFolderLabel(directoryUri: String): String {
    if (directoryUri.isBlank()) return ""
    if (directoryUri.startsWith("file://")) {
      return directoryUri.removePrefix("file://")
    }
    val marker = "/tree/"
    val treeIdx = directoryUri.indexOf(marker)
    if (treeIdx >= 0) {
      val rawTreeId = directoryUri.substring(treeIdx + marker.length).substringBefore('/')
      val decoded =
        runCatching { URLDecoder.decode(rawTreeId, StandardCharsets.UTF_8.name()) }
          .getOrDefault(rawTreeId)
      return when {
        decoded.startsWith("primary:") -> {
          val rel = decoded.removePrefix("primary:").trim('/')
          if (rel.isEmpty()) "Internal Storage" else "Internal/$rel"
        }
        decoded.contains(':') -> {
          val volume = decoded.substringBefore(':')
          val rel = decoded.substringAfter(':').trim('/')
          if (rel.isEmpty()) volume else "$volume/$rel"
        }
        else -> decoded
      }
    }
    return directoryUri
  }

  private fun defaultAppBackupDir(context: Context): File =
    File(context.getExternalFilesDir(null) ?: context.filesDir, "Backups")

  private fun writeToDefaultLocation(context: Context, stagedFile: File): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && writeToDefaultMediaStore(context, stagedFile)) {
      return true
    }
    return writeToFileDirectory(defaultAppBackupDir(context), stagedFile)
  }

  private fun findDefaultMediaStoreBackupUri(context: Context): Uri? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
    val collectionUri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    val projection =
      arrayOf(
        MediaStore.MediaColumns._ID,
        MediaStore.MediaColumns.DISPLAY_NAME,
      )
    val selection =
      "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ? AND ${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ? AND ${MediaStore.MediaColumns.SIZE} > 0"
    val selectionArgs = arrayOf("$DEFAULT_PUBLIC_SUBDIR%", "$AUTO_BACKUP_FILENAME_PREFIX%")
    val sortOrder = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
    return runCatching {
      context.contentResolver.query(collectionUri, projection, selection, selectionArgs, sortOrder)
        ?.use { cursor ->
          if (!cursor.moveToFirst()) return@use null
          val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID))
          ContentUris.withAppendedId(collectionUri, id)
        }
    }
      .getOrNull()
  }

  private fun writeToDefaultMediaStore(context: Context, stagedFile: File): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
    val resolver = context.contentResolver
    val existingUri = findDefaultMediaStoreBackupUri(context)
    if (existingUri != null) {
      val updated =
        runCatching {
          resolver.openOutputStream(existingUri, "wt")?.use { out ->
            stagedFile.inputStream().use { input -> input.copyTo(out) }
          } ?: return@runCatching false
          true
        }
          .getOrDefault(false)
      if (updated) return true
    }

    val collectionUri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    val values =
      ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, AUTO_BACKUP_FILENAME)
        put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
        put(MediaStore.MediaColumns.RELATIVE_PATH, DEFAULT_PUBLIC_SUBDIR)
        put(MediaStore.MediaColumns.IS_PENDING, 1)
      }
    val itemUri = runCatching { resolver.insert(collectionUri, values) }.getOrNull() ?: return false
    return try {
      resolver.openOutputStream(itemUri, "w")?.use { out ->
        stagedFile.inputStream().use { input -> input.copyTo(out) }
      } ?: error("Null output stream for MediaStore backup")
      val clearPending =
        ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
      resolver.update(itemUri, clearPending, null, null)
      true
    } catch (e: Exception) {
      Timber.w(e, "MediaStore backup write failed")
      runCatching { resolver.delete(itemUri, null, null) }
      false
    }
  }

  private fun hasPersistedTreeWriteGrant(context: Context, targetUri: Uri): Boolean {
    val targetDocId = runCatching { DocumentsContract.getTreeDocumentId(targetUri) }.getOrNull()
    return context.contentResolver.persistedUriPermissions.any { perm ->
      if (!perm.isReadPermission || !perm.isWritePermission) return@any false
      perm.uri == targetUri ||
        (targetDocId != null &&
          runCatching { DocumentsContract.getTreeDocumentId(perm.uri) }.getOrNull() == targetDocId)
    }
  }

  private fun writeToFileDirectory(folder: File, stagedFile: File): Boolean {
    if (!folder.exists() && !folder.mkdirs()) return false
    val dest = File(folder, AUTO_BACKUP_FILENAME)
    stagedFile.inputStream().use { input ->
      dest.outputStream().use { output -> input.copyTo(output) }
    }
    return dest.isFile && dest.length() > 0L
  }

  private fun writeToSafDirectory(context: Context, treeUri: Uri, stagedFile: File): Boolean {
    val dir = DocumentFile.fromTreeUri(context, treeUri) ?: return false
    val existing = dir.findFile(AUTO_BACKUP_FILENAME)
    val targetDoc =
      if (existing != null && existing.isFile) {
        val truncated =
          runCatching {
            val stream =
              context.contentResolver.openOutputStream(existing.uri, "wt")
                ?: return@runCatching false
            stream.use { output -> stagedFile.inputStream().use { input -> input.copyTo(output) } }
            true
          }
            .getOrDefault(false)
        if (truncated) return true
        existing.delete()
        dir.createFile("application/octet-stream", AUTO_BACKUP_FILENAME) ?: return false
      } else {
        dir.createFile("application/octet-stream", AUTO_BACKUP_FILENAME) ?: return false
      }

    val output = context.contentResolver.openOutputStream(targetDoc.uri, "w") ?: return false
    output.use { out -> stagedFile.inputStream().use { input -> input.copyTo(out) } }
    return true
  }
}

class AutoBackupWorker(appContext: Context, workerParams: WorkerParameters) :
  CoroutineWorker(appContext, workerParams) {

  @EntryPoint
  @InstallIn(SingletonComponent::class)
  interface Dependencies {
    fun database(): MusicDatabase

    fun driveClient(): GoogleDriveSyncClient

    fun driveAuthStore(): GoogleDriveAuthStore
  }

  override suspend fun doWork(): Result {
    val deps = EntryPointAccessors.fromApplication(applicationContext, Dependencies::class.java)
    AutoBackupManager.backupIfDue(
      context = applicationContext,
      database = deps.database(),
      driveClient = deps.driveClient(),
      authStore = deps.driveAuthStore(),
    )
    return Result.success()
  }
}
