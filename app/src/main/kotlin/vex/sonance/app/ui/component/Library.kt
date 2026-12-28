package vex.sonance.app.ui.component

import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.offline.Download
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlinx.coroutines.CoroutineScope
import vex.sonance.app.LocalDownloadUtil
import vex.sonance.app.R
import vex.sonance.app.constants.LibraryViewType
import vex.sonance.app.db.entities.Album
import vex.sonance.app.db.entities.Artist
import vex.sonance.app.db.entities.Playlist
import vex.sonance.app.db.entities.Song
import vex.sonance.app.spotify.models.SpotifyPlaylist
import vex.sonance.app.ui.menu.AlbumMenu
import vex.sonance.app.ui.menu.ArtistMenu
import vex.sonance.app.ui.menu.PlaylistMenu
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.rememberStageReducedMotion
import vex.sonance.app.utils.joinByBullet
import vex.sonance.app.utils.makeTimeString

@Composable
internal fun rememberLibraryReducedMotion(): Boolean = rememberStageReducedMotion()

sealed interface UnifiedPlaylistItem {
  val id: String
  val name: String

  data class Local(val playlist: Playlist) : UnifiedPlaylistItem {
    override val id: String
      get() = "local_${playlist.id}"

    override val name: String
      get() = playlist.playlist.name
  }

  data class Spotify(val playlist: SpotifyPlaylist) : UnifiedPlaylistItem {
    override val id: String
      get() = "spotify_${playlist.id}"

    override val name: String
      get() = playlist.name
  }

  data object SpotifyLiked : UnifiedPlaylistItem {
    override val id: String
      get() = "spotify_liked"

    override val name: String
      get() = "Liked Songs"
  }
}

@Composable
internal fun StageLibraryKeycap(
  @DrawableRes iconRes: Int,
  contentDescription: String?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  size: Dp = 38.dp,
  iconSize: Dp = 18.dp,
  isPrimaryAccent: Boolean = false,
  isActive: Boolean = false,
  enabled: Boolean = true,
  disabledReason: String? = null,
) {
  val colors = SonanceStageTokens.colors
  StageKeyButton(
    contentDescription = contentDescription ?: "",
    onClick = onClick,
    modifier = modifier,
    size = size,
    selected = isPrimaryAccent || isActive,
    enabled = enabled,
    disabledReason = disabledReason,
    shape = SonanceStageTokens.shapes.control,
    containerColor = if (isPrimaryAccent || isActive) colors.accent else colors.sleeve,
    contentColor = if (isPrimaryAccent || isActive) colors.onAccent else colors.inkPrimary,
  ) {
    Icon(
      painter = painterResource(iconRes),
      contentDescription = null,
      modifier = Modifier.size(iconSize),
    )
  }
}

@Composable
fun LibraryViewToggleButton(
  viewType: LibraryViewType,
  onToggle: () -> Unit,
  modifier: Modifier = Modifier,
) {
  StageLibraryKeycap(
    iconRes = if (viewType == LibraryViewType.LIST) R.drawable.grid_view else R.drawable.list,
    contentDescription =
      stringResource(
        if (viewType == LibraryViewType.LIST) R.string.grid_cell_size else R.string.playlists
      ),
    onClick = onToggle,
    size = 36.dp,
    iconSize = 18.dp,
    modifier = modifier,
  )
}

