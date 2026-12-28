package vex.sonance.app.ui.lyricsvideo

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Looper
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Clock
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceBitmapLoader
import androidx.media3.effect.CanvasOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultAssetLoaderFactory
import androidx.media3.transformer.DefaultDecoderFactory
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import timber.log.Timber
import vex.sonance.app.R

sealed interface LyricVideoExportResult {
  data class Success(val cachedFile: File, val contentUri: Uri) : LyricVideoExportResult

  data class Error(val message: String, val cause: Throwable? = null) : LyricVideoExportResult
}

@OptIn(UnstableApi::class)
class LyricVideoExporter(private val context: Context) {

  suspend fun exportMp4(
    clip: LyricVideoClip,
    config: LyricVideoConfig,
    assets: LyricVideoRenderAssets,
    streamDataSourceFactory: DataSource.Factory?,
    onProgress: (Float) -> Unit,
    onHandleReady: ((cancel: () -> Unit) -> Unit)? = null,
  ): LyricVideoExportResult {
    val ratio = config.aspectRatio
    val primaryPreset = config.exportPreset
    val (primaryW, primaryH) = ratio.dimensionsFor(primaryPreset)
    val primaryAttempt =
      runTransformerAttempt(
        clip = clip,
        config = config,
        assets = assets,
        widthPx = primaryW,
        heightPx = primaryH,
        frameRate = primaryPreset.frameRate,
        videoBitrateBps = primaryPreset.videoBitrateBps,
        streamDataSourceFactory = streamDataSourceFactory,
        onProgress = onProgress,
        onHandleReady = onHandleReady,
      )
    if (primaryAttempt is LyricVideoExportResult.Success) {
      return primaryAttempt
    }
    if (primaryAttempt is LyricVideoExportResult.Error && primaryAttempt.cause is CancellationException) {
      return primaryAttempt
    }

    val fallbackPreset = primaryPreset.fallbackPreset() ?: return primaryAttempt
    val (fallbackW, fallbackH) = ratio.dimensionsFor(fallbackPreset)
    Timber.w(
      (primaryAttempt as? LyricVideoExportResult.Error)?.cause,
      "Lyric video export failed at %dx%d@%dfps, retrying at %dx%d@%dfps",
      primaryW,
      primaryH,
      primaryPreset.frameRate,
      fallbackW,
      fallbackH,
      fallbackPreset.frameRate,
    )
    onProgress(0f)
    return runTransformerAttempt(
      clip = clip,
      config = config,
      assets = assets,
      widthPx = fallbackW,
      heightPx = fallbackH,
      frameRate = fallbackPreset.frameRate,
      videoBitrateBps = fallbackPreset.videoBitrateBps,
      streamDataSourceFactory = streamDataSourceFactory,
      onProgress = onProgress,
      onHandleReady = onHandleReady,
    )
  }

  private suspend fun runTransformerAttempt(
    clip: LyricVideoClip,
    config: LyricVideoConfig,
    assets: LyricVideoRenderAssets,
    widthPx: Int,
    heightPx: Int,
    frameRate: Int,
    videoBitrateBps: Int,
    streamDataSourceFactory: DataSource.Factory?,
    onProgress: (Float) -> Unit,
    onHandleReady: ((cancel: () -> Unit) -> Unit)?,
  ): LyricVideoExportResult {
    val exportDir = File(context.cacheDir, "shared_videos").apply { mkdirs() }
    cleanupOldExports(exportDir)

    val blankPng =
      withContext(Dispatchers.IO) { ensureBlankCanvasPng(exportDir, widthPx, heightPx) }
    val outFile = File(exportDir, "sonance_lyric_${System.currentTimeMillis()}.mp4")
    if (outFile.exists()) outFile.delete()

    val clipDurationMs = clip.durationMs
    val clipDurationUs = clipDurationMs * 1_000L

    val imageMediaItem =
      MediaItem.Builder().setUri(Uri.fromFile(blankPng)).setImageDurationMs(clipDurationMs).build()

    val canvasOverlay =
      object : CanvasOverlay(true) {
        override fun onDraw(canvas: Canvas, presentationTimeUs: Long) {
          val relTimeMs = (presentationTimeUs / 1_000L).coerceIn(0L, clipDurationMs)
          LyricVideoRenderer.drawFrame(
            canvas = canvas,
            width = widthPx,
            height = heightPx,
            relativeTimeMs = relTimeMs,
            config = config,
            clip = clip,
            assets = assets,
          )
        }
      }

    val videoEffects = Effects(emptyList(), listOf<Effect>(OverlayEffect(listOf(canvasOverlay))))
    val videoItem =
      EditedMediaItem.Builder(imageMediaItem)
        .setRemoveAudio(true)
        .setFrameRate(frameRate)
        .setDurationUs(clipDurationUs)
        .setEffects(videoEffects)
        .build()

    val audioMediaItem = buildAudioMediaItem(clip)
    val audioEffects = Effects(listOf(EdgeFadeAudioProcessor(clipDurationUs)), emptyList())
    val audioItem =
      EditedMediaItem.Builder(audioMediaItem).setRemoveVideo(true).setEffects(audioEffects).build()

    val composition =
      Composition.Builder(
          listOf(
            EditedMediaItemSequence(listOf(videoItem)),
            EditedMediaItemSequence(listOf(audioItem)),
          )
        )
        .build()

    return withContext(Dispatchers.Main) {
      suspendCancellableCoroutine { cont ->
        val mainLooper = Looper.getMainLooper()
        val encoderFactory =
          DefaultEncoderFactory.Builder(context)
            .setRequestedVideoEncoderSettings(
              VideoEncoderSettings.Builder().setBitrate(videoBitrateBps).build()
            )
            .build()
        val builder =
          Transformer.Builder(context)
            .setLooper(mainLooper)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .setEncoderFactory(encoderFactory)

        if (streamDataSourceFactory != null) {
          val assetLoaderFactory =
            DefaultAssetLoaderFactory(
              context,
              DefaultDecoderFactory.Builder(context).build(),
              Clock.DEFAULT,
              createMediaSourceFactory(streamDataSourceFactory),
              DataSourceBitmapLoader(context),
            )
          builder.setAssetLoaderFactory(assetLoaderFactory)
        }

        val transformer = builder.build()
        var progressJob: Job? = null

        val listener =
          object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
              progressJob?.cancel()
              onProgress(1f)
              if (cont.isActive) {
                val contentUri =
                  FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.FileProvider",
                    outFile,
                  )
                cont.resume(LyricVideoExportResult.Success(outFile, contentUri))
              }
            }

            override fun onError(
              composition: Composition,
              exportResult: ExportResult,
              exportException: ExportException,
            ) {
              progressJob?.cancel()
              outFile.delete()
              if (cont.isActive) {
                cont.resume(
                  LyricVideoExportResult.Error(
                    message = exportException.localizedMessage ?: "Export failed",
                    cause = exportException,
                  )
                )
              }
            }
          }

