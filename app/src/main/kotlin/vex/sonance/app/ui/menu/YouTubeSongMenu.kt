package vex.sonance.app.ui.menu

import android.annotation.SuppressLint
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalDownloadUtil
import vex.sonance.app.LocalListenTogetherManager
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.LocalRingtoneViewModel
import vex.sonance.app.LocalSyncUtils
import vex.sonance.app.R
import vex.sonance.app.constants.ListThumbnailSize
import vex.sonance.app.constants.ThumbnailCornerRadius
import vex.sonance.app.db.entities.SongEntity
import vex.sonance.app.db.entities.SpeedDialItem
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.listentogether.TrackInfo
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.models.toSongEntity
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.app.ui.component.LocalBottomSheetPageState
import vex.sonance.app.ui.component.Material3MenuGroup
import vex.sonance.app.ui.component.Material3MenuItemData
import vex.sonance.app.ui.component.NewAction
import vex.sonance.app.ui.component.NewActionGrid
import vex.sonance.app.ui.utils.ShowMediaInfo
import vex.sonance.app.ui.utils.resize
import vex.sonance.app.utils.joinByBullet
import vex.sonance.app.utils.makeTimeString
import vex.sonance.innertube.YouTube
import vex.sonance.innertube.models.SongItem

/**
 * Context menu sheet for a remote YouTube Music [SongItem], providing radio, queue, playlist, Speed
 * Dial, download, MP3 export, ringtone, artist/album navigation, and media info actions.
 */
