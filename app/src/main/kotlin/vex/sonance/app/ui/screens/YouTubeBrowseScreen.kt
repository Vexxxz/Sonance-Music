package vex.sonance.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import kotlinx.coroutines.CoroutineScope
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.constants.GridItemSize
import vex.sonance.app.constants.GridItemsSizeKey
import vex.sonance.app.constants.GridThumbnailHeight
import vex.sonance.app.extensions.togglePlayPause
import vex.sonance.app.models.MediaMetadata
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.MenuState
import vex.sonance.app.ui.component.NavigationTitle
import vex.sonance.app.ui.component.StageTopHeader
import vex.sonance.app.ui.component.YouTubeGridItem
import vex.sonance.app.ui.component.shimmer.GridItemPlaceHolder
import vex.sonance.app.ui.component.shimmer.ShimmerHost
import vex.sonance.app.ui.menu.YouTubeAlbumMenu
import vex.sonance.app.ui.menu.YouTubeArtistMenu
import vex.sonance.app.ui.menu.YouTubePlaylistMenu
import vex.sonance.app.ui.menu.YouTubeSongMenu
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.viewmodels.YouTubeBrowseViewModel
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.YTItem

/** Displays items for a parameterized YouTube Music browse page (moods, genres, or playlists). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubeBrowseScreen(
  navController: NavController,
  viewModel: YouTubeBrowseViewModel = hiltViewModel(),
) {
  val colors = SonanceStageTokens.colors
  val menuState = LocalMenuState.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

  val browseResult by viewModel.result.collectAsState()
  val asmrPlaylists by viewModel.asmrPlaylists.collectAsState()
  val coroutineScope = rememberCoroutineScope()
  val gridItemSize by rememberEnumPreference(GridItemsSizeKey, GridItemSize.BIG)
  val allItems = browseResult?.items?.flatMap { it.items }.orEmpty()

  Box(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
    ThematicFullPageBackground(modifier = Modifier.fillMaxSize())

    YouTubeBrowseGrid(
      title = browseResult?.title.orEmpty().ifBlank { "Kurasi Musik" },
      isLoading = browseResult == null,
      items = allItems,
      asmrItems = asmrPlaylists,
      mediaMetadata = mediaMetadata,
      isPlaying = isPlaying,
      gridItemSize = gridItemSize,
      coroutineScope = coroutineScope,
      onBack = navController::navigateUp,
      onItemClick = { item ->
        handleYouTubeBrowseClick(item, mediaMetadata, playerConnection, navController)
      },
      onItemLongClick = { item ->
        showYouTubeBrowseMenu(menuState, navController, coroutineScope, item)
      },
    )
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun YouTubeBrowseGrid(
  title: String,
  isLoading: Boolean,
  items: List<YTItem>,
  asmrItems: List<YTItem>,
  mediaMetadata: MediaMetadata?,
  isPlaying: Boolean,
  gridItemSize: GridItemSize,
  coroutineScope: CoroutineScope,
  onBack: () -> Unit,
  onItemClick: (YTItem) -> Unit,
  onItemLongClick: (YTItem) -> Unit,
) {
  val haptic = LocalHapticFeedback.current
  val minColumnWidth =
    GridThumbnailHeight + if (gridItemSize == GridItemSize.BIG) 24.dp else (-24).dp
  val bottomInset =
    LocalPlayerAwareWindowInsets.current
      .only(WindowInsetsSides.Bottom)
      .asPaddingValues()
      .calculateBottomPadding()
  val primaryItems = items.distinctBy { it.id }
  val uniqueAsmrItems =
    asmrItems.filter { asmr -> primaryItems.none { it.id == asmr.id } }.distinctBy { it.id }
  val totalCount = primaryItems.size + uniqueAsmrItems.size

  LazyVerticalGrid(
    columns = GridCells.Adaptive(minSize = minColumnWidth),
    contentPadding =
      PaddingValues(top = 12.dp, bottom = bottomInset + 24.dp, start = 8.dp, end = 8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxSize().statusBarsPadding(),
  ) {
    item(span = { GridItemSpan(maxLineSpan) }, key = "yt_browse_header") {
      StageTopHeader(
        kicker = "Koleksi",
        title = title,
        subtitle = if (isLoading) "Memuat…" else "$totalCount pilihan",
        onBack = onBack,
      )
    }

    if (isLoading) {
      items(8) { ShimmerHost { GridItemPlaceHolder(fillMaxWidth = true) } }
    }

    items(items = primaryItems, key = { it.id }) { item ->
      YouTubeGridItem(
        item = item,
        isActive = isYouTubeBrowseItemActive(item, mediaMetadata),
        isPlaying = isPlaying,
        fillMaxWidth = true,
        coroutineScope = coroutineScope,
        modifier =
          Modifier.combinedClickable(
              onClick = { onItemClick(item) },
              onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onItemLongClick(item)
              },
            )
            .animateItem(),
      )
    }

    if (uniqueAsmrItems.isNotEmpty()) {
      item(span = { GridItemSpan(maxLineSpan) }, key = "yt_browse_asmr_header") {
        NavigationTitle(title = "Playlist ASMR")
      }

      items(items = uniqueAsmrItems, key = { "asmr_${it.id}" }) { item ->
        YouTubeGridItem(
          item = item,
          isActive = isYouTubeBrowseItemActive(item, mediaMetadata),
          isPlaying = isPlaying,
          fillMaxWidth = true,
          coroutineScope = coroutineScope,
          modifier =
            Modifier.combinedClickable(
                onClick = { onItemClick(item) },
                onLongClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  onItemLongClick(item)
                },
              )
              .animateItem(),
        )
      }
    }
  }
}

private fun isYouTubeBrowseItemActive(item: YTItem, mediaMetadata: MediaMetadata?): Boolean =
  when (item) {
    is SongItem -> mediaMetadata?.id == item.id
    is AlbumItem -> mediaMetadata?.album?.id == item.id
    else -> false
  }

private fun handleYouTubeBrowseClick(
  item: YTItem,
  mediaMetadata: MediaMetadata?,
  playerConnection: PlayerConnection,
  navController: NavController,
) {
  when (item) {
    is SongItem -> {
      if (item.id == mediaMetadata?.id) {
        playerConnection.togglePlayPause()
      } else {
        playerConnection.playQueue(YouTubeQueue.radio(item.toMediaMetadata()))
      }
    }
    is AlbumItem -> navController.navigate("album/${item.id}")
    is ArtistItem -> navController.navigate("artist/${item.id}")
    is PlaylistItem -> navController.navigate("online_playlist/${item.id}")
  }
}

private fun showYouTubeBrowseMenu(
  menuState: MenuState,
  navController: NavController,
  coroutineScope: CoroutineScope,
  item: YTItem,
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
      is ArtistItem ->
        YouTubeArtistMenu(
          artist = item,
          onDismiss = menuState::dismiss,
        )
      is PlaylistItem ->
        YouTubePlaylistMenu(
          playlist = item,
          coroutineScope = coroutineScope,
          onDismiss = menuState::dismiss,
        )
    }
  }
}
