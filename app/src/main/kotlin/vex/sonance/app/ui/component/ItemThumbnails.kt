package vex.sonance.app.ui.component

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandIn
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachIndexed
import androidx.compose.ui.zIndex
import androidx.media3.common.MediaItem
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.CropAlbumArtKey
import vex.sonance.app.db.entities.Playlist
import vex.sonance.app.db.entities.PlaylistSong
import vex.sonance.app.ui.theme.LocalSonancePalette
import vex.sonance.app.ui.utils.resize
import vex.sonance.app.utils.computeFirstArtistThumbnails
import vex.sonance.app.utils.rememberPreference

@Composable
private fun buildCachedImageRequest(url: String?): ImageRequest =
  ImageRequest.Builder(LocalContext.current)
    .data(url)
    .memoryCachePolicy(CachePolicy.ENABLED)
    .diskCachePolicy(CachePolicy.ENABLED)
    .networkCachePolicy(CachePolicy.ENABLED)
    .build()

@Composable
fun ItemThumbnail(
  thumbnailUrl: String?,
  isActive: Boolean,
  isPlaying: Boolean,
  shape: Shape,
  modifier: Modifier = Modifier,
  albumIndex: Int? = null,
  isSelected: Boolean = false,
  thumbnailRatio: Float = 1f,
  forceCrop: Boolean = false,
) {
  val cropAlbumArt by rememberPreference(CropAlbumArtKey, true)
  val palette = LocalSonancePalette.current

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier.fillMaxSize().aspectRatio(thumbnailRatio).clip(shape),
  ) {
    if (albumIndex == null) {
      AsyncImage(
        model = buildCachedImageRequest(thumbnailUrl?.resize(544, 544)),
        contentDescription = null,
        contentScale =
          if (cropAlbumArt || forceCrop || shape == CircleShape) ContentScale.Crop
          else ContentScale.Fit,
        modifier = Modifier.fillMaxSize().clip(shape),
      )
    } else {
      AnimatedVisibility(
        visible = !isActive,
        enter = fadeIn() + expandIn(expandFrom = Alignment.Center),
        exit = shrinkOut(shrinkTowards = Alignment.Center) + fadeOut(),
      ) {
        Text(text = albumIndex.toString(), style = MaterialTheme.typography.labelLarge)
      }
    }

    if (isSelected) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.fillMaxSize().zIndex(1f).clip(shape).background(Color.Black.copy(alpha = 0.5f)),
      ) {
        Icon(painter = painterResource(R.drawable.done), contentDescription = null)
      }
    }

    PlayingIndicatorBox(
      isActive = isActive,
      playWhenReady = isPlaying,
      color = if (albumIndex != null) MaterialTheme.colorScheme.onBackground else palette.accent,
      modifier =
        Modifier.fillMaxSize()
          .background(
            color =
              if (albumIndex != null) Color.Transparent
              else Color.Black.copy(alpha = ActiveBoxAlpha),
            shape = shape,
          ),
    )
  }
}

@Composable
fun LocalThumbnail(
  thumbnailUrl: String?,
  isActive: Boolean,
  isPlaying: Boolean,
  shape: Shape,
  modifier: Modifier = Modifier,
  showCenterPlay: Boolean = false,
  playButtonVisible: Boolean = false,
  thumbnailRatio: Float = 1f,
  forceCrop: Boolean = false,
) {
  val cropAlbumArt by rememberPreference(CropAlbumArtKey, true)
  val palette = LocalSonancePalette.current

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier.aspectRatio(thumbnailRatio).clip(shape),
  ) {
    AsyncImage(
      model = buildCachedImageRequest(thumbnailUrl),
      contentDescription = null,
      contentScale =
        if (cropAlbumArt || forceCrop || shape == CircleShape) ContentScale.Crop
        else ContentScale.Fit,
      modifier = Modifier.fillMaxSize(),
    )

    AnimatedVisibility(visible = isActive, enter = fadeIn(tween(500)), exit = fadeOut(tween(500))) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f), shape),
      ) {
        if (isPlaying) {
          PlayingIndicator(color = palette.accent, modifier = Modifier.height(24.dp))
        } else {
          Icon(
            painter = painterResource(R.drawable.play),
            contentDescription = null,
            tint = palette.accent,
          )
        }
      }
    }

    if (showCenterPlay) {
      AnimatedVisibility(
        visible = !(isActive && isPlaying),
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.Center).padding(8.dp),
      ) {
        CircleActionBadge(iconRes = R.drawable.play)
      }
    }

    if (playButtonVisible) {
      AnimatedVisibility(
        visible = true,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
      ) {
        CircleActionBadge(iconRes = R.drawable.play, alpha = ActiveBoxAlpha)
      }
    }
  }
}

@Composable
fun rememberPlaylistDisplayThumbnails(
  playlist: Playlist,
  songsOverride: List<PlaylistSong>? = null,
): List<String> {
  val customUrl = playlist.playlist.thumbnailUrl?.takeIf { it.isNotBlank() }
  if (customUrl != null) return listOf(customUrl)

  if (songsOverride != null) {
    return remember(songsOverride) { computeFirstArtistThumbnails(songsOverride) }
  }

  val database = LocalDatabase.current
  val fallbackThumbnails =
    remember(playlist.songThumbnails) {
      playlist.songThumbnails.filterNotNull().distinct().take(4)
    }
  val resolvedThumbnails by
    produceState(
      initialValue = fallbackThumbnails,
      key1 = playlist.id,
      key2 = playlist.songCount,
      key3 = playlist.playlist.thumbnailUrl,
    ) {
      value =
        withContext(Dispatchers.IO) {
          val songs = database.playlistSongs(playlist.id).first()
          computeFirstArtistThumbnails(songs).ifEmpty { fallbackThumbnails }
        }
    }
  return resolvedThumbnails
}

