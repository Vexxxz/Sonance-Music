package vex.sonance.app.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleDriveAndAutoBackupTest {
  @Test
  fun pkceChallengeMatchesUrlSafeBase64AndNoPadding() {
    val verifier = GoogleDrivePkce.generateCodeVerifier()
    val challenge = GoogleDrivePkce.generateCodeChallenge(verifier)

    assertTrue(verifier.length >= 43)
    assertFalse(verifier.contains('='))
    assertFalse(challenge.contains('='))
    assertNotEquals(verifier, challenge)
    assertEquals(challenge, GoogleDrivePkce.generateCodeChallenge(verifier))
  }

  @Test
  fun authorizationUrlContainsPkceDriveScopeAndRedirect() {
    val redirect = GoogleDrivePkce.customRedirectUriForScheme("com.googleusercontent.apps.123-abc")
    val url =
      GoogleDrivePkce.buildAuthorizationUrl(
        clientId = "123-abc.apps.googleusercontent.com",
        redirectUri = redirect,
        codeChallenge = "testChallenge",
        state = "state42",
      )

    assertTrue(url.startsWith(GoogleDrivePkce.AUTH_ENDPOINT))
    assertTrue(url.contains("drive.appdata"))
    assertFalse(url.contains("scope=https%3A%2F%2Fwww.googleapis.com%2Fauth%2Fdrive.appdata+"))
    assertTrue(url.contains("code_challenge_method=S256"))
    assertTrue(url.contains("code_challenge=testChallenge"))
    assertTrue(url.contains("state=state42"))
    assertTrue(url.contains("access_type=offline"))
  }

  @Test
  fun grantedScopeChecksRequireDriveAppDataScope() {
    assertTrue(
      GoogleDrivePkce.hasDriveAppDataScope(
        "openid https://www.googleapis.com/auth/userinfo.email https://www.googleapis.com/auth/drive.appdata"
      )
    )
    assertFalse(
      GoogleDrivePkce.hasDriveAppDataScope(
        "openid https://www.googleapis.com/auth/userinfo.email https://www.googleapis.com/auth/userinfo.profile"
      )
    )
    assertFalse(GoogleDrivePkce.hasDriveAppDataScope(""))
    assertTrue(
      GoogleDrivePkce.isInsufficientScopeError(
        403,
        """{"error":{"code":403,"message":"Request had insufficient authentication scopes."}}""",
      )
    )
    assertFalse(GoogleDrivePkce.isInsufficientScopeError(403, """{"error":{"message":"Quota exceeded"}}"""))
    assertFalse(GoogleDrivePkce.isInsufficientScopeError(401, "insufficient scope"))
  }

  @Test
  fun callbackParsingExtractsCodeStateAndLoopbackQuery() {
    val query =
      GoogleDrivePkce.extractQueryFromHttpRequestLine(
        "GET /oauth2redirect?code=abc123%2Fxyz&state=st1 HTTP/1.1"
      )
    val parsed = GoogleDrivePkce.parseCallbackQuery(query)
    assertEquals("abc123/xyz", parsed.code)
    assertEquals("st1", parsed.state)
    assertEquals(null, parsed.error)

    val denied = GoogleDrivePkce.parseCallbackQuery("error=access_denied&state=st2")
    assertEquals("access_denied", denied.error)
    assertEquals(null, denied.code)
  }

  @Test
  fun signInSyncPolicyHandlesEmptyLocalVsConflictCleanly() {
    val emptyLocal =
      LocalProgressSummary(
        isEmpty = true,
        catName = "Miaw",
        catLevel = 1,
        catXp = 0,
        songCount = 0,
        playlistCount = 0,
      )
    val activeLocal =
      LocalProgressSummary(
        isEmpty = false,
        catName = "Miso",
        catLevel = 4,
        catXp = 820,
        songCount = 12,
        playlistCount = 2,
      )
    val remoteBackup =
      GoogleDriveBackupSummary(
        fileId = "file-1",
        fileName = AutoBackupManager.AUTO_BACKUP_FILENAME,
        modifiedTimeMs = 1_700_000_000_000L,
        sizeBytes = 64_000L,
        catName = "Miaw",
        catLevel = 6,
        catXp = 1900,
      )

    assertTrue(AutoBackupManager.shouldAutoRestoreOnSignIn(emptyLocal, remoteBackup))
    assertFalse(AutoBackupManager.shouldPromptConflictOnSignIn(emptyLocal, remoteBackup))

    assertFalse(AutoBackupManager.shouldAutoRestoreOnSignIn(activeLocal, remoteBackup))
    assertTrue(AutoBackupManager.shouldPromptConflictOnSignIn(activeLocal, remoteBackup))

    assertFalse(AutoBackupManager.shouldAutoRestoreOnSignIn(emptyLocal, null))
    assertFalse(AutoBackupManager.shouldPromptConflictOnSignIn(activeLocal, null))
  }

  @Test
  fun autoBackupDebounceAndFolderLabelFormattingWorkCleanly() {
    assertTrue(AutoBackupManager.shouldRunAutoBackup(0L, 1_000L, minIntervalMs = 120_000L))
    assertFalse(AutoBackupManager.shouldRunAutoBackup(100_000L, 150_000L, minIntervalMs = 120_000L))
    assertTrue(AutoBackupManager.shouldRunAutoBackup(100_000L, 220_000L, minIntervalMs = 120_000L))

    assertEquals(
      "Internal/Documents/Sonance",
      AutoBackupManager.formatReadableFolderLabel(
        "content://com.android.externalstorage.documents/tree/primary%3ADocuments%2FSonance"
      ),
    )
    assertEquals(
      "/storage/emulated/0/Sonance",
      AutoBackupManager.formatReadableFolderLabel("file:///storage/emulated/0/Sonance"),
    )

    assertTrue(AutoBackupManager.isUsingDefaultLocation(""))
    assertFalse(AutoBackupManager.isUsingDefaultLocation("content://tree/abc"))
    assertEquals(
      AutoBackupManager.DEFAULT_PUBLIC_FOLDER_LABEL,
      AutoBackupManager.formatEffectiveFolderLabel("", sdkInt = 29),
    )
    assertEquals(
      AutoBackupManager.DEFAULT_APP_FOLDER_LABEL,
      AutoBackupManager.formatEffectiveFolderLabel("", sdkInt = 28),
    )
    assertEquals(
      "Internal/Music/Backups",
      AutoBackupManager.formatEffectiveFolderLabel(
        "content://com.android.externalstorage.documents/tree/primary%3AMusic%2FBackups",
        sdkInt = 34,
      ),
    )
    assertEquals(120_000L, AutoBackupManager.MIN_BACKGROUND_INTERVAL_MS)
  }
}
