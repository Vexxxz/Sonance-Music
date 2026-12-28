package vex.sonance.app.ui.screens.wrapped

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vex.sonance.app.R
import vex.sonance.app.ui.theme.SonanceStageTokens

/** Dismissible Listening Stage entry banner card for Sonance Rewind. */
@Composable
fun WrappedBannerCard(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  onDismiss: (() -> Unit)? = null,
) {
  val stage = SonanceStageTokens.colors
  var isVisible by remember { mutableStateOf(true) }

  AnimatedVisibility(
    visible = isVisible,
    enter = fadeIn() + expandVertically(),
    exit = fadeOut() + shrinkVertically(),
  ) {
    val cardShape = SonanceStageTokens.shapes.sleeve
    Surface(
      shape = cardShape,
      color = stage.sleeve,
      tonalElevation = 0.dp,
      border = BorderStroke(1.dp, stage.borderStrong),
      modifier = modifier.fillMaxWidth().clip(cardShape).clickable(onClick = onClick),
    ) {
      Row(
        modifier =
          Modifier.fillMaxWidth().padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier.size(46.dp)
              .clip(SonanceStageTokens.shapes.tag)
              .background(stage.accent.copy(alpha = 0.16f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            painter = painterResource(R.drawable.ic_sonance_wrapped),
            contentDescription = null,
            tint = stage.accent,
            modifier = Modifier.size(24.dp),
          )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
          Text(
            text = "SONANCE REWIND",
            style = SonanceStageTokens.type.microTag,
            color = stage.accent,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = "Your Sound Journey",
            style = SonanceStageTokens.type.sectionTitle,
            fontWeight = FontWeight.SemiBold,
            color = stage.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = "Tap to explore your top songs, artists & stats",
            style = SonanceStageTokens.type.caption,
            color = stage.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        if (onDismiss != null) {
          IconButton(
            onClick = {
              isVisible = false
              onDismiss()
            },
            modifier = Modifier.size(36.dp),
          ) {
            Icon(
              painter = painterResource(R.drawable.close),
              contentDescription = "Dismiss",
              tint = stage.inkSecondary,
              modifier = Modifier.size(18.dp),
            )
          }
        } else {
          Icon(
            painter = painterResource(R.drawable.arrow_forward),
            contentDescription = null,
            tint = stage.inkSecondary,
            modifier = Modifier.padding(end = 8.dp).size(18.dp),
          )
        }
      }
    }
  }
}
