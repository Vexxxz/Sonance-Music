package vex.sonance.app.viewmodels

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import vex.sonance.app.constants.HideExplicitKey
import vex.sonance.app.constants.HideVideoSongsKey
import vex.sonance.app.models.ItemsPage
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get
import vex.sonance.app.utils.reportException
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.BrowseEndpoint
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.models.filterExplicit
import vex.sonance.innertube.models.filterVideoSongs

/** Paginates and filters expanded artist section items (songs, albums, singles, playlists). */
@HiltViewModel
class ArtistItemsViewModel
@Inject
constructor(
  @ApplicationContext val context: Context,
  savedStateHandle: SavedStateHandle,
) : ViewModel() {
  private val browseId = savedStateHandle.get<String>("browseId")!!
  private val params = savedStateHandle.get<String>("params")

  val title = MutableStateFlow("")
  val itemsPage = MutableStateFlow<ItemsPage?>(null)

  init {
    loadInitialItems()
  }

  private fun loadInitialItems() {
    viewModelScope.launch {
      YouTube.artistItems(BrowseEndpoint(browseId = browseId, params = params))
        .onSuccess { page ->
          title.value = page.title
          itemsPage.value = buildFilteredPage(page.items, page.continuation)
        }
        .onFailure(::reportException)
    }
  }

  fun loadMore() {
    viewModelScope.launch {
      val currentPage = itemsPage.value ?: return@launch
      val continuation = currentPage.continuation ?: return@launch

      YouTube.artistItemsContinuation(continuation)
        .onSuccess { nextPage ->
          itemsPage.value =
            buildFilteredPage(currentPage.items + nextPage.items, nextPage.continuation)
        }
        .onFailure(::reportException)
    }
  }

  private suspend fun buildFilteredPage(
    rawItems: List<YTItem>,
    continuation: String?,
  ): ItemsPage {
    val hideExplicit = context.dataStore.get(HideExplicitKey, false)
    val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
    val filtered =
      rawItems.distinctBy { it.id }.filterExplicit(hideExplicit).filterVideoSongs(hideVideoSongs)
    return ItemsPage(items = filtered, continuation = continuation)
  }
}
