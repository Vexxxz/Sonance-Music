package vex.sonance.innertube.models.body

import kotlinx.serialization.Serializable
import vex.sonance.innertube.models.Context

@Serializable
data class AccountMenuBody(
  val context: Context,
  val deviceTheme: String = "DEVICE_THEME_SELECTED",
  val userInterfaceTheme: String = "USER_INTERFACE_THEME_DARK",
)
