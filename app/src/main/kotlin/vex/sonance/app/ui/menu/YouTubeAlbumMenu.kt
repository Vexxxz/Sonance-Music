package vex.sonance.app.ui.menu

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import vex.sonance.app.db.entities.Song
import vex.sonance.app.db.entities.SpeedDialItem
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.playback.queues.YouTubeAlbumRadio
import vex.sonance.app.ui.component.ListDialog
import vex.sonance.app.ui.component.Material3MenuGroup
import vex.sonance.app.ui.component.Material3MenuItemData
import vex.sonance.app.ui.component.NewAction
import vex.sonance.app.ui.component.NewActionGrid
import vex.sonance.app.ui.component.SongListItem
import vex.sonance.app.ui.component.YouTubeListItem
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.utils.reportException
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.AlbumItem

/** Context menu sheet for a remote YouTube Music [AlbumItem]. */
@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("MutableCollectionMutableState")
@Composable
fun YouTubeAlbumMenu(
  albumItem: AlbumItem,
  navController: NavController,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val downloadUtil = LocalDownloadUtil.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val isGuest = LocalListenTogetherManager.current?.isGuestPlaybackRestricted == true
  val album by database.albumWithSongs(albumItem.id).collectAsState(initial = null)
  val isPinned by database.speedDialDao.isPinned(albumItem.id).collectAsState(initial = false)
  val coroutineScope = rememberCoroutineScope()

  LaunchedEffect(Unit) {
    database.album(albumItem.id).collect { existing ->
      if (existing == null) {
        YouTube.album(albumItem.id)
          .onSuccess { albumPage -> database.transaction { insert(albumPage) } }
          .onFailure { reportException(it) }
      }
    }
  }

  val albumSongs = album?.songs.orEmpty()
  val songIds = remember(albumSongs) { albumSongs.map { it.id } }
  val downloadState by rememberBatchDownloadState(songIds, downloadUtil)

  var showChoosePlaylistDialog by rememberSaveable { mutableStateOf(false) }
  var showErrorPlaylistAddDialog by rememberSaveable { mutableStateOf(false) }
  val notAddedList by remember { mutableStateOf(mutableListOf<Song>()) }

  AddToPlaylistDialog(
    isVisible = showChoosePlaylistDialog,
    songIdsHint = songIds,
    onGetSong = { playlist ->
      coroutineScope.launch(Dispatchers.IO) {
        playlist.playlist.browseId?.let { playlistId ->
          album?.album?.playlistId?.let { addPlaylistId ->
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

  var showSelectArtistDialog by rememberSaveable { mutableStateOf(false) }
  SelectArtistDialog(
    visible = showSelectArtistDialog,
    artists =
      album
        ?.artists
        .orEmpty()
        .distinctBy { it.id }
        .map {
          SelectableArtistOption(id = it.id, name = it.name)
        },
    showAvatar = false,
    onSelectArtist = { artistId ->
      showSelectArtistDialog = false
      onDismiss()
      navController.navigate("artist/$artistId")
    },
    onDismiss = { showSelectArtistDialog = false },
  )

  YouTubeListItem(
    item = albumItem,
    shape = MaterialTheme.shapes.large,
    color = Color.Transparent,
    badges = {},
    trailingContent = {
      IconButton(onClick = { database.query { album?.album?.toggleLike()?.let(::update) } }) {
        val bookmarked = album?.album?.bookmarkedAt != null
        Icon(
          painter =
            painterResource(if (bookmarked) R.drawable.favorite else R.drawable.favorite_border),
          tint = if (bookmarked) SonanceStageTokens.colors.error else SonanceStageTokens.colors.inkSecondary,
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
                  if (albumSongs.isNotEmpty()) {
                    playerConnection.playQueue(YouTubeAlbumRadio(albumItem.playlistId))
                  }
                },
              )
            } else null,
            shareTextAction(
              context = context,
              shareText = albumItem.shareLink,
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
                  album?.songs?.map { it.toMediaItem() }?.let(playerConnection::playNext)
                  onDismiss()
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
                  album?.songs?.map { it.toMediaItem() }?.let(playerConnection::addToQueue)
                  onDismiss()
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
              itemId = albumItem.id,
              buildSpeedDialItem = { SpeedDialItem.fromYTItem(albumItem) },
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
                enqueueDownloadRequests(context, albumSongs.map { it.id to it.song.title })
              },
            )
          )
      )
    }

    albumItem.artists?.let { artists ->
      item { Spacer(modifier = Modifier.height(12.dp)) }
      item {
        Material3MenuGroup(
          items =
            listOf(
              Material3MenuItemData(
                title = { Text(text = stringResource(R.string.view_artist)) },
                description = { Text(text = artists.joinToString { it.name }) },
                icon = {
                  Icon(painter = painterResource(R.drawable.artist), contentDescription = null)
                },
                onClick = {
                  if (artists.size == 1) {
                    navController.navigate("artist/${artists[0].id}")
                    onDismiss()
                  } else {
                    showSelectArtistDialog = true
                  }
                },
              )
            )
        )
      }
    }
  }
}
