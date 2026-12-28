package vex.sonance.app.ui.screens

import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import kotlinx.coroutines.CoroutineScope
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.ListItemHeight
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.PlayerConnection
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.StageStatusStrip
import vex.sonance.app.ui.component.StageTopHeader
import vex.sonance.app.ui.component.YouTubeGridItem
import vex.sonance.app.ui.component.YouTubeListItem
import vex.sonance.app.ui.screens.home.HomeChartsPagerPage
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.ui.utils.SnapLayoutInfoProvider
import vex.sonance.app.utils.listItemShape
import vex.sonance.app.viewmodels.ChartsViewModel
import vex.sonance.app.viewmodels.HomeChartRegion
import vex.sonance.innertube.models.SongItem
import vex.sonance.innertube.models.WatchEndpoint

private const val CHART_GRID_ROWS = 4

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChartsScreen(
  navController: NavController,
  viewModel: ChartsViewModel = hiltViewModel(),
) {
  val colors = SonanceStageTokens.colors
  val playerConnection = LocalPlayerConnection.current ?: return
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

  val selectedRegion by viewModel.selectedRegion.collectAsState()
  val indonesiaTracks by viewModel.indonesiaTracks.collectAsState()
  val globalTracks by viewModel.globalTracks.collectAsState()
  val isLoadingRegional by viewModel.isLoadingRegional.collectAsState()
  val resolvingTrackId by viewModel.resolvingTrackId.collectAsState()

  val lazyListState = rememberLazyListState()
  val pullToRefreshState = rememberPullToRefreshState()
  var statusError by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(Unit) {
    viewModel.loadRegionalCharts(forceRefresh = false)
  }

  val activeTracks =
    when (selectedRegion) {
      HomeChartRegion.INDONESIA -> indonesiaTracks
      HomeChartRegion.GLOBAL -> globalTracks
    }

  val topPad =
    WindowInsets.systemBars.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding()
  val bottomPadding =
    LocalPlayerAwareWindowInsets.current
      .only(WindowInsetsSides.Bottom)
      .asPaddingValues()
      .calculateBottomPadding()

  Scaffold(
    containerColor = colors.canvas,
    topBar = {
      StageTopHeader(
        kicker = "DISCOVERY",
        title = stringResource(R.string.charts),
        onBack = { navController.navigateUp() },
        modifier = Modifier.padding(top = topPad + 8.dp, bottom = 6.dp),
      )
    },
  ) { paddingValues ->
    Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
      ThematicFullPageBackground(modifier = Modifier.fillMaxSize())

      PullToRefreshBox(
        isRefreshing = isLoadingRegional,
        onRefresh = { viewModel.loadRegionalCharts(forceRefresh = true) },
        state = pullToRefreshState,
        indicator = {
          PullToRefreshDefaults.Indicator(
            state = pullToRefreshState,
            isRefreshing = isLoadingRegional,
            containerColor = colors.elevated,
            color = colors.accent,
            modifier = Modifier.align(Alignment.TopCenter),
          )
        },
        modifier = Modifier.fillMaxSize(),
      ) {
        HomeChartsPagerPage(
          listState = lazyListState,
          topPadding = 4.dp,
          bottomPadding = bottomPadding,
          selectedRegion = selectedRegion,
          tracks = activeTracks,
          isLoading = isLoadingRegional,
          resolvingTrackId = resolvingTrackId,
          currentTrackTitle = mediaMetadata?.title,
          headerContent = {
            statusError?.let { msg ->
              StageStatusStrip(
                message = msg,
                isError = true,
                onDismiss = { statusError = null },
                modifier =
                  Modifier.padding(
                    horizontal = SonanceStageTokens.spacing.screenHorizontal,
                    vertical = 4.dp,
                  ),
              )
            }
          },
          onSelectRegion = viewModel::selectRegion,
          onPlayTrack = { idx ->
            viewModel.playRegionalTrack(selectedRegion, idx, playerConnection) {
              statusError = "Lagu belum tersedia untuk diputar"
            }
          },
          onShuffleChart = {
            viewModel.shuffleRegionalChart(selectedRegion, playerConnection) {
              statusError = "Belum ada lagu tangga lagu yang siap diputar"
            }
          },
          onOpenFullTrackSearch = { track ->
            val q = "${track.name} ${track.artists.firstOrNull()?.name.orEmpty()}".trim()
            navController.navigate("search/${Uri.encode(q)}")
          },
        )
      }
    }
  }
}

@Composable
internal fun chartSectionDisplayTitle(rawTitle: String): String =
  when (rawTitle) {
    "Trending" -> stringResource(R.string.trending)
    else -> rawTitle.ifEmpty { stringResource(R.string.charts) }
  }

