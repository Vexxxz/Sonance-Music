package vex.sonance.innertube.models.body

import kotlinx.serialization.Serializable
import vex.sonance.innertube.models.Context

@Serializable
data class FeedbackBody(
  val context: Context,
  val feedbackTokens: List<String>,
  val isFeedbackTokenUnencrypted: Boolean = false,
  val shouldMerge: Boolean = false,
)
