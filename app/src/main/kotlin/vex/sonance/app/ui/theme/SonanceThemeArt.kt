package vex.sonance.app.ui.theme

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vex.sonance.app.ui.component.LocalScreenBackdrop
import vex.sonance.app.ui.component.LocalStaticGlassBackdrop
import vex.sonance.app.ui.component.StaticGlassBackdrop
import vex.sonance.app.ui.component.backdrop.backdrops.LayerBackdrop
import vex.sonance.app.ui.component.backdrop.backdrops.layerBackdrop
import vex.sonance.app.ui.component.glassSaturation
import vex.sonance.app.utils.ComposeToImage

/**
 * Atmospheric thematic vector line art motifs for Sonance themes. Pure Compose Canvas drawing: zero
 * bitmap memory allocation and 0 KB asset footprint.
 */
fun DrawScope.drawThemeArt(
  themeId: SonanceThemeId,
  strokeColor: Color,
  strokeWidth: Dp = 1.75.dp,
) {
  val strokeStyle =
    Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

  when (themeId) {
    SonanceThemeId.SAKURA_PETAL -> drawSakuraCard(strokeColor, strokeStyle)
    SonanceThemeId.OBSIDIAN -> drawObsidianCard(strokeColor, strokeStyle)
    SonanceThemeId.COSMIC_AMETHYST -> drawCosmicCard(strokeColor, strokeStyle)
    SonanceThemeId.MIDNIGHT_ABYSS -> drawAbyssCard(strokeColor, strokeStyle)
    SonanceThemeId.ALPINE_GLADE -> drawAlpineCard(strokeColor, strokeStyle)
    SonanceThemeId.MATCHA_MIST -> drawMatchaCard(strokeColor, strokeStyle)
    SonanceThemeId.ROAST_TIMBER -> drawTimberCard(strokeColor, strokeStyle)
    SonanceThemeId.TERRACOTTA_DAWN -> drawTerracottaCard(strokeColor, strokeStyle)
  }
}

/**
 * Full-page atmospheric vector art spanning the viewport across botanical, celestial, and
 * topographic contour themes.
 */
