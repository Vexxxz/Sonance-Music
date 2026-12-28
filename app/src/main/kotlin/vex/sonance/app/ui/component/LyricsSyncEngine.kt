package vex.sonance.app.ui.component

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import vex.sonance.app.constants.AiProviderKey
import vex.sonance.app.constants.AutoTranslateKey
import vex.sonance.app.constants.DeeplApiKey
import vex.sonance.app.constants.DeeplFormalityKey
import vex.sonance.app.constants.LyricsAnimationStyle
import vex.sonance.app.constants.LyricsAnimationStyleKey
import vex.sonance.app.constants.LyricsClickKey
import vex.sonance.app.constants.LyricsGlowEffectKey
import vex.sonance.app.constants.LyricsLineSpacingKey
import vex.sonance.app.constants.LyricsRomanizeAsMainKey
import vex.sonance.app.constants.LyricsRomanizeBelarusianKey
import vex.sonance.app.constants.LyricsRomanizeBulgarianKey
import vex.sonance.app.constants.LyricsRomanizeChineseKey
import vex.sonance.app.constants.LyricsRomanizeCyrillicByLineKey
import vex.sonance.app.constants.LyricsRomanizeHindiKey
import vex.sonance.app.constants.LyricsRomanizeJapaneseKey
import vex.sonance.app.constants.LyricsRomanizeKoreanKey
import vex.sonance.app.constants.LyricsRomanizeKyrgyzKey
import vex.sonance.app.constants.LyricsRomanizeMacedonianKey
import vex.sonance.app.constants.LyricsRomanizePunjabiKey
import vex.sonance.app.constants.LyricsRomanizeRussianKey
import vex.sonance.app.constants.LyricsRomanizeSerbianKey
import vex.sonance.app.constants.LyricsRomanizeUkrainianKey
import vex.sonance.app.constants.LyricsScrollKey
import vex.sonance.app.constants.LyricsStandardBlurKey
import vex.sonance.app.constants.LyricsTextPositionKey
import vex.sonance.app.constants.LyricsTextSizeKey
import vex.sonance.app.constants.OpenRouterApiKey
import vex.sonance.app.constants.OpenRouterBaseUrlKey
import vex.sonance.app.constants.OpenRouterModelKey
import vex.sonance.app.constants.TranslateLanguageKey
import vex.sonance.app.constants.TranslateModeKey
import vex.sonance.app.db.entities.LyricsEntity.Companion.LYRICS_NOT_FOUND
import vex.sonance.app.lyrics.LyricsEntry
import vex.sonance.app.lyrics.LyricsUtils.isBelarusian
import vex.sonance.app.lyrics.LyricsUtils.isBulgarian
import vex.sonance.app.lyrics.LyricsUtils.isChinese
import vex.sonance.app.lyrics.LyricsUtils.isHindi
import vex.sonance.app.lyrics.LyricsUtils.isJapanese
import vex.sonance.app.lyrics.LyricsUtils.isKorean
import vex.sonance.app.lyrics.LyricsUtils.isKyrgyz
import vex.sonance.app.lyrics.LyricsUtils.isMacedonian
import vex.sonance.app.lyrics.LyricsUtils.isPunjabi
import vex.sonance.app.lyrics.LyricsUtils.isRussian
import vex.sonance.app.lyrics.LyricsUtils.isSerbian
import vex.sonance.app.lyrics.LyricsUtils.isUkrainian
import vex.sonance.app.lyrics.LyricsUtils.romanizeChinese
import vex.sonance.app.lyrics.LyricsUtils.romanizeCyrillic
import vex.sonance.app.lyrics.LyricsUtils.romanizeHindi
import vex.sonance.app.lyrics.LyricsUtils.romanizeJapanese
import vex.sonance.app.lyrics.LyricsUtils.romanizeKorean
import vex.sonance.app.lyrics.LyricsUtils.romanizePunjabi
import vex.sonance.app.ui.screens.settings.LyricsPosition
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.utils.rememberPreference

