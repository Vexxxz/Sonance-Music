package vex.sonance.app.viewmodels

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.net.URLDecoder
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import vex.sonance.app.constants.HideExplicitKey
import vex.sonance.app.constants.HideVideoSongsKey
import vex.sonance.app.constants.HideYoutubeShortsKey
import vex.sonance.app.extensions.ExtensionManager
import vex.sonance.app.models.ItemsPage
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get
import vex.sonance.app.utils.reportException
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.models.filterExplicit
import vex.sonance.innertube.models.filterVideoSongs
import vex.sonance.innertube.models.filterYoutubeShorts
import vex.sonance.innertube.pages.SearchSummaryPage

/** Coordinates online search summary, per-filter queries, and pagination state. */
@HiltViewModel
class OnlineSearchViewModel
@Inject
constructor(
  @ApplicationContext val context: Context,
  savedStateHandle: SavedStateHandle,
  val extensionManager: ExtensionManager,
) : ViewModel() {
  val query: String = decodeQuery(savedStateHandle.get<String>("query")!!)
  val filter = MutableStateFlow<YouTube.SearchFilter?>(null)
  var summaryPage by mutableStateOf<SearchSummaryPage?>(null)
  val viewStateMap = mutableStateMapOf<String, ItemsPage?>()

  init {
    viewModelScope.launch {
      filter.collect { currentFilter ->
        if (currentFilter == null) {
          loadSummaryIfNeeded()
        } else {
          loadFilteredIfNeeded(currentFilter)
        }
      }
    }
  }

  /** Fetches the next page of results for the currently selected search filter. */
  fun loadMore() {
    val filterKey = filter.value?.value ?: return
    viewModelScope.launch {
      val currentPage = viewStateMap[filterKey] ?: return@launch
      val continuation = currentPage.continuation ?: return@launch
      val nextPage = YouTube.searchContinuation(continuation).getOrNull() ?: return@launch
      val prefs = readContentFilterPrefs()
      val nextItems =
        nextPage.items.applyContentFilters(
          prefs = prefs,
          allowVideos = filterKey == YouTube.SearchFilter.FILTER_VIDEO.value,
        )
      viewStateMap[filterKey] =
        ItemsPage(
          items = (currentPage.items + nextItems).distinctBy { it.id },
          continuation = nextPage.continuation,
        )
    }
  }

  private suspend fun loadSummaryIfNeeded() {
    if (summaryPage != null) return
    val prefs = readContentFilterPrefs()
    YouTube.searchSummary(query)
      .onSuccess { result ->
        summaryPage =
          result
            .filterExplicit(prefs.hideExplicit)
            .filterVideoSongs(prefs.hideVideoSongs)
            .filterYoutubeShorts(prefs.hideYoutubeShorts)
      }
      .onFailure { reportException(it) }
  }

  private suspend fun loadFilteredIfNeeded(searchFilter: YouTube.SearchFilter) {
    if (viewStateMap[searchFilter.value] != null) return

    val addonItems: List<SongItem> =
      if (searchFilter.value == YouTube.SearchFilter.FILTER_SONG.value) {
        runCatching { extensionManager.search(query) }.getOrDefault(emptyList())
      } else {
        emptyList()
      }

    YouTube.search(query, searchFilter)
      .onSuccess { result ->
        val prefs = readContentFilterPrefs()
        val filteredItems =
          result.items
            .distinctBy { it.id }
            .applyContentFilters(
              prefs = prefs,
              allowVideos = searchFilter.value == YouTube.SearchFilter.FILTER_VIDEO.value,
            )

        val combinedItems =
          if (addonItems.isNotEmpty()) {
            (addonItems + filteredItems).distinctBy { it.id }
          } else {
            filteredItems
          }

        viewStateMap[searchFilter.value] = ItemsPage(combinedItems, result.continuation)
      }
      .onFailure { reportException(it) }
  }

  private suspend fun readContentFilterPrefs(): ContentFilterPrefs =
    ContentFilterPrefs(
      hideExplicit = context.dataStore.get(HideExplicitKey, false),
      hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false),
      hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false),
    )

  private fun List<YTItem>.applyContentFilters(
    prefs: ContentFilterPrefs,
    allowVideos: Boolean,
  ): List<YTItem> =
    filterExplicit(prefs.hideExplicit)
      .let { items -> if (allowVideos) items else items.filterVideoSongs(prefs.hideVideoSongs) }
      .filterYoutubeShorts(prefs.hideYoutubeShorts)

  private fun decodeQuery(rawQuery: String): String =
    try {
      URLDecoder.decode(rawQuery, "UTF-8")
    } catch (_: IllegalArgumentException) {
      rawQuery
    }

  private data class ContentFilterPrefs(
    val hideExplicit: Boolean,
    val hideVideoSongs: Boolean,
    val hideYoutubeShorts: Boolean,
  )
}
