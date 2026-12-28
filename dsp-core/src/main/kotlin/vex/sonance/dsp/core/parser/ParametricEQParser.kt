package vex.sonance.dsp.core.parser

import java.io.File
import vex.sonance.dsp.core.models.FilterType
import vex.sonance.dsp.core.models.ParametricEQ
import vex.sonance.dsp.core.models.ParametricEQBand

/** Parses, serializes, and validates EqualizerAPO-style parametric EQ text configurations. */
object ParametricEQParser {

  private val PREAMP_REGEX = Regex("""Preamp:\s*([-+]?\d+\.?\d*)\s*dB""", RegexOption.IGNORE_CASE)
  private val FC_REGEX = Regex("""Fc\s+([-+]?\d+\.?\d*)\s*Hz""", RegexOption.IGNORE_CASE)
  private val GAIN_REGEX = Regex("""Gain\s+([-+]?\d+\.?\d*)\s*dB""", RegexOption.IGNORE_CASE)
  private val Q_REGEX = Regex("""Q\s+([-+]?\d+\.?\d*)""", RegexOption.IGNORE_CASE)

  fun parseFile(file: File): ParametricEQ {
    require(file.exists()) { "File does not exist: ${file.absolutePath}" }
    return parseText(file.readText())
  }

  fun parseFile(filePath: String): ParametricEQ = parseFile(File(filePath))

  fun parseText(content: String): ParametricEQ {
    var preamp = 0.0
    val bands = mutableListOf<ParametricEQBand>()
    val metadata = mutableMapOf<String, String>()

    for (rawLine in content.lines()) {
      val line = rawLine.trim()
      if (line.isEmpty()) continue

      when {
        line.startsWith("Preamp:", ignoreCase = true) -> preamp = parsePreamp(line)
        line.startsWith("Filter", ignoreCase = true) -> parseFilterLine(line)?.let(bands::add)
        else -> {
          val parts = line.split(":", limit = 2)
          if (parts.size == 2) {
            metadata[parts[0].trim()] = parts[1].trim()
          }
        }
      }
    }

    return ParametricEQ(preamp = preamp, bands = bands, metadata = metadata)
  }

  private fun parsePreamp(line: String): Double =
    PREAMP_REGEX.find(line)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0

  private fun parseFilterLine(line: String): ParametricEQBand? {
    if (!line.contains("ON", ignoreCase = true)) return null
    return try {
      val filterType = parseFilterType(line) ?: return null
      val frequency = FC_REGEX.findValue(line) ?: return null
      val gain = GAIN_REGEX.findValue(line) ?: return null
      val q = Q_REGEX.findValue(line) ?: return null
      ParametricEQBand(filterType = filterType, frequency = frequency, gain = gain, q = q)
    } catch (_: Exception) {
      null
    }
  }

  private fun Regex.findValue(line: String): Double? =
    find(line)?.groupValues?.get(1)?.toDoubleOrNull()

  private fun parseFilterType(line: String): FilterType? =
    when {
      line.contains("LSC", ignoreCase = true) -> FilterType.LSC
      line.contains("HSC", ignoreCase = true) -> FilterType.HSC
      line.contains("PK", ignoreCase = true) -> FilterType.PK
      line.contains("LPQ", ignoreCase = true) -> FilterType.LPQ
      line.contains("HPQ", ignoreCase = true) -> FilterType.HPQ
      else -> null
    }

  fun toString(eq: ParametricEQ): String = buildString {
    appendLine("Preamp: ${eq.preamp} dB")
    eq.bands.forEachIndexed { index, band ->
      appendLine(
        "Filter ${index + 1}: ${band.filterType} Fc ${band.frequency} Hz " +
          "Gain ${band.gain} dB Q ${band.q}"
      )
    }
  }

  fun toFileFormat(eq: ParametricEQ): String = buildString {
    appendLine("Preamp: ${eq.preamp} dB")
    eq.bands.forEachIndexed { index, band ->
      appendLine(
        "Filter ${index + 1}: ON ${band.filterType} " +
          "Fc ${band.frequency.toInt()} Hz " +
          "Gain ${band.gain} dB " +
          "Q ${String.format("%.2f", band.q)}"
      )
    }
  }

  fun validate(eq: ParametricEQ): List<String> = buildList {
    if (eq.preamp < -50.0 || eq.preamp > 50.0) {
      add("Preamp value ${eq.preamp} dB is out of range (-50 to +50 dB)")
    }
    if (eq.bands.isEmpty()) {
      add("EQ profile must have at least one band")
    }
    if (eq.bands.size > ParametricEQ.MAX_BANDS) {
      add("EQ profile has ${eq.bands.size} bands, maximum is ${ParametricEQ.MAX_BANDS}")
    }
    eq.bands.forEachIndexed { index, band -> validateBand(index, band, this) }
  }

  private fun validateBand(index: Int, band: ParametricEQBand, errors: MutableList<String>) {
    val label = "Band ${index + 1}"
    if (band.frequency <= 0.0 || band.frequency > 100000.0) {
      errors.add("$label: Frequency ${band.frequency} Hz is out of range (1 to 100000 Hz)")
    }
    if (band.gain < -30.0 || band.gain > 30.0) {
      errors.add("$label: Gain ${band.gain} dB is out of range (-30 to +30 dB)")
    }
    if (band.q <= 0.0 || band.q > 20.0) {
      errors.add("$label: Q factor ${band.q} is out of range (0.01 to 20)")
    }
  }
}
