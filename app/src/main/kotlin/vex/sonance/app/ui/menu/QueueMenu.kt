package vex.sonance.app.ui.menu

import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.offline.DownloadService
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalDownloadUtil
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.LocalSyncUtils
import vex.sonance.app.R
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.ExoDownloadService
import vex.sonance.app.playback.MusicService
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.app.ui.component.BottomSheetState
import vex.sonance.app.ui.component.Material3MenuGroup
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.component.Material3MenuItemData
import vex.sonance.app.ui.component.MediaMetadataListItem
import vex.sonance.app.ui.component.NewAction
import vex.sonance.app.ui.component.NewActionGrid
import vex.sonance.innertube.YouTube

/** Context menu for an individual track inside the playback [Queue] or automix list. */
@Composable
fun QueueMenu(
  mediaMetadata: MediaMetadata?,
  navController: NavController,
  playerBottomSheetState: BottomSheetState,
  onShowDetailsDialog: () -> Unit,
  onDismiss: () -> Unit,
) {
  mediaMetadata ?: return
  val context = LocalContext.current
  val database = LocalDatabase.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val coroutineScope = rememberCoroutineScope()
  val syncUtils = LocalSyncUtils.current

  val librarySong by database.song(mediaMetadata.id).collectAsState(initial = null)
  val download by
    LocalDownloadUtil.current.getDownload(mediaMetadata.id).collectAsState(initial = null)

  var refetchIconDegree by remember { mutableFloatStateOf(0f) }
  val rotationAnimation by
    animateFloatAsState(targetValue = refetchIconDegree, animationSpec = tween(800), label = "")

  val artists = remember(mediaMetadata.artists) { mediaMetadata.artists.filter { it.id != null } }

  var showChoosePlaylistDialog by rememberSaveable { mutableStateOf(false) }
  AddToPlaylistDialog(
    isVisible = showChoosePlaylistDialog,
    songIdsHint = listOf(mediaMetadata.id),
    onGetSong = { playlist ->
      database.transaction { insert(mediaMetadata) }
      coroutineScope.launch(Dispatchers.IO) {
        playlist.playlist.browseId?.let { YouTube.addToPlaylist(it, mediaMetadata.id) }
      }
      listOf(mediaMetadata.id)
    },
    onDismiss = { showChoosePlaylistDialog = false },
  )

  var showSelectArtistDialog by rememberSaveable { mutableStateOf(false) }
  SelectArtistDialog(
    visible = showSelectArtistDialog,
    artists = artists.map { SelectableArtistOption(id = it.id.orEmpty(), name = it.name) },
    showAvatar = true,
    onSelectArtist = { artistId ->
      navController.navigate("artist/$artistId")
      showSelectArtistDialog = false
      playerBottomSheetState.collapseSoft()
      onDismiss()
    },
    onDismiss = { showSelectArtistDialog = false },
  )

  MediaMetadataListItem(
    mediaMetadata = mediaMetadata,
    shape = MaterialTheme.shapes.large,
    color = Color.Transparent,
    trailingContent = {
      IconButton(
        onClick = {
          coroutineScope.launch(Dispatchers.IO) {
            database.transaction {
              if (librarySong == null) insert(mediaMetadata)
            }
            database.song(mediaMetadata.id).firstOrNull()?.let { song ->
              val updated = song.song.toggleLike()
              database.query { update(updated) }
              syncUtils.likeSong(updated)
            }
          }
        }
      ) {
        Icon(
          painter =
            painterResource(
              if (librarySong?.song?.liked == true) R.drawable.favorite
              else R.drawable.favorite_border
            ),
          tint =
            if (librarySong?.song?.liked == true) SonanceStageTokens.colors.error
            else SonanceStageTokens.colors.inkSecondary,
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
          listOf(
            NewAction(
              icon = { MenuActionGridIcon(R.drawable.radio) },
              text = stringResource(R.string.start_an_radio),
              onClick = {
                onDismiss()
                playerConnection.playQueue(YouTubeQueue.radio(mediaMetadata))
              },
            ),
            NewAction(
              icon = { MenuActionGridIcon(R.drawable.playlist_add) },
              text = stringResource(R.string.add_to_an_playlist),
              onClick = { showChoosePlaylistDialog = true },
            ),
            shareTextAction(
              context = context,
              shareText = "https://music.youtube.com/watch?v=${mediaMetadata.id}",
              onDismiss = onDismiss,
            ),
          ),
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp),
      )
    }

    item {
      Material3MenuGroup(
        items =
          listOf(
            Material3MenuItemData(
              title = { Text(text = stringResource(R.string.play_next)) },
              description = { Text(text = stringResource(R.string.play_next_desc)) },
              icon = {
                Icon(painter = painterResource(R.drawable.playlist_play), contentDescription = null)
              },
              onClick = {
                onDismiss()
                val item = librarySong?.toMediaItem() ?: mediaMetadata.toMediaItem()
                playerConnection.playNext(item)
              },
            ),
            Material3MenuItemData(
              title = { Text(text = stringResource(R.string.add_to_queue)) },
              description = { Text(text = stringResource(R.string.add_to_queue_desc)) },
              icon = {
                Icon(painter = painterResource(R.drawable.queue_music), contentDescription = null)
              },
              onClick = {
                onDismiss()
                val item = librarySong?.toMediaItem() ?: mediaMetadata.toMediaItem()
                playerConnection.addToQueue(item)
              },
            ),
          )
      )
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }

    item {
      Material3MenuGroup(
        items =
          listOf(
            downloadSongMenuItem(
              context = context,
              downloadState = download?.state,
              songId = mediaMetadata.id,
              songTitle = mediaMetadata.title,
              iconSize = 24.dp,
              onBeforeStartDownload = { database.transaction { insert(mediaMetadata) } },
            )
          )
      )
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }

    item {
      Material3MenuGroup(
        items =
          buildList {
            if (artists.isNotEmpty()) {
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.view_artist)) },
                  description = {
                    Text(
                      text = mediaMetadata.artists.joinToString { it.name },
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  },
                  icon = {
                    Icon(
                      painter = painterResource(R.drawable.artist),
                      contentDescription = null,
                      modifier = Modifier.size(24.dp),
                    )
                  },
                  onClick = {
                    if (mediaMetadata.artists.size == 1) {
                      navController.navigate("artist/${mediaMetadata.artists[0].id}")
                      playerBottomSheetState.collapseSoft()
                      onDismiss()
                    } else {
                      showSelectArtistDialog = true
                    }
                  },
                )
              )
            }
            mediaMetadata.album?.let { album ->
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.view_album)) },
                  description = {
                    Text(text = album.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  },
                  icon = {
                    Icon(
                      painter = painterResource(R.drawable.album),
                      contentDescription = null,
                      modifier = Modifier.size(24.dp),
                    )
                  },
                  onClick = {
                    navController.navigate("album/${album.id}")
                    playerBottomSheetState.collapseSoft()
                    onDismiss()
                  },
                )
              )
            }
          }
      )
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }

    item {
      Material3MenuGroup(
        items =
          listOf(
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
                DownloadService.sendRemoveDownload(
                  context,
                  ExoDownloadService::class.java,
                  mediaMetadata.id,
                  false,
                )
                context.startService(
                  Intent(context, MusicService::class.java).apply {
                    action = "vex.sonance.app.ACTION_CLEAR_SONG_CACHE"
                    putExtra("songId", mediaMetadata.id)
                  }
                )
                coroutineScope.launch(Dispatchers.IO) {
                  database.query { deleteFormat(mediaMetadata.id) }
                  YouTube.queue(listOf(mediaMetadata.id)).onSuccess { queue ->
                    val newSong = queue.firstOrNull()
                    if (newSong != null && librarySong != null) {
                      database.transaction { update(librarySong!!, newSong.toMediaMetadata()) }
                    }
                  }
                }
              },
            ),
            detailsMenuItem(iconSize = 24.dp) {
              onShowDetailsDialog()
              onDismiss()
            },
          )
      )
    }
  }
}
