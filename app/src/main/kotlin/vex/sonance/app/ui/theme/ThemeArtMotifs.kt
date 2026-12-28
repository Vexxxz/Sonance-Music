package vex.sonance.app.ui.theme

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
import kotlin.math.cos
import kotlin.math.sin

internal data class ThemeArtPalette(
  val boldStroke: Stroke,
  val stroke: Stroke,
  val fineStroke: Stroke,
  val coreAlpha: Float,
  val midAlpha: Float,
  val softAlpha: Float,
  val washAlpha: Float,
)

private fun buildNotchedPetalPath(
  originX: Float,
  originY: Float,
  length: Float,
  angleRad: Double,
  spreadRad: Double,
  ctrlSpreadRad: Double,
): Path =
  Path().apply {
    val tipL =
      Offset(
        (originX + length * cos(angleRad - spreadRad)).toFloat(),
        (originY + length * sin(angleRad - spreadRad)).toFloat(),
      )
    val tipR =
      Offset(
        (originX + length * cos(angleRad + spreadRad)).toFloat(),
        (originY + length * sin(angleRad + spreadRad)).toFloat(),
      )
    val notch =
      Offset(
        (originX + length * 0.84f * cos(angleRad)).toFloat(),
        (originY + length * 0.84f * sin(angleRad)).toFloat(),
      )
    val ctrlL =
      Offset(
        (originX + length * 0.62f * cos(angleRad - ctrlSpreadRad)).toFloat(),
        (originY + length * 0.62f * sin(angleRad - ctrlSpreadRad)).toFloat(),
      )
    val ctrlR =
      Offset(
        (originX + length * 0.62f * cos(angleRad + ctrlSpreadRad)).toFloat(),
        (originY + length * 0.62f * sin(angleRad + ctrlSpreadRad)).toFloat(),
      )

    moveTo(originX, originY)
    cubicTo(ctrlL.x, ctrlL.y, tipL.x, tipL.y, tipL.x, tipL.y)
    lineTo(notch.x, notch.y)
    lineTo(tipR.x, tipR.y)
    cubicTo(ctrlR.x, ctrlR.y, originX, originY, originX, originY)
    close()
  }

private fun buildFallingPetalPath(px: Float, py: Float, size: Float, rotRad: Double): Path =
  Path().apply {
    val tipLX = px + (size * cos(rotRad - 0.28)).toFloat()
    val tipLY = py + (size * sin(rotRad - 0.28)).toFloat()
    val tipRX = px + (size * cos(rotRad + 0.28)).toFloat()
    val tipRY = py + (size * sin(rotRad + 0.28)).toFloat()
    val notchX = px + (size * 0.85f * cos(rotRad)).toFloat()
    val notchY = py + (size * 0.85f * sin(rotRad)).toFloat()
    val ctrlLX = px + (size * 0.6f * cos(rotRad - 0.55)).toFloat()
    val ctrlLY = py + (size * 0.6f * sin(rotRad - 0.55)).toFloat()
    val ctrlRX = px + (size * 0.6f * cos(rotRad + 0.55)).toFloat()
    val ctrlRY = py + (size * 0.6f * sin(rotRad + 0.55)).toFloat()

    moveTo(px, py)
    cubicTo(ctrlLX, ctrlLY, tipLX, tipLY, tipLX, tipLY)
    lineTo(notchX, notchY)
    lineTo(tipRX, tipRY)
    cubicTo(ctrlRX, ctrlRY, px, py, px, py)
    close()
  }

private fun buildTieredPineTreePath(base: Offset, treeH: Float, widthRatio: Float): Path {
  val treeW = treeH * widthRatio
  val topY = base.y - treeH
  val midY1 = base.y - treeH * 0.65f
  val midY2 = base.y - treeH * 0.35f
  return Path().apply {
    moveTo(base.x, topY)
    lineTo(base.x + treeW * 0.4f, midY1)
    lineTo(base.x + treeW * 0.25f, midY1)
    lineTo(base.x + treeW * 0.5f, midY2)
    lineTo(base.x + treeW * 0.3f, midY2)
    lineTo(base.x + treeW * 0.6f, base.y)
    lineTo(base.x - treeW * 0.6f, base.y)
    lineTo(base.x - treeW * 0.3f, midY2)
    lineTo(base.x - treeW * 0.5f, midY2)
    lineTo(base.x - treeW * 0.25f, midY1)
    lineTo(base.x - treeW * 0.4f, midY1)
    close()
  }
}

private fun buildTeaLeafPath(base: Offset, tip: Offset, leafW: Float): Path {
  val midX = (base.x + tip.x) / 2f
  val midY = (base.y + tip.y) / 2f
  return Path().apply {
    moveTo(base.x, base.y)
    cubicTo(midX - leafW, midY - leafW, tip.x, tip.y, tip.x, tip.y)
    cubicTo(midX + leafW, midY + leafW, base.x, base.y, base.x, base.y)
    close()
  }
}

private fun buildJellyfishBellPath(
  jx: Float,
  jy: Float,
  jw: Float,
  jh: Float,
  topFactor: Float,
): Path =
  Path().apply {
    moveTo(jx - jw, jy)
    cubicTo(jx - jw * 0.9f, jy - jh * topFactor, jx + jw * 0.9f, jy - jh * topFactor, jx + jw, jy)
    cubicTo(jx + jw * 0.4f, jy + jh * 0.2f, jx - jw * 0.4f, jy + jh * 0.2f, jx - jw, jy)
    close()
  }

internal fun DrawScope.drawSakuraCard(strokeColor: Color, strokeStyle: Stroke) {
  val w = size.width
  val h = size.height
  val cx = w * 0.72f
  val cy = h * 0.40f
  val petalLen = minOf(w, h) * 0.28f

  val branch =
    Path().apply {
      moveTo(w * 0.98f, h * 0.08f)
      cubicTo(w * 0.90f, h * 0.16f, w * 0.82f, h * 0.26f, cx, cy)
      moveTo(w * 0.88f, h * 0.18f)
      cubicTo(w * 0.94f, h * 0.24f, w * 0.95f, h * 0.30f, w * 0.92f, h * 0.34f)
    }
  drawPath(branch, strokeColor, style = strokeStyle)

  for (i in 0 until 5) {
    val angle = (-90.0 + i * 72.0) * (Math.PI / 180.0)
    drawPath(
      buildNotchedPetalPath(cx, cy, petalLen, angle, 0.22, 0.40),
      strokeColor,
      style = strokeStyle,
    )
  }

  drawCircle(
    color = strokeColor,
    radius = 3.dp.toPx(),
    center = Offset(cx, cy),
    style = strokeStyle,
  )
  for (j in 0 until 8) {
    val sAngle = j * (Math.PI * 2 / 8.0)
    val end =
      Offset(
        cx + (petalLen * 0.32f * cos(sAngle)).toFloat(),
        cy + (petalLen * 0.32f * sin(sAngle)).toFloat(),
      )
    drawLine(strokeColor, Offset(cx, cy), end, strokeStyle.width * 0.75f, StrokeCap.Round)
    drawCircle(strokeColor, 1.2.dp.toPx(), end)
  }

  val fallingPetals =
    listOf(
      Triple(w * 0.44f, h * 0.64f, 25.0),
      Triple(w * 0.28f, h * 0.78f, -18.0),
      Triple(w * 0.58f, h * 0.84f, 48.0),
    )
  for ((px, py, rotDeg) in fallingPetals) {
    drawPath(
      buildFallingPetalPath(px, py, minOf(w, h) * 0.14f, rotDeg * (Math.PI / 180.0)),
      strokeColor,
      style = strokeStyle,
    )
  }

  val windPath =
    Path().apply {
      moveTo(w * 0.18f, h * 0.52f)
      cubicTo(w * 0.36f, h * 0.45f, w * 0.50f, h * 0.68f, w * 0.80f, h * 0.52f)
    }
  drawPath(windPath, strokeColor.copy(alpha = 0.5f), style = strokeStyle)
}

