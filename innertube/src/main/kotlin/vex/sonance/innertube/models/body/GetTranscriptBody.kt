package vex.sonance.innertube.models.body

import kotlinx.serialization.Serializable
import vex.sonance.innertube.models.Context

@Serializable
data class GetTranscriptBody(
  val context: Context,
  val params: String,
)
