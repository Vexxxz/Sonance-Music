package vex.sonance.innertube.models.body

import kotlinx.serialization.Serializable
import vex.sonance.innertube.models.Context

@Serializable
data class SubscribeBody(
  val channelIds: List<String>,
  val context: Context,
)