@Stable
internal data class RomanizationPrefs(
  val japanese: Boolean,
  val korean: Boolean,
  val russian: Boolean,
  val ukrainian: Boolean,
  val serbian: Boolean,
  val bulgarian: Boolean,
  val belarusian: Boolean,
  val kyrgyz: Boolean,
  val macedonian: Boolean,
  val cyrillicByLine: Boolean,
  val asMain: Boolean,
  val chinese: Boolean,
  val hindi: Boolean,
  val punjabi: Boolean,
) {
  val anyEnabled: Boolean
    get() =
      japanese ||
        korean ||
        russian ||
        ukrainian ||
        serbian ||
        bulgarian ||
        belarusian ||
        kyrgyz ||
        macedonian ||
        chinese ||
        hindi ||
        punjabi
}

@Stable
internal data class TranslationPrefs(
  val openRouterApiKey: String,
  val deeplApiKey: String,
  val aiProvider: String,
  val openRouterBaseUrl: String,
  val openRouterModel: String,
  val translateLanguage: String,
  val translateMode: String,
  val autoTranslate: Boolean,
  val deeplFormality: String,
) {
  val effectiveApiKey: String
    get() = if (aiProvider == "DeepL") deeplApiKey else openRouterApiKey
}

@Stable
internal data class LyricsDisplayPrefs(
  val textPosition: LyricsPosition,
  val clickToSeek: Boolean,
  val autoScroll: Boolean,
  val glowEffect: Boolean,
  val animationStyle: LyricsAnimationStyle,
  val textSize: Float,
  val lineSpacing: Float,
  val standardBlur: Boolean,
  val romanization: RomanizationPrefs,
  val translation: TranslationPrefs,
)

@Composable
internal fun rememberLyricsDisplayPrefs(): LyricsDisplayPrefs {
  val textPosition by rememberEnumPreference(LyricsTextPositionKey, LyricsPosition.LEFT)
  val clickToSeek by rememberPreference(LyricsClickKey, true)
  val autoScroll by rememberPreference(LyricsScrollKey, true)
  val glowEffect by rememberPreference(LyricsGlowEffectKey, false)
  val animationStyle by
    rememberEnumPreference(LyricsAnimationStyleKey, LyricsAnimationStyle.echomusic_1)
  val textSize by rememberPreference(LyricsTextSizeKey, 24f)
  val lineSpacing by rememberPreference(LyricsLineSpacingKey, 1.3f)
  val standardBlur by rememberPreference(LyricsStandardBlurKey, false)

  val japanese by rememberPreference(LyricsRomanizeJapaneseKey, true)
  val korean by rememberPreference(LyricsRomanizeKoreanKey, true)
  val russian by rememberPreference(LyricsRomanizeRussianKey, true)
  val ukrainian by rememberPreference(LyricsRomanizeUkrainianKey, true)
  val serbian by rememberPreference(LyricsRomanizeSerbianKey, true)
  val bulgarian by rememberPreference(LyricsRomanizeBulgarianKey, true)
  val belarusian by rememberPreference(LyricsRomanizeBelarusianKey, true)
  val kyrgyz by rememberPreference(LyricsRomanizeKyrgyzKey, true)
  val macedonian by rememberPreference(LyricsRomanizeMacedonianKey, true)
  val cyrillicByLine by rememberPreference(LyricsRomanizeCyrillicByLineKey, false)
  val asMain by rememberPreference(LyricsRomanizeAsMainKey, false)
  val chinese by rememberPreference(LyricsRomanizeChineseKey, true)
  val hindi by rememberPreference(LyricsRomanizeHindiKey, true)
  val punjabi by rememberPreference(LyricsRomanizePunjabiKey, true)

  val openRouterApiKey by rememberPreference(OpenRouterApiKey, "")
  val deeplApiKey by rememberPreference(DeeplApiKey, "")
  val aiProvider by rememberPreference(AiProviderKey, "OpenRouter")
  val openRouterBaseUrl by
    rememberPreference(OpenRouterBaseUrlKey, "https://openrouter.ai/api/v1/chat/completions")
  val openRouterModel by rememberPreference(OpenRouterModelKey, "openrouter/free")
  val translateLanguage by rememberPreference(TranslateLanguageKey, "en")
  val translateMode by rememberPreference(TranslateModeKey, "Literal")
  val autoTranslate by rememberPreference(AutoTranslateKey, false)
  val deeplFormality by rememberPreference(DeeplFormalityKey, "default")

  return LyricsDisplayPrefs(
    textPosition = textPosition,
    clickToSeek = clickToSeek,
    autoScroll = autoScroll,
    glowEffect = glowEffect,
    animationStyle = animationStyle,
    textSize = textSize,
    lineSpacing = lineSpacing,
    standardBlur = standardBlur,
    romanization =
      RomanizationPrefs(
        japanese = japanese,
        korean = korean,
        russian = russian,
        ukrainian = ukrainian,
        serbian = serbian,
        bulgarian = bulgarian,
        belarusian = belarusian,
        kyrgyz = kyrgyz,
        macedonian = macedonian,
        cyrillicByLine = cyrillicByLine,
        asMain = asMain,
        chinese = chinese,
        hindi = hindi,
        punjabi = punjabi,
      ),
    translation =
      TranslationPrefs(
        openRouterApiKey = openRouterApiKey,
        deeplApiKey = deeplApiKey,
        aiProvider = aiProvider,
        openRouterBaseUrl = openRouterBaseUrl,
        openRouterModel = openRouterModel,
        translateLanguage = translateLanguage,
        translateMode = translateMode,
        autoTranslate = autoTranslate,
        deeplFormality = deeplFormality,
      ),
  )
}

