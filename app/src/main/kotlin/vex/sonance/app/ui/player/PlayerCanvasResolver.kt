package vex.sonance.app.ui.player

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.io.File
import java.util.Locale
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import vex.sonance.app.applecanvas.AppleMusicCanvasProvider
import vex.sonance.app.canvas.CanvasArtwork
import vex.sonance.app.canvas.TidalCanvasProvider
import vex.sonance.app.canvas.YouTubeVideoCanvasProvider
import vex.sonance.app.constants.CanvasSourcePriority
import vex.sonance.app.constants.CanvasSourcePriorityKey
import vex.sonance.app.constants.SpotifyAccessTokenExpiresAtKey
import vex.sonance.app.constants.SpotifyAccessTokenKey
import vex.sonance.app.constants.SpotifySpDcKey
import vex.sonance.app.constants.SpotifySpKeyKey
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.spotify.Spotify
import vex.sonance.app.spotify.SpotifyAuth
import vex.sonance.app.spotify.SpotifyMapper
import vex.sonance.app.utils.dataStore
import vex.sonance.app.utils.rememberEnumPreference

@Composable
internal fun rememberResolvedCanvasArtwork(
  context: Context,
  mediaMetadata: MediaMetadata?,
  enableCanvas: Boolean,
  playerConnection: PlayerConnection,
): State<CanvasArtwork?> {
  val canvasPriority by
    rememberEnumPreference(
      CanvasSourcePriorityKey,
      defaultValue = CanvasSourcePriority.APPLE_MUSIC,
    )
  val canvasArtworkState =
    remember(mediaMetadata?.id, canvasPriority) { mutableStateOf<CanvasArtwork?>(null) }
  var fetchInFlight by remember(mediaMetadata?.id, canvasPriority) { mutableStateOf(false) }

  LaunchedEffect(mediaMetadata?.id, enableCanvas, canvasPriority) {
    if (!enableCanvas) {
      canvasArtworkState.value = null
      return@LaunchedEffect
    }
    val item = mediaMetadata ?: return@LaunchedEffect
    val requestedTitle = item.title
    val requestedArtist = item.artists.joinToString { it.name }
    val requestedAlbum = item.album?.title.orEmpty()
    val memoryCacheKey = "${item.id}_${canvasPriority.name}"

    findCachedCanvasArtwork(
        context = context,
        mediaId = item.id,
        cacheKey = memoryCacheKey,
        priority = canvasPriority,
        requestedTitle = requestedTitle,
        requestedArtist = requestedArtist,
        requestedAlbum = requestedAlbum,
      )
      ?.let { cached ->
        canvasArtworkState.value = cached
        return@LaunchedEffect
      }

    if (fetchInFlight) return@LaunchedEffect
    fetchInFlight = true

    val playerDurationSec = runCatching {
      playerConnection.player.duration.takeIf { it > 0 }?.div(1000L)
    }
      .getOrNull()

    try {
      val validated =
        withContext(Dispatchers.IO) {
          resolveValidatedCanvasArtwork(
            videoId = item.id,
            requestedTitle = requestedTitle,
            requestedArtist = requestedArtist,
            requestedAlbum = requestedAlbum,
            durationSec = playerDurationSec ?: item.duration.toLong().takeIf { it > 0 },
            priority = canvasPriority,
            appContext = context.applicationContext,
          )
        }
      canvasArtworkState.value = validated
      if (validated != null) {
        CanvasArtworkPlaybackCache.put(memoryCacheKey, validated)
      }
    } finally {
      fetchInFlight = false
    }
  }

  return canvasArtworkState
}

internal fun isCanvasArtworkValidForTrack(
  artwork: CanvasArtwork,
  requestedTitle: String,
  requestedArtist: String,
  requestedAlbum: String,
): Boolean {
  if (artwork.preferredAnimationUrl.isNullOrBlank()) return false
  if (artwork.isYouTubeSnippet) return true

  if (artwork.artist.isNullOrBlank()) return false
  if (!isCanvasArtistMatch(requestedArtist, artwork.artist)) return false

  val hasMeta = !artwork.name.isNullOrBlank() || !artwork.albumName.isNullOrBlank()
  if (!hasMeta) return false
  if (
    !isCanvasTitleOrAlbumMatch(
      requestedTitle = requestedTitle,
      requestedAlbum = requestedAlbum,
      canvasTitle = artwork.name,
      canvasAlbum = artwork.albumName,
    )
  ) {
    return false
  }

  val artworkName = artwork.name?.trim().orEmpty()
  val isAlbumOnly = artworkName.isBlank() || artworkName.equals(artwork.albumName?.trim(), true)
  if (!isAlbumOnly && SpotifyMapper.hasVariantCueMismatch(requestedTitle, artworkName)) {
    return false
  }
  return true
}

private fun findCachedCanvasArtwork(
  context: Context,
  mediaId: String,
  cacheKey: String,
  priority: CanvasSourcePriority,
  requestedTitle: String,
  requestedArtist: String,
  requestedAlbum: String,
): CanvasArtwork? {
  CanvasArtworkPlaybackCache.get(cacheKey)?.let { cached ->
    if (isCanvasArtworkValidForTrack(cached, requestedTitle, requestedArtist, requestedAlbum)) {
      return cached
    }
    CanvasArtworkPlaybackCache.remove(cacheKey)
  }

  return try {
    val cacheFile = File(File(context.cacheDir, "canvas_cache"), "canvas_v2_${priority.name}_$mediaId.json")
    val legacyFile = File(context.filesDir, "canvas_v2_${priority.name}_$mediaId.json")
    val file =
      when {
        cacheFile.exists() -> cacheFile
        legacyFile.exists() -> {
          cacheFile.parentFile?.mkdirs()
          legacyFile.copyTo(cacheFile, overwrite = true)
          legacyFile.delete()
          cacheFile
        }
        else -> return null
      }
    val cached = Json.decodeFromString<CanvasArtwork>(file.readText())
    if (isCanvasArtworkValidForTrack(cached, requestedTitle, requestedArtist, requestedAlbum)) {
      CanvasArtworkPlaybackCache.put(cacheKey, cached)
      cached
    } else {
      file.delete()
      null
    }
  } catch (e: Exception) {
    e.printStackTrace()
    null
  }
}

