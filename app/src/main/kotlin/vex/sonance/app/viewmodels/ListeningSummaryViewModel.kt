/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.EventWithSong

data class VibeSummary(
  val dominantVibe: String,
  val dominantVibePlayTime: Long,
  val previousVibePlayTime: Long,
  val percentageChange: Int,
)

data class DayUsageData(
  val dayName: String,
  val timestamp: Long,
  val totalMs: Long,
  val songsMs: Long,
  val artistsMs: Long,
  val albumsMs: Long,
)

private val WEEK_DAY_NAMES =
  listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

private val VIBE_RULES: List<Pair<List<String>, String>> =
  listOf(
    listOf("phonk", "drift") to "🔥 Phonk",
    listOf("lofi", "chill", "slowed", "reverb", "sleep") to "🌙 Chill",
    listOf("sad", "broken", "lonely", "tears") to "💔 Sad",
    listOf("love", "romantic", "heart") to "❤️ Romantic",
    listOf("bass", "remix", "hardstyle", "edm", "dance") to "⚡ Energetic",
    listOf("rock", "metal", "punk") to "🎸 Rock",
    listOf("pop", "hits") to "🎤 Pop",
    listOf("jazz", "blues") to "🎷 Jazz",
    listOf("rap", "hip", "trap") to "🔥 Hip-Hop",
    listOf("classical", "piano", "orchestra") to "🎻 Classical",
    listOf("acoustic", "guitar") to "🏕️ Acoustic",
    listOf("indie", "alt") to "✨ Indie",
  )

private const val DEFAULT_VIBE = "✨ Diverse"
private const val DAY_DURATION_MS = 24L * 60 * 60 * 1000

/** Computes weekly daily listening usage and dominant music vibe summaries. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ListeningSummaryViewModel @Inject constructor(val database: MusicDatabase) : ViewModel() {

  val weekOffset = MutableStateFlow(0)

  /** Today's total play time in ms */
  val todayPlayTimeMs: Flow<Long> = run {
    val todayStart = LocalDate.now().atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
    database.getPlayTimeForDay(todayStart, todayStart + DAY_DURATION_MS)
  }

  /** Per-day breakdown for the selected week (Mon–Sun), updates when weekOffset changes */
  val weekDailyData =
    weekOffset
      .flatMapLatest { offset ->
        val weekStart = weekStartMs(offset)
        val dayFlows =
          WEEK_DAY_NAMES.indices.map { dayIndex -> buildDayUsageFlow(dayIndex, weekStart) }
        combine(dayFlows) { it.toList() }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  /** Total play time for the selected week */
  val weekTotalMs =
    weekDailyData
      .map { days -> days.sumOf { it.totalMs } }
      .stateIn(viewModelScope, SharingStarted.Lazily, 0L)

  val vibeSummary =
    weekOffset
      .flatMapLatest { offset ->
        val currentWeekStart = weekStartMs(offset)
        val currentWeekEnd = currentWeekStart + 7 * DAY_DURATION_MS
        val prevWeekStart = weekStartMs(offset + 1)

        combine(
          database.eventsForPeriod(currentWeekStart, currentWeekEnd),
          database.eventsForPeriod(prevWeekStart, currentWeekStart),
        ) { currentEvents, prevEvents ->
          buildVibeSummary(currentEvents, prevEvents)
        }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, VibeSummary(DEFAULT_VIBE, 0L, 0L, 0))

  fun goToPreviousWeek() {
    weekOffset.value++
  }

  fun goToNextWeek() {
    if (weekOffset.value > 0) weekOffset.value--
  }

  fun isCurrentWeek(): Boolean = weekOffset.value == 0

  fun setWeekFromEpoch(epochMilli: Long) {
    val selectedDate = Instant.ofEpochMilli(epochMilli).atZone(ZoneOffset.UTC).toLocalDate()
    val currentMonday = LocalDate.now().with(DayOfWeek.MONDAY)
    val selectedMonday = selectedDate.with(DayOfWeek.MONDAY)
    val weeksDiff = ChronoUnit.WEEKS.between(selectedMonday, currentMonday).toInt()
    weekOffset.value = weeksDiff.coerceAtLeast(0)
  }

  private fun weekStartMs(offset: Int): Long =
    LocalDate.now()
      .minusWeeks(offset.toLong())
      .with(DayOfWeek.MONDAY)
      .atStartOfDay()
      .toInstant(ZoneOffset.UTC)
      .toEpochMilli()

  private fun buildDayUsageFlow(dayIndex: Int, weekStartMs: Long): Flow<DayUsageData> {
    val from = weekStartMs + dayIndex * DAY_DURATION_MS
    val to = from + DAY_DURATION_MS
    val dayName = WEEK_DAY_NAMES[dayIndex]
    return combine(
      database.getPlayTimeForDay(from, to),
      database.getSongsPlayTimeForDay(from, to),
      database.getArtistPlayTimeForDay(from, to),
      database.getAlbumPlayTimeForDay(from, to),
    ) { total, songs, artists, albums ->
      DayUsageData(dayName, from, total, songs, artists, albums)
    }
  }

  private fun buildVibeSummary(
    currentEvents: List<EventWithSong>,
    prevEvents: List<EventWithSong>,
  ): VibeSummary {
    val currentVibes = aggregateVibePlayTime(currentEvents)
    val prevVibes = aggregateVibePlayTime(prevEvents)

    val dominant =
      currentVibes.filterKeys { it != DEFAULT_VIBE }.maxByOrNull { it.value }
        ?: currentVibes.maxByOrNull { it.value }
        ?: return VibeSummary(DEFAULT_VIBE, 0L, 0L, 0)

    val prevPlayTime = prevVibes[dominant.key] ?: 0L
    val percentChange =
      if (prevPlayTime == 0L) 100
      else ((dominant.value - prevPlayTime).toDouble() / prevPlayTime * 100).toInt()
    return VibeSummary(dominant.key, dominant.value, prevPlayTime, percentChange)
  }

  private fun aggregateVibePlayTime(events: List<EventWithSong>): Map<String, Long> =
    events
      .groupBy { event ->
        categorizeVibe(
          songTitle = event.song.title,
          artistNames = event.song.artists.joinToString { it.name },
        )
      }
      .mapValues { (_, items) -> items.sumOf { it.event.playTime } }

  private fun categorizeVibe(songTitle: String, artistNames: String): String {
    val combined = "$songTitle $artistNames".lowercase()
    return VIBE_RULES.firstOrNull { (keywords, _) -> keywords.any { combined.contains(it) } }
      ?.second ?: DEFAULT_VIBE
  }
}
