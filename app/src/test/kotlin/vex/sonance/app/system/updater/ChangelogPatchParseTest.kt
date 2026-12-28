package vex.sonance.app.system.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import vex.sonance.app.system.changelog.parseManifestChangelogForScreen

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34])
class ChangelogPatchParseTest {

  private val sampleManifest =
    """
    {
      "tag_name": "v1.5",
      "name": "Sonance v1.5 Stable",
      "version": "1.5",
      "version_code": 7,
      "published_at": "2026-11-26T00:00:00Z",
      "download_url": "https://sonance-web.vercel.app/Sonance-v1.5.apk",
      "apk_size": "52.3",
      "description": "Deskripsi utama v1.5 penuh.",
      "patch": {
        "tag_name": "Update Kecil",
        "title": "Update Kecil v1.5",
        "version_code": 7,
        "published_at": "2026-11-28T12:00:00Z",
        "description": "Deskripsi update kecil saja.",
        "changelog": [
          {
            "title": "Pemutar & Kualitas Audio",
            "items": ["Perbaikan durasi total lagu di pemutar."]
          }
        ]
      },
      "changelog": [
        {
          "title": "Dynamic Island",
          "items": ["Dynamic Island Liquid Glass."]
        },
        {
          "title": "Perbaikan Bug",
          "items": ["Perbaikan bug rilis 1.5."]
        }
      ]
    }
    """
      .trimIndent()

  @Test
  fun updateDialogShowsOnlyPatchWhenAlreadyOnV15() {
    val candidate =
      parseWebReleaseCandidateJson(
        json = sampleManifest,
        currentVersionName = "1.5",
        currentVersionCode = 6,
      )
    assertNotNull(candidate)
    assertEquals("v1.5 (Update Kecil)", candidate!!.tagName)
    assertEquals("Deskripsi update kecil saja.", candidate.description)
    assertEquals(1, candidate.changelogList.size)
    assertEquals("Pemutar & Kualitas Audio", candidate.changelogList.first().title)
  }

  @Test
  fun updateDialogShowsFullV15WhenUpgradingFromV14() {
    val candidate =
      parseWebReleaseCandidateJson(
        json = sampleManifest,
        currentVersionName = "1.4",
        currentVersionCode = 4,
      )
    assertNotNull(candidate)
    assertEquals("v1.5", candidate!!.tagName)
    assertEquals("Deskripsi utama v1.5 penuh.", candidate.description)
    assertEquals(2, candidate.changelogList.size)
    assertEquals("Dynamic Island", candidate.changelogList.first().title)
  }

  @Test
  fun whatsNewSeparatesPatchFromMainV15() {
    val patchInfo =
      parseWhatsNewFromManifestJson(
        json = sampleManifest,
        currentVersion = "1.5",
        preferPatch = true,
      )
    assertNotNull(patchInfo)
    assertEquals("1.5 (Update Kecil)", patchInfo!!.versionLabel)
    assertEquals("Deskripsi update kecil saja.", patchInfo.description)
    assertEquals(listOf("Pemutar & Kualitas Audio"), patchInfo.changelog.map { it.title })

    val mainInfo =
      parseWhatsNewFromManifestJson(
        json = sampleManifest,
        currentVersion = "1.5",
        preferPatch = false,
      )
    assertNotNull(mainInfo)
    assertEquals("1.5", mainInfo!!.versionLabel)
    assertEquals("Deskripsi utama v1.5 penuh.", mainInfo.description)
    assertEquals(listOf("Dynamic Island", "Perbaikan Bug"), mainInfo.changelog.map { it.title })
  }

  @Test
  fun changelogScreenKeepsMainV15IntactAlongsidePatchTab() {
    val patchData =
      parseManifestChangelogForScreen(
        json = sampleManifest,
        requestedTag = "Update Kecil",
        isPatch = true,
        baseVersionTag = "v1.5",
      )
    assertNotNull(patchData)
    assertEquals("Deskripsi update kecil saja.", patchData!!.description)
    assertEquals(listOf("Pemutar & Kualitas Audio"), patchData.sections.map { it.title })

    val mainData =
      parseManifestChangelogForScreen(
        json = sampleManifest,
        requestedTag = "v1.5",
        isPatch = false,
        baseVersionTag = "v1.5",
      )
    assertNotNull(mainData)
    assertEquals("Deskripsi utama v1.5 penuh.", mainData!!.description)
    assertEquals(listOf("Dynamic Island", "Perbaikan Bug"), mainData.sections.map { it.title })

    val mismatch =
      parseManifestChangelogForScreen(
        json = sampleManifest,
        requestedTag = "v1.4-beta",
        isPatch = false,
        baseVersionTag = "v1.5",
      )
    assertNull(mismatch)
  }
}
