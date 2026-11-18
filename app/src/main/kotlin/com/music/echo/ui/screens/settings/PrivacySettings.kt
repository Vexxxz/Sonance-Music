package echo.music.iad1tya.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.DisableScreenshotKey
import echo.music.iad1tya.constants.PauseListenHistoryKey
import echo.music.iad1tya.constants.PauseSearchHistoryKey
import echo.music.iad1tya.ui.component.DefaultDialog
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.SonanceCard
import echo.music.iad1tya.ui.component.SonanceDivider
import echo.music.iad1tya.ui.component.SonanceNavRow
import echo.music.iad1tya.ui.component.SonanceSectionHeader
import echo.music.iad1tya.ui.component.SonanceToggleRow
import echo.music.iad1tya.ui.theme.SonanceColors
import echo.music.iad1tya.ui.component.Material3SettingsGroup
import echo.music.iad1tya.ui.component.Material3SettingsItem
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.rememberPreference

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacySettings(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  highlightKey: String? = null
) {
  val scrollState = androidx.compose.foundation.rememberScrollState()

  val database = LocalDatabase.current
  val (pauseListenHistory, onPauseListenHistoryChange) =
    rememberPreference(key = PauseListenHistoryKey, defaultValue = false)
  val (pauseSearchHistory, onPauseSearchHistoryChange) =
    rememberPreference(key = PauseSearchHistoryKey, defaultValue = false)
  val (disableScreenshot, onDisableScreenshotChange) =
    rememberPreference(key = DisableScreenshotKey, defaultValue = false)

  var showClearListenHistoryDialog by remember { mutableStateOf(false) }

  if (showClearListenHistoryDialog) {
    DefaultDialog(
      onDismiss = { showClearListenHistoryDialog = false },
      content = {
        Text(
          text = stringResource(R.string.clear_listen_history_confirm),
          style = MaterialTheme.typography.bodyLarge,
          modifier = Modifier.padding(horizontal = 18.dp),
        )
      },
      buttons = {
        TextButton(
          onClick = { showClearListenHistoryDialog = false },
        ) {
          Text(text = stringResource(android.R.string.cancel))
        }

        TextButton(
          onClick = {
            showClearListenHistoryDialog = false
            database.query { clearListenHistory() }
          },
        ) {
          Text(text = stringResource(android.R.string.ok))
        }
      },
    )
  }

  var showClearSearchHistoryDialog by remember { mutableStateOf(false) }

  if (showClearSearchHistoryDialog) {
    DefaultDialog(
      onDismiss = { showClearSearchHistoryDialog = false },
      content = {
        Text(
          text = stringResource(R.string.clear_search_history_confirm),
          style = MaterialTheme.typography.bodyLarge,
          modifier = Modifier.padding(horizontal = 18.dp),
        )
      },
      buttons = {
        TextButton(
          onClick = { showClearSearchHistoryDialog = false },
        ) {
          Text(text = stringResource(android.R.string.cancel))
        }

        TextButton(
          onClick = {
            showClearSearchHistoryDialog = false
            database.query { clearSearchHistory() }
          },
        ) {
          Text(text = stringResource(android.R.string.ok))
        }
      },
    )
  }

  Column(
    Modifier.windowInsetsPadding(
        LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal)
      )
      .verticalScroll(scrollState)
      .padding(horizontal = 16.dp)
  ) {
    Spacer(
      Modifier.windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top))
    )

    Spacer(modifier = Modifier.height(16.dp))

    // 1. RIWAYAT & AKTIVITAS
    SonanceSectionHeader("Riwayat dan Jejak Aktivitas")
    SonanceCard {
      SonanceToggleRow(
        icon = painterResource(R.drawable.history),
        title = stringResource(R.string.pause_listen_history),
        subtitle = stringResource(R.string.pause_listen_history_desc),
        checked = pauseListenHistory,
        onCheckedChange = onPauseListenHistoryChange
      )
      SonanceDivider()
      SonanceNavRow(
        icon = painterResource(R.drawable.delete_history),
        title = stringResource(R.string.clear_listen_history),
        subtitle = stringResource(R.string.clear_listen_history_desc),
        value = "Hapus",
        onClick = { showClearListenHistoryDialog = true }
      )
      SonanceDivider()
      SonanceToggleRow(
        icon = painterResource(R.drawable.search_off),
        title = stringResource(R.string.pause_search_history),
        subtitle = stringResource(R.string.pause_search_history_desc),
        checked = pauseSearchHistory,
        onCheckedChange = onPauseSearchHistoryChange
      )
      SonanceDivider()
      SonanceNavRow(
        icon = painterResource(R.drawable.clear_all),
        title = stringResource(R.string.clear_search_history),
        subtitle = stringResource(R.string.clear_search_history_desc),
        value = "Hapus",
        onClick = { showClearSearchHistoryDialog = true }
      )
    }

    Spacer(modifier = Modifier.height(18.dp))

    // 2. KEAMANAN & PRIVASI SISTEM
    SonanceSectionHeader("Keamanan dan Tampilan")
    SonanceCard {
      SonanceToggleRow(
        icon = painterResource(R.drawable.screenshot),
        title = stringResource(R.string.disable_screenshot),
        subtitle = stringResource(R.string.disable_screenshot_desc),
        checked = disableScreenshot,
        onCheckedChange = onDisableScreenshotChange
      )
    }
    Spacer(modifier = Modifier.height(20.dp))

    Spacer(
      Modifier.windowInsetsPadding(
        LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom)
      )
    )
  }

  TopAppBar(
    title = { Text(stringResource(R.string.privacy)) },
    navigationIcon = {
      IconButton(
        onClick = navController::navigateUp,
        onLongClick = navController::backToMain,
      ) {
        Icon(
          painterResource(R.drawable.arrow_back),
          contentDescription = null,
        )
      }
    }
  )
}
