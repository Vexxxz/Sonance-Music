package echo.music.iad1tya.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.ui.theme.SonanceColors

/**
 * Clean Section Header
 * Minimalist, human, clear visual hierarchy without gimmicky slop.
 */
@Composable
fun SonanceSectionHeader(
  title: String,
  modifier: Modifier = Modifier
) {
  val palette = LocalSonancePalette.current
  Text(
    text = title.uppercase(),
    style = MaterialTheme.typography.labelSmall.copy(
      fontWeight = FontWeight.SemiBold,
      letterSpacing = 1.sp,
      fontSize = 11.sp
    ),
    color = palette.textMedium.copy(alpha = 0.85f),
    modifier = modifier.padding(start = 8.dp, top = 14.dp, bottom = 8.dp)
  )
}

/**
 * Tactile Segmented Control
 * Eliminates modal dialogs for 2-4 discrete choices (e.g. bitrate, themes).
 */
@Composable
fun <T> SonanceSegmentedControl(
  options: List<Pair<T, String>>,
  selected: T,
  onSelect: (T) -> Unit,
  modifier: Modifier = Modifier,
  activeColor: Color? = null
) {
  val palette = LocalSonancePalette.current
  val resolvedActiveColor = activeColor ?: palette.accent
  Row(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(palette.surface)
      .border(0.5.dp, palette.border, RoundedCornerShape(12.dp))
      .padding(3.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    options.forEach { (value, label) ->
      val isSelected = value == selected
      val bgColor by animateColorAsState(
        targetValue = if (isSelected) palette.card else Color.Transparent,
        animationSpec = tween(durationMillis = 150),
        label = "segmentBg"
      )
      val textColor by animateColorAsState(
        targetValue = if (isSelected) palette.textHigh else palette.textMedium,
        animationSpec = tween(durationMillis = 150),
        label = "segmentText"
      )

      Box(
        modifier = Modifier
          .weight(1f)
          .clip(RoundedCornerShape(9.dp))
          .background(bgColor)
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null
          ) { onSelect(value) }
          .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          if (isSelected) {
            Box(
              modifier = Modifier
                .size(5.dp)
                .clip(RoundedCornerShape(2.5.dp))
                .background(resolvedActiveColor)
            )
            Spacer(Modifier.width(5.dp))
          }
          Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
              fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
              fontSize = 12.sp
            ),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
    }
  }
}

/**
 * Direct Inline Slider Tile
 * Eliminates modal popup sliders.
 */
@Composable
fun SonanceSliderTile(
  title: String,
  valueText: String,
  value: Float,
  valueRange: ClosedFloatingPointRange<Float>,
  steps: Int = 0,
  onValueChange: (Float) -> Unit,
  modifier: Modifier = Modifier,
  icon: Painter? = null
) {
  val palette = LocalSonancePalette.current
  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp, vertical = 14.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
          Box(
            modifier = Modifier
              .size(32.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(palette.surface)
              .border(0.5.dp, palette.borderHighlight, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              painter = icon,
              contentDescription = null,
              tint = palette.textMedium,
              modifier = Modifier.size(18.dp)
            )
          }
          Spacer(Modifier.width(12.dp))
        }
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp
          ),
          color = palette.textHigh
        )
      }
      Surface(
        shape = RoundedCornerShape(6.dp),
        color = palette.surface
      ) {
        Text(
          text = valueText,
          style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp
          ),
          color = palette.accent,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
      }
    }

    Spacer(Modifier.height(8.dp))

    Slider(
      value = value,
      onValueChange = onValueChange,
      valueRange = valueRange,
      steps = steps,
      colors = SliderDefaults.colors(
        thumbColor = palette.accent,
        activeTrackColor = palette.accent,
        inactiveTrackColor = palette.border
      ),
      modifier = Modifier.fillMaxWidth()
    )
  }
}

/**
 * Clean Setting Toggle Row
 * Human-scaled, high contrast, zero unnecessary boilerplate.
 */
@Composable
fun SonanceToggleRow(
  title: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  icon: Painter? = null,
  enabled: Boolean = true
) {
  val palette = LocalSonancePalette.current
  Row(
    modifier = modifier
      .fillMaxWidth()
      .clickable(enabled = enabled) { onCheckedChange(!checked) }
      .padding(horizontal = 16.dp, vertical = if (subtitle != null) 12.dp else 10.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    if (icon != null) {
      Box(
        modifier = Modifier
          .size(32.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(palette.surface)
          .border(0.5.dp, palette.borderHighlight, RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          painter = icon,
          contentDescription = null,
          tint = if (enabled) palette.textMedium else palette.textLow,
          modifier = Modifier.size(18.dp)
        )
      }
      Spacer(Modifier.width(12.dp))
    }

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium.copy(
          fontWeight = FontWeight.SemiBold,
          fontSize = 14.5.sp
        ),
        color = if (enabled) palette.textHigh else palette.textLow
      )
      if (subtitle != null) {
        Spacer(Modifier.height(2.dp))
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
          color = if (enabled) palette.textMedium else palette.textLow
        )
      }
    }

    Spacer(Modifier.width(12.dp))

    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      enabled = enabled,
      colors = SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = palette.accent,
        uncheckedThumbColor = palette.textMedium,
        uncheckedTrackColor = palette.surface,
        uncheckedBorderColor = palette.border
      )
    )
  }
}

/**
 * Clean Setting Navigation Row
 */
@Composable
fun SonanceNavRow(
  title: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  value: String? = null,
  icon: Painter? = null
) {
  val palette = LocalSonancePalette.current
  Row(
    modifier = modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    if (icon != null) {
      Box(
        modifier = Modifier
          .size(32.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(palette.surface)
          .border(0.5.dp, palette.borderHighlight, RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          painter = icon,
          contentDescription = null,
          tint = palette.textMedium,
          modifier = Modifier.size(18.dp)
        )
      }
      Spacer(Modifier.width(12.dp))
    }

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium.copy(
          fontWeight = FontWeight.SemiBold,
          fontSize = 14.5.sp
        ),
        color = palette.textHigh
      )
      if (subtitle != null) {
        Spacer(Modifier.height(2.dp))
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
          color = palette.textMedium
        )
      }
    }

    if (value != null) {
      Spacer(Modifier.width(8.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.bodySmall.copy(
          fontWeight = FontWeight.Medium,
          fontSize = 13.sp
        ),
        color = palette.textMedium
      )
    }

    Spacer(Modifier.width(6.dp))
    Text(
      text = "›",
      style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
      color = palette.textLow
    )
  }
}

/**
 * Clean Hairline Divider
 */
@Composable
fun SonanceDivider(modifier: Modifier = Modifier) {
  val palette = LocalSonancePalette.current
  androidx.compose.material3.HorizontalDivider(
    thickness = 0.5.dp,
    color = palette.border,
    modifier = modifier
  )
}

/**
 * Standard Surface Container for settings groups
 */
@Composable
fun SonanceCard(
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit
) {
  val palette = LocalSonancePalette.current
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    color = palette.card,
    border = BorderStroke(1.dp, palette.border)
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      content()
    }
  }
}
