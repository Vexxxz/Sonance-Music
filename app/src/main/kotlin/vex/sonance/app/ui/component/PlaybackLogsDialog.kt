package vex.sonance.app.ui.component

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vex.sonance.app.R
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.PlaybackLogEntry
import vex.sonance.app.utils.PlaybackLogLevel

@Composable
fun PlaybackLogsDialog(logs: List<PlaybackLogEntry>, onClear: () -> Unit, onDismiss: () -> Unit) {
  val stage = SonanceStageTokens.colors
  val listState = rememberLazyListState()

  LaunchedEffect(logs.size) {
    if (logs.isNotEmpty()) {
      listState.animateScrollToItem(logs.size - 1)
    }
  }

  val context = LocalContext.current

  DefaultDialog(
    onDismiss = onDismiss,
    icon = {
      Icon(
        painter = painterResource(R.drawable.bug_report),
        contentDescription = null,
        tint = stage.accent,
      )
    },
    title = {
      Text(
        text = stringResource(R.string.playback_logs_title),
        style = SonanceStageTokens.type.sectionTitle,
        color = stage.inkPrimary,
      )
    },
    buttons = {
      StageActionButton(
        label = stringResource(R.string.copy),
        onClick = {
          val textToCopy =
            logs.joinToString("\n") { log ->
              buildString {
                append(log.timestamp)
                append(" [")
                append(log.level.name)
                append("] ")
                append(log.message)
                log.details?.let { d -> append(" -- $d") }
              }
            }
          val cm =
            context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
              as android.content.ClipboardManager
          val clip = android.content.ClipData.newPlainText("PlaybackLogs", textToCopy)
          cm.setPrimaryClip(clip)
          Toast.makeText(context, R.string.copied_to_clipboard, Toast.LENGTH_SHORT).show()
        },
        enabled = logs.isNotEmpty(),
        tone = StageButtonTone.Ghost,
      )
      StageActionButton(
        label = stringResource(R.string.clear),
        onClick = onClear,
        tone = StageButtonTone.Ghost,
      )
      Spacer(modifier = Modifier.width(4.dp))
      StageActionButton(
        label = stringResource(android.R.string.ok),
        onClick = onDismiss,
      )
    },
  ) {
    Box(modifier = Modifier.fillMaxWidth().height(400.dp)) {
      if (logs.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Text(
            text = stringResource(R.string.no_playback_logs),
            style = SonanceStageTokens.type.body,
            color = stage.inkSecondary,
          )
        }
      } else {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
          items(logs) { log -> PlaybackLogEntryItem(log) }
        }
      }
    }
  }
}

@Composable
private fun PlaybackLogEntryItem(log: PlaybackLogEntry) {
  val stage = SonanceStageTokens.colors
  val (badgeBg, badgeFg) =
    when (log.level) {
      PlaybackLogLevel.ERROR -> stage.error.copy(alpha = 0.16f) to stage.error
      PlaybackLogLevel.WARNING -> stage.warning.copy(alpha = 0.16f) to stage.warning
      PlaybackLogLevel.BOT -> stage.secondary.copy(alpha = 0.16f) to stage.secondary
      PlaybackLogLevel.INFO -> stage.accent.copy(alpha = 0.16f) to stage.accent
      PlaybackLogLevel.DEBUG -> stage.tray to stage.inkSecondary
    }
  Column(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
      Text(
        text = log.timestamp,
        style = SonanceStageTokens.type.microTag.copy(fontFamily = FontFamily.Monospace),
        color = stage.inkMuted,
      )
      Spacer(modifier = Modifier.width(8.dp))
      Surface(
        shape = SonanceStageTokens.shapes.tag,
        color = badgeBg,
        border = BorderStroke(1.dp, badgeFg.copy(alpha = 0.3f)),
      ) {
        Text(
          text = log.level.name,
          style = SonanceStageTokens.type.microTag.copy(fontFamily = FontFamily.Monospace),
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          color = badgeFg,
          fontWeight = FontWeight.Bold,
        )
      }
    }

    Text(
      text = log.message,
      style = SonanceStageTokens.type.microTag.copy(fontFamily = FontFamily.Monospace),
      color = stage.inkPrimary,
      fontWeight = if (log.level == PlaybackLogLevel.BOT) FontWeight.Bold else null,
    )
    log.details?.let { details ->
      Text(
        text = details,
        style = SonanceStageTokens.type.microTag.copy(fontFamily = FontFamily.Monospace),
        color = stage.inkSecondary,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
