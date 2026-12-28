package vex.sonance.app.ui.menu

import android.content.Intent
import android.widget.Toast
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.media3.exoplayer.offline.DownloadService
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalDownloadUtil
import vex.sonance.app.LocalListenTogetherManager
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.LocalRingtoneViewModel
import vex.sonance.app.LocalSyncUtils
import vex.sonance.app.R
import vex.sonance.app.db.entities.ArtistEntity
import vex.sonance.app.db.entities.Event
import vex.sonance.app.db.entities.PlaylistSong
import vex.sonance.app.db.entities.RecommendationExclusionEntity
import vex.sonance.app.db.entities.Song
import vex.sonance.app.db.entities.SpeedDialItem
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.generate.trackKeyOf
import vex.sonance.app.listentogether.TrackInfo
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.ExoDownloadService
import vex.sonance.app.playback.MusicService
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.app.ui.component.HeartBurstIcon
import vex.sonance.app.ui.component.ListDialog
import vex.sonance.app.ui.component.LocalBottomSheetPageState
import vex.sonance.app.ui.component.Material3MenuGroup
import vex.sonance.app.ui.component.Material3MenuItemData
import vex.sonance.app.ui.component.NewAction
import vex.sonance.app.ui.component.NewActionGrid
import vex.sonance.app.ui.component.SongListItem
import vex.sonance.app.ui.component.TextFieldDialog
import vex.sonance.app.ui.utils.ShowMediaInfo
import vex.sonance.app.utils.shareLocalAudio
import vex.sonance.app.viewmodels.CachePlaylistViewModel
import vex.sonance.innertube.YouTube

/**
 * Context menu sheet for a library [Song], exposing playback actions, playlist & Speed Dial
 * management, download/MP3 export, ringtone trimming, taste exclusion, metadata editing, and info.
 */