internal fun DrawScope.drawObsidianCard(strokeColor: Color, strokeStyle: Stroke) {
  val w = size.width
  val h = size.height
  val apex = Offset(w * 0.64f, h * 0.46f)
  val verts =
    listOf(
      Offset(w * 0.44f, h * 0.18f),
      Offset(w * 0.78f, h * 0.14f),
      Offset(w * 0.94f, h * 0.48f),
      Offset(w * 0.72f, h * 0.84f),
      Offset(w * 0.36f, h * 0.74f),
      Offset(w * 0.26f, h * 0.42f),
    )

  val outerPrism =
    Path().apply {
      moveTo(verts[0].x, verts[0].y)
      verts.drop(1).forEach { lineTo(it.x, it.y) }
      close()
    }
  drawPath(outerPrism, strokeColor, style = strokeStyle)
  verts.forEach { drawLine(strokeColor, apex, it, strokeStyle.width, strokeStyle.cap) }

  drawLine(strokeColor, verts[0], verts[2], strokeStyle.width * 0.6f, strokeStyle.cap)
  drawLine(strokeColor, verts[5], verts[3], strokeStyle.width * 0.6f, strokeStyle.cap)
  drawLine(strokeColor, verts[1], verts[4], strokeStyle.width * 0.6f, strokeStyle.cap)

  val shard1 =
    Path().apply {
      moveTo(w * 0.20f, h * 0.24f)
      lineTo(w * 0.28f, h * 0.18f)
      lineTo(w * 0.26f, h * 0.36f)
      close()
    }
  val shard2 =
    Path().apply {
      moveTo(w * 0.84f, h * 0.74f)
      lineTo(w * 0.92f, h * 0.68f)
      lineTo(w * 0.88f, h * 0.86f)
      close()
    }
  drawPath(shard1, strokeColor, style = strokeStyle)
  drawPath(shard2, strokeColor, style = strokeStyle)
}

internal fun DrawScope.drawCosmicCard(strokeColor: Color, strokeStyle: Stroke) {
  val w = size.width
  val h = size.height
  val fineStroke =
    Stroke(width = strokeStyle.width * 0.75f, cap = StrokeCap.Round, join = StrokeJoin.Round)

  drawCosmicSaturn(
    center = Offset(w * 0.66f, h * 0.42f),
    planetRadius = minOf(w, h) * 0.20f,
    strokeColor = strokeColor,
    strokeStyle = strokeStyle,
    fineStrokeStyle = fineStroke,
  )

  val orbitPath =
    Path().apply {
      moveTo(w * 0.10f, h * 0.86f)
      cubicTo(w * 0.28f, h * 0.56f, w * 0.52f, h * 0.18f, w * 0.96f, h * 0.16f)
    }
  drawPath(orbitPath, strokeColor.copy(alpha = 0.5f), style = strokeStyle)

  val stars =
    listOf(
      Triple(Offset(w * 0.32f, h * 0.28f), 12.dp.toPx(), Color(0xFFFEF3C7)),
      Triple(Offset(w * 0.48f, h * 0.74f), 9.dp.toPx(), Color(0xFFD8B4FE)),
      Triple(Offset(w * 0.88f, h * 0.78f), 10.dp.toPx(), Color(0xFFFEF3C7)),
    )
  stars.forEach { (pos, r, tint) ->
    drawCosmicStar(
      center = pos,
      radius = r,
      strokeColor = strokeColor,
      strokeStyle = strokeStyle,
      tint = tint,
    )
  }
}

internal fun DrawScope.drawAbyssCard(strokeColor: Color, strokeStyle: Stroke) {
  val w = size.width
  val h = size.height
  for (i in 0..2) {
    val yBase = h * (0.35f + i * 0.22f)
    val wave =
      Path().apply {
        moveTo(w * 0.04f, yBase)
        cubicTo(
          w * 0.32f,
          yBase - h * 0.12f,
          w * 0.62f,
          yBase + h * 0.14f,
          w * 0.96f,
          yBase - h * 0.04f,
        )
      }
    drawPath(wave, strokeColor.copy(alpha = 0.5f + i * 0.2f), style = strokeStyle)
  }

  val jx = w * 0.68f
  val jy = h * 0.30f
  val jw = minOf(w, h) * 0.22f
  val jh = minOf(w, h) * 0.16f
  drawPath(buildJellyfishBellPath(jx, jy, jw, jh, 1.3f), strokeColor, style = strokeStyle)

  for (to in listOf(-0.6f, -0.2f, 0.2f, 0.6f)) {
    val startX = jx + jw * to
    val tentacle =
      Path().apply {
        moveTo(startX, jy)
        cubicTo(
          startX - w * 0.06f,
          jy + h * 0.18f,
          startX + w * 0.06f,
          jy + h * 0.35f,
          startX - w * 0.04f,
          jy + h * 0.52f,
        )
      }
    drawPath(tentacle, strokeColor, style = strokeStyle)
  }

  val bubbles =
    listOf(
      Offset(w * 0.38f, h * 0.48f) to 2.5.dp.toPx(),
      Offset(w * 0.46f, h * 0.34f) to 4.dp.toPx(),
      Offset(w * 0.88f, h * 0.20f) to 3.dp.toPx(),
      Offset(w * 0.30f, h * 0.68f) to 2.dp.toPx(),
    )
  bubbles.forEach { (center, r) -> drawCircle(strokeColor, r, center, style = strokeStyle) }

  drawAbyssFish(
    center = Offset(w * 0.28f, h * 0.66f),
    length = minOf(w, h) * 0.20f,
    facingRight = true,
    strokeColor = strokeColor,
    strokeStyle = strokeStyle,
    fineStrokeStyle = strokeStyle,
  )
}

