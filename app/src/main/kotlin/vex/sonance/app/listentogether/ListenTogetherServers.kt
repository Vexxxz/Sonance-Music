package vex.sonance.app.listentogether

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request

@Serializable
data class ListenTogetherServer(
  val name: String,
  val url: String,
  val location: String,
  val operator: String,
)

/** Provides available Listen Together relay servers with remote config refresh. */
object ListenTogetherServers {
  private const val SERVER_JSON_URL =
    "https://raw.githubusercontent.com/Vexxxz/Sonance/refs/heads/main/app/server.json"
  private const val FALLBACK_NAME = "Hugging Face Sync"
  private const val FALLBACK_URL = "wss://devilmi-vivi-music-listen-together.hf.space"
  private const val FALLBACK_REGION = "Global - VIVIDH"

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val _servers =
    MutableStateFlow(
      listOf(
        ListenTogetherServer(
          name = "Metrolist Server",
          url = "wss://metroserverx.meowery.eu/ws",
          location = "Poland",
          operator = "Metrolist",
        )
      )
    )

  val serversFlow: StateFlow<List<ListenTogetherServer>> = _servers

  val servers: List<ListenTogetherServer>
    get() = _servers.value

  init {
    refreshRemoteServer()
  }

  private fun refreshRemoteServer() {
    scope.launch {
      runCatching {
        val client = OkHttpClient()
        val request = Request.Builder().url(SERVER_JSON_URL).build()
        client.newCall(request).execute().use { response ->
          val jsonString = response.body?.string() ?: return@use
          val jsonObject = Json.parseToJsonElement(jsonString).jsonObject
          val name = jsonObject["name"]?.jsonPrimitive?.content ?: FALLBACK_NAME
          val url = jsonObject["serverUrl"]?.jsonPrimitive?.content ?: FALLBACK_URL
          val region = jsonObject["region"]?.jsonPrimitive?.content ?: FALLBACK_REGION
          _servers.value =
            listOf(ListenTogetherServer(name = name, url = url, location = region, operator = ""))
        }
      }
    }
  }

  val defaultServerUrl: String
    get() = servers.first().url

  fun findByUrl(url: String): ListenTogetherServer? = servers.firstOrNull { it.url == url }
}
