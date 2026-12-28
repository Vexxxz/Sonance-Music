package vex.sonance.app.ui.component

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import vex.sonance.app.R
import vex.sonance.app.ai.weather.WeatherUiState
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.viewmodels.CreateAiPlaylistViewModel

private val LocationPermissions =
  arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
  )

@Composable
fun CreateAiPlaylistDialog(
  onDismiss: () -> Unit,
  onPlaylistCreated: (String) -> Unit,
  viewModel: CreateAiPlaylistViewModel = hiltViewModel(),
) {
  val context = LocalContext.current

  val prompt by viewModel.prompt.collectAsState()
  val numSongs by viewModel.numSongs.collectAsState()
  val weatherEnabled by viewModel.weatherEnabled.collectAsState()
  val weatherUiState by viewModel.weatherUiState.collectAsState()
  val isGenerating by viewModel.isGenerating.collectAsState()
  val generationLog by viewModel.generationLog.collectAsState()
  val errorLog by viewModel.errorLog.collectAsState()

  val locationPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
      val isGranted = LocationPermissions.any { permissions[it] == true }
      val activity = context as? Activity
      val isPermanentlyDenied =
        !isGranted &&
          (activity?.let { act ->
            LocationPermissions.none {
              ActivityCompat.shouldShowRequestPermissionRationale(act, it)
            }
          } ?: false)

      viewModel.onWeatherToggled(
        enabled = true,
        context = context,
        hasPermission = isGranted,
        isPermanentlyDenied = isPermanentlyDenied,
      )
    }

  LaunchedEffect(Unit) { viewModel.resetState() }

  fun handleDismiss() {
    viewModel.resetState()
    onDismiss()
  }

  fun handleWeatherToggle(targetEnabled: Boolean) {
    if (!targetEnabled) {
      viewModel.onWeatherToggled(
        enabled = false,
        context = context,
        hasPermission = false,
        isPermanentlyDenied = false,
      )
      return
    }
    if (hasLocationPermission(context)) {
      viewModel.onWeatherToggled(
        enabled = true,
        context = context,
        hasPermission = true,
        isPermanentlyDenied = false,
      )
    } else {
      locationPermissionLauncher.launch(LocationPermissions)
    }
  }

  val stage = SonanceStageTokens.colors
  Dialog(
    onDismissRequest = { if (!isGenerating) handleDismiss() },
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier.fillMaxWidth(0.9f).wrapContentHeight(),
      shape = SonanceStageTokens.shapes.stageHero,
      color = stage.elevated,
      border = BorderStroke(1.dp, stage.borderStrong),
      tonalElevation = 0.dp,
    ) {
      Column(
        modifier = Modifier.padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Text(
          text = "Create with AI",
          style = SonanceStageTokens.type.stageHeadline,
          color = stage.inkPrimary,
          fontWeight = FontWeight.Bold,
        )

        when {
          isGenerating -> AiPlaylistGeneratingBody(generationLog)
          errorLog != null ->
            AiPlaylistErrorBody(
              errorLog = errorLog!!,
              generationLog = generationLog,
              onRetry = viewModel::clearError,
            )
          else -> {
            WeatherToggleRow(
              weatherEnabled = weatherEnabled,
              onToggle = ::handleWeatherToggle,
            )

            if (weatherEnabled) {
              WeatherStateCard(
                state = weatherUiState,
                onOpenSettings = {
                  val intent =
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                      data = Uri.fromParts("package", context.packageName, null)
                    }
                  context.startActivity(intent)
                },
                onRequestPermission = { locationPermissionLauncher.launch(LocationPermissions) },
              )
            }

            OutlinedTextField(
              value = prompt,
              onValueChange = viewModel::onPromptChanged,
              label = {
                Text(
                  text =
                    if (weatherEnabled) "Extra vibes or specific artists (Optional)"
                    else "What kind of playlist do you want? (Required)",
                  color = stage.inkSecondary,
                )
              },
              placeholder = {
                Text(
                  text =
                    if (weatherEnabled) {
                      "Optional: Add extra vibes or leave blank to let the weather decide"
                    } else {
                      "e.g. upbeat workout pop songs"
                    },
                  color = stage.inkMuted,
                )
              },
              modifier = Modifier.fillMaxWidth(),
              singleLine = false,
              maxLines = 3,
              shape = SonanceStageTokens.shapes.tag,
              colors =
                OutlinedTextFieldDefaults.colors(
                  focusedBorderColor = stage.accent,
                  unfocusedBorderColor = stage.borderStrong,
                  focusedContainerColor = stage.sleeve,
                  unfocusedContainerColor = stage.tray,
                  focusedTextColor = stage.inkPrimary,
                  unfocusedTextColor = stage.inkPrimary,
                  cursorColor = stage.accent,
                ),
              textStyle = SonanceStageTokens.type.body,
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = "Number of songs: ${numSongs.toInt()}",
                style = SonanceStageTokens.type.caption.copy(fontFeatureSettings = "tnum"),
                color = stage.inkSecondary,
              )
              Slider(
                value = numSongs,
                onValueChange = viewModel::onNumSongsChanged,
                valueRange = 5f..50f,
                steps = 44,
                colors =
                  SliderDefaults.colors(
                    thumbColor = stage.accent,
                    activeTrackColor = stage.accent,
                    inactiveTrackColor = stage.borderStrong,
                  ),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              StageActionButton(
                label = "From Taste",
                onClick = { viewModel.generateFromTaste(onPlaylistCreated) },
                tone = StageButtonTone.Secondary,
              )

              Row(
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                StageActionButton(
                  label = stringResource(R.string.cancel),
                  onClick = ::handleDismiss,
                  tone = StageButtonTone.Ghost,
                )
                Spacer(modifier = Modifier.width(6.dp))

                val canGenerate =
                  if (weatherEnabled) {
                    weatherUiState is WeatherUiState.Success || prompt.isNotBlank()
                  } else {
                    prompt.isNotBlank()
                  }

                StageActionButton(
                  label = "Generate",
                  enabled = canGenerate,
                  onClick = { viewModel.generatePlaylist(context, onPlaylistCreated) },
                )
              }
            }
          }
        }
      }
    }
  }
}

