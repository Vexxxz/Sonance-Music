/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.ui.screens.settings

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.navigation.NavController
import vex.sonance.app.R
import vex.sonance.app.constants.DiscordActivityButton1CustomUrlKey
import vex.sonance.app.constants.DiscordActivityButton1EnabledKey
import vex.sonance.app.constants.DiscordActivityButton1LabelKey
import vex.sonance.app.constants.DiscordActivityButton1UrlSourceKey
import vex.sonance.app.constants.DiscordActivityButton2CustomUrlKey
import vex.sonance.app.constants.DiscordActivityButton2EnabledKey
import vex.sonance.app.constants.DiscordActivityButton2LabelKey
import vex.sonance.app.constants.DiscordActivityButton2UrlSourceKey
import vex.sonance.app.ui.component.StageSettingsChoiceDialog
import vex.sonance.app.ui.component.StageSettingsGroup
import vex.sonance.app.ui.component.StageSettingsNavRow
import vex.sonance.app.ui.component.StageSettingsScaffold
import vex.sonance.app.ui.component.StageSettingsToggleRow
import vex.sonance.app.ui.component.TextFieldDialog
import vex.sonance.app.utils.DiscordRPC
import vex.sonance.app.utils.rememberPreference

private val DISCORD_BUTTON_URL_SOURCES = listOf("songurl", "artisturl", "albumurl", "custom")

private sealed interface ExperimentalDialogState {
  data class TextEdit(val title: String, val initialValue: String, val onSave: (String) -> Unit) :
    ExperimentalDialogState

  data class UrlSourcePicker(
    val title: String,
    val currentSource: String,
    val onSelect: (String) -> Unit,
  ) : ExperimentalDialogState
}