@Composable
fun PlaylistThumbnail(
  thumbnails: List<String>,
  size: Dp,
  placeHolder: @Composable () -> Unit,
  shape: Shape,
  cacheKey: String? = null,
) {
  when (thumbnails.size) {
    0 ->
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(size).clip(shape).background(MaterialTheme.colorScheme.surfaceContainer),
      ) {
        placeHolder()
      }
    1 ->
      AsyncImage(
        model = buildCachedImageRequest(thumbnails[0].resize(544, 544)),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        placeholder = painterResource(R.drawable.ic_launcher_nobg),
        error = painterResource(R.drawable.ic_launcher_nobg),
        modifier = Modifier.size(size).clip(shape),
      )
    else ->
      Box(modifier = Modifier.size(size).clip(shape)) {
        listOf(Alignment.TopStart, Alignment.TopEnd, Alignment.BottomStart, Alignment.BottomEnd)
          .fastForEachIndexed { index, alignment ->
            val cover = thumbnails[index % thumbnails.size]
            AsyncImage(
              model = buildCachedImageRequest(cover.resize(544, 544)),
              contentDescription = null,
              contentScale = ContentScale.Crop,
              placeholder = painterResource(R.drawable.ic_launcher_nobg),
              error = painterResource(R.drawable.ic_launcher_nobg),
              modifier = Modifier.align(alignment).size(size / 2),
            )
          }
      }
  }
}

@Composable
fun BoxScope.OverlayPlayButton(visible: Boolean) {
  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(),
    exit = fadeOut(),
    modifier = Modifier.align(Alignment.Center),
  ) {
    CircleActionBadge(iconRes = R.drawable.play, iconSize = 20.dp, alpha = ActiveBoxAlpha)
  }
}

@Composable
fun BoxScope.OverlayEditButton(
  visible: Boolean,
  onClick: () -> Unit,
  alignment: Alignment = Alignment.Center,
) {
  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(),
    exit = fadeOut(),
    modifier =
      Modifier.align(alignment)
        .then(if (alignment == Alignment.BottomEnd) Modifier.padding(8.dp) else Modifier),
  ) {
    CircleActionBadge(
      iconRes = R.drawable.edit,
      iconSize = 20.dp,
      alpha = ActiveBoxAlpha,
      onClick = onClick,
    )
  }
}

@Composable
fun BoxScope.AlbumPlayButton(
  visible: Boolean,
  onClick: () -> Unit,
) {
  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(),
    exit = fadeOut(),
    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
  ) {
    CircleActionBadge(iconRes = R.drawable.play, alpha = ActiveBoxAlpha, onClick = onClick)
  }
}

@Composable
private fun CircleActionBadge(
  iconRes: Int,
  alpha: Float = 0.6f,
  iconSize: Dp? = null,
  onClick: (() -> Unit)? = null,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(36.dp)
        .clip(CircleShape)
        .background(Color.Black.copy(alpha = alpha))
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
  ) {
    Icon(
      painter = painterResource(iconRes),
      contentDescription = null,
      tint = Color.White,
      modifier = if (iconSize != null) Modifier.size(iconSize) else Modifier,
    )
  }
}

@Composable
fun SwipeToSongBox(
  modifier: Modifier = Modifier,
  mediaItem: MediaItem,
  content: @Composable BoxScope.() -> Unit,
) {
  val ctx = LocalContext.current
  val player = LocalPlayerConnection.current
  val scope = rememberCoroutineScope()
  val offset = remember { mutableFloatStateOf(0f) }
  val threshold = 300f

  val dragState = rememberDraggableState { delta ->
    offset.floatValue = (offset.floatValue + delta).coerceIn(-threshold, threshold)
  }

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .draggable(
          orientation = Orientation.Horizontal,
          state = dragState,
          onDragStopped = {
            when {
              offset.floatValue >= threshold -> {
                player?.playNext(listOf(mediaItem))
                Toast.makeText(ctx, R.string.play_next, Toast.LENGTH_SHORT).show()
              }
              offset.floatValue <= -threshold -> {
                player?.addToQueue(listOf(mediaItem))
                Toast.makeText(ctx, R.string.add_to_queue, Toast.LENGTH_SHORT).show()
              }
            }
            resetSwipeOffset(offset, scope)
          },
        )
  ) {
    if (offset.floatValue != 0f) {
      val (iconRes, bg, tint, align) =
        if (offset.floatValue > 0) {
          Quadruple(
            R.drawable.playlist_play,
            MaterialTheme.colorScheme.secondary,
            MaterialTheme.colorScheme.onSecondary,
            Alignment.CenterStart,
          )
        } else {
          Quadruple(
            R.drawable.ic_launcher_nobg,
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.onPrimary,
            Alignment.CenterEnd,
          )
        }

      Box(
        modifier = Modifier.fillMaxWidth().height(60.dp).align(Alignment.Center).background(bg),
        contentAlignment = align,
      ) {
        Icon(
          painter = painterResource(id = iconRes),
          contentDescription = null,
          modifier = Modifier.padding(horizontal = 24.dp).size(30.dp).alpha(0.9f),
          tint = tint,
        )
      }
    }

    Box(
      modifier =
        Modifier.offset { IntOffset(offset.floatValue.roundToInt(), 0) }
          .fillMaxWidth()
          .background(MaterialTheme.colorScheme.surface),
      content = content,
    )
  }
}

private fun resetSwipeOffset(offset: MutableState<Float>, scope: CoroutineScope) {
  scope.launch {
    animate(
      initialValue = offset.value,
      targetValue = 0f,
      animationSpec = tween(durationMillis = 300),
    ) { value, _ ->
      offset.value = value
    }
  }
}
