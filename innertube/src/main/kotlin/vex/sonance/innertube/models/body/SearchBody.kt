package vex.sonance.innertube.models.body

import kotlinx.serialization.Serializable
import vex.sonance.innertube.models.Context

@Serializable
data class SearchBody(
  val context: Context,
  val query: String?,
  val params: String?,
)
