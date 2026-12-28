package vex.sonance.app.buddy

/**
 * Classifies whether a playing track or queue belongs to sleep, lullaby, ambient, or calming
 * relaxation music so the Desk Buddy can wind down with a drowsy animation before curling up.
 */
object SleepMusicClassifier {
  private val NEGATIVE_TEXT_REGEX =
    Regex(
      """\b(nightcore|nightmare|metal|heavy metal|deathcore|hardstyle|phonk|dubstep|workout|gym|party|rave)\b""",
      RegexOption.IGNORE_CASE,
    )

  private val SLEEP_TEXT_REGEX =
    Regex(
      """\b(sleep|sleeping|sleepy|lullaby|lullabies|bedtime|goodnight|good night|slumber|insomnia|ambient|meditation|meditative|relaxing|relaxation|white noise|brown noise|pink noise|rain sounds?|heavy rain|soft rain|asmr|tidur|pengantar tidur|ninabobo|nina bobo|relaksasi|suara hujan|nocturne|lofi sleep|lo-fi sleep|soundscape|calming|delta waves|theta waves)\b""",
      RegexOption.IGNORE_CASE,
    )

  private val SLEEP_GENRE_TAGS =
    setOf(
      "sleep",
      "sleeping",
      "lullaby",
      "lullabies",
      "ambient",
      "dark ambient",
      "meditation",
      "relax",
      "relaxing",
      "relaxation",
      "new age",
      "rain",
      "white noise",
      "brown noise",
      "pink noise",
      "asmr",
      "calming",
      "calm",
      "healing",
      "soundscape",
      "nature sounds",
      "binaural",
      "delta waves",
      "theta waves",
      "zen",
    )

  fun isSleepTrack(
    title: String = "",
    artist: String = "",
    album: String = "",
    queueTitle: String = "",
    genreTags: Collection<String> = emptyList(),
  ): Boolean {
    val combinedText = listOf(title, artist, album, queueTitle).filter { it.isNotBlank() }.joinToString(" ")
    if (combinedText.isNotBlank() && NEGATIVE_TEXT_REGEX.containsMatchIn(combinedText)) {
      return false
    }
    if (combinedText.isNotBlank() && SLEEP_TEXT_REGEX.containsMatchIn(combinedText)) {
      return true
    }
    return genreTags.any { tag ->
      val normalized = tag.trim().lowercase()
      normalized in SLEEP_GENRE_TAGS || SLEEP_TEXT_REGEX.containsMatchIn(normalized)
    }
  }
}