        transformer.addListener(listener)
        onHandleReady?.invoke {
          progressJob?.cancel()
          transformer.cancel()
          outFile.delete()
          if (cont.isActive) {
            cont.resume(
              LyricVideoExportResult.Error(
                message = "Cancelled",
                cause = CancellationException("User cancelled export"),
              )
            )
          }
        }
        cont.invokeOnCancellation {
          progressJob?.cancel()
          transformer.cancel()
          outFile.delete()
        }

        try {
          transformer.start(composition, outFile.absolutePath)
          val holder = ProgressHolder()
          progressJob =
            CoroutineScope(Dispatchers.Main).launch {
              while (isActive && cont.isActive) {
                val state = transformer.getProgress(holder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                  onProgress((holder.progress / 100f).coerceIn(0f, 0.99f))
                }
                delay(100L)
              }
            }
        } catch (t: Throwable) {
          progressJob?.cancel()
          outFile.delete()
          if (cont.isActive) {
            cont.resume(
              LyricVideoExportResult.Error(
                message = t.localizedMessage ?: "Failed to start exporter",
                cause = t,
              )
            )
          }
        }
      }
    }
  }

  suspend fun saveToGalleryMediaStore(sourceMp4: File, displayName: String): Uri =
    withContext(Dispatchers.IO) {
      check(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        "MediaStore video insert without storage permission requires API 29+"
      }
      val sanitized = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "sonance_lyric" }
      val contentValues =
        ContentValues().apply {
          put(MediaStore.Video.Media.DISPLAY_NAME, "$sanitized.mp4")
          put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
          put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Sonance")
          put(MediaStore.Video.Media.IS_PENDING, 1)
        }
      val resolver = context.contentResolver
      val uri =
        resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, contentValues)
          ?: throw IllegalStateException("Failed to create MediaStore video record")
      try {
        resolver.openOutputStream(uri)?.use { out ->
          sourceMp4.inputStream().use { input -> input.copyTo(out) }
        } ?: error("Failed to open MediaStore output stream")
        contentValues.clear()
        contentValues.put(MediaStore.Video.Media.IS_PENDING, 0)
        resolver.update(uri, contentValues, null, null)
        uri
      } catch (t: Throwable) {
        resolver.delete(uri, null, null)
        throw t
      }
    }

  suspend fun copyMp4ToDocumentUri(sourceMp4: File, targetUri: Uri) =
    withContext(Dispatchers.IO) {
      context.contentResolver.openOutputStream(targetUri)?.use { out ->
        sourceMp4.inputStream().use { input -> input.copyTo(out) }
      } ?: error("Failed to open destination stream")
    }

  fun shareMp4File(sourceMp4: File) {
    val uri =
      FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", sourceMp4)
    val intent =
      Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    context.startActivity(
      Intent.createChooser(intent, context.getString(R.string.share_lyrics)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    )
  }

  private fun ensureBlankCanvasPng(dir: File, widthPx: Int, heightPx: Int): File {
    val file = File(dir, "blank_${widthPx}x${heightPx}.png")
    if (file.exists() && file.length() > 0L) return file
    val bmp = createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    bmp.eraseColor(Color.BLACK)
    FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
    bmp.recycle()
    return file
  }

  private fun cleanupOldExports(dir: File) {
    val cutoff = System.currentTimeMillis() - 6L * 60L * 60L * 1000L
    dir.listFiles()?.forEach { file ->
      if (file.name.startsWith("sonance_lyric_") && file.lastModified() < cutoff) {
        file.delete()
      }
    }
  }

  companion object {
    fun createMediaSourceFactory(dataSourceFactory: DataSource.Factory): DefaultMediaSourceFactory {
      val extractorsFactory =
        DefaultExtractorsFactory()
          .setConstantBitrateSeekingEnabled(true)
          .setConstantBitrateSeekingAlwaysEnabled(true)
      return DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)
    }

    fun buildAudioMediaItem(clip: LyricVideoClip): MediaItem =
      MediaItem.Builder()
        .setUri(clip.mediaId)
        .setMediaId(clip.mediaId)
        .setCustomCacheKey(clip.mediaId)
        .setClippingConfiguration(
          MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(clip.startMs)
            .setEndPositionMs(clip.endMs)
            .build()
        )
        .build()
  }
}
