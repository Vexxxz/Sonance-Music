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
import kotlin.math.cos
import kotlin.math.sin

/**
 * Atmospheric Thematic Line Art Motifs for Sonance Themes.
 * Pure vector Compose Canvas drawing: 0 KB asset footprint, zero bitmap memory allocation.
 * Strictly Anti-Slop: authentic botanical, geological, and celestial silhouettes.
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
        // -------------------------------------------------------------
        // 1. SAKURA PETAL: Authentic 5-Petal Cherry Blossom & Drifting Petals
        // -------------------------------------------------------------
        SonanceThemeId.SAKURA_PETAL -> {
            // Main blossom center
            val cx = w * 0.72f
            val cy = h * 0.40f
            val petalLen = minOf(w, h) * 0.28f

            // Twig branch leading from top-right into flower
            val branch = Path().apply {
                moveTo(w * 0.98f, h * 0.08f)
                cubicTo(w * 0.90f, h * 0.16f, w * 0.82f, h * 0.26f, cx, cy)
                // Small bud side-shoot
                moveTo(w * 0.88f, h * 0.18f)
                cubicTo(w * 0.94f, h * 0.24f, w * 0.95f, h * 0.30f, w * 0.92f, h * 0.34f)
            }
            drawPath(branch, strokeColor, style = strokeStyle)

            // 5 Authentic Cherry Blossom Petals with cleft (notched) tips
            for (i in 0 until 5) {
                val angle = (-90.0 + i * 72.0) * (Math.PI / 180.0)
                val petalPath = Path().apply {
                    val spread = 0.22
                    val leftAngle = angle - spread
                    val rightAngle = angle + spread

                    val tipL = Offset(
                        (cx + petalLen * cos(leftAngle)).toFloat(),
                        (cy + petalLen * sin(leftAngle)).toFloat()
                    )
                    val tipR = Offset(
                        (cx + petalLen * cos(rightAngle)).toFloat(),
                        (cy + petalLen * sin(rightAngle)).toFloat()
                    )
                    // The signature notched/cleft indent of real sakura petals
                    val notch = Offset(
                        (cx + petalLen * 0.84f * cos(angle)).toFloat(),
                        (cy + petalLen * 0.84f * sin(angle)).toFloat()
                    )

                    val ctrlL = Offset(
                        (cx + petalLen * 0.62f * cos(angle - 0.40)).toFloat(),
                        (cy + petalLen * 0.62f * sin(angle - 0.40)).toFloat()
                    )
                    val ctrlR = Offset(
                        (cx + petalLen * 0.62f * cos(angle + 0.40)).toFloat(),
                        (cy + petalLen * 0.62f * sin(angle + 0.40)).toFloat()
                    )

                    moveTo(cx, cy)
                    cubicTo(ctrlL.x, ctrlL.y, tipL.x, tipL.y, tipL.x, tipL.y)
                    lineTo(notch.x, notch.y)
                    lineTo(tipR.x, tipR.y)
                    cubicTo(ctrlR.x, ctrlR.y, cx, cy, cx, cy)
                    close()
                }
                drawPath(petalPath, strokeColor, style = strokeStyle)
            }

            // Central pistil and 8 delicate radiating stamens
            drawCircle(
                color = strokeColor,
                radius = 3.dp.toPx(),
                center = Offset(cx, cy),
                style = strokeStyle
            )
            for (j in 0 until 8) {
                val sAngle = j * (Math.PI * 2 / 8.0)
                val sx = cx + (petalLen * 0.32f * cos(sAngle)).toFloat()
                val sy = cy + (petalLen * 0.32f * sin(sAngle)).toFloat()
                drawLine(
                    color = strokeColor,
                    start = Offset(cx, cy),
                    end = Offset(sx, sy),
                    strokeWidth = strokeStyle.width * 0.75f,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = strokeColor,
                    radius = 1.2.dp.toPx(),
                    center = Offset(sx, sy)
                )
            }

            // 3 Drifting / Falling Petals fluttering across the bottom-left
            val fallingPetals = listOf(
                Triple(w * 0.44f, h * 0.64f, 25.0),
                Triple(w * 0.28f, h * 0.78f, -18.0),
                Triple(w * 0.58f, h * 0.84f, 48.0)
            )
            for ((px, py, rotDeg) in fallingPetals) {
                val pRot = rotDeg * (Math.PI / 180.0)
                val pSize = minOf(w, h) * 0.14f
                val pPath = Path().apply {
                    val tipLX = px + (pSize * cos(pRot - 0.28)).toFloat()
                    val tipLY = py + (pSize * sin(pRot - 0.28)).toFloat()
                    val tipRX = px + (pSize * cos(pRot + 0.28)).toFloat()
                    val tipRY = py + (pSize * sin(pRot + 0.28)).toFloat()
                    val notchX = px + (pSize * 0.85f * cos(pRot)).toFloat()
                    val notchY = py + (pSize * 0.85f * sin(pRot)).toFloat()
                    val ctrlLX = px + (pSize * 0.6f * cos(pRot - 0.55)).toFloat()
                    val ctrlLY = py + (pSize * 0.6f * sin(pRot - 0.55)).toFloat()
                    val ctrlRX = px + (pSize * 0.6f * cos(pRot + 0.55)).toFloat()
                    val ctrlRY = py + (pSize * 0.6f * sin(pRot + 0.55)).toFloat()

                    moveTo(px, py)
                    cubicTo(ctrlLX, ctrlLY, tipLX, tipLY, tipLX, tipLY)
                    lineTo(notchX, notchY)
                    lineTo(tipRX, tipRY)
                    cubicTo(ctrlRX, ctrlRY, px, py, px, py)
                    close()
                }
                drawPath(pPath, strokeColor, style = strokeStyle)
            }

            // Gentle wind drift trajectory
            val windPath = Path().apply {
                moveTo(w * 0.18f, h * 0.52f)
                cubicTo(w * 0.36f, h * 0.45f, w * 0.50f, h * 0.68f, w * 0.80f, h * 0.52f)
            }
            drawPath(windPath, strokeColor.copy(alpha = 0.5f), style = strokeStyle)
        }

        // -------------------------------------------------------------
        // 2. OBSIDIAN: Sharp Crystalline Gem Prism & Refractive Facets
        // -------------------------------------------------------------
        SonanceThemeId.OBSIDIAN -> {
            val apex = Offset(w * 0.64f, h * 0.46f)
            val v1 = Offset(w * 0.44f, h * 0.18f)
            val v2 = Offset(w * 0.78f, h * 0.14f)
            val v3 = Offset(w * 0.94f, h * 0.48f)
            val v4 = Offset(w * 0.72f, h * 0.84f)
            val v5 = Offset(w * 0.36f, h * 0.74f)
            val v6 = Offset(w * 0.26f, h * 0.42f)

            // Outer perimeter polygon
            val outerPrism = Path().apply {
                moveTo(v1.x, v1.y)
                lineTo(v2.x, v2.y)
                lineTo(v3.x, v3.y)
                lineTo(v4.x, v4.y)
                lineTo(v5.x, v5.y)
                lineTo(v6.x, v6.y)
                close()
            }
            drawPath(outerPrism, strokeColor, style = strokeStyle)

            // Internal refraction lines to central apex
            val facets = listOf(v1, v2, v3, v4, v5, v6)
            for (vertex in facets) {
                drawLine(strokeColor, apex, vertex, strokeStyle.width, strokeStyle.cap)
            }

            // Cross-facet isometric triangulation
            drawLine(strokeColor, v1, v3, strokeStyle.width * 0.6f, strokeStyle.cap)
            drawLine(strokeColor, v6, v4, strokeStyle.width * 0.6f, strokeStyle.cap)
            drawLine(strokeColor, v2, v5, strokeStyle.width * 0.6f, strokeStyle.cap)

            // Companion crystal shard satellites
            val shard1 = Path().apply {
                moveTo(w * 0.20f, h * 0.24f)
                lineTo(w * 0.28f, h * 0.18f)
                lineTo(w * 0.26f, h * 0.36f)
                close()
            }
            val shard2 = Path().apply {
                moveTo(w * 0.84f, h * 0.74f)
                lineTo(w * 0.92f, h * 0.68f)
                lineTo(w * 0.88f, h * 0.86f)
                close()
            }
            drawPath(shard1, strokeColor, style = strokeStyle)
            drawPath(shard2, strokeColor, style = strokeStyle)
        }

        // -------------------------------------------------------------
        // 3. COSMIC AMETHYST: Celestial Ringed Planet & 4-Point Starlight
        // -------------------------------------------------------------
        SonanceThemeId.COSMIC_AMETHYST -> {
            val px = w * 0.66f
            val py = h * 0.42f
            val pr = minOf(w, h) * 0.20f

            // Planet body sphere
            drawCircle(
                color = strokeColor,
                radius = pr,
                center = Offset(px, py),
                style = strokeStyle
            )

            // Outer and inner Saturnian tilted rings
            val ringRadiusX = pr * 2.15f
            val ringRadiusY = pr * 0.60f
            drawOval(
                color = strokeColor,
                topLeft = Offset(px - ringRadiusX, py - ringRadiusY),
                size = Size(ringRadiusX * 2, ringRadiusY * 2),
                style = strokeStyle
            )
            drawOval(
                color = strokeColor.copy(alpha = 0.6f),
                topLeft = Offset(px - ringRadiusX * 0.85f, py - ringRadiusY * 0.85f),
                size = Size(ringRadiusX * 1.7f, ringRadiusY * 1.7f),
                style = strokeStyle
            )

            // Sweeping orbital transit trajectory
            val orbitPath = Path().apply {
                moveTo(w * 0.10f, h * 0.86f)
                cubicTo(w * 0.28f, h * 0.56f, w * 0.52f, h * 0.18f, w * 0.96f, h * 0.16f)
            }
            drawPath(orbitPath, strokeColor.copy(alpha = 0.5f), style = strokeStyle)

            // 4-Point Twinkle Stars
            val stars = listOf(
                Pair(w * 0.32f, h * 0.28f) to 12.dp.toPx(),
                Pair(w * 0.48f, h * 0.74f) to 9.dp.toPx(),
                Pair(w * 0.88f, h * 0.78f) to 10.dp.toPx()
            )
            for ((pos, r) in stars) {
                val (sx, sy) = pos
                val starPath = Path().apply {
                    moveTo(sx, sy - r)
                    quadraticTo(sx, sy, sx + r, sy)
                    quadraticTo(sx, sy, sx, sy + r)
                    quadraticTo(sx, sy, sx - r, sy)
                    quadraticTo(sx, sy, sx, sy - r)
                    close()
                }
                drawPath(starPath, strokeColor, style = strokeStyle)
            }
        }

        // -------------------------------------------------------------
        // 4. MIDNIGHT ABYSS: Flowing Ocean Swells & Bioluminescent Jellyfish
        // -------------------------------------------------------------
        SonanceThemeId.MIDNIGHT_ABYSS -> {
            // Layered oceanic swell waves
            for (i in 0..2) {
                val yBase = h * (0.35f + i * 0.22f)
                val wave = Path().apply {
                    moveTo(w * 0.04f, yBase)
                    cubicTo(
                        w * 0.32f, yBase - h * 0.12f,
                        w * 0.62f, yBase + h * 0.14f,
                        w * 0.96f, yBase - h * 0.04f
                    )
                }
                drawPath(wave, strokeColor.copy(alpha = 0.5f + i * 0.2f), style = strokeStyle)
            }

            // Bioluminescent Jellyfish Umbrella Bell
            val jx = w * 0.68f
            val jy = h * 0.30f
            val jw = minOf(w, h) * 0.22f
            val jh = minOf(w, h) * 0.16f

            val bell = Path().apply {
                moveTo(jx - jw, jy)
                cubicTo(jx - jw * 0.9f, jy - jh * 1.3f, jx + jw * 0.9f, jy - jh * 1.3f, jx + jw, jy)
                // Scalloped under-rim
                cubicTo(jx + jw * 0.4f, jy + jh * 0.2f, jx - jw * 0.4f, jy + jh * 0.2f, jx - jw, jy)
                close()
            }
            drawPath(bell, strokeColor, style = strokeStyle)

            // Trailing flowing tentacles
            val tentacleOffsets = listOf(-0.6f, -0.2f, 0.2f, 0.6f)
            for (to in tentacleOffsets) {
                val startX = jx + jw * to
                val tentacle = Path().apply {
                    moveTo(startX, jy)
                    cubicTo(
                        startX - w * 0.06f, jy + h * 0.18f,
                        startX + w * 0.06f, jy + h * 0.35f,
                        startX - w * 0.04f, jy + h * 0.52f
                    )
                }
                drawPath(tentacle, strokeColor, style = strokeStyle)
            }

            // Rising micro-bubbles
            val bubbles = listOf(
                Offset(w * 0.38f, h * 0.48f) to 2.5.dp.toPx(),
                Offset(w * 0.46f, h * 0.34f) to 4.dp.toPx(),
                Offset(w * 0.88f, h * 0.20f) to 3.dp.toPx(),
                Offset(w * 0.30f, h * 0.68f) to 2.dp.toPx()
            )
            for ((center, r) in bubbles) {
                drawCircle(strokeColor, r, center, style = strokeStyle)
            }
        }

        // -------------------------------------------------------------
        // 5. ALPINE GLADE: Layered Snow Peaks & Geometric Pine Forest
        // -------------------------------------------------------------
        SonanceThemeId.ALPINE_GLADE -> {
            // Main summit & background secondary summit
            val peakMain = Path().apply {
                moveTo(w * 0.18f, h * 0.86f)
                lineTo(w * 0.52f, h * 0.22f) // Main sharp peak
                lineTo(w * 0.88f, h * 0.82f)
            }
            val peakBack = Path().apply {
                moveTo(w * 0.52f, h * 0.55f)
                lineTo(w * 0.74f, h * 0.32f) // Second peak
                lineTo(w * 0.96f, h * 0.78f)
            }
            // Snowline ridge cutting down the face
            val snowRidge = Path().apply {
                moveTo(w * 0.52f, h * 0.22f)
                lineTo(w * 0.44f, h * 0.48f)
                lineTo(w * 0.56f, h * 0.64f)
                lineTo(w * 0.48f, h * 0.86f)
            }
            drawPath(peakMain, strokeColor, style = strokeStyle)
            drawPath(peakBack, strokeColor.copy(alpha = 0.6f), style = strokeStyle)
            drawPath(snowRidge, strokeColor, style = strokeStyle)

            // Foothills Pine Trees (Tiered geometric triangles)
            val treePositions = listOf(
                Offset(w * 0.26f, h * 0.84f) to 22.dp.toPx(),
                Offset(w * 0.38f, h * 0.78f) to 28.dp.toPx(),
                Offset(w * 0.66f, h * 0.82f) to 26.dp.toPx(),
                Offset(w * 0.82f, h * 0.76f) to 20.dp.toPx()
            )
            for ((base, treeH) in treePositions) {
                val treeW = treeH * 0.55f
                val treePath = Path().apply {
                    // 3 tiered triangles
                    val topY = base.y - treeH
                    val midY1 = base.y - treeH * 0.65f
                    val midY2 = base.y - treeH * 0.35f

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
                drawPath(treePath, strokeColor, style = strokeStyle)
            }
        }

        // -------------------------------------------------------------
        // 6. MATCHA MIST: Botanical Tea Branch & Serene Zen Steam
        // -------------------------------------------------------------
        SonanceThemeId.MATCHA_MIST -> {
            // Elegant curving tea stem
            val stem = Path().apply {
                moveTo(w * 0.96f, h * 0.84f)
                cubicTo(w * 0.85f, h * 0.58f, w * 0.74f, h * 0.44f, w * 0.54f, h * 0.34f)
            }
            drawPath(stem, strokeColor, style = strokeStyle)

            // 4 Botanical Tea Leaves with central vein lines
            val leaves = listOf(
                Triple(Offset(w * 0.74f, h * 0.44f), Offset(w * 0.86f, h * 0.30f), 10.dp.toPx()),
                Triple(Offset(w * 0.68f, h * 0.52f), Offset(w * 0.56f, h * 0.56f), 9.dp.toPx()),
                Triple(Offset(w * 0.82f, h * 0.62f), Offset(w * 0.94f, h * 0.55f), 11.dp.toPx()),
                Triple(Offset(w * 0.54f, h * 0.34f), Offset(w * 0.42f, h * 0.24f), 8.dp.toPx())
            )
            for ((base, tip, leafW) in leaves) {
                val midX = (base.x + tip.x) / 2f
                val midY = (base.y + tip.y) / 2f
                val leafPath = Path().apply {
                    moveTo(base.x, base.y)
                    cubicTo(midX - leafW, midY - leafW, tip.x, tip.y, tip.x, tip.y)
                    cubicTo(midX + leafW, midY + leafW, base.x, base.y, base.x, base.y)
                    close()
                }
                drawPath(leafPath, strokeColor, style = strokeStyle)
                // Center vein
                drawLine(strokeColor, base, tip, strokeStyle.width * 0.7f, strokeStyle.cap)
            }

            // Rising Zen Steam Ribbon Curves
            for (i in 0..1) {
                val startX = w * (0.18f + i * 0.16f)
                val steam = Path().apply {
                    moveTo(startX, h * 0.88f)
                    cubicTo(
                        startX - w * 0.08f, h * 0.66f,
                        startX + w * 0.12f, h * 0.42f,
                        startX, h * 0.18f
                    )
                }
                drawPath(steam, strokeColor.copy(alpha = 0.55f), style = strokeStyle)
            }
        }

        // -------------------------------------------------------------
        // 7. ROAST TIMBER: Concentric Tree Rings & Acoustic Vinyl Grooves
        // -------------------------------------------------------------
        SonanceThemeId.ROAST_TIMBER -> {
            val cx = w * 0.88f
            val cy = h * 0.50f

            // Concentric organic rings emanating from acoustic node
            for (i in 1..5) {
                val r = (i * 18).dp.toPx()
                val ring = Path().apply {
                    // Tree ring with natural wood grain wave imperfections
                    moveTo(cx, cy - r)
                    cubicTo(
                        cx - r * 0.78f, cy - r * 0.92f + (i * 3),
                        cx - r * 1.34f, cy - r * 0.32f - (i * 2),
                        cx - r * 1.25f, cy
                    )
                    cubicTo(
                        cx - r * 1.18f, cy + r * 0.36f + (i * 2),
                        cx - r * 0.80f, cy + r * 0.94f - (i * 3),
                        cx, cy + r
                    )
                }
                drawPath(ring, strokeColor.copy(alpha = 0.4f + i * 0.12f), style = strokeStyle)
            }

            // Acoustic soundboard tone rays
            for (k in -2..2) {
                val rayAngle = (180.0 + k * 18.0) * (Math.PI / 180.0)
                val r1 = 30.dp.toPx()
                val r2 = 95.dp.toPx()
                val start = Offset((cx + r1 * cos(rayAngle)).toFloat(), (cy + r1 * sin(rayAngle)).toFloat())
                val end = Offset((cx + r2 * cos(rayAngle)).toFloat(), (cy + r2 * sin(rayAngle)).toFloat())
                drawLine(strokeColor.copy(alpha = 0.45f), start, end, strokeStyle.width * 0.75f, strokeStyle.cap)
            }
        }

        // -------------------------------------------------------------
        // 8. TERRACOTTA DAWN: Mediterranean Archway & Desert Sunburst
        // -------------------------------------------------------------
        SonanceThemeId.TERRACOTTA_DAWN -> {
            val archX = w * 0.65f
            val archY = h * 0.22f
            val archW = minOf(w, h) * 0.22f
            val archH = h * 0.65f

            // Slender Moorish / Mediterranean archway frame
            val arch = Path().apply {
                moveTo(archX - archW, archY + archH)
                lineTo(archX - archW, archY)
                // Horseshoe / semi-circular arch top
                cubicTo(
                    archX - archW, archY - archW * 0.95f,
                    archX + archW, archY - archW * 0.95f,
                    archX + archW, archY
                )
                lineTo(archX + archW, archY + archH)
            }
            drawPath(arch, strokeColor, style = strokeStyle)

            // Radiant rising sun behind the arch
            val sunCenter = Offset(archX, archY + archH * 0.45f)
            val sunRadius = archW * 0.70f
            drawArc(
                color = strokeColor,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(sunCenter.x - sunRadius, sunCenter.y - sunRadius),
                size = Size(sunRadius * 2, sunRadius * 2),
                style = strokeStyle
            )
            // Radiating sun ray arcs
            for (step in 1..3) {
                val rayR = sunRadius + step * 8.dp.toPx()
                drawArc(
                    color = strokeColor.copy(alpha = 0.5f - step * 0.1f),
                    startAngle = 195f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(sunCenter.x - rayR, sunCenter.y - rayR),
                    size = Size(rayR * 2, rayR * 2),
                    style = strokeStyle
                )
            }

            // Sweeping desert sand dune contours
            val dune1 = Path().apply {
                moveTo(w * 0.04f, h * 0.78f)
                cubicTo(w * 0.32f, h * 0.58f, w * 0.62f, h * 0.88f, w * 0.96f, h * 0.68f)
            }
            val dune2 = Path().apply {
                moveTo(w * 0.15f, h * 0.88f)
                cubicTo(w * 0.48f, h * 0.74f, w * 0.72f, h * 0.96f, w * 0.98f, h * 0.82f)
            }
            drawPath(dune1, strokeColor, style = strokeStyle)
            drawPath(dune2, strokeColor, style = strokeStyle)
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
