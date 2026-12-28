package vex.sonance.audio.usb

import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice

/** Identifies USB audio devices, checks interfaces, and filters out non-audio peripherals. */
class UsbDeviceDetector {

  /** Checks if a device has an audio interface (`USB_CLASS_AUDIO` = 1). */
  fun isAudioClassDevice(hasAudioInterface: Boolean): Boolean = hasAudioInterface

  /** Inspects a connected [UsbDevice] to determine if it exposes an Audio Class interface. */
  fun isUsbAudioDevice(device: UsbDevice): Boolean =
    // Require USB_CLASS_AUDIO, AudioStreaming subclass (2), and at least one OUT endpoint
    (0 until device.interfaceCount).any { index ->
      val iface = device.getInterface(index)
      iface.interfaceClass == UsbConstants.USB_CLASS_AUDIO &&
        iface.interfaceSubclass == AUDIO_STREAMING_SUBCLASS &&
        (0 until iface.endpointCount).any { epIndex ->
          iface.getEndpoint(epIndex).direction == UsbConstants.USB_DIR_OUT
        }
    }

  private companion object {
    const val AUDIO_STREAMING_SUBCLASS = 2
  }
}
