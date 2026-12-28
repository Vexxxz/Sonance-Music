package vex.sonance.app.ui.screens.search

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import vex.sonance.app.R
import vex.sonance.app.ui.component.PlayingIndicator
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.StageSurfaceRow
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.rememberStageReducedMotion
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.YTItem

@Composable
fun SonanceTopResultCard(
  item: YTItem,
  isActive: Boolean,
  isPlaying: Boolean,
  onPlayClick: () -> Unit,
  onCardClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val interactionSource = remember(item.id) { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue =
        when {
          isPressed -> 0.975f
          isHovered -> 1.01f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "topResultScale",
    )

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Column(modifier = Modifier.padding(horizontal = 2.dp)) {
      Text(
        text = "SOROTAN UTAMA",
        style = SonanceStageTokens.type.microTag,
        color = colors.accent,
      )
      Text(
        text = "Hasil Teratas",
        style = SonanceStageTokens.type.sectionTitle,
        color = colors.inkPrimary,
      )
    }

    Box(modifier = Modifier.fillMaxWidth()) {
      Box(
        modifier =
          Modifier
            .matchParentSize()
            .offset(x = 5.dp, y = 5.dp)
            .graphicsLayer {
              if (!reducedMotion) {
                rotationZ = -1.1f
              }
            }
            .clip(SonanceStageTokens.shapes.stageHero)
            .background(colors.accent.copy(alpha = if (isActive) 0.20f else 0.08f))
            .border(
              1.dp,
              colors.accent.copy(alpha = if (isActive) 0.42f else 0.16f),
              SonanceStageTokens.shapes.stageHero,
            )
      )

      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .graphicsLayer {
              scaleX = scale
              scaleY = scale
            }
            .then(
              if (isFocused) {
                Modifier
                  .border(2.dp, colors.accent, SonanceStageTokens.shapes.stageHero)
                  .padding(2.dp)
              } else {
                Modifier
              }
            )
            .clip(SonanceStageTokens.shapes.stageHero)
            .background(colors.sleeve, SonanceStageTokens.shapes.stageHero)
            .border(
              1.dp,
              if (isActive || isHovered) colors.accent.copy(alpha = 0.65f) else colors.borderStrong,
              SonanceStageTokens.shapes.stageHero,
            )
            .hoverable(interactionSource = interactionSource)
            .focusable(interactionSource = interactionSource)
            .onPreviewKeyEvent { keyEvent ->
              if (
                keyEvent.type == KeyEventType.KeyUp &&
                  (keyEvent.key == Key.Enter || keyEvent.key == Key.Spacebar)
              ) {
                onCardClick()
                true
              } else {
                false
              }
            }
            .clickable(
              interactionSource = interactionSource,
              indication = null,
              role = Role.Button,
              onClick = onCardClick,
            )
            .padding(16.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          when (item) {
            is ArtistItem ->
              TopResultCardContent(
                thumbnailUrl = item.thumbnail,
                isArtistAvatar = true,
                showPlayingOverlay = false,
                badgeLabel = "Artis",
                title = item.title,
                highlightTitle = false,
                subtitle = "Buka profil artis",
                actionIconRes = R.drawable.arrow_forward,
                actionDescription = "Buka",
                isPrimaryAction = false,
                onActionClick = onPlayClick,
              )
            is SongItem ->
              TopResultCardContent(
                thumbnailUrl = item.thumbnail,
                isArtistAvatar = false,
                showPlayingOverlay = isActive && isPlaying,
                badgeLabel = "Lagu",
                title = item.title,
                highlightTitle = isActive,
                subtitle = item.artists.joinToString { it.name },
                actionIconRes = if (isActive && isPlaying) R.drawable.pause else R.drawable.play,
                actionDescription = if (isActive && isPlaying) "Jeda" else "Putar",
                isPrimaryAction = true,
                onActionClick = onPlayClick,
              )
            is AlbumItem ->
              TopResultCardContent(
                thumbnailUrl = item.thumbnail,
                isArtistAvatar = false,
                showPlayingOverlay = false,
                badgeLabel = "Album",
                title = item.title,
                highlightTitle = false,
                subtitle =
                  item.artists?.joinToString { it.name } ?: item.year?.toString() ?: "Buka album",
                actionIconRes = R.drawable.arrow_forward,
                actionDescription = "Buka",
                isPrimaryAction = false,
                onActionClick = onPlayClick,
              )
            is PlaylistItem ->
              TopResultCardContent(
                thumbnailUrl = item.thumbnail,
                isArtistAvatar = false,
                showPlayingOverlay = false,
                badgeLabel = "Playlist",
                title = item.title,
                highlightTitle = false,
                subtitle = item.author?.name ?: "Playlist Pilihan",
                actionIconRes = R.drawable.arrow_forward,
                actionDescription = "Buka",
                isPrimaryAction = false,
                onActionClick = onPlayClick,
              )
            else -> Unit
          }
        }
      }
    }
  }
}

