package vex.sonance.app.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Uri
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.datastore.preferences.core.edit
import androidx.documentfile.provider.DocumentFile
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody
import timber.log.Timber
import vex.sonance.app.R
import vex.sonance.app.constants.AudioQuality
import vex.sonance.app.constants.ExportProgressKey
import vex.sonance.app.constants.ExportedSongIdsKey
import vex.sonance.app.constants.ExportingSongIdsKey
import vex.sonance.app.constants.PreferExtensionAudioKey
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.extensions.ExtensionManager
import vex.sonance.app.extensions.FlacHeaderInspector
import vex.sonance.app.utils.YTPlayerUtils
import vex.sonance.app.utils.YTPlayerUtils.PlaybackData
import vex.sonance.app.utils.dataStore
import vex.sonance.innertube.YouTube

@AndroidEntryPoint
class AudioExportService : Service() {
  @Inject lateinit var extensionManager: ExtensionManager
  @Inject lateinit var database: MusicDatabase

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val httpClient =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(45, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .build()
  private val exports = ExportTaskQueue(serviceScope, onIdle = ::finishExports)

  private data class ExportFormat(
    val extension: String,
    val mimeType: String,
    val isFlac: Boolean,
  )

  override fun onCreate() {
    super.onCreate()
    getSystemService<NotificationManager>()
      ?.createNotificationChannel(
        NotificationChannel(
          CHANNEL_ID,
          getString(R.string.export_channel_name),
          NotificationManager.IMPORTANCE_LOW,
        )
      )
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_CANCEL_ALL) {
      exports.cancelAll()
      httpClient.dispatcher.cancelAll()
      if (exports.isIdle) finishExports()
      return START_NOT_STICKY
    }
    val songId = intent?.getStringExtra(EXTRA_SONG_ID)
    val targetDirectoryUri = intent?.getStringExtra(EXTRA_TARGET_DIRECTORY_URI)
    if (songId.isNullOrBlank() || targetDirectoryUri.isNullOrBlank()) {
      if (exports.isIdle) stopSelf(startId)
      return START_NOT_STICKY
    }
    val songTitle = intent.getStringExtra(EXTRA_SONG_TITLE).orEmpty()
    val songArtist = intent.getStringExtra(EXTRA_SONG_ARTIST).orEmpty()
    val songAlbum = intent.getStringExtra(EXTRA_SONG_ALBUM).orEmpty()
    val artworkUrl = intent.getStringExtra(EXTRA_ARTWORK_URL).orEmpty()
    val durationSeconds = intent.getIntExtra(EXTRA_SONG_DURATION_SEC, -1).takeIf { it > 0 }
    startForeground(
      NOTIFICATION_ID,
      buildProgressNotification(
        title = getString(R.string.export_preparing),
        statusText = songTitle.ifBlank { songId },
        percent = 0,
        indeterminate = true,
      ),
    )

    exports.submit(songId) {
      exportSong(
        songId = songId,
        songTitle = songTitle,
        songArtist = songArtist,
        songAlbum = songAlbum,
        artworkUrl = artworkUrl,
        durationSeconds = durationSeconds,
        targetDirectoryUri = targetDirectoryUri,
      )
    }
    return START_NOT_STICKY
  }

