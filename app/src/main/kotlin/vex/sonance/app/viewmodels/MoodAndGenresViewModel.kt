package vex.sonance.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import vex.sonance.app.utils.reportException
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.pages.MoodAndGenres

/** Fetches mood and genre browse categories from YouTube Music. */
@HiltViewModel
class MoodAndGenresViewModel @Inject constructor() : ViewModel() {
  val moodAndGenres = MutableStateFlow<List<MoodAndGenres>?>(null)

  init {
    viewModelScope.launch { fetchMoodAndGenres() }
  }

  private suspend fun fetchMoodAndGenres() {
    YouTube.moodAndGenres().onSuccess { moodAndGenres.value = it }.onFailure { reportException(it) }
  }
}
