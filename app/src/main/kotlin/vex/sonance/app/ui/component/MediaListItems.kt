package vex.sonance.app.ui.component

import android.text.format.Formatter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.Download.STATE_COMPLETED
import androidx.media3.exoplayer.offline.Download.STATE_DOWNLOADING
import androidx.media3.exoplayer.offline.Download.STATE_QUEUED
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalDownloadUtil
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.ListThumbnailSize
import vex.sonance.app.constants.SwipeToSongKey
import vex.sonance.app.constants.ThumbnailCornerRadius
import vex.sonance.app.db.entities.Album
import vex.sonance.app.db.entities.Artist
import vex.sonance.app.db.entities.Playlist
import vex.sonance.app.db.entities.Song
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.playback.queues.LocalAlbumRadio
import vex.sonance.app.ui.utils.resize
import vex.sonance.app.utils.joinByBullet
import vex.sonance.app.utils.makeTimeString
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.utils.reportException
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.YTItem

@Composable
private fun rememberCollectionDownloadState(songs: List<Song>): Int {
  val allDownloads by LocalDownloadUtil.current.downloads.collectAsState()
  return remember(songs, allDownloads) {
    when {
      songs.isEmpty() -> Download.STATE_STOPPED
      songs.all { allDownloads[it.id]?.state == STATE_COMPLETED } -> STATE_COMPLETED
      songs.any { allDownloads[it.id]?.state in listOf(STATE_QUEUED, STATE_DOWNLOADING) } ->
        STATE_DOWNLOADING
      else -> Download.STATE_STOPPED
    }
  }
}

@Composable
private fun AlbumCollectionBadges(album: Album, showLikedIcon: Boolean) {
  val database = LocalDatabase.current
  val songs by
    produceState<List<Song>>(initialValue = emptyList(), album.id) {
      withContext(Dispatchers.IO) { value = database.albumSongs(album.id).first() }
    }
  val downloadState = rememberCollectionDownloadState(songs)

  if (showLikedIcon && album.album.bookmarkedAt != null) Icon.Favorite()
  if (album.album.explicit) Icon.Explicit()
  Icon.Download(downloadState)
}

@Composable
private fun PlaylistCollectionBadges(playlist: Playlist) {
  val database = LocalDatabase.current
  val songs by
    produceState<List<Song>>(initialValue = emptyList(), playlist.id) {
      withContext(Dispatchers.IO) {
        value = database.playlistSongs(playlist.id).first().map { it.song }
      }
    }
  val downloadState = rememberCollectionDownloadState(songs)

  if (playlist.playlist.isPinned) {
    Icon(
      painter = painterResource(R.drawable.ic_push_pin),
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(16.dp).padding(end = 2.dp),
    )
  }
  Icon.Download(downloadState)
}

@Composable
private fun YouTubeItemBadges(item: YTItem) {
  val database = LocalDatabase.current
  val song by
    produceState<Song?>(initialValue = null, item.id) {
      if (item is SongItem) value = database.song(item.id).firstOrNull()
    }
  val album by
    produceState<Album?>(initialValue = null, item.id) {
      if (item is AlbumItem) value = database.album(item.id).firstOrNull()
    }

  if (
    (item is SongItem && song?.song?.liked == true) ||
      (item is AlbumItem && album?.album?.bookmarkedAt != null)
  ) {
    Icon.Favorite()
  }
  if (item.explicit) Icon.Explicit()
  if (item is SongItem) {
    val download by LocalDownloadUtil.current.getDownload(item.id).collectAsState(null)
    Icon.Download(download?.state)
  }
}

@Composable
internal fun playlistSubtitleText(playlist: Playlist, autoPlaylist: Boolean): String {
  if (autoPlaylist) return ""
  val remoteCount = playlist.playlist.remoteSongCount
  return when {
    playlist.songCount > 0 ->
      pluralStringResource(R.plurals.n_song, playlist.songCount, playlist.songCount)
    remoteCount != null && remoteCount > 0 ->
      pluralStringResource(R.plurals.n_song, remoteCount, remoteCount)
    playlist.playlist.browseId != null -> stringResource(R.string.filter_playlists)
    else -> pluralStringResource(R.plurals.n_song, 0, 0)
  }
}

