package vex.sonance.app.ui.screens.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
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
import vex.sonance.app.LocalPlayerConnection
import vex.sonance.app.R
import vex.sonance.app.constants.AlbumViewTypeKey
import vex.sonance.app.constants.CONTENT_TYPE_HEADER
import vex.sonance.app.constants.CONTENT_TYPE_PLAYLIST
import vex.sonance.app.constants.GridItemSize
import vex.sonance.app.constants.GridItemsSizeKey
import vex.sonance.app.constants.LibraryViewType
import vex.sonance.app.constants.MixSortDescendingKey
import vex.sonance.app.constants.MixSortType
import vex.sonance.app.constants.MixSortTypeKey
import vex.sonance.app.constants.ShowDownloadedPlaylistKey
import vex.sonance.app.constants.ShowExportedPlaylistKey
import vex.sonance.app.constants.ShowLikedPlaylistKey
import vex.sonance.app.constants.ShowTopPlaylistKey
import vex.sonance.app.constants.YtmSyncKey
import vex.sonance.app.db.entities.Album
import vex.sonance.app.db.entities.Artist
import vex.sonance.app.db.entities.Playlist
import vex.sonance.app.extensions.reversed
import vex.sonance.app.spotify.models.SpotifyPlaylist
import vex.sonance.app.ui.component.LibraryAlbumGridItem
import vex.sonance.app.ui.component.LibraryAlbumListItem
import vex.sonance.app.ui.component.LibraryArtistGridItem
import vex.sonance.app.ui.component.LibraryArtistListItem
import vex.sonance.app.ui.component.LibraryHeroHub
import vex.sonance.app.ui.component.LibraryPlaylistGridItem
import vex.sonance.app.ui.component.LibraryPlaylistListItem
import vex.sonance.app.ui.component.LibrarySpotifyPlaylistGridItem
import vex.sonance.app.ui.component.LibrarySpotifyPlaylistListItem
import vex.sonance.app.ui.component.LocalMenuState
import vex.sonance.app.ui.component.MenuState
import vex.sonance.app.utils.rememberEnumPreference
import vex.sonance.app.utils.rememberPreference
import vex.sonance.app.viewmodels.LibraryMixViewModel

private data class MixLibrarySections(
  val playlists: List<Playlist>,
  val spotifyPlaylists: List<SpotifyPlaylist>,
  val artists: List<Artist>,
  val albums: List<Album>,
) {
  val isEmpty: Boolean
    get() =
      playlists.isEmpty() && spotifyPlaylists.isEmpty() && artists.isEmpty() && albums.isEmpty()
}

