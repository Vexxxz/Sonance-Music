/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package vex.sonance.app.ui.screens.settings

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import vex.sonance.app.R
import vex.sonance.app.constants.DataSaverEnabledKey
import vex.sonance.app.constants.PreferExtensionAudioKey
import vex.sonance.app.extensions.AddonEndpoint
import vex.sonance.app.extensions.ExtensionManager
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.StageMechanicalSwitch
import vex.sonance.app.ui.component.StageSettingsGroup
import vex.sonance.app.ui.component.StageSettingsNavRow
import vex.sonance.app.ui.component.StageSettingsScaffold
import vex.sonance.app.ui.component.StageSettingsToggleRow
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.component.TextFieldDialog
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.rememberPreference

/** Manages built-in and user-configured audio extension endpoints. */
@HiltViewModel
class ExtensionSettingsViewModel
@Inject
constructor(private val extensionManager: ExtensionManager) : ViewModel() {
  private val _addons = MutableStateFlow<List<AddonEndpoint>>(emptyList())
  val addons: StateFlow<List<AddonEndpoint>> = _addons

  init {
    loadAddons()
  }

  private fun loadAddons() {
    viewModelScope.launch { _addons.value = extensionManager.getAddons() }
  }

  fun addAddon(name: String, url: String) {
    viewModelScope.launch {
      extensionManager.addAddon(AddonEndpoint(UUID.randomUUID().toString(), name, url))
      loadAddons()
    }
  }

  fun toggleAddon(id: String, enabled: Boolean) {
    viewModelScope.launch {
      extensionManager.toggleAddon(id, enabled)
      loadAddons()
    }
  }

  fun removeAddon(id: String) {
    viewModelScope.launch {
      extensionManager.removeAddon(id)
      loadAddons()
    }
  }
}

