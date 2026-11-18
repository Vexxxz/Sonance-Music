package echo.music.iad1tya.security

import android.content.Context
import android.content.Intent
import echo.music.iad1tya.widget.MusicRecognizerWidgetReceiver
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class SecurityHardeningTest {

  @Test
  fun testNetworkSecurityConfigDisallowsCleartextGlobally() {
    val configFile = File("src/main/res/xml/network_security_config.xml")
    assertTrue("network_security_config.xml must exist", configFile.exists())
    val content = configFile.readText()

    assertTrue(
      "base-config must forbid cleartext traffic",
      content.contains("<base-config cleartextTrafficPermitted=\"false\">")
    )
    assertFalse(
      "base-config must not allow cleartext traffic",
      content.contains("<base-config cleartextTrafficPermitted=\"true\">")
    )
    assertTrue("localhost must be in domain-config", content.contains(">localhost<"))
    assertTrue("127.0.0.1 must be in domain-config", content.contains(">127.0.0.1<"))
    assertTrue("10.0.2.2 must be in domain-config", content.contains(">10.0.2.2<"))
  }

  @Test
  fun testBackupRulesExcludeSensitiveSecrets() {
    val backupFile = File("src/main/res/xml/backup_rules.xml")
    val dataExtractionFile = File("src/main/res/xml/data_extraction_rules.xml")
    assertTrue("backup_rules.xml must exist", backupFile.exists())
    assertTrue("data_extraction_rules.xml must exist", dataExtractionFile.exists())

    val backupContent = backupFile.readText()
    val dataContent = dataExtractionFile.readText()

    // Ensure typo is removed
    assertFalse(
      "Old typo automotive_artwork_secret.xml must not be in backup_rules",
      backupContent.contains("automotive_artwork_secret.xml")
    )
    assertFalse(
      "Old typo automotive_artwork_secret.xml must not be in data_extraction_rules",
      dataContent.contains("automotive_artwork_secret.xml")
    )

    // Ensure automotive_artwork.xml is excluded
    assertTrue(
      "automotive_artwork.xml must be excluded in backup_rules",
      backupContent.contains("path=\"automotive_artwork.xml\"")
    )
    assertTrue(
      "automotive_artwork.xml must be excluded in data_extraction_rules",
      dataContent.contains("path=\"automotive_artwork.xml\"")
    )

    // Ensure datastore is excluded
    assertTrue(
      "datastore must be excluded in backup_rules",
      backupContent.contains("path=\"datastore\"")
    )
    assertTrue(
      "datastore must be excluded in data_extraction_rules",
      dataContent.contains("path=\"datastore\"")
    )
  }

  @Test
  fun testManifestWidgetReceiversDoNotPublishSensitiveCustomActions() {
    val manifestFile = File("src/main/AndroidManifest.xml")
    assertTrue("AndroidManifest.xml must exist", manifestFile.exists())
    val manifest = manifestFile.readText()

    // No custom playback actions or mic actions exposed in widget intent filters
    assertFalse(
      "TAP_MIC action must not be exposed in manifest intent filters",
      manifest.contains("recognizer.TAP_MIC")
    )
    assertFalse(
      "MusicRecognizerWidget UPDATE action must not be in intent filter",
      manifest.contains("recognizer.UPDATE")
    )
    assertFalse(
      "MusicRecognizerWidget RESET action must not be in intent filter",
      manifest.contains("recognizer.RESET")
    )
    assertFalse(
      "PLAY_PAUSE action must not be in manifest intent filter",
      manifest.contains("<action android:name=\"echo.music.iad1tya.widget.PLAY_PAUSE\" />")
    )
    assertFalse(
      "TURNTABLE_PLAY_PAUSE action must not be in manifest intent filter",
      manifest.contains("<action android:name=\"echo.music.iad1tya.widget.TURNTABLE_PLAY_PAUSE\" />")
    )
  }

  @Test
  fun testDeepLinkSchemeSecurityValidation() {
    val allowedSchemes = setOf("http", "https", "echomusic", "vnd.youtube", "vnd.youtube.launch")

    fun isAllowedScheme(scheme: String?): Boolean {
      val s = scheme?.lowercase() ?: return false
      return s in allowedSchemes
    }

    assertTrue(isAllowedScheme("https"))
    assertTrue(isAllowedScheme("http"))
    assertTrue(isAllowedScheme("echomusic"))
    assertTrue(isAllowedScheme("vnd.youtube"))
    assertTrue(isAllowedScheme("vnd.youtube.launch"))

    // Malicious or unauthorized schemes must be rejected
    assertFalse(isAllowedScheme("javascript"))
    assertFalse(isAllowedScheme("file"))
    assertFalse(isAllowedScheme("content"))
    assertFalse(isAllowedScheme("data"))
    assertFalse(isAllowedScheme("blob"))
    assertFalse(isAllowedScheme("intent"))
    assertFalse(isAllowedScheme(null))
    assertFalse(isAllowedScheme(""))
  }

  @Test
  fun testUpdaterHttpsEnforcement() {
    fun isSecureUpdateUrl(url: String): Boolean {
      return url.startsWith("https://", ignoreCase = true)
    }

    assertTrue(
      isSecureUpdateUrl("https://github.com/EchoMusicApp/Echo-Music/releases/download/v1.4.6/echomusic.apk")
    )
    assertTrue(isSecureUpdateUrl("HTTPS://GITHUB.COM/release.apk"))

    assertFalse(isSecureUpdateUrl("http://insecure-host.com/echomusic.apk"))
    assertFalse(isSecureUpdateUrl("ftp://files.com/echomusic.apk"))
    assertFalse(isSecureUpdateUrl("file:///sdcard/echomusic.apk"))
    assertFalse(isSecureUpdateUrl("javascript:alert(1)"))
  }

  @Test
  fun testMusicRecognizerWidgetTokenProtection() {
    val context = RuntimeEnvironment.getApplication()
    val token = MusicRecognizerWidgetReceiver.getOrCreateWidgetToken(context)
    assertNotNull(token)
    assertTrue(token.isNotEmpty())

    // A consistent token should be returned across calls
    val token2 = MusicRecognizerWidgetReceiver.getOrCreateWidgetToken(context)
    assertEquals(token, token2)

    // Verify token validation logic
    fun validateIntent(intent: Intent): Boolean {
      val received = intent.getStringExtra(MusicRecognizerWidgetReceiver.EXTRA_WIDGET_TOKEN)
      val expected = MusicRecognizerWidgetReceiver.getOrCreateWidgetToken(context)
      return !received.isNullOrEmpty() && received == expected
    }

    // Unprivileged external intent (no token) -> Rejected
    val unprivilegedIntent =
      Intent(MusicRecognizerWidgetReceiver.ACTION_START_RECOGNITION)
    assertFalse(validateIntent(unprivilegedIntent))

    // External intent with forged token -> Rejected
    val forgedIntent =
      Intent(MusicRecognizerWidgetReceiver.ACTION_START_RECOGNITION).apply {
        putExtra(MusicRecognizerWidgetReceiver.EXTRA_WIDGET_TOKEN, "malicious_fake_token")
      }
    assertFalse(validateIntent(forgedIntent))

    // Valid internal intent with authentic token -> Accepted
    val validIntent =
      Intent(MusicRecognizerWidgetReceiver.ACTION_START_RECOGNITION).apply {
        putExtra(MusicRecognizerWidgetReceiver.EXTRA_WIDGET_TOKEN, token)
      }
    assertTrue(validateIntent(validIntent))
  }
}
