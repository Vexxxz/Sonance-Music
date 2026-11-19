package echo.music.iad1tya.ui.screens.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import echo.music.iad1tya.utils.AppIconType
import echo.music.iad1tya.utils.IconUtils
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class AppIconCustomizerTest {

  @Test
  fun testManifestDeclaresAllMatrixActivityAliases() {
    val manifestFile = File("src/main/AndroidManifest.xml")
    assertTrue("AndroidManifest.xml must exist", manifestFile.exists())
    val content = manifestFile.readText()

    val aliases = listOf(
      ".MainActivityAlias" to "@mipmap/ic_launcher",
      ".MainActivityMatrixAurora" to "@mipmap/ic_matrix_aurora",
      ".MainActivityMatrixAmethyst" to "@mipmap/ic_matrix_amethyst",
      ".MainActivityMatrixSunset" to "@mipmap/ic_matrix_sunset",
      ".MainActivityMatrixOceanic" to "@mipmap/ic_matrix_oceanic",
      ".MainActivityMatrixCeramic" to "@mipmap/ic_matrix_ceramic"
    )

    for ((aliasName, iconRes) in aliases) {
      assertTrue("Manifest must declare $aliasName", content.contains("android:name=\"$aliasName\""))
      assertTrue("Alias $aliasName must use icon $iconRes", content.contains("android:icon=\"$iconRes\""))
      assertTrue("Alias $aliasName must target .MainActivity", content.contains("android:targetActivity=\".MainActivity\""))
    }
  }

  @Test
  fun testDefaultAliasEnabledAndMatrixAliasesDisabledByDefault() {
    val manifestFile = File("src/main/AndroidManifest.xml")
    val content = manifestFile.readText().replace("\r\n", "\n")

    val defaultBlock = content.substringAfter("android:name=\".MainActivityAlias\"")
      .substringBefore("</activity-alias>")
    assertTrue("Default alias must be enabled in manifest", defaultBlock.contains("android:enabled=\"true\""))

    val matrixAliases = listOf(
      ".MainActivityMatrixAurora",
      ".MainActivityMatrixAmethyst",
      ".MainActivityMatrixSunset",
      ".MainActivityMatrixOceanic",
      ".MainActivityMatrixCeramic"
    )

    for (aliasName in matrixAliases) {
      val aliasBlock = content.substringAfter("android:name=\"$aliasName\"")
        .substringBefore("</activity-alias>")
      assertTrue("$aliasName must be disabled by default in manifest", aliasBlock.contains("android:enabled=\"false\""))
    }
  }

  @Test
  fun testIconComponentMapCoversAllIconTypes() {
    val allTypes = AppIconType.values()
    for (type in allTypes) {
      val component = IconUtils.iconComponentMap[type]
      assertNotNull("AppIconType $type must have a mapped component name", component)
      assertTrue("Component name for $type must be valid", component!!.startsWith("echo.music.iad1tya.MainActivity"))
    }

    assertEquals(
      "echo.music.iad1tya.MainActivityAlias",
      IconUtils.iconComponentMap[AppIconType.DEFAULT]
    )
    assertEquals(
      "echo.music.iad1tya.MainActivityMatrixAurora",
      IconUtils.iconComponentMap[AppIconType.CYBER_AURORA]
    )
    assertEquals(
      "echo.music.iad1tya.MainActivityMatrixAmethyst",
      IconUtils.iconComponentMap[AppIconType.VELVET_AMETHYST]
    )
    assertEquals(
      "echo.music.iad1tya.MainActivityMatrixSunset",
      IconUtils.iconComponentMap[AppIconType.SUNSET_HORIZON]
    )
    assertEquals(
      "echo.music.iad1tya.MainActivityMatrixOceanic",
      IconUtils.iconComponentMap[AppIconType.OCEANIC_PULSE]
    )
    assertEquals(
      "echo.music.iad1tya.MainActivityMatrixCeramic",
      IconUtils.iconComponentMap[AppIconType.STUDIO_CERAMIC]
    )
  }

  @Test
  fun testSetIconEnablesOnlyTargetComponentAndDisablesOthers() {
    val context: Context = RuntimeEnvironment.getApplication()
    val pm = context.packageManager

    // Test 1: Set to CYBER_AURORA
    IconUtils.setIcon(context, AppIconType.CYBER_AURORA)
    val auroraComp = ComponentName(context, "echo.music.iad1tya.MainActivityMatrixAurora")
    val defaultComp = ComponentName(context, "echo.music.iad1tya.MainActivityAlias")

    assertEquals(
      PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
      pm.getComponentEnabledSetting(auroraComp)
    )
    assertEquals(
      PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
      pm.getComponentEnabledSetting(defaultComp)
    )

    // Test 2: Switch back to DEFAULT (Echo+ Default)
    IconUtils.setIcon(context, AppIconType.DEFAULT)
    assertEquals(
      PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
      pm.getComponentEnabledSetting(defaultComp)
    )
    assertEquals(
      PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
      pm.getComponentEnabledSetting(auroraComp)
    )
  }
}
