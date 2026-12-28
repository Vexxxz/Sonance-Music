package vex.sonance.metadata.models

/** Normalized track title, primary/featured artists, and extracted version/junk tags. */
data class CleanedMetadata(
  val rawTitle: String,
  val rawArtist: String,
  val cleanTitle: String,
  val primaryArtist: String,
  val cleanArtist: String = primaryArtist,
  val featuredArtists: List<String> = emptyList(),
  val version: VersionInfo? = null,
  val junkTags: List<String> = emptyList(),
) {
  fun toDisplayTitle(): String =
    if (version != null && version.type != VersionType.ORIGINAL) {
      "$cleanTitle (${version.description})"
    } else {
      cleanTitle
    }

  fun toSearchQuery(): Pair<String, String> = cleanTitle to cleanArtist
}
