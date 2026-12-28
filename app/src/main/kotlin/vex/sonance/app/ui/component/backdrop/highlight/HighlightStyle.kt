/*
 * Vendored from Kyant0/backdrop v2.0.0 (io.github.kyant0:backdrop)
 * https://github.com/Kyant0/backdrop — Copyright 2025 Kyant0, Apache License 2.0
 */
package vex.sonance.app.ui.component.backdrop.highlight

import androidx.annotation.FloatRange
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.PI
import vex.sonance.app.ui.component.backdrop.RuntimeShader
import vex.sonance.app.ui.component.backdrop.RuntimeShaderCache
import vex.sonance.app.ui.component.backdrop.internal.AmbientHighlightShaderString
import vex.sonance.app.ui.component.backdrop.internal.DefaultHighlightShaderString
import vex.sonance.app.ui.component.backdrop.internal.extractCornerRadii
import vex.sonance.app.ui.component.backdrop.isRuntimeShaderSupported

@Immutable
interface HighlightStyle {

  val color: Color

  val blendMode: BlendMode

  fun DrawScope.createShader(shape: Shape, runtimeShaderCache: RuntimeShaderCache): RuntimeShader?

  @Immutable
  data class Plain(
    override val color: Color = Color.White.copy(alpha = 0.38f),
    override val blendMode: BlendMode = BlendMode.Plus,
  ) : HighlightStyle {
    override fun DrawScope.createShader(
      shape: Shape,
      runtimeShaderCache: RuntimeShaderCache,
    ): RuntimeShader? = null
  }

  @Immutable
  data class Default(
    override val color: Color = Color.White.copy(alpha = 0.5f),
    override val blendMode: BlendMode = BlendMode.Plus,
    val angle: Float = 45f,
    @param:FloatRange(from = 0.0) val falloff: Float = 1f,
  ) : HighlightStyle {
    override fun DrawScope.createShader(
      shape: Shape,
      runtimeShaderCache: RuntimeShaderCache,
    ): RuntimeShader? {
      if (!isRuntimeShaderSupported()) return null
      return runtimeShaderCache.obtainRuntimeShader("Default", DefaultHighlightShaderString).apply {
        setFloatUniform("size", size.width, size.height)
        setFloatUniform("cornerRadii", getCornerRadii(shape))
        setColorUniform("color", color.copy(alpha = 1f))
        setFloatUniform("angle", angle * (PI / 180f).toFloat())
        setFloatUniform("falloff", falloff)
      }
    }
  }

  @Immutable
  data class Ambient(@param:FloatRange(from = 0.0, to = 1.0) val intensity: Float = 0.38f) :
    HighlightStyle {
    override val color: Color = Color.White.copy(alpha = intensity)

    override val blendMode: BlendMode = DrawScope.DefaultBlendMode

    override fun DrawScope.createShader(
      shape: Shape,
      runtimeShaderCache: RuntimeShaderCache,
    ): RuntimeShader? {
      if (!isRuntimeShaderSupported()) return null
      return runtimeShaderCache.obtainRuntimeShader("Ambient", AmbientHighlightShaderString).apply {
        setFloatUniform("size", size.width, size.height)
        setFloatUniform("cornerRadii", getCornerRadii(shape))
        setFloatUniform("angle", 45f * (PI / 180f).toFloat())
        setFloatUniform("falloff", 1f)
      }
    }
  }

  companion object {
    @Stable val Default: Default = Default()
    @Stable val Ambient: Ambient = Ambient()
    @Stable val Plain: Plain = Plain()
  }
}

private fun DrawScope.getCornerRadii(shape: Shape): FloatArray {
  val cornerShape = shape as? CornerBasedShape ?: return FloatArray(4) { size.minDimension / 2f }
  return extractCornerRadii(cornerShape, size, layoutDirection)
}
