package vex.sonance.app.playback

import androidx.media3.common.Player

/** Determines whether playback service should stop when the user clears the app from recents. */
fun shouldStopPlaybackOnTaskRemoval(
  stopOnTaskClear: Boolean,
  playWhenReady: Boolean,
  playbackState: Int,
): Boolean =
  stopOnTaskClear ||
    !playWhenReady ||
    playbackState == Player.STATE_IDLE ||
    playbackState == Player.STATE_ENDED
