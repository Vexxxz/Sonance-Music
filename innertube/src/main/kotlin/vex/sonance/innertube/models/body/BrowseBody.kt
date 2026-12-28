package vex.sonance.innertube.models.body

import kotlinx.serialization.Serializable
import vex.sonance.innertube.models.Context

@Serializable
data class BrowseBody(
  val context: Context,
  val browseId: String?,
  val params: String?,
  val continuation: String?,
)
