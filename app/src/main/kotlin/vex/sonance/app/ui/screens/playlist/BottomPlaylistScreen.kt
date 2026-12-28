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
import vex.sonance.app.viewmodels.BottomPlaylistViewModel

/** Screen displaying the user's least-played songs for a selectable time window. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BottomPlaylistScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  viewModel: BottomPlaylistViewModel = hiltViewModel(),
) {
  val songs by viewModel.bottomSongs.collectAsState(null)
  val period by viewModel.bottomPeriod.collectAsState()
  val name = "${stringResource(R.string.my_bottom)} ${viewModel.bottom}"

  RankedStatsPlaylistScreen(
    navController = navController,
    name = name,
    songs = songs,
    period = period,
    onPeriodChange = { viewModel.bottomPeriod.value = it },
    emptyIconRes = R.drawable.trending_down,
    emptySubtitleRes = R.string.bottom_playlist_empty,
    emptyAccentColor = Color(0xFFA855F7),
  )
}
