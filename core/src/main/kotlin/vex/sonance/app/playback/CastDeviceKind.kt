package vex.sonance.app.playback

/** Coarse classification of Cast target hardware derived from its advertised name/description. */
enum class CastDeviceKind {
  TV,
  SPEAKER,
  CHROMECAST,
  UNKNOWN;

  companion object {
    fun fromName(name: String, description: String?): CastDeviceKind {
      val lowerName = name.lowercase()
      val lowerDesc = description?.lowercase().orEmpty()
      return when {
        "tv" in lowerName || "tv" in lowerDesc -> TV
        listOf("speaker", "home", "nest").any { it in lowerName } || "speaker" in lowerDesc ->
          SPEAKER
        "chromecast" in lowerName || "chromecast" in lowerDesc -> CHROMECAST
        else -> UNKNOWN
      }
    }
  }
}
