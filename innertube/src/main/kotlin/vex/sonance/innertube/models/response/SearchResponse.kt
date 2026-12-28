package vex.sonance.innertube.models.response

import kotlinx.serialization.Serializable
import vex.sonance.innertube.models.Continuation
import vex.sonance.innertube.models.MusicResponsiveListItemRenderer
import vex.sonance.innertube.models.Tabs

@Serializable
data class SearchResponse(
  val contents: Contents?,
  val continuationContents: ContinuationContents?,
) {
  @Serializable data class Contents(val tabbedSearchResultsRenderer: Tabs?)

  @Serializable
  data class ContinuationContents(val musicShelfContinuation: MusicShelfContinuation) {
    @Serializable
    data class MusicShelfContinuation(
      val contents: List<Content>,
      val continuations: List<Continuation>?,
    ) {
      @Serializable
      data class Content(val musicResponsiveListItemRenderer: MusicResponsiveListItemRenderer)
    }
  }
}
