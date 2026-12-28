package vex.sonance.app.system

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Usb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import vex.sonance.app.R

internal fun AudioDeviceType.iconVector(): ImageVector =
  when (this) {
    AudioDeviceType.BLUETOOTH -> Icons.Filled.Bluetooth
    AudioDeviceType.WIRED_HEADPHONES -> Icons.Filled.Headphones
    AudioDeviceType.USB_HEADSET -> Icons.Filled.Usb
    AudioDeviceType.HDMI -> Icons.Filled.Tv
    AudioDeviceType.EXTERNAL_SPEAKER -> Icons.Filled.Speaker
    AudioDeviceType.PHONE_SPEAKER -> Icons.Filled.PhoneAndroid
    AudioDeviceType.CHROMECAST -> Icons.Filled.Cast
  }

/**
 * Queries system audio output endpoints and resolves active routing and Bluetooth battery telemetry
 * for [AudioDeviceBottomSheet].
 */
internal object AudioDeviceDiscovery {

  fun checkBluetoothPermission(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      true
    }

  fun loadDevices(
    context: Context,
    preferredDeviceId: Int?,
    onSuccess: (List<AudioDevice>) -> Unit,
    onError: (String) -> Unit,
  ) {
    try {
      val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
        loadDevicesLegacy(audioManager, onSuccess)
        return
      }

      val audioDevices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
      val mappedDevices = audioDevices.mapNotNull { mapAudioDevice(context, it) }
      val activeDevice = determineActiveDevice(audioDevices, preferredDeviceId)

      val sortedDevices =
        mappedDevices
          .map { it.copy(isActive = it.deviceId == activeDevice?.id) }
          .sortedWith(compareBy<AudioDevice> { deviceSortPriority(it.type) }.thenBy { it.name })
          .distinctBy { it.name }

      onSuccess(sortedDevices)
    } catch (e: Exception) {
      onError("Failed to load devices: ${e.message}")
    }
  }

  private fun mapAudioDevice(context: Context, deviceInfo: AudioDeviceInfo): AudioDevice? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return null
    return when (deviceInfo.type) {
      AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ->
        AudioDevice(
          name = deviceInfo.productName?.toString() ?: "Bluetooth Device",
          type = AudioDeviceType.BLUETOOTH,
          isConnected = true,
          isActive = false,
          batteryLevel = readBluetoothBatteryLevel(context, deviceInfo.productName?.toString()),
          deviceId = deviceInfo.id,
        )
      AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
      AudioDeviceInfo.TYPE_WIRED_HEADSET ->
        AudioDevice(
          name = context.getString(R.string.wired_headphones),
          type = AudioDeviceType.WIRED_HEADPHONES,
          isConnected = true,
          isActive = false,
          deviceId = deviceInfo.id,
        )
      AudioDeviceInfo.TYPE_USB_HEADSET,
      AudioDeviceInfo.TYPE_USB_DEVICE ->
        AudioDevice(
          name = deviceInfo.productName?.toString() ?: "USB Audio",
          type = AudioDeviceType.USB_HEADSET,
          isConnected = true,
          isActive = false,
          deviceId = deviceInfo.id,
        )
      AudioDeviceInfo.TYPE_HDMI ->
        AudioDevice(
          name = context.getString(R.string.hdmi),
          type = AudioDeviceType.HDMI,
          isConnected = true,
          isActive = false,
          deviceId = deviceInfo.id,
        )
      AudioDeviceInfo.TYPE_BUILTIN_SPEAKER ->
        AudioDevice(
          name = context.getString(R.string.phone_speaker),
          type = AudioDeviceType.PHONE_SPEAKER,
          isConnected = true,
          isActive = false,
          deviceId = deviceInfo.id,
        )
      else -> null
    }
  }

  private fun readBluetoothBatteryLevel(context: Context, productName: String?): Int? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || productName == null) return null
    if (
      ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) !=
        PackageManager.PERMISSION_GRANTED
    ) {
      return null
    }
    return runCatching {
      val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
      val btDevice =
        bluetoothManager.adapter?.bondedDevices?.find { it.name == productName } ?: return null
      @SuppressLint("MissingPermission")
      val level = BluetoothDevice::class.java.getMethod("getBatteryLevel").invoke(btDevice) as? Int
      level?.takeIf { it in 0..100 }
    }
      .getOrNull()
  }

  private fun determineActiveDevice(
    audioDevices: Array<AudioDeviceInfo>,
    preferredDeviceId: Int?,
  ): AudioDeviceInfo? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return null
    if (preferredDeviceId != null) {
      audioDevices
        .find { it.id == preferredDeviceId }
        ?.let {
          return it
        }
    }
    return audioDevices.find { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP }
      ?: audioDevices.find {
        it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
          it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET
      }
      ?: audioDevices.find { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
  }

  private fun deviceSortPriority(type: AudioDeviceType): Int =
    when (type) {
      AudioDeviceType.PHONE_SPEAKER -> 0
      AudioDeviceType.WIRED_HEADPHONES -> 1
      AudioDeviceType.USB_HEADSET -> 2
      AudioDeviceType.BLUETOOTH -> 3
      else -> 4
    }

  @Suppress("DEPRECATION")
  private fun loadDevicesLegacy(
    audioManager: AudioManager,
    onSuccess: (List<AudioDevice>) -> Unit,
  ) {
    val devices = buildList {
      if (audioManager.isBluetoothA2dpOn) {
        add(
          AudioDevice(
            "Bluetooth Device",
            AudioDeviceType.BLUETOOTH,
            isConnected = true,
            isActive = true,
          )
        )
      }
      if (audioManager.isWiredHeadsetOn) {
        add(
          AudioDevice(
            "Wired Headphones",
            AudioDeviceType.WIRED_HEADPHONES,
            isConnected = true,
            isActive = true,
          )
        )
      }
      if (audioManager.isSpeakerphoneOn) {
        add(
          AudioDevice(
            "External Speaker",
            AudioDeviceType.EXTERNAL_SPEAKER,
            isConnected = true,
            isActive = true,
          )
        )
      }
      if (isEmpty()) {
        add(
          AudioDevice(
            "Phone Speaker",
            AudioDeviceType.PHONE_SPEAKER,
            isConnected = true,
            isActive = true,
          )
        )
      }
    }
    onSuccess(devices.filter { it.isActive }.take(1))
  }
}
