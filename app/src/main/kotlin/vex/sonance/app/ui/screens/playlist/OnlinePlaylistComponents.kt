package vex.sonance.app.ui.screens.playlist

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalDownloadUtil
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.db.MusicDatabase
import vex.sonance.app.db.entities.Playlist
import vex.sonance.app.db.entities.PlaylistEntity
import vex.sonance.app.db.entities.PlaylistSongMap
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.DownloadUtil
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.playback.queues.YouTubePlaylistQueue
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.app.ui.component.ChipsRow
import vex.sonance.app.ui.component.HeartBurstIcon
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.MenuState
import vex.sonance.app.ui.component.StageFilterKeyChip
import vex.sonance.app.ui.component.YouTubeGridItem
import vex.sonance.app.ui.menu.YouTubeAlbumMenu
import vex.sonance.app.ui.menu.YouTubeArtistMenu
import vex.sonance.app.ui.menu.YouTubePlaylistMenu
import vex.sonance.app.ui.menu.YouTubeSongMenu
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.WatchEndpoint
import vex.sonance.innertube.models.YTItem

internal fun parseRemoteSongCount(songCountText: String?): Int? =
  songCountText
    ?.let { Regex("""\d[\d\s,.]*""").find(it)?.value?.filter(Char::isDigit)?.toIntOrNull() }
    ?.takeIf { it > 0 }

@Composable
internal fun OnlinePlaylistHeader(
  playlist: PlaylistItem,
  songs: List<SongItem>,
  dbPlaylist: Playlist?,
  downloadState: Int,
  coroutineScope: CoroutineScope,
  continuation: String?,
  loadAllSongs: suspend () -> List<SongItem>,
  listedSongs: List<SongItem>,
  oldestFirst: Boolean,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val database = LocalDatabase.current
  val downloadUtil = LocalDownloadUtil.current
  val menuState = LocalMenuState.current
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
  val colors = SonanceStageTokens.colors

  val totalDuration = remember(songs) { songs.sumOf { it.duration ?: 0 } }
  val isThisPlaying = isPlaying && mediaMetadata?.album?.id == playlist.id
  val isSaved = dbPlaylist?.playlist?.bookmarkedAt != null

  PlaylistSplitSleeveHeader(
    badgeText = if (playlist.isPodcast) "PODCAST" else "YOUTUBE",
    title = playlist.title,
    authorName = playlist.author?.name,
    subtitle =
      buildString {
        append(
          pluralStringResource(
            if (playlist.isPodcast) R.plurals.n_episode else R.plurals.n_song,
            songs.size,
            songs.size,
          )
        )
        if (totalDuration > 0) {
          append(" • ")
          append(formatHoursMinutes(totalDuration.toLong()))
        }
      },
    modifier = modifier,
    coverContent = {
      AsyncImage(
        model = ImageRequest.Builder(context).data(playlist.thumbnail).build(),
        contentDescription = null,
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop,
      )
    },
    commandDeck = {
      PlaylistCommandDeck(
        onPlay = {
          when {
            isThisPlaying -> playerConnection.togglePlayPause()
            playlist.isPodcast && listedSongs.isNotEmpty() -> {
              playerConnection.playQueue(
                YouTubePlaylistQueue(
                  playlistId = playlist.id,
                  playlistTitle = playlist.title,
                  initialSongs = if (oldestFirst) listedSongs else listedSongs.asReversed(),
                  startIndex = if (oldestFirst) 0 else listedSongs.lastIndex,
                )
              )
            }
            songs.isNotEmpty() -> {
              playerConnection.playQueue(
                YouTubePlaylistQueue(
                  playlistId = playlist.id,
                  playlistTitle = playlist.title,
                  initialSongs = songs,
                  initialContinuation = continuation,
                )
              )
            }
          }
        },
        onShuffle = {
          if (songs.isNotEmpty()) {
            playerConnection.playQueue(
              YouTubePlaylistQueue(
                playlistId = playlist.id,
                playlistTitle = playlist.title,
                initialSongs = songs.shuffled(),
                initialContinuation = continuation,
              )
            )
          }
        },
        playLabel = stringResource(if (isThisPlaying) R.string.pause else R.string.play),
        playIconRes = if (isThisPlaying) R.drawable.pause else R.drawable.play,
        boldLabels = true,
        withTouchAccent = true,
      ) {
        PlaylistCapsuleButton(
          borderColor = if (isSaved) colors.accent else colors.border,
          withTouchAccent = true,
          onClick = {
            coroutineScope.launch(Dispatchers.IO) {
              toggleOnlinePlaylistBookmark(
                database = database,
                playlist = playlist,
                dbPlaylist = dbPlaylist,
                loadAllSongs = loadAllSongs,
              )
            }
          },
        ) {
          HeartBurstIcon(isLiked = isSaved, iconSize = 18.dp)
        }

        PlaylistDownloadCapsule(
          downloadState = downloadState,
          showDownloadingSpinner = true,
          withTouchAccent = true,
          idleTint = colors.inkMuted,
          onClick = {
            coroutineScope.launch {
              val allSongs = loadAllSongs()
              val downloads = downloadUtil.downloads.value
              val missing = allSongs.filterNot { DownloadUtil.hasDownload(it.id, downloads) }
              if (missing.isNotEmpty()) {
                enqueuePlaylistDownloads(context, missing.map { it.id to it.title })
              } else {
                removePlaylistDownloads(context, allSongs.map { it.id })
              }
            }
          },
        )

        PlaylistCapsuleButton(
          withTouchAccent = true,
          onClick = {
            menuState.show {
              YouTubePlaylistMenu(
                playlist = playlist,
                songs = songs,
                coroutineScope = coroutineScope,
                onDismiss = menuState::dismiss,
              )
            }
          },
        ) {
          Icon(
            painter = painterResource(R.drawable.more_vert),
            contentDescription = stringResource(R.string.more_options),
            modifier = Modifier.size(18.dp),
            tint = colors.inkMuted,
          )
        }
      }
    },
  )
}

