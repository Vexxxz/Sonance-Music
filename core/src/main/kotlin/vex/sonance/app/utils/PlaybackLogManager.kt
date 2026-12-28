package vex.sonance.app.utils

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class PlaybackLogLevel {
  INFO,
  WARNING,
  ERROR,
  DEBUG,
  BOT,
}

data class PlaybackLogEntry(
  val timestamp: String,
  val level: PlaybackLogLevel,
  val message: String,
  val details: String? = null,
)

/** In-memory ring buffer of recent playback diagnostic events exposed for debug log viewers. */
object PlaybackLogManager {
  private const val MAX_LOG_ENTRIES = 500
  private val timestampFormatter = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")

  private val _logs = MutableStateFlow<List<PlaybackLogEntry>>(emptyList())
  val logs: StateFlow<List<PlaybackLogEntry>> = _logs.asStateFlow()

  fun log(level: PlaybackLogLevel, message: String, details: String? = null) {
    val entry =
      PlaybackLogEntry(
        timestamp = LocalDateTime.now().format(timestampFormatter),
        level = level,
        message = message,
        details = details,
      )
    _logs.update { current -> (current + entry).takeLast(MAX_LOG_ENTRIES) }
  }

  fun clearLogs() {
    _logs.value = emptyList()
  }
}
