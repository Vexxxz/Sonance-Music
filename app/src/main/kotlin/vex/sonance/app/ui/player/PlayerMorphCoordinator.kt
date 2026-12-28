package vex.sonance.app.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import coil3.compose.AsyncImage
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import vex.sonance.app.R
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.utils.resize

/**
 * Coordinates continuous bounds and artwork geometry between collapsed mini-players and the
 * expanded full player so expansion/collapse morphs directly from the active dock card.
 */
@Stable
class PlayerMorphCoordinator {
  var rootOriginInWindow by mutableStateOf(Offset.Zero)
  var miniCardBoundsInRoot by mutableStateOf<Rect?>(null)
  var miniCardCornerDp by mutableFloatStateOf(24f)
  var miniArtBoundsInRoot by mutableStateOf<Rect?>(null)
  var miniArtCornerDp by mutableFloatStateOf(10f)
  var fullArtBoundsInRoot by mutableStateOf<Rect?>(null)
  var fullArtCornerDp by mutableFloatStateOf(24f)
  var sheetProgress by mutableFloatStateOf(0f)
  var isScrollCondensed by mutableStateOf(false)
  var isActivelyScrolling by mutableStateOf(false)
  var scrollVelocityImpulse by mutableFloatStateOf(0f)
  var isMiniQuickTrayExpanded by mutableStateOf(false)
  var hasExpandedDockAccessory by mutableStateOf(false)
  var vinylAngleDeg by mutableFloatStateOf(0f)

  fun updateMiniCard(coords: LayoutCoordinates, cornerDp: Float) {
    if (sheetProgress >= 0.02f || !coords.isAttached) return
    val topLeft = coords.positionInWindow() - rootOriginInWindow
    miniCardBoundsInRoot =
      Rect(
        left = topLeft.x,
        top = topLeft.y,
        right = topLeft.x + coords.size.width.toFloat(),
        bottom = topLeft.y + coords.size.height.toFloat(),
      )
    miniCardCornerDp = cornerDp
  }

  fun updateMiniArt(coords: LayoutCoordinates, cornerDp: Float) {
    if (sheetProgress >= 0.02f || !coords.isAttached) return
    val topLeft = coords.positionInWindow() - rootOriginInWindow
    miniArtBoundsInRoot =
      Rect(
        left = topLeft.x,
        top = topLeft.y,
        right = topLeft.x + coords.size.width.toFloat(),
        bottom = topLeft.y + coords.size.height.toFloat(),
      )
    miniArtCornerDp = cornerDp
  }

  fun updateFullArt(coords: LayoutCoordinates, cornerDp: Float) {
    if (sheetProgress <= 0.88f || !coords.isAttached) return
    val topLeft = coords.positionInWindow() - rootOriginInWindow
    fullArtBoundsInRoot =
      Rect(
        left = topLeft.x,
        top = topLeft.y,
        right = topLeft.x + coords.size.width.toFloat(),
        bottom = topLeft.y + coords.size.height.toFloat(),
      )
    fullArtCornerDp = cornerDp
  }

  fun isArtworkBridgeActive(reducedMotion: Boolean): Boolean =
    !reducedMotion &&
      miniArtBoundsInRoot != null &&
      sheetProgress in 0.015f..0.93f
}

val LocalPlayerMorphCoordinator = compositionLocalOf<PlayerMorphCoordinator?> { null }

@Composable
fun ProvidePlayerMorphCoordinator(
  coordinator: PlayerMorphCoordinator,
  content: @Composable () -> Unit,
) {
  CompositionLocalProvider(LocalPlayerMorphCoordinator provides coordinator, content = content)
}

