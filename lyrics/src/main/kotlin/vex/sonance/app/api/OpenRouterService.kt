package vex.sonance.app.api

import java.net.URI
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/**
 * Client for non-streaming lyrics translation via OpenRouter, OpenAI-compatible, or Anthropic APIs.
 */
object OpenRouterService {
  private const val DEFAULT_ENDPOINT_URL = "https://openrouter.ai/api/v1/chat/completions"
  private const val ANTHROPIC_VERSION = "2023-06-01"

  private val client =
    OkHttpClient.Builder()
      .connectTimeout(30, TimeUnit.SECONDS)
      .readTimeout(90, TimeUnit.SECONDS)
      .writeTimeout(30, TimeUnit.SECONDS)
      .build()

  private fun isAnthropic(url: String): Boolean =
    url.contains("api.anthropic.com", ignoreCase = true) &&
      url.contains("/messages", ignoreCase = true)

  /**
   * Builds a chat request for either the OpenAI-compatible format or Anthropic's native Messages
   * API.
   */
  private fun buildChatRequest(
    url: String,
    apiKey: String,
    model: String,
    system: String?,
    user: String,
    maxTokens: Int,
    temperature: Double?,
  ): Request {
    val anthropic = isAnthropic(url)
    val body =
      JSONObject().apply {
        if (model.isNotBlank()) put("model", model)
        if (anthropic) {
          if (!system.isNullOrBlank()) put("system", system)
          put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", user)))
        } else {
          val messages = JSONArray()
          if (!system.isNullOrBlank()) {
            messages.put(JSONObject().put("role", "system").put("content", system))
          }
          messages.put(JSONObject().put("role", "user").put("content", user))
          put("messages", messages)
        }
        if (temperature != null) put("temperature", temperature)
        put("max_tokens", maxTokens)
      }

    return Request.Builder()
      .url(url)
      .apply {
        if (apiKey.isNotBlank()) {
          if (anthropic) addHeader("x-api-key", apiKey.trim())
          else addHeader("Authorization", "Bearer ${apiKey.trim()}")
        }
        if (anthropic) {
          addHeader("anthropic-version", ANTHROPIC_VERSION)
        } else {
          addHeader("HTTP-Referer", "https://github.com/Vexxxz/Sonance")
          addHeader("X-Title", "Sonance")
        }
      }
      .addHeader("Content-Type", "application/json")
      .post(body.toString().toRequestBody(TranslationPromptUtils.JSON_MEDIA_TYPE))
      .build()
  }

  /** Extracts the assistant text from an OpenAI-style or Anthropic-style response. */
  private fun extractContent(responseBody: String): String? {
    val json = JSONObject(responseBody)
    json.optJSONArray("content")?.let { parts ->
      val text =
        (0 until parts.length())
          .mapNotNull { parts.optJSONObject(it)?.optString("text") }
          .joinToString("")
          .trim()
      if (text.isNotBlank()) return text
    }
    return json
      .optJSONArray("choices")
      ?.optJSONObject(0)
      ?.optJSONObject("message")
      ?.optString("content")
      ?.trim()
  }

  fun isUrlSafe(url: String): Boolean {
    if (url.isBlank()) return true
    val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase() ?: return false
    if (scheme != "https" && scheme != "http") return false
    val host = uri.host?.lowercase() ?: return false
    return host != "169.254.169.254" &&
      !host.startsWith("169.254.") &&
      host != "metadata.google.internal" &&
      host != "instance-data"
  }

  suspend fun translate(
    text: String,
    targetLanguage: String,
    apiKey: String,
    baseUrl: String,
    model: String,
    mode: String,
    maxRetries: Int = 3,
    sourceLanguage: String? = null,
    onLog: ((String) -> Unit)? = null,
  ): Result<List<String>> =
    withContext(Dispatchers.IO) {
      val effectiveUrl = baseUrl.ifBlank { DEFAULT_ENDPOINT_URL }
      if (!isUrlSafe(effectiveUrl)) {
        return@withContext Result.failure(
          SecurityException("Invalid or restricted endpoint destination")
        )
      }

      onLog?.invoke("Starting translation...")
      if (text.isBlank()) {
        return@withContext Result.failure(Exception("Input text is empty"))
      }

      val lineCount = text.lines().size
      val systemPrompt = TranslationPromptUtils.buildSystemPrompt(lineCount)
      val userPrompt =
        TranslationPromptUtils.buildUserPrompt(
          text = text,
          targetLanguage = targetLanguage,
          mode = mode,
          lineCount = lineCount,
        )

      var attempt = 0
      while (attempt < maxRetries) {
        try {
          val request =
            buildChatRequest(
              url = effectiveUrl,
              apiKey = apiKey,
              model = model,
              system = systemPrompt,
              user = userPrompt,
              maxTokens = lineCount * 100,
              temperature = 0.3,
            )

          onLog?.invoke("Calling OpenRouter API (Attempt ${attempt + 1})...")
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
            val translatedLines =
              content
                ?.takeIf { it.isNotBlank() }
                ?.let { TranslationPromptUtils.parseTranslationLines(it, lineCount) }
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

  suspend fun testConnection(baseUrl: String, apiKey: String, model: String): Result<String> =
    withContext(Dispatchers.IO) {
      val effectiveUrl = baseUrl.ifBlank { DEFAULT_ENDPOINT_URL }
      if (!isUrlSafe(effectiveUrl)) {
        return@withContext Result.failure(
          SecurityException("Invalid or restricted endpoint destination")
        )
      }

      runCatching {
        val request =
          buildChatRequest(
            url = effectiveUrl,
            apiKey = apiKey,
            model = model,
            system = null,
            user = "ping",
            maxTokens = 10,
            temperature = null,
          )

        client.newCall(request).execute().use { response ->
          val responseBody = response.body?.string().orEmpty()
          if (!response.isSuccessful) {
            val errorMsg =
              TranslationPromptUtils.extractErrorMessage(
                responseBody = responseBody,
                statusCode = response.code,
                statusMessage = response.message,
                checkTopLevelMessage = true,
              )
            throw Exception(errorMsg)
          }

          runCatching { extractContent(responseBody)?.takeIf { it.isNotBlank() } }.getOrNull()
            ?: "Connection OK"
        }
      }
    }
}
