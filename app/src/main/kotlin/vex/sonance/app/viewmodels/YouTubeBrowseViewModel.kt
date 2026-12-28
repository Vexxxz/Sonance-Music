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
import vex.sonance.app.constants.HideYoutubeShortsKey
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get
import vex.sonance.app.utils.reportException
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.YTItem
import vex.sonance.innertube.pages.BrowseResult

/** Loads and filters a parameterized YouTube Music browse page. */
@HiltViewModel
class YouTubeBrowseViewModel
@Inject
constructor(
  @ApplicationContext val context: Context,
  savedStateHandle: SavedStateHandle,
) : ViewModel() {
  private val browseId = savedStateHandle.get<String>("browseId")!!
  private val params = savedStateHandle.get<String>("params")

  val result = MutableStateFlow<BrowseResult?>(null)
  val asmrPlaylists = MutableStateFlow<List<YTItem>>(emptyList())

  init {
    viewModelScope.launch { loadBrowseResult() }
  }

  private suspend fun loadBrowseResult() {
    val hideExplicit = context.dataStore.get(HideExplicitKey, false)
    val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
    val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)

    YouTube.browse(browseId, params)
      .onSuccess { browseResult ->
        val filtered =
          browseResult
            .filterExplicit(hideExplicit)
            .filterVideoSongs(hideVideoSongs)
            .filterYoutubeShorts(hideYoutubeShorts)
        result.value = filtered

        if (isSleepMoodTitle(filtered.title)) {
          loadAsmrSleepPlaylists()
        }
      }
      .onFailure { reportException(it) }
  }

  private suspend fun loadAsmrSleepPlaylists() {
    YouTube.search("ASMR sleep playlist", YouTube.SearchFilter.FILTER_COMMUNITY_PLAYLIST)
      .onSuccess { searchResult ->
        val playlists =
          searchResult.items
            .filterIsInstance<PlaylistItem>()
            .distinctBy { it.id }
            .take(12)
        if (playlists.isNotEmpty()) {
          asmrPlaylists.value = playlists
        }
      }
      .onFailure { reportException(it) }
  }

  private fun isSleepMoodTitle(title: String?): Boolean {
    val normalized = title.orEmpty()
    return normalized.contains("sleep", ignoreCase = true) ||
      normalized.contains("tidur", ignoreCase = true)
  }
}
