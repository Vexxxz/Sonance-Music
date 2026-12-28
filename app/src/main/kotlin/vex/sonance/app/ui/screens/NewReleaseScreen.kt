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
import androidx.compose.ui.res.stringResource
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
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.StageTopHeader
import vex.sonance.app.ui.component.YouTubeGridItem
import vex.sonance.app.ui.component.shimmer.GridItemPlaceHolder
import vex.sonance.app.ui.component.shimmer.ShimmerHost
import vex.sonance.app.ui.menu.YouTubeAlbumMenu
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.viewmodels.NewReleaseViewModel
import vex.sonance.innertube.models.AlbumItem

/** Displays a grid of newly released albums ordered by listener affinity. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewReleaseScreen(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
  viewModel: NewReleaseViewModel = hiltViewModel(),
) {
  val colors = SonanceStageTokens.colors
  val menuState = LocalMenuState.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
  val newReleaseAlbums by viewModel.newReleaseAlbums.collectAsState()
  val coroutineScope = rememberCoroutineScope()
  val gridItemSize by rememberEnumPreference(GridItemsSizeKey, GridItemSize.BIG)

  Box(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
    ThematicFullPageBackground(modifier = Modifier.fillMaxSize())

    NewReleaseAlbumGrid(
      albums = newReleaseAlbums,
      activeAlbumId = mediaMetadata?.album?.id,
      isPlaying = isPlaying,
      gridItemSize = gridItemSize,
      coroutineScope = coroutineScope,
      onBack = navController::navigateUp,
      onAlbumClick = { album -> navController.navigate("album/${album.id}") },
      onShowAlbumMenu = { album ->
        menuState.show {
          YouTubeAlbumMenu(
            albumItem = album,
            navController = navController,
            onDismiss = menuState::dismiss,
          )
        }
      },
    )
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NewReleaseAlbumGrid(
  albums: List<AlbumItem>,
  activeAlbumId: String?,
  isPlaying: Boolean,
  gridItemSize: GridItemSize,
  coroutineScope: CoroutineScope,
  onBack: () -> Unit,
  onAlbumClick: (AlbumItem) -> Unit,
  onShowAlbumMenu: (AlbumItem) -> Unit,
) {
  val haptic = LocalHapticFeedback.current
  val minColumnWidth =
    GridThumbnailHeight + if (gridItemSize == GridItemSize.BIG) 24.dp else (-24).dp
  val bottomInset =
    LocalPlayerAwareWindowInsets.current
      .only(WindowInsetsSides.Bottom)
      .asPaddingValues()
      .calculateBottomPadding()

  LazyVerticalGrid(
    columns = GridCells.Adaptive(minSize = minColumnWidth),
    contentPadding = PaddingValues(top = 12.dp, bottom = bottomInset + 24.dp, start = 8.dp, end = 8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxSize().statusBarsPadding(),
  ) {
    item(span = { GridItemSpan(maxLineSpan) }, key = "new_release_header") {
      StageTopHeader(
        kicker = "RILIS BARU",
        title = stringResource(R.string.new_release_albums),
        subtitle =
          if (albums.isEmpty()) "Memuat rilisan album terbaru…"
          else "${albums.size} album dikurasi sesuai riwayat dengarmu",
        onBack = onBack,
      )
    }

    items(
      items = albums.distinctBy { it.id },
      key = { it.id },
    ) { album ->
      YouTubeGridItem(
        item = album,
        isActive = activeAlbumId == album.id,
        isPlaying = isPlaying,
        fillMaxWidth = true,
        coroutineScope = coroutineScope,
        modifier =
          Modifier.combinedClickable(
            onClick = { onAlbumClick(album) },
            onLongClick = {
              haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              onShowAlbumMenu(album)
            },
          ),
      )
    }

    if (albums.isEmpty()) {
      items(8) { ShimmerHost { GridItemPlaceHolder(fillMaxWidth = true) } }
    }
  }
}
