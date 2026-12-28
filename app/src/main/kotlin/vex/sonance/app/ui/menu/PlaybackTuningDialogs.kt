package vex.sonance.app.ui.menu

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.theme.SonanceStageTokens
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.PlaybackParameters
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.round
import vex.sonance.app.LocalListenTogetherManager
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R

private val PlaybackSpeedSteps = (0..35).map { round((0.25f + it * 0.05f) * 100) / 100 }
private val PitchSemitoneSteps = (-12..12).toList()

@Composable
fun TempoPitchDialog(onDismiss: () -> Unit) {
  val playerConnection = LocalPlayerConnection.current ?: return
  var tempo by remember { mutableFloatStateOf(playerConnection.player.playbackParameters.speed) }
  var transposeValue by remember {
    mutableIntStateOf(round(12 * log2(playerConnection.player.playbackParameters.pitch)).toInt())
  }
  val updatePlaybackParameters = {
    playerConnection.player.playbackParameters =
      PlaybackParameters(tempo, 2f.pow(transposeValue.toFloat() / 12))
  }
  val isInRoom = LocalListenTogetherManager.current?.isInRoom ?: false

  PlaybackTuningDialogShell(
    title = stringResource(R.string.tempo_and_pitch),
    onReset = {
      tempo = 1f
      transposeValue = 0
      updatePlaybackParameters()
    },
    onDismiss = onDismiss,
  ) {
    if (!isInRoom) {
      TuningControlCard {
        ValueAdjuster(
          icon = R.drawable.speed,
          currentValue = tempo,
          values = PlaybackSpeedSteps,
          onValueUpdate = {
            tempo = it
            updatePlaybackParameters()
          },
          valueText = { "x$it" },
        )
      }
    }
    TuningControlCard {
      ValueAdjuster(
        icon = R.drawable.discover_tune,
        currentValue = transposeValue,
        values = PitchSemitoneSteps,
        onValueUpdate = {
          transposeValue = it
          updatePlaybackParameters()
        },
        valueText = { "${if (it > 0) "+" else ""}$it" },
      )
    }
  }
}

@Composable
fun SpeedDialog(onDismiss: () -> Unit) {
  val playerConnection = LocalPlayerConnection.current ?: return
  var speed by remember { mutableFloatStateOf(playerConnection.player.playbackParameters.speed) }
  val updatePlaybackParameters = {
    playerConnection.player.playbackParameters = PlaybackParameters(speed, speed)
  }
  val isInRoom = LocalListenTogetherManager.current?.isInRoom ?: false

  PlaybackTuningDialogShell(
    title = stringResource(R.string.speed),
    onReset = {
      speed = 1f
      updatePlaybackParameters()
    },
    onDismiss = onDismiss,
  ) {
    if (!isInRoom) {
      TuningControlCard {
        ValueAdjuster(
          icon = R.drawable.speed,
          currentValue = speed,
          values = PlaybackSpeedSteps,
          onValueUpdate = {
            speed = it
            updatePlaybackParameters()
          },
          valueText = { "x$it" },
        )
      }
    }
  }
}

@Composable
private fun PlaybackTuningDialogShell(
  title: String,
  onReset: () -> Unit,
  onDismiss: () -> Unit,
  content: @Composable () -> Unit,
) {
  val stage = SonanceStageTokens.colors
  Dialog(
    properties = DialogProperties(usePlatformDefaultWidth = false),
    onDismissRequest = onDismiss,
  ) {
    Surface(
      modifier = Modifier.fillMaxWidth().padding(24.dp),
      shape = SonanceStageTokens.shapes.stageHero,
      color = stage.elevated,
      border = BorderStroke(1.dp, stage.borderStrong),
      tonalElevation = 0.dp,
    ) {
      Column(modifier = Modifier.padding(24.dp)) {
        Text(
          text = title,
          style = SonanceStageTokens.type.stageHeadline,
          fontWeight = FontWeight.Bold,
          color = stage.inkPrimary,
          modifier = Modifier.padding(bottom = 20.dp),
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }

        Spacer(modifier = Modifier.height(20.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          StageActionButton(
            label = stringResource(R.string.reset),
            onClick = onReset,
            tone = StageButtonTone.Ghost,
          )
          Spacer(modifier = Modifier.width(8.dp))
          StageActionButton(
            label = stringResource(android.R.string.ok),
            onClick = onDismiss,
          )
        }
      }
    }
  }
}

@Composable
private fun TuningControlCard(content: @Composable () -> Unit) {
  val stage = SonanceStageTokens.colors
  Surface(
    shape = SonanceStageTokens.shapes.sleeve,
    color = stage.sleeve,
    border = BorderStroke(1.dp, stage.border),
    tonalElevation = 0.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Box(modifier = Modifier.padding(vertical = 12.dp)) { content() }
  }
}

@Composable
fun <T> ValueAdjuster(
  @DrawableRes icon: Int,
  currentValue: T,
  values: List<T>,
  onValueUpdate: (T) -> Unit,
  valueText: (T) -> String,
  modifier: Modifier = Modifier,
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp),
  ) {
    Icon(
      painter = painterResource(icon),
      contentDescription = null,
      modifier = Modifier.size(28.dp),
    )
    Spacer(modifier = Modifier.weight(1f))

    IconButton(
      enabled = currentValue != values.first(),
      onClick = { onValueUpdate(values[values.indexOf(currentValue) - 1]) },
    ) {
      Icon(painter = painterResource(R.drawable.remove), contentDescription = null)
    }

    Text(
      text = valueText(currentValue),
      style = SonanceStageTokens.type.sectionTitle,
      color = SonanceStageTokens.colors.inkPrimary,
      textAlign = TextAlign.Center,
      modifier = Modifier.width(80.dp),
    )

    IconButton(
      enabled = currentValue != values.last(),
      onClick = { onValueUpdate(values[values.indexOf(currentValue) + 1]) },
    ) {
      Icon(painter = painterResource(R.drawable.add), contentDescription = null)
    }
  }
}
