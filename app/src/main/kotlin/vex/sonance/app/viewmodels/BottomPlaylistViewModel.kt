package vex.sonance.app.viewmodels

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import vex.sonance.app.constants.HideVideoSongsKey
import vex.sonance.app.constants.MyTopFilter
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.utils.dataStore

/** ViewModel providing least-played songs filtered by period and video preference. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class BottomPlaylistViewModel
@Inject
constructor(
  @ApplicationContext context: Context,
  database: MusicDatabase,
  savedStateHandle: SavedStateHandle,
) : ViewModel() {
  val bottom = savedStateHandle.get<String>("bottom")!!
  val bottomPeriod = MutableStateFlow(MyTopFilter.ALL_TIME)

  private val hideVideoFlow =
    context.dataStore.data
      .map { prefs ->
        try {
          prefs[HideVideoSongsKey]
        } catch (_: Exception) {
          null
        } ?: false
      }
      .distinctUntilChanged()

  val bottomSongs =
    combine(bottomPeriod, hideVideoFlow) { period, hideVideoSongs -> period to hideVideoSongs }
      .flatMapLatest { (period, hideVideoSongs) ->
        database.leastPlayedSongs(
          period.toTimeMillis(),
          bottom.toInt(),
          hideVideoSongs = hideVideoSongs,
        )
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
}
