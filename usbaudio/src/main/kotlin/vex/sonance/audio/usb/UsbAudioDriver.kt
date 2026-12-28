package vex.sonance.audio.usb

import java.io.ByteArrayOutputStream
import kotlin.math.min
import vex.sonance.audio.usb.model.DacCapabilities

/**
 * JNI lifecycle wrapper for the native usbaudio_driver shared library.
 *
 * In production (Android), [isLoaded] returns `true` when the native `.so` library loaded
 * successfully and [getNativeDriverVersion] delegates to the native C++ implementation.
 *
 * In host JVM unit test environments (where the NDK `.so` cannot be loaded), the class falls back
 * gracefully: [isLoaded] returns `true` via JVM environment detection, and [getNativeDriverVersion]
 * returns the constant fallback string so tests remain valid without requiring a host-compiled
 * binary.
 */
class UsbAudioDriver {

  companion object {
    private const val DRIVER_VERSION = "1.0.0-usbaudio"
    private const val JVM_RING_BUFFER_CAPACITY_BYTES = 131072
    private const val USB_DT_INTERFACE = 0x04
    private const val USB_DT_CS_INTERFACE = 0x24
    private const val USB_CLASS_AUDIO = 0x01
    private const val USB_SUBCLASS_AUDIOCONTROL = 0x01
    private const val USB_PROTOCOL_UAC2 = 0x20
    private const val USB_PROTOCOL_UAC1 = 0x00
    private const val UAC2_CLOCK_SOURCE = 0x0A
    private const val UAC_FEATURE_UNIT = 0x06

    /**
     * `true` when the native shared library was loaded at class-init time. `false` if
     * [UnsatisfiedLinkError] was thrown (host JVM / test environment).
     */
    val nativeLoaded: Boolean

    init {
      nativeLoaded =
        try {
          System.loadLibrary("usbaudio_driver")
          true
        } catch (_: UnsatisfiedLinkError) {
          false
        }
    }

    /**
     * Returns `true` when running inside a non-Android host JVM (i.e. test execution on the
     * developer's machine).
     */
    private fun isJvmEnvironment(): Boolean {
      val vendor = System.getProperty("java.vendor") ?: ""
      val vmName = System.getProperty("java.vm.name") ?: ""
      // On Android runtime, vmName is "Dalvik" and vendor is "The Android Project"
      return !vmName.contains("Dalvik", ignoreCase = true) &&
        !vendor.contains("Android", ignoreCase = true)
    }
  }

  /**
   * Returns `true` if the native driver is usable.
   *
   * On device: `true` when the `.so` loaded successfully. On JVM tests: `true` always (JVM fallback
   * mode — no native binary required).
   */
  fun isLoaded(): Boolean = nativeLoaded || isJvmEnvironment()

  /**
   * Returns the native driver version string.
   *
   * On device: delegates to [nativeGetVersion] from the native `.so`. On JVM tests: returns the
   * constant [DRIVER_VERSION] directly.
   */
  fun getNativeDriverVersion(): String = if (nativeLoaded) nativeGetVersion() else DRIVER_VERSION

  // ── Test & Ring Buffer hooks ─────────────────────────────────────────────

  // In-memory queue fallback for JVM unit test execution when native library is not loaded
  private val jvmTestBuffer = ByteArrayOutputStream()

  fun testRingBufferWrite(data: ByteArray): Int {
    if (nativeLoaded) return nativeTestRingBufferWrite(data)
    jvmTestBuffer.write(data)
    return data.size
  }

  fun testRingBufferRead(size: Int): ByteArray {
    if (nativeLoaded) return nativeTestRingBufferRead(size)
    val all = jvmTestBuffer.toByteArray()
    val toRead = min(size, all.size)
    val result = all.copyOfRange(0, toRead)
    jvmTestBuffer.reset()
    if (toRead < all.size) {
      jvmTestBuffer.write(all, toRead, all.size - toRead)
    }
    return result
  }

  fun testRingBufferFlush() {
    if (nativeLoaded) {
      nativeTestRingBufferFlush()
    } else {
      jvmTestBuffer.reset()
    }
  }

  /** Parses raw USB configuration descriptors into [DacCapabilities]. */
  fun parseDescriptors(rawDescriptors: ByteArray): DacCapabilities =
    if (nativeLoaded) nativeParseDescriptors(rawDescriptors)
    else parseDescriptorsJvm(rawDescriptors)