internal fun DrawScope.drawAlpineCard(strokeColor: Color, strokeStyle: Stroke) {
  val w = size.width
  val h = size.height
  val peakMain =
    Path().apply {
      moveTo(w * 0.18f, h * 0.86f)
      lineTo(w * 0.52f, h * 0.22f)
      lineTo(w * 0.88f, h * 0.82f)
    }
  val peakBack =
    Path().apply {
      moveTo(w * 0.52f, h * 0.55f)
      lineTo(w * 0.74f, h * 0.32f)
      lineTo(w * 0.96f, h * 0.78f)
    }
  val snowRidge =
    Path().apply {
      moveTo(w * 0.52f, h * 0.22f)
      lineTo(w * 0.44f, h * 0.48f)
      lineTo(w * 0.56f, h * 0.64f)
      lineTo(w * 0.48f, h * 0.86f)
    }
  drawPath(peakMain, strokeColor, style = strokeStyle)
  drawPath(peakBack, strokeColor.copy(alpha = 0.6f), style = strokeStyle)
  drawPath(snowRidge, strokeColor, style = strokeStyle)

  val treePositions =
    listOf(
      Offset(w * 0.26f, h * 0.84f) to 22.dp.toPx(),
      Offset(w * 0.38f, h * 0.78f) to 28.dp.toPx(),
      Offset(w * 0.66f, h * 0.82f) to 26.dp.toPx(),
      Offset(w * 0.82f, h * 0.76f) to 20.dp.toPx(),
    )
  treePositions.forEach { (base, treeH) ->
    drawPath(buildTieredPineTreePath(base, treeH, 0.55f), strokeColor, style = strokeStyle)
  }
}

internal fun DrawScope.drawMatchaCard(strokeColor: Color, strokeStyle: Stroke) {
  val w = size.width
  val h = size.height
  val stem =
    Path().apply {
      moveTo(w * 0.96f, h * 0.84f)
      cubicTo(w * 0.85f, h * 0.58f, w * 0.74f, h * 0.44f, w * 0.54f, h * 0.34f)
    }
  drawPath(stem, strokeColor, style = strokeStyle)

  val leaves =
    listOf(
      Triple(Offset(w * 0.74f, h * 0.44f), Offset(w * 0.86f, h * 0.30f), 10.dp.toPx()),
      Triple(Offset(w * 0.68f, h * 0.52f), Offset(w * 0.56f, h * 0.56f), 9.dp.toPx()),
      Triple(Offset(w * 0.82f, h * 0.62f), Offset(w * 0.94f, h * 0.55f), 11.dp.toPx()),
      Triple(Offset(w * 0.54f, h * 0.34f), Offset(w * 0.42f, h * 0.24f), 8.dp.toPx()),
    )
  leaves.forEach { (base, tip, leafW) ->
    drawPath(buildTeaLeafPath(base, tip, leafW), strokeColor, style = strokeStyle)
    drawLine(strokeColor, base, tip, strokeStyle.width * 0.7f, strokeStyle.cap)
  }

  for (i in 0..1) {
    val startX = w * (0.18f + i * 0.16f)
    val steam =
      Path().apply {
        moveTo(startX, h * 0.88f)
        cubicTo(startX - w * 0.08f, h * 0.66f, startX + w * 0.12f, h * 0.42f, startX, h * 0.18f)
      }
    drawPath(steam, strokeColor.copy(alpha = 0.55f), style = strokeStyle)
  }
}

internal fun DrawScope.drawTimberCard(strokeColor: Color, strokeStyle: Stroke) {
  val w = size.width
  val h = size.height
  val cx = w * 0.88f
  val cy = h * 0.50f

  for (i in 1..5) {
    val r = (i * 18).dp.toPx()
    val ring =
      Path().apply {
        moveTo(cx, cy - r)
        cubicTo(
          cx - r * 0.78f,
          cy - r * 0.92f + (i * 3),
          cx - r * 1.34f,
          cy - r * 0.32f - (i * 2),
          cx - r * 1.25f,
          cy,
        )
        cubicTo(
          cx - r * 1.18f,
          cy + r * 0.36f + (i * 2),
          cx - r * 0.80f,
          cy + r * 0.94f - (i * 3),
          cx,
          cy + r,
        )
      }
    drawPath(ring, strokeColor.copy(alpha = 0.4f + i * 0.12f), style = strokeStyle)
  }

  for (k in -2..2) {
    val rayAngle = (180.0 + k * 18.0) * (Math.PI / 180.0)
    val r1 = 30.dp.toPx()
    val r2 = 95.dp.toPx()
    drawLine(
      strokeColor.copy(alpha = 0.45f),
      Offset((cx + r1 * cos(rayAngle)).toFloat(), (cy + r1 * sin(rayAngle)).toFloat()),
      Offset((cx + r2 * cos(rayAngle)).toFloat(), (cy + r2 * sin(rayAngle)).toFloat()),
      strokeStyle.width * 0.75f,
      strokeStyle.cap,
    )
  }
}

internal fun DrawScope.drawTerracottaCard(strokeColor: Color, strokeStyle: Stroke) {
  val w = size.width
  val h = size.height
  val archX = w * 0.65f
  val archY = h * 0.22f
  val archW = minOf(w, h) * 0.22f
  val archH = h * 0.65f

  val arch =
    Path().apply {
      moveTo(archX - archW, archY + archH)
      lineTo(archX - archW, archY)
      cubicTo(
        archX - archW,
        archY - archW * 0.95f,
        archX + archW,
        archY - archW * 0.95f,
        archX + archW,
        archY,
      )
      lineTo(archX + archW, archY + archH)
    }
  drawPath(arch, strokeColor, style = strokeStyle)

  val sunCenter = Offset(archX, archY + archH * 0.45f)
  val sunRadius = archW * 0.70f
  drawArc(
    color = strokeColor,
    startAngle = 180f,
    sweepAngle = 180f,
    useCenter = false,
    topLeft = Offset(sunCenter.x - sunRadius, sunCenter.y - sunRadius),
    size = Size(sunRadius * 2, sunRadius * 2),
    style = strokeStyle,
  )
  for (step in 1..3) {
    val rayR = sunRadius + step * 8.dp.toPx()
    drawArc(
      color = strokeColor.copy(alpha = 0.5f - step * 0.1f),
      startAngle = 195f,
      sweepAngle = 150f,
      useCenter = false,
      topLeft = Offset(sunCenter.x - rayR, sunCenter.y - rayR),
      size = Size(rayR * 2, rayR * 2),
      style = strokeStyle,
    )
  }

  val dune1 =
    Path().apply {
      moveTo(w * 0.04f, h * 0.78f)
      cubicTo(w * 0.32f, h * 0.58f, w * 0.62f, h * 0.88f, w * 0.96f, h * 0.68f)
    }
  val dune2 =
    Path().apply {
      moveTo(w * 0.15f, h * 0.88f)
      cubicTo(w * 0.48f, h * 0.74f, w * 0.72f, h * 0.96f, w * 0.98f, h * 0.82f)
    }
  drawPath(dune1, strokeColor, style = strokeStyle)
  drawPath(dune2, strokeColor, style = strokeStyle)
}