@Composable
fun <T> LibrarySubFilterCapsules(
  options: List<Pair<T, String>>,
  selected: T,
  onSelect: (T) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberLibraryReducedMotion()
  val haptics = LocalHapticFeedback.current

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(
          horizontal = SonanceStageTokens.spacing.screenHorizontal,
          vertical = 6.dp,
        ),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    options.forEach { (option, label) ->
      val isSelected = option == selected
      val interactionSource = remember(option) { MutableInteractionSource() }
      val isPressed by interactionSource.collectIsPressedAsState()
      val isHovered by interactionSource.collectIsHoveredAsState()
      val isFocused by interactionSource.collectIsFocusedAsState()

      val scale by
        animateFloatAsState(
          targetValue =
            when {
              isPressed -> 0.94f
              isHovered -> 1.03f
              else -> 1f
            },
          animationSpec =
            SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
          label = "subFilterScale",
        )

      val bgColor by
        animateColorAsState(
          targetValue =
            when {
              isSelected -> colors.accent
              isHovered || isPressed -> colors.elevated
              else -> colors.sleeve
            },
          animationSpec =
            SonanceStageTokens.motion.spec(SonanceStageTokens.motion.stateMs, reducedMotion),
          label = "subFilterBg",
        )

      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.height(34.dp)
            .graphicsLayer {
              scaleX = scale
              scaleY = scale
            }
            .then(
              if (isFocused) {
                Modifier.border(2.dp, colors.accent, SonanceStageTokens.shapes.tag).padding(2.dp)
              } else {
                Modifier
              }
            )
            .clip(SonanceStageTokens.shapes.tag)
            .background(bgColor)
            .border(
              1.dp,
              if (isSelected) colors.accent else if (isHovered) colors.borderStrong else colors.border,
              SonanceStageTokens.shapes.tag,
            )
            .hoverable(interactionSource)
            .focusable(interactionSource = interactionSource)
            .onPreviewKeyEvent { keyEvent ->
              if (
                keyEvent.type == KeyEventType.KeyUp &&
                  (keyEvent.key == Key.Enter || keyEvent.key == Key.Spacebar)
              ) {
                onSelect(option)
                true
              } else {
                false
              }
            }
            .clickable(
              interactionSource = interactionSource,
              indication = null,
              role = Role.Tab,
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSelect(option)
              },
            )
            .padding(horizontal = 12.dp),
      ) {
        Text(
          text = label,
          style =
            SonanceStageTokens.type.caption.copy(
              fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            ),
          color = if (isSelected) colors.onAccent else colors.inkPrimary,
          maxLines = 1,
          softWrap = false,
        )
      }
    }
  }
}

@Composable
fun LibraryEmptyCard(
  @DrawableRes icon: Int,
  title: String,
  subtitle: String,
  modifier: Modifier = Modifier,
  accentColor: Color? = null,
) {
  val colors = SonanceStageTokens.colors
  val resolvedAccent = accentColor ?: colors.accent
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(
          horizontal = SonanceStageTokens.spacing.screenHorizontal,
          vertical = 18.dp,
        )
        .height(IntrinsicSize.Min)
        .clip(SonanceStageTokens.shapes.sleeve)
        .background(colors.sleeve)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.sleeve),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(18.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(46.dp)
            .clip(CircleShape)
            .background(colors.tray)
            .border(1.dp, colors.border, CircleShape),
      ) {
        Icon(
          painter = painterResource(icon),
          contentDescription = null,
          tint = resolvedAccent,
          modifier = Modifier.size(22.dp),
        )
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = title,
          style = SonanceStageTokens.type.sectionTitle,
          color = colors.inkPrimary,
        )
        if (subtitle.isNotBlank()) {
          Text(
            text = subtitle,
            style = SonanceStageTokens.type.body,
            color = colors.inkSecondary,
          )
        }
      }
    }
  }
}

@Composable
fun LibrarySongListItem(
  song: Song,
  isActive: Boolean,
  isPlaying: Boolean,
  inSelectMode: Boolean = false,
  isSelected: Boolean = false,
  onSelectionChange: (Boolean) -> Unit = {},
  showLikedIcon: Boolean = true,
  showDownloadIcon: Boolean = true,
  @Suppress("UNUSED_PARAMETER") showSize: Boolean = false,
  onClick: () -> Unit,
  onLongClick: () -> Unit = {},
  onOpenMenu: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val download by
    LocalDownloadUtil.current.getDownload(song.id).collectAsState(initial = null)
  val isDownloaded = download?.state == Download.STATE_COMPLETED

  StageLibraryRowCard(
    thumbnailUrl = song.thumbnailUrl,
    thumbnailShape = SonanceStageTokens.shapes.sleeveMirror,
    title = song.song.title,
    subtitle =
      joinByBullet(
        song.artists.joinToString(", ") { it.name },
        makeTimeString(song.song.duration * 1000L),
      ),
    isActive = isActive,
    isPlaying = isPlaying,
    inSelectMode = inSelectMode,
    isSelected = isSelected,
    onSelectionChange = onSelectionChange,
    badgeIcons = {
      if (showLikedIcon && song.song.liked) {
        Icon(
          painter = painterResource(R.drawable.favorite),
          contentDescription = null,
          tint = colors.accent,
          modifier = Modifier.size(15.dp),
        )
      }
      if (showDownloadIcon && isDownloaded) {
        Icon(
          painter = painterResource(R.drawable.offline),
          contentDescription = null,
          tint = colors.secondary,
          modifier = Modifier.size(15.dp),
        )
      }
    },
    onClick = onClick,
    onLongClick = onLongClick,
    onOpenMenu = onOpenMenu,
    modifier = modifier,
  )
}