private class WholeLyricsCyrillicFlags(
  fullLyrics: String,
  prefs: RomanizationPrefs,
  songRomanizeEnabled: Boolean,
) {
  val byLine = prefs.cyrillicByLine
  val russian = songRomanizeEnabled && prefs.russian && !byLine && isRussian(fullLyrics)
  val ukrainian = songRomanizeEnabled && prefs.ukrainian && !byLine && isUkrainian(fullLyrics)
  val serbian = songRomanizeEnabled && prefs.serbian && !byLine && isSerbian(fullLyrics)
  val bulgarian = songRomanizeEnabled && prefs.bulgarian && !byLine && isBulgarian(fullLyrics)
  val belarusian = songRomanizeEnabled && prefs.belarusian && !byLine && isBelarusian(fullLyrics)
  val kyrgyz = songRomanizeEnabled && prefs.kyrgyz && !byLine && isKyrgyz(fullLyrics)
  val macedonian = songRomanizeEnabled && prefs.macedonian && !byLine && isMacedonian(fullLyrics)
}

internal fun buildRomanizedLyricsEntries(
  lyrics: String?,
  parsedLines: List<LyricsEntry>,
  scope: CoroutineScope,
  songRomanizeEnabled: Boolean,
  prefs: RomanizationPrefs,
): List<LyricsEntry> {
  if (lyrics == null || lyrics == LYRICS_NOT_FOUND) return emptyList()

  val cyrillicFlags = WholeLyricsCyrillicFlags(lyrics, prefs, songRomanizeEnabled)

  if (parsedLines.isNotEmpty()) {
    val entries = parsedLines.map { entry ->
      LyricsEntry(
          entry.time,
          entry.text,
          entry.words,
          agent = entry.agent,
          isBackground = entry.isBackground,
        )
        .also { copy ->
          launchLineRomanization(
            entry = copy,
            line = entry.text,
            scope = scope,
            songRomanizeEnabled = songRomanizeEnabled,
            prefs = prefs,
            cyrillicFlags = cyrillicFlags,
          )
        }
    }
    return listOf(LyricsEntry.HEAD_LYRICS_ENTRY) + entries
  }

  return lyrics.lines().mapIndexed { index, line ->
    LyricsEntry(index * 100L, line).also { entry ->
      launchLineRomanization(
        entry = entry,
        line = line,
        scope = scope,
        songRomanizeEnabled = songRomanizeEnabled,
        prefs = prefs,
        cyrillicFlags = cyrillicFlags,
      )
    }
  }
}

