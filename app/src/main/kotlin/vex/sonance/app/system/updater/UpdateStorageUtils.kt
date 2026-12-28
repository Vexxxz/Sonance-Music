package vex.sonance.app.system.updater

import android.content.Context
import android.content.pm.PackageManager
import android.os.Environment
import androidx.core.content.pm.PackageInfoCompat
import androidx.work.WorkManager
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vex.sonance.app.BuildConfig
import vex.sonance.app.system.updater.downloadmanager.DownloadNotificationManager

private const val UPDATES_CACHE_SUBDIR = "updates"
private const val LEGACY_UPDATES_SUBDIR = "echo_updates"
private const val PREFS_UPDATE_STORAGE = "update_storage_state"
private const val KEY_LAST_APP_VERSION_CODE = "last_installed_version_code"
private const val TEMP_ARCHIVE_MAX_AGE_MS = 2L * 60L * 60L * 1000L

fun getDownloadedApksDir(context: Context): File = File(context.cacheDir, UPDATES_CACHE_SUBDIR)

private fun getLegacyDownloadedApksDir(context: Context): File? =
  context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.let {
    File(it, LEGACY_UPDATES_SUBDIR)
  }

private fun allUpdateDirectories(context: Context): List<File> =
  listOfNotNull(getDownloadedApksDir(context), getLegacyDownloadedApksDir(context))

fun getDownloadedApkCount(context: Context): Int =
  allUpdateDirectories(context)
    .filter { it.exists() && it.isDirectory }
    .sumOf { dir ->
      dir.listFiles { file -> file.isFile && file.name.endsWith(".apk", ignoreCase = true) }?.size
        ?: 0
    }

/** Deletes all downloaded update APKs and partial archives from both cache and legacy folders. */
fun clearDownloadedApks(context: Context): Boolean {
  var allDeleted = true
  allUpdateDirectories(context).forEach { dir ->
    if (dir.exists() && dir.isDirectory) {
      dir.listFiles()?.forEach { file ->
        val isUpdateArtifact =
          file.isFile &&
            (file.name.endsWith(".apk", ignoreCase = true) ||
              file.name.endsWith(".apk.part", ignoreCase = true) ||
              file.name.endsWith(".zip", ignoreCase = true))
        if (isUpdateArtifact && !file.delete()) {
          allDeleted = false
        }
      }
      if (dir.listFiles().isNullOrEmpty()) {
        dir.delete()
      }
    }
  }
  return allDeleted
}

fun autoClearOldApks(context: Context) {
  val oneDayAgo = System.currentTimeMillis() - (24 * 60 * 60 * 1000)
  allUpdateDirectories(context).forEach { dir ->
    if (!dir.exists() || !dir.isDirectory) return@forEach
    dir
      .listFiles { file ->
        file.isFile &&
          file.name.endsWith(".apk", ignoreCase = true) &&
          file.lastModified() < oneDayAgo
      }
      ?.forEach { it.delete() }
  }
}

/**
 * Returns [candidatePath] (or the active update APK in cache) ONLY if it is a valid package whose
 * `versionCode` is strictly newer than the currently installed [BuildConfig.VERSION_CODE]. If the
 * APK is already installed, corrupt, or outdated, deletes leftover update files, cancels stale
 * install notifications, and prunes finished WorkManager state so UI resets cleanly.
 */
fun resolvePendingUpdateApk(context: Context, candidatePath: String? = null): File? {
  val appContext = context.applicationContext ?: context
  val candidate =
    candidatePath
      ?.takeIf { it.isNotBlank() }
      ?.let(::File)
      ?.takeIf { it.exists() && it.isFile && it.length() > 0L }
      ?: findLatestApkFile(appContext)

  if (candidate == null) {
    cleanupTransientPartials(appContext)
    return null
  }

  val pkgInfo =
    runCatching {
        @Suppress("DEPRECATION")
        appContext.packageManager.getPackageArchiveInfo(
          candidate.absolutePath,
          PackageManager.GET_ACTIVITIES,
        )
      }
      .getOrNull()
      ?: runCatching {
        @Suppress("DEPRECATION")
        appContext.packageManager.getPackageArchiveInfo(candidate.absolutePath, 0)
      }
      .getOrNull()

  val isCompatiblePackage =
    pkgInfo != null &&
      (pkgInfo.packageName == appContext.packageName || BuildConfig.DEBUG)
  val archiveVersionCode = pkgInfo?.let { PackageInfoCompat.getLongVersionCode(it) } ?: -1L
  val isStrictlyNewer = isCompatiblePackage && archiveVersionCode > BuildConfig.VERSION_CODE.toLong()

  if (isStrictlyNewer) {
    removeOtherUpdateArtifacts(appContext, preserve = candidate)
    cleanupTransientPartials(appContext, preserve = candidate)
    return candidate
  }

  // Already installed (archiveVersionCode <= BuildConfig.VERSION_CODE) or invalid/foreign APK:
  // reclaim disk space immediately and clear stale WorkManager + notification state.
  clearDownloadedApks(appContext)
  runCatching { DownloadNotificationManager.cancelNotification() }
  runCatching { WorkManager.getInstance(appContext).pruneWork() }
  return null
}

