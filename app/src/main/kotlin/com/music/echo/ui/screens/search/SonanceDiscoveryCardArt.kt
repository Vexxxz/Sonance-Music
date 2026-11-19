package echo.music.iad1tya.ui.screens.search

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * Sonance Aesthetic Acoustic Instrument Vector Art
 * Pure procedural vector drawing for Discovery & Genre cards.
 * Zero network requests, 0 KB image download, 100% offline & anti-slop.
 */
enum class AcousticInstrument {
  SAXOPHONE,
  ACOUSTIC_GUITAR,
  ELECTRIC_GUITAR,
  FLOWING_PIANO,
  TURNTABLE_SYNTH,
  VINTAGE_MIC,
  VINYL_SPIN,
  HARMONIC_RIPPLE,
  RHYTHM_PULSE,
  CRESCENT_LULLABY,
  INDONESIA_CREST,
  GLOBAL_ORBIT,
}

data class SonanceDiscoveryPalette(
  val startColor: Color,
  val endColor: Color,
  val lineTint: Color,
)

object DiscoveryPalettes {
  // Rich, mature human editorial pigments (Non-slop, inspired by vinyl art and Apple Music)
  val Jazz = SonanceDiscoveryPalette(
    startColor = Color(0xFF26140B),
    endColor = Color(0xFF4A2A14),
    lineTint = Color(0xFFFFD188)
  )

  val Rock = SonanceDiscoveryPalette(
    startColor = Color(0xFF261210),
    endColor = Color(0xFF4D1C18),
    lineTint = Color(0xFFFF8E72)
  )

  val Pop = SonanceDiscoveryPalette(
    startColor = Color(0xFF2D131A),
    endColor = Color(0xFF52222E),
    lineTint = Color(0xFFFF9EB5)
  )

  val IndieAcoustic = SonanceDiscoveryPalette(
    startColor = Color(0xFF132118),
    endColor = Color(0xFF233B2B),
    lineTint = Color(0xFFAFE0BE)
  )

  val Electronic = SonanceDiscoveryPalette(
    startColor = Color(0xFF0C1924),
    endColor = Color(0xFF143045),
    lineTint = Color(0xFF7DE5FF)
  )

  val RnBSoul = SonanceDiscoveryPalette(
    startColor = Color(0xFF221124),
    endColor = Color(0xFF431D47),
    lineTint = Color(0xFFE5A9F0)
  )

  val Relax = SonanceDiscoveryPalette(
    startColor = Color(0xFF0D1E1E),
    endColor = Color(0xFF193A39),
    lineTint = Color(0xFF86E6DD)
  )

  val Focus = SonanceDiscoveryPalette(
    startColor = Color(0xFF151821),
    endColor = Color(0xFF262C3D),
    lineTint = Color(0xFFC4D1EA)
  )

  val Workout = SonanceDiscoveryPalette(
    startColor = Color(0xFF28140B),
    endColor = Color(0xFF4E2412),
    lineTint = Color(0xFFFFAB6E)
  )

  val Sleep = SonanceDiscoveryPalette(
    startColor = Color(0xFF101224),
    endColor = Color(0xFF1C2242),
    lineTint = Color(0xFFB4C2FF)
  )

  val ChartIndonesia = SonanceDiscoveryPalette(
    startColor = Color(0xFF2E0E12),
    endColor = Color(0xFF5E171E),
    lineTint = Color(0xFFFFB3B8)
  )

  val ChartGlobal = SonanceDiscoveryPalette(
    startColor = Color(0xFF0F172E),
    endColor = Color(0xFF1D2E5C),
    lineTint = Color(0xFF98B8FF)
  )
}