private fun hasLocationPermission(context: Context): Boolean = LocationPermissions.any {
  ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
}

@Composable
private fun WeatherToggleRow(
  weatherEnabled: Boolean,
  onToggle: (Boolean) -> Unit,
) {
  val stage = SonanceStageTokens.colors
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = SonanceStageTokens.shapes.sleeve,
    color = stage.tray,
    border = BorderStroke(1.dp, stage.border),
    tonalElevation = 0.dp,
  ) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .clickable { onToggle(!weatherEnabled) }
          .padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Tune into Weather",
          style = SonanceStageTokens.type.sectionTitle,
          color = stage.inkPrimary,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = "Match playlist vibes to local weather",
          style = SonanceStageTokens.type.caption,
          color = stage.inkSecondary,
        )
      }
      StageMechanicalSwitch(checked = weatherEnabled, onCheckedChange = onToggle)
    }
  }
}

@Composable
private fun WeatherStateCard(
  state: WeatherUiState,
  onOpenSettings: () -> Unit,
  onRequestPermission: () -> Unit,
) {
  val stage = SonanceStageTokens.colors
  when (state) {
    is WeatherUiState.Loading -> {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        color = stage.sleeve,
        border = BorderStroke(1.dp, stage.border),
        shape = SonanceStageTokens.shapes.sleeve,
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          CircularProgressIndicator(
            modifier = Modifier.size(20.dp),
            strokeWidth = 2.dp,
            color = stage.accent,
          )
          Text(
            text = "Fetching local weather atmosphere...",
            style = SonanceStageTokens.type.body,
            color = stage.inkSecondary,
          )
        }
      }
    }
    is WeatherUiState.Success -> {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        color = stage.tray,
        border = BorderStroke(1.dp, stage.accent.copy(alpha = 0.4f)),
        shape = SonanceStageTokens.shapes.sleeve,
      ) {
        Row(
          modifier = Modifier.padding(12.dp).fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Text(
            text = state.data.weatherEmoji,
            style = SonanceStageTokens.type.sectionTitle,
            modifier = Modifier.padding(end = 8.dp),
          )
          Text(
            text =
              "${state.data.temperature.toInt()}°C • ${state.data.condition} • ${state.data.humidity}% Humidity",
            style = SonanceStageTokens.type.caption.copy(fontFeatureSettings = "tnum"),
            color = stage.inkPrimary,
            fontWeight = FontWeight.Medium,
          )
        }
      }
    }
    is WeatherUiState.Error -> {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        color = stage.error.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, stage.error.copy(alpha = 0.45f)),
        shape = SonanceStageTokens.shapes.sleeve,
      ) {
        Column(
          modifier = Modifier.padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = state.message,
            style = SonanceStageTokens.type.body,
            color = stage.error,
          )
          if (state.isPermissionDenied) {
            StageActionButton(
              label = if (state.isPermanentlyDenied) "Open Settings" else "Enable Location",
              onClick = if (state.isPermanentlyDenied) onOpenSettings else onRequestPermission,
              tone = StageButtonTone.Danger,
            )
          }
        }
      }
    }
    WeatherUiState.Idle -> Unit
  }
}

@Composable
private fun AiPlaylistGeneratingBody(generationLog: String) {
  val stage = SonanceStageTokens.colors
  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    CircularProgressIndicator(
      color = stage.accent,
      modifier = Modifier.padding(top = 12.dp),
    )
    Text(
      text = generationLog,
      style = SonanceStageTokens.type.body,
      color = stage.inkSecondary,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun AiPlaylistErrorBody(
  errorLog: String,
  generationLog: String,
  onRetry: () -> Unit,
) {
  val stage = SonanceStageTokens.colors
  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Text(
      text = errorLog,
      style = SonanceStageTokens.type.body,
      color = stage.error,
      textAlign = TextAlign.Center,
    )
    Text(
      text = "Last Log: $generationLog",
      style = SonanceStageTokens.type.microTag,
      color = stage.inkMuted,
      textAlign = TextAlign.Center,
    )
    StageActionButton(
      label = stringResource(R.string.try_again),
      onClick = onRetry,
    )
  }
}
