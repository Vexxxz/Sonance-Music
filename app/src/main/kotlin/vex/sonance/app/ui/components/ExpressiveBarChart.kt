package vex.sonance.app.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vex.sonance.app.viewmodels.DayUsageData

private val DayLabels = listOf("M", "T", "W", "T", "F", "S", "S")

@Composable
fun ExpressiveBarChart(
  days: List<DayUsageData>,
  goalMs: Long = 2 * 60 * 60 * 1000L,
  todayIndex: Int,
  onDayClick: (Long) -> Unit = {},
  modifier: Modifier = Modifier,
  chartHeight: Dp = 200.dp,
) {
  val primaryColor = MaterialTheme.colorScheme.primary
  val normalColor = MaterialTheme.colorScheme.secondaryContainer
  val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
  val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
  val tooltipBgColor = MaterialTheme.colorScheme.onSurface
  val tooltipTextColor = MaterialTheme.colorScheme.surface

  val textMeasurer = rememberTextMeasurer()
  val labelStyle = TextStyle(fontSize = 10.sp, color = labelColor)
  val yLabelStyle = TextStyle(fontSize = 9.sp, color = labelColor)

  val resolvedTodayIndex = remember {
    (LocalDate.now().dayOfWeek.value - DayOfWeek.MONDAY.value).coerceIn(0, 6)
  }

  val maxValue =
    remember(days) { (days.maxOfOrNull { it.totalMs } ?: 1L).toFloat().coerceAtLeast(1f) }

  val animatedFractions = days.mapIndexed { index, day ->
    val fraction by
      animateFloatAsState(
        targetValue = day.totalMs.toFloat() / maxValue,
        animationSpec =
          spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "barFraction_$index",
      )
    fraction
  }

  var selectedIndex by remember { mutableStateOf<Int?>(null) }
  val coroutineScope = rememberCoroutineScope()

  Canvas(
    modifier =
      modifier.fillMaxWidth().height(chartHeight).pointerInput(days, resolvedTodayIndex) {
        fun hitTestBar(clickX: Float): Int? {
          val leftPad = 4.dp.toPx()
          val rightPad = 28.dp.toPx()
          val drawWidth = size.width - leftPad - rightPad
          val barCount = days.size.coerceAtLeast(1)
          val barSpacing = 6.dp.toPx()
          val barWidth = (drawWidth - barSpacing * (barCount - 1)) / barCount
          val slop = barSpacing / 2f

          return days.indices.firstOrNull { i ->
            val isToday = i == resolvedTodayIndex
            val effectiveWidth = if (isToday) barWidth * 1.15f else barWidth
            val barLeft =
              leftPad + i * (barWidth + barSpacing) -
                if (isToday) (effectiveWidth - barWidth) / 2f else 0f
            clickX >= barLeft - slop && clickX <= barLeft + effectiveWidth + slop
          }
        }

        detectTapGestures(
          onLongPress = { offset ->
            val hit = hitTestBar(offset.x)
            selectedIndex = hit
            if (hit != null) {
              coroutineScope.launch {
                delay(1000)
                if (selectedIndex == hit) selectedIndex = null
              }
            }
          },
          onTap = { offset ->
            val hit = hitTestBar(offset.x)
            if (selectedIndex != null) {
              selectedIndex = null
            } else if (hit != null) {
              onDayClick(days[hit].timestamp)
            }
          },
        )
      }
  ) {
    val bottomPad = 28.dp.toPx()
    val topPad = 16.dp.toPx()
    val leftPad = 4.dp.toPx()
    val rightPad = 28.dp.toPx()

    val drawWidth = size.width - leftPad - rightPad
    val drawHeight = size.height - bottomPad - topPad
    val barCount = days.size.coerceAtLeast(1)
    val barSpacing = 6.dp.toPx()
    val barWidth = ((drawWidth - barSpacing * (barCount - 1)) / barCount).coerceAtLeast(8.dp.toPx())

    drawYLabels(
      textMeasurer = textMeasurer,
      style = yLabelStyle,
      labelColor = labelColor,
      maxMs = maxValue.toLong(),
      rightEdge = size.width,
      topPad = topPad,
      drawHeight = drawHeight,
    )

    days.forEachIndexed { index, dayData ->
      val fraction = animatedFractions.getOrElse(index) { 0f }
      val isToday = index == resolvedTodayIndex
      val effectiveWidth = if (isToday) barWidth * 1.15f else barWidth
      val barLeft =
        leftPad + index * (barWidth + barSpacing) -
          if (isToday) (effectiveWidth - barWidth) / 2f else 0f
      val barHeight = (drawHeight * fraction).coerceAtLeast(4.dp.toPx())
      val barTop = topPad + drawHeight - barHeight

      drawRoundRect(
        color = if (isToday) primaryColor else normalColor,
        topLeft = Offset(barLeft, barTop),
        size = Size(effectiveWidth, barHeight),
        cornerRadius = CornerRadius(effectiveWidth / 2f, effectiveWidth / 2f),
      )

      val badgeRadius = 10.dp.toPx()
      val targetBarHeight =
        (drawHeight * (dayData.totalMs.toFloat() / maxValue)).coerceAtLeast(4.dp.toPx())
      val fitsInside = targetBarHeight > (badgeRadius * 2 + 12.dp.toPx())

      if (isToday) {
        drawTodayStarburstBadge(
          badgeCx = barLeft + effectiveWidth / 2f,
          badgeCy =
            if (fitsInside) barTop + badgeRadius + 4.dp.toPx()
            else barTop - badgeRadius - 4.dp.toPx(),
          badgeRadius = badgeRadius,
          fitsInside = fitsInside,
          primaryColor = primaryColor,
          onPrimaryColor = onPrimaryColor,
        )
      }

      if (selectedIndex == index) {
        drawSelectedBarTooltip(
          textMeasurer = textMeasurer,
          tooltipText = formatMsFull(dayData.totalMs),
          tipCx = barLeft + effectiveWidth / 2f,
          barTop = barTop,
          badgeClearance = if (isToday && !fitsInside) badgeRadius * 2 + 12.dp.toPx() else 0f,
          tooltipBgColor = tooltipBgColor,
          tooltipTextColor = tooltipTextColor,
        )
      }

      val dayLabel = DayLabels.getOrElse(index) { "" }
      val labelResult = textMeasurer.measure(dayLabel, labelStyle)
      drawText(
        textLayoutResult = labelResult,
        topLeft =
          Offset(
            barLeft + effectiveWidth / 2f - labelResult.size.width / 2f,
            size.height - bottomPad + 6.dp.toPx(),
          ),
        color = if (isToday) primaryColor else labelColor,
      )
    }
  }
}

