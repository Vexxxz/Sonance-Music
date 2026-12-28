package vex.sonance.app.ui.screens.library

import androidx.compose.foundation.ExperimentalFoundationApi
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
import java.text.Collator
import java.time.LocalDateTime
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vex.sonance.app.LocalPlayerAwareWindowInsets
import vex.sonance.app.R
import vex.sonance.app.constants.CONTENT_TYPE_HEADER
import vex.sonance.app.constants.CONTENT_TYPE_PLAYLIST
import vex.sonance.app.constants.GridItemSize
import vex.sonance.app.constants.GridItemsSizeKey
import vex.sonance.app.constants.LibraryViewType
import vex.sonance.app.constants.PlaylistSortDescendingKey
import vex.sonance.app.constants.PlaylistSortType
import vex.sonance.app.constants.PlaylistSortTypeKey
import vex.sonance.app.constants.PlaylistViewTypeKey
import vex.sonance.app.constants.ShowDownloadedPlaylistKey
import vex.sonance.app.constants.ShowExportedPlaylistKey
import vex.sonance.app.constants.ShowLikedPlaylistKey
import vex.sonance.app.constants.ShowTopPlaylistKey
import vex.sonance.app.constants.YtmSyncKey
import vex.sonance.app.db.entities.Playlist
import vex.sonance.app.extensions.reversed
import vex.sonance.app.spotify.models.SpotifyPlaylist
import vex.sonance.app.ui.component.LibraryHeroHub
import vex.sonance.app.ui.component.LibraryPlaylistGridItem
import vex.sonance.app.ui.component.LibraryPlaylistListItem
import vex.sonance.app.ui.component.LibrarySpotifyPlaylistGridItem
import vex.sonance.app.ui.component.LibrarySpotifyPlaylistListItem
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.MenuState
import vex.sonance.app.ui.component.UnifiedPlaylistItem
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.viewmodels.LibraryPlaylistsViewModel

