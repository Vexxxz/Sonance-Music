package echo.music.iad1tya.utils

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import echo.music.iad1tya.R
import timber.log.Timber

enum class AppIconType(
  val value: Int,
  @StringRes val titleRes: Int,
  @StringRes val descRes: Int,
  @DrawableRes val previewRes: Int
) {
  DEFAULT(
    0,
    R.string.app_icon_obsidian_sakura,
    R.string.app_icon_obsidian_sakura_desc,
    R.drawable.ic_launcher_preview
  ),
  CYBER_AURORA(
    1,
    R.string.app_icon_cyber_aurora,
    R.string.app_icon_cyber_aurora_desc,
    R.drawable.ic_matrix_aurora_preview
  ),
  VELVET_AMETHYST(
    2,
    R.string.app_icon_velvet_amethyst,
    R.string.app_icon_velvet_amethyst_desc,
    R.drawable.ic_matrix_amethyst_preview
  ),
  SUNSET_HORIZON(
    3,
    R.string.app_icon_sunset_horizon,
    R.string.app_icon_sunset_horizon_desc,
    R.drawable.ic_matrix_sunset_preview
  ),
  OCEANIC_PULSE(
    4,
    R.string.app_icon_oceanic_pulse,
    R.string.app_icon_oceanic_pulse_desc,
    R.drawable.ic_matrix_oceanic_preview
  ),
  STUDIO_CERAMIC(
    5,
    R.string.app_icon_studio_ceramic,
    R.string.app_icon_studio_ceramic_desc,
    R.drawable.ic_matrix_ceramic_preview
  )
}

object IconUtils {
  val iconComponentMap: Map<AppIconType, String> = mapOf(
    AppIconType.DEFAULT to "echo.music.iad1tya.MainActivityAlias",
    AppIconType.CYBER_AURORA to "echo.music.iad1tya.MainActivityMatrixAurora",
    AppIconType.VELVET_AMETHYST to "echo.music.iad1tya.MainActivityMatrixAmethyst",
    AppIconType.SUNSET_HORIZON to "echo.music.iad1tya.MainActivityMatrixSunset",
    AppIconType.OCEANIC_PULSE to "echo.music.iad1tya.MainActivityMatrixOceanic",
    AppIconType.STUDIO_CERAMIC to "echo.music.iad1tya.MainActivityMatrixCeramic"
  )

  fun setIcon(context: Context, iconType: AppIconType) {
    val pm = context.packageManager
    val targetClassName = iconComponentMap[iconType] ?: iconComponentMap[AppIconType.DEFAULT]!!
    val targetComponent = ComponentName(context, targetClassName)

    // 1. Enable target component FIRST so at least one launcher component is always active
    try {
      if (pm.getComponentEnabledSetting(targetComponent) != PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
        pm.setComponentEnabledSetting(
          targetComponent,
          PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
          PackageManager.DONT_KILL_APP
        )
      }
    } catch (e: Exception) {
      Timber.e(e, "Failed to enable target icon alias: %s", targetClassName)
    }

    // 2. Disable all other launcher components
    iconComponentMap.forEach { (type, className) ->
      if (className != targetClassName) {
        val component = ComponentName(context, className)
        try {
          if (pm.getComponentEnabledSetting(component) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
            pm.setComponentEnabledSetting(
              component,
              PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
              PackageManager.DONT_KILL_APP
            )
          }
        } catch (e: Exception) {
          Timber.e(e, "Failed to disable icon alias: %s", className)
        }
      }
    }
  }

  fun syncIconState(context: Context, iconType: AppIconType) {
    setIcon(context, iconType)
  }
}
