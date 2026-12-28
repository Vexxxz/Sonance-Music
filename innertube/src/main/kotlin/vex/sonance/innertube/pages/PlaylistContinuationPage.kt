package vex.sonance.innertube.pages

import vex.sonance.innertube.models.SongItem

data class PlaylistContinuationPage(
  val songs: List<SongItem>,
  val continuation: String?,
)