internal fun DrawScope.drawSakuraFullPage(strokeColor: Color, p: ThemeArtPalette) {
  val w = size.width
  val h = size.height
  val petalFill = lerp(strokeColor, Color(0xFFFBCFE8), 0.35f).copy(alpha = p.washAlpha)
  val mainInk = strokeColor.copy(alpha = p.coreAlpha)
  val softInk = strokeColor.copy(alpha = p.softAlpha)
  val cx = w * 0.80f
  val cy = h * 0.14f
  val petalLen = minOf(w, h) * 0.17f

  val branch =
    Path().apply {
      moveTo(w * 1.02f, h * 0.03f)
      cubicTo(w * 0.94f, h * 0.08f, w * 0.88f, h * 0.11f, cx, cy)
      moveTo(w * 0.92f, h * 0.09f)
      cubicTo(w * 0.96f, h * 0.13f, w * 0.98f, h * 0.17f, w * 0.95f, h * 0.20f)
    }
  drawPath(branch, mainInk, style = p.boldStroke)

  for (i in 0 until 5) {
    val petal =
      buildNotchedPetalPath(cx, cy, petalLen, (-90.0 + i * 72.0) * (Math.PI / 180.0), 0.22, 0.40)
    drawPath(petal, petalFill)
    drawPath(petal, mainInk, style = p.boldStroke)
  }

  drawCircle(mainInk, 3.2.dp.toPx(), Offset(cx, cy), style = p.stroke)
  for (j in 0 until 8) {
    val sAngle = j * (Math.PI * 2 / 8.0)
    val end =
      Offset(
        cx + (petalLen * 0.34f * cos(sAngle)).toFloat(),
        cy + (petalLen * 0.34f * sin(sAngle)).toFloat(),
      )
    drawLine(mainInk, Offset(cx, cy), end, p.fineStroke.width, StrokeCap.Round)
    drawCircle(mainInk, 1.5.dp.toPx(), end)
  }

  val wind1 =
    Path().apply {
      moveTo(w * 0.90f, h * 0.18f)
      cubicTo(w * 0.55f, h * 0.25f, w * 0.12f, h * 0.38f, w * 0.08f, h * 0.54f)
      cubicTo(w * 0.05f, h * 0.68f, w * 0.35f, h * 0.78f, w * 0.65f, h * 0.88f)
    }
  val wind2 =
    Path().apply {
      moveTo(w * 0.04f, h * 0.42f)
      cubicTo(w * 0.20f, h * 0.50f, w * 0.15f, h * 0.68f, w * 0.25f, h * 0.80f)
    }
  drawPath(wind1, softInk, style = p.stroke)
  drawPath(wind2, softInk, style = p.fineStroke)

  val fallingPetals =
    listOf(
      Triple(w * 0.18f, h * 0.24f, 35.0),
      Triple(w * 0.10f, h * 0.44f, -20.0),
      Triple(w * 0.88f, h * 0.50f, 60.0),
      Triple(w * 0.16f, h * 0.70f, 15.0),
      Triple(w * 0.84f, h * 0.78f, -40.0),
      Triple(w * 0.38f, h * 0.90f, 45.0),
      Triple(w * 0.76f, h * 0.94f, -10.0),
    )
  for ((px, py, rotDeg) in fallingPetals) {
    val petal = buildFallingPetalPath(px, py, minOf(w, h) * 0.082f, rotDeg * (Math.PI / 180.0))
    drawPath(petal, petalFill)
    drawPath(petal, strokeColor.copy(alpha = p.midAlpha), style = p.stroke)
  }
}

internal fun DrawScope.drawCosmicFullPage(
  strokeColor: Color,
  baseAlpha: Float,
  p: ThemeArtPalette,
) {
  val w = size.width
  val h = size.height
  val violetAccent = lerp(strokeColor, Color(0xFFD8B4FE), 0.45f)

  drawCosmicSaturn(
    center = Offset(w * 0.76f, h * 0.15f),
    planetRadius = minOf(w, h) * 0.11f,
    strokeColor = strokeColor,
    strokeStyle = p.stroke,
    fineStrokeStyle = p.fineStroke,
    baseAlpha = baseAlpha,
  )

  val orbit1 =
    Path().apply {
      moveTo(w * 0.04f, h * 0.90f)
      cubicTo(w * 0.12f, h * 0.62f, w * 0.45f, h * 0.28f, w * 0.96f, h * 0.10f)
    }
  val orbit2 =
    Path().apply {
      moveTo(w * 0.02f, h * 0.32f)
      cubicTo(w * 0.35f, h * 0.48f, w * 0.72f, h * 0.65f, w * 0.95f, h * 0.82f)
    }
  drawPath(orbit1, strokeColor.copy(alpha = (baseAlpha * 0.50f).coerceIn(0f, 1f)), style = p.stroke)
  drawPath(
    orbit2,
    violetAccent.copy(alpha = (baseAlpha * 0.36f).coerceIn(0f, 1f)),
    style = p.fineStroke,
  )

  val cNodes =
    listOf(Offset(w * 0.15f, h * 0.12f), Offset(w * 0.22f, h * 0.24f), Offset(w * 0.10f, h * 0.36f))
  for (idx in 0 until cNodes.lastIndex) {
    drawLine(
      violetAccent.copy(alpha = (baseAlpha * 0.45f).coerceIn(0f, 1f)),
      cNodes[idx],
      cNodes[idx + 1],
      p.fineStroke.width,
      StrokeCap.Round,
    )
  }

  val stars =
    listOf(
      Triple(Offset(w * 0.15f, h * 0.12f), 11.dp.toPx(), Color(0xFFFEF3C7)),
      Triple(Offset(w * 0.22f, h * 0.24f), 7.dp.toPx(), Color(0xFFD8B4FE)),
      Triple(Offset(w * 0.10f, h * 0.36f), 8.dp.toPx(), Color(0xFFFEF3C7)),
      Triple(Offset(w * 0.88f, h * 0.34f), 10.dp.toPx(), Color(0xFFA78BFA)),
      Triple(Offset(w * 0.12f, h * 0.56f), 9.dp.toPx(), Color(0xFFFEF3C7)),
      Triple(Offset(w * 0.90f, h * 0.66f), 12.dp.toPx(), Color(0xFFFEF3C7)),
      Triple(Offset(w * 0.22f, h * 0.78f), 8.dp.toPx(), Color(0xFFD8B4FE)),
      Triple(Offset(w * 0.78f, h * 0.90f), 11.dp.toPx(), Color(0xFFFEF3C7)),
    )
  stars.forEach { (pos, r, tint) ->
    drawCosmicStar(pos, r, strokeColor, p.stroke, baseAlpha = baseAlpha, tint = tint)
  }
}

