package vex.sonance.app.utils

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vex.sonance.app.R
import vex.sonance.app.ui.component.LyricsBackgroundStyle

/** Renders shareable high-resolution lyrics cards and persists them to Pictures or cache. */
object ComposeToImage {

  private const val IMAGE_SIZE_PX = 2160
  private const val DEFAULT_BG_COLOR = 0xFF121212.toInt()
  private const val DEFAULT_TEXT_COLOR = 0xFFFFFFFF.toInt()
  private const val DEFAULT_SECONDARY_TEXT_COLOR = 0xB3FFFFFF.toInt()

  suspend fun createLyricsImage(
    context: Context,
    coverArtUrl: String?,
    songTitle: String,
    artistName: String,
    lyrics: String,
    width: Int,
    height: Int,
    backgroundColor: Int? = null,
    backgroundStyle: LyricsBackgroundStyle = LyricsBackgroundStyle.SOLID,
    textColor: Int? = null,
    secondaryTextColor: Int? = null,
    lyricsAlignment: Layout.Alignment = Layout.Alignment.ALIGN_CENTER,
  ): Bitmap =
    withContext(Dispatchers.Default) {
      val bitmap = createBitmap(IMAGE_SIZE_PX, IMAGE_SIZE_PX)
      val canvas = Canvas(bitmap)

      val bgColor = backgroundColor ?: DEFAULT_BG_COLOR
      val mainTextColor = textColor ?: DEFAULT_TEXT_COLOR
      val secondaryTxtColor = secondaryTextColor ?: DEFAULT_SECONDARY_TEXT_COLOR

      val coverArtBitmap = loadCoverArtBitmap(context, coverArtUrl)
      val scale = IMAGE_SIZE_PX / 340f
      val padding = 28f * scale

      drawCardBackground(canvas, backgroundStyle, bgColor, coverArtBitmap)
      drawCardBorder(canvas, mainTextColor, scale)

      val headerBottomY =
        drawHeader(
          canvas = canvas,
          coverArtBitmap = coverArtBitmap,
          songTitle = songTitle,
          artistName = artistName,
          mainTextColor = mainTextColor,
          secondaryTxtColor = secondaryTxtColor,
          padding = padding,
          scale = scale,
        )
      val footerTopY = drawFooter(canvas, context, secondaryTxtColor, padding, scale)

      drawLyricsBody(
        canvas = canvas,
        lyrics = lyrics,
        lyricsTop = headerBottomY + (12f * scale),
        lyricsBottom = footerTopY - (12f * scale),
        padding = padding,
        mainTextColor = mainTextColor,
        lyricsAlignment = lyricsAlignment,
        scale = scale,
      )

      bitmap
    }

  private suspend fun loadCoverArtBitmap(context: Context, coverArtUrl: String?): Bitmap? {
    if (coverArtUrl == null) return null
    return try {
      val request =
        ImageRequest.Builder(context).data(coverArtUrl).size(1024).allowHardware(false).build()
      context.imageLoader.execute(request).image?.toBitmap()
    } catch (_: Exception) {
      null
    }
  }

  private fun drawCardBackground(
    canvas: Canvas,
    backgroundStyle: LyricsBackgroundStyle,
    bgColor: Int,
    coverArtBitmap: Bitmap?,
  ) {
    val sizeF = IMAGE_SIZE_PX.toFloat()
    val backgroundRect = RectF(0f, 0f, sizeF, sizeF)
    val backgroundPaint = Paint().apply { isAntiAlias = true }

    when (backgroundStyle) {
      LyricsBackgroundStyle.SOLID -> {
        backgroundPaint.color = bgColor
        canvas.drawRect(backgroundRect, backgroundPaint)
      }
      LyricsBackgroundStyle.BLUR -> {
        backgroundPaint.color = 0xFF000000.toInt()
        canvas.drawRect(backgroundRect, backgroundPaint)

        val blurred = coverArtBitmap?.let { art ->
          runCatching {
            val scaled =
              Bitmap.createScaledBitmap(art, IMAGE_SIZE_PX / 10, IMAGE_SIZE_PX / 10, true)
            fastBlur(scaled, 1f, 20)
          }
            .getOrNull()
        }
        if (blurred != null) {
          canvas.drawBitmap(blurred, null, backgroundRect, null)
          canvas.drawRect(backgroundRect, Paint().apply { color = 0x4D000000.toInt() })
        } else {
          backgroundPaint.color = bgColor
          canvas.drawRect(backgroundRect, backgroundPaint)
        }
      }
      LyricsBackgroundStyle.GRADIENT -> {
        if (coverArtBitmap != null) {
          val palette = Palette.from(coverArtBitmap).generate()
          val vibrant = palette.getVibrantColor(bgColor)
          val darkVibrant = palette.getDarkVibrantColor(bgColor)
          backgroundPaint.shader =
            LinearGradient(
              0f,
              0f,
              sizeF,
              sizeF,
              intArrayOf(vibrant, darkVibrant),
              null,
              Shader.TileMode.CLAMP,
            )
        } else {
          backgroundPaint.color = bgColor
        }
        canvas.drawRect(backgroundRect, backgroundPaint)
      }
    }
  }

