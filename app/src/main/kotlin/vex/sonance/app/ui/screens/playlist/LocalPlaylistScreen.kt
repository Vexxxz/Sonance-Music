package vex.sonance.app.ui.screens.playlist

import android.annotation.SuppressLint
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastForEachReversed
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.PlaylistEditLockKey
import vex.sonance.app.constants.PlaylistSongSortDescendingKey
import vex.sonance.app.constants.PlaylistSongSortType
import vex.sonance.app.constants.PlaylistSongSortTypeKey
import vex.sonance.app.db.entities.PlaylistSong
import vex.sonance.app.extensions.move
import vex.sonance.app.spotify.SpotifyEditorial
import vex.sonance.app.ui.component.DraggableScrollbar
import vex.sonance.app.ui.component.LibraryEmptyCard
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.SortHeader
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.menu.SelectionSongMenu
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.ui.utils.backToMain
import vex.sonance.app.utils.launchSafely
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.utils.reportException
import vex.sonance.app.viewmodels.LocalPlaylistViewModel
import vex.sonance.innertube.YouTube

/** Screen displaying a user-created, YouTube-synced, or Spotify-imported playlist. */
@SuppressLint("RememberReturnType")
@OptIn(
  ExperimentalFoundationApi::class,
  ExperimentalMaterial3Api::class,
  ExperimentalMaterial3ExpressiveApi::class,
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
  val stageColors = SonanceStageTokens.colors
  val coroutineScope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
  val playlist by viewModel.playlist.collectAsState()
  val songs by viewModel.playlistSongs.collectAsState()

  val mutableSongs = remember { mutableStateListOf<PlaylistSong>() }
  val (sortType, onSortTypeChange) =
    rememberEnumPreference(PlaylistSongSortTypeKey, PlaylistSongSortType.CUSTOM)
  val (sortDescending, onSortDescendingChange) =
    rememberPreference(PlaylistSongSortDescendingKey, true)
  var locked by rememberPreference(PlaylistEditLockKey, defaultValue = true)

  var isSearching by rememberSaveable { mutableStateOf(false) }
  var showSongPicker by rememberSaveable { mutableStateOf(false) }
  var query by
    rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }

  val filteredSongs =
    remember(songs, query) {
      if (query.text.isEmpty()) songs
      else
        songs.filter { song ->
          song.song.song.title.contains(query.text, ignoreCase = true) ||
            song.song.artists.fastAny { it.name.contains(query.text, ignoreCase = true) }
        }
    }

  val focusRequester = remember { FocusRequester() }
  LaunchedEffect(isSearching) {
    if (isSearching) focusRequester.requestFocus()
  }

  LaunchedEffect(songs) {
    if (songs.isNotEmpty()) viewModel.fetchSuggestions()
  }

  var inSelectMode by rememberSaveable { mutableStateOf(false) }
  val selection = rememberPlaylistSelection<Int>()
  val onExitSelectionMode = {
    inSelectMode = false
    selection.clear()
  }

  val exportSuccessMsg = stringResource(R.string.export_successful)
  val exportCsvLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
      if (uri == null) return@rememberLauncherForActivityResult
      coroutineScope.launch(Dispatchers.IO) {
        exportPlaylistToCsv(context, uri, songs, exportSuccessMsg, snackbarHostState)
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

  val editable = playlist?.playlist?.isEditable == true

  LaunchedEffect(songs) {
    selection.fastForEachReversed { mapId ->
      if (songs.none { it.map.id == mapId }) selection.remove(Integer.valueOf(mapId))
    }
    mutableSongs.apply {
      clear()
      addAll(songs)
    }
  }

  var showEditDialog by remember { mutableStateOf(false) }
  var showRemoveDownloadDialog by remember { mutableStateOf(false) }
  var showDeletePlaylistDialog by remember { mutableStateOf(false) }

  LocalPlaylistDialogs(
    playlist = playlist,
    songs = songs,
    editable = editable,
    showEditDialog = showEditDialog,
    showRemoveDownloadDialog = showRemoveDownloadDialog,
    showDeletePlaylistDialog = showDeletePlaylistDialog,
    onDismissEdit = { showEditDialog = false },
    onDismissRemoveDownload = { showRemoveDownloadDialog = false },
    onDismissDeletePlaylist = { showDeletePlaylistDialog = false },
    onRenameRemote = { browseId, name ->
      viewModel.viewModelScope.launch(Dispatchers.IO) { YouTube.renamePlaylist(browseId, name) }
    },
    onDeleteRemote = { browseId ->
      viewModel.viewModelScope.launch(Dispatchers.IO) { YouTube.deletePlaylist(browseId) }
    },
    onDeleted = { navController.popBackStack() },
  )

  val headerItems =
    if (isSearching) {
      if (songs.isNotEmpty()) 1 else 0
    } else {
      if (songs.isNotEmpty()) 2 else 1
    }

  val lazyListState = rememberLazyListState()
  var dragInfo by remember { mutableStateOf<Pair<Int, Int>?>(null) }
  val reorderableState =
    rememberReorderableLazyListState(
      lazyListState = lazyListState,
      scrollThresholdPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
    ) { from, to ->
      if (to.index >= headerItems && from.index >= headerItems) {
        val current = dragInfo
        dragInfo =
          if (current == null) (from.index - headerItems) to (to.index - headerItems)
          else current.first to (to.index - headerItems)
        mutableSongs.move(from.index - headerItems, to.index - headerItems)
      }
    }

  LaunchedEffect(reorderableState.isAnyItemDragging) {
    if (reorderableState.isAnyItemDragging) return@LaunchedEffect
    val (from, to) = dragInfo ?: return@LaunchedEffect
    database.transaction { move(viewModel.playlistId, from, to) }
    viewModel.playlist.value?.playlist?.browseId?.let { browseId ->
      viewModel.viewModelScope.launch(Dispatchers.IO) {
        val songMaps = database.playlistSongMaps(viewModel.playlistId, 0)
        val successorIndex = if (from > to) to else to + 1
        val successorSetVideoId = songMaps.getOrNull(successorIndex)?.setVideoId
        songMaps.getOrNull(from)?.setVideoId?.let { setVideoId ->
          YouTube.moveSongPlaylist(browseId, setVideoId, successorSetVideoId)
        }
      }
    }
    dragInfo = null
  }

  val showTopBarTitle by remember { derivedStateOf { lazyListState.firstVisibleItemIndex > 0 } }
  val isRankedChart =
    remember(playlist?.playlist?.id, playlist?.playlist?.name) {
      SpotifyEditorial.isRankedPlaylist(
        playlist?.playlist?.id.orEmpty(),
        playlist?.playlist?.name.orEmpty(),
      )
    }

  val displayedSongs = if (isSearching) filteredSongs else mutableSongs

  Box(modifier = Modifier.fillMaxSize().background(stageColors.canvas)) {
    ThematicFullPageBackground(modifier = Modifier.fillMaxSize())
    LazyColumn(
      state = lazyListState,
      contentPadding =
        LocalPlayerAwareWindowInsets.current.union(WindowInsets.ime).asPaddingValues(),
    ) {
      playlist?.let { currentPlaylist ->
        if (!isSearching) {
          item(key = "playlist_header") {
            LocalPlaylistHeader(
              playlist = currentPlaylist,
              songs = songs,
              onShowEditDialog = { showEditDialog = true },
              onShowAddSongDialog = { showSongPicker = true },
              onShowRemoveDownloadDialog = { showRemoveDownloadDialog = true },
              onshowDeletePlaylistDialog = { showDeletePlaylistDialog = true },
              onStartSearch = { isSearching = true },
              onExport = {
                exportCsvLauncher.launchSafely(
                  "${currentPlaylist.playlist.name}_export.csv",
                  context,
                )
              },
              snackbarHostState = snackbarHostState,
              modifier = Modifier.animateItem(),
            )
          }
        }

        if (songs.isEmpty() && (currentPlaylist.playlist.remoteSongCount ?: 0) == 0) {
          item(key = "empty_placeholder") {
            LibraryEmptyCard(
              icon = R.drawable.queue_music,
              title = stringResource(R.string.playlist_is_empty),
              subtitle = stringResource(R.string.local_playlist_empty_desc),
              modifier = Modifier.padding(top = 8.dp).animateItem(),
            )
          }
        } else if (songs.isNotEmpty()) {
          item(key = "controls_row") {
            LocalPlaylistControlsRow(
              sortType = sortType,
              sortDescending = sortDescending,
              editable = editable,
              locked = locked,
              onSortTypeChange = onSortTypeChange,
              onSortDescendingChange = onSortDescendingChange,
              onToggleLock = { locked = !locked },
              modifier = Modifier.animateItem(),
            )
          }
        }
      }

      itemsIndexed(items = displayedSongs, key = { _, song -> song.map.id }) { index, song ->
        ReorderableItem(state = reorderableState, key = song.map.id) {
          LocalPlaylistSongRow(
            song = song,
            index = index,
            totalCount = displayedSongs.size,
            playlist = playlist,
            allSongs = songs,
            mediaMetadataId = mediaMetadata?.id,
            isPlaying = isPlaying,
            isRankedChart = isRankedChart,
            inSelectMode = inSelectMode,
            isSearching = isSearching,
            locked = locked,
            editable = editable,
            sortType = sortType,
            isSelected = selection.contains(song.map.id),
            onCheckedChange = { checked ->
              if (checked) selection.add(song.map.id)
              else selection.remove(Integer.valueOf(song.map.id))
            },
            onEnterSelectMode = { inSelectMode = true },
            playerConnection = playerConnection,
            database = database,
            menuState = menuState,
            navController = navController,
            haptic = haptic,
            coroutineScope = coroutineScope,
            modifier = Modifier.animateItem(),
          )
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
      headerItems = headerItems,
    )

    LocalPlaylistTopBar(
      playlistName = playlist?.playlist?.name.orEmpty(),
      playlistId = playlist?.playlist?.id,
      editable = editable,
      inSelectMode = inSelectMode,
      isSearching = isSearching,
      showTopBarTitle = showTopBarTitle,
      query = query,
      focusRequester = focusRequester,
      songs = songs,
      selection = selection,
      onQueryChange = { query = it },
      onExitSelectionMode = onExitSelectionMode,
      onStartSearch = { isSearching = true },
      onStopSearch = {
        isSearching = false
        query = TextFieldValue()
      },
      onShowSongPicker = { showSongPicker = true },
      onSyncSpotify = viewModel::syncWithSpotify,
      navController = navController,
    )

    AddSongToLocalPlaylistDialog(
      isVisible = showSongPicker,
      playlistTitle = playlist?.playlist?.name.orEmpty(),
      onDismiss = { showSongPicker = false },
      onSearch = viewModel::searchSongsForPlaylist,
      onAddSong = viewModel::addSongToCurrentPlaylist,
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
private fun LocalPlaylistControlsRow(
  sortType: PlaylistSongSortType,
  sortDescending: Boolean,
  editable: Boolean,
  locked: Boolean,
  onSortTypeChange: (PlaylistSongSortType) -> Unit,
  onSortDescendingChange: (Boolean) -> Unit,
  onToggleLock: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
  ) {
    SortHeader(
      sortType = sortType,
      sortDescending = sortDescending,
      onSortTypeChange = onSortTypeChange,
      onSortDescendingChange = onSortDescendingChange,
      sortTypeText = { type ->
        when (type) {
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
      StageKeyButton(
        contentDescription = if (locked) "Buka kunci urutan" else "Kunci urutan",
        onClick = onToggleLock,
        selected = !locked,
        size = 36.dp,
        shape = SonanceStageTokens.shapes.tag,
      ) {
        Icon(
          painter = painterResource(if (locked) R.drawable.lock else R.drawable.lock_open),
          contentDescription = null,
          modifier = Modifier.size(17.dp),
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocalPlaylistTopBar(
  playlistName: String,
  playlistId: String?,
  editable: Boolean,
  inSelectMode: Boolean,
  isSearching: Boolean,
  showTopBarTitle: Boolean,
  query: TextFieldValue,
  focusRequester: FocusRequester,
  songs: List<PlaylistSong>,
  selection: MutableList<Int>,
  onQueryChange: (TextFieldValue) -> Unit,
  onExitSelectionMode: () -> Unit,
  onStartSearch: () -> Unit,
  onStopSearch: () -> Unit,
  onShowSongPicker: () -> Unit,
  onSyncSpotify: suspend () -> Boolean,
  navController: NavController,
) {
  val colors = SonanceStageTokens.colors
  val menuState = LocalMenuState.current
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  TopAppBar(
    title = {
      when {
        inSelectMode ->
          Text(
            text = pluralStringResource(R.plurals.n_selected, selection.size, selection.size),
            style = SonanceStageTokens.type.stageTitle,
            color = colors.inkPrimary,
          )
        isSearching ->
          PlaylistSearchTextField(
            query = query,
            onQueryChange = onQueryChange,
            focusRequester = focusRequester,
          )
        showTopBarTitle ->
          Text(
            text = playlistName,
            style = SonanceStageTokens.type.stageTitle,
            color = colors.inkPrimary,
          )
      }
    },
    navigationIcon = {
      StageKeyButton(
        contentDescription = "Kembali",
        size = 40.dp,
        shape = SonanceStageTokens.shapes.orb,
        containerColor = colors.tray.copy(alpha = 0.88f),
        modifier = Modifier.padding(start = 8.dp),
        onClick = {
          when {
            inSelectMode -> onExitSelectionMode()
            isSearching -> onStopSearch()
            else -> navController.navigateUp()
          }
        },
      ) {
        Icon(
          painter = painterResource(if (inSelectMode) R.drawable.close else R.drawable.arrow_back),
          contentDescription = null,
          tint = colors.inkPrimary,
          modifier = Modifier.size(18.dp),
        )
      }
    },
    actions = {
      if (inSelectMode) {
        Checkbox(
          checked = selection.size == songs.size && selection.isNotEmpty(),
          onCheckedChange = {
            val allSelected = selection.size == songs.size
            selection.clear()
            if (!allSelected) selection.addAll(songs.map { it.map.id })
          },
        )
        StageKeyButton(
          contentDescription = "Opsi pilihan",
          enabled = selection.isNotEmpty(),
          size = 40.dp,
          shape = SonanceStageTokens.shapes.orb,
          modifier = Modifier.padding(end = 8.dp),
          onClick = {
            menuState.show {
              SelectionSongMenu(
                songSelection =
                  selection.mapNotNull { mapId -> songs.find { it.map.id == mapId }?.song },
                songPosition =
                  selection.mapNotNull { mapId -> songs.find { it.map.id == mapId }?.map },
                onDismiss = menuState::dismiss,
                clearAction = onExitSelectionMode,
              )
            }
          },
        ) {
          Icon(
            painter = painterResource(R.drawable.more_vert),
            contentDescription = null,
            tint = colors.inkPrimary,
            modifier = Modifier.size(18.dp),
          )
        }
      } else if (!isSearching) {
        Row(
          modifier = Modifier.padding(end = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (editable) {
            StageKeyButton(
              contentDescription = stringResource(R.string.add_to_playlist),
              size = 40.dp,
              shape = SonanceStageTokens.shapes.orb,
              containerColor = colors.tray.copy(alpha = 0.88f),
              onClick = onShowSongPicker,
            ) {
              Icon(
                painter = painterResource(R.drawable.add),
                contentDescription = stringResource(R.string.add_to_playlist),
                tint = colors.inkPrimary,
                modifier = Modifier.size(18.dp),
              )
            }
          }

          val isSpotifyLinked =
            playlistId?.startsWith("SPOTIFY_PLAYLIST_") == true || playlistId == "SPOTIFY_LIKED_SONGS"
          if (isSpotifyLinked) {
            var isSyncing by rememberSaveable { mutableStateOf(false) }
            StageKeyButton(
              contentDescription = "Sync with Spotify",
              size = 40.dp,
              shape = SonanceStageTokens.shapes.orb,
              containerColor = colors.tray.copy(alpha = 0.88f),
              onClick = {
                if (!isSyncing) {
                  isSyncing = true
                  coroutineScope.launch {
                    val success = onSyncSpotify()
                    isSyncing = false
                    val msg =
                      if (success) "Synced with Spotify successfully!"
                      else "Failed to sync with Spotify."
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                  }
                }
              },
            ) {
              if (isSyncing) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  strokeWidth = 2.dp,
                  color = colors.accent,
                )
              } else {
                Icon(
                  painter = painterResource(R.drawable.sync),
                  contentDescription = "Sync with Spotify",
                  tint = colors.inkPrimary,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }

          StageKeyButton(
            contentDescription = stringResource(R.string.search),
            size = 40.dp,
            shape = SonanceStageTokens.shapes.orb,
            containerColor = colors.tray.copy(alpha = 0.88f),
            onClick = onStartSearch,
          ) {
            Icon(
              painter = painterResource(R.drawable.search),
              contentDescription = null,
              tint = colors.inkPrimary,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    },
    colors =
      TopAppBarDefaults.topAppBarColors(
        containerColor = if (showTopBarTitle) colors.tray.copy(alpha = 0.94f) else Color.Transparent,
        scrolledContainerColor = colors.tray,
        titleContentColor = colors.inkPrimary,
        navigationIconContentColor = colors.inkPrimary,
        actionIconContentColor = colors.inkPrimary,
      ),
  )
}

private suspend fun exportPlaylistToCsv(
  context: Context,
  uri: android.net.Uri,
  songs: List<PlaylistSong>,
  successMsg: String,
  snackbarHostState: SnackbarHostState,
) {
  try {
    context.contentResolver.openOutputStream(uri)?.use { outputStream ->
      outputStream.bufferedWriter().use { writer ->
        writer.write("Title,Artist,Album,Duration,URL\n")
        songs.forEach { playlistSong ->
          val song = playlistSong.song
          val title = song.song.title.replace("\"", "\"\"")
          val artist = song.artists.joinToString(", ") { it.name }.replace("\"", "\"\"")
          val album = song.album?.title?.replace("\"", "\"\"") ?: ""
          val url = "https://music.youtube.com/watch?v=${song.song.id}"
          writer.write("\"$title\",\"$artist\",\"$album\",${song.song.duration},$url\n")
        }
      }
    }
    withContext(Dispatchers.Main) { snackbarHostState.showSnackbar(successMsg) }
  } catch (e: Exception) {
    reportException(e)
    withContext(Dispatchers.Main) {
      Toast.makeText(context, "Export failed", Toast.LENGTH_SHORT).show()
    }
  }
}
