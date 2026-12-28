package vex.sonance.app.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vex.sonance.app.R
import vex.sonance.app.ai.AiRecommendationHelper
import vex.sonance.app.ui.theme.SonanceStageTokens

@Composable
fun RefreshAiRecommendationDialog(onDismiss: () -> Unit) {
  val stage = SonanceStageTokens.colors
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  var isGenerating by remember { mutableStateOf(true) }
  var generationLog by remember { mutableStateOf("Initializing...") }
  var errorLog by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(Unit) {
    coroutineScope.launch {
      try {
        AiRecommendationHelper.generateRecommendations(
          context = context,
          onLog = { log -> withContext(Dispatchers.Main) { generationLog = log } },
        )
        withContext(Dispatchers.Main) { onDismiss() }
      } catch (e: Exception) {
        withContext(Dispatchers.Main) {
          isGenerating = false
          errorLog = "An error occurred: ${e.message}"
        }
      }
    }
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
      modifier = Modifier.fillMaxWidth(0.9f).wrapContentHeight(),
      shape = SonanceStageTokens.shapes.stageHero,
      color = stage.elevated,
      border = BorderStroke(1.dp, stage.borderStrong),
      tonalElevation = 0.dp,
    ) {
      Column(
        modifier = Modifier.padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Text(
          text = "Refreshing Recommendations",
          style = SonanceStageTokens.type.stageHeadline,
          fontWeight = FontWeight.Bold,
          color = stage.inkPrimary,
        )

        if (isGenerating) {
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
        } else if (errorLog != null) {
          Text(
            text = errorLog!!,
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
            label = stringResource(R.string.close),
            onClick = onDismiss,
          )
        }
      }
    }
  }
}
