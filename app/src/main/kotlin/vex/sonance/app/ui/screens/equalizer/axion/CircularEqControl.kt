package vex.sonance.app.ui.screens.equalizer.axion

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import vex.sonance.app.R

private val AXIS_ANGLES = doubleArrayOf(-PI / 2, -PI / 2 + 2 * PI / 3, -PI / 2 + 4 * PI / 3)

/** Interactive 3-axis radial equalizer dial controlling Mid, Bass, and Treble bands. */
@Composable
fun CircularEqControl(
  bass: Float,
  mid: Float,
  treble: Float,
  enabled: Boolean,
  onBassChange: (Float) -> Unit,
  onMidChange: (Float) -> Unit,
  onTrebleChange: (Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val textMeasurer = rememberTextMeasurer()
  val primary = MaterialTheme.colorScheme.primary
  val primaryContainer = MaterialTheme.colorScheme.primaryContainer
  val outline = MaterialTheme.colorScheme.outline
  val onSurface = MaterialTheme.colorScheme.onSurface
  val surfaceContainer = MaterialTheme.colorScheme.surfaceContainerLow
  val labelStyle = TextStyle(fontSize = 11.sp, color = onSurface)
  val valueStyle = TextStyle(fontSize = 13.sp, color = onSurface)

  val labelMid = stringResource(R.string.eq_label_mid)
  val labelBass = stringResource(R.string.eq_label_bass)
  val labelTreble = stringResource(R.string.eq_label_treble)

  var activeAxis by remember { mutableIntStateOf(-1) }
  val currentBassChange by rememberUpdatedState(onBassChange)
  val currentMidChange by rememberUpdatedState(onMidChange)
  val currentTrebleChange by rememberUpdatedState(onTrebleChange)

  fun dispatchToAxis(axisIdx: Int, value: Float) {
    when (axisIdx) {
      0 -> currentMidChange(value)
      1 -> currentBassChange(value)
      2 -> currentTrebleChange(value)
    }
  }

  Canvas(
    modifier =
      modifier.pointerInput(enabled) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
          val down = awaitFirstDown()
          val width = size.width.toFloat()
          val height = size.height.toFloat()
          val axis = findNearestAxis(down.position, width, height)
          if (axis < 0) return@awaitEachGesture

          down.consume()
          activeAxis = axis
          dispatchToAxis(axis, computeAxisValue(down.position, width, height, axis))

          while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull() ?: break
            if (!change.pressed) break
            change.consume()
            dispatchToAxis(axis, computeAxisValue(change.position, width, height, axis))
          }
          activeAxis = -1
        }
      }
  ) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val outerR = size.width / 2f * 0.9f
    val baseR = size.width / 2f * 0.35f
    val values = floatArrayOf(mid, bass, treble)
    val labels = arrayOf(labelMid, labelBass, labelTreble)

    drawCircularGuides(
      center = center,
      outerR = outerR,
      baseR = baseR,
      surfaceContainer = surfaceContainer,
      outline = outline,
    )

    val wavePath = buildCircularWavePath(center, baseR, values)
    drawPath(wavePath, primaryContainer.copy(alpha = 0.12f))
    drawPath(wavePath, primary.copy(alpha = 0.4f), style = Stroke(2f, cap = StrokeCap.Round))

    drawControlNodes(
      center = center,
      baseR = baseR,
      values = values,
      activeAxis = activeAxis,
      primary = primary,
      onSurface = onSurface,
    )

    drawAxisValueLabels(
      textMeasurer = textMeasurer,
      center = center,
      outerR = outerR,
      values = values,
      labels = labels,
      labelStyle = labelStyle,
      valueStyle = valueStyle,
      onSurface = onSurface,
    )
  }
}

private fun computeAxisValue(pos: Offset, w: Float, h: Float, axisIdx: Int): Float {
  val cx = w / 2f
  val cy = h / 2f
  val baseR = w / 2f * 0.35f
  val angle = AXIS_ANGLES[axisIdx]
  val dot = (pos.x - cx) * cos(angle).toFloat() + (pos.y - cy) * sin(angle).toFloat()
  return ((dot / baseR - 1f) / 0.8f * 10f).coerceIn(-10f, 10f)
}

