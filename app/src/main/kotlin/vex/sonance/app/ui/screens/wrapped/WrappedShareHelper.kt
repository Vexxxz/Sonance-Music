package vex.sonance.app.ui.screens.wrapped

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vex.sonance.app.R
import vex.sonance.app.utils.ComposeToImage

/** Colorway themes available for exported Rewind recap posters. */
enum class WrappedPosterTheme(
  val displayName: String,
  val composeBg: Color,
  val composeAccent: Color,
  val composeHeadline: Color,
  val composeSecondary: Color,
  val bgInt: Int,
  val headlineInt: Int,
  val accentInt: Int,
  val secondaryInt: Int,
) {
  VIOLET_MINT(
    displayName = "Neon Violet",
    composeBg = Color(0xFF2810C0),
    composeAccent = Color(0xFF00F5D4),
    composeHeadline = Color(0xFFFFFFFF),
    composeSecondary = Color(0xFFD8B4FE),
    bgInt = 0xFF2810C0.toInt(),
    headlineInt = 0xFFFFFFFF.toInt(),
    accentInt = 0xFF00F5D4.toInt(),
    secondaryInt = 0xFFD8B4FE.toInt(),
  ),
  OBSIDIAN_GREEN(
    displayName = "Spotify Obsidian",
    composeBg = Color(0xFF121212),
    composeAccent = Color(0xFF1DB954),
    composeHeadline = Color(0xFFFFFFFF),
    composeSecondary = Color(0xFFA7A7A7),
    bgInt = 0xFF121212.toInt(),
    headlineInt = 0xFFFFFFFF.toInt(),
    accentInt = 0xFF1DB954.toInt(),
    secondaryInt = 0xFFA7A7A7.toInt(),
  ),
  FIRE_RED(
    displayName = "Crimson Gold",
    composeBg = Color(0xFFC41E3A),
    composeAccent = Color(0xFFFFDF00),
    composeHeadline = Color(0xFFFFFFFF),
    composeSecondary = Color(0xFFFECACA),
    bgInt = 0xFFC41E3A.toInt(),
    headlineInt = 0xFFFFFFFF.toInt(),
    accentInt = 0xFFFFDF00.toInt(),
    secondaryInt = 0xFFFECACA.toInt(),
  ),
  COBALT_BLUE(
    displayName = "Electric Cobalt",
    composeBg = Color(0xFF1E3A8A),
    composeAccent = Color(0xFF38BDF8),
    composeHeadline = Color(0xFFFFFFFF),
    composeSecondary = Color(0xFFBFDBFE),
    bgInt = 0xFF1E3A8A.toInt(),
    headlineInt = 0xFFFFFFFF.toInt(),
    accentInt = 0xFF38BDF8.toInt(),
    secondaryInt = 0xFFBFDBFE.toInt(),
  ),
  SUNSET_ORANGE(
    displayName = "Sunset Tangerine",
    composeBg = Color(0xFFC2410C),
    composeAccent = Color(0xFFFFFBEB),
    composeHeadline = Color(0xFFFFFFFF),
    composeSecondary = Color(0xFFFED7AA),
    bgInt = 0xFFC2410C.toInt(),
    headlineInt = 0xFFFFFFFF.toInt(),
    accentInt = 0xFFFFFBEB.toInt(),
    secondaryInt = 0xFFFED7AA.toInt(),
  ),
}

/** Renders a 9:16 Rewind poster bitmap and launches a system share chooser. */
object WrappedShareHelper {

  private const val POSTER_WIDTH = 1080
  private const val POSTER_HEIGHT = 1920
  private const val MARGIN_X = 80f
  private const val COL_WIDTH = 430f
  private const val COL_LEFT_X = MARGIN_X
  private const val COL_RIGHT_X = POSTER_WIDTH - MARGIN_X - COL_WIDTH

