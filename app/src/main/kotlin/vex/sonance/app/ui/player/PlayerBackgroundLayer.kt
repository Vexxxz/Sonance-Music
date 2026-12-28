package vex.sonance.app.ui.player

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.size.Size as CoilSize
import vex.sonance.app.canvas.CanvasArtwork
import vex.sonance.app.constants.PlayerBackgroundStyle
import vex.sonance.app.ui.component.backdrop.backdrops.LayerBackdrop
import vex.sonance.app.ui.component.backdrop.backdrops.layerBackdrop

@Composable
internal fun PlayerBackgroundLayer(
  context: Context,
  playerBackground: PlayerBackgroundStyle,
  bottomSheetBackgroundColor: Color,
  useGlassPlayer: Boolean,
  playerBackdrop: LayerBackdrop,
  backgroundThumbnailUrl: String?,
  gradientColors: List<Color>,
  useDarkTheme: Boolean,
  showInlineLyrics: Boolean,
  isCanvasActive: Boolean,
  enableCanvas: Boolean,
  canvasArtwork: CanvasArtwork?,
  showCanvas: Boolean,
  isPlaying: Boolean,
  backgroundAlphaProvider: () -> Float,
) {
  Box(
    modifier =
      Modifier.fillMaxSize().background(bottomSheetBackgroundColor).let {
        if (useGlassPlayer) it.layerBackdrop(playerBackdrop) else it
      }
  ) {
    when (playerBackground) {
      PlayerBackgroundStyle.BLUR ->
        BlurPlayerBackground(
          context = context,
          backgroundThumbnailUrl = backgroundThumbnailUrl,
          useDarkTheme = useDarkTheme,
          bottomSheetBackgroundColor = bottomSheetBackgroundColor,
          backgroundAlphaProvider = backgroundAlphaProvider,
        )
      PlayerBackgroundStyle.GRADIENT ->
        GradientPlayerBackground(
          gradientColors = gradientColors,
          useDarkTheme = useDarkTheme,
          bottomSheetBackgroundColor = bottomSheetBackgroundColor,
          backgroundAlphaProvider = backgroundAlphaProvider,
        )
      PlayerBackgroundStyle.GLOW_ANIMATED ->
        GlowAnimatedPlayerBackground(
          gradientColors = gradientColors,
          useDarkTheme = useDarkTheme,
          bottomSheetBackgroundColor = bottomSheetBackgroundColor,
          backgroundAlphaProvider = backgroundAlphaProvider,
        )
      PlayerBackgroundStyle.APPLE_MUSIC ->
        AppleMusicPlayerBackground(
          context = context,
          backgroundThumbnailUrl = backgroundThumbnailUrl,
          useDarkTheme = useDarkTheme,
          bottomSheetBackgroundColor = bottomSheetBackgroundColor,
          showInlineLyrics = showInlineLyrics,
          isCanvasActive = isCanvasActive,
          backgroundAlphaProvider = backgroundAlphaProvider,
        )
      PlayerBackgroundStyle.LIVE_MESH,
      PlayerBackgroundStyle.LIQUID_GLASS ->
        LiveMeshPlayerBackground(
          context = context,
          backgroundThumbnailUrl = backgroundThumbnailUrl,
          useDarkTheme = useDarkTheme,
          bottomSheetBackgroundColor = bottomSheetBackgroundColor,
          backgroundAlphaProvider = backgroundAlphaProvider,
        )
      PlayerBackgroundStyle.DEFAULT -> Unit
    }

    if (enableCanvas && canvasArtwork != null && showCanvas) {
      CanvasOverlayBackground(
        canvasArtwork = canvasArtwork,
        isPlaying = isPlaying,
        showInlineLyrics = showInlineLyrics,
        useDarkTheme = useDarkTheme,
        bottomSheetBackgroundColor = bottomSheetBackgroundColor,
        backgroundAlphaProvider = backgroundAlphaProvider,
      )
    }
  }
}

@Composable
private fun BlurPlayerBackground(
  context: Context,
  backgroundThumbnailUrl: String?,
  useDarkTheme: Boolean,
  bottomSheetBackgroundColor: Color,
  backgroundAlphaProvider: () -> Float,
) {
  AnimatedContent(
    targetState = backgroundThumbnailUrl,
    transitionSpec = { fadeIn(tween(800)).togetherWith(fadeOut(tween(800))) },
    label = "blurBackground",
  ) { thumbnailUrl ->
    if (thumbnailUrl != null) {
      Box(modifier = Modifier.graphicsLayer { alpha = backgroundAlphaProvider() }) {
        AsyncImage(
          model =
            ImageRequest.Builder(context)
              .data(thumbnailUrl)
              .size(100, 100)
              .allowHardware(false)
              .build(),
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize().blur(if (useDarkTheme) 150.dp else 100.dp),
        )
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(
                if (useDarkTheme) {
                  Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.3f), Color.Black.copy(alpha = 0.3f))
                  )
                } else {
                  Brush.verticalGradient(
                    listOf(
                      bottomSheetBackgroundColor.copy(alpha = 0.52f),
                      bottomSheetBackgroundColor.copy(alpha = 0.88f),
                    )
                  )
                }
              )
        )
      }
    }
  }
}