@Composable
fun SongMenu(
  originalSong: Song,
  event: Event? = null,
  navController: NavController,
  playlistSong: PlaylistSong? = null,
  playlistBrowseId: String? = null,
  onDismiss: () -> Unit,
  isFromCache: Boolean = false,
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val songState = database.song(originalSong.id).collectAsState(initial = originalSong)
  val song = songState.value ?: originalSong
  val download by
    LocalDownloadUtil.current.getDownload(originalSong.id).collectAsState(initial = null)
  val coroutineScope = rememberCoroutineScope()
  val syncUtils = LocalSyncUtils.current
  val listenTogetherManager = LocalListenTogetherManager.current
  val ringtoneViewModel = LocalRingtoneViewModel.current
  val cacheViewModel = hiltViewModel<CachePlaylistViewModel>()
  val bottomSheetPageState = LocalBottomSheetPageState.current

  val isGuest = listenTogetherManager?.isGuestPlaybackRestricted == true
  val isPinned by database.speedDialDao.isPinned(song.id).collectAsState(initial = false)
  val artistNames = remember(song) { song.artists.joinToString(", ") { it.name } }
  val trackKey = remember(song) { trackKeyOf(song.song.title, artistNames) }

  val isExcludedFromRecommendations by
    produceState(initialValue = false, song.id) {
      value =
        withContext(Dispatchers.IO) { database.recommendationExclusionDao.isExcluded(trackKey) }
    }

  val orderedArtists by
    produceState(initialValue = emptyList<ArtistEntity>(), song) {
      value =
        withContext(Dispatchers.IO) {
          database
            .songArtistMap(song.id)
            .sortedBy { it.position }
            .mapNotNull { map -> song.artists.firstOrNull { it.id == map.artistId } }
        }
    }

  val exportState = rememberAudioExportState(listOf(song.id), singleSongId = song.id)
  val exportTrackSpec =
    remember(song, artistNames) {
      ExportTrackSpec(
        songId = song.id,
        title = song.song.title,
        artist = artistNames,
        album = song.song.albumName.orEmpty(),
        artworkUrl = song.thumbnailUrl.orEmpty(),
        durationSeconds = song.song.duration,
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

  var refetchIconDegree by remember { mutableFloatStateOf(0f) }
  val rotationAnimation by
    animateFloatAsState(targetValue = refetchIconDegree, animationSpec = tween(800), label = "")

  var showEditDialog by rememberSaveable { mutableStateOf(false) }
  val textFieldValueSaver: Saver<TextFieldValue, *> =
    Saver(save = { it.text }, restore = { text -> TextFieldValue(text, TextRange(text.length)) })
  var titleField by
    rememberSaveable(stateSaver = textFieldValueSaver) {
      mutableStateOf(TextFieldValue(song.song.title))
    }
  var artistField by
    rememberSaveable(stateSaver = textFieldValueSaver) {
      mutableStateOf(TextFieldValue(song.artists.firstOrNull()?.name.orEmpty()))
    }

  if (showEditDialog) {
    TextFieldDialog(
      icon = { Icon(painter = painterResource(R.drawable.edit), contentDescription = null) },
      title = { Text(text = stringResource(R.string.edit_song)) },
      textFields =
        listOf(
          stringResource(R.string.song_title) to titleField,
          stringResource(R.string.artist_name) to artistField,
        ),
      onTextFieldsChange = { index, newValue ->
        if (index == 0) titleField = newValue else artistField = newValue
      },
      onDoneMultiple = { values ->
        coroutineScope.launch {
          database.query {
            update(song.song.copy(title = values[0]))
            song.artists.firstOrNull()?.let { artist -> update(artist.copy(name = values[1])) }
          }
          showEditDialog = false
          onDismiss()
        }
      },
      onDismiss = { showEditDialog = false },
    )
  }

  var showChoosePlaylistDialog by rememberSaveable { mutableStateOf(false) }
  var showErrorPlaylistAddDialog by rememberSaveable { mutableStateOf(false) }

  AddToPlaylistDialog(
    isVisible = showChoosePlaylistDialog,
    songIdsHint = listOf(song.id),
    onGetSong = { playlist ->
      coroutineScope.launch(Dispatchers.IO) {
        playlist.playlist.browseId?.let { browseId -> YouTube.addToPlaylist(browseId, song.id) }
      }
      listOf(song.id)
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
      items(listOf(song)) { item -> SongListItem(song = item) }
    }
  }

  var showSelectArtistDialog by rememberSaveable { mutableStateOf(false) }
  SelectArtistDialog(
    visible = showSelectArtistDialog,
    artists =
      song.artists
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

  SongListItem(
    song = song,
    badges = {},
    shape = MaterialTheme.shapes.large,
    color = Color.Transparent,
    isSwipeable = false,
    trailingContent = {
      IconButton(
        onClick = {
          val toggled = song.song.toggleLike()
          database.query { update(toggled) }
          syncUtils.likeSong(toggled)
        }
      ) {
        HeartBurstIcon(isLiked = song.song.liked, iconSize = 24.dp)
      }
    },
  )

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
            if (!isGuest && !song.song.isLocal) {
              NewAction(
                icon = { MenuActionGridIcon(R.drawable.radio) },
                text = stringResource(R.string.start_radio),
                onClick = {
                  onDismiss()
                  playerConnection.playQueue(YouTubeQueue.radio(song.toMediaMetadata()))
                },
              )
            } else null,
            NewAction(
              icon = { MenuActionGridIcon(R.drawable.playlist_add) },
              text = stringResource(R.string.add_to_playlist),
              onClick = { showChoosePlaylistDialog = true },
            ),
            NewAction(
              icon = { MenuActionGridIcon(R.drawable.share, size = 22.dp) },
              text = stringResource(R.string.share),
              onClick = {
                onDismiss()
                if (song.song.isLocal) {
                  shareLocalAudio(context, song.id, song.format?.mimeType)
                } else {
                  sharePlainText(context, "https://music.youtube.com/watch?v=${song.id}")
                }
              },
            ),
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
                  val durationMs =
                    if (song.song.duration > 0) song.song.duration.toLong() * 1000 else 180_000L
                  listenTogetherManager.suggestTrack(
                    TrackInfo(
                      id = song.id,
                      title = song.song.title,
                      artist = orderedArtists.joinToString(", ") { it.name },
                      album = song.song.albumName,
                      duration = durationMs,
                      thumbnail = song.thumbnailUrl,
                    )
                  )
                  onDismiss()
                },
              )
            } else null,
            Material3MenuItemData(
              title = { Text(text = stringResource(R.string.edit)) },
              description = { Text(text = stringResource(R.string.edit_song)) },
              icon = {
                Icon(painter = painterResource(R.drawable.edit), contentDescription = null)
              },
              onClick = { showEditDialog = true },
            ),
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
                  playerConnection.playNext(song.toMediaItem())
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
                  playerConnection.addToQueue(song.toMediaItem())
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
            add(
              speedDialPinMenuItem(
                database = database,
                coroutineScope = coroutineScope,
                isPinned = isPinned,
                itemId = song.id,
                buildSpeedDialItem = {
                  SpeedDialItem(
                    id = song.id,
                    title = song.song.title,
                    subtitle = artistNames,
                    thumbnailUrl = song.thumbnailUrl,
                    type = "SONG",
                    explicit = song.song.explicit,
                  )
                },
                onDismiss = onDismiss,
              )
            )
            add(
              Material3MenuItemData(
                title = {
                  Text(
                    text =
                      stringResource(
                        if (song.song.hideFromQuickPicks) R.string.unhide_from_home
                        else R.string.hide_from_home
                      )
                  )
                },
                description = { Text(text = stringResource(R.string.hide_from_home_desc)) },
                icon = {
                  Icon(
                    painter =
                      painterResource(
                        if (song.song.hideFromQuickPicks) R.drawable.visibility
                        else R.drawable.visibility_off
                      ),
                    contentDescription = null,
                  )
                },
                onClick = {
                  database.query { update(song.song.toggleHideFromQuickPicks()) }
                  onDismiss()
                },
              )
            )
            add(
              Material3MenuItemData(
                title = {
                  Text(
                    text =
                      if (isExcludedFromRecommendations) "Allow in recommendations"
                      else "Never recommend again"
                  )
                },
                description = {
                  Text(
                    text =
                      if (isExcludedFromRecommendations)
                        "Remove exclusion from taste recommendations"
                      else "Exclude track from local taste recommendations"
                  )
                },
                icon = {
                  Icon(
                    painter =
                      painterResource(
                        if (isExcludedFromRecommendations) R.drawable.remove else R.drawable.close
                      ),
                    contentDescription = null,
                  )
                },
                onClick = {
                  coroutineScope.launch(Dispatchers.IO) {
                    if (isExcludedFromRecommendations) {
                      database.recommendationExclusionDao.delete(trackKey)
                    } else {
                      database.recommendationExclusionDao.upsert(
                        RecommendationExclusionEntity(
                          trackKey = trackKey,
                          excludedAtMillis = System.currentTimeMillis(),
                          trackName = song.song.title,
                          artistName = artistNames,
                        )
                      )
                    }
                  }
                  Toast.makeText(
                      context,
                      if (isExcludedFromRecommendations) "Track re-allowed in recommendations"
                      else "Track excluded from recommendations",
                      Toast.LENGTH_SHORT,
                    )
                    .show()
                  onDismiss()
                },
              )
            )
            event?.let {
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.remove_from_history)) },
                  icon = {
                    Icon(painter = painterResource(R.drawable.delete), contentDescription = null)
                  },
                  onClick = {
                    onDismiss()
                    database.query { delete(it) }
                  },
                )
              )
            }
            playlistSong?.let { pSong ->
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.remove_from_playlist)) },
                  icon = {
                    Icon(painter = painterResource(R.drawable.delete), contentDescription = null)
                  },
                  onClick = {
                    database.transaction {
                      coroutineScope.launch {
                        playlistBrowseId?.let { playlistId ->
                          pSong.map.setVideoId?.let { setVideoId ->
                            YouTube.removeFromPlaylist(playlistId, pSong.map.songId, setVideoId)
                          }
                        }
                      }
                      move(pSong.map.playlistId, pSong.map.position, Int.MAX_VALUE)
                      delete(pSong.map.copy(position = Int.MAX_VALUE))
                    }
                    onDismiss()
                  },
                )
              )
            }
            if (isFromCache) {
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.remove_from_cache)) },
                  icon = {
                    Icon(painter = painterResource(R.drawable.delete), contentDescription = null)
                  },
                  onClick = {
                    onDismiss()
                    cacheViewModel.removeSongFromCache(song.id)
                  },
                )
              )
            }
          }
      )
    }

    if (!song.song.isLocal) {
      item { Spacer(modifier = Modifier.height(12.dp)) }
      item {
        Material3MenuGroup(
          items =
            listOf(
              downloadSongMenuItem(
                context = context,
                downloadState = download?.state,
                songId = song.id,
                songTitle = song.song.title,
              )
            )
        )
      }
    }

    if (exportState.enabled && !song.song.isLocal) {
      item { Spacer(modifier = Modifier.height(12.dp)) }
      item {
        Material3MenuGroup(
          items =
            listOf(
              audioExportMenuItem(
                exportState = exportState,
                showProgressLabel = true,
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
              title = song.song.title,
              artist = song.artists.joinToString { it.name },
              duration = song.song.duration,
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
            add(
              Material3MenuItemData(
                title = { Text(text = stringResource(R.string.view_artist)) },
                description = { Text(text = song.artists.joinToString { it.name }) },
                icon = {
                  Icon(painter = painterResource(R.drawable.artist), contentDescription = null)
                },
                onClick = {
                  if (song.artists.size == 1) {
                    navController.navigate("artist/${song.artists[0].id}")
                    onDismiss()
                  } else {
                    showSelectArtistDialog = true
                  }
                },
              )
            )
            song.song.albumId?.let { albumId ->
              add(
                Material3MenuItemData(
                  title = { Text(text = stringResource(R.string.view_album)) },
                  description = { song.song.albumName?.let { Text(text = it) } },
                  icon = {
                    Icon(painter = painterResource(R.drawable.album), contentDescription = null)
                  },
                  onClick = {
                    onDismiss()
                    navController.navigate("album/$albumId")
                  },
                )
              )
            }
            if (!song.song.isLocal) {
              add(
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
                    cacheViewModel.removeSongFromCache(song.id)
                    DownloadService.sendRemoveDownload(
                      context,
                      ExoDownloadService::class.java,
                      song.id,
                      false,
                    )
                    context.startService(
                      Intent(context, MusicService::class.java).apply {
                        action = "vex.sonance.app.ACTION_CLEAR_SONG_CACHE"
                        putExtra("songId", song.id)
                      }
                    )
                    coroutineScope.launch(Dispatchers.IO) {
                      database.query { deleteFormat(song.id) }
                      YouTube.queue(listOf(song.id)).onSuccess { queue ->
                        queue.firstOrNull()?.let { newSong ->
                          database.transaction { update(song, newSong.toMediaMetadata()) }
                        }
                      }
                    }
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
