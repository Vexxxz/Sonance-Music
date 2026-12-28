/*
 * Vendored from Kyant0/backdrop v2.0.0 (io.github.kyant0:backdrop)
 * https://github.com/Kyant0/backdrop — Copyright 2025 Kyant0, Apache License 2.0
 */
package vex.sonance.app.ui.component.backdrop.effects

import androidx.annotation.FloatRange
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.ui.util.fastCoerceAtLeast
import androidx.compose.ui.util.fastCoerceAtMost
import vex.sonance.app.ui.component.backdrop.BackdropEffectScope
import vex.sonance.app.ui.component.backdrop.BackdropEffectScopeImpl
import vex.sonance.app.ui.component.backdrop.internal.RoundedRectRefractionShaderString
import vex.sonance.app.ui.component.backdrop.internal.RoundedRectRefractionWithDispersionShaderString
import vex.sonance.app.ui.component.backdrop.internal.RuntimeShaderEffect
import vex.sonance.app.ui.component.backdrop.internal.extractCornerRadii
import vex.sonance.app.ui.component.backdrop.isRuntimeShaderSupported

fun BackdropEffectScope.lens(
  @FloatRange(from = 0.0) refractionHeight: Float,
  @FloatRange(from = 0.0) refractionAmount: Float,
  depthEffect: Boolean = false,
  chromaticAberration: Boolean = false,
) {
  if (!isRuntimeShaderSupported()) return
  if (refractionHeight <= 0f || refractionAmount <= 0f) return

  if (this is BackdropEffectScopeImpl) {
    hasPositionDependentEffect = true
  }

  if (padding > 0f) {
    padding = (padding - refractionHeight).fastCoerceAtLeast(0f)
  }

  val cornerRadii = cornerRadii ?: throwUnsupportedSDFException()
  val shader =
    if (!chromaticAberration) {
      obtainRuntimeShader("Refraction", RoundedRectRefractionShaderString)
    } else {
      obtainRuntimeShader(
        "RefractionWithDispersion",
        RoundedRectRefractionWithDispersionShaderString,
      )
    }

  shader.apply {
    setFloatUniform("size", size.width, size.height)
    setFloatUniform("offset", -padding, -padding)
    setFloatUniform("cornerRadii", cornerRadii)
    setFloatUniform("refractionHeight", refractionHeight)
    setFloatUniform("refractionAmount", -refractionAmount)
    setFloatUniform("depthEffect", if (depthEffect) 1f else 0f)
    if (chromaticAberration) {
      setFloatUniform("chromaticAberration", 1f)
    }
  }
  effect(RuntimeShaderEffect(shader, "content"))
}

private val BackdropEffectScope.cornerRadii: FloatArray?
  get() =
    when (val shape = shape) {
      is AbsoluteRoundedCornerShape -> {
        val currentSize = size
        val maxRadius = currentSize.minDimension / 2f
        floatArrayOf(
          shape.topStart.toPx(currentSize, this).fastCoerceAtMost(maxRadius),
          shape.topEnd.toPx(currentSize, this).fastCoerceAtMost(maxRadius),
          shape.bottomEnd.toPx(currentSize, this).fastCoerceAtMost(maxRadius),
          shape.bottomStart.toPx(currentSize, this).fastCoerceAtMost(maxRadius),
        )
      }
      is CornerBasedShape -> extractCornerRadii(shape, size, layoutDirection)
      else -> null
    }

private fun throwUnsupportedSDFException(): Nothing {
  throw UnsupportedOperationException(
    "Only RoundedRectangularShape or CornerBasedShape is supported in lens effects."
  )
}
