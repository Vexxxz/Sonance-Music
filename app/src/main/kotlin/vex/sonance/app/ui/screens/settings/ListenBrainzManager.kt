package vex.sonance.app.ui.screens.settings

import android.content.Context
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import timber.log.Timber

/** Submits now-playing and completed listen events to the ListenBrainz API. */
object ListenBrainzManager {
  private const val LOG_TAG = "ListenBrainzManager"
  private const val SUBMIT_LISTENS_URL = "https://api.listenbrainz.org/1/submit-listens"
  private const val CLIENT_NAME = "Sonance"
  private const val CLIENT_VERSION = "5.2.89"
  private const val USER_AGENT = "Sonance/5.2.89"
  private const val MIN_VALID_EPOCH_SECONDS = 1_033_430_400L

  private val JSON_MEDIA_TYPE = "application/json".toMediaType()
  private val started = AtomicBoolean(false)
  private val httpClient = OkHttpClient()

  private val _lastSubmitTime = MutableStateFlow<Long?>(null)
  val lastSubmitTimeFlow = _lastSubmitTime.asStateFlow()

  suspend fun submitPlayingNow(
    context: Context,
    token: String,
    title: String,
    artistNames: String,
    releaseName: String,
    durationMs: Long,
    positionMs: Long,
  ): Boolean {
    if (token.isBlank() || title.isBlank()) return false
    val trackMetadata =
      buildTrackMetadataJson(
        title = title,
        artistNames = artistNames,
        releaseName = releaseName,
        additionalInfoJson =
          "\"duration_ms\":$durationMs,\"position_ms\":$positionMs,\"submission_client\":\"$CLIENT_NAME\",\"submission_client_version\":\"$CLIENT_VERSION\"",
      )
    val payloadJson = "{\"listen_type\":\"playing_now\",\"payload\":[{$trackMetadata}]}"
    return postListenPayload(
      token = token,
      bodyJson = payloadJson,
      eventLabel = "playing_now",
      title = title,
    )
  }

  suspend fun submitFinished(
    context: Context,
    token: String,
    title: String,
    artistNames: String,
    releaseName: String,
    durationMs: Long,
    startMs: Long,
    endMs: Long,
  ): Boolean {
    if (token.isBlank() || title.isBlank()) return false
    var listenedAtSec = startMs / 1000L
    if (listenedAtSec < MIN_VALID_EPOCH_SECONDS) {
      Timber.tag(LOG_TAG)
        .w("listened_at %s looks too small, replacing with current epoch seconds", listenedAtSec)
      listenedAtSec = System.currentTimeMillis() / 1000L
    }
    val trackMetadata =
      buildTrackMetadataJson(
        title = title,
        artistNames = artistNames,
        releaseName = releaseName,
        additionalInfoJson =
          "\"duration_ms\":$durationMs,\"start_ms\":$startMs,\"end_ms\":$endMs,\"submission_client\":\"$CLIENT_NAME\",\"submission_client_version\":\"$CLIENT_VERSION\"",
      )
    val payloadJson =
      "{\"listen_type\":\"single\",\"payload\":[{\"listened_at\":$listenedAtSec,$trackMetadata}]}"
    return postListenPayload(
      token = token,
      bodyJson = payloadJson,
      eventLabel = "finished listen",
      title = title,
    )
  }

  fun isRunning(): Boolean = started.get()

  private suspend fun postListenPayload(
    token: String,
    bodyJson: String,
    eventLabel: String,
    title: String,
  ): Boolean =
    withContext(Dispatchers.IO) {
      try {
        Timber.tag(LOG_TAG).d("%s JSON: %s", eventLabel, bodyJson)
        val request =
          Request.Builder()
            .url(SUBMIT_LISTENS_URL)
            .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
            .addHeader("Content-Type", "application/json")
            .addHeader("Authorization", "Token $token")
            .addHeader("User-Agent", USER_AGENT)
            .build()

        httpClient.newCall(request).execute().use { response ->
          if (response.isSuccessful) {
            _lastSubmitTime.value = System.currentTimeMillis()
            Timber.tag(LOG_TAG).d("%s submitted for %s", eventLabel, title)
            true
          } else {
            val responseBody = runCatching {
              response.body?.string().orEmpty()
            }
              .getOrDefault("<unable to read>")
            Timber.tag(LOG_TAG)
              .w("%s submit failed: %s - %s", eventLabel, response.code, responseBody)
            false
          }
        }
      } catch (ex: Exception) {
        Timber.tag(LOG_TAG).e(ex, "%s failed", eventLabel)
        false
      }
    }

  private fun buildTrackMetadataJson(
    title: String,
    artistNames: String,
    releaseName: String,
    additionalInfoJson: String,
  ): String {
    val releaseField =
      if (releaseName.isBlank()) "" else "\"release_name\":\"${escapeJson(releaseName)}\","
    return "\"track_metadata\":{\"artist_name\":\"${escapeJson(artistNames)}\"," +
      "\"track_name\":\"${escapeJson(title)}\",$releaseField" +
      "\"additional_info\":{$additionalInfoJson}}"
  }

  private fun escapeJson(value: String): String =
    value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
}
