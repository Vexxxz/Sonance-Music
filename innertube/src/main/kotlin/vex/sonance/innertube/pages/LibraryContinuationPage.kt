package vex.sonance.innertube.pages

import vex.sonance.innertube.models.YTItem

data class LibraryContinuationPage(
  val items: List<YTItem>,
  val continuation: String?,
)
