/*
 * Sonance (2026)
 * Built with pride by Vexxxz
 */

package com.music.echo.spotify

import echo.music.iad1tya.spotify.models.SpotifyPlaylist
import echo.music.iad1tya.spotify.models.SpotifyTrack
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Thread-safe in-memory cache and repository for live Spotify streaming data.
 * Keeps tracks and playlists preloaded so UI screens open instantly without
 * repeated network calls, while background auto-fetchers populate full collections.
 */
@Singleton
class SpotifyLiveStore @Inject constructor() {
  private val tracksCache = ConcurrentHashMap<String, List<SpotifyTrack>>()
  private val totalCountCache = ConcurrentHashMap<String, Int>()

  @Volatile var cachedPlaylists: List<SpotifyPlaylist>? = null

  fun getTracks(playlistId: String): List<SpotifyTrack>? = tracksCache[playlistId]

  fun putTracks(playlistId: String, tracks: List<SpotifyTrack>) {
    tracksCache[playlistId] = tracks
  }

  fun getTotalCount(playlistId: String): Int? = totalCountCache[playlistId]

  fun putTotalCount(playlistId: String, total: Int) {
    totalCountCache[playlistId] = total
  }

  fun clear() {
    tracksCache.clear()
    totalCountCache.clear()
    cachedPlaylists = null
  }
}