  suspend fun shareWrappedSummary(
    context: Context,
    data: WrappedData,
    posterTheme: WrappedPosterTheme = WrappedPosterTheme.VIOLET_MINT,
    isStoryFormat: Boolean = true,
  ) =
    withContext(Dispatchers.IO) {
      val bitmap = createBitmap(POSTER_WIDTH, POSTER_HEIGHT)
      val canvas = Canvas(bitmap)

      canvas.drawRect(
        0f,
        0f,
        POSTER_WIDTH.toFloat(),
        POSTER_HEIGHT.toFloat(),
        paint(posterTheme.bgInt),
      )

      val dividerPaint = paint(0x24FFFFFF).apply { strokeWidth = 1.5f }

      drawBrandHeader(context, canvas, data.yearLabel, posterTheme)
      drawEditorialTitle(canvas, posterTheme)

      val trackBitmap = loadArtworkBitmap(context, data.topSong?.thumbnailUrl)
      val artistBitmap = loadArtworkBitmap(context, data.topArtist?.thumbnailUrl)
      drawHeroSection(context, canvas, data, posterTheme, trackBitmap, artistBitmap)

      canvas.drawLine(MARGIN_X, 505f, POSTER_WIDTH - MARGIN_X, 505f, dividerPaint)
      drawTopListsSection(canvas, data, posterTheme)
      canvas.drawLine(MARGIN_X, 1220f, POSTER_WIDTH - MARGIN_X, 1220f, dividerPaint)
      drawStatsShowcase(canvas, data, posterTheme)
      canvas.drawLine(MARGIN_X, 1450f, POSTER_WIDTH - MARGIN_X, 1450f, dividerPaint)
      drawTrioAndWatermark(canvas, data, posterTheme)

      shareBitmapPoster(context, bitmap, data)
    }

  private fun drawBrandHeader(
    context: Context,
    canvas: Canvas,
    yearLabel: String,
    theme: WrappedPosterTheme,
  ) {
    runCatching {
      val logoDrawable =
        ContextCompat.getDrawable(context, R.drawable.ic_launcher_nobg) ?: return@runCatching
      val logoSize = 56
      val logoBmp = Bitmap.createBitmap(logoSize, logoSize, Bitmap.Config.ARGB_8888)
      logoDrawable.setBounds(0, 0, logoSize, logoSize)
      logoDrawable.setTint(theme.headlineInt)
      logoDrawable.draw(Canvas(logoBmp))
      canvas.drawBitmap(logoBmp, MARGIN_X, 115f, null)
    }

    val wordmarkPaint =
      paint(theme.headlineInt, size = 38f, bold = true).apply { letterSpacing = -0.04f }
    canvas.drawText("Sonance", MARGIN_X + 70f, 156f, wordmarkPaint)

    val yearPaint =
      paint(theme.accentInt, size = 28f, bold = true).apply {
        textAlign = Paint.Align.RIGHT
        letterSpacing = 0.14f
      }
    canvas.drawText("$yearLabel WRAPPED", POSTER_WIDTH - MARGIN_X, 156f, yearPaint)
  }

  private fun drawEditorialTitle(canvas: Canvas, theme: WrappedPosterTheme) {
    val tagPaint = paint(theme.accentInt, size = 22f, bold = true).apply { letterSpacing = 0.18f }
    canvas.drawText("YOUR YEAR IN SOUND", MARGIN_X, 230f, tagPaint)

    val titlePaint =
      paint(theme.headlineInt, size = 54f, bold = true).apply { letterSpacing = -0.04f }
    canvas.drawText("MY TOP TRACKS & ARTISTS", MARGIN_X, 292f, titlePaint)
  }

