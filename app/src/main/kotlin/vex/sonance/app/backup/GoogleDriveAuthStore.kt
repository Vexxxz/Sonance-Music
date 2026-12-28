package vex.sonance.app.backup

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import vex.sonance.app.BuildConfig

data class GoogleDriveAccountState(
  val effectiveClientId: String = "",
  val customClientId: String = "",
  val isSignedIn: Boolean = false,
  val accountEmail: String = "",
  val accountName: String = "",
  val driveAutoBackupEnabled: Boolean = false,
  val lastDriveSyncMs: Long = 0L,
  val lastRemoteModifiedMs: Long = 0L,
  val lastRemoteCatLevel: Int = 0,
  val lastRemoteCatXp: Int = 0,
  val lastRemoteCatName: String = "",
  val needsReauth: Boolean = false,
)

data class GoogleDrivePendingAuth(
  val clientId: String,
  val codeVerifier: String,
  val state: String,
  val redirectUri: String,
)

/**
 * Stores Google Drive OAuth tokens and sync state separately from `settings.preferences_pb` so
 * manual backups never leak credentials and restoring a backup preserves the active Google session.
 */
@Singleton
class GoogleDriveAuthStore
@Inject
constructor(
  @ApplicationContext context: Context,
) {
  private val prefs: SharedPreferences =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _state = MutableStateFlow(readSnapshot())
  val state: StateFlow<GoogleDriveAccountState> = _state.asStateFlow()

  fun effectiveClientId(): String {
    val override = prefs.getString(KEY_CUSTOM_CLIENT_ID, "").orEmpty().trim()
    return override.ifBlank { BuildConfig.GOOGLE_DRIVE_CLIENT_ID.trim() }
  }

  fun setCustomClientId(clientId: String) {
    prefs.edit { putString(KEY_CUSTOM_CLIENT_ID, clientId.trim()) }
    publishSnapshot()
  }

  fun savePendingAuth(pending: GoogleDrivePendingAuth) {
    prefs.edit {
      putString(KEY_PENDING_CLIENT_ID, pending.clientId)
      putString(KEY_PENDING_VERIFIER, pending.codeVerifier)
      putString(KEY_PENDING_STATE, pending.state)
      putString(KEY_PENDING_REDIRECT, pending.redirectUri)
    }
  }

  fun consumePendingAuth(): GoogleDrivePendingAuth? {
    val clientId = prefs.getString(KEY_PENDING_CLIENT_ID, null)?.takeIf(String::isNotBlank)
    val verifier = prefs.getString(KEY_PENDING_VERIFIER, null)?.takeIf(String::isNotBlank)
    val state = prefs.getString(KEY_PENDING_STATE, null)?.takeIf(String::isNotBlank)
    val redirect = prefs.getString(KEY_PENDING_REDIRECT, null)?.takeIf(String::isNotBlank)
    clearPendingAuth()
    return if (clientId != null && verifier != null && state != null && redirect != null) {
      GoogleDrivePendingAuth(clientId, verifier, state, redirect)
    } else {
      null
    }
  }

  fun clearPendingAuth() {
    prefs.edit {
      remove(KEY_PENDING_CLIENT_ID)
      remove(KEY_PENDING_VERIFIER)
      remove(KEY_PENDING_STATE)
      remove(KEY_PENDING_REDIRECT)
    }
  }

  fun saveSignedInTokens(
    accessToken: String,
    refreshToken: String?,
    expiresInSeconds: Long,
    email: String?,
    name: String?,
  ) {
    val expiresAtMs = System.currentTimeMillis() + (expiresInSeconds - 60L).coerceAtLeast(60L) * 1000L
    prefs.edit {
      putString(KEY_ACCESS_TOKEN, accessToken)
      if (!refreshToken.isNullOrBlank()) {
        putString(KEY_REFRESH_TOKEN, refreshToken)
      }
      putLong(KEY_EXPIRES_AT_MS, expiresAtMs)
      if (!email.isNullOrBlank()) putString(KEY_ACCOUNT_EMAIL, email)
      if (!name.isNullOrBlank()) putString(KEY_ACCOUNT_NAME, name)
      putBoolean(KEY_DRIVE_AUTO_ENABLED, true)
      putBoolean(KEY_NEEDS_REAUTH, false)
    }
    publishSnapshot()
  }

  fun updateRefreshedAccessToken(
    accessToken: String,
    expiresInSeconds: Long,
    rotatedRefreshToken: String? = null,
  ) {
    val expiresAtMs = System.currentTimeMillis() + (expiresInSeconds - 60L).coerceAtLeast(60L) * 1000L
    prefs.edit {
      putString(KEY_ACCESS_TOKEN, accessToken)
      if (!rotatedRefreshToken.isNullOrBlank()) {
        putString(KEY_REFRESH_TOKEN, rotatedRefreshToken)
      }
      putLong(KEY_EXPIRES_AT_MS, expiresAtMs)
      putBoolean(KEY_NEEDS_REAUTH, false)
    }
    publishSnapshot()
  }

  fun clearRemoteFileId() {
    prefs.edit { remove(KEY_REMOTE_FILE_ID) }
    publishSnapshot()
  }

  fun accessToken(): String = prefs.getString(KEY_ACCESS_TOKEN, "").orEmpty()

  fun refreshToken(): String = prefs.getString(KEY_REFRESH_TOKEN, "").orEmpty()

  fun expiresAtEpochMs(): Long = prefs.getLong(KEY_EXPIRES_AT_MS, 0L)

  fun remoteFileId(): String = prefs.getString(KEY_REMOTE_FILE_ID, "").orEmpty()

  fun setDriveAutoBackupEnabled(enabled: Boolean) {
    prefs.edit { putBoolean(KEY_DRIVE_AUTO_ENABLED, enabled) }
    publishSnapshot()
  }

  fun recordRemoteMetadata(
    fileId: String,
    modifiedMs: Long,
    catName: String,
    catLevel: Int,
    catXp: Int,
    syncedNow: Boolean,
  ) {
    prefs.edit {
      putString(KEY_REMOTE_FILE_ID, fileId)
      putLong(KEY_REMOTE_MODIFIED_MS, modifiedMs)
      putString(KEY_REMOTE_CAT_NAME, catName)
      putInt(KEY_REMOTE_CAT_LEVEL, catLevel)
      putInt(KEY_REMOTE_CAT_XP, catXp)
      if (syncedNow) {
        putLong(KEY_LAST_SYNC_MS, System.currentTimeMillis())
      }
    }
    publishSnapshot()
  }

  fun markNeedsReauth() {
    prefs.edit {
      remove(KEY_ACCESS_TOKEN)
      remove(KEY_REFRESH_TOKEN)
      remove(KEY_EXPIRES_AT_MS)
      putBoolean(KEY_NEEDS_REAUTH, true)
    }
    publishSnapshot()
  }

  fun signOut() {
    prefs.edit {
      remove(KEY_ACCESS_TOKEN)
      remove(KEY_REFRESH_TOKEN)
      remove(KEY_EXPIRES_AT_MS)
      remove(KEY_ACCOUNT_EMAIL)
      remove(KEY_ACCOUNT_NAME)
      remove(KEY_REMOTE_FILE_ID)
      remove(KEY_REMOTE_MODIFIED_MS)
      remove(KEY_REMOTE_CAT_NAME)
      remove(KEY_REMOTE_CAT_LEVEL)
      remove(KEY_REMOTE_CAT_XP)
      remove(KEY_LAST_SYNC_MS)
      putBoolean(KEY_DRIVE_AUTO_ENABLED, false)
      putBoolean(KEY_NEEDS_REAUTH, false)
    }
    clearPendingAuth()
    publishSnapshot()
  }

  private fun publishSnapshot() {
    _state.value = readSnapshot()
  }

  private fun readSnapshot(): GoogleDriveAccountState {
    val customClient = prefs.getString(KEY_CUSTOM_CLIENT_ID, "").orEmpty().trim()
    val effectiveClient = customClient.ifBlank { BuildConfig.GOOGLE_DRIVE_CLIENT_ID.trim() }
    val refresh = prefs.getString(KEY_REFRESH_TOKEN, "").orEmpty()
    val access = prefs.getString(KEY_ACCESS_TOKEN, "").orEmpty()
    val signedIn = refresh.isNotBlank() || access.isNotBlank()
    return GoogleDriveAccountState(
      effectiveClientId = effectiveClient,
      customClientId = customClient,
      isSignedIn = signedIn,
      accountEmail = prefs.getString(KEY_ACCOUNT_EMAIL, "").orEmpty(),
      accountName = prefs.getString(KEY_ACCOUNT_NAME, "").orEmpty(),
      driveAutoBackupEnabled = signedIn && prefs.getBoolean(KEY_DRIVE_AUTO_ENABLED, false),
      lastDriveSyncMs = prefs.getLong(KEY_LAST_SYNC_MS, 0L),
      lastRemoteModifiedMs = prefs.getLong(KEY_REMOTE_MODIFIED_MS, 0L),
      lastRemoteCatLevel = prefs.getInt(KEY_REMOTE_CAT_LEVEL, 0),
      lastRemoteCatXp = prefs.getInt(KEY_REMOTE_CAT_XP, 0),
      lastRemoteCatName = prefs.getString(KEY_REMOTE_CAT_NAME, "").orEmpty(),
      needsReauth = prefs.getBoolean(KEY_NEEDS_REAUTH, false),
    )
  }

  private companion object {
    const val PREFS_NAME = "sonance_drive_auth"
    const val KEY_CUSTOM_CLIENT_ID = "custom_client_id"
    const val KEY_ACCESS_TOKEN = "access_token"
    const val KEY_REFRESH_TOKEN = "refresh_token"
    const val KEY_EXPIRES_AT_MS = "expires_at_ms"
    const val KEY_ACCOUNT_EMAIL = "account_email"
    const val KEY_ACCOUNT_NAME = "account_name"
    const val KEY_DRIVE_AUTO_ENABLED = "drive_auto_enabled"
    const val KEY_LAST_SYNC_MS = "last_sync_ms"
    const val KEY_REMOTE_FILE_ID = "remote_file_id"
    const val KEY_REMOTE_MODIFIED_MS = "remote_modified_ms"
    const val KEY_REMOTE_CAT_NAME = "remote_cat_name"
    const val KEY_REMOTE_CAT_LEVEL = "remote_cat_level"
    const val KEY_REMOTE_CAT_XP = "remote_cat_xp"
    const val KEY_NEEDS_REAUTH = "needs_reauth"
    const val KEY_PENDING_CLIENT_ID = "pending_client_id"
    const val KEY_PENDING_VERIFIER = "pending_verifier"
    const val KEY_PENDING_STATE = "pending_state"
    const val KEY_PENDING_REDIRECT = "pending_redirect"
  }
}
