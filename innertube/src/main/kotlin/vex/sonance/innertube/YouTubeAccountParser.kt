package vex.sonance.innertube

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import vex.sonance.innertube.models.AccountInfo
import vex.sonance.innertube.models.YouTubeAccountEntry
import vex.sonance.innertube.models.response.AccountMenuResponse
import vex.sonance.innertube.utils.sanitizeDataSyncId

/** Parses active account info and account-switcher entries from InnerTube responses. */
internal object YouTubeAccountParser {
  private val accountJson = Json { ignoreUnknownKeys = true }

  fun parseAccountInfo(rawBody: String): AccountInfo =
    runCatching {
      accountJson
        .decodeFromString<AccountMenuResponse>(rawBody)
        .actions[0]
        .openPopupAction
        .popup
        .multiPageMenuRenderer
        .header
        ?.activeAccountHeaderRenderer
        ?.toAccountInfo()
    }
      .getOrNull()
      ?: accountJson.parseToJsonElement(rawBody).jsonObject.parseAccountInfoFallback()
      ?: throw IllegalStateException("Active account details unavailable")

  fun parseAccountsList(rawBody: String): List<YouTubeAccountEntry> {
    val root = accountJson.parseToJsonElement(rawBody).jsonObject
    val accounts = buildList { collectAccountEntries(root, this) }
    return accounts.distinctBy { account ->
      account.pageId?.takeIf(String::isNotBlank)
        ?: account.dataSyncId?.takeIf(String::isNotBlank)
        ?: account.signinUrl?.takeIf(String::isNotBlank)
        ?: account.channelHandle?.takeIf(String::isNotBlank)
        ?: account.name
    }
  }

  private fun JsonObject.parseAccountInfoFallback(): AccountInfo? {
    val header = findObject("activeAccountHeaderRenderer") ?: return null
    val name = header.textFromRuns("accountName") ?: return null
    return AccountInfo(
      name = name,
      email = header.textFromRuns("email"),
      channelHandle = header.textFromRuns("channelHandle"),
      thumbnailUrl = header.accountThumbnailUrl(),
    )
  }

  private fun JsonElement.findObject(key: String): JsonObject? =
    when (this) {
      is JsonObject ->
        (this[key] as? JsonObject) ?: values.firstNotNullOfOrNull { it.findObject(key) }
      is JsonArray -> firstNotNullOfOrNull { it.findObject(key) }
      else -> null
    }

  private fun collectAccountEntries(
    element: JsonElement,
    accounts: MutableList<YouTubeAccountEntry>,
  ) {
    when (element) {
      is JsonObject -> {
        val renderer =
          element["accountItem"] as? JsonObject ?: element["accountItemRenderer"] as? JsonObject
        renderer?.toYouTubeAccountEntry()?.let(accounts::add)
        element.values.forEach { collectAccountEntries(it, accounts) }
      }
      is JsonArray -> element.forEach { collectAccountEntries(it, accounts) }
      else -> Unit
    }
  }

  private fun JsonObject.toYouTubeAccountEntry(): YouTubeAccountEntry? {
    val name =
      textFromRuns("accountName")
        ?: textFromRuns("channelHandle")
        ?: textFromRuns("accountByline")
        ?: return null
    val endpoint = findObject("selectActiveIdentityEndpoint")
    return YouTubeAccountEntry(
      name = name,
      byline = textFromRuns("accountByline"),
      channelHandle = textFromRuns("channelHandle"),
      thumbnailUrl = accountThumbnailUrl(),
      isSelected = (this["isSelected"] as? JsonPrimitive)?.contentOrNull?.toBoolean() ?: false,
      signinUrl = endpoint?.tokenValue("accountSigninToken", "signinUrl"),
      pageId = endpoint?.tokenValue("pageIdToken", "pageId"),
      dataSyncId =
        endpoint?.tokenValue("datasyncIdToken", "datasyncIdToken")?.let(::sanitizeDataSyncId),
    )
  }

  private fun JsonObject.textFromRuns(key: String): String? {
    val text = this[key] as? JsonObject ?: return null
    return (text["runs"] as? JsonArray)
      ?.mapNotNull { ((it as? JsonObject)?.get("text") as? JsonPrimitive)?.contentOrNull }
      ?.joinToString("")
      ?.takeIf(String::isNotBlank)
      ?: (text["simpleText"] as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank)
  }

  private fun JsonObject.accountThumbnailUrl(): String? =
    ((this["accountPhoto"] as? JsonObject)?.get("thumbnails") as? JsonArray)?.lastOrNull()?.let {
      ((it as? JsonObject)?.get("url") as? JsonPrimitive)?.contentOrNull
    }

  private fun JsonObject.tokenValue(tokenKey: String, valueKey: String): String? =
    (this["supportedTokens"] as? JsonArray)?.firstNotNullOfOrNull { token ->
      (((token as? JsonObject)?.get(tokenKey) as? JsonObject)?.get(valueKey) as? JsonPrimitive)
        ?.contentOrNull
    }
}
