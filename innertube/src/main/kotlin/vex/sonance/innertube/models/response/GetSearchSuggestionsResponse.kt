package vex.sonance.innertube.models.response

import kotlinx.serialization.Serializable
import vex.sonance.innertube.models.SearchSuggestionsSectionRenderer

@Serializable
data class GetSearchSuggestionsResponse(val contents: List<Content>?) {
  @Serializable
  data class Content(val searchSuggestionsSectionRenderer: SearchSuggestionsSectionRenderer)
}
