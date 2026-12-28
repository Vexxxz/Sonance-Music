package vex.sonance.app.ui.screens.playlist

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.spotify.SpotifyEditorial
import vex.sonance.app.spotify.SpotifyMapper
import vex.sonance.app.ui.component.DraggableScrollbar
import vex.sonance.app.ui.component.EmptyPlaceholder
import vex.sonance.app.ui.component.LibraryEmptyCard
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground

/** Screen displaying a live Spotify playlist or liked tracks with on-demand stream resolution. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpotifyPlaylistDetailScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  playlistId: String,
  playlistTitle: String,
  playlistCover: String,
  viewModel: SpotifyPlaylistDetailViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsState()
  val playerConnection = LocalPlayerConnection.current
  val mediaMetadata by
    playerConnection?.mediaMetadata?.collectAsState() ?: remember { mutableStateOf(null) }
  val isPlaying by
    playerConnection?.isEffectivelyPlaying?.collectAsState() ?: remember { mutableStateOf(false) }

  val coroutineScope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  val lazyListState = rememberLazyListState()
  val menuState = LocalMenuState.current
  val context = LocalContext.current
  val colors = SonanceStageTokens.colors

  var isSearching by rememberSaveable { mutableStateOf(false) }
  var showAddSongDialog by rememberSaveable { mutableStateOf(false) }
  var query by
    rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
  val focusRequester = remember { FocusRequester() }

  LaunchedEffect(isSearching) {
    if (isSearching) focusRequester.requestFocus()
  }

  if (isSearching) {
    BackHandler {
      isSearching = false
      query = TextFieldValue()
    }
  }

  val refreshRotation = remember { Animatable(0f) }
  var spinRequested by remember { mutableStateOf(false) }
  LaunchedEffect(uiState.isLoading, spinRequested) {
    if (!uiState.isLoading && !spinRequested) return@LaunchedEffect
    while (uiState.isLoading || spinRequested) {
      spinRequested = false
      refreshRotation.animateTo(
        targetValue = refreshRotation.value + 360f,
        animationSpec = tween(durationMillis = 700, easing = LinearEasing),
      )
    }
    refreshRotation.snapTo(refreshRotation.value % 360f)
  }

  val effectiveTitle = uiState.title.ifBlank { playlistTitle }
  val effectiveCover =
    uiState.coverUrl?.takeIf { it.isNotBlank() }
      ?: playlistCover.takeIf { it.isNotBlank() }
      ?: uiState.tracks.firstOrNull()?.let { SpotifyMapper.getTrackThumbnail(it) }

  val isRankedChart =
    remember(playlistId, effectiveTitle) {
      SpotifyEditorial.isRankedPlaylist(playlistId, effectiveTitle)
    }
  val rankedTracks =
    remember(uiState.tracks) { uiState.tracks.mapIndexed { idx, track -> (idx + 1) to track } }
  val displayedRankedTracks =
    remember(rankedTracks, isSearching, query.text) {
      if (!isSearching || query.text.isEmpty()) rankedTracks
      else
        rankedTracks.filter { (_, track) ->
          track.name.contains(query.text, ignoreCase = true) ||
            track.artists.any { it.name.contains(query.text, ignoreCase = true) }
        }
    }
  val displayedTracks = remember(displayedRankedTracks) { displayedRankedTracks.map { it.second } }

  val isPlaylistCurrent =
    uiState.tracks.any { it.name.equals(mediaMetadata?.title, ignoreCase = true) }
  val isPlaylistPlaying = isPlaying && isPlaylistCurrent
  val transparentAppBar by remember {
    derivedStateOf {
      lazyListState.firstVisibleItemIndex == 0 && lazyListState.firstVisibleItemScrollOffset < 150
    }
  }

  val showResolveError: (String) -> Unit = { message ->
    coroutineScope.launch { snackbarHostState.showSnackbar(message) }
  }

  Box(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
    ThematicFullPageBackground(modifier = Modifier.fillMaxSize())
    if (uiState.isLoading && uiState.tracks.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
          modifier = Modifier.size(36.dp),
          color = colors.accent,
        )
      }
    } else {
      LazyColumn(
        state = lazyListState,
        modifier = Modifier.fillMaxSize(),
        contentPadding =
          LocalPlayerAwareWindowInsets.current.union(WindowInsets.ime).asPaddingValues(),
      ) {
        if (!isSearching) {
          item(key = "header") {
            SpotifyPlaylistHeader(
              title = effectiveTitle,
              coverUrl = effectiveCover,
              tracks = uiState.tracks,
              totalCount = if (uiState.totalCount > 0) uiState.totalCount else uiState.tracks.size,
              isPlaylistPlaying = isPlaylistPlaying,
              onPlayClick = {
                if (isPlaylistCurrent) {
                  playerConnection?.togglePlayPause()
                } else {
                  viewModel.playPlaylist(
                    tracks = uiState.tracks,
                    startIndex = 0,
                    title = effectiveTitle,
                    playerConnection = playerConnection,
                    onError = { showResolveError("Unable to match stream on YouTube/Addon") },
                  )
                }
              },
              onShuffle = {
                viewModel.playPlaylist(
                  tracks = uiState.tracks.shuffled(),
                  startIndex = 0,
                  title = "$effectiveTitle (Mix)",
                  playerConnection = playerConnection,
                  onError = { showResolveError("Unable to match stream on YouTube/Addon") },
                )
              },
              onShare = {
                val shareUrl =
                  if (playlistId == "liked") "https://open.spotify.com/collection/tracks"
                  else "https://open.spotify.com/playlist/$playlistId"
                shareTextLink(context, "$effectiveTitle: $shareUrl")
              },
              onAddSong = { showAddSongDialog = true },
            )
          }
        }

        if (isSearching && displayedTracks.isEmpty()) {
          item(key = "empty_search") {
            EmptyPlaceholder(
              icon = R.drawable.search,
              text = stringResource(R.string.no_results_found),
              modifier = Modifier.padding(top = 64.dp),
            )
          }
        } else if (!uiState.isLoading && displayedTracks.isEmpty()) {
          item(key = "empty_playlist") {
            LibraryEmptyCard(
              icon = if (playlistId == "liked") R.drawable.favorite else R.drawable.queue_music,
              title = effectiveTitle,
              subtitle =
                if (playlistId == "liked") stringResource(R.string.liked_empty)
                else stringResource(R.string.spotify_playlist_empty_desc),
              accentColor = Color(0xFF1DB954),
              modifier = Modifier.padding(top = 8.dp).animateItem(),
            )
          }
        }

        itemsIndexed(
          items = displayedRankedTracks,
          key = { index, (rank, track) -> "${track.id}_${rank}_$index" },
        ) { index, (rank, track) ->
          val isCurrentSong = mediaMetadata?.title.equals(track.name, ignoreCase = true)
          SpotifyTrackRow(
            track = track,
            rank = rank,
            index = index,
            totalCount = displayedTracks.size,
            isRankedChart = isRankedChart,
            isCurrentSong = isCurrentSong,
            isPlaying = isPlaying,
            isResolving = uiState.resolvingTrackId == track.id,
            onClick = {
              if (isCurrentSong) {
                playerConnection?.togglePlayPause()
              } else {
                viewModel.playPlaylist(
                  tracks = displayedTracks,
                  startIndex = index,
                  title = effectiveTitle,
                  playerConnection = playerConnection,
                  onError = {
                    showResolveError("Could not match \"${track.name}\" to a playable stream")
                  },
                )
              }
            },
            onMoreClick = {
              menuState.show {
                SpotifyTrackMenu(
                  track = track,
                  initialSong = viewModel.getCachedTrackItem(track.id),
                  resolveSong = { viewModel.resolveTrackItem(track) },
                  navController = navController,
                  onDismiss = menuState::dismiss,
                )
              }
            },
          )
        }
      }
    }

    DraggableScrollbar(
      modifier =
        Modifier.padding(
            LocalPlayerAwareWindowInsets.current.union(WindowInsets.ime).asPaddingValues()
          )
          .align(Alignment.CenterEnd),
      scrollState = lazyListState,
      headerItems = if (isSearching) 0 else 1,
    )

    SpotifyPlaylistTopBar(
      title = effectiveTitle,
      isSearching = isSearching,
      transparentAppBar = transparentAppBar,
      query = query,
      focusRequester = focusRequester,
      refreshRotationDeg = refreshRotation.value,
      scrollBehavior = scrollBehavior,
      onQueryChange = { query = it },
      onClearQuery = { query = TextFieldValue() },
      onStopSearch = {
        isSearching = false
        query = TextFieldValue()
      },
      onNavigateUp = { navController.navigateUp() },
      onShowAddSong = { showAddSongDialog = true },
      onStartSearch = { isSearching = true },
      onRefresh = {
        spinRequested = true
        coroutineScope.launch {
          val success = viewModel.refreshAndAwait()
          Toast.makeText(
              context,
              context.getString(
                if (success) R.string.spotify_sync_success else R.string.spotify_sync_failed
              ),
              Toast.LENGTH_SHORT,
            )
            .show()
        }
      },
    )

    AddSongToSpotifyDialog(
      isVisible = showAddSongDialog,
      playlistTitle = effectiveTitle,
      onDismiss = { showAddSongDialog = false },
      onSearch = viewModel::searchTracks,
      onAddTrack = viewModel::addTrack,
    )

    SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpotifyPlaylistTopBar(
  title: String,
  isSearching: Boolean,
  transparentAppBar: Boolean,
  query: TextFieldValue,
  focusRequester: FocusRequester,
  refreshRotationDeg: Float,
  scrollBehavior: TopAppBarScrollBehavior,
  onQueryChange: (TextFieldValue) -> Unit,
  onClearQuery: () -> Unit,
  onStopSearch: () -> Unit,
  onNavigateUp: () -> Unit,
  onShowAddSong: () -> Unit,
  onStartSearch: () -> Unit,
  onRefresh: () -> Unit,
) {
  val colors = SonanceStageTokens.colors

  TopAppBar(
    title = {
      if (isSearching) {
        PlaylistSearchTextField(
          query = query,
          onQueryChange = onQueryChange,
          focusRequester = focusRequester,
        )
      } else {
        AnimatedVisibility(visible = !transparentAppBar, enter = fadeIn(), exit = fadeOut()) {
          Text(
            text = title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = SonanceStageTokens.type.stageTitle,
            color = colors.inkPrimary,
          )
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
        onClick = { if (isSearching) onStopSearch() else onNavigateUp() },
      ) {
        Icon(
          painter = painterResource(R.drawable.arrow_back),
          contentDescription = "Back",
          tint = colors.inkPrimary,
          modifier = Modifier.size(18.dp),
        )
      }
    },
    actions = {
      if (isSearching) {
        if (query.text.isNotEmpty()) {
          StageKeyButton(
            contentDescription = "Clear search",
            size = 38.dp,
            shape = SonanceStageTokens.shapes.orb,
            modifier = Modifier.padding(end = 8.dp),
            onClick = onClearQuery,
          ) {
            Icon(
              painter = painterResource(R.drawable.close),
              contentDescription = "Clear search",
              tint = colors.inkPrimary,
              modifier = Modifier.size(16.dp),
            )
          }
        }
      } else {
        androidx.compose.foundation.layout.Row(
          modifier = Modifier.padding(end = 8.dp),
          horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          StageKeyButton(
            contentDescription = stringResource(R.string.add_to_playlist),
            size = 40.dp,
            shape = SonanceStageTokens.shapes.orb,
            containerColor = colors.tray.copy(alpha = 0.88f),
            onClick = onShowAddSong,
          ) {
            Icon(
              painter = painterResource(R.drawable.add),
              contentDescription = stringResource(R.string.add_to_playlist),
              tint = colors.inkPrimary,
              modifier = Modifier.size(18.dp),
            )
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
              contentDescription = stringResource(R.string.search),
              tint = colors.inkPrimary,
              modifier = Modifier.size(18.dp),
            )
          }
          StageKeyButton(
            contentDescription = "Refresh",
            size = 40.dp,
            shape = SonanceStageTokens.shapes.orb,
            containerColor = colors.tray.copy(alpha = 0.88f),
            onClick = onRefresh,
          ) {
            Icon(
              painter = painterResource(R.drawable.cached),
              contentDescription = "Refresh",
              modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = refreshRotationDeg },
              tint = colors.inkPrimary,
            )
          }
        }
      }
    },
    colors =
      TopAppBarDefaults.topAppBarColors(
        containerColor =
          if (transparentAppBar && !isSearching) Color.Transparent else colors.tray.copy(alpha = 0.94f),
        scrolledContainerColor = colors.tray,
        titleContentColor = colors.inkPrimary,
        navigationIconContentColor = colors.inkPrimary,
        actionIconContentColor = colors.inkPrimary,
      ),
    scrollBehavior = scrollBehavior,
  )
}
