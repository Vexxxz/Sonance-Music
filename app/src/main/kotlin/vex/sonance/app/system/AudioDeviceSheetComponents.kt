@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package vex.sonance.app.system

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.Error
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vex.sonance.app.R
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageFilterKeyChip
import vex.sonance.app.ui.component.StagePill
import vex.sonance.app.ui.component.StageTone
import vex.sonance.app.ui.theme.SonanceStageTokens

@Composable
internal fun AudioDeviceLoadingState() {
  val stage = SonanceStageTokens.colors
  Box(
    modifier = Modifier.fillMaxWidth().padding(32.dp),
    contentAlignment = Alignment.Center,
  ) {
    CircularProgressIndicator(
      modifier = Modifier.size(40.dp),
      strokeWidth = 3.dp,
      color = stage.accent,
    )
  }
}

@Composable
internal fun AudioDeviceErrorState(
  errorMessage: String,
  onRetry: () -> Unit,
) {
  val stage = SonanceStageTokens.colors
  Column(
    modifier = Modifier.fillMaxWidth().padding(32.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Icon(
      imageVector = Icons.Outlined.Error,
      contentDescription = null,
      modifier = Modifier.size(44.dp),
      tint = stage.error,
    )
    Spacer(modifier = Modifier.height(14.dp))
    Text(
      text = errorMessage,
      style = SonanceStageTokens.type.body,
      color = stage.inkPrimary,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(16.dp))
    StageActionButton(
      label = stringResource(R.string.retry),
      onClick = onRetry,
    )
  }
}

@Composable
internal fun ActiveAudioDeviceSection(
  effectiveDevices: List<AudioDevice>,
  activeDevice: AudioDevice?,
  hasBluetooth: Boolean,
  showDevicePopup: Boolean,
  currentVolume: Float,
  maxVolume: Int,
  onTogglePopup: () -> Unit,
  onSelectDevice: (AudioDevice) -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    activeDevice?.let { device ->
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .animateContentSize(
              animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing)
            ),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        AudioDeviceRow(
          device = device,
          currentVolume = currentVolume,
          maxVolume = maxVolume,
          modifier = Modifier.weight(1f),
        )

        AnimatedVisibility(
          visible = hasBluetooth,
          enter = fadeIn() + expandHorizontally(),
          exit = fadeOut() + shrinkHorizontally(),
        ) {
          DevicePopupToggleButton(
            isActive = device.isActive,
            expanded = showDevicePopup,
            onClick = onTogglePopup,
          )
        }
      }
    }

    AnimatedVisibility(
      visible = hasBluetooth && showDevicePopup,
      enter =
        expandVertically(animationSpec = tween(300, easing = FastOutSlowInEasing)) +
          fadeIn(tween(200)),
      exit =
        shrinkVertically(animationSpec = tween(250, easing = FastOutSlowInEasing)) +
          fadeOut(tween(150)),
    ) {
      AudioDevicePopupList(
        devices = effectiveDevices,
        onSelectDevice = onSelectDevice,
      )
    }
  }
}

@Composable
private fun DevicePopupToggleButton(
  isActive: Boolean,
  expanded: Boolean,
  onClick: () -> Unit,
) {
  val stage = SonanceStageTokens.colors
  val chevronRotation by
    animateFloatAsState(
      targetValue = if (expanded) 180f else 0f,
      animationSpec = tween(durationMillis = 300),
      label = "chevron",
    )
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.padding(start = 10.dp),
  ) {
    Surface(
      onClick = onClick,
      shape = SonanceStageTokens.shapes.sleeve,
      color = if (isActive) stage.accent else stage.tray,
      border = BorderStroke(1.dp, if (isActive) stage.accent else stage.borderStrong),
      tonalElevation = 0.dp,
      modifier = Modifier.size(64.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = Icons.Filled.ExpandMore,
          contentDescription = null,
          modifier = Modifier.size(26.dp).graphicsLayer { rotationZ = chevronRotation },
          tint = if (isActive) stage.onAccent else stage.inkPrimary,
        )
      }
    }
  }
}

