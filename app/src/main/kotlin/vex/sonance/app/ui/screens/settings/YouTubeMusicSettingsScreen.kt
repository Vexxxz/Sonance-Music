/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import vex.sonance.app.R
import vex.sonance.app.constants.AccountChannelHandleKey
import vex.sonance.app.constants.AccountEmailKey
import vex.sonance.app.constants.AccountNameKey
import vex.sonance.app.constants.InnerTubeCookieKey
import vex.sonance.app.constants.UseLoginForBrowse
import vex.sonance.app.constants.YtmSyncKey
import vex.sonance.app.ui.component.DefaultDialog
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageSettingsGroup
import vex.sonance.app.ui.component.StageSettingsNavRow
import vex.sonance.app.ui.component.StageSettingsScaffold
import vex.sonance.app.ui.component.StageSettingsToggleRow
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.viewmodels.AccountSettingsViewModel
import vex.sonance.app.viewmodels.HomeViewModel
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.utils.hasSupportedYouTubeAuthCookie

/** Settings screen for managing the connected YouTube Music account and library sync. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubeMusicSettingsScreen(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
) {
  val context = LocalContext.current
  val homeViewModel: HomeViewModel = hiltViewModel()
  val accountSettingsViewModel: AccountSettingsViewModel = hiltViewModel()

  val (innerTubeCookie, onInnerTubeCookieChange) = rememberPreference(InnerTubeCookieKey, "")
  val (accountNamePref) = rememberPreference(AccountNameKey, "")
  val (accountEmail) = rememberPreference(AccountEmailKey, "")
  val (accountChannelHandle) = rememberPreference(AccountChannelHandleKey, "")

  val accountName by homeViewModel.accountName.collectAsState()
  val accountImageUrl by homeViewModel.accountImageUrl.collectAsState()
  val isLoggedIn = remember(innerTubeCookie) { hasSupportedYouTubeAuthCookie(innerTubeCookie) }
  val displayName =
    remember(accountNamePref, accountName) {
      accountNamePref.ifBlank { if (accountName != "Guest") accountName else "YouTube Music" }
    }

  var showLogoutDialog by remember { mutableStateOf(false) }

  StageSettingsScaffold(
    kicker = stringResource(R.string.ytm_account_section),
    title = "YouTube Music",
    navController = navController,
  ) {
    YouTubeAccountSection(
      isLoggedIn = isLoggedIn,
      displayName = displayName,
      accountImageUrl = accountImageUrl,
      accountEmail = accountEmail,
      accountChannelHandle = accountChannelHandle,
      onLogin = { navController.navigate("login") },
      onSwitchChannel = { navController.navigate("login?switchChannel=true") },
      onRequestLogout = { showLogoutDialog = true },
    )

    YouTubeSyncSection(isLoggedIn = isLoggedIn)
  }

  if (showLogoutDialog) {
    YouTubeLogoutDialog(
      onDismiss = { showLogoutDialog = false },
      onKeepData = {
        accountSettingsViewModel.logoutKeepData(context, onInnerTubeCookieChange)
        showLogoutDialog = false
        navController.navigateUp()
      },
      onClearData = {
        accountSettingsViewModel.logoutAndClearSyncedContent(context, onInnerTubeCookieChange)
        showLogoutDialog = false
        navController.navigateUp()
      },
    )
  }
}

@Composable
private fun YouTubeAccountSection(
  isLoggedIn: Boolean,
  displayName: String,
  accountImageUrl: String?,
  accountEmail: String,
  accountChannelHandle: String,
  onLogin: () -> Unit,
  onSwitchChannel: () -> Unit,
  onRequestLogout: () -> Unit,
) {
  val colors = SonanceStageTokens.colors

  StageSettingsGroup(title = stringResource(R.string.ytm_account_section)) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .clip(SonanceStageTokens.shapes.sleeve)
          .background(colors.tray)
          .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.sleeve)
          .padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (isLoggedIn && !accountImageUrl.isNullOrBlank()) {
        AsyncImage(
          model = accountImageUrl,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.size(46.dp).clip(CircleShape).border(1.dp, colors.borderStrong, CircleShape),
        )
      } else {
        Icon(
          painter = painterResource(R.drawable.ic_youtube_music),
          contentDescription = null,
          tint = Color.Unspecified,
          modifier = Modifier.size(42.dp),
        )
      }
      Spacer(Modifier.width(14.dp))
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = if (isLoggedIn) displayName else stringResource(R.string.ytm_not_connected),
          style = SonanceStageTokens.type.title.copy(fontWeight = FontWeight.SemiBold),
          color = colors.inkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val secondaryText =
          if (isLoggedIn) {
            accountEmail.ifBlank {
              accountChannelHandle.ifBlank { stringResource(R.string.ytm_active_account) }
            }
          } else {
            stringResource(R.string.ytm_signin_google_desc)
          }
        Text(
          text = secondaryText,
          style = SonanceStageTokens.type.caption,
          color = colors.inkSecondary,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    if (isLoggedIn) {
      StageSettingsNavRow(
        iconRes = R.drawable.account,
        title = stringResource(R.string.ytm_switch_channel),
        subtitle = stringResource(R.string.ytm_switch_channel_desc),
        onClick = onSwitchChannel,
      )
      StageSurfaceRow(onClick = onRequestLogout) {
        Icon(
          painter = painterResource(R.drawable.logout),
          contentDescription = null,
          tint = colors.error,
          modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = stringResource(R.string.action_logout),
            style = SonanceStageTokens.type.labelStrong,
            color = colors.error,
          )
          Text(
            text = stringResource(R.string.ytm_logout_desc),
            style = SonanceStageTokens.type.caption,
            color = colors.inkSecondary,
          )
        }
        Spacer(Modifier.width(8.dp))
        StageActionButton(
          label = stringResource(R.string.action_logout),
          onClick = onRequestLogout,
          tone = StageButtonTone.Danger,
        )
      }
    } else {
      StageSettingsNavRow(
        iconRes = R.drawable.login,
        title = stringResource(R.string.action_login),
        subtitle = stringResource(R.string.ytm_login_google_direct_desc),
        valueBadge = stringResource(R.string.action_login),
        onClick = onLogin,
      )
    }
  }
}

@Composable
private fun YouTubeSyncSection(isLoggedIn: Boolean) {
  val (useLoginForBrowse, onUseLoginForBrowseChange) = rememberPreference(UseLoginForBrowse, true)
  val (ytmSync, onYtmSyncChange) = rememberPreference(YtmSyncKey, true)

  StageSettingsGroup(title = stringResource(R.string.ytm_sync_content_section)) {
    StageSettingsToggleRow(
      iconRes = R.drawable.cached,
      title = stringResource(R.string.yt_sync),
      subtitle = stringResource(R.string.ytm_sync_desc),
      checked = ytmSync,
      onCheckedChange = onYtmSyncChange,
      enabled = isLoggedIn,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.language,
      title = stringResource(R.string.use_login_for_browse),
      subtitle = stringResource(R.string.ytm_use_login_browse_desc),
      checked = useLoginForBrowse,
      onCheckedChange = { enabled ->
        YouTube.useLoginForBrowse = enabled
        onUseLoginForBrowseChange(enabled)
      },
      enabled = isLoggedIn,
    )
  }
}

@Composable
private fun YouTubeLogoutDialog(
  onDismiss: () -> Unit,
  onKeepData: () -> Unit,
  onClearData: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  DefaultDialog(
    onDismiss = onDismiss,
    title = {
      Text(
        text = stringResource(R.string.action_logout),
        style = SonanceStageTokens.type.title.copy(fontSize = 18.sp),
        color = colors.inkPrimary,
      )
    },
    buttons = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        StageActionButton(
          label = stringResource(R.string.ytm_logout_keep_data),
          onClick = onKeepData,
          modifier = Modifier.fillMaxWidth(),
          fillWidth = true,
          tone = StageButtonTone.Secondary,
        )
        StageActionButton(
          label = stringResource(R.string.ytm_logout_clear_data),
          onClick = onClearData,
          modifier = Modifier.fillMaxWidth(),
          fillWidth = true,
          tone = StageButtonTone.Danger,
        )
        StageActionButton(
          label = stringResource(android.R.string.cancel),
          onClick = onDismiss,
          modifier = Modifier.fillMaxWidth(),
          fillWidth = true,
          tone = StageButtonTone.Ghost,
        )
      }
    },
  ) {
    Text(
      text = stringResource(R.string.ytm_logout_dialog_desc),
      style = SonanceStageTokens.type.body,
      color = colors.inkSecondary,
    )
  }
}