@Composable
fun SonanceInstrumentVectorArt(
  instrument: AcousticInstrument,
  lineTint: Color,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier.fillMaxSize()) {
    val strokeWidth = 1.6.dp.toPx()
    val fineStrokeWidth = 1.0.dp.toPx()
    val mainStroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val fineStroke = Stroke(width = fineStrokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)

    when (instrument) {
      AcousticInstrument.SAXOPHONE -> drawSaxophone(lineTint, mainStroke, fineStroke)
      AcousticInstrument.ACOUSTIC_GUITAR -> drawAcousticGuitar(lineTint, mainStroke, fineStroke)
      AcousticInstrument.ELECTRIC_GUITAR -> drawElectricGuitar(lineTint, mainStroke, fineStroke)
      AcousticInstrument.FLOWING_PIANO -> drawFlowingPiano(lineTint, mainStroke, fineStroke)
      AcousticInstrument.TURNTABLE_SYNTH -> drawTurntableSynth(lineTint, mainStroke, fineStroke)
      AcousticInstrument.VINTAGE_MIC -> drawVintageMic(lineTint, mainStroke, fineStroke)
      AcousticInstrument.VINYL_SPIN -> drawVinylSpin(lineTint, mainStroke, fineStroke)
      AcousticInstrument.HARMONIC_RIPPLE -> drawHarmonicRipple(lineTint, mainStroke, fineStroke)
      AcousticInstrument.RHYTHM_PULSE -> drawRhythmPulse(lineTint, mainStroke)
      AcousticInstrument.CRESCENT_LULLABY -> drawCrescentLullaby(lineTint, mainStroke, fineStroke)
      AcousticInstrument.INDONESIA_CREST -> drawIndonesiaCrest(lineTint, mainStroke, fineStroke)
      AcousticInstrument.GLOBAL_ORBIT -> drawGlobalOrbit(lineTint, mainStroke, fineStroke)
    }
  }
}

// ==========================================
// INDIVIDUAL INSTRUMENT DRAWING PROCEDURES
// ==========================================

private fun DrawScope.drawSaxophone(tint: Color, mainStroke: Stroke, fineStroke: Stroke) {
  val w = size.width
  val h = size.height

  val primaryColor = tint.copy(alpha = 0.55f)
  val subtleColor = tint.copy(alpha = 0.28f)

  val bodyPath = Path().apply {
    // Neck starts top right
    moveTo(w * 0.78f, h * 0.12f)
    // Curving neck down
    quadraticTo(w * 0.64f, h * 0.32f, w * 0.68f, h * 0.62f)
    // Bottom U-bend loop
    cubicTo(w * 0.70f, h * 0.90f, w * 0.88f, h * 0.90f, w * 0.88f, h * 0.62f)
    // Bell flare
    cubicTo(w * 0.88f, h * 0.44f, w * 0.96f, h * 0.30f, w * 0.98f, h * 0.26f)
  }
  drawPath(bodyPath, primaryColor, style = mainStroke)

  // Inner contour line for 3D body feel
  val innerPath = Path().apply {
    moveTo(w * 0.80f, h * 0.16f)
    quadraticTo(w * 0.68f, h * 0.34f, w * 0.72f, h * 0.60f)
    cubicTo(w * 0.74f, h * 0.82f, w * 0.84f, h * 0.82f, w * 0.84f, h * 0.62f)
  }
  drawPath(innerPath, subtleColor, style = fineStroke)

  // Bell flare opening oval
  drawOval(
    color = primaryColor,
    topLeft = Offset(w * 0.90f, h * 0.21f),
    size = Size(w * 0.10f, h * 0.14f),
    style = fineStroke
  )

  // 3 Tone keys on the neck
  val keyPositions = listOf(
    Offset(w * 0.67f, h * 0.38f),
    Offset(w * 0.68f, h * 0.46f),
    Offset(w * 0.69f, h * 0.54f),
  )
  keyPositions.forEach { pos ->
    drawCircle(color = primaryColor, radius = 2.5.dp.toPx(), center = pos)
    drawLine(
      color = subtleColor,
      start = pos,
      end = Offset(pos.x + 8.dp.toPx(), pos.y - 4.dp.toPx()),
      strokeWidth = 1.dp.toPx()
    )
  }
}

