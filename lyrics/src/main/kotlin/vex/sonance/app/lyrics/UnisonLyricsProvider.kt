package vex.sonance.app.lyrics

import android.content.Context
import vex.sonance.app.betterlyrics.TTMLParser
import vex.sonance.app.constants.UnisonLyricsEnabledKey
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.get
import vex.sonance.unison.Unison

object UnisonLyricsProvider : LyricsProvider {
  override val name: String = "Unison"

  override fun isEnabled(context: Context): Boolean =
    context.dataStore[UnisonLyricsEnabledKey] ?: true

  override suspend fun getLyrics(
    id: String,
    title: String,
    artist: String,
    duration: Int,
    album: String?,
  ): Result<String> =
    Unison.getLyrics(
        videoId = id,
        title = title,
        artist = artist,
        album = album,
        durationSeconds = duration,
      )
      .map(::convertIfTtml)

  override suspend fun getAllLyrics(
    id: String,
    title: String,
    artist: String,
    duration: Int,
    album: String?,
    callback: (String) -> Unit,
  ) {
    Unison.getAllLyrics(
      videoId = id,
      title = title,
      artist = artist,
      album = album,
      durationSeconds = duration,
      callback = { callback(convertIfTtml(it)) },
    )
  }

  private fun convertIfTtml(content: String): String =
    if (content.trimStart().startsWith("<tt", ignoreCase = true)) {
      TTMLParser.toLRC(TTMLParser.parseTTML(content))
    } else {
      content
    }
}
