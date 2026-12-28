package vex.sonance.app.ui.screens.playlist

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.Indicator
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachReversed
import androidx.compose.ui.util.fastSumBy
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.exoplayer.offline.Download
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext
import timber.log.Timber
import vex.sonance.app.LocalDownloadUtil
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.DownloadedSongSortDescendingKey
import vex.sonance.app.constants.DownloadedSongSortTypeKey
import vex.sonance.app.constants.SongSortDescendingKey
import vex.sonance.app.constants.SongSortType
import vex.sonance.app.constants.SongSortTypeKey
import vex.sonance.app.constants.YtmSyncKey
import vex.sonance.app.db.entities.Song
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.localmedia.ExportDirectoryAccessState
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.playback.DownloadUtil
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.playback.queues.ListQueue
import vex.sonance.app.ui.component.DraggableScrollbar
import vex.sonance.app.ui.component.EmptyPlaceholder
import vex.sonance.app.ui.component.LibraryEmptyCard
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.MenuState
import vex.sonance.app.ui.component.SongListItem
import vex.sonance.app.ui.component.SortHeader
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.menu.AutoPlaylistMenu
import vex.sonance.app.ui.menu.SelectionSongMenu
import vex.sonance.app.ui.menu.SongMenu
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.ui.utils.backToMain
import vex.sonance.app.utils.launchSafely
import vex.sonance.app.utils.listItemShape
import vex.sonance.app.utils.makeTimeString
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.viewmodels.AutoPlaylistViewModel

