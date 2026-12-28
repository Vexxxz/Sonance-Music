package vex.sonance.app.system

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.isActive
import vex.sonance.app.constants.DynamicIslandVisualizerStyle

@Composable
internal fun IslandLiquidSpectrum(
  isPlaying: Boolean,
  color: Color,
  style: DynamicIslandVisualizerStyle,
  barWidthDp: Float,
  maxHeightDp: Float,
  modifier: Modifier = Modifier,
) {
  DynamicIslandVisualizerGraphic(
    style = style,
    isPlaying = isPlaying,
    color = color,
    barWidthDp = barWidthDp,
    maxHeightDp = maxHeightDp,
    modifier = modifier,
  )
}

/** Renders the animated audio visualizer inside the Dynamic Island overlay and settings preview. */
@Composable
fun DynamicIslandVisualizerGraphic(
  style: DynamicIslandVisualizerStyle,
  isPlaying: Boolean,
  color: Color,
  barWidthDp: Float = 2.6f,
  maxHeightDp: Float = 16f,
  modifier: Modifier = Modifier,
) {
  val barColor = lerp(color, Color.White, 0.25f)
  val activeWeightState by
    animateFloatAsState(
      targetValue = if (isPlaying) 1f else 0f,
      animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
      label = "spectrumActive",
    )

  val phaseState = remember { mutableFloatStateOf(0f) }
  LaunchedEffect(isPlaying) {
    if (!isPlaying) return@LaunchedEffect
    var lastNanos = 0L
    while (isActive) {
      withFrameNanos { nanos ->
        if (lastNanos != 0L) {
          val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
          phaseState.floatValue = (phaseState.floatValue + dt * 5.2f) % (200f * PI.toFloat())
        }
        lastNanos = nanos
      }
    }
  }

  val primaryWavePath = remember { Path() }
  val fillWavePath = remember { Path() }
  val secondaryWavePath = remember { Path() }

  val totalWidthDp =
    when (style) {
      DynamicIslandVisualizerStyle.BARS -> barWidthDp * 4f + 2.4f * 3f
      DynamicIslandVisualizerStyle.LIQUID_WAVE -> (maxHeightDp * 1.55f).coerceAtLeast(22f)
      DynamicIslandVisualizerStyle.DROPLETS -> (maxHeightDp * 1.45f).coerceAtLeast(20f)
      DynamicIslandVisualizerStyle.RIPPLE -> maxHeightDp.coerceAtLeast(16f)
    }

  Canvas(modifier = modifier.size(width = totalWidthDp.dp, height = maxHeightDp.dp)) {
    val phase = phaseState.floatValue
    val activeWeight = activeWeightState
    when (style) {
      DynamicIslandVisualizerStyle.BARS ->
        drawBarsVisualizer(barColor, barWidthDp.dp.toPx(), phase, activeWeight)
      DynamicIslandVisualizerStyle.LIQUID_WAVE ->
        drawLiquidWaveVisualizer(
          barColor = barColor,
          phase = phase,
          activeWeight = activeWeight,
          primaryWavePath = primaryWavePath,
          fillWavePath = fillWavePath,
          secondaryWavePath = secondaryWavePath,
        )
      DynamicIslandVisualizerStyle.DROPLETS -> drawDropletsVisualizer(barColor, phase, activeWeight)
      DynamicIslandVisualizerStyle.RIPPLE -> drawRippleVisualizer(barColor, phase, activeWeight)
    }
  }
}

private fun DrawScope.drawBarsVisualizer(
  barColor: Color,
  barWidthPx: Float,
  phase: Float,
  activeWeight: Float,
) {
  val w = size.width
  val h = size.height
  val gap = ((w - barWidthPx * 4f) / 3f).coerceAtLeast(1.5.dp.toPx())
  val idle = 0.24f
  val barFracs =
    floatArrayOf(
      0.22f + 0.78f * (0.5f + 0.5f * sin(phase * 1.10f)),
      0.22f + 0.78f * (0.5f + 0.5f * sin(phase * 1.35f + 1.4f)),
      0.22f + 0.78f * (0.5f + 0.5f * sin(phase * 0.95f + 2.7f)),
      0.22f + 0.78f * (0.5f + 0.5f * sin(phase * 1.25f + 4.1f)),
    )
  for (idx in 0..3) {
    val frac = idle + (barFracs[idx] - idle) * activeWeight
    val barH = (h * frac).coerceAtLeast(barWidthPx)
    val x = idx * (barWidthPx + gap)
    val y = (h - barH) / 2f
    drawRoundRect(
      color = barColor,
      topLeft = Offset(x, y),
      size = Size(barWidthPx, barH),
      cornerRadius = CornerRadius(barWidthPx / 2f, barWidthPx / 2f),
    )
  }
}

