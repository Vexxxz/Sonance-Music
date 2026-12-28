/*
 * Vendored from Kyant0/backdrop v2.0.0 (io.github.kyant0:backdrop)
 * https://github.com/Kyant0/backdrop — Copyright 2025 Kyant0, Apache License 2.0
 */
package vex.sonance.app.ui.component.backdrop.highlight

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.fastCoerceAtMost
import kotlin.math.ceil
import vex.sonance.app.ui.component.backdrop.RuntimeShaderCacheImpl
import vex.sonance.app.ui.component.backdrop.internal.ShapeProvider
import vex.sonance.app.ui.component.backdrop.internal.blur
import vex.sonance.app.ui.component.backdrop.internal.clipOutline
import vex.sonance.app.ui.component.backdrop.internal.setRuntimeShader
import vex.sonance.app.ui.component.backdrop.isRuntimeShaderSupported

internal class HighlightElement(val shapeProvider: ShapeProvider, val highlight: () -> Highlight?) :
  ModifierNodeElement<HighlightNode>() {

  override fun create(): HighlightNode = HighlightNode(shapeProvider, highlight)

  override fun update(node: HighlightNode) {
    val changed = node.shapeProvider != shapeProvider || node.highlight != highlight
    node.shapeProvider = shapeProvider
    node.highlight = highlight
    if (changed) {
      node.markDirty()
      node.invalidateDraw()
    }
  }

  override fun InspectorInfo.inspectableProperties() {
    name = "highlight"
    properties["shapeProvider"] = shapeProvider
    properties["highlight"] = highlight
  }

  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is HighlightElement) return false
    return shapeProvider == other.shapeProvider && highlight == other.highlight
  }

  override fun hashCode(): Int = 31 * shapeProvider.hashCode() + highlight.hashCode()
}

internal class HighlightNode(var shapeProvider: ShapeProvider, var highlight: () -> Highlight?) :
  DrawModifierNode, Modifier.Node() {

  override val shouldAutoInvalidate: Boolean = false

  private var highlightLayer: GraphicsLayer? = null
  private val paint = Paint().apply { style = PaintingStyle.Stroke }
  private var clipPath: Path? = null
  private val runtimeShaderCache = RuntimeShaderCacheImpl()
  private var layerDirty = true
  private var recordedSize: Size = Size.Unspecified
  private var recordedLayoutDirection: LayoutDirection? = null
  private var recordedDensity: Float = Float.NaN
  private var recordedHighlight: Highlight? = null
  private var recordedShape: Shape? = null

  fun markDirty() {
    layerDirty = true
  }

  override fun ContentDrawScope.draw() {
    val currentHighlight = highlight()
    if (currentHighlight == null || currentHighlight.width.value <= 0f) {
      drawContent()
      return
    }

    drawContent()

    val layer = highlightLayer ?: return
    val currentShape = shapeProvider.innerShape
    if (
      layerDirty ||
        recordedSize != size ||
        recordedLayoutDirection != layoutDirection ||
        recordedDensity != density ||
        recordedHighlight != currentHighlight ||
        recordedShape != currentShape
    ) {
      val safeSize = IntSize(ceil(size.width).toInt() + 2, ceil(size.height).toInt() + 2)
      val outline = shapeProvider.shape.createOutline(size, layoutDirection, this)
      val resolvedClipPath =
        if (outline is Outline.Rounded) clipPath ?: Path().also { clipPath = it } else null

      configurePaint(currentHighlight)

      layer.alpha = currentHighlight.alpha
      layer.blendMode = currentHighlight.style.blendMode
      layer.record(safeSize) {
        translate(1f, 1f) {
          val canvas = drawContext.canvas
          canvas.save()
          canvas.clipOutline(outline, resolvedClipPath)
          canvas.drawOutline(outline, paint)
          canvas.restore()
        }
      }

      recordedSize = size
      recordedLayoutDirection = layoutDirection
      recordedDensity = density
      recordedHighlight = currentHighlight
      recordedShape = currentShape
      layerDirty = false
    }

    translate(-1f, -1f) { drawLayer(layer) }
  }

  override fun onAttach() {
    highlightLayer = requireGraphicsContext().createGraphicsLayer()
    layerDirty = true
  }

  override fun onDetach() {
    val graphicsContext = requireGraphicsContext()
    highlightLayer?.let { layer ->
      graphicsContext.releaseGraphicsLayer(layer)
      highlightLayer = null
    }
    clipPath = null
    runtimeShaderCache.clear()
    recordedSize = Size.Unspecified
    recordedHighlight = null
    recordedShape = null
    layerDirty = true
  }

  private fun DrawScope.configurePaint(highlight: Highlight) {
    paint.color = highlight.style.color
    paint.strokeWidth = ceil(highlight.width.toPx().fastCoerceAtMost(size.minDimension / 2f)) * 2f
    paint.blur(highlight.blurRadius.toPx())
    if (isRuntimeShaderSupported()) {
      val shader =
        with(highlight.style) {
          createShader(shape = shapeProvider.shape, runtimeShaderCache = runtimeShaderCache)
        }
      paint.setRuntimeShader(shader)
    }
  }
}