private fun DrawScope.drawTodayStarburstBadge(
  badgeCx: Float,
  badgeCy: Float,
  badgeRadius: Float,
  fitsInside: Boolean,
  primaryColor: Color,
  onPrimaryColor: Color,
) {
  val badgeBgColor = if (fitsInside) onPrimaryColor.copy(alpha = 0.9f) else primaryColor
  val badgeTickColor = if (fitsInside) primaryColor else onPrimaryColor

  val points = 8
  val innerRadius = badgeRadius * 0.65f
  val path =
    Path().apply {
      for (i in 0 until points * 2) {
        val angle = PI / points * i - PI / 2
        val r = if (i % 2 == 0) badgeRadius else innerRadius
        val x = badgeCx + (r * cos(angle)).toFloat()
        val y = badgeCy + (r * sin(angle)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
      }
      close()
    }

  if (fitsInside) {
    drawPath(path = path, color = onPrimaryColor.copy(alpha = 0.25f))
  }
  drawPath(path = path, color = badgeBgColor)

  val ck = 3.dp.toPx()
  val mid = Offset(badgeCx - ck * 0.1f, badgeCy + ck * 0.55f)
  drawLine(
    badgeTickColor,
    Offset(badgeCx - ck * 0.6f, badgeCy),
    mid,
    1.8.dp.toPx(),
    StrokeCap.Round,
  )
  drawLine(
    badgeTickColor,
    mid,
    Offset(badgeCx + ck * 0.7f, badgeCy - ck * 0.5f),
    1.8.dp.toPx(),
    StrokeCap.Round,
  )
}

private fun DrawScope.drawSelectedBarTooltip(
  textMeasurer: TextMeasurer,
  tooltipText: String,
  tipCx: Float,
  barTop: Float,
  badgeClearance: Float,
  tooltipBgColor: Color,
  tooltipTextColor: Color,
) {
  val tipStyle =
    TextStyle(fontSize = 12.sp, color = tooltipTextColor, fontWeight = FontWeight.SemiBold)
  val tipResult = textMeasurer.measure(tooltipText, tipStyle)
  val tipPadX = 8.dp.toPx()
  val tipPadY = 4.dp.toPx()
  val tipWidth = tipResult.size.width + tipPadX * 2
  val tipHeight = tipResult.size.height + tipPadY * 2
  val tipBottom = barTop - badgeClearance - 6.dp.toPx()
  val tipTopLeft = Offset(tipCx - tipWidth / 2f, tipBottom - tipHeight)

  drawRoundRect(
    color = tooltipBgColor,
    topLeft = tipTopLeft,
    size = Size(tipWidth, tipHeight),
    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
  )
  drawText(
    textLayoutResult = tipResult,
    topLeft = Offset(tipTopLeft.x + tipPadX, tipTopLeft.y + tipPadY),
    color = tooltipTextColor,
  )
}

private fun DrawScope.drawYLabels(
  textMeasurer: TextMeasurer,
  style: TextStyle,
  labelColor: Color,
  maxMs: Long,
  rightEdge: Float,
  topPad: Float,
  drawHeight: Float,
) {
  listOf(0L to 1f, maxMs / 2 to 0.5f, maxMs to 0f).forEach { (ms, invertedFraction) ->
    val y = topPad + drawHeight * invertedFraction
    val label = if (ms == 0L) "0" else formatMsShort(ms)
    val result = textMeasurer.measure(label, style)
    drawText(
      textLayoutResult = result,
      topLeft = Offset(rightEdge - result.size.width - 2.dp.toPx(), y - result.size.height / 2f),
      color = labelColor,
    )
  }
}

private fun formatMsShort(ms: Long): String {
  val h = ms / 3600000
  val m = (ms % 3600000) / 60000
  return if (h > 0) "${h}h" else "${m}m"
}

private fun formatMsFull(ms: Long): String {
  val h = ms / 3600000
  val m = (ms % 3600000) / 60000
  return when {
    h > 0 && m > 0 -> "${h}h ${m}m"
    h > 0 -> "${h}h"
    else -> "${m}m"
  }
}
