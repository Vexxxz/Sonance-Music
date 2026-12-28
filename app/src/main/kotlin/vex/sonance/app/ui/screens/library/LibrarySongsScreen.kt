package vex.sonance.app.ui.screens.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.CONTENT_TYPE_HEADER
import vex.sonance.app.constants.CONTENT_TYPE_SONG
import vex.sonance.app.constants.HideExplicitKey
import vex.sonance.app.constants.SongFilter
import vex.sonance.app.constants.SongFilterKey
import vex.sonance.app.constants.SongSortDescendingKey
import vex.sonance.app.constants.SongSortType
import vex.sonance.app.constants.SongSortTypeKey
import vex.sonance.app.extensions.toMediaItem
import vex.sonance.app.extensions.togglePlayPause
import vex.sonance.app.playback.queues.ListQueue
import vex.sonance.app.ui.component.LibrarySongListItem
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.StageKeyButton
import vex.sonance.app.ui.component.rememberLibraryReducedMotion
import vex.sonance.app.ui.menu.SelectionSongMenu
import vex.sonance.app.ui.menu.SongMenu
import vex.sonance.app.ui.utils.isScrollingUp
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.viewmodels.LibrarySongsViewModel

@Composable
fun LibrarySongsScreen(
  navController: NavController,
  onDeselect: () -> Unit,
  viewModel: LibrarySongsViewModel = hiltViewModel(),
  filterContent: (@Composable () -> Unit)? = null,
  searchQuery: String = "",
) {
  val context = LocalContext.current
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current
  val reducedMotion = rememberLibraryReducedMotion()
  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
  val (hideExplicit) = rememberPreference(key = HideExplicitKey, defaultValue = false)

  var filter by rememberEnumPreference(SongFilterKey, SongFilter.LIKED)
  val (sortType, onSortTypeChange) = rememberEnumPreference(SongSortTypeKey, SongSortType.CREATE_DATE)
  val (sortDescending, onSortDescendingChange) = rememberPreference(SongSortDescendingKey, true)

  val songs by viewModel.allSongs.collectAsState()

  var inSelectMode by rememberSaveable { mutableStateOf(false) }
  val selection =
    rememberSaveable(
      saver =
        listSaver<androidx.compose.runtime.snapshots.SnapshotStateList<String>, String>(
          save = { it.toList() },
          restore = { it.toMutableStateList() },
        )
    ) {
      mutableStateListOf()
    }
  val onExitSelectionMode = {
    inSelectMode = false
    selection.clear()
  }
  if (inSelectMode) {
    BackHandler(onBack = onExitSelectionMode)
  }

  LaunchedEffect(filter) {
    when (filter) {
      SongFilter.LIKED -> viewModel.syncLikedSongs()
      SongFilter.LIBRARY -> viewModel.syncLibrarySongs()
      SongFilter.UPLOADED -> viewModel.syncUploadedSongs()
      else -> Unit
    }
  }

  val lazyListState = rememberLazyListState()
  LibraryListScrollToTopEffect(navController, lazyListState)

  val filteredSongs =
    remember(songs, hideExplicit, searchQuery) {
      songs
        .let { list -> if (hideExplicit) list.filter { !it.song.explicit } else list }
        .let { list ->
          if (searchQuery.isBlank()) list
          else {
            list.filter {
              it.song.title.contains(searchQuery, ignoreCase = true) ||
                it.artists.any { artist -> artist.name.contains(searchQuery, ignoreCase = true) }
            }
          }
        }
    }

  val subFilterOptions =
    listOf(
      SongFilter.LIKED to stringResource(R.string.filter_liked),
      SongFilter.LIBRARY to stringResource(R.string.filter_library),
      SongFilter.UPLOADED to stringResource(R.string.filter_uploaded),
      SongFilter.DOWNLOADED to stringResource(R.string.filter_downloaded),
      SongFilter.EXPORTED to stringResource(R.string.action_exported),
    )

  val sectionTitle = stringResource(R.string.filter_songs)
  val emptySubtitle = stringResource(R.string.library_song_empty)
  val queueAllTitle = context.getString(R.string.queue_all_songs)

  Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
      state = lazyListState,
      contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
    ) {
      item(key = "filter", contentType = CONTENT_TYPE_HEADER) {
        LibraryCombinedFilterHeader(
          filterContent = filterContent,
          options = subFilterOptions,
          selected = filter,
          onSelect = { filter = it },
        )
      }

      item(key = "header", contentType = CONTENT_TYPE_HEADER) {
        LibrarySortHeaderBar(
          sortType = sortType,
          sortDescending = sortDescending,
          onSortTypeChange = onSortTypeChange,
          onSortDescendingChange = onSortDescendingChange,
          sortTypeText = { it.labelRes() },
          countText =
            pluralStringResource(R.plurals.n_song, filteredSongs.size, filteredSongs.size),
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
      }

      if (filteredSongs.isEmpty()) {
        item(key = "empty_placeholder") {
          LibrarySearchOrEmptyPlaceholder(
            searchQuery = searchQuery,
            emptyIcon = R.drawable.music_note,
            emptyTitle = sectionTitle,
            emptySubtitle = emptySubtitle,
            searchModifier = Modifier.animateItem(),
          )
        }
      } else {
        item(key = "songs_header", contentType = CONTENT_TYPE_HEADER) {
          LibrarySectionHeader(title = sectionTitle)
        }
      }

      itemsIndexed(
        items = filteredSongs,
        key = { index, item -> "${index}_${item.song.id}" },
        contentType = { _, _ -> CONTENT_TYPE_SONG },
      ) { index, song ->
        val isSelected = selection.contains(song.id)
        val setChecked: (Boolean) -> Unit = { checked ->
          if (checked) {
            if (!selection.contains(song.id)) selection.add(song.id)
          } else {
            selection.remove(song.id)
          }
        }
        val showSongMenu = {
          menuState.show {
            SongMenu(
              originalSong = song,
              navController = navController,
              onDismiss = menuState::dismiss,
            )
          }
        }

        LibrarySongListItem(
          song = song,
          isActive = song.id == mediaMetadata?.id,
          isPlaying = isPlaying,
          inSelectMode = inSelectMode,
          isSelected = isSelected,
          onSelectionChange = setChecked,
          showLikedIcon = true,
          showDownloadIcon = filter != SongFilter.DOWNLOADED,
          showSize = filter == SongFilter.DOWNLOADED,
          onClick = {
            when {
              inSelectMode -> setChecked(!isSelected)
              song.id == mediaMetadata?.id -> playerConnection.togglePlayPause()
              else ->
                playerConnection.playQueue(
                  ListQueue(
                    title = queueAllTitle,
                    items = filteredSongs.map { it.toMediaItem() },
                    startIndex = index,
                  )
                )
            }
          },
          onLongClick = {
            if (!inSelectMode) {
              haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              inSelectMode = true
              setChecked(true)
            } else {
              showSongMenu()
            }
          },
          onOpenMenu = showSongMenu,
          modifier = Modifier.animateItem(),
        )
      }
    }

    AnimatedVisibility(
      visible = inSelectMode,
      enter = if (reducedMotion) EnterTransition.None else fadeIn(),
      exit = if (reducedMotion) ExitTransition.None else fadeOut(),
      modifier = Modifier.align(Alignment.TopCenter),
    ) {
      LibrarySelectionTopBar(
        selectedCount = selection.size,
        allSelected = selection.size == filteredSongs.size && selection.isNotEmpty(),
        hasSelection = selection.isNotEmpty(),
        windowInsets = WindowInsets(0.dp),
        onExitSelectionMode = onExitSelectionMode,
        onToggleSelectAll = {
          if (selection.size == filteredSongs.size) {
            selection.clear()
          } else {
            selection.clear()
            selection.addAll(filteredSongs.map { it.song.id })
          }
        },
        onOpenSelectionMenu = {
          menuState.show {
            SelectionSongMenu(
              songSelection = selection.mapNotNull { id -> songs.find { it.song.id == id } },
              onDismiss = menuState::dismiss,
              clearAction = onExitSelectionMode,
            )
          }
        },
      )
    }

    AnimatedVisibility(
      visible = filteredSongs.isNotEmpty() && lazyListState.isScrollingUp(),
      enter = if (reducedMotion) EnterTransition.None else slideInVertically { it },
      exit = if (reducedMotion) ExitTransition.None else slideOutVertically { it },
      modifier =
        Modifier.align(Alignment.BottomEnd)
          .windowInsetsPadding(
            LocalPlayerAwareWindowInsets.current.only(
              WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
            )
          )
          .padding(end = 16.dp, bottom = 72.dp),
    ) {
      StageKeyButton(
        contentDescription = stringResource(R.string.shuffle),
        onClick = {
          playerConnection.playQueue(
            ListQueue(
              title = queueAllTitle,
              items = filteredSongs.shuffled().map { it.toMediaItem() },
            )
          )
        },
        size = 52.dp,
        selected = true,
        shape = CircleShape,
      ) {
        Icon(
          painter = painterResource(R.drawable.shuffle),
          contentDescription = null,
          modifier = Modifier.size(22.dp),
        )
      }
    }
  }
}

private fun SongSortType.labelRes(): Int =
  when (this) {
    SongSortType.CREATE_DATE -> R.string.sort_by_create_date
    SongSortType.NAME -> R.string.sort_by_name
    SongSortType.ARTIST -> R.string.sort_by_artist
    SongSortType.PLAY_TIME -> R.string.sort_by_play_time
  }
