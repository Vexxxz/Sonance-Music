package vex.sonance.innertube.models.body

import kotlinx.serialization.Serializable
import vex.sonance.innertube.models.Context

@Serializable
data class CreatePlaylistBody(
  val context: Context,
  val title: String,
  val privacyStatus: String = PrivacyStatus.PRIVATE,
  val videoIds: List<String>? = null,
) {
  object PrivacyStatus {
    const val PRIVATE = "PRIVATE"
    const val PUBLIC = "PUBLIC"
    const val UNLISTED = "UNLISTED"
  }
}
