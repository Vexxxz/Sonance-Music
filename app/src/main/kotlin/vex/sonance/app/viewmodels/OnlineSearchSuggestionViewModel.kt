package vex.sonance.app.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import vex.sonance.app.constants.HideExplicitKey
import vex.sonance.app.constants.HideVideoSongsKey
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.SearchHistory
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.SearchSuggestions
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.models.filterExplicit
import vex.sonance.innertube.models.filterVideoSongs
import vex.sonance.innertube.utils.YouTubeUrlParser

/** Provides reactive search history, query suggestions, and direct YouTube URL resolution. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class OnlineSearchSuggestionViewModel
@Inject
constructor(
  @ApplicationContext val context: Context,
  private val database: MusicDatabase,
) : ViewModel() {
  val query = MutableStateFlow("")

  val viewState: StateFlow<SearchSuggestionViewState> =
    query
      .flatMapLatest { currentQuery -> suggestionFlowFor(currentQuery) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = SearchSuggestionViewState(),
      )

  private fun suggestionFlowFor(currentQuery: String): Flow<SearchSuggestionViewState> {
    if (currentQuery.isEmpty()) {
      return database.searchHistory().map { history ->
        SearchSuggestionViewState(history = history)
      }
    }

    return flow {
      val parsedUrl = YouTubeUrlParser.parse(currentQuery)
      val parsedItem = parsedUrl?.let { fetchParsedUrlItem(it) }
      val suggestionResult =
        if (parsedUrl == null) YouTube.searchSuggestions(currentQuery).getOrNull() else null
      val hideExplicit = context.dataStore.get(HideExplicitKey, false)
      val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)

      database
        .searchHistory(currentQuery)
        .map { history ->
          buildViewState(
            history = history.take(3),
            suggestionResult = suggestionResult,
            parsedItem = parsedItem,
            isFromLink = parsedUrl != null,
            hideExplicit = hideExplicit,
            hideVideoSongs = hideVideoSongs,
          )
        }
        .collect { emit(it) }
    }
  }

  private fun buildViewState(
    history: List<SearchHistory>,
    suggestionResult: SearchSuggestions?,
    parsedItem: YTItem?,
    isFromLink: Boolean,
    hideExplicit: Boolean,
    hideVideoSongs: Boolean,
  ): SearchSuggestionViewState {
    val historyQueries = history.mapTo(HashSet()) { it.query }
    val filteredSuggestions = suggestionResult?.queries?.filter { it !in historyQueries }.orEmpty()
    val recommendedItems =
      suggestionResult
        ?.recommendedItems
        ?.distinctBy { it.id }
        ?.filter { it.id != parsedItem?.id }
        ?.filterExplicit(hideExplicit)
        ?.filterVideoSongs(hideVideoSongs)
        .orEmpty()

    return SearchSuggestionViewState(
      history = history,
      suggestions = filteredSuggestions,
      items = listOfNotNull(parsedItem) + recommendedItems,
      isFromLink = isFromLink,
    )
  }

  private suspend fun fetchParsedUrlItem(parsedUrl: YouTubeUrlParser.ParsedUrl): YTItem? =
    runCatching {
      when (parsedUrl) {
        is YouTubeUrlParser.ParsedUrl.Video ->
          YouTube.queue(listOf(parsedUrl.id)).getOrNull()?.firstOrNull()
        is YouTubeUrlParser.ParsedUrl.Artist -> YouTube.artist(parsedUrl.id).getOrNull()?.artist
      }
    }
    .getOrNull()
}

data class SearchSuggestionViewState(
  val history: List<SearchHistory> = emptyList(),
  val suggestions: List<String> = emptyList(),
  val items: List<YTItem> = emptyList(),
  val isFromLink: Boolean = false,
)