  private fun drawHeroSection(
    context: Context,
    canvas: Canvas,
    data: WrappedData,
    theme: WrappedPosterTheme,
    trackBitmap: Bitmap?,
    artistBitmap: Bitmap?,
  ) {
    val heroY = 340f
    val heroArtSize = 145f
    val labelPaint = paint(theme.accentInt, size = 19f, bold = true).apply { letterSpacing = 0.12f }
    val titlePaint = paint(theme.headlineInt, size = 32f, bold = true)
    val subPaint = paint(theme.secondaryInt, size = 23f)

    val playCount = data.topSongStats?.songCountListened ?: 12
    drawHeroEntry(
      context = context,
      canvas = canvas,
      colX = COL_LEFT_X,
      heroY = heroY,
      artSize = heroArtSize,
      bitmap = trackBitmap,
      fallbackIconRes = R.drawable.music_note,
      tag = "TOP TRACK",
      title = data.topSong?.title ?: "Various",
      subtitleLine1 = data.topSong.wrappedArtistsText,
      subtitleLine2 = "Played $playCount times",
      theme = theme,
      labelPaint = labelPaint,
      titlePaint = titlePaint,
      subPaint = subPaint,
    )

    drawHeroEntry(
      context = context,
      canvas = canvas,
      colX = COL_RIGHT_X,
      heroY = heroY,
      artSize = heroArtSize,
      bitmap = artistBitmap,
      fallbackIconRes = R.drawable.person,
      tag = "TOP ARTIST",
      title = data.topArtist?.title ?: "Various",
      subtitleLine1 = "#1 In Heavy Rotation",
      subtitleLine2 = "${data.uniqueArtistsCount} artists explored",
      theme = theme,
      labelPaint = labelPaint,
      titlePaint = titlePaint,
      subPaint = subPaint,
    )
  }

  private fun drawHeroEntry(
    context: Context,
    canvas: Canvas,
    colX: Float,
    heroY: Float,
    artSize: Float,
    bitmap: Bitmap?,
    @DrawableRes fallbackIconRes: Int,
    tag: String,
    title: String,
    subtitleLine1: String,
    subtitleLine2: String,
    theme: WrappedPosterTheme,
    labelPaint: Paint,
    titlePaint: Paint,
    subPaint: Paint,
  ) {
    val rect = RectF(colX, heroY, colX + artSize, heroY + artSize)
    if (bitmap != null) {
      drawRoundedBitmap(canvas, bitmap, rect, 14f)
    } else {
      canvas.drawRoundRect(rect, 14f, 14f, paint(0x22FFFFFF))
      runCatching {
        val drawable = ContextCompat.getDrawable(context, fallbackIconRes) ?: return@runCatching
        val iconSize = 64
        val left = (rect.left + (artSize - iconSize) / 2f).toInt()
        val top = (rect.top + (artSize - iconSize) / 2f).toInt()
        drawable.setBounds(left, top, left + iconSize, top + iconSize)
        drawable.setTint(theme.headlineInt)
        drawable.draw(canvas)
      }
    }

    val infoX = colX + artSize + 20f
    val textWidth = COL_WIDTH - artSize - 20f
    canvas.drawText(tag, infoX, heroY + 28f, labelPaint)
    canvas.drawText(titlePaint.truncate(title, textWidth), infoX, heroY + 66f, titlePaint)
    canvas.drawText(subPaint.truncate(subtitleLine1, textWidth), infoX, heroY + 98f, subPaint)
    canvas.drawText(subtitleLine2, infoX, heroY + 126f, subPaint)
  }

  private fun drawTopListsSection(
    canvas: Canvas,
    data: WrappedData,
    theme: WrappedPosterTheme,
  ) {
    val colHeaderPaint =
      paint(theme.accentInt, size = 24f, bold = true).apply { letterSpacing = 0.16f }
    canvas.drawText("MY TOP SONGS", COL_LEFT_X, 555f, colHeaderPaint)
    canvas.drawText("MY TOP ARTISTS", COL_RIGHT_X, 555f, colHeaderPaint)

    val rank01Paint = paint(theme.accentInt, size = 34f, bold = true)
    val rankOtherPaint = paint(0x88FFFFFF.toInt(), size = 34f, bold = true)
    val rowTitlePaint = paint(theme.headlineInt, size = 31f, bold = true)
    val rowSubPaint = paint(theme.secondaryInt, size = 22f)

    drawRankedColumn(
      canvas = canvas,
      colX = COL_LEFT_X,
      items = data.top5Songs.take(5).map { it.title to it.wrappedArtistsText },
      rank01Paint = rank01Paint,
      rankOtherPaint = rankOtherPaint,
      titlePaint = rowTitlePaint,
      subPaint = rowSubPaint,
    )
    drawRankedColumn(
      canvas = canvas,
      colX = COL_RIGHT_X,
      items =
        data.top5Artists.take(5).mapIndexed { index, artist ->
          artist.title to if (index == 0) "Top Rotation Artist" else "Featured Creator"
        },
      rank01Paint = rank01Paint,
      rankOtherPaint = rankOtherPaint,
      titlePaint = rowTitlePaint,
      subPaint = rowSubPaint,
    )
  }

