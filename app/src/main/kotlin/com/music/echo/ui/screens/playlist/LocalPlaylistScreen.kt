package echo.music.iad1tya.ui.screens.playlist

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.ui.component.reactiveTouchLoop
import echo.music.iad1tya.ui.theme.LocalSonancePalette
import echo.music.iad1tya.ui.theme.SonanceColors
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastForEachIndexed
import androidx.compose.ui.util.fastForEachReversed
import androidx.compose.ui.util.fastSumBy
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import com.music.innertube.utils.completed
import com.yalantis.ucrop.UCrop
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalDownloadUtil
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.LocalSyncUtils
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.DarkModeKey
import echo.music.iad1tya.constants.PlaylistEditLockKey
import echo.music.iad1tya.constants.PlaylistSongSortDescendingKey
import echo.music.iad1tya.constants.PlaylistSongSortType
import echo.music.iad1tya.constants.PlaylistSongSortTypeKey
import echo.music.iad1tya.constants.SwipeToRemoveSongKey
import echo.music.iad1tya.db.entities.Playlist
import echo.music.iad1tya.db.entities.PlaylistSong
import echo.music.iad1tya.db.entities.PlaylistSongMap
import echo.music.iad1tya.extensions.move
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.DownloadUtil
import echo.music.iad1tya.playback.ExoDownloadService
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.ui.component.ActionPromptDialog
import echo.music.iad1tya.ui.component.DefaultDialog
import echo.music.iad1tya.ui.component.DraggableScrollbar
import echo.music.iad1tya.ui.component.EmptyPlaceholder
import echo.music.iad1tya.ui.component.ExpandableText
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.OverlayEditButton
import echo.music.iad1tya.ui.component.SongListItem
import echo.music.iad1tya.ui.component.SortHeader
import echo.music.iad1tya.ui.component.TextFieldDialog
import echo.music.iad1tya.ui.menu.CustomThumbnailMenu
import echo.music.iad1tya.ui.menu.LocalPlaylistMenu
import echo.music.iad1tya.ui.menu.SelectionSongMenu
import echo.music.iad1tya.ui.menu.SongMenu
import echo.music.iad1tya.ui.screens.settings.DarkMode
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.launchSafely
import echo.music.iad1tya.utils.listItemShape
import echo.music.iad1tya.utils.makeTimeString
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference
import echo.music.iad1tya.utils.reportException
import echo.music.iad1tya.viewmodels.LocalPlaylistViewModel
import io.ktor.client.plugins.ClientRequestException
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@SuppressLint("RememberReturnType")
@OptIn(
  ExperimentalFoundationApi::class,
  ExperimentalMaterial3Api::class,
  ExperimentalMaterial3ExpressiveApi::class
)
@Composable
fun LocalPlaylistScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  viewModel: LocalPlaylistViewModel = hiltViewModel(),
) {
  val context = LocalContext.current
  val menuState = LocalMenuState.current
  val database = LocalDatabase.current
  val haptic = LocalHapticFeedback.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
  val palette = LocalSonancePalette.current

  val playlist by viewModel.playlist.collectAsState()
  val songs by viewModel.playlistSongs.collectAsState()

  val mutableSongs = remember { mutableStateListOf<PlaylistSong>() }
  val playlistLength = remember(songs) { songs.fastSumBy { it.song.song.duration } }
  val (sortType, onSortTypeChange) =
    rememberEnumPreference(PlaylistSongSortTypeKey, PlaylistSongSortType.CUSTOM)
  val (sortDescending, onSortDescendingChange) =
    rememberPreference(PlaylistSongSortDescendingKey, true)
  var locked by rememberPreference(PlaylistEditLockKey, defaultValue = true)

  val coroutineScope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  var isSearching by rememberSaveable { mutableStateOf(false) }
  var showSongPicker by rememberSaveable { mutableStateOf(false) }

  var query by
    rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }

  val filteredSongs =
    remember(songs, query) {
      if (query.text.isEmpty()) {
        songs
      } else {
        songs.filter { song ->
          song.song.song.title.contains(query.text, ignoreCase = true) ||
            song.song.artists.fastAny { it.name.contains(query.text, ignoreCase = true) }
        }
      }
    }

  val focusRequester = remember { FocusRequester() }
  LaunchedEffect(isSearching) {
    if (isSearching) {
      focusRequester.requestFocus()
    }
  }

  LaunchedEffect(songs) {
    if (songs.isNotEmpty()) {
      viewModel.fetchSuggestions()
    }
  }

  var inSelectMode by rememberSaveable { mutableStateOf(false) }
  val selection =
    rememberSaveable(
      saver =
        listSaver<MutableList<Int>, Int>(
          save = { it.toList() },
          restore = { it.toMutableStateList() }
        )
    ) {
      mutableStateListOf()
    }
  val onExitSelectionMode = {
    inSelectMode = false
    selection.clear()
  }

  val exportSuccessMsg = stringResource(R.string.export_successful)
  val exportCsvLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
      if (uri != null) {
        coroutineScope.launch(Dispatchers.IO) {
          try {
            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
              outputStream.bufferedWriter().use { writer ->
                writer.write("Title,Artist,Album,Duration,URL\n")
                songs.forEach { playlistSong ->
                  val song = playlistSong.song
                  val title = song.song.title.replace("\"", "\"\"")
                  val artist = song.artists.joinToString(", ") { it.name }.replace("\"", "\"\"")
                  val album = song.album?.title?.replace("\"", "\"\"") ?: ""
                  val duration = song.song.duration
                  val url = "https://music.youtube.com/watch?v=${song.song.id}"
                  writer.write("\"$title\",\"$artist\",\"$album\",$duration,$url\n")
                }
              }
            }
            withContext(Dispatchers.Main) { snackbarHostState.showSnackbar(exportSuccessMsg) }
          } catch (e: Exception) {
            reportException(e)
            withContext(Dispatchers.Main) {
              Toast.makeText(context, "Export failed", Toast.LENGTH_SHORT).show()
            }
          }
        }
      }
    }

  if (isSearching) {
    BackHandler {
      isSearching = false
      query = TextFieldValue()
    }
  } else if (inSelectMode) {
    BackHandler(onBack = onExitSelectionMode)
  }

  val downloadUtil = LocalDownloadUtil.current
  var downloadState by remember { mutableIntStateOf(Download.STATE_STOPPED) }

  val editable: Boolean = playlist?.playlist?.isEditable == true

  LaunchedEffect(songs) {
    selection.fastForEachReversed { mapId ->
      if (songs.find { it.map.id == mapId } == null) {
        selection.remove(Integer.valueOf(mapId))
      }
    }
  }

  LaunchedEffect(songs) {
    mutableSongs.apply {
      clear()
      addAll(songs)
    }
    if (songs.isEmpty()) {
      downloadState = Download.STATE_STOPPED
      return@LaunchedEffect
    }
    downloadUtil.downloads.collect { downloads ->
      downloadState = DownloadUtil.computeDownloadState(songs.map { it.song.id }, downloads)
    }
  }

  var showEditDialog by remember { mutableStateOf(false) }

  if (showEditDialog) {
    playlist?.playlist?.let { playlistEntity ->
      TextFieldDialog(
        icon = { Icon(painter = painterResource(R.drawable.edit), contentDescription = null) },
        title = { Text(text = stringResource(R.string.edit_playlist)) },
        onDismiss = { showEditDialog = false },
        initialTextFieldValue =
          TextFieldValue(playlistEntity.name, TextRange(playlistEntity.name.length)),
        onDone = { name ->
          database.query {
            update(playlistEntity.copy(name = name, lastUpdateTime = LocalDateTime.now()))
          }
          viewModel.viewModelScope.launch(Dispatchers.IO) {
            playlistEntity.browseId?.let { YouTube.renamePlaylist(it, name) }
          }
        },
      )
    }
  }

  var showRemoveDownloadDialog by remember { mutableStateOf(false) }

  if (showRemoveDownloadDialog) {
    DefaultDialog(
      onDismiss = { showRemoveDownloadDialog = false },
      content = {
        Text(
          text =
            stringResource(R.string.remove_download_playlist_confirm, playlist?.playlist!!.name),
          style = MaterialTheme.typography.bodyLarge,
          modifier = Modifier.padding(horizontal = 18.dp),
        )
      },
      buttons = {
        TextButton(
          onClick = { showRemoveDownloadDialog = false },
        ) {
          Text(text = stringResource(android.R.string.cancel))
        }

        TextButton(
          onClick = {
            showRemoveDownloadDialog = false
            if (!editable) {
              database.transaction { playlist?.id?.let { clearPlaylist(it) } }
            }
            songs.forEach { song ->
              DownloadService.sendRemoveDownload(
                context,
                ExoDownloadService::class.java,
                song.song.id,
                false
              )
            }
          }
        ) {
          Text(text = stringResource(android.R.string.ok))
        }
      },
    )
  }

  var showDeletePlaylistDialog by remember { mutableStateOf(false) }
  if (showDeletePlaylistDialog) {
    DefaultDialog(
      onDismiss = { showDeletePlaylistDialog = false },
      content = {
        Text(
          text = stringResource(R.string.delete_playlist_confirm, playlist?.playlist!!.name),
          style = MaterialTheme.typography.bodyLarge,
          modifier = Modifier.padding(horizontal = 18.dp)
        )
      },
      buttons = {
        TextButton(onClick = { showDeletePlaylistDialog = false }) {
          Text(text = stringResource(android.R.string.cancel))
        }
        TextButton(
          onClick = {
            showDeletePlaylistDialog = false
            database.query { playlist?.let { delete(it.playlist) } }
            viewModel.viewModelScope.launch(Dispatchers.IO) {
              playlist?.playlist?.browseId?.let { YouTube.deletePlaylist(it) }
            }
            navController.popBackStack()
          }
        ) {
          Text(text = stringResource(android.R.string.ok))
        }
      }
    )
  }

  val headerItems = 2
  val lazyListState = rememberLazyListState()
  var dragInfo by remember { mutableStateOf<Pair<Int, Int>?>(null) }
  val reorderableState =
    rememberReorderableLazyListState(
      lazyListState = lazyListState,
      scrollThresholdPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues()
    ) { from, to ->
      if (to.index >= headerItems && from.index >= headerItems) {
        val currentDragInfo = dragInfo
        dragInfo =
          if (currentDragInfo == null) {
            (from.index - headerItems) to (to.index - headerItems)
          } else {
            currentDragInfo.first to (to.index - headerItems)
          }

        mutableSongs.move(from.index - headerItems, to.index - headerItems)
      }
    }

  LaunchedEffect(reorderableState.isAnyItemDragging) {
    if (!reorderableState.isAnyItemDragging) {
      dragInfo?.let { (from, to) ->
        database.transaction { move(viewModel.playlistId, from, to) }

        if (viewModel.playlist.value?.playlist?.browseId != null) {
          viewModel.viewModelScope.launch(Dispatchers.IO) {
            val playlistSongMap = database.playlistSongMaps(viewModel.playlistId, 0)
            val successorIndex = if (from > to) to else to + 1
            val successorSetVideoId = playlistSongMap.getOrNull(successorIndex)?.setVideoId

            playlistSongMap.getOrNull(from)?.setVideoId?.let { setVideoId ->
              YouTube.moveSongPlaylist(
                viewModel.playlist.value?.playlist?.browseId!!,
                setVideoId,
                successorSetVideoId
              )
            }
          }
        }

        dragInfo = null
      }
    }
  }

  val showTopBarTitle by remember { derivedStateOf { lazyListState.firstVisibleItemIndex > 0 } }

  Box(
    modifier = Modifier.fillMaxSize().background(palette.background),
  ) {
    LazyColumn(
      state = lazyListState,
      contentPadding =
        LocalPlayerAwareWindowInsets.current.union(WindowInsets.ime).asPaddingValues(),
    ) {
      playlist?.let { playlist ->
        if (playlist.songCount == 0 && (playlist.playlist.remoteSongCount ?: 0) == 0) {
          item(key = "empty_placeholder") {
            EmptyPlaceholder(
              icon = R.drawable.music_note,
              text = stringResource(R.string.playlist_is_empty),
              modifier = Modifier.animateItem()
            )
          }
        } else {
          if (!isSearching) {
            item(key = "playlist_header") {
              LocalPlaylistHeader(
                playlist = playlist,
                songs = songs,
                onShowEditDialog = { showEditDialog = true },
                onShowRemoveDownloadDialog = { showRemoveDownloadDialog = true },
                onshowDeletePlaylistDialog = { showDeletePlaylistDialog = true },
                onStartSearch = { isSearching = true },
                onExport = {
                  exportCsvLauncher.launchSafely("${playlist.playlist.name}_export.csv", context)
                },
                snackbarHostState = snackbarHostState,
                modifier = Modifier.animateItem()
              )
            }
          }

          item(key = "controls_row") {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).animateItem(),
            ) {
              SortHeader(
                sortType = sortType,
                sortDescending = sortDescending,
                onSortTypeChange = onSortTypeChange,
                onSortDescendingChange = onSortDescendingChange,
                sortTypeText = { sortType ->
                  when (sortType) {
                    PlaylistSongSortType.CUSTOM -> R.string.sort_by_custom
                    PlaylistSongSortType.CREATE_DATE -> R.string.sort_by_create_date
                    PlaylistSongSortType.NAME -> R.string.sort_by_name
                    PlaylistSongSortType.ARTIST -> R.string.sort_by_artist
                    PlaylistSongSortType.PLAY_TIME -> R.string.sort_by_play_time
                  }
                },
                modifier = Modifier.weight(1f),
              )
              if (editable) {
                Surface(
                  onClick = { locked = !locked },
                  shape = RoundedCornerShape(10.dp),
                  color = if (locked) palette.surface else palette.accent.copy(alpha = 0.15f),
                  border = androidx.compose.foundation.BorderStroke(0.5.dp, if (locked) palette.border else palette.accent),
                  modifier = Modifier.size(36.dp)
                ) {
                  Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                      painter = painterResource(if (locked) R.drawable.lock else R.drawable.lock_open),
                      contentDescription = if (locked) "Buka kunci urutan" else "Kunci urutan",
                      tint = if (locked) palette.textLow else palette.accent,
                      modifier = Modifier.size(17.dp)
                    )
                  }
                }
              }
            }
          }
        }
      }

      itemsIndexed(
        items = if (isSearching) filteredSongs else mutableSongs,
        key = { _, song -> song.map.id },
      ) { index, song ->
        ReorderableItem(
          state = reorderableState,
          key = song.map.id,
        ) {
          val currentItem by rememberUpdatedState(song)

          fun deleteFromPlaylist() {
            database.transaction {
              coroutineScope.launch {
                playlist?.playlist?.browseId?.let { browseId ->
                  val setVideoId = getSetVideoId(currentItem.map.songId)
                  setVideoId?.setVideoId?.let { setVideoIdValue ->
                    YouTube.removeFromPlaylist(browseId, currentItem.map.songId, setVideoIdValue)
                  }
                }
              }
              move(currentItem.map.playlistId, currentItem.map.position, Int.MAX_VALUE)
              delete(currentItem.map.copy(position = Int.MAX_VALUE))
            }
          }

          val swipeRemoveEnabled by rememberPreference(SwipeToRemoveSongKey, defaultValue = false)
          val dismissBoxState =
            rememberSwipeToDismissBoxState(positionalThreshold = { totalDistance -> totalDistance })
          var processedDismiss by remember { mutableStateOf(false) }
          LaunchedEffect(dismissBoxState.currentValue) {
            val dv = dismissBoxState.currentValue
            if (
              swipeRemoveEnabled &&
                !processedDismiss &&
                (dv == SwipeToDismissBoxValue.StartToEnd || dv == SwipeToDismissBoxValue.EndToStart)
            ) {
              processedDismiss = true
              deleteFromPlaylist()
            }
            if (dv == SwipeToDismissBoxValue.Settled) {
              processedDismiss = false
            }
          }

          val onCheckedChange: (Boolean) -> Unit = {
            if (it) {
              selection.add(song.map.id)
            } else {
              selection.remove(Integer.valueOf(song.map.id))
            }
          }

          val content: @Composable () -> Unit = {
            SongListItem(
              song = song.song,
              isActive = song.song.id == mediaMetadata?.id,
              isPlaying = isPlaying,
              showInLibraryIcon = true,
              shape =
                listItemShape(
                  index = index,
                  count = if (isSearching) filteredSongs.size else mutableSongs.size
                ),
              trailingContent = {
                if (inSelectMode) {
                  Checkbox(
                    checked = selection.contains(song.map.id),
                    onCheckedChange = onCheckedChange
                  )
                } else {
                  IconButton(
                    onClick = {
                      menuState.show {
                        SongMenu(
                          originalSong = song.song,
                          playlistSong = song,
                          playlistBrowseId = playlist?.playlist?.browseId,
                          navController = navController,
                          onDismiss = menuState::dismiss,
                        )
                      }
                    },
                  ) {
                    Icon(
                      painter = painterResource(R.drawable.more_vert),
                      contentDescription = null,
                    )
                  }

                  if (
                    sortType == PlaylistSongSortType.CUSTOM &&
                      !locked &&
                      !inSelectMode &&
                      !isSearching &&
                      editable
                  ) {
                    Icon(
                      painter = painterResource(R.drawable.drag_handle),
                      contentDescription = null,
                      modifier = Modifier.draggableHandle().padding(12.dp)
                    )
                  }
                }
              },
              modifier =
                Modifier.fillMaxWidth()
                  .combinedClickable(
                    onClick = {
                      if (inSelectMode) {
                        onCheckedChange(!selection.contains(song.map.id))
                      } else if (song.song.id == mediaMetadata?.id) {
                        playerConnection.togglePlayPause()
                      } else {
                        playerConnection.playQueue(
                          ListQueue(
                            title = playlist!!.playlist.name,
                            items = songs.map { it.song.toMediaItem() },
                            startIndex = songs.indexOfFirst { it.map.id == song.map.id },
                          ),
                        )
                      }
                    },
                    onLongClick = {
                      if (!inSelectMode) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        inSelectMode = true
                        onCheckedChange(true)
                      }
                    },
                  ),
            )
          }

          if (locked || inSelectMode || !swipeRemoveEnabled) {
            Box(modifier = Modifier.animateItem()) { content() }
          } else {
            SwipeToDismissBox(
              state = dismissBoxState,
              backgroundContent = {},
              modifier = Modifier.animateItem()
            ) {
              content()
            }
          }
        }
      }

      item(key = "bottom_spacer") { Spacer(Modifier.height(50.dp)) }
    }

    DraggableScrollbar(
      modifier =
        Modifier.padding(
            LocalPlayerAwareWindowInsets.current.union(WindowInsets.ime).asPaddingValues()
          )
          .align(Alignment.CenterEnd),
      scrollState = lazyListState,
      headerItems = 2
    )

    TopAppBar(
      title = {
        if (inSelectMode) {
          Text(
            text = pluralStringResource(R.plurals.n_selected, selection.size, selection.size),
            color = palette.textHigh
          )
        } else if (isSearching) {
          TextField(
            value = query,
            onValueChange = { query = it },
            placeholder = {
              Text(
                text = stringResource(R.string.search),
                style = MaterialTheme.typography.titleLarge,
                color = palette.textLow
              )
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.titleLarge.copy(color = palette.textHigh),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            colors =
              TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
                cursorColor = palette.accent,
                focusedTextColor = palette.textHigh,
                unfocusedTextColor = palette.textHigh
              ),
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
          )
        } else if (showTopBarTitle) {
          Text(playlist?.playlist?.name.orEmpty(), color = palette.textHigh)
        }
      },
      navigationIcon = {
        if (inSelectMode) {
          IconButton(onClick = onExitSelectionMode) {
            Icon(
              painter = painterResource(R.drawable.close),
              contentDescription = null,
              tint = palette.textHigh
            )
          }
        } else {
          IconButton(
            onClick = {
              if (isSearching) {
                isSearching = false
                query = TextFieldValue()
              } else {
                navController.navigateUp()
              }
            },
            onLongClick = {
              if (!isSearching) {
                navController.backToMain()
              }
            }
          ) {
            Icon(
              painter = painterResource(R.drawable.arrow_back),
              contentDescription = null,
              tint = palette.textHigh
            )
          }
        }
      },
      actions = {
        if (inSelectMode) {
          Checkbox(
            checked = selection.size == songs.size && selection.isNotEmpty(),
            onCheckedChange = {
              if (selection.size == songs.size) {
                selection.clear()
              } else {
                selection.clear()
                selection.addAll(songs.map { it.map.id })
              }
            }
          )
          IconButton(
            enabled = selection.isNotEmpty(),
            onClick = {
              menuState.show {
                SelectionSongMenu(
                  songSelection =
                    selection.mapNotNull { mapId -> songs.find { it.map.id == mapId }?.song },
                  songPosition =
                    selection.mapNotNull { mapId -> songs.find { it.map.id == mapId }?.map },
                  onDismiss = menuState::dismiss,
                  clearAction = onExitSelectionMode
                )
              }
            }
          ) {
            Icon(
              painter = painterResource(R.drawable.more_vert),
              contentDescription = null,
              tint = palette.textHigh
            )
          }
        } else if (!isSearching) {

          if (
            playlist?.playlist?.id?.startsWith("SPOTIFY_PLAYLIST_") == true ||
              playlist?.playlist?.id == "SPOTIFY_LIKED_SONGS"
          ) {
            var isSyncing by rememberSaveable { mutableStateOf(false) }
            IconButton(
              onClick = {
                isSyncing = true
                coroutineScope.launch {
                  val success = viewModel.syncWithSpotify()
                  isSyncing = false
                  if (success) {
                    android.widget.Toast.makeText(
                        context,
                        "Synced with Spotify successfully!",
                        android.widget.Toast.LENGTH_SHORT
                      )
                      .show()
                  } else {
                    android.widget.Toast.makeText(
                        context,
                        "Failed to sync with Spotify.",
                        android.widget.Toast.LENGTH_SHORT
                      )
                      .show()
                  }
                }
              },
              modifier =
                Modifier.background(
                  palette.card,
                  CircleShape
                )
            ) {
              if (isSyncing) {
                androidx.compose.material3.CircularProgressIndicator(
                  modifier = Modifier.padding(12.dp),
                  strokeWidth = 2.dp,
                  color = palette.accent
                )
              } else {
                Icon(
                  painter = painterResource(R.drawable.sync),
                  contentDescription = "Sync with Spotify",
                  tint = palette.textHigh
                )
              }
            }
          }
          IconButton(
            onClick = { isSearching = true },
            modifier =
              Modifier.background(
                palette.card,
                CircleShape
              )
          ) {
            Icon(
              painter = painterResource(R.drawable.search),
              contentDescription = null,
              tint = palette.textHigh
            )
          }
        }
      },
      colors =
        TopAppBarDefaults.topAppBarColors(
          containerColor = if (showTopBarTitle) palette.background else Color.Transparent,
          scrolledContainerColor = palette.surface,
          titleContentColor = palette.textHigh,
          navigationIconContentColor = palette.textHigh,
          actionIconContentColor = palette.textHigh
        )
    )

    SnackbarHost(
      hostState = snackbarHostState,
      modifier =
        Modifier.windowInsetsPadding(LocalPlayerAwareWindowInsets.current.union(WindowInsets.ime))
          .align(Alignment.BottomCenter),
    )
  }
}