  private suspend fun exportSong(
    songId: String,
    songTitle: String,
    songArtist: String,
    songAlbum: String,
    artworkUrl: String,
    durationSeconds: Int?,
    targetDirectoryUri: String,
  ) {
    val dbSong = withContext(Dispatchers.IO) { database.getSongByIdBlocking(songId) }
    val resolvedTitle = songTitle.ifBlank { dbSong?.song?.title.orEmpty() }
    val resolvedArtist =
      songArtist.ifBlank { dbSong?.artists?.joinToString(", ") { it.name }.orEmpty() }
    val resolvedAlbum =
      songAlbum.ifBlank { dbSong?.album?.title ?: dbSong?.song?.albumName.orEmpty() }
    val resolvedArtworkUrl = artworkUrl.ifBlank { dbSong?.song?.thumbnailUrl.orEmpty() }
    val durationMs =
      (durationSeconds ?: dbSong?.song?.duration)?.takeIf { it > 0 }?.let { it * 1000L }

    val displayTitle = resolvedTitle.ifBlank { songId }
    val safeTitle = sanitizeTitle(displayTitle)
    val tempFiles = mutableListOf<File>()

    try {
      val tempSourceFile =
        File.createTempFile("export_source_", ".tmp", cacheDir).also(tempFiles::add)
      val tempTaggedFile =
        File.createTempFile("export_tagged_", ".flac", cacheDir).also(tempFiles::add)
      addExportingSongId(songId)
      postProgressNotification(
        title = getString(R.string.export_preparing),
        statusText = displayTitle,
        percent = null,
        indeterminate = true,
      )

      val preferExtensionAudio =
        runCatching { dataStore.data.first()[PreferExtensionAudioKey] ?: true }.getOrDefault(true)

      var resolvedFormat: ExportFormat? = null

      if (preferExtensionAudio && extensionManager.hasEnabledAddons()) {
        val extStream =
          runCatching {
            extensionManager.resolveStream(
              title = resolvedTitle.ifBlank { null },
              artist = resolvedArtist.ifBlank { null },
              duration = durationMs,
              videoId = songId,
              quality = AudioQuality.LOSSLESS,
            )
          }.getOrElse { e ->
            if (e is CancellationException) throw e
            Timber.w(e, "Extension export lookup failed for songId=$songId")
            null
          }

        if (extStream != null && extStream.url.isNotBlank()) {
          val directDownload =
            runCatching {
              val contentType =
                downloadDirectStream(
                  streamUrl = extStream.url,
                  expectedLength = extStream.contentLength ?: -1L,
                  destFile = tempSourceFile,
                ) { writtenBytes, totalBytes ->
                  reportDownloadProgress(songId, displayTitle, writtenBytes, totalBytes)
                }
              val headerBytes = readFilePrefix(tempSourceFile, 64)
              if (looksLikeErrorPayload(headerBytes, contentType)) {
                error("Non-audio response from lossless stream (${contentType ?: "unknown"})")
              }
              determineExportFormat(headerBytes, contentType, extStream.format)
            }
          directDownload
            .onSuccess { resolvedFormat = it }
            .onFailure { e ->
              if (e is CancellationException) throw e
              Timber.w(e, "Lossless export stream failed for songId=$songId, falling back to YT")
              tempSourceFile.delete()
              tempSourceFile.createNewFile()
            }
        }
      }

      if (resolvedFormat == null) {
        val connectivityManager =
          getSystemService<ConnectivityManager>() ?: error("No connectivity manager")
        val playbackData =
          YTPlayerUtils.playerResponseForPlayback(
              videoId = songId,
              audioQuality = AudioQuality.AUTO,
              connectivityManager = connectivityManager,
            )
            .getOrThrow()

        currentCoroutineContext().ensureActive()
        downloadYouTubeStream(playbackData, tempSourceFile) { writtenBytes, totalBytes ->
          reportDownloadProgress(songId, displayTitle, writtenBytes, totalBytes)
        }
        val headerBytes = readFilePrefix(tempSourceFile, 64)
        resolvedFormat = determineExportFormat(headerBytes, playbackData.format.mimeType, null)
      }

      val finalFormat = resolvedFormat ?: error("Unable to resolve export format")
      var fileToSave = tempSourceFile

      if (finalFormat.isFlac) {
        updatePercentProgress(
          songId = songId,
          title = getString(R.string.export_processing_tags),
          statusText = "$displayTitle (92%)",
          percent = 92,
        )
        val year = dbSong?.song?.year ?: fetchSongYear(songId)
        val artworkBytes = downloadArtworkBytes(resolvedArtworkUrl)
        currentCoroutineContext().ensureActive()
        updatePercentProgress(
          songId = songId,
          title = getString(R.string.export_processing_tags),
          statusText = "$displayTitle (94%)",
          percent = 94,
        )
        val tagged =
          FlacMetadataWriter.writeMetadata(
            sourceFile = tempSourceFile,
            outputFile = tempTaggedFile,
            title = resolvedTitle,
            artist = resolvedArtist,
            album = resolvedAlbum,
            year = year,
            artworkBytes = artworkBytes,
          )
        if (tagged && tempTaggedFile.length() > 0L) {
          fileToSave = tempTaggedFile
        }
      }

      currentCoroutineContext().ensureActive()
      var lastSavePercent = 94
      updatePercentProgress(
        songId = songId,
        title = getString(R.string.export_writing_file),
        statusText = "$safeTitle.${finalFormat.extension} (95%)",
        percent = 95,
      )
      writeOutputFile(
        safeTitle = safeTitle,
        extension = finalFormat.extension,
        mimeType = finalFormat.mimeType,
        targetDirectoryUri = targetDirectoryUri,
        sourceFile = fileToSave,
      ) { copiedBytes, totalCopyBytes ->
        if (totalCopyBytes > 0L) {
          val pct = (95 + ((copiedBytes * 4) / totalCopyBytes).toInt()).coerceIn(95, 99)
          if (pct > lastSavePercent) {
            lastSavePercent = pct
            updatePercentProgress(
              songId = songId,
              title = getString(R.string.export_writing_file),
              statusText = "$safeTitle.${finalFormat.extension} ($pct%)",
              percent = pct,
            )
          }
        }
      }
      updatePercentProgress(
        songId = songId,
        title = getString(R.string.export_completed),
        statusText = "$safeTitle.${finalFormat.extension} (100%)",
        percent = 100,
      )
      addExportedSongId(songId)
      postResultNotification(
        songId = songId,
        title = getString(R.string.export_completed),
        text = "$safeTitle.${finalFormat.extension}",
      )
    } catch (e: Exception) {
      if (e is CancellationException) throw e
      Timber.e(e, "Export failed for songId=$songId")
      postResultNotification(
        songId = songId,
        title = getString(R.string.export_failed, displayTitle),
        text = e.message.orEmpty().take(120),
      )
    } finally {
      tempFiles.forEach(File::delete)
      withContext(NonCancellable) {
        clearExportProgress(songId)
        removeExportingSongId(songId)
      }
    }
  }