@Composable
fun PlayerMorphArtworkBridge(
  mediaMetadata: MediaMetadata?,
  coordinator: PlayerMorphCoordinator,
  containerWidthPx: Float,
  containerHeightPx: Float,
  cropAlbumArt: Boolean,
  reducedMotion: Boolean,
) {
  if (mediaMetadata == null || !coordinator.isArtworkBridgeActive(reducedMotion)) return
  val startRect = coordinator.miniArtBoundsInRoot ?: return
  if (containerWidthPx <= 0f || containerHeightPx <= 0f) return

  val fallbackSize = minOf(containerWidthPx * 0.74f, containerHeightPx * 0.36f)
  val fallbackLeft = (containerWidthPx - fallbackSize) / 2f
  val fallbackTop = containerHeightPx * 0.145f
  val endRect =
    coordinator.fullArtBoundsInRoot
      ?: Rect(
        left = fallbackLeft,
        top = fallbackTop,
        right = fallbackLeft + fallbackSize,
        bottom = fallbackTop + fallbackSize,
      )

  val p = coordinator.sheetProgress.coerceIn(0f, 1f)
  val t = (p / 0.88f).coerceIn(0f, 1f)
  val eased = t * t * (3f - 2f * t)
  val arcSin = sin(eased * PI).toFloat()

  // Curved arc flight with playful tilt, subtle mid-air pop, and soft landing squish.
  val arcOffsetX = arcSin * (if (startRect.left < endRect.left) 18f else -18f) * (densityScaleForArc(containerWidthPx))
  val arcLiftY = -arcSin * (containerHeightPx * 0.032f)
  val curLeft = lerp(startRect.left, endRect.left, eased) + arcOffsetX
  val curTop = lerp(startRect.top, endRect.top, eased) + arcLiftY
  val curWidth = lerp(startRect.width, endRect.width, eased).coerceAtLeast(1f)
  val curHeight = lerp(startRect.height, endRect.height, eased).coerceAtLeast(1f)
  val curCornerDp = lerp(coordinator.miniArtCornerDp, coordinator.fullArtCornerDp, eased)
  val airTiltDeg = arcSin * -3.6f
  val normalizedStartSpin = ((coordinator.vinylAngleDeg % 360f) + 360f) % 360f
  val unwindTargetSpin = if (normalizedStartSpin > 180f) 360f else 0f
  val bridgedSpinDeg = lerp(normalizedStartSpin, unwindTargetSpin, eased)
  val airScaleX = 1f + arcSin * 0.055f
  val airScaleY = 1f + arcSin * 0.045f - (if (t > 0.82f) ((1f - t) / 0.18f) * 0.025f else 0f)
  val bridgeAlpha =
    when {
      p < 0.06f -> (p / 0.06f).coerceIn(0f, 1f)
      p > 0.82f -> (1f - (p - 0.82f) / 0.11f).coerceIn(0f, 1f)
      else -> 1f
    }

  val density = LocalDensity.current
  val colors = SonanceStageTokens.colors
  val widthDp = with(density) { curWidth.toDp() }
  val heightDp = with(density) { curHeight.toDp() }
  val shape = RoundedCornerShape(curCornerDp.dp)
  val artworkUrl = remember(mediaMetadata.id, mediaMetadata.thumbnailUrl) {
    mediaMetadata.thumbnailUrl?.resize(1200, 1200) ?: mediaMetadata.thumbnailUrl
  }

  Box(
    modifier =
      Modifier.offset { IntOffset(curLeft.roundToInt(), curTop.roundToInt()) }
        .size(width = widthDp, height = heightDp)
        .graphicsLayer {
          alpha = bridgeAlpha
          scaleX = airScaleX
          scaleY = airScaleY
          rotationZ = bridgedSpinDeg + airTiltDeg
        }
        .shadow(elevation = (10f * eased + 2f).dp, shape = shape, clip = false)
        .clip(shape)
        .background(colors.sleeve)
        .border(1.dp, colors.borderStrong.copy(alpha = 0.75f), shape)
  ) {
    AsyncImage(
      model = artworkUrl,
      placeholder = painterResource(R.drawable.music_note),
      error = painterResource(R.drawable.music_note),
      contentDescription = null,
      contentScale = if (cropAlbumArt) ContentScale.Crop else ContentScale.Fit,
      modifier = Modifier.fillMaxSize(),
    )
  }
}

private fun densityScaleForArc(containerWidthPx: Float): Float =
  (containerWidthPx / 1080f).coerceIn(0.65f, 1.5f)