  private fun drawCardBorder(canvas: Canvas, mainTextColor: Int, scale: Float) {
    val rect = RectF(0f, 0f, IMAGE_SIZE_PX.toFloat(), IMAGE_SIZE_PX.toFloat())
    val cornerRadius = 20f * scale
    val borderPaint =
      Paint().apply {
        color = mainTextColor
        alpha = (255 * 0.09).toInt()
        style = Paint.Style.STROKE
        strokeWidth = 1f * scale
        isAntiAlias = true
      }
    canvas.drawRoundRect(rect, cornerRadius, cornerRadius, borderPaint)
  }

  private fun drawHeader(
    canvas: Canvas,
    coverArtBitmap: Bitmap?,
    songTitle: String,
    artistName: String,
    mainTextColor: Int,
    secondaryTxtColor: Int,
    padding: Float,
    scale: Float,
  ): Float {
    val coverArtSize = 64f * scale
    val coverCornerRadius = 3f * scale

    coverArtBitmap?.let { art ->
      val rect = RectF(padding, padding, padding + coverArtSize, padding + coverArtSize)
      val path =
        Path().apply { addRoundRect(rect, coverCornerRadius, coverCornerRadius, Path.Direction.CW) }
      val coverBorderPaint =
        Paint().apply {
          color = mainTextColor
          alpha = (255 * 0.16).toInt()
          style = Paint.Style.STROKE
          strokeWidth = 1f * scale
          isAntiAlias = true
        }
      canvas.save()
      canvas.clipPath(path)
      canvas.drawBitmap(art, null, rect, null)
      canvas.restore()
      canvas.drawRoundRect(rect, coverCornerRadius, coverCornerRadius, coverBorderPaint)
    }

    val textStartX = padding + coverArtSize + (16f * scale)
    val textMaxWidth = (IMAGE_SIZE_PX - textStartX - padding).toInt()

    val titleLayout =
      buildSingleLineLayout(
        songTitle,
        textMaxWidth,
        mainTextColor,
        20f * scale,
        Typeface.DEFAULT_BOLD,
      )
    val artistLayout =
      buildSingleLineLayout(
        artistName,
        textMaxWidth,
        secondaryTxtColor,
        16f * scale,
        Typeface.DEFAULT,
      )

    val headerTextHeight = titleLayout.height + artistLayout.height + (2f * scale)
    val titleY = padding + coverArtSize / 2f - headerTextHeight / 2f

    canvas.save()
    canvas.translate(textStartX, titleY)
    titleLayout.draw(canvas)
    canvas.translate(0f, titleLayout.height.toFloat() + (2f * scale))
    artistLayout.draw(canvas)
    canvas.restore()

    return padding + coverArtSize
  }

  private fun buildSingleLineLayout(
    text: String,
    maxWidth: Int,
    textColor: Int,
    textSizePx: Float,
    typeface: Typeface,
  ): StaticLayout {
    val paint =
      TextPaint().apply {
        color = textColor
        textSize = textSizePx
        this.typeface = typeface
        isAntiAlias = true
      }
    return StaticLayout.Builder.obtain(text, 0, text.length, paint, maxWidth)
      .setAlignment(Layout.Alignment.ALIGN_NORMAL)
      .setMaxLines(1)
      .setEllipsize(TextUtils.TruncateAt.END)
      .build()
  }

