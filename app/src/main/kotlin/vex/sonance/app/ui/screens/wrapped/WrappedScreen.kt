package vex.sonance.app.ui.screens.wrapped

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.innertube.models.WatchEndpoint

private const val SLIDE_COUNT = 9
private const val SLIDE_DURATION_MS = 8500L

/** Interactive story screen presenting the user's Sonance Rewind listening recap. */
@Composable
fun WrappedScreen(
  navController: NavController,
  viewModel: SonanceWrappedViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsState()
  val selectedRange by viewModel.selectedRange.collectAsState()
  val isSavingPlaylist by viewModel.isPlaylistSaving.collectAsState()
  val playlistSaved by viewModel.playlistSaved.collectAsState()

  when (val state = uiState) {
    is WrappedUiState.Loading -> WrappedLoadingView()
    is WrappedUiState.InsufficientData ->
      InsufficientDataView(
        state = state,
        onTryAllTime = { viewModel.setTimeRange(WrappedTimeRange.ALL_TIME) },
        onBack = { navController.navigateUp() },
      )
    is WrappedUiState.Ready ->
      WrappedReadyStage(
        data = state.data,
        selectedRange = selectedRange,
        isSavingPlaylist = isSavingPlaylist,
        playlistSaved = playlistSaved,
        onSelectRange = viewModel::setTimeRange,
        onSavePlaylist = viewModel::createWrappedPlaylist,
        onNavigateUp = { navController.navigateUp() },
      )
  }
}