@Composable
internal fun artistSubtitleText(artist: Artist): String =
  if (artist.artist.bookmarkedAt != null || artist.songCount <= 0) ""
  else pluralStringResource(R.plurals.n_song, artist.songCount, artist.songCount)

@Composable
internal fun playlistPlaceholderIconRes(playlist: Playlist, autoPlaylist: Boolean): Int =
  when (playlist.playlist.name) {
    stringResource(R.string.liked) -> R.drawable.favorite_border
    stringResource(R.string.offline) -> R.drawable.offline
    stringResource(R.string.cached_playlist) -> R.drawable.cached
    stringResource(R.string.uploaded_playlist) -> R.drawable.backup
    else -> if (autoPlaylist) R.drawable.trending_up else R.drawable.ic_launcher_nobg
  }

@Composable
internal fun cachedThumbnailRequest(url: String?): ImageRequest =
  ImageRequest.Builder(LocalContext.current)
    .data(url)
    .memoryCachePolicy(CachePolicy.ENABLED)
    .diskCachePolicy(CachePolicy.ENABLED)
    .networkCachePolicy(CachePolicy.ENABLED)
    .build()

@Composable
fun SongListItem(
  song: Song,
  modifier: Modifier = Modifier,
  albumIndex: Int? = null,
  rank: Int? = null,
  showLikedIcon: Boolean = true,
  showInLibraryIcon: Boolean = false,
  showDownloadIcon: Boolean = true,
  showSize: Boolean = false,
  badges: @Composable RowScope.() -> Unit = {
    if (showLikedIcon && song.song.liked) Icon.Favorite()
    if (song.song.explicit) Icon.Explicit()
    if (showInLibraryIcon && song.song.inLibrary != null) Icon.Library()
    if (showDownloadIcon) {
      val download by LocalDownloadUtil.current.getDownload(song.id).collectAsState(initial = null)
      Icon.Download(download?.state)
    }
  },
  isSelected: Boolean = false,
  isActive: Boolean = false,
  isPlaying: Boolean = false,
  isSwipeable: Boolean = true,
  onSelectionChange: (Boolean) -> Unit = {},
  trailingContent: @Composable RowScope.() -> Unit = {},
  drawHighlight: Boolean = true,
  shape: Shape = RectangleShape,
  color: Color = MaterialTheme.colorScheme.surfaceContainer,
  horizontalPadding: Dp = 16.dp,
  verticalPadding: Dp = 2.dp,
  border: BorderStroke? = null,
) {
  val swipeEnabled by rememberPreference(SwipeToSongKey, defaultValue = true)
  val formattedSize =
    if (showSize && song.format?.contentLength != null) {
      Formatter.formatFileSize(LocalContext.current, song.format!!.contentLength)
    } else null

  val content: @Composable () -> Unit = {
    ListItem(
      title = song.song.title,
      subtitle =
        joinByBullet(
          song.artists.joinToString { it.name },
          makeTimeString(song.song.duration * 1000L),
          formattedSize,
        ),
      badges = badges,
      thumbnailContent = {
        Row(verticalAlignment = Alignment.CenterVertically) {
          if (rank != null) {
            ChartRankNumber(rank = rank, isHighlighted = isActive)
            Spacer(Modifier.width(8.dp))
          }
          ItemThumbnail(
            thumbnailUrl = song.thumbnailUrl,
            albumIndex = albumIndex,
            isSelected = isSelected,
            isActive = isActive,
            isPlaying = isPlaying,
            shape = RoundedCornerShape(ThumbnailCornerRadius),
            modifier = Modifier.size(ListThumbnailSize),
          )
        }
      },
      trailingContent = trailingContent,
      modifier = modifier,
      isSelected = isSelected,
      isActive = isActive,
      shape = shape,
      color = color,
      drawHighlight = drawHighlight,
      horizontalPadding = horizontalPadding,
      verticalPadding = verticalPadding,
      border = border,
    )
  }

  if (isSwipeable && swipeEnabled) {
    SwipeToSongBox(mediaItem = song.toMediaItem(), modifier = Modifier.fillMaxWidth()) { content() }
  } else {
    content()
  }
}

