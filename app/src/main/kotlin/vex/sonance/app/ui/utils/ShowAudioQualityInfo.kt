package vex.sonance.app.ui.utils

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.util.Locale
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.db.entities.FormatEntity
import vex.sonance.app.db.entities.Song
import vex.sonance.app.playback.AudioQualityClassifier
import vex.sonance.app.playback.QualityTier
import vex.sonance.app.playback.audio.bluetooth.BluetoothAudioTracker
import vex.sonance.app.system.getConnectedBluetoothDeviceName
import vex.sonance.app.ui.component.LocalBottomSheetPageState
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.isLocalMediaId
import vex.sonance.audio.usb.DacDeviceState

/**
 * Audio quality and playback signal sheet opened from the player quality chip or the 3-dot menu.
 */
@Composable
fun ShowAudioQualityInfo(videoId: String) {
  if (videoId.isBlank()) return

  val colors = SonanceStageTokens.colors
  val windowInsets = WindowInsets.systemBars
  val context = LocalContext.current
  val database = LocalDatabase.current
  val sheetState = LocalBottomSheetPageState.current
  val playerConnection = LocalPlayerConnection.current

  var song by remember { mutableStateOf<Song?>(null) }
  var currentFormat by remember { mutableStateOf<FormatEntity?>(null) }
  LaunchedEffect(videoId) { database.song(videoId).collect { song = it } }
  LaunchedEffect(videoId) { database.format(videoId).collect { currentFormat = it } }

  val activeMediaId = playerConnection?.mediaMetadata?.collectAsState()?.value?.id
  val isCurrentlyPlayingTrack = activeMediaId == videoId
  val currentLiveFormat = playerConnection?.currentLiveAudioFormat?.collectAsState()?.value
  val liveFormat = if (isCurrentlyPlayingTrack) currentLiveFormat else null
  val isAddonStream by
    playerConnection?.isCurrentStreamFromExtension?.collectAsState()
      ?: remember { mutableStateOf(false) }

  val bluetoothTracker = remember(context) { BluetoothAudioTracker(context) }
  DisposableEffect(bluetoothTracker) {
    bluetoothTracker.start()
    onDispose { bluetoothTracker.stop() }
  }
  val bluetoothTelemetry by bluetoothTracker.telemetry.collectAsState()
  val bluetoothDeviceName =
    remember(context, bluetoothTelemetry) { getConnectedBluetoothDeviceName(context) }

  val dacDeviceState by
    playerConnection?.service?.usbDacManager?.activeDacFlow?.collectAsState()
      ?: remember { mutableStateOf<DacDeviceState>(DacDeviceState.Disconnected) }
  val castHandler =
    remember(playerConnection) {
      runCatching { playerConnection?.service?.castConnectionHandler }.getOrNull()
    }
  val isCasting by castHandler?.isCasting?.collectAsState() ?: remember { mutableStateOf(false) }
  val castDeviceName by
    castHandler?.castDeviceName?.collectAsState() ?: remember { mutableStateOf(null) }

  val qualityInfo =
    remember(liveFormat, currentFormat, isCurrentlyPlayingTrack, isAddonStream) {
      AudioQualityClassifier.classify(
        liveFormat = liveFormat,
        formatEntity = currentFormat,
        isAddonSource = isCurrentlyPlayingTrack && isAddonStream,
      )
    }

  val effectiveContentLength = currentFormat?.contentLength?.takeIf { it > 0L }
  val effectiveSampleRate = qualityInfo.sampleRateHz?.takeIf { it > 0 }
  val effectiveBitDepth = qualityInfo.bitDepth?.takeIf { it > 0 }
  val effectiveBitrate =
    qualityInfo.bitrateBps.takeIf { it > 0 }
      ?: AudioQualityClassifier.estimateBitrateBps(
        contentLengthBytes = effectiveContentLength,
        durationMs = song?.song?.duration?.toLong(),
      )
  val effectiveMimeType =
    currentFormat?.mimeType?.substringBefore(";")?.takeIf { it.isNotBlank() }
      ?: liveFormat?.sampleMimeType?.substringBefore(";")?.takeIf { it.isNotBlank() }
  val effectiveCodec =
    qualityInfo.codec.ifBlank {
      currentFormat?.codecs?.takeIf { it.isNotBlank() }
        ?: liveFormat?.codecs?.takeIf { it.isNotBlank() }
        ?: "-"
    }

  val isHiRes =
    qualityInfo.tier == QualityTier.LOSSLESS &&
      ((effectiveBitDepth ?: 0) >= 24 || (effectiveSampleRate ?: 0) > 48_000)
  val tierTitle =
    when {
      isHiRes -> "Hi-Res Lossless"
      qualityInfo.tier == QualityTier.LOSSLESS -> "Lossless"
      qualityInfo.tier == QualityTier.HIGH -> "Kualitas Tinggi"
      else -> "Standar"
    }
  val tierAccent =
    when (qualityInfo.tier) {
      QualityTier.LOSSLESS -> colors.success
      QualityTier.HIGH -> colors.accent
      else -> colors.inkSecondary
    }

  val streamSourceLabel =
    when {
      videoId.isLocalMediaId() -> "File lokal di perangkat"
      isCurrentlyPlayingTrack && isAddonStream -> "Lossless bawaan (FLAC)"
      qualityInfo.tier == QualityTier.LOSSLESS -> "Cache / stream lossless"
      (currentFormat?.itag ?: 0) > 0 -> "Stream YouTube (itag ${currentFormat?.itag})"
      else -> "Stream adaptif"
    }

  val outputRouteLabel =
    when {
      dacDeviceState is DacDeviceState.Connected -> {
        val rate =
          (dacDeviceState as DacDeviceState.Connected).capabilities.supportedSampleRates.maxOrNull()
        val rateStr = rate?.let(::formatSampleRateDisplay) ?: "Direct PCM"
        "USB DAC ($rateStr)"
      }
      isCasting -> castDeviceName?.takeIf { it.isNotBlank() }?.let { "Cast ke $it" } ?: "Google Cast"
      bluetoothTelemetry.isConnected -> {
        val btName = bluetoothDeviceName?.takeIf { it.isNotBlank() } ?: "Bluetooth"
        if (bluetoothTelemetry.hasNamedCodec) {
          "$btName (${bluetoothTelemetry.codecName.uppercase(Locale.US)})"
        } else {
          btName
        }
      }
      !bluetoothDeviceName.isNullOrBlank() -> bluetoothDeviceName
      else -> "Speaker / kabel audio"
    }

  val playerVolumeText = playerConnection?.let { "${(it.player.volume * 100).toInt()}%" }

  val headlineSpec =
    buildList {
        add(effectiveCodec.uppercase(Locale.US))
        effectiveBitDepth?.let { add("$it-bit") }
        effectiveSampleRate?.let { add(formatSampleRateDisplay(it)) }
        effectiveBitrate?.let { add("${it / 1000} Kbps") }
      }
      .joinToString("  ")

  val rows = buildList {
    add("Sumber" to streamSourceLabel)
    add("Output" to outputRouteLabel)
    add("Codec" to effectiveCodec.uppercase(Locale.US))
    effectiveMimeType?.let { add("Format" to it) }
    effectiveSampleRate?.let { add("Sample rate" to "${formatSampleRateDisplay(it)} ($it Hz)") }
    effectiveBitDepth?.let { add("Bit depth" to "$it-bit") }
    effectiveBitrate?.let { add("Bitrate" to "${it / 1000} Kbps") }
    effectiveContentLength?.let {
      add("Ukuran file" to Formatter.formatShortFileSize(context, it))
    }
    currentFormat?.loudnessDb?.let { add("Loudness" to "$it dB") }
    playerVolumeText?.let { add("Volume" to it) }
    currentFormat?.itag?.takeIf { it > 0 }?.let { add("Itag" to it.toString()) }
  }

  LazyColumn(
    state = rememberLazyListState(),
    modifier =
      Modifier.fillMaxSize()
        .padding(bottom = windowInsets.asPaddingValues().calculateBottomPadding())
        .padding(horizontal = 20.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    item {
      StageSheetTopHeader(
        title = "Kualitas Audio",
        closeLabel = stringResource(R.string.done),
        onClose = { sheetState.dismiss() },
      )
    }

    // Main quality hero block
    item {
      Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier =
          Modifier.fillMaxWidth()
            .clip(SonanceStageTokens.shapes.sleeve)
            .background(colors.sleeve)
            .border(1.dp, tierAccent.copy(alpha = 0.4f), SonanceStageTokens.shapes.sleeve)
            .padding(horizontal = 16.dp, vertical = 16.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            painter =
              painterResource(
                if (qualityInfo.tier == QualityTier.LOSSLESS) R.drawable.ic_apple_lossless
                else R.drawable.graphic_eq
              ),
            contentDescription = null,
            tint = tierAccent,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = tierTitle,
            style = SonanceStageTokens.type.labelStrong,
            color = tierAccent,
          )
        }

        if (headlineSpec.isNotBlank()) {
          Text(
            text = headlineSpec,
            style = SonanceStageTokens.type.stageDisplay,
            color = colors.inkPrimary,
          )
        }
      }
    }

    // Clean flat specification table (no repeated card boxes)
    item {
      StageKeyValueList(
        rows = rows,
        context = context,
      )
    }

    item { Spacer(Modifier.height(12.dp)) }
  }
}

