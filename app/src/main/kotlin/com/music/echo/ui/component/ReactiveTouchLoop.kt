package echo.music.iad1tya.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Sonance Signature Interaction: Reactive Touch Loop (Tactile Acoustic Response)
 * Design Authority: DESIGN.md Section 6 & Phase 4 Corrective Directive
 *
 * Principles:
 * 1. Tactile Micro-Scale: 0.985x physical acoustic compression under touch.
 * 2. Crisp Haptic Tick: Low-latency tactile feedback on press down.
 * 3. Bounded Acoustic Bloom: Subtle luminance wash bounded to element geometry.
 * 4. Zero Trailing Circles: No cursor-following circles that distract from content.
 * 5. Transparent Pass-Through: Zero delay or consumption of single-tap, click, or scroll.
 */
@Stable
internal class ReactiveTouchState(
    private val scope: CoroutineScope,
    private val haptic: HapticFeedback,
    private val pressScale: Float = 0.985f
) {
    val scaleAnim = Animatable(1f)
    val bloomAlphaAnim = Animatable(0f)
    private var animJob: Job? = null

    fun onPress() {
        try {
            haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
        } catch (_: Exception) {}

        animJob?.cancel()
        animJob = scope.launch {
            launch {
                scaleAnim.animateTo(
                    targetValue = pressScale,
                    animationSpec = spring(
                        dampingRatio = 0.75f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
            launch {
                bloomAlphaAnim.animateTo(
                    targetValue = 0.08f,
                    animationSpec = tween(durationMillis = 100, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    fun onRelease() {
        animJob?.cancel()
        animJob = scope.launch {
            launch {
                scaleAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.75f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
            launch {
                bloomAlphaAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
                )
            }
        }
    }
}

/**
 * Attaches the Sonance Reactive Touch Loop tactile feedback to any interactive element.
 */
fun Modifier.reactiveTouchLoop(
    accentColor: Color = Color.Unspecified,
    maxRadius: Dp = 44.dp,
    enabled: Boolean = true,
    pressScale: Float = 0.985f
): Modifier = composed {
    if (!enabled) return@composed this

    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val touchState = remember { ReactiveTouchState(scope, haptic, pressScale) }

    val resolvedAccent = if (accentColor != Color.Unspecified) {
        accentColor
    } else {
        LocalSonancePalette.current.accent
    }

    this
        .graphicsLayer {
            val scale = touchState.scaleAnim.value
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                touchState.onPress()

                val pointerId: PointerId = down.id
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == pointerId }
                    if (change == null || !change.pressed) {
                        touchState.onRelease()
                        break
                    }
                }
            }
        }
        .drawWithContent {
            drawContent()

            val alpha = touchState.bloomAlphaAnim.value
            if (alpha > 0.005f) {
                drawRect(
                    color = resolvedAccent.copy(alpha = alpha),
                    size = size
                )
            }
        }
}