  private fun drawFooter(
    canvas: Canvas,
    context: Context,
    secondaryTxtColor: Int,
    padding: Float,
    scale: Float,
  ): Float {
    val logoBoxSize = 22f * scale
    val logoIconSize = 16f * scale
    val footerY = IMAGE_SIZE_PX - padding - logoBoxSize

    val logoBgPaint =
      Paint().apply {
        color = secondaryTxtColor
        isAntiAlias = true
      }
    canvas.drawOval(
      RectF(padding, footerY, padding + logoBoxSize, footerY + logoBoxSize),
      logoBgPaint,
    )

    context.getDrawable(R.mipmap.ic_launcher)?.toBitmap()?.let { logoBitmap ->
      val logoOffset = (logoBoxSize - logoIconSize) / 2f
      val logoRect =
        RectF(
          padding + logoOffset,
          footerY + logoOffset,
          padding + logoBoxSize - logoOffset,
          footerY + logoBoxSize - logoOffset,
        )
      canvas.drawBitmap(logoBitmap, null, logoRect, Paint().apply { isAntiAlias = true })
    }

    val appName = context.getString(R.string.app_name)
    val appNamePaint =
      TextPaint().apply {
        color = secondaryTxtColor
        textSize = 14f * scale
        typeface = Typeface.DEFAULT_BOLD
        isAntiAlias = true
      }
    val appNameX = padding + logoBoxSize + (8f * scale)
    val appNameY =
      footerY + logoBoxSize / 2f - (appNamePaint.descent() + appNamePaint.ascent()) / 2f
    canvas.drawText(appName, appNameX, appNameY, appNamePaint)

    return footerY
  }

  private fun drawLyricsBody(
    canvas: Canvas,
    lyrics: String,
    lyricsTop: Float,
    lyricsBottom: Float,
    padding: Float,
    mainTextColor: Int,
    lyricsAlignment: Layout.Alignment,
    scale: Float,
  ) {
    val lyricsHeight = lyricsBottom - lyricsTop
    val lyricsWidth = (IMAGE_SIZE_PX - (padding * 2)).toInt()

    val lyricsPaint =
      TextPaint().apply {
        color = mainTextColor
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        isAntiAlias = true
        letterSpacing = 0.005f
      }

    var lyricsTextSize = 50f * scale
    val minLyricsSize = 13f * scale
    var lyricsLayout: StaticLayout

    while (true) {
      lyricsPaint.textSize = lyricsTextSize
      lyricsLayout =
        StaticLayout.Builder.obtain(lyrics, 0, lyrics.length, lyricsPaint, lyricsWidth)
          .setAlignment(lyricsAlignment)
          .setLineSpacing(0f, 1.2f)
          .setIncludePad(false)
          .build()

      if (lyricsLayout.height <= lyricsHeight || lyricsTextSize <= minLyricsSize) break
      lyricsTextSize -= 1f * scale
    }

    val lyricsY =
      if (lyricsLayout.height < lyricsHeight) {
        lyricsTop + (lyricsHeight - lyricsLayout.height) / 2f
      } else {
        lyricsTop
      }

    canvas.save()
    canvas.translate(padding, lyricsY)
    lyricsLayout.draw(canvas)
    canvas.restore()
  }