  private fun drawRankedColumn(
    canvas: Canvas,
    colX: Float,
    items: List<Pair<String, String>>,
    rank01Paint: Paint,
    rankOtherPaint: Paint,
    titlePaint: Paint,
    subPaint: Paint,
  ) {
    val rowStartY = 620f
    val rowStep = 115f
    val contentWidth = COL_WIDTH - 55f
    items.forEachIndexed { i, (title, subtitle) ->
      val itemY = rowStartY + i * rowStep
      val rankPaint = if (i == 0) rank01Paint else rankOtherPaint
      canvas.drawText("0${i + 1}", colX, itemY + 12f, rankPaint)
      canvas.drawText(titlePaint.truncate(title, contentWidth), colX + 55f, itemY - 6f, titlePaint)
      canvas.drawText(subPaint.truncate(subtitle, contentWidth), colX + 55f, itemY + 28f, subPaint)
    }
  }

  private fun drawStatsShowcase(
    canvas: Canvas,
    data: WrappedData,
    theme: WrappedPosterTheme,
  ) {
    val statsY = 1270f
    val colHeaderPaint =
      paint(theme.accentInt, size = 24f, bold = true).apply { letterSpacing = 0.16f }
    val rowSubPaint = paint(theme.secondaryInt, size = 22f)

    canvas.drawText("TOTAL MINUTES", COL_LEFT_X, statsY, colHeaderPaint)
    val statNumberPaint =
      paint(theme.headlineInt, size = 92f, bold = true).apply { letterSpacing = -0.04f }
    canvas.drawText("${data.totalMinutes}", COL_LEFT_X, statsY + 90f, statNumberPaint)
    val hoursVal = String.format(Locale.US, "%.1f", data.totalMinutes / 60f)
    canvas.drawText(
      "$hoursVal hours of uninterrupted soundtrack",
      COL_LEFT_X,
      statsY + 138f,
      rowSubPaint,
    )

    canvas.drawText("SONIC PERSONA", COL_RIGHT_X, statsY, colHeaderPaint)
    val personaTitlePaint =
      paint(theme.headlineInt, size = 46f, bold = true).apply { letterSpacing = -0.02f }
    canvas.drawText(data.dominantVibe.uppercase(), COL_RIGHT_X, statsY + 74f, personaTitlePaint)

    val quote =
      when (data.dominantVibe) {
        "Musical Nomad" -> "Your taste spans worlds, moods, and eras."
        "Certified Audiophile" -> "Music listened with pure intent."
        "Infinite Playlist Curator" -> "Uncovering diamonds before the crowd."
        else -> "Deeply connected to the frequency."
      }
    canvas.drawText(quote, COL_RIGHT_X, statsY + 126f, rowSubPaint)
  }