private fun DrawScope.drawAcousticGuitar(tint: Color, mainStroke: Stroke, fineStroke: Stroke) {
  val w = size.width
  val h = size.height
  val primaryColor = tint.copy(alpha = 0.55f)
  val subtleColor = tint.copy(alpha = 0.28f)

  // Guitar body centered in right quadrant
  val bodyPath = Path().apply {
    // Upper bout
    moveTo(w * 0.80f, h * 0.15f)
    cubicTo(w * 0.68f, h * 0.18f, w * 0.66f, h * 0.36f, w * 0.74f, h * 0.45f) // waist in
    cubicTo(w * 0.64f, h * 0.55f, w * 0.68f, h * 0.88f, w * 0.82f, h * 0.90f) // lower bout
    cubicTo(w * 0.94f, h * 0.88f, w * 0.98f, h * 0.60f, w * 0.88f, h * 0.45f) // other waist
    cubicTo(w * 0.94f, h * 0.35f, w * 0.92f, h * 0.18f, w * 0.80f, h * 0.15f)
  }
  drawPath(bodyPath, primaryColor, style = mainStroke)

  // Soundhole
  val soundholeCenter = Offset(w * 0.79f, h * 0.48f)
  val soundholeRadius = h * 0.12f
  drawCircle(color = primaryColor, radius = soundholeRadius, center = soundholeCenter, style = fineStroke)
  drawCircle(color = subtleColor, radius = soundholeRadius * 0.65f, center = soundholeCenter, style = fineStroke)

  // Bridge
  drawRoundRect(
    color = primaryColor,
    topLeft = Offset(w * 0.73f, h * 0.70f),
    size = Size(w * 0.12f, h * 0.05f),
    cornerRadius = CornerRadius(2.dp.toPx()),
    style = fineStroke
  )

  // Harmonic acoustic strings running across body
  val stringOffsets = listOf(-3.dp.toPx(), -1.dp.toPx(), 1.dp.toPx(), 3.dp.toPx())
  stringOffsets.forEach { off ->
    drawLine(
      color = subtleColor,
      start = Offset(soundholeCenter.x + off, h * 0.08f),
      end = Offset(soundholeCenter.x + off, h * 0.70f),
      strokeWidth = 1.dp.toPx()
    )
  }
}

private fun DrawScope.drawElectricGuitar(tint: Color, mainStroke: Stroke, fineStroke: Stroke) {
  val w = size.width
  val h = size.height
  val primaryColor = tint.copy(alpha = 0.55f)
  val subtleColor = tint.copy(alpha = 0.28f)

  // Slanted offset double-cutaway electric guitar
  val bodyPath = Path().apply {
    // Upper horn (longer)
    moveTo(w * 0.68f, h * 0.14f)
    cubicTo(w * 0.72f, h * 0.28f, w * 0.62f, h * 0.40f, w * 0.64f, h * 0.68f) // waist
    cubicTo(w * 0.66f, h * 0.92f, w * 0.86f, h * 0.92f, w * 0.92f, h * 0.72f) // base
    cubicTo(w * 0.94f, h * 0.50f, w * 0.84f, h * 0.38f, w * 0.86f, h * 0.28f) // lower horn
    cubicTo(w * 0.84f, h * 0.22f, w * 0.78f, h * 0.26f, w * 0.74f, h * 0.28f) // cutaway
    close()
  }
  drawPath(bodyPath, primaryColor, style = mainStroke)

  // Pickguard accent contour
  val pickguard = Path().apply {
    moveTo(w * 0.70f, h * 0.35f)
    quadraticTo(w * 0.74f, h * 0.55f, w * 0.85f, h * 0.60f)
  }
  drawPath(pickguard, subtleColor, style = fineStroke)

  // Dual Humbucker Pickups
  drawRoundRect(
    color = primaryColor,
    topLeft = Offset(w * 0.72f, h * 0.45f),
    size = Size(w * 0.11f, h * 0.045f),
    cornerRadius = CornerRadius(2.dp.toPx()),
    style = fineStroke
  )
  drawRoundRect(
    color = primaryColor,
    topLeft = Offset(w * 0.72f, h * 0.53f),
    size = Size(w * 0.11f, h * 0.045f),
    cornerRadius = CornerRadius(2.dp.toPx()),
    style = fineStroke
  )

  // Bridge
  drawLine(
    color = primaryColor,
    start = Offset(w * 0.73f, h * 0.66f),
    end = Offset(w * 0.82f, h * 0.66f),
    strokeWidth = 2.dp.toPx()
  )

  // Knobs
  drawCircle(primaryColor, 2.dp.toPx(), Offset(w * 0.85f, h * 0.72f))
  drawCircle(primaryColor, 2.dp.toPx(), Offset(w * 0.82f, h * 0.78f))
}

