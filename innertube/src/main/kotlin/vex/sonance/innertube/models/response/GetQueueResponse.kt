package vex.sonance.innertube.models.response

import kotlinx.serialization.Serializable
import vex.sonance.innertube.models.PlaylistPanelRenderer

@Serializable
data class GetQueueResponse(val queueDatas: List<QueueData>) {
  @Serializable data class QueueData(val content: PlaylistPanelRenderer.Content)
}