@Composable
private fun AudioDevicePopupList(
  devices: List<AudioDevice>,
  onSelectDevice: (AudioDevice) -> Unit,
) {
  val stage = SonanceStageTokens.colors
  Surface(
    shape = SonanceStageTokens.shapes.sleeve,
    color = stage.sleeve,
    border = BorderStroke(1.dp, stage.borderStrong),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = stringResource(R.string.audio_devices).uppercase(),
        style = SonanceStageTokens.type.microTag,
        color = stage.accent,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
      )

      devices.forEach { dev ->
        key(dev.name + dev.type) {
          val isSelected = dev.isActive
          Surface(
            onClick = { onSelectDevice(dev) },
            shape = SonanceStageTokens.shapes.sleeve,
            color = if (isSelected) stage.tray else stage.sleeveAlt,
            border =
              BorderStroke(
                1.dp,
                if (isSelected) stage.accent.copy(alpha = 0.6f) else stage.border,
              ),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp).fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(
                imageVector = dev.type.iconVector(),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = if (isSelected) stage.accent else stage.inkSecondary,
              )
              Text(
                text =
                  if (dev.type == AudioDeviceType.PHONE_SPEAKER) stringResource(R.string.this_phone)
                  else dev.name,
                style = SonanceStageTokens.type.body,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                color = stage.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              if (isSelected) {
                Icon(
                  imageVector = Icons.Filled.VolumeUp,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                  tint = stage.accent,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun AudioDeviceRow(
  device: AudioDevice,
  currentVolume: Float,
  maxVolume: Int,
  modifier: Modifier = Modifier,
) {
  val stage = SonanceStageTokens.colors
  val isActiveDevice = device.isActive
  val backgroundScale by
    animateFloatAsState(
      targetValue = if (isActiveDevice) 1.06f else 1f,
      animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
      label = "activeDeviceScale",
    )

  Surface(
    modifier = modifier,
    shape = SonanceStageTokens.shapes.sleeve,
    color = if (isActiveDevice) stage.tray else stage.sleeve,
    border =
      BorderStroke(
        1.dp,
        if (isActiveDevice) stage.accent.copy(alpha = 0.55f) else stage.border,
      ),
    tonalElevation = 0.dp,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Box(
        modifier = Modifier.size(48.dp),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier =
            Modifier.matchParentSize()
              .graphicsLayer(scaleX = backgroundScale, scaleY = backgroundScale)
              .background(
                color = if (isActiveDevice) stage.accent.copy(alpha = 0.16f) else stage.sleeveAlt,
                shape = SonanceStageTokens.shapes.tag,
              )
        )
        Icon(
          imageVector = device.type.iconVector(),
          contentDescription = null,
          tint = if (isActiveDevice) stage.accent else stage.inkSecondary,
          modifier = Modifier.size(22.dp),
        )
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
        Text(
          text = device.name,
          style = SonanceStageTokens.type.sectionTitle,
          fontWeight = FontWeight.SemiBold,
          color = stage.inkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(6.dp))
        StagePill(
          text = if (isActiveDevice) "Connected" else "Available",
          tone = if (isActiveDevice) StageTone.Success else StageTone.Neutral,
        )
      }

      if (isActiveDevice && device.type != AudioDeviceType.PHONE_SPEAKER && maxVolume > 0) {
        val value = ((currentVolume / maxVolume) * 100).toInt().coerceIn(0, 100)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          modifier = Modifier.padding(end = 4.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.VolumeUp,
            contentDescription = "Volume level",
            tint = stage.accent,
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = "$value%",
            style = SonanceStageTokens.type.microTag.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = stage.inkPrimary,
          )
        }
      }
    }
  }
}

@Composable
internal fun BluetoothBatteryIndicator(batteryLevel: Int) {
  val stage = SonanceStageTokens.colors
  val density = LocalDensity.current
  val strokeWidthPx = with(density) { 4.dp.toPx() }
  val wavyStroke = remember(strokeWidthPx) { Stroke(width = strokeWidthPx, cap = StrokeCap.Round) }

  Box(
    modifier = Modifier.padding(start = 8.dp).size(52.dp),
    contentAlignment = Alignment.Center,
  ) {
    CircularWavyProgressIndicator(
      progress = { (batteryLevel.toFloat() / 100f).coerceIn(0f, 1f) },
      modifier = Modifier.fillMaxSize(),
      color = stage.accent,
      trackColor = stage.borderStrong,
      stroke = wavyStroke,
      trackStroke = wavyStroke,
      gapSize = 3.dp,
    )
    Text(
      text = "$batteryLevel%",
      style = SonanceStageTokens.type.microTag.copy(fontFeatureSettings = "tnum"),
      fontWeight = FontWeight.Bold,
      color = stage.inkPrimary,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
internal fun QualityOptionSelector(
  titleRes: Int,
  options: List<String>,
  selectedIndex: Int,
  onSelectIndex: (Int) -> Unit,
) {
  val stage = SonanceStageTokens.colors
  Column(modifier = Modifier.fillMaxWidth()) {
    Text(
      text = stringResource(titleRes).uppercase(),
      style = SonanceStageTokens.type.microTag,
      color = stage.inkSecondary,
      modifier = Modifier.padding(bottom = 10.dp).fillMaxWidth(),
    )

    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      options.forEachIndexed { index, label ->
        StageFilterKeyChip(
          label = label,
          selected = selectedIndex == index,
          onClick = { onSelectIndex(index) },
          modifier = Modifier.semantics { role = Role.RadioButton },
        )
      }
    }
  }
}
