package vex.sonance.app.ai

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import vex.sonance.app.utils.dataStore

/** Persists a bounded log of AI actions in DataStore for diagnostics. */
object AiLogger {
  private const val MAX_LOG_ENTRIES = 50
  private val LogsKey = stringPreferencesKey("ai_action_logs")

  suspend fun log(context: Context, action: String, details: String) {
    try {
      val currentLogsStr = context.dataStore.data.map { it[LogsKey] ?: "[]" }.first()
      val logsArray = runCatching { JSONArray(currentLogsStr) }.getOrElse { JSONArray() }

      logsArray.put(
        JSONObject().apply {
          put("timestamp", System.currentTimeMillis())
          put("action", action)
          put("details", details)
        }
      )

      val boundedLogs = trimTrailingEntries(logsArray, MAX_LOG_ENTRIES)
      context.dataStore.edit { it[LogsKey] = boundedLogs.toString() }
    } catch (e: Exception) {
      Timber.w(e, "Failed to persist AI log entry")
    }
  }

  private fun trimTrailingEntries(source: JSONArray, maxEntries: Int): JSONArray {
    if (source.length() <= maxEntries) return source
    return JSONArray().apply {
      for (i in source.length() - maxEntries until source.length()) {
        put(source.get(i))
      }
    }
  }
}