  private suspend fun updatePercentProgress(
    songId: String,
    title: String,
    statusText: String,
    percent: Int,
  ) {
    val clamped = percent.coerceIn(0, 100)
    updateExportProgress(songId, clamped)
    postProgressNotification(
      title = title,
      statusText = statusText,
      percent = clamped,
      indeterminate = false,
    )
  }

  private suspend fun reportDownloadProgress(
    songId: String,
    displayTitle: String,
    writtenBytes: Long,
    totalBytes: Long,
  ) {
    if (totalBytes > 0L) {
      val percent = ((writtenBytes * 90) / totalBytes).toInt().coerceIn(0, 90)
      updatePercentProgress(
        songId = songId,
        title = getString(R.string.exporting),
        statusText = "$displayTitle ($percent%)",
        percent = percent,
      )
    } else {
      postProgressNotification(
        title = getString(R.string.export_processing_audio),
        statusText = "$displayTitle (${formatMegabytes(writtenBytes)})",
        percent = null,
        indeterminate = true,
      )
    }
  }

  private fun formatMegabytes(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
  }

  private fun cancelPendingIntent(): PendingIntent =
    PendingIntent.getService(
      this,
      0,
      Intent(this, AudioExportService::class.java).setAction(ACTION_CANCEL_ALL),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

  private fun buildProgressNotification(
    title: String,
    statusText: String,
    percent: Int?,
    indeterminate: Boolean,
  ): Notification =
    NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.drawable.download)
      .setContentTitle(title)
      .setContentText(statusText)
      .apply {
        if (percent != null && !indeterminate) {
          setSubText("$percent%")
        }
      }
      .setProgress(100, (percent ?: 0).coerceIn(0, 100), indeterminate)
      .setOnlyAlertOnce(true)
      .setOngoing(true)
      .addAction(R.drawable.close, getString(R.string.cancel_exports), cancelPendingIntent())
      .build()

