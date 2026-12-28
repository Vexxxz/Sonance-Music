@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package vex.sonance.app.system

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.AudioQuality
import vex.sonance.app.constants.AudioQualityKey
import vex.sonance.app.constants.DownloadQuality
import vex.sonance.app.constants.DownloadQualityKey
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageFilterKeyChip
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.rememberEnumPreference

data class AudioDevice(
  val name: String,
  val type: AudioDeviceType,
  val isConnected: Boolean,
  val isActive: Boolean = false,
  val batteryLevel: Int? = null,
  val deviceId: Int? = null,
)

enum class AudioDeviceType {
  BLUETOOTH,
  WIRED_HEADPHONES,
  PHONE_SPEAKER,
  EXTERNAL_SPEAKER,
  USB_HEADSET,
  HDMI,
  CHROMECAST,
}

/**
 * Modal bottom sheet displaying active and available audio output routes, Cast/local volume
 * controls, and quick stream/download quality toggles.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AudioDeviceBottomSheet(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
  val context = LocalContext.current
  var audioDevices by remember { mutableStateOf<List<AudioDevice>>(emptyList()) }
  var isLoading by remember { mutableStateOf(true) }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  val bottomSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

  val service = LocalPlayerConnection.current?.service
  val castHandler = remember(service) { runCatching { service?.castConnectionHandler }.getOrNull() }
  val isCasting by castHandler?.isCasting?.collectAsState() ?: remember { mutableStateOf(false) }
  val castDeviceName by
    castHandler?.castDeviceName?.collectAsState() ?: remember { mutableStateOf(null) }
  val castVolume by
    castHandler?.castVolume?.collectAsState() ?: remember { mutableFloatStateOf(1f) }

  val effectiveMaxVolume =
    if (isCasting) 100 else audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
  var currentVolume by remember {
    mutableFloatStateOf(
      if (isCasting) castVolume * 100f
      else audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
    )
  }
  var isUserDragging by remember { mutableStateOf(false) }
  var maxVolume by remember { mutableStateOf(effectiveMaxVolume) }
  var lastCastVolumeSend by remember { mutableLongStateOf(0L) }
  var showDevicePopup by remember { mutableStateOf(false) }

  LaunchedEffect(isCasting) {
    maxVolume = effectiveMaxVolume
    if (!isUserDragging) {
      currentVolume =
        if (isCasting) castVolume * 100f
        else audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
    }
  }

  LaunchedEffect(castVolume, isCasting) {
    if (isCasting && !isUserDragging) {
      currentVolume = castVolume * 100f
    }
  }

  fun loadInitialDevices() {
    AudioDeviceDiscovery.loadDevices(
      context = context,
      preferredDeviceId = service?.preferredDeviceId,
      onSuccess = { devices ->
        audioDevices = devices
        isLoading = false
      },
      onError = { error ->
        errorMessage = error
        isLoading = false
      },
    )
  }

  fun refreshDevices() {
    AudioDeviceDiscovery.loadDevices(
      context = context,
      preferredDeviceId = service?.preferredDeviceId,
      onSuccess = { audioDevices = it },
      onError = {},
    )
  }

  val bluetoothLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
      if (isGranted) {
        loadInitialDevices()
      } else {
        errorMessage = context.getString(R.string.bluetooth_permission_required)
        isLoading = false
      }
    }

  val isCastingUpdated by rememberUpdatedState(isCasting)

  DisposableEffect(Unit) {
    val volumeChangeReceiver =
      object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
          if (intent.action != "android.media.VOLUME_CHANGED_ACTION") return
          val streamType = intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1)
          if (streamType == AudioManager.STREAM_MUSIC && !isUserDragging && !isCastingUpdated) {
            currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
          }
        }
      }

    val audioDeviceReceiver =
      object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
          refreshDevices()
        }
      }

    context.registerReceiver(
      volumeChangeReceiver,
      IntentFilter("android.media.VOLUME_CHANGED_ACTION"),
    )

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      context.registerReceiver(
        audioDeviceReceiver,
        IntentFilter().apply {
          addAction(AudioManager.ACTION_HEADSET_PLUG)
          addAction(AudioManager.ACTION_HDMI_AUDIO_PLUG)
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
          }
        },
      )
    }

    if (AudioDeviceDiscovery.checkBluetoothPermission(context)) {
      loadInitialDevices()
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      bluetoothLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
    }

    val handler = Handler(Looper.getMainLooper())
    val audioDeviceCallback =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        object : AudioDeviceCallback() {
          override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) =
            refreshDevices()

          override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) =
            refreshDevices()
        }
      } else {
        null
      }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && audioDeviceCallback != null) {
      audioManager.registerAudioDeviceCallback(audioDeviceCallback, handler)
    }

    val bluetoothReceiver =
      object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
          refreshDevices()
          handler.postDelayed({ refreshDevices() }, 1000)
          handler.postDelayed({ refreshDevices() }, 2500)
        }
      }

    context.registerReceiver(
      bluetoothReceiver,
      IntentFilter().apply {
        addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
        addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
      },
    )

    val batteryPollingRunnable =
      object : Runnable {
        override fun run() {
          refreshDevices()
          handler.postDelayed(this, 30000)
        }
      }
    handler.postDelayed(batteryPollingRunnable, 30000)

    onDispose {
      runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && audioDeviceCallback != null) {
          audioManager.unregisterAudioDeviceCallback(audioDeviceCallback)
        }
        context.unregisterReceiver(volumeChangeReceiver)
        context.unregisterReceiver(audioDeviceReceiver)
        context.unregisterReceiver(bluetoothReceiver)
        handler.removeCallbacksAndMessages(null)
      }
    }
  }

  val stage = SonanceStageTokens.colors
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = bottomSheetState,
    containerColor = stage.elevated,
    contentColor = stage.inkPrimary,
    scrimColor = stage.scrim,
    shape = SonanceStageTokens.shapes.sheet,
    dragHandle = {
      Box(
        modifier =
          Modifier.padding(top = 12.dp, bottom = 8.dp)
            .size(width = 36.dp, height = 4.dp)
            .background(stage.borderStrong, CircleShape)
      )
    },
    modifier = modifier,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 16.dp)
          .padding(bottom = 24.dp)
          .animateContentSize()
    ) {
      when {
        isLoading -> AudioDeviceLoadingState()
        errorMessage != null ->
          AudioDeviceErrorState(
            errorMessage = errorMessage!!,
            onRetry = {
              errorMessage = null
              isLoading = true
              refreshDevices()
            },
          )
        else -> {
          val effectiveDevices =
            if (isCasting) {
              val castDevice =
                AudioDevice(
                  name = castDeviceName ?: stringResource(R.string.volume),
                  type = AudioDeviceType.CHROMECAST,
                  isConnected = true,
                  isActive = true,
                )
              listOf(castDevice) + audioDevices.map { it.copy(isActive = false) }
            } else {
              audioDevices
            }
          val activeDevice = effectiveDevices.firstOrNull { it.isActive }
          val hasBluetooth = effectiveDevices.any { it.type == AudioDeviceType.BLUETOOTH }

          ActiveAudioDeviceSection(
            effectiveDevices = effectiveDevices,
            activeDevice = activeDevice,
            hasBluetooth = hasBluetooth,
            showDevicePopup = showDevicePopup,
            currentVolume = currentVolume,
            maxVolume = maxVolume,
            onTogglePopup = { showDevicePopup = !showDevicePopup },
            onSelectDevice = { dev ->
              if (dev.type != AudioDeviceType.CHROMECAST) {
                service?.setPreferredAudioDevice(dev.deviceId)
                refreshDevices()
              }
              showDevicePopup = false
            },
          )

          VolumeControlRow(
            label =
              if (isCasting) (castDeviceName ?: stringResource(R.string.volume))
              else stringResource(R.string.volume),
            icon = Icons.Filled.MusicNote,
            volume = currentVolume,
            maxVolume = maxVolume,
            onVolumeChange = { newVolume ->
              currentVolume = newVolume
              if (isCasting) {
                if (isUserDragging) {
                  val now = SystemClock.elapsedRealtime()
                  if (now - lastCastVolumeSend > 200L) {
                    castHandler?.setVolume(newVolume / 100f)
                    lastCastVolumeSend = now
                  }
                } else {
                  castHandler?.setVolume(newVolume / 100f)
                }
              } else {
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newVolume.toInt(), 0)
              }
            },
            onDragStart = { isUserDragging = true },
            onDragEnd = {
              isUserDragging = false
              if (isCasting) {
                castHandler?.setVolume(currentVolume / 100f)
                lastCastVolumeSend = SystemClock.elapsedRealtime()
              }
            },
          )

          Spacer(modifier = Modifier.height(24.dp))
          AudioQualitySelector(context)
          Spacer(modifier = Modifier.height(24.dp))
          DownloadQualitySelector()
          Spacer(modifier = Modifier.height(24.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            val btBattery =
              activeDevice?.takeIf { it.type == AudioDeviceType.BLUETOOTH }?.batteryLevel
            if (btBattery != null) {
              BluetoothBatteryIndicator(btBattery)
            } else {
              Spacer(modifier = Modifier.width(1.dp))
            }

            StageActionButton(
              label = stringResource(R.string.done),
              onClick = onDismiss,
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VolumeControlRow(
  label: String,
  icon: ImageVector,
  volume: Float,
  maxVolume: Int,
  onVolumeChange: (Float) -> Unit,
  onDragStart: () -> Unit = {},
  onDragEnd: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val stage = SonanceStageTokens.colors
  val coroutineScope = rememberCoroutineScope()
  val sliderState = rememberSliderState(valueRange = 0f..maxVolume.toFloat())
  val snapAnimationSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
  var currentValue by rememberSaveable { mutableFloatStateOf(volume) }
  var animateJob: Job? by remember { mutableStateOf(null) }

  LaunchedEffect(volume) {
    if (!sliderState.isDragging) {
      currentValue = volume
      sliderState.value = volume
    }
  }

  sliderState.onValueChange = { newValue ->
    currentValue = newValue
    if (sliderState.isDragging) {
      onDragStart()
      animateJob?.cancel()
      sliderState.value = newValue
      onVolumeChange(newValue)
    }
  }

  sliderState.onValueChangeFinished = {
    animateJob = coroutineScope.launch {
      animate(
        initialValue = sliderState.value,
        targetValue = currentValue,
        animationSpec = snapAnimationSpec,
      ) { value, _ ->
        sliderState.value = value
      }
    }
    onDragEnd()
  }

  Surface(
    modifier = modifier.fillMaxWidth().height(64.dp),
    shape = SonanceStageTokens.shapes.sleeve,
    color = stage.sleeve,
    border = BorderStroke(1.dp, stage.borderStrong),
    tonalElevation = 0.dp,
  ) {
    Box(contentAlignment = Alignment.CenterStart) {
      val safeFraction =
        if (maxVolume > 0) (currentValue / maxVolume.toFloat()).coerceIn(0f, 1f) else 0f
      val animatedVolumeFraction by
        animateFloatAsState(
          targetValue = safeFraction,
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioNoBouncy,
              stiffness = Spring.StiffnessMediumLow,
            ),
          label = "VolumeFillAnimation",
        )

      val widthState = remember { mutableFloatStateOf(0f) }
      Box(
        modifier =
          Modifier.fillMaxSize()
            .onSizeChanged { widthState.floatValue = it.width.toFloat() }
            .pointerInput(maxVolume) {
              detectTapGestures { offset ->
                if (widthState.floatValue <= 0f) return@detectTapGestures
                val percent = (offset.x / widthState.floatValue).coerceIn(0f, 1f)
                val newValue = percent * maxVolume
                currentValue = newValue
                onVolumeChange(newValue)
              }
            }
            .pointerInput(maxVolume) {
              detectDragGestures(
                onDragStart = { onDragStart() },
                onDragEnd = { onDragEnd() },
                onDragCancel = { onDragEnd() },
              ) { change, _ ->
                change.consume()
                if (widthState.floatValue <= 0f) return@detectDragGestures
                val percent = (change.position.x / widthState.floatValue).coerceIn(0f, 1f)
                val newValue = percent * maxVolume
                currentValue = newValue
                onVolumeChange(newValue)
              }
            }
      ) {
        Box(
          modifier =
            Modifier.fillMaxHeight()
              .fillMaxWidth(animatedVolumeFraction)
              .background(stage.accent)
        )
      }

      Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
          modifier = Modifier.padding(start = 20.dp),
        ) {
          Icon(
            imageVector = if (currentValue > 0) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
            contentDescription = null,
            tint = if (safeFraction > 0.18f) stage.onAccent else stage.inkPrimary,
            modifier = Modifier.size(22.dp),
          )
          Text(
            text = label,
            style = SonanceStageTokens.type.sectionTitle,
            color = if (safeFraction > 0.36f) stage.onAccent else stage.inkPrimary,
            fontWeight = FontWeight.SemiBold,
          )
        }

        val percentInt = (safeFraction * 100f).toInt()
        Text(
          text = "$percentInt%",
          style = SonanceStageTokens.type.microTag.copy(fontFeatureSettings = "tnum"),
          fontWeight = FontWeight.Bold,
          color = if (safeFraction > 0.88f) stage.onAccent else stage.inkSecondary,
          modifier = Modifier.padding(end = 18.dp),
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AudioQualitySelector(context: Context) {
  val (audioQuality, onAudioQualityChange) =
    rememberEnumPreference(key = AudioQualityKey, defaultValue = AudioQuality.OPUS)
  val selectedIndex = if (audioQuality == AudioQuality.OPUS) 0 else 0

  QualityOptionSelector(
    titleRes = R.string.audio_quality_title,
    options = listOf("Opus"),
    selectedIndex = selectedIndex,
    onSelectIndex = {
      onAudioQualityChange(AudioQuality.OPUS)
      applyAudioQuality(context, AudioQuality.OPUS)
    },
  )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DownloadQualitySelector() {
  val (downloadQuality, onDownloadQualityChange) =
    rememberEnumPreference(key = DownloadQualityKey, defaultValue = DownloadQuality.YOUTUBE)
  val selectedIndex = if (downloadQuality == DownloadQuality.YOUTUBE) 0 else 0

  QualityOptionSelector(
    titleRes = R.string.download_quality_title,
    options = listOf("Opus"),
    selectedIndex = selectedIndex,
    onSelectIndex = { onDownloadQualityChange(DownloadQuality.YOUTUBE) },
  )
}

fun applyAudioQuality(context: Context, quality: AudioQuality) {}

@Composable
fun DeviceSelector(
  devices: List<AudioDevice>,
  onDeviceSelect: (AudioDevice) -> Unit,
  modifier: Modifier = Modifier,
) {
  FlowRow(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    devices.forEach { device ->
      val isSelected = device.isActive
      val label =
        if (device.type == AudioDeviceType.PHONE_SPEAKER) stringResource(R.string.this_phone)
        else device.name
      StageFilterKeyChip(
        label = label,
        selected = isSelected,
        onClick = { if (!isSelected) onDeviceSelect(device) },
        leadingIcon = {
          Icon(
            imageVector = device.type.iconVector(),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
        },
        modifier = Modifier.semantics { role = Role.RadioButton },
      )
    }
  }
}
