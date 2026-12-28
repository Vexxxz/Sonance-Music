package vex.sonance.app.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import vex.sonance.app.ui.theme.SonanceStageTokens

@Composable
fun EmptyPlaceholder(
  @DrawableRes icon: Int,
  text: String,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  Box(
    modifier = modifier.fillMaxSize().padding(20.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = SonanceStageTokens.shapes.sleeve,
      color = colors.sleeve,
      border = BorderStroke(1.dp, colors.border),
      modifier = Modifier.widthIn(max = 380.dp).fillMaxWidth(),
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
      ) {
        Surface(
          shape = SonanceStageTokens.shapes.orb,
          color = colors.accent.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.4f)),
          modifier = Modifier.size(64.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Image(
              painter = painterResource(icon),
              contentDescription = null,
              colorFilter = ColorFilter.tint(colors.accent),
              modifier = Modifier.size(30.dp),
            )
          }
        }

        Text(
          text = text,
          style = SonanceStageTokens.type.labelStrong,
          color = colors.inkPrimary,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}
