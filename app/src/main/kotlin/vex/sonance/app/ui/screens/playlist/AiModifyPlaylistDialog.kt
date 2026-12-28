package vex.sonance.app.ui.screens.playlist

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import vex.sonance.app.R
import vex.sonance.app.ai.AiPlaylistModifier
import vex.sonance.app.db.entities.PlaylistSong
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.theme.SonanceStageTokens

/** Modal dialog allowing the user to modify a local playlist via an AI prompt. */
@Composable
fun AiModifyPlaylistDialog(
  playlistId: String,
  currentSongs: List<PlaylistSong>,
  onDismiss: () -> Unit,
) {
  val stage = SonanceStageTokens.colors
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  var prompt by remember { mutableStateOf("") }
  var logs by remember { mutableStateOf("") }
  var isProcessing by remember { mutableStateOf(false) }

  Dialog(
    onDismissRequest = { if (!isProcessing) onDismiss() },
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
          text = stringResource(R.string.modify_with_ai),
          style = SonanceStageTokens.type.stageHeadline,
          fontWeight = FontWeight.Bold,
          color = stage.inkPrimary,
        )

        if (isProcessing) {
          ProcessingStateContent(logs = logs)
        } else {
          PromptInputContent(
            prompt = prompt,
            logs = logs,
            onPromptChange = { prompt = it },
            onDismiss = onDismiss,
            onStart = {
              if (prompt.isBlank()) return@PromptInputContent
              isProcessing = true
              logs = "Starting modification...\n"
              coroutineScope.launch {
                AiPlaylistModifier.modifyPlaylist(
                  context = context,
                  playlistId = playlistId,
                  currentSongs = currentSongs,
                  userPrompt = prompt,
                  onLog = { newLog -> logs = "$newLog\n$logs" },
                )
                isProcessing = false
                onDismiss()
              }
            },
          )
        }
      }
    }
  }
}

@Composable
private fun PromptInputContent(
  prompt: String,
  logs: String,
  onPromptChange: (String) -> Unit,
  onDismiss: () -> Unit,
  onStart: () -> Unit,
) {
  val stage = SonanceStageTokens.colors
  OutlinedTextField(
    value = prompt,
    onValueChange = onPromptChange,
    label = { Text(stringResource(R.string.modify_with_ai_desc), color = stage.inkSecondary) },
    placeholder = { Text(stringResource(R.string.ai_modify_prompt_hint), color = stage.inkMuted) },
    modifier = Modifier.fillMaxWidth(),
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
    minLines = 3,
  )

  if (logs.isNotEmpty()) {
    Text(
      text = "Logs:",
      style = SonanceStageTokens.type.caption,
      color = stage.inkPrimary,
    )
    Text(
      text = logs,
      modifier =
        Modifier.fillMaxWidth().heightIn(max = 120.dp).verticalScroll(rememberScrollState()),
      style = SonanceStageTokens.type.microTag,
      color = stage.inkSecondary,
    )
  }

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.End,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    StageActionButton(
      label = stringResource(android.R.string.cancel),
      onClick = onDismiss,
      tone = StageButtonTone.Ghost,
    )
    Spacer(modifier = Modifier.width(8.dp))
    StageActionButton(
      label = "Start",
      enabled = prompt.isNotBlank(),
      onClick = onStart,
    )
  }
}

@Composable
private fun ProcessingStateContent(logs: String) {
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
    val latestLog = logs.lineSequence().firstOrNull { it.isNotBlank() } ?: "Processing..."
    Text(
      text = latestLog,
      style = SonanceStageTokens.type.body,
      color = stage.inkSecondary,
      textAlign = TextAlign.Center,
    )
  }
}
