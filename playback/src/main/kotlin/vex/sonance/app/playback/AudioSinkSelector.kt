package vex.sonance.app.playback

import androidx.media3.exoplayer.audio.AudioSink

/** Selects and wraps [AudioSink] instances for bit-perfect USB DAC vs default audio routing. */
object AudioSinkSelector {
  fun selectSink(
    isBitPerfectActive: Boolean,
    usbDacAudioSink: AudioSink?,
    defaultAudioSink: AudioSink,
  ): AudioSink =
    if (isBitPerfectActive && usbDacAudioSink != null) usbDacAudioSink else defaultAudioSink

  fun createRoutingSink(
    defaultAudioSink: AudioSink,
    usbDacAudioSink: AudioSink,
    isBitPerfectActive: () -> Boolean,
  ): AudioSink =
    RoutingAudioSink(
      defaultSink = defaultAudioSink,
      usbSink = usbDacAudioSink,
      isBitPerfectActive = isBitPerfectActive,
    )
}
