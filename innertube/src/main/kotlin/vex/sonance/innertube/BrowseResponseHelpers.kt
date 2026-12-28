package vex.sonance.innertube

import vex.sonance.innertube.models.MusicResponsiveHeaderRenderer
import vex.sonance.innertube.models.Run
import vex.sonance.innertube.models.SectionListRenderer
import vex.sonance.innertube.models.Tabs
import vex.sonance.innertube.models.response.BrowseResponse
import vex.sonance.metadata.cleaner.ApiText

/** Returns the [SectionListRenderer] of the first tab in a single-column browse response. */
internal fun BrowseResponse.firstSingleColumnSectionList(): SectionListRenderer? =
  contents
    ?.singleColumnBrowseResultsRenderer
    ?.tabs
    ?.firstOrNull()
    ?.tabRenderer
    ?.content
    ?.sectionListRenderer

/** Returns the [SectionListRenderer] of the first tab in a two-column browse response. */
internal fun BrowseResponse.firstTwoColumnSectionList(): SectionListRenderer? =
  contents
    ?.twoColumnBrowseResultsRenderer
    ?.tabs
    ?.firstOrNull()
    ?.tabRenderer
    ?.content
    ?.sectionListRenderer

/** Returns the secondary [SectionListRenderer] in a two-column browse response. */
internal fun BrowseResponse.secondarySectionList(): SectionListRenderer? =
  contents?.twoColumnBrowseResultsRenderer?.secondaryContents?.sectionListRenderer

/** Returns the [MusicResponsiveHeaderRenderer] from either two-column or single-column tabs. */
internal fun BrowseResponse.firstResponsiveHeader(): MusicResponsiveHeaderRenderer? =
  firstTwoColumnSectionList()?.contents?.firstOrNull()?.musicResponsiveHeaderRenderer
    ?: firstSingleColumnSectionList()?.contents?.firstOrNull()?.musicResponsiveHeaderRenderer

/** Returns all tabs from either two-column or single-column browse contents. */
internal fun BrowseResponse.allTabContents(): List<SectionListRenderer.Content> {
  val twoCol =
    contents?.twoColumnBrowseResultsRenderer?.tabs.orEmpty().flatMap { tab ->
      tab?.tabRenderer?.content?.sectionListRenderer?.contents.orEmpty()
    }
  val singleCol =
    contents?.singleColumnBrowseResultsRenderer?.tabs.orEmpty().flatMap { tab ->
      tab.tabRenderer.content?.sectionListRenderer?.contents.orEmpty()
    }
  return twoCol + singleCol
}

/** Cleans display text across a list of [Run]s while preserving navigation endpoints. */
internal fun List<Run>.cleanRuns(): List<Run> = map { run ->
  Run(text = ApiText.clean(run.text), navigationEndpoint = run.navigationEndpoint)
}

/** Helper to read the first tab's section contents when available. */
internal fun Tabs.firstTabSectionContents(): List<SectionListRenderer.Content>? =
  tabs.firstOrNull()?.tabRenderer?.content?.sectionListRenderer?.contents
