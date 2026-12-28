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
import androidx.compose.material3.TopAppBarScrollBehavior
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
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.MenuState
import vex.sonance.app.ui.component.StageTopHeader
import vex.sonance.app.ui.component.YouTubeGridItem
import vex.sonance.app.ui.component.shimmer.GridItemPlaceHolder
import vex.sonance.app.ui.component.shimmer.ShimmerHost
import vex.sonance.app.ui.menu.YouTubeAlbumMenu
import vex.sonance.app.ui.menu.YouTubeArtistMenu
import vex.sonance.app.ui.menu.YouTubePlaylistMenu
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.viewmodels.BrowseViewModel
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.YTItem

/** Displays an adaptive grid of YouTube Music items for a browse endpoint. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseScreen(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
  browseId: String?,
  viewModel: BrowseViewModel = hiltViewModel(),
) {
  val colors = SonanceStageTokens.colors
  val menuState = LocalMenuState.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val haptic = LocalHapticFeedback.current

  val title by viewModel.title.collectAsState()
  val items by viewModel.items.collectAsState()

  val coroutineScope = rememberCoroutineScope()
  val gridItemSize by rememberEnumPreference(GridItemsSizeKey, GridItemSize.BIG)

  Box(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
    ThematicFullPageBackground(modifier = Modifier.fillMaxSize())

    BrowseItemsGrid(
      title = title.orEmpty().ifBlank { "Telusuri" },
      items = items,
      isPlaying = isPlaying,
      gridItemSize = gridItemSize,
      coroutineScope = coroutineScope,
      onBack = navController::navigateUp,
      onItemClick = { item -> navigateToBrowseItem(navController, item) },
      onItemLongClick = { item ->
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        showBrowseItemMenu(menuState, navController, coroutineScope, item)
      },
    )
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BrowseItemsGrid(
  title: String,
  items: List<YTItem>?,
  isPlaying: Boolean,
  gridItemSize: GridItemSize,
  coroutineScope: CoroutineScope,
  onBack: () -> Unit,
  onItemClick: (YTItem) -> Unit,
  onItemLongClick: (YTItem) -> Unit,
) {
  val minColumnWidth =
    GridThumbnailHeight + if (gridItemSize == GridItemSize.BIG) 24.dp else (-24).dp
  val bottomInset =
    LocalPlayerAwareWindowInsets.current
      .only(WindowInsetsSides.Bottom)
      .asPaddingValues()
      .calculateBottomPadding()

  LazyVerticalGrid(
    columns = GridCells.Adaptive(minSize = minColumnWidth),
    contentPadding =
      PaddingValues(top = 12.dp, bottom = bottomInset + 24.dp, start = 8.dp, end = 8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxSize().statusBarsPadding(),
  ) {
    item(span = { GridItemSpan(maxLineSpan) }, key = "browse_header") {
      StageTopHeader(
        kicker = "JELAJAH",
        title = title,
        subtitle = items?.let { "${it.size} item ditemukan" } ?: "Memuat daftar...",
        onBack = onBack,
      )
    }

    items?.let { loadedItems ->
      items(items = loadedItems.distinctBy { it.id }, key = { it.id }) { item ->
        YouTubeGridItem(
          item = item,
          isPlaying = isPlaying,
          fillMaxWidth = true,
          coroutineScope = coroutineScope,
          modifier =
            Modifier.combinedClickable(
              onClick = { onItemClick(item) },
              onLongClick = { onItemLongClick(item) },
            ),
        )
      }

      if (loadedItems.isEmpty()) {
        items(8) { ShimmerHost { GridItemPlaceHolder(fillMaxWidth = true) } }
      }
    }
  }
}

private fun navigateToBrowseItem(navController: NavController, item: YTItem) {
  when (item) {
    is AlbumItem -> navController.navigate("album/${item.id}")
    is PlaylistItem -> navController.navigate("online_playlist/${item.id}")
    is ArtistItem -> navController.navigate("artist/${item.id}")
    else -> Unit
  }
}

private fun showBrowseItemMenu(
  menuState: MenuState,
  navController: NavController,
  coroutineScope: CoroutineScope,
  item: YTItem,
) {
  menuState.show {
    when (item) {
      is AlbumItem ->
        YouTubeAlbumMenu(
          albumItem = item,
          navController = navController,
          onDismiss = menuState::dismiss,
        )
      is PlaylistItem ->
        YouTubePlaylistMenu(
          playlist = item,
          coroutineScope = coroutineScope,
          onDismiss = menuState::dismiss,
        )
      is ArtistItem -> YouTubeArtistMenu(artist = item, onDismiss = menuState::dismiss)
      else -> Unit
    }
  }
}