/** Displays smart hub collections alongside unified local and Spotify playlists. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryPlaylistsScreen(
  navController: NavController,
  filterContent: @Composable () -> Unit,
  viewModel: LibraryPlaylistsViewModel = hiltViewModel(),
  spotifyViewModel: LibrarySpotifyViewModel = hiltViewModel(),
  initialTextFieldValue: String? = null,
  allowSyncing: Boolean = true,
  searchQuery: String = "",
) {
  val menuState = LocalMenuState.current
  val coroutineScope = rememberCoroutineScope()

  var viewType by rememberEnumPreference(PlaylistViewTypeKey, LibraryViewType.GRID)
  val (sortType, onSortTypeChange) =
    rememberEnumPreference(PlaylistSortTypeKey, PlaylistSortType.CREATE_DATE)
  val (sortDescending, onSortDescendingChange) = rememberPreference(PlaylistSortDescendingKey, true)
  val gridItemSize by rememberEnumPreference(GridItemsSizeKey, GridItemSize.BIG)

  val playlists by viewModel.allPlaylists.collectAsState()
  val spotifyUiState by spotifyViewModel.uiState.collectAsState()
  val collator = remember {
    Collator.getInstance(Locale.getDefault()).apply { strength = Collator.PRIMARY }
  }

  val filteredPlaylists =
    remember(playlists, spotifyUiState.playlists, sortType, sortDescending, collator, searchQuery) {
      buildUnifiedPlaylists(
        playlists = playlists,
        spotifyPlaylists = spotifyUiState.playlists,
        sortType = sortType,
        sortDescending = sortDescending,
        collator = collator,
        searchQuery = searchQuery,
      )
    }

  val topSize by viewModel.topValue.collectAsState(initial = 50)
  val (showLiked) = rememberPreference(ShowLikedPlaylistKey, true)
  val (showDownloaded) = rememberPreference(ShowDownloadedPlaylistKey, true)
  val (showExported) = rememberPreference(ShowExportedPlaylistKey, true)
  val (showTop) = rememberPreference(ShowTopPlaylistKey, true)
  val (ytmSync) = rememberPreference(YtmSyncKey, true)

  val lazyListState = rememberLazyListState()
  val lazyGridState = rememberLazyGridState()

  LaunchedEffect(Unit) {
    if (ytmSync) {
      withContext(Dispatchers.IO) { viewModel.sync() }
    }
  }
  LibraryScrollToTopEffect(navController, viewType, lazyListState, lazyGridState)

  val headerContent: @Composable () -> Unit = {
    LibrarySortHeaderBar(
      sortType = sortType,
      sortDescending = sortDescending,
      onSortTypeChange = onSortTypeChange,
      onSortDescendingChange = onSortDescendingChange,
      sortTypeText = { it.labelRes() },
      countText =
        pluralStringResource(R.plurals.n_playlist, filteredPlaylists.size, filteredPlaylists.size),
      viewType = viewType,
      onToggleViewType = {
        viewType =
          if (viewType == LibraryViewType.GRID) LibraryViewType.LIST else LibraryViewType.GRID
      },
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
  }

  val smartPlaylistsContent: @Composable () -> Unit = {
    LibraryHeroHub(
      navController = navController,
      showLiked = showLiked,
      showDownloaded = showDownloaded,
      showTop = showTop,
      topSize = topSize,
      showExported = showExported,
      modifier = Modifier.padding(vertical = 4.dp),
    )
  }

  val sectionTitle = stringResource(R.string.filter_playlists)
  val emptyTitle = stringResource(R.string.library_custom_playlist_empty_title)
  val emptyDesc = stringResource(R.string.library_custom_playlist_empty_desc)

  Box(modifier = Modifier.fillMaxSize()) {
    when (viewType) {
      LibraryViewType.LIST ->
        LazyColumn(
          state = lazyListState,
          contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
        ) {
          item(key = "filter", contentType = CONTENT_TYPE_HEADER) { filterContent() }
          if (searchQuery.isBlank()) {
            item(key = "auto_playlists_grid", contentType = CONTENT_TYPE_HEADER) {
              smartPlaylistsContent()
            }
          }
          item(key = "header", contentType = CONTENT_TYPE_HEADER) { headerContent() }

          if (filteredPlaylists.isEmpty()) {
            item(key = "empty_placeholder") {
              LibrarySearchOrEmptyPlaceholder(
                searchQuery = searchQuery,
                emptyIcon = R.drawable.queue_music,
                emptyTitle = emptyTitle,
                emptySubtitle = emptyDesc,
                searchModifier = Modifier.padding(top = 24.dp),
              )
            }
          } else {
            item(key = "playlists_header", contentType = CONTENT_TYPE_HEADER) {
              LibrarySectionHeader(title = sectionTitle)
            }
            items(
              items = filteredPlaylists,
              key = { it.id },
              contentType = { CONTENT_TYPE_PLAYLIST },
            ) { item ->
              UnifiedPlaylistRow(
                item = item,
                navController = navController,
                menuState = menuState,
                coroutineScope = coroutineScope,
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
            filterContent()
          }
          if (searchQuery.isBlank()) {
            item(
              key = "auto_playlists_grid",
              span = { GridItemSpan(maxLineSpan) },
              contentType = CONTENT_TYPE_HEADER,
            ) {
              smartPlaylistsContent()
            }
          }
          item(
            key = "header",
            span = { GridItemSpan(maxLineSpan) },
            contentType = CONTENT_TYPE_HEADER,
          ) {
            headerContent()
          }

          if (filteredPlaylists.isEmpty()) {
            item(key = "empty_placeholder", span = { GridItemSpan(maxLineSpan) }) {
              LibrarySearchOrEmptyPlaceholder(
                searchQuery = searchQuery,
                emptyIcon = R.drawable.queue_music,
                emptyTitle = emptyTitle,
                emptySubtitle = emptyDesc,
                searchModifier = Modifier.padding(top = 24.dp),
              )
            }
          } else {
            item(
              key = "playlists_header",
              span = { GridItemSpan(maxLineSpan) },
              contentType = CONTENT_TYPE_HEADER,
            ) {
              LibrarySectionHeader(title = sectionTitle)
            }
            items(
              items = filteredPlaylists,
              key = { it.id },
              contentType = { CONTENT_TYPE_PLAYLIST },
            ) { item ->
              UnifiedPlaylistGridCell(
                item = item,
                navController = navController,
                menuState = menuState,
                coroutineScope = coroutineScope,
                modifier = Modifier.animateItem(),
              )
            }
          }
        }
    }
  }
}

@Composable
private fun UnifiedPlaylistRow(
  item: UnifiedPlaylistItem,
  navController: NavController,
  menuState: MenuState,
  coroutineScope: CoroutineScope,
  modifier: Modifier = Modifier,
) {
  when (item) {
    is UnifiedPlaylistItem.Local ->
      LibraryPlaylistListItem(
        navController = navController,
        menuState = menuState,
        coroutineScope = coroutineScope,
        playlist = item.playlist,
        modifier = modifier,
      )
    is UnifiedPlaylistItem.Spotify ->
      LibrarySpotifyPlaylistListItem(
        navController = navController,
        playlist = item.playlist,
        modifier = modifier,
      )
    is UnifiedPlaylistItem.SpotifyLiked -> Unit
  }
}

@Composable
private fun UnifiedPlaylistGridCell(
  item: UnifiedPlaylistItem,
  navController: NavController,
  menuState: MenuState,
  coroutineScope: CoroutineScope,
  modifier: Modifier = Modifier,
) {
  when (item) {
    is UnifiedPlaylistItem.Local ->
      LibraryPlaylistGridItem(
        navController = navController,
        menuState = menuState,
        coroutineScope = coroutineScope,
        playlist = item.playlist,
        modifier = modifier,
      )
    is UnifiedPlaylistItem.Spotify ->
      LibrarySpotifyPlaylistGridItem(
        navController = navController,
        playlist = item.playlist,
        modifier = modifier,
      )
    is UnifiedPlaylistItem.SpotifyLiked -> Unit
  }
}

private fun buildUnifiedPlaylists(
  playlists: List<Playlist>,
  spotifyPlaylists: List<SpotifyPlaylist>,
  sortType: PlaylistSortType,
  sortDescending: Boolean,
  collator: Collator,
  searchQuery: String,
): List<UnifiedPlaylistItem> {
  val indexed =
    playlists.mapIndexed { idx, playlist -> UnifiedPlaylistItem.Local(playlist) to idx } +
      spotifyPlaylists.mapIndexed { idx, sp ->
        UnifiedPlaylistItem.Spotify(sp) to (playlists.size + idx)
      }

  val comparator =
    when (sortType) {
      PlaylistSortType.NAME ->
        compareBy<Pair<UnifiedPlaylistItem, Int>, String>(collator) { it.first.name.trim() }
          .thenBy { it.second }
      PlaylistSortType.SONG_COUNT ->
        compareBy<Pair<UnifiedPlaylistItem, Int>> { it.first.songCount }
          .thenBy(collator) { it.first.name.trim() }
          .thenBy { it.second }
      PlaylistSortType.CREATE_DATE ->
        compareBy<Pair<UnifiedPlaylistItem, Int>> { (item, _) -> item.createTimestamp() }
          .thenBy { it.second }
      PlaylistSortType.LAST_UPDATED ->
        compareBy<Pair<UnifiedPlaylistItem, Int>> { (item, _) -> item.lastUpdatedTimestamp() }
          .thenBy { it.second }
    }

  val sorted = indexed.sortedWith(comparator).map { it.first }.reversed(sortDescending)
  val pinnedFirst = sorted.filter { it.isPinned } + sorted.filterNot { it.isPinned }
  val matching =
    if (searchQuery.isBlank()) pinnedFirst
    else pinnedFirst.filter { it.name.contains(searchQuery, ignoreCase = true) }

  return matching.distinctBy { it.id }
}

private val UnifiedPlaylistItem.songCount: Int
  get() =
    when (this) {
      is UnifiedPlaylistItem.Local -> playlist.songCount
      is UnifiedPlaylistItem.Spotify -> playlist.tracks?.total ?: 0
      is UnifiedPlaylistItem.SpotifyLiked -> 0
    }

private val UnifiedPlaylistItem.isPinned: Boolean
  get() =
    when (this) {
      is UnifiedPlaylistItem.Local -> playlist.playlist.isPinned
      is UnifiedPlaylistItem.Spotify,
      is UnifiedPlaylistItem.SpotifyLiked -> false
    }

private fun UnifiedPlaylistItem.createTimestamp(): LocalDateTime =
  when (this) {
    is UnifiedPlaylistItem.Local ->
      playlist.playlist.createdAt ?: playlist.playlist.lastUpdateTime ?: LocalDateTime.MIN
    is UnifiedPlaylistItem.Spotify,
    is UnifiedPlaylistItem.SpotifyLiked -> LocalDateTime.MIN
  }

private fun UnifiedPlaylistItem.lastUpdatedTimestamp(): LocalDateTime =
  when (this) {
    is UnifiedPlaylistItem.Local ->
      playlist.playlist.lastUpdateTime ?: playlist.playlist.createdAt ?: LocalDateTime.MIN
    is UnifiedPlaylistItem.Spotify,
    is UnifiedPlaylistItem.SpotifyLiked -> LocalDateTime.MIN
  }

private fun PlaylistSortType.labelRes(): Int =
  when (this) {
    PlaylistSortType.CREATE_DATE -> R.string.sort_by_create_date
    PlaylistSortType.NAME -> R.string.sort_by_name
    PlaylistSortType.SONG_COUNT -> R.string.sort_by_song_count
    PlaylistSortType.LAST_UPDATED -> R.string.sort_by_last_updated
  }