@Composable
private fun GradientPlayerBackground(
  gradientColors: List<Color>,
  useDarkTheme: Boolean,
  bottomSheetBackgroundColor: Color,
  backgroundAlphaProvider: () -> Float,
) {
  AnimatedContent(
    targetState = gradientColors,
    transitionSpec = { fadeIn(tween(800)).togetherWith(fadeOut(tween(800))) },
    label = "gradientBackground",
  ) { colors ->
    if (colors.isNotEmpty()) {
      val colorStops =
        if (useDarkTheme) {
          if (colors.size >= 3) {
            arrayOf(0.0f to colors[0], 0.5f to colors[1], 1.0f to colors[2])
          } else {
            arrayOf(0.0f to colors[0], 0.6f to colors[0].copy(alpha = 0.7f), 1.0f to Color.Black)
          }
        } else {
          val accentWash = colors[0].copy(alpha = 0.38f)
          val midWash = colors.getOrElse(1) { colors[0] }.copy(alpha = 0.16f)
          arrayOf(
            0.0f to accentWash,
            0.42f to midWash,
            0.78f to bottomSheetBackgroundColor.copy(alpha = 0.92f),
            1.0f to bottomSheetBackgroundColor,
          )
        }
      val scrimModifier =
        if (useDarkTheme) Modifier.background(Color.Black.copy(alpha = 0.2f)) else Modifier
      Box(
        Modifier.fillMaxSize()
          .graphicsLayer { alpha = backgroundAlphaProvider() }
          .background(Brush.verticalGradient(colorStops = colorStops))
          .then(scrimModifier)
      )
    }
  }
}

private data class GlowBlobSpec(
  val xMin: Float,
  val xMax: Float,
  val xPhase: Float,
  val yMin: Float,
  val yMax: Float,
  val yPhase: Float,
  val rMin: Float,
  val rMax: Float,
  val rPhase: Float,
  val centerAlpha: Float,
  val midAlpha: Float,
)

private val GlowBlobs =
  listOf(
    GlowBlobSpec(0.0f, 1.0f, 0.00f, 0.0f, 0.5f, 0.07f, 0.8f, 1.6f, 0.12f, 0.85f, 0.50f),
    GlowBlobSpec(1.0f, 0.0f, 0.20f, 0.5f, 1.0f, 0.25f, 0.7f, 1.5f, 0.18f, 0.80f, 0.45f),
    GlowBlobSpec(0.2f, 0.8f, 0.33f, 0.8f, 0.2f, 0.36f, 0.6f, 1.4f, 0.29f, 0.75f, 0.40f),
    GlowBlobSpec(0.3f, 0.7f, 0.44f, 0.2f, 0.8f, 0.41f, 0.9f, 1.7f, 0.47f, 0.70f, 0.35f),
    GlowBlobSpec(0.4f, 0.6f, 0.55f, 0.0f, 1.0f, 0.51f, 0.7f, 1.5f, 0.58f, 0.65f, 0.30f),
    GlowBlobSpec(0.0f, 1.0f, 0.66f, 0.5f, 0.7f, 0.62f, 0.8f, 1.8f, 0.69f, 0.60f, 0.25f),
  )

