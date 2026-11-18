package echo.music.iad1tya.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Atmospheric Thematic Line Art Motifs for Sonance Themes.
 * Pure vector Compose Canvas drawing: 0 KB asset footprint, zero bitmap memory allocation.
 * Designed to provide subtle, understated, anti-slop visual identity per theme.
 */
fun DrawScope.drawThemeArt(
    themeId: SonanceThemeId,
    strokeColor: Color,
    strokeWidth: Dp = 1.25.dp
) {
    val w = size.width
    val h = size.height
    val strokeStyle = Stroke(
        width = strokeWidth.toPx(),
        cap = StrokeCap.Round,
        join = StrokeJoin.Round
    )

    when (themeId) {
        SonanceThemeId.OBSIDIAN -> {
            // Crystalline / mineral geometric facet lines
            val path1 = Path().apply {
                moveTo(w * 0.15f, h * 0.10f)
                lineTo(w * 0.68f, h * 0.14f)
                lineTo(w * 0.95f, h * 0.52f)
                lineTo(w * 0.65f, h * 0.92f)
                lineTo(w * 0.22f, h * 0.78f)
                close()
            }
            val path2 = Path().apply {
                moveTo(w * 0.15f, h * 0.10f)
                lineTo(w * 0.54f, h * 0.48f)
                lineTo(w * 0.95f, h * 0.52f)
            }
            val path3 = Path().apply {
                moveTo(w * 0.54f, h * 0.48f)
                lineTo(w * 0.65f, h * 0.92f)
            }
            val path4 = Path().apply {
                moveTo(w * 0.54f, h * 0.48f)
                lineTo(w * 0.22f, h * 0.78f)
            }
            drawPath(path1, strokeColor, style = strokeStyle)
            drawPath(path2, strokeColor, style = strokeStyle)
            drawPath(path3, strokeColor, style = strokeStyle)
            drawPath(path4, strokeColor, style = strokeStyle)
        }

        SonanceThemeId.MIDNIGHT_ABYSS -> {
            // Flowing oceanic swell waves / marine depth contours
            for (i in 0..3) {
                val yOffset = h * (0.22f + i * 0.21f)
                val path = Path().apply {
                    moveTo(w * 0.02f, yOffset)
                    cubicTo(
                        w * 0.32f, yOffset - h * 0.15f,
                        w * 0.64f, yOffset + h * 0.15f,
                        w * 0.98f, yOffset - h * 0.05f
                    )
                }
                drawPath(path, strokeColor, style = strokeStyle)
            }
        }

        SonanceThemeId.COSMIC_AMETHYST -> {
            // Cosmic orbital rings / celestial planetary ellipses
            for (i in 1..3) {
                val radiusX = w * (0.20f + i * 0.22f)
                val radiusY = h * (0.13f + i * 0.15f)
                drawOval(
                    color = strokeColor,
                    topLeft = Offset(w * 0.62f - radiusX, h * 0.48f - radiusY),
                    size = Size(radiusX * 2, radiusY * 2),
                    style = strokeStyle
                )
            }
        }

        SonanceThemeId.ROAST_TIMBER -> {
            // Natural wood grain / organic growth rings
            for (i in 1..4) {
                val path = Path().apply {
                    val r = (i * 22).dp.toPx()
                    moveTo(w * 0.96f, h * 0.50f - r)
                    cubicTo(
                        w * 0.96f - r * 0.82f, h * 0.50f - r * 0.88f,
                        w * 0.96f - r * 1.32f, h * 0.50f - r * 0.28f,
                        w * 0.96f - r * 1.22f, h * 0.50f
                    )
                    cubicTo(
                        w * 0.96f - r * 1.12f, h * 0.50f + r * 0.38f,
                        w * 0.96f - r * 0.82f, h * 0.50f + r * 0.96f,
                        w * 0.96f, h * 0.50f + r
                    )
                }
                drawPath(path, strokeColor, style = strokeStyle)
            }
        }

        SonanceThemeId.ALPINE_GLADE -> {
            // Alpine mountain peak ridges / topographic contours
            val peak1 = Path().apply {
                moveTo(w * 0.12f, h * 0.86f)
                lineTo(w * 0.44f, h * 0.20f)
                lineTo(w * 0.72f, h * 0.64f)
                lineTo(w * 0.98f, h * 0.32f)
            }
            val peak2 = Path().apply {
                moveTo(w * 0.26f, h * 0.88f)
                lineTo(w * 0.44f, h * 0.20f)
                lineTo(w * 0.52f, h * 0.85f)
            }
            val ridge = Path().apply {
                moveTo(w * 0.02f, h * 0.92f)
                lineTo(w * 0.34f, h * 0.50f)
                lineTo(w * 0.65f, h * 0.88f)
                lineTo(w * 0.96f, h * 0.76f)
            }
            drawPath(peak1, strokeColor, style = strokeStyle)
            drawPath(peak2, strokeColor, style = strokeStyle)
            drawPath(ridge, strokeColor, style = strokeStyle)
        }

        SonanceThemeId.MATCHA_MIST -> {
            // Zen garden wave lines / gentle tea vapor curves
            for (i in 0..3) {
                val startY = h * (0.18f + i * 0.22f)
                val path = Path().apply {
                    moveTo(w * 0.08f, startY)
                    cubicTo(
                        w * 0.28f, startY + h * 0.19f,
                        w * 0.68f, startY - h * 0.19f,
                        w * 0.96f, startY + h * 0.04f
                    )
                }
                drawPath(path, strokeColor, style = strokeStyle)
            }
        }

        SonanceThemeId.TERRACOTTA_DAWN -> {
            // Desert dune crests & rising dawn sun arc
            drawArc(
                color = strokeColor,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(w * 0.42f, h * 0.12f),
                size = Size(w * 0.48f, h * 0.52f),
                style = strokeStyle
            )
            val dune1 = Path().apply {
                moveTo(w * 0.04f, h * 0.76f)
                cubicTo(w * 0.34f, h * 0.54f, w * 0.64f, h * 0.88f, w * 0.98f, h * 0.64f)
            }
            val dune2 = Path().apply {
                moveTo(w * 0.18f, h * 0.88f)
                cubicTo(w * 0.54f, h * 0.70f, w * 0.75f, h * 0.96f, w * 0.98f, h * 0.82f)
            }
            drawPath(dune1, strokeColor, style = strokeStyle)
            drawPath(dune2, strokeColor, style = strokeStyle)
        }

        SonanceThemeId.SAKURA_PETAL -> {
            // Delicate curved petals & wind drift lines
            val petal1 = Path().apply {
                moveTo(w * 0.58f, h * 0.24f)
                cubicTo(w * 0.38f, h * 0.08f, w * 0.28f, h * 0.44f, w * 0.54f, h * 0.60f)
                cubicTo(w * 0.80f, h * 0.76f, w * 0.84f, h * 0.38f, w * 0.58f, h * 0.24f)
            }
            val petal2 = Path().apply {
                moveTo(w * 0.74f, h * 0.54f)
                cubicTo(w * 0.60f, h * 0.44f, w * 0.54f, h * 0.72f, w * 0.70f, h * 0.85f)
                cubicTo(w * 0.88f, h * 0.96f, w * 0.94f, h * 0.68f, w * 0.74f, h * 0.54f)
            }
            val breeze = Path().apply {
                moveTo(w * 0.12f, h * 0.54f)
                cubicTo(w * 0.38f, h * 0.46f, w * 0.54f, h * 0.62f, w * 0.86f, h * 0.40f)
            }
            drawPath(petal1, strokeColor, style = strokeStyle)
            drawPath(petal2, strokeColor, style = strokeStyle)
            drawPath(breeze, strokeColor, style = strokeStyle)
        }
    }
}

/**
 * Global atmospheric background watermark for screens.
 * Placed in the top-right background corner, blending seamlessly with screen headers.
 */
@Composable
fun ThematicBackgroundWatermark(
    modifier: Modifier = Modifier,
    themeId: SonanceThemeId = LocalSonancePalette.current.themeId,
    strokeColor: Color = LocalSonancePalette.current.accent,
    alpha: Float = if (LocalSonancePalette.current.isDark) 0.20f else 0.15f,
    strokeWidth: Dp = 1.8.dp
) {
    Canvas(
        modifier = modifier.alpha(alpha)
    ) {
        drawThemeArt(
            themeId = themeId,
            strokeColor = strokeColor,
            strokeWidth = strokeWidth
        )
    }
}
