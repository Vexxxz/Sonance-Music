/*
 * Vendored from Kyant0/backdrop v2.0.0 (io.github.kyant0:backdrop)
 * https://github.com/Kyant0/backdrop — Copyright 2025 Kyant0, Apache License 2.0
 */
package vex.sonance.app.ui.component.backdrop.internal

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.fastCoerceAtMost

@Immutable
internal class ShapeProvider(val shapeBlock: () -> Shape) {

  private var _shape: Shape? = null
  private var _outline: Outline? = null
  private var _size: Size = Size.Unspecified
  private var _layoutDirection: LayoutDirection? = null
  private var _density: Float? = null

  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is ShapeProvider) return false
    return shapeBlock == other.shapeBlock
  }

  override fun hashCode(): Int = shapeBlock.hashCode()

  val innerShape
    get() = shapeBlock()

  val shape =
    object : Shape {
      override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
      ): Outline {
        val currentShape = shapeBlock()
        if (_shape != currentShape) {
          _shape = currentShape
          _outline = null
        }
        if (
          _outline == null ||
            _size != size ||
            _layoutDirection != layoutDirection ||
            _density != density.density
        ) {
          _size = size
          _layoutDirection = layoutDirection
          _density = density.density
          _outline = currentShape.createOutline(size, layoutDirection, density)
        }
        return _outline!!
      }
    }
}

internal fun Density.extractCornerRadii(
  shape: CornerBasedShape,
  size: Size,
  layoutDirection: LayoutDirection,
): FloatArray {
  val maxRadius = size.minDimension / 2f
  val isLtr = layoutDirection == LayoutDirection.Ltr
  val topLeft = if (isLtr) shape.topStart.toPx(size, this) else shape.topEnd.toPx(size, this)
  val topRight = if (isLtr) shape.topEnd.toPx(size, this) else shape.topStart.toPx(size, this)
  val bottomRight =
    if (isLtr) shape.bottomEnd.toPx(size, this) else shape.bottomStart.toPx(size, this)
  val bottomLeft =
    if (isLtr) shape.bottomStart.toPx(size, this) else shape.bottomEnd.toPx(size, this)
  return floatArrayOf(
    topLeft.fastCoerceAtMost(maxRadius),
    topRight.fastCoerceAtMost(maxRadius),
    bottomRight.fastCoerceAtMost(maxRadius),
    bottomLeft.fastCoerceAtMost(maxRadius),
  )
}