@Composable
private fun RowScope.TopResultCardContent(
  thumbnailUrl: String?,
  isArtistAvatar: Boolean,
  showPlayingOverlay: Boolean,
  badgeLabel: String,
  title: String,
  highlightTitle: Boolean,
  subtitle: String,
  @DrawableRes actionIconRes: Int,
  actionDescription: String,
  isPrimaryAction: Boolean,
  onActionClick: () -> Unit,
) {
  val colors = SonanceStageTokens.colors
  val thumbShape = if (isArtistAvatar) CircleShape else SonanceStageTokens.shapes.sleeve

  Box(modifier = Modifier.size(74.dp)) {
    AsyncImage(
      model = thumbnailUrl,
      contentDescription = title,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier
          .fillMaxSize()
          .clip(thumbShape)
          .border(1.dp, colors.borderStrong, thumbShape),
    )
    if (showPlayingOverlay) {
      Box(
        modifier = Modifier.fillMaxSize().clip(thumbShape).background(Color.Black.copy(alpha = 0.45f)),
        contentAlignment = Alignment.Center,
      ) {
        PlayingIndicator(
          color = colors.accent,
          modifier = Modifier.size(20.dp),
          bars = 3,
          barWidth = 3.dp,
        )
      }
    }
  }

  Column(
    modifier = Modifier.weight(1f),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Surface(
      shape = SonanceStageTokens.shapes.tag,
      color = colors.accent.copy(alpha = 0.16f),
    ) {
      Text(
        text = badgeLabel.uppercase(),
        style = SonanceStageTokens.type.microTag,
        color = colors.accent,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
      )
    }
    Text(
      text = title,
      style = SonanceStageTokens.type.sectionTitle,
      color = if (highlightTitle) colors.accent else colors.inkPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = subtitle,
      style = SonanceStageTokens.type.caption,
      color = colors.inkSecondary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }

  StageKeyButton(
    contentDescription = actionDescription,
    onClick = onActionClick,
    size = 46.dp,
    shape = CircleShape,
    selected = isPrimaryAction,
    containerColor = if (isPrimaryAction) colors.accent else colors.elevated,
    contentColor = if (isPrimaryAction) colors.onAccent else colors.accent,
  ) {
    Icon(
      painter = painterResource(actionIconRes),
      contentDescription = null,
      modifier = Modifier.size(20.dp),
    )
  }
}

@Composable
fun SonanceSearchResultSongItem(
  song: SongItem,
  index: Int,
  isActive: Boolean,
  isPlaying: Boolean,
  onClick: () -> Unit,
  onMoreClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors

  StageSurfaceRow(
    onClick = onClick,
    selected = isActive,
    modifier = modifier,
    shape = SonanceStageTokens.shapes.row,
  ) {
    Text(
      text = "%02d".format(index),
      style = SonanceStageTokens.type.numericTabular,
      color = if (isActive) colors.accent else colors.inkMuted,
      modifier = Modifier.width(24.dp),
    )

    Box(
      modifier = Modifier.size(46.dp).clip(SonanceStageTokens.shapes.control),
      contentAlignment = Alignment.Center,
    ) {
      AsyncImage(
        model = song.thumbnail,
        contentDescription = song.title,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      if (isActive && isPlaying) {
        Box(
          modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)),
          contentAlignment = Alignment.Center,
        ) {
          PlayingIndicator(
            color = colors.accent,
            modifier = Modifier.size(16.dp),
            bars = 3,
            barWidth = 2.dp,
          )
        }
      }
    }

    Spacer(modifier = Modifier.width(12.dp))

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.Center,
    ) {
      Text(
        text = song.title,
        style = SonanceStageTokens.type.labelStrong,
        color = if (isActive) colors.accent else colors.inkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = formatSongSubtitle(song),
        style = SonanceStageTokens.type.caption,
        color = colors.inkSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    IconButton(onClick = onMoreClick) {
      Icon(
        painter = painterResource(R.drawable.more_vert),
        contentDescription = "Opsi lagu",
        tint = colors.inkSecondary,
      )
    }
  }
}

private fun formatSongSubtitle(song: SongItem): String = buildString {
  append(song.artists.joinToString { it.name })
  val duration = song.duration
  if (duration != null && duration > 0) {
    append(" • %d:%02d".format(duration / 60, duration % 60))
  }
}

@Composable
fun SonanceSearchResultAlbumCard(
  album: AlbumItem,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  SearchResultMediaCard(
    thumbnailUrl = album.thumbnail,
    title = album.title,
    subtitle = album.artists?.joinToString { it.name } ?: album.year?.toString() ?: "Album",
    onClick = onClick,
    modifier = modifier,
  )
}

@Composable
fun SonanceSearchResultArtistCard(
  artist: ArtistItem,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val interactionSource = remember(artist.id) { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()
  val scale by
    animateFloatAsState(
      targetValue = if (isPressed) 0.94f else if (isHovered) 1.04f else 1f,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "artistCardScale",
    )

  Column(
    modifier =
      modifier
        .width(92.dp)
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
        .clip(SonanceStageTokens.shapes.control)
        .hoverable(interactionSource = interactionSource)
        .focusable(interactionSource = interactionSource)
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          role = Role.Button,
          onClick = onClick,
        )
        .padding(4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    AsyncImage(
      model = artist.thumbnail,
      contentDescription = artist.title,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier
          .size(76.dp)
          .clip(CircleShape)
          .border(1.2.dp, if (isHovered) colors.accent else colors.border, CircleShape),
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = artist.title,
      style = SonanceStageTokens.type.caption.copy(fontWeight = FontWeight.Bold),
      color = colors.inkPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = "Artis",
      style = SonanceStageTokens.type.microTag,
      color = colors.inkMuted,
    )
  }
}

@Composable
fun SonanceSearchResultPlaylistCard(
  playlist: PlaylistItem,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  SearchResultMediaCard(
    thumbnailUrl = playlist.thumbnail,
    title = playlist.title,
    subtitle = playlist.author?.name ?: "Playlist",
    onClick = onClick,
    modifier = modifier,
  )
}

@Composable
private fun SearchResultMediaCard(
  thumbnailUrl: String?,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberStageReducedMotion()
  val interactionSource = remember(title) { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()
  val scale by
    animateFloatAsState(
      targetValue = if (isPressed) 0.95f else if (isHovered) 1.03f else 1f,
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "mediaCardScale",
    )

  Column(
    modifier =
      modifier
        .width(128.dp)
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
        .hoverable(interactionSource = interactionSource)
        .focusable(interactionSource = interactionSource)
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          role = Role.Button,
          onClick = onClick,
        )
        .padding(3.dp)
  ) {
    AsyncImage(
      model = thumbnailUrl,
      contentDescription = title,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier
          .size(122.dp)
          .clip(SonanceStageTokens.shapes.sleeve)
          .border(1.dp, if (isHovered) colors.accent else colors.border, SonanceStageTokens.shapes.sleeve),
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = title,
      style = SonanceStageTokens.type.labelStrong,
      color = colors.inkPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = subtitle,
      style = SonanceStageTokens.type.caption,
      color = colors.inkSecondary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
fun SonanceSearchResultArtistRow(
  artist: ArtistItem,
  onClick: () -> Unit,
  onMoreClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  SearchResultMediaRow(
    thumbnailUrl = artist.thumbnail,
    title = artist.title,
    subtitle = "Artis",
    isCircularAvatar = true,
    onClick = onClick,
    onMoreClick = onMoreClick,
    modifier = modifier,
  )
}

@Composable
fun SonanceSearchResultAlbumRow(
  album: AlbumItem,
  onClick: () -> Unit,
  onMoreClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  SearchResultMediaRow(
    thumbnailUrl = album.thumbnail,
    title = album.title,
    subtitle = album.artists?.joinToString { it.name } ?: album.year?.toString() ?: "Album",
    isCircularAvatar = false,
    onClick = onClick,
    onMoreClick = onMoreClick,
    modifier = modifier,
  )
}

@Composable
fun SonanceSearchResultPlaylistRow(
  playlist: PlaylistItem,
  onClick: () -> Unit,
  onMoreClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  SearchResultMediaRow(
    thumbnailUrl = playlist.thumbnail,
    title = playlist.title,
    subtitle = playlist.author?.name ?: "Playlist",
    isCircularAvatar = false,
    onClick = onClick,
    onMoreClick = onMoreClick,
    modifier = modifier,
  )
}

@Composable
private fun SearchResultMediaRow(
  thumbnailUrl: String?,
  title: String,
  subtitle: String,
  isCircularAvatar: Boolean,
  onClick: () -> Unit,
  onMoreClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val thumbShape = if (isCircularAvatar) CircleShape else SonanceStageTokens.shapes.control

  StageSurfaceRow(
    onClick = onClick,
    modifier = modifier,
  ) {
    AsyncImage(
      model = thumbnailUrl,
      contentDescription = title,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier
          .size(50.dp)
          .clip(thumbShape)
          .border(1.dp, colors.border, thumbShape),
    )

    Spacer(modifier = Modifier.width(12.dp))

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.Center,
    ) {
      Text(
        text = title,
        style = SonanceStageTokens.type.labelStrong,
        color = colors.inkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = subtitle,
        style = SonanceStageTokens.type.caption,
        color = colors.inkSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    IconButton(onClick = onMoreClick) {
      Icon(
        painter = painterResource(R.drawable.more_vert),
        contentDescription = "Opsi",
        tint = colors.inkSecondary,
      )
    }
  }
}

@Composable
fun SonanceSearchSkeleton(modifier: Modifier = Modifier) {
  val colors = SonanceStageTokens.colors

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(108.dp)
          .clip(SonanceStageTokens.shapes.stageHero)
          .background(colors.sleeve.copy(alpha = 0.65f))
          .border(1.dp, colors.border, SonanceStageTokens.shapes.stageHero)
    )

    repeat(4) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(62.dp)
            .clip(SonanceStageTokens.shapes.row)
            .background(colors.sleeve.copy(alpha = 0.5f))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier =
            Modifier
              .size(44.dp)
              .clip(SonanceStageTokens.shapes.control)
              .background(colors.elevated)
        )
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Box(
            modifier =
              Modifier
                .fillMaxWidth(0.65f)
                .height(13.dp)
                .clip(SonanceStageTokens.shapes.tag)
                .background(colors.elevated)
          )
          Box(
            modifier =
              Modifier
                .fillMaxWidth(0.38f)
                .height(10.dp)
                .clip(SonanceStageTokens.shapes.tag)
                .background(colors.elevated.copy(alpha = 0.7f))
          )
        }
      }
    }
  }
}
