package vex.sonance.app.ui.screens.settings

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import dagger.hilt.android.EntryPointAccessors
import vex.sonance.app.R
import vex.sonance.app.cloud.CloudEntryPoint
import vex.sonance.app.constants.DiscordNameKey
import vex.sonance.app.constants.DiscordTokenKey
import vex.sonance.app.constants.DiscordUsernameKey
import vex.sonance.app.ui.component.StageSettingsGroup
import vex.sonance.app.ui.component.StageSettingsNavRow
import vex.sonance.app.ui.component.StageSettingsScaffold
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.rememberPreference

/**
 * Hub screen for managing social integrations and self-hosted music servers.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSettingsScreen(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
  highlightKey: String? = null,
) {
  val context = LocalContext.current
  val highlightMatch = highlightKey?.lowercase()

  val cloudEntryPoint = remember {
    EntryPointAccessors.fromApplication(context.applicationContext, CloudEntryPoint::class.java)
  }
  val navidromeRepo = remember { cloudEntryPoint.navidromeRepository() }
  val jellyfinRepo = remember { cloudEntryPoint.jellyfinRepository() }

  val navidromeConnected by navidromeRepo.isLoggedInFlow.collectAsState()
  val navidromeServer by navidromeRepo.serverUrlFlow.collectAsState()
  val navidromeUser by navidromeRepo.usernameFlow.collectAsState()

  val jellyfinConnected by jellyfinRepo.isLoggedInFlow.collectAsState()
  val jellyfinServer by jellyfinRepo.serverUrlFlow.collectAsState()
  val jellyfinUser by jellyfinRepo.usernameFlow.collectAsState()

  StageSettingsScaffold(
    kicker = "INTEGRASI & SERVER",
    title = stringResource(R.string.integrations_and_servers),
    subtitle = "Hubungkan Discord Rich Presence, Last.fm, dan server pribadi.",
    navController = navController,
  ) {
    AccountIntegrationsSection(navController = navController, highlightMatch = highlightMatch)

    PrivateServersSection(
      navController = navController,
      navidromeConnected = navidromeConnected,
      navidromeServer = navidromeServer,
      navidromeUser = navidromeUser,
      jellyfinConnected = jellyfinConnected,
      jellyfinServer = jellyfinServer,
      jellyfinUser = jellyfinUser,
    )
  }
}

@Composable
private fun AccountIntegrationsSection(
  navController: NavController,
  highlightMatch: String?,
) {
  val (discordToken) = rememberPreference(DiscordTokenKey, "")
  val (discordName) = rememberPreference(DiscordNameKey, "")
  val (discordUsername) = rememberPreference(DiscordUsernameKey, "")

  val discordDisplayName = discordName.ifBlank { discordUsername }
  val isDiscordConnected = discordToken.isNotBlank()
  val discordSubtitle =
    when {
      !isDiscordConnected -> stringResource(R.string.discord_integration_desc)
      discordDisplayName.isNotBlank() ->
        stringResource(R.string.status_connected_user, discordDisplayName)
      else -> stringResource(R.string.status_connected)
    }

  StageSettingsGroup(title = stringResource(R.string.integrations)) {
    StageSettingsNavRow(
      iconRes = R.drawable.discord,
      title = stringResource(R.string.discord),
      subtitle = discordSubtitle,
      valueBadge = if (isDiscordConnected) stringResource(R.string.status_active).uppercase() else null,
      selected = highlightMatch?.contains("discord") == true,
      shape = SonanceStageTokens.shapes.sleeve,
      onClick = { navController.navigate("settings/discord") },
    )
    StageSettingsNavRow(
      iconRes = R.drawable.ic_lastfm,
      title = stringResource(R.string.lastfm_integration),
      subtitle = stringResource(R.string.lastfm_integration_desc),
      selected = highlightMatch?.contains("lastfm") == true,
      shape = SonanceStageTokens.shapes.sleeveMirror,
      onClick = { navController.navigate("settings/lastfm") },
    )
  }
}

@Composable
private fun PrivateServersSection(
  navController: NavController,
  navidromeConnected: Boolean,
  navidromeServer: String?,
  navidromeUser: String?,
  jellyfinConnected: Boolean,
  jellyfinServer: String?,
  jellyfinUser: String?,
) {
  StageSettingsGroup(title = stringResource(R.string.private_music_servers)) {
    StageSettingsNavRow(
      iconRes = R.drawable.ic_navidrome_md3,
      title = stringResource(R.string.subsonic_navidrome),
      subtitle =
        if (navidromeConnected) "${navidromeServer.orEmpty()} (${navidromeUser.orEmpty()})"
        else stringResource(R.string.subsonic_navidrome_desc),
      valueBadge = if (navidromeConnected) stringResource(R.string.status_connected).uppercase() else null,
      selected = navidromeConnected,
      shape = SonanceStageTokens.shapes.sleeve,
      onClick = {
        val route =
          if (navidromeConnected) "settings/navidrome_dashboard" else "settings/navidrome_login"
        navController.navigate(route)
      },
    )
    StageSettingsNavRow(
      iconRes = R.drawable.ic_jellyfin,
      title = stringResource(R.string.jellyfin_server),
      subtitle =
        if (jellyfinConnected) "${jellyfinServer.orEmpty()} (${jellyfinUser.orEmpty()})"
        else stringResource(R.string.jellyfin_desc),
      valueBadge = if (jellyfinConnected) stringResource(R.string.status_connected).uppercase() else null,
      selected = jellyfinConnected,
      shape = SonanceStageTokens.shapes.sleeveMirror,
      onClick = {
        val route =
          if (jellyfinConnected) "settings/jellyfin_dashboard" else "settings/jellyfin_login"
        navController.navigate(route)
      },
    )
  }
}
