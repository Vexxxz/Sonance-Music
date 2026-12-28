package vex.sonance.app.ui.screens.playlist

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import vex.sonance.app.R
import vex.sonance.app.viewmodels.TopPlaylistViewModel

/** Screen displaying the user's most-played songs for a selectable time window. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopPlaylistScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  viewModel: TopPlaylistViewModel = hiltViewModel(),
) {
  val songs by viewModel.topSongs.collectAsState(null)
  val period by viewModel.topPeriod.collectAsState()
  val name = "${stringResource(R.string.my_top)} ${viewModel.top}"

  RankedStatsPlaylistScreen(
    navController = navController,
    name = name,
    songs = songs,
    period = period,
    onPeriodChange = { viewModel.topPeriod.value = it },
    emptyIconRes = R.drawable.trending_up,
    emptySubtitleRes = R.string.top_playlist_empty,
    emptyAccentColor = Color(0xFFEAB308),
  )
}