private val spotifyCanvasSessionMutex = Mutex()
private const val CANVAS_TOKEN_GRACE_MS = 60_000L

private suspend fun ensureSpotifyUserSessionForCanvas(appContext: Context?) {
  if (appContext == null) return
  if (Spotify.accessToken != null && Spotify.isUserSessionToken) return

  spotifyCanvasSessionMutex.withLock {
    if (Spotify.accessToken != null && Spotify.isUserSessionToken) return
    val prefs = runCatching { appContext.dataStore.data.first() }.getOrNull() ?: return
    val savedToken = prefs[SpotifyAccessTokenKey].orEmpty()
    val expiresAt = prefs[SpotifyAccessTokenExpiresAtKey] ?: 0L
    if (savedToken.isNotBlank() && expiresAt > System.currentTimeMillis() + CANVAS_TOKEN_GRACE_MS) {
      Spotify.isUserSessionToken = true
      Spotify.accessToken = savedToken
      return
    }
    val spDc = prefs[SpotifySpDcKey].orEmpty()
    if (spDc.isBlank()) return
    val spKey = prefs[SpotifySpKeyKey].orEmpty()
    SpotifyAuth.fetchAccessToken(spDc = spDc, spKey = spKey).onSuccess { fresh ->
      Spotify.isUserSessionToken = true
      Spotify.accessToken = fresh.accessToken
      runCatching {
        appContext.dataStore.edit { editable ->
          editable[SpotifyAccessTokenKey] = fresh.accessToken
          editable[SpotifyAccessTokenExpiresAtKey] = fresh.accessTokenExpirationTimestampMs
        }
      }
    }
  }
}

internal suspend fun resolveValidatedCanvasArtwork(
  videoId: String,
  requestedTitle: String,
  requestedArtist: String,
  requestedAlbum: String,
  durationSec: Long?,
  priority: CanvasSourcePriority = CanvasSourcePriority.APPLE_MUSIC,
  appContext: Context? = null,
): CanvasArtwork? {
  val storefront =
    Locale.getDefault().country.lowercase(Locale.ROOT).takeIf { it.length == 2 } ?: "us"
  val normSong = normalizeCanvasSongTitle(requestedTitle)
  val normArtist = normalizeCanvasArtistName(requestedArtist)

  val candidatePairs =
    linkedSetOf(
        normSong to normArtist,
        requestedTitle to normArtist,
        normSong to requestedArtist,
        requestedTitle to requestedArtist,
      )
      .filter { (song, artist) -> song.isNotBlank() && artist.isNotBlank() }

  fun CanvasArtwork?.takeValid(): CanvasArtwork? =
    this?.takeIf {
      isCanvasArtworkValidForTrack(
        artwork = it,
        requestedTitle = requestedTitle,
        requestedArtist = requestedArtist,
        requestedAlbum = requestedAlbum,
      )
    }

  suspend fun trySpotify(): CanvasArtwork? {
    ensureSpotifyUserSessionForCanvas(appContext)
    if (!Spotify.isAuthenticated()) return null
    return candidatePairs.firstNotNullOfOrNull { (song, artist) ->
      Spotify.getCanvasMatchForSong(title = song, artist = artist)
        ?.let { match ->
          CanvasArtwork(
            name = match.trackName,
            artist = match.artistName,
            animated = match.url,
          )
        }
        .takeValid()
    }
  }

  suspend fun tryAppleSong(): CanvasArtwork? =
    candidatePairs.firstNotNullOfOrNull { (song, artist) ->
      AppleMusicCanvasProvider.getBySongArtist(
          song = song,
          artist = artist,
          album = requestedAlbum,
          storefront = storefront,
        )
        .takeValid()
    }

  suspend fun tryAppleAlbum(): CanvasArtwork? {
    if (requestedAlbum.isBlank()) return null
    return candidatePairs
      .map { it.second }
      .distinct()
      .firstNotNullOfOrNull { artist ->
        AppleMusicCanvasProvider.getByAlbumArtist(
            album = requestedAlbum,
            artist = artist,
            storefront = storefront,
          )
          .takeValid()
      }
  }

  suspend fun tryTidalSong(): CanvasArtwork? =
    candidatePairs.firstNotNullOfOrNull { (song, artist) ->
      TidalCanvasProvider.getBySongArtist(
          song = song,
          artist = artist,
          album = requestedAlbum,
        )
        .takeValid()
    }

  val primaryResolved =
    when (priority) {
      CanvasSourcePriority.APPLE_MUSIC ->
        tryAppleSong() ?: tryAppleAlbum() ?: trySpotify() ?: tryTidalSong()
      CanvasSourcePriority.SPOTIFY ->
        trySpotify() ?: tryAppleSong() ?: tryTidalSong() ?: tryAppleAlbum()
    }
  if (primaryResolved != null) return primaryResolved

  return YouTubeVideoCanvasProvider.getCanvasForVideo(
      videoId = videoId,
      title = requestedTitle,
      artist = requestedArtist,
      durationSec = durationSec,
    )
    .takeValid()
}
