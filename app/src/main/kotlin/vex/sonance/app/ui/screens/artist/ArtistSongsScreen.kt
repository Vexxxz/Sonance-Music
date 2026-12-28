package vex.sonance.app.ui.screens.artist

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.ArtistSongSortDescendingKey
import vex.sonance.app.constants.ArtistSongSortType
import vex.sonance.app.constants.ArtistSongSortTypeKey
import vex.sonance.app.constants.CONTENT_TYPE_HEADER
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.playback.queues.ListQueue
import vex.sonance.app.ui.component.HideOnScrollFAB
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.SongListItem
import vex.sonance.app.ui.component.SortHeader
import vex.sonance.app.ui.component.StageTopHeader
import vex.sonance.app.ui.menu.SongMenu
import vex.sonance.app.ui.theme.SonanceStageTokens
import vex.sonance.app.ui.theme.ThematicFullPageBackground
import vex.sonance.app.utils.listItemShape
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.viewmodels.ArtistSongsViewModel

/** Displays all local songs by an artist with sorting and quick-shuffle playback. */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ArtistSongsScreen(
  navController: NavController,
  @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior,
  viewModel: ArtistSongsViewModel = hiltViewModel(),
) {
  val colors = SonanceStageTokens.colors
  val context = LocalContext.current
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

  val (sortType, onSortTypeChange) =
    rememberEnumPreference(ArtistSongSortTypeKey, ArtistSongSortType.CREATE_DATE)
  val (sortDescending, onSortDescendingChange) =
    rememberPreference(ArtistSongSortDescendingKey, true)
  val artist by viewModel.artist.collectAsState()
  val songs by viewModel.songs.collectAsState()
  val lazyListState = rememberLazyListState()
  val bottomInset =
    LocalPlayerAwareWindowInsets.current
      .only(WindowInsetsSides.Bottom)
      .asPaddingValues()
      .calculateBottomPadding()

  Box(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
    ThematicFullPageBackground(modifier = Modifier.fillMaxSize())

    LazyColumn(
      state = lazyListState,
      contentPadding = PaddingValues(top = 12.dp, bottom = bottomInset + 96.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
      modifier = Modifier.fillMaxSize().statusBarsPadding(),
    ) {
      item(key = "artist_songs_top_header") {
        StageTopHeader(
          kicker = "KATALOG LOKAL ARTIS",
          title = artist?.artist?.name.orEmpty().ifBlank { "Lagu Artis" },
          onBack = navController::navigateUp,
        )
      }

      item(key = "header", contentType = CONTENT_TYPE_HEADER) {
        ArtistSongsHeaderRow(
          songCount = songs.size,
          sortType = sortType,
          sortDescending = sortDescending,
          onSortTypeChange = onSortTypeChange,
          onSortDescendingChange = onSortDescendingChange,
        )
      }

      itemsIndexed(items = songs, key = { index, item -> "${index}_${item.id}" }) { index, song ->
        val openSongMenu = {
          menuState.show {
            SongMenu(
              originalSong = song,
              navController = navController,
              onDismiss = menuState::dismiss,
            )
          }
        }

        SongListItem(
          song = song,
          showInLibraryIcon = true,
          isActive = song.id == mediaMetadata?.id,
          isPlaying = isPlaying,
          shape = listItemShape(index, songs.size),
          trailingContent = {
            IconButton(onClick = openSongMenu) {
              Icon(
                painter = painterResource(R.drawable.more_vert),
                contentDescription = "Opsi lagu",
              )
            }
          },
          modifier =
            Modifier
              .fillMaxWidth()
              .combinedClickable(
                onClick = {
                  if (song.id == mediaMetadata?.id) {
                    playerConnection.togglePlayPause()
                  } else {
                    playerConnection.playQueue(
                      ListQueue(
                        title = context.getString(R.string.queue_all_songs),
                        items = songs.map { it.toMediaItem() },
                        startIndex = index,
                      )
                    )
                  }
                },
                onLongClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  openSongMenu()
                },
              )
              .animateItem(),
        )
      }
    }

    HideOnScrollFAB(
      lazyListState = lazyListState,
      icon = R.drawable.shuffle,
      onClick = {
        playerConnection.playQueue(
          ListQueue(
            title = artist?.artist?.name,
            items = songs.shuffled().map { it.toMediaItem() },
          )
        )
      },
    )
  }
}

@Composable
private fun ArtistSongsHeaderRow(
  songCount: Int,
  sortType: ArtistSongSortType,
  sortDescending: Boolean,
  onSortTypeChange: (ArtistSongSortType) -> Unit,
  onSortDescendingChange: (Boolean) -> Unit,
) {
  val colors = SonanceStageTokens.colors
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
  ) {
    SortHeader(
      sortType = sortType,
      sortDescending = sortDescending,
      onSortTypeChange = onSortTypeChange,
      onSortDescendingChange = onSortDescendingChange,
      sortTypeText = { selectedType ->
        when (selectedType) {
          ArtistSongSortType.CREATE_DATE -> R.string.sort_by_create_date
          ArtistSongSortType.NAME -> R.string.sort_by_name
          ArtistSongSortType.PLAY_TIME -> R.string.sort_by_play_time
        }
      },
    )
    Spacer(Modifier.weight(1f))
    Text(
      text = pluralStringResource(R.plurals.n_song, songCount, songCount),
      style = SonanceStageTokens.type.numericTabular,
      color = colors.inkSecondary,
    )
  }
}
