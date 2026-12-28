package vex.sonance.app.ui.component

import androidx.compose.animation.animateContentSize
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
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import vex.sonance.app.ui.theme.SonanceStageTokens

@Composable
fun IntegrationCard(title: String? = null, items: List<IntegrationCardItem>) {
  val stage = SonanceStageTokens.colors
  Column(modifier = Modifier.fillMaxWidth()) {
    title?.let {
      Text(
        text = it.uppercase(),
        style = SonanceStageTokens.type.microTag,
        color = stage.accent,
        modifier = Modifier.padding(bottom = 8.dp, top = 8.dp),
      )
    }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      items.forEach { item ->
        Surface(
          modifier = Modifier.fillMaxWidth().animateContentSize(),
          shape = SonanceStageTokens.shapes.sleeve,
          color = if (item.isHighlighted) stage.tray else stage.sleeve,
          border =
            BorderStroke(
              1.dp,
              if (item.isHighlighted) stage.accent.copy(alpha = 0.45f) else stage.border,
            ),
          tonalElevation = 0.dp,
        ) {
          IntegrationCardItemRow(item = item)
        }
      }
    }
  }
}

@Composable
private fun IntegrationCardItemRow(item: IntegrationCardItem) {
  val stage = SonanceStageTokens.colors
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clickable(enabled = item.onClick != null, onClick = { item.onClick?.invoke() })
        .padding(horizontal = 16.dp, vertical = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    item.icon?.let { icon ->
      Box(
        modifier =
          Modifier.size(40.dp)
            .clip(SonanceStageTokens.shapes.tag)
            .background(
              if (item.isHighlighted) stage.accent.copy(alpha = 0.16f)
              else stage.tray
            ),
        contentAlignment = Alignment.Center,
      ) {
        if (item.showBadge) {
          BadgedBox(badge = { Badge(containerColor = stage.error) }) {
            Icon(
              painter = icon,
              contentDescription = null,
              tint = if (item.isHighlighted) stage.accent else stage.inkPrimary,
              modifier = Modifier.size(22.dp),
            )
          }
        } else {
          Icon(
            painter = icon,
            contentDescription = null,
            tint = if (item.isHighlighted) stage.accent else stage.inkPrimary,
            modifier = Modifier.size(22.dp),
          )
        }
      }

      Spacer(modifier = Modifier.width(14.dp))
    }

    Column(modifier = Modifier.weight(1f)) {
      ProvideTextStyle(
        SonanceStageTokens.type.sectionTitle.copy(
          color = stage.inkPrimary,
          fontWeight = FontWeight.SemiBold,
        )
      ) {
        item.title()
      }

      item.description?.let { desc ->
        Spacer(modifier = Modifier.height(3.dp))
        ProvideTextStyle(
          SonanceStageTokens.type.caption.copy(color = stage.inkSecondary)
        ) {
          desc()
        }
      }
    }

    item.trailingContent?.let { trailing ->
      Spacer(modifier = Modifier.width(10.dp))
      trailing()
    }
  }
}

data class IntegrationCardItem(
  val icon: Painter? = null,
  val title: @Composable () -> Unit,
  val description: (@Composable () -> Unit)? = null,
  val trailingContent: (@Composable () -> Unit)? = null,
  val showBadge: Boolean = false,
  val isHighlighted: Boolean = false,
  val onClick: (() -> Unit)? = null,
)
