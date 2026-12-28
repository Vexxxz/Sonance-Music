/*
 * Sonance (2026)
 * Built with pride by Vexxxz
 */

package vex.sonance.app.spotify

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import vex.sonance.app.spotify.models.SpotifyPlaylist
import vex.sonance.app.spotify.models.SpotifyPlaylistTracksRef
import vex.sonance.app.spotify.models.SpotifyTrack

/**
 * Thread-safe in-memory and disk-backed cache for live Spotify streaming data. Keeps tracks and
 * playlists preloaded so UI screens open instantly without repeated network calls, while background
 * auto-fetchers populate full collections.
 */
@Singleton
class SpotifyLiveStore @Inject constructor(@ApplicationContext private val context: Context) {
  private val tracksCache = ConcurrentHashMap<String, List<SpotifyTrack>>()
  private val totalCountCache = ConcurrentHashMap<String, Int>()
  private val cacheFile by lazy { File(context.filesDir, LIBRARY_CACHE_FILE_NAME) }
  private val diskJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = false
  }

  @Volatile var cachedPlaylists: List<SpotifyPlaylist>? = null
  @Volatile var cachedLikedSongsCount: Int? = null
  @Volatile var cachedAccountName: String? = null
  @Volatile var cachedAvatarUrl: String? = null
  @Volatile private var diskLoaded = false

  @Serializable
  data class DiskLibrarySnapshot(
    val accountName: String? = null,
    val avatarUrl: String? = null,
    val likedSongsCount: Int? = null,
    val playlists: List<SpotifyPlaylist> = emptyList(),
  )

  fun ensureDiskCacheLoaded(): DiskLibrarySnapshot? {
    if (diskLoaded) {
      val existing = cachedPlaylists ?: return null
      return DiskLibrarySnapshot(
        accountName = cachedAccountName,
        avatarUrl = cachedAvatarUrl,
        likedSongsCount = cachedLikedSongsCount,
        playlists = existing,
      )
    }
    diskLoaded = true
    val snapshot =
      runCatching {
          if (!cacheFile.exists()) return@runCatching null
          diskJson.decodeFromString<DiskLibrarySnapshot>(cacheFile.readText())
        }
        .getOrNull() ?: return null

    if (cachedPlaylists == null && snapshot.playlists.isNotEmpty()) {
      cachedPlaylists = applyCachedCounts(snapshot.playlists)
    }
    if (cachedLikedSongsCount == null) cachedLikedSongsCount = snapshot.likedSongsCount
    if (cachedAccountName == null) cachedAccountName = snapshot.accountName
    if (cachedAvatarUrl == null) cachedAvatarUrl = snapshot.avatarUrl
    return snapshot
  }

  fun saveLibrarySnapshot(
    playlists: List<SpotifyPlaylist>,
    likedSongsCount: Int?,
    accountName: String?,
    avatarUrl: String?,
  ) {
    val enriched = applyCachedCounts(playlists)
    cachedPlaylists = enriched
    if (likedSongsCount != null) cachedLikedSongsCount = likedSongsCount
    if (!accountName.isNullOrBlank()) cachedAccountName = accountName
    if (!avatarUrl.isNullOrBlank()) cachedAvatarUrl = avatarUrl

    val snapshot =
      DiskLibrarySnapshot(
        accountName = cachedAccountName,
        avatarUrl = cachedAvatarUrl,
        likedSongsCount = cachedLikedSongsCount,
        playlists = enriched,
      )
    runCatching {
      val tmp = File(context.filesDir, "$LIBRARY_CACHE_FILE_NAME.tmp")
      tmp.writeText(diskJson.encodeToString(snapshot))
      if (!tmp.renameTo(cacheFile)) {
        cacheFile.writeText(diskJson.encodeToString(snapshot))
        tmp.delete()
      }
    }
  }

  fun getTracks(playlistId: String): List<SpotifyTrack>? = tracksCache[playlistId]

  fun putTracks(playlistId: String, tracks: List<SpotifyTrack>) {
    tracksCache[playlistId] = tracks
  }

  fun getTotalCount(playlistId: String): Int? = totalCountCache[playlistId]

  fun putTotalCount(playlistId: String, total: Int) {
    totalCountCache[playlistId] = total
  }

  fun applyCachedCounts(list: List<SpotifyPlaylist>): List<SpotifyPlaylist> = list.map { pl ->
    val cachedTotal = totalCountCache[pl.id]
    val currentTotal = pl.tracks?.total
    if ((currentTotal == null || currentTotal <= 0) && cachedTotal != null && cachedTotal > 0) {
      pl.copy(tracks = SpotifyPlaylistTracksRef(total = cachedTotal, href = pl.tracks?.href))
    } else {
      if (currentTotal != null && currentTotal > 0) totalCountCache[pl.id] = currentTotal
      pl
    }
  }

  fun updateCachedPlaylistCount(playlistId: String, total: Int) {
    if (total <= 0) return
    totalCountCache[playlistId] = total
    cachedPlaylists = cachedPlaylists?.map { pl ->
      if (pl.id == playlistId) {
        pl.copy(tracks = SpotifyPlaylistTracksRef(total = total, href = pl.tracks?.href))
      } else {
        pl
      }
    }
  }

  fun persistSnapshotNow() {
    val playlists = cachedPlaylists ?: return
    val snapshot =
      DiskLibrarySnapshot(
        accountName = cachedAccountName,
        avatarUrl = cachedAvatarUrl,
        likedSongsCount = cachedLikedSongsCount,
        playlists = applyCachedCounts(playlists),
      )
    runCatching {
      val tmp = File(context.filesDir, "$LIBRARY_CACHE_FILE_NAME.tmp")
      tmp.writeText(diskJson.encodeToString(snapshot))
      if (!tmp.renameTo(cacheFile)) {
        cacheFile.writeText(diskJson.encodeToString(snapshot))
        tmp.delete()
      }
    }
  }

  fun invalidatePlaylist(playlistId: String) {
    tracksCache.remove(playlistId)
    totalCountCache.remove(playlistId)
  }

  fun appendTrack(playlistId: String, track: SpotifyTrack) {
    tracksCache.compute(playlistId) { _, existing ->
      if (existing != null) existing + track else null
    }
    totalCountCache.compute(playlistId) { _, count ->
      if (count != null) count + 1 else null
    }
  }

  fun clear() {
    tracksCache.clear()
    totalCountCache.clear()
    cachedPlaylists = null
    cachedLikedSongsCount = null
    cachedAccountName = null
    cachedAvatarUrl = null
    diskLoaded = true
    runCatching { cacheFile.delete() }
  }

  private companion object {
    const val LIBRARY_CACHE_FILE_NAME = "spotify_library_cache.json"
  }
}
