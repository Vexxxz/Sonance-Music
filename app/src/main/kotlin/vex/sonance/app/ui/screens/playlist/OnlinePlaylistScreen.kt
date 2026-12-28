package vex.sonance.app.ui.screens.playlist

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastForEachReversed
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.media3.exoplayer.offline.Download
import androidx.navigation.NavController
import kotlinx.coroutines.flow.distinctUntilChanged
import vex.sonance.app.LocalDatabase
import vex.sonance.app.LocalDownloadUtil
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.HideExplicitKey
import vex.sonance.app.constants.PodcastHidePlayedKey
import vex.sonance.app.playback.DownloadUtil
import vex.sonance.app.playback.queues.YouTubePlaylistQueue
import vex.sonance.app.spotify.SpotifyEditorial
import vex.sonance.app.ui.component.DraggableScrollbar
import vex.sonance.app.ui.component.EpisodeDetails
import vex.sonance.app.ui.component.IconButton as SonanceIconButton
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.NavigationTitle
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.YouTubeListItem
import vex.sonance.app.ui.menu.YouTubeSelectionSongMenu
import vex.sonance.app.ui.menu.YouTubeSongMenu
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.ui.utils.backToMain
import vex.sonance.app.utils.PodcastProgress
import vex.sonance.app.utils.listItemShape
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.viewmodels.OnlinePlaylistViewModel
import vex.sonance.innertube.models.SongItem