internal fun DrawScope.drawMatchaFullPage(
  strokeColor: Color,
  baseAlpha: Float,
  p: ThemeArtPalette,
) {
  val w = size.width
  val h = size.height
  val mainInk = strokeColor.copy(alpha = p.coreAlpha)
  val leafFill = lerp(strokeColor, Color(0xFFBBF7D0), 0.35f).copy(alpha = p.washAlpha)

  val stem =
    Path().apply {
      moveTo(w * 0.96f, h * 0.28f)
      cubicTo(w * 0.88f, h * 0.18f, w * 0.75f, h * 0.14f, w * 0.58f, h * 0.11f)
    }
  drawPath(stem, mainInk, style = p.boldStroke)

  val teaLeaves =
    listOf(
      Triple(Offset(w * 0.78f, h * 0.15f), Offset(w * 0.88f, h * 0.08f), 8.5.dp.toPx()),
      Triple(Offset(w * 0.70f, h * 0.14f), Offset(w * 0.62f, h * 0.21f), 7.5.dp.toPx()),
      Triple(Offset(w * 0.88f, h * 0.21f), Offset(w * 0.95f, h * 0.16f), 8.5.dp.toPx()),
    )
  teaLeaves.forEach { (base, tip, leafW) ->
    val leafPath = buildTeaLeafPath(base, tip, leafW)
    drawPath(leafPath, leafFill)
    drawPath(leafPath, mainInk, style = p.stroke)
    drawLine(mainInk, base, tip, p.fineStroke.width, StrokeCap.Round)
  }

  val bx = w * 0.94f
  drawLine(
    mainInk,
    Offset(bx, h * 0.08f),
    Offset(bx, h * 0.86f),
    p.boldStroke.width,
    StrokeCap.Round,
  )
  for (jy in listOf(h * 0.22f, h * 0.42f, h * 0.62f, h * 0.82f)) {
    drawLine(
      mainInk,
      Offset(bx - 7.dp.toPx(), jy),
      Offset(bx + 4.dp.toPx(), jy),
      p.boldStroke.width * 1.25f,
      StrokeCap.Round,
    )
    val leafLen = 30.dp.toPx()
    val bLeaf =
      Path().apply {
        moveTo(bx - 2.dp.toPx(), jy)
        cubicTo(
          bx - leafLen * 0.6f,
          jy + 6.dp.toPx(),
          bx - leafLen,
          jy + 18.dp.toPx(),
          bx - leafLen * 1.1f,
          jy + 24.dp.toPx(),
        )
        cubicTo(
          bx - leafLen * 0.7f,
          jy + 12.dp.toPx(),
          bx - leafLen * 0.3f,
          jy + 4.dp.toPx(),
          bx - 2.dp.toPx(),
          jy,
        )
        close()
      }
    drawPath(bLeaf, leafFill)
    drawPath(bLeaf, strokeColor.copy(alpha = p.midAlpha), style = p.stroke)
  }

  val rx = w * 0.12f
  val ry = h * 0.88f
  for (step in 1..4) {
    val radius = (step * 34).dp.toPx()
    val ringAlpha = (baseAlpha * (1.15f - step * 0.14f)).coerceIn(0f, 1f)
    drawArc(
      color = strokeColor.copy(alpha = ringAlpha),
      startAngle = 260f,
      sweepAngle = 100f,
      useCenter = false,
      topLeft = Offset(rx - radius, ry - radius),
      size = Size(radius * 2, radius * 2),
      style = p.stroke,
    )
  }

  for (i in 0..1) {
    val startX = w * (0.08f + i * 0.09f)
    val steam =
      Path().apply {
        moveTo(startX, h * 0.80f)
        cubicTo(
          startX - w * 0.04f,
          h * 0.60f,
          startX + w * 0.06f,
          h * 0.40f,
          startX - w * 0.02f,
          h * 0.20f,
        )
      }
    drawPath(steam, strokeColor.copy(alpha = p.softAlpha), style = p.stroke)
  }
}

internal fun DrawScope.drawAlpineFullPage(strokeColor: Color, p: ThemeArtPalette) {
  val w = size.width
  val h = size.height
  val mainInk = strokeColor.copy(alpha = p.coreAlpha)
  val glacierWash = lerp(strokeColor, Color(0xFFBAE6FD), 0.35f).copy(alpha = p.washAlpha)

  val peakMain =
    Path().apply {
      moveTo(w * 0.08f, h * 0.28f)
      lineTo(w * 0.46f, h * 0.11f)
      lineTo(w * 0.88f, h * 0.26f)
    }
  val glacierShade =
    Path().apply {
      moveTo(w * 0.46f, h * 0.11f)
      lineTo(w * 0.88f, h * 0.26f)
      lineTo(w * 0.42f, h * 0.28f)
      lineTo(w * 0.48f, h * 0.23f)
      lineTo(w * 0.40f, h * 0.18f)
      close()
    }
  val peakBack =
    Path().apply {
      moveTo(w * 0.46f, h * 0.20f)
      lineTo(w * 0.72f, h * 0.13f)
      lineTo(w * 0.98f, h * 0.24f)
    }
  val snowRidge =
    Path().apply {
      moveTo(w * 0.46f, h * 0.11f)
      lineTo(w * 0.40f, h * 0.18f)
      lineTo(w * 0.48f, h * 0.23f)
      lineTo(w * 0.42f, h * 0.28f)
    }
  drawPath(glacierShade, glacierWash)
  drawPath(peakBack, strokeColor.copy(alpha = p.softAlpha), style = p.stroke)
  drawPath(peakMain, mainInk, style = p.boldStroke)
  drawPath(snowRidge, mainInk, style = p.stroke)

  val contour1 =
    Path().apply {
      moveTo(w * 0.02f, h * 0.45f)
      cubicTo(w * 0.32f, h * 0.40f, w * 0.68f, h * 0.52f, w * 0.98f, h * 0.46f)
    }
  val contour2 =
    Path().apply {
      moveTo(w * 0.02f, h * 0.64f)
      cubicTo(w * 0.38f, h * 0.68f, w * 0.72f, h * 0.58f, w * 0.98f, h * 0.66f)
    }
  drawPath(contour1, strokeColor.copy(alpha = p.softAlpha), style = p.stroke)
  drawPath(contour2, strokeColor.copy(alpha = p.softAlpha * 0.85f), style = p.fineStroke)

  val pineTrees =
    listOf(
      Offset(w * 0.12f, h * 0.88f) to 28.dp.toPx(),
      Offset(w * 0.22f, h * 0.85f) to 34.dp.toPx(),
      Offset(w * 0.32f, h * 0.89f) to 24.dp.toPx(),
      Offset(w * 0.74f, h * 0.87f) to 30.dp.toPx(),
      Offset(w * 0.86f, h * 0.84f) to 36.dp.toPx(),
      Offset(w * 0.94f, h * 0.88f) to 22.dp.toPx(),
    )
  pineTrees.forEach { (base, treeH) ->
    val treePath = buildTieredPineTreePath(base, treeH, 0.52f)
    drawPath(treePath, glacierWash)
    drawPath(treePath, strokeColor.copy(alpha = p.midAlpha), style = p.stroke)
  }
}

