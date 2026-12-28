package vex.sonance.app.lyrics

import android.content.Context
import vex.sonance.app.constants.EnableLrcLibKey
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get
import vex.sonance.lrclib.LrcLib

object LrcLibLyricsProvider : LyricsProvider {
  override val name = "LrcLib"

  override fun isEnabled(context: Context): Boolean = context.dataStore[EnableLrcLibKey] ?: true

  override suspend fun getLyrics(
    id: String,
    title: String,
    artist: String,
    duration: Int,
    album: String?,
  ): Result<String> = LrcLib.getLyrics(title, artist, duration, album)

  override suspend fun getAllLyrics(
    id: String,
    title: String,
    artist: String,
    duration: Int,
    album: String?,
    callback: (String) -> Unit,
  ) {
    LrcLib.getAllLyrics(title, artist, duration, album, callback)
  }
}
