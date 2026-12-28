package vex.sonance.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vex.sonance.app.R

internal data class WidgetArtworkBundle(
  val raw: Bitmap?,
  val circular: Bitmap?,
  val rounded: Bitmap?,
  val banner: Bitmap?,
  val accentColor: Int,
)

/**
 * Loads, caches, and renders widget bitmaps (rounded covers, circular thumbnails, vinyl discs, and
 * dynamic palette accents) for [SonanceMusicWidgetManager].
 */
internal class WidgetArtworkRenderer(private val context: Context) {
  private var cachedUri: String? = null
  private var cachedBundle: WidgetArtworkBundle? = null
  private val baseVinylCache = HashMap<Triple<Int, Int, Boolean>, Bitmap>(6)

  fun clearCachedBitmaps() {
    cachedUri = null
    cachedBundle = null
    synchronized(baseVinylCache) {
      baseVinylCache.clear()
    }
  }

  suspend fun resolveArtwork(artworkUri: String?): WidgetArtworkBundle {
    val existing = cachedBundle
    if (artworkUri != null && artworkUri == cachedUri && existing?.raw != null) {
      return existing
    }

    val raw = artworkUri?.let { loadAlbumArt(it, 400) }
    val bundle =
      WidgetArtworkBundle(
        raw = raw,
        circular = raw?.let(::getCircularBitmap),
        rounded = raw?.let { getRoundedCornerBitmap(it, 36f) },
        banner = raw?.let { getRoundedCornerBitmap(it, 44f) },
        accentColor = extractAccentColor(raw),
      )
    cachedUri = artworkUri
    cachedBundle = bundle
    return bundle
  }

  private suspend fun loadAlbumArt(artworkUri: String, size: Int = 200): Bitmap? =
    withContext(Dispatchers.IO) {
      runCatching {
        val request =
          ImageRequest.Builder(context)
            .data(artworkUri)
            .size(size, size)
            .allowHardware(false)
            .build()
        context.imageLoader.execute(request).image?.toBitmap()
      }
        .getOrNull()
    }

  fun getRoundedCornerBitmap(bitmap: Bitmap, cornerRadius: Float): Bitmap {
    val size = minOf(bitmap.width, bitmap.height)
    val xOffset = (bitmap.width - size) / 2
    val yOffset = (bitmap.height - size) / 2
    val squareBitmap = Bitmap.createBitmap(bitmap, xOffset, yOffset, size, size)

    val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    val paint =
      Paint().apply {
        isAntiAlias = true
        isFilterBitmap = true
        shader = BitmapShader(squareBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
      }
    canvas.drawRoundRect(
      RectF(0f, 0f, size.toFloat(), size.toFloat()),
      cornerRadius,
      cornerRadius,
      paint,
    )

    if (squareBitmap != bitmap) {
      squareBitmap.recycle()
    }
    return output
  }

  fun getCircularBitmap(bitmap: Bitmap): Bitmap {
    val size = minOf(bitmap.width, bitmap.height)
    val xOffset = (bitmap.width - size) / 2
    val yOffset = (bitmap.height - size) / 2
    val squareBitmap = Bitmap.createBitmap(bitmap, xOffset, yOffset, size, size)

    val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    val paint =
      Paint().apply {
        isAntiAlias = true
        isFilterBitmap = true
        shader = BitmapShader(squareBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
      }
    val radius = size / 2f
    canvas.drawCircle(radius, radius, radius, paint)

    if (squareBitmap != bitmap) {
      squareBitmap.recycle()
    }
    return output
  }

  fun getCircularDefaultIcon(): Bitmap {
    val drawable = context.getDrawable(R.drawable.widget_turntable_default_art)!!
    val size = 300
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, size, size)
    drawable.draw(canvas)
    return bitmap
  }

  fun getRoundedDefaultIcon(cornerRadius: Float): Bitmap {
    val drawable = context.packageManager.getApplicationIcon(context.packageName)
    val size = 300
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, size, size)
    drawable.draw(canvas)
    return getRoundedCornerBitmap(bitmap, cornerRadius)
  }

