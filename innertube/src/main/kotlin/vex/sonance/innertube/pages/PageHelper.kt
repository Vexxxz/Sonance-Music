package vex.sonance.innertube.pages

import vex.sonance.innertube.models.Menu
import vex.sonance.innertube.models.MusicResponsiveListItemRenderer.FlexColumn
import vex.sonance.innertube.models.Run

object PageHelper {
  // Note: KEEP/KEEP_OFF are for "Pin to Listen Again" and must not be treated as library tokens.
  private val LIBRARY_ADD_ICONS = setOf("LIBRARY_ADD", "BOOKMARK_BORDER")
  private val LIBRARY_SAVED_ICONS = setOf("LIBRARY_SAVED", "BOOKMARK", "LIBRARY_REMOVE")
  private val ALL_LIBRARY_ICONS = LIBRARY_ADD_ICONS + LIBRARY_SAVED_ICONS

  /** Holds library feedback tokens extracted from a menu item list. */
  data class LibraryFeedbackTokens(
    val addToken: String?,
    val removeToken: String?,
  )

  /** Returns `true` if [iconType] represents a library action (excluding Listen Again pins). */
  fun isLibraryIcon(iconType: String?): Boolean {
    if (iconType == null || iconType == "KEEP" || iconType == "KEEP_OFF") return false
    return iconType in ALL_LIBRARY_ICONS || iconType.startsWith("LIBRARY_")
  }

  /** Returns `true` if [iconType] indicates the item is not yet in the library. */
  fun isAddLibraryIcon(iconType: String?): Boolean = iconType in LIBRARY_ADD_ICONS

  /** Returns `true` if [iconType] indicates the item is currently saved in the library. */
  fun isSavedLibraryIcon(iconType: String?): Boolean = iconType in LIBRARY_SAVED_ICONS

  fun extractRuns(columns: List<FlexColumn>, typeLike: String): List<Run> = buildList {
    for (column in columns) {
      val runs = column.musicResponsiveListItemFlexColumnRenderer.text?.runs ?: continue
      for (run in runs) {
        val typeStr =
          run.navigationEndpoint
            ?.watchEndpoint
            ?.watchEndpointMusicSupportedConfigs
            ?.watchEndpointMusicConfig
            ?.musicVideoType
            ?: run.navigationEndpoint
              ?.browseEndpoint
              ?.browseEndpointContextSupportedConfigs
              ?.browseEndpointContextMusicConfig
              ?.pageType
            ?: continue

        if (typeLike in typeStr) {
          add(run)
        }
      }
    }
  }

  /**
   * Extracts add/remove library feedback tokens from [menuItems], ignoring unrelated toggle items
   * such as `KEEP`/`KEEP_OFF`.
   */
  fun extractLibraryTokensFromMenuItems(
    menuItems: List<Menu.MenuRenderer.Item>?
  ): LibraryFeedbackTokens {
    if (menuItems == null) return LibraryFeedbackTokens(null, null)

    var addToken: String? = null
    var removeToken: String? = null

    for (item in menuItems) {
      val toggleRenderer = item.toggleMenuServiceItemRenderer ?: continue
      val iconType = toggleRenderer.defaultIcon.iconType
      if (!isLibraryIcon(iconType)) continue

      val defaultToken = toggleRenderer.defaultServiceEndpoint.feedbackEndpoint?.feedbackToken
      val toggledToken = toggleRenderer.toggledServiceEndpoint?.feedbackEndpoint?.feedbackToken

      when {
        isAddLibraryIcon(iconType) -> {
          if (addToken == null) addToken = defaultToken
          if (removeToken == null) removeToken = toggledToken
        }
        isSavedLibraryIcon(iconType) -> {
          if (removeToken == null) removeToken = defaultToken
          if (addToken == null) addToken = toggledToken
        }
      }
    }

    return LibraryFeedbackTokens(addToken, removeToken)
  }

  /** Extracts the library feedback token matching [type] (`LIBRARY_ADD` or `LIBRARY_REMOVE`). */
  fun extractFeedbackToken(
    menu: Menu.MenuRenderer.Item.ToggleMenuServiceRenderer?,
    type: String,
  ): String? {
    if (menu == null) return null
    val defaultToken = menu.defaultServiceEndpoint.feedbackEndpoint?.feedbackToken
    val toggledToken = menu.toggledServiceEndpoint?.feedbackEndpoint?.feedbackToken
    val iconType = menu.defaultIcon.iconType
    val songNotInLibrary = iconType in LIBRARY_ADD_ICONS

    return when (type) {
      "LIBRARY_ADD" -> if (songNotInLibrary) defaultToken else toggledToken
      "LIBRARY_REMOVE",
      "LIBRARY_SAVED" -> if (songNotInLibrary) toggledToken else defaultToken
      else -> if (iconType == type) defaultToken else toggledToken
    }
  }
}