/** Screen displaying auto-curated playlists such as Liked, Downloaded, Uploaded, and Exported. */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AutoPlaylistScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  viewModel: AutoPlaylistViewModel = hiltViewModel(),
) {
  val context = LocalContext.current
  val downloadUtil = LocalDownloadUtil.current
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current
  val focusManager = LocalFocusManager.current
  val playerConnection = LocalPlayerConnection.current
  val colors = SonanceStageTokens.colors

  val isPlaying by (playerConnection?.isEffectivelyPlaying ?: flowOf(false)).collectAsState(false)
  val mediaMetadata by
    (playerConnection?.mediaMetadata ?: flowOf<MediaMetadata?>(null)).collectAsState(null)

  val playlistId = viewModel.playlist
  val playlistType =
    when (playlistId) {
      "liked" -> PlaylistType.LIKE
      "downloaded" -> PlaylistType.DOWNLOAD
      "uploaded" -> PlaylistType.UPLOADED
      "exported" -> PlaylistType.EXPORTED
      else -> PlaylistType.OTHER
    }
  val playlistTitle =
    when (playlistId) {
      "liked" -> stringResource(R.string.liked)
      "uploaded" -> stringResource(R.string.uploaded_playlist)
      "exported" -> stringResource(R.string.action_exported)
      else -> stringResource(R.string.offline)
    }

  val songsState by viewModel.likedSongs.collectAsState(null)
  val exportAccessState by viewModel.exportAccessState.collectAsState()
  val isExportScanSettled by viewModel.isExportScanSettled.collectAsState()
  val songs =
    if (playlistType == PlaylistType.EXPORTED && !isExportScanSettled) null else songsState
  val totalLength = remember(songs) { songs?.fastSumBy { it.song.duration } ?: 0 }

  val exportDirectoryLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
      if (uri == null) return@rememberLauncherForActivityResult
      runCatching {
        context.contentResolver.takePersistableUriPermission(
          uri,
          Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
      }
        .onSuccess { viewModel.updateExportDirectoryUri(uri) }
        .onFailure { error ->
          Timber.w(error, "Unable to persist export directory permission")
          Toast.makeText(context, R.string.system_picker_unavailable, Toast.LENGTH_LONG).show()
        }
    }
  val launchExportFolderPicker = {
    exportDirectoryLauncher.launchSafely(null, context)
    Unit
  }

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner, playlistType) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME && playlistType == PlaylistType.EXPORTED) {
        viewModel.refreshExportedSongs()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  var isSearching by remember { mutableStateOf(false) }
  var query by remember { mutableStateOf(TextFieldValue()) }
  val focusRequester = remember { FocusRequester() }
  LaunchedEffect(isSearching) {
    if (isSearching) focusRequester.requestFocus()
  }

  val (ytmSync) = rememberPreference(YtmSyncKey, true)
  var inSelectMode by rememberSaveable { mutableStateOf(false) }
  val selection = rememberPlaylistSelection<String>()
  val onExitSelectionMode = {
    inSelectMode = false
    selection.clear()
  }

  if (isSearching) {
    BackHandler {
      isSearching = false
      query = TextFieldValue()
    }
  } else if (inSelectMode) {
    BackHandler(onBack = onExitSelectionMode)
  }

  val (sortType, onSortTypeChange) =
    rememberEnumPreference(
      if (playlistId == "downloaded") DownloadedSongSortTypeKey else SongSortTypeKey,
      SongSortType.CREATE_DATE,
    )
  val (sortDescending, onSortDescendingChange) =
    rememberPreference(
      if (playlistId == "downloaded") DownloadedSongSortDescendingKey else SongSortDescendingKey,
      true,
    )

  LaunchedEffect(Unit) {
    if (!ytmSync) return@LaunchedEffect
    withContext(Dispatchers.IO) {
      when (playlistType) {
        PlaylistType.LIKE -> viewModel.syncLikedSongs()
        PlaylistType.UPLOADED -> viewModel.syncUploadedSongs()
        else -> Unit
      }
    }
  }

  var downloadState by remember { mutableIntStateOf(Download.STATE_STOPPED) }
  LaunchedEffect(songs) {
    if (songs.isNullOrEmpty()) {
      downloadState = Download.STATE_STOPPED
      return@LaunchedEffect
    }
    downloadUtil.downloads.collect { downloads ->
      downloadState = DownloadUtil.computeDownloadState(songs?.map { it.song.id }, downloads)
    }
  }

  var showRemoveDownloadDialog by remember { mutableStateOf(false) }
  if (showRemoveDownloadDialog) {
    RemoveDownloadPlaylistDialog(
      playlistName = playlistTitle,
      onDismiss = { showRemoveDownloadDialog = false },
      onConfirm = {
        showRemoveDownloadDialog = false
        removePlaylistDownloads(context, songs.orEmpty().map { it.song.id })
      },
    )
  }

  val filteredSongs =
    remember(songs, query) {
      if (query.text.isEmpty()) songs.orEmpty()
      else
        songs
          ?.filter { song ->
            song.song.title.contains(query.text, true) ||
              song.artists.any { it.name.contains(query.text, true) }
          }
          .orEmpty()
    }

  LaunchedEffect(filteredSongs) {
    selection.fastForEachReversed { songId ->
      if (filteredSongs.none { it.id == songId }) selection.remove(songId)
    }
  }

  val listState = rememberLazyListState()
  val isRefreshing by viewModel.isRefreshing.collectAsState()
  val pullRefreshState = rememberPullToRefreshState()
  val canRefresh =
    playlistType == PlaylistType.LIKE ||
      playlistType == PlaylistType.UPLOADED ||
      playlistType == PlaylistType.EXPORTED

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(colors.canvas)
        .then(
          if (canRefresh) {
            Modifier.pullToRefresh(
              state = pullRefreshState,
              isRefreshing = isRefreshing,
              onRefresh = viewModel::refresh,
            )
          } else {
            Modifier
          }
        )
  ) {
    ThematicFullPageBackground(modifier = Modifier.fillMaxSize())
    LazyColumn(
      state = listState,
      contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
    ) {
      songs?.let { loadedSongs ->
        if (
          playlistType == PlaylistType.EXPORTED &&
            exportAccessState != ExportDirectoryAccessState.READY
        ) {
          item(key = "export_permission_prompt") {
            Box(
              modifier = Modifier.fillParentMaxSize().padding(bottom = 80.dp),
              contentAlignment = Alignment.Center,
            ) {
              ExportFolderAccessCard(
                accessState = exportAccessState,
                onChooseFolder = launchExportFolderPicker,
                modifier = Modifier.animateItem(),
              )
            }
          }
        } else if (loadedSongs.isEmpty()) {
          item(key = "empty_placeholder") {
            val (emptyIcon, emptySubtitleRes, emptyAccent) =
              when (playlistId) {
                "liked" -> Triple(R.drawable.favorite, R.string.liked_empty, Color(0xFFF43F5E))
                "uploaded" -> Triple(R.drawable.cloud, R.string.uploaded_empty, null)
                "exported" ->
                  Triple(R.drawable.download, R.string.exported_empty, Color(0xFFF59E0B))
                else -> Triple(R.drawable.offline, R.string.offline_empty, null)
              }
            Box(
              modifier = Modifier.fillParentMaxSize().padding(bottom = 80.dp),
              contentAlignment = Alignment.Center,
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.animateItem(),
              ) {
                LibraryEmptyCard(
                  icon = emptyIcon,
                  title = playlistTitle,
                  subtitle = stringResource(emptySubtitleRes),
                  accentColor = emptyAccent,
                )
                if (playlistType == PlaylistType.EXPORTED) {
                  StageActionButton(
                    label = stringResource(R.string.export_change_folder),
                    onClick = launchExportFolderPicker,
                    tone = StageButtonTone.Secondary,
                    leadingIconRes = R.drawable.snippet_folder,
                  )
                }
              }
            }
          }
        } else {
          if (!isSearching) {
            item(key = "playlist_header") {
              AutoPlaylistHeader(
                name = playlistTitle,
                songs = loadedSongs,
                likeLength = totalLength,
                downloadState = downloadState,
                showDownloadControl = playlistType != PlaylistType.EXPORTED,
                onShowRemoveDownloadDialog = { showRemoveDownloadDialog = true },
                menuState = menuState,
                playerConnection = playerConnection,
                modifier = Modifier.animateItem(),
              )
            }
          }

          item(key = "songs_header") {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(start = 16.dp),
            ) {
              SortHeader(
                sortType = sortType,
                sortDescending = sortDescending,
                onSortTypeChange = onSortTypeChange,
                onSortDescendingChange = onSortDescendingChange,
                sortTypeText = ::songSortTypeLabelRes,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }

        if (isSearching && filteredSongs.isEmpty()) {
          item(key = "no_results") {
            EmptyPlaceholder(
              icon = R.drawable.search,
              text = stringResource(R.string.no_results_found),
              modifier = Modifier.padding(top = 48.dp).animateItem(),
            )
          }
        }

        if (filteredSongs.isNotEmpty()) {
          itemsIndexed(items = filteredSongs, key = { index, song -> "${index}_${song.id}" }) { index, song ->
            val onCheckedChange: (Boolean) -> Unit = { checked ->
              if (checked) selection.add(song.id) else selection.remove(song.id)
            }
            SongListItem(
              song = song,
              isActive = song.song.id == mediaMetadata?.id,
              isPlaying = isPlaying,
              showInLibraryIcon = playlistType != PlaylistType.EXPORTED,
              shape = listItemShape(index, filteredSongs.size),
              trailingContent = {
                if (inSelectMode) {
                  Checkbox(checked = song.id in selection, onCheckedChange = onCheckedChange)
                } else {
                  IconButton(
                    onClick = {
                      menuState.show {
                        SongMenu(
                          originalSong = song,
                          navController = navController,
                          onDismiss = menuState::dismiss,
                        )
                      }
                    }
                  ) {
                    Icon(painter = painterResource(R.drawable.more_vert), contentDescription = null)
                  }
                }
              },
              modifier =
                Modifier.fillMaxWidth()
                  .combinedClickable(
                    onClick = {
                      when {
                        inSelectMode -> onCheckedChange(song.id !in selection)
                        song.song.id == mediaMetadata?.id -> playerConnection?.togglePlayPause()
                        else -> {
                          val queueSongs = if (isSearching) filteredSongs else loadedSongs
                          playerConnection?.playQueue(
                            ListQueue(
                              title = playlistTitle,
                              items = queueSongs.map { it.toMediaItem() },
                              startIndex =
                                queueSongs.indexOfFirst { it.id == song.id }.coerceAtLeast(0),
                            )
                          )
                        }
                      }
                    },
                    onLongClick = {
                      if (!inSelectMode) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        inSelectMode = true
                        onCheckedChange(true)
                      }
                    },
                  )
                  .animateItem(),
            )
          }
        }
      }

      item { Spacer(Modifier.height(50.dp)) }
    }

    DraggableScrollbar(
      modifier =
        Modifier.padding(
            LocalPlayerAwareWindowInsets.current.union(WindowInsets.ime).asPaddingValues()
          )
          .align(Alignment.CenterEnd),
      scrollState = listState,
      headerItems = if (isSearching) 1 else 2,
    )

    if (canRefresh) {
      Indicator(
        isRefreshing = isRefreshing,
        state = pullRefreshState,
        modifier =
          Modifier.align(Alignment.TopCenter)
            .padding(LocalPlayerAwareWindowInsets.current.asPaddingValues()),
      )
    }

    TopAppBar(
      title = {
        when {
          inSelectMode ->
            Text(
              text = pluralStringResource(R.plurals.n_song, selection.size, selection.size),
              style = SonanceStageTokens.type.stageTitle,
              color = colors.inkPrimary,
            )
          isSearching ->
            PlaylistSearchTextField(
              query = query,
              onQueryChange = { query = it },
              focusRequester = focusRequester,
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
              isSearching -> {
                isSearching = false
                query = TextFieldValue()
                focusManager.clearFocus()
              }
              inSelectMode -> onExitSelectionMode()
              else -> navController.navigateUp()
            }
          },
        ) {
          Icon(
            painter =
              painterResource(if (inSelectMode) R.drawable.close else R.drawable.arrow_back),
            contentDescription = null,
            tint = colors.inkPrimary,
            modifier = Modifier.size(18.dp),
          )
        }
      },
      actions = {
        if (inSelectMode) {
          Checkbox(
            checked = selection.size == filteredSongs.size && selection.isNotEmpty(),
            onCheckedChange = {
              val allSelected = selection.size == filteredSongs.size
              selection.clear()
              if (!allSelected) selection.addAll(filteredSongs.map { it.id })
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
                  songSelection = filteredSongs.filter { it.id in selection },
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
          if (playlistType == PlaylistType.EXPORTED) {
            StageKeyButton(
              contentDescription = stringResource(R.string.export_change_folder),
              onClick = launchExportFolderPicker,
              size = 40.dp,
              shape = SonanceStageTokens.shapes.orb,
              containerColor = colors.tray.copy(alpha = 0.88f),
              modifier = Modifier.padding(end = 6.dp),
            ) {
              Icon(
                painter = painterResource(R.drawable.snippet_folder),
                contentDescription = null,
                tint = colors.inkPrimary,
                modifier = Modifier.size(18.dp),
              )
            }
          }
          StageKeyButton(
            contentDescription = stringResource(R.string.search),
            onClick = { isSearching = true },
            size = 40.dp,
            shape = SonanceStageTokens.shapes.orb,
            containerColor = colors.tray.copy(alpha = 0.88f),
            modifier = Modifier.padding(end = 8.dp),
          ) {
            Icon(
              painter = painterResource(R.drawable.search),
              contentDescription = null,
              tint = colors.inkPrimary,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      },
      colors =
        TopAppBarDefaults.topAppBarColors(
          containerColor =
            if (listState.firstVisibleItemIndex > 0) colors.tray.copy(alpha = 0.94f)
            else Color.Transparent,
          scrolledContainerColor = colors.tray,
          titleContentColor = colors.inkPrimary,
          navigationIconContentColor = colors.inkPrimary,
          actionIconContentColor = colors.inkPrimary,
        ),
    )
  }
}

@Composable
private fun ExportFolderAccessCard(
  accessState: ExportDirectoryAccessState,
  onChooseFolder: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val isMissingDir = accessState == ExportDirectoryAccessState.NOT_CONFIGURED
  val titleRes =
    if (isMissingDir) R.string.export_permission_title else R.string.export_permission_grant_title
  val descRes =
    if (isMissingDir) R.string.export_permission_missing_dir_desc
    else R.string.export_permission_revoked_desc
  val buttonRes =
    if (isMissingDir) R.string.export_choose_folder_button else R.string.export_allow_access_button

  Column(
    horizontalAlignment = Alignment.Start,
    verticalArrangement = Arrangement.spacedBy(14.dp),
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = SonanceStageTokens.spacing.screenHorizontal)
        .clip(SonanceStageTokens.shapes.sleeve)
        .background(colors.sleeve)
        .border(1.dp, colors.border, SonanceStageTokens.shapes.sleeve)
        .padding(20.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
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
          painter = painterResource(R.drawable.snippet_folder),
          contentDescription = null,
          tint = Color(0xFFF59E0B),
          modifier = Modifier.size(22.dp),
        )
      }
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = stringResource(titleRes),
          style = SonanceStageTokens.type.sectionTitle,
          color = colors.inkPrimary,
        )
        Text(
          text = stringResource(descRes),
          style = SonanceStageTokens.type.body,
          color = colors.inkSecondary,
        )
      }
    }

    StageActionButton(
      label = stringResource(buttonRes),
      onClick = onChooseFolder,
      tone = StageButtonTone.Primary,
      leadingIconRes = R.drawable.snippet_folder,
      fillWidth = true,
    )
  }
}

