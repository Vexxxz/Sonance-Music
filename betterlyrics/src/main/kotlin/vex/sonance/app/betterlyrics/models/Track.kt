package vex.sonance.app.betterlyrics.models

import kotlinx.serialization.Serializable

@Serializable data class TTMLResponse(val ttml: String)

@Serializable data class SearchResponse(val results: List<Track>)

@Serializable
data class Track(
  val title: String,
  val artist: String,
  val album: String? = null,
  val duration: Double,
  val lyrics: Lyrics? = null,
)

@Serializable data class Lyrics(val lines: List<Line>)

@Serializable
data class Line(val text: String, val startTime: Double, val words: List<Word>? = null)

@Serializable data class Word(val text: String, val startTime: Double, val endTime: Double)

@Serializable
data class BinimumSearchResponse(
  val results: List<BinimumTrack> = emptyList(),
)

@Serializable
data class BinimumTrack(
  val id: String? = null,
  val track_name: String? = null,
  val artist_name: String? = null,
  val album_name: String? = null,
  val duration: Int? = null,
  val timing_type: String? = null,
  val lyricsUrl: String? = null,
)