suspend fun resolvePendingUpdateApkSuspend(
  context: Context,
  candidatePath: String? = null,
): File? = withContext(Dispatchers.IO) { resolvePendingUpdateApk(context, candidatePath) }

/**
 * Startup maintenance helper: detects when the app itself was updated (`versionCode` changed)
 * and replaces/removes all leftover update APKs, legacy `echo_updates`, and stale artifacts so
 * update files never duplicate across versions. Returns `true` if running first launch after an
 * app version bump.
 */
fun cleanupInstalledOrStaleUpdates(context: Context): Boolean {
  val appContext = context.applicationContext ?: context
  val prefs = appContext.getSharedPreferences(PREFS_UPDATE_STORAGE, Context.MODE_PRIVATE)
  val previousVersionCode = prefs.getInt(KEY_LAST_APP_VERSION_CODE, -1)
  val upgraded = previousVersionCode != BuildConfig.VERSION_CODE

  if (upgraded) {
    clearDownloadedApks(appContext)
    runCatching { DownloadNotificationManager.cancelNotification() }
    runCatching { WorkManager.getInstance(appContext).pruneWork() }
    prefs.edit().putInt(KEY_LAST_APP_VERSION_CODE, BuildConfig.VERSION_CODE).apply()
  } else {
    resolvePendingUpdateApk(appContext, candidatePath = null)
  }

  getLegacyDownloadedApksDir(appContext)?.let { legacyDir ->
    if (legacyDir.exists() && legacyDir.isDirectory) {
      if (upgraded || resolvePendingUpdateApk(appContext) == null) {
        legacyDir.deleteRecursively()
      }
    }
  }
  appContext.cacheDir
    .listFiles { file -> file.isFile && file.name.endsWith(".apk", ignoreCase = true) }
    ?.forEach { it.delete() }
  appContext.filesDir
    .listFiles { file -> file.isFile && file.name.endsWith(".apk", ignoreCase = true) }
    ?.forEach { it.delete() }
  return upgraded
}

private fun removeOtherUpdateArtifacts(context: Context, preserve: File) {
  allUpdateDirectories(context).forEach { dir ->
    if (!dir.exists() || !dir.isDirectory) return@forEach
    dir.listFiles()?.forEach { file ->
      if (
        file.isFile &&
          file.absolutePath != preserve.absolutePath &&
          file.name.endsWith(".apk", ignoreCase = true)
      ) {
        file.delete()
      }
    }
  }
}

private fun findLatestApkFile(context: Context): File? =
  allUpdateDirectories(context)
    .asSequence()
    .filter { it.exists() && it.isDirectory }
    .flatMap { dir ->
      dir
        .listFiles { file ->
          file.isFile && file.name.endsWith(".apk", ignoreCase = true) && file.length() > 0L
        }
        ?.asSequence() ?: emptySequence()
    }
    .maxByOrNull { it.lastModified() }

private fun cleanupTransientPartials(context: Context, preserve: File? = null) {
  val cutoffMs = System.currentTimeMillis() - TEMP_ARCHIVE_MAX_AGE_MS
  allUpdateDirectories(context).forEach { dir ->
    if (!dir.exists() || !dir.isDirectory) return@forEach
    dir.listFiles()?.forEach { file ->
      if (preserve != null && file.absolutePath == preserve.absolutePath) return@forEach
      val isTemp =
        file.name.endsWith(".apk.part", ignoreCase = true) ||
          file.name.endsWith(".zip", ignoreCase = true)
      if (file.isFile && isTemp && file.lastModified() in 1 until cutoffMs) {
        file.delete()
      }
    }
  }
}
