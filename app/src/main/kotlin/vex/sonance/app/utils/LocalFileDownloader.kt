package vex.sonance.app.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody
import timber.log.Timber

/** Downloads audio/media URLs into a user-selected SAF directory with progress notifications. */
object LocalFileDownloader {
  private val client = OkHttpClient()
  private const val CHANNEL_ID = "local_downloads"

  suspend fun download(
    context: Context,
    url: String,
    destinationDirUriString: String,
    fileName: String,
    mimeType: String,
    userAgent: String? = null,
  ) =
    withContext(Dispatchers.IO) {
      val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      ensureNotificationChannel(notificationManager)
      val notificationId = fileName.hashCode()

      try {
        val dir = DocumentFile.fromTreeUri(context, Uri.parse(destinationDirUriString))
        if (dir == null || !dir.isDirectory || !dir.canWrite()) {
          showToast(
            context,
            "Cannot write to selected destination. Please choose a valid directory.",
            Toast.LENGTH_LONG,
          )
          return@withContext
        }

        val file = dir.findFile(fileName) ?: dir.createFile(mimeType, fileName)
        if (file == null) {
          showToast(context, "Failed to create file.", Toast.LENGTH_SHORT)
          return@withContext
        }

        showToast(context, "Downloading $fileName...", Toast.LENGTH_SHORT)

        val notificationBuilder =
          NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle(fileName)
            .setContentText("Downloading...")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setProgress(100, 0, true)
        notificationManager.notify(notificationId, notificationBuilder.build())

        val request =
          Request.Builder()
            .url(url)
            .apply { if (userAgent != null) header("User-Agent", userAgent) }
            .header("Range", "bytes=0-")
            .build()

        client.newCall(request).execute().use { response ->
          if (!response.isSuccessful) {
            showToast(context, "Download failed: ${response.code}", Toast.LENGTH_SHORT)
            notificationManager.cancel(notificationId)
            return@withContext
          }
          response.body?.let { body ->
            streamBodyToUri(
              context = context,
              body = body,
              targetUri = file.uri,
              notificationManager = notificationManager,
              notificationId = notificationId,
              notificationBuilder = notificationBuilder,
            )
          }
        }

        showToast(context, "Download completed: $fileName", Toast.LENGTH_SHORT)
        notificationBuilder
          .setContentText("Download complete")
          .setProgress(0, 0, false)
          .setOngoing(false)
          .setSmallIcon(android.R.drawable.stat_sys_download_done)
        notificationManager.notify(notificationId, notificationBuilder.build())
      } catch (e: Exception) {
        Timber.e(e, "Error downloading local file")
        showToast(context, "Download error: ${e.message}", Toast.LENGTH_LONG)
        notificationManager.cancel(notificationId)
      }
    }

  private fun ensureNotificationChannel(notificationManager: NotificationManager) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      notificationManager.createNotificationChannel(
        NotificationChannel(CHANNEL_ID, "Downloads", NotificationManager.IMPORTANCE_LOW)
      )
    }
  }

  private fun streamBodyToUri(
    context: Context,
    body: ResponseBody,
    targetUri: Uri,
    notificationManager: NotificationManager,
    notificationId: Int,
    notificationBuilder: NotificationCompat.Builder,
  ) {
    val contentLength = body.contentLength()
    body.byteStream().use { input ->
      context.contentResolver.openOutputStream(targetUri)?.use { output ->
        val buffer = ByteArray(8 * 1024)
        var bytesRead: Int
        var totalBytesRead = 0L
        var lastUpdate = 0L
        while (input.read(buffer).also { bytesRead = it } != -1) {
          output.write(buffer, 0, bytesRead)
          totalBytesRead += bytesRead
          val currentTime = System.currentTimeMillis()
          if (contentLength > 0 && currentTime - lastUpdate > 1000) {
            val progress = ((totalBytesRead * 100) / contentLength).toInt()
            notificationBuilder
              .setProgress(100, progress, false)
              .setContentText("Downloading ($progress%)")
            notificationManager.notify(notificationId, notificationBuilder.build())
            lastUpdate = currentTime
          }
        }
      }
    }
  }

  private suspend fun showToast(context: Context, message: String, duration: Int) {
    withContext(Dispatchers.Main) { Toast.makeText(context, message, duration).show() }
  }
}
