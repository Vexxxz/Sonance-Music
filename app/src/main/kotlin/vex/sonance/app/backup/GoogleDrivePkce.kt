package vex.sonance.app.backup

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

internal data class OAuthCallbackResult(
  val code: String?,
  val state: String?,
  val error: String?,
)

/**
 * Pure JVM PKCE and OAuth URL helpers for Google Drive authorization without Play Services.
 */
object GoogleDrivePkce {
  const val AUTH_ENDPOINT = "https://accounts.google.com/o/oauth2/v2/auth"
  const val TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token"
  const val USERINFO_ENDPOINT = "https://www.googleapis.com/oauth2/v3/userinfo"
  const val DRIVE_FILES_ENDPOINT = "https://www.googleapis.com/drive/v3/files"
  const val DRIVE_UPLOAD_ENDPOINT = "https://www.googleapis.com/upload/drive/v3/files"
  const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
  const val SCOPE = "$DRIVE_APPDATA_SCOPE openid email profile"
  const val REDIRECT_PATH = "/oauth2redirect"

  private val secureRandom = SecureRandom()

  fun generateCodeVerifier(): String {
    val bytes = ByteArray(48)
    secureRandom.nextBytes(bytes)
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
  }

  fun generateCodeChallenge(codeVerifier: String): String {
    val digest =
      MessageDigest.getInstance("SHA-256")
        .digest(codeVerifier.toByteArray(StandardCharsets.US_ASCII))
    return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
  }

  fun generateStateToken(): String {
    val bytes = ByteArray(24)
    secureRandom.nextBytes(bytes)
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
  }

  fun customRedirectUriForScheme(scheme: String): String = "$scheme:$REDIRECT_PATH"

  fun loopbackRedirectUri(port: Int): String = "http://127.0.0.1:$port$REDIRECT_PATH"

  fun buildAuthorizationUrl(
    clientId: String,
    redirectUri: String,
    codeChallenge: String,
    state: String,
  ): String {
    val params =
      listOf(
        "client_id" to clientId.trim(),
        "redirect_uri" to redirectUri,
        "response_type" to "code",
        "scope" to SCOPE,
        "code_challenge" to codeChallenge,
        "code_challenge_method" to "S256",
        "access_type" to "offline",
        "prompt" to "consent select_account",
        "state" to state,
      )
    val encodedQuery =
      params.joinToString("&") { (key, value) ->
        "${urlEncode(key)}=${urlEncode(value)}"
      }
    return "$AUTH_ENDPOINT?$encodedQuery"
  }

  internal fun parseCallbackQuery(rawQuery: String?): OAuthCallbackResult {
    if (rawQuery.isNullOrBlank()) return OAuthCallbackResult(null, null, null)
    val map = mutableMapOf<String, String>()
    rawQuery.split('&').forEach { pair ->
      val idx = pair.indexOf('=')
      if (idx > 0) {
        val key = urlDecode(pair.substring(0, idx))
        val value = urlDecode(pair.substring(idx + 1))
        map[key] = value
      }
    }
    return OAuthCallbackResult(
      code = map["code"]?.takeIf(String::isNotBlank),
      state = map["state"]?.takeIf(String::isNotBlank),
      error = map["error"]?.takeIf(String::isNotBlank),
    )
  }

  internal fun extractQueryFromHttpRequestLine(requestLine: String?): String? {
    if (requestLine.isNullOrBlank()) return null
    val parts = requestLine.split(' ')
    if (parts.size < 2) return null
    val target = parts[1]
    val qIndex = target.indexOf('?')
    return if (qIndex >= 0 && qIndex < target.length - 1) target.substring(qIndex + 1) else null
  }

  internal fun hasDriveAppDataScope(grantedScopes: String?): Boolean {
    if (grantedScopes.isNullOrBlank()) return false
    return grantedScopes.trim().split(Regex("\\s+")).any { it == DRIVE_APPDATA_SCOPE }
  }

  internal fun isInsufficientScopeError(httpCode: Int, rawBody: String): Boolean {
    if (httpCode != 403) return false
    return rawBody.contains("insufficient", ignoreCase = true) ||
      rawBody.contains("scope", ignoreCase = true)
  }

  private fun urlEncode(value: String): String =
    URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")

  private fun urlDecode(value: String): String =
    runCatching { URLDecoder.decode(value, StandardCharsets.UTF_8.name()) }.getOrDefault(value)
}
