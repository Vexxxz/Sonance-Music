package vex.sonance.app.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.offline.Download
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import java.util.Locale
import kotlinx.coroutines.delay
import vex.sonance.app.R
import vex.sonance.app.canvas.CanvasArtwork
import vex.sonance.app.constants.PlayerButtonsStyle
import vex.sonance.app.constants.SwipeThumbnailKey
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.utils.resize
import vex.sonance.app.utils.rememberPreference

object CanvasArtworkPlaybackCache {
  private const val defaultMaxSize = 256
  private val map = LinkedHashMap<String, CanvasArtwork>(defaultMaxSize, 0.75f, true)
  @Volatile private var maxSize = defaultMaxSize

  @Synchronized
  fun get(mediaId: String): CanvasArtwork? {
    if (maxSize <= 0) return null
    return map[mediaId]
  }

  @Synchronized
  fun put(mediaId: String, artwork: CanvasArtwork) {
    val limit = maxSize
    if (limit <= 0) return
    if (mediaId.isBlank()) return
    map[mediaId] = artwork
    while (map.size > limit) {
      val it = map.entries.iterator()
      if (it.hasNext()) {
        it.next()
        it.remove()
      }
    }
  }

  @Synchronized
  fun remove(mediaId: String): CanvasArtwork? {
    if (mediaId.isBlank()) return null
    return map.remove(mediaId)
  }

  @Synchronized
  fun clear() {
    map.clear()
  }

  @Synchronized
  fun setMaxSize(value: Int) {
    maxSize = value.coerceAtLeast(0)
    if (maxSize == 0) {
      map.clear()
      return
    }
    while (map.size > maxSize) {
      val it = map.entries.iterator()
      if (it.hasNext()) {
        it.next()
        it.remove()
      } else {
        break
      }
    }
  }
}

private enum class StageHeroMode {
  ERROR,
  EMPTY,
  LYRICS,
  CANVAS,
  ARTWORK,
}