@Composable
private fun GlowAnimatedPlayerBackground(
  gradientColors: List<Color>,
  useDarkTheme: Boolean,
  bottomSheetBackgroundColor: Color,
  backgroundAlphaProvider: () -> Float,
) {
  AnimatedContent(
    targetState = gradientColors,
    transitionSpec = { fadeIn(tween(1200)) togetherWith fadeOut(tween(1200)) },
    label = "GlowAnimatedContent",
  ) { colors ->
    if (colors.isNotEmpty()) {
      val infiniteTransition = rememberInfiniteTransition(label = "GlowAnimation")
      val progress by
        infiniteTransition.animateFloat(
          initialValue = 0f,
          targetValue = 1f,
          animationSpec =
            infiniteRepeatable(
              animation = tween(20000, easing = LinearEasing),
              repeatMode = RepeatMode.Restart,
            ),
          label = "glowProgress",
        )

      val rotatedColors =
        List(GlowBlobs.size) { idx -> rotatedGradientColorAt(colors, progress, idx) }

      Box(
        modifier =
          Modifier.fillMaxSize()
            .graphicsLayer { alpha = backgroundAlphaProvider() }
            .drawWithCache {
              val width = size.width
              val height = size.height
              val baseColor = if (useDarkTheme) Color(0xFF050505) else bottomSheetBackgroundColor
              val alphaScale = if (useDarkTheme) 1f else 0.34f
              val brushes = GlowBlobs.mapIndexed { idx, spec ->
                val color = rotatedColors[idx]
                val ox = oscillateValue(spec.xMin, spec.xMax, progress, spec.xPhase)
                val oy = oscillateValue(spec.yMin, spec.yMax, progress, spec.yPhase)
                val radius = oscillateValue(spec.rMin, spec.rMax, progress, spec.rPhase)
                Brush.radialGradient(
                  colors =
                    listOf(
                      color.copy(alpha = spec.centerAlpha * alphaScale),
                      color.copy(alpha = spec.midAlpha * alphaScale),
                      Color.Transparent,
                    ),
                  center = Offset(width * ox, height * oy),
                  radius = width * radius,
                )
              }

              onDrawBehind {
                drawRect(color = baseColor)
                brushes.forEach { drawRect(brush = it) }
                if (!useDarkTheme) {
                  drawRect(
                    brush =
                      Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.65f to bottomSheetBackgroundColor.copy(alpha = 0.55f),
                        1.0f to bottomSheetBackgroundColor.copy(alpha = 0.88f),
                      )
                  )
                }
              }
            }
      )
    }
  }
}

@Composable
private fun AppleMusicPlayerBackground(
  context: Context,
  backgroundThumbnailUrl: String?,
  useDarkTheme: Boolean,
  bottomSheetBackgroundColor: Color,
  showInlineLyrics: Boolean,
  isCanvasActive: Boolean,
  backgroundAlphaProvider: () -> Float,
) {
  AnimatedContent(
    targetState = backgroundThumbnailUrl,
    transitionSpec = { fadeIn(tween(1200)).togetherWith(fadeOut(tween(1200))) },
    label = "appleMusicBackground",
  ) { thumbnailUrl ->
    if (thumbnailUrl != null) {
      Box(modifier = Modifier.fillMaxSize().graphicsLayer { alpha = backgroundAlphaProvider() }) {
        AsyncImage(
          model =
            ImageRequest.Builder(context)
              .data(thumbnailUrl)
              .size(128, 128)
              .allowHardware(false)
              .build(),
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize().blur(150.dp),
        )

        val clearArtworkAlpha by
          animateFloatAsState(
            targetValue = if (showInlineLyrics || isCanvasActive) 0f else 1f,
            animationSpec = tween(500),
            label = "clearArtworkAlpha",
          )

        Box(
          modifier =
            Modifier.fillMaxWidth()
              .fillMaxHeight(0.68f)
              .alpha(clearArtworkAlpha)
              .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
              .drawWithContent {
                drawContent()
                drawRect(
                  brush =
                    Brush.verticalGradient(
                      colorStops =
                        arrayOf(
                          0.00f to Color.Black,
                          0.70f to Color.Black,
                          0.88f to Color.Black.copy(alpha = 0.4f),
                          1.00f to Color.Transparent,
                        )
                    ),
                  blendMode = BlendMode.DstIn,
                )
              }
        ) {
          AsyncImage(
            model =
              ImageRequest.Builder(context).data(thumbnailUrl).size(CoilSize.ORIGINAL).build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }

        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(
                if (useDarkTheme) {
                  Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.05f), Color.Black.copy(alpha = 0.4f))
                  )
                } else {
                  Brush.verticalGradient(
                    listOf(
                      bottomSheetBackgroundColor.copy(alpha = 0.14f),
                      bottomSheetBackgroundColor.copy(alpha = 0.88f),
                    )
                  )
                }
              )
        )
      }
    }
  }
}

