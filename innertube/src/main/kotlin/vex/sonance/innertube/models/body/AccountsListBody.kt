package vex.sonance.innertube.models.body

import kotlinx.serialization.Serializable
import vex.sonance.innertube.models.Context

@Serializable
data class AccountsListBody(
  val context: Context,
  val requestType: String = "ACCOUNTS_LIST_REQUEST_TYPE_CHANNEL_SWITCHER",
  val callCircumstance: String = "SWITCHING_USERS_FULL",
)
