package echo.music.iad1tya.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.ui.theme.SonanceColors
import echo.music.iad1tya.ui.theme.SonanceShapes
import kotlinx.coroutines.launch

/**
 * Sonance Signature Interaction: Reactive Artwork (Living Soundstage)
 * Design Authority: DESIGN.md Section 7.1
 *
 * Implements:
 * 1. Ambient chromatic bloom with low-frequency acoustic amplitude breathing.
 * 2. Tactile micro-tilt with spring physics snap-back on release.
 * 3. 1dp hairline optical boundary without muddy drop shadows.
 */
@Composable
fun SonanceArtwork(
    artworkUrl: String?,
    modifier: Modifier = Modifier,
    shape: Shape = SonanceShapes.Card,
    isPlaying: Boolean = false,
    bloomColor: Color = Color.Unspecified,
    enableMicroTilt: Boolean = true,
    contentDescription: String? = null
) {
    val palette = LocalSonancePalette.current
    val effectiveBloomColor = if (bloomColor != Color.Unspecified) bloomColor else palette.accent
    val scope = rememberCoroutineScope()
    val rotationX = remember { Animatable(0f) }
    val rotationY = remember { Animatable(0f) }

    // Acoustic Breathing Animation
    val infiniteTransition = rememberInfiniteTransition(label = "AcousticBreathing")
    val breathingScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "BreathingScale"
    )

    val currentBloomScale = if (isPlaying) breathingScale else 1.0f

    Box(
        modifier = modifier
            .drawBehind {
                if (isPlaying) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = (size.minDimension / 1.6f) * currentBloomScale
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                effectiveBloomColor.copy(alpha = 0.32f),
                                effectiveBloomColor.copy(alpha = 0.10f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = radius
                        ),
                        radius = radius,
                        center = center
                    )
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .graphicsLayer {
                    this.rotationX = rotationX.value
                    this.rotationY = rotationY.value
                    cameraDistance = 12f * density
                }
                .then(
                    if (enableMicroTilt) {
                        Modifier.pointerInput(Unit) {
                            detectDragGestures(
                                onDragEnd = {
                                    scope.launch {
                                        launch {
                                            rotationX.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(
                                                    dampingRatio = 0.75f,
                                                    stiffness = Spring.StiffnessMediumLow
                                                )
                                            )
                                        }
                                        launch {
                                            rotationY.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(
                                                    dampingRatio = 0.75f,
                                                    stiffness = Spring.StiffnessMediumLow
                                                )
                                            )
                                        }
                                    }
                                },
                                onDragCancel = {
                                    scope.launch {
                                        rotationX.snapTo(0f)
                                        rotationY.snapTo(0f)
                                    }
                                }
                            ) { change, dragAmount ->
                                change.consume()
                                val newRotX = (rotationX.value - dragAmount.y * 0.08f).coerceIn(-4.5f, 4.5f)
                                val newRotY = (rotationY.value + dragAmount.x * 0.08f).coerceIn(-4.5f, 4.5f)
                                scope.launch {
                                    rotationX.snapTo(newRotX)
                                    rotationY.snapTo(newRotY)
                                }
                            }
                        }
                    } else Modifier
                )
                .clip(shape)
                .background(palette.card)
                .border(1.dp, palette.border, shape)
        ) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(artworkUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                error = painterResource(R.drawable.ic_launcher_nobg),
                fallback = painterResource(R.drawable.ic_launcher_nobg),
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
