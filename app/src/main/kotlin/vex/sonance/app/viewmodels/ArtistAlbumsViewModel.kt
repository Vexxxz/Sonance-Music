package vex.sonance.app.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import vex.sonance.app.db.MusicDatabase

/** Exposes an artist's local library metadata and albums. */
@HiltViewModel
class ArtistAlbumsViewModel
@Inject
constructor(
  database: MusicDatabase,
  savedStateHandle: SavedStateHandle,
) : ViewModel() {
  private val artistId = savedStateHandle.get<String>("artistId")!!

  val artist = database.artist(artistId).stateIn(viewModelScope, SharingStarted.Lazily, null)

  val albums =
    database
      .artistAlbumsPreview(artistId)
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
}