  internal fun fastBlur(sentBitmap: Bitmap, scale: Float, radius: Int): Bitmap? {
    val width = (sentBitmap.width * scale).roundToInt()
    val height = (sentBitmap.height * scale).roundToInt()
    if (width <= 0 || height <= 0) return null

    val bitmap = Bitmap.createScaledBitmap(sentBitmap, width, height, false)
    val w = bitmap.width
    val h = bitmap.height
    val pix = IntArray(w * h)
    bitmap.getPixels(pix, 0, w, 0, 0, w, h)
    val wm = w - 1
    val hm = h - 1
    val wh = w * h
    val div = radius + radius + 1
    val r = IntArray(wh)
    val g = IntArray(wh)
    val b = IntArray(wh)
    val vmin = IntArray(maxOf(w, h))
    var divsum = div + 1 shr 1
    divsum *= divsum
    val dv = IntArray(256 * divsum) { it / divsum }

    var yw = 0
    var yi = 0
    val stack = Array(div) { IntArray(3) }
    val r1 = radius + 1

    for (y in 0 until h) {
      var bsum = 0
      var gsum = 0
      var rsum = 0
      var boutsum = 0
      var goutsum = 0
      var routsum = 0
      var binsum = 0
      var ginsum = 0
      var rinsum = 0
      for (i in -radius..radius) {
        val p = pix[yi + minOf(wm, maxOf(i, 0))]
        val sir = stack[i + radius]
        sir[0] = p and 0xff0000 shr 16
        sir[1] = p and 0x00ff00 shr 8
        sir[2] = p and 0x0000ff
        val rbs = r1 - abs(i)
        rsum += sir[0] * rbs
        gsum += sir[1] * rbs
        bsum += sir[2] * rbs
        if (i > 0) {
          rinsum += sir[0]
          ginsum += sir[1]
          binsum += sir[2]
        } else {
          routsum += sir[0]
          goutsum += sir[1]
          boutsum += sir[2]
        }
      }
      var stackpointer = radius
      for (x in 0 until w) {
        r[yi] = dv[rsum]
        g[yi] = dv[gsum]
        b[yi] = dv[bsum]
        rsum -= routsum
        gsum -= goutsum
        bsum -= boutsum
        val stackstart = stackpointer - radius + div
        var sir = stack[stackstart % div]
        routsum -= sir[0]
        goutsum -= sir[1]
        boutsum -= sir[2]
        if (y == 0) vmin[x] = minOf(x + radius + 1, wm)
        val p = pix[yw + vmin[x]]
        sir[0] = p and 0xff0000 shr 16
        sir[1] = p and 0x00ff00 shr 8
        sir[2] = p and 0x0000ff
        rinsum += sir[0]
        ginsum += sir[1]
        binsum += sir[2]
        rsum += rinsum
        gsum += ginsum
        bsum += binsum
        stackpointer = (stackpointer + 1) % div
        sir = stack[stackpointer % div]
        routsum += sir[0]
        goutsum += sir[1]
        boutsum += sir[2]
        rinsum -= sir[0]
        ginsum -= sir[1]
        binsum -= sir[2]
        yi++
      }
      yw += w
    }

    for (x in 0 until w) {
      var bsum = 0
      var gsum = 0
      var rsum = 0
      var boutsum = 0
      var goutsum = 0
      var routsum = 0
      var binsum = 0
      var ginsum = 0
      var rinsum = 0
      var yp = -radius * w
      for (i in -radius..radius) {
        yi = maxOf(0, yp) + x
        val sir = stack[i + radius]
        sir[0] = r[yi]
        sir[1] = g[yi]
        sir[2] = b[yi]
        val rbs = r1 - abs(i)
        rsum += sir[0] * rbs
        gsum += sir[1] * rbs
        bsum += sir[2] * rbs
        if (i > 0) {
          rinsum += sir[0]
          ginsum += sir[1]
          binsum += sir[2]
        } else {
          routsum += sir[0]
          goutsum += sir[1]
          boutsum += sir[2]
        }
        if (i < hm) yp += w
      }
      yi = x
      var stackpointer = radius
      for (y in 0 until h) {
        pix[yi] = -0x1000000 or (dv[rsum] shl 16) or (dv[gsum] shl 8) or dv[bsum]
        rsum -= routsum
        gsum -= goutsum
        bsum -= boutsum
        val stackstart = stackpointer - radius + div
        var sir = stack[stackstart % div]
        routsum -= sir[0]
        goutsum -= sir[1]
        boutsum -= sir[2]
        if (x == 0) vmin[y] = minOf(y + r1, hm) * w
        val p = x + vmin[y]
        sir[0] = r[p]
        sir[1] = g[p]
        sir[2] = b[p]
        rinsum += sir[0]
        ginsum += sir[1]
        binsum += sir[2]
        rsum += rinsum
        gsum += ginsum
        bsum += binsum
        stackpointer = (stackpointer + 1) % div
        sir = stack[stackpointer % div]
        routsum += sir[0]
        goutsum += sir[1]
        boutsum += sir[2]
        rinsum -= sir[0]
        ginsum -= sir[1]
        binsum -= sir[2]
        yi += w
      }
    }

    bitmap.setPixels(pix, 0, w, 0, 0, w, h)
    return bitmap
  }

  fun saveBitmapAsFile(context: Context, bitmap: Bitmap, fileName: String): Uri =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val contentValues =
        ContentValues().apply {
          put(MediaStore.MediaColumns.DISPLAY_NAME, "$fileName.png")
          put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
          put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Sonance")
        }
      val uri =
        context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
          ?: throw IllegalStateException("Failed to create new MediaStore record")

      context.contentResolver.openOutputStream(uri)?.use { outputStream ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
      }
      uri
    } else {
      val cachePath = File(context.cacheDir, "images").apply { mkdirs() }
      val imageFile = File(cachePath, "$fileName.png")
      FileOutputStream(imageFile).use { outputStream ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
      }
      FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", imageFile)
    }
}