private suspend fun toggleOnlinePlaylistBookmark(
  database: MusicDatabase,
  playlist: PlaylistItem,
  dbPlaylist: Playlist?,
  loadAllSongs: suspend () -> List<SongItem>,
) {
  if (dbPlaylist != null) {
    database.withTransaction {
      val current = dbPlaylist.playlist
      update(current, playlist)
      update(current.toggleLike())
    }
    return
  }

  if (playlist.isPodcast) {
    database.withTransaction {
      insert(
        PlaylistEntity(
            name = playlist.title,
            browseId = playlist.id,
            thumbnailUrl = playlist.thumbnail,
            isEditable = false,
          )
          .toggleLike()
      )
    }
    return
  }

  val allSongs = loadAllSongs()
  database.withTransaction {
    val entity =
      PlaylistEntity(
          name = playlist.title,
          browseId = playlist.id,
          thumbnailUrl = playlist.thumbnail,
          isEditable = playlist.isEditable,
          remoteSongCount =
            parseRemoteSongCount(playlist.songCountText) ?: allSongs.size.takeIf { it > 0 },
          playEndpointParams = playlist.playEndpoint?.params,
          shuffleEndpointParams = playlist.shuffleEndpoint?.params,
          radioEndpointParams = playlist.radioEndpoint?.params,
        )
        .toggleLike()
    insert(entity)
    allSongs
      .map { it.toMediaMetadata() }
      .onEach(::insert)
      .mapIndexed { index, song ->
        PlaylistSongMap(
          songId = song.id,
          playlistId = entity.id,
          position = index,
          setVideoId = song.setVideoId,
        )
      }
      .forEach(::insert)
  }
}

@Composable
internal fun PodcastFilterRow(
  oldestFirst: Boolean,
  onOrderChange: (Boolean) -> Unit,
  hidePlayed: Boolean,
  onToggleHidePlayed: () -> Unit,
) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    ChipsRow(
      chips =
        listOf(
          false to stringResource(R.string.sort_newest),
          true to stringResource(R.string.sort_oldest),
        ),
      currentValue = oldestFirst,
      onValueUpdate = onOrderChange,
      modifier = Modifier.weight(1f),
    )
    StageFilterKeyChip(
      label = stringResource(R.string.hide_played),
      selected = hidePlayed,
      onClick = onToggleHidePlayed,
      modifier = Modifier.padding(end = 12.dp),
    )
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun OnlineRelatedItemsRow(
  relatedItems: List<YTItem>,
  navController: NavController,
  playerConnection: PlayerConnection,
  menuState: MenuState,
  haptic: HapticFeedback,
  coroutineScope: CoroutineScope,
  modifier: Modifier = Modifier,
) {
  LazyRow(
    contentPadding = PaddingValues(horizontal = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = modifier.fillMaxWidth(),
  ) {
    items(relatedItems) { item ->
      YouTubeGridItem(
        item = item,
        modifier =
          Modifier.width(160.dp)
            .combinedClickable(
              onClick = {
                when (item) {
                  is PlaylistItem -> navController.navigate("online_playlist/${item.id}")
                  is AlbumItem -> navController.navigate("album/${item.browseId}")
                  is ArtistItem -> navController.navigate("artist/${item.id}")
                  is SongItem ->
                    playerConnection.playQueue(YouTubeQueue(WatchEndpoint(videoId = item.id)))
                }
              },
              onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                menuState.show {
                  when (item) {
                    is PlaylistItem ->
                      YouTubePlaylistMenu(
                        playlist = item,
                        coroutineScope = coroutineScope,
                        onDismiss = menuState::dismiss,
                      )
                    is SongItem ->
                      YouTubeSongMenu(
                        song = item,
                        navController = navController,
                        onDismiss = menuState::dismiss,
                      )
                    is AlbumItem ->
                      YouTubeAlbumMenu(
                        albumItem = item,
                        navController = navController,
                        onDismiss = menuState::dismiss,
                      )
                    is ArtistItem ->
                      YouTubeArtistMenu(artist = item, onDismiss = menuState::dismiss)
                  }
                }
              },
            ),
      )
    }
  }
}
