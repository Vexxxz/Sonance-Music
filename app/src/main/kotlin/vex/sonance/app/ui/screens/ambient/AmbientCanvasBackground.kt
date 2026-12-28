package vex.sonance.app.ui.screens.ambient

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.canvas.CanvasArtwork
import vex.sonance.app.constants.CanvasSourcePriority
import vex.sonance.app.constants.CanvasSourcePriorityKey
import vex.sonance.app.ui.player.CanvasArtworkPlaybackCache
import vex.sonance.app.ui.player.CanvasArtworkPlayer
import vex.sonance.app.ui.player.isCanvasArtworkValidForTrack
import vex.sonance.app.ui.player.resolveValidatedCanvasArtwork
import vex.sonance.app.utils.rememberEnumPreference

/** Resolves and renders animated canvas artwork behind Ambient Mode when available. */
@Composable
fun AmbientCanvasBackground(modifier: Modifier = Modifier) {
  val playerConnection = LocalPlayerConnection.current ?: return
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
  val isPlaying by playerConnection.isPlaying.collectAsState()
  val canvasPriority by
    rememberEnumPreference(
      CanvasSourcePriorityKey,
      defaultValue = CanvasSourcePriority.APPLE_MUSIC,
    )
  val context = LocalContext.current
  val metadata = mediaMetadata ?: return
  var canvasArtwork by
    remember(metadata.id, canvasPriority) { mutableStateOf<CanvasArtwork?>(null) }

  LaunchedEffect(metadata.id, canvasPriority) {
    val itemMetadata = playerConnection.player.currentMediaItem?.mediaMetadata
    val albumName = itemMetadata?.albumTitle?.toString().orEmpty()
    val songTitleRaw = itemMetadata?.title?.toString().orEmpty().ifBlank { metadata.title }
    val artistNameRaw =
      itemMetadata?.artist?.toString().orEmpty().ifBlank {
        metadata.artists.joinToString { it.name }
      }
    val memoryCacheKey = "${metadata.id}_${canvasPriority.name}"

    val cached =
      CanvasArtworkPlaybackCache.get(memoryCacheKey)?.takeIf {
        isCanvasArtworkValidForTrack(
          artwork = it,
          requestedTitle = songTitleRaw,
          requestedArtist = artistNameRaw,
          requestedAlbum = albumName,
        )
      }
    if (cached != null) {
      canvasArtwork = cached
      return@LaunchedEffect
    }

    val playerDurationSec = runCatching {
      playerConnection.player.duration.takeIf { it > 0 }?.div(1000L)
    }
      .getOrNull()

    val validated =
      withContext(Dispatchers.IO) {
        resolveValidatedCanvasArtwork(
          videoId = metadata.id,
          requestedTitle = songTitleRaw,
          requestedArtist = artistNameRaw,
          requestedAlbum = albumName,
          durationSec = metadata.duration.toLong().takeIf { it > 0 } ?: playerDurationSec,
          priority = canvasPriority,
          appContext = context.applicationContext,
        )
      }

    canvasArtwork = validated
    validated?.let { CanvasArtworkPlaybackCache.put(memoryCacheKey, it) }
  }

  canvasArtwork?.let { artwork ->
    CanvasArtworkPlayer(
      primaryUrl = artwork.animated,
      fallbackUrl = artwork.videoUrl,
      isPlaying = isPlaying,
      clipStartMs = artwork.clipStartMs,
      clipEndMs = artwork.clipEndMs,
      modifier = modifier,
    )
  }
}