@Composable
private fun LiveMeshPlayerBackground(
  context: Context,
  backgroundThumbnailUrl: String?,
  useDarkTheme: Boolean,
  bottomSheetBackgroundColor: Color,
  backgroundAlphaProvider: () -> Float,
) {
  val infiniteTransition = rememberInfiniteTransition(label = "liveMeshRotation")
  val anchorRotation by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = -360f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(80000, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "anchorRotation",
    )
  val fastRotation by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(40000, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "fastRotation",
    )
  val slowRotation by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(60000, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "slowRotation",
    )

  AnimatedContent(
    targetState = backgroundThumbnailUrl,
    transitionSpec = { fadeIn(tween(1500)).togetherWith(fadeOut(tween(1500))) },
    label = "liveMeshBackground",
  ) { thumbnailUrl ->
    if (thumbnailUrl != null) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .graphicsLayer { alpha = backgroundAlphaProvider() }
            .graphicsLayer {
              scaleX = 1.7f
              scaleY = 1.7f
            }
      ) {
        val colorFilter = remember {
          ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.8f) })
        }
        val request =
          remember(thumbnailUrl) {
            ImageRequest.Builder(context)
              .data(thumbnailUrl)
              .size(128, 128)
              .allowHardware(false)
              .build()
          }

        AsyncImage(
          model = request,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          colorFilter = colorFilter,
          modifier =
            Modifier.fillMaxSize().blur(100.dp).graphicsLayer { rotationZ = anchorRotation },
        )

        AsyncImage(
          model = request,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          colorFilter = colorFilter,
          alignment = Alignment.TopStart,
          modifier =
            Modifier.fillMaxSize().blur(120.dp).graphicsLayer {
              rotationZ = fastRotation
              alpha = 0.6f
            },
        )

        AsyncImage(
          model = request,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          colorFilter = colorFilter,
          alignment = Alignment.BottomEnd,
          modifier =
            Modifier.fillMaxSize().blur(120.dp).graphicsLayer {
              rotationZ = slowRotation
              alpha = 0.5f
            },
        )

        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(
                if (useDarkTheme) Color.Black.copy(alpha = 0.2f)
                else bottomSheetBackgroundColor.copy(alpha = 0.56f)
              )
        )
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(
                Brush.verticalGradient(
                  listOf(
                    Color.Transparent,
                    if (useDarkTheme) Color.Black.copy(alpha = 0.25f)
                    else bottomSheetBackgroundColor.copy(alpha = 0.86f),
                  )
                )
              )
        )
      }
    }
  }
}

@Composable
private fun CanvasOverlayBackground(
  canvasArtwork: CanvasArtwork,
  isPlaying: Boolean,
  showInlineLyrics: Boolean,
  useDarkTheme: Boolean,
  bottomSheetBackgroundColor: Color,
  backgroundAlphaProvider: () -> Float,
) {
  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Color.Black)
        .graphicsLayer { alpha = backgroundAlphaProvider() }
  ) {
    CanvasArtworkPlayer(
      primaryUrl = canvasArtwork.animated,
      fallbackUrl = canvasArtwork.videoUrl,
      isPlaying = isPlaying,
      clipStartMs = canvasArtwork.clipStartMs,
      clipEndMs = canvasArtwork.clipEndMs,
      modifier = Modifier.fillMaxSize(),
    )

    // Keep Canvas full-screen edge-to-edge on all themes (including light themes) with a subtle
    // dark edge vignette instead of opaque light scrims that wash out the top and bottom.
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              colorStops =
                arrayOf(
                  0.00f to Color.Black.copy(alpha = 0.38f),
                  0.14f to Color.Black.copy(alpha = 0.08f),
                  0.32f to Color.Transparent,
                  0.60f to Color.Transparent,
                  0.80f to Color.Black.copy(alpha = 0.54f),
                  1.00f to Color.Black.copy(alpha = 0.86f),
                )
            )
          )
    )

    val lyricsDimAlpha by
      animateFloatAsState(
        targetValue = if (showInlineLyrics) 0.52f else 0f,
        animationSpec = tween(400),
        label = "lyricsDimAlpha",
      )
    if (lyricsDimAlpha > 0f) {
      Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = lyricsDimAlpha)))
    }
  }
}

private fun rotatedGradientColorAt(colors: List<Color>, progress: Float, blobIndex: Int): Color {
  if (colors.isEmpty()) return Color.Black
  if (colors.size == 1) return colors[0]
  val scaled = ((progress * colors.size + blobIndex) % colors.size + colors.size) % colors.size
  val idx = scaled.toInt() % colors.size
  val nextIdx = (idx + 1) % colors.size
  val frac = scaled - scaled.toInt()
  return androidx.compose.ui.graphics.lerp(colors[idx], colors[nextIdx], frac)
}

private fun oscillateValue(min: Float, max: Float, progress: Float, phase: Float): Float {
  val wave = (kotlin.math.sin(((progress + phase) * 2.0 * kotlin.math.PI)).toFloat() + 1f) * 0.5f
  return min + (max - min) * wave
}
