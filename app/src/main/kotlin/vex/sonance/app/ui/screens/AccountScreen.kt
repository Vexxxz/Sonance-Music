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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import kotlinx.coroutines.CoroutineScope
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.R
import vex.sonance.app.constants.GridItemSize
import vex.sonance.app.constants.GridItemsSizeKey
import vex.sonance.app.constants.GridThumbnailHeight
import vex.sonance.app.ui.component.ChipsRow
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.MenuState
import vex.sonance.app.ui.component.StageStatusStrip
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
import vex.sonance.app.viewmodels.AccountContentType
import vex.sonance.app.viewmodels.AccountViewModel
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.ArtistItem
import vex.sonance.innertube.models.PlaylistItem
import vex.sonance.innertube.models.YTItem

/** Displays the signed-in user's YouTube Music playlists, albums, and subscribed artists. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun AccountScreen(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
  viewModel: AccountViewModel = hiltViewModel(),
) {
  val colors = SonanceStageTokens.colors
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current
  val coroutineScope = rememberCoroutineScope()

  val playlists by viewModel.playlists.collectAsState()
  val albums by viewModel.albums.collectAsState()
  val artists by viewModel.artists.collectAsState()
  val selectedContentType by viewModel.selectedContentType.collectAsState()
  val gridItemSize by rememberEnumPreference(GridItemsSizeKey, GridItemSize.BIG)
  val minCellSize = GridThumbnailHeight + if (gridItemSize == GridItemSize.BIG) 24.dp else (-24).dp
  val bottomInset =
    LocalPlayerAwareWindowInsets.current
      .only(WindowInsetsSides.Bottom)
      .asPaddingValues()
      .calculateBottomPadding()

  Box(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
    ThematicFullPageBackground(modifier = Modifier.fillMaxSize())

    LazyVerticalGrid(
      columns = GridCells.Adaptive(minSize = minCellSize),
      contentPadding =
        PaddingValues(top = 12.dp, bottom = bottomInset + 24.dp, start = 8.dp, end = 8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxSize().statusBarsPadding(),
    ) {
      item(span = { GridItemSpan(maxLineSpan) }, key = "account_header") {
        StageTopHeader(
          kicker = "AKUN",
          title = stringResource(R.string.account),
          subtitle = "Playlist, album tersimpan, dan artis dari akunmu.",
          onBack = navController::navigateUp,
        )
      }

      item(span = { GridItemSpan(maxLineSpan) }, key = "account_chips") {
        ChipsRow(
          chips =
            listOf(
              AccountContentType.PLAYLISTS to stringResource(R.string.filter_playlists),
              AccountContentType.ALBUMS to stringResource(R.string.filter_albums),
              AccountContentType.ARTISTS to stringResource(R.string.filter_artists),
            ),
          currentValue = selectedContentType,
          onValueUpdate = viewModel::setSelectedContentType,
        )
      }

      val activeItems: List<YTItem>? =
        when (selectedContentType) {
          AccountContentType.PLAYLISTS -> playlists
          AccountContentType.ALBUMS -> albums
          AccountContentType.ARTISTS -> artists
        }

      accountGridItems(
        items = activeItems,
        navController = navController,
        menuState = menuState,
        haptic = haptic,
        coroutineScope = coroutineScope,
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
private fun LazyGridScope.accountGridItems(
  items: List<YTItem>?,
  navController: NavController,
  menuState: MenuState,
  haptic: HapticFeedback,
  coroutineScope: CoroutineScope,
) {
  if (items == null) {
    items(8) { ShimmerHost { GridItemPlaceHolder(fillMaxWidth = true) } }
    return
  }

  if (items.isEmpty()) {
    item(span = { GridItemSpan(maxLineSpan) }) {
      StageStatusStrip(
        message = "Belum ada item di kategori akun ini.",
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
      )
    }
    return
  }

  items(items = items.distinctBy { it.id }, key = { it.id }) { item ->
    YouTubeGridItem(
      item = item,
      fillMaxWidth = true,
      modifier =
        Modifier.combinedClickable(
          onClick = { navigateToAccountItem(item, navController) },
          onLongClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            showAccountItemMenu(item, navController, menuState, coroutineScope)
          },
        ),
    )
  }
}

private fun navigateToAccountItem(item: YTItem, navController: NavController) {
  when (item) {
    is PlaylistItem -> navController.navigate("online_playlist/${item.id}")
    is AlbumItem -> navController.navigate("album/${item.id}")
    is ArtistItem -> navController.navigate("artist/${item.id}")
    else -> Unit
  }
}

private fun showAccountItemMenu(
  item: YTItem,
  navController: NavController,
  menuState: MenuState,
  coroutineScope: CoroutineScope,
) {
  menuState.show {
    when (item) {
      is PlaylistItem ->
        YouTubePlaylistMenu(
          playlist = item,
          coroutineScope = coroutineScope,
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
      else -> Unit
    }
  }
}
