package vex.sonance.innertube.models.body

import kotlinx.serialization.Serializable
import vex.sonance.innertube.models.Context

@Serializable
data class GetQueueBody(
  val context: Context,
  val videoIds: List<String>?,
  val playlistId: String?,
)
