package vex.sonance.app.lyrics

import kotlinx.coroutines.flow.MutableStateFlow

/** Word-level timing span in seconds within a lyric line. */
data class WordTimestamp(
  val text: String,
  val startTime: Double,
  val endTime: Double,
)

/** Parsed lyric line with timestamp in milliseconds and optional word timings or translations. */
data class LyricsEntry(
  val time: Long,
  val text: String,
  val words: List<WordTimestamp>? = null,
  val romanizedTextFlow: MutableStateFlow<String?> = MutableStateFlow(null),
  val translatedTextFlow: MutableStateFlow<String?> = MutableStateFlow(null),
  val agent: String? = null,
  val isBackground: Boolean = false,
) : Comparable<LyricsEntry> {
  override fun compareTo(other: LyricsEntry): Int = (time - other.time).toInt()

  companion object {
    val HEAD_LYRICS_ENTRY = LyricsEntry(0L, "")
  }
}