@Composable
fun SongGridItem(
  song: Song,
  modifier: Modifier = Modifier,
  showLikedIcon: Boolean = true,
  showInLibraryIcon: Boolean = false,
  showDownloadIcon: Boolean = true,
  badges: @Composable RowScope.() -> Unit = {
    if (showLikedIcon && song.song.liked) Icon.Favorite()
    if (showInLibraryIcon && song.song.inLibrary != null) Icon.Library()
    if (showDownloadIcon) {
      val download by LocalDownloadUtil.current.getDownload(song.id).collectAsState(initial = null)
      Icon.Download(download?.state)
    }
  },
  isActive: Boolean = false,
  isPlaying: Boolean = false,
  fillMaxWidth: Boolean = false,
  forceCrop: Boolean = false,
) =
  GridItem(
    title = {
      Text(
        text = song.song.title,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.basicMarquee().fillMaxWidth(),
      )
    },
    subtitle = {
      Text(
        text =
          joinByBullet(
            song.artists.joinToString { it.name },
            makeTimeString(song.song.duration * 1000L),
          ),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.secondary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    },
    badges = badges,
    thumbnailContent = {
      val gridHeight = currentGridThumbnailHeight()
      ItemThumbnail(
        thumbnailUrl = song.thumbnailUrl,
        isActive = isActive,
        isPlaying = isPlaying,
        shape = RoundedCornerShape(ThumbnailCornerRadius),
        modifier = Modifier.size(gridHeight),
      )
      if (!isActive) OverlayPlayButton(visible = true)
    },
    fillMaxWidth = fillMaxWidth,
    modifier = modifier,
  )

@Composable
fun ArtistListItem(
  artist: Artist,
  modifier: Modifier = Modifier,
  color: Color = MaterialTheme.colorScheme.surfaceContainer,
  shape: Shape = RectangleShape,
  verticalPadding: Dp = 2.dp,
  border: BorderStroke? = null,
  badges: @Composable RowScope.() -> Unit = {
    if (artist.artist.bookmarkedAt != null) Icon.Favorite()
  },
  trailingContent: @Composable RowScope.() -> Unit = {},
) =
  ListItem(
    title = artist.artist.name,
    subtitle = artistSubtitleText(artist),
    badges = badges,
    thumbnailContent = {
      AsyncImage(
        model = cachedThumbnailRequest(artist.artist.thumbnailUrl?.resize(544, 544)),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(ListThumbnailSize).clip(CircleShape),
      )
    },
    trailingContent = trailingContent,
    shape = shape,
    color = color,
    verticalPadding = verticalPadding,
    border = border,
    modifier = modifier,
  )

@Composable
fun ArtistGridItem(
  artist: Artist,
  modifier: Modifier = Modifier,
  badges: @Composable RowScope.() -> Unit = {
    if (artist.artist.bookmarkedAt != null) Icon.Favorite()
  },
  fillMaxWidth: Boolean = false,
  forceCrop: Boolean = false,
) =
  GridItem(
    title = artist.artist.name,
    subtitle = artistSubtitleText(artist),
    badges = badges,
    thumbnailContent = {
      AsyncImage(
        model = cachedThumbnailRequest(artist.artist.thumbnailUrl?.resize(544, 544)),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize().clip(CircleShape),
      )
    },
    fillMaxWidth = fillMaxWidth,
    modifier = modifier,
  )

@Composable
fun AlbumListItem(
  album: Album,
  modifier: Modifier = Modifier,
  color: Color = MaterialTheme.colorScheme.surfaceContainer,
  shape: Shape = RectangleShape,
  showLikedIcon: Boolean = true,
  badges: @Composable RowScope.() -> Unit = { AlbumCollectionBadges(album, showLikedIcon) },
  isActive: Boolean = false,
  isPlaying: Boolean = false,
  verticalPadding: Dp = 2.dp,
  border: BorderStroke? = null,
  trailingContent: @Composable RowScope.() -> Unit = {},
) =
  ListItem(
    title = album.album.title,
    subtitle =
      joinByBullet(
        album.artists.joinToString { it.name },
        pluralStringResource(R.plurals.n_song, album.album.songCount, album.album.songCount),
        album.album.year?.toString(),
      ),
    badges = badges,
    thumbnailContent = {
      ItemThumbnail(
        thumbnailUrl = album.album.thumbnailUrl,
        isActive = isActive,
        isPlaying = isPlaying,
        shape = RoundedCornerShape(ThumbnailCornerRadius),
        modifier = Modifier.size(ListThumbnailSize),
      )
    },
    trailingContent = trailingContent,
    shape = shape,
    color = color,
    verticalPadding = verticalPadding,
    border = border,
    modifier = modifier,
  )

@Composable
fun AlbumGridItem(
  album: Album,
  modifier: Modifier = Modifier,
  coroutineScope: CoroutineScope,
  badges: @Composable RowScope.() -> Unit = { AlbumCollectionBadges(album, showLikedIcon = true) },
  isActive: Boolean = false,
  isPlaying: Boolean = false,
  fillMaxWidth: Boolean = false,
  forceCrop: Boolean = false,
) =
  GridItem(
    title = {
      Text(
        text = album.album.title,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.basicMarquee().fillMaxWidth(),
      )
    },
    subtitle = {
      Text(
        text = album.artists.joinToString { it.name },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.secondary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    },
    badges = badges,
    thumbnailContent = {
      val database = LocalDatabase.current
      val playerConnection = LocalPlayerConnection.current ?: return@GridItem
      val scope = rememberCoroutineScope()

      ItemThumbnail(
        thumbnailUrl = album.album.thumbnailUrl,
        isActive = isActive,
        isPlaying = isPlaying,
        shape = RoundedCornerShape(ThumbnailCornerRadius),
      )
      AlbumPlayButton(
        visible = !isActive,
        onClick = {
          scope.launch {
            val albumWithSongs =
              withContext(Dispatchers.IO) { database.albumWithSongs(album.id).firstOrNull() }
            albumWithSongs?.let { playerConnection.playQueue(LocalAlbumRadio(it)) }
          }
        },
      )
    },
    fillMaxWidth = fillMaxWidth,
    modifier = modifier,
  )

@Composable
fun PlaylistListItem(
  playlist: Playlist,
  modifier: Modifier = Modifier,
  color: Color = MaterialTheme.colorScheme.surfaceContainer,
  autoPlaylist: Boolean = false,
  badges: @Composable RowScope.() -> Unit = { PlaylistCollectionBadges(playlist) },
  trailingContent: @Composable RowScope.() -> Unit = {},
  shape: Shape = RectangleShape,
  verticalPadding: Dp = 2.dp,
  border: BorderStroke? = null,
) =
  ListItem(
    title = playlist.playlist.name,
    subtitle = playlistSubtitleText(playlist, autoPlaylist),
    badges = badges,
    thumbnailContent = {
      val displayThumbnails = rememberPlaylistDisplayThumbnails(playlist)
      val placeholderIcon = playlistPlaceholderIconRes(playlist, autoPlaylist)
      PlaylistThumbnail(
        thumbnails = displayThumbnails,
        size = ListThumbnailSize,
        placeHolder = {
          Icon(
            painter = painterResource(placeholderIcon),
            contentDescription = null,
            tint = LocalContentColor.current.copy(alpha = 0.8f),
            modifier = Modifier.size(ListThumbnailSize / 2),
          )
        },
        shape = RoundedCornerShape(ThumbnailCornerRadius),
      )
    },
    trailingContent = trailingContent,
    modifier = modifier,
    shape = shape,
    color = color,
    verticalPadding = verticalPadding,
    border = border,
  )

@Composable
fun PlaylistGridItem(
  playlist: Playlist,
  modifier: Modifier = Modifier,
  autoPlaylist: Boolean = false,
  badges: @Composable RowScope.() -> Unit = { PlaylistCollectionBadges(playlist) },
  fillMaxWidth: Boolean = false,
  forceCrop: Boolean = false,
) =
  GridItem(
    title = {
      Text(
        text = playlist.playlist.name,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.basicMarquee().fillMaxWidth(),
      )
    },
    subtitle = {
      Text(
        text = playlistSubtitleText(playlist, autoPlaylist),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.secondary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    },
    badges = badges,
    thumbnailContent = {
      val width = maxWidth
      val displayThumbnails = rememberPlaylistDisplayThumbnails(playlist)
      val placeholderIcon = playlistPlaceholderIconRes(playlist, autoPlaylist)
      PlaylistThumbnail(
        thumbnails = displayThumbnails,
        size = width,
        placeHolder = {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
              painter = painterResource(placeholderIcon),
              contentDescription = null,
              tint = LocalContentColor.current.copy(alpha = 0.8f),
              modifier = Modifier.size(width / 2),
            )
          }
        },
        shape = RoundedCornerShape(ThumbnailCornerRadius),
      )
    },
    fillMaxWidth = fillMaxWidth,
    modifier = modifier,
  )

@Composable
fun MediaMetadataListItem(
  mediaMetadata: MediaMetadata,
  modifier: Modifier = Modifier,
  isSelected: Boolean = false,
  isActive: Boolean = false,
  isPlaying: Boolean = false,
  shape: Shape = RectangleShape,
  color: Color = MaterialTheme.colorScheme.surfaceContainer,
  verticalPadding: Dp = 2.dp,
  trailingContent: @Composable RowScope.() -> Unit = {},
) {
  ListItem(
    title = mediaMetadata.title,
    subtitle =
      if (mediaMetadata.suggestedBy != null) {
        buildAnnotatedString {
          append(mediaMetadata.artists.joinToString { it.name })
          append(" • ")
          append(makeTimeString(mediaMetadata.duration * 1000L))
          append(" • ")
          withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(mediaMetadata.suggestedBy) }
        }
      } else {
        AnnotatedString(
          joinByBullet(
            mediaMetadata.artists.joinToString { it.name },
            makeTimeString(mediaMetadata.duration * 1000L),
          )
        )
      },
    badges = { if (mediaMetadata.explicit) Icon.Explicit() },
    thumbnailContent = {
      ItemThumbnail(
        thumbnailUrl = mediaMetadata.thumbnailUrl,
        albumIndex = null,
        isSelected = isSelected,
        isActive = isActive,
        isPlaying = isPlaying,
        shape = RoundedCornerShape(ThumbnailCornerRadius),
        modifier = Modifier.size(ListThumbnailSize),
      )
    },
    trailingContent = trailingContent,
    modifier = modifier,
    isActive = isActive,
    shape = shape,
    color = color,
    verticalPadding = verticalPadding,
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubeListItem(
  item: YTItem,
  modifier: Modifier = Modifier,
  color: Color = MaterialTheme.colorScheme.surfaceContainer,
  albumIndex: Int? = null,
  rank: Int? = null,
  isSelected: Boolean = false,
  isActive: Boolean = false,
  isPlaying: Boolean = false,
  isSwipeable: Boolean = true,
  trailingContent: @Composable RowScope.() -> Unit = {},
  badges: @Composable RowScope.() -> Unit = { YouTubeItemBadges(item) },
  shape: Shape = RectangleShape,
  drawHighlight: Boolean = true,
) {
  val swipeEnabled by rememberPreference(SwipeToSongKey, defaultValue = true)
  val episodeState = if (item is SongItem) rememberEpisodeState(item) else null

  val subtitle =
    when (item) {
      is SongItem ->
        if (item.isPodcastEpisode || episodeState != null) {
          episodeSubtitle(item, episodeState)
        } else {
          joinByBullet(
            item.artists.joinToString { it.name },
            makeTimeString(item.duration?.times(1000L)),
          )
        }
      is AlbumItem -> joinByBullet(item.artists?.joinToString { it.name }, item.year?.toString())
      is ArtistItem -> null
      is PlaylistItem -> joinByBullet(item.author?.name, item.songCountText)
    }

  val thumbnailContent: @Composable () -> Unit = {
    Row(verticalAlignment = Alignment.CenterVertically) {
      if (rank != null) {
        ChartRankNumber(rank = rank, isHighlighted = isActive)
        Spacer(Modifier.width(8.dp))
      }
      val thumbShape =
        if (item is ArtistItem) CircleShape else RoundedCornerShape(ThumbnailCornerRadius)
      Box(Modifier.size(ListThumbnailSize).clip(thumbShape)) {
        ItemThumbnail(
          thumbnailUrl = item.thumbnail,
          albumIndex = albumIndex,
          isSelected = isSelected,
          isActive = isActive,
          isPlaying = isPlaying,
          shape = thumbShape,
          forceCrop = item is ArtistItem,
          modifier = Modifier.size(ListThumbnailSize),
        )
        episodeState?.let { EpisodePlayedOverlay(it) }
      }
    }
  }

  val content: @Composable () -> Unit = {
    if (episodeState != null) {
      ListItem(
        title = item.title,
        subtitle = {
          badges()
          Column(Modifier.weight(1f)) {
            if (!subtitle.isNullOrEmpty()) {
              Text(
                text = subtitle,
                color = MaterialTheme.colorScheme.secondary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            EpisodeProgressBar(episodeState, Modifier.padding(top = 4.dp, end = 8.dp))
          }
        },
        thumbnailContent = thumbnailContent,
        trailingContent = trailingContent,
        modifier = modifier,
        isSelected = isSelected,
        isActive = isActive,
        shape = shape,
        drawHighlight = drawHighlight,
      )
    } else {
      ListItem(
        title = item.title,
        subtitle = subtitle,
        badges = badges,
        thumbnailContent = thumbnailContent,
        trailingContent = trailingContent,
        modifier = modifier,
        isSelected = isSelected,
        isActive = isActive,
        shape = shape,
        drawHighlight = drawHighlight,
      )
    }
  }

  if (item is SongItem && isSwipeable && swipeEnabled) {
    SwipeToSongBox(
      mediaItem = item.copy(thumbnail = item.thumbnail.resize(544, 544)).toMediaItem(),
      modifier = Modifier.fillMaxWidth(),
    ) {
      content()
    }
  } else {
    content()
  }
}

@Composable
fun YouTubeGridItem(
  item: YTItem,
  modifier: Modifier = Modifier,
  coroutineScope: CoroutineScope? = null,
  badges: @Composable RowScope.() -> Unit = { YouTubeItemBadges(item) },
  thumbnailRatio: Float = if (item is SongItem) 16f / 9 else 1f,
  isActive: Boolean = false,
  isPlaying: Boolean = false,
  fillMaxWidth: Boolean = false,
  forceCrop: Boolean = false,
) =
  GridItem(
    title = {
      Text(
        text = item.title,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = if (item is ArtistItem) TextAlign.Center else TextAlign.Start,
        modifier = Modifier.basicMarquee().fillMaxWidth(),
      )
    },
    subtitle = {
      val subtitle =
        when (item) {
          is SongItem ->
            joinByBullet(
              item.artists.joinToString { it.name },
              makeTimeString(item.duration?.times(1000L)),
            )
          is AlbumItem ->
            joinByBullet(item.artists?.joinToString { it.name }, item.year?.toString())
          is ArtistItem -> null
          is PlaylistItem -> joinByBullet(item.author?.name, item.songCountText)
        }
      if (subtitle != null) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.secondary,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    },
    badges = badges,
    thumbnailContent = {
      val database = LocalDatabase.current
      val playerConnection = LocalPlayerConnection.current ?: return@GridItem
      val scope = rememberCoroutineScope()

      ItemThumbnail(
        thumbnailUrl = item.thumbnail,
        isActive = isActive,
        isPlaying = isPlaying,
        shape = if (item is ArtistItem) CircleShape else RoundedCornerShape(ThumbnailCornerRadius),
        forceCrop = forceCrop || item is ArtistItem,
      )

      if (item is SongItem && !isActive) OverlayPlayButton(visible = true)

      AlbumPlayButton(
        visible = item is AlbumItem && !isActive,
        onClick = {
          scope.launch(Dispatchers.IO) {
            var albumWithSongs = database.albumWithSongs(item.id).first()
            if (albumWithSongs?.songs.isNullOrEmpty()) {
              YouTube.album(item.id)
                .onSuccess { albumPage ->
                  database.transaction { insert(albumPage) }
                  albumWithSongs = database.albumWithSongs(item.id).first()
                }
                .onFailure { reportException(it) }
            }
            albumWithSongs?.let {
              withContext(Dispatchers.Main) { playerConnection.playQueue(LocalAlbumRadio(it)) }
            }
          }
        },
      )
    },
    thumbnailRatio = thumbnailRatio,
    fillMaxWidth = fillMaxWidth,
    modifier = modifier,
  )

@Composable
fun LocalSongsGrid(
  title: String,
  subtitle: String,
  badges: @Composable RowScope.() -> Unit = {},
  thumbnailUrl: String?,
  isActive: Boolean = false,
  isPlaying: Boolean = false,
  fillMaxWidth: Boolean = false,
  forceCrop: Boolean = false,
  modifier: Modifier = Modifier,
) =
  LocalMediaGridItem(
    title = title,
    subtitle = subtitle,
    badges = badges,
    thumbnailUrl = thumbnailUrl,
    isActive = isActive,
    isPlaying = isPlaying,
    fillMaxWidth = fillMaxWidth,
    forceCrop = forceCrop,
    showCenterPlay = true,
    playButtonVisible = false,
    modifier = modifier,
  )

@Composable
fun LocalArtistsGrid(
  title: String,
  subtitle: String,
  badges: @Composable RowScope.() -> Unit = {},
  thumbnailUrl: String?,
  isActive: Boolean = false,
  isPlaying: Boolean = false,
  fillMaxWidth: Boolean = false,
  forceCrop: Boolean = false,
  modifier: Modifier = Modifier,
) =
  LocalMediaGridItem(
    title = title,
    subtitle = subtitle,
    badges = badges,
    thumbnailUrl = thumbnailUrl,
    isActive = false,
    isPlaying = false,
    fillMaxWidth = fillMaxWidth,
    forceCrop = forceCrop,
    showCenterPlay = false,
    playButtonVisible = false,
    shape = CircleShape,
    modifier = modifier,
  )

@Composable
fun LocalAlbumsGrid(
  title: String,
  subtitle: String,
  badges: @Composable RowScope.() -> Unit = {},
  thumbnailUrl: String?,
  isActive: Boolean = false,
  isPlaying: Boolean = false,
  fillMaxWidth: Boolean = false,
  forceCrop: Boolean = false,
  modifier: Modifier = Modifier,
) =
  LocalMediaGridItem(
    title = title,
    subtitle = subtitle,
    badges = badges,
    thumbnailUrl = thumbnailUrl,
    isActive = isActive,
    isPlaying = isPlaying,
    fillMaxWidth = fillMaxWidth,
    forceCrop = forceCrop,
    showCenterPlay = false,
    playButtonVisible = true,
    modifier = modifier,
  )

@Composable
private fun LocalMediaGridItem(
  title: String,
  subtitle: String,
  badges: @Composable RowScope.() -> Unit,
  thumbnailUrl: String?,
  isActive: Boolean,
  isPlaying: Boolean,
  fillMaxWidth: Boolean,
  forceCrop: Boolean,
  showCenterPlay: Boolean,
  playButtonVisible: Boolean,
  shape: Shape = RoundedCornerShape(ThumbnailCornerRadius),
  modifier: Modifier = Modifier,
) =
  GridItem(
    title = title,
    subtitle = subtitle,
    badges = badges,
    thumbnailContent = {
      LocalThumbnail(
        thumbnailUrl = thumbnailUrl,
        isActive = isActive,
        isPlaying = isPlaying,
        shape = shape,
        modifier = if (fillMaxWidth) Modifier.fillMaxWidth() else Modifier,
        showCenterPlay = showCenterPlay,
        playButtonVisible = playButtonVisible,
        forceCrop = forceCrop,
      )
    },
    fillMaxWidth = fillMaxWidth,
    modifier = modifier,
  )
