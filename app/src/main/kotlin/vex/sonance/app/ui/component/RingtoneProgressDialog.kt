package vex.sonance.app.ui.component

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import vex.sonance.app.R
import vex.sonance.app.ui.theme.SonanceStageTokens

@Composable
fun RingtoneProgressDialog(
  isVisible: Boolean,
  progress: Float,
  statusMessage: String,
  isComplete: Boolean,
  isSuccess: Boolean,
  onDismiss: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  if (!isVisible) return

  val stage = SonanceStageTokens.colors
  DefaultDialog(
    onDismiss = { if (isComplete) onDismiss() },
    title = {
      Text(
        text =
          if (isComplete) {
            if (isSuccess) "Success!" else "Failed"
          } else {
            "Setting Ringtone..."
          },
        style = SonanceStageTokens.type.sectionTitle,
        fontWeight = FontWeight.Bold,
        color = if (isComplete && !isSuccess) stage.error else stage.inkPrimary,
      )
    },
    buttons = {
      if (isComplete && isSuccess) {
        StageActionButton(
          label = stringResource(R.string.close),
          onClick = onDismiss,
          tone = StageButtonTone.Ghost,
        )
      }
      if (isComplete) {
        StageActionButton(
          label = if (isSuccess) "Open Settings" else stringResource(R.string.close),
          onClick = { if (isSuccess) onOpenSettings() else onDismiss() },
        )
      }
    },
  ) {
    Column(
      modifier = Modifier.fillMaxWidth(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Spacer(modifier = Modifier.height(12.dp))

      if (!isComplete) {
        LinearProgressIndicator(
          progress = { progress },
          color = stage.accent,
          trackColor = stage.borderStrong,
          modifier = Modifier.fillMaxWidth().height(8.dp).clip(SonanceStageTokens.shapes.tag),
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      Text(
        text = statusMessage,
        style = SonanceStageTokens.type.body,
        color = stage.inkSecondary,
      )
    }
  }
}
