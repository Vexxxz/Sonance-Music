package echo.music.iad1tya.ui.component

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.ui.theme.SonanceColors
import echo.music.iad1tya.ui.utils.scrollToOnHighlight

@Composable
fun Material3SettingsGroup(
  title: String? = null,
  compact: Boolean = false,
  scrollState: ScrollState? = null,
  items: List<Material3SettingsItem>
) {
  if (items.isEmpty()) return
  val palette = LocalSonancePalette.current

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = if (compact) 4.dp else 6.dp)
  ) {
    title?.let {
      Text(
        text = it.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(
          fontWeight = FontWeight.SemiBold,
          letterSpacing = 1.sp,
          fontSize = 11.sp
        ),
        color = palette.textMedium.copy(alpha = 0.85f),
        modifier = Modifier.padding(
          start = 10.dp,
          bottom = if (compact) 6.dp else 8.dp,
          top = if (compact) 4.dp else 8.dp
        )
      )
    }

    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .animateContentSize(),
      shape = RoundedCornerShape(18.dp),
      color = palette.card,
      border = BorderStroke(1.dp, palette.border)
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        items.forEachIndexed { index, item ->
          Material3SettingsItemRow(item = item, compact = compact, scrollState = scrollState)
          if (index < items.size - 1) {
            HorizontalDivider(
              thickness = 0.5.dp,
              color = palette.border
            )
          }
        }
      }
    }
  }
}

@Composable
private fun Material3SettingsItemRow(
  item: Material3SettingsItem,
  compact: Boolean = false,
  scrollState: ScrollState? = null
) {
  val palette = LocalSonancePalette.current
  val backgroundColor =
    if (item.isHighlighted) palette.borderHighlight.copy(alpha = 0.35f)
    else Color.Transparent

  Row(
    modifier =
      Modifier.fillMaxWidth()
        .background(backgroundColor)
        .reactiveTouchLoop(
          accentColor = palette.accent,
          enabled = item.enabled && item.onClick != null
        )
        .clickable(
          enabled = item.enabled && item.onClick != null,
          onClick = { item.onClick?.invoke() }
        )
        .then(
          if (scrollState != null) Modifier.scrollToOnHighlight(scrollState, item.isHighlighted)
          else Modifier
        )
        .padding(
          horizontal = if (compact) 14.dp else 18.dp,
          vertical = if (compact) 10.dp else 14.dp
        ),
    verticalAlignment = Alignment.CenterVertically
  ) {
    if (item.customIcon != null) {
      Box(
        modifier =
          Modifier.size(if (compact) 30.dp else 34.dp)
            .clip(item.iconShape ?: RoundedCornerShape(8.dp))
            .background(palette.surface)
            .border(0.5.dp, palette.borderHighlight, item.iconShape ?: RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
      ) {
        item.customIcon.invoke()
      }
      Spacer(modifier = Modifier.width(if (compact) 12.dp else 14.dp))
    } else
      item.icon?.let { icon ->
        Box(
          modifier =
            Modifier.size(if (compact) 30.dp else 34.dp)
              .clip(item.iconShape ?: RoundedCornerShape(8.dp))
              .background(palette.surface)
              .border(0.5.dp, palette.borderHighlight, item.iconShape ?: RoundedCornerShape(8.dp)),
          contentAlignment = Alignment.Center
        ) {
          if (item.showBadge) {
            BadgedBox(badge = { Badge(containerColor = MaterialTheme.colorScheme.error) }) {
              if (item.tintIcon) {
                Icon(
                  painter = icon,
                  contentDescription = null,
                  tint =
                    if (!item.enabled) palette.textLow
                    else if (item.isHighlighted) palette.accent
                    else palette.textMedium,
                  modifier = Modifier.size(if (compact) 18.dp else 20.dp)
                )
              } else {
                Image(
                  painter = icon,
                  contentDescription = null,
                  modifier = Modifier.size(if (compact) 30.dp else 34.dp),
                  contentScale = ContentScale.Crop
                )
              }
            }
          } else {
            if (item.tintIcon) {
              Icon(
                painter = icon,
                contentDescription = null,
                tint =
                  if (!item.enabled) palette.textLow
                  else if (item.isHighlighted) palette.accent
                  else palette.textMedium,
                modifier = Modifier.size(if (compact) 18.dp else 20.dp)
              )
            } else {
              Image(
                painter = icon,
                contentDescription = null,
                modifier = Modifier.size(if (compact) 30.dp else 34.dp),
                contentScale = ContentScale.Crop
              )
            }
          }
        }

        Spacer(modifier = Modifier.width(if (compact) 12.dp else 14.dp))
      }

    Column(modifier = Modifier.weight(1f)) {
      ProvideTextStyle(
        MaterialTheme.typography.titleMedium.copy(
          fontWeight = FontWeight.SemiBold,
          fontSize = 15.sp,
          color =
            if (!item.enabled) palette.textLow
            else palette.textHigh
        )
      ) {
        item.title()
      }

      item.description?.let { desc ->
        Spacer(modifier = Modifier.height(2.dp))
        ProvideTextStyle(
          MaterialTheme.typography.bodySmall.copy(
            fontSize = 12.sp,
            color =
              if (!item.enabled) palette.textLow
              else palette.textMedium
          )
        ) {
          desc()
        }
      }
    }

    if (item.trailingContent != null) {
      Spacer(modifier = Modifier.width(8.dp))
      item.trailingContent.invoke()
    } else if (item.onClick != null) {
      Text(
        text = "›",
        fontSize = 20.sp,
        fontWeight = FontWeight.Medium,
        color = palette.textLow,
        modifier = Modifier.padding(start = 8.dp)
      )
    }
  }
}

data class Material3SettingsItem(
  val icon: Painter? = null,
  val customIcon: (@Composable () -> Unit)? = null,
  val title: @Composable () -> Unit,
  val description: (@Composable () -> Unit)? = null,
  val trailingContent: (@Composable () -> Unit)? = null,
  val showBadge: Boolean = false,
  val isHighlighted: Boolean = false,
  val tintIcon: Boolean = true,
  val iconShape: Shape? = null,
  val enabled: Boolean = true,
  val onClick: (() -> Unit)? = null
)
