package echo.music.iad1tya.ui.component

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.ui.theme.SonanceColors
import echo.music.iad1tya.ui.theme.SonanceShapes
import echo.music.iad1tya.utils.makeTimeString
import kotlin.math.roundToInt

/**
 * Sonance Signature Interaction: Precision Scrubbing (Acoustic Timeline)
 * Design Authority: DESIGN.md Section 7.2
 *
 * Implements:
 * 1. Touch-down timeline dilation (4dp -> 8dp).
 * 2. Floating time capsule with active resolution (1x, 0.5x, 0.25x).
 * 3. Dual-speed vertical fine-tuning resolution.
 * 4. Crisp haptic detents.
 */
@Composable
fun SonanceScrubber(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = Color.Unspecified,
    inactiveColor: Color = Color.Unspecified,
    thumbColor: Color = Color.Unspecified
) {
    val palette = LocalSonancePalette.current
    val effectiveActive = if (activeColor != Color.Unspecified) activeColor else palette.accent
    val effectiveInactive = if (inactiveColor != Color.Unspecified) inactiveColor else palette.border
    val effectiveThumb = if (thumbColor != Color.Unspecified) thumbColor else palette.textHigh

    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current

    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(0f) }
    var verticalDistancePx by remember { mutableFloatStateOf(0f) }

    val currentFraction = if (isDragging) {
        dragProgress
    } else if (durationMs > 0) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    // Scrub Speed Rate based on vertical pull distance
    val scrubRate = when {
        verticalDistancePx < -70f * density.density -> 0.25f
        verticalDistancePx < -30f * density.density -> 0.5f
        else -> 1.0f
    }

    val trackHeight by animateDpAsState(
        targetValue = if (isDragging) 8.dp else 4.dp,
        label = "TrackHeight"
    )
    val thumbSize by animateDpAsState(
        targetValue = if (isDragging) 18.dp else 12.dp,
        label = "ThumbSize"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            val widthPx = constraints.maxWidth.toFloat()

            // Floating Time Capsule (Shown during drag)
            if (isDragging && durationMs > 0) {
                val previewTimeMs = (currentFraction * durationMs).toLong()
                val remainingTimeMs = (durationMs - previewTimeMs).coerceAtLeast(0)
                val thumbX = currentFraction * widthPx
                val capsuleWidthDp = 120.dp
                val capsuleWidthPx = with(density) { capsuleWidthDp.toPx() }
                val clampedX = (thumbX - capsuleWidthPx / 2f).coerceIn(0f, widthPx - capsuleWidthPx)

                Box(
                    modifier = Modifier
                        .offset { IntOffset(clampedX.roundToInt(), -40.dp.roundToPx()) }
                        .clip(SonanceShapes.Pill)
                        .background(palette.elevated)
                        .border(1.dp, palette.borderHighlight, SonanceShapes.Pill)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = makeTimeString(previewTimeMs),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textHigh
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "(${scrubRate}x)",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = effectiveActive
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "-${makeTimeString(remainingTimeMs)}",
                            fontSize = 11.sp,
                            color = palette.textMedium
                        )
                    }
                }
            }

            // Inactive Background Track
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .clip(CircleShape)
                    .background(effectiveInactive)
            )

            // Active Progress Track
            Box(
                modifier = Modifier
                    .fillMaxWidth(currentFraction)
                    .height(trackHeight)
                    .clip(CircleShape)
                    .background(effectiveActive)
            )

            // Thumb Indicator
            Box(
                modifier = Modifier
                    .offset {
                        val offsetPx = (currentFraction * widthPx - thumbSize.toPx() / 2f).roundToInt()
                        IntOffset(offsetPx.coerceAtLeast(0), 0)
                    }
                    .size(thumbSize)
                    .clip(CircleShape)
                    .background(effectiveThumb)
                    .border(1.5.dp, palette.background, CircleShape)
            )

            // Gesture Detector Layer
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .pointerInput(durationMs) {
                        detectTapGestures { offset ->
                            if (widthPx > 0 && durationMs > 0) {
                                val targetFraction = (offset.x / widthPx).coerceIn(0f, 1f)
                                onSeek((targetFraction * durationMs).toLong())
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    }
                    .pointerInput(durationMs) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                isDragging = true
                                dragProgress = (offset.x / widthPx).coerceIn(0f, 1f)
                                verticalDistancePx = 0f
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDragEnd = {
                                isDragging = false
                                if (durationMs > 0) {
                                    onSeek((dragProgress * durationMs).toLong())
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            },
                            onDragCancel = {
                                isDragging = false
                            }
                        ) { change, dragAmount ->
                            change.consume()
                            verticalDistancePx += dragAmount.y
                            val deltaFraction = (dragAmount.x / widthPx) * scrubRate
                            dragProgress = (dragProgress + deltaFraction).coerceIn(0f, 1f)
                        }
                    }
            )
        }

        // Time Labels Row (Precision Timestamps)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val displayPos = if (isDragging && durationMs > 0) (dragProgress * durationMs).toLong() else positionMs

            Text(
                text = makeTimeString(displayPos),
                fontSize = 12.sp,
                color = palette.textMedium,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = if (durationMs > 0) makeTimeString(durationMs) else "",
                fontSize = 12.sp,
                color = palette.textMedium,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}
