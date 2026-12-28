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

/** Client for translating lyrics via the DeepL v2 REST API. */
object DeepLService {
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
    formality: String = "default",
    maxRetries: Int = 3,
    onLog: ((String) -> Unit)? = null,
  ): Result<List<String>> =
    withContext(Dispatchers.IO) {
      onLog?.invoke("Starting DeepL translation...")
      if (text.isBlank()) {
        return@withContext Result.failure(Exception("Input text is empty"))
      }

      val lines = text.lines()
      val endpointUrl = resolveEndpointUrl(apiKey)
      val deeplLangCode = mapLanguageCode(targetLanguage)
      val payload = buildRequestBody(lines, deeplLangCode, formality)

      var attempt = 0
      while (attempt < maxRetries) {
        var shouldRetry = false
        try {
          val request =
            Request.Builder()
              .url(endpointUrl)
              .addHeader("Authorization", "DeepL-Auth-Key ${apiKey.trim()}")
              .addHeader("Content-Type", "application/json")
              .post(payload.toRequestBody(TranslationPromptUtils.JSON_MEDIA_TYPE))
              .build()

          onLog?.invoke("Calling DeepL API (Attempt ${attempt + 1})...")
          client.newCall(request).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
              if (response.code >= 500) {
                shouldRetry = true
                return@use
              }
              val errorMsg =
                TranslationPromptUtils.extractErrorMessage(
                  responseBody = responseBody,
                  statusCode = response.code,
                  statusMessage = response.message,
                  checkTopLevelMessage = true,
                )
              return@withContext Result.failure(Exception("Translation failed: $errorMsg"))
            }

            val translated = parseTranslations(responseBody)
            if (translated != null) {
              if (translated.size == lines.size) {
                onLog?.invoke("Successfully parsed ${translated.size} lines")
              }
              return@withContext Result.success(
                TranslationPromptUtils.normalizeLineCount(translated, lines.size)
              )
            }
          }
        } catch (e: Exception) {
          if (attempt == maxRetries - 1) {
            return@withContext Result.failure(e)
          }
          shouldRetry = true
        }

        if (shouldRetry || attempt < maxRetries) {
          attempt++
          delay(1000L * attempt)
        }
      }

      Result.failure(Exception("Max retries exceeded"))
    }

  suspend fun testConnection(apiKey: String): Result<String> =
    withContext(Dispatchers.IO) {
      if (apiKey.isBlank()) {
        return@withContext Result.failure(Exception("DeepL API key is required"))
      }
      val result = translate(text = "Hello", targetLanguage = "EN", apiKey = apiKey)
      if (result.isSuccess) {
        Result.success("DeepL connection successful!")
      } else {
        Result.failure(result.exceptionOrNull() ?: Exception("DeepL translation failed"))
      }
    }

  private fun resolveEndpointUrl(apiKey: String): String =
    if (apiKey.endsWith(":fx")) "https://api-free.deepl.com/v2/translate"
    else "https://api.deepl.com/v2/translate"

  private fun mapLanguageCode(targetLanguage: String): String =
    when (targetLanguage.lowercase()) {
      "zh",
      "zh-cn",
      "zh-hans",
      "zh-tw",
      "zh-hant" -> "ZH"
      "en",
      "en-us" -> "EN-US"
      "en-gb" -> "EN-GB"
      "pt",
      "pt-pt" -> "PT-PT"
      "pt-br" -> "PT-BR"
      else -> targetLanguage.uppercase().take(2)
    }

  private fun buildRequestBody(
    lines: List<String>,
    deeplLangCode: String,
    formality: String,
  ): String =
    JSONObject()
      .apply {
        put("text", JSONArray().apply { lines.forEach(::put) })
        put("target_lang", deeplLangCode)
        if (formality != "default") {
          put("formality", formality)
        }
        put("preserve_formatting", true)
      }
      .toString()

  private fun parseTranslations(responseBody: String): List<String>? {
    val translations = JSONObject(responseBody).optJSONArray("translations") ?: return null
    if (translations.length() == 0) return null
    return (0 until translations.length()).map { i ->
      translations.getJSONObject(i).optString("text", "")
    }
  }
}