@Composable
internal fun StageHeroStage(
  mediaMetadata: MediaMetadata?,
  playerConnection: PlayerConnection,
  playbackError: PlaybackException?,
  playbackState: Int,
  effectiveIsPlaying: Boolean,
  waitingForNetwork: Boolean,
  isLiked: Boolean,
  downloadState: Int?,
  showInlineLyrics: Boolean,
  isFullScreen: Boolean,
  hidePlayerThumbnail: Boolean,
  cropAlbumArt: Boolean,
  isCanvasActive: Boolean,
  isListenTogetherGuest: Boolean,
  effectivePosition: Long,
  reducedMotion: Boolean,
  onRetry: () -> Unit,
  onBrowseLibrary: () -> Unit,
  onToggleLike: () -> Unit,
  onToggleDownload: () -> Unit,
  onToggleLyrics: () -> Unit,
  onToggleFullScreen: () -> Unit,
  onOpenLyricsMenu: () -> Unit,
  onSeekFeedback: (String) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  var cachedPlaybackError by remember { mutableStateOf(playbackError) }
  if (playbackError != null) {
    cachedPlaybackError = playbackError
  }
  val heroMode =
    when {
      playbackError != null -> StageHeroMode.ERROR
      mediaMetadata == null -> StageHeroMode.EMPTY
      showInlineLyrics -> StageHeroMode.LYRICS
      isCanvasActive -> StageHeroMode.CANVAS
      else -> StageHeroMode.ARTWORK
    }

  AnimatedContent(
    targetState = heroMode,
    transitionSpec = {
      if (reducedMotion) {
        EnterTransition.None togetherWith ExitTransition.None
      } else {
        (scaleIn(initialScale = 0.93f, animationSpec = SonanceStageTokens.motion.springSnappy(false)) +
          slideInVertically(animationSpec = SonanceStageTokens.motion.springSnappy(false)) { it / 18 } +
          fadeIn(SonanceStageTokens.motion.spec(220, false))) togetherWith
          (scaleOut(targetScale = 0.95f, animationSpec = SonanceStageTokens.motion.spec(180, false)) +
            slideOutVertically(animationSpec = SonanceStageTokens.motion.spec(180, false)) { -it / 24 } +
            fadeOut(SonanceStageTokens.motion.spec(160, false)))
      }
    },
    label = "stageHeroMode",
  ) { mode ->
    when (mode) {
      StageHeroMode.ERROR -> {
        val activeError = playbackError ?: cachedPlaybackError
        if (activeError != null) {
          StageErrorPanel(
            error = activeError,
            reducedMotion = reducedMotion,
            onRetry = onRetry,
          )
        }
      }
      StageHeroMode.EMPTY -> {
        StageEmptyPanel(
          reducedMotion = reducedMotion,
          onBrowseLibrary = onBrowseLibrary,
        )
      }
      StageHeroMode.LYRICS -> {
        val meta = mediaMetadata
        if (meta != null) {
          StageInlineLyricsPanel(
            mediaMetadata = meta,
            effectivePosition = effectivePosition,
            isFullScreen = isFullScreen,
            reducedMotion = reducedMotion,
            onToggleLyrics = onToggleLyrics,
            onToggleFullScreen = onToggleFullScreen,
            onOpenLyricsMenu = onOpenLyricsMenu,
          )
        }
      }
      StageHeroMode.CANVAS -> {
        StageCanvasGestureBay(
          playerConnection = playerConnection,
          isListenTogetherGuest = isListenTogetherGuest,
          reducedMotion = reducedMotion,
          onSeekFeedback = onSeekFeedback,
        )
      }
      StageHeroMode.ARTWORK -> {
        val meta = mediaMetadata ?: return@AnimatedContent
        val isDownloading =
          downloadState == Download.STATE_QUEUED || downloadState == Download.STATE_DOWNLOADING
        val isDownloaded = downloadState == Download.STATE_COMPLETED

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
          val isPortraitStacked = maxWidth < 460.dp || maxHeight < 220.dp

          if (isPortraitStacked) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.fillMaxSize(),
            ) {
              StageSwipeableArtworkBay(
                mediaMetadata = meta,
                playerConnection = playerConnection,
                hidePlayerThumbnail = hidePlayerThumbnail,
                cropAlbumArt = cropAlbumArt,
                isCanvasActive = isCanvasActive,
                isListenTogetherGuest = isListenTogetherGuest,
                reducedMotion = reducedMotion,
                onSeekFeedback = onSeekFeedback,
              )
            }
          } else {
            Row(
              modifier = Modifier.fillMaxSize(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.weight(1f).fillMaxHeight(),
              ) {
                StageSwipeableArtworkBay(
                  mediaMetadata = meta,
                  playerConnection = playerConnection,
                  hidePlayerThumbnail = hidePlayerThumbnail,
                  cropAlbumArt = cropAlbumArt,
                  isCanvasActive = isCanvasActive,
                  isListenTogetherGuest = isListenTogetherGuest,
                  reducedMotion = reducedMotion,
                  onSeekFeedback = onSeekFeedback,
                )
              }

              Spacer(Modifier.width(10.dp))

              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.width(54.dp).fillMaxHeight().padding(vertical = 4.dp),
              ) {
                Column(
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                  StageTransportKey(
                    iconRes = if (isLiked) R.drawable.favorite else R.drawable.favorite_border,
                    contentDescription = "Favorit",
                    width = 48.dp,
                    height = 48.dp,
                    enabled = true,
                    isActive = isLiked,
                    isPrimaryActuator = false,
                    reducedMotion = reducedMotion,
                    shape = CircleShape,
                    onClick = onToggleLike,
                  )

                  StageDownloadKey(
                    isDownloaded = isDownloaded,
                    isDownloading = isDownloading,
                    reducedMotion = reducedMotion,
                    size = 48.dp,
                    onClick = onToggleDownload,
                  )

                  StageTransportKey(
                    iconRes = R.drawable.lyrics,
                    contentDescription = stringResource(R.string.lyrics),
                    width = 48.dp,
                    height = 48.dp,
                    enabled = true,
                    isActive = false,
                    isPrimaryActuator = false,
                    reducedMotion = reducedMotion,
                    shape = CircleShape,
                    onClick = onToggleLyrics,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun StageCanvasGestureBay(
  playerConnection: PlayerConnection,
  isListenTogetherGuest: Boolean,
  reducedMotion: Boolean,
  onSeekFeedback: (String) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val layoutDirection = LocalLayoutDirection.current
  val swipeThumbnailPref by rememberPreference(SwipeThumbnailKey, true)
  val swipeEnabled = swipeThumbnailPref && !isListenTogetherGuest
  val canSkipPrevious by playerConnection.canSkipPrevious.collectAsState()
  val canSkipNext by playerConnection.canSkipNext.collectAsState()

  var doubleTapOverlay by remember { mutableStateOf<String?>(null) }
  LaunchedEffect(doubleTapOverlay) {
    if (doubleTapOverlay != null) {
      delay(900L)
      doubleTapOverlay = null
    }
  }

  var dragAccumulatedX by remember { mutableStateOf(0f) }

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.fillMaxSize()
        .pointerInput(swipeEnabled, canSkipNext, canSkipPrevious, isListenTogetherGuest) {
          detectHorizontalDragGestures(
            onDragStart = { dragAccumulatedX = 0f },
            onDragCancel = { dragAccumulatedX = 0f },
            onDragEnd = {
              if (swipeEnabled) {
                val threshold = 110f
                when {
                  dragAccumulatedX <= -threshold && canSkipNext -> playerConnection.seekToNext()
                  dragAccumulatedX >= threshold && canSkipPrevious ->
                    playerConnection.player.seekToPreviousMediaItem()
                }
              }
              dragAccumulatedX = 0f
            },
            onHorizontalDrag = { _, dragAmount -> dragAccumulatedX += dragAmount },
          )
        }
        .pointerInput(isListenTogetherGuest) {
          detectTapGestures(
            onDoubleTap = { offset ->
              if (isListenTogetherGuest) return@detectTapGestures
              val currentPos = playerConnection.player.currentPosition
              val dur = playerConnection.player.duration
              val skipMs = 10_000L
              val leftZone = size.width * 0.35f
              val rightZone = size.width * 0.65f
              val isLeft =
                (layoutDirection == LayoutDirection.Ltr && offset.x < leftZone) ||
                  (layoutDirection == LayoutDirection.Rtl && offset.x > rightZone)
              val isRight =
                (layoutDirection == LayoutDirection.Ltr && offset.x > rightZone) ||
                  (layoutDirection == LayoutDirection.Rtl && offset.x < leftZone)

              when {
                isLeft -> {
                  playerConnection.player.seekTo((currentPos - skipMs).coerceAtLeast(0L))
                  doubleTapOverlay = "-10S"
                  onSeekFeedback("Mundur 10 detik")
                }
                isRight -> {
                  val capped =
                    if (dur > 0L) (currentPos + skipMs).coerceAtMost(dur) else currentPos + skipMs
                  playerConnection.player.seekTo(capped)
                  doubleTapOverlay = "+10S"
                  onSeekFeedback("Maju 10 detik")
                }
                else -> {
                  if (playerConnection.player.playWhenReady) playerConnection.player.pause()
                  else playerConnection.player.play()
                }
              }
            }
          )
        },
  ) {
    AnimatedVisibility(
      visible = doubleTapOverlay != null,
      enter = if (reducedMotion) EnterTransition.None else fadeIn(),
      exit = if (reducedMotion) ExitTransition.None else fadeOut(),
    ) {
      Box(
        modifier =
          Modifier.clip(SonanceStageTokens.shapes.control)
            .background(colors.dock.copy(alpha = 0.88f))
            .border(1.dp, colors.accent, SonanceStageTokens.shapes.control)
            .padding(horizontal = 16.dp, vertical = 10.dp)
      ) {
        Text(
          text = doubleTapOverlay.orEmpty(),
          style = SonanceStageTokens.type.numericTabular,
          color = colors.accent,
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StageSwipeableArtworkBay(
  mediaMetadata: MediaMetadata,
  playerConnection: PlayerConnection,
  hidePlayerThumbnail: Boolean,
  cropAlbumArt: Boolean,
  isCanvasActive: Boolean,
  isListenTogetherGuest: Boolean,
  reducedMotion: Boolean,
  onSeekFeedback: (String) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val context = LocalContext.current
  val layoutDirection = LocalLayoutDirection.current
  val swipeThumbnailPref by rememberPreference(SwipeThumbnailKey, true)
  val swipeEnabled = swipeThumbnailPref && !isListenTogetherGuest
  val canSkipPrevious by playerConnection.canSkipPrevious.collectAsState()
  val canSkipNext by playerConnection.canSkipNext.collectAsState()

  val gridState = rememberLazyGridState()
  val mediaItemsData by
    remember(
      playerConnection.player.currentMediaItemIndex,
      playerConnection.player.shuffleModeEnabled,
      swipeEnabled,
      mediaMetadata.id,
    ) {
      derivedStateOf { collectNeighborMediaItems(playerConnection.player, swipeEnabled) }
    }
  val mediaItems = mediaItemsData.first
  val currentMediaIndex = mediaItemsData.second

  val snapProvider =
    remember(gridState) {
      ThumbnailSnapLayoutInfoProvider(
        lazyGridState = gridState,
        positionInLayout = { layoutSize, itemSize -> (layoutSize / 2f - itemSize / 2f) },
        velocityThreshold = 500f,
      )
    }

  val currentItemIndex by remember { derivedStateOf { gridState.firstVisibleItemIndex } }
  val scrollOffset by remember { derivedStateOf { gridState.firstVisibleItemScrollOffset } }

  LaunchedEffect(scrollOffset) {
    if (
      !gridState.isScrollInProgress ||
        !swipeEnabled ||
        scrollOffset != 0 ||
        currentMediaIndex < 0
    ) {
      return@LaunchedEffect
    }
    if (currentItemIndex > currentMediaIndex && canSkipNext) {
      playerConnection.seekToNext()
    } else if (currentItemIndex < currentMediaIndex && canSkipPrevious) {
      playerConnection.player.seekToPreviousMediaItem()
    }
  }

  LaunchedEffect(mediaMetadata.id, canSkipPrevious, canSkipNext) {
    val index = maxOf(0, currentMediaIndex)
    if (index in mediaItems.indices) {
      if (reducedMotion) gridState.scrollToItem(index)
      else runCatching { gridState.animateScrollToItem(index) }.onFailure { gridState.scrollToItem(index) }
    }
  }

  LaunchedEffect(mediaItems) {
    mediaItems.forEach { item ->
      val artworkUri =
        item.mediaMetadata.artworkUri?.toString()?.resize(1200, 1200) ?: return@forEach
      val request =
        ImageRequest.Builder(context)
          .data(artworkUri)
          .memoryCachePolicy(CachePolicy.ENABLED)
          .diskCachePolicy(CachePolicy.ENABLED)
          .build()
      SingletonImageLoader.get(context).enqueue(request)
    }
  }

  var doubleTapOverlay by remember { mutableStateOf<String?>(null) }
  LaunchedEffect(doubleTapOverlay) {
    if (doubleTapOverlay != null) {
      delay(900L)
      doubleTapOverlay = null
    }
  }

  BoxWithConstraints(
    contentAlignment = BiasAlignment(0f, 0.24f),
    modifier = Modifier.fillMaxSize(),
  ) {
    val frameSize = minOf(maxWidth, maxHeight)
    val frameShape = SonanceStageTokens.shapes.stageHero
    val morphCoordinator = LocalPlayerMorphCoordinator.current
    val bridgeActive = morphCoordinator?.isArtworkBridgeActive(reducedMotion) == true
    val artworkRevealAlpha =
      if (bridgeActive) (((morphCoordinator?.sheetProgress ?: 1f) - 0.80f) / 0.14f).coerceIn(0f, 1f)
      else 1f

    Box(contentAlignment = Alignment.Center) {
      LazyHorizontalGrid(
        state = gridState,
        rows = GridCells.Fixed(1),
        flingBehavior = rememberSnapFlingBehavior(snapProvider),
        userScrollEnabled = swipeEnabled,
        modifier =
          Modifier.size(frameSize)
            .graphicsLayer { alpha = artworkRevealAlpha }
            .onGloballyPositioned { coords ->
              morphCoordinator?.updateFullArt(coords, 24f)
            },
      ) {
        itemsIndexed(
          items = mediaItems,
          key = { index, item -> "${index}_${item.mediaId.ifEmpty { item.hashCode() }}" },
          contentType = { _, _ -> "player_artwork_tile" },
        ) { _, item ->
          val artUrl =
            if (item.mediaId == mediaMetadata.id && !mediaMetadata.thumbnailUrl.isNullOrBlank()) {
              mediaMetadata.thumbnailUrl?.resize(1200, 1200)
            } else {
              item.mediaMetadata.artworkUri?.toString()?.resize(1200, 1200)
            }

          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(frameSize)
                .clip(frameShape)
                .background(colors.sleeve)
                .border(1.dp, colors.borderStrong, frameShape)
                .pointerInput(isListenTogetherGuest) {
                  detectTapGestures(
                    onDoubleTap = { offset ->
                      if (isListenTogetherGuest) return@detectTapGestures
                      val currentPos = playerConnection.player.currentPosition
                      val dur = playerConnection.player.duration
                      val skipMs = 10_000L
                      val leftZone = size.width * 0.35f
                      val rightZone = size.width * 0.65f
                      val isLeft =
                        (layoutDirection == LayoutDirection.Ltr && offset.x < leftZone) ||
                          (layoutDirection == LayoutDirection.Rtl && offset.x > rightZone)
                      val isRight =
                        (layoutDirection == LayoutDirection.Ltr && offset.x > rightZone) ||
                          (layoutDirection == LayoutDirection.Rtl && offset.x < leftZone)

                      when {
                        isLeft -> {
                          playerConnection.player.seekTo((currentPos - skipMs).coerceAtLeast(0L))
                          doubleTapOverlay = "-10S"
                          onSeekFeedback("MUNDUR 10D")
                        }
                        isRight -> {
                          val capped =
                            if (dur > 0L) (currentPos + skipMs).coerceAtMost(dur)
                            else currentPos + skipMs
                          playerConnection.player.seekTo(capped)
                          doubleTapOverlay = "+10S"
                          onSeekFeedback("MAJU 10D")
                        }
                        else -> {
                          if (playerConnection.player.playWhenReady) playerConnection.player.pause()
                          else playerConnection.player.play()
                        }
                      }
                    }
                  )
                },
          ) {
            if (hidePlayerThumbnail) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  painter = painterResource(R.drawable.ic_launcher_nobg),
                  contentDescription = stringResource(R.string.hide_player_thumbnail),
                  tint = colors.inkMuted,
                  modifier = Modifier.size(72.dp),
                )
                Text(
                  text = "SAMPUL DISEMBUNYIKAN",
                  style = SonanceStageTokens.type.microTag,
                  color = colors.inkMuted,
                )
              }
            } else {
              AsyncImage(
                model = artUrl,
                placeholder = painterResource(R.drawable.music_note),
                error = painterResource(R.drawable.music_note),
                fallback = painterResource(R.drawable.music_note),
                contentDescription = mediaMetadata.title,
                contentScale = if (cropAlbumArt) ContentScale.Crop else ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
              )
            }

            AnimatedVisibility(
              visible = doubleTapOverlay != null,
              enter = if (reducedMotion) EnterTransition.None else fadeIn(),
              exit = if (reducedMotion) ExitTransition.None else fadeOut(),
            ) {
              Box(
                modifier =
                  Modifier
                    .clip(SonanceStageTokens.shapes.control)
                    .background(colors.dock.copy(alpha = 0.92f))
                    .border(1.dp, colors.accent, SonanceStageTokens.shapes.control)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
              ) {
                Text(
                  text = doubleTapOverlay.orEmpty(),
                  style = SonanceStageTokens.type.numericTabular,
                  color = colors.accent,
                )
              }
            }
          }
        }
      }
    }
  }
}

private fun collectNeighborMediaItems(
  player: Player,
  swipeEnabled: Boolean,
): Pair<List<MediaItem>, Int> {
  val timeline = player.currentTimeline
  val currentIndex = player.currentMediaItemIndex
  val shuffle = player.shuffleModeEnabled
  val current = runCatching { player.currentMediaItem }.getOrNull()

  val prev =
    if (swipeEnabled && !timeline.isEmpty) {
      val idx = timeline.getPreviousWindowIndex(currentIndex, Player.REPEAT_MODE_OFF, shuffle)
      if (idx != C.INDEX_UNSET) runCatching { player.getMediaItemAt(idx) }.getOrNull() else null
    } else null

  val next =
    if (swipeEnabled && !timeline.isEmpty) {
      val idx = timeline.getNextWindowIndex(currentIndex, Player.REPEAT_MODE_OFF, shuffle)
      if (idx != C.INDEX_UNSET) runCatching { player.getMediaItemAt(idx) }.getOrNull() else null
    } else null

  val list = listOfNotNull(prev, current, next)
  return list to list.indexOf(current)
}

@Composable
private fun StageInlineLyricsPanel(
  mediaMetadata: MediaMetadata,
  effectivePosition: Long,
  isFullScreen: Boolean,
  reducedMotion: Boolean,
  onToggleLyrics: () -> Unit,
  onToggleFullScreen: () -> Unit,
  onOpenLyricsMenu: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Column(
    modifier = Modifier.fillMaxSize(),
    verticalArrangement = Arrangement.spacedBy(6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      InlineLyricsView(
        mediaMetadata = mediaMetadata,
        showLyrics = true,
      )
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
      StageTransportKey(
        iconRes = R.drawable.lyrics,
        contentDescription = "Tutup lirik",
        width = 36.dp,
        height = 36.dp,
        enabled = true,
        isActive = true,
        isPrimaryActuator = false,
        reducedMotion = reducedMotion,
        shape = CircleShape,
        onClick = onToggleLyrics,
      )
      StageTransportKey(
        iconRes = R.drawable.more_horiz,
        contentDescription = "Opsi lirik",
        width = 36.dp,
        height = 36.dp,
        enabled = true,
        isActive = false,
        isPrimaryActuator = false,
        reducedMotion = reducedMotion,
        shape = CircleShape,
        onClick = onOpenLyricsMenu,
      )
      StageTransportKey(
        iconRes = if (isFullScreen) R.drawable.fullscreen_exit else R.drawable.fullscreen,
        contentDescription =
          stringResource(
            if (isFullScreen) R.string.exit_fullscreen else R.string.enter_fullscreen
          ),
        width = 36.dp,
        height = 36.dp,
        enabled = true,
        isActive = isFullScreen,
        isPrimaryActuator = false,
        reducedMotion = reducedMotion,
        shape = CircleShape,
        onClick = onToggleFullScreen,
      )
    }
  }
}

@Composable
private fun StageErrorPanel(
  error: PlaybackException,
  reducedMotion: Boolean,
  onRetry: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val message =
    error.cause?.cause?.message
      ?: error.cause?.message
      ?: error.message
      ?: stringResource(R.string.error_unknown)

  Row(
    modifier =
      Modifier.fillMaxSize()
        .clip(SonanceStageTokens.shapes.stageHero)
        .background(colors.sleeve)
        .border(1.2.dp, colors.error, SonanceStageTokens.shapes.stageHero)
        .padding(18.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier =
        Modifier.width(4.dp)
          .fillMaxHeight()
          .clip(SonanceStageTokens.shapes.tag)
          .background(colors.error)
    )
    Spacer(Modifier.width(16.dp))
    Column(
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.weight(1f),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          painter = painterResource(R.drawable.error),
          contentDescription = null,
          tint = colors.error,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = "KODE GANGGUAN ${error.errorCode}",
          style = SonanceStageTokens.type.microTag,
          color = colors.error,
        )
      }
      Spacer(Modifier.height(10.dp))
      Text(
        text = stringResource(R.string.error_playback_failed),
        style = SonanceStageTokens.type.stageHeadline,
        color = colors.inkPrimary,
      )
      Spacer(Modifier.height(6.dp))
      Text(
        text = message,
        style = SonanceStageTokens.type.body,
        color = colors.inkSecondary,
        maxLines = 4,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.height(18.dp))
      StageLabeledActionKey(
        label = stringResource(R.string.retry),
        iconRes = R.drawable.refresh,
        isAccent = true,
        reducedMotion = reducedMotion,
        onClick = onRetry,
      )
    }
  }
}

@Composable
private fun StageEmptyPanel(
  reducedMotion: Boolean,
  onBrowseLibrary: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Row(
    modifier =
      Modifier.fillMaxSize()
        .clip(SonanceStageTokens.shapes.stageHero)
        .background(colors.sleeve)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.stageHero)
        .padding(18.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(verticalArrangement = Arrangement.Center) {
      Text(
        text = "Belum ada lagu diputar",
        style = SonanceStageTokens.type.stageHeadline,
        color = colors.inkPrimary,
      )
      Spacer(Modifier.height(4.dp))
      Text(
        text = "Pilih lagu dari koleksi atau pencarian untuk mulai mendengarkan.",
        style = SonanceStageTokens.type.body,
        color = colors.inkSecondary,
      )
      Spacer(Modifier.height(16.dp))
      StageLabeledActionKey(
        label = "Buka Pustaka",
        iconRes = R.drawable.library_music,
        isAccent = false,
        reducedMotion = reducedMotion,
        onClick = onBrowseLibrary,
      )
    }
  }
}

@Composable
private fun StageDownloadKey(
  isDownloaded: Boolean,
  isDownloading: Boolean,
  reducedMotion: Boolean,
  size: Dp = 44.dp,
  onClick: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue =
        when {
          isPressed -> 0.91f
          isHovered -> 1.05f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "downloadKeyScale",
    )

  val keyStyle =
    rememberStageKeyVisualStyle(
      enabled = true,
      isActive = isDownloaded || isDownloading,
      isHovered = isHovered,
      isPressed = isPressed,
      isFocused = isFocused,
    )

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(size)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .then(
          if (isFocused) {
            Modifier.border(2.dp, keyStyle.accentColor, CircleShape).padding(2.dp)
          } else {
            Modifier
          }
        )
        .clip(CircleShape)
        .background(keyStyle.containerColor)
        .border(
          if (isDownloaded || isDownloading) 1.4.dp else 1.dp,
          keyStyle.borderColor,
          CircleShape,
        )
        .hoverable(interactionSource)
        .focusable(interactionSource = interactionSource)
        .onPreviewKeyEvent { keyEvent ->
          if (
            keyEvent.type == KeyEventType.KeyUp &&
              (keyEvent.key == Key.Enter || keyEvent.key == Key.Spacebar)
          ) {
            onClick()
            true
          } else {
            false
          }
        }
        .semantics {
          contentDescription =
            if (isDownloaded) "Hapus unduhan" else "Unduh lagu"
        }
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          role = Role.Button,
          onClick = onClick,
        ),
  ) {
    if (isDownloading) {
      CircularProgressIndicator(
        color = keyStyle.accentColor,
        strokeWidth = 2.dp,
        modifier = Modifier.size(18.dp),
      )
    } else {
      Icon(
        painter = painterResource(if (isDownloaded) R.drawable.offline else R.drawable.download),
        contentDescription = null,
        tint = keyStyle.iconTint,
        modifier = Modifier.size(20.dp),
      )
    }
  }
}

internal fun normalizeCanvasSongTitle(raw: String): String {
  val stripped =
    raw
      .replace(Regex("\\s*\\[[^]]*]"), "")
      .replace(
        Regex(
          "\\s*\\((?:feat\\.?|ft\\.?|featuring|with)\\b[^)]*\\)",
          RegexOption.IGNORE_CASE,
        ),
        "",
      )
      .replace(
        Regex(
          "\\s*\\((?:official\\s*)?(?:music\\s*)?(?:video|mv|lyrics?|audio|visualizer|live|remaster(?:ed)?|version|edit|mix|remix)[^)]*\\)",
          RegexOption.IGNORE_CASE,
        ),
        "",
      )
      .replace(
        Regex(
          "\\s*-\\s*(?:official\\s*)?(?:music\\s*)?(?:video|mv|lyrics?|audio|visualizer|live|remaster(?:ed)?|version|edit|mix|remix)\\b.*$",
          RegexOption.IGNORE_CASE,
        ),
        "",
      )
      .replace(Regex("\\s+"), " ")
      .trim()

  return stripped.trim('-').replace(Regex("\\s+"), " ").trim()
}

internal fun normalizeCanvasArtistName(raw: String): String {
  val first =
    raw
      .split(
        Regex(
          "(?:\\s*,\\s*|\\s*&\\s*|\\s+×\\s+|\\s+x\\s+|\\bfeat\\.?\\b|\\bft\\.?\\b|\\bfeaturing\\b|\\bwith\\b)",
          RegexOption.IGNORE_CASE,
        ),
        limit = 2,
      )
      .firstOrNull()
      .orEmpty()

  return first.replace(Regex("\\s+"), " ").trim()
}

internal fun splitAndNormalizeArtists(raw: String): List<String> {
  return raw
    .split(
      Regex(
        "(?:\\s*,\\s*|\\s*&\\s*|\\s+×\\s+|\\s+x\\s+|\\bfeat\\.?\\b|\\bft\\.?\\b|\\bfeaturing\\b|\\bwith\\b)",
        RegexOption.IGNORE_CASE,
      )
    )
    .map { it.replace(Regex("\\s+"), " ").trim() }
    .filter { it.isNotEmpty() }
}

internal fun normalizeForComparison(text: String): String {
  return text
    .lowercase(Locale.ROOT)
    .replace(Regex("[^a-z0-9\\s]"), " ")
    .replace(Regex("\\s+"), " ")
    .trim()
}

internal fun isCanvasArtistMatch(
  requestedArtist: String,
  canvasArtist: String?,
): Boolean {
  if (canvasArtist.isNullOrBlank() || requestedArtist.isBlank()) return false
  val localArtists = splitAndNormalizeArtists(requestedArtist)
  val returnedArtists = splitAndNormalizeArtists(canvasArtist)
  if (localArtists.isEmpty() || returnedArtists.isEmpty()) return false

  return localArtists.any { local ->
    val normLocal = normalizeForComparison(local)
    returnedArtists.any { ret ->
      val normRet = normalizeForComparison(ret)
      if (normLocal.isEmpty() || normRet.isEmpty()) return@any false
      if (normLocal == normRet) return@any true

      val localWords = normLocal.split(' ').filter { it.isNotBlank() }
      val retWords = normRet.split(' ').filter { it.isNotBlank() }
      if (localWords.isEmpty() || retWords.isEmpty()) return@any false
      if (localWords == retWords) return@any true

      val (shorter, longer) =
        if (localWords.size <= retWords.size) localWords to retWords else retWords to localWords
      if (shorter.size == 1) {
        return@any localWords == retWords
      }
      longer.containsAll(shorter) && (shorter.size.toDouble() / longer.size.toDouble() >= 0.6)
    }
  }
}

internal fun isCanvasTitleOrAlbumMatch(
  requestedTitle: String,
  requestedAlbum: String?,
  canvasTitle: String?,
  canvasAlbum: String?,
): Boolean {
  val normReqTitle = normalizeForComparison(normalizeCanvasSongTitle(requestedTitle))
  val normReqAlbum =
    requestedAlbum
      ?.takeIf { it.isNotBlank() }
      ?.let { normalizeForComparison(normalizeCanvasSongTitle(it)) }

  val normCanvasTitle =
    canvasTitle
      ?.takeIf { it.isNotBlank() }
      ?.let { normalizeForComparison(normalizeCanvasSongTitle(it)) }
  val normCanvasAlbum =
    canvasAlbum
      ?.takeIf { it.isNotBlank() }
      ?.let { normalizeForComparison(normalizeCanvasSongTitle(it)) }

  fun matches(req: String?, target: String?): Boolean {
    if (req.isNullOrBlank() || target.isNullOrBlank()) return false
    if (req == target) return true

    val reqWords = req.split(' ').filter { it.isNotBlank() }
    val targetWords = target.split(' ').filter { it.isNotBlank() }
    if (reqWords.isEmpty() || targetWords.isEmpty()) return false

    if (reqWords == targetWords) return true

    val (shorter, longer) =
      if (reqWords.size <= targetWords.size) reqWords to targetWords else targetWords to reqWords
    if (shorter.isNotEmpty() && longer.containsAll(shorter)) {
      val ratio = shorter.size.toDouble() / longer.size.toDouble()
      if (shorter.size >= 2 && ratio >= 0.65) {
        return true
      }
    }
    return false
  }

  if (matches(normReqTitle, normCanvasTitle)) return true

  if (!normReqAlbum.isNullOrBlank()) {
    if (matches(normReqAlbum, normCanvasAlbum)) return true
    if (matches(normReqAlbum, normCanvasTitle)) return true
  }

  return false
}