  private fun postProgressNotification(
    title: String,
    statusText: String,
    percent: Int?,
    indeterminate: Boolean,
  ) {
    runCatching {
      getSystemService<NotificationManager>()
        ?.notify(
          NOTIFICATION_ID,
          buildProgressNotification(title, statusText, percent, indeterminate),
        )
    }
  }

  private fun postResultNotification(songId: String, title: String, text: String) {
    runCatching {
      val notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
          .setSmallIcon(R.drawable.download)
          .setContentTitle(title)
          .apply { if (text.isNotBlank()) setContentText(text) }
          .setAutoCancel(true)
          .setProgress(0, 0, false)
          .build()
      val resultId = NOTIFICATION_ID + 1 + (songId.hashCode() and 0x0FFF)
      getSystemService<NotificationManager>()?.notify(resultId, notification)
    }
  }

  private suspend fun fetchSongYear(songId: String): Int? =
    YouTube.getMediaInfo(songId).getOrNull()?.uploadDate?.let {
      Regex("(19|20)\\d{2}").find(it)?.value?.toIntOrNull()
    }

  private suspend fun downloadDirectStream(
    streamUrl: String,
    expectedLength: Long,
    destFile: File,
    onProgress: suspend (Long, Long) -> Unit,
  ): String? {
    val resolvedExpectedLength =
      if (expectedLength > 0L) expectedLength else probeContentLength(streamUrl) ?: -1L
    val request =
      Request.Builder()
        .url(streamUrl)
        .header("User-Agent", FlacHeaderInspector.DEFAULT_USER_AGENT)
        .build()

    httpClient.newCall(request).execute().use { response ->
      if (!response.isSuccessful) error("Direct stream request failed with ${response.code}")
      val body = response.body ?: error("No response body")
      val contentType = response.header("Content-Type")
      streamBodyToFile(
        body = body,
        expectedLength = resolvedExpectedLength,
        destFile = destFile,
        onProgress = onProgress,
      )
      return contentType
    }
  }

