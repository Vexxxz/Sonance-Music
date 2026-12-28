package vex.sonance.app.playback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.wifi.WifiManager
import androidx.media3.common.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import timber.log.Timber

/** Coordinates Android audio focus transitions and high-performance Wi-Fi locking for playback. */
internal class PlaybackAudioFocusCoordinator(
  private val context: Context,
  private val scope: CoroutineScope,
  private val playerProvider: () -> Player,
  private val targetVolumeProvider: () -> Float,
  private val isCastingProvider: () -> Boolean,
) {
  companion object {
    private const val TAG = "SonanceAudioFocus"
    private const val WIFI_LOCK_TAG = "sonance:wifi_lock"
  }

  private val audioManager: AudioManager by lazy {
    context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
  }

  private var wifiLock: WifiManager.WifiLock? = null
  private var audioFocusRequest: AudioFocusRequest? = null
  private var wasPlayingBeforeLoss = false
  private var reentrantFocusGain = false

  @Volatile
  var hasAudioFocus: Boolean = false
    private set

  fun initialize() {
    abandonAudioFocus()
    audioFocusRequest =
      AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        )
        .setOnAudioFocusChangeListener(::handleFocusChange)
        .setAcceptsDelayedFocusGain(true)
        .build()
  }

  fun requestAudioFocus(): Boolean {
    if (hasAudioFocus) return true
    val request = audioFocusRequest ?: return false
    val result = audioManager.requestAudioFocus(request)
    hasAudioFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    return hasAudioFocus
  }

  fun abandonAudioFocus() {
    if (!hasAudioFocus) return
    audioFocusRequest?.let { request ->
      audioManager.abandonAudioFocusRequest(request)
      hasAudioFocus = false
    }
  }

  fun acquireWifiLock() {
    if (wifiLock == null) {
      val wifiManager = context.applicationContext.getSystemService(WifiManager::class.java)
      wifiLock = wifiManager?.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, WIFI_LOCK_TAG)
    }
    if (wifiLock?.isHeld == false) {
      wifiLock?.acquire()
      Timber.tag(TAG).d("Wi-Fi lock acquired")
    }
  }

  fun releaseWifiLock() {
    if (wifiLock?.isHeld == true) {
      wifiLock?.release()
      Timber.tag(TAG).d("Wi-Fi lock released")
    }
  }

  private fun handleFocusChange(focusChange: Int) {
    val player = playerProvider()
    when (focusChange) {
      AudioManager.AUDIOFOCUS_GAIN,
      AudioManager.AUDIOFOCUS_GAIN_TRANSIENT -> {
        hasAudioFocus = true
        if (wasPlayingBeforeLoss && !player.isPlaying && !reentrantFocusGain) {
          reentrantFocusGain = true
          scope.launch {
            delay(300)
            if (hasAudioFocus && wasPlayingBeforeLoss && !player.isPlaying) {
              if (!isCastingProvider()) {
                player.play()
              }
              wasPlayingBeforeLoss = false
            }
            reentrantFocusGain = false
          }
        }
        player.volume = targetVolumeProvider()
      }

      AudioManager.AUDIOFOCUS_LOSS -> {
        hasAudioFocus = false
        wasPlayingBeforeLoss = player.isPlaying
        if (player.isPlaying) player.pause()
        abandonAudioFocus()
      }

      AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
        hasAudioFocus = false
        wasPlayingBeforeLoss = player.isPlaying
        if (player.isPlaying) player.pause()
      }

      AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
        hasAudioFocus = false
        wasPlayingBeforeLoss = player.isPlaying
        if (player.isPlaying) {
          player.volume = targetVolumeProvider() * 0.2f
        }
      }

      AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK -> {
        hasAudioFocus = true
        player.volume = targetVolumeProvider()
      }
    }
  }
}