@Composable
private fun AutoPlaylistHeader(
  name: String,
  songs: List<Song>,
  likeLength: Int,
  downloadState: Int,
  showDownloadControl: Boolean = true,
  onShowRemoveDownloadDialog: () -> Unit,
  menuState: MenuState,
  playerConnection: PlayerConnection?,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val downloadUtil = LocalDownloadUtil.current
  val colors = SonanceStageTokens.colors
  val totalDuration =
    remember(songs, likeLength) {
      if (likeLength > 0) likeLength else songs.fastSumBy { it.song.duration }
    }

  val onToggleDownload = {
    syncPlaylistDownloads(
      context = context,
      downloads = downloadUtil.downloads.value,
      songs = songs.map { it.song.id to it.song.title },
      downloadState = downloadState,
      onShowRemoveDialog = onShowRemoveDownloadDialog,
    )
  }

  PlaylistSplitSleeveHeader(
    badgeText = "KOLEKSI OTOMATIS",
    title = name,
    subtitle =
      buildString {
        append(pluralStringResource(R.plurals.n_song, songs.size, songs.size))
        if (totalDuration > 0) {
          append(" • ")
          append(makeTimeString(totalDuration * 1000L))
        }
      },
    modifier = modifier,
    coverContent = {
      val thumb = songs.firstOrNull()?.thumbnailUrl
      if (!thumb.isNullOrEmpty()) {
        AsyncImage(
          model = thumb,
          contentDescription = null,
          modifier = Modifier.fillMaxSize(),
          contentScale = ContentScale.Crop,
        )
      } else {
        Icon(
          painter = painterResource(R.drawable.queue_music),
          contentDescription = null,
          modifier = Modifier.size(48.dp),
          tint = colors.accent,
        )
      }
    },
    commandDeck = {
      PlaylistCommandDeck(
        onPlay = {
          playerConnection?.playQueue(
            ListQueue(title = name, items = songs.map { it.toMediaItem() })
          )
        },
        onShuffle = {
          playerConnection?.playQueue(
            ListQueue(title = name, items = songs.shuffled().map { it.toMediaItem() })
          )
        },
      ) {
        if (showDownloadControl) {
          PlaylistDownloadCapsule(downloadState = downloadState, onClick = onToggleDownload)
        }
        PlaylistCapsuleButton(
          onClick = {
            menuState.show {
              AutoPlaylistMenu(
                downloadState = downloadState,
                onQueue = { playerConnection?.addToQueue(songs.map { it.toMediaItem() }) },
                onDownload = onToggleDownload,
                onDismiss = { menuState.dismiss() },
                showDownloadOption = showDownloadControl,
              )
            }
          }
        ) {
          Icon(
            painter = painterResource(R.drawable.more_vert),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = colors.inkPrimary,
          )
        }
      }
    },
  )
}

/** Category of an [AutoPlaylistScreen] instance. */
enum class PlaylistType {
  LIKE,
  DOWNLOAD,
  UPLOADED,
  EXPORTED,
  OTHER,
}
