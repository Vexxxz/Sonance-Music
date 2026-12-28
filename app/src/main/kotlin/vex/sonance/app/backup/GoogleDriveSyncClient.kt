package vex.sonance.app.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import timber.log.Timber
import vex.sonance.app.BuildConfig

data class DriveBackupMetadata(
  val catName: String,
  val catLevel: Int,
  val catXp: Int,
  val deviceTimeMs: Long,
)

data class GoogleDriveBackupSummary(
  val fileId: String,
  val fileName: String,
  val modifiedTimeMs: Long,
  val sizeBytes: Long,
  val catName: String,
  val catLevel: Int,
  val catXp: Int,
)

sealed interface GoogleSignInLaunchResult {
  data object LaunchedExternalBrowser : GoogleSignInLaunchResult

  data class LoopbackWaiting(val port: Int) : GoogleSignInLaunchResult

  data class Error(val message: String) : GoogleSignInLaunchResult
}

/**
 * Pure REST + OAuth 2.0 PKCE client for backing up and restoring `sonance_auto_backup.backup`
 * inside Google Drive's private `appDataFolder` without Play Services dependencies.
 */
@Singleton
class GoogleDriveSyncClient
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val authStore: GoogleDriveAuthStore,
) {
  private val httpClient =
    OkHttpClient.Builder()
      .connectTimeout(20, TimeUnit.SECONDS)
      .readTimeout(60, TimeUnit.SECONDS)
      .writeTimeout(60, TimeUnit.SECONDS)
      .build()

  @Volatile private var activeLoopbackSocket: ServerSocket? = null
  private val tokenRefreshMutex = Mutex()

  fun isDriveRedirectUri(uri: Uri?): Boolean {
    if (uri == null) return false
    val scheme = uri.scheme?.lowercase() ?: return false
    val configuredScheme = BuildConfig.GOOGLE_DRIVE_REDIRECT_SCHEME.lowercase()
    return BuildConfig.GOOGLE_DRIVE_CLIENT_ID.isNotBlank() && scheme == configuredScheme
  }

  /**
   * Starts Google OAuth PKCE flow in the system browser. If the active Client ID comes from
   * `BuildConfig`, uses the manifest custom URI scheme; otherwise spins up a localhost loopback
   * receiver compatible with Desktop OAuth Client IDs pasted at runtime.
   */
  suspend fun launchSignIn(
    activityContext: Context,
    clientIdOverride: String? = null,
    onLoopbackCallback: suspend (Result<GoogleDriveBackupSummary?>) -> Unit = {},
  ): GoogleSignInLaunchResult {
    val clientId = clientIdOverride?.trim()?.takeIf { it.isNotBlank() } ?: authStore.effectiveClientId()
    if (clientId.isBlank()) {
      return GoogleSignInLaunchResult.Error("Google Client ID belum diisi")
    }

    val verifier = GoogleDrivePkce.generateCodeVerifier()
    val challenge = GoogleDrivePkce.generateCodeChallenge(verifier)
    val state = GoogleDrivePkce.generateStateToken()

    val usesManifestScheme =
      BuildConfig.GOOGLE_DRIVE_CLIENT_ID.isNotBlank() &&
        clientId == BuildConfig.GOOGLE_DRIVE_CLIENT_ID.trim()

    if (usesManifestScheme) {
      val redirectUri =
        GoogleDrivePkce.customRedirectUriForScheme(BuildConfig.GOOGLE_DRIVE_REDIRECT_SCHEME)
      authStore.savePendingAuth(GoogleDrivePendingAuth(clientId, verifier, state, redirectUri))
      val authUrl = GoogleDrivePkce.buildAuthorizationUrl(clientId, redirectUri, challenge, state)
      openBrowser(activityContext, authUrl)
      return GoogleSignInLaunchResult.LaunchedExternalBrowser
    }

    closeActiveLoopbackSocket()
    val serverSocket =
      withContext(Dispatchers.IO) {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).apply { soTimeout = 180_000 }
      }
    activeLoopbackSocket = serverSocket
    val port = serverSocket.localPort
    val redirectUri = GoogleDrivePkce.loopbackRedirectUri(port)
    authStore.savePendingAuth(GoogleDrivePendingAuth(clientId, verifier, state, redirectUri))
    val authUrl = GoogleDrivePkce.buildAuthorizationUrl(clientId, redirectUri, challenge, state)
    openBrowser(activityContext, authUrl)

    withContext(Dispatchers.IO) {
      val result = awaitLoopbackAndExchange(serverSocket)
      withContext(Dispatchers.Main) { onLoopbackCallback(result) }
    }
    return GoogleSignInLaunchResult.LoopbackWaiting(port)
  }

  private fun openBrowser(activityContext: Context, url: String) {
    val browserIntent =
      Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        if (activityContext === context) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    activityContext.startActivity(browserIntent)
  }

  private fun closeActiveLoopbackSocket() {
    runCatching { activeLoopbackSocket?.close() }
    activeLoopbackSocket = null
  }

  private suspend fun awaitLoopbackAndExchange(
    serverSocket: ServerSocket
  ): Result<GoogleDriveBackupSummary?> =
    try {
      serverSocket.use { listener ->
        listener.accept().use { clientSocket ->
          clientSocket.soTimeout = 5_000
          val reader = BufferedReader(InputStreamReader(clientSocket.getInputStream()))
          val requestLine = reader.readLine()
          val rawQuery = GoogleDrivePkce.extractQueryFromHttpRequestLine(requestLine)
          val parsed = GoogleDrivePkce.parseCallbackQuery(rawQuery)

          val html =
            if (parsed.error != null || parsed.code.isNullOrBlank()) {
              buildBrowserReturnHtml(
                title = "Login Google dibatalkan",
                subtitle = "Kamu bisa menutup tab ini dan kembali ke Sonance.",
              )
            } else {
              buildBrowserReturnHtml(
                title = "Login Google berhasil",
                subtitle = "Kembali ke Sonance untuk melanjutkan sinkronisasi cadangan.",
              )
            }
          val response =
            "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${html.toByteArray(StandardCharsets.UTF_8).size}\r\nConnection: close\r\n\r\n$html"
          clientSocket.getOutputStream().write(response.toByteArray(StandardCharsets.UTF_8))
          clientSocket.getOutputStream().flush()

          completeAuthorization(parsed.code, parsed.state, parsed.error)
        }
      }
    } catch (e: SocketTimeoutException) {
      authStore.clearPendingAuth()
      Result.failure(IllegalStateException("Waktu login Google habis", e))
    } catch (e: Exception) {
      authStore.clearPendingAuth()
      Result.failure(e)
    } finally {
      if (activeLoopbackSocket === serverSocket) {
        activeLoopbackSocket = null
      }
    }

  suspend fun handleRedirectUri(uri: Uri): Result<GoogleDriveBackupSummary?> =
    withContext(Dispatchers.IO) {
      val parsed = GoogleDrivePkce.parseCallbackQuery(uri.encodedQuery)
      completeAuthorization(parsed.code, parsed.state, parsed.error)
    }

  private suspend fun completeAuthorization(
    code: String?,
    returnedState: String?,
    oauthError: String?,
  ): Result<GoogleDriveBackupSummary?> =
    withContext(Dispatchers.IO) {
      val pending =
        authStore.consumePendingAuth()
          ?: return@withContext Result.failure(
            IllegalStateException("Sesi login Google tidak ditemukan")
          )

      if (!oauthError.isNullOrBlank()) {
        return@withContext Result.failure(IllegalStateException("OAuth ditolak: $oauthError"))
      }
      if (returnedState != pending.state) {
        return@withContext Result.failure(IllegalStateException("State OAuth tidak cocok"))
      }
      if (code.isNullOrBlank()) {
        return@withContext Result.failure(IllegalStateException("Kode otorisasi Google kosong"))
      }

      runCatching {
        val body =
          FormBody.Builder()
            .add("client_id", pending.clientId)
            .add("code", code)
            .add("code_verifier", pending.codeVerifier)
            .add("grant_type", "authorization_code")
            .add("redirect_uri", pending.redirectUri)
            .build()

        val tokenReq = Request.Builder().url(GoogleDrivePkce.TOKEN_ENDPOINT).post(body).build()
        val tokenJson =
          httpClient.newCall(tokenReq).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
              error("Token exchange gagal (${resp.code}): ${extractErrorSummary(raw)}")
            }
            JSONObject(raw)
          }

        val accessToken = tokenJson.getString("access_token")
        val refreshToken = tokenJson.optString("refresh_token").takeIf { it.isNotBlank() }
        val expiresIn = tokenJson.optLong("expires_in", 3600L)
        val grantedScopes = tokenJson.optString("scope")
        if (grantedScopes.isNotBlank() && !GoogleDrivePkce.hasDriveAppDataScope(grantedScopes)) {
          authStore.signOut()
          error(
            "Izin Google Drive belum dicentang saat login (scope diterima: $grantedScopes). Login ulang lalu pastikan kotak izin Google Drive dicentang sebelum Lanjutkan."
          )
        }

        val userInfo = fetchUserInfo(accessToken)
        authStore.saveSignedInTokens(
          accessToken = accessToken,
          refreshToken = refreshToken,
          expiresInSeconds = expiresIn,
          email = userInfo.first,
          name = userInfo.second,
        )

        val remoteResult = inspectRemoteBackup()
        remoteResult.exceptionOrNull()?.let { failure ->
          val msg = failure.message.orEmpty()
          if (msg.contains("403") || msg.contains("izin Google Drive", ignoreCase = true)) {
            authStore.signOut()
            throw failure
          }
        }
        val remote = remoteResult.getOrNull()
        if (remote != null) {
          authStore.recordRemoteMetadata(
            fileId = remote.fileId,
            modifiedMs = remote.modifiedTimeMs,
            catName = remote.catName,
            catLevel = remote.catLevel,
            catXp = remote.catXp,
            syncedNow = false,
          )
        }
        remote
      }
    }

  private fun fetchUserInfo(accessToken: String): Pair<String?, String?> =
    runCatching {
      val req =
        Request.Builder()
          .url(GoogleDrivePkce.USERINFO_ENDPOINT)
          .header("Authorization", "Bearer $accessToken")
          .build()
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@use null to null
        val obj = JSONObject(resp.body?.string().orEmpty())
        val email = obj.optString("email").takeIf { it.isNotBlank() }
        val name = obj.optString("name").takeIf { it.isNotBlank() }
        email to name
      }
    }
      .getOrDefault(null to null)

  suspend fun inspectRemoteBackup(): Result<GoogleDriveBackupSummary?> =
    withContext(Dispatchers.IO) {
      executeAuthorized { accessToken ->
        val query = "name='${AutoBackupManager.AUTO_BACKUP_FILENAME}' and trashed=false"
        val url =
          Uri.parse(GoogleDrivePkce.DRIVE_FILES_ENDPOINT)
            .buildUpon()
            .appendQueryParameter("spaces", "appDataFolder")
            .appendQueryParameter("q", query)
            .appendQueryParameter("orderBy", "modifiedTime desc")
            .appendQueryParameter("pageSize", "1")
            .appendQueryParameter("fields", "files(id,name,modifiedTime,size,appProperties)")
            .build()
            .toString()

        val req = Request.Builder().url(url).header("Authorization", "Bearer $accessToken").build()
        httpClient.newCall(req).execute().use { resp ->
          if (resp.code == 401) throw UnauthorizedTokenException()
          val raw = resp.body?.string().orEmpty()
          if (!resp.isSuccessful) {
            if (GoogleDrivePkce.isInsufficientScopeError(resp.code, raw)) {
              authStore.markNeedsReauth()
              error(
                "Drive list gagal (403): Izin Google Drive belum dicentang saat login. Hubungkan ulang dan centang izin Google Drive."
              )
            }
            error("Drive list gagal (${resp.code}): ${extractErrorSummary(raw)}")
          }
          val files = JSONObject(raw).optJSONArray("files")
          if (files == null || files.length() == 0) return@executeAuthorized null
          parseDriveFileSummary(files.getJSONObject(0))
        }
      }
    }

  suspend fun uploadBackupArchive(
    archiveFile: File,
    metadata: DriveBackupMetadata,
  ): Result<GoogleDriveBackupSummary> =
    withContext(Dispatchers.IO) {
      executeAuthorized { accessToken ->
        var existingId =
          authStore.remoteFileId().takeIf { it.isNotBlank() }
            ?: runCatching { queryExistingFileId(accessToken) }.getOrNull()

        var summary = executeUploadAttempt(accessToken, existingId, archiveFile, metadata)
        if (summary == null && !existingId.isNullOrBlank()) {
          // Existing remote file was removed externally (404); clear cached id and recreate it.
          authStore.clearRemoteFileId()
          existingId = null
          summary = executeUploadAttempt(accessToken, null, archiveFile, metadata)
        }
        val resolvedSummary =
          summary ?: error("Upload Drive gagal: file tujuan tidak ditemukan")

        authStore.recordRemoteMetadata(
          fileId = resolvedSummary.fileId,
          modifiedMs = resolvedSummary.modifiedTimeMs,
          catName = resolvedSummary.catName,
          catLevel = resolvedSummary.catLevel,
          catXp = resolvedSummary.catXp,
          syncedNow = true,
        )
        resolvedSummary
      }
    }

  private fun executeUploadAttempt(
    accessToken: String,
    existingId: String?,
    archiveFile: File,
    metadata: DriveBackupMetadata,
  ): GoogleDriveBackupSummary? {
    val metaJson =
      JSONObject().apply {
        put("name", AutoBackupManager.AUTO_BACKUP_FILENAME)
        if (existingId.isNullOrBlank()) {
          put("parents", org.json.JSONArray().put("appDataFolder"))
        }
        put(
          "appProperties",
          JSONObject().apply {
            put("catName", metadata.catName)
            put("catLevel", metadata.catLevel.toString())
            put("catXp", metadata.catXp.toString())
            put("deviceTimeMs", metadata.deviceTimeMs.toString())
          },
        )
      }

    val multipart =
      MultipartBody.Builder()
        .setType("multipart/related".toMediaType())
        .addPart(
          metaJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        )
        .addPart(archiveFile.asRequestBody("application/octet-stream".toMediaType()))
        .build()

    val baseUploadUrl =
      if (existingId.isNullOrBlank()) {
        GoogleDrivePkce.DRIVE_UPLOAD_ENDPOINT
      } else {
        "${GoogleDrivePkce.DRIVE_UPLOAD_ENDPOINT}/$existingId"
      }
    val uploadUrl =
      Uri.parse(baseUploadUrl)
        .buildUpon()
        .appendQueryParameter("uploadType", "multipart")
        .appendQueryParameter("fields", "id,name,modifiedTime,size,appProperties")
        .build()
        .toString()

    val reqBuilder =
      Request.Builder().url(uploadUrl).header("Authorization", "Bearer $accessToken")
    val req =
      if (existingId.isNullOrBlank()) reqBuilder.post(multipart).build()
      else reqBuilder.patch(multipart).build()

    return httpClient.newCall(req).execute().use { resp ->
      if (resp.code == 401) throw UnauthorizedTokenException()
      if (resp.code == 404 && !existingId.isNullOrBlank()) return@use null
      val raw = resp.body?.string().orEmpty()
      if (!resp.isSuccessful) {
        if (GoogleDrivePkce.isInsufficientScopeError(resp.code, raw)) {
          authStore.markNeedsReauth()
          error(
            "Upload Drive gagal (403): Izin Google Drive belum aktif. Hubungkan ulang dan centang izin Google Drive."
          )
        }
        error("Upload Drive gagal (${resp.code}): ${extractErrorSummary(raw)}")
      }
      parseDriveFileSummary(JSONObject(raw))
    }
  }

  suspend fun downloadBackupArchive(fileId: String, destFile: File): Result<File> =
    withContext(Dispatchers.IO) {
      executeAuthorized { accessToken ->
        val url =
          Uri.parse("${GoogleDrivePkce.DRIVE_FILES_ENDPOINT}/$fileId")
            .buildUpon()
            .appendQueryParameter("alt", "media")
            .build()
            .toString()
        val req = Request.Builder().url(url).header("Authorization", "Bearer $accessToken").build()
        httpClient.newCall(req).execute().use { resp ->
          if (resp.code == 401) throw UnauthorizedTokenException()
          if (!resp.isSuccessful) {
            val raw = runCatching { resp.body?.string().orEmpty() }.getOrDefault("")
            if (GoogleDrivePkce.isInsufficientScopeError(resp.code, raw)) {
              authStore.markNeedsReauth()
              error(
                "Download Drive gagal (403): Izin Google Drive belum aktif. Hubungkan ulang dan centang izin Google Drive."
              )
            }
            error("Download Drive gagal (${resp.code})")
          }
          val body = resp.body ?: error("Respons Drive kosong")
          body.byteStream().use { input ->
            destFile.outputStream().use { output -> input.copyTo(output) }
          }
        }
        val header = ByteArray(2)
        if (destFile.length() < 4L) error("File cadangan terlalu kecil")
        destFile.inputStream().use { input -> input.read(header) }
        if (header[0] != 0x50.toByte() || header[1] != 0x4B.toByte()) {
          error("File cadangan dari Drive bukan arsip ZIP yang valid")
        }
        destFile
      }
    }

  private fun queryExistingFileId(accessToken: String): String? {
    val query = "name='${AutoBackupManager.AUTO_BACKUP_FILENAME}' and trashed=false"
    val url =
      Uri.parse(GoogleDrivePkce.DRIVE_FILES_ENDPOINT)
        .buildUpon()
        .appendQueryParameter("spaces", "appDataFolder")
        .appendQueryParameter("q", query)
        .appendQueryParameter("orderBy", "modifiedTime desc")
        .appendQueryParameter("pageSize", "1")
        .appendQueryParameter("fields", "files(id)")
        .build()
        .toString()
    val req = Request.Builder().url(url).header("Authorization", "Bearer $accessToken").build()
    return httpClient.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) return@use null
      val files = JSONObject(resp.body?.string().orEmpty()).optJSONArray("files") ?: return@use null
      if (files.length() == 0) null else files.getJSONObject(0).optString("id").takeIf { it.isNotBlank() }
    }
  }

  private suspend fun <T> executeAuthorized(block: suspend (accessToken: String) -> T): Result<T> =
    runCatching {
      val token = ensureValidAccessToken(forceRefresh = false)
      try {
        block(token)
      } catch (_: UnauthorizedTokenException) {
        val refreshed = ensureValidAccessToken(forceRefresh = true)
        block(refreshed)
      }
    }

  private suspend fun ensureValidAccessToken(forceRefresh: Boolean): String =
    tokenRefreshMutex.withLock {
      val currentAccess = authStore.accessToken()
      val expiresAt = authStore.expiresAtEpochMs()
      if (
        !forceRefresh &&
          currentAccess.isNotBlank() &&
          System.currentTimeMillis() + 60_000L < expiresAt
      ) {
        return@withLock currentAccess
      }

      val refreshToken = authStore.refreshToken()
      val clientId = authStore.effectiveClientId()
      if (refreshToken.isBlank() || clientId.isBlank()) {
        authStore.markNeedsReauth()
        error("Sesi Google berakhir, silakan login ulang")
      }

      val form =
        FormBody.Builder()
          .add("client_id", clientId)
          .add("refresh_token", refreshToken)
          .add("grant_type", "refresh_token")
          .build()

      val req = Request.Builder().url(GoogleDrivePkce.TOKEN_ENDPOINT).post(form).build()
      httpClient.newCall(req).execute().use { resp ->
        val raw = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) {
          Timber.w("Google refresh token failed (%d): %s", resp.code, raw)
          if (raw.contains("invalid_grant", ignoreCase = true) || resp.code in 400..401) {
            authStore.markNeedsReauth()
          }
          error("Refresh token gagal (${resp.code})")
        }
        val json = JSONObject(raw)
        val freshAccess = json.getString("access_token")
        val rotatedRefresh = json.optString("refresh_token").takeIf { it.isNotBlank() }
        val expiresIn = json.optLong("expires_in", 3600L)
        authStore.updateRefreshedAccessToken(freshAccess, expiresIn, rotatedRefresh)
        freshAccess
      }
    }

  private fun parseDriveFileSummary(obj: JSONObject): GoogleDriveBackupSummary {
    val props = obj.optJSONObject("appProperties")
    val modifiedIso = obj.optString("modifiedTime")
    val modifiedMs =
      modifiedIso.takeIf { it.isNotBlank() }?.let {
        runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
      } ?: props?.optString("deviceTimeMs")?.toLongOrNull() ?: 0L

    return GoogleDriveBackupSummary(
      fileId = obj.getString("id"),
      fileName = obj.optString("name", AutoBackupManager.AUTO_BACKUP_FILENAME),
      modifiedTimeMs = modifiedMs,
      sizeBytes = obj.optString("size").toLongOrNull() ?: 0L,
      catName = props?.optString("catName").orEmpty(),
      catLevel = props?.optString("catLevel")?.toIntOrNull() ?: 1,
      catXp = props?.optString("catXp")?.toIntOrNull() ?: 0,
    )
  }

  private fun extractErrorSummary(rawBody: String): String =
    runCatching {
      val root = JSONObject(rawBody)
      root.optString("error_description").takeIf { it.isNotBlank() }
        ?: root.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
        ?: root.optString("error")
    }
      .getOrDefault("")
      .ifBlank { rawBody.take(120) }

  private fun buildBrowserReturnHtml(title: String, subtitle: String): String =
    """
    <!doctype html>
    <html>
    <head>
      <meta charset="utf-8" />
      <meta name="viewport" content="width=device-width,initial-scale=1" />
      <title>$title</title>
      <style>
        body { font-family: system-ui, sans-serif; background:#111318; color:#f4f5f7; display:flex; min-height:100vh; align-items:center; justify-content:center; margin:0; padding:24px; text-align:center; }
        .card { max-width:360px; background:#1b1e26; border:1px solid #2e3340; border-radius:20px; padding:24px; }
        a { display:inline-block; margin-top:16px; padding:12px 20px; border-radius:999px; background:#f59e0b; color:#111318; font-weight:700; text-decoration:none; }
      </style>
    </head>
    <body>
      <div class="card">
        <h2>$title</h2>
        <p>$subtitle</p>
        <a href="sonance://oauth-return">Kembali ke Sonance</a>
      </div>
      <script>setTimeout(function(){ window.location.href = "sonance://oauth-return"; }, 350);</script>
    </body>
    </html>
    """.trimIndent()

  private class UnauthorizedTokenException : Exception()
}
