package vex.sonance.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import kotlinx.coroutines.CoroutineScope
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.StageActionButton
import vex.sonance.app.ui.component.StageButtonTone
import vex.sonance.app.ui.component.YouTubeGridItem
import vex.sonance.app.ui.component.shimmer.GridItemPlaceHolder
import vex.sonance.app.ui.component.shimmer.ShimmerHost
import vex.sonance.app.ui.component.shimmer.TextPlaceholder
import vex.sonance.app.ui.menu.YouTubeAlbumMenu
import vex.sonance.app.ui.menu.YouTubeSongMenu
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.viewmodels.ChartsViewModel
import vex.sonance.app.viewmodels.ExploreViewModel
import vex.sonance.innertube.models.AlbumItem
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.pages.ChartsPage
import vex.sonance.innertube.pages.ExplorePage
import vex.sonance.innertube.pages.MoodAndGenres

private const val TOP_MUSIC_VIDEOS_TITLE = "Top music videos"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
  navController: NavController,
  exploreViewModel: ExploreViewModel = hiltViewModel(),
  chartsViewModel: ChartsViewModel = hiltViewModel(),
) {
  val colors = SonanceStageTokens.colors
  val menuState = LocalMenuState.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

  val explorePage by exploreViewModel.explorePage.collectAsState()
  val chartsPage by chartsViewModel.chartsPage.collectAsState()
  val isChartsLoading by chartsViewModel.isLoading.collectAsState()

  val coroutineScope = rememberCoroutineScope()
  val scrollState = rememberScrollState()

  val backStackEntry by navController.currentBackStackEntryAsState()
  val scrollToTop by
    backStackEntry?.savedStateHandle?.getStateFlow("scrollToTop", false)?.collectAsState() ?: return

  LaunchedEffect(Unit) {
    if (chartsPage == null) {
      chartsViewModel.loadCharts()
    }
  }

  LaunchedEffect(scrollToTop) {
    if (scrollToTop) {
      scrollState.animateScrollTo(0)
      backStackEntry?.savedStateHandle?.set("scrollToTop", false)
    }
  }

  val showSongMenu: (SongItem) -> Unit = { song ->
    menuState.show {
      YouTubeSongMenu(
        song = song,
        navController = navController,
        onDismiss = menuState::dismiss,
      )
    }
  }

  val insetsPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues()

  Box(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
    ThematicFullPageBackground(modifier = Modifier.fillMaxSize())

    Column(
      modifier = Modifier.fillMaxSize().verticalScroll(scrollState),
      verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
      Spacer(Modifier.height(insetsPadding.calculateTopPadding()))

      if (isChartsLoading || chartsPage == null || explorePage == null) {
        ExploreLoadingShimmer()
      } else {
        ExploreSections(
          chartsPage = chartsPage,
          explorePage = explorePage,
          activeSongId = mediaMetadata?.id,
          activeAlbumId = mediaMetadata?.album?.id,
          isPlaying = isPlaying,
          coroutineScope = coroutineScope,
          navController = navController,
          onSongClick = { song -> playerConnection.playOrToggleChartSong(song, mediaMetadata?.id) },
          onShowSongMenu = showSongMenu,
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

      Spacer(Modifier.height(insetsPadding.calculateBottomPadding() + 24.dp))
    }
  }
}

@Composable
private fun ExploreLoadingShimmer() {
  ShimmerHost {
    TextPlaceholder(
      height = 36.dp,
      modifier = Modifier.padding(12.dp).fillMaxWidth(0.5f),
    )
    ChartsSongGridShimmerPlaceholder()

    repeat(2) {
      TextPlaceholder(
        height = 36.dp,
        modifier = Modifier.padding(vertical = 12.dp, horizontal = 12.dp).width(250.dp),
      )
      Row { repeat(2) { GridItemPlaceHolder() } }
    }

    TextPlaceholder(
      height = 36.dp,
      modifier = Modifier.padding(vertical = 12.dp, horizontal = 12.dp).width(250.dp),
    )
    repeat(4) {
      Row {
        repeat(2) {
          TextPlaceholder(
            height = MoodAndGenresButtonHeight,
            modifier = Modifier.padding(horizontal = 6.dp).width(200.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun ExploreSections(
  chartsPage: ChartsPage?,
  explorePage: ExplorePage?,
  activeSongId: String?,
  activeAlbumId: String?,
  isPlaying: Boolean,
  coroutineScope: CoroutineScope,
  navController: NavController,
  onSongClick: (SongItem) -> Unit,
  onShowSongMenu: (SongItem) -> Unit,
  onShowAlbumMenu: (AlbumItem) -> Unit,
) {
  val chartSections = chartsPage?.sections.orEmpty()

  chartSections
    .filter { it.title != TOP_MUSIC_VIDEOS_TITLE }
    .forEach { section ->
      ExploreSectionHeading(
        kicker = "TANGGA LAGU",
        title = chartSectionDisplayTitle(section.title),
      )
      ChartsSongsGridSection(
        songs = section.items.filterIsInstance<SongItem>().distinctBy { it.id },
        activeSongId = activeSongId,
        isPlaying = isPlaying,
        onSongClick = onSongClick,
        onShowSongMenu = onShowSongMenu,
      )
    }

  explorePage?.newReleaseAlbums?.let { albums ->
    NewReleaseAlbumsSection(
      albums = albums,
      activeAlbumId = activeAlbumId,
      isPlaying = isPlaying,
      coroutineScope = coroutineScope,
      onAlbumClick = { album -> navController.navigate("album/${album.id}") },
      onShowAlbumMenu = onShowAlbumMenu,
      onHeaderClick = { navController.navigate("new_release") },
    )
  }

  chartSections
    .find { it.title == TOP_MUSIC_VIDEOS_TITLE }
    ?.let { topVideosSection ->
      ExploreSectionHeading(
        kicker = "VIDEO MUSIK",
        title = stringResource(R.string.top_music_videos),
      )
      TopMusicVideosRowSection(
        videos = topVideosSection.items.filterIsInstance<SongItem>().distinctBy { it.id },
        activeSongId = activeSongId,
        isPlaying = isPlaying,
        coroutineScope = coroutineScope,
        onVideoClick = onSongClick,
        onShowVideoMenu = onShowSongMenu,
      )
    }

  explorePage?.moodAndGenres?.let { moodAndGenres ->
    ExploreMoodAndGenresSection(
      items = moodAndGenres,
      onHeaderClick = { navController.navigate("mood_and_genres") },
      onItemClick = { item ->
        navController.navigate(
          "youtube_browse/${item.endpoint.browseId}?params=${item.endpoint.params}"
        )
      },
    )
  }
}

@Composable
private fun ExploreSectionHeading(
  kicker: String,
  title: String,
  onAction: (() -> Unit)? = null,
) {
  val colors = SonanceStageTokens.colors
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .padding(horizontal = SonanceStageTokens.spacing.screenHorizontal),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = kicker,
        style = SonanceStageTokens.type.microTag,
        color = colors.accent,
      )
      Text(
        text = title,
        style = SonanceStageTokens.type.stageHeadline,
        color = colors.inkPrimary,
      )
    }
    if (onAction != null) {
      StageActionButton(
        label = "Lihat Semua",
        onClick = onAction,
        tone = StageButtonTone.Ghost,
        minHeight = 36.dp,
        shape = SonanceStageTokens.shapes.tag,
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NewReleaseAlbumsSection(
  albums: List<AlbumItem>,
  activeAlbumId: String?,
  isPlaying: Boolean,
  coroutineScope: CoroutineScope,
  onAlbumClick: (AlbumItem) -> Unit,
  onShowAlbumMenu: (AlbumItem) -> Unit,
  onHeaderClick: () -> Unit,
) {
  val haptic = LocalHapticFeedback.current

  ExploreSectionHeading(
    kicker = "RILIS TERBARU",
    title = stringResource(R.string.new_release_albums),
    onAction = onHeaderClick,
  )
  LazyRow(
    contentPadding =
      PaddingValues(horizontal = SonanceStageTokens.spacing.screenHorizontal),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    items(
      items = albums.distinctBy { it.id },
      key = { it.id },
      contentType = { "new_release_album" },
    ) { album ->
      YouTubeGridItem(
        item = album,
        isActive = activeAlbumId == album.id,
        isPlaying = isPlaying,
        coroutineScope = coroutineScope,
        modifier =
          Modifier
            .combinedClickable(
              onClick = { onAlbumClick(album) },
              onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onShowAlbumMenu(album)
              },
            )
            .animateItem(),
      )
    }
  }
}

@Composable
private fun ExploreMoodAndGenresSection(
  items: List<MoodAndGenres.Item>,
  onHeaderClick: () -> Unit,
  onItemClick: (MoodAndGenres.Item) -> Unit,
) {
  ExploreSectionHeading(
    kicker = "SUASANA & GENRE",
    title = stringResource(R.string.mood_and_genres),
    onAction = onHeaderClick,
  )
  LazyHorizontalGrid(
    rows = GridCells.Fixed(4),
    contentPadding = PaddingValues(horizontal = SonanceStageTokens.spacing.screenHorizontal),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.height((MoodAndGenresButtonHeight + 12.dp) * 4 + 24.dp),
  ) {
    items(items) { item ->
      MoodAndGenresButton(
        title = item.title,
        stripeColor = item.stripeColor,
        onClick = { onItemClick(item) },
        modifier = Modifier.width(176.dp),
      )
    }
  }
}