@Composable
fun LibraryArtistListItem(
  navController: NavController,
  menuState: MenuState,
  coroutineScope: CoroutineScope,
  artist: Artist,
  modifier: Modifier = Modifier,
) {
  val openMenu = {
    menuState.show {
      ArtistMenu(
        originalArtist = artist,
        coroutineScope = coroutineScope,
        onDismiss = menuState::dismiss,
      )
    }
  }
  StageLibraryRowCard(
    thumbnailUrl = artist.artist.thumbnailUrl,
    thumbnailShape = CircleShape,
    title = artist.artist.name,
    subtitle = artistSubtitleText(artist),
    isActive = false,
    isPlaying = false,
    onClick = { navController.navigate("artist/${artist.id}") },
    onLongClick = openMenu,
    onOpenMenu = openMenu,
    modifier = modifier,
  )
}

@Composable
fun LibraryArtistGridItem(
  navController: NavController,
  menuState: MenuState,
  coroutineScope: CoroutineScope,
  artist: Artist,
  modifier: Modifier = Modifier,
) {
  val openMenu = {
    menuState.show {
      ArtistMenu(
        originalArtist = artist,
        coroutineScope = coroutineScope,
        onDismiss = menuState::dismiss,
      )
    }
  }
  StageLibraryGridCard(
    thumbnailUrl = artist.artist.thumbnailUrl,
    thumbnailShape = CircleShape,
    title = artist.artist.name,
    subtitle = artistSubtitleText(artist),
    isActive = false,
    isPlaying = false,
    onClick = { navController.navigate("artist/${artist.id}") },
    onLongClick = openMenu,
    modifier = modifier,
  )
}

@Composable
fun LibraryAlbumListItem(
  navController: NavController,
  menuState: MenuState,
  album: Album,
  isActive: Boolean,
  isPlaying: Boolean,
  modifier: Modifier = Modifier,
) {
  val openMenu = {
    menuState.show {
      AlbumMenu(
        originalAlbum = album,
        navController = navController,
        onDismiss = menuState::dismiss,
      )
    }
  }
  StageLibraryRowCard(
    thumbnailUrl = album.album.thumbnailUrl,
    thumbnailShape = SonanceStageTokens.shapes.sleeveMirror,
    title = album.album.title,
    subtitle =
      joinByBullet(
        album.artists.joinToString(", ") { it.name },
        pluralStringResource(R.plurals.n_song, album.album.songCount, album.album.songCount),
      ),
    isActive = isActive,
    isPlaying = isPlaying,
    onClick = { navController.navigate("album/${album.id}") },
    onLongClick = openMenu,
    onOpenMenu = openMenu,
    modifier = modifier,
  )
}

@Composable
fun LibraryAlbumGridItem(
  navController: NavController,
  menuState: MenuState,
  @Suppress("UNUSED_PARAMETER") coroutineScope: CoroutineScope,
  album: Album,
  isActive: Boolean,
  isPlaying: Boolean,
  modifier: Modifier = Modifier,
) {
  val openMenu = {
    menuState.show {
      AlbumMenu(
        originalAlbum = album,
        navController = navController,
        onDismiss = menuState::dismiss,
      )
    }
  }
  StageLibraryGridCard(
    thumbnailUrl = album.album.thumbnailUrl,
    thumbnailShape = SonanceStageTokens.shapes.sleeveMirror,
    title = album.album.title,
    subtitle =
      album.artists.joinToString(", ") { it.name }.ifBlank {
        pluralStringResource(R.plurals.n_song, album.album.songCount, album.album.songCount)
      },
    isActive = isActive,
    isPlaying = isPlaying,
    onClick = { navController.navigate("album/${album.id}") },
    onLongClick = openMenu,
    modifier = modifier,
  )
}

@Composable
fun LibraryPlaylistListItem(
  navController: NavController,
  menuState: MenuState,
  coroutineScope: CoroutineScope,
  playlist: Playlist,
  modifier: Modifier = Modifier,
) {
  val openMenu = {
    menuState.show {
      PlaylistMenu(
        playlist = playlist,
        coroutineScope = coroutineScope,
        onDismiss = menuState::dismiss,
      )
    }
  }
  StageLibraryRowCard(
    thumbnailUrl = playlist.thumbnails.firstOrNull(),
    thumbnailShape = SonanceStageTokens.shapes.sleeveMirror,
    title = playlist.playlist.name,
    subtitle = pluralStringResource(R.plurals.n_song, playlist.songCount, playlist.songCount),
    isActive = false,
    isPlaying = false,
    fallbackIcon = R.drawable.queue_music,
    onClick = { navController.navigate("local_playlist/${playlist.id}") },
    onLongClick = openMenu,
    onOpenMenu = openMenu,
    modifier = modifier,
  )
}

