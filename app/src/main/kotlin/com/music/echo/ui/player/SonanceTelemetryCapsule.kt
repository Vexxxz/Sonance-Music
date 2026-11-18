package com.music.echo.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.echo.playback.AudioQualityInfo
import com.music.echo.playback.QualityTier
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.ui.theme.SonanceColors
import echo.music.usbaudio.DacDeviceState

/**
 * Sonance Hardware Telemetry Capsule
 * Prominently displays live audiophile stream metrics directly on the soundstage front.
 * Complies with Anti-Slop R-02 (zero em dashes).
 */
@Composable
fun SonanceTelemetryCapsule(
  qualityInfo: AudioQualityInfo?,
  dacDeviceState: DacDeviceState?,
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null
) {
  val palette = LocalSonancePalette.current
  val tier = qualityInfo?.tier

  val isDacConnected = dacDeviceState is DacDeviceState.Connected
  val tierColor = when {
    isDacConnected -> palette.accent
    tier == QualityTier.LOSSLESS -> palette.accent
    tier == QualityTier.AURA -> SonanceColors.AuraAmber
    tier == QualityTier.BITCHORD -> SonanceColors.BitChordPurple
    else -> palette.textMedium
  }

  val labelText = when {
    isDacConnected -> {
      val dac = dacDeviceState as DacDeviceState.Connected
      val rate = dac.capabilities.supportedSampleRates.maxOrNull() ?: 96000
      val bits = dac.capabilities.supportedFormats.maxOfOrNull { it.bitDepth } ?: 24
      val rateKHz = if (rate >= 1000) "${rate / 1000} kHz" else "$rate Hz"
      "BIT-PERFECT • $bits-bit / $rateKHz"
    }
    qualityInfo != null && qualityInfo.formattedText.isNotBlank() -> {
      qualityInfo.formattedText.replace("—", "-")
    }
    else -> "LIVE STREAM • PCM"
  }

  Box(
    modifier = modifier
      .clip(RoundedCornerShape(8.dp))
      .background(palette.card.copy(alpha = 0.85f))
      .border(
        width = 1.dp,
        color = palette.border,
        shape = RoundedCornerShape(8.dp)
      )
      .then(
        if (onClick != null) {
          Modifier.clickable { onClick() }
        } else {
          Modifier
        }
      )
      .padding(horizontal = 10.dp, vertical = 5.dp)
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      Box(
        modifier = Modifier
          .size(6.dp)
          .background(tierColor, CircleShape)
      )

      Text(
        text = labelText,
        color = palette.textHigh,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Monospace,
        letterSpacing = 0.8.sp,
        maxLines = 1
      )
    }
  }
}
