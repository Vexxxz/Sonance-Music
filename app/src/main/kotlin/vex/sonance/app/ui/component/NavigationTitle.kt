package vex.sonance.app.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vex.sonance.app.R
import vex.sonance.app.ui.theme.SonanceStageTokens

@Composable
fun NavigationTitle(
  title: String,
  modifier: Modifier = Modifier,
  label: String? = null,
  thumbnail: (@Composable () -> Unit)? = null,
  onClick: (() -> Unit)? = null,
  onPlayAllClick: (() -> Unit)? = null,
) {
  val colors = SonanceStageTokens.colors
  val rowContent: @Composable () -> Unit = {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      thumbnail?.invoke()

      Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.weight(1f),
      ) {
        label?.let {
          Text(
            text = it.uppercase(),
            style = SonanceStageTokens.type.microTag,
            color = colors.accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Text(
          text = title,
          style = SonanceStageTokens.type.stageTitle,
          color = colors.inkPrimary,
          overflow = TextOverflow.Ellipsis,
          maxLines = 2,
        )
      }

      onPlayAllClick?.let { playAllClick ->
        StageActionButton(
          label = stringResource(R.string.play_all),
          onClick = playAllClick,
          tone = StageButtonTone.Secondary,
          minHeight = 34.dp,
          shape = SonanceStageTokens.shapes.tag,
        )
      }

      if (onClick != null) {
        StageKeyButton(
          contentDescription = title,
          onClick = onClick,
          size = 34.dp,
          shape = SonanceStageTokens.shapes.tag,
        ) {
          Icon(
            painter = painterResource(R.drawable.arrow_forward),
            contentDescription = null,
            tint = colors.inkPrimary,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }
  }

  if (onClick != null) {
    StageSurfaceRow(
      onClick = onClick,
      shape = SonanceStageTokens.shapes.row,
      modifier =
        modifier
          .fillMaxWidth()
          .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
          .padding(horizontal = SonanceStageTokens.spacing.screenHorizontal, vertical = 4.dp),
    ) {
      rowContent()
    }
  } else {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        modifier
          .fillMaxWidth()
          .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
          .padding(horizontal = SonanceStageTokens.spacing.screenHorizontal, vertical = 10.dp),
    ) {
      rowContent()
    }
  }
}