private fun DrawScope.drawFlowingPiano(tint: Color, mainStroke: Stroke, fineStroke: Stroke) {
  val w = size.width
  val h = size.height
  val primaryColor = tint.copy(alpha = 0.55f)
  val subtleColor = tint.copy(alpha = 0.25f)

  // Elegant sinusoidal cascading piano key ribbon
  val ribbonTop = Path().apply {
    moveTo(w * 0.56f, h * 0.78f)
    cubicTo(w * 0.68f, h * 0.40f, w * 0.80f, h * 0.88f, w * 0.98f, h * 0.20f)
  }
  val ribbonBottom = Path().apply {
    moveTo(w * 0.56f, h * 0.94f)
    cubicTo(w * 0.68f, h * 0.56f, w * 0.80f, h * 1.04f, w * 0.98f, h * 0.36f)
  }

  drawPath(ribbonTop, primaryColor, style = mainStroke)
  drawPath(ribbonBottom, primaryColor, style = mainStroke)

  // Cascading white key dividers
  val steps = 8
  for (i in 0..steps) {
    val t = i.toFloat() / steps
    val topX = lerp(w * 0.56f, w * 0.98f, t)
    val topY = evalCubic(h * 0.78f, h * 0.40f, h * 0.88f, h * 0.20f, t)
    val botY = evalCubic(h * 0.94f, h * 0.56f, h * 1.04f, h * 0.36f, t)

    drawLine(
      color = subtleColor,
      start = Offset(topX, topY),
      end = Offset(topX, botY),
      strokeWidth = 1.dp.toPx()
    )

    // Black keys on selected intervals
    if (i in listOf(1, 2, 4, 5, 7)) {
      val midY = topY + (botY - topY) * 0.55f
      drawLine(
        color = primaryColor,
        start = Offset(topX, topY),
        end = Offset(topX, midY),
        strokeWidth = 2.4.dp.toPx()
      )
    }
  }
}

private fun DrawScope.drawTurntableSynth(tint: Color, mainStroke: Stroke, fineStroke: Stroke) {
  val w = size.width
  val h = size.height
  val primaryColor = tint.copy(alpha = 0.55f)
  val subtleColor = tint.copy(alpha = 0.25f)

  // Isometric Vinyl Platter
  val platterCenter = Offset(w * 0.76f, h * 0.55f)
  val rx = w * 0.19f
  val ry = h * 0.34f

  // Platter rim
  drawOval(
    color = primaryColor,
    topLeft = Offset(platterCenter.x - rx, platterCenter.y - ry),
    size = Size(rx * 2, ry * 2),
    style = mainStroke
  )

  // Concentric grooves
  drawOval(
    color = subtleColor,
    topLeft = Offset(platterCenter.x - rx * 0.75f, platterCenter.y - ry * 0.75f),
    size = Size(rx * 1.5f, ry * 1.5f),
    style = fineStroke
  )
  drawOval(
    color = subtleColor,
    topLeft = Offset(platterCenter.x - rx * 0.50f, platterCenter.y - ry * 0.50f),
    size = Size(rx, ry),
    style = fineStroke
  )

  // Center label & spindle
  drawOval(
    color = primaryColor,
    topLeft = Offset(platterCenter.x - rx * 0.25f, platterCenter.y - ry * 0.25f),
    size = Size(rx * 0.5f, ry * 0.5f),
    style = fineStroke
  )
  drawCircle(primaryColor, 2.5.dp.toPx(), platterCenter)

  // Tonearm angled towards vinyl
  val pivot = Offset(w * 0.95f, h * 0.20f)
  val joint = Offset(w * 0.90f, h * 0.42f)
  val needle = Offset(w * 0.78f, h * 0.50f)
  drawLine(primaryColor, pivot, joint, strokeWidth = 1.8.dp.toPx())
  drawLine(primaryColor, joint, needle, strokeWidth = 1.8.dp.toPx())
  drawCircle(primaryColor, 3.dp.toPx(), pivot)
  drawRect(
    color = primaryColor,
    topLeft = Offset(needle.x - 3.dp.toPx(), needle.y - 1.5.dp.toPx()),
    size = Size(6.dp.toPx(), 3.dp.toPx())
  )
}

