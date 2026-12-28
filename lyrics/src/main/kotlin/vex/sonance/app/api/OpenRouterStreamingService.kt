package vex.sonance.app.api

import java.io.BufferedReader
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

/** Client for streaming lyrics translations over SSE from OpenRouter-compatible chat endpoints. */
object OpenRouterStreamingService {
  private const val DEFAULT_ENDPOINT_URL = "https://openrouter.ai/api/v1/chat/completions"

  private val client =
    OkHttpClient.Builder()
      .connectTimeout(30, TimeUnit.SECONDS)
      .readTimeout(45, TimeUnit.SECONDS)
      .writeTimeout(30, TimeUnit.SECONDS)
      .callTimeout(45, TimeUnit.SECONDS)
      .build()

  private val json = Json { ignoreUnknownKeys = true }

  fun streamTranslation(
    text: String,
    targetLanguage: String,
    apiKey: String,
    baseUrl: String,
    model: String,
    mode: String,
  ): Flow<StreamChunk> = flow {
    if (text.isBlank()) {
      emit(StreamChunk.Error("Input text is empty"))
      return@flow
    }

    val lineCount = text.lines().size
    Timber.d("Starting streaming translation for $lineCount lines")

    try {
      val request =
        buildStreamingRequest(text, targetLanguage, apiKey, baseUrl, model, mode, lineCount)
      val call = client.newCall(request)
      val cancellationHandle =
        currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
          if (cause != null) call.cancel()
        }

      try {
        call.execute().use { response ->
          Timber.d("Got streaming response: ${response.code}")
          if (!response.isSuccessful) {
            val errorMsg =
              TranslationPromptUtils.extractErrorMessage(
                responseBody = response.body?.string().orEmpty(),
                statusCode = response.code,
                statusMessage = response.message,
              )
            emit(StreamChunk.Error("Translation failed: $errorMsg"))
            return@flow
          }

          processSseStream(response.body?.byteStream(), lineCount)
        }
      } finally {
        cancellationHandle?.dispose()
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: IOException) {
      currentCoroutineContext().ensureActive()
      Timber.e(e, "Streaming network error")
      emit(StreamChunk.Error(e.message ?: "Network error"))
    } catch (e: Exception) {
      currentCoroutineContext().ensureActive()
      Timber.e(e, "Streaming error")
      emit(StreamChunk.Error(e.message ?: "Unknown error"))
    }
  }
    .flowOn(Dispatchers.IO)

  private fun buildStreamingRequest(
    text: String,
    targetLanguage: String,
    apiKey: String,
    baseUrl: String,
    model: String,
    mode: String,
    lineCount: Int,
  ): Request {
    val systemPrompt = TranslationPromptUtils.buildSystemPrompt(lineCount)
    val userPrompt =
      TranslationPromptUtils.buildUserPrompt(
        text = text,
        targetLanguage = targetLanguage,
        mode = mode,
        lineCount = lineCount,
        includeRomanizedMode = false,
        shortPrompt = true,
      )

    val messages =
      JSONArray()
        .put(JSONObject().put("role", "system").put("content", systemPrompt))
        .put(JSONObject().put("role", "user").put("content", userPrompt))

    val jsonBody =
      JSONObject().apply {
        if (model.isNotBlank()) put("model", model)
        put("messages", messages)
        put("stream", true)
        put("temperature", 0.3)
        put("max_tokens", lineCount * 100)
      }

    return Request.Builder()
      .url(baseUrl.ifBlank { DEFAULT_ENDPOINT_URL })
      .apply {
        if (apiKey.isNotBlank()) {
          addHeader("Authorization", "Bearer ${apiKey.trim()}")
        }
      }
      .addHeader("Content-Type", "application/json")
      .addHeader("HTTP-Referer", "https://github.com/Vexxxz/Sonance")
      .addHeader("X-Title", "Sonance")
      .post(jsonBody.toString().toRequestBody(TranslationPromptUtils.JSON_MEDIA_TYPE))
      .build()
  }

  private suspend fun FlowCollector<StreamChunk>.processSseStream(
    byteStream: InputStream?,
    lineCount: Int,
  ) {
    val reader = BufferedReader(InputStreamReader(byteStream))
    val contentBuilder = StringBuilder()
    var chunkCount = 0

    while (currentCoroutineContext().isActive) {
      val currentLine = reader.readLine() ?: break
      if (!currentLine.startsWith("data: ")) continue

      val data = currentLine.substring(6)
      if (data == "[DONE]") {
        Timber.d("Streaming complete, received $chunkCount chunks")
        val fullContent = contentBuilder.toString()
        Timber.d("Full content length: ${fullContent.length}")
        emitFinalResult(fullContent, lineCount, logErrors = true)
        return
      }

      extractDeltaContent(data)?.let { chunk ->
        contentBuilder.append(chunk)
        chunkCount++
        emit(StreamChunk.Content(chunk))
      }
    }

    if (!currentCoroutineContext().isActive) return

    if (contentBuilder.isNotEmpty()) {
      Timber.w("Stream ended without [DONE] marker, attempting to parse content")
      emitFinalResult(contentBuilder.toString(), lineCount, logErrors = false)
    }
  }

  private suspend fun FlowCollector<StreamChunk>.emitFinalResult(
    fullContent: String,
    expectedLineCount: Int,
    logErrors: Boolean,
  ) {
    val parsed = TranslationPromptUtils.parseTranslationLines(fullContent, expectedLineCount)
    if (parsed != null) {
      if (logErrors) Timber.d("Successfully parsed ${parsed.size} lines")
      emit(StreamChunk.Complete(parsed))
    } else {
      val error = Exception("Failed to parse translation")
      if (logErrors) Timber.e(error, "Failed to parse translation")
      emit(StreamChunk.Error(error.message ?: "Parsing failed"))
    }
  }

  private fun extractDeltaContent(data: String): String? =
    try {
      val jsonObject = json.parseToJsonElement(data).jsonObject
      val choices = jsonObject["choices"]?.jsonArray
      val delta = choices?.firstOrNull()?.jsonObject?.get("delta")?.jsonObject
      delta?.get("content")?.jsonPrimitive?.content
    } catch (e: Exception) {
      Timber.v("Ignored malformed chunk: ${e.message}")
      null
    }

  sealed class StreamChunk {
    data class Content(val text: String) : StreamChunk()

    data class Complete(val translatedLines: List<String>) : StreamChunk()

    data class Error(val message: String) : StreamChunk()
  }
}
