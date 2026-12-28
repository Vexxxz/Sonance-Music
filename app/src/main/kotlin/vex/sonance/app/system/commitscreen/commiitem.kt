package vex.sonance.app.system.commitscreen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import vex.sonance.app.R
import vex.sonance.app.ui.theme.SonanceStageTokens

@Composable
fun CommitItem(commit: CommitData, onClick: () -> Unit) {
  val stage = SonanceStageTokens.colors
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Surface(
      modifier = Modifier.size(40.dp),
      shape = SonanceStageTokens.shapes.tag,
      color = stage.tray,
      border = BorderStroke(1.dp, stage.border),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          painter = painterResource(R.drawable.commit),
          contentDescription = null,
          tint = stage.accent,
          modifier = Modifier.size(18.dp),
        )
      }
    }

    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        text = commit.message,
        style = SonanceStageTokens.type.body,
        fontWeight = FontWeight.SemiBold,
        color = stage.inkPrimary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = commit.authorName,
          style = SonanceStageTokens.type.microTag,
          color = stage.accent,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "·",
          style = SonanceStageTokens.type.microTag,
          color = stage.inkMuted,
        )
        Text(
          text = commit.date,
          style = SonanceStageTokens.type.microTag,
          color = stage.inkSecondary,
        )
      }

      Surface(
        color = stage.tray,
        shape = SonanceStageTokens.shapes.tag,
        border = BorderStroke(1.dp, stage.border),
      ) {
        Text(
          text = commit.sha.take(7),
          style = SonanceStageTokens.type.microTag.copy(fontFamily = FontFamily.Monospace),
          color = stage.inkPrimary,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
      }
    }

    Spacer(Modifier.width(4.dp))

    if (commit.authorAvatarUrl != null) {
      AsyncImage(
        model = commit.authorAvatarUrl,
        contentDescription = commit.authorName,
        modifier = Modifier.size(36.dp).clip(CircleShape),
      )
    } else {
      Surface(
        modifier = Modifier.size(36.dp),
        shape = CircleShape,
        color = stage.tray,
        border = BorderStroke(1.dp, stage.border),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text(
            text = commit.authorName.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
            style = SonanceStageTokens.type.caption,
            fontWeight = FontWeight.Bold,
            color = stage.inkPrimary,
          )
        }
      }
    }
  }
}
