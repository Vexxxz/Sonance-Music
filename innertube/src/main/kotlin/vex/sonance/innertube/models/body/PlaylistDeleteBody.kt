package vex.sonance.innertube.models.body

import kotlinx.serialization.Serializable
import vex.sonance.innertube.models.Context

@Serializable data class PlaylistDeleteBody(val context: Context, val playlistId: String)
