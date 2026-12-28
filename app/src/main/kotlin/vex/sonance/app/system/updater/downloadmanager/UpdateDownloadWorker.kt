package vex.sonance.app.system.updater.downloadmanager

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import vex.sonance.app.R
import vex.sonance.app.system.updater.clearDownloadedApks
import vex.sonance.app.system.updater.getDownloadedApksDir

class UpdateDownloadWorker(private val context: Context, workerParams: WorkerParameters) :
  CoroutineWorker(context, workerParams) {

  override suspend fun doWork(): Result =
    withContext(Dispatchers.IO) {
      val apkUrl = inputData.getString("apk_url") ?: return@withContext Result.failure()
      val version = inputData.getString("version") ?: "unknown"
      val fileSize = inputData.getString("file_size") ?: ""

      DownloadNotificationManager.initialize(context)

      if (!apkUrl.startsWith("https://", ignoreCase = true)) {
        Timber.tag("UpdateDownloadWorker")
          .e("Refusing to download update from insecure URL: %s", apkUrl)
        DownloadNotificationManager.showDownloadFailed(version, "Insecure update URL rejected")
        return@withContext Result.failure()
      }

      runCatching {
        val startingNotification =
          DownloadNotificationManager.getDownloadStartingNotification(version, fileSize)
        val foregroundInfo =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
              DownloadNotificationManager.NOTIFICATION_ID,
              startingNotification,
              ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
          } else {
            ForegroundInfo(DownloadNotificationManager.NOTIFICATION_ID, startingNotification)
          }
        setForeground(foregroundInfo)
      }

      var connection: HttpURLConnection? = null
      try {
        setProgress(workDataOf("progress" to 0f))
        connection = openApkConnection(apkUrl)

        if (connection.responseCode != HttpURLConnection.HTTP_OK) {
          DownloadNotificationManager.showDownloadFailed(
            version,
            context.getString(R.string.server_error, connection.responseCode),
          )
          if (connection.responseCode >= 500) {
            return@withContext Result.retry()
          }
          return@withContext Result.failure()
        }

        val fileLength = connection.contentLengthLong
        val inputStream = connection.inputStream

        setProgress(
          workDataOf(
            "progress" to if (fileLength > 0L) 0f else -1f,
            "downloaded_bytes" to 0L,
            "total_bytes" to if (fileLength > 0L) fileLength else -1L,
          )
        )

        clearDownloadedApks(context)
        val downloadDir = getDownloadedApksDir(context)
        if (!downloadDir.exists()) {
          downloadDir.mkdirs()
        }

        val isZip =
          apkUrl.contains("nightly.link", ignoreCase = true) ||
            apkUrl.endsWith(".zip", ignoreCase = true)
        val targetApkFile = File(downloadDir, "sonance.apk")
        val downloadFile =
          if (isZip) File(downloadDir, "sonance_temp.zip")
          else File(downloadDir, "sonance.apk.part")
        if (downloadFile.exists()) downloadFile.delete()

        FileOutputStream(downloadFile).use { outputStream ->
          inputStream.use { stream ->
            val buffer = ByteArray(8192)
            var bytesRead: Int
            var totalBytesRead = 0L
            var lastNotificationPercent = -1
            var lastNotificationTime = 0L
            var lastUiProgressTime = 0L
            val notificationManager =
              context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager

            while (stream.read(buffer).also { bytesRead = it } != -1) {
              if (isStopped) {
                downloadFile.delete()
                return@withContext Result.retry()
              }

              outputStream.write(buffer, 0, bytesRead)
              totalBytesRead += bytesRead

              val currentTime = System.currentTimeMillis()
              if (fileLength > 0L) {
                val exactFraction =
                  (totalBytesRead.toDouble() / fileLength.toDouble()).toFloat().coerceIn(0f, 1f)
                val percent = (exactFraction * 100f).roundToInt().coerceIn(0, 100)
                val isDone = totalBytesRead >= fileLength

                if (
                  percent > lastNotificationPercent &&
                    (currentTime - lastNotificationTime >= 350L || isDone)
                ) {
                  lastNotificationPercent = percent
                  lastNotificationTime = currentTime
                  runCatching {
                    val progressNotification =
                      DownloadNotificationManager.getDownloadProgressNotification(percent, version)
                    notificationManager.notify(
                      DownloadNotificationManager.NOTIFICATION_ID,
                      progressNotification,
                    )
                  }
                }

                if (currentTime - lastUiProgressTime >= 100L || isDone) {
                  lastUiProgressTime = currentTime
                  setProgress(
                    workDataOf(
                      "progress" to exactFraction,
                      "downloaded_bytes" to totalBytesRead,
                      "total_bytes" to fileLength,
                    )
                  )
                }
              } else if (currentTime - lastUiProgressTime >= 150L) {
                lastUiProgressTime = currentTime
                setProgress(
                  workDataOf(
                    "progress" to -1f,
                    "downloaded_bytes" to totalBytesRead,
                    "total_bytes" to -1L,
                  )
                )
              }
            }
            outputStream.flush()
          }
        }

        val finalFile =
          if (isZip) {
            if (targetApkFile.exists()) targetApkFile.delete()
            var extracted = false
            try {
              ZipInputStream(downloadFile.inputStream()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                  if (!entry.isDirectory && entry.name.endsWith(".apk", ignoreCase = true)) {
                    FileOutputStream(targetApkFile).use { fos -> zis.copyTo(fos) }
                    extracted = true
                    break
                  }
                  entry = zis.nextEntry
                }
              }
            } catch (e: Exception) {
              downloadFile.delete()
              DownloadNotificationManager.showDownloadFailed(
                version,
                e.message ?: "Failed to extract zip file",
              )
              return@withContext Result.failure()
            } finally {
              if (downloadFile.exists()) downloadFile.delete()
            }
            if (!extracted) {
              DownloadNotificationManager.showDownloadFailed(version, "Could not find APK in zip")
              return@withContext Result.failure()
            }
            targetApkFile
          } else {
            if (targetApkFile.exists()) targetApkFile.delete()
            if (!downloadFile.renameTo(targetApkFile)) {
              downloadFile.copyTo(targetApkFile, overwrite = true)
              downloadFile.delete()
            }
            targetApkFile
          }

        if (version.startsWith("nightly-r")) {
          val runNumber = version.removePrefix("nightly-r").toIntOrNull()
          if (runNumber != null) {
            val sharedPreferences =
              context.getSharedPreferences("update_settings", Context.MODE_PRIVATE)
            sharedPreferences.edit().putInt("last_installed_nightly_run", runNumber).apply()
          }
        }

        setProgress(workDataOf("progress" to 1f))
        DownloadNotificationManager.showDownloadComplete(version, finalFile.absolutePath)

        Result.success(workDataOf("file_path" to finalFile.absolutePath))
      } catch (e: IOException) {
        DownloadNotificationManager.showDownloadFailed(
          version,
          e.message ?: context.getString(R.string.download_failed),
        )
        return@withContext Result.retry()
      } catch (e: Exception) {
        DownloadNotificationManager.showDownloadFailed(
          version,
          e.message ?: context.getString(R.string.download_failed),
        )
        Result.failure()
      } finally {
        connection?.disconnect()
      }
    }

  private fun openApkConnection(initialUrl: String): HttpURLConnection {
    var currentUrl = initialUrl
    repeat(5) {
      if (!currentUrl.startsWith("https://", ignoreCase = true)) {
        throw IOException("Refusing non-HTTPS redirect: $currentUrl")
      }
      val conn =
        (URL(currentUrl).openConnection() as HttpURLConnection).apply {
          requestMethod = "GET"
          instanceFollowRedirects = false
          connectTimeout = 15_000
          readTimeout = 30_000
          setRequestProperty("User-Agent", "Sonance-Updater")
          setRequestProperty("Accept", "application/vnd.android.package-archive,application/octet-stream,*/*")
        }
      conn.connect()
      val code = conn.responseCode
      if (code in 300..399) {
        val location = conn.getHeaderField("Location")
        conn.disconnect()
        if (location.isNullOrBlank()) {
          throw IOException("Redirect without Location header ($code)")
        }
        currentUrl = URL(URL(currentUrl), location).toString()
      } else {
        return conn
      }
    }
    throw IOException("Too many redirects while downloading update")
  }
}