private fun DrawScope.drawVintageMic(tint: Color, mainStroke: Stroke, fineStroke: Stroke) {
  val w = size.width
  val h = size.height
  val primaryColor = tint.copy(alpha = 0.55f)
  val subtleColor = tint.copy(alpha = 0.25f)

  // Classic capsule / pill studio mic
  val micLeft = w * 0.73f
  val micTop = h * 0.22f
  val micWidth = w * 0.14f
  val micHeight = h * 0.46f

  // Mic body capsule
  drawRoundRect(
    color = primaryColor,
    topLeft = Offset(micLeft, micTop),
    size = Size(micWidth, micHeight),
    cornerRadius = CornerRadius(micWidth / 2f),
    style = mainStroke
  )

  // Horizontal acoustic grille ribs
  val ribs = 5
  for (i in 1..ribs) {
    val y = micTop + (micHeight / (ribs + 1)) * i
    drawLine(
      color = subtleColor,
      start = Offset(micLeft + 3.dp.toPx(), y),
      end = Offset(micLeft + micWidth - 3.dp.toPx(), y),
      strokeWidth = 1.dp.toPx()
    )
  }

  // U-shaped swivel cradle
  val cradle = Path().apply {
    moveTo(micLeft - 4.dp.toPx(), micTop + micHeight * 0.4f)
    cubicTo(
      micLeft - 6.dp.toPx(), micTop + micHeight * 1.15f,
      micLeft + micWidth + 6.dp.toPx(), micTop + micHeight * 1.15f,
      micLeft + micWidth + 4.dp.toPx(), micTop + micHeight * 0.4f
    )
  }
  drawPath(cradle, primaryColor, style = fineStroke)

  // Stem under mount
  drawLine(
    color = primaryColor,
    start = Offset(micLeft + micWidth / 2f, micTop + micHeight * 1.08f),
    end = Offset(micLeft + micWidth / 2f, h * 0.90f),
    strokeWidth = 2.dp.toPx()
  )

  // Radiating vocal soundwave arcs
  val arcCenter = Offset(micLeft, micTop + micHeight * 0.35f)
  drawArc(
    color = subtleColor,
    startAngle = 135f,
    sweepAngle = 90f,
    useCenter = false,
    topLeft = Offset(arcCenter.x - 14.dp.toPx(), arcCenter.y - 14.dp.toPx()),
    size = Size(28.dp.toPx(), 28.dp.toPx()),
    style = fineStroke
  )
  drawArc(
    color = subtleColor.copy(alpha = 0.15f),
    startAngle = 135f,
    sweepAngle = 90f,
    useCenter = false,
    topLeft = Offset(arcCenter.x - 22.dp.toPx(), arcCenter.y - 22.dp.toPx()),
    size = Size(44.dp.toPx(), 44.dp.toPx()),
    style = fineStroke
  )
}

