package vex.sonance.app.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import vex.sonance.app.MainActivity

/** Builds immutable [PendingIntent]s for widget playback controls and activity navigation. */
internal class WidgetIntentFactory(private val context: Context) {

  private val immutableFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

  fun playPause(): PendingIntent =
    musicBroadcast(MusicWidgetReceiver.ACTION_PLAY_PAUSE, requestCode = 1)

  fun like(): PendingIntent = musicBroadcast(MusicWidgetReceiver.ACTION_LIKE, requestCode = 2)

  fun turntablePlayPause(): PendingIntent =
    turntableBroadcast(TurntableWidgetReceiver.ACTION_TURNTABLE_PLAY_PAUSE, requestCode = 3)

  fun turntableNext(): PendingIntent =
    turntableBroadcast(TurntableWidgetReceiver.ACTION_TURNTABLE_NEXT, requestCode = 4)

  fun turntablePrevious(): PendingIntent =
    turntableBroadcast(TurntableWidgetReceiver.ACTION_TURNTABLE_PREVIOUS, requestCode = 5)

  fun previous(): PendingIntent =
    musicBroadcast(MusicWidgetReceiver.ACTION_PREVIOUS, requestCode = 10)

  fun next(): PendingIntent = musicBroadcast(MusicWidgetReceiver.ACTION_NEXT, requestCode = 11)

  fun shuffle(): PendingIntent =
    musicBroadcast(MusicWidgetReceiver.ACTION_SHUFFLE, requestCode = 901)

  fun repeat(): PendingIntent = musicBroadcast(MusicWidgetReceiver.ACTION_REPEAT, requestCode = 905)

  fun nowPlaying(): PendingIntent =
    mainActivityIntent(action = MainActivity.ACTION_NOW_PLAYING, requestCode = 14)

  fun queue(): PendingIntent =
    mainActivityIntent(action = MainActivity.ACTION_QUEUE, requestCode = 15)

  fun songOptions(): PendingIntent =
    mainActivityIntent(action = MainActivity.ACTION_SONG_OPTIONS, requestCode = 16)

  fun outputSwitcher(): PendingIntent {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      runCatching {
        val panelIntent =
          Intent(MainActivity.ACTION_MEDIA_OUTPUT).apply {
            putExtra(MainActivity.EXTRA_MEDIA_OUTPUT_PACKAGE_NAME, context.packageName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
          }
        if (context.packageManager.resolveActivity(panelIntent, 0) != null) {
          return PendingIntent.getActivity(context, 13, panelIntent, immutableFlags)
        }
      }
    }
    return mainActivityIntent(action = MainActivity.ACTION_OUTPUT_SWITCHER, requestCode = 13)
  }

  private fun musicBroadcast(action: String, requestCode: Int): PendingIntent =
    PendingIntent.getBroadcast(
      context,
      requestCode,
      Intent(context, MusicWidgetReceiver::class.java).apply { this.action = action },
      immutableFlags,
    )

  private fun turntableBroadcast(action: String, requestCode: Int): PendingIntent =
    PendingIntent.getBroadcast(
      context,
      requestCode,
      Intent(context, TurntableWidgetReceiver::class.java).apply { this.action = action },
      immutableFlags,
    )

  private fun mainActivityIntent(action: String, requestCode: Int): PendingIntent {
    val intent =
      Intent(context, MainActivity::class.java).apply {
        this.action = action
        flags =
          Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
            Intent.FLAG_ACTIVITY_SINGLE_TOP
      }
    return PendingIntent.getActivity(context, requestCode, intent, immutableFlags)
  }
}