internal fun DrawScope.drawAbyssFullPage(strokeColor: Color, baseAlpha: Float, p: ThemeArtPalette) {
  val w = size.width
  val h = size.height
  val mainInk = strokeColor.copy(alpha = p.coreAlpha)
  val abyssWash = lerp(strokeColor, Color(0xFF0EA5E9), 0.30f).copy(alpha = p.washAlpha)

  listOf(0.16f, 0.34f, 0.52f, 0.70f, 0.88f).forEachIndexed { idx, baseRatio ->
    val yBase = h * baseRatio
    val inv = if (idx % 2 == 0) 1f else -1f
    val wave =
      Path().apply {
        moveTo(0f, yBase)
        cubicTo(
          w * 0.28f,
          yBase - h * 0.05f * inv,
          w * 0.65f,
          yBase + h * 0.06f * inv,
          w,
          yBase - h * 0.02f * inv,
        )
      }
    val waveAlpha = (baseAlpha * (0.72f + idx * 0.12f)).coerceIn(0f, 1f)
    drawPath(
      wave,
      strokeColor.copy(alpha = waveAlpha),
      style = if (idx % 2 == 0) p.boldStroke else p.stroke,
    )
  }

  val jx = w * 0.75f
  val jy = h * 0.22f
  val jw = minOf(w, h) * 0.17f
  val jh = minOf(w, h) * 0.12f
  val bell = buildJellyfishBellPath(jx, jy, jw, jh, 1.4f)
  drawPath(bell, abyssWash)
  drawPath(bell, mainInk, style = p.boldStroke)

  for (to in listOf(-0.6f, -0.2f, 0.2f, 0.6f)) {
    val startX = jx + jw * to
    val tentacle =
      Path().apply {
        moveTo(startX, jy)
        cubicTo(
          startX - w * 0.05f,
          jy + h * 0.12f,
          startX + w * 0.05f,
          jy + h * 0.24f,
          startX - w * 0.03f,
          jy + h * 0.38f,
        )
      }
    drawPath(tentacle, strokeColor.copy(alpha = p.midAlpha), style = p.stroke)
  }

  val bubbles =
    listOf(
      Offset(w * 0.14f, h * 0.25f) to 3.dp.toPx(),
      Offset(w * 0.09f, h * 0.42f) to 4.5.dp.toPx(),
      Offset(w * 0.18f, h * 0.58f) to 3.5.dp.toPx(),
      Offset(w * 0.11f, h * 0.75f) to 2.5.dp.toPx(),
      Offset(w * 0.16f, h * 0.90f) to 4.dp.toPx(),
      Offset(w * 0.41f, h * 0.59f) to 2.2.dp.toPx(),
      Offset(w * 0.44f, h * 0.55f) to 3.2.dp.toPx(),
    )
  bubbles.forEach { (center, r) ->
    drawCircle(abyssWash, r, center)
    drawCircle(mainInk, r, center, style = p.stroke)
  }

  drawAbyssFish(
    Offset(w * 0.29f, h * 0.62f),
    minOf(w, h) * 0.16f,
    true,
    mainInk,
    p.boldStroke,
    p.stroke,
    abyssWash,
  )
  drawAbyssFish(
    Offset(w * 0.18f, h * 0.53f),
    minOf(w, h) * 0.09f,
    true,
    strokeColor.copy(alpha = p.midAlpha),
    p.stroke,
    p.fineStroke,
    abyssWash,
  )
  drawAbyssFish(
    Offset(w * 0.74f, h * 0.80f),
    minOf(w, h) * 0.13f,
    false,
    mainInk,
    p.boldStroke,
    p.stroke,
    abyssWash,
  )
}

internal fun DrawScope.drawTimberFullPage(
  strokeColor: Color,
  baseAlpha: Float,
  p: ThemeArtPalette,
) {
  val w = size.width
  val h = size.height
  val mainInk = strokeColor.copy(alpha = p.coreAlpha)
  val cx = w * 0.92f
  val cy = h * 0.28f

  drawCircle(
    color = lerp(strokeColor, Color(0xFFFBBF24), 0.25f).copy(alpha = p.washAlpha),
    radius = 76.dp.toPx(),
    center = Offset(cx, cy),
  )

  for (i in 1..7) {
    val r = (i * 38).dp.toPx()
    val ring =
      Path().apply {
        moveTo(cx, cy - r)
        cubicTo(
          cx - r * 0.82f,
          cy - r * 0.90f + (i * 4),
          cx - r * 1.35f,
          cy - r * 0.25f - (i * 3),
          cx - r * 1.25f,
          cy,
        )
        cubicTo(
          cx - r * 1.15f,
          cy + r * 0.35f + (i * 3),
          cx - r * 0.82f,
          cy + r * 0.92f - (i * 4),
          cx,
          cy + r,
        )
      }
    val ringAlpha = (baseAlpha * (0.78f + (i % 3) * 0.20f)).coerceIn(0f, 1f)
    drawPath(
      ring,
      strokeColor.copy(alpha = ringAlpha),
      style = if (i % 2 == 1) p.boldStroke else p.stroke,
    )
  }

  for (k in -3..3) {
    val rayAngle = (180.0 + k * 14.0) * (Math.PI / 180.0)
    val r1 = 38.dp.toPx()
    val r2 = minOf(w, h) * 0.85f
    drawLine(
      mainInk.copy(alpha = p.softAlpha),
      Offset((cx + r1 * cos(rayAngle)).toFloat(), (cy + r1 * sin(rayAngle)).toFloat()),
      Offset((cx + r2 * cos(rayAngle)).toFloat(), (cy + r2 * sin(rayAngle)).toFloat()),
      p.fineStroke.width,
      StrokeCap.Round,
    )
  }
}