private fun DrawScope.drawVinylSpin(tint: Color, mainStroke: Stroke, fineStroke: Stroke) {
  val w = size.width
  val h = size.height
  val primaryColor = tint.copy(alpha = 0.55f)
  val subtleColor = tint.copy(alpha = 0.25f)

  // Concentric spinning vinyl record emerging from right edge
  val center = Offset(w * 0.82f, h * 0.50f)
  val r = h * 0.38f

  drawCircle(primaryColor, r, center, style = mainStroke)
  drawCircle(subtleColor, r * 0.78f, center, style = fineStroke)
  drawCircle(subtleColor, r * 0.58f, center, style = fineStroke)
  drawCircle(subtleColor, r * 0.38f, center, style = fineStroke)

  // Center label
  drawCircle(primaryColor, r * 0.24f, center, style = fineStroke)
  drawCircle(primaryColor, 3.dp.toPx(), center)

  // Specular light reflection sheen across grooves (diagonal light reflection)
  drawLine(
    color = tint.copy(alpha = 0.35f),
    start = Offset(center.x - r * 0.8f, center.y - r * 0.8f),
    end = Offset(center.x + r * 0.8f, center.y + r * 0.8f),
    strokeWidth = 1.dp.toPx()
  )
}

private fun DrawScope.drawHarmonicRipple(tint: Color, mainStroke: Stroke, fineStroke: Stroke) {
  val w = size.width
  val h = size.height
  val primaryColor = tint.copy(alpha = 0.55f)
  val subtleColor = tint.copy(alpha = 0.25f)

  val center = Offset(w * 0.80f, h * 0.50f)
  val maxR = h * 0.38f

  // Peaceful concentric harmonic rings
  listOf(0.95f, 0.72f, 0.50f, 0.28f).forEach { scale ->
    drawCircle(
      color = if (scale == 0.95f) primaryColor else subtleColor,
      radius = maxR * scale,
      center = center,
      style = if (scale == 0.95f) mainStroke else fineStroke
    )
  }

  // Vertical tuning fork in center
  val forkTop = h * 0.28f
  val forkBottom = h * 0.72f
  drawLine(primaryColor, Offset(center.x - 6.dp.toPx(), forkTop), Offset(center.x - 6.dp.toPx(), forkTop + 16.dp.toPx()), strokeWidth = 1.8.dp.toPx())
  drawLine(primaryColor, Offset(center.x + 6.dp.toPx(), forkTop), Offset(center.x + 6.dp.toPx(), forkTop + 16.dp.toPx()), strokeWidth = 1.8.dp.toPx())
  val forkCurve = Path().apply {
    moveTo(center.x - 6.dp.toPx(), forkTop + 16.dp.toPx())
    quadraticTo(center.x, forkTop + 24.dp.toPx(), center.x + 6.dp.toPx(), forkTop + 16.dp.toPx())
  }
  drawPath(forkCurve, primaryColor, style = mainStroke)
  drawLine(primaryColor, Offset(center.x, forkTop + 21.dp.toPx()), Offset(center.x, forkBottom), strokeWidth = 2.dp.toPx())
}

private fun DrawScope.drawRhythmPulse(tint: Color, mainStroke: Stroke) {
  val w = size.width
  val h = size.height
  val primaryColor = tint.copy(alpha = 0.60f)

  // High-energy acoustic BPM pulse line
  val pulse = Path().apply {
    moveTo(w * 0.58f, h * 0.60f)
    lineTo(w * 0.64f, h * 0.60f)
    lineTo(w * 0.68f, h * 0.35f)
    lineTo(w * 0.72f, h * 0.82f)
    lineTo(w * 0.76f, h * 0.18f)
    lineTo(w * 0.80f, h * 0.75f)
    lineTo(w * 0.84f, h * 0.42f)
    lineTo(w * 0.88f, h * 0.60f)
    lineTo(w * 0.96f, h * 0.60f)
  }
  drawPath(pulse, primaryColor, style = mainStroke)

  // Floating tempo dots
  drawCircle(primaryColor, 3.dp.toPx(), Offset(w * 0.76f, h * 0.18f))
  drawCircle(primaryColor, 2.dp.toPx(), Offset(w * 0.68f, h * 0.35f))
}

