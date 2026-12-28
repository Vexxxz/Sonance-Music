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
import vex.sonance.app.R
import vex.sonance.app.constants.ArtistFilter
import vex.sonance.app.constants.ArtistFilterKey
import vex.sonance.app.constants.ArtistSortDescendingKey
import vex.sonance.app.constants.ArtistSortType
import vex.sonance.app.constants.ArtistSortTypeKey
import vex.sonance.app.constants.ArtistViewTypeKey
import vex.sonance.app.constants.CONTENT_TYPE_ARTIST
import vex.sonance.app.constants.CONTENT_TYPE_HEADER
import vex.sonance.app.constants.GridItemSize
import vex.sonance.app.constants.GridItemsSizeKey
import vex.sonance.app.constants.LibraryViewType
import vex.sonance.app.constants.YtmSyncKey
import vex.sonance.app.ui.component.LibraryArtistGridItem
import vex.sonance.app.ui.component.LibraryArtistListItem
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.viewmodels.LibraryArtistsViewModel

/** Displays subscribed and library artists with sort, search, and list/grid view modes. */
@Composable
fun LibraryArtistsScreen(
  navController: NavController,
  onDeselect: () -> Unit,
  filterContent: (@Composable () -> Unit)? = null,
  searchQuery: String = "",
  viewModel: LibraryArtistsViewModel = hiltViewModel(),
) {
  val menuState = LocalMenuState.current
  val coroutineScope = rememberCoroutineScope()
  var viewType by rememberEnumPreference(ArtistViewTypeKey, LibraryViewType.GRID)
  var filter by rememberEnumPreference(ArtistFilterKey, ArtistFilter.LIKED)
  val (sortType, onSortTypeChange) =
    rememberEnumPreference(ArtistSortTypeKey, ArtistSortType.CREATE_DATE)
  val (sortDescending, onSortDescendingChange) = rememberPreference(ArtistSortDescendingKey, true)
  val gridItemSize by rememberEnumPreference(GridItemsSizeKey, GridItemSize.BIG)
  val (ytmSync) = rememberPreference(YtmSyncKey, true)

  val subFilterOptions =
    listOf(
      ArtistFilter.LIKED to stringResource(R.string.filter_liked),
      ArtistFilter.LIBRARY to stringResource(R.string.filter_library),
    )

  LaunchedEffect(Unit) {
    if (ytmSync) {
      withContext(Dispatchers.IO) { viewModel.sync() }
    }
  }

  val artists by viewModel.allArtists.collectAsState()
  val filteredArtists =
    remember(artists, searchQuery) {
      val matching =
        if (searchQuery.isBlank()) artists
        else artists.filter { it.artist.name.contains(searchQuery, ignoreCase = true) }
      matching.distinctBy { it.id }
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
      countText =
        pluralStringResource(R.plurals.n_artist, filteredArtists.size, filteredArtists.size),
      viewType = viewType,
      onToggleViewType = {
        viewType =
          if (viewType == LibraryViewType.GRID) LibraryViewType.LIST else LibraryViewType.GRID
      },
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
  }

  val sectionTitle = stringResource(R.string.filter_artists)
  val emptySubtitle = stringResource(R.string.library_artist_empty)

  Box(modifier = Modifier.fillMaxSize()) {
    when (viewType) {
      LibraryViewType.LIST ->
        LazyColumn(
          state = lazyListState,
          contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
        ) {
          item(key = "filter", contentType = CONTENT_TYPE_HEADER) { topFilterHeader() }
          item(key = "header", contentType = CONTENT_TYPE_HEADER) { headerContent() }

          if (filteredArtists.isEmpty()) {
            item(key = "empty_placeholder") {
              LibrarySearchOrEmptyPlaceholder(
                searchQuery = searchQuery,
                emptyIcon = R.drawable.artist,
                emptyTitle = sectionTitle,
                emptySubtitle = emptySubtitle,
                searchModifier = Modifier.animateItem(),
              )
            }
          } else {
            item(key = "artists_header", contentType = CONTENT_TYPE_HEADER) {
              LibrarySectionHeader(title = sectionTitle)
            }
            items(
              items = filteredArtists,
              key = { it.id },
              contentType = { CONTENT_TYPE_ARTIST },
            ) { artist ->
              LibraryArtistListItem(
                navController = navController,
                menuState = menuState,
                coroutineScope = coroutineScope,
                modifier = Modifier.animateItem(),
                artist = artist,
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

          if (filteredArtists.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
              LibrarySearchOrEmptyPlaceholder(
                searchQuery = searchQuery,
                emptyIcon = R.drawable.artist,
                emptyTitle = sectionTitle,
                emptySubtitle = emptySubtitle,
                searchModifier = Modifier.animateItem(),
              )
            }
          } else {
            item(
              key = "artists_header",
              span = { GridItemSpan(maxLineSpan) },
              contentType = CONTENT_TYPE_HEADER,
            ) {
              LibrarySectionHeader(title = sectionTitle)
            }
            items(
              items = filteredArtists,
              key = { it.id },
              contentType = { CONTENT_TYPE_ARTIST },
            ) { artist ->
              LibraryArtistGridItem(
                navController = navController,
                menuState = menuState,
                coroutineScope = coroutineScope,
                modifier = Modifier.animateItem(),
                artist = artist,
              )
            }
          }
        }
    }
  }
}

private fun ArtistSortType.labelRes(): Int =
  when (this) {
    ArtistSortType.CREATE_DATE -> R.string.sort_by_create_date
    ArtistSortType.NAME -> R.string.sort_by_name
    ArtistSortType.SONG_COUNT -> R.string.sort_by_song_count
    ArtistSortType.PLAY_TIME -> R.string.sort_by_play_time
  }
