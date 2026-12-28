package vex.sonance.app.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import vex.sonance.app.utils.reportException
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.YTItem

/** Loads items and title for a generic YouTube browse endpoint. */
@HiltViewModel
class BrowseViewModel @Inject constructor(savedStateHandle: SavedStateHandle) : ViewModel() {
  private val browseId: String? = savedStateHandle.get<String>("browseId")

  val items = MutableStateFlow<List<YTItem>?>(emptyList())
  val title = MutableStateFlow<String?>("")

  init {
    browseId?.let { id ->
      viewModelScope.launch { loadBrowsePage(id) }
    }
  }

  private suspend fun loadBrowsePage(id: String) {
    YouTube.browse(id, null)
      .onSuccess { result ->
        title.value = result.title
        items.value = result.items.flatMap { it.items }
      }
      .onFailure { reportException(it) }
  }
}