fun DrawScope.drawFullPageThemeArt(
  themeId: SonanceThemeId,
  strokeColor: Color,
  strokeWidth: Dp = 1.85.dp,
  baseAlpha: Float = 1f,
) {
  val baseWidth = strokeWidth.toPx()
  val palette =
    ThemeArtPalette(
      boldStroke =
        Stroke(width = baseWidth * 1.25f, cap = StrokeCap.Round, join = StrokeJoin.Round),
      stroke = Stroke(width = baseWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
      fineStroke =
        Stroke(width = baseWidth * 0.80f, cap = StrokeCap.Round, join = StrokeJoin.Round),
      coreAlpha = (baseAlpha * 1.42f).coerceIn(0f, 1f),
      midAlpha = (baseAlpha * 1.12f).coerceIn(0f, 1f),
      softAlpha = (baseAlpha * 0.78f).coerceIn(0f, 1f),
      washAlpha = (baseAlpha * 0.24f).coerceIn(0f, 1f),
    )

  when (themeId) {
    SonanceThemeId.SAKURA_PETAL -> drawSakuraFullPage(strokeColor, palette)
    SonanceThemeId.COSMIC_AMETHYST -> drawCosmicFullPage(strokeColor, baseAlpha, palette)
    SonanceThemeId.MATCHA_MIST -> drawMatchaFullPage(strokeColor, baseAlpha, palette)
    SonanceThemeId.ALPINE_GLADE -> drawAlpineFullPage(strokeColor, palette)
    SonanceThemeId.MIDNIGHT_ABYSS -> drawAbyssFullPage(strokeColor, baseAlpha, palette)
    SonanceThemeId.ROAST_TIMBER -> drawTimberFullPage(strokeColor, baseAlpha, palette)
    SonanceThemeId.TERRACOTTA_DAWN -> drawTerracottaFullPage(strokeColor, baseAlpha, palette)
    SonanceThemeId.OBSIDIAN -> drawObsidianFullPage(strokeColor, palette)
  }
}

/** Global atmospheric background watermark delegating to [ThematicFullPageBackground]. */
@Composable
fun ThematicBackgroundWatermark(
  modifier: Modifier = Modifier,
  themeId: SonanceThemeId = LocalSonancePalette.current.themeId,
  strokeColor: Color = LocalSonancePalette.current.accent,
  alpha: Float = if (LocalSonancePalette.current.isDark) 0.14f else 0.13f,
  strokeWidth: Dp = 1.65.dp,
) {
  ThematicFullPageBackground(
    modifier = modifier,
    themeId = themeId,
    strokeColor = strokeColor,
    alpha = alpha,
    strokeWidth = strokeWidth,
  )
}

/**
 * Full-page atmospheric background canvas rendering the curated thematic vector motif with a subtle
 * top/bottom readability scrim so headers and filter rows remain unobstructed.
 */
@Composable
fun ThematicFullPageBackground(
  modifier: Modifier = Modifier,
  themeId: SonanceThemeId = LocalSonancePalette.current.themeId,
  strokeColor: Color = LocalSonancePalette.current.accent,
  alpha: Float = if (LocalSonancePalette.current.isDark) 0.14f else 0.13f,
  strokeWidth: Dp = 1.65.dp,
  captureBackdrop: Boolean = true,
) {
  val bgColor = LocalSonancePalette.current.background
  val screenBackdrop =
    if (captureBackdrop && LocalStaticGlassBackdrop.current == null) {
      LocalScreenBackdrop.current as? LayerBackdrop
    } else {
      null
    }
  val canvasModifier =
    if (screenBackdrop != null) modifier.layerBackdrop(screenBackdrop) else modifier
  Canvas(modifier = canvasModifier) {
    if (screenBackdrop != null) {
      drawRect(bgColor)
    }
    drawFullPageThemeArt(
      themeId = themeId,
      strokeColor = strokeColor,
      strokeWidth = strokeWidth,
      baseAlpha = alpha,
    )
    drawRect(
      brush =
        Brush.verticalGradient(
          0.0f to bgColor.copy(alpha = 0.72f),
          0.26f to Color.Transparent,
          0.84f to Color.Transparent,
          1.0f to bgColor.copy(alpha = 0.60f),
        )
    )
  }
}

/**
 * Renders [ThematicFullPageBackground] at 0.25x scale once off the UI thread, applies vibrancy and
 * StackBlur, and returns an immutable [StaticGlassBackdrop] texture for fast scrolling glass cards.
 */
suspend fun buildStaticScreenGlassBackdrop(
  themeId: SonanceThemeId,
  bgColor: Color,
  strokeColor: Color,
  isDark: Boolean,
  density: Float,
  widthPx: Int,
  heightPx: Int,
  blurRadiusDp: Float,
  vibrancy: Float,
): StaticGlassBackdrop? =
  withContext(Dispatchers.Default) {
    if (widthPx <= 0 || heightPx <= 0 || density <= 0f) return@withContext null
    val scale = 0.25f
    val bmpW = (widthPx * scale).roundToInt().coerceAtLeast(1)
    val bmpH = (heightPx * scale).roundToInt().coerceAtLeast(1)
    val baseAlpha = if (isDark) 0.14f else 0.13f

    val rawBitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
    val composeBitmap = rawBitmap.asImageBitmap()
    val drawScope = CanvasDrawScope()
    drawScope.draw(
      density = Density(density * scale, 1f),
      layoutDirection = LayoutDirection.Ltr,
      canvas = Canvas(composeBitmap),
      size = Size(bmpW.toFloat(), bmpH.toFloat()),
    ) {
      drawRect(bgColor)
      drawFullPageThemeArt(
        themeId = themeId,
        strokeColor = strokeColor,
        strokeWidth = 1.65.dp,
        baseAlpha = baseAlpha,
      )
      drawRect(
        brush =
          Brush.verticalGradient(
            0.0f to bgColor.copy(alpha = 0.72f),
            0.26f to Color.Transparent,
            0.84f to Color.Transparent,
            1.0f to bgColor.copy(alpha = 0.60f),
          )
      )
    }

    var workingBitmap = rawBitmap
    val saturation = glassSaturation(vibrancy)
    if (abs(saturation - 1f) > 0.01f) {
      val satBitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
      val androidCanvas = android.graphics.Canvas(satBitmap)
      val colorMatrix = android.graphics.ColorMatrix().apply { setSaturation(saturation) }
      val paint =
        android.graphics.Paint().apply {
          colorFilter = android.graphics.ColorMatrixColorFilter(colorMatrix)
        }
      androidCanvas.drawBitmap(workingBitmap, 0f, 0f, paint)
      workingBitmap.recycle()
      workingBitmap = satBitmap
    }

    val blurPx = (blurRadiusDp.coerceIn(0f, 100f) * density * scale).roundToInt().coerceIn(0, 25)
    if (blurPx >= 1) {
      val blurred = ComposeToImage.fastBlur(workingBitmap, 1f, blurPx)
      if (blurred != null && blurred !== workingBitmap) {
        workingBitmap.recycle()
        workingBitmap = blurred
      }
    }

    workingBitmap.prepareToDraw()
    StaticGlassBackdrop(
      image = workingBitmap.asImageBitmap(),
      widthPx = widthPx,
      heightPx = heightPx,
    )
  }
