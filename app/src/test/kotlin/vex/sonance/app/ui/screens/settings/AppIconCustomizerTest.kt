package vex.sonance.app.ui.screens.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import vex.sonance.app.ui.theme.SonanceThemeId
import vex.sonance.app.utils.AppIconType
import vex.sonance.app.utils.IconUtils

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class AppIconCustomizerTest {

  @Test
  fun testManifestDeclaresAllThemeActivityAliases() {
    val manifestFile = File("src/main/AndroidManifest.xml")
    assertTrue("AndroidManifest.xml must exist", manifestFile.exists())
    val content = manifestFile.readText()

    val aliases =
      listOf(
        ".MainActivityAlias" to "@mipmap/ic_launcher",
        ".MainActivityMatrixOceanic" to "@mipmap/ic_matrix_oceanic",
        ".MainActivityMatrixAmethyst" to "@mipmap/ic_matrix_amethyst",
        ".MainActivityThemeRoastTimber" to "@mipmap/ic_theme_roast_timber",
        ".MainActivityThemeAlpineGlade" to "@mipmap/ic_theme_alpine_glade",
        ".MainActivityThemeMatchaMist" to "@mipmap/ic_theme_matcha_mist",
        ".MainActivityThemeTerracottaDawn" to "@mipmap/ic_theme_terracotta_dawn",
        ".MainActivityThemeSakuraPetal" to "@mipmap/ic_theme_sakura_petal",
      )

    for ((aliasName, iconRes) in aliases) {
      assertTrue(
        "Manifest must declare $aliasName",
        content.contains("android:name=\"$aliasName\""),
      )
      assertTrue(
        "Alias $aliasName must use icon $iconRes",
        content.contains("android:icon=\"$iconRes\""),
      )
      assertTrue(
        "Alias $aliasName must target .MainActivity",
        content.contains("android:targetActivity=\".MainActivity\""),
      )
    }
  }

  @Test
  fun testDefaultAliasEnabledAndThemeAliasesDisabledByDefault() {
    val manifestFile = File("src/main/AndroidManifest.xml")
    val content = manifestFile.readText().replace("\r\n", "\n")

    val defaultBlock =
      content
        .substringAfter("android:name=\".MainActivityAlias\"")
        .substringBefore("</activity-alias>")
    assertTrue(
      "Default alias must be enabled in manifest",
      defaultBlock.contains("android:enabled=\"true\""),
    )

    val themeAliases =
      listOf(
        ".MainActivityMatrixOceanic",
        ".MainActivityMatrixAmethyst",
        ".MainActivityThemeRoastTimber",
        ".MainActivityThemeAlpineGlade",
        ".MainActivityThemeMatchaMist",
        ".MainActivityThemeTerracottaDawn",
        ".MainActivityThemeSakuraPetal",
      )

    for (aliasName in themeAliases) {
      val aliasBlock =
        content.substringAfter("android:name=\"$aliasName\"").substringBefore("</activity-alias>")
      assertTrue(
        "$aliasName must be disabled by default in manifest",
        aliasBlock.contains("android:enabled=\"false\""),
      )
    }
  }

  @Test
  fun testEveryThemeMapsToValidIconComponent() {
    for (themeId in SonanceThemeId.entries) {
      val iconType = IconUtils.iconForTheme(themeId)
      assertEquals(themeId, iconType.themeId)
      assertTrue(
        "Component name for $themeId must be valid",
        iconType.componentClassName.startsWith("vex.sonance.app.MainActivity"),
      )
    }

    assertEquals("vex.sonance.app.MainActivityAlias", AppIconType.OBSIDIAN.componentClassName)
    assertEquals(
      "vex.sonance.app.MainActivityMatrixOceanic",
      AppIconType.MIDNIGHT_ABYSS.componentClassName,
    )
    assertEquals(
      "vex.sonance.app.MainActivityMatrixAmethyst",
      AppIconType.COSMIC_AMETHYST.componentClassName,
    )
    assertEquals(
      "vex.sonance.app.MainActivityThemeRoastTimber",
      AppIconType.ROAST_TIMBER.componentClassName,
    )
    assertEquals(
      "vex.sonance.app.MainActivityThemeAlpineGlade",
      AppIconType.ALPINE_GLADE.componentClassName,
    )
    assertEquals(
      "vex.sonance.app.MainActivityThemeMatchaMist",
      AppIconType.MATCHA_MIST.componentClassName,
    )
    assertEquals(
      "vex.sonance.app.MainActivityThemeTerracottaDawn",
      AppIconType.TERRACOTTA_DAWN.componentClassName,
    )
    assertEquals(
      "vex.sonance.app.MainActivityThemeSakuraPetal",
      AppIconType.SAKURA_PETAL.componentClassName,
    )
  }

  @Test
  fun testSetIconEnablesOnlyTargetComponentAndDisablesOthers() {
    val context: Context = RuntimeEnvironment.getApplication()
    val pm = context.packageManager

    IconUtils.setIcon(context, AppIconType.COSMIC_AMETHYST)
    val amethystComp = ComponentName(context, AppIconType.COSMIC_AMETHYST.componentClassName)
    val defaultComp = ComponentName(context, AppIconType.OBSIDIAN.componentClassName)

    assertEquals(
      PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
      pm.getComponentEnabledSetting(amethystComp),
    )
    assertEquals(
      PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
      pm.getComponentEnabledSetting(defaultComp),
    )

    IconUtils.setIcon(context, AppIconType.OBSIDIAN)
    assertEquals(
      PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
      pm.getComponentEnabledSetting(defaultComp),
    )
    assertEquals(
      PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
      pm.getComponentEnabledSetting(amethystComp),
    )
  }
}
