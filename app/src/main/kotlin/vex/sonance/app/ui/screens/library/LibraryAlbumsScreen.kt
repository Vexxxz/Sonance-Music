package vex.sonance.app.ui.screens.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.AlbumFilter
import vex.sonance.app.constants.AlbumFilterKey
import vex.sonance.app.constants.AlbumSortDescendingKey
import vex.sonance.app.constants.AlbumSortType
import vex.sonance.app.constants.AlbumSortTypeKey
import vex.sonance.app.constants.AlbumViewTypeKey
import vex.sonance.app.constants.CONTENT_TYPE_ALBUM
import vex.sonance.app.constants.CONTENT_TYPE_HEADER
import vex.sonance.app.constants.GridItemSize
import vex.sonance.app.constants.GridItemsSizeKey
import vex.sonance.app.constants.HideExplicitKey
import vex.sonance.app.constants.LibraryViewType
import vex.sonance.app.constants.YtmSyncKey
import vex.sonance.app.ui.component.LibraryAlbumGridItem
import vex.sonance.app.ui.component.LibraryAlbumListItem
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.viewmodels.LibraryAlbumsViewModel

/** Displays saved, liked, and uploaded library albums with sort, search, and list/grid modes. */
@Composable
fun LibraryAlbumsScreen(
  navController: NavController,
  onDeselect: () -> Unit,
  filterContent: (@Composable () -> Unit)? = null,
  searchQuery: String = "",
  viewModel: LibraryAlbumsViewModel = hiltViewModel(),
) {
  val menuState = LocalMenuState.current
  val coroutineScope = rememberCoroutineScope()
  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

  var viewType by rememberEnumPreference(AlbumViewTypeKey, LibraryViewType.GRID)
  var filter by rememberEnumPreference(AlbumFilterKey, AlbumFilter.LIKED)
  val (sortType, onSortTypeChange) =
    rememberEnumPreference(AlbumSortTypeKey, AlbumSortType.CREATE_DATE)
  val (sortDescending, onSortDescendingChange) = rememberPreference(AlbumSortDescendingKey, true)
  val gridItemSize by rememberEnumPreference(GridItemsSizeKey, GridItemSize.BIG)
  val (ytmSync) = rememberPreference(YtmSyncKey, true)
  val hideExplicit by rememberPreference(key = HideExplicitKey, defaultValue = false)

  val subFilterOptions =
    listOf(
      AlbumFilter.LIKED to stringResource(R.string.filter_liked),
      AlbumFilter.LIBRARY to stringResource(R.string.filter_library),
      AlbumFilter.UPLOADED to stringResource(R.string.filter_uploaded),
    )

  LaunchedEffect(Unit) {
    if (ytmSync) {
      withContext(Dispatchers.IO) { viewModel.sync() }
    }
  }

  val albums by viewModel.allAlbums.collectAsState()
  val filteredAlbums =
    remember(albums, hideExplicit, searchQuery) {
      albums
        .let { list -> if (hideExplicit) list.filter { !it.album.explicit } else list }
        .let { list ->
          if (searchQuery.isBlank()) list
          else {
            list.filter {
              it.album.title.contains(searchQuery, ignoreCase = true) ||
                it.artists.any { artist -> artist.name.contains(searchQuery, ignoreCase = true) }
            }
          }
        }
        .distinctBy { it.id }
    }

  val lazyListState = rememberLazyListState()
  val lazyGridState = rememberLazyGridState()
  LibraryScrollToTopEffect(navController, viewType, lazyListState, lazyGridState)

  val topFilterHeader: @Composable () -> Unit = {
    LibraryCombinedFilterHeader(
      filterContent = filterContent,
      options = subFilterOptions,
      selected = filter,
      onSelect = { filter = it },
    )
  }

  val headerContent: @Composable () -> Unit = {
    LibrarySortHeaderBar(
      sortType = sortType,
      sortDescending = sortDescending,
      onSortTypeChange = onSortTypeChange,
      onSortDescendingChange = onSortDescendingChange,
      sortTypeText = { it.labelRes() },
      countText = pluralStringResource(R.plurals.n_album, filteredAlbums.size, filteredAlbums.size),
      viewType = viewType,
      onToggleViewType = {
        viewType =
          if (viewType == LibraryViewType.GRID) LibraryViewType.LIST else LibraryViewType.GRID
      },
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
  }

  val sectionTitle = stringResource(R.string.filter_albums)
  val emptySubtitle = stringResource(R.string.library_album_empty)
  val activeAlbumId = mediaMetadata?.album?.id

  Box(modifier = Modifier.fillMaxSize()) {
    when (viewType) {
      LibraryViewType.LIST ->
        LazyColumn(
          state = lazyListState,
          contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
        ) {
          item(key = "filter", contentType = CONTENT_TYPE_HEADER) { topFilterHeader() }
          item(key = "header", contentType = CONTENT_TYPE_HEADER) { headerContent() }

          if (filteredAlbums.isEmpty()) {
            item(key = "empty_placeholder") {
              LibrarySearchOrEmptyPlaceholder(
                searchQuery = searchQuery,
                emptyIcon = R.drawable.album,
                emptyTitle = sectionTitle,
                emptySubtitle = emptySubtitle,
                searchModifier = Modifier.animateItem(),
              )
            }
          } else {
            item(key = "albums_header", contentType = CONTENT_TYPE_HEADER) {
              LibrarySectionHeader(title = sectionTitle)
            }
            items(
              items = filteredAlbums,
              key = { it.id },
              contentType = { CONTENT_TYPE_ALBUM },
            ) { album ->
              LibraryAlbumListItem(
                navController = navController,
                menuState = menuState,
                album = album,
                isActive = album.id == activeAlbumId,
                isPlaying = isPlaying,
                modifier = Modifier.animateItem(),
              )
            }
          }
        }

      LibraryViewType.GRID ->
        LazyVerticalGrid(
          state = lazyGridState,
          columns = GridCells.Adaptive(minSize = libraryGridMinSize(gridItemSize)),
          contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
        ) {
          item(
            key = "filter",
            span = { GridItemSpan(maxLineSpan) },
            contentType = CONTENT_TYPE_HEADER,
          ) {
            topFilterHeader()
          }
          item(
            key = "header",
            span = { GridItemSpan(maxLineSpan) },
            contentType = CONTENT_TYPE_HEADER,
          ) {
            headerContent()
          }

          if (filteredAlbums.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
              LibrarySearchOrEmptyPlaceholder(
                searchQuery = searchQuery,
                emptyIcon = R.drawable.album,
                emptyTitle = sectionTitle,
                emptySubtitle = emptySubtitle,
                searchModifier = Modifier.animateItem(),
              )
            }
          } else {
            item(
              key = "albums_header",
              span = { GridItemSpan(maxLineSpan) },
              contentType = CONTENT_TYPE_HEADER,
            ) {
              LibrarySectionHeader(title = sectionTitle)
            }
            items(
              items = filteredAlbums,
              key = { it.id },
              contentType = { CONTENT_TYPE_ALBUM },
            ) { album ->
              LibraryAlbumGridItem(
                navController = navController,
                menuState = menuState,
                coroutineScope = coroutineScope,
                album = album,
                isActive = album.id == activeAlbumId,
                isPlaying = isPlaying,
                modifier = Modifier.animateItem(),
              )
            }
          }
        }
    }
  }
}

private fun AlbumSortType.labelRes(): Int =
  when (this) {
    AlbumSortType.CREATE_DATE -> R.string.sort_by_create_date
    AlbumSortType.NAME -> R.string.sort_by_name
    AlbumSortType.ARTIST -> R.string.sort_by_artist
    AlbumSortType.YEAR -> R.string.sort_by_year
    AlbumSortType.SONG_COUNT -> R.string.sort_by_song_count
    AlbumSortType.LENGTH -> R.string.sort_by_length
    AlbumSortType.PLAY_TIME -> R.string.sort_by_play_time
  }
