package vex.sonance.app.ui.screens.artist

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import kotlinx.coroutines.CoroutineScope
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.GridItemSize
import vex.sonance.app.constants.GridItemsSizeKey
import vex.sonance.app.constants.GridThumbnailHeight
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.MenuState
import vex.sonance.app.ui.component.StageTopHeader
import vex.sonance.app.ui.component.YouTubeGridItem
import vex.sonance.app.ui.component.YouTubeListItem
import vex.sonance.app.ui.component.shimmer.GridItemPlaceHolder
import vex.sonance.app.ui.component.shimmer.ListItemPlaceHolder
import vex.sonance.app.ui.component.shimmer.ShimmerHost
import vex.sonance.app.ui.menu.YouTubeAlbumMenu
import vex.sonance.app.ui.menu.YouTubeArtistMenu
import vex.sonance.app.ui.menu.YouTubePlaylistMenu
import vex.sonance.app.ui.menu.YouTubeSongMenu
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.utils.listItemShape
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.viewmodels.ArtistItemsViewModel
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.WatchEndpoint
import vex.sonance.innertube.models.YTItem

/**
 * Displays a paginated list or grid of expanded artist items (songs, albums, singles, or
 * playlists).
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ArtistItemsScreen(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
  viewModel: ArtistItemsViewModel = hiltViewModel(),
) {
  val colors = SonanceStageTokens.colors
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

  val lazyListState = rememberLazyListState()
  val lazyGridState = rememberLazyGridState()
  val coroutineScope = rememberCoroutineScope()
  val gridItemSize by rememberEnumPreference(GridItemsSizeKey, GridItemSize.BIG)
  val minCellSize = GridThumbnailHeight + if (gridItemSize == GridItemSize.BIG) 24.dp else (-24).dp

  val title by viewModel.title.collectAsState()
  val itemsPage by viewModel.itemsPage.collectAsState()
  val bottomInset =
    LocalPlayerAwareWindowInsets.current
      .only(WindowInsetsSides.Bottom)
      .asPaddingValues()
      .calculateBottomPadding()

  LaunchedEffect(lazyListState) {
    snapshotFlow { lazyListState.layoutInfo.visibleItemsInfo.any { it.key == "loading" } }
      .collect { if (it) viewModel.loadMore() }
  }

  LaunchedEffect(lazyGridState) {
    snapshotFlow { lazyGridState.layoutInfo.visibleItemsInfo.any { it.key == "loading" } }
      .collect { if (it) viewModel.loadMore() }
  }

  Box(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
    ThematicFullPageBackground(modifier = Modifier.fillMaxSize())

    if (itemsPage == null) {
      LazyColumn(
        contentPadding = PaddingValues(top = 12.dp, bottom = bottomInset + 24.dp),
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
      ) {
        item {
          StageTopHeader(
            kicker = "KATALOG ARTIS",
            title = title.ifBlank { "Memuat…" },
            onBack = navController::navigateUp,
          )
        }
        item {
          ShimmerHost(modifier = Modifier.windowInsetsPadding(LocalPlayerAwareWindowInsets.current)) {
            repeat(8) { ListItemPlaceHolder() }
          }
        }
      }
      return@Box
    }

    val distinctItems = itemsPage?.items.orEmpty().distinctBy { it.id }
    if (distinctItems.firstOrNull() is SongItem) {
      LazyColumn(
        state = lazyListState,
        contentPadding = PaddingValues(top = 12.dp, bottom = bottomInset + 24.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
      ) {
        item(key = "artist_items_header") {
          StageTopHeader(
            kicker = "KATALOG ARTIS",
            title = title,
            subtitle = "${distinctItems.size} item dimuat",
            onBack = navController::navigateUp,
          )
        }

        itemsIndexed(items = distinctItems, key = { _, item -> item.id }) { index, item ->
          YouTubeListItem(
            item = item,
            rank = index + 1,
            isActive = isItemActive(item, mediaMetadata),
            isPlaying = isPlaying,
            shape = listItemShape(index, distinctItems.size),
            trailingContent = {
              IconButton(onClick = { showItemMenu(item, menuState, navController, coroutineScope) }) {
                Icon(
                  painter = painterResource(R.drawable.more_vert),
                  contentDescription = "Opsi item",
                )
              }
            },
            modifier =
              Modifier.clickable {
                handleItemClick(
                  item = item,
                  toggleIfCurrentSong = true,
                  mediaMetadata = mediaMetadata,
                  playerConnection = playerConnection,
                  navController = navController,
                )
              },
          )
        }

        if (itemsPage?.continuation != null) {
          item(key = "loading") { ShimmerHost { repeat(3) { ListItemPlaceHolder() } } }
        }
      }
    } else {
      LazyVerticalGrid(
        state = lazyGridState,
        columns = GridCells.Adaptive(minSize = minCellSize),
        contentPadding =
          PaddingValues(top = 12.dp, bottom = bottomInset + 24.dp, start = 8.dp, end = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
      ) {
        item(span = { GridItemSpan(maxLineSpan) }, key = "artist_items_grid_header") {
          StageTopHeader(
            kicker = "KATALOG ARTIS",
            title = title,
            subtitle = "${distinctItems.size} item dimuat",
            onBack = navController::navigateUp,
          )
        }

        items(items = distinctItems, key = { it.id }) { item ->
          YouTubeGridItem(
            item = item,
            isActive = isItemActive(item, mediaMetadata),
            isPlaying = isPlaying,
            fillMaxWidth = true,
            coroutineScope = coroutineScope,
            modifier =
              Modifier.combinedClickable(
                  onClick = {
                    handleItemClick(
                      item = item,
                      toggleIfCurrentSong = false,
                      mediaMetadata = mediaMetadata,
                      playerConnection = playerConnection,
                      navController = navController,
                    )
                  },
                  onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    showItemMenu(item, menuState, navController, coroutineScope)
                  },
                )
                .animateItem(),
          )
        }

        if (itemsPage?.continuation != null) {
          item(key = "loading") {
            ShimmerHost(Modifier.animateItem()) { GridItemPlaceHolder(fillMaxWidth = true) }
          }
        }
      }
    }
  }
}

private fun isItemActive(item: YTItem, mediaMetadata: MediaMetadata?): Boolean =
  when (item) {
    is SongItem -> mediaMetadata?.id == item.id
    is AlbumItem -> mediaMetadata?.album?.id == item.id
    else -> false
  }

private fun handleItemClick(
  item: YTItem,
  toggleIfCurrentSong: Boolean,
  mediaMetadata: MediaMetadata?,
  playerConnection: PlayerConnection,
  navController: NavController,
) {
  when (item) {
    is SongItem -> {
      if (toggleIfCurrentSong && item.id == mediaMetadata?.id) {
        playerConnection.togglePlayPause()
      } else {
        playerConnection.playQueue(
          YouTubeQueue(item.endpoint ?: WatchEndpoint(videoId = item.id), item.toMediaMetadata())
        )
      }
    }
    is AlbumItem -> navController.navigate("album/${item.id}")
    is ArtistItem -> navController.navigate("artist/${item.id}")
    is PlaylistItem -> navController.navigate("online_playlist/${item.id}")
  }
}

private fun showItemMenu(
  item: YTItem,
  menuState: MenuState,
  navController: NavController,
  coroutineScope: CoroutineScope,
) {
  menuState.show {
    when (item) {
      is SongItem ->
        YouTubeSongMenu(
          song = item,
          navController = navController,
          onDismiss = menuState::dismiss,
        )
      is AlbumItem ->
        YouTubeAlbumMenu(
          albumItem = item,
          navController = navController,
          onDismiss = menuState::dismiss,
        )
      is ArtistItem -> YouTubeArtistMenu(artist = item, onDismiss = menuState::dismiss)
      is PlaylistItem ->
        YouTubePlaylistMenu(
          playlist = item,
          coroutineScope = coroutineScope,
          onDismiss = menuState::dismiss,
        )
    }
  }
}