@Composable
fun LibraryPlaylistGridItem(
  navController: NavController,
  menuState: MenuState,
  coroutineScope: CoroutineScope,
  playlist: Playlist,
  modifier: Modifier = Modifier,
) {
  val openMenu = {
    menuState.show {
      PlaylistMenu(
        playlist = playlist,
        coroutineScope = coroutineScope,
        onDismiss = menuState::dismiss,
      )
    }
  }
  StageLibraryGridCard(
    thumbnailUrl = playlist.thumbnails.firstOrNull(),
    thumbnailShape = SonanceStageTokens.shapes.sleeveMirror,
    title = playlist.playlist.name,
    subtitle = pluralStringResource(R.plurals.n_song, playlist.songCount, playlist.songCount),
    isActive = false,
    isPlaying = false,
    fallbackIcon = R.drawable.queue_music,
    onClick = { navController.navigate("local_playlist/${playlist.id}") },
    onLongClick = openMenu,
    modifier = modifier,
  )
}

@Composable
fun LibrarySpotifyPlaylistListItem(
  navController: NavController,
  playlist: SpotifyPlaylist,
  showSpotifyBadge: Boolean = true,
  modifier: Modifier = Modifier,
) {
  val cover = playlist.images.firstOrNull()?.url
  val count = playlist.tracks?.total?.takeIf { it > 0 }
  val countText = count?.let { pluralStringResource(R.plurals.n_song, it, it) }
  val route =
    "spotify_playlist/${playlist.id}?title=${Uri.encode(playlist.name)}&cover=${Uri.encode(cover.orEmpty())}"

  StageLibraryRowCard(
    thumbnailUrl = cover,
    thumbnailShape = SonanceStageTokens.shapes.sleeveMirror,
    title = playlist.name,
    subtitle =
      when {
        showSpotifyBadge && countText != null -> joinByBullet("Spotify", countText)
        showSpotifyBadge -> "Spotify"
        countText != null -> countText
        else -> "Playlist Spotify"
      },
    isActive = false,
    isPlaying = false,
    fallbackIcon = R.drawable.ic_spotify,
    onClick = { navController.navigate(route) },
    onLongClick = {},
    onOpenMenu = null,
    modifier = modifier,
  )
}