  private fun probeContentLength(streamUrl: String): Long? =
    runCatching {
      val req =
        Request.Builder()
          .url(streamUrl)
          .header("User-Agent", FlacHeaderInspector.DEFAULT_USER_AGENT)
          .header("Range", "bytes=0-0")
          .build()
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful && resp.code != 206) return@use null
        val contentRange = resp.header("Content-Range")
        val rangeTotal = contentRange?.substringAfterLast('/')?.trim()?.toLongOrNull()
        if (rangeTotal != null && rangeTotal > 0L) return@use rangeTotal
        resp.header("Content-Length")?.trim()?.toLongOrNull()?.takeIf { it > 1L }
      }
    }.getOrNull()

  private suspend fun downloadYouTubeStream(
    playbackData: PlaybackData,
    destFile: File,
    onProgress: suspend (Long, Long) -> Unit,
  ) {
    val totalLength = playbackData.format.contentLength ?: 10_000_000L
    val rangedUrl = "${playbackData.streamUrl}&range=0-$totalLength"
    val requestBuilder = Request.Builder().url(rangedUrl)
    ResolvedStream.from(playbackData).headers.forEach { (name, value) ->
      requestBuilder.header(name, value)
    }
    val request = requestBuilder.build()

    httpClient.newCall(request).execute().use { response ->
      if (!response.isSuccessful) error("Stream request failed with ${response.code}")
      val body = response.body ?: error("No response body")
      streamBodyToFile(
        body = body,
        expectedLength = totalLength,
        destFile = destFile,
        onProgress = onProgress,
      )
    }
  }

  private suspend fun streamBodyToFile(
    body: ResponseBody,
    expectedLength: Long,
    destFile: File,
    onProgress: suspend (Long, Long) -> Unit,
  ) {
    val totalBytes = body.contentLength().takeIf { it > 0L } ?: expectedLength
    var bytesWritten = 0L
    var lastReportedPercent = -1
    var lastChunkNotifyMs = 0L
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)

    body.byteStream().use { input ->
      destFile.outputStream().use { output ->
        var read: Int
        while (input.read(buffer).also { read = it } != -1) {
          currentCoroutineContext().ensureActive()
          output.write(buffer, 0, read)
          bytesWritten += read
          if (totalBytes > 0L) {
            val percent = ((bytesWritten * 90) / totalBytes).toInt().coerceIn(0, 90)
            if (percent > lastReportedPercent) {
              lastReportedPercent = percent
              onProgress(bytesWritten, totalBytes)
            }
          } else {
            val now = System.currentTimeMillis()
            if (now - lastChunkNotifyMs >= 450L) {
              lastChunkNotifyMs = now
              onProgress(bytesWritten, -1L)
            }
          }
        }
        output.flush()
      }
    }

    if (bytesWritten <= 0L || (totalBytes > 0L && bytesWritten < totalBytes)) {
      error("Incomplete export source: wrote $bytesWritten of $totalBytes bytes")
    }
  }

  private fun downloadArtworkBytes(artworkUrl: String): ByteArray? {
    if (artworkUrl.isBlank()) return null
    return runCatching {
      httpClient.newCall(Request.Builder().url(artworkUrl).build()).execute().use { response ->
        if (!response.isSuccessful) return@use null
        val bytes = response.body?.bytes() ?: return@use null
        bytes.takeIf { it.size in 1..MAX_ARTWORK_BYTES }
      }
    }.getOrNull()
  }

  private fun readFilePrefix(file: File, maxBytes: Int): ByteArray {
    if (!file.isFile || file.length() == 0L) return ByteArray(0)
    val len = minOf(maxBytes.toLong(), file.length()).toInt()
    val buf = ByteArray(len)
    file.inputStream().use { input ->
      var offset = 0
      while (offset < len) {
        val read = input.read(buf, offset, len - offset)
        if (read == -1) break
        offset += read
      }
      return if (offset == len) buf else buf.copyOf(offset)
    }
  }

  private fun looksLikeErrorPayload(prefix: ByteArray, contentType: String?): Boolean {
    if (prefix.isEmpty()) return true
    if (contentType != null) {
      val lower = contentType.lowercase()
      if (lower.startsWith("text/") || lower.contains("json")) return true
    }
    val textStart = prefix.decodeToString(0, minOf(prefix.size, 32)).trimStart()
    return textStart.startsWith("<!DOCTYPE", ignoreCase = true) ||
      textStart.startsWith("<html", ignoreCase = true) ||
      textStart.startsWith("{")
  }

  private fun determineExportFormat(
    prefix: ByteArray,
    declaredMime: String?,
    formatHint: String?,
  ): ExportFormat {
    val inspected = FlacHeaderInspector.parseHeader(prefix)
    val isEbmlWebm =
      prefix.size >= 4 &&
        prefix[0] == 0x1A.toByte() &&
        prefix[1] == 0x45.toByte() &&
        prefix[2] == 0xDF.toByte() &&
        prefix[3] == 0xA3.toByte()

    return when {
      inspected.format == "flac" -> ExportFormat("flac", "audio/flac", isFlac = true)
      formatHint.equals("flac", ignoreCase = true) && hasFlacMarker(prefix) ->
        ExportFormat("flac", "audio/flac", isFlac = true)
      isEbmlWebm -> ExportFormat("webm", "audio/webm", isFlac = false)
      inspected.format == "mp4" -> ExportFormat("m4a", "audio/mp4", isFlac = false)
      inspected.format == "ogg" -> ExportFormat("ogg", "audio/ogg", isFlac = false)
      inspected.format == "mp3" -> ExportFormat("mp3", "audio/mpeg", isFlac = false)
      declaredMime?.contains("flac", ignoreCase = true) == true ||
        formatHint.equals("flac", ignoreCase = true) ->
        ExportFormat("flac", "audio/flac", isFlac = true)
      declaredMime?.contains("webm", ignoreCase = true) == true ->
        ExportFormat("webm", "audio/webm", isFlac = false)
      declaredMime?.contains("ogg", ignoreCase = true) == true ->
        ExportFormat("ogg", "audio/ogg", isFlac = false)
      declaredMime?.contains("mpeg", ignoreCase = true) == true ||
        declaredMime?.contains("mp3", ignoreCase = true) == true ||
        formatHint.equals("mp3", ignoreCase = true) ->
        ExportFormat("mp3", "audio/mpeg", isFlac = false)
      else -> ExportFormat("m4a", "audio/mp4", isFlac = false)
    }
  }

  private fun hasFlacMarker(prefix: ByteArray): Boolean {
    for (i in 0..(prefix.size - 4)) {
      if (
        prefix[i] == 0x66.toByte() &&
          prefix[i + 1] == 0x4C.toByte() &&
          prefix[i + 2] == 0x61.toByte() &&
          prefix[i + 3] == 0x43.toByte()
      ) {
        return true
      }
    }
    return false
  }

  private suspend fun writeOutputFile(
    safeTitle: String,
    extension: String,
    mimeType: String,
    targetDirectoryUri: String,
    sourceFile: File,
    onCopyProgress: suspend (Long, Long) -> Unit,
  ) {
    val fileName = "$safeTitle.$extension"
    val uri = Uri.parse(targetDirectoryUri)
    if (uri.scheme == "file") {
      val folder = File(uri.path ?: error("Invalid export directory"))
      if (!folder.exists() && !folder.mkdirs()) error("Unable to create export directory")
      val stagedFile = File.createTempFile("export_", ".$extension", folder)
      try {
        stagedFile.outputStream().use { copyExport(sourceFile, it, onCopyProgress) }
        currentCoroutineContext().ensureActive()
        Files.move(
          stagedFile.toPath(),
          File(folder, fileName).toPath(),
          StandardCopyOption.REPLACE_EXISTING,
        )
      } finally {
        stagedFile.delete()
      }
    } else {
      val destinationDir =
        DocumentFile.fromTreeUri(this, uri) ?: error("Export directory unavailable")
      val outputFile =
        destinationDir.createFile(mimeType, fileName) ?: error("Unable to create output file")
      try {
        val output =
          contentResolver.openOutputStream(outputFile.uri, "w")
            ?: error("Export file is not writable")
        output.use { copyExport(sourceFile, it, onCopyProgress) }
      } catch (e: Exception) {
        outputFile.delete()
        throw e
      }
    }
  }

  private suspend fun copyExport(
    sourceFile: File,
    output: OutputStream,
    onCopyProgress: suspend (Long, Long) -> Unit,
  ) {
    val totalBytes = sourceFile.length().coerceAtLeast(1L)
    var copiedBytes = 0L
    sourceFile.inputStream().use { input ->
      val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
      while (true) {
        currentCoroutineContext().ensureActive()
        val read = input.read(buffer)
        if (read == -1) break
        output.write(buffer, 0, read)
        copiedBytes += read
        onCopyProgress(copiedBytes, totalBytes)
      }
      output.flush()
    }
  }

  override fun onBind(intent: Intent?): IBinder? = null

  private fun finishExports() {
    serviceScope.launch(NonCancellable) {
      try {
        dataStore.edit { preferences ->
          if (exports.isIdle) {
            preferences.remove(ExportingSongIdsKey)
            preferences.remove(ExportProgressKey)
          }
        }
      } catch (e: Exception) {
        Timber.e(e, "Unable to clear export state")
      } finally {
        withContext(Dispatchers.Main.immediate) {
          if (exports.isIdle) stopSelf()
        }
      }
    }
  }

  override fun onTimeout(startId: Int, fgsType: Int) {
    exports.cancelAll()
    httpClient.dispatcher.cancelAll()
    stopSelf()
  }

  override fun onDestroy() {
    exports.cancelAll()
    httpClient.dispatcher.cancelAll()
    serviceScope.cancel()
    stopForeground(STOP_FOREGROUND_REMOVE)
    super.onDestroy()
  }

  private suspend fun addExportedSongId(songId: String) {
    dataStore.edit { preferences ->
      val current =
        preferences[ExportedSongIdsKey]
          .orEmpty()
          .split(',')
          .map { it.trim() }
          .filter { it.isNotBlank() }
      val updated = listOf(songId) + current.filterNot { it == songId }
      preferences[ExportedSongIdsKey] = updated.take(1000).joinToString(",")
    }
  }

  private suspend fun addExportingSongId(songId: String) {
    dataStore.edit { preferences ->
      val current =
        preferences[ExportingSongIdsKey]
          .orEmpty()
          .split(',')
          .map { it.trim() }
          .filter { it.isNotBlank() }
      val updated = listOf(songId) + current.filterNot { it == songId }
      preferences[ExportingSongIdsKey] = updated.take(1000).joinToString(",")
    }
  }

  private suspend fun removeExportingSongId(songId: String) {
    dataStore.edit { preferences ->
      val current =
        preferences[ExportingSongIdsKey]
          .orEmpty()
          .split(',')
          .map { it.trim() }
          .filter { it.isNotBlank() }
      preferences[ExportingSongIdsKey] = current.filterNot { it == songId }.joinToString(",")
    }
  }

  private suspend fun updateExportProgress(songId: String, percent: Int) {
    dataStore.edit { preferences ->
      val current =
        preferences[ExportProgressKey]
          .orEmpty()
          .split(',')
          .filter { it.isNotBlank() }
          .associate {
            val parts = it.split(':')
            parts[0] to (parts.getOrNull(1)?.toIntOrNull() ?: 0)
          }
          .toMutableMap()
      current[songId] = percent
      preferences[ExportProgressKey] = current.map { "${it.key}:${it.value}" }.joinToString(",")
    }
  }

  private suspend fun clearExportProgress(songId: String) {
    dataStore.edit { preferences ->
      val current =
        preferences[ExportProgressKey]
          .orEmpty()
          .split(',')
          .filter { it.isNotBlank() }
          .associate {
            val parts = it.split(':')
            parts[0] to (parts.getOrNull(1)?.toIntOrNull() ?: 0)
          }
          .toMutableMap()
      current.remove(songId)
      preferences[ExportProgressKey] = current.map { "${it.key}:${it.value}" }.joinToString(",")
    }
  }

  companion object {
    private const val CHANNEL_ID = "music_export"
    private const val NOTIFICATION_ID = 889
    private const val MAX_ARTWORK_BYTES = 8 * 1024 * 1024
    private const val ACTION_CANCEL_ALL = "vex.sonance.app.CANCEL_EXPORTS"
    private const val EXTRA_SONG_ID = "extra_song_id"
    private const val EXTRA_SONG_TITLE = "extra_song_title"
    private const val EXTRA_SONG_ARTIST = "extra_song_artist"
    private const val EXTRA_SONG_ALBUM = "extra_song_album"
    private const val EXTRA_ARTWORK_URL = "extra_artwork_url"
    private const val EXTRA_SONG_DURATION_SEC = "extra_song_duration_sec"
    private const val EXTRA_TARGET_DIRECTORY_URI = "extra_target_directory_uri"

    fun cancelAll(context: Context) {
      context.startService(
        Intent(context, AudioExportService::class.java).setAction(ACTION_CANCEL_ALL)
      )
    }

    fun start(
      context: Context,
      songId: String,
      songTitle: String,
      songArtist: String,
      songAlbum: String,
      artworkUrl: String,
      targetDirectoryUri: String,
      durationSeconds: Int? = null,
    ) {
      val intent =
        Intent(context, AudioExportService::class.java).apply {
          putExtra(EXTRA_SONG_ID, songId)
          putExtra(EXTRA_SONG_TITLE, songTitle)
          putExtra(EXTRA_SONG_ARTIST, songArtist)
          putExtra(EXTRA_SONG_ALBUM, songAlbum)
          putExtra(EXTRA_ARTWORK_URL, artworkUrl)
          if (durationSeconds != null && durationSeconds > 0) {
            putExtra(EXTRA_SONG_DURATION_SEC, durationSeconds)
          }
          putExtra(EXTRA_TARGET_DIRECTORY_URI, targetDirectoryUri)
        }
      ContextCompat.startForegroundService(context, intent)
    }

    private fun sanitizeTitle(title: String): String =
      title.replace(Regex("[\\\\/:*?\"<>|]"), "_").replace(Regex("\\s+"), " ").trim().ifBlank {
        "song_${System.currentTimeMillis()}"
      }
  }
}
