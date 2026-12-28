package vex.sonance.app.lyrics

import vex.sonance.app.constants.PreferredLyricsProvider

/** Registry and priority-ordering helpers for built-in [LyricsProvider] implementations. */
object LyricsProviderRegistry {
  private val providerMap: Map<String, LyricsProvider> =
    mapOf(
      "YouLyPlus" to YouLyPlusLyricsProvider,
      "Paxsenix" to PaxSenixLyricsProvider,
      "BetterLyrics" to BetterLyricsProvider,
      "Unison" to UnisonLyricsProvider,
      "SimpMusic" to SimpMusicLyricsProvider,
      "LrcLib" to LrcLibLyricsProvider,
      "Kugou" to KuGouLyricsProvider,
      "YouTubeSubtitle" to YouTubeSubtitleLyricsProvider,
      "YouTubeMusic" to YouTubeLyricsProvider,
    )

  private val defaultOrder: List<String> =
    listOf(
      "YouLyPlus",
      "Paxsenix",
      "Unison",
      "BetterLyrics",
      "SimpMusic",
      "LrcLib",
      "Kugou",
      "YouTubeSubtitle",
      "YouTubeMusic",
    )

  val providerNames: List<String> = providerMap.keys.toList()

  fun getProviderByName(name: String): LyricsProvider? = providerMap[name]

  fun orderedProviderNames(orderString: String): List<String> {
    if (orderString.isBlank()) return defaultOrder
    val saved = parseValidNames(orderString).distinct()
    return saved + defaultOrder.filter { it !in saved }
  }

  /**
   * Resolves the highest-priority provider given current [outcomes], returning
   * [ProviderChoice.Pending] while any higher-priority provider has not yet reported.
   */
  fun chooseProvider(
    order: List<String>,
    outcomes: Map<String, ProviderOutcome>,
  ): ProviderChoice {
    for (name in order) {
      when (outcomes[name]) {
        null -> return ProviderChoice.Pending
        ProviderOutcome.FAILED -> continue
        ProviderOutcome.SYNCED,
        ProviderOutcome.UNSYNCED -> return ProviderChoice.Selected(name)
      }
    }
    return ProviderChoice.None
  }

  fun deserializeProviderOrder(orderString: String): List<String> =
    if (orderString.isBlank()) defaultOrder else parseValidNames(orderString)

  fun serializeProviderOrder(providers: List<String>): String =
    providers.filter { it in providerNames }.joinToString(",")

  fun getDefaultProviderOrder(): List<String> = defaultOrder

  fun getOrderedProviders(orderString: String): List<LyricsProvider> =
    deserializeProviderOrder(orderString).mapNotNull(::getProviderByName)

  fun getProviderNameForEnum(enum: PreferredLyricsProvider): String =
    when (enum) {
      PreferredLyricsProvider.LRCLIB -> "LrcLib"
      PreferredLyricsProvider.KUGOU -> "Kugou"
      PreferredLyricsProvider.BETTER_LYRICS -> "BetterLyrics"
      PreferredLyricsProvider.SIMPMUSIC -> "SimpMusic"
      PreferredLyricsProvider.YOULYPLUS -> "YouLyPlus"
      PreferredLyricsProvider.PAXSENIX -> "Paxsenix"
      PreferredLyricsProvider.UNISON -> "Unison"
    }

  fun getDisplayName(name: String): String =
    when (name) {
      "YouLyPlus" -> "YouLyPlus"
      "Paxsenix" -> "PaxSenix"
      "BetterLyrics" -> "Better Lyrics"
      "Unison" -> "Unison"
      "SimpMusic" -> "SimpMusic"
      "LrcLib" -> "LrcLib"
      "Kugou" -> "KuGou"
      "YouTubeSubtitle" -> "YouTube Subtitle"
      "YouTubeMusic" -> "YouTube Music"
      else -> name
    }

  private fun parseValidNames(orderString: String): List<String> =
    orderString.split(",").map { it.trim() }.filter { it in providerNames }
}

enum class ProviderOutcome {
  SYNCED,
  UNSYNCED,
  FAILED,
}

sealed interface ProviderChoice {
  data object Pending : ProviderChoice

  data class Selected(val name: String) : ProviderChoice

  data object None : ProviderChoice
}