private fun launchLineRomanization(
  entry: LyricsEntry,
  line: String,
  scope: CoroutineScope,
  songRomanizeEnabled: Boolean,
  prefs: RomanizationPrefs,
  cyrillicFlags: WholeLyricsCyrillicFlags,
) {
  if (!songRomanizeEnabled) return

  if (prefs.japanese && isJapanese(line) && !isChinese(line)) {
    scope.launch { entry.romanizedTextFlow.value = romanizeJapanese(line) }
  }
  if (prefs.korean && isKorean(line)) {
    scope.launch { entry.romanizedTextFlow.value = romanizeKorean(line) }
  }

  val shouldRomanizeCyrillic =
    when {
      prefs.russian && (if (cyrillicFlags.byLine) isRussian(line) else cyrillicFlags.russian) ->
        true
      prefs.ukrainian &&
        (if (cyrillicFlags.byLine) isUkrainian(line) else cyrillicFlags.ukrainian) -> true
      prefs.serbian && (if (cyrillicFlags.byLine) isSerbian(line) else cyrillicFlags.serbian) ->
        true
      prefs.bulgarian &&
        (if (cyrillicFlags.byLine) isBulgarian(line) else cyrillicFlags.bulgarian) -> true
      prefs.belarusian &&
        (if (cyrillicFlags.byLine) isBelarusian(line) else cyrillicFlags.belarusian) -> true
      prefs.kyrgyz && (if (cyrillicFlags.byLine) isKyrgyz(line) else cyrillicFlags.kyrgyz) -> true
      prefs.macedonian &&
        (if (cyrillicFlags.byLine) isMacedonian(line) else cyrillicFlags.macedonian) -> true
      else -> false
    }

  when {
    shouldRomanizeCyrillic ->
      scope.launch { entry.romanizedTextFlow.value = romanizeCyrillic(line) }
    prefs.chinese && isChinese(line) ->
      scope.launch { entry.romanizedTextFlow.value = romanizeChinese(line) }
    prefs.hindi && isHindi(line) ->
      scope.launch { entry.romanizedTextFlow.value = romanizeHindi(line) }
    prefs.punjabi && isPunjabi(line) ->
      scope.launch { entry.romanizedTextFlow.value = romanizePunjabi(line) }
  }
}

internal suspend fun LazyListState.smoothScrollLyricsTo(
  targetIndex: Int,
  compact: Boolean,
  isLyricsProviderShown: Boolean,
) {
  val lookupIndex = if (isLyricsProviderShown) targetIndex + 1 else targetIndex
  val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.index == lookupIndex }
  if (itemInfo == null) {
    scrollToItem(targetIndex)
    return
  }

  val viewportHeight = layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset
  val anchor =
    if (compact) layoutInfo.viewportStartOffset
    else layoutInfo.viewportStartOffset + (viewportHeight / 2)
  val itemAnchor = if (compact) itemInfo.offset else itemInfo.offset + itemInfo.size / 2
  val delta = itemAnchor - anchor
  if (abs(delta) > 10) {
    animateScrollBy(
      value = delta.toFloat(),
      animationSpec =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessVeryLow),
    )
  }
}

internal suspend fun LazyListState.jumpAndCenterLyricsLine(index: Int) {
  scrollToItem(index = index)
  val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return
  val viewportHeight = layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset
  val center = layoutInfo.viewportStartOffset + (viewportHeight / 2)
  val itemCenter = itemInfo.offset + itemInfo.size / 2
  val offset = itemCenter - center
  if (abs(offset) > 10) {
    animateScrollBy(value = offset.toFloat(), animationSpec = tween(durationMillis = 1500))
  }
}

@Composable
internal fun rememberLyricsNestedScrollConnection(
  isSelectionModeActive: () -> Boolean,
  onUserScrollStarted: () -> Unit,
  onPreviewInteraction: () -> Unit,
): NestedScrollConnection = remember {
  object : NestedScrollConnection {
    override fun onPostScroll(
      consumed: Offset,
      available: Offset,
      source: NestedScrollSource,
    ): Offset {
      if (source == NestedScrollSource.UserInput) {
        onUserScrollStarted()
      }
      if (!isSelectionModeActive()) {
        onPreviewInteraction()
      }
      return super.onPostScroll(consumed, available, source)
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
      onUserScrollStarted()
      if (!isSelectionModeActive()) {
        onPreviewInteraction()
      }
      return super.onPostFling(consumed, available)
    }
  }
}