internal fun DrawScope.drawTerracottaFullPage(
  strokeColor: Color,
  baseAlpha: Float,
  p: ThemeArtPalette,
) {
  val w = size.width
  val h = size.height
  val mainInk = strokeColor.copy(alpha = p.coreAlpha)
  val sunWash = lerp(strokeColor, Color(0xFFFB923C), 0.30f).copy(alpha = p.washAlpha)
  val archX = w * 0.70f
  val archY = h * 0.12f
  val archW = minOf(w, h) * 0.19f
  val archH = h * 0.30f

  val arch =
    Path().apply {
      moveTo(archX - archW, archY + archH)
      lineTo(archX - archW, archY)
      cubicTo(
        archX - archW,
        archY - archW * 0.95f,
        archX + archW,
        archY - archW * 0.95f,
        archX + archW,
        archY,
      )
      lineTo(archX + archW, archY + archH)
    }

  val sunCenter = Offset(archX, archY + archH * 0.35f)
  val sunRadius = archW * 0.70f
  drawArc(
    color = sunWash,
    startAngle = 180f,
    sweepAngle = 180f,
    useCenter = true,
    topLeft = Offset(sunCenter.x - sunRadius, sunCenter.y - sunRadius),
    size = Size(sunRadius * 2, sunRadius * 2),
  )
  drawPath(arch, mainInk, style = p.boldStroke)
  drawArc(
    color = mainInk,
    startAngle = 180f,
    sweepAngle = 180f,
    useCenter = false,
    topLeft = Offset(sunCenter.x - sunRadius, sunCenter.y - sunRadius),
    size = Size(sunRadius * 2, sunRadius * 2),
    style = p.boldStroke,
  )
  for (step in 1..3) {
    val rayR = sunRadius + step * 10.dp.toPx()
    val arcAlpha = (baseAlpha * (1.05f - step * 0.18f)).coerceIn(0f, 1f)
    drawArc(
      color = strokeColor.copy(alpha = arcAlpha),
      startAngle = 195f,
      sweepAngle = 150f,
      useCenter = false,
      topLeft = Offset(sunCenter.x - rayR, sunCenter.y - rayR),
      size = Size(rayR * 2, rayR * 2),
      style = p.stroke,
    )
  }

  listOf(0.48f to 0.08f, 0.62f to -0.07f, 0.78f to 0.09f, 0.92f to -0.06f).forEachIndexed {
    idx,
    (yRatio, amp) ->
    val yBase = h * yRatio
    val dune =
      Path().apply {
        moveTo(0f, yBase)
        cubicTo(w * 0.32f, yBase + h * amp, w * 0.68f, yBase - h * amp, w, yBase + h * amp * 0.5f)
      }
    drawPath(
      dune,
      strokeColor.copy(alpha = p.midAlpha),
      style = if (idx % 2 == 0) p.boldStroke else p.stroke,
    )
  }
}

internal fun DrawScope.drawObsidianFullPage(strokeColor: Color, p: ThemeArtPalette) {
  val w = size.width
  val h = size.height
  val mainInk = strokeColor.copy(alpha = p.coreAlpha)
  val facetWash = lerp(strokeColor, Color(0xFFFDE68A), 0.30f).copy(alpha = p.washAlpha)
  val apex = Offset(w * 0.72f, h * 0.18f)
  val verts =
    listOf(
      Offset(w * 0.52f, h * 0.08f),
      Offset(w * 0.85f, h * 0.06f),
      Offset(w * 0.95f, h * 0.20f),
      Offset(w * 0.78f, h * 0.35f),
      Offset(w * 0.48f, h * 0.30f),
      Offset(w * 0.38f, h * 0.18f),
    )

  for (i in verts.indices step 2) {
    val next = verts[(i + 1) % verts.size]
    val facet =
      Path().apply {
        moveTo(apex.x, apex.y)
        lineTo(verts[i].x, verts[i].y)
        lineTo(next.x, next.y)
        close()
      }
    drawPath(facet, facetWash)
  }

  val outerPrism =
    Path().apply {
      moveTo(verts[0].x, verts[0].y)
      verts.drop(1).forEach { lineTo(it.x, it.y) }
      close()
    }
  drawPath(outerPrism, mainInk, style = p.boldStroke)
  verts.forEach { drawLine(mainInk, apex, it, p.stroke.width, p.stroke.cap) }

  drawLine(
    strokeColor.copy(alpha = p.softAlpha),
    verts[0],
    verts[2],
    p.fineStroke.width,
    p.stroke.cap,
  )
  drawLine(
    strokeColor.copy(alpha = p.softAlpha),
    verts[5],
    verts[3],
    p.fineStroke.width,
    p.stroke.cap,
  )
  drawLine(
    strokeColor.copy(alpha = p.softAlpha),
    verts[1],
    verts[4],
    p.fineStroke.width,
    p.stroke.cap,
  )

  val cleavageLines =
    listOf(
      Offset(0f, h * 0.38f) to Offset(w * 0.45f, h * 0.52f),
      Offset(w * 0.45f, h * 0.52f) to Offset(w * 0.98f, h * 0.44f),
      Offset(w * 0.05f, h * 0.65f) to Offset(w * 0.58f, h * 0.74f),
      Offset(w * 0.58f, h * 0.74f) to Offset(w, h * 0.68f),
      Offset(0f, h * 0.88f) to Offset(w * 0.50f, h * 0.82f),
      Offset(w * 0.50f, h * 0.82f) to Offset(w * 0.95f, h * 0.94f),
    )
  cleavageLines.forEach { (start, end) ->
    drawLine(strokeColor.copy(alpha = p.softAlpha), start, end, p.stroke.width, p.stroke.cap)
  }

  val shard1 =
    Path().apply {
      moveTo(w * 0.15f, h * 0.22f)
      lineTo(w * 0.23f, h * 0.18f)
      lineTo(w * 0.20f, h * 0.32f)
      close()
    }
  val shard2 =
    Path().apply {
      moveTo(w * 0.86f, h * 0.72f)
      lineTo(w * 0.94f, h * 0.67f)
      lineTo(w * 0.90f, h * 0.82f)
      close()
    }
  listOf(shard1, shard2).forEach { shard ->
    drawPath(shard, facetWash)
    drawPath(shard, strokeColor.copy(alpha = p.midAlpha), style = p.stroke)
  }
}