/** Configuration screen for customizing Discord Rich Presence interactive activity buttons. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscordExperimental(navController: NavController) {
  val (button1Label, onButton1LabelChange) =
    rememberPreference(DiscordActivityButton1LabelKey, "Listen on YouTube Music")
  val (button1Enabled, onButton1EnabledChange) =
    rememberPreference(DiscordActivityButton1EnabledKey, true)
  val (button1UrlSource, onButton1UrlSourceChange) =
    rememberPreference(DiscordActivityButton1UrlSourceKey, "songurl")
  val (button1CustomUrl, onButton1CustomUrlChange) =
    rememberPreference(DiscordActivityButton1CustomUrlKey, "")

  val (button2Label, onButton2LabelChange) =
    rememberPreference(DiscordActivityButton2LabelKey, "Go to Sonance")
  val (button2Enabled, onButton2EnabledChange) =
    rememberPreference(DiscordActivityButton2EnabledKey, true)
  val (button2UrlSource, onButton2UrlSourceChange) =
    rememberPreference(DiscordActivityButton2UrlSourceKey, "custom")
  val (button2CustomUrl, onButton2CustomUrlChange) =
    rememberPreference(DiscordActivityButton2CustomUrlKey, DiscordRPC.SONANCE_WEB_URL)

  var dialogState by remember { mutableStateOf<ExperimentalDialogState?>(null) }

  DiscordExperimentalDialogs(state = dialogState, onDismiss = { dialogState = null })

  StageSettingsScaffold(
    kicker = stringResource(R.string.discord_integration),
    title = stringResource(R.string.experiment_settings),
    navController = navController,
  ) {
    DiscordButtonConfigSection(
      sectionTitle = stringResource(R.string.discord_rpc_btn1_section),
      toggleTitle = stringResource(R.string.discord_rpc_show_btn1),
      labelTitle = stringResource(R.string.discord_rpc_label_btn1),
      sourceTitle = stringResource(R.string.discord_rpc_source_btn1),
      customUrlTitle = stringResource(R.string.discord_rpc_custom_url_btn1),
      enabled = button1Enabled,
      label = button1Label,
      urlSource = button1UrlSource,
      customUrl = button1CustomUrl,
      onEnabledChange = onButton1EnabledChange,
      onEditLabel = { title ->
        dialogState = ExperimentalDialogState.TextEdit(title, button1Label, onButton1LabelChange)
      },
      onPickUrlSource = { title ->
        dialogState =
          ExperimentalDialogState.UrlSourcePicker(title, button1UrlSource, onButton1UrlSourceChange)
      },
      onEditCustomUrl = { title ->
        dialogState =
          ExperimentalDialogState.TextEdit(title, button1CustomUrl, onButton1CustomUrlChange)
      },
    )

    DiscordButtonConfigSection(
      sectionTitle = stringResource(R.string.discord_rpc_btn2_section),
      toggleTitle = stringResource(R.string.discord_rpc_show_btn2),
      labelTitle = stringResource(R.string.discord_rpc_label_btn2),
      sourceTitle = stringResource(R.string.discord_rpc_source_btn2),
      customUrlTitle = stringResource(R.string.discord_rpc_custom_url_btn2),
      enabled = button2Enabled,
      label = button2Label,
      urlSource = button2UrlSource,
      customUrl = button2CustomUrl,
      onEnabledChange = onButton2EnabledChange,
      onEditLabel = { title ->
        dialogState = ExperimentalDialogState.TextEdit(title, button2Label, onButton2LabelChange)
      },
      onPickUrlSource = { title ->
        dialogState =
          ExperimentalDialogState.UrlSourcePicker(title, button2UrlSource, onButton2UrlSourceChange)
      },
      onEditCustomUrl = { title ->
        dialogState =
          ExperimentalDialogState.TextEdit(title, button2CustomUrl, onButton2CustomUrlChange)
      },
    )
  }
}

@Composable
private fun DiscordButtonConfigSection(
  sectionTitle: String,
  toggleTitle: String,
  labelTitle: String,
  sourceTitle: String,
  customUrlTitle: String,
  enabled: Boolean,
  label: String,
  urlSource: String,
  customUrl: String,
  onEnabledChange: (Boolean) -> Unit,
  onEditLabel: (String) -> Unit,
  onPickUrlSource: (String) -> Unit,
  onEditCustomUrl: (String) -> Unit,
) {
  StageSettingsGroup(title = sectionTitle) {
    StageSettingsToggleRow(
      iconRes = R.drawable.add,
      title = toggleTitle,
      checked = enabled,
      onCheckedChange = onEnabledChange,
    )
    if (!enabled) return@StageSettingsGroup

    StageSettingsNavRow(
      iconRes = R.drawable.edit,
      title = labelTitle,
      valueBadge = label,
      onClick = { onEditLabel(labelTitle) },
    )
    StageSettingsNavRow(
      iconRes = R.drawable.link,
      title = sourceTitle,
      valueBadge = discordUrlSourceLabel(urlSource),
      onClick = { onPickUrlSource(sourceTitle) },
    )
    if (urlSource == "custom") {
      StageSettingsNavRow(
        iconRes = R.drawable.link,
        title = customUrlTitle,
        subtitle = customUrl.ifBlank { stringResource(R.string.status_empty_value) },
        onClick = { onEditCustomUrl(customUrlTitle) },
      )
    }
  }
}

@Composable
private fun DiscordExperimentalDialogs(
  state: ExperimentalDialogState?,
  onDismiss: () -> Unit,
) {
  when (state) {
    is ExperimentalDialogState.TextEdit ->
      TextFieldDialog(
        title = { Text(state.title) },
        icon = { Icon(painterResource(R.drawable.edit), null) },
        initialTextFieldValue = TextFieldValue(state.initialValue),
        isInputValid = { true },
        onDone = { value ->
          state.onSave(value.trim())
          onDismiss()
        },
        onDismiss = onDismiss,
      )
    is ExperimentalDialogState.UrlSourcePicker ->
      StageSettingsChoiceDialog(
        title = state.title,
        values = DISCORD_BUTTON_URL_SOURCES,
        current = state.currentSource,
        valueText = { discordUrlSourceLabel(it) },
        onSelect = { source ->
          state.onSelect(source)
          onDismiss()
        },
        onDismiss = onDismiss,
      )
    null -> Unit
  }
}

/** Maps a stored Discord activity button URL source key to a localized display label. */
@Composable
fun discordUrlSourceLabel(source: String): String =
  when (source) {
    "songurl" -> stringResource(R.string.discord_url_source_song)
    "artisturl" -> stringResource(R.string.discord_url_source_artist)
    "albumurl" -> stringResource(R.string.discord_url_source_album)
    "custom" -> stringResource(R.string.discord_url_source_custom)
    else -> source
  }
