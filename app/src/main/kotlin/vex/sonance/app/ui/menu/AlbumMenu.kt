package vex.sonance.app.ui.menu

import android.annotation.SuppressLint
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalDownloadUtil
import vex.sonance.app.LocalListenTogetherManager
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.db.entities.Album
import vex.sonance.app.db.entities.Song
import vex.sonance.app.db.entities.SpeedDialItem
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.playback.queues.ListQueue
import vex.sonance.app.ui.component.AlbumListItem
import vex.sonance.app.ui.component.ListDialog
import vex.sonance.app.ui.component.Material3MenuGroup
import vex.sonance.app.ui.component.Material3MenuItemData
import vex.sonance.app.ui.component.NewAction
import vex.sonance.app.ui.component.NewActionGrid
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.component.SongListItem
import vex.sonance.innertube.YouTube

/** Context menu sheet for a library [Album]. */
@SuppressLint("MutableCollectionMutableState")
@Composable
fun AlbumMenu(
  originalAlbum: Album,
  navController: NavController,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val downloadUtil = LocalDownloadUtil.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val isGuest = LocalListenTogetherManager.current?.isGuestPlaybackRestricted == true
  val libraryAlbum by database.album(originalAlbum.id).collectAsState(initial = originalAlbum)
  val album = libraryAlbum ?: originalAlbum
  var songs by remember { mutableStateOf(emptyList<Song>()) }
  val coroutineScope = rememberCoroutineScope()

  LaunchedEffect(Unit) { database.albumSongs(album.id).collect { songs = it } }

  val songIds = remember(songs) { songs.map { it.id } }
  val downloadState by rememberBatchDownloadState(songIds, downloadUtil)

  var refetchIconDegree by remember { mutableFloatStateOf(0f) }
  val rotationAnimation by
    animateFloatAsState(targetValue = refetchIconDegree, animationSpec = tween(800), label = "")

  val isPinned by database.speedDialDao.isPinned(album.id).collectAsState(initial = false)
  var showChoosePlaylistDialog by rememberSaveable { mutableStateOf(false) }
  var showSelectArtistDialog by rememberSaveable { mutableStateOf(false) }
  var showErrorPlaylistAddDialog by rememberSaveable { mutableStateOf(false) }
  val notAddedList by remember { mutableStateOf(mutableListOf<Song>()) }

  AddToPlaylistDialog(
    isVisible = showChoosePlaylistDialog,
    songIdsHint = songIds,
    onGetSong = { playlist ->
      coroutineScope.launch(Dispatchers.IO) {
        playlist.playlist.browseId?.let { playlistId ->
          album.album.playlistId?.let { addPlaylistId ->
            YouTube.addPlaylistToPlaylist(playlistId, addPlaylistId)
          }
        }
      }
      songIds
    },
    onDismiss = { showChoosePlaylistDialog = false },
  )

  if (showErrorPlaylistAddDialog) {
    ListDialog(
      onDismiss = {
        showErrorPlaylistAddDialog = false
        onDismiss()
      }
    ) {
      item { AlreadyInPlaylistDialogHeader(onDismiss = { showErrorPlaylistAddDialog = false }) }
      items(notAddedList) { song -> SongListItem(song = song) }
    }
  }

  SelectArtistDialog(
    visible = showSelectArtistDialog,
    artists =
      album.artists
        .distinctBy { it.id }
        .map {
          SelectableArtistOption(id = it.id, name = it.name, thumbnailUrl = it.thumbnailUrl)
        },
    showAvatar = true,
    onSelectArtist = { artistId ->
      navController.navigate("artist/$artistId")
      showSelectArtistDialog = false
      onDismiss()
    },
    onDismiss = { showSelectArtistDialog = false },
  )

  AlbumListItem(
    album = album,
    shape = MaterialTheme.shapes.large,
    color = Color.Transparent,
    showLikedIcon = false,
    badges = {},
    trailingContent = {
      IconButton(onClick = { database.query { update(album.album.toggleLike()) } }) {
        val liked = album.album.bookmarkedAt != null
        Icon(
          painter = painterResource(if (liked) R.drawable.favorite else R.drawable.favorite_border),
          tint = if (liked) SonanceStageTokens.colors.error else SonanceStageTokens.colors.inkSecondary,
          contentDescription = null,
        )
      }
    },
  )

  HorizontalDivider()
  Spacer(modifier = Modifier.height(12.dp))

  LazyColumn(
    contentPadding =
      PaddingValues(
        bottom = 8.dp + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()
      )
  ) {
    item {
      NewActionGrid(
        actions =
          listOfNotNull(
            if (!isGuest) {
              NewAction(
                icon = { MenuActionGridIcon(R.drawable.shuffle) },
                text = stringResource(R.string.shuffle),
                onClick = {
                  onDismiss()
                  if (songs.isNotEmpty()) {
                    album.album.playlistId?.let { playerConnection.service.getAutomix(it) }
                    playerConnection.playQueue(
                      ListQueue(
                        title = album.album.title,
                        items = songs.shuffled().map(Song::toMediaItem),
                      )
                    )
                  }
                },
              )
            } else null,
            shareTextAction(
              context = context,
              shareText = "https://music.youtube.com/playlist?list=${album.album.playlistId}",
              onDismiss = onDismiss,
            ),
          ),
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp),
        columns = if (isGuest) 1 else 3,
      )
    }

    item {
      Material3MenuGroup(
        items =
          listOfNotNull(
            if (!isGuest) {
              Material3MenuItemData(
                title = { Text(text = stringResource(R.string.play_next)) },
                description = { Text(text = stringResource(R.string.play_next_desc)) },
                icon = {
                  Icon(
                    painter = painterResource(R.drawable.playlist_play),
                    contentDescription = null,
                  )
                },
                onClick = {
                  onDismiss()
                  playerConnection.playNext(songs.map { it.toMediaItem() })
                },
              )
            } else null,
            if (!isGuest) {
              Material3MenuItemData(
                title = { Text(text = stringResource(R.string.add_to_queue)) },
                description = { Text(text = stringResource(R.string.add_to_queue_desc)) },
                icon = {
                  Icon(painter = painterResource(R.drawable.queue_music), contentDescription = null)
                },
                onClick = {
                  onDismiss()
                  playerConnection.addToQueue(songs.map { it.toMediaItem() })
                },
              )
            } else null,
            Material3MenuItemData(
              title = { Text(text = stringResource(R.string.add_to_playlist)) },
              description = { Text(text = stringResource(R.string.add_to_playlist_desc)) },
              icon = {
                Icon(painter = painterResource(R.drawable.playlist_add), contentDescription = null)
              },
              onClick = { showChoosePlaylistDialog = true },
            ),
            speedDialPinMenuItem(
              database = database,
              coroutineScope = coroutineScope,
              isPinned = isPinned,
              itemId = album.id,
              buildSpeedDialItem = {
                SpeedDialItem(
                  id = album.id,
                  secondaryId = album.album.playlistId,
                  title = album.album.title,
                  subtitle = album.artists.joinToString(", ") { it.name },
                  thumbnailUrl = album.album.thumbnailUrl,
                  type = "ALBUM",
                  explicit = album.album.explicit,
                )
              },
              onDismiss = onDismiss,
            ),
          )
      )
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }

    item {
      Material3MenuGroup(
        items =
          listOf(
            batchDownloadMenuItem(
              downloadState = downloadState,
              onRemoveClick = { removeDownloadRequests(context, songIds) },
              onStartDownload = {
                enqueueDownloadRequests(context, songs.map { it.id to it.song.title })
              },
            )
          )
      )
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }

    item {
      Material3MenuGroup(
        items =
          listOf(
            Material3MenuItemData(
              title = { Text(text = stringResource(R.string.view_artist)) },
              description = { Text(text = album.artists.joinToString { it.name }) },
              icon = {
                Icon(painter = painterResource(R.drawable.artist), contentDescription = null)
              },
              onClick = {
                if (album.artists.size == 1) {
                  navController.navigate("artist/${album.artists[0].id}")
                  onDismiss()
                } else {
                  showSelectArtistDialog = true
                }
              },
            ),
            Material3MenuItemData(
              title = { Text(text = stringResource(R.string.refetch)) },
              description = { Text(text = stringResource(R.string.refetch_desc)) },
              icon = {
                Icon(
                  painter = painterResource(R.drawable.sync),
                  contentDescription = null,
                  modifier = Modifier.graphicsLayer(rotationZ = rotationAnimation),
                )
              },
              onClick = {
                refetchIconDegree -= 360
                coroutineScope.launch(Dispatchers.IO) {
                  YouTube.album(album.id).onSuccess {
                    database.transaction { update(album.album, it, album.artists) }
                  }
                }
              },
            ),
          )
      )
    }
  }
}