@Composable
internal fun ChartsSongGridShimmerPlaceholder() {
  val colors = SonanceStageTokens.colors
  BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
    val widthFactor = if (maxWidth * 0.475f >= 320.dp) 0.475f else 0.9f
    val itemWidth = maxWidth * widthFactor

    LazyHorizontalGrid(
      rows = GridCells.Fixed(CHART_GRID_ROWS),
      contentPadding = PaddingValues(start = 12.dp),
      modifier = Modifier.fillMaxWidth().height(ListItemHeight * CHART_GRID_ROWS),
    ) {
      items(4) {
        Row(
          modifier = Modifier.width(itemWidth).padding(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier =
              Modifier
                .size(ListItemHeight - 16.dp)
                .clip(SonanceStageTokens.shapes.control)
                .background(colors.elevated)
          )
          Spacer(modifier = Modifier.width(10.dp))
          Column(
            modifier = Modifier.fillMaxHeight(),
            verticalArrangement = Arrangement.Center,
          ) {
            Box(
              modifier =
                Modifier
                  .height(14.dp)
                  .width(120.dp)
                  .clip(RoundedCornerShape(4.dp))
                  .background(colors.elevated)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(
              modifier =
                Modifier
                  .height(10.dp)
                  .width(80.dp)
                  .clip(RoundedCornerShape(4.dp))
                  .background(colors.sleeve)
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ChartsSongsGridSection(
  songs: List<SongItem>,
  activeSongId: String?,
  isPlaying: Boolean,
  onSongClick: (SongItem) -> Unit,
  onShowSongMenu: (SongItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SonanceStageTokens.colors
  val haptic = LocalHapticFeedback.current

  BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
    val widthFactor = if (maxWidth * 0.475f >= 320.dp) 0.475f else 0.9f
    val itemWidth = maxWidth * widthFactor

    val lazyGridState = rememberLazyGridState()
    val snapLayoutInfoProvider =
      remember(lazyGridState) {
        SnapLayoutInfoProvider(
          lazyGridState = lazyGridState,
          positionInLayout = { layoutSize, itemSize ->
            layoutSize * widthFactor / 2f - itemSize / 2f
          },
        )
      }

    LazyHorizontalGrid(
      state = lazyGridState,
      rows = GridCells.Fixed(CHART_GRID_ROWS),
      flingBehavior = rememberSnapFlingBehavior(snapLayoutInfoProvider),
      contentPadding =
        PaddingValues(
          start = 12.dp,
          end = 12.dp,
        ),
      modifier = modifier.fillMaxWidth().height(ListItemHeight * CHART_GRID_ROWS),
    ) {
      itemsIndexed(
        items = songs,
        key = { index, it -> "chart_song_${index}_${it.id}" },
        contentType = { _, _ -> "chart_song" },
      ) { index, song ->
        val shape = listItemShape(index % CHART_GRID_ROWS, CHART_GRID_ROWS)
        YouTubeListItem(
          item = song,
          isActive = song.id == activeSongId,
          isPlaying = isPlaying,
          isSwipeable = false,
          shape = shape,
          trailingContent = {
            StageKeyButton(
              contentDescription = "Opsi",
              onClick = { onShowSongMenu(song) },
              size = 36.dp,
              shape = SonanceStageTokens.shapes.tag,
            ) {
              Icon(
                painter = painterResource(R.drawable.more_vert),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            }
          },
          modifier =
            Modifier
              .width(itemWidth)
              .padding(end = 6.dp, bottom = 3.dp)
              .clip(shape)
              .background(if (song.id == activeSongId) colors.accent.copy(alpha = 0.12f) else colors.sleeve)
              .border(
                1.dp,
                if (song.id == activeSongId) colors.accent.copy(alpha = 0.5f) else colors.border,
                shape,
              )
              .combinedClickable(
                onClick = { onSongClick(song) },
                onLongClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  onShowSongMenu(song)
                },
              ),
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TopMusicVideosRowSection(
  videos: List<SongItem>,
  activeSongId: String?,
  isPlaying: Boolean,
  coroutineScope: CoroutineScope,
  onVideoClick: (SongItem) -> Unit,
  onShowVideoMenu: (SongItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptic = LocalHapticFeedback.current

  LazyRow(
    contentPadding =
      PaddingValues(
        start = SonanceStageTokens.spacing.screenHorizontal,
        end = SonanceStageTokens.spacing.screenHorizontal,
      ),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    modifier = modifier,
  ) {
    itemsIndexed(
      items = videos,
      key = { index, it -> "chart_video_${index}_${it.id}" },
      contentType = { _, _ -> "top_video" },
    ) { _, video ->
      YouTubeGridItem(
        item = video,
        isActive = video.id == activeSongId,
        isPlaying = isPlaying,
        coroutineScope = coroutineScope,
        modifier =
          Modifier
            .combinedClickable(
              onClick = { onVideoClick(video) },
              onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onShowVideoMenu(video)
              },
            )
            .animateItem(),
      )
    }
  }
}

internal fun PlayerConnection.playOrToggleChartSong(song: SongItem, activeSongId: String?) {
  if (song.id == activeSongId) {
    togglePlayPause()
  } else {
    playQueue(
      YouTubeQueue(
        endpoint = WatchEndpoint(videoId = song.id),
        preloadItem = song.toMediaMetadata(),
      )
    )
  }
}
