package vex.sonance.app.ui.screens.artist

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.CONTENT_TYPE_ALBUM
import vex.sonance.app.constants.CONTENT_TYPE_HEADER
import vex.sonance.app.constants.GridItemSize
import vex.sonance.app.constants.GridItemsSizeKey
import vex.sonance.app.constants.GridThumbnailHeight
import vex.sonance.app.ui.component.LibraryAlbumGridItem
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.StageTopHeader
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.viewmodels.ArtistAlbumsViewModel

/** Displays all local library albums belonging to a given artist in a responsive grid. */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ArtistAlbumsScreen(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
  viewModel: ArtistAlbumsViewModel = hiltViewModel(),
) {
  val colors = SonanceStageTokens.colors
  val menuState = LocalMenuState.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

  val artist by viewModel.artist.collectAsState()
  val albums by viewModel.albums.collectAsState()

  val coroutineScope = rememberCoroutineScope()
  val lazyGridState = rememberLazyGridState()
  val gridItemSize by rememberEnumPreference(GridItemsSizeKey, GridItemSize.BIG)
  val minCellSize = GridThumbnailHeight + if (gridItemSize == GridItemSize.BIG) 24.dp else (-24).dp
  val snackbarHostState = remember { SnackbarHostState() }
  val bottomInset =
    LocalPlayerAwareWindowInsets.current
      .only(WindowInsetsSides.Bottom)
      .asPaddingValues()
      .calculateBottomPadding()

  Box(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
    ThematicFullPageBackground(modifier = Modifier.fillMaxSize())

    LazyVerticalGrid(
      state = lazyGridState,
      columns = GridCells.Adaptive(minSize = minCellSize),
      contentPadding =
        PaddingValues(top = 12.dp, bottom = bottomInset + 24.dp, start = 8.dp, end = 8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxSize().statusBarsPadding(),
    ) {
      item(
        key = "header",
        span = { GridItemSpan(maxLineSpan) },
        contentType = CONTENT_TYPE_HEADER,
      ) {
        StageTopHeader(
          kicker = "DISKOGRAFI LOKAL",
          title = artist?.artist?.name.orEmpty().ifBlank { "Album Artis" },
          subtitle = pluralStringResource(R.plurals.n_album, albums.size, albums.size),
          onBack = navController::navigateUp,
        )
      }

      items(
        items = albums.distinctBy { it.id },
        key = { it.id },
        contentType = { CONTENT_TYPE_ALBUM },
      ) { album ->
        LibraryAlbumGridItem(
          navController = navController,
          menuState = menuState,
          coroutineScope = coroutineScope,
          album = album,
          isActive = album.id == mediaMetadata?.album?.id,
          isPlaying = isPlaying,
          modifier = Modifier.animateItem(),
        )
      }
    }

    SnackbarHost(
      hostState = snackbarHostState,
      modifier =
        Modifier
          .windowInsetsPadding(LocalPlayerAwareWindowInsets.current)
          .align(Alignment.BottomCenter),
    )
  }
}
