package echo.music.iad1tya.utils

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import timber.log.Timber

enum class AppIconType(val value: Int) {
  DEFAULT(0),
  MICHIE_1(20),
  MICHIE_2(21),
  MICHIE_3(22),
  MICHIE_4(23),
  MICHIE_5(24),
  MICHIE_6(25),
  MICHIE_7(26),
  MICHIE_8(27)
}

object IconUtils {
  val iconComponentMap: Map<AppIconType, String> = mapOf(
    AppIconType.DEFAULT to "echo.music.iad1tya.MainActivityAlias",
    AppIconType.MICHIE_1 to "echo.music.iad1tya.MainActivityMichie1",
    AppIconType.MICHIE_2 to "echo.music.iad1tya.MainActivityMichie2",
    AppIconType.MICHIE_3 to "echo.music.iad1tya.MainActivityMichie3",
    AppIconType.MICHIE_4 to "echo.music.iad1tya.MainActivityMichie4",
    AppIconType.MICHIE_5 to "echo.music.iad1tya.MainActivityMichie5",
    AppIconType.MICHIE_6 to "echo.music.iad1tya.MainActivityMichie6",
    AppIconType.MICHIE_7 to "echo.music.iad1tya.MainActivityMichie7",
    AppIconType.MICHIE_8 to "echo.music.iad1tya.MainActivityMichie8"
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
