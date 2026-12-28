package vex.sonance.app.api

import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/** Client for translating, romanizing, and transcribing lyrics via Mistral chat completions. */
object MistralService {
  private const val ENDPOINT_URL = "https://api.mistral.ai/v1/chat/completions"
  private const val DEFAULT_MODEL = "mistral-small-latest"

  private val client =
    OkHttpClient.Builder()
      .connectTimeout(30, TimeUnit.SECONDS)
      .readTimeout(90, TimeUnit.SECONDS)
      .writeTimeout(30, TimeUnit.SECONDS)
      .build()

  suspend fun translate(
    text: String,
    targetLanguage: String,
    apiKey: String,
    model: String,
    mode: String,
    maxRetries: Int = 3,
    sourceLanguage: String? = null,
    onLog: ((String) -> Unit)? = null,
  ): Result<List<String>> =
    withContext(Dispatchers.IO) {
      onLog?.invoke("Starting translation...")
      if (text.isBlank()) {
        return@withContext Result.failure(Exception("Input text is empty"))
      }

      val lineCount = text.lines().size
      val requestBody = buildRequestBody(text, targetLanguage, model, mode, lineCount)

      var attempt = 0
      while (attempt < maxRetries) {
        try {
          val request = buildRequest(apiKey, requestBody)
          onLog?.invoke("Calling Mistral API (Attempt ${attempt + 1})...")

          client.newCall(request).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
              if (response.code >= 500) {
                return@use
              }
              val errorMsg =
                TranslationPromptUtils.extractErrorMessage(
                  responseBody = responseBody,
                  statusCode = response.code,
                  statusMessage = response.message,
                )
              return@withContext Result.failure(Exception("Translation failed: $errorMsg"))
            }

            val content = extractContent(responseBody)
            val translatedLines = content?.let {
              TranslationPromptUtils.parseTranslationLines(it, lineCount)
            }
            if (translatedLines != null) {
              onLog?.invoke("Successfully parsed ${translatedLines.size} lines")
              return@withContext Result.success(translatedLines)
            }
          }
        } catch (e: Exception) {
          if (attempt == maxRetries - 1) {
            return@withContext Result.failure(e)
          }
        }

        attempt++
        delay(1000L * attempt)
      }

      Result.failure(Exception("Max retries exceeded"))
    }

  private fun buildRequestBody(
    text: String,
    targetLanguage: String,
    model: String,
    mode: String,
    lineCount: Int,
  ): String {
    val userPrompt =
      TranslationPromptUtils.buildUserPrompt(
        text = text,
        targetLanguage = targetLanguage,
        mode = mode,
        lineCount = lineCount,
      )
    val messages =
      JSONArray()
        .put(
          JSONObject().apply {
            put("role", "user")
            put("content", userPrompt)
          }
        )
    return JSONObject()
      .apply {
        put("model", model.ifBlank { DEFAULT_MODEL })
        put("messages", messages)
        put("temperature", 0.3)
        put("max_tokens", lineCount * 100)
      }
      .toString()
  }

  private fun buildRequest(apiKey: String, payload: String): Request =
    Request.Builder()
      .url(ENDPOINT_URL)
      .apply {
        if (apiKey.isNotBlank()) {
          addHeader("Authorization", "Bearer ${apiKey.trim()}")
        }
      }
      .addHeader("Content-Type", "application/json")
      .post(payload.toRequestBody(TranslationPromptUtils.JSON_MEDIA_TYPE))
      .build()

  private fun extractContent(responseBody: String): String? =
    JSONObject(responseBody)
      .optJSONArray("choices")
      ?.takeIf { it.length() > 0 }
      ?.getJSONObject(0)
      ?.optJSONObject("message")
      ?.optString("content")
      ?.trim()
      ?.takeIf { it.isNotBlank() }
}
