package vex.sonance.app.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.viewmodels.CreateAiPlaylistViewModel

@Composable
fun CreateFromTasteDialog(
  onDismiss: () -> Unit,
  onPlaylistCreated: (String) -> Unit,
  viewModel: CreateAiPlaylistViewModel = hiltViewModel(),
) {
  val stage = SonanceStageTokens.colors
  val generationLog by viewModel.generationLog.collectAsState()
  val errorLog by viewModel.errorLog.collectAsState()
  val isGenerating by viewModel.isGenerating.collectAsState()

  LaunchedEffect(Unit) {
    viewModel.generateFromTaste(onPlaylistCreated)
  }

  Dialog(
    onDismissRequest = {
      if (!isGenerating) {
        onDismiss()
      }
    },
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier.fillMaxWidth(0.84f).wrapContentHeight(),
      shape = SonanceStageTokens.shapes.stageHero,
      color = stage.elevated,
      border = BorderStroke(1.dp, stage.borderStrong),
      tonalElevation = 0.dp,
    ) {
      Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        if (errorLog != null) {
          Text(
            text = "Error",
            style = SonanceStageTokens.type.sectionTitle,
            fontWeight = FontWeight.Bold,
            color = stage.error,
          )
          Text(
            text = errorLog ?: "",
            style = SonanceStageTokens.type.body,
            color = stage.inkSecondary,
          )
          StageActionButton(
            label = "Close",
            onClick = onDismiss,
          )
        } else {
          CircularProgressIndicator(color = stage.accent)
          Text(
            text = generationLog ?: "Analyzing taste...",
            style = SonanceStageTokens.type.body,
            color = stage.inkSecondary,
          )
        }
      }
    }
  }
}