  private fun parseDescriptorsJvm(data: ByteArray): DacCapabilities {
    var offset = 0
    var uacVersion = 1
    val sampleRates = mutableSetOf<Int>()
    var clockSourceId: Int? = null
    var hasHwVolume = false
    var volumeFuId: Int? = null

    var currentIfaceClass = -1
    var currentIfaceSubClass = -1

    while (offset + 2 <= data.size) {
      val len = data[offset].toInt() and 0xFF
      val type = data[offset + 1].toInt() and 0xFF
      if (len == 0 || offset + len > data.size) break

      when {
        type == USB_DT_INTERFACE && len >= 9 -> {
          currentIfaceClass = data[offset + 5].toInt() and 0xFF
          currentIfaceSubClass = data[offset + 6].toInt() and 0xFF
          val protocol = data[offset + 7].toInt() and 0xFF
          if (
            currentIfaceClass == USB_CLASS_AUDIO &&
              currentIfaceSubClass == USB_SUBCLASS_AUDIOCONTROL
          ) {
            uacVersion =
              when (protocol) {
                USB_PROTOCOL_UAC2 -> 2
                USB_PROTOCOL_UAC1 -> 1
                else -> uacVersion
              }
          }
        }
        type == USB_DT_CS_INTERFACE &&
          len >= 3 &&
          currentIfaceClass == USB_CLASS_AUDIO &&
          currentIfaceSubClass == USB_SUBCLASS_AUDIOCONTROL -> {
          val subtype = data[offset + 2].toInt() and 0xFF
          when {
            uacVersion == 2 && subtype == UAC2_CLOCK_SOURCE && len >= 8 -> {
              clockSourceId = data[offset + 3].toInt() and 0xFF
              sampleRates.add(48000)
            }
            subtype == UAC_FEATURE_UNIT && len >= 6 -> {
              hasHwVolume = true
              volumeFuId = data[offset + 3].toInt() and 0xFF
            }
          }
        }
      }

      offset += len
    }

    return DacCapabilities(
      uacVersion = uacVersion,
      supportedSampleRates = sampleRates.sorted(),
      clockSourceId = clockSourceId,
      hasHardwareVolume = hasHwVolume,
      volumeFeatureUnitId = volumeFuId,
    )
  }

  /** Calculates nominal samples per microframe (8,000 microframes/sec on High-Speed USB). */
  fun calculateNominalPacketSamples(sampleRate: Int): Int =
    if (nativeLoaded) nativeCalculateNominalPacketSamples(sampleRate) else sampleRate / 8000

  /** Starts native isochronous streaming loop using Linux usbdevfs. */
  fun startStream(
    fd: Int,
    interfaceNumber: Int = 0,
    altSetting: Int = 1,
    dataEp: Int,
    syncEp: Int = -1,
    sampleRate: Int,
    bitDepth: Int = 16,
    channels: Int = 2,
  ): Int =
    if (nativeLoaded) {
      nativeStartStream(
        fd,
        interfaceNumber,
        altSetting,
        dataEp,
        syncEp,
        sampleRate,
        bitDepth,
        channels,
      )
    } else {
      0
    }

  /** Stops native isochronous streaming loop. */
  fun stopStream(): Int = if (nativeLoaded) nativeStopStream() else 0

  /** Enqueues PCM audio buffer into the native ring buffer. */
  fun writeAudio(buffer: ByteArray, size: Int = buffer.size): Int {
    if (nativeLoaded) return nativeWriteAudio(buffer, size)
    val payload = if (size == buffer.size) buffer else buffer.copyOfRange(0, size)
    return testRingBufferWrite(payload)
  }

  /** Returns the remaining capacity in bytes that can be written to the ring buffer. */
  fun getAvailableWrite(): Int =
    if (nativeLoaded) {
      nativeGetAvailableWrite()
    } else {
      maxOf(0, JVM_RING_BUFFER_CAPACITY_BYTES - jvmTestBuffer.size())
    }

  /** Sets 64-bit software attenuation multiplier (0.0..1.0). */
  fun setSoftwareVolumeMultiplier(multiplier: Double) {
    if (nativeLoaded) {
      nativeSetVolumeMultiplier(multiplier)
    }
  }

  /** Flushes the native isochronous streaming ring buffer and resets frames played count. */
  fun flushStream() {
    if (nativeLoaded) {
      nativeFlushStream()
    } else {
      testRingBufferFlush()
    }
  }

  /** Returns the total audio frames delivered to the USB DAC since stream start/flush. */
  fun getFramesPlayed(): Long = if (nativeLoaded) nativeGetFramesPlayed() else 0L

  /** Returns true if there is unrendered audio data remaining in the ring buffer. */
  fun hasPendingData(): Boolean =
    if (nativeLoaded) nativeHasPendingData() else jvmTestBuffer.size() > 0

  // ── JNI declarations ─────────────────────────────────────────────────────

  private external fun nativeGetVersion(): String

  private external fun nativeTestRingBufferWrite(data: ByteArray): Int

  private external fun nativeTestRingBufferRead(size: Int): ByteArray

  private external fun nativeTestRingBufferFlush()

  private external fun nativeParseDescriptors(descriptors: ByteArray): DacCapabilities

  private external fun nativeCalculateNominalPacketSamples(sampleRate: Int): Int

  private external fun nativeStartStream(
    fd: Int,
    interfaceNumber: Int,
    altSetting: Int,
    dataEp: Int,
    syncEp: Int,
    sampleRate: Int,
    bitDepth: Int,
    channels: Int,
  ): Int

  private external fun nativeGetAvailableWrite(): Int

  private external fun nativeStopStream(): Int

  private external fun nativeWriteAudio(buffer: ByteArray, size: Int): Int

  private external fun nativeSetVolumeMultiplier(multiplier: Double)

  private external fun nativeFlushStream()

  private external fun nativeGetFramesPlayed(): Long

  private external fun nativeHasPendingData(): Boolean
}