private fun DrawScope.drawLiquidWaveVisualizer(
  barColor: Color,
  phase: Float,
  activeWeight: Float,
  primaryWavePath: Path,
  fillWavePath: Path,
  secondaryWavePath: Path,
) {
  val w = size.width
  val h = size.height
  val midY = h * 0.52f
  val maxAmp = h * (0.06f + 0.30f * activeWeight)
  val steps = 20
  primaryWavePath.reset()
  fillWavePath.reset()
  secondaryWavePath.reset()

  for (i in 0..steps) {
    val t = i / steps.toFloat()
    val x = t * w
    val envelope = sin(t * PI.toFloat()).coerceAtLeast(0.18f)
    val y1 =
      midY +
        (sin(t * 2.1f * (2f * PI.toFloat()) - phase * 1.25f) * 0.68f +
          cos(t * 1.3f * (2f * PI.toFloat()) - phase * 0.75f) * 0.32f) * maxAmp * envelope
    val y2 =
      midY + sin(t * 1.8f * (2f * PI.toFloat()) - phase * 0.9f + 1.8f) * maxAmp * 0.65f * envelope

    if (i == 0) {
      primaryWavePath.moveTo(x, y1)
      fillWavePath.moveTo(x, h)
      fillWavePath.lineTo(x, y1)
      secondaryWavePath.moveTo(x, y2)
    } else {
      primaryWavePath.lineTo(x, y1)
      fillWavePath.lineTo(x, y1)
      secondaryWavePath.lineTo(x, y2)
    }
  }
  fillWavePath.lineTo(w, h)
  fillWavePath.close()

  drawPath(
    path = fillWavePath,
    brush =
      Brush.verticalGradient(
        colors =
          listOf(barColor.copy(alpha = 0.28f * (0.35f + 0.65f * activeWeight)), Color.Transparent),
        startY = midY - maxAmp,
        endY = h,
      ),
  )
  drawPath(
    path = secondaryWavePath,
    color = barColor.copy(alpha = 0.40f),
    style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
  )
  drawPath(
    path = primaryWavePath,
    brush =
      Brush.horizontalGradient(
        colors = listOf(barColor.copy(alpha = 0.85f), Color.White, barColor.copy(alpha = 0.85f))
      ),
    style = Stroke(width = 1.85.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
  )
}

private fun DrawScope.drawDropletsVisualizer(
  barColor: Color,
  phase: Float,
  activeWeight: Float,
) {
  val w = size.width
  val h = size.height
  val baseR = (h * 0.13f).coerceAtLeast(1.6.dp.toPx())
  val padX = baseR * 1.35f
  val spanX = (w - padX * 2f).coerceAtLeast(1f)
  for (i in 0..3) {
    val x = padX + (i / 3f) * spanX
    val wave = sin(phase * 1.15f - i * 0.95f)
    val y = h * 0.5f + wave * (h * 0.26f) * activeWeight
    val r = baseR * (0.85f + 0.30f * (0.5f + 0.5f * wave) * activeWeight)
    drawCircle(
      color = barColor.copy(alpha = 0.26f * activeWeight),
      radius = r * 1.65f,
      center = Offset(x, y),
    )
    drawCircle(
      color = lerp(barColor, Color.White, 0.20f),
      radius = r,
      center = Offset(x, y),
    )
  }
}

private fun DrawScope.drawRippleVisualizer(
  barColor: Color,
  phase: Float,
  activeWeight: Float,
) {
  val center = Offset(size.width / 2f, size.height / 2f)
  val maxR = (minOf(size.width, size.height) / 2f) * 0.94f
  if (activeWeight > 0.02f) {
    val pA = (phase * 0.24f) % 1f
    val pB = (phase * 0.24f + 0.5f) % 1f
    for (p in floatArrayOf(pA, pB)) {
      val ringR = maxR * (0.24f + 0.72f * p)
      val alpha = sin(p * PI.toFloat()).coerceIn(0f, 1f) * 0.82f * activeWeight
      drawCircle(
        color = barColor.copy(alpha = alpha),
        radius = ringR,
        center = center,
        style = Stroke(width = 1.45.dp.toPx()),
      )
    }
  } else {
    drawCircle(
      color = barColor.copy(alpha = 0.30f),
      radius = maxR * 0.70f,
      center = center,
      style = Stroke(width = 1.1.dp.toPx()),
    )
  }
  val coreBeat = 0.5f + 0.5f * sin(phase * 1.4f)
  val coreR = maxR * (0.25f + 0.09f * coreBeat * activeWeight)
  drawCircle(color = barColor.copy(alpha = 0.30f), radius = coreR * 1.5f, center = center)
  drawCircle(color = Color.White.copy(alpha = 0.92f), radius = coreR, center = center)
}