@Composable
private fun WrappedReadyStage(
  data: WrappedData,
  selectedRange: WrappedTimeRange,
  isSavingPlaylist: Boolean,
  playlistSaved: Boolean,
  onSelectRange: (WrappedTimeRange) -> Unit,
  onSavePlaylist: (WrappedData, (Boolean) -> Unit) -> Unit,
  onNavigateUp: () -> Unit,
) {
  val context = LocalContext.current
  val playerConnection = LocalPlayerConnection.current
  val coroutineScope = rememberCoroutineScope()

  var currentSlide by remember { mutableIntStateOf(0) }
  var isPaused by remember { mutableStateOf(false) }
  var slideProgress by remember { mutableFloatStateOf(0f) }
  var selectedPosterTheme by remember { mutableStateOf(WrappedPosterTheme.VIOLET_MINT) }
  val currentSlideUpdated by rememberUpdatedState(currentSlide)

  BackHandler {
    currentSlide = 0
    slideProgress = 0f
    isPaused = false
    onNavigateUp()
  }

  val isPlaybackPlaying by (playerConnection?.isPlaying ?: MutableStateFlow(false)).collectAsState()

  LaunchedEffect(data.topSong) {
    val topSong = data.topSong ?: return@LaunchedEffect
    val connection = playerConnection ?: return@LaunchedEffect
    if (connection.mediaMetadata.value?.id != topSong.id) {
      connection.playQueue(
        YouTubeQueue(
          endpoint = WatchEndpoint(topSong.id),
          preloadItem = topSong.toMediaMetadata(),
        )
      )
    } else if (!connection.isPlaying.value) {
      connection.play()
    }
  }

  DisposableEffect(Unit) { onDispose { playerConnection?.pause() } }

  LaunchedEffect(currentSlide, isPaused) {
    if (isPaused) return@LaunchedEffect
    slideProgress = 0f
    val startTime = System.currentTimeMillis()
    while (!isPaused) {
      val progress =
        ((System.currentTimeMillis() - startTime).toFloat() / SLIDE_DURATION_MS).coerceIn(0f, 1f)
      slideProgress = progress
      if (progress >= 1f) {
        if (currentSlide < SLIDE_COUNT - 1) {
          currentSlide++
          slideProgress = 0f
        } else {
          isPaused = true
        }
        break
      }
      delay(16)
    }
  }

  val currentTheme = resolveSlideTheme(currentSlide, selectedPosterTheme)
  val animatedBgColor by
    animateColorAsState(
      targetValue = currentTheme.background,
      animationSpec = tween(500, easing = FastOutSlowInEasing),
      label = "SpotifyBgAnim",
    )

  val toggleAudio = {
    if (isPlaybackPlaying) playerConnection?.pause() else playerConnection?.play()
    Unit
  }

  Box(
    modifier =
      Modifier.fillMaxSize().background(animatedBgColor).pointerInput(Unit) {
        detectTapGestures(
          onPress = {
            isPaused = true
            tryAwaitRelease()
            isPaused = false
          },
          onTap = { offset ->
            val goBack = offset.x < size.width * 0.35f
            val nextIndex = if (goBack) currentSlideUpdated - 1 else currentSlideUpdated + 1
            if (nextIndex in 0 until SLIDE_COUNT) {
              currentSlide = nextIndex
              slideProgress = 0f
              isPaused = false
            }
          },
        )
      }
  ) {
    Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
      WrappedStoryProgressBar(
        slideCount = SLIDE_COUNT,
        currentSlide = currentSlide,
        slideProgress = slideProgress,
        theme = currentTheme,
      )

      WrappedStoryHeaderBar(
        yearLabel = data.yearLabel,
        theme = currentTheme,
        isPlaybackPlaying = isPlaybackPlaying,
        onCycleRange = {
          val nextRange =
            when (selectedRange) {
              WrappedTimeRange.THIS_YEAR -> WrappedTimeRange.LAST_YEAR
              WrappedTimeRange.LAST_YEAR -> WrappedTimeRange.ALL_TIME
              WrappedTimeRange.ALL_TIME -> WrappedTimeRange.THIS_YEAR
            }
          onSelectRange(nextRange)
          currentSlide = 0
          slideProgress = 0f
        },
        onToggleAudio = toggleAudio,
        onClose = onNavigateUp,
      )

      Box(
        modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
      ) {
        AnimatedContent(
          targetState = currentSlide,
          transitionSpec = {
            val forward = targetState > initialState
            val enterOffset: (Int) -> Int = { height -> if (forward) height / 3 else -height / 3 }
            val exitOffset: (Int) -> Int = { height -> if (forward) -height / 4 else height / 4 }
            (slideInVertically(
                animationSpec =
                  spring(
                    stiffness = Spring.StiffnessMediumLow,
                    dampingRatio = Spring.DampingRatioLowBouncy,
                  ),
                initialOffsetY = enterOffset,
              ) + fadeIn(tween(350)))
              .togetherWith(slideOutVertically(targetOffsetY = exitOffset) + fadeOut(tween(250)))
          },
          label = "SpotifySlideTransition",
        ) { slideIndex ->
          when (slideIndex) {
            0 ->
              IntroSlideSpotify(data, currentTheme) {
                currentSlide = 1
                slideProgress = 0f
              }
            1 -> MinutesSlideSpotify(data, currentTheme)
            2 -> ExplorationSlideSpotify(data, currentTheme)
            3 ->
              TopSongSlideSpotify(
                song = data.topSong,
                data = data,
                theme = currentTheme,
                isPlaybackPlaying = isPlaybackPlaying,
                onTogglePlay = toggleAudio,
              )
            4 -> Top5SongsSlideSpotify(data, currentTheme)
            5 -> TopArtistSlideSpotify(data, currentTheme)
            6 -> Top5ArtistsSlideSpotify(data, currentTheme)
            7 -> MusicalPersonaSlideSpotify(data, currentTheme)
            8 ->
              RecapSlideSpotify(
                data = data,
                theme = currentTheme,
                selectedPosterTheme = selectedPosterTheme,
                onSelectPosterTheme = { selectedPosterTheme = it },
                isSaving = isSavingPlaylist,
                isSaved = playlistSaved,
                onSavePlaylist = {
                  onSavePlaylist(data) { success ->
                    val message =
                      if (success) "Saved 'Your ${data.yearLabel} Rewind' to library!"
                      else "Failed to create playlist"
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                  }
                },
                onShare = {
                  coroutineScope.launch {
                    WrappedShareHelper.shareWrappedSummary(
                      context = context,
                      data = data,
                      posterTheme = selectedPosterTheme,
                    )
                  }
                },
                onReplay = {
                  currentSlide = 0
                  slideProgress = 0f
                  isPaused = false
                },
              )
          }
        }
      }
    }
  }
}
