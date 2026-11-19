package com.music.echo.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.echo.playback.AudioQualityInfo
import com.music.echo.playback.QualityTier
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.usbaudio.DacDeviceState

/**
 * Sonance Audio Quality Badge
 * Minimal, elegant, and honest stream quality pill.
 * Anti-Slop: clean typography, no monospace, no fake sci-fi LED dots, no hallucinated tiers.
 */
@Composable
fun SonanceTelemetryCapsule(
  qualityInfo: AudioQualityInfo?,
  dacDeviceState: DacDeviceState?,
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null
) {
  val palette = LocalSonancePalette.current
  val isDacConnected = dacDeviceState is DacDeviceState.Connected
  val isLossless = isDacConnected || qualityInfo?.tier == QualityTier.LOSSLESS

  val labelText = when {
    isDacConnected -> {
      val dac = dacDeviceState as DacDeviceState.Connected
      val rate = dac.capabilities.supportedSampleRates.maxOrNull() ?: 96000
      val rateKHz = if (rate >= 1000) "${rate / 1000} kHz" else "$rate Hz"
      "Bit-Perfect • $rateKHz"
    }
    qualityInfo != null && qualityInfo.formattedText.isNotBlank() -> {
      qualityInfo.formattedText.replace("—", "-")
    }
    else -> ""
  }

  AnimatedVisibility(
    visible = labelText.isNotBlank(),
    enter = fadeIn(),
    exit = fadeOut()
  ) {
    val pillBackground = when {
      isLossless -> palette.accent.copy(alpha = 0.12f)
      else -> palette.card.copy(alpha = 0.60f)
    }

    val pillBorder = when {
      isLossless -> palette.accent.copy(alpha = 0.30f)
      else -> palette.border.copy(alpha = 0.40f)
    }

    val textColor = when {
      isLossless -> palette.accent
      else -> palette.textMedium
    }

    Box(
      modifier = modifier
        .clip(RoundedCornerShape(6.dp))
        .background(pillBackground)
        .border(
          width = 0.5.dp,
          color = pillBorder,
          shape = RoundedCornerShape(6.dp)
        )
        .then(
          if (onClick != null) {
            Modifier.clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null
            ) { onClick() }
          } else {
            Modifier
          }
        )
        .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
      Text(
        text = labelText,
        color = textColor,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.2.sp,
        maxLines = 1
      )
    }
  }
}
