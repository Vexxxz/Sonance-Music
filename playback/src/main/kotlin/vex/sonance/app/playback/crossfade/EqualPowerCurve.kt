package vex.sonance.app.playback.crossfade

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Computes constant acoustic power volume curves using equal-power sine/cosine. Outgoing: cos(t *
 * PI / 2) Incoming: sin(t * PI / 2)
 *
 * Guaranteed: cos^2 + sin^2 = 1.0 (constant acoustic power, eliminating center volume dip).
 */
object EqualPowerCurve {

  private const val HALF_PI = (PI / 2.0).toFloat()

  data class Gains(val outgoingGain: Float, val incomingGain: Float)

  fun calculateGains(progress: Float): Gains {
    val clamped = progress.takeIf { it.isFinite() }?.coerceIn(0.0f, 1.0f) ?: 0.0f
    val angle = clamped * HALF_PI
    return Gains(outgoingGain = cos(angle), incomingGain = sin(angle))
  }
}