@SuppressLint("MutableCollectionMutableState")
@Composable
fun YouTubeSongMenu(
  song: SongItem,
  navController: NavController,
  onDismiss: () -> Unit,
  onHistoryRemoved: () -> Unit = {},
  showSongHeader: Boolean = true,
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val librarySong by database.song(song.id).collectAsState(initial = null)
  val download by LocalDownloadUtil.current.getDownload(song.id).collectAsState(initial = null)
  val coroutineScope = rememberCoroutineScope()
  val syncUtils = LocalSyncUtils.current
  val listenTogetherManager = LocalListenTogetherManager.current
  val ringtoneViewModel = LocalRingtoneViewModel.current
  val bottomSheetPageState = LocalBottomSheetPageState.current

  val isGuest = listenTogetherManager?.isGuestPlaybackRestricted == true
  val isPinned by database.speedDialDao.isPinned(song.id).collectAsState(initial = false)
  val artists = remember {
    song.artists.mapNotNull {
      it.id?.let { artistId -> MediaMetadata.Artist(id = artistId, name = it.name) }
    }
  }

  val exportState = rememberAudioExportState(listOf(song.id))
  val exportTrackSpec =
    remember(song, artists) {
      ExportTrackSpec(
        songId = song.id,
        title = song.title,
        artist = artists.joinToString(", ") { it.name },
        album = song.album?.name.orEmpty(),
        artworkUrl = song.thumbnail,
        durationSeconds = song.duration,
      )
    }

  var showReExportDialog by remember { mutableStateOf(false) }
  ReExportConfirmDialog(
    visible = showReExportDialog,
    onConfirm = {
      showReExportDialog = false
      startAudioExport(
        context = context,
        directoryUri = exportState.directoryUri,
        tracks = listOf(exportTrackSpec),
        dismissOnMissingDir = true,
        dismissOnStart = true,
        onDismiss = onDismiss,
      )
    },
    onDismiss = { showReExportDialog = false },
  )

  var showChoosePlaylistDialog by rememberSaveable { mutableStateOf(false) }
  AddToPlaylistDialog(
    isVisible = showChoosePlaylistDialog,
    songIdsHint = listOf(song.id),
    onGetSong = { playlist ->
      database.withTransaction { insert(song.toMediaMetadata()) }
      coroutineScope.launch(Dispatchers.IO) {
        playlist.playlist.browseId?.let { browseId -> YouTube.addToPlaylist(browseId, song.id) }
      }
      listOf(song.id)
    },
    onDismiss = { showChoosePlaylistDialog = false },
  )

  var showSelectArtistDialog by rememberSaveable { mutableStateOf(false) }
  SelectArtistDialog(
    visible = showSelectArtistDialog,
    artists = artists.map { SelectableArtistOption(id = it.id.orEmpty(), name = it.name) },
    showAvatar = false,
    onSelectArtist = { artistId ->
      navController.navigate("artist/$artistId")
      showSelectArtistDialog = false
      onDismiss()
    },
    onDismiss = { showSelectArtistDialog = false },
  )

  if (showSongHeader) {
    ListItem(
      headlineContent = {
        Text(
          text = song.title,
          modifier = Modifier.basicMarquee(),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      },
      supportingContent = {
        Text(
          text =
            joinByBullet(
              song.artists.joinToString { it.name },
              song.duration?.let { makeTimeString(it * 1000L) },
            )
        )
      },
      leadingContent = {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(ListThumbnailSize).clip(RoundedCornerShape(ThumbnailCornerRadius)),
        ) {
          AsyncImage(
            model = song.thumbnail,
            contentDescription = null,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(ThumbnailCornerRadius)),
          )
        }
      },
      trailingContent = {
        IconButton(
          onClick = {
            database.transaction {
              val current = librarySong
              val updated: SongEntity =
                if (current == null) {
                  insert(song.toMediaMetadata(), SongEntity::toggleLike)
                  song.toMediaMetadata().toSongEntity().let(SongEntity::toggleLike)
                } else {
                  current.song.toggleLike().also(::update)
                }
              syncUtils.likeSong(updated)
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
    Spacer(modifier = Modifier.height(12.dp))
  }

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
                icon = { MenuActionGridIcon(R.drawable.radio) },
                text = stringResource(R.string.start_radio),
                onClick = {
                  playerConnection.playQueue(YouTubeQueue.radio(song.toMediaMetadata()))
                  onDismiss()
                },
              )
            } else null,
            NewAction(
              icon = { MenuActionGridIcon(R.drawable.playlist_add) },
              text = stringResource(R.string.add_to_playlist),
              onClick = { showChoosePlaylistDialog = true },
            ),
            shareTextAction(context = context, shareText = song.shareLink, onDismiss = onDismiss),
          ),
        columns = 3,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp),
      )
    }

    item {
      Material3MenuGroup(
        items =
          listOfNotNull(
            if (isGuest && listenTogetherManager != null) {
              Material3MenuItemData(
                title = { Text(text = stringResource(R.string.suggest_to_host)) },
                icon = {
                  Icon(painter = painterResource(R.drawable.queue_music), contentDescription = null)
                },
                onClick = {
                  val durationMs = song.duration?.takeIf { it > 0 }?.let { it * 1000L } ?: 180_000L
                  listenTogetherManager.suggestTrack(
                    TrackInfo(
                      id = song.id,
                      title = song.title,
                      artist = artists.joinToString(", ") { it.name },
                      album = song.album?.name,
                      duration = durationMs,
                      thumbnail = song.thumbnail,
                    )
                  )
                  onDismiss()
                },
              )
            } else null,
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
                  playerConnection.playNext(
                    song.copy(thumbnail = song.thumbnail.resize(1200, 1200)).toMediaItem()
                  )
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
                  playerConnection.addToQueue(song.toMediaItem())
                  onDismiss()
                },
              )
            } else null,
          )
      )
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }

    item {
      Material3MenuGroup(
        items =
          buildList {
            song.historyRemoveToken?.let { removeToken ->
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.remove_from_history)) },
                  icon = {
                    Icon(painter = painterResource(R.drawable.delete), contentDescription = null)
                  },
                  onClick = {
                    coroutineScope.launch {
                      YouTube.feedback(listOf(removeToken))
                      delay(500)
                      onHistoryRemoved()
                      onDismiss()
                    }
                  },
                )
              )
            }
            add(
              speedDialPinMenuItem(
                database = database,
                coroutineScope = coroutineScope,
                isPinned = isPinned,
                itemId = song.id,
                useStringResources = true,
                buildSpeedDialItem = { SpeedDialItem.fromYTItem(song) },
                onDismiss = onDismiss,
              )
            )
          }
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
              songId = song.id,
              songTitle = song.title,
              onBeforeStartDownload = { database.transaction { insert(song.toMediaMetadata()) } },
            )
          )
      )
    }

    if (exportState.enabled) {
      item { Spacer(modifier = Modifier.height(12.dp)) }
      item {
        Material3MenuGroup(
          items =
            listOf(
              audioExportMenuItem(
                exportState = exportState,
                showProgressLabel = false,
                onReExportClick = { showReExportDialog = true },
                onExportClick = {
                  startAudioExport(
                    context = context,
                    directoryUri = exportState.directoryUri,
                    tracks = listOf(exportTrackSpec),
                    dismissOnMissingDir = true,
                    dismissOnStart = true,
                    onDismiss = onDismiss,
                  )
                },
              )
            )
        )
      }
    }

    item { Spacer(modifier = Modifier.height(12.dp)) }

    item {
      Material3MenuGroup(
        items =
          listOf(
            setAsRingtoneMenuItem(
              context = context,
              ringtoneViewModel = ringtoneViewModel,
              songId = song.id,
              title = song.title,
              artist = song.artists.joinToString { it.name },
              duration = song.duration ?: 0,
              onDismiss = onDismiss,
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
                  description = { Text(text = song.artists.joinToString { it.name }) },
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
            }
            song.album?.let { album ->
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.view_album)) },
                  description = { Text(text = album.name) },
                  icon = {
                    Icon(painter = painterResource(R.drawable.album), contentDescription = null)
                  },
                  onClick = {
                    navController.navigate("album/${album.id}")
                    onDismiss()
                  },
                )
              )
            }
            add(
              detailsMenuItem {
                onDismiss()
                bottomSheetPageState.show { ShowMediaInfo(song.id) }
              }
            )
          }
      )
    }
  }
}