@Composable
fun LibrarySpotifyPlaylistGridItem(
  navController: NavController,
  playlist: SpotifyPlaylist,
  showSpotifyBadge: Boolean = true,
  modifier: Modifier = Modifier,
) {
  val cover = playlist.images.firstOrNull()?.url
  val count = playlist.tracks?.total?.takeIf { it > 0 }
  val countText = count?.let { pluralStringResource(R.plurals.n_song, it, it) }
  val route =
    "spotify_playlist/${playlist.id}?title=${Uri.encode(playlist.name)}&cover=${Uri.encode(cover.orEmpty())}"

  StageLibraryGridCard(
    thumbnailUrl = cover,
    thumbnailShape = SonanceStageTokens.shapes.sleeveMirror,
    title = playlist.name,
    subtitle =
      when {
        showSpotifyBadge && countText != null -> joinByBullet("Spotify", countText)
        showSpotifyBadge -> "Spotify"
        countText != null -> countText
        else -> "Playlist Spotify"
      },
    isActive = false,
    isPlaying = false,
    fallbackIcon = R.drawable.ic_spotify,
    onClick = { navController.navigate(route) },
    onLongClick = {},
    modifier = modifier,
  )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StageLibraryRowCard(
  thumbnailUrl: String?,
  thumbnailShape: Shape,
  title: String,
  subtitle: String,
  isActive: Boolean,
  isPlaying: Boolean,
  inSelectMode: Boolean = false,
  isSelected: Boolean = false,
  onSelectionChange: (Boolean) -> Unit = {},
  @DrawableRes fallbackIcon: Int = R.drawable.music_note,
  badgeIcons: @Composable () -> Unit = {},
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  onOpenMenu: (() -> Unit)?,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberLibraryReducedMotion()
  val haptics = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val isFocused by interactionSource.collectIsFocusedAsState()

  val scale by
    animateFloatAsState(
      targetValue =
        when {
          isPressed -> 0.975f
          isHovered -> 1.008f
          else -> 1f
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "libRowScale",
    )

  val bg by
    animateColorAsState(
      targetValue =
        when {
          isSelected -> colors.accent.copy(alpha = 0.14f)
          isActive -> colors.elevated
          isHovered || isPressed -> colors.elevated
          else -> colors.sleeve
        },
      animationSpec = SonanceStageTokens.motion.spec(SonanceStageTokens.motion.pressMs, reducedMotion),
      label = "libRowBg",
    )

  val borderColor =
    when {
      isFocused || isSelected || isActive -> colors.accent
      isHovered -> colors.borderStrong
      else -> colors.border
    }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      modifier
        .fillMaxWidth()
        .padding(
          horizontal = SonanceStageTokens.spacing.screenHorizontal,
          vertical = 4.dp,
        )
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .then(
          if (isFocused) {
            Modifier.border(2.dp, colors.accent, SonanceStageTokens.shapes.row).padding(2.dp)
          } else {
            Modifier
          }
        )
        .clip(SonanceStageTokens.shapes.row)
        .background(bg)
        .border(if (isActive || isSelected) 1.4.dp else 1.dp, borderColor, SonanceStageTokens.shapes.row)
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
        .padding(horizontal = 10.dp, vertical = 7.dp),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(44.dp)
          .clip(thumbnailShape)
          .background(colors.tray)
          .border(
            1.dp,
            if (isActive) colors.accent else colors.border,
            thumbnailShape,
          ),
    ) {
      if (thumbnailUrl.isNullOrBlank()) {
        Icon(
          painter = painterResource(fallbackIcon),
          contentDescription = null,
          tint = colors.inkMuted,
          modifier = Modifier.size(22.dp),
        )
      } else {
        ItemThumbnail(
          thumbnailUrl = thumbnailUrl,
          isActive = isActive,
          isPlaying = isPlaying,
          shape = thumbnailShape,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }

    Spacer(Modifier.width(12.dp))

    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Text(
        text = title,
        style = SonanceStageTokens.type.labelStrong,
        color = if (isActive) colors.accent else colors.inkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (subtitle.isNotBlank()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          badgeIcons()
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

    if (inSelectMode) {
      Checkbox(
        checked = isSelected,
        onCheckedChange = onSelectionChange,
        colors =
          CheckboxDefaults.colors(
            checkedColor = colors.accent,
            checkmarkColor = colors.onAccent,
            uncheckedColor = colors.inkSecondary,
          ),
      )
    } else if (onOpenMenu != null) {
      Spacer(Modifier.width(8.dp))
      StageLibraryKeycap(
        iconRes = R.drawable.more_vert,
        contentDescription = stringResource(R.string.more_options),
        size = 34.dp,
        iconSize = 17.dp,
        onClick = onOpenMenu,
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StageLibraryGridCard(
  thumbnailUrl: String?,
  thumbnailShape: Shape,
  title: String,
  subtitle: String,
  isActive: Boolean,
  isPlaying: Boolean,
  @DrawableRes fallbackIcon: Int = R.drawable.music_note,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val reducedMotion = rememberLibraryReducedMotion()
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
      label = "libGridScale",
    )

  val borderColor =
    when {
      isFocused || isActive -> colors.accent
      isHovered -> colors.borderStrong
      else -> colors.border
    }

  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(6.dp)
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
        .background(if (isHovered || isActive) colors.elevated else colors.sleeve)
        .border(if (isActive) 1.5.dp else 1.dp, borderColor, SonanceStageTokens.shapes.sleeve)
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
        .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.fillMaxWidth()
          .aspectRatio(1f)
          .clip(thumbnailShape)
          .background(colors.tray)
          .border(1.dp, if (isActive) colors.accent else colors.border, thumbnailShape),
    ) {
      if (thumbnailUrl.isNullOrBlank()) {
        Icon(
          painter = painterResource(fallbackIcon),
          contentDescription = null,
          tint = colors.inkMuted,
          modifier = Modifier.size(32.dp),
        )
      } else {
        ItemThumbnail(
          thumbnailUrl = thumbnailUrl,
          isActive = isActive,
          isPlaying = isPlaying,
          shape = thumbnailShape,
          modifier = Modifier.fillMaxSize(),
        )
      }
      if (isActive && isPlaying) {
        Text(
          text = "DIPUTAR",
          style = SonanceStageTokens.type.microTag,
          color = colors.onAccent,
          modifier =
            Modifier.align(Alignment.TopStart)
              .padding(8.dp)
              .clip(SonanceStageTokens.shapes.tag)
              .background(colors.accent)
              .padding(horizontal = 6.dp, vertical = 2.dp),
        )
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
  }
}
