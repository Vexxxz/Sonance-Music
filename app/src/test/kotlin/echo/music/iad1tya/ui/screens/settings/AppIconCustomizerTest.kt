package echo.music.iad1tya.ui.screens.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import echo.music.iad1tya.utils.AppIconType
import echo.music.iad1tya.utils.IconUtils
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
class AppIconCustomizerTest {

  @Test
  fun testManifestDeclaresAllMichieActivityAliases() {
    val manifestFile = File("src/main/AndroidManifest.xml")
    assertTrue("AndroidManifest.xml must exist", manifestFile.exists())
    val content = manifestFile.readText()

    for (i in 1..8) {
      val aliasName = ".MainActivityMichie$i"
      val iconRes = "@mipmap/ic_michie_$i"
      assertTrue("Manifest must declare $aliasName", content.contains("android:name=\"$aliasName\""))
      assertTrue("Alias $aliasName must use icon $iconRes", content.contains("android:icon=\"$iconRes\""))
      assertTrue("Alias $aliasName must target .MainActivity", content.contains("android:targetActivity=\".MainActivity\""))
    }
  }

  @Test
  fun testDefaultAliasEnabledAndMichieAliasesDisabledByDefault() {
    val manifestFile = File("src/main/AndroidManifest.xml")
    val content = manifestFile.readText().replace("\r\n", "\n")

    val defaultBlock = content.substringAfter("android:name=\".MainActivityAlias\"")
      .substringBefore("</activity-alias>")
    assertTrue("Default alias must be enabled in manifest", defaultBlock.contains("android:enabled=\"true\""))

    // Michie aliases must be disabled by default so only one icon is initially active
    for (i in 1..8) {
      val aliasBlock = content.substringAfter("android:name=\".MainActivityMichie$i\"")
        .substringBefore("</activity-alias>")
      assertTrue("Michie $i must be disabled by default in manifest", aliasBlock.contains("android:enabled=\"false\""))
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
    for (i in 1..8) {
      val michieType = AppIconType.valueOf("MICHIE_$i")
      assertEquals(
        "echo.music.iad1tya.MainActivityMichie$i",
        IconUtils.iconComponentMap[michieType]
      )
    }
  }

  @Test
  fun testSetIconEnablesOnlyTargetComponentAndDisablesOthers() {
    val context: Context = RuntimeEnvironment.getApplication()
    val pm = context.packageManager

    // Test 1: Set to MICHIE_1
    IconUtils.setIcon(context, AppIconType.MICHIE_1)
    val michie1Comp = ComponentName(context, "echo.music.iad1tya.MainActivityMichie1")
    val defaultComp = ComponentName(context, "echo.music.iad1tya.MainActivityAlias")

    assertEquals(
      PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
      pm.getComponentEnabledSetting(michie1Comp)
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
      pm.getComponentEnabledSetting(michie1Comp)
    )
  }

  @Test
  fun testMichieAssetsAreValid512x512Images() {
    for (i in 1..8) {
      val drawableFile = File("src/main/res/drawable/ic_michie_$i.png")
      val mipmapFile = File("src/main/res/mipmap-xxxhdpi/ic_michie_$i.png")

      // Deduplication verification: canonical launcher assets live in mipmap-xxxhdpi, duplicate drawable copies removed
      assertFalse("Drawable ic_michie_$i.png should be deduplicated", drawableFile.exists())
      assertTrue("Mipmap ic_michie_$i.png must exist", mipmapFile.exists())

      val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(mipmapFile.absolutePath, options)
      assertEquals("Width of ic_michie_$i must be 512", 512, options.outWidth)
      assertEquals("Height of ic_michie_$i must be 512", 512, options.outHeight)
    }
  }
}
