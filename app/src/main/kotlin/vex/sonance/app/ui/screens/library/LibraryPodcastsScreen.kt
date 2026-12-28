package vex.sonance.app.ui.screens.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.CONTENT_TYPE_HEADER
import vex.sonance.app.constants.CONTENT_TYPE_PLAYLIST
import vex.sonance.app.constants.CONTENT_TYPE_SONG
import vex.sonance.app.extensions.togglePlayPause
import vex.sonance.app.models.toMediaMetadata
import vex.sonance.app.playback.queues.YouTubeQueue
import vex.sonance.app.ui.component.LibraryPlaylistListItem
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.YouTubeListItem
import vex.sonance.app.ui.menu.YouTubeSongMenu
import vex.sonance.app.viewmodels.PodcastsViewModel
import vex.sonance.innertube.models.WatchEndpoint

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryPodcastsScreen(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") onDeselect: () -> Unit,
  viewModel: PodcastsViewModel = hiltViewModel(),
  filterContent: (@Composable () -> Unit)? = null,
) {
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current
  val coroutineScope = rememberCoroutineScope()
  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

  val podcasts by viewModel.podcasts.collectAsState()
  val newEpisodes by viewModel.newEpisodes.collectAsState()
  val lazyListState = rememberLazyListState()

  LibraryListScrollToTopEffect(navController, lazyListState)

  LaunchedEffect(podcasts) {
    if (podcasts.isNotEmpty()) {
      viewModel.loadNewEpisodes()
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
      state = lazyListState,
      contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
    ) {
      if (filterContent != null) {
        item(key = "filter", contentType = CONTENT_TYPE_HEADER) { filterContent() }
      }

      if (podcasts.isEmpty() && newEpisodes.isEmpty()) {
        item(key = "empty_podcasts") {
          LibrarySearchOrEmptyPlaceholder(
            searchQuery = "",
            emptyIcon = R.drawable.radio,
            emptyTitle = stringResource(R.string.filter_podcasts),
            emptySubtitle = stringResource(R.string.library_custom_playlist_empty_desc),
          )
        }
      } else {
        if (newEpisodes.isNotEmpty()) {
          item(key = "new_episodes_header", contentType = CONTENT_TYPE_HEADER) {
            LibrarySectionHeader(title = stringResource(R.string.new_episodes))
          }
          items(
            items = newEpisodes,
            key = { ep -> "ep_${ep.id}" },
            contentType = { CONTENT_TYPE_SONG },
          ) { episode ->
            YouTubeListItem(
              item = episode,
              isActive = episode.id == mediaMetadata?.id,
              isPlaying = isPlaying,
              modifier =
                Modifier.fillMaxWidth()
                  .combinedClickable(
                    onClick = {
                      if (episode.id == mediaMetadata?.id) {
                        playerConnection.togglePlayPause()
                      } else {
                        playerConnection.playQueue(
                          YouTubeQueue(
                            endpoint = WatchEndpoint(videoId = episode.id),
                            preloadItem = episode.toMediaMetadata(),
                          )
                        )
                      }
                    },
                    onLongClick = {
                      haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                      menuState.show {
                        YouTubeSongMenu(
                          song = episode,
                          navController = navController,
                          onDismiss = menuState::dismiss,
                        )
                      }
                    },
                  )
                  .animateItem(),
            )
          }
        }

        if (podcasts.isNotEmpty()) {
          item(key = "podcasts_header", contentType = CONTENT_TYPE_HEADER) {
            LibrarySectionHeader(title = stringResource(R.string.filter_podcasts))
          }
          items(
            items = podcasts,
            key = { show -> "show_${show.id}" },
            contentType = { CONTENT_TYPE_PLAYLIST },
          ) { podcast ->
            LibraryPlaylistListItem(
              navController = navController,
              menuState = menuState,
              coroutineScope = coroutineScope,
              playlist = podcast,
              modifier = Modifier.animateItem(),
            )
          }
        }
      }
    }
  }
}
