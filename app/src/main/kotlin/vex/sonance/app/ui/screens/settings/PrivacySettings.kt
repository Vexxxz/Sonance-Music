package vex.sonance.app.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import vex.sonance.app.LocalDatabase
import vex.sonance.app.R
import vex.sonance.app.constants.DisableScreenshotKey
import vex.sonance.app.constants.PauseListenHistoryKey
import vex.sonance.app.constants.PauseSearchHistoryKey
import vex.sonance.app.ui.component.DefaultDialog
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageSettingsGroup
import vex.sonance.app.ui.component.StageSettingsNavRow
import vex.sonance.app.ui.component.StageSettingsScaffold
import vex.sonance.app.ui.component.StageSettingsToggleRow
import vex.sonance.app.ui.component.StageStatusStrip
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.rememberPreference

private enum class HistoryClearTarget {
  LISTEN,
  SEARCH,
}

/** Settings screen for listening/search history retention and screen capture protection. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacySettings(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
  highlightKey: String? = null,
) {
  val database = LocalDatabase.current
  val highlightLower = highlightKey?.lowercase().orEmpty()
  var clearTarget by remember { mutableStateOf<HistoryClearTarget?>(null) }
  var statusBanner by remember { mutableStateOf<String?>(null) }

  clearTarget?.let { target ->
    val promptRes =
      when (target) {
        HistoryClearTarget.LISTEN -> R.string.clear_listen_history_confirm
        HistoryClearTarget.SEARCH -> R.string.clear_search_history_confirm
      }
    ConfirmHistoryClearDialog(
      message = stringResource(promptRes),
      onDismiss = { clearTarget = null },
      onConfirm = {
        clearTarget = null
        database.query {
          when (target) {
            HistoryClearTarget.LISTEN -> clearListenHistory()
            HistoryClearTarget.SEARCH -> clearSearchHistory()
          }
        }
        statusBanner =
          when (target) {
            HistoryClearTarget.LISTEN -> "Riwayat pemutaran dibersihkan."
            HistoryClearTarget.SEARCH -> "Riwayat pencarian dibersihkan."
          }
      },
    )
  }

  StageSettingsScaffold(
    kicker = "KEAMANAN & JEJAK",
    title = stringResource(R.string.privacy),
    subtitle = "Kontrol riwayat aktivitas dan perlindungan tangkapan layar.",
    navController = navController,
  ) {
    statusBanner?.let { msg ->
      StageStatusStrip(
        message = msg,
        isSuccess = true,
        actionLabel = "Tutup",
        onAction = { statusBanner = null },
      )
    }

    ActivityHistorySection(
      highlightLower = highlightLower,
      onRequestClearListen = { clearTarget = HistoryClearTarget.LISTEN },
      onRequestClearSearch = { clearTarget = HistoryClearTarget.SEARCH },
    )
    ScreenSecuritySection(highlightLower = highlightLower)
  }
}

@Composable
private fun ActivityHistorySection(
  highlightLower: String,
  onRequestClearListen: () -> Unit,
  onRequestClearSearch: () -> Unit,
) {
  val (pauseListenHistory, onPauseListenHistoryChange) =
    rememberPreference(PauseListenHistoryKey, false)
  val (pauseSearchHistory, onPauseSearchHistoryChange) =
    rememberPreference(PauseSearchHistoryKey, false)

  StageSettingsGroup(title = stringResource(R.string.privacy_activity_history)) {
    StageSettingsToggleRow(
      iconRes = R.drawable.history,
      title = stringResource(R.string.pause_listen_history),
      subtitle = stringResource(R.string.pause_listen_history_desc),
      checked = pauseListenHistory,
      onCheckedChange = onPauseListenHistoryChange,
      selected = highlightLower.contains("listen") || highlightLower.contains("riwayat"),
      shape = SonanceStageTokens.shapes.sleeve,
    )
    StageSettingsNavRow(
      iconRes = R.drawable.delete_history,
      title = stringResource(R.string.clear_listen_history),
      subtitle = stringResource(R.string.clear_listen_history_desc),
      valueBadge = stringResource(R.string.delete).uppercase(),
      onClick = onRequestClearListen,
      shape = SonanceStageTokens.shapes.row,
    )
    StageSettingsToggleRow(
      iconRes = R.drawable.search_off,
      title = stringResource(R.string.pause_search_history),
      subtitle = stringResource(R.string.pause_search_history_desc),
      checked = pauseSearchHistory,
      onCheckedChange = onPauseSearchHistoryChange,
      shape = SonanceStageTokens.shapes.row,
    )
    StageSettingsNavRow(
      iconRes = R.drawable.clear_all,
      title = stringResource(R.string.clear_search_history),
      subtitle = stringResource(R.string.clear_search_history_desc),
      valueBadge = stringResource(R.string.delete).uppercase(),
      onClick = onRequestClearSearch,
      shape = SonanceStageTokens.shapes.sleeveMirror,
    )
  }
}

@Composable
private fun ScreenSecuritySection(highlightLower: String) {
  val (disableScreenshot, onDisableScreenshotChange) =
    rememberPreference(DisableScreenshotKey, false)

  StageSettingsGroup(title = stringResource(R.string.screen_security)) {
    StageSettingsToggleRow(
      iconRes = R.drawable.screenshot,
      title = stringResource(R.string.disable_screenshot),
      subtitle = stringResource(R.string.disable_screenshot_desc),
      checked = disableScreenshot,
      onCheckedChange = onDisableScreenshotChange,
      selected = highlightLower.contains("screenshot") || highlightLower.contains("layar"),
      shape = SonanceStageTokens.shapes.sleeve,
    )
  }
}

@Composable
private fun ConfirmHistoryClearDialog(
  message: String,
  onDismiss: () -> Unit,
  onConfirm: () -> Unit,
) {
  DefaultDialog(
    onDismiss = onDismiss,
    title = { Text("Konfirmasi Hapus") },
    content = {
      Text(
        text = message,
        style = SonanceStageTokens.type.body,
        color = SonanceStageTokens.colors.inkSecondary,
      )
    },
    buttons = {
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
      ) {
        StageActionButton(
          label = stringResource(android.R.string.cancel),
          onClick = onDismiss,
          tone = StageButtonTone.Ghost,
          minHeight = 40.dp,
          shape = SonanceStageTokens.shapes.tag,
        )
        StageActionButton(
          label = stringResource(R.string.delete),
          onClick = onConfirm,
          tone = StageButtonTone.Danger,
          minHeight = 40.dp,
          shape = SonanceStageTokens.shapes.tag,
        )
      }
    },
  )
}