private fun findNearestAxis(pos: Offset, w: Float, h: Float): Int {
  val cx = w / 2f
  val cy = h / 2f
  val dist = hypot((pos.x - cx).toDouble(), (pos.y - cy).toDouble())
  if (dist >= w * 0.48f) return -1

  val touchAngle = atan2((pos.y - cy).toDouble(), (pos.x - cx).toDouble())
  return (0..2).minByOrNull { i ->
    abs(atan2(sin(touchAngle - AXIS_ANGLES[i]), cos(touchAngle - AXIS_ANGLES[i])))
  } ?: -1
}

private fun DrawScope.drawCircularGuides(
  center: Offset,
  outerR: Float,
  baseR: Float,
  surfaceContainer: Color,
  outline: Color,
) {
  drawCircle(surfaceContainer, outerR, center)
  drawCircle(outline.copy(alpha = 0.25f), outerR, center, style = Stroke(1.5f))

  for (angle in AXIS_ANGLES) {
    val endX = center.x + outerR * 0.88f * cos(angle).toFloat()
    val endY = center.y + outerR * 0.88f * sin(angle).toFloat()
    drawLine(outline.copy(alpha = 0.2f), center, Offset(endX, endY), strokeWidth = 1f)

    for (dot in 1..7) {
      val dotRadius = baseR * (0.3f + dot * 0.2f)
      val dx = center.x + dotRadius * cos(angle).toFloat()
      val dy = center.y + dotRadius * sin(angle).toFloat()
      drawCircle(outline.copy(alpha = 0.5f), 3.5f, Offset(dx, dy))
    }
  }

  drawCircle(outline.copy(alpha = 0.1f), baseR, center, style = Stroke(0.8f))
}

private fun buildCircularWavePath(center: Offset, baseR: Float, values: FloatArray): Path {
  val segments = 72
  return Path().apply {
    for (s in 0..segments) {
      val t = s.toFloat() / segments
      val segAngle = t * 2.0 * PI - PI / 2
      var r = baseR
      for (i in 0..2) {
        val norm = (values[i] / 10f).coerceIn(-1f, 1f)
        val influence = baseR * norm * 0.8f
        val diff = segAngle - AXIS_ANGLES[i]
        val wrap = atan2(sin(diff), cos(diff))
        val weight = cos(wrap * 0.75).toFloat().coerceAtLeast(0f)
        r += influence * weight * weight
      }
      val px = center.x + r * cos(segAngle).toFloat()
      val py = center.y + r * sin(segAngle).toFloat()
      if (s == 0) moveTo(px, py) else lineTo(px, py)
    }
    close()
  }
}

private fun DrawScope.drawControlNodes(
  center: Offset,
  baseR: Float,
  values: FloatArray,
  activeAxis: Int,
  primary: Color,
  onSurface: Color,
) {
  for (i in 0..2) {
    val norm = (values[i] / 10f).coerceIn(-1f, 1f)
    val r = baseR * (1f + norm * 0.8f)
    val point =
      Offset(
        center.x + r * cos(AXIS_ANGLES[i]).toFloat(),
        center.y + r * sin(AXIS_ANGLES[i]).toFloat(),
      )
    val isActive = activeAxis == i
    drawCircle(
      primary.copy(alpha = if (isActive) 0.2f else 0.1f),
      if (isActive) 32f else 26f,
      point,
    )
    drawCircle(if (isActive) primary else onSurface, if (isActive) 18f else 14f, point)
  }
}

private fun DrawScope.drawAxisValueLabels(
  textMeasurer: TextMeasurer,
  center: Offset,
  outerR: Float,
  values: FloatArray,
  labels: Array<String>,
  labelStyle: TextStyle,
  valueStyle: TextStyle,
  onSurface: Color,
) {
  val labelRadius = outerR * 0.78f
  for (i in 0..2) {
    val sign = if (values[i] >= 0) "+" else ""
    val labelLayout = textMeasurer.measure(labels[i], labelStyle)
    val valueLayout = textMeasurer.measure("$sign${values[i].toInt()}", valueStyle)
    val lx = center.x + labelRadius * cos(AXIS_ANGLES[i]).toFloat()
    val ly = center.y + labelRadius * sin(AXIS_ANGLES[i]).toFloat()

    drawText(
      labelLayout,
      onSurface.copy(alpha = 0.6f),
      Offset(lx - labelLayout.size.width / 2f, ly - labelLayout.size.height - 2f),
    )
    drawText(valueLayout, onSurface, Offset(lx - valueLayout.size.width / 2f, ly + 2f))
  }
}