  private fun drawTrioAndWatermark(
    canvas: Canvas,
    data: WrappedData,
    theme: WrappedPosterTheme,
  ) {
    val trioY = 1515f
    val trioPaint = paint(theme.headlineInt, size = 24f, bold = true)
    val trioAccentPaint = paint(theme.accentInt, size = 24f, bold = true)

    canvas.drawText("${data.uniqueSongsCount} SONGS PLAYED", MARGIN_X, trioY, trioPaint)
    canvas.drawText(
      "${data.uniqueArtistsCount} ARTISTS DISCOVERED",
      MARGIN_X + 330f,
      trioY,
      trioPaint,
    )
    canvas.drawText("SONANCE", MARGIN_X + 710f, trioY, trioAccentPaint)

    val footerPaint =
      paint(0x88FFFFFF.toInt(), size = 21f, bold = true).apply {
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.16f
      }
    canvas.drawText(
      "CRAFTED WITH SONANCE • ${data.yearLabel} REWIND",
      POSTER_WIDTH / 2f,
      1750f,
      footerPaint,
    )
  }

  private suspend fun loadArtworkBitmap(context: Context, url: String?): Bitmap? {
    if (url.isNullOrBlank()) return null
    return runCatching {
      val request =
        ImageRequest.Builder(context).data(url).size(400, 400).allowHardware(false).build()
      val result =
        context.imageLoader.execute(request).let { initial ->
          if (initial is ErrorResult) {
            context.imageLoader.execute(
              request.newBuilder().networkCachePolicy(CachePolicy.READ_ONLY).build()
            )
          } else {
            initial
          }
        }
      (result as? SuccessResult)?.image?.toBitmap()
    }
      .getOrNull()
  }

  private fun shareBitmapPoster(context: Context, bitmap: Bitmap, data: WrappedData) {
    try {
      val uri = savePosterUri(context, bitmap, data.yearLabel)
      val intent =
        Intent(Intent.ACTION_SEND).apply {
          type = "image/png"
          putExtra(Intent.EXTRA_STREAM, uri)
          putExtra(
            Intent.EXTRA_TEXT,
            "Here is my ${data.yearLabel} Rewind on Sonance! 🎵\nTop Song: ${data.topSong?.title ?: "Various"}\nTop Artist: ${data.topArtist?.title ?: "Various"}\nPersona: ${data.dominantVibe}",
          )
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
      val chooser =
        Intent.createChooser(intent, "Share Sonance Rewind").apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      context.startActivity(chooser)
    } catch (e: Exception) {
      e.printStackTrace()
    }
  }

  private fun savePosterUri(context: Context, bitmap: Bitmap, yearLabel: String): Uri =
    try {
      ComposeToImage.saveBitmapAsFile(
        context = context,
        bitmap = bitmap,
        fileName = "Sonance_Rewind_${yearLabel}_${System.currentTimeMillis()}",
      )
    } catch (_: Exception) {
      val cacheDir = File(context.cacheDir, "images").apply { mkdirs() }
      val imageFile = File(cacheDir, "Sonance_Rewind_${System.currentTimeMillis()}.png")
      FileOutputStream(imageFile).use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
      }
      FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", imageFile)
    }

  private fun drawRoundedBitmap(
    canvas: Canvas,
    bitmap: Bitmap,
    rect: RectF,
    cornerRadius: Float,
  ) {
    val scale = maxOf(rect.width() / bitmap.width, rect.height() / bitmap.height)
    val dx = rect.left + (rect.width() - bitmap.width * scale) / 2f
    val dy = rect.top + (rect.height() - bitmap.height * scale) / 2f
    val matrix =
      Matrix().apply {
        setScale(scale, scale)
        postTranslate(dx, dy)
      }
    val paint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader =
          BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(matrix)
          }
        isFilterBitmap = true
      }
    canvas.drawRoundRect(rect, cornerRadius, cornerRadius, paint)
  }

  private fun Paint.truncate(text: String, maxWidth: Float): String {
    if (measureText(text) <= maxWidth) return text
    var len = text.length
    while (len > 0 && measureText(text.take(len) + "…") > maxWidth) {
      len--
    }
    return if (len > 0) text.take(len) + "…" else ""
  }

  private fun paint(colorInt: Int, size: Float = 0f, bold: Boolean = false): Paint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = colorInt
      if (size > 0f) textSize = size
      typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }
}
