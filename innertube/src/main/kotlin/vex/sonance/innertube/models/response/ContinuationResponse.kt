package vex.sonance.innertube.models.response

import kotlinx.serialization.Serializable
import vex.sonance.innertube.models.MusicShelfRenderer

@Serializable
data class ContinuationResponse(val onResponseReceivedActions: List<ResponseAction>?) {

  @Serializable data class ResponseAction(val appendContinuationItemsAction: ContinuationItems?)

  @Serializable
  data class ContinuationItems(val continuationItems: List<MusicShelfRenderer.Content>?)
}