private fun DrawScope.drawCrescentLullaby(tint: Color, mainStroke: Stroke, fineStroke: Stroke) {
  val w = size.width
  val h = size.height
  val primaryColor = tint.copy(alpha = 0.55f)
  val subtleColor = tint.copy(alpha = 0.25f)

  val moon = Path().apply {
    moveTo(w * 0.84f, h * 0.18f)
    cubicTo(w * 0.68f, h * 0.30f, w * 0.68f, h * 0.70f, w * 0.84f, h * 0.82f)
    cubicTo(w * 0.74f, h * 0.68f, w * 0.74f, h * 0.32f, w * 0.84f, h * 0.18f)
    close()
  }
  drawPath(moon, primaryColor, style = mainStroke)

  // Gentle acoustic melody waves floating across the moon
  val wave1 = Path().apply {
    moveTo(w * 0.60f, h * 0.42f)
    quadraticTo(w * 0.72f, h * 0.36f, w * 0.85f, h * 0.44f)
  }
  val wave2 = Path().apply {
    moveTo(w * 0.62f, h * 0.58f)
    quadraticTo(w * 0.75f, h * 0.64f, w * 0.88f, h * 0.56f)
  }
  drawPath(wave1, subtleColor, style = fineStroke)
  drawPath(wave2, subtleColor, style = fineStroke)

  // Starlight sparkles
  drawCircle(primaryColor, 2.dp.toPx(), Offset(w * 0.90f, h * 0.28f))
  drawCircle(primaryColor, 1.5.dp.toPx(), Offset(w * 0.64f, h * 0.26f))
}

private fun DrawScope.drawIndonesiaCrest(tint: Color, mainStroke: Stroke, fineStroke: Stroke) {
  val w = size.width
  val h = size.height
  val primaryColor = tint.copy(alpha = 0.60f)
  val subtleColor = tint.copy(alpha = 0.30f)

  // Dynamic archipelago sonic crest
  val wave1 = Path().apply {
    moveTo(w * 0.60f, h * 0.80f)
    cubicTo(w * 0.70f, h * 0.30f, w * 0.80f, h * 0.90f, w * 0.96f, h * 0.20f)
  }
  val wave2 = Path().apply {
    moveTo(w * 0.60f, h * 0.88f)
    cubicTo(w * 0.72f, h * 0.42f, w * 0.82f, h * 0.98f, w * 0.96f, h * 0.32f)
  }
  drawPath(wave1, primaryColor, style = mainStroke)
  drawPath(wave2, subtleColor, style = fineStroke)

  // Floating star badge
  drawCircle(primaryColor, 3.5.dp.toPx(), Offset(w * 0.96f, h * 0.20f))
}

private fun DrawScope.drawGlobalOrbit(tint: Color, mainStroke: Stroke, fineStroke: Stroke) {
  val w = size.width
  val h = size.height
  val primaryColor = tint.copy(alpha = 0.60f)
  val subtleColor = tint.copy(alpha = 0.30f)

  val center = Offset(w * 0.80f, h * 0.50f)
  val r = h * 0.36f

  // Global celestial orbit ring
  drawCircle(primaryColor, r, center, style = mainStroke)
  drawOval(
    color = subtleColor,
    topLeft = Offset(center.x - r, center.y - r * 0.45f),
    size = Size(r * 2, r * 0.9f),
    style = fineStroke
  )
  drawOval(
    color = subtleColor,
    topLeft = Offset(center.x - r * 0.45f, center.y - r),
    size = Size(r * 0.9f, r * 2),
    style = fineStroke
  )
  drawCircle(primaryColor, 3.5.dp.toPx(), center)
}

private fun lerp(start: Float, stop: Float, fraction: Float): Float =
  start + (stop - start) * fraction

private fun evalCubic(p0: Float, p1: Float, p2: Float, p3: Float, t: Float): Float {
  val u = 1f - t
  return u * u * u * p0 + 3f * u * u * t * p1 + 3f * u * t * t * p2 + t * t * t * p3
}
