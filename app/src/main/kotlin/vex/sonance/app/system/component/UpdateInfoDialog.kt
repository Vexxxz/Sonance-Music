package vex.sonance.app.system.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import vex.sonance.app.R
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StagePill
import vex.sonance.app.ui.component.StageTone
import vex.sonance.app.ui.theme.SonanceStageTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateInfoDialog(onDismiss: () -> Unit) {
  val stage = SonanceStageTokens.colors

  BasicAlertDialog(onDismissRequest = onDismiss) {
    Surface(
      modifier = Modifier.padding(horizontal = 24.dp).widthIn(max = 340.dp),
      shape = SonanceStageTokens.shapes.stageHero,
      color = stage.elevated,
      border = BorderStroke(1.dp, stage.borderStrong),
      tonalElevation = 0.dp,
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = SonanceStageTokens.shapes.sleeve,
          color = stage.sleeve,
          border = BorderStroke(1.dp, stage.border),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            StagePill(
              text = stringResource(R.string.update_info_badge),
              tone = StageTone.Accent,
              leadingIcon = painterResource(R.drawable.info),
            )

            Text(
              text = stringResource(R.string.update_info_title),
              style = SonanceStageTokens.type.sectionTitle,
              fontWeight = FontWeight.Bold,
              color = stage.inkPrimary,
            )
            Text(
              text = stringResource(R.string.clear_downloaded_updates_auto_info),
              style = SonanceStageTokens.type.body,
              color = stage.inkSecondary,
            )
          }
        }

        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = SonanceStageTokens.shapes.sleeve,
          color = stage.tray,
          border = BorderStroke(1.dp, stage.border),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              painter = painterResource(R.drawable.manage_search),
              contentDescription = null,
              tint = stage.accent,
              modifier = Modifier.padding(top = 2.dp).size(18.dp),
            )
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = stringResource(R.string.manual_delete_hint_title),
                style = SonanceStageTokens.type.body,
                fontWeight = FontWeight.SemiBold,
                color = stage.inkPrimary,
              )
              Text(
                text = stringResource(R.string.manual_delete_hint_desc),
                style = SonanceStageTokens.type.caption,
                color = stage.inkSecondary,
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.End,
        ) {
          StageActionButton(
            label = stringResource(android.R.string.ok),
            onClick = onDismiss,
            leadingIconRes = R.drawable.arrow_forward,
          )
        }
      }
    }
  }
}
