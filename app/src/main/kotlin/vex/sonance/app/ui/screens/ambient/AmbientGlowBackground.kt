package vex.sonance.app.ui.screens.ambient

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vex.sonance.app.models.MediaMetadata

private data class GlowOrbSpec(
  val xMin: Float,
  val xMax: Float,
  val xPhase: Float,
  val yMin: Float,
  val yMax: Float,
  val yPhase: Float,
  val radiusMin: Float,
  val radiusMax: Float,
  val radiusPhase: Float,
  val outerAlpha: Float,
  val midAlpha: Float,
)

private val GLOW_ORB_SPECS =
  listOf(
    GlowOrbSpec(0.0f, 1.0f, 0.00f, 0.0f, 0.5f, 0.07f, 0.8f, 1.6f, 0.12f, 0.85f, 0.50f),
    GlowOrbSpec(1.0f, 0.0f, 0.20f, 0.5f, 1.0f, 0.25f, 0.7f, 1.5f, 0.18f, 0.80f, 0.45f),
    GlowOrbSpec(0.2f, 0.8f, 0.33f, 0.8f, 0.2f, 0.36f, 0.6f, 1.4f, 0.29f, 0.75f, 0.40f),
    GlowOrbSpec(0.3f, 0.7f, 0.44f, 0.2f, 0.8f, 0.41f, 0.9f, 1.7f, 0.47f, 0.70f, 0.35f),
    GlowOrbSpec(0.4f, 0.6f, 0.55f, 0.0f, 1.0f, 0.51f, 0.7f, 1.5f, 0.58f, 0.65f, 0.30f),
    GlowOrbSpec(0.0f, 1.0f, 0.66f, 0.5f, 0.7f, 0.62f, 0.8f, 1.8f, 0.69f, 0.60f, 0.25f),
  )

/** Renders an animated multi-orb palette-extracted glow backdrop for the active track artwork. */
@Composable
fun AmbientGlowBackground(mediaMetadata: MediaMetadata?, modifier: Modifier = Modifier) {
  var gradientColors by remember { mutableStateOf<List<Color>>(emptyList()) }
  val context = LocalContext.current

  LaunchedEffect(mediaMetadata?.id) {
    val url = mediaMetadata?.thumbnailUrl ?: return@LaunchedEffect
    val extracted = withContext(Dispatchers.IO) { extractPaletteColors(context, url) }
    if (extracted.isNotEmpty()) {
      gradientColors = extracted
    }
  }

  AnimatedContent(
    targetState = gradientColors,
    transitionSpec = { fadeIn(tween(1200)) togetherWith fadeOut(tween(1200)) },
    label = "GlowAnimatedContent",
    modifier = modifier,
  ) { colors ->
    if (colors.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize())
      return@AnimatedContent
    }

    val infiniteTransition = rememberInfiniteTransition(label = "GlowAnimation")
    val progress by
      infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec =
          infiniteRepeatable(
            animation = tween(20_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
          ),
        label = "glowProgress",
      )

    val orbStates = GLOW_ORB_SPECS.mapIndexed { index, spec ->
      val color = interpolatedPaletteColor(colors, index, progress)
      val cx = oscillate(spec.xMin, spec.xMax, spec.xPhase, progress)
      val cy = oscillate(spec.yMin, spec.yMax, spec.yPhase, progress)
      val radius = oscillate(spec.radiusMin, spec.radiusMax, spec.radiusPhase, progress)
      Triple(color, Offset(cx, cy), radius to (spec.outerAlpha to spec.midAlpha))
    }

    Box(
      modifier =
        Modifier.fillMaxSize().drawWithCache {
          val width = size.width
          val height = size.height
          val baseColor = Color(0xFF050505)
          val brushes = orbStates.map { (color, normalizedCenter, radiusAndAlphas) ->
            val (radiusFactor, alphas) = radiusAndAlphas
            Brush.radialGradient(
              colors =
                listOf(
                  color.copy(alpha = alphas.first),
                  color.copy(alpha = alphas.second),
                  Color.Transparent,
                ),
              center = Offset(width * normalizedCenter.x, height * normalizedCenter.y),
              radius = width * radiusFactor,
            )
          }

          onDrawBehind {
            drawRect(color = baseColor)
            brushes.forEach { brush -> drawRect(brush = brush) }
          }
        }
    )
  }
}

private suspend fun extractPaletteColors(context: Context, imageUrl: String): List<Color> {
  val request =
    ImageRequest.Builder(context).data(imageUrl).size(100, 100).allowHardware(false).build()
  val bitmap =
    runCatching { context.imageLoader.execute(request) }.getOrNull()?.image?.toBitmap()
      ?: return emptyList()

  val fallbackColor = Color.DarkGray.toArgb()
  val palette = Palette.from(bitmap).maximumColorCount(8).resizeBitmapArea(100 * 100).generate()
  return listOf(
      palette.getVibrantColor(fallbackColor),
      palette.getLightVibrantColor(fallbackColor),
      palette.getDarkVibrantColor(fallbackColor),
      palette.getMutedColor(fallbackColor),
      palette.getLightMutedColor(fallbackColor),
      palette.getDarkMutedColor(fallbackColor),
    )
    .map(::Color)
    .distinct()
}

private fun interpolatedPaletteColor(colors: List<Color>, index: Int, progress: Float): Color {
  val size = colors.size
  val position = index.toFloat() + progress * size
  val a = floor(position).toInt() % size
  val b = (a + 1) % size
  val frac = position - floor(position)
  return lerp(
    colors.getOrElse(a) { Color.DarkGray },
    colors.getOrElse(b) { Color.DarkGray },
    frac,
  )
}

private fun oscillate(min: Float, max: Float, phase: Float, progress: Float): Float {
  val wave = sin(2f * PI.toFloat() * (progress + phase))
  return min + (max - min) * ((wave + 1f) * 0.5f)
}
