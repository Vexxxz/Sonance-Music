package vex.sonance.innertube.models

data class AccountInfo(
  val name: String,
  val email: String?,
  val channelHandle: String?,
  val thumbnailUrl: String?,
)

data class YouTubeAccountEntry(
  val name: String,
  val byline: String? = null,
  val channelHandle: String? = null,
  val thumbnailUrl: String? = null,
  val isSelected: Boolean = false,
  val signinUrl: String? = null,
  val pageId: String? = null,
  val dataSyncId: String? = null,
) {
  fun selectionDataSyncId(currentDataSyncId: String): String? =
    currentDataSyncId.takeIf { isSelected && it.isNotBlank() }
      ?: dataSyncId?.takeIf(String::isNotBlank)
      ?: pageId?.takeIf(String::isNotBlank)
}
