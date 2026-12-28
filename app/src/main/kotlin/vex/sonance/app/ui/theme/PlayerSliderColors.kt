package vex.sonance.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import vex.sonance.app.constants.PlayerBackgroundStyle

object PlayerSliderColors {

  @Composable
  fun getSliderColors(
    activeColor: Color,
    playerBackground: PlayerBackgroundStyle,
    useDarkTheme: Boolean,
  ): SliderColors {
    val inactiveTrackColor =
      when {
        !useDarkTheme -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
        playerBackground == PlayerBackgroundStyle.DEFAULT ->
          MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        else -> Color.White.copy(alpha = 0.4f)
      }

    return SliderDefaults.colors(
      activeTrackColor = activeColor,
      activeTickColor = activeColor,
      thumbColor = activeColor,
      inactiveTrackColor = inactiveTrackColor,
      disabledActiveTrackColor = activeColor,
      disabledInactiveTrackColor = inactiveTrackColor,
      disabledThumbColor = activeColor,
    )
  }
}