internal fun DrawScope.drawCosmicSaturn(
  center: Offset,
  planetRadius: Float,
  strokeColor: Color,
  strokeStyle: Stroke,
  fineStrokeStyle: Stroke,
  baseAlpha: Float = 1f,
) {
  val ringGlow = lerp(strokeColor, Color(0xFFD8B4FE), 0.45f)
  val glowAlpha = (baseAlpha * 0.90f).coerceIn(0f, 1f)
  val coreAlpha = (baseAlpha * 1.15f).coerceIn(0f, 1f)

  drawCircle(
    brush =
      Brush.radialGradient(
        colors =
          listOf(
            strokeColor.copy(alpha = (glowAlpha * 0.50f).coerceIn(0f, 1f)),
            ringGlow.copy(alpha = (glowAlpha * 0.24f).coerceIn(0f, 1f)),
            Color.Transparent,
          ),
        center = center,
        radius = planetRadius * 2.4f,
      ),
    radius = planetRadius * 2.4f,
    center = center,
  )

  drawCircle(
    brush =
      Brush.radialGradient(
        colors =
          listOf(
            Color(0xFFF5F3FF).copy(alpha = (glowAlpha * 0.28f).coerceIn(0f, 1f)),
            strokeColor.copy(alpha = (glowAlpha * 0.14f).coerceIn(0f, 1f)),
            Color.Transparent,
          ),
        center = Offset(center.x - planetRadius * 0.34f, center.y - planetRadius * 0.34f),
        radius = planetRadius * 1.2f,
      ),
    radius = planetRadius,
    center = center,
  )

  val haloStroke =
    Stroke(width = strokeStyle.width * 2.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
  drawCircle(
    strokeColor.copy(alpha = (glowAlpha * 0.34f).coerceIn(0f, 1f)),
    planetRadius,
    center,
    style = haloStroke,
  )
  drawCircle(strokeColor.copy(alpha = coreAlpha), planetRadius, center, style = strokeStyle)

  val ringRx = planetRadius * 2.2f
  val ringRy = planetRadius * 0.62f
  val outerTopLeft = Offset(center.x - ringRx, center.y - ringRy)
  val outerSize = Size(ringRx * 2, ringRy * 2)
  drawOval(
    ringGlow.copy(alpha = (glowAlpha * 0.34f).coerceIn(0f, 1f)),
    outerTopLeft,
    outerSize,
    style = haloStroke,
  )
  drawOval(
    ringGlow.copy(alpha = (coreAlpha * 0.95f).coerceIn(0f, 1f)),
    outerTopLeft,
    outerSize,
    style = strokeStyle,
  )
  drawOval(
    color = strokeColor.copy(alpha = (coreAlpha * 0.55f).coerceIn(0f, 1f)),
    topLeft = Offset(center.x - ringRx * 0.82f, center.y - ringRy * 0.82f),
    size = Size(ringRx * 1.64f, ringRy * 1.64f),
    style = fineStrokeStyle,
  )
}

internal fun DrawScope.drawCosmicStar(
  center: Offset,
  radius: Float,
  strokeColor: Color,
  strokeStyle: Stroke,
  baseAlpha: Float = 1f,
  tint: Color = Color(0xFFFEF3C7),
) {
  val starTone = lerp(strokeColor, tint, 0.55f)
  val glowAlpha = (baseAlpha * 1.05f).coerceIn(0f, 1f)
  val coreAlpha = (baseAlpha * 1.35f).coerceIn(0f, 1f)

  drawCircle(
    brush =
      Brush.radialGradient(
        colors =
          listOf(
            Color.White.copy(alpha = (glowAlpha * 0.52f).coerceIn(0f, 1f)),
            starTone.copy(alpha = (glowAlpha * 0.24f).coerceIn(0f, 1f)),
            Color.Transparent,
          ),
        center = center,
        radius = radius * 2.3f,
      ),
    radius = radius * 2.3f,
    center = center,
  )

  val (sx, sy) = center
  val starPath =
    Path().apply {
      moveTo(sx, sy - radius)
      quadraticTo(sx, sy, sx + radius, sy)
      quadraticTo(sx, sy, sx, sy + radius)
      quadraticTo(sx, sy, sx - radius, sy)
      quadraticTo(sx, sy, sx, sy - radius)
      close()
    }
  val haloStroke =
    Stroke(width = strokeStyle.width * 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
  drawPath(
    starPath,
    starTone.copy(alpha = (glowAlpha * 0.38f).coerceIn(0f, 1f)),
    style = haloStroke,
  )
  drawPath(starPath, starTone.copy(alpha = coreAlpha), style = strokeStyle)
  drawCircle(
    color = Color.White.copy(alpha = (baseAlpha * 1.65f).coerceIn(0f, 1f)),
    radius = (radius * 0.14f).coerceAtLeast(1.2.dp.toPx()),
    center = center,
  )
}

internal fun DrawScope.drawAbyssFish(
  center: Offset,
  length: Float,
  facingRight: Boolean,
  strokeColor: Color,
  strokeStyle: Stroke,
  fineStrokeStyle: Stroke,
  fillColor: Color? = null,
) {
  val dir = if (facingRight) 1f else -1f
  val halfLen = length * 0.5f
  val halfHeight = length * 0.28f
  val noseX = center.x + dir * halfLen * 0.72f
  val tailBaseX = center.x - dir * halfLen * 0.48f
  val tailTipX = center.x - dir * halfLen * 0.92f

  val bodyPath =
    Path().apply {
      moveTo(noseX, center.y)
      cubicTo(
        center.x + dir * halfLen * 0.35f,
        center.y - halfHeight * 1.05f,
        center.x - dir * halfLen * 0.15f,
        center.y - halfHeight * 0.85f,
        tailBaseX,
        center.y - halfHeight * 0.16f,
      )
      lineTo(tailBaseX, center.y + halfHeight * 0.16f)
      cubicTo(
        center.x - dir * halfLen * 0.15f,
        center.y + halfHeight * 0.85f,
        center.x + dir * halfLen * 0.35f,
        center.y + halfHeight * 1.05f,
        noseX,
        center.y,
      )
      close()
    }
  val tailPath =
    Path().apply {
      moveTo(tailBaseX, center.y - halfHeight * 0.12f)
      quadraticTo(
        tailTipX + dir * halfLen * 0.12f,
        center.y - halfHeight * 0.88f,
        tailTipX,
        center.y - halfHeight * 0.84f,
      )
      quadraticTo(
        tailBaseX - dir * halfLen * 0.18f,
        center.y,
        tailTipX,
        center.y + halfHeight * 0.84f,
      )
      quadraticTo(
        tailTipX + dir * halfLen * 0.12f,
        center.y + halfHeight * 0.88f,
        tailBaseX,
        center.y + halfHeight * 0.12f,
      )
    }
  val dorsalFin =
    Path().apply {
      moveTo(center.x + dir * halfLen * 0.12f, center.y - halfHeight * 0.74f)
      quadraticTo(
        center.x - dir * halfLen * 0.12f,
        center.y - halfHeight * 1.38f,
        center.x - dir * halfLen * 0.26f,
        center.y - halfHeight * 0.56f,
      )
    }
  val gillCurve =
    Path().apply {
      moveTo(center.x + dir * halfLen * 0.30f, center.y - halfHeight * 0.34f)
      quadraticTo(
        center.x + dir * halfLen * 0.18f,
        center.y,
        center.x + dir * halfLen * 0.30f,
        center.y + halfHeight * 0.34f,
      )
    }

  if (fillColor != null) {
    drawPath(bodyPath, fillColor)
    drawPath(tailPath, fillColor)
  }
  drawPath(bodyPath, strokeColor, style = strokeStyle)
  drawPath(tailPath, strokeColor, style = strokeStyle)
  drawPath(dorsalFin, strokeColor, style = fineStrokeStyle)
  drawPath(
    gillCurve,
    strokeColor.copy(alpha = (strokeColor.alpha * 0.75f).coerceIn(0f, 1f)),
    style = fineStrokeStyle,
  )
  drawCircle(
    color = strokeColor,
    radius = (length * 0.04f).coerceAtLeast(1.4.dp.toPx()),
    center = Offset(center.x + dir * halfLen * 0.46f, center.y - halfHeight * 0.16f),
  )
}