@Composable
fun LocalPlaylistHeader(
  playlist: Playlist,
  songs: List<PlaylistSong>,
  onShowEditDialog: () -> Unit,
  onShowRemoveDownloadDialog: () -> Unit,
  onshowDeletePlaylistDialog: () -> Unit,
  onStartSearch: () -> Unit,
  onExport: () -> Unit,
  snackbarHostState: SnackbarHostState,
  modifier: Modifier,
) {
  val playerConnection = LocalPlayerConnection.current ?: return
  val context = LocalContext.current
  val database = LocalDatabase.current
  val menuState = LocalMenuState.current
  val syncUtils = LocalSyncUtils.current
  val scope = rememberCoroutineScope()
  val palette = LocalSonancePalette.current
  var showAiModifyDialog by rememberSaveable { mutableStateOf(false) }

  val playlistLength = remember(songs) { songs.fastSumBy { it.song.song.duration } }

  val downloadUtil = LocalDownloadUtil.current
  var downloadState by remember { mutableIntStateOf(Download.STATE_STOPPED) }

  val liked = playlist.playlist.bookmarkedAt != null
  val editable: Boolean = playlist.playlist.isEditable

  val overrideThumbnail = remember { mutableStateOf<String?>(null) }
  var isCustomThumbnail: Boolean =
    playlist.thumbnails.firstOrNull()?.let {
      it.contains("studio_square_thumbnail") || it.contains("content://com.echomusic.music")
    } ?: false

  val result = remember { mutableStateOf<Uri?>(null) }
  var pendingCropDestUri by remember { mutableStateOf<Uri?>(null) }
  var showEditNoteDialog by remember { mutableStateOf(false) }

  val cropLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
      if (res.resultCode == android.app.Activity.RESULT_OK) {
        val output = res.data?.let { UCrop.getOutput(it) } ?: pendingCropDestUri
        if (output != null) result.value = output
      }
    }

  val (darkMode, _) = rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.AUTO)

  val cropColor = MaterialTheme.colorScheme
  val darkTheme = darkMode == DarkMode.ON || (darkMode == DarkMode.AUTO && isSystemInDarkTheme())

  val editCoverTitle = stringResource(R.string.edit_playlist_cover)
  val playlistSyncedMsg = stringResource(R.string.playlist_synced)
  val pickLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      uri?.let { sourceUri ->
        val destFile =
          java.io.File(context.cacheDir, "playlist_cover_crop_${System.currentTimeMillis()}.jpg")
        val destUri =
          FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", destFile)
        pendingCropDestUri = destUri

        val options =
          UCrop.Options().apply {
            setCompressionFormat(Bitmap.CompressFormat.JPEG)
            setCompressionQuality(90)
            setHideBottomControls(true)
            setToolbarTitle(editCoverTitle)

            setStatusBarLight(!darkTheme)

            setToolbarColor(cropColor.surface.toArgb())
            setToolbarWidgetColor(cropColor.inverseSurface.toArgb())
            setRootViewBackgroundColor(cropColor.surface.toArgb())
            setLogoColor(cropColor.surface.toArgb())
          }

        val intent =
          UCrop.of(sourceUri, destUri)
            .withAspectRatio(1f, 1f)
            .withOptions(options)
            .getIntent(context)
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        cropLauncher.launch(intent)
      }
    }

  LaunchedEffect(result.value) {
    val uri = result.value ?: return@LaunchedEffect
    withContext(Dispatchers.IO) {
      when {
        playlist.playlist.browseId == null -> {
          overrideThumbnail.value = uri.toString()
          isCustomThumbnail = true

          database.query { update(playlist.playlist.copy(thumbnailUrl = uri.toString())) }
        }
        else -> {
          val bytes = uriToByteArray(context, uri)
          YouTube.uploadCustomThumbnailLink(playlist.playlist.browseId!!, bytes!!)
            .onSuccess { newThumbnailUrl ->
              overrideThumbnail.value = newThumbnailUrl
              isCustomThumbnail = true

              database.query { update(playlist.playlist.copy(thumbnailUrl = newThumbnailUrl)) }
            }
            .onFailure {
              if (it is ClientRequestException) {
                snackbarHostState.showSnackbar(
                  "Applied locally (${it.response.status.value} ${it.response.status.description})"
                )
              }
              reportException(it)

              overrideThumbnail.value = uri.toString()
              isCustomThumbnail = true
              database.query { update(playlist.playlist.copy(thumbnailUrl = uri.toString())) }
            }
        }
      }
    }
  }

  LaunchedEffect(songs) {
    if (songs.isEmpty()) {
      downloadState = Download.STATE_STOPPED
      return@LaunchedEffect
    }
    downloadUtil.downloads.collect { downloads ->
      downloadState = DownloadUtil.computeDownloadState(songs.map { it.song.id }, downloads)
    }
  }

  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
  ) {
    if (showEditNoteDialog) {
      ActionPromptDialog(
        title = stringResource(R.string.edit_playlist_cover),
        onDismiss = { showEditNoteDialog = false },
        onConfirm = {
          showEditNoteDialog = false
          pickLauncher.launchSafely(
            PickVisualMediaRequest(mediaType = ActivityResultContracts.PickVisualMedia.ImageOnly),
            context
          )
        },
        onCancel = { showEditNoteDialog = false }
      ) {
        if (playlist.playlist.browseId != null) {
          Text(
            text = stringResource(R.string.edit_playlist_cover_note),
            style = MaterialTheme.typography.bodyMedium
          )
          Spacer(Modifier.height(8.dp))
        }
        Text(
          text = stringResource(R.string.edit_playlist_cover_note_wait),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )
      }
    }

    // Split Sleeve Row: Cover on left, Metadata on right
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(16.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      // Sleeve Cover
      Box(
        modifier =
          Modifier.size(126.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(0.5.dp, palette.border, RoundedCornerShape(12.dp))
            .background(palette.card)
      ) {
        when (playlist.thumbnails.size) {
          0 -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              Icon(
                painter = painterResource(R.drawable.queue_music),
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = palette.textLow
              )
            }
          }
          1 -> {
            AsyncImage(
              model = overrideThumbnail.value ?: playlist.thumbnails[0],
              contentDescription = null,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize()
            )
            if (editable) {
              OverlayEditButton(
                visible = true,
                alignment = Alignment.BottomEnd,
                onClick = {
                  if (isCustomThumbnail) {
                    menuState.show {
                      CustomThumbnailMenu(
                        onEdit = {
                          pickLauncher.launchSafely(
                            PickVisualMediaRequest(
                              mediaType = ActivityResultContracts.PickVisualMedia.ImageOnly
                            ),
                            context
                          )
                        },
                        onRemove = {
                          when {
                            playlist.playlist.browseId == null -> {
                              overrideThumbnail.value = null
                              database.query { update(playlist.playlist.copy(thumbnailUrl = null)) }
                            }
                            else -> {
                              scope.launch(Dispatchers.IO) {
                                YouTube.removeThumbnailPlaylist(playlist.playlist.browseId!!)
                                  .onSuccess { newThumbnailUrl ->
                                    overrideThumbnail.value = newThumbnailUrl
                                    database.query {
                                      update(playlist.playlist.copy(thumbnailUrl = newThumbnailUrl))
                                    }
                                  }
                                  .onFailure {
                                    overrideThumbnail.value = null
                                    database.query {
                                      update(playlist.playlist.copy(thumbnailUrl = null))
                                    }
                                  }
                              }
                            }
                          }
                          isCustomThumbnail = false
                        },
                        onDismiss = menuState::dismiss
                      )
                    }
                  } else {
                    showEditNoteDialog = true
                  }
                }
              )
            }
          }
          else -> {
            Box(modifier = Modifier.fillMaxSize()) {
              listOf(
                Alignment.TopStart,
                Alignment.TopEnd,
                Alignment.BottomStart,
                Alignment.BottomEnd,
              ).fastForEachIndexed { index, alignment ->
                AsyncImage(
                  model = playlist.thumbnails.getOrNull(index),
                  contentDescription = null,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.align(alignment).fillMaxSize(0.5f)
                )
              }
            }
            if (editable) {
              OverlayEditButton(
                visible = true,
                alignment = Alignment.BottomEnd,
                onClick = {
                  if (isCustomThumbnail) {
                    menuState.show {
                      CustomThumbnailMenu(
                        onEdit = {
                          pickLauncher.launchSafely(
                            PickVisualMediaRequest(
                              mediaType = ActivityResultContracts.PickVisualMedia.ImageOnly
                            ),
                            context
                          )
                        },
                        onRemove = {
                          when {
                            playlist.playlist.browseId == null -> {
                              overrideThumbnail.value = null
                              database.query { update(playlist.playlist.copy(thumbnailUrl = null)) }
                            }
                            else -> {
                              scope.launch(Dispatchers.IO) {
                                YouTube.removeThumbnailPlaylist(playlist.playlist.browseId!!)
                                  .onSuccess { newThumbnailUrl ->
                                    overrideThumbnail.value = newThumbnailUrl
                                    database.query {
                                      update(playlist.playlist.copy(thumbnailUrl = newThumbnailUrl))
                                    }
                                  }
                                  .onFailure {
                                    overrideThumbnail.value = null
                                    database.query {
                                      update(playlist.playlist.copy(thumbnailUrl = null))
                                    }
                                  }
                              }
                            }
                          }
                          isCustomThumbnail = false
                        },
                        onDismiss = menuState::dismiss
                      )
                    }
                  } else {
                    showEditNoteDialog = true
                  }
                }
              )
            }
          }
        }
      }

      // Metadata Column
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.Center
      ) {
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = palette.accent.copy(alpha = 0.12f),
          border = androidx.compose.foundation.BorderStroke(0.5.dp, palette.accent.copy(alpha = 0.3f))
        ) {
          Text(
            text = "DAFTAR PUTAR",
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = FontFamily.Monospace,
              fontSize = 9.sp,
              fontWeight = FontWeight.Bold
            ),
            color = palette.accent,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
          )
        }

        Spacer(Modifier.height(6.dp))

        Text(
          text = playlist.playlist.name,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = palette.textHigh,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(4.dp))

        val songCount =
          if (playlist.songCount == 0 && (playlist.playlist.remoteSongCount ?: 0) != null) {
            (playlist.playlist.remoteSongCount ?: 0)
          } else {
            playlist.songCount
          }

        Text(
          text = buildString {
            append(pluralStringResource(R.plurals.n_song, songCount, songCount))
            if (playlistLength > 0) {
              append(" • ")
              append(makeTimeString(playlistLength * 1000L))
            }
          },
          style = MaterialTheme.typography.bodySmall,
          color = palette.textLow
        )
      }
    }

    Spacer(Modifier.height(14.dp))

    // Tactile Command Deck Row
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      // Primary Play Button
      Button(
        onClick = {
          playerConnection.playQueue(
            ListQueue(
              title = playlist.playlist.name,
              items = songs.map { it.song.toMediaItem() },
            )
          )
        },
        modifier =
          Modifier.weight(1f)
            .height(42.dp)
            .reactiveTouchLoop(accentColor = palette.accent),
        shape = RoundedCornerShape(21.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = palette.accent,
            contentColor = SonanceColors.ObsidianBlack
          ),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)
      ) {
        Icon(
          painter = painterResource(R.drawable.play),
          contentDescription = null,
          modifier = Modifier.size(18.dp),
          tint = SonanceColors.ObsidianBlack
        )
        Spacer(Modifier.width(6.dp))
        Text(
          text = stringResource(R.string.play),
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = SonanceColors.ObsidianBlack,
          maxLines = 1
        )
      }

      // Secondary Shuffle Button
      Surface(
        onClick = {
          playerConnection.playQueue(
            ListQueue(
              title = playlist.playlist.name,
              items = songs.shuffled().map { it.song.toMediaItem() },
            )
          )
        },
        modifier =
          Modifier.weight(1f)
            .height(42.dp)
            .reactiveTouchLoop(accentColor = palette.accent),
        shape = RoundedCornerShape(21.dp),
        color = palette.card,
        border = androidx.compose.foundation.BorderStroke(0.5.dp, palette.border)
      ) {
        Row(
          modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            painter = painterResource(R.drawable.shuffle),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = palette.textHigh
          )
          Spacer(Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.shuffle),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = palette.textHigh,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }

      // Download Action Capsule
      Surface(
        onClick = {
          val downloads = downloadUtil.downloads.value
          val missingSongs =
            songs.filter { song -> !DownloadUtil.hasDownload(song.song.id, downloads) }
          if (missingSongs.isNotEmpty()) {
            missingSongs.forEach { song ->
              val downloadRequest =
                DownloadRequest.Builder(song.song.id, song.song.id.toUri())
                  .setCustomCacheKey(song.song.id)
                  .setData(song.song.song.title.toByteArray())
                  .build()
              DownloadService.sendAddDownload(
                context,
                ExoDownloadService::class.java,
                downloadRequest,
                false
              )
            }
          } else if (downloadState == Download.STATE_COMPLETED) {
            onShowRemoveDownloadDialog()
          } else {
            songs.forEach { song ->
              DownloadService.sendRemoveDownload(
                context,
                ExoDownloadService::class.java,
                song.song.id,
                false
              )
            }
          }
        },
        shape = CircleShape,
        color = palette.card,
        border = androidx.compose.foundation.BorderStroke(0.5.dp, palette.border),
        modifier =
          Modifier.size(42.dp)
            .reactiveTouchLoop(accentColor = palette.accent)
      ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          val isDownloaded = downloadState == Download.STATE_COMPLETED
          val isDownloading = downloadState == Download.STATE_DOWNLOADING
          if (isDownloading) {
            androidx.compose.material3.CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = palette.accent
            )
          } else {
            Icon(
              painter = painterResource(if (isDownloaded) R.drawable.offline else R.drawable.download),
              contentDescription = stringResource(R.string.action_download),
              modifier = Modifier.size(18.dp),
              tint = if (isDownloaded) palette.accent else palette.textLow
            )
          }
        }
      }

      // Search Action Capsule
      Surface(
        onClick = onStartSearch,
        shape = CircleShape,
        color = palette.card,
        border = androidx.compose.foundation.BorderStroke(0.5.dp, palette.border),
        modifier =
          Modifier.size(42.dp)
            .reactiveTouchLoop(accentColor = palette.accent)
      ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Icon(
            painter = painterResource(R.drawable.search),
            contentDescription = stringResource(R.string.search),
            modifier = Modifier.size(18.dp),
            tint = palette.textLow
          )
        }
      }

      // Overflow Menu Action Capsule
      Surface(
        onClick = {
          menuState.show {
            LocalPlaylistMenu(
              playlist = playlist,
              songs = songs,
              context = context,
              downloadState = downloadState,
              onEdit = onShowEditDialog,
              onSync = {
                scope.launch(Dispatchers.IO) {
                  val playlistPage =
                    YouTube.playlist(playlist.playlist.browseId!!).completed().getOrNull()
                      ?: return@launch
                  database.transaction {
                    clearPlaylist(playlist.id)
                    playlistPage.songs
                      .map(SongItem::toMediaMetadata)
                      .onEach(::insert)
                      .mapIndexed { position, song ->
                        PlaylistSongMap(
                          songId = song.id,
                          playlistId = playlist.id,
                          position = position,
                          setVideoId = song.setVideoId
                        )
                      }
                      .forEach(::insert)
                  }
                }
                scope.launch(Dispatchers.Main) { snackbarHostState.showSnackbar(playlistSyncedMsg) }
              },
              onDelete = onshowDeletePlaylistDialog,
              onModifyWithAi = { showAiModifyDialog = true },
              onDownload = {
                val downloads = downloadUtil.downloads.value
                val missingSongs =
                  songs.filter { song -> !DownloadUtil.hasDownload(song.song.id, downloads) }
                if (missingSongs.isNotEmpty()) {
                  missingSongs.forEach { song ->
                    val downloadRequest =
                      DownloadRequest.Builder(song.song.id, song.song.id.toUri())
                        .setCustomCacheKey(song.song.id)
                        .setData(song.song.song.title.toByteArray())
                        .build()
                    DownloadService.sendAddDownload(
                      context,
                      ExoDownloadService::class.java,
                      downloadRequest,
                      false
                    )
                  }
                } else if (downloadState == Download.STATE_COMPLETED) {
                  onShowRemoveDownloadDialog()
                } else {
                  songs.forEach { song ->
                    DownloadService.sendRemoveDownload(
                      context,
                      ExoDownloadService::class.java,
                      song.song.id,
                      false
                    )
                  }
                }
              },
              onExport = { onExport() },
              onQueue = {
                playerConnection.addToQueue(items = songs.map { it.song.toMediaItem() })
              },
              onDismiss = { menuState.dismiss() }
            )
          }
        },
        shape = CircleShape,
        color = palette.card,
        border = androidx.compose.foundation.BorderStroke(0.5.dp, palette.border),
        modifier =
          Modifier.size(42.dp)
            .reactiveTouchLoop(accentColor = palette.accent)
      ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Icon(
            painter = painterResource(R.drawable.more_vert),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = palette.textLow
          )
        }
      }
    }
  }

  if (showAiModifyDialog) {
    AiModifyPlaylistDialog(
      playlistId = playlist.id,
      currentSongs = songs,
      onDismiss = { showAiModifyDialog = false }
    )
  }
}

fun uriToByteArray(context: Context, uri: Uri): ByteArray? {
  return try {
    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
  } catch (_: SecurityException) {
    null
  }
}
