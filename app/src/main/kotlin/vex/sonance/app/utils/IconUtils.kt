package vex.sonance.app.utils

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.annotation.StyleRes
import timber.log.Timber
import vex.sonance.app.R
import vex.sonance.app.ui.theme.SonanceThemeId

enum class AppIconType(
  val themeId: SonanceThemeId,
  @DrawableRes val previewRes: Int,
  val componentClassName: String,
  @StyleRes val splashThemeRes: Int,
) {
  OBSIDIAN(
    themeId = SonanceThemeId.OBSIDIAN,
    previewRes = R.drawable.ic_launcher_preview,
    componentClassName = "vex.sonance.app.MainActivityAlias",
    splashThemeRes = R.style.SonanceSplash,
  ),
  MIDNIGHT_ABYSS(
    themeId = SonanceThemeId.MIDNIGHT_ABYSS,
    previewRes = R.drawable.ic_matrix_oceanic_preview,
    componentClassName = "vex.sonance.app.MainActivityMatrixOceanic",
    splashThemeRes = R.style.SonanceSplash_Oceanic,
  ),
  COSMIC_AMETHYST(
    themeId = SonanceThemeId.COSMIC_AMETHYST,
    previewRes = R.drawable.ic_matrix_amethyst_preview,
    componentClassName = "vex.sonance.app.MainActivityMatrixAmethyst",
    splashThemeRes = R.style.SonanceSplash_Amethyst,
  ),
  ROAST_TIMBER(
    themeId = SonanceThemeId.ROAST_TIMBER,
    previewRes = R.drawable.ic_theme_roast_timber_preview,
    componentClassName = "vex.sonance.app.MainActivityThemeRoastTimber",
    splashThemeRes = R.style.SonanceSplash_Timber,
  ),
  ALPINE_GLADE(
    themeId = SonanceThemeId.ALPINE_GLADE,
    previewRes = R.drawable.ic_theme_alpine_glade_preview,
    componentClassName = "vex.sonance.app.MainActivityThemeAlpineGlade",
    splashThemeRes = R.style.SonanceSplash_Alpine,
  ),
  MATCHA_MIST(
    themeId = SonanceThemeId.MATCHA_MIST,
    previewRes = R.drawable.ic_theme_matcha_mist_preview,
    componentClassName = "vex.sonance.app.MainActivityThemeMatchaMist",
    splashThemeRes = R.style.SonanceSplash_Matcha,
  ),
  TERRACOTTA_DAWN(
    themeId = SonanceThemeId.TERRACOTTA_DAWN,
    previewRes = R.drawable.ic_theme_terracotta_dawn_preview,
    componentClassName = "vex.sonance.app.MainActivityThemeTerracottaDawn",
    splashThemeRes = R.style.SonanceSplash_Terracotta,
  ),
  SAKURA_PETAL(
    themeId = SonanceThemeId.SAKURA_PETAL,
    previewRes = R.drawable.ic_theme_sakura_petal_preview,
    componentClassName = "vex.sonance.app.MainActivityThemeSakuraPetal",
    splashThemeRes = R.style.SonanceSplash_Sakura,
  );

  companion object {
    fun fromThemeId(themeId: SonanceThemeId): AppIconType =
      entries.firstOrNull { it.themeId == themeId } ?: OBSIDIAN

    fun fromString(value: String?): AppIconType =
      when (value?.uppercase()) {
        "DEFAULT",
        "OBSIDIAN" -> OBSIDIAN
        "OCEANIC_PULSE",
        "MIDNIGHT_ABYSS" -> MIDNIGHT_ABYSS
        "VELVET_AMETHYST",
        "COSMIC_AMETHYST" -> COSMIC_AMETHYST
        else -> entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: OBSIDIAN
      }
  }
}

object IconUtils {
  @Volatile private var pendingIconType: AppIconType? = null

  fun iconForTheme(themeId: SonanceThemeId): AppIconType = AppIconType.fromThemeId(themeId)

  private fun isEffectivelyEnabled(
    pm: PackageManager,
    context: Context,
    entry: AppIconType,
  ): Boolean {
    val state = pm.getComponentEnabledSetting(ComponentName(context, entry.componentClassName))
    return state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
      (state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && entry == AppIconType.OBSIDIAN)
  }

  private fun enableComponent(pm: PackageManager, context: Context, iconType: AppIconType) {
    val targetComponent = ComponentName(context, iconType.componentClassName)
    try {
      if (
        pm.getComponentEnabledSetting(targetComponent) !=
          PackageManager.COMPONENT_ENABLED_STATE_ENABLED
      ) {
        pm.setComponentEnabledSetting(
          targetComponent,
          PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
          PackageManager.DONT_KILL_APP,
        )
      }
    } catch (e: Exception) {
      Timber.e(e, "Failed to enable target icon alias: %s", iconType.componentClassName)
    }
  }

  /**
   * Enables [iconType] immediately without disabling the currently active launcher alias yet,
   * deferring cleanup to [flushPendingIconSync] when the app moves to background so cold-start
   * launcher tasks (e.g. right after Clear Data) are not killed by the system.
   */
  fun scheduleIconSync(context: Context, iconType: AppIconType) {
    val pm = context.packageManager
    enableComponent(pm, context, iconType)
    val hasOtherEnabledAlias =
      AppIconType.entries.any { entry ->
        entry != iconType && isEffectivelyEnabled(pm, context, entry)
      }
    pendingIconType = if (hasOtherEnabledAlias) iconType else null
  }

  fun flushPendingIconSync(context: Context) {
    val target = pendingIconType ?: return
    pendingIconType = null
    setIcon(context, target)
  }

  fun setIcon(context: Context, iconType: AppIconType) {
    pendingIconType = null
    val pm = context.packageManager

    // 1. Enable target component FIRST so at least one launcher component is always active
    enableComponent(pm, context, iconType)

    // 2. Disable all other launcher components
    AppIconType.entries.forEach { entry ->
      if (entry != iconType) {
        val component = ComponentName(context, entry.componentClassName)
        try {
          if (
            pm.getComponentEnabledSetting(component) !=
              PackageManager.COMPONENT_ENABLED_STATE_DISABLED
          ) {
            pm.setComponentEnabledSetting(
              component,
              PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
              PackageManager.DONT_KILL_APP,
            )
          }
        } catch (e: Exception) {
          Timber.e(e, "Failed to disable icon alias: %s", entry.componentClassName)
        }
      }
    }
  }

  @StyleRes fun splashThemeRes(iconType: AppIconType): Int = iconType.splashThemeRes

  fun syncSplashTheme(activity: Activity, iconType: AppIconType) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      runCatching {
        activity.splashScreen.setSplashScreenTheme(iconType.splashThemeRes)
      }
        .onFailure {
          Timber.w(it, "Failed to update system splash screen theme for %s", iconType.name)
        }
    }
  }

  fun syncThemeIconAndSplash(activity: Activity, themeId: SonanceThemeId) {
    val iconType = iconForTheme(themeId)
    setIcon(activity, iconType)
    syncSplashTheme(activity, iconType)
  }

  fun syncIconState(context: Context, iconType: AppIconType) {
    scheduleIconSync(context, iconType)
  }
}
