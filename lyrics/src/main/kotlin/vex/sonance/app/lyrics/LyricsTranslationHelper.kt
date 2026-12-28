package vex.sonance.app.lyrics

import android.content.Context
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import vex.sonance.app.ai.AiLogger
import vex.sonance.app.api.DeepLService
import vex.sonance.app.api.MistralService
import vex.sonance.app.api.OpenRouterService
import vex.sonance.app.api.OpenRouterStreamingService
import vex.sonance.app.constants.LanguageCodeToName
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.LyricsEntity

/** Coordinates lyrics translation/romanization state, in-memory caching, and DB persistence. */
object LyricsTranslationHelper {
  private const val TRANSLATION_TIMEOUT_MS = 45_000L
  private const val STATUS_RESET_DELAY_MS = 3_000L

  private val _status = MutableStateFlow<TranslationStatus>(TranslationStatus.Idle)
  val status: StateFlow<TranslationStatus> = _status.asStateFlow()

  private val _hasActiveTranslations = MutableStateFlow(false)
  val hasActiveTranslations: StateFlow<Boolean> = _hasActiveTranslations.asStateFlow()

  private val _manualTrigger =
    MutableSharedFlow<Unit>(
      extraBufferCapacity = 1,
      onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
  val manualTrigger: SharedFlow<Unit> = _manualTrigger.asSharedFlow()

  private val _clearTranslationsTrigger =
    MutableSharedFlow<Unit>(
      extraBufferCapacity = 1,
      onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
  val clearTranslationsTrigger: SharedFlow<Unit> = _clearTranslationsTrigger.asSharedFlow()

  private val _translationSaved =
    MutableSharedFlow<Unit>(
      extraBufferCapacity = 1,
      onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
  val translationSaved: SharedFlow<Unit> = _translationSaved.asSharedFlow()

  private var translationJob: Job? = null
  private var statusResetJob: Job? = null
  private var isCompositionActive = true

  private val translationCache = mutableMapOf<String, List<String>>()

  private fun getCacheKey(lyricsText: String, mode: String, language: String): String =
    "${lyricsText.hashCode()}_${mode}_$language"

  private fun nonEmptyIndexedEntries(lyrics: List<LyricsEntry>): List<Pair<Int, LyricsEntry>> =
    lyrics.mapIndexedNotNull { index, entry ->
      if (entry.text.isNotBlank()) index to entry else null
    }

  private fun tryParsePartialTranslation(content: String, expectedCount: Int): List<String> {
    val startIdx = content.indexOf('[')
    if (startIdx == -1) return emptyList()

    val result = mutableListOf<String>()
    var pos = startIdx + 1
    var inString = false
    var escaping = false
    val currentString = StringBuilder()

    while (pos < content.length && result.size < expectedCount) {
      val char = content[pos]
      when {
        escaping -> {
          currentString.append(char)
          escaping = false
        }
        char == '\\' && inString -> {
          currentString.append(char)
          escaping = true
        }
        char == '"' -> {
          if (inString) {
            result.add(currentString.toString())
            currentString.clear()
            inString = false
          } else {
            inString = true
          }
        }
        inString -> currentString.append(char)
        char == ']' -> break
      }
      pos++
    }

    return result
  }

  fun getCachedTranslations(
    lyrics: List<LyricsEntry>,
    mode: String,
    language: String,
  ): List<String>? {
    val lyricsText = lyrics.filter { it.text.isNotBlank() }.joinToString("\n") { it.text }
    return translationCache[getCacheKey(lyricsText, mode, language)]
  }

  fun applyCachedTranslations(lyrics: List<LyricsEntry>, mode: String, language: String): Boolean {
    val cached = getCachedTranslations(lyrics, mode, language) ?: return false
    val nonEmptyEntries = nonEmptyIndexedEntries(lyrics)
    if (cached.size < nonEmptyEntries.size) return false

    nonEmptyEntries.forEachIndexed { idx, (originalIndex, _) ->
      lyrics[originalIndex].translatedTextFlow.value = cached[idx]
    }
    return true
  }

  fun triggerManualTranslation() {
    _manualTrigger.tryEmit(Unit)
  }

  fun triggerClearTranslations() {
    _hasActiveTranslations.value = false
    _clearTranslationsTrigger.tryEmit(Unit)
  }

  fun hasTranslations(lyricsEntity: LyricsEntity?): Boolean =
    !lyricsEntity?.translatedLyrics.isNullOrBlank()

  fun clearTranslations(lyricsEntity: LyricsEntity): LyricsEntity =
    lyricsEntity.copy(
      translatedLyrics = "",
      translationLanguage = "",
      translationMode = "",
    )

  fun resetStatus() {
    statusResetJob?.cancel()
    statusResetJob = null
    _status.value = TranslationStatus.Idle
  }

  fun clearCache() {
    translationCache.clear()
  }

  fun setCompositionActive(active: Boolean) {
    isCompositionActive = active
  }

  fun cancelTranslation() {
    statusResetJob?.cancel()
    statusResetJob = null
    translationJob?.cancel()
    translationJob = null
    _status.value = TranslationStatus.Idle
  }

  private fun setErrorStatus(scope: CoroutineScope, message: String) {
    if (!isCompositionActive) return
    statusResetJob?.cancel()
    val errorStatus = TranslationStatus.Error(message)
    _status.value = errorStatus
    statusResetJob = scope.launch {
      delay(STATUS_RESET_DELAY_MS)
      if (_status.value == errorStatus && isCompositionActive) {
        _status.value = TranslationStatus.Idle
      }
    }
  }

  fun loadTranslationsFromDatabase(
    lyrics: List<LyricsEntry>,
    lyricsEntity: LyricsEntity?,
    targetLanguage: String,
    mode: String,
  ) {
    lyrics.forEach { it.translatedTextFlow.value = null }

    if (
      lyricsEntity?.translatedLyrics.isNullOrBlank() ||
        lyricsEntity.translationLanguage != targetLanguage ||
        lyricsEntity.translationMode != mode
    ) {
      _hasActiveTranslations.value = false
      return
    }

    val translatedLines = lyricsEntity.translatedLyrics.lines()
    val nonEmptyEntries = nonEmptyIndexedEntries(lyrics)
    applyLinesToEntries(lyrics, nonEmptyEntries, translatedLines)

    val lyricsText = nonEmptyEntries.joinToString("\n") { it.second.text }
    translationCache[getCacheKey(lyricsText, mode, targetLanguage)] = translatedLines
    _hasActiveTranslations.value = true
  }

  fun translateLyrics(
    lyrics: List<LyricsEntry>,
    targetLanguage: String,
    apiKey: String,
    baseUrl: String,
    model: String,
    mode: String,
    scope: CoroutineScope,
    context: Context,
    provider: String = "OpenRouter",
    deeplApiKey: String = "",
    deeplFormality: String = "default",
    useStreaming: Boolean = true,
    songId: String = "",
    database: MusicDatabase? = null,
  ) {
    statusResetJob?.cancel()
    statusResetJob = null
    translationJob?.cancel()
    _status.value = TranslationStatus.Translating()
    lyrics.forEach { it.translatedTextFlow.value = null }

    translationJob =
      scope.launch(Dispatchers.IO) {
        try {
          val nonEmptyEntries =
            validateTranslationInputs(
              lyrics = lyrics,
              provider = provider,
              apiKey = apiKey,
              deeplApiKey = deeplApiKey,
              scope = scope,
              context = context,
            ) ?: return@launch

          val fullText = nonEmptyEntries.joinToString("\n") { it.second.text }
          val cacheKey = getCacheKey(fullText, mode, targetLanguage)
          val cachedTranslations = translationCache[cacheKey]
          if (cachedTranslations != null && cachedTranslations.size >= nonEmptyEntries.size) {
            handleCachedHit(
              lyrics = lyrics,
              nonEmptyEntries = nonEmptyEntries,
              cachedTranslations = cachedTranslations,
              targetLanguage = targetLanguage,
              mode = mode,
              songId = songId,
              database = database,
              context = context,
            )
            return@launch
          }

          if (targetLanguage.isBlank()) {
            setErrorStatus(scope, context.getString(R.string.ai_error_language_required))
            return@launch
          }

          val fullLanguageName = resolveLanguageName(targetLanguage)
          val result =
            withTimeoutOrNull(TRANSLATION_TIMEOUT_MS) {
              executeProviderTranslation(
                lyrics = lyrics,
                nonEmptyEntries = nonEmptyEntries,
                fullText = fullText,
                targetLanguage = targetLanguage,
                fullLanguageName = fullLanguageName,
                apiKey = apiKey,
                baseUrl = baseUrl,
                model = model,
                mode = mode,
                provider = provider,
                deeplApiKey = deeplApiKey,
                deeplFormality = deeplFormality,
                useStreaming = useStreaming,
              )
            } ?: Result.failure(Exception(context.getString(R.string.ai_error_translation_failed)))

          result
            .onSuccess { translatedLines ->
              handleTranslationSuccess(
                lyrics = lyrics,
                nonEmptyEntries = nonEmptyEntries,
                fullText = fullText,
                translatedLines = translatedLines,
                targetLanguage = targetLanguage,
                mode = mode,
                songId = songId,
                database = database,
                scope = scope,
                context = context,
              )
            }
            .onFailure { error ->
              val errorMessage = error.message ?: context.getString(R.string.ai_error_unknown)
              setErrorStatus(scope, errorMessage)
            }
        } catch (e: Exception) {
          if (e !is CancellationException) {
            val errorMessage = e.message ?: context.getString(R.string.ai_error_translation_failed)
            setErrorStatus(scope, errorMessage)
          }
        }
      }
  }

  private fun validateTranslationInputs(
    lyrics: List<LyricsEntry>,
    provider: String,
    apiKey: String,
    deeplApiKey: String,
    scope: CoroutineScope,
    context: Context,
  ): List<Pair<Int, LyricsEntry>>? {
    val effectiveApiKey = if (provider == "DeepL") deeplApiKey else apiKey
    if (effectiveApiKey.isBlank()) {
      setErrorStatus(scope, context.getString(R.string.ai_error_api_key_required))
      return null
    }
    if (lyrics.isEmpty()) {
      setErrorStatus(scope, context.getString(R.string.ai_error_no_lyrics))
      return null
    }
    val nonEmptyEntries = nonEmptyIndexedEntries(lyrics)
    if (nonEmptyEntries.isEmpty()) {
      setErrorStatus(scope, context.getString(R.string.ai_error_lyrics_empty))
      return null
    }
    return nonEmptyEntries
  }

  private suspend fun handleCachedHit(
    lyrics: List<LyricsEntry>,
    nonEmptyEntries: List<Pair<Int, LyricsEntry>>,
    cachedTranslations: List<String>,
    targetLanguage: String,
    mode: String,
    songId: String,
    database: MusicDatabase?,
    context: Context,
  ) {
    applyLinesToEntries(lyrics, nonEmptyEntries, cachedTranslations)
    _hasActiveTranslations.value = true
    AiLogger.log(context, "Lyrics Translation", "Translated lyrics for $songId")
    _status.value = TranslationStatus.Success

    if (songId.isNotBlank() && database != null) {
      persistTranslations(
        database = database,
        songId = songId,
        translatedLines = cachedTranslations,
        targetLanguage = targetLanguage,
        mode = mode,
        onlyIfBlank = true,
      )
    }

    scheduleSuccessReset()
  }

  private suspend fun handleTranslationSuccess(
    lyrics: List<LyricsEntry>,
    nonEmptyEntries: List<Pair<Int, LyricsEntry>>,
    fullText: String,
    translatedLines: List<String>,
    targetLanguage: String,
    mode: String,
    songId: String,
    database: MusicDatabase?,
    scope: CoroutineScope,
    context: Context,
  ) {
    if (!isCompositionActive) return

    translationCache[getCacheKey(fullText, mode, targetLanguage)] = translatedLines

    if (songId.isNotBlank() && database != null) {
      scope.launch(Dispatchers.IO) {
        persistTranslations(
          database = database,
          songId = songId,
          translatedLines = translatedLines,
          targetLanguage = targetLanguage,
          mode = mode,
          onlyIfBlank = false,
        )
      }
    }

    applyLinesToEntries(lyrics, nonEmptyEntries, translatedLines)
    _hasActiveTranslations.value = true
    AiLogger.log(context, "Lyrics Translation", "Translated lyrics for $songId")
    _status.value = TranslationStatus.Success
    scheduleSuccessReset()
  }

  private suspend fun persistTranslations(
    database: MusicDatabase,
    songId: String,
    translatedLines: List<String>,
    targetLanguage: String,
    mode: String,
    onlyIfBlank: Boolean,
  ) {
    try {
      val currentLyrics = database.lyrics(songId).first() ?: return
      if (onlyIfBlank && !currentLyrics.translatedLyrics.isNullOrBlank()) return
      database.query {
        upsert(
          currentLyrics.copy(
            translatedLyrics = translatedLines.joinToString("\n"),
            translationLanguage = targetLanguage,
            translationMode = mode,
          )
        )
      }
      _translationSaved.tryEmit(Unit)
    } catch (e: Exception) {
      Timber.e(e, "Failed to save translated lyrics to database")
    }
  }

  private fun applyLinesToEntries(
    lyrics: List<LyricsEntry>,
    nonEmptyEntries: List<Pair<Int, LyricsEntry>>,
    translatedLines: List<String>,
  ) {
    val count = minOf(nonEmptyEntries.size, translatedLines.size)
    for (idx in 0 until count) {
      val originalIndex = nonEmptyEntries[idx].first
      lyrics[originalIndex].translatedTextFlow.value = translatedLines[idx]
    }
  }

  private suspend fun scheduleSuccessReset() {
    delay(STATUS_RESET_DELAY_MS)
    if (_status.value is TranslationStatus.Success && isCompositionActive) {
      _status.value = TranslationStatus.Idle
    }
  }

  private fun resolveLanguageName(targetLanguage: String): String =
    LanguageCodeToName[targetLanguage]
      ?: runCatching {
        Locale.forLanguageTag(targetLanguage).displayLanguage.takeIf {
          it.isNotBlank() && it != targetLanguage
        }
      }
        .getOrNull()
      ?: targetLanguage

  private fun appendTranslatingLog(logMsg: String) {
    val currentStatus = _status.value
    if (currentStatus is TranslationStatus.Translating) {
      _status.value = currentStatus.copy(logs = currentStatus.logs + logMsg)
    }
  }

  private suspend fun executeProviderTranslation(
    lyrics: List<LyricsEntry>,
    nonEmptyEntries: List<Pair<Int, LyricsEntry>>,
    fullText: String,
    targetLanguage: String,
    fullLanguageName: String,
    apiKey: String,
    baseUrl: String,
    model: String,
    mode: String,
    provider: String,
    deeplApiKey: String,
    deeplFormality: String,
    useStreaming: Boolean,
  ): Result<List<String>> =
    when {
      provider == "DeepL" -> {
        Timber.d("Using DeepL for translation")
        DeepLService.translate(
          text = fullText,
          targetLanguage = targetLanguage,
          apiKey = deeplApiKey,
          formality = deeplFormality,
          onLog = ::appendTranslatingLog,
        )
      }
      provider == "Mistral" -> {
        Timber.d("Using Mistral for translation")
        MistralService.translate(
          text = fullText,
          targetLanguage = fullLanguageName,
          apiKey = apiKey,
          model = model,
          mode = mode,
          onLog = ::appendTranslatingLog,
        )
      }
      useStreaming && provider != "Custom" -> {
        Timber.d("Using streaming for translation with provider: $provider")
        collectStreamingTranslation(
          lyrics = lyrics,
          nonEmptyEntries = nonEmptyEntries,
          fullText = fullText,
          fullLanguageName = fullLanguageName,
          apiKey = apiKey,
          baseUrl = baseUrl,
          model = model,
          mode = mode,
        )
      }
      else -> {
        Timber.d("Using non-streaming for translation")
        OpenRouterService.translate(
          text = fullText,
          targetLanguage = fullLanguageName,
          apiKey = apiKey,
          baseUrl = baseUrl,
          model = model,
          mode = mode,
          onLog = ::appendTranslatingLog,
        )
      }
    }

  private suspend fun collectStreamingTranslation(
    lyrics: List<LyricsEntry>,
    nonEmptyEntries: List<Pair<Int, LyricsEntry>>,
    fullText: String,
    fullLanguageName: String,
    apiKey: String,
    baseUrl: String,
    model: String,
    mode: String,
  ): Result<List<String>> {
    var translatedLines: List<String>? = null
    var errorMessage: String? = null
    val contentAccumulator = StringBuilder()

    OpenRouterStreamingService.streamTranslation(
        text = fullText,
        targetLanguage = fullLanguageName,
        apiKey = apiKey,
        baseUrl = baseUrl,
        model = model,
        mode = mode,
      )
      .collect { chunk ->
        Timber.v("Received streaming chunk: $chunk")
        when (chunk) {
          is OpenRouterStreamingService.StreamChunk.Content -> {
            contentAccumulator.append(chunk.text)
            val partialResult =
              tryParsePartialTranslation(contentAccumulator.toString(), nonEmptyEntries.size)
            if (partialResult.isNotEmpty()) {
              partialResult.forEachIndexed { idx, translation ->
                if (idx < nonEmptyEntries.size && translation.isNotBlank()) {
                  lyrics[nonEmptyEntries[idx].first].translatedTextFlow.value = translation
                }
              }
              _status.value = TranslationStatus.Translating()
            }
          }
          is OpenRouterStreamingService.StreamChunk.Complete -> {
            Timber.d("Streaming complete with ${chunk.translatedLines.size} lines")
            translatedLines = chunk.translatedLines
          }
          is OpenRouterStreamingService.StreamChunk.Error -> {
            Timber.e("Streaming error: ${chunk.message}")
            errorMessage = chunk.message
          }
        }
      }

    Timber.d(
      "Streaming collection complete. hasError=${errorMessage != null}, translatedLines=${translatedLines?.size}"
    )
    return when {
      errorMessage != null -> Result.failure(Exception(errorMessage))
      translatedLines != null -> Result.success(translatedLines!!)
      else -> Result.failure(Exception("No translation received"))
    }
  }

  sealed class TranslationStatus {
    data object Idle : TranslationStatus()

    data class Translating(val logs: List<String> = emptyList()) : TranslationStatus()

    data object Success : TranslationStatus()

    data class Error(val message: String) : TranslationStatus()
  }
}
