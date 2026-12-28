/*
 * Vendored from Kyant0/backdrop v2.0.0 (io.github.kyant0:backdrop)
 * https://github.com/Kyant0/backdrop — Copyright 2025 Kyant0, Apache License 2.0
 *
 * Vendored so the library ships as source with this app (binary AARs compiled
 * against older Compose broke at runtime) and to add a backdrop resolution
 * scale for cheaper effect rendering. KMP expect/actual declarations were
 * merged into this single Android source set. Package renamed accordingly.
 */
package vex.sonance.app.ui.component.backdrop.shadow

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.ceil
import vex.sonance.app.ui.component.backdrop.internal.ShapeProvider
import vex.sonance.app.ui.component.backdrop.internal.blur

internal class ShadowElement(val shapeProvider: ShapeProvider, val shadow: () -> Shadow?) :
  ModifierNodeElement<ShadowNode>() {

  override fun create(): ShadowNode {
    return ShadowNode(shapeProvider, shadow)
  }

  override fun update(node: ShadowNode) {
    val changed = node.shapeProvider != shapeProvider || node.shadow != shadow
    node.shapeProvider = shapeProvider
    node.shadow = shadow
    if (changed) {
      node.markDirty()
      node.invalidateDraw()
    }
  }

  override fun InspectorInfo.inspectableProperties() {
    name = "shadow"
    properties["shapeProvider"] = shapeProvider
    properties["shadow"] = shadow
  }

  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is ShadowElement) return false

    if (shapeProvider != other.shapeProvider) return false
    if (shadow != other.shadow) return false

    return true
  }

  override fun hashCode(): Int {
    var result = shapeProvider.hashCode()
    result = 31 * result + shadow.hashCode()
    return result
  }
}

internal class ShadowNode(var shapeProvider: ShapeProvider, var shadow: () -> Shadow?) :
  DrawModifierNode, Modifier.Node() {

  override val shouldAutoInvalidate: Boolean = false

  private var shadowLayer: GraphicsLayer? = null

  private val paint = Paint()
  private var layerDirty = true
  private var recordedSize: Size = Size.Unspecified
  private var recordedLayoutDirection: LayoutDirection? = null
  private var recordedDensity: Float = Float.NaN
  private var recordedShadow: Shadow? = null
  private var recordedShape: Shape? = null

  fun markDirty() {
    layerDirty = true
  }

  override fun ContentDrawScope.draw() {
    val currentShadow = shadow() ?: return drawContent()

    val shadowLayer = shadowLayer
    if (shadowLayer != null) {
      val size = size
      val density: Density = this
      val layoutDirection = layoutDirection
      val radius = currentShadow.radius.toPx()
      val currentShape = shapeProvider.innerShape

      if (
        layerDirty ||
          recordedSize != size ||
          recordedLayoutDirection != layoutDirection ||
          recordedDensity != density.density ||
          recordedShadow != currentShadow ||
          recordedShape != currentShape
      ) {
        val offsetX = currentShadow.offset.x.toPx()
        val offsetY = currentShadow.offset.y.toPx()
        val shadowSize =
          IntSize(
            ceil(size.width + radius * 4f + offsetX).toInt(),
            ceil(size.height + radius * 4f + offsetY).toInt(),
          )
        val outline = shapeProvider.shape.createOutline(size, layoutDirection, density)

        configurePaint(currentShadow)

        shadowLayer.alpha = currentShadow.alpha
        shadowLayer.blendMode = currentShadow.blendMode
        shadowLayer.record(shadowSize) {
          translate(radius * 2f + offsetX, radius * 2f + offsetY) {
            val canvas = drawContext.canvas
            canvas.drawOutline(outline, paint)
            canvas.translate(-offsetX, -offsetY)
            canvas.drawOutline(outline, ShadowMaskPaint)
            canvas.translate(offsetX, offsetY)
          }
        }

        recordedSize = size
        recordedLayoutDirection = layoutDirection
        recordedDensity = density.density
        recordedShadow = currentShadow
        recordedShape = currentShape
        layerDirty = false
      }

      translate(-radius * 2f, -radius * 2f) { drawLayer(shadowLayer) }
    }

    drawContent()
  }

  override fun onAttach() {
    val graphicsContext = requireGraphicsContext()
    shadowLayer =
      graphicsContext.createGraphicsLayer().apply {
        compositingStrategy = CompositingStrategy.Offscreen
      }
    layerDirty = true
  }

  override fun onDetach() {
    val graphicsContext = requireGraphicsContext()
    shadowLayer?.let { layer ->
      graphicsContext.releaseGraphicsLayer(layer)
      shadowLayer = null
    }
    recordedSize = Size.Unspecified
    recordedShadow = null
    recordedShape = null
    layerDirty = true
  }

  private fun DrawScope.configurePaint(shadow: Shadow) {
    paint.color = shadow.color
    paint.blur(shadow.radius.toPx())
  }
}

private val ShadowMaskPaint = Paint().apply { blendMode = BlendMode.Clear }