/** Screen displaying a remote YouTube playlist or podcast show with progressive loading. */
@OptIn(
  ExperimentalMaterial3Api::class,
  ExperimentalFoundationApi::class,
  ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun OnlinePlaylistScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  viewModel: OnlinePlaylistViewModel = hiltViewModel(),
) {
  val menuState = LocalMenuState.current
  val database = LocalDatabase.current
  val downloadUtil = LocalDownloadUtil.current
  val haptic = LocalHapticFeedback.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val coroutineScope = rememberCoroutineScope()
  val colors = SonanceStageTokens.colors

  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

  val playlist by viewModel.playlist.collectAsState()
  val songs by viewModel.playlistSongs.collectAsState()
  val dbPlaylist by viewModel.dbPlaylist.collectAsState()
  val relatedItems by viewModel.relatedItems.collectAsState()
  val isLoading by viewModel.isLoading.collectAsState()
  val isLoadingMore by viewModel.isLoadingMore.collectAsState()

  val hideExplicit by rememberPreference(key = HideExplicitKey, defaultValue = false)
  val (hidePlayed, onHidePlayedChange) = rememberPreference(PodcastHidePlayedKey, false)
  val episodeProgress by PodcastProgress.entries.collectAsState()

  val lazyListState = rememberLazyListState()
  val snackbarHostState = remember { SnackbarHostState() }

  var isSearching by rememberSaveable { mutableStateOf(false) }
  var oldestFirst by rememberSaveable { mutableStateOf(false) }
  var query by
    rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }

  val isPlaylistLoaded = playlist != null
  LaunchedEffect(oldestFirst, isPlaylistLoaded) {
    if (oldestFirst && isPlaylistLoaded) viewModel.loadAllSongs()
  }

  LaunchedEffect(playlist, songs.size, dbPlaylist?.playlist?.id) {
    val current = dbPlaylist?.playlist ?: return@LaunchedEffect
    val remotePage = playlist ?: return@LaunchedEffect
    if (current.remoteSongCount == null || current.remoteSongCount == 0) {
      val parsedCount =
        parseRemoteSongCount(remotePage.songCountText) ?: songs.size.takeIf { it > 0 }
      if (parsedCount != null && parsedCount > 0) {
        database.query { update(current.copy(remoteSongCount = parsedCount)) }
      }
    }
  }

  LaunchedEffect(lazyListState, isSearching) {
    if (isSearching) {
      viewModel.loadAllSongs()
      return@LaunchedEffect
    }
    snapshotFlow {
      val info = lazyListState.layoutInfo
      val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
      (info.totalItemsCount > 0 && lastVisible >= info.totalItemsCount - LOAD_MORE_THRESHOLD) to
        songs.size
    }
      .distinctUntilChanged()
      .collect { (nearEnd, _) -> if (nearEnd) viewModel.loadMoreSongs() }
  }

  var downloadState by remember { mutableIntStateOf(Download.STATE_STOPPED) }
  LaunchedEffect(songs) {
    if (songs.isEmpty()) {
      downloadState = Download.STATE_STOPPED
      return@LaunchedEffect
    }
    downloadUtil.downloads.collect { downloads ->
      downloadState = DownloadUtil.computeDownloadState(songs.map { it.id }, downloads)
    }
  }

  val filteredSongs =
    remember(songs, query, oldestFirst, hidePlayed, episodeProgress, playlist) {
      val visible =
        if (hidePlayed && playlist?.isPodcast == true) {
          songs.filterNot { episodeProgress[it.id]?.finished == true }
        } else {
          songs
        }
      val ordered = if (oldestFirst) visible.asReversed() else visible
      val indexed = ordered.mapIndexed { i, song -> i to song }
      if (query.text.isEmpty()) indexed
      else
        indexed.filter { (_, song) ->
          song.title.contains(query.text, true) ||
            song.artists.fastAny { a -> a.name.contains(query.text, true) }
        }
    }

  var inSelectMode by rememberSaveable { mutableStateOf(false) }
  val selection = rememberPlaylistSelection<String>()
  val onExitSelectionMode = {
    inSelectMode = false
    selection.clear()
  }

  val focusRequester = remember { FocusRequester() }
  LaunchedEffect(isSearching) {
    if (isSearching) focusRequester.requestFocus()
  }

  LaunchedEffect(filteredSongs) {
    selection.fastForEachReversed { songId ->
      if (filteredSongs.none { it.second.id == songId }) selection.remove(songId)
    }
  }

  val transparentAppBar by remember {
    derivedStateOf {
      lazyListState.firstVisibleItemIndex == 0 && lazyListState.firstVisibleItemScrollOffset < 150
    }
  }

  val isRankedChart =
    remember(playlist?.id, playlist?.title) {
      playlist?.let { SpotifyEditorial.isRankedPlaylist(it.id, it.title) } ?: false
    }

  if (isSearching) {
    BackHandler {
      isSearching = false
      query = TextFieldValue()
    }
  } else if (inSelectMode) {
    BackHandler(onBack = onExitSelectionMode)
  }

  Box(Modifier.fillMaxSize().background(colors.canvas)) {
    ThematicFullPageBackground(modifier = Modifier.fillMaxSize())
    LazyColumn(
      state = lazyListState,
      contentPadding =
        LocalPlayerAwareWindowInsets.current.union(WindowInsets.ime).asPaddingValues(),
    ) {
      val loadedPlaylist = playlist
      if (loadedPlaylist == null || songs.isEmpty()) {
        if (isLoading) {
          item(key = "loading_placeholder") {
            Box(
              modifier = Modifier.fillMaxWidth().padding(32.dp),
              contentAlignment = Alignment.Center,
            ) {
              ContainedLoadingIndicator()
            }
          }
        }
      } else {
        if (!isSearching) {
          item(key = "playlist_header") {
            OnlinePlaylistHeader(
              playlist = loadedPlaylist,
              songs = songs,
              dbPlaylist = dbPlaylist,
              downloadState = downloadState,
              coroutineScope = coroutineScope,
              continuation = viewModel.continuation,
              loadAllSongs = viewModel::loadAllSongs,
              listedSongs = filteredSongs.map { it.second },
              oldestFirst = oldestFirst,
            )
          }
          if (loadedPlaylist.isPodcast) {
            item(key = "podcast_order") {
              PodcastFilterRow(
                oldestFirst = oldestFirst,
                onOrderChange = { oldestFirst = it },
                hidePlayed = hidePlayed,
                onToggleHidePlayed = { onHidePlayedChange(!hidePlayed) },
              )
            }
          }
        }

        itemsIndexed(filteredSongs) { index, (originalIndex, songItem) ->
          val onCheckedChange: (Boolean) -> Unit = { checked ->
            if (checked) selection.add(songItem.id) else selection.remove(songItem.id)
          }

          YouTubeListItem(
            item = songItem,
            rank = if (isRankedChart) originalIndex + 1 else null,
            isActive = mediaMetadata?.id == songItem.id,
            isPlaying = isPlaying,
            isSelected = inSelectMode && songItem.id in selection,
            shape = listItemShape(index, filteredSongs.size),
            modifier =
              Modifier.combinedClickable(
                  enabled = !hideExplicit || !songItem.explicit,
                  onClick = {
                    when {
                      inSelectMode -> onCheckedChange(songItem.id !in selection)
                      songItem.id == mediaMetadata?.id -> playerConnection.togglePlayPause()
                      else -> {
                        val newestFirst = loadedPlaylist.isPodcast && !oldestFirst
                        val listed = filteredSongs.map { it.second }
                        playerConnection.playQueue(
                          YouTubePlaylistQueue(
                            playlistId = loadedPlaylist.id,
                            playlistTitle = loadedPlaylist.title,
                            initialSongs = if (newestFirst) listed.asReversed() else listed,
                            initialContinuation =
                              if (oldestFirst || loadedPlaylist.isPodcast) null
                              else viewModel.continuation,
                            startIndex = if (newestFirst) listed.lastIndex - index else index,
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
            trailingContent = {
              if (inSelectMode) {
                Checkbox(checked = songItem.id in selection, onCheckedChange = onCheckedChange)
              } else {
                if (songItem.isPodcastEpisode && songItem.description != null) {
                  IconButton(
                    onClick = { menuState.show { EpisodeDetails(songItem, menuState::dismiss) } }
                  ) {
                    Icon(painterResource(R.drawable.info), stringResource(R.string.episode_details))
                  }
                }
                IconButton(
                  onClick = {
                    menuState.show { YouTubeSongMenu(songItem, navController, menuState::dismiss) }
                  }
                ) {
                  Icon(painterResource(R.drawable.more_vert), null)
                }
              }
            },
          )
        }

        if (isLoadingMore) {
          item(key = "loading_more") {
            Box(
              modifier = Modifier.fillMaxWidth().padding(16.dp),
              contentAlignment = Alignment.Center,
            ) {
              ContainedLoadingIndicator()
            }
          }
        }

        if (relatedItems.isNotEmpty() && !isSearching) {
          item(key = "related_title") {
            NavigationTitle(
              title = stringResource(R.string.you_might_also_like),
              modifier = Modifier.animateItem(),
            )
          }

          item(key = "related_items") {
            OnlineRelatedItemsRow(
              relatedItems = relatedItems,
              navController = navController,
              playerConnection = playerConnection,
              menuState = menuState,
              haptic = haptic,
              coroutineScope = coroutineScope,
              modifier = Modifier.animateItem(),
            )
          }
        }

        item(key = "bottom_spacer") { Spacer(Modifier.height(50.dp)) }
      }
    }

    DraggableScrollbar(
      modifier =
        Modifier.padding(
            LocalPlayerAwareWindowInsets.current.union(WindowInsets.ime).asPaddingValues()
          )
          .align(Alignment.CenterEnd),
      scrollState = lazyListState,
      headerItems = if (isSearching) 0 else if (playlist?.isPodcast == true) 2 else 1,
    )

    OnlinePlaylistTopBar(
      title = playlist?.title.orEmpty(),
      inSelectMode = inSelectMode,
      isSearching = isSearching,
      transparentAppBar = transparentAppBar,
      query = query,
      focusRequester = focusRequester,
      filteredSongs = filteredSongs,
      selection = selection,
      onQueryChange = { query = it },
      onExitSelectionMode = onExitSelectionMode,
      onStartSearch = { isSearching = true },
      onStopSearch = {
        isSearching = false
        query = TextFieldValue()
      },
      navController = navController,
    )

    SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OnlinePlaylistTopBar(
  title: String,
  inSelectMode: Boolean,
  isSearching: Boolean,
  transparentAppBar: Boolean,
  query: TextFieldValue,
  focusRequester: FocusRequester,
  filteredSongs: List<Pair<Int, SongItem>>,
  selection: MutableList<String>,
  onQueryChange: (TextFieldValue) -> Unit,
  onExitSelectionMode: () -> Unit,
  onStartSearch: () -> Unit,
  onStopSearch: () -> Unit,
  navController: NavController,
) {
  val colors = SonanceStageTokens.colors
  val menuState = LocalMenuState.current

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
            onQueryChange = onQueryChange,
            focusRequester = focusRequester,
          )
        else ->
          AnimatedContent(
            targetState = !transparentAppBar,
            transitionSpec = { fadeIn().togetherWith(fadeOut()) },
            label = "TopAppBarTitle",
          ) { show ->
            if (show) {
              Text(
                text = title,
                style = SonanceStageTokens.type.stageTitle,
                color = colors.inkPrimary,
              )
            }
          }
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
            isSearching -> onStopSearch()
            inSelectMode -> onExitSelectionMode()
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
          checked = selection.size == filteredSongs.size && selection.isNotEmpty(),
          onCheckedChange = {
            val allSelected = selection.size == filteredSongs.size
            selection.clear()
            if (!allSelected) selection.addAll(filteredSongs.map { it.second.id })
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
              YouTubeSelectionSongMenu(
                songSelection =
                  filteredSongs.filter { it.second.id in selection }.map { it.second },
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
        StageKeyButton(
          contentDescription = stringResource(R.string.search),
          onClick = onStartSearch,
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
        containerColor = if (!transparentAppBar) colors.tray.copy(alpha = 0.94f) else Color.Transparent,
        scrolledContainerColor = colors.tray,
        titleContentColor = colors.inkPrimary,
        navigationIconContentColor = colors.inkPrimary,
        actionIconContentColor = colors.inkPrimary,
      ),
  )
}

private const val LOAD_MORE_THRESHOLD = 15
