package vex.sonance.dsp.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import vex.sonance.dsp.core.models.FilterType

/**
 * Direct Form I biquad IIR filter supporting peaking (PK) and low/high shelf (LSC/HSC) filters for
 * mono and stereo double-precision sample processing.
 */
class BiquadFilter(
  private val sampleRate: Int,
  private val frequency: Double,
  private val gain: Double,
  private val q: Double = 1.41,
  private val filterType: FilterType = FilterType.PK,
) {

  private var a0 = 0.0
  private var a1 = 0.0
  private var a2 = 0.0
  private var b0 = 0.0
  private var b1 = 0.0
  private var b2 = 0.0

  private var x1L = 0.0
  private var x2L = 0.0
  private var y1L = 0.0
  private var y2L = 0.0

  private var x1R = 0.0
  private var x2R = 0.0
  private var y1R = 0.0
  private var y2R = 0.0

  init {
    calculateCoefficients()
  }

  private fun safeSampleRate(): Int = if (sampleRate >= 22) sampleRate else 44100

  private fun safeFrequency(rate: Int): Double = frequency.coerceIn(10.0, (rate / 2.0) - 1.0)

  private fun calculateCoefficients() {
    when (filterType) {
      FilterType.LSC -> calculateShelfCoefficients(isHighShelf = false)
      FilterType.HSC -> calculateShelfCoefficients(isHighShelf = true)
      FilterType.PK,
      FilterType.LPQ,
      FilterType.HPQ -> calculatePeakingCoefficients()
    }
  }

  private fun calculatePeakingCoefficients() {
    val rate = safeSampleRate()
    val safeFreq = safeFrequency(rate)
    val safeQ = if (q.isFinite() && q > 0.0) q else 1.41

    val aVal = 10.0.pow(gain / 40.0)
    val omega = 2.0 * PI * safeFreq / rate
    val cosOmega = cos(omega)
    val alpha = sin(omega) / (2.0 * safeQ)

    b0 = 1.0 + alpha * aVal
    b1 = -2.0 * cosOmega
    b2 = 1.0 - alpha * aVal
    a0 = 1.0 + alpha / aVal
    a1 = -2.0 * cosOmega
    a2 = 1.0 - alpha / aVal

    normalizeCoefficients()
  }

  private fun calculateShelfCoefficients(isHighShelf: Boolean) {
    val rate = safeSampleRate()
    val safeFreq = safeFrequency(rate)

    val aVal = sqrt(10.0.pow(gain / 20.0))
    val omega = 2.0 * PI * safeFreq / rate
    val sinOmega = sin(omega)
    val cosOmega = cos(omega)
    val slope = 1.0
    val alpha = sinOmega / 2.0 * sqrt((aVal + 1.0 / aVal) * (1.0 / slope - 1.0) + 2.0)
    val twoSqrtAAlpha = 2.0 * sqrt(aVal) * alpha

    val aPlusOne = aVal + 1.0
    val aMinusOne = aVal - 1.0
    val sign = if (isHighShelf) 1.0 else -1.0

    b0 = aVal * (aPlusOne + sign * aMinusOne * cosOmega + twoSqrtAAlpha)
    b1 = -sign * 2.0 * aVal * (aMinusOne + sign * aPlusOne * cosOmega)
    b2 = aVal * (aPlusOne + sign * aMinusOne * cosOmega - twoSqrtAAlpha)
    a0 = aPlusOne - sign * aMinusOne * cosOmega + twoSqrtAAlpha
    a1 = sign * 2.0 * (aMinusOne - sign * aPlusOne * cosOmega)
    a2 = aPlusOne - sign * aMinusOne * cosOmega - twoSqrtAAlpha

    normalizeCoefficients()
  }

  private fun normalizeCoefficients() {
    if (a0 == 0.0) return
    b0 /= a0
    b1 /= a0
    b2 /= a0
    a1 /= a0
    a2 /= a0
    a0 = 1.0
  }

  fun processSample(input: Double): Double {
    val output = b0 * input + b1 * x1L + b2 * x2L - a1 * y1L - a2 * y2L
    x2L = x1L
    x1L = input
    y2L = y1L
    y1L = output
    return output
  }

  fun processStereo(inputLeft: Double, inputRight: Double): Pair<Double, Double> {
    val outputLeft = processSample(inputLeft)

    val outputRight = b0 * inputRight + b1 * x1R + b2 * x2R - a1 * y1R - a2 * y2R
    x2R = x1R
    x1R = inputRight
    y2R = y1R
    y1R = outputRight

    return outputLeft to outputRight
  }

  fun reset() {
    x1L = 0.0
    x2L = 0.0
    y1L = 0.0
    y2L = 0.0
    x1R = 0.0
    x2R = 0.0
    y1R = 0.0
    y2R = 0.0
  }
}