@Composable
internal fun StageSheetTopHeader(
  title: String,
  closeLabel: String,
  onClose: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Row(
    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = title,
      style = SonanceStageTokens.type.stageDisplay,
      color = colors.inkPrimary,
    )
    Text(
      text = closeLabel,
      style = SonanceStageTokens.type.labelStrong,
      color = colors.accent,
      modifier =
        Modifier.clip(CircleShape)
          .clickable(onClick = onClose)
          .padding(horizontal = 10.dp, vertical = 6.dp),
    )
  }
}

@Composable
internal fun StageKeyValueList(
  rows: List<Pair<String, String>>,
  context: Context,
) {
  if (rows.isEmpty()) return
  val colors = SonanceStageTokens.colors
  Column(modifier = Modifier.fillMaxWidth()) {
    rows.forEachIndexed { index, (label, value) ->
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier =
          Modifier.fillMaxWidth()
            .clickable { copyValueToClipboard(context, label, value) }
            .padding(vertical = 13.dp),
      ) {
        Text(
          text = label,
          style = SonanceStageTokens.type.body,
          color = colors.inkSecondary,
          modifier = Modifier.weight(0.42f),
        )
        Text(
          text = value,
          style = SonanceStageTokens.type.labelStrong,
          fontWeight = FontWeight.SemiBold,
          color = colors.inkPrimary,
          textAlign = TextAlign.End,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(0.58f),
        )
      }
      if (index < rows.lastIndex) {
        HorizontalDivider(thickness = 0.6.dp, color = colors.border.copy(alpha = 0.55f))
      }
    }
  }
}

internal fun copyValueToClipboard(context: Context, label: String, value: String) {
  val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
  cm.setPrimaryClip(ClipData.newPlainText(label, value))
  Toast.makeText(context, "$label disalin", Toast.LENGTH_SHORT).show()
}

private fun formatSampleRateDisplay(sampleRateHz: Int): String {
  val khz = sampleRateHz / 1000.0
  return if (khz % 1.0 == 0.0) {
    "${khz.toInt()} kHz"
  } else {
    String.format(Locale.US, "%.1f kHz", khz)
  }
}