/** Settings screen for configuring external audio resolvers and lossless stream extensions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExtensionSettingsScreen(
  navController: NavController? = null,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior? = null,
  viewModel: ExtensionSettingsViewModel = hiltViewModel(),
) {
  val context = LocalContext.current
  val addons by viewModel.addons.collectAsState()
  var showAddDialog by remember { mutableStateOf(false) }
  val (preferExtensionAudio, onPreferExtensionAudioChange) =
    rememberPreference(key = PreferExtensionAudioKey, defaultValue = true)
  val (dataSaverEnabled) = rememberPreference(key = DataSaverEnabledKey, defaultValue = false)

  val customAddons =
    remember(addons) { addons.filterNot { ExtensionManager.isBuiltIn(it.id) } }
  val activeCount = customAddons.count { it.enabled }

  val fallbackNavController = navController ?: NavController(context)

  StageSettingsScaffold(
    kicker = stringResource(R.string.playback_priority),
    title = stringResource(R.string.audio_extensions),
    navController = fallbackNavController,
    onBack = { navController?.navigateUp() },
  ) {
    if (dataSaverEnabled) {
      DataSaverNoticeBanner(onClick = { navController?.navigate("settings/player") })
    }

    PlaybackPriorityCard(
      preferExtensionAudio = preferExtensionAudio,
      activeCount = activeCount,
      onToggle = onPreferExtensionAudioChange,
    )

    if (customAddons.isNotEmpty()) {
      ExtensionsListSection(
        headerTitle = stringResource(R.string.custom_extensions),
        addons = customAddons,
        onToggle = { addon, enabled -> viewModel.toggleAddon(addon.id, enabled) },
        onDelete = { addon -> viewModel.removeAddon(addon.id) },
      )
    }

    StageSettingsGroup(title = stringResource(R.string.additional_servers)) {
      StageSettingsNavRow(
        iconRes = R.drawable.add,
        title = stringResource(R.string.add_server_endpoint),
        subtitle = stringResource(R.string.add_server_endpoint_desc),
        valueBadge = stringResource(R.string.add_extension),
        onClick = { showAddDialog = true },
      )
    }
  }

  if (showAddDialog) {
    AddExtensionDialog(
      onDismiss = { showAddDialog = false },
      onAdd = { name, url ->
        viewModel.addAddon(name, url)
        showAddDialog = false
      },
    )
  }
}

@Composable
private fun DataSaverNoticeBanner(onClick: () -> Unit) {
  val colors = SonanceStageTokens.colors
  StageSurfaceRow(
    onClick = onClick,
    shape = SonanceStageTokens.shapes.control,
  ) {
    Icon(
      painter = painterResource(R.drawable.offline),
      contentDescription = null,
      tint = colors.accent,
      modifier = Modifier.size(18.dp),
    )
    Spacer(Modifier.width(10.dp))
    Text(
      text = stringResource(R.string.extension_data_saver_banner),
      style = SonanceStageTokens.type.caption,
      color = colors.inkSecondary,
      modifier = Modifier.weight(1f),
    )
  }
}

@Composable
private fun PlaybackPriorityCard(
  preferExtensionAudio: Boolean,
  activeCount: Int,
  onToggle: (Boolean) -> Unit,
) {
  StageSettingsGroup(title = stringResource(R.string.playback_priority)) {
    StageSettingsToggleRow(
      iconRes = R.drawable.extension,
      title = stringResource(R.string.prefer_extension_audio),
      subtitle =
        when {
          preferExtensionAudio && activeCount > 0 ->
            stringResource(R.string.prefer_extension_active_desc, activeCount)
          preferExtensionAudio -> stringResource(R.string.prefer_extension_builtin_ready_desc)
          else -> stringResource(R.string.prefer_extension_inactive_desc)
        },
      checked = preferExtensionAudio,
      onCheckedChange = onToggle,
    )
  }
}

@Composable
private fun ExtensionsListSection(
  headerTitle: String,
  addons: List<AddonEndpoint>,
  onToggle: (AddonEndpoint, Boolean) -> Unit,
  onDelete: ((AddonEndpoint) -> Unit)? = null,
) {
  StageSettingsGroup(title = headerTitle, badge = "${addons.size}") {
    addons.forEach { addon ->
      AddonEndpointRow(
        addon = addon,
        effectiveEnabled = addon.enabled,
        formatLabel = null,
        iconRes = R.drawable.extension,
        onToggle = { enabled -> onToggle(addon, enabled) },
        onDelete = onDelete?.let { deleteFn -> { deleteFn(addon) } },
      )
    }
  }
}

@Composable
private fun AddExtensionDialog(
  onDismiss: () -> Unit,
  onAdd: (name: String, url: String) -> Unit,
) {
  var name by remember { mutableStateOf(TextFieldValue("")) }
  var url by remember { mutableStateOf(TextFieldValue("")) }

  TextFieldDialog(
    title = { Text(stringResource(R.string.add_extension)) },
    textFields =
      listOf(
        stringResource(R.string.extension_name_hint) to name,
        stringResource(R.string.endpoint_url_hint) to url,
      ),
    onTextFieldsChange = { index, value ->
      if (index == 0) name = value
      if (index == 1) url = value
    },
    onDismiss = onDismiss,
    onDoneMultiple = { inputs ->
      val finalName = inputs.getOrNull(0)?.trim().orEmpty()
      val finalUrl = inputs.getOrNull(1)?.trim().orEmpty()
      if (finalUrl.isNotBlank()) {
        onAdd(finalName, finalUrl)
      }
    },
  )
}

@Composable
private fun AddonEndpointRow(
  addon: AddonEndpoint,
  effectiveEnabled: Boolean = addon.enabled,
  formatLabel: String?,
  iconRes: Int,
  onToggle: (Boolean) -> Unit,
  onDelete: (() -> Unit)? = null,
) {
  val colors = SonanceStageTokens.colors
  StageSurfaceRow(
    onClick = { onToggle(!effectiveEnabled) },
  ) {
    Box(
      modifier =
        Modifier.size(34.dp)
          .clip(SonanceStageTokens.shapes.tag)
          .background(colors.tray)
          .border(1.dp, colors.borderStrong, SonanceStageTokens.shapes.tag),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        tint = if (effectiveEnabled) colors.accent else colors.inkMuted,
        modifier = Modifier.size(18.dp),
      )
    }
    Spacer(Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = addon.name,
          style = SonanceStageTokens.type.labelStrong,
          color = if (effectiveEnabled) colors.inkPrimary else colors.inkMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        if (formatLabel != null) {
          Text(
            text = formatLabel,
            style = SonanceStageTokens.type.microTag,
            color = if (effectiveEnabled) colors.accent else colors.inkMuted,
          )
        }
      }
      Text(
        text = addon.url,
        style = SonanceStageTokens.type.caption.copy(fontFamily = FontFamily.Monospace, fontSize = 11.5.sp),
        color = colors.inkMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Spacer(Modifier.width(8.dp))
    StageMechanicalSwitch(
      checked = effectiveEnabled,
      onCheckedChange = onToggle,
    )
    if (onDelete != null) {
      Spacer(Modifier.width(6.dp))
      StageKeyButton(
        onClick = onDelete,
        contentDescription = "Hapus",
        size = 34.dp,
        contentColor = colors.error,
      ) {
        Icon(
          painter = painterResource(R.drawable.delete),
          contentDescription = "Hapus",
          modifier = Modifier.size(17.dp),
        )
      }
    }
  }
}