/**
 * Unified "All" library view combining smart hubs, playlists, Spotify playlists, artists, and
 * albums on the Listening Stage system.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryMixScreen(
  navController: NavController,
  filterContent: @Composable () -> Unit,
  viewModel: LibraryMixViewModel = hiltViewModel(),
  spotifyViewModel: LibrarySpotifyViewModel = hiltViewModel(),
  searchQuery: String = "",
) {
  val menuState = LocalMenuState.current
  val coroutineScope = rememberCoroutineScope()
  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

  var viewType by rememberEnumPreference(AlbumViewTypeKey, LibraryViewType.GRID)
  val (sortType, onSortTypeChange) = rememberEnumPreference(MixSortTypeKey, MixSortType.CREATE_DATE)
  val (sortDescending, onSortDescendingChange) = rememberPreference(MixSortDescendingKey, true)
  val gridItemSize by rememberEnumPreference(GridItemsSizeKey, GridItemSize.BIG)

  val spotifyUiState by spotifyViewModel.uiState.collectAsState()
  val (ytmSync) = rememberPreference(YtmSyncKey, true)
  val topSize by viewModel.topValue.collectAsState(initial = 50)
  val (showLiked) = rememberPreference(ShowLikedPlaylistKey, true)
  val (showDownloaded) = rememberPreference(ShowDownloadedPlaylistKey, true)
  val (showExported) = rememberPreference(ShowExportedPlaylistKey, true)
  val (showTop) = rememberPreference(ShowTopPlaylistKey, true)

  val albums by viewModel.albums.collectAsState()
  val artists by viewModel.artists.collectAsState()
  val playlists by viewModel.playlists.collectAsState()

  val collator = remember {
    Collator.getInstance(Locale.getDefault()).apply { strength = Collator.PRIMARY }
  }

  val sections =
    remember(
      playlists,
      spotifyUiState.playlists,
      artists,
      albums,
      searchQuery,
      sortType,
      sortDescending,
      collator,
    ) {
      buildMixSections(
        playlists = playlists,
        spotifyPlaylists = spotifyUiState.playlists,
        artists = artists,
        albums = albums,
        searchQuery = searchQuery,
        sortType = sortType,
        sortDescending = sortDescending,
        collator = collator,
      )
    }

  val lazyListState = rememberLazyListState()
  val lazyGridState = rememberLazyGridState()
  LibraryScrollToTopEffect(navController, viewType, lazyListState, lazyGridState)

  LaunchedEffect(Unit) {
    if (ytmSync) {
      withContext(Dispatchers.IO) { viewModel.syncAllLibrary() }
    }
  }

  val headerContent: @Composable () -> Unit = {
    LibrarySortHeaderBar(
      sortType = sortType,
      sortDescending = sortDescending,
      onSortTypeChange = onSortTypeChange,
      onSortDescendingChange = onSortDescendingChange,
      sortTypeText = { it.labelRes() },
      viewType = viewType,
      onToggleViewType = {
        viewType =
          if (viewType == LibraryViewType.GRID) LibraryViewType.LIST else LibraryViewType.GRID
      },
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
  }

  val heroHubContent: @Composable () -> Unit = {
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

  val activeAlbumId = mediaMetadata?.album?.id

  when (viewType) {
    LibraryViewType.LIST ->
      LazyColumn(
        state = lazyListState,
        contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
      ) {
        mixListContent(
          sections = sections,
          searchQuery = searchQuery,
          navController = navController,
          menuState = menuState,
          coroutineScope = coroutineScope,
          activeAlbumId = activeAlbumId,
          isPlaying = isPlaying,
          filterContent = filterContent,
          heroHubContent = heroHubContent,
          headerContent = headerContent,
        )
      }

    LibraryViewType.GRID ->
      LazyVerticalGrid(
        state = lazyGridState,
        columns = GridCells.Adaptive(minSize = libraryGridMinSize(gridItemSize)),
        contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
      ) {
        mixGridContent(
          sections = sections,
          searchQuery = searchQuery,
          navController = navController,
          menuState = menuState,
          coroutineScope = coroutineScope,
          activeAlbumId = activeAlbumId,
          isPlaying = isPlaying,
          filterContent = filterContent,
          heroHubContent = heroHubContent,
          headerContent = headerContent,
        )
      }
  }
}

private fun LazyListScope.mixListContent(
  sections: MixLibrarySections,
  searchQuery: String,
  navController: NavController,
  menuState: MenuState,
  coroutineScope: CoroutineScope,
  activeAlbumId: String?,
  isPlaying: Boolean,
  filterContent: @Composable () -> Unit,
  heroHubContent: @Composable () -> Unit,
  headerContent: @Composable () -> Unit,
) {
  item(key = "filter", contentType = CONTENT_TYPE_HEADER) { filterContent() }
  if (searchQuery.isBlank()) {
    item(key = "auto_playlists_grid", contentType = CONTENT_TYPE_HEADER) { heroHubContent() }
  }
  item(key = "header", contentType = CONTENT_TYPE_HEADER) { headerContent() }

  if (sections.isEmpty && searchQuery.isNotBlank()) {
    item(key = "empty_search") {
      LibrarySearchOrEmptyPlaceholder(
        searchQuery = searchQuery,
        emptyIcon = R.drawable.search,
        emptyTitle = stringResource(R.string.no_results_found),
        emptySubtitle = searchQuery,
        searchModifier = Modifier.animateItem(),
      )
    }
    return
  }

  if (sections.playlists.isNotEmpty() || sections.spotifyPlaylists.isNotEmpty()) {
    item(key = "playlists_header", contentType = CONTENT_TYPE_HEADER) {
      LibrarySectionHeader(title = stringResource(R.string.filter_playlists), topPadding = 14.dp)
    }
    items(
      items = sections.playlists,
      key = { "playlist_${it.id}" },
      contentType = { CONTENT_TYPE_PLAYLIST },
    ) { item ->
      LibraryPlaylistListItem(
        navController = navController,
        menuState = menuState,
        coroutineScope = coroutineScope,
        playlist = item,
        modifier = Modifier.animateItem(),
      )
    }
    items(
      items = sections.spotifyPlaylists,
      key = { "spotify_${it.id}" },
      contentType = { CONTENT_TYPE_PLAYLIST },
    ) { spItem ->
      LibrarySpotifyPlaylistListItem(
        navController = navController,
        playlist = spItem,
        modifier = Modifier.animateItem(),
      )
    }
  }

  if (sections.artists.isNotEmpty()) {
    item(key = "artists_header", contentType = CONTENT_TYPE_HEADER) {
      LibrarySectionHeader(title = stringResource(R.string.filter_artists), topPadding = 16.dp)
    }
    items(
      items = sections.artists,
      key = { "artist_${it.id}" },
      contentType = { "artist" },
    ) { item ->
      LibraryArtistListItem(
        navController = navController,
        menuState = menuState,
        coroutineScope = coroutineScope,
        artist = item,
        modifier = Modifier.animateItem(),
      )
    }
  }

  if (sections.albums.isNotEmpty()) {
    item(key = "albums_header", contentType = CONTENT_TYPE_HEADER) {
      LibrarySectionHeader(title = stringResource(R.string.filter_albums), topPadding = 16.dp)
    }
    items(
      items = sections.albums,
      key = { "album_${it.id}" },
      contentType = { "album" },
    ) { item ->
      LibraryAlbumListItem(
        album = item,
        isActive = item.id == activeAlbumId,
        isPlaying = isPlaying,
        navController = navController,
        menuState = menuState,
        modifier = Modifier.animateItem(),
      )
    }
  }
}

private fun LazyGridScope.mixGridContent(
  sections: MixLibrarySections,
  searchQuery: String,
  navController: NavController,
  menuState: MenuState,
  coroutineScope: CoroutineScope,
  activeAlbumId: String?,
  isPlaying: Boolean,
  filterContent: @Composable () -> Unit,
  heroHubContent: @Composable () -> Unit,
  headerContent: @Composable () -> Unit,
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
      heroHubContent()
    }
  }
  item(
    key = "header",
    span = { GridItemSpan(maxLineSpan) },
    contentType = CONTENT_TYPE_HEADER,
  ) {
    headerContent()
  }

  if (sections.isEmpty && searchQuery.isNotBlank()) {
    item(key = "empty_search", span = { GridItemSpan(maxLineSpan) }) {
      LibrarySearchOrEmptyPlaceholder(
        searchQuery = searchQuery,
        emptyIcon = R.drawable.search,
        emptyTitle = stringResource(R.string.no_results_found),
        emptySubtitle = searchQuery,
        searchModifier = Modifier.animateItem(),
      )
    }
    return
  }

  if (sections.playlists.isNotEmpty() || sections.spotifyPlaylists.isNotEmpty()) {
    item(
      key = "playlists_header",
      span = { GridItemSpan(maxLineSpan) },
      contentType = CONTENT_TYPE_HEADER,
    ) {
      LibrarySectionHeader(title = stringResource(R.string.filter_playlists), topPadding = 14.dp)
    }
    items(
      items = sections.playlists,
      key = { "playlist_${it.id}" },
      contentType = { CONTENT_TYPE_PLAYLIST },
    ) { item ->
      LibraryPlaylistGridItem(
        navController = navController,
        menuState = menuState,
        coroutineScope = coroutineScope,
        playlist = item,
        modifier = Modifier.animateItem(),
      )
    }
    items(
      items = sections.spotifyPlaylists,
      key = { "spotify_${it.id}" },
      contentType = { CONTENT_TYPE_PLAYLIST },
    ) { spItem ->
      LibrarySpotifyPlaylistGridItem(
        navController = navController,
        playlist = spItem,
        modifier = Modifier.animateItem(),
      )
    }
  }

  if (sections.artists.isNotEmpty()) {
    item(
      key = "artists_header",
      span = { GridItemSpan(maxLineSpan) },
      contentType = CONTENT_TYPE_HEADER,
    ) {
      LibrarySectionHeader(title = stringResource(R.string.filter_artists), topPadding = 16.dp)
    }
    items(
      items = sections.artists,
      key = { "artist_${it.id}" },
      contentType = { "artist" },
    ) { item ->
      LibraryArtistGridItem(
        navController = navController,
        menuState = menuState,
        coroutineScope = coroutineScope,
        artist = item,
        modifier = Modifier.animateItem(),
      )
    }
  }

  if (sections.albums.isNotEmpty()) {
    item(
      key = "albums_header",
      span = { GridItemSpan(maxLineSpan) },
      contentType = CONTENT_TYPE_HEADER,
    ) {
      LibrarySectionHeader(title = stringResource(R.string.filter_albums), topPadding = 16.dp)
    }
    items(
      items = sections.albums,
      key = { "album_${it.id}" },
      contentType = { "album" },
    ) { item ->
      LibraryAlbumGridItem(
        album = item,
        isActive = item.id == activeAlbumId,
        isPlaying = isPlaying,
        navController = navController,
        menuState = menuState,
        coroutineScope = coroutineScope,
        modifier = Modifier.animateItem(),
      )
    }
  }
}

private fun buildMixSections(
  playlists: List<Playlist>,
  spotifyPlaylists: List<SpotifyPlaylist>,
  artists: List<Artist>,
  albums: List<Album>,
  searchQuery: String,
  sortType: MixSortType,
  sortDescending: Boolean,
  collator: Collator,
): MixLibrarySections {
  val sortedPlaylists =
    playlists.sortByMixOrder(sortType, sortDescending, collator).filter {
      searchQuery.isBlank() || it.playlist.name.contains(searchQuery, ignoreCase = true)
    }
  val pinned = sortedPlaylists.filter { it.playlist.isPinned }
  val unpinned = sortedPlaylists.filterNot { it.playlist.isPinned }

  val filteredSpotify =
    spotifyPlaylists
      .let { list ->
        if (searchQuery.isBlank()) list
        else list.filter { it.name.contains(searchQuery, ignoreCase = true) }
      }
      .let { list ->
        when (sortType) {
          MixSortType.NAME -> list.sortedWith(compareBy(collator) { it.name.trim() })
          MixSortType.CREATE_DATE,
          MixSortType.LAST_UPDATED -> list
        }
      }
      .reversed(sortDescending)
      .distinctBy { it.id }

  val sortedArtists =
    artists
      .sortByMixOrder(sortType, sortDescending, collator)
      .filter { searchQuery.isBlank() || it.artist.name.contains(searchQuery, ignoreCase = true) }
      .distinctBy { it.id }

  val sortedAlbums =
    albums
      .sortByMixOrder(sortType, sortDescending, collator)
      .filter { searchQuery.isBlank() || it.album.title.contains(searchQuery, ignoreCase = true) }
      .distinctBy { it.id }

  return MixLibrarySections(
    playlists = (pinned + unpinned).distinctBy { it.id },
    spotifyPlaylists = filteredSpotify,
    artists = sortedArtists,
    albums = sortedAlbums,
  )
}

private fun <T> List<T>.sortByMixOrder(
  sortType: MixSortType,
  descending: Boolean,
  collator: Collator,
): List<T> {
  val sorted =
    when (sortType) {
      MixSortType.CREATE_DATE ->
        sortedBy { item ->
          when (item) {
            is Album -> item.album.bookmarkedAt
            is Artist -> item.artist.bookmarkedAt
            is Playlist -> item.playlist.createdAt
            else -> LocalDateTime.now()
          }
        }
      MixSortType.NAME ->
        sortedWith(
          compareBy(collator) { item ->
            when (item) {
              is Album -> item.album.title.trim()
              is Artist -> item.artist.name.trim()
              is Playlist -> item.playlist.name.trim()
              else -> ""
            }
          }
        )
      MixSortType.LAST_UPDATED ->
        sortedBy { item ->
          when (item) {
            is Album -> item.album.lastUpdateTime
            is Artist -> item.artist.lastUpdateTime
            is Playlist -> item.playlist.lastUpdateTime
            else -> LocalDateTime.now()
          }
        }
    }
  return sorted.reversed(descending)
}

private fun MixSortType.labelRes(): Int =
  when (this) {
    MixSortType.CREATE_DATE -> R.string.sort_by_create_date
    MixSortType.LAST_UPDATED -> R.string.sort_by_last_updated
    MixSortType.NAME -> R.string.sort_by_name
  }
