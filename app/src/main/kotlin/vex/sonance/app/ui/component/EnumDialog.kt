package vex.sonance.app.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vex.sonance.app.ui.theme.SonanceStageTokens

@Composable
fun <T> EnumDialog(
  onDismiss: () -> Unit,
  onSelect: (T) -> Unit,
  title: String,
  current: T,
  values: List<T>,
  valueText: @Composable (T) -> String,
  valueDescription: (@Composable (T) -> String)? = null,
) {
  val colors = SonanceStageTokens.colors
  ListDialog(
    onDismiss = onDismiss,
    color = colors.elevated,
    title = {
      Text(
        text = title,
        style = SonanceStageTokens.type.title.copy(fontSize = 18.sp),
        color = colors.inkPrimary,
      )
    },
  ) {
    itemsIndexed(values) { _, value ->
      val selected = value == current
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 3.dp)
            .clip(SonanceStageTokens.shapes.row)
            .background(if (selected) colors.accent.copy(alpha = 0.14f) else colors.sleeve)
            .border(
              width = 1.dp,
              color = if (selected) colors.accent.copy(alpha = 0.72f) else colors.border,
              shape = SonanceStageTokens.shapes.row,
            )
            .clickable { onSelect(value) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
      ) {
        Box(
          modifier =
            Modifier.size(18.dp)
              .clip(CircleShape)
              .border(
                width = if (selected) 5.dp else 1.5.dp,
                color = if (selected) colors.accent else colors.inkMuted,
                shape = CircleShape,
              )
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = valueText(value),
            style =
              SonanceStageTokens.type.body.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              ),
            color = if (selected) colors.accent else colors.inkPrimary,
          )
          val description = valueDescription?.invoke(value).orEmpty()
          if (description.isNotEmpty()) {
            Text(
              text = description,
              style = SonanceStageTokens.type.caption,
              color = colors.inkSecondary,
            )
          }
        }
      }
    }
  }
}