  fun createVinylDiscBitmap(
    centerArt: Bitmap?,
    rotationDegrees: Float,
    discSize: Int = 300,
    hasShadow: Boolean = false,
  ): Bitmap {
    val artKey = System.identityHashCode(centerArt)
    val cacheKey = Triple(artKey, discSize, hasShadow)
    val baseDisc =
      synchronized(baseVinylCache) {
        if (baseVinylCache.size > 6) {
          baseVinylCache.clear()
        }
        baseVinylCache.getOrPut(cacheKey) {
          buildBaseVinylDiscBitmap(centerArt = centerArt, discSize = discSize, hasShadow = hasShadow)
        }
      }
    if (rotationDegrees == 0f) {
      return baseDisc
    }
    val rotated = Bitmap.createBitmap(discSize, discSize, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(rotated)
    val center = discSize / 2f
    canvas.rotate(rotationDegrees, center, center)
    canvas.drawBitmap(baseDisc, 0f, 0f, null)
    return rotated
  }

  private fun buildBaseVinylDiscBitmap(
    centerArt: Bitmap?,
    discSize: Int,
    hasShadow: Boolean,
  ): Bitmap {
    val bitmap = Bitmap.createBitmap(discSize, discSize, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val center = discSize / 2f
    val radius = center - if (hasShadow) 14f else 8f

    if (hasShadow) {
      val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x30000000 }
      canvas.drawCircle(center + 2f, center + 4f, radius, shadowPaint)
    }

    val discPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF141517.toInt()
        style = Paint.Style.FILL
      }
    canvas.drawCircle(center, center, radius, discPaint)

    val groovePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f
        color = 0x22FFFFFF
      }
    var r = radius * 0.48f
    val maxGroove = radius * 0.94f
    while (r < maxGroove) {
      canvas.drawCircle(center, center, r, groovePaint)
      r += radius * 0.05f
    }

    val sheenPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader =
          SweepGradient(
            center,
            center,
            intArrayOf(0x00FFFFFF, 0x1EFFFFFF, 0x00FFFFFF, 0x1EFFFFFF, 0x00FFFFFF),
            floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f),
          )
        style = Paint.Style.FILL
      }
    canvas.drawCircle(center, center, radius, sheenPaint)

    val labelRadius = radius * 0.44f
    if (centerArt != null) {
      val circularArt = getCircularBitmap(centerArt)
      val src = Rect(0, 0, circularArt.width, circularArt.height)
      val dst =
        RectF(
          center - labelRadius,
          center - labelRadius,
          center + labelRadius,
          center + labelRadius,
        )
      canvas.drawBitmap(
        circularArt,
        src,
        dst,
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
      )
      circularArt.recycle()
    } else {
      val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF7C3AED.toInt() }
      canvas.drawCircle(center, center, labelRadius, fallbackPaint)
    }

    val rimPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        color = 0x55FFFFFF
      }
    canvas.drawCircle(center, center, labelRadius, rimPaint)

    val holePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFF0D0E10.toInt()
      }
    val holeBezelPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = 0x99D1D5DB.toInt()
      }
    val holeRadius = radius * 0.075f
    canvas.drawCircle(center, center, holeRadius, holePaint)
    canvas.drawCircle(center, center, holeRadius, holeBezelPaint)

    return bitmap
  }

  private fun extractAccentColor(bitmap: Bitmap?): Int {
    if (bitmap == null) return DEFAULT_ACCENT_COLOR
    return runCatching {
        val palette = Palette.from(bitmap).maximumColorCount(16).generate()
        palette.vibrantSwatch?.rgb
          ?: palette.lightVibrantSwatch?.rgb
          ?: palette.dominantSwatch?.rgb
          ?: DEFAULT_ACCENT_COLOR
      }
      .getOrDefault(DEFAULT_ACCENT_COLOR)
  }

  companion object {
    const val DEFAULT_ACCENT_COLOR = 0xFFA855F7.toInt()
  }
}
