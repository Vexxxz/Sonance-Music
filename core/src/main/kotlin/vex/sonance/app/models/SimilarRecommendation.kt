package vex.sonance.app.models

import vex.sonance.app.db.entities.LocalItem
import vex.sonance.innertube.models.YTItem

data class SimilarRecommendation(
  val title: LocalItem,
  val items: List<YTItem>,
)
