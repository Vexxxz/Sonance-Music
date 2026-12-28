package vex.sonance.app.ui.screens.home

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import vex.sonance.app.R
import vex.sonance.app.spotify.SpotifyCuratedPlaylist
import vex.sonance.app.spotify.models.SpotifyHomeFeedItem
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.menu.YouTubeAlbumMenu
import vex.sonance.app.ui.menu.YouTubeArtistMenu
import vex.sonance.app.ui.menu.YouTubePlaylistMenu
import vex.sonance.app.ui.menu.YouTubeSongMenu
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.resolveStageCardSurface
import vex.sonance.app.ui.theme.stageCardSurface
import vex.sonance.app.ui.utils.resize
import vex.sonance.app.viewmodels.DailyDiscoverItem
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.YTItem

internal val HomeGenreKeyHeight = 36.dp

/**
 * Compact split editorial spotlight card: pairs album cover, active indicator, and direct play
 * control without occupying the entire initial mobile viewport.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun EditorialSpotlightCard(
  song: SongItem,
  isPlaying: Boolean,
  isCurrentTrack: Boolean,
  onPlayClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberHomeReducedMotion()
  val haptics = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val pressScale by
    animateFloatAsState(
      targetValue =
        when {
          isPressed -> 0.98f
          isHovered -> 1.008f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "spotlightScale",
    )

  val surfaceSpec =
    resolveStageCardSurface(
      colors = colors,
      isActive = isCurrentTrack,
      isHovered = isHovered,
      isFocused = isFocused,
    )
  val bgColor by
    animateColorAsState(
      targetValue = surfaceSpec.containerColor,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "spotlightBg",
    )
  val borderColor by
    animateColorAsState(
      targetValue = surfaceSpec.borderColor,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "spotlightBorder",
    )

  BoxWithConstraints(
    modifier = modifier.fillMaxWidth().padding(horizontal = SonanceStageTokens.spacing.screenHorizontal)
  ) {
    val isUltraCompact = maxWidth < 330.dp
    val cardHeight = if (isUltraCompact) 98.dp else 108.dp
    val thumbSize = if (isUltraCompact) 76.dp else 86.dp

    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(cardHeight)
          .graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
          }
          .then(
            if (isFocused) {
              Modifier.border(2.dp, colors.accent, SonanceStageTokens.shapes.sleeve).padding(2.dp)
            } else {
              Modifier
            }
          )
          .stageCardSurface(
            spec =
              surfaceSpec.copy(
                borderWidth =
                  if (isCurrentTrack && surfaceSpec.borderWidth > 0.dp) 1.4.dp
                  else surfaceSpec.borderWidth
              ),
            shape = SonanceStageTokens.shapes.sleeve,
            animatedBg = bgColor,
            animatedBorderColor = borderColor,
          )
          .hoverable(interactionSource)
          .focusable(interactionSource = interactionSource)
          .onPreviewKeyEvent { keyEvent ->
            if (
              keyEvent.type == KeyEventType.KeyUp &&
                (keyEvent.key == Key.Enter || keyEvent.key == Key.Spacebar)
            ) {
              onPlayClick()
              true
            } else {
              false
            }
          }
          .combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = {
              haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onPlayClick()
            },
            onLongClick = {
              haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              onLongClick()
            },
          )
          .semantics {
            contentDescription =
              "${song.title} oleh ${song.artists.joinToString(", ") { it.name }}. Ketuk untuk putar."
          }
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize().padding(10.dp),
      ) {
        AsyncImage(
          model =
            ImageRequest.Builder(LocalContext.current)
              .data(song.thumbnail.resize(544, 544))
              .crossfade(!reducedMotion)
              .build(),
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier =
            Modifier
              .size(thumbSize)
              .clip(SonanceStageTokens.shapes.control)
              .background(colors.tray),
        )

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.animateContentSize(SonanceStageTokens.motion.springSnappy(reducedMotion)),
          ) {
            if (isCurrentTrack && isPlaying) {
              Icon(
                painter = painterResource(R.drawable.graphic_eq),
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(12.dp),
              )
            }
            Text(
              text = if (isCurrentTrack && isPlaying) "SEDANG DIPUTAR" else "SOROTAN",
              style = SonanceStageTokens.type.microTag,
              color = if (isCurrentTrack) colors.accent else colors.inkSecondary,
            )
          }

          Text(
            text = song.title,
            style = SonanceStageTokens.type.sectionTitle,
            color = colors.inkPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )

          Text(
            text = song.artists.joinToString(", ") { it.name }.ifBlank { "Sonance Mix" },
            style = SonanceStageTokens.type.caption,
            color = colors.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        val playButtonCorner by
          animateDpAsState(
            targetValue = if (isCurrentTrack && isPlaying) 11.dp else 19.dp,
            animationSpec = SonanceStageTokens.motion.springExpressive(reducedMotion),
            label = "spotlightPlayCorner",
          )
        StageKeyButton(
          contentDescription = if (isCurrentTrack && isPlaying) "Jeda lagu" else "Putar lagu",
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onPlayClick()
          },
          size = 38.dp,
          selected = true,
          shape = RoundedCornerShape(playButtonCorner),
        ) {
          AnimatedContent(
            targetState = isCurrentTrack && isPlaying,
            transitionSpec = {
              if (reducedMotion) EnterTransition.None togetherWith ExitTransition.None
              else (scaleIn(
                animationSpec = SonanceStageTokens.motion.springExpressive(false),
                initialScale = 0.68f,
              ) + fadeIn(SonanceStageTokens.motion.spec(140, false))) togetherWith
                (scaleOut(targetScale = 0.68f) + fadeOut(SonanceStageTokens.motion.spec(100, false)))
            },
            label = "spotlightPlayIcon",
          ) { playing ->
            Icon(
              painter = painterResource(if (playing) R.drawable.pause else R.drawable.play),
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomeCompactTrackStrip(
  title: String,
  subtitle: String,
  thumbnailUrl: String?,
  isActive: Boolean,
  isPlaying: Boolean,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberHomeReducedMotion()
  val haptics = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()

  val stripScale by
    animateFloatAsState(
      targetValue =
        when {
          isPressed -> 0.965f
          isHovered -> 1.015f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.springExpressive(reducedMotion),
      label = "compactStripScale",
    )
  val stripSurfaceSpec =
    resolveStageCardSurface(
      colors = colors,
      isActive = isActive,
      isHovered = isHovered,
    )
  val stripBg by
    animateColorAsState(
      targetValue = stripSurfaceSpec.containerColor,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
      label = "compactStripBg",
    )
  val stripBorder by
    animateColorAsState(
      targetValue = stripSurfaceSpec.borderColor,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
      label = "compactStripBorder",
    )

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier =
      modifier
        .height(52.dp)
        .graphicsLayer {
          scaleX = stripScale
          scaleY = stripScale
        }
        .stageCardSurface(
          spec =
            stripSurfaceSpec.copy(
              borderWidth =
                if (isActive && stripSurfaceSpec.borderWidth > 0.dp) 1.3.dp
                else stripSurfaceSpec.borderWidth
            ),
          shape = SonanceStageTokens.shapes.control,
          animatedBg = stripBg,
          animatedBorderColor = stripBorder,
        )
        .hoverable(interactionSource)
        .combinedClickable(
          interactionSource = interactionSource,
          indication = null,
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
          },
          onLongClick = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onLongClick()
          },
        )
        .padding(horizontal = 7.dp, vertical = 5.dp),
  ) {
    Box(
      modifier =
        Modifier.size(40.dp)
          .clip(SonanceStageTokens.shapes.tag)
          .background(colors.tray),
      contentAlignment = Alignment.Center,
    ) {
      AsyncImage(
        model =
          ImageRequest.Builder(LocalContext.current)
            .data(thumbnailUrl?.resize(200, 200))
            .crossfade(!reducedMotion)
            .build(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    }

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
      Text(
        text = title,
        style = SonanceStageTokens.type.labelStrong,
        color = if (isActive) colors.accent else colors.inkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (subtitle.isNotBlank()) {
        Text(
          text = subtitle,
          style = SonanceStageTokens.type.caption,
          color = colors.inkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    AnimatedContent(
      targetState = isActive && isPlaying,
      transitionSpec = {
        if (reducedMotion) EnterTransition.None togetherWith ExitTransition.None
        else (scaleIn(
          animationSpec = SonanceStageTokens.motion.springExpressive(false),
          initialScale = 0.7f,
        ) + fadeIn(SonanceStageTokens.motion.spec(130, false))) togetherWith
          (scaleOut(targetScale = 0.7f) + fadeOut(SonanceStageTokens.motion.spec(100, false)))
      },
      label = "compactStripPlayIcon",
    ) { activePlaying ->
      Icon(
        painter = painterResource(if (activePlaying) R.drawable.pause else R.drawable.play),
        contentDescription = null,
        tint = if (isActive) colors.accent else colors.inkMuted,
        modifier = Modifier.size(16.dp),
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomeDailyDiscoverCard(
  dailyDiscover: DailyDiscoverItem,
  onClick: () -> Unit,
  navController: NavController,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val menuState = LocalMenuState.current
  val coroutineScope = rememberCoroutineScope()
  val haptics = LocalHapticFeedback.current
  val reducedMotion = rememberHomeReducedMotion()
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue =
        when {
          isPressed -> 0.965f
          isHovered -> 1.02f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "dailyDiscoverScale",
    )

  val openMenu = {
    menuState.show {
      when (val item = dailyDiscover.recommendation) {
        is SongItem -> YouTubeSongMenu(song = item, navController = navController, onDismiss = menuState::dismiss)
        is AlbumItem -> YouTubeAlbumMenu(albumItem = item, navController = navController, onDismiss = menuState::dismiss)
        is PlaylistItem -> YouTubePlaylistMenu(playlist = item, coroutineScope = coroutineScope, onDismiss = menuState::dismiss)
        is ArtistItem -> YouTubeArtistMenu(artist = item, onDismiss = menuState::dismiss)
      }
    }
  }

  Column(
    modifier =
      modifier
        .width(154.dp)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .then(
          if (isFocused) {
            Modifier.border(2.dp, colors.accent, SonanceStageTokens.shapes.sleeve).padding(2.dp)
          } else {
            Modifier
          }
        )
        .stageCardSurface(
          spec =
            resolveStageCardSurface(
              colors = colors,
              isHovered = isHovered,
              isFocused = isFocused,
            ),
          shape = SonanceStageTokens.shapes.sleeve,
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
        .combinedClickable(
          interactionSource = interactionSource,
          indication = null,
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
          },
          onLongClick = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            openMenu()
          },
        )
        .padding(8.dp),
    verticalArrangement = Arrangement.spacedBy(7.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier
          .clip(SonanceStageTokens.shapes.tag)
          .background(colors.tray)
          .border(1.dp, colors.border, SonanceStageTokens.shapes.tag)
          .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
      Text(
        text = "Dari ${dailyDiscover.seed.song.title}",
        style = SonanceStageTokens.type.caption,
        color = colors.inkSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .aspectRatio(1f)
          .clip(SonanceStageTokens.shapes.sleeveMirror)
          .background(colors.tray)
    ) {
      AsyncImage(
        model =
          ImageRequest.Builder(LocalContext.current)
            .data(dailyDiscover.recommendation.thumbnail?.resize(544, 544))
            .crossfade(!reducedMotion)
            .build(),
        contentDescription = dailyDiscover.recommendation.title,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = dailyDiscover.recommendation.title,
        style = SonanceStageTokens.type.labelStrong,
        color = colors.inkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      val subtitle =
        when (val item = dailyDiscover.recommendation) {
          is SongItem -> item.artists.joinToString(", ") { it.name }
          is AlbumItem -> item.artists?.joinToString(", ") { it.name }.orEmpty()
          is PlaylistItem -> item.author?.name.orEmpty()
          is ArtistItem -> stringResource(R.string.artists)
        }
      if (subtitle.isNotBlank()) {
        Text(
          text = subtitle,
          style = SonanceStageTokens.type.caption,
          color = colors.inkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SpotifyCuratedPlaylistItem(
  playlist: SpotifyCuratedPlaylist,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  tileWidth: Dp = 148.dp,
  tileAspectRatio: Float = 0.80f,
) {
  val colors = SonanceStageTokens.colors
  val haptics = LocalHapticFeedback.current
  val reducedMotion = rememberHomeReducedMotion()
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue =
        when {
          isPressed -> 0.965f
          isHovered -> 1.02f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "spotifyCuratedScale",
    )

  Box(
    modifier =
      modifier
        .width(tileWidth)
        .aspectRatio(tileAspectRatio)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .then(
          if (isFocused) {
            Modifier.border(2.dp, colors.accent, SonanceStageTokens.shapes.sleeve).padding(2.dp)
          } else {
            Modifier
          }
        )
        .clip(SonanceStageTokens.shapes.sleeve)
        .background(colors.tray)
        .border(
          1.dp,
          if (isHovered) colors.borderStrong else colors.border,
          SonanceStageTokens.shapes.sleeve,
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
        .combinedClickable(
          interactionSource = interactionSource,
          indication = null,
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
          },
        )
  ) {
    AsyncImage(
      model =
        ImageRequest.Builder(LocalContext.current)
          .data(playlist.coverUrl)
          .crossfade(!reducedMotion)
          .build(),
      contentDescription = playlist.title,
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize(),
    )

    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              0.0f to Color.Transparent,
              0.40f to Color.Transparent,
              0.72f to Color(0x9A080A0E),
              1.0f to Color(0xE8080A0E),
            )
          )
    )

    if (playlist.isRanked) {
      Text(
        text = "CHART",
        style = SonanceStageTokens.type.microTag,
        color = colors.onAccent,
        modifier =
          Modifier
            .align(Alignment.TopStart)
            .padding(9.dp)
            .clip(SonanceStageTokens.shapes.tag)
            .background(colors.accent)
            .padding(horizontal = 6.dp, vertical = 2.dp),
      )
    }

    Column(
      modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = playlist.title,
        style = SonanceStageTokens.type.labelStrong.copy(fontWeight = FontWeight.SemiBold),
        color = Color.White,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      if (playlist.subtitle.isNotBlank()) {
        Text(
          text = playlist.subtitle,
          style = SonanceStageTokens.type.caption.copy(fontWeight = FontWeight.Normal),
          color = Color.White.copy(alpha = 0.74f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun EditorialOverlayYTItemCard(
  item: YTItem,
  isActive: Boolean,
  isPlaying: Boolean,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier,
  tileWidth: Dp? = null,
  tileAspectRatio: Float? = null,
) {
  val colors = SonanceStageTokens.colors
  val haptics = LocalHapticFeedback.current
  val reducedMotion = rememberHomeReducedMotion()
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue =
        when {
          isPressed -> 0.965f
          isHovered -> 1.02f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "editorialYTScale",
    )

  val isArtist = item is ArtistItem
  val isPlaylist = item is PlaylistItem
  val cardWidth =
    tileWidth
      ?: when {
        isArtist -> 124.dp
        isPlaylist -> 144.dp
        else -> 138.dp
      }
  val aspectRatio =
    tileAspectRatio
      ?: when {
        isArtist -> 0.78f
        isPlaylist -> 0.84f
        else -> 1f
      }
  val subtitle =
    when (item) {
      is SongItem -> item.artists.joinToString(", ") { it.name }
      is AlbumItem -> item.artists?.joinToString(", ") { it.name }.orEmpty()
      is PlaylistItem -> item.author?.name.orEmpty()
      is ArtistItem -> ""
    }

  Box(
    modifier =
      modifier
        .width(cardWidth)
        .aspectRatio(aspectRatio)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .then(
          if (isFocused) {
            Modifier.border(2.dp, colors.accent, SonanceStageTokens.shapes.sleeve).padding(2.dp)
          } else {
            Modifier
          }
        )
        .clip(SonanceStageTokens.shapes.sleeve)
        .background(colors.tray)
        .border(
          width = if (isActive) 1.6.dp else 1.dp,
          color =
            when {
              isActive -> colors.accent
              isHovered -> colors.borderStrong
              else -> colors.border
            },
          shape = SonanceStageTokens.shapes.sleeve,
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
        .combinedClickable(
          interactionSource = interactionSource,
          indication = null,
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
          },
          onLongClick = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onLongClick()
          },
        )
  ) {
    AsyncImage(
      model =
        ImageRequest.Builder(LocalContext.current)
          .data(item.thumbnail?.resize(544, 544))
          .crossfade(!reducedMotion)
          .build(),
      contentDescription = item.title,
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize(),
    )

    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              0.0f to Color.Transparent,
              if (isArtist) 0.50f to Color.Transparent else 0.36f to Color.Transparent,
              0.74f to Color(0x88080A0E),
              1.0f to Color(0xDF080A0E),
            )
          )
    )

    if (isActive && isPlaying) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier =
          Modifier
            .align(Alignment.TopStart)
            .padding(8.dp)
            .clip(SonanceStageTokens.shapes.tag)
            .background(colors.accent)
            .padding(horizontal = 6.dp, vertical = 2.dp),
      ) {
        Icon(
          painter = painterResource(R.drawable.graphic_eq),
          contentDescription = null,
          tint = colors.onAccent,
          modifier = Modifier.size(11.dp),
        )
        Text(
          text = "DIPUTAR",
          style = SonanceStageTokens.type.microTag,
          color = colors.onAccent,
        )
      }
    } else if (item is SongItem) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier
            .align(Alignment.TopEnd)
            .padding(8.dp)
            .size(26.dp)
            .clip(CircleShape)
            .background(Color(0x8A080A0E)),
      ) {
        Icon(
          painter = painterResource(R.drawable.play),
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(13.dp),
        )
      }
    } else if (isPlaylist) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier
            .align(Alignment.TopEnd)
            .padding(8.dp)
            .size(24.dp)
            .clip(CircleShape)
            .background(Color(0x8A080A0E)),
      ) {
        Icon(
          painter = painterResource(R.drawable.queue_music),
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(13.dp),
        )
      }
    }

    Column(
      modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
      Text(
        text = item.title,
        style = SonanceStageTokens.type.labelStrong.copy(fontWeight = FontWeight.SemiBold),
        color = if (isActive) colors.accent else Color.White,
        maxLines = if (isArtist || isPlaylist) 2 else 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (subtitle.isNotBlank()) {
        Text(
          text = subtitle,
          style = SonanceStageTokens.type.caption.copy(fontWeight = FontWeight.Normal),
          color = Color.White.copy(alpha = 0.74f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun StageShelfModuleTile(
  title: String,
  subtitle: String,
  tileWidth: Dp,
  aspectRatio: Float,
  isActive: Boolean,
  statusTag: String?,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier,
  thumbnail: @Composable BoxScope.() -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberHomeReducedMotion()
  val haptics = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue =
        when {
          isPressed -> 0.965f
          isHovered -> 1.02f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "shelfTileScale",
    )

  val surfaceSpec =
    resolveStageCardSurface(
      colors = colors,
      isActive = isActive,
      isHovered = isHovered,
      isFocused = isFocused,
    )

  Column(
    modifier =
      modifier
        .width(tileWidth)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .then(
          if (isFocused) {
            Modifier.border(2.dp, colors.accent, SonanceStageTokens.shapes.sleeve).padding(2.dp)
          } else {
            Modifier
          }
        )
        .stageCardSurface(
          spec =
            surfaceSpec.copy(
              borderWidth =
                if (isActive && surfaceSpec.borderWidth > 0.dp) 1.5.dp
                else surfaceSpec.borderWidth
            ),
          shape = SonanceStageTokens.shapes.sleeve,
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
        .combinedClickable(
          interactionSource = interactionSource,
          indication = null,
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
          },
          onLongClick = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onLongClick()
          },
        )
        .padding(8.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .aspectRatio(aspectRatio)
    ) {
      thumbnail()
      if (!statusTag.isNullOrBlank()) {
        Text(
          text = statusTag,
          style = SonanceStageTokens.type.microTag,
          color = colors.onAccent,
          modifier =
            Modifier
              .align(Alignment.TopStart)
              .padding(6.dp)
              .clip(SonanceStageTokens.shapes.tag)
              .background(colors.accent)
              .padding(horizontal = 6.dp, vertical = 2.dp),
        )
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = SonanceStageTokens.type.labelStrong.copy(fontWeight = FontWeight.Medium),
        color = if (isActive) colors.accent else colors.inkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (subtitle.isNotBlank()) {
        Text(
          text = subtitle,
          style = SonanceStageTokens.type.caption.copy(fontWeight = FontWeight.Normal),
          color = colors.inkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
internal fun StageGenreIndexKey(
  title: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberHomeReducedMotion()
  val haptics = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue =
        when {
          isPressed -> 0.96f
          isHovered -> 1.02f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "genreKeyScale",
    )

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier =
      modifier
        .height(HomeGenreKeyHeight)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .then(
          if (isFocused) {
            Modifier.border(2.dp, colors.accent, SonanceStageTokens.shapes.control).padding(2.dp)
          } else {
            Modifier
          }
        )
        .stageCardSurface(
          spec =
            resolveStageCardSurface(
              colors = colors,
              isHovered = isHovered || isPressed,
              isFocused = isFocused,
            ),
          shape = SonanceStageTokens.shapes.control,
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
        .combinedClickable(
          interactionSource = interactionSource,
          indication = null,
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
          },
        )
        .padding(horizontal = 12.dp),
  ) {
    Box(
      modifier =
        Modifier
          .width(4.dp)
          .height(18.dp)
          .clip(SonanceStageTokens.shapes.tag)
          .background(if (isHovered || isPressed) colors.accent else colors.secondary)
    )
    Text(
      text = title,
      style = SonanceStageTokens.type.labelStrong,
      color = colors.inkPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

internal fun spotifyPlaylistRoute(playlist: SpotifyCuratedPlaylist): String =
  "spotify_playlist/${playlist.id}?title=${Uri.encode(playlist.title)}&cover=${Uri.encode(playlist.coverUrl)}"

@Composable
internal fun DynamicBentoSpotifyCluster(
  leadItem: SpotifyHomeFeedItem,
  sideItems: List<SpotifyHomeFeedItem>,
  onItemClick: (SpotifyHomeFeedItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    modifier =
      modifier
        .fillMaxWidth()
        .height(206.dp)
        .padding(horizontal = SonanceStageTokens.spacing.screenHorizontal),
  ) {
    SpotifyHomeFeedCard(
      item = leadItem,
      onClick = { onItemClick(leadItem) },
      modifier = Modifier.weight(1.08f).fillMaxSize(),
    )

    if (sideItems.isNotEmpty()) {
      Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.weight(1f).fillMaxSize(),
      ) {
        sideItems.take(2).forEach { sideItem ->
          SpotifyCompactClusterTile(
            item = sideItem,
            onClick = { onItemClick(sideItem) },
            modifier = Modifier.fillMaxWidth().weight(1f),
          )
        }
        if (sideItems.size == 1) {
          Spacer(modifier = Modifier.weight(1f))
        }
      }
    }
  }
}

@Composable
internal fun SpotifyHomeFeedCard(
  item: SpotifyHomeFeedItem,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val haptics = LocalHapticFeedback.current
  val reducedMotion = rememberHomeReducedMotion()
  val (title, subtitle, imageUrl) = spotifyHomeItemDisplay(item)
  val tintHex = (item as? SpotifyHomeFeedItem.Playlist)?.extractedColorHex
  val tintColor =
    remember(tintHex) {
      tintHex?.let { hex ->
        runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()
      }
    }

  Box(
    modifier =
      modifier
        .clip(SonanceStageTokens.shapes.sleeve)
        .background(tintColor?.copy(alpha = 0.25f) ?: colors.tray)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.sleeve)
        .combinedClickable(
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
          }
        )
  ) {
    AsyncImage(
      model =
        ImageRequest.Builder(LocalContext.current)
          .data(imageUrl)
          .crossfade(!reducedMotion)
          .build(),
      contentDescription = title,
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize(),
    )

    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              0.0f to Color.Transparent,
              0.38f to Color.Transparent,
              0.72f to Color(0x94080A0E),
              1.0f to Color(0xE6080A0E),
            )
          )
    )

    Column(
      modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = title,
        style = SonanceStageTokens.type.labelStrong.copy(fontWeight = FontWeight.SemiBold),
        color = Color.White,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      if (subtitle.isNotBlank()) {
        Text(
          text = subtitle,
          style = SonanceStageTokens.type.caption,
          color = Color.White.copy(alpha = 0.76f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun SpotifyCompactClusterTile(
  item: SpotifyHomeFeedItem,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val haptics = LocalHapticFeedback.current
  val reducedMotion = rememberHomeReducedMotion()
  val (title, subtitle, imageUrl) = spotifyHomeItemDisplay(item)
  val surfaceSpec = resolveStageCardSurface(colors = colors)

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    modifier =
      modifier
        .stageCardSurface(spec = surfaceSpec, shape = SonanceStageTokens.shapes.sleeveMirror)
        .combinedClickable(
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
          }
        )
        .padding(8.dp),
  ) {
    AsyncImage(
      model =
        ImageRequest.Builder(LocalContext.current)
          .data(imageUrl)
          .crossfade(!reducedMotion)
          .build(),
      contentDescription = title,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.size(64.dp)
          .clip(
            if (item is SpotifyHomeFeedItem.Artist) CircleShape
            else SonanceStageTokens.shapes.control
          )
          .background(colors.tray),
    )

    Column(
      verticalArrangement = Arrangement.spacedBy(2.dp),
      modifier = Modifier.weight(1f),
    ) {
      Text(
        text = title,
        style = SonanceStageTokens.type.labelStrong,
        color = colors.inkPrimary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      if (subtitle.isNotBlank()) {
        Text(
          text = subtitle,
          style = SonanceStageTokens.type.caption,
          color = colors.inkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

private fun spotifyHomeItemDisplay(item: SpotifyHomeFeedItem): Triple<String, String, String?> =
  when (item) {
    is SpotifyHomeFeedItem.Playlist ->
      Triple(
        item.name,
        item.description?.takeIf { it.isNotBlank() }
          ?: item.ownerName?.takeIf { it.isNotBlank() }
          ?: "Playlist",
        item.imageUrl,
      )
    is SpotifyHomeFeedItem.Album ->
      Triple(
        item.name,
        item.artists.joinToString(", ") { it.name }.ifBlank { "Album" },
        item.imageUrl,
      )
    is SpotifyHomeFeedItem.Artist -> Triple(item.name, "Artis", item.imageUrl)
  }
