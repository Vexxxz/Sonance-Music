package vex.sonance.app.playback

import vex.sonance.app.db.entities.SongEntity

interface ISyncUtils {
  fun likeSong(song: SongEntity)
}
